package pl.syntaxdevteam.punisherx.paper

import org.bukkit.Server
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.port.PlayerSession
import pl.syntaxdevteam.punisherx.core.port.PlayerSessions
import pl.syntaxdevteam.punisherx.core.port.SessionId
import java.time.Clock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Player sessions of this server, from join to quit. A rejoin is a new session (port contract). The registry is
 * filled by the join and quit events and read from any thread.
 *
 * The realm of a player is decided here, not in core: online-mode servers give [Realm.ONLINE], offline-mode servers
 * a separate realm, so name-derived UUIDs are never merged with Mojang accounts. Identity rules are finished in II.1.
 */
class PaperSessions(private val server: Server, private val clock: Clock) : PlayerSessions, Listener {

    private val byBukkitId = ConcurrentHashMap<UUID, PlayerSession>()

    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        val session = PlayerSession(
            id = SessionId.random(),
            player = PlayerId.of(realm(), player.uniqueId),
            name = player.name,
            address = player.address?.address?.let(IpAddress::of),
            server = null,
            connectedAt = clock.instant(),
        )
        byBukkitId[player.uniqueId] = session
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        byBukkitId.remove(event.player.uniqueId)
    }

    /** The online Bukkit player of [session], or null once they left. */
    fun playerOf(session: SessionId): Player? {
        val known = byBukkitId.values.firstOrNull { it.id == session } ?: return null
        return server.getPlayer(known.player.uuid)
    }

    override fun find(player: PlayerId): PlayerSession? = byBukkitId[player.uuid]?.takeIf { it.player == player }

    override fun find(id: SessionId): PlayerSession? = byBukkitId.values.firstOrNull { it.id == id }

    override fun findByName(name: String): List<PlayerSession> =
        byBukkitId.values.filter { it.name.equals(name, ignoreCase = true) }

    override fun all(): List<PlayerSession> = byBukkitId.values.toList()

    private fun realm(): Realm = if (server.onlineMode) Realm.ONLINE else OFFLINE

    private companion object {
        val OFFLINE: Realm = Realm.of("offline")
    }
}
