package pl.syntaxdevteam.punisherx.api.punishment

/**
 * Kind of punishment. All types share one decision flow; they differ in target and duration rules.
 */
public enum class PunishmentType(
    /** What the punishment is applied to. */
    public val targetKind: PunishmentTarget.Kind,
    /**
     * `true` when the punishment acts on the current session only and has no period of validity (KICK):
     * it takes no duration and does not restrict future connections.
     */
    public val isSessionBound: Boolean,
) {
    /** Disconnects the current session; recorded in history, no lasting restriction. */
    KICK(PunishmentTarget.Kind.PLAYER, isSessionBound = true),

    /** Warning that counts towards escalation while it is valid. */
    WARN(PunishmentTarget.Kind.PLAYER, isSessionBound = false),

    /** Blocks chat and configured commands. */
    MUTE(PunishmentTarget.Kind.PLAYER, isSessionBound = false),

    /** Moves the player to the server jail (backend servers only). */
    JAIL(PunishmentTarget.Kind.PLAYER, isSessionBound = false),

    /** Denies connections of an account. */
    BAN(PunishmentTarget.Kind.PLAYER, isSessionBound = false),

    /** Denies connections from an address. */
    BAN_IP(PunishmentTarget.Kind.ADDRESS, isSessionBound = false),
}
