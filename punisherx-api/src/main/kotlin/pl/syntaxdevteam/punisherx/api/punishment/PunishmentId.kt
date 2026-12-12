package pl.syntaxdevteam.punisherx.api.punishment

import java.util.UUID

/**
 * Identifier of one punishment, the same for its active state and its history entry.
 */
public class PunishmentId private constructor(
    /** Identifier value. */
    public val value: UUID,
) {

    override fun equals(other: Any?): Boolean = other is PunishmentId && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = value.toString()

    public companion object {

        /** Returns the identifier with [value]. */
        @JvmStatic
        public fun of(value: UUID): PunishmentId = PunishmentId(value)
    }
}
