package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.actionTarget
import pl.syntaxdevteam.punisher.identity.resolveIdentityOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.PermissionChecker
import java.util.UUID

class MuteCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if(PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.MUTE)) {
            if (!options.allowMark(plugin, stack)) return
            if (arguments.isNotEmpty()) {
                if (arguments.size < 2) {
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("mute", "usage"))
                } else {
                    val identifier = arguments[0]
                    val identity = plugin.resolveIdentityOrNotify(identifier, stack.sender) ?: return
                    val uuid = identity.uuid.toString()
                    val player = identity.canonicalName ?: identifier
                    val targetPlayer = Bukkit.getPlayer(UUID.fromString(uuid))
                    val isForce = options.force
                    if (targetPlayer != null) {
                        if (!isForce && PermissionChecker.hasWithBypass(targetPlayer, PermissionChecker.PermissionKey.BYPASS_MUTE)) {
                            stack.sender.sendMessage(
                                plugin.messageHandler.stringMessageToComponent(
                                    "error",
                                    "bypass",
                                    mapOf("player" to player)
                                )
                            )
                            return
                        }
                    }

                    val (gtime, reason) = PunishmentCommandUtils.parseTimeAndReason(plugin, arguments, 1)
                    if (PunishmentCommandUtils.exceedsMaxTime(plugin, stack, "mute", gtime)) return

                    val punishmentType = "MUTE"
                    val start = System.currentTimeMillis()
                    val end: Long? = if (gtime != null) (System.currentTimeMillis() + plugin.timeHandler.parseTime(gtime) * 1000) else null

                    val punishmentId = options.persist(plugin, player, uuid, reason, stack.sender.name, punishmentType, start, end ?: -1)
                    if (punishmentId == null) {
                        stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "db_error"))
                        return
                    }
                    if (options.mark == null) plugin.databaseHandler.addPunishmentHistory(player, uuid, reason, stack.sender.name, punishmentType, start, end ?: -1)

                    val formattedTime = plugin.timeHandler.formatTime(gtime)
                    val placeholders = PunishmentCommandUtils.buildPlaceholders(
                        player = player,
                        operator = stack.sender.name,
                        reason = reason,
                        time = formattedTime,
                        type = punishmentType,
                        extra = mapOf("id" to punishmentId.toString())
                    )
                    PunishmentLog.issued(plugin, uuid, placeholders, silent, options.mark)
                    PunishmentCommandUtils.sendSenderMessages(plugin, stack, "mute", "mute", placeholders, silent = silent)
                    plugin.actionExecutor.executeAction("muted", actionTarget(player, identity.uuid), placeholders, silent = silent, mark = options.mark)
                    PunishmentCommandUtils.sendTargetMessages(plugin, targetPlayer, "mute", "mute_message", placeholders, silent = silent)
                    PunishmentCommandUtils.sendBroadcast(plugin, PermissionChecker.PermissionKey.SEE_MUTE, "mute", "broadcast", placeholders, silent = silent)
                }
            } else {
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("mute", "usage"))
            }
        } else {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
        }
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.MUTE)) {
            return emptyList()
        }
        val input = args.lastOrNull().orEmpty()
        if (input.startsWith("--")) return listOf("--force", "--silent", "--mark", "--mark=")
            .filter { it.startsWith(input) && it !in args.dropLast(1) }

        return when (args.size) {
            0, 1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            2 -> TimeSuggestionProvider.generateTimeSuggestions().filter { it.startsWith(input, ignoreCase = true) }
            3 -> plugin.messageHandler.getMessageStringList("mute", "reasons").filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
