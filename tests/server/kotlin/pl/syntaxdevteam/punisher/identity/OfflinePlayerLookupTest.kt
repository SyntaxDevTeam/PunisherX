package pl.syntaxdevteam.punisher.identity

import org.bukkit.OfflinePlayer
import org.bukkit.Server
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import pl.syntaxdevteam.punisher.players.PlayerIPManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class OfflinePlayerLookupTest {
    @Test
    fun `observed join remains usable after disconnect before the database write`() {
        val uuid = UUID.randomUUID()
        val directory = PlayerIdentityDirectory(IdentitySettings.create("network", "offline", false))
        val old = directory.observe(uuid, "OldName")
        val current = directory.observe(uuid, "NewName")
        directory.left(uuid)
        directory.persisted(old)

        val findRecorded: (String) -> List<PlayerIdentity> = { name ->
            if (name == "oldname") listOf(old) else emptyList()
        }
        assertEquals(IdentityResolution.Resolved(current), directory.resolveKnown("NewName", findRecorded, { emptySet() }, { false }))
        assertEquals(IdentityResolution.NotFound, directory.resolveKnown("OldName", findRecorded, { setOf(uuid) }, { true }))
    }

    @Test
    fun `prior join cache resolves without world data but a cache-only server profile is ignored`() {
        val server = mock<Server>()
        val joinedUuid = UUID.randomUUID()
        val cachedOnlyUuid = UUID.randomUUID()
        val joined = mock<OfflinePlayer>()
        val cachedOnly = mock<OfflinePlayer>()
        whenever(cachedOnly.uniqueId).thenReturn(cachedOnlyUuid)
        whenever(cachedOnly.name).thenReturn("CachedOnly")
        whenever(server.offlinePlayers).thenReturn(arrayOf(cachedOnly))
        whenever(server.getOfflinePlayer(joinedUuid)).thenReturn(joined)
        whenever(server.getOfflinePlayer(cachedOnlyUuid)).thenReturn(cachedOnly)
        val lookup = LegacyPlayerNames(server) {
            listOf(PlayerIPManager.PlayerInfo("Joined", joinedUuid.toString(), "", "", ""))
        }
        assertEquals(setOf(joinedUuid), lookup.find("joined"))
        assertEquals(emptySet(), lookup.find("cachedonly"))
    }
}
