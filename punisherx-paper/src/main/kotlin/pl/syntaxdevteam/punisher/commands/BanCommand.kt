package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.actionTarget
import pl.syntaxdevteam.punisher.identity.resolveIdentityOrNotify
import io.papermc.paper.ban.BanListType
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.bukkit.ban.ProfileBanList
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.PermissionChecker
import java.util.*

class BanCommand(private var plugin: PunisherX) : BasicCommand {
    private val clp = plugin.commandLoggerPlugin

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent
        if (PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.BAN)) {
            if (!options.allowMark(plugin, stack)) return
            if (arguments.isNotEmpty()) {
                if (arguments.size < 2) {
                    stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("ban", "usage"))
                } else {
                    val identifier = arguments[0]
                    val identity = plugin.resolveIdentityOrNotify(identifier, stack.sender) ?: return
                    val uuid = identity.uuid
                    val player = identity.canonicalName ?: identifier
                    val targetPlayer = Bukkit.getPlayer(uuid)
                    val isForce = options.force
                    if (targetPlayer != null) {
                        if (!isForce && PermissionChecker.hasWithLegacy(targetPlayer, PermissionChecker.PermissionKey.BYPASS_BAN)) {
                            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "bypass", mapOf("player" to player)))
                            return
                        }
                    }
                    val (gtime, reason) = PunishmentCommandUtils.parseTimeAndReason(plugin, arguments, 1)
                    if (PunishmentCommandUtils.exceedsMaxTime(plugin, stack, "ban", gtime)) return

                    val punishmentType = "BAN"
                    val start = System.currentTimeMillis()
                    val end: Long? = if (gtime != null) (System.currentTimeMillis() + plugin.timeHandler.parseTime(gtime) * 1000) else null
                    val normalizedEnd = end ?: -1

                    val punishmentId = options.persist(plugin, player, uuid.toString(), reason, stack.sender.name, punishmentType, start, normalizedEnd)
                    if (punishmentId == null && options.mark != null) {
                        stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "db_error"))
                        return
                    }
                    if (punishmentId == null) {
                        plugin.logger.err("Failed to add ban to database for player $player. Using fallback method.")
                        stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "db_error"))
                        // The fallback only needs the UUID for a profile ban. Supplying a name
                        // may cause Paper to resolve profile properties via Mojang.
                        val playerProfile = Bukkit.createProfile(uuid)
                        val banList: ProfileBanList = Bukkit.getBanList(BanListType.PROFILE)
                        val banEndDate = if (gtime != null) Date(System.currentTimeMillis() + plugin.timeHandler.parseTime(gtime) * 1000) else null
                        banList.addBan(playerProfile, reason, banEndDate, stack.sender.name)
                    }
                    clp.logCommand(stack.sender.name, punishmentType, player, reason)
                    if (options.mark == null) plugin.databaseHandler.addPunishmentHistory(player, uuid.toString(), reason, stack.sender.name, punishmentType, start, normalizedEnd)
                    plugin.proxyBridgeMessenger.notifyBan(uuid, reason, normalizedEnd)

                    val formattedTime = plugin.timeHandler.formatTime(gtime)
                    val placeholders = PunishmentCommandUtils.buildPlaceholders(
                        player = player,
                        operator = stack.sender.name,
                        reason = reason,
                        time = formattedTime,
                        type = punishmentType,
                        extra = mapOf("id" to (punishmentId?.toString() ?: "?"))
                    )

                    PunishmentCommandUtils.sendKickMessage(plugin, targetPlayer, "ban", "kick_message", placeholders)
                    PunishmentLog.issued(plugin, uuid, placeholders, silent, options.mark)
                    PunishmentCommandUtils.sendSenderMessages(plugin, stack, "ban", "ban", placeholders, silent = silent)
                    plugin.actionExecutor.executeAction("banned", actionTarget(player, uuid), placeholders, silent = silent, mark = options.mark)
                    PunishmentCommandUtils.sendBroadcast(plugin, PermissionChecker.PermissionKey.SEE_BAN, "ban", "broadcast", placeholders, silent = silent)
                    if (isForce) {
                        plugin.logger.warning("Force-banned by ${stack.sender.name} on $player")
                    }

                }
            } else {
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("ban", "usage"))
            }
        } else {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
        }
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.BAN)) {
            return emptyList()
        }
        val input = args.lastOrNull().orEmpty()
        if (input.startsWith("--")) return listOf("--force", "--silent", "--mark", "--mark=")
            .filter { it.startsWith(input) && it !in args.dropLast(1) }

        return when (args.size) {
            0, 1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            2 -> TimeSuggestionProvider.generateTimeSuggestions().filter { it.startsWith(input, ignoreCase = true) }
            3 -> plugin.messageHandler.getMessageStringList("ban", "reasons").filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
