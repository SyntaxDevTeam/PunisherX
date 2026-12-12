package pl.syntaxdevteam.punisherx.paper

import org.bukkit.plugin.java.JavaPlugin
import pl.syntaxdevteam.punisherx.core.identity.IdentityContext
import pl.syntaxdevteam.punisherx.core.identity.IdentityEstablishment
import pl.syntaxdevteam.punisherx.core.identity.IdentityStartup
import pl.syntaxdevteam.punisherx.core.identity.NodeIdentityFacts
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import pl.syntaxdevteam.punisherx.storage.SyntaxDbIdentityStore
import pl.syntaxdevteam.punisherx.storage.SyntaxDbPunishmentStore
import pl.syntaxdevteam.syntaxdb.Database
import pl.syntaxdevteam.syntaxdb.config.DatabaseType
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.logging.Level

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
        val identityStore = SyntaxDbIdentityStore(db, pool).also { it.createSchema() }

        val context = establishIdentity(identityStore) ?: run {
            server.pluginManager.disablePlugin(this)
            return
        }

        val paper = PaperPlatform(this, context.realm)
        platform = paper
        server.pluginManager.registerEvents(paper.sessions, this)
        server.pluginManager.registerEvents(IdentityObserver(context, identityStore, paper.ports.clock, paper.ports.logger), this)

        core = PunisherXCore.start(paper.ports, store)
    }

    /** Fixes the identity domain of this server (decision SK2-02); `null` stops start-up after logging why. */
    private fun establishIdentity(bindings: SyntaxDbIdentityStore): IdentityContext? {
        val settings = PaperIdentity.settings(config).getOrElse {
            logger.severe("Invalid identity configuration: ${it.message}")
            return null
        }
        val facts = NodeIdentityFacts(
            onlineMode = server.onlineMode,
            // spigot.yml and config/ are read from the working directory of the server by default.
            forwarding = PaperIdentity.forwarding(Path.of("").toAbsolutePath()),
            serverId = null,
        )
        val result = try {
            awaitStartup(STARTUP_TIMEOUT) { IdentityStartup.establish(settings, facts, bindings) }
        } catch (error: Exception) {
            logger.log(Level.SEVERE, "Identity binding could not be established", error)
            return null
        }
        return when (result) {
            is IdentityEstablishment.Established -> {
                result.warnings.forEach { logger.warning("Identity: $it (forwarding=${facts.forwarding})") }
                val origin = if (result.newlyBound) "bound to this database" else "inherited from the database"
                logger.info("Identity: authority ${result.context.authority}, realm ${result.context.realm} ($origin)")
                result.context
            }
            is IdentityEstablishment.Rejected -> {
                logger.severe("Identity configuration rejected: ${result.problem} (online-mode=${facts.onlineMode}, forwarding=${facts.forwarding})")
                null
            }
            is IdentityEstablishment.StorageUnavailable -> {
                logger.log(Level.SEVERE, "Identity binding could not be read or stored", result.cause)
                null
            }
        }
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
        val STARTUP_TIMEOUT: Duration = Duration.ofSeconds(30)
    }
}
