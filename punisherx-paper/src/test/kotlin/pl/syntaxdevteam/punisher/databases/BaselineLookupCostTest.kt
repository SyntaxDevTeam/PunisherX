package pl.syntaxdevteam.punisher.databases

import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.event.player.PlayerJoinEvent
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.basic.PunishmentManager
import pl.syntaxdevteam.punisher.compatibility.platform.SchedulerAdapter
import pl.syntaxdevteam.punisher.players.GeoIPHandler
import pl.syntaxdevteam.punisher.players.PlayerIPManager
import pl.syntaxdevteam.syntaxdb.Database
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Opt-in baseline measurement for PunisherX 2.0 (docs/2.0/BASELINE.md §6), not a performance gate.
 *
 * Measures the database part of the 1.x chat, command and login handlers: `PunishmentChecker.onPlayerChat`
 * and `onPlayerCommand` call `getPunishments(uuid)` once per message/command; `ModernLoginListener`,
 * `LegacyLoginListener` and every `OnlinePunishmentWatcher` tick per online player call
 * `getPunishments(uuid) + getPunishmentsByIP(ip)`. The handlers run that SQL on every event, without a cache.
 * Every join also runs `PlayerIPManager.handlePlayerJoin`, which decrypts the whole IP record set and appends
 * or rewrites it (U-43); it is measured with GeoIP disabled (no licence key) and the async task run inline.
 *
 * Run: `PUNISHERX_BASELINE_BENCH=1 ./gradlew :punisherx-paper:test --tests '*BaselineLookupCostTest*' --rerun`
 * (add `PUNISHERX_TEST_MYSQL_URL` pointing at an EMPTY disposable MySQL/MariaDB database for a second engine).
 * `PUNISHERX_BASELINE_BENCH=db` or `=ip` runs only one part. Results: stdout and `build/reports/baseline/lookup-cost.md`.
 */
class BaselineLookupCostTest {
    private val sizes = listOf(1_000, 10_000, 100_000)
    private val target = UUID.nameUUIDFromBytes("OfflinePlayer:BenchTarget".toByteArray()).toString()
    private val targetIp = "192.0.2.200"
    private val bannedIp = "192.0.2.201"
    private val report = StringBuilder()

    private class Engine(val name: String, val handlerConfig: YamlConfiguration, val connect: () -> Database)

    @Test fun `measure database cost of chat command and login checks`() {
        assumeTrue(!System.getenv("PUNISHERX_BASELINE_BENCH").isNullOrBlank(), "Set PUNISHERX_BASELINE_BENCH=1")
        val folder = Files.createTempDirectory("punisher-baseline-").toFile()
        val engines = mutableListOf(Engine("SQLite", YamlConfiguration().apply {
            set("database.type", "sqlite"); set("database.sql.dbname", "bench.sqlite")
        }) { Database.connect("sqlite") { file = folder.resolve("bench.sqlite").path } })
        System.getenv("PUNISHERX_TEST_MYSQL_URL")?.takeIf { it.isNotBlank() }?.let { url ->
            engines += Engine("MariaDB (sterownik MySQL)", YamlConfiguration().apply {
                set("database.type", "mysql"); set("database.sql.jdbc-url", url)
                set("database.sql.username", "root"); set("database.sql.password", "")
            }) { Database.connect("mysql") { jdbcUrl = url; username = "root"; password = ""; property("characterEncoding", "UTF-8") } }
        }
        report.appendLine("JVM ${System.getProperty("java.vm.name")} ${System.getProperty("java.version")}, " +
            "${Runtime.getRuntime().availableProcessors()} CPU, ${System.getProperty("os.name")} ${System.getProperty("os.arch")}")
        report.appendLine()
        report.appendLine("| Silnik | Wiersze `punishments` | Indeks `uuid` | Operacja | n | mediana µs | p95 µs | p99 µs | średnia µs |")
        report.appendLine("|---|---:|---|---|---:|---:|---:|---:|---:|")
        try {
            val part = System.getenv("PUNISHERX_BASELINE_BENCH")
            if (part != "ip") for (engine in engines) { measureEngine(engine, folder); flush() }
            if (part != "db") measurePlayerIpCache(folder)
        } finally {
            flush()
            folder.deleteRecursively()
        }
        println(report)
    }

    private fun flush() =
        File("build/reports/baseline").apply { mkdirs() }.resolve("lookup-cost.md").writeText(report.toString())

