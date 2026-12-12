package pl.syntaxdevteam.punisherx.paper

import org.bukkit.plugin.java.JavaPlugin
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import pl.syntaxdevteam.punisherx.storage.SyntaxDbPunishmentStore
import pl.syntaxdevteam.syntaxdb.Database
import pl.syntaxdevteam.syntaxdb.config.DatabaseType
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Paper start-up point of PunisherX 2.0: enable builds the ports and the store and starts core; disable stops them
 * in the reverse order. It holds no moderation logic; that lives in core (decision SK1-15).
 */
class PunisherXNextPlugin : JavaPlugin() {

    private var platform: PaperPlatform? = null
    private var executor: ExecutorService? = null
    private var database: Database? = null

    /** The running core, or null when the plugin is not enabled. For tests and later for the public API. */
    var core: PunisherXCore? = null
        private set

    override fun onEnable() {
        val paper = PaperPlatform(this)
        platform = paper
        server.pluginManager.registerEvents(paper.sessions, this)

        dataFolder.mkdirs()
        // SQLite file in the plugin folder; the engine choice and configuration come with the config work (Skok VII).
        val db = Database.create(DatabaseType.SQLITE) { file = dataFolder.toPath().resolve("punisherx-next.db").toString() }
        db.start()
        database = db
        val pool = Executors.newFixedThreadPool(DATABASE_THREADS) { runnable ->
            Thread(runnable, "PunisherX-storage").apply { isDaemon = true }
        }
        executor = pool
        val store = SyntaxDbPunishmentStore(db, pool).also { it.createSchema() }

        core = PunisherXCore.start(paper.ports, store)
    }

    override fun onDisable() {
        platform?.scheduler?.close()
        core?.stop()
        core = null
        executor?.shutdownNow()
        database?.close()
        executor = null
        database = null
        platform = null
    }

    private companion object {
        const val DATABASE_THREADS = 2
    }
}
