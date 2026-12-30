package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.identity.actionTarget
import pl.syntaxdevteam.punisher.identity.resolveIdentityOrNotify
import org.bukkit.Bukkit
import org.jetbrains.annotations.NotNull
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.GameMode
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.basic.JailUtils
import pl.syntaxdevteam.punisher.permissions.PermissionChecker

class JailCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) {
        val options = PunishmentCommandOptions.parse(args)
        val arguments = options.arguments
        val silent = options.silent

        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.JAIL)) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
            return
        }
        if (!options.allowMark(plugin, stack)) return
        if (arguments.isEmpty() || arguments.size < 2) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("jail", "usage"))
            return
        }

        val identifier = arguments[0]
        val identity = plugin.resolveIdentityOrNotify(identifier, stack.sender) ?: return
        val uuid = identity.uuid
        val playerName = identity.canonicalName ?: identifier
        val targetPlayer = Bukkit.getPlayer(uuid)
        val isForce = options.force

        if (targetPlayer != null && !isForce && PermissionChecker.hasWithBypass(targetPlayer, PermissionChecker.PermissionKey.BYPASS_JAIL)) {
            stack.sender.sendMessage(
                plugin.messageHandler.stringMessageToComponent("error", "bypass", mapOf("player" to playerName))
            )
            return
        }
        val (gtime, reason) = PunishmentCommandUtils.parseTimeAndReason(plugin, arguments, 1)
        if (PunishmentCommandUtils.exceedsMaxTime(plugin, stack, "jail", gtime)) return

        val punishmentType = "JAIL"
        val start = System.currentTimeMillis()
        val end: Long? = if (gtime != null) start + plugin.timeHandler.parseTime(gtime) * 1000 else null
        val previousLocation = targetPlayer?.location?.clone()
        val previousGameMode = targetPlayer?.gameMode

        val jailLocation = JailUtils.getJailLocation(plugin.config)
        if (jailLocation == null) {
            plugin.logger.debug("<red>No jail location found! Teleportation aborted.</red>")
            return
        }
        plugin.logger.debug("<yellow>Jail location: ${jailLocation}</yellow>")

        val formattedTime = plugin.timeHandler.formatTime(gtime)
        val basePlaceholders = mapOf(
            "player" to playerName,
            "operator" to stack.sender.name,
            "reason" to reason,
            "time" to formattedTime,
            "type" to punishmentType
        )

        fun finalizePunishment() {
            val punishmentId = options.persist(plugin, playerName, uuid.toString(), reason, stack.sender.name, punishmentType, start, end ?: -1)
            if (punishmentId == null) {
                if (options.mark != null && targetPlayer != null && previousLocation != null) {
                    if (previousGameMode != null) targetPlayer.gameMode = previousGameMode
                    plugin.safeTeleportService.teleportSafely(targetPlayer, previousLocation) { restored ->
                        if (!restored) plugin.logger.err("Could not restore $targetPlayer after a failed marked jail write")
                    }
                }
                stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "db_error"))
                return
            }
            if (options.mark == null) plugin.databaseHandler.addPunishmentHistory(playerName, uuid.toString(), reason, stack.sender.name, punishmentType, start, end ?: -1)
            plugin.cache.addOrUpdatePunishment(uuid, end ?: -1, previousLocation)
            val placeholders = basePlaceholders + ("id" to punishmentId.toString())

            PunishmentCommandUtils.sendTargetMessages(plugin, targetPlayer, "jail", "jail_message", placeholders, silent = silent)
            PunishmentCommandUtils.sendBroadcast(plugin, PermissionChecker.PermissionKey.SEE_JAIL, "jail", "broadcast", placeholders, silent = silent)
            PunishmentLog.issued(plugin, uuid, placeholders, silent, options.mark)
            PunishmentCommandUtils.sendSenderMessages(plugin, stack, "jail", "jail", placeholders, silent = silent)
            plugin.actionExecutor.executeAction("jailed", actionTarget(playerName, uuid), placeholders, silent = silent, mark = options.mark)
        }

        if (targetPlayer != null) {
            plugin.safeTeleportService.teleportSafely(targetPlayer, jailLocation) { success ->
                if (success) {
                    targetPlayer.gameMode = GameMode.ADVENTURE
                    plugin.logger.debug("<green>Player successfully teleported to jail.</green>")
                    plugin.logger.debug("Changing gamemode (${targetPlayer.gameMode}) and teleporting ${targetPlayer.name} to $jailLocation")
                    finalizePunishment()
                } else {
                    stack.sender.sendMessage(
                        plugin.messageHandler.stringMessageToComponent(
                            "jail",
                            "teleport_failed",
                            mapOf("player" to playerName)
                        )
                    )
                    plugin.logger.debug("<red>Failed to teleport player to jail. Command aborted.</red>")
                }
            }
        } else {
            finalizePunishment()
        }
    }

    override fun suggest(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>): List<String> {
        if (!PermissionChecker.hasWithLegacy(stack.sender, PermissionChecker.PermissionKey.JAIL)) {
            return emptyList()
        }
        val input = args.lastOrNull().orEmpty()
        if (input.startsWith("--")) return listOf("--force", "--silent", "--mark", "--mark=")
            .filter { it.startsWith(input) && it !in args.dropLast(1) }

        return when (args.size) {
            0, 1 -> plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(input, ignoreCase = true) }
            2 -> TimeSuggestionProvider.generateTimeSuggestions().filter { it.startsWith(input, ignoreCase = true) }
            3 -> plugin.messageHandler.getMessageStringList("jail", "reasons").filter { it.startsWith(input, ignoreCase = true) }
            else -> emptyList()
        }
    }
}
