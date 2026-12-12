package pl.syntaxdevteam.punisherx.core.moderation

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.operation.EffectKind
import pl.syntaxdevteam.punisherx.api.operation.EffectReport
import pl.syntaxdevteam.punisherx.api.operation.EffectStatus
import pl.syntaxdevteam.punisherx.api.operation.ErrorCode
import pl.syntaxdevteam.punisherx.api.operation.OperationError
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.common.message.Message
import pl.syntaxdevteam.punisherx.common.message.MessageKeys
import pl.syntaxdevteam.punisherx.core.port.HistoryPage
import pl.syntaxdevteam.punisherx.core.port.PageRequest
import pl.syntaxdevteam.punisherx.core.port.PermissionState
import pl.syntaxdevteam.punisherx.core.port.PlatformPorts
import pl.syntaxdevteam.punisherx.core.port.PunishmentStore
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/**
 * A request to ban one account. The target is already resolved to an account ([PlayerId]); resolving a nickname
 * is done before, through `TargetResolver`, so an ambiguous name never reaches this point (decision 32).
 *
 * [operationId] makes the request idempotent: sending the same request again with the same identifier (for
 * example after [OperationResult.Unknown]) never records a second ban (strategy §3.4, F-06).
 */
class BanRequest(
    val operationId: OperationId,
    val actor: Actor,
    val target: PlayerId,
    val duration: PunishmentDuration,
    val reason: String,
    val scope: PunishmentScope = PunishmentScope.Network,
) {
    override fun toString(): String = "BanRequest($operationId, actor=$actor, target=$target, duration=$duration, scope=$scope)"
}

/** What a new connection is allowed to do, decided by [PunishmentService.checkLogin]. */
sealed class LoginDecision {

    /** No active ban applies; the player may join. [stateKnown] is `false` when F-01 `ALLOW` let the player in. */
    class Allowed(val stateKnown: Boolean) : LoginDecision() {
        override fun toString(): String = "Allowed(stateKnown=$stateKnown)"
    }

    /** The connection must be refused with [message]. [punishment] is the ban that refuses it, `null` for F-01. */
    class Denied(val message: Message, val punishment: Punishment?) : LoginDecision() {
        override fun toString(): String = "Denied(${message.key}, $punishment)"
    }
}

/**
 * The punishment use cases: the one implementation every entry point (command, GUI, API, automation) calls
 * (strategy §3.4). This first slice covers BAN (II.2); further types are added here, not as parallel services.
 *
 * Order of an operation: validate → authorise the executor → check the target's protection → record durably →
 * carry out effects. Nothing is reported as done before the store confirms it (F-05); an effect that fails never
 * changes the recorded decision (F-07).
 */
