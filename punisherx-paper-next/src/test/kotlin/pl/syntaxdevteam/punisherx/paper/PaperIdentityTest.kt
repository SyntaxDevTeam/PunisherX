package pl.syntaxdevteam.punisherx.paper

import org.bukkit.configuration.file.YamlConfiguration
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.AuthoritySetting
import pl.syntaxdevteam.punisherx.core.identity.ForwardingState
import pl.syntaxdevteam.punisherx.core.identity.IdentitySettings
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaperIdentityTest {

    private fun server(paperGlobal: String?, spigot: String?) = Files.createTempDirectory("px-identity").also { root ->
        if (paperGlobal != null) {
            Files.createDirectories(root.resolve("config"))
            Files.writeString(root.resolve("config/paper-global.yml"), paperGlobal)
        }
        if (spigot != null) Files.writeString(root.resolve("spigot.yml"), spigot)
    }

    @Test
    fun `velocity or bungeecord forwarding is verified`() {
        val velocity = server("proxies:\n  velocity:\n    enabled: true\n    secret: x\n", "settings:\n  bungeecord: false\n")
        assertEquals(ForwardingState.VERIFIED, PaperIdentity.forwarding(velocity))
        val bungee = server("proxies:\n  velocity:\n    enabled: false\n", "settings:\n  bungeecord: true\n")
        assertEquals(ForwardingState.VERIFIED, PaperIdentity.forwarding(bungee))
    }

    @Test
    fun `forwarding is absent only when both files say so`() {
        assertEquals(ForwardingState.ABSENT, PaperIdentity.forwarding(server("proxies:\n  velocity:\n    enabled: false\n", "settings:\n  bungeecord: false\n")))
        assertEquals(ForwardingState.UNKNOWN, PaperIdentity.forwarding(server(null, "settings:\n  bungeecord: false\n")))
        assertEquals(ForwardingState.UNKNOWN, PaperIdentity.forwarding(server("proxies: {}\n", "settings:\n  bungeecord: false\n")))
        assertEquals(ForwardingState.UNKNOWN, PaperIdentity.forwarding(server(": not yaml [", "settings:\n  bungeecord: false\n")))
    }

    @Test
    fun `reads the identity settings with auto as default`() {
        assertEquals(IdentitySettings(AuthoritySetting.AUTO, null), PaperIdentity.settings(YamlConfiguration()).getOrThrow())
        val config = YamlConfiguration().apply {
            set("identity.authority", "trusted-proxy")
            set("identity.realm", "survival")
        }
        assertEquals(IdentitySettings(AuthoritySetting.TRUSTED_PROXY, Realm.of("survival")), PaperIdentity.settings(config).getOrThrow())
    }

    @Test
    fun `invalid identity settings are reported`() {
        assertTrue(PaperIdentity.settings(YamlConfiguration().apply { set("identity.authority", "premium") }).isFailure)
        assertTrue(PaperIdentity.settings(YamlConfiguration().apply { set("identity.realm", "Not Valid!") }).isFailure)
    }
}
