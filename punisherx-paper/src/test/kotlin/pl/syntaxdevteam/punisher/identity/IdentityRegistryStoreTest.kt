package pl.syntaxdevteam.punisher.identity

import java.sql.DriverManager
import java.util.UUID
import kotlin.test.*
import java.sql.Connection

class IdentityRegistryStoreTest {
    private fun database(block: (Connection) -> Unit) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { c ->
            c.createStatement().use { s ->
                s.execute("CREATE TABLE punisherx_identity_migrations (source_uuid TEXT, state TEXT)")
                s.execute("CREATE TABLE player_identity_domain (id INTEGER PRIMARY KEY, domain TEXT NOT NULL)")
                s.execute("CREATE TABLE player_identities (realm_id TEXT, player_uuid TEXT, canonical_name TEXT, normalized_name TEXT, authority TEXT, last_confirmed_at BIGINT, version BIGINT, PRIMARY KEY(realm_id, player_uuid))")
                s.execute("CREATE TABLE bridge_events (id INTEGER PRIMARY KEY, target TEXT, action TEXT, processed INTEGER)")
                s.execute("CREATE TABLE punishments (id INTEGER PRIMARY KEY, uuid TEXT, punishmentType TEXT)")
            }
            block(c)
        }
    }
    @Test fun `offline UUID restores a confirmed name only in its original realm before migration`() = database { c ->
        val directory = PlayerIdentityDirectory(IdentitySettings.create("network", "trusted-proxy", false))
        val uuid = UUID.randomUUID()
        fun byUuid() = (directory.resolveKnown(uuid.toString(), { error("name lookup") },
            { error("legacy lookup") }, { false }, { IdentityRegistryStore.findName(c, "network", it) })
            as IdentityResolution.Resolved).identity
        for ((index, name) in listOf("@Steve", "BE.Steve", ".Two Words", ".1234567890123456").withIndex()) {
            val observed = directory.observe(uuid, name)
            assertEquals(observed, (directory.resolve(name) as IdentityResolution.Resolved).identity)
            directory.left(uuid)
            assertEquals(name, byUuid().canonicalName)
            IdentityRegistryStore.record(c, observed, index.toLong() + 1)
            directory.persisted(observed)
            assertEquals(name, byUuid().canonicalName)
            assertNull(IdentityRegistryStore.findName(c, "other", uuid))
        }
        c.createStatement().use { it.execute("INSERT INTO punisherx_identity_migrations VALUES ('$uuid','COMPLETED')") }
        assertNull(byUuid().canonicalName)
        assertEquals(uuid, byUuid().uuid)
        assertEquals(uuid.toString(), actionTarget(".Two Words", uuid))
        assertEquals(uuid.toString(), actionTarget("@a", uuid))
        assertEquals(".Steve", actionTarget(".Steve", uuid))
        for (invalid in listOf("127.0.0.1", "2001:db8::1", "<red>Nick", "A".repeat(65), "Nick\n")) {
            assertFalse(isPlayerName(invalid))
        }
    }

    @Test fun `Floodgate prefix distinguishes Java and Bedrock sessions and survives logout`() = database { c ->
        val settings = IdentitySettings.create("network", "trusted-proxy", false)
        val directory = PlayerIdentityDirectory(settings)
        val uuid = UUID.fromString("00000000-0000-0000-0009-01f18deaad35")
        val javaUuid = UUID.randomUUID()
        directory.joined(javaUuid, "Kharug9356")
        val observed = directory.observe(uuid, ".Kharug9356")
        assertEquals(uuid, (directory.resolve(".kharug9356") as IdentityResolution.Resolved).identity.uuid)
        assertEquals(javaUuid, (directory.resolve("Kharug9356") as IdentityResolution.Resolved).identity.uuid)
        val explicit = (directory.resolve(uuid.toString()) as IdentityResolution.Resolved).identity
        assertEquals(".Kharug9356", explicit.canonicalName)
        assertEquals("explicit-uuid", explicit.authority)
        IdentityRegistryStore.record(c, observed, 1L)
        directory.persisted(observed)
        directory.left(uuid)
        val offline = directory.resolveKnown(".KHARUG9356", {
            IdentityRegistryStore.findByName(c, settings.realm, it)
        }, { emptySet() }, { false })
        assertEquals(observed, (offline as IdentityResolution.Resolved).identity)
    }

    @Test fun `database binding forbids another realm or online-offline domain`() = database { c ->
        val settings = IdentitySettings.create("network", "online", true)
        IdentityRegistryStore.bind(c, settings); IdentityRegistryStore.bind(c, settings)
        assertFailsWith<IllegalStateException> { IdentityRegistryStore.bind(c, IdentitySettings.create("network", "offline", false)) }
        assertFailsWith<IllegalStateException> { IdentityRegistryStore.bind(c, IdentitySettings.create("other", "online", true)) }
    }
    @Test fun `legacy offline migration seeds scope without changing punishment UUIDs`() = database { c ->
        val uuid = UUID.randomUUID().toString()
        c.createStatement().use { it.execute("INSERT INTO punishments VALUES(1, '$uuid', 'BAN')") }
        val a = IdentityRegistryStore.resolveAndBind(c, null, "auto", false, "survival")
        assertEquals("survival", a.realm)
        assertEquals("offline", a.authority)
        val b = IdentityRegistryStore.resolveAndBind(c, "", "auto", false, "skyblock")
        assertEquals(a, b)
        c.createStatement().use { s -> s.executeQuery("SELECT uuid FROM punishments WHERE id = 1").use {
            assertTrue(it.next()); assertEquals(uuid, it.getString(1))
        } }
    }
    @Test fun `existing explicit realm is inherited without changing binding`() = database { c ->
        val expected = IdentitySettings.create("moonvale", "offline", false)
        IdentityRegistryStore.bind(c, expected)
        assertEquals(expected, IdentityRegistryStore.resolveAndBind(c, "", "auto", false, "network"))
        assertFailsWith<IllegalStateException> {
            IdentityRegistryStore.resolveAndBind(c, "another", "auto", false, "network")
        }
        assertFailsWith<IllegalStateException> {
            IdentityRegistryStore.resolveAndBind(c, "", "auto", true, "network")
        }
        assertEquals(expected, IdentityRegistryStore.resolveAndBind(c, null, "offline", false, "network"))
    }
    @Test fun `standalone online keeps previous default and proxy trust is never inferred`() = database { c ->
        val online = IdentityRegistryStore.resolveAndBind(c, null, "auto", true, "survival")
        assertEquals("online", online.realm)
        assertTrue(online.onlineDomain)
        assertFailsWith<IllegalStateException> {
            IdentityRegistryStore.resolveAndBind(c, null, "auto", false, "survival")
        }
        val proxy = IdentityRegistryStore.resolveAndBind(c, null, "trusted-proxy", false, "skyblock")
        assertEquals("online", proxy.realm)
        assertEquals("trusted-proxy", proxy.authority)
    }
    @Test fun `invalid server scope does not break automatic migration`() = database { c ->
        assertEquals("network", IdentityRegistryStore.resolveAndBind(c, "", "auto", false, "invalid scope").realm)
    }
    @Test fun `older asynchronous observations cannot overwrite later names and same nick never merges accounts`() = database { c ->
        val uuid = UUID.randomUUID()
        val identity = PlayerIdentity("network", uuid, "NewName", "online")
        IdentityRegistryStore.record(c, identity, 20)
        IdentityRegistryStore.record(c, identity.copy(canonicalName = "OldName"), 10)
        IdentityRegistryStore.record(c, identity.copy(canonicalName = "TieName"), 20)
        IdentityRegistryStore.record(c, identity.copy(canonicalName = "LatestName"), 30)
        IdentityRegistryStore.record(c, identity.copy(uuid = UUID.randomUUID(), canonicalName = "LatestName"), 40)
        c.createStatement().use { s -> s.executeQuery("SELECT canonical_name, version FROM player_identities WHERE player_uuid = '$uuid'").use {
            assertTrue(it.next()); assertEquals("LatestName", it.getString(1)); assertEquals(2, it.getInt(2))
        } }
        c.createStatement().use { s -> s.executeQuery("SELECT COUNT(*) FROM player_identities").use { it.next(); assertEquals(2, it.getInt(1)) } }
    }
    @Test fun `IPv6 migration only normalizes active IP targets and leaves account identifiers intact`() = database { c ->
        val uuid = UUID.randomUUID().toString()
        c.createStatement().use {
            it.execute("INSERT INTO punishments VALUES(1, '2001:0db8:0:0:0:0:0:1', 'BANIP')")
            it.execute("INSERT INTO punishments VALUES(2, '$uuid', 'BAN')")
        }
        IdentityRegistryStore.normalizeActiveAddresses(c)
        c.createStatement().use { s -> s.executeQuery("SELECT uuid FROM punishments ORDER BY id").use {
            assertTrue(it.next()); assertEquals("2001:db8::1", it.getString(1))
            assertTrue(it.next()); assertEquals(uuid, it.getString(1))
        } }
    }
}
