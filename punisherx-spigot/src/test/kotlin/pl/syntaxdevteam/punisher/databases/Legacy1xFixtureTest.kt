package pl.syntaxdevteam.punisher.databases

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.bukkit.configuration.file.YamlConfiguration
import org.mockito.kotlin.*
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.basic.PunishmentCache
import pl.syntaxdevteam.punisher.basic.PunishmentManager
import pl.syntaxdevteam.punisher.players.PlayerIPManager
import pl.syntaxdevteam.syntaxdb.Database
import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.*

/**
 * Keeps the synthetic 1.x fixtures in tests/fixtures/1x faithful to the 1.x code that reads them.
 * The fixtures are inputs for the 2.0 migration tests (docs/2.0/DATA-1X.md). Spigot edition of the Paper test.
 */
class Legacy1xFixtureTest {
    private val fixtures: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { it.resolve("tests/fixtures/1x") }.first { it.isDirectory }
    private val folder = Files.createTempDirectory("punisher-1x-fixture-").toFile()
    private val config = YamlConfiguration().apply {
        set("database.type", "sqlite"); set("database.sql.dbname", "fixture.sqlite"); set("playerCache.storage", "file")
    }
    private val plugin = mock<PunisherX>().also {
        whenever(it.config).thenReturn(config); whenever(it.dataFolder).thenReturn(folder)
        whenever(it.name).thenReturn("PunisherX"); whenever(it.logger).thenReturn(mock())
        whenever(it.discordWebhook).thenReturn(mock()); whenever(it.punishmentManager).thenReturn(PunishmentManager())
    }
    private val handler = DatabaseHandler(plugin)

    private val alpha = UUID.fromString("2bc1dba9-8ad2-3093-b99f-289b5c380183")
    private val bravo = "19f9004a-df99-3677-8b92-3a181c155133"
    private val charlie = "ad79e19c-ee97-34a4-bd2a-49af6bd2542f"
    private val echo = UUID.fromString("812bea49-047b-35d0-91e4-eafabb109a55")
    private val foxtrot = UUID.fromString("73d0c26e-4e92-3a97-b6f2-4f820b9ef3a5")

    @AfterTest fun cleanup() { handler.closeConnection(); folder.deleteRecursively() }

