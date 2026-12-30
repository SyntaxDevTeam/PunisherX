package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.resolveIdentityOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.PermissionChecker
import java.util.UUID

class ClearAllCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if (PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.CLEAR_ALL)) {
            if (arguments.isNotEmpty()) {
                val identifier = arguments[0]
                val identity = plugin.resolveIdentityOrNotify(identifier, stack.sender) ?: return
                val uuid = identity.uuid.toString()
                val player = identity.canonicalName ?: identifier
                val punishments = plugin.databaseHandler.getPunishments(uuid)
                if (punishments.isNotEmpty()) {
                    punishments.forEach { punishment ->
                        if (punishment.type == "MUTE" || punishment.type == "BAN" || punishment.type == "WARN") {
                            plugin.databaseHandler.removePunishment(uuid, punishment.type, true)
                        }
                    }
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent(
                        "clear", if (silent) "silent_success" else "clearall", mapOf("player" to player)))
                    if (!silent) {
                        val targetPlayer = Bukkit.getPlayer(UUID.fromString(uuid))
                        val getMessage = plugin.messageHandler.stringMessageToComponent("clear", "clear_message")
                        targetPlayer?.sendMessage(getMessage)
                    }
                    PunishmentLog.reversed(plugin, player, uuid, "cleared of all punishments", stack.sender.name)
                } else {
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "player_not_found", mapOf("player" to player)))
                }
            } else {
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("clear", "usage"))
            }
        } else {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
        }
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.CLEAR_ALL)) {
            return emptyList()
        }
        val input = args.lastOrNull().orEmpty()
        return when (args.size) {
            0, 1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