    private fun measureEngine(engine: Engine, folder: File) {
        val plugin = mock<PunisherX>().also {
            whenever(it.config).thenReturn(engine.handlerConfig); whenever(it.dataFolder).thenReturn(folder)
            whenever(it.name).thenReturn("PunisherX"); whenever(it.logger).thenReturn(mock())
            whenever(it.discordWebhook).thenReturn(mock()); whenever(it.punishmentManager).thenReturn(PunishmentManager())
        }
        val handler = DatabaseHandler(plugin)
        handler.openConnection(); handler.createTables()
        engine.connect().use { db ->
            check(db.count("punishments") == 0L) { "${engine.name}: use an empty disposable database" }
            try {
                var filled = 0
                for (size in sizes) {
                    fill(db, filled, size); filled = size
                    seedTargets(db)
                    for (indexed in listOf(false, true)) {
                        if (indexed) db.execute("CREATE INDEX bench_punishments_uuid ON punishments (uuid)")
                        measureSet(engine.name, size, indexed, handler, db)
                        if (indexed) db.execute(if (engine.name == "SQLite") "DROP INDEX bench_punishments_uuid"
                            else "DROP INDEX bench_punishments_uuid ON punishments")
                    }
                }
            } finally {
                db.transaction { PunisherDatabaseSchema.tables.reversed().forEach { deleteAll(it) } }
                handler.closeConnection()
            }
        }
    }

    /** Other players' active punishments; the 1.x table has only a primary key (U-71). */
    private fun fill(db: Database, from: Int, to: Int) {
        val types = listOf("BAN", "MUTE", "WARN", "JAIL", "BANIP")
        val now = System.currentTimeMillis()
        (from until to).chunked(500).forEach { chunk ->
            val params = mutableListOf<Any?>()
            val values = chunk.joinToString(",") { i ->
                val type = types[i % types.size]
                val subject = if (type == "BANIP") "198.51.${i / 250 % 250}.${i % 250}"
                    else UUID.nameUUIDFromBytes("OfflinePlayer:Bench$i".toByteArray()).toString()
                params.addAll(listOf("Bench$i", subject, "Baseline row $i", "Console", type, now - 1_000, if (i % 3 == 0) -1L else now + 86_400_000L, "network"))
                "(?, ?, ?, ?, ?, ?, ?, ?)"
            }
            db.execute("INSERT INTO punishments (name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES $values", params)
        }
    }

    private fun seedTargets(db: Database) {
        db.execute("DELETE FROM punishments WHERE name LIKE 'BenchTarget%'")
        val now = System.currentTimeMillis()
        listOf(
            Triple(muted, "MUTE", -1L), Triple(banned, "BAN", now + 86_400_000L), Triple(bannedIp, "BANIP", -1L)
        ).forEach { (subject, type, end) ->
            db.insert("punishments", mapOf("name" to "BenchTarget$type", "uuid" to subject, "reason" to "Baseline",
                "operator" to "Console", "punishmentType" to type, "start" to now - 1_000, "endTime" to end, "server" to "network"))
        }
    }

    private val muted = UUID.nameUUIDFromBytes("OfflinePlayer:BenchMuted".toByteArray()).toString()
    private val banned = UUID.nameUUIDFromBytes("OfflinePlayer:BenchBanned".toByteArray()).toString()
    private val expired = UUID.nameUUIDFromBytes("OfflinePlayer:BenchExpired".toByteArray()).toString()

    private fun measureSet(engine: String, size: Int, indexed: Boolean, handler: DatabaseHandler, db: Database) {
        assertEquals(0, handler.getPunishments(target).size)
        assertEquals(1, handler.getPunishments(muted).size)
        assertEquals(1, handler.getPunishmentsByIP(bannedIp).size)
        val row = { op: String, samples: LongArray -> line(engine, size, indexed, op, samples) }
        row("czat/komenda – gracz bez kar", time { handler.getPunishments(target) })
        row("czat/komenda – gracz z aktywnym MUTE", time { handler.getPunishments(muted) })
        row("logowanie – gracz bez kar", time { handler.getPunishments(target); handler.getPunishmentsByIP(targetIp) })
        row("logowanie – aktywny BAN", time { handler.getPunishments(banned); handler.getPunishmentsByIP(targetIp) })
        row("logowanie – aktywny BANIP", time { handler.getPunishments(target); handler.getPunishmentsByIP(bannedIp) })
        val now = System.currentTimeMillis()
        row("czat – wygasły MUTE (odczyt usuwa wiersz)", time(before = {
            db.insert("punishments", mapOf("name" to "BenchTargetExpired", "uuid" to expired, "reason" to "Baseline",
                "operator" to "Console", "punishmentType" to "MUTE", "start" to now - 2_000, "endTime" to now - 1_000, "server" to "network"))
        }) { check(handler.getPunishments(expired).isEmpty()) })
        row("tick strażnika, 50 graczy online", time(maxSamples = 200) {
            repeat(50) { handler.getPunishments(target); handler.getPunishmentsByIP(targetIp) }
        })
        // AsyncChatEvent runs on many threads at once: 8 concurrent senders without punishments.
        row("czat – 8 wątków równolegle (czas wywołania)", concurrent(8) { handler.getPunishments(target) })
    }

