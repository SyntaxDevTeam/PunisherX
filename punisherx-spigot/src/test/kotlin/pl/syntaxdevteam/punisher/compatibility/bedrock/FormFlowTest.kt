package pl.syntaxdevteam.punisher.compatibility.bedrock

import pl.syntaxdevteam.punisher.commands.CommandSourceStack
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.mockito.kotlin.*
import pl.syntaxdevteam.punisher.PunisherX
import java.util.UUID
import kotlin.test.*

class FormFlowTest {
    @Test fun `old responses cannot invalidate newer screens or repeat mutations`() {
        val sessions = FormSessions()
        val id = UUID.randomUUID()
        val old = sessions.begin(id)
        val current = sessions.begin(id)
        assertFalse(sessions.consume(id, old))
        assertTrue(sessions.consume(id, current))
        assertFalse(sessions.consume(id, current))
        val beforeQuit = sessions.begin(id)
        sessions.close(id)
        assertFalse(sessions.consume(id, beforeQuit))
    }

    @Test fun `provider error falls through to second provider then to normal UI`() {
        val id = UUID.randomUUID()
        val form = NativeForm.Menu("Panel", "", listOf("Open")) {}
        val broken = FormSender { _, _, _ -> throw NoSuchMethodException() }
        val working = FormSender { target, screen, _ -> target == id && screen === form }
        assertTrue(BedrockIntegration(senders = listOf(broken, working)).send(id, form) {})
        assertFalse(BedrockIntegration(senders = listOf(broken)).send(id, form) {})
        assertFalse(BedrockIntegration().send(id, form) {})
    }

    @Test fun `report input waits for confirmation and stale replies are ignored`() {
        val plugin = mock<PunisherX>()
        val player = mock<Player>()
        val stack = mock<CommandSourceStack>()
        whenever(stack.sender).thenReturn(player)
        val id = UUID.randomUUID()
        val target = UUID.randomUUID()
        whenever(player.uniqueId).thenReturn(id)
        whenever(player.isOnline).thenReturn(true)
        whenever(plugin.isEnabled).thenReturn(true)
        whenever(plugin.server).thenReturn(mock())
        whenever(plugin.server.getPlayer(id)).thenReturn(player)
        whenever(plugin.server.getOfflinePlayer(target)).thenReturn(mock())
        whenever(plugin.server.getOfflinePlayer(target).name).thenReturn(".Alex")
        whenever(plugin.config).thenReturn(YamlConfiguration())
        whenever(plugin.messageHandler).thenReturn(mock())
        whenever(plugin.messageHandler.stringMessageToStringNoPrefix(any(), any(), any<Map<String,String>>())).thenReturn("OK")
        whenever(plugin.schedulerAdapter).thenReturn(mock())
        val scheduler = plugin.schedulerAdapter
        doAnswer { it.getArgument<Runnable>(1).run(); null }.whenever(scheduler).runForPlayer(any(), any())
        var fallback = 0
        val screens = mutableListOf<Pair<NativeForm, (Runnable?) -> Unit>>()
        val sender = FormSender { _, form, callback -> screens.add(form to callback) }
        whenever(plugin.bedrock).thenReturn(BedrockIntegration(senders = listOf(sender)))
        fun open() = BedrockMenus.open(plugin, stack, "reports", { fallback++ }) { report(target) }
        assertFalse(open())
        whenever(plugin.isBedrock(player)).thenReturn(true)
        plugin.config.set("integration.bedrock.forms.reports", false)
        assertFalse(open())
        plugin.config.set("integration.bedrock.forms.reports", true)
        assertTrue(open())
        val (input, reply) = screens.single()
        val submit = Runnable { (input as NativeForm.Input).submit(listOf("test reason")) }
        reply(submit)
        reply(submit)
        assertEquals(2, screens.size)
        val confirmation = screens.last().first as NativeForm.Confirm
        assertTrue(target.toString() in confirmation.body)
        val response = screens.last().second
        response(null)
        response(Runnable { fail("cancelled form") })
        assertEquals(0, fallback)
        whenever(plugin.bedrock).thenReturn(BedrockIntegration())
        assertTrue(open())
        assertEquals(1, fallback)
    }

    @Test fun `revoking panel permission during confirmation prevents a ban`() {
        val plugin = mock<PunisherX>()
        val player = mock<Player>()
        val stack = mock<CommandSourceStack>()
        whenever(stack.sender).thenReturn(player)
        val id = UUID.randomUUID()
        val target = UUID.randomUUID()
        whenever(player.uniqueId).thenReturn(id)
        whenever(player.isOnline).thenReturn(true)
        whenever(plugin.isEnabled).thenReturn(true)
        whenever(plugin.server).thenReturn(mock())
        whenever(plugin.server.getPlayer(id)).thenReturn(player)
        whenever(plugin.server.getOfflinePlayer(target)).thenReturn(mock())
        whenever(plugin.server.getOfflinePlayer(target).name).thenReturn(".Alex")
        whenever(plugin.config).thenReturn(YamlConfiguration())
        whenever(plugin.messageHandler).thenReturn(mock())
        whenever(plugin.messageHandler.stringMessageToStringNoPrefix(any(), any(), any<Map<String,String>>())).thenReturn("OK")
        whenever(plugin.schedulerAdapter).thenReturn(mock())
        val scheduler = plugin.schedulerAdapter
        doAnswer { it.getArgument<Runnable>(1).run(); null }.whenever(scheduler).runForPlayer(any(), any())
        var fallback = 0
        val screens = mutableListOf<Pair<NativeForm, (Runnable?) -> Unit>>()
        val sender = FormSender { _, form, callback -> screens.add(form to callback) }
        whenever(plugin.bedrock).thenReturn(BedrockIntegration(senders = listOf(sender)))
        val victim = mock<Player>()
        whenever(victim.name).thenReturn(".Alex")
        whenever(victim.uniqueId).thenReturn(target)
        whenever(plugin.server.onlinePlayers).thenReturn(listOf(victim))
        whenever(player.canSee(victim)).thenReturn(true)
        whenever(player.isOp).thenReturn(true)
        whenever(player.spigot()).thenReturn(mock())
        whenever(plugin.isBedrock(player)).thenReturn(true)
        whenever(plugin.timeHandler).thenReturn(mock())
        whenever(plugin.timeHandler.parseTime("30m")).thenReturn(1800L)
        whenever(plugin.messageHandler.stringMessageToComponent(any(), any(), any<Map<String,String>>()))
            .thenReturn(net.kyori.adventure.text.Component.text("denied"))
        assertTrue(BedrockMenus.open(plugin, stack, "panel", { fallback++ }) { panel() })
        fun selectFirst() {
            val (screen, respond) = screens.last()
            respond(Runnable { (screen as NativeForm.Menu).select(0) })
        }
        selectFirst()
        selectFirst()
        selectFirst()
        val (input, response) = screens.last()
        response(Runnable { (input as NativeForm.Input).submit(listOf("30m", "Spam")) })
        val (confirmation, confirm) = screens.last()
        assertTrue(target.toString() in (confirmation as NativeForm.Confirm).body)
        whenever(player.isOp).thenReturn(false)
        confirm(Runnable { confirmation.accept() })
        verify(plugin, never()).resolvePlayerIdentity(any())
        verify(plugin.messageHandler).stringMessageToComponent(eq("error"), eq("no_permission"), any<Map<String,String>>())
        assertEquals(0, fallback)
    }
}
