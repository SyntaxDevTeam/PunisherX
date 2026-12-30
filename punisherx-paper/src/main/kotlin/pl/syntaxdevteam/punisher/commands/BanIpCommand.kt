package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.actionTarget
import pl.syntaxdevteam.punisher.identity.*
import pl.syntaxdevteam.punisher.identity.resolvePlayerUuidOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.compatibility.multilineComponent
import pl.syntaxdevteam.punisher.permissions.PermissionChecker
import java.util.UUID
import pl.syntaxdevteam.punisher.permissions.IpVisibility

class BanIpCommand(private val plugin: PunisherX) : BasicCommand {
    companion object {
        private val IP_REGEX = Regex("\\d+\\.\\d+\\.\\d+\\.\\d+")
        private val UUID_REGEX = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    }

    private val clp = plugin.commandLoggerPlugin

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.BANIP)) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
            return
        }
        if (!options.allowMark(plugin, stack)) return
        if (arguments.size < 2) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("banip", "usage"))
            return
        }

        val identifier = arguments[0]
        val isForce = options.force
        val target = plugin.resolveModerationTarget(identifier, stack.sender) ?: return
        val account = target as? ModerationTarget.PlayerTarget
        val rawTarget = account?.name ?: identifier
        val targetUUID = account?.uuid
        val playerIPs = when (target) {
            is ModerationTarget.IpTarget -> listOf(target.address)
            is ModerationTarget.PlayerTarget -> plugin.playerIPManager.getPlayerIPsByUUID(target.uuid.toString())
                .mapNotNull(::canonicalIp).distinct()
        }
        if (playerIPs.isEmpty()) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("banip", "not_found"))
            return
        }

        val targetPlayer: Player? = targetUUID?.let { Bukkit.getPlayer(it) }

        if (targetPlayer != null && !isForce && PermissionChecker.hasWithLegacy(targetPlayer, PermissionChecker.PermissionKey.BYPASS_BANIP)) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "bypass", mapOf("player" to rawTarget)))
            return
        }

        val filtered = arguments.toList()
        val timeArg = filtered.getOrNull(1)
        val durationSec = timeArg?.let {
            try { plugin.timeHandler.parseTime(it) } catch (_: Exception) { null }
        }
        if (PunishmentCommandUtils.exceedsMaxTime(plugin, stack, "banip", timeArg.takeIf { durationSec != null })) return
        val reason = if (durationSec != null) filtered.drop(2).joinToString(" ") else filtered.drop(1).joinToString(" ")

        val start = System.currentTimeMillis()
        val end = durationSec?.let { start + it * 1000 }
        val formattedTime = plugin.timeHandler.formatTime(timeArg)
        val failedIPs = mutableListOf<String>()
        val bannedIPs = mutableListOf<String>()
        val normalizedEnd = end ?: -1
        val punishmentIds = mutableListOf<Long>()
        playerIPs.distinct().forEach { ip ->
            val punishmentId = options.persist(plugin, rawTarget, ip, reason, stack.sender.name,
                "BANIP", start, normalizedEnd, playerUuid = targetUUID?.toString() ?: rawTarget)
            if (punishmentId == null) {
                plugin.logger.err("IP ban not applied: failed to persist punishment for $ip")
                failedIPs.add(ip)
                return@forEach
            }
            punishmentIds.add(punishmentId)
            bannedIPs.add(ip)
            if (options.mark == null) plugin.databaseHandler.addPunishmentHistory(rawTarget, ip, reason, stack.sender.name,
                "BANIP", start, normalizedEnd)
            plugin.proxyBridgeMessenger.notifyIpBan(ip, reason, normalizedEnd)
        }
        if (failedIPs.isNotEmpty()) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent(
                "error", "banip_db_error", mapOf(
                    "failed_ips" to failedIPs.joinToString(", ") { IpVisibility.displayAddress(plugin, stack.sender, it) },
                    "banned_ips" to bannedIPs.joinToString(", ") { IpVisibility.displayAddress(plugin, stack.sender, it) }.ifEmpty { "-" }
                )
            ))
            // Some addresses may already have been persisted. Do not report full success.
            return
        }
        val placeholders = mapOf(
            "player" to rawTarget,
            "operator" to stack.sender.name,
            "reason" to reason,
            "time" to formattedTime,
            "type" to "BANIP",
            "id" to when {
                punishmentIds.isEmpty() -> "?"
                punishmentIds.size == 1 -> punishmentIds.first().toString()
                else -> punishmentIds.joinToString(",")
            }
        )
        clp.logCommand(stack.sender.name, "BANIP", rawTarget, reason)

        if (targetPlayer != null) {
            val lines = plugin.messageHandler.getSmartMessage(
                "banip",
                "kick_message",
                placeholders
            )
            targetPlayer.kick(multilineComponent(lines))
        }

        PunishmentLog.issued(plugin, targetUUID, placeholders, silent, options.mark)
        PunishmentCommandUtils.sendSenderMessages(plugin, stack, "banip", "ban", placeholders, silent = silent)
        plugin.actionExecutor.executeAction("ip_banned", targetUUID?.let { actionTarget(rawTarget, it) } ?: rawTarget, placeholders, silent = silent, mark = options.mark)
        PunishmentCommandUtils.sendBroadcast(plugin, PermissionChecker.PermissionKey.SEE_BANIP, "banip", "ban", placeholders, silent = silent)

        if (isForce) plugin.logger.warning("Force by ${stack.sender.name} on $rawTarget")
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.BANIP)) return emptyList()
        val input = args.lastOrNull().orEmpty()
        if (input.startsWith("--")) return listOf("--force", "--silent", "--mark", "--mark=")
            .filter { it.startsWith(input) && it !in args.dropLast(1) }

        return when (args.size) {
            0, 1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            2 -> TimeSuggestionProvider.generateTimeSuggestions().filter { it.startsWith(input, ignoreCase = true) }
            3 -> plugin.messageHandler.getMessageStringList("banip", "reasons").filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
