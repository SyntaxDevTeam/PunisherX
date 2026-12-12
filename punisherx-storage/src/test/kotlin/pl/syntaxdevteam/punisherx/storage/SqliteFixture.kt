package pl.syntaxdevteam.punisherx.storage

import pl.syntaxdevteam.syntaxdb.Database
import pl.syntaxdevteam.syntaxdb.config.DatabaseType
import java.nio.file.Path
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** One SQLite file with its storage pools, closed by the test after use. */
internal class SqliteFixture(private val file: Path) : AutoCloseable {

    private val opened = mutableListOf<Pair<Database, ExecutorService>>()

    /** Opens a new connection to the same file, like another start of the server. */
    fun identityStore(): SyntaxDbIdentityStore {
        val db = Database.create(DatabaseType.SQLITE) { file = this@SqliteFixture.file.toString() }
        db.start()
        val pool = Executors.newFixedThreadPool(2)
        opened += db to pool
        return SyntaxDbIdentityStore(db, pool).also { it.createSchema() }
    }

    /** Opens a new connection to the same file for punishment records, like another start of the server. */
    fun punishmentStore(): SyntaxDbPunishmentStore {
        val db = Database.create(DatabaseType.SQLITE) { file = this@SqliteFixture.file.toString() }
        db.start()
        val pool = Executors.newFixedThreadPool(2)
        opened += db to pool
        return SyntaxDbPunishmentStore(db, pool).also { it.createSchema() }
    }

    /** Closes the databases but keeps the pools, so adapters see a database failure rather than a rejected task. */
    fun closeDatabases() {
        opened.forEach { (db, _) -> db.close() }
    }

    override fun close() {
        opened.forEach { (db, pool) ->
            pool.shutdownNow()
            db.close()
        }
        opened.clear()
    }
}