    /** `PlayerIPManager.handlePlayerJoin` with `playerCache.storage` = file (default) and database (SQLite). */
    private fun measurePlayerIpCache(folder: File) {
        report.appendLine()
        report.appendLine("| Pamięć IP (`playerCache.storage`) | Rekordy | Operacja | n | mediana µs | p95 µs | p99 µs | średnia µs |")
        report.appendLine("|---|---:|---|---:|---:|---:|---:|---:|")
        for (storage in listOf("file", "database")) {
            val dir = folder.resolve("ip-$storage").apply { mkdirs() }
            val config = YamlConfiguration().apply {
                set("database.type", "sqlite"); set("database.sql.dbname", "ip.sqlite"); set("playerCache.storage", storage)
            }
            val plugin = mock<PunisherX>()
            val handler = run {
                whenever(plugin.config).thenReturn(config); whenever(plugin.dataFolder).thenReturn(dir)
                whenever(plugin.name).thenReturn("PunisherX"); whenever(plugin.logger).thenReturn(mock())
                whenever(plugin.discordWebhook).thenReturn(mock()); whenever(plugin.punishmentManager).thenReturn(PunishmentManager())
                DatabaseHandler(plugin).also { it.openConnection(); it.createTables() }
            }
            whenever(plugin.databaseHandler).thenReturn(handler)
            val inline = mock<SchedulerAdapter> { on { runAsync(any<Runnable>()) } doAnswer { (it.arguments[0] as Runnable).run() } }
            whenever(plugin.schedulerAdapter).thenReturn(inline)
            // No licence key (the default config): lookups return "Unknown …" without touching the network.
            val manager = PlayerIPManager(plugin, GeoIPHandler(plugin))
            val encrypt = PlayerIPManager::class.java.getDeclaredMethod("encrypt", String::class.java).apply { isAccessible = true }
            var records = 0
            try {
                for (size in listOf(1_000, 10_000, 50_000)) {
                    val lines = (records until size).map { i ->
                        encrypt.invoke(manager, "Bench$i|${UUID.nameUUIDFromBytes("OfflinePlayer:Bench$i".toByteArray())}|" +
                            "198.51.${i / 250 % 250}.${i % 250}|City, Country|2026-12-10 00:00:00") as String
                    }
                    if (storage == "file") dir.resolve("cache").appendText(lines.joinToString("") { "$it\n" })
                    else handler.replacePlayerCacheLinesTransactional(handler.getPlayerCacheLines() + lines)
                    records = size
                    // Returning player, same UUID and IP: the record is replaced, i.e. the whole set is rewritten.
                    val player = mock<Player> {
                        on { name } doAnswer { "BenchReturning" }
                        on { uniqueId } doAnswer { UUID.nameUUIDFromBytes("OfflinePlayer:Bench0".toByteArray()) }
                        on { address } doAnswer { InetSocketAddress(InetAddress.getByName("198.51.0.0"), 25565) }
                    }
                    val event = mock<PlayerJoinEvent> { on { this.player } doAnswer { player } }
                    val samples = time(maxSamples = 200, budgetMs = 10_000) { manager.handlePlayerJoin(event) }
                    val sorted = samples.sorted()
                    fun pct(p: Double) = String.format(Locale.ROOT, "%.0f", sorted[((sorted.size - 1) * p).toInt()] / 1_000.0)
                    report.appendLine("| $storage | $size | wejście powracającego gracza (`handlePlayerJoin`) | ${sorted.size} | " +
                        "${pct(0.5)} | ${pct(0.95)} | ${pct(0.99)} | ${String.format(Locale.ROOT, "%.0f", sorted.average() / 1_000.0)} |")
                    assertEquals(size, manager.getAllDecryptedRecords().size)
                }
            } finally {
                handler.closeConnection()
            }
        }
    }

    private fun time(maxSamples: Int = 2_000, budgetMs: Long = 5_000, before: () -> Unit = {}, action: () -> Unit): LongArray {
        val warmupEnd = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(budgetMs / 4)
        var warmed = 0
        while (warmed < minOf(200, maxSamples / 4) && System.nanoTime() < warmupEnd) { before(); action(); warmed++ }
        val samples = ArrayList<Long>()
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(budgetMs)
        while (samples.size < maxSamples && (samples.size < 30 || System.nanoTime() < deadline)) {
            before()
            val start = System.nanoTime(); action(); samples += System.nanoTime() - start
        }
        return samples.toLongArray()
    }

    private fun concurrent(threads: Int, action: () -> Unit): LongArray {
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val perThread = (0 until threads).map {
                pool.submit<LongArray> { time(maxSamples = 500, action = action) }
            }
            return perThread.flatMap { it.get().toList() }.toLongArray()
        } finally {
            pool.shutdownNow()
        }
    }

    private fun line(engine: String, size: Int, indexed: Boolean, op: String, samples: LongArray) {
        val sorted = samples.sorted()
        fun pct(p: Double) = sorted[((sorted.size - 1) * p).toInt()] / 1_000.0
        val f = { v: Double -> String.format(Locale.ROOT, "%.0f", v) }
        report.appendLine("| $engine | $size | ${if (indexed) "tak (próba)" else "nie (1.x)"} | $op | ${sorted.size} | " +
            "${f(pct(0.5))} | ${f(pct(0.95))} | ${f(pct(0.99))} | ${f(sorted.average() / 1_000.0)} |")
    }
}
