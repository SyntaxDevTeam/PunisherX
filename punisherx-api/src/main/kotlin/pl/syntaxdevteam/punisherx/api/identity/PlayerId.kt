package pl.syntaxdevteam.punisherx.api.identity

import java.util.UUID

/**
 * Stable identifier of a player account: a UUID within its [realm].
 *
 * A nickname is never an identifier. Two `PlayerId` values are equal only when both the realm and the UUID match.
 */
public class PlayerId private constructor(
    /** Identity domain of [uuid]. */
    public val realm: Realm,
    /** Account UUID as issued in [realm]. */
    public val uuid: UUID,
) {

    override fun equals(other: Any?): Boolean = other is PlayerId && other.realm == realm && other.uuid == uuid

    override fun hashCode(): Int = 31 * realm.hashCode() + uuid.hashCode()

    override fun toString(): String = "$realm:$uuid"

    public companion object {

        /** Returns the identifier of account [uuid] in [realm]. */
        @JvmStatic
        public fun of(realm: Realm, uuid: UUID): PlayerId = PlayerId(realm, uuid)
    }
}
