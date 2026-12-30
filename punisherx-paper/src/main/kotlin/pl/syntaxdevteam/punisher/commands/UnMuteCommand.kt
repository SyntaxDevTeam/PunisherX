package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.resolveIdentityOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.PermissionChecker
import java.util.UUID

import pl.syntaxdevteam.punisher.hooks.DiscordSrvNotifications

class UnMuteCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if (PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.UNMUTE)) {
            if (arguments.isNotEmpty()) {
                val identifier = arguments[0]
                val identity = plugin.resolveIdentityOrNotify(identifier, stack.sender) ?: return
                val uuid = identity.uuid.toString()
                val player = identity.canonicalName ?: identifier
                val punishments = plugin.databaseHandler.getPunishments(uuid)
                if (punishments.any { it.type == "MUTE" }) {
                    var removed = false
                    punishments.forEach { punishment ->
                        if (punishment.type == "MUTE") {
                            removed = plugin.databaseHandler.removePunishment(uuid, punishment.type) || removed
                        }
                    }
                    val placeholders = mapOf("player" to player, "operator" to stack.sender.name)
                    PunishmentCommandUtils.sendSenderMessages(plugin, stack, "unmute", "unmute", placeholders, silent = silent)
                    PunishmentCommandUtils.sendTargetMessages(plugin, Bukkit.getPlayer(UUID.fromString(uuid)), "unmute", "unmute_message", placeholders, silent = silent)
                    if (removed) DiscordSrvNotifications.publish(plugin, "unmute", placeholders, silent)
                    if (removed) PunishmentLog.reversed(plugin, player, uuid, "unmuted", stack.sender.name)
                } else {
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "player_not_found", mapOf("player" to player, "operator" to stack.sender.name)))
                }
            } else {
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("unmute", "usage"))
            }
        } else {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
        }
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.UNMUTE)) {
            return emptyList()
        }
        val input = args.lastOrNull().orEmpty()
        return when (args.size) {
            1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
