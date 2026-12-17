package pl.syntaxdevteam.punisher.commands

import pl.syntaxdevteam.punisher.compatibility.bedrock.BedrockMenus

import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.entity.Player
import org.jetbrains.annotations.NotNull
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.gui.PunisherMain
import pl.syntaxdevteam.punisher.permissions.PermissionChecker

class PanelCommand(private val plugin: PunisherX) : BasicCommand {

    override fun execute(@NotNull stack: CommandSourceStack, @NotNull args: Array<String>) =
        execute(stack, args, true)

    private fun execute(stack: CommandSourceStack, args: Array<String>, forms: Boolean) {
        if (stack.sender !is Player) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "not_a_player"))
            return
        }
        if (!PermissionChecker.hasWithManage(stack.sender, PermissionChecker.PermissionKey.PANELS_COMMAND)) {
            stack.sender.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
            return
        }
        if (forms && BedrockMenus.open(plugin, stack, "panel", { execute(stack, args, false) }) { panel() }) return
        PunisherMain(plugin).open(stack.sender as Player)
    }
}