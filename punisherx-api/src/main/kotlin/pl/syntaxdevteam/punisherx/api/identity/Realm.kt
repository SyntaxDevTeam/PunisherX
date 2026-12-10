package pl.syntaxdevteam.punisherx.api.identity

/**
 * Identity domain in which a player UUID is meaningful.
 *
 * The same UUID issued by different authorities (for example an online-mode server and an offline-mode server)
 * does not have to be the same account, so PunisherX never compares UUIDs across realms. The identifier is
 * a lowercase name of up to 64 characters: letters, digits, `_`, `.` and `-`, starting with a letter or digit
 * (the format used by `identity.realm` since 1.x).
 */
public class Realm private constructor(
    /** Identifier of the realm, for example `online`. */
    public val id: String,
) {

    override fun equals(other: Any?): Boolean = other is Realm && other.id == id

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = id

    public companion object {

        private val FORMAT = Regex("[a-z0-9][a-z0-9_.-]{0,63}")

        /** Realm of accounts authenticated by Mojang (online mode). */
        @JvmField
        public val ONLINE: Realm = Realm("online")

        /**
         * Returns the realm with the given identifier.
         *
         * @throws IllegalArgumentException when [id] does not have the realm format.
         */
        @JvmStatic
        public fun of(id: String): Realm {
            require(FORMAT.matches(id)) { "Realm must be a lowercase identifier of up to 64 characters: '$id'" }
            return if (id == ONLINE.id) ONLINE else Realm(id)
        }
    }
}
