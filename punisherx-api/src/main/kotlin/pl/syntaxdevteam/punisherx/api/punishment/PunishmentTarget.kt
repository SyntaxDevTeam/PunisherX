package pl.syntaxdevteam.punisherx.api.punishment

import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId

/**
 * What a punishment applies to: an account or an address. The two are separate types, so an address is never
 * stored in place of an account identifier.
 */
public sealed class PunishmentTarget {

    /** Kind of the target. */
    public enum class Kind { PLAYER, ADDRESS }

    /** Kind of this target. */
    public abstract val kind: Kind

    /** A player account. */
    public class Player(
        /** Punished account. */
        public val id: PlayerId,
    ) : PunishmentTarget() {

        override val kind: Kind
            get() = Kind.PLAYER

        override fun equals(other: Any?): Boolean = other is Player && other.id == id

        override fun hashCode(): Int = id.hashCode()

        override fun toString(): String = "Player($id)"
    }

    /** A network address. */
    public class Address(
        /** Punished address in canonical form. */
        public val address: IpAddress,
    ) : PunishmentTarget() {

        override val kind: Kind
            get() = Kind.ADDRESS

        override fun equals(other: Any?): Boolean = other is Address && other.address == address

        override fun hashCode(): Int = address.hashCode()

        // Only the family: logs and diagnostics must not carry full addresses (decision Y-03).
        override fun toString(): String = "Address(${address.family})"
    }
}
