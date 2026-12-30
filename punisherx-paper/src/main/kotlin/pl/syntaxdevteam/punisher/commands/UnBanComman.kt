package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.*
import pl.syntaxdevteam.punisher.identity.resolvePlayerUuidOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.PermissionChecker

class UnBanCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.UNBAN)) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
            return
        }

        if (arguments.isEmpty()) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("unban", "usage"))
            return
        }

        val identifier = arguments[0]

        val target = plugin.resolveModerationTarget(identifier, stack.sender) ?: return
        if (target is ModerationTarget.IpTarget) {
            if (!unbanIP(stack, target.address, silent)) {
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "ip_not_found", mapOf("ip" to target.address)))
            }
            return
        }
        val account = target as ModerationTarget.PlayerTarget
        val uuid = account.uuid.toString()
        val playerOrIpOrUUID = account.name

        plugin.logger.debug("UUID for player $playerOrIpOrUUID: [$uuid]")

        if (unbanPlayer(stack, playerOrIpOrUUID, uuid, silent)) {
            return
        }

        val ips = plugin.playerIPManager.getPlayerIPsByUUID(uuid)
        plugin.logger.debug("Assigned IPs for player $playerOrIpOrUUID: $ips")

        val anyUnbanned = ips.map { ip -> unbanIP(stack, ip, silent) }.any { it }
        if (!anyUnbanned) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "player_not_punished", mapOf("player" to playerOrIpOrUUID, "operator" to stack.sender.name)))
        }
    }

    private fun unbanPlayer(stack: CommandSourceStack, playerName: String, uuid: String, silent: Boolean): Boolean {
        val punishments = plugin.databaseHandler.getPunishments(uuid)

        if (punishments.isEmpty()) {
            plugin.logger.debug("Player $playerName ($uuid) has no ban")
            return false
        }

        var unbanned = false
        punishments.forEach { punishment ->
            if (punishment.type == "BAN") {
                plugin.commandLoggerPlugin.logCommand(stack.sender.name, "UNBAN", playerName, "")
                if (!plugin.databaseHandler.removePunishment(uuid, punishment.type, removeAll = false)) return@forEach
                PunishmentLog.reversed(plugin, playerName, uuid, "unbanned", stack.sender.name)
                unbanned = true
            }
        }

        if (unbanned) {
            PunishmentCommandUtils.sendSenderMessages(
                plugin, stack, "unban", "unban",
                mapOf("player" to playerName, "operator" to stack.sender.name), silent = silent
            )
            if (!silent) broadcastUnban(playerName, stack.sender.name)
        }

        return unbanned
    }

    private fun unbanIP(stack: CommandSourceStack, ip: String, silent: Boolean): Boolean {
        val punishments = plugin.databaseHandler.getPunishmentsByIP(ip)

        if (punishments.isEmpty()) {
            plugin.logger.debug("No punishments found for IP $ip")
            return false
        }

        var unbanned = false
        punishments.forEach { punishment ->
            if (punishment.type == "BANIP") {
                plugin.commandLoggerPlugin.logCommand(stack.sender.name, "UNBAN (IP)", ip, "")
                if (!plugin.databaseHandler.removePunishment(ip, punishment.type)) return@forEach
                PunishmentLog.reversed(plugin, ip, null, "unbanned", stack.sender.name)
                unbanned = true
            }
        }

        if (unbanned) {
            PunishmentCommandUtils.sendSenderMessages(
                plugin, stack, "unban", "unban",
                mapOf("player" to ip, "operator" to stack.sender.name), silent = silent
            )
            if (!silent) broadcastUnban(ip, stack.sender.name)
        }

        return unbanned
    }

    private fun broadcastUnban(playerOrIp: String, commandSenderName: String) {
        PunishmentCommandUtils.sendBroadcast(plugin, PermissionChecker.PermissionKey.SEE_UNBAN,
            "unban", "unban", mapOf("player" to playerOrIp, "operator" to commandSenderName))
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        val input = args.lastOrNull().orEmpty()
        return if (PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.UNBAN) && args.size == 1) {
            plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
        } else {
            emptyList()
        }
    }
}
