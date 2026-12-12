package pl.syntaxdevteam.punisherx.core.identity

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.common.identity.IdentityText
import pl.syntaxdevteam.punisherx.core.port.IdentityObservation
import pl.syntaxdevteam.punisherx.core.port.IdentityObservations
import pl.syntaxdevteam.punisherx.core.port.PlayerSession
import pl.syntaxdevteam.punisherx.core.port.PlayerSessions
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import java.time.Instant

/** How a target was chosen; stored with the decision so history shows who picked which account and why (TZ-04). */
enum class ResolutionSource {
    /** An IPv4/IPv6 literal. */
    ADDRESS_LITERAL,

    /** A UUID typed by the moderator, with or without a realm prefix. */
    EXPLICIT_ID,

    /** The only current session on this node with the typed nickname. */
    ONLINE_SESSION,

    /** An account from the observation registry, explicitly confirmed by the moderator. */
    CONFIRMED_OBSERVATION,
}

/** Why the text is not a target for this command. */
enum class InvalidTarget {
    /** Neither an address literal, nor a UUID, nor a nickname. */
    NOT_A_TARGET,

    /** An address, but the command punishes accounts only. */
    ADDRESS_NOT_ACCEPTED,

    /** An account, but the command takes addresses only. */
    PLAYER_NOT_ACCEPTED,
}

/** A known account offered for confirmation when a nickname has no current session. */
data class NameCandidate(
    val player: PlayerId,
    /** Newest name of the account; it differs from the typed one when the player changed it. */
    val currentName: String,
    val lastSeen: Instant,
) {
    /** Whether the account still used the typed name when last seen. */
    fun usesName(typed: String): Boolean = currentName.equals(typed, ignoreCase = true)
}

/** Result of [TargetResolver.resolve]. Nothing other than [Resolved] may lead to an effect (TZ-03). */
sealed class TargetResolution {

    abstract val input: String

    data class Resolved(
        override val input: String,
        val target: PunishmentTarget,
        val source: ResolutionSource,
        /** Current session of the target on this node, when it was chosen by one. */
        val session: PlayerSession?,
    ) : TargetResolution()

    /**
     * The nickname has no current session, but the registry knows accounts that used it. The moderator must
     * pick one explicitly ([TargetResolver.confirm]); a shared or reused name is never resolved silently.
     */
    data class Unconfirmed(override val input: String, val candidates: List<NameCandidate>) : TargetResolution()

    /** Several current sessions use the nickname (accounts from different realms). */
    data class Ambiguous(override val input: String, val sessions: List<PlayerSession>) : TargetResolution()

    /** A well-formed nickname nobody is known by. */
    data class Unknown(override val input: String) : TargetResolution()

    /** The registry could not be read; the answer is "not known", not "nobody" (U-14). */
    class Unavailable(override val input: String, val cause: Throwable) : TargetResolution() {
        override fun toString(): String = "Unavailable($input, ${cause.javaClass.simpleName})"
    }

    data class Invalid(override val input: String, val reason: InvalidTarget) : TargetResolution()
}

/**
 * The single place that turns text typed in commands, GUIs, the API or the proxy into a punishment target
 * (decision 32). Order (TZ-03): address literal, `realm:uuid` or UUID (in this node's realm), nickname of a
 * current session, then the observation registry, whose candidates need confirmation. Nothing is looked up
 * outside PunisherX (no Mojang, no DNS) and no UUID is ever derived from a nickname.
 */
class TargetResolver(
    private val context: IdentityContext,
    private val sessions: PlayerSessions,
    private val observations: IdentityObservations,
    private val candidateLimit: Int = DEFAULT_CANDIDATE_LIMIT,
) {

    init {
        require(candidateLimit > 0) { "Candidate limit must be positive" }
    }

    suspend fun resolve(text: String, accepts: Set<PunishmentTarget.Kind>): TargetResolution {
        require(accepts.isNotEmpty()) { "A command must accept at least one target kind" }
        val input = text.trim()
        IdentityText.parseAddress(input)?.let { address ->
            if (PunishmentTarget.Kind.ADDRESS !in accepts) return TargetResolution.Invalid(input, InvalidTarget.ADDRESS_NOT_ACCEPTED)
            return TargetResolution.Resolved(input, PunishmentTarget.Address(address), ResolutionSource.ADDRESS_LITERAL, null)
        }
        val explicit = parsePlayerId(input)
        if (explicit == null && !IdentityText.isPlayerName(input)) return TargetResolution.Invalid(input, InvalidTarget.NOT_A_TARGET)
        if (PunishmentTarget.Kind.PLAYER !in accepts) return TargetResolution.Invalid(input, InvalidTarget.PLAYER_NOT_ACCEPTED)
        if (explicit != null) {
            return TargetResolution.Resolved(input, PunishmentTarget.Player(explicit), ResolutionSource.EXPLICIT_ID, sessions.find(explicit))
        }

        val online = sessions.findByName(input)
        when (online.size) {
            0 -> Unit
            1 -> return TargetResolution.Resolved(input, PunishmentTarget.Player(online[0].player), ResolutionSource.ONLINE_SESSION, online[0])
            else -> return TargetResolution.Ambiguous(input, online.sortedBy { it.player.toString() })
        }

        return when (val known = observations.findByName(context.realm, input, candidateLimit)) {
            is ReadResult.Unavailable -> TargetResolution.Unavailable(input, known.cause)
            is ReadResult.Found -> {
                val candidates = known.value
                    .filter { it.player.realm == context.realm }
                    .distinctBy { it.player }
                    .map { it.toCandidate() }
                    .sortedWith(compareByDescending<NameCandidate> { it.usesName(input) }.thenByDescending { it.lastSeen })
                if (candidates.isEmpty()) TargetResolution.Unknown(input) else TargetResolution.Unconfirmed(input, candidates)
            }
        }
    }

    /**
     * Returns the target the moderator confirmed out of [unconfirmed], or `null` when [chosen] was not offered
     * (a confirmation never widens the choice).
     */
    fun confirm(unconfirmed: TargetResolution.Unconfirmed, chosen: PlayerId): TargetResolution.Resolved? {
        if (unconfirmed.candidates.none { it.player == chosen }) return null
        return TargetResolution.Resolved(
            unconfirmed.input,
            PunishmentTarget.Player(chosen),
            ResolutionSource.CONFIRMED_OBSERVATION,
            sessions.find(chosen),
        )
    }

    private fun parsePlayerId(input: String): PlayerId? {
        IdentityText.parseUuid(input)?.let { return PlayerId.of(context.realm, it) }
        val separator = input.lastIndexOf(':')
        if (separator <= 0) return null
        val uuid = IdentityText.parseUuid(input.substring(separator + 1)) ?: return null
        val realm = runCatching { Realm.of(input.substring(0, separator)) }.getOrNull() ?: return null
        return PlayerId.of(realm, uuid)
    }

    private fun IdentityObservation.toCandidate() = NameCandidate(player, name, observedAt)

    companion object {
        const val DEFAULT_CANDIDATE_LIMIT: Int = 10
    }
}
