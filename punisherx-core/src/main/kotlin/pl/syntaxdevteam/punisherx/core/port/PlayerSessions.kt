package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import java.time.Instant
import java.util.UUID

/**
 * Identifier of one connection of a player. The adapter creates a new one for every connection, so an effect
 * meant for a session that has ended is never carried out on the player's next connection (decision F-07, R-08).
 */
class SessionId(val value: UUID) {

    override fun equals(other: Any?): Boolean = other is SessionId && other.value == value

    override fun hashCode(): Int = value.hashCode()

    override fun toString(): String = value.toString()

    companion object {

        /** Returns a new, random session identifier. */
        fun random(): SessionId = SessionId(UUID.randomUUID())
    }
}

/**
 * A connected player as seen by the platform.
 *
 * [address] is the address the platform trusts for this connection (after `trusted-proxy` resolution, decision 33),
 * or `null` when the platform does not know it. [server] is the server the session is on: the own server on a
 * backend, the current backend on a proxy, `null` before the proxy has connected the player anywhere.
 */
class PlayerSession(
    val id: SessionId,
    val player: PlayerId,
    /** Nickname of this connection; shown in messages, never used as an identifier (decision 32). */
    val name: String,
    val address: IpAddress?,
    val server: ServerId?,
    val connectedAt: Instant,
) {

    init {
        require(name.isNotBlank()) { "Session player name must not be blank" }
    }

    override fun equals(other: Any?): Boolean =
        other is PlayerSession && other.id == id && other.player == player && other.name == name &&
            other.address == address && other.server == server && other.connectedAt == connectedAt

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + player.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + (address?.hashCode() ?: 0)
        result = 31 * result + (server?.hashCode() ?: 0)
        result = 31 * result + connectedAt.hashCode()
        return result
    }

    // The address stays out of the text form (decision Y-03).
    override fun toString(): String = "PlayerSession(id=$id, player=$player, name=$name, server=$server)"
}

/**
 * Port: players currently connected to this node.
 *
 * Answers come from the adapter's memory and never block: callers may use them on any thread, also inside chat
 * and login handling. Each call returns a consistent snapshot; a session may end right after it is returned, so
 * effects are addressed by [SessionId] and report [EffectOutcome.SESSION_ENDED] when it is gone.
 * Resolving accounts that are not online (name history, offline lookup) is not part of this port (II.1).
 */
interface PlayerSessions {

    /** Returns the session of [player], or `null` when the player is not connected to this node. */
    fun find(player: PlayerId): PlayerSession?

    /** Returns the session [id], or `null` when it has ended. */
    fun find(id: SessionId): PlayerSession?

    /**
     * Returns the sessions whose nickname equals [name] ignoring case. More than one result is possible when
     * accounts from different realms use the same nickname; the caller must not pick one silently (decision 32).
     */
    fun findByName(name: String): List<PlayerSession>

    /** Returns all sessions connected to this node. */
    fun all(): List<PlayerSession>
}
