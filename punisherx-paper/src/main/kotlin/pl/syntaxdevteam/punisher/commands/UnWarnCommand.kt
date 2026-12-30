package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.resolveIdentityOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.PermissionChecker

import pl.syntaxdevteam.punisher.hooks.DiscordSrvNotifications

class UnWarnCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if (PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.UNWARN)) {
            if (arguments.isNotEmpty()) {
                val identifier = arguments[0]
                val identity = plugin.resolveIdentityOrNotify(identifier, stack.sender) ?: return
                val uuid = identity.uuid.toString()
                val player = identity.canonicalName ?: identifier
                val punishments = plugin.databaseHandler.getPunishments(uuid)
                val warnPunishments = punishments.filter { it.type == "WARN" }
                if (warnPunishments.isNotEmpty()) {
                    val removed = plugin.databaseHandler.removePunishment(uuid, "WARN")
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("unwarn", if (silent) "silent_success" else "unwarn", mapOf("player" to player, "operator" to stack.sender.name)))
                    if (removed) DiscordSrvNotifications.publish(plugin, "unwarn", mapOf("player" to player, "operator" to stack.sender.name), silent)
                    if (removed) PunishmentLog.reversed(plugin, player, uuid, "unwarned", stack.sender.name)
                } else {
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "player_not_found", mapOf("player" to player, "operator" to stack.sender.name)))
                }
            } else {
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("unwarn", "usage"))
            }
        } else {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
        }
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.UNWARN)) {
            return emptyList()
        }
        val input = args.lastOrNull().orEmpty()
        return when (args.size) {
            1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
