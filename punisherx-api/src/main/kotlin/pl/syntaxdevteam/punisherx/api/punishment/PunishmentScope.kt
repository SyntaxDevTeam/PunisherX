package pl.syntaxdevteam.punisherx.api.punishment

/**
 * Where a punishment applies: the whole network or a single server.
 *
 * A server sees punishments of its own scope and of the network scope (the 1.x semantics of the `server` column).
 */
public sealed class PunishmentScope {

    /** Returns `true` when this scope applies on [server]. */
    public abstract fun appliesTo(server: ServerId): Boolean

    /** Every server of the network. */
    public object Network : PunishmentScope() {

        override fun appliesTo(server: ServerId): Boolean = true

        override fun toString(): String = ServerId.NETWORK_NAME
    }

    /** A single server. */
    public class Server(
        /** Server the punishment applies on. */
        public val id: ServerId,
    ) : PunishmentScope() {

        override fun appliesTo(server: ServerId): Boolean = server == id

        override fun equals(other: Any?): Boolean = other is Server && other.id == id

        override fun hashCode(): Int = id.hashCode()

        override fun toString(): String = id.toString()
    }
}

/**
 * Identifier of a server in the network: a lowercase name of up to 64 characters (letters, digits, `_`, `.`
 * and `-`, starting with a letter or digit). `network` is reserved for [PunishmentScope.Network].
 */
public class ServerId private constructor(
    /** Identifier text. */
    public val id: String,
) {

    override fun equals(other: Any?): Boolean = other is ServerId && other.id == id

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = id

    public companion object {

        internal const val NETWORK_NAME: String = "network"

        private val FORMAT = Regex("[a-z0-9][a-z0-9_.-]{0,63}")

        /**
         * Returns the identifier [id].
         *
         * @throws IllegalArgumentException when [id] does not have the identifier format or is `network`.
         */
        @JvmStatic
        public fun of(id: String): ServerId {
            require(FORMAT.matches(id)) { "Server id must be a lowercase identifier of up to 64 characters: '$id'" }
            require(id != NETWORK_NAME) { "'$NETWORK_NAME' is the network scope, not a server id" }
            return ServerId(id)
        }
    }
}
