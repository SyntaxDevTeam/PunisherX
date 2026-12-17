package pl.syntaxdevteam.punisher.listeners
import pl.syntaxdevteam.punisher.compatibility.*

import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import pl.syntaxdevteam.punisher.basic.PunishmentChecker
import pl.syntaxdevteam.punisher.players.PlayerIPManager
import org.bukkit.event.player.PlayerQuitEvent
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.gui.stats.PlayerStatsService
import pl.syntaxdevteam.punisher.permissions.IpVisibility

class PlayerJoinListener(
    private val playerIPManager: PlayerIPManager,
    private val punishmentChecker: PunishmentChecker,
    private val plugin: PunisherX
) : Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerQuit(event: PlayerQuitEvent) {
        val player = event.player
        plugin.playerIdentities.left(player.uniqueId)
        plugin.bedrock.sessions.close(player.uniqueId)
        plugin.proxyAddresses.leave(player.uniqueId)
        IpVisibility.rememberPreference(plugin, player)
        plugin.databaseHandler.updateJailClock(player.uniqueId.toString(), pause = true)
        plugin.localPlayerSkins.capture(player)
        val save = PlayerStatsService.captureLogoutLocation(player.uniqueId, player.location)
        plugin.schedulerAdapter.runAsync(save)
    }


    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerJoin(event: PlayerJoinEvent) {
        plugin.observePlayerIdentity(event.player.uniqueId, event.player.name)
        IpVisibility.rememberPreference(plugin, event.player)
        plugin.localPlayerSkins.capture(event.player)
        plugin.databaseHandler.updateJailClock(event.player.uniqueId.toString(), pause = false)
        plugin.databaseHandler.getPunishments(event.player.uniqueId.toString()).firstOrNull { it.type == "JAIL" }?.let {
            plugin.cache.addOrUpdatePunishment(event.player.uniqueId, it.end,
                if (plugin.cache.isPlayerInCache(event.player.uniqueId)) null else event.player.location.clone())
        }
        plugin.proxyAddresses.join(event.player.uniqueId, event.player.address?.address?.hostAddress)
        playerIPManager.handlePlayerJoin(event)
        punishmentChecker.handlePlayerJoin(event)
    }
}