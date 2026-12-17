package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.compatibility.bedrock.BedrockMenus

import pl.syntaxdevteam.punisher.identity.resolvePlayerUuidOrNotify
import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.compatibility.VersionCompatibility
import pl.syntaxdevteam.punisher.compatibility.PaperModernFeatures
import pl.syntaxdevteam.punisher.gui.report.ReportReasonGUI
import pl.syntaxdevteam.punisher.gui.report.ReportSelectorGUI
import java.util.UUID
import pl.syntaxdevteam.punisher.books.ReportBookService

class ReportCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(stack: CommandSourceStack, args: Array<String>) =
        execute(stack, args, true)

    private fun execute(stack: CommandSourceStack, args: Array<String>, forms: Boolean) {
        val sender = stack.sender
        val mH = plugin.messageHandler

        if (sender !is Player) {
            sender.sendMessage(mH.stringMessageToComponent("error", "console"))
            return
        }

        if (!plugin.databaseHandler.isReady()) {
            sender.sendMessage(mH.stringMessageToComponent("error", "db_not_ready"))
            return
        }
        if (plugin.reportService.hasReachedOpenReportLimit(sender)) {
            val limit = plugin.config.getInt("reports.max-open-per-reporter", 3).coerceAtLeast(1)
            sender.sendMessage(mH.stringMessageToComponent("reports", "report-limit-reached", mapOf("limit" to limit.toString())))
            return
        }

        val target = args.firstOrNull()?.let { identifier ->
            val uuid = plugin.resolvePlayerUuidOrNotify(identifier, sender) ?: return
            Bukkit.getOfflinePlayer(uuid)
        }
        if (args.isNotEmpty() && target == null) {
            sender.sendMessage(
                mH.stringMessageToComponent(
                    "error",
                    "player_not_found",
                    mapOf("player" to args[0])
                )
            )
            return
        }
        if (target?.uniqueId == sender.uniqueId) {
            sender.sendMessage(mH.stringMessageToComponent("reports", "cannot-report-self"))
            return
        }

        if (target != null && args.size > 1) {
            plugin.reportService.submitAndNotify(sender, target, args.drop(1).joinToString(" "))
            return
        }

        if (forms && BedrockMenus.open(plugin, stack, "reports", { execute(stack, args, false) }) { report(target?.uniqueId) }) return
        val bedrock = plugin.isBedrock(sender)
        if (!bedrock && plugin.config.getString("reports.player-interface", "AUTO").equals("BOOK", true)) {
            ReportBookService(plugin).openReport(sender, target)
            return
        }

        val mode = plugin.config.getString("reports.player-interface", "AUTO")
        val useDialogs = !bedrock && !mode.equals("GUI", true) && (mode.equals("DIALOG", true) || plugin.config.getBoolean("reports.use-dialogs", true)) &&
            plugin.versionCompatibility.supports(VersionCompatibility.CompatibilityFlag.DIALOGS)
        if (useDialogs) {
            val opened = runCatching { PaperModernFeatures.load(plugin).openReport(sender, target) }
                .onFailure {
                    plugin.logger.warning("Could not open report dialog, using inventory GUI: ${it.message}")
                }
                .getOrDefault(false)
            if (opened) return
        }

        if (target == null) {
            ReportSelectorGUI(plugin).open(sender)
        } else {
            ReportReasonGUI(plugin).open(sender, target)
        }
    }

    override fun suggest(stack: CommandSourceStack, args: Array<String>): List<String> {
        val sender = stack.sender as? Player ?: return emptyList()
        if (args.size > 1) return emptyList()
        val input = args.lastOrNull().orEmpty()
        return plugin.server.onlinePlayers
            .asSequence()
            .filter { it.uniqueId != sender.uniqueId }
            .map { it.name }
            .filter { it.startsWith(input, ignoreCase = true) }
            .sorted()
            .toList()
    }

}