class PunishmentService(
    private val ports: PlatformPorts,
    private val store: PunishmentStore,
    private val settings: ModerationSettings = ModerationSettings(),
) {

    /** Snapshots of active punishments; storage stays the authority (SK2-04). */
    private val cache = ActivePunishmentCache(ports.clock, settings.maxStateAge, settings.cacheCapacity)

    /** Bans [BanRequest.target]; see the class description for the order of checks. */
    suspend fun ban(request: BanRequest): OperationResult<Punishment> {
        val operation = request.operationId
        validateReason(request.reason)?.let { return OperationResult.Rejected(operation, it) }
        authorise(request.actor, PunishmentType.BAN)?.let { return OperationResult.Rejected(operation, it) }
        if (isProtected(request.target, PunishmentType.BAN)) {
            return OperationResult.Rejected(operation, OperationError(ErrorCode.TARGET_PROTECTED))
        }

        val issuedAt = ports.clock.instant()
        val punishment = Punishment(
            id = PunishmentId.of(UUID.randomUUID()),
            type = PunishmentType.BAN,
            target = PunishmentTarget.Player(request.target),
            scope = request.scope,
            reason = request.reason.trim(),
            issuedBy = request.actor,
            issuedAt = issuedAt,
            expiresAt = request.duration.expiresAt(issuedAt),
        )
        return when (val written = store.insert(punishment, operation)) {
            is WriteResult.Written -> {
                ports.logger.info("Recorded ${written.value} by operation $operation")
                cache.recordCommitted(written.value)
                OperationResult.Committed(operation, written.value, enforceBan(written.value))
            }
            // A retry of a stored operation: the stored ban is the answer. Disconnecting is enforcement of a state,
            // not a one-off effect, so a still-connected banned player is disconnected again (SK2-03).
            is WriteResult.AlreadyWritten -> {
                cache.recordCommitted(written.value)
                OperationResult.Committed(operation, written.value, enforceBan(written.value))
            }
            is WriteResult.NotWritten -> {
                ports.logger.error("BAN by operation $operation was not recorded", written.cause)
                OperationResult.Rejected(operation, OperationError(ErrorCode.STORAGE_UNAVAILABLE))
            }
            is WriteResult.Unknown -> {
                ports.logger.warn("Outcome of BAN by operation $operation is unknown: ${written.cause.javaClass.simpleName}")
                OperationResult.Unknown(operation)
            }
        }
    }

    /**
     * Decides whether [player] may connect to this node now. Storage is asked first and its answer refreshes the
     * cache. When storage cannot be read, a ban known from the cache refuses the connection, a reliable cached
     * snapshot without a ban admits it, and otherwise [ModerationSettings.unknownStatePolicy] decides (F-01).
     */
    suspend fun checkLogin(player: PlayerId): LoginDecision {
        val target = PunishmentTarget.Player(player)
        val ticket = cache.beginLoad()
        val now = ports.clock.instant()
        val active = store.findActive(target, now)
        if (active is ReadResult.Found) {
            cache.completeLoad(target, ticket, active.value)
            val ban = strongestBan(active.value, now)
            return if (ban == null) LoginDecision.Allowed(stateKnown = true) else LoginDecision.Denied(banScreen(ban), ban)
        }
        val cause = (active as ReadResult.Unavailable).cause.javaClass.simpleName
        val known = cache.snapshot(target)
        if (known is CachedState.Known) {
            // A punishment known to be active is enforced in every mode, until its own expiry (F-01, F-02).
            strongestBan(known.active, now)?.let { ban ->
                ports.logger.warn("Login of $player refused by cached ${ban.id}: storage unavailable ($cause)")
                return LoginDecision.Denied(banScreen(ban), ban)
            }
            if (known.reliable) return LoginDecision.Allowed(stateKnown = true)
        }
        return when (settings.unknownStatePolicy) {
            UnknownStatePolicy.DENY -> {
                ports.logger.warn("Login of $player refused: punishment state unavailable ($cause)")
                LoginDecision.Denied(Message(MessageKeys.LOGIN_STATE_UNAVAILABLE), null)
            }
            UnknownStatePolicy.ALLOW -> {
                ports.logger.warn("Login of $player allowed without a known punishment state (F-01 ALLOW)")
                LoginDecision.Allowed(stateKnown = false)
            }
        }
    }

    /**
     * What memory knows about [target], without reading storage: for hot paths and connected players (F-02).
     * [CachedState.Unknown] is never "no punishment".
     */
    fun cachedState(target: PunishmentTarget): CachedState = cache.snapshot(target)

    /** Drops the cached snapshot of [target], for example when its session on this node ends. */
    fun forgetCached(target: PunishmentTarget) = cache.forget(target)

    /** Reads one page of the history of [target], newest first; storage failures are returned, never hidden. */
    suspend fun history(target: PunishmentTarget, page: PageRequest): ReadResult<HistoryPage> =
        store.findHistory(target, page)

    /** Disconnects the target's session on this node when [ban] restricts it here and now. */
    private suspend fun enforceBan(ban: Punishment): List<EffectReport> {
        val target = (ban.target as PunishmentTarget.Player).id
        if (!settings.appliesHere(ban.scope) || !ban.isInEffectAt(ports.clock.instant())) return emptyList()
        val session = ports.sessions.find(target) ?: return emptyList()
        val status = try {
            ports.effects.disconnect(session.id, banScreen(ban)).toStatus()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            ports.logger.error("Disconnecting session ${session.id} for ${ban.id} failed", failure)
            EffectStatus.FAILED
        }
        return listOf(EffectReport(EffectKind.DISCONNECT, status))
    }

    /** Of the bans in [punishments] that restrict a player here at [now], the one lasting longest. */
    private fun strongestBan(punishments: List<Punishment>, now: Instant): Punishment? =
        punishments
            .filter { it.type == PunishmentType.BAN && settings.appliesHere(it.scope) && it.isInEffectAt(now) }
            .maxWithOrNull(compareBy<Punishment> { it.expiresAt == null }.thenBy { it.expiresAt ?: Instant.MAX })

    private suspend fun authorise(actor: Actor, type: PunishmentType): OperationError? = when (actor) {
        // Console, core automation and integrations act on the server owner's authority (SK2-03).
        Actor.Console, is Actor.Automatic, is Actor.Integration -> null
        is Actor.Player -> {
            val node = ModerationPermissions.issue(type)
            // UNKNOWN is never a grant (decision 4).
            if (ports.permissions.check(actor.id, node) == PermissionState.GRANTED) null
            else OperationError(ErrorCode.PERMISSION_DENIED, mapOf("permission" to node.path))
        }
    }

    // Only an explicit grant protects. UNKNOWN (offline player, no lookup) is not protection; the rule is the
    // same for online and offline targets and for every executor (U-8, SK2-03).
    private suspend fun isProtected(target: PlayerId, type: PunishmentType): Boolean =
        ports.permissions.check(target, ModerationPermissions.protection(type)) == PermissionState.GRANTED

    private fun validateReason(reason: String): OperationError? {
        val trimmed = reason.trim()
        return if (trimmed.isEmpty() || trimmed.length > MAX_REASON_LENGTH) {
            OperationError(ErrorCode.INVALID_REQUEST, mapOf("field" to "reason"))
        } else {
            null
        }
    }

    private fun banScreen(ban: Punishment): Message {
        val expiresAt = ban.expiresAt
        return if (expiresAt == null) {
            Message(MessageKeys.BAN_SCREEN_PERMANENT, mapOf("reason" to ban.reason))
        } else {
            Message(MessageKeys.BAN_SCREEN_TEMPORARY, mapOf("reason" to ban.reason, "expires_at" to expiresAt.toString()))
        }
    }

    companion object {
        /** Longest accepted reason, in characters after trimming. */
        const val MAX_REASON_LENGTH: Int = 512
    }
}