    private fun sqlite(sql: String): List<List<String?>> =
        DriverManager.getConnection("jdbc:sqlite:${folder.resolve("fixture.sqlite")}").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(sql).use { rows ->
                    buildList { while (rows.next()) add((1..rows.metaData.columnCount).map { rows.getString(it) }) }
                }
            }
        }

    private fun statements(file: File): List<String> = file.readText().lines()
        .filterNot { it.startsWith("--") }.joinToString("\n")
        .split(";").map { it.trim() }.filter { it.isNotEmpty() }

    @Test fun `SQLite schema fixture matches the tables created by 1x`() {
        Database.connect("sqlite") { file = folder.resolve("schema.sqlite").path }.use { database ->
            PunisherDatabaseSchema.create(database)
            val actual = database.query("SELECT sql FROM sqlite_master WHERE type = 'table' AND name <> 'sqlite_sequence'")
                .map { it.string("sql").orEmpty().trim() }.sorted()
            assertEquals(statements(fixtures.resolve("schema/sqlite.sql")).sorted(), actual)
        }
    }

    @Test fun `dataset covers every 1x table and uses real offline UUIDs`() {
        val snapshot = DatabaseBackup.read(fixtures.resolve("dataset/backup.sql"))
        assertEquals(PunisherDatabaseSchema.tables.toSet(), snapshot.filterValues { it.isNotEmpty() }.keys)
        snapshot.getValue("player_identities")
            .filter { it["player_uuid"] != "5d9a3f1e-2b4c-4d6e-8f10-123456789abc" }
            .forEach { row ->
                val expected = UUID.nameUUIDFromBytes("OfflinePlayer:${row["canonical_name"]}".toByteArray())
                assertEquals(expected.toString(), row["player_uuid"], "offline UUID of ${row["canonical_name"]}")
            }
    }

    @Test fun `dataset imports through prx import and reads back through 1x stores`() {
        handler.openConnection(); handler.createTables()
        fixtures.resolve("dataset/backup.sql").copyTo(folder.resolve("dump/backup.sql"))
        handler.importDatabase()

        val counts = PunisherDatabaseSchema.tables.associateWith { sqlite("SELECT COUNT(*) FROM $it").single().single()!!.toInt() }
        assertEquals(mapOf(
            "player_identity_domain" to 1, "player_identities" to 12, "punishments" to 14, "punishmenthistory" to 17,
            "punishment_undos" to 1, "punishment_templates" to 5, "punishment_marks" to 2, "punishment_mark_pauses" to 1,
            "playercache" to 4, "reports" to 3, "report_resolutions" to 2, "staff_notes" to 2, "bridge_events" to 2,
            "punisherx_identity_migrations" to 1, "punisherx_identity_migration_items" to 2
        ), counts)

        // S11: import canonicalises active BANIP targets, history keeps the typed form.
        assertEquals(listOf("2001:db8::20"), sqlite("SELECT uuid FROM punishments WHERE id = 13").single())
        assertEquals(listOf("2001:DB8:0:0:0:0:0:20"), sqlite("SELECT uuid FROM punishmenthistory WHERE id = 16").single())
        assertEquals(listOf(7), handler.getPunishmentsByIP("2001:0db8:0:0::10").map { it.id })
        assertEquals(listOf(6), handler.getPunishmentsByIP("192.0.2.10").map { it.id })

        // S04: escalation counts the two non-undone "spam" warnings; history marks the undone one.
        assertEquals(2, handler.countEscalationHistory(charlie, "FixCharlie", "Spam", "spam"))
        assertEquals(2, handler.getActiveWarnCount(charlie))
        val history = handler.getPunishmentHistory(charlie)
        assertEquals(mapOf(6 to false, 7 to true, 8 to false), history.associate { it.id to it.undone })

        // S10: active-only legacy warning without history still counts as active.
        assertEquals(1, handler.getActiveWarnCount("c4555f83-b18c-3f30-ba87-25d4d8b858c3"))

        // S03: reading active punishments deletes the expired MUTE (1.x deletes on read).
        assertEquals(listOf(2), handler.getPunishments(bravo).map { it.id })
        assertEquals(emptyList(), sqlite("SELECT id FROM punishments WHERE id = 3"))

        // S06: a paused jail stores -(remaining + 2); reads show "now + remaining".
        val before = System.currentTimeMillis()
        val jail = handler.getPunishments(echo.toString()).single()
        assertTrue(jail.end in before + 3_600_000..System.currentTimeMillis() + 3_600_000)
        assertEquals(listOf("-3600002"), sqlite("SELECT endTime FROM punishments WHERE id = 8").single())

        // S01, S08, S09, S15, S16 and the Unicode reason round trip.
        assertTrue(handler.getPunishments(alpha.toString()).any { it.type == "BAN" && it.end == -1L })
        assertTrue(handler.isMarkPaused("xray-wave-2"))
        assertFalse(handler.isMarkPaused("xray-wave-1"))
        assertEquals(listOf(1), handler.getReports().map { it.id })
        assertEquals(listOf("RESOLVED", "REJECTED"), handler.getReports(closed = true).sortedBy { it.id }.map { it.status })
        assertEquals(listOf("Line one\nLine two", "Suspected alt of FixBravo"), handler.getStaffNotes(alpha).map { it.content })
        assertEquals("Spam 🐉 «Zażółć gęślą jaźń» O'Brien",
            sqlite("SELECT reason FROM punishments WHERE id = 11").single().single())
    }

    @Test fun `file player cache decrypts with the 1x fallback key`() {
        fixtures.resolve("files/cache").copyTo(folder.resolve("cache"))
        val records = PlayerIPManager(plugin, mock()).getAllDecryptedRecords()
        assertEquals(listOf("192.0.2.1", "192.0.2.10", "2001:db8::10", "192.0.2.10"), records.map { it.playerIP })
        assertEquals(listOf("FixDelta", "FixEcho"), PlayerIPManager(plugin, mock()).getPlayersByIP("192.0.2.10").map { it.playerName })
    }

    @Test fun `all jail cache variants load into the 1x cache`() {
        for (variant in listOf("jail_cache.json", "jail_cache.spigot.json", "jail_cache.legacy.json")) {
            folder.resolve("jail_cache.json").delete()
            fixtures.resolve("files/$variant").copyTo(folder.resolve("jail_cache.json"))
            val cache = PunishmentCache(plugin)
            assertEquals(1767751200000L, cache.getPunishmentEnd(echo), variant)
            assertEquals(-1L, cache.getPunishmentEnd(foxtrot), variant)
        }
        val type = object : TypeToken<Map<String, PunishmentCache.CachedPunishment>>() {}.type
        val modern: Map<String, PunishmentCache.CachedPunishment> = Gson().fromJson(fixtures.resolve("files/jail_cache.json").readText(), type)
        // Spigot keeps only the world name; the Paper world key is ignored when switching editions.
        assertEquals("world_nether", modern.getValue(foxtrot.toString()).returnLocation?.world)
        val spigot: Map<String, PunishmentCache.CachedPunishment> = Gson().fromJson(fixtures.resolve("files/jail_cache.spigot.json").readText(), type)
        assertEquals("world", spigot.getValue(echo.toString()).returnLocation?.world)
        assertNull(spigot.getValue(foxtrot.toString()).returnLocation)
    }
}
