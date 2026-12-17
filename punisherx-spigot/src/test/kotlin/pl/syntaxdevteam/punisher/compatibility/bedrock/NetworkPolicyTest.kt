package pl.syntaxdevteam.punisher.compatibility.bedrock

import org.bukkit.configuration.file.YamlConfiguration
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.databases.PunishmentData
import org.mockito.kotlin.*
import java.util.UUID
import kotlin.test.*

class NetworkPolicyTest {
    data class PairRecord(val javaUniqueId: UUID, val bedrockId: UUID)
    data class Session(val correctUniqueId: UUID, val javaUniqueId: UUID, val linkedPlayer: PairRecord?) {
        fun isLinked() = linkedPlayer != null
    }
    class Api {
        companion object {
            val current = Api()
            @JvmStatic fun getInstance() = current
        }
        var session: Session? = null
        fun getPlayer(@Suppress("UNUSED_PARAMETER") id: UUID) = session
    }

    private val java = UUID.randomUUID()
    private val bedrock = UUID.fromString("00000000-0000-0000-0009-01f18deaad35")
    private fun row(id: UUID, type: String, end: Long = -1) =
        PunishmentData(1, id.toString(), type, "test", 0, end, "Player", "Staff", "network")

    @Test fun `only the current consistent Floodgate pair is authoritative`() {
        val lookup = FloodgateLinks(Api::class.java) { true }
        val pair = PairRecord(java, bedrock)
        Api.current.session = Session(java, bedrock, pair)
        assertEquals(bedrock, lookup.originalId(java))
        assertNull(lookup.originalId(UUID.randomUUID()))
        assertNull(FloodgateLinks(Api::class.java) { false }.originalId(java))
        Api.current.session = Session(java, UUID.randomUUID(), pair)
        assertNull(lookup.originalId(java))
        Api.current.session = Session(java, bedrock, pair.copy(javaUniqueId = UUID.randomUUID()))
        assertNull(lookup.originalId(java))
        Api.current.session = Session(bedrock, bedrock, null)
        assertNull(lookup.originalId(java))
        assertNull(lookup.originalId(bedrock))
        Api.current.session = null
        assertNull(lookup.originalId(java))
    }

    @Test fun `restrictions disappear after unlink or undo without changing native punishments`() {
        val plugin = mock<PunisherX>()
        val own = row(java, "WARN")
        val ban = row(bedrock, "BAN")
        val mute = row(bedrock, "MUTE", System.currentTimeMillis() + 60000)
        var linked = true
        val links = LinkedAccounts(lookup = { if (linked) bedrock else null })
        whenever(plugin.bedrock).thenReturn(BedrockIntegration(links = links))
        whenever(plugin.databaseHandler).thenReturn(mock())
        val db = plugin.databaseHandler
        whenever(db.getPunishments(java.toString())).thenReturn(listOf(own))
        whenever(db.getPunishments(bedrock.toString())).thenReturn(listOf(ban, mute, row(bedrock, "MUTE", 1),
            ban.copy(start = Long.MAX_VALUE),
            row(bedrock, "JAIL"), row(bedrock, "BANIP"), row(UUID.randomUUID(), "BAN")))
        assertEquals(listOf(own, ban), plugin.enforcedPunishments(java, "BAN"))
        assertEquals(listOf(own, mute), plugin.enforcedPunishments(java, "MUTE"))
        assertEquals(listOf(own), plugin.enforcedPunishments(java, "JAIL"))
        linked = false
        assertEquals(listOf(own), plugin.enforcedPunishments(java, "BAN"))
        linked = true
        whenever(db.getPunishments(bedrock.toString())).thenReturn(emptyList())
        assertEquals(listOf(own), plugin.enforcedPunishments(java, "BAN"))
        verify(db, times(5)).getPunishments(java.toString())
        verify(db, times(3)).getPunishments(bedrock.toString())
        verifyNoMoreInteractions(db)
    }

    @Test fun `no provider or API failure never triggers a guessed UUID lookup`() {
        var warnings = 0
        val failing = LinkedAccounts({ error("unavailable") }, { warnings++ })
        for (links in listOf(LinkedAccounts(), failing, failing)) {
            assertTrue(links.restrictions(java, "BAN") { fail("unexpected database lookup") }.isEmpty())
        }
        assertEquals(1, warnings)
    }

    @Test fun `shared IP warning counts distinct active players without publishing or excluding NAT addresses`() {
        val warnings = mutableListOf<String>()
        val policy = ProxyAddresses(threshold = 2, warning = { warnings.add(it) })
        policy.join(java, "2001:db8::1")
        policy.join(java, "2001:db8::1")
        policy.leave(java)
        policy.join(bedrock, "2001:db8::1")
        assertTrue(warnings.isEmpty())
        policy.join(java, "2001:0db8:0:0:0:0:0:1")
        policy.join(UUID.randomUUID(), "2001:db8::1")
        assertEquals(1, warnings.size)
        assertFalse(warnings.single().contains("2001"))
        assertFalse(policy.excluded("2001:db8::1"))
    }

    @Test fun `proxy exclusions accept only configured literal addresses and survive disabled diagnostics`() {
        val config = YamlConfiguration()
        val path = "integration.bedrock.proxy"
        config.set("$path.warn-about-shared-ip", false)
        config.set("$path.infrastructure-addresses", listOf("127.0.0.1", "2001:db8::1", "proxy.invalid"))
        var warnings = 0
        val policy = ProxyAddresses.load(config) { warnings++ }
        repeat(10) { policy.join(UUID.randomUUID(), "127.0.0.1") }
        assertEquals(1, warnings)
        assertTrue(policy.excluded("127.0.0.1"))
        assertTrue(policy.excluded("2001:0db8:0:0:0:0:0:1"))
        assertFalse(policy.excluded("127.0.0.2"))
        assertFalse(policy.excluded("proxy.invalid"))
    }
}
