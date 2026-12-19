package pl.syntaxdevteam.punisher.basic

import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.entity.Player
import org.bukkit.scheduler.BukkitTask
import pl.syntaxdevteam.core.platform.ServerEnvironment
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.compatibility.bedrock.enforcedPunishments
import pl.syntaxdevteam.punisher.databases.PunishmentData
import java.util.concurrent.atomic.AtomicBoolean

class PunishmentActionBarNotifier(private val plugin: PunisherX) {

    private var showMute = true
    private var showJail = true
    private var stopped = true
    private var asyncTask: BukkitTask? = null
    private var foliaTask: ScheduledTask? = null
    private val isRunning = AtomicBoolean(false)

    @Synchronized
    fun start() {
        stop()
        if (!plugin.config.getBoolean("notifications.punishment_bar.enabled", true)) {
            return
        }

        showMute = plugin.config.getBoolean("notifications.punishment_bar.show_mute", true)
        showJail = plugin.config.getBoolean("notifications.punishment_bar.show_jail", true)
        if (!showMute && !showJail) return

        stopped = false
        val periodTicks = plugin.config.getLong("notifications.punishment_bar.period_ticks", DEFAULT_PERIOD_TICKS)
        if (ServerEnvironment.isFoliaBased()) {
            foliaTask = plugin.server.globalRegionScheduler.runAtFixedRate(
                plugin,
                { _ -> notifyPlayers() },
                periodTicks,
                periodTicks
            )
        } else {
            asyncTask = plugin.server.scheduler.runTaskTimerAsynchronously(
                plugin,
                Runnable { notifyPlayers() },
                periodTicks,
                periodTicks
            )
        }
    }

    @Synchronized
    fun stop() {
        stopped = true
        asyncTask?.cancel()
        asyncTask = null
        foliaTask?.cancel()
        foliaTask = null
    }

    @Synchronized
    private fun notifyPlayers() {
        if (stopped || !plugin.databaseHandler.isReady()) return

        if (!isRunning.compareAndSet(false, true)) {
            plugin.logger.debug("Skipping action bar update, previous run still in progress")
            return
        }

        val now = System.currentTimeMillis()
        val onlinePlayers = plugin.server.onlinePlayers
        if (onlinePlayers.isEmpty()) {
            isRunning.set(false)
            return
        }

        runCatching {
            onlinePlayers.forEach { player ->
                val punishments = if (showMute) {
                    plugin.enforcedPunishments(player.uniqueId, "MUTE")
                } else {
                    plugin.enforcedPunishments(player.uniqueId, "JAIL")
                }.filter { plugin.punishmentManager.isPunishmentActive(it) }

                val actionBarMessage = buildActionBar(punishments, now) ?: return@forEach
                sendActionBar(player, actionBarMessage)
            }
        }.onFailure { error ->
            plugin.logger.warning("Failed to refresh action bar notifications: ${error.message}")
            plugin.reportError(error)
        }

        isRunning.set(false)
    }

    private fun sendActionBar(player: Player, message: Component) {
        plugin.schedulerAdapter.runRegionally(player.location) {
            if (player.isOnline) {
                player.sendActionBar(message)
            }
        }
    }

    private fun buildActionBar(punishments: List<PunishmentData>, now: Long): Component? {
        val components = mutableListOf<Component>()

        if (showJail) {
            getRemainingTimeComponent(punishments, "JAIL", "jail_remaining_time", now)?.let { components.add(it) }
        }
        if (showMute) {
            getRemainingTimeComponent(punishments, "MUTE", "mute_remaining_time", now)?.let { components.add(it) }
        }

        if (components.isEmpty()) {
            return null
        }

        return components.reduce { acc, component ->
            acc.append(SEPARATOR_COMPONENT).append(component)
        }
    }

    private fun getRemainingTimeComponent(
        punishments: List<PunishmentData>,
        type: String,
        messageKey: String,
        now: Long
    ): Component? {
        val punishment = punishments.firstOrNull { it.type.equals(type, ignoreCase = true) } ?: return null
        val endTime = punishment.end
        val remainingSeconds = if (endTime == -1L) null else ((endTime - now) / 1000).coerceAtLeast(0)
        val timeText = remainingSeconds?.let { plugin.timeHandler.formatTime(it.toString()) } ?: PERMANENT_LABEL

        val baseMessage = plugin.messageHandler.stringMessageToComponentNoPrefix("placeholders", messageKey)
        val timeComponent = Component.text(timeText, NamedTextColor.GOLD)
        return baseMessage.append(timeComponent)
    }

    companion object {
        private const val DEFAULT_PERIOD_TICKS = 20L
        private const val PERMANENT_LABEL = "permanent"
        private val SEPARATOR_COMPONENT = Component.text(" | ", NamedTextColor.DARK_GRAY)
    }
}
