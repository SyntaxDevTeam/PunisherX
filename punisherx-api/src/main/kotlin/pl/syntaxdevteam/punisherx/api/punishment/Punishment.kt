package pl.syntaxdevteam.punisherx.api.punishment

import pl.syntaxdevteam.punisherx.api.identity.Actor
import java.time.Instant

/**
 * A recorded punishment.
 *
 * Invariants checked on construction: the target kind matches [type]; session-bound types have no expiry;
 * an expiry, when present, is later than [issuedAt]. Several punishments of the same type may be active
 * for one target at the same time; each one is independent.
 */
public class Punishment(
    /** Identifier of the punishment. */
    public val id: PunishmentId,
    /** Kind of punishment. */
    public val type: PunishmentType,
    /** Punished account or address. */
    public val target: PunishmentTarget,
    /** Where the punishment applies. */
    public val scope: PunishmentScope,
    /** Reason given by the executor. */
    public val reason: String,
    /** Who issued the punishment. */
    public val issuedBy: Actor,
    /** When the punishment was recorded. */
    public val issuedAt: Instant,
    /** When the punishment stops applying, or `null` for no expiry (permanent or session-bound). */
    public val expiresAt: Instant?,
) {

    init {
        require(target.kind == type.targetKind) { "$type requires a ${type.targetKind} target, got ${target.kind}" }
        require(!type.isSessionBound || expiresAt == null) { "$type applies to a session and takes no expiry" }
        require(expiresAt == null || expiresAt.isAfter(issuedAt)) { "Expiry $expiresAt must be after issue time $issuedAt" }
    }

    /** `true` when the punishment has no expiry and is not session-bound. */
    public val isPermanent: Boolean
        get() = expiresAt == null && !type.isSessionBound

    /**
     * Returns `true` when, by time alone, the punishment restricts its target at [now]: issued at or before [now]
     * and not yet expired. Session-bound punishments never restrict anything after they are carried out.
     * Revocation is not part of this check.
     */
    public fun isInEffectAt(now: Instant): Boolean {
        if (type.isSessionBound || now.isBefore(issuedAt)) return false
        return expiresAt == null || now.isBefore(expiresAt)
    }

    override fun equals(other: Any?): Boolean =
        other is Punishment && other.id == id && other.type == type && other.target == target &&
            other.scope == scope && other.reason == reason && other.issuedBy == issuedBy &&
            other.issuedAt == issuedAt && other.expiresAt == expiresAt

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + target.hashCode()
        result = 31 * result + scope.hashCode()
        result = 31 * result + reason.hashCode()
        result = 31 * result + issuedBy.hashCode()
        result = 31 * result + issuedAt.hashCode()
        result = 31 * result + (expiresAt?.hashCode() ?: 0)
        return result
    }

    // The reason stays out of the text form: logs and diagnostics must not carry it (decision Y-03).
    override fun toString(): String =
        "Punishment(id=$id, type=$type, target=$target, scope=$scope, issuedBy=$issuedBy, issuedAt=$issuedAt, expiresAt=$expiresAt)"
}
