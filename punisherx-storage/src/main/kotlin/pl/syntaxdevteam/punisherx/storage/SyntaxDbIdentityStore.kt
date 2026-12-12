package pl.syntaxdevteam.punisherx.storage

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.IdentityAuthority
import pl.syntaxdevteam.punisherx.core.identity.IdentityBinding
import pl.syntaxdevteam.punisherx.core.identity.IdentityNamespace
import pl.syntaxdevteam.punisherx.core.port.IdentityBindingStore
import pl.syntaxdevteam.punisherx.core.port.IdentityObservation
import pl.syntaxdevteam.punisherx.core.port.IdentityObservations
import pl.syntaxdevteam.punisherx.core.port.ObservationOutcome
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import pl.syntaxdevteam.syntaxdb.Database
import pl.syntaxdevteam.syntaxdb.DatabaseClient
import pl.syntaxdevteam.syntaxdb.row.Row
import java.time.Instant
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executor

/**
 * Identity data over SyntaxDB (decision SK2-02): the binding of the database ([IdentityBindingStore]) and the
 * registry of observed nicknames ([IdentityObservations]).
 *
 * The binding is one row under a fixed key, so the primary key decides a race between nodes: the first committed
 * insert wins and every loser reads it back. The registry keeps the current name per account and the history of
 * names per account; the current row only moves forward in time (compare-and-set on `observed_at`), so an older
 * observation never replaces a newer one whatever order concurrent writes arrive in. Recording is idempotent, so a
 * conflicting concurrent first insert is simply retried. Times are epoch milliseconds.
 */
class SyntaxDbIdentityStore(
    private val database: Database,
    executor: Executor,
) : IdentityBindingStore, IdentityObservations {

    private val offThread = OffThread(executor)

    /** Creates the tables when missing. Blocking: call once at startup, off the game thread. */
    fun createSchema() {
        database.execute(
            """CREATE TABLE IF NOT EXISTS $BINDING (
                slot INTEGER PRIMARY KEY, realm VARCHAR(64) NOT NULL, namespace VARCHAR(16) NOT NULL)""",
        )
        database.execute(
            """CREATE TABLE IF NOT EXISTS $CURRENT (
                realm VARCHAR(64) NOT NULL, uuid VARCHAR(36) NOT NULL, name VARCHAR(16) NOT NULL,
                authority VARCHAR(16) NOT NULL, observed_at BIGINT NOT NULL, PRIMARY KEY (realm, uuid))""",
        )
        database.execute(
            """CREATE TABLE IF NOT EXISTS $NAMES (
                realm VARCHAR(64) NOT NULL, uuid VARCHAR(36) NOT NULL, name_key VARCHAR(16) NOT NULL,
                last_seen BIGINT NOT NULL, PRIMARY KEY (realm, uuid, name_key))""",
        )
        database.execute("CREATE INDEX IF NOT EXISTS idx_${NAMES}_name ON $NAMES (realm, name_key)")
    }

    override suspend fun load(): ReadResult<IdentityBinding?> = offThread.read { loadBlocking() }

    override suspend fun bindIfAbsent(binding: IdentityBinding): WriteResult<IdentityBinding> =
        offThread.run({ WriteResult.NotWritten(it) }) { bindBlocking(binding) }

    override suspend fun record(observation: IdentityObservation): WriteResult<ObservationOutcome> =
        offThread.run({ WriteResult.NotWritten(it) }) { recordBlocking(observation) }

    override suspend fun latest(player: PlayerId): ReadResult<IdentityObservation?> = offThread.read {
        database.query(
            "SELECT * FROM $CURRENT WHERE realm = ? AND uuid = ?",
            listOf(player.realm.id, player.uuid.toString()),
        ).firstOrNull()?.toObservation()
    }

    override suspend fun findByName(realm: Realm, name: String, limit: Int): ReadResult<List<IdentityObservation>> {
        require(limit >= 0) { "Limit must not be negative" }
        if (limit == 0) return ReadResult.Found(emptyList())
        return offThread.read {
            database.query(
                "SELECT c.* FROM $CURRENT c JOIN $NAMES n ON n.realm = c.realm AND n.uuid = c.uuid " +
                    "WHERE n.realm = ? AND n.name_key = ? ORDER BY c.observed_at DESC, c.uuid LIMIT ?",
                listOf<Any>(realm.id, name.lowercase(Locale.ROOT), limit),
            ).map { it.toObservation() }
        }
    }

    private fun loadBlocking(): IdentityBinding? =
        database.query("SELECT realm, namespace FROM $BINDING WHERE slot = ?", listOf(SLOT)).firstOrNull()?.let {
            IdentityBinding(Realm.of(it.text("realm")), IdentityNamespace.valueOf(it.text("namespace")))
        }

    private fun bindBlocking(binding: IdentityBinding): WriteResult<IdentityBinding> {
        val before = try {
            loadBlocking()
        } catch (error: Exception) {
            return WriteResult.NotWritten(error)
        }
        if (before != null) return WriteResult.AlreadyWritten(before)
        return try {
            database.execute(
                "INSERT INTO $BINDING (slot, realm, namespace) VALUES (?, ?, ?)",
                listOf(SLOT, binding.realm.id, binding.namespace.name),
            )
            WriteResult.Written(binding)
        } catch (error: Exception) {
            // Another node inserted first (primary key), or the outcome of our insert is unknown: the stored row decides.
            val winner = try {
                loadBlocking()
            } catch (_: Exception) {
                null
            }
            if (winner != null) WriteResult.AlreadyWritten(winner) else WriteResult.NotWritten(error)
        }
    }

    private fun recordBlocking(observation: IdentityObservation): WriteResult<ObservationOutcome> {
        var failure: Exception? = null
        repeat(RECORD_ATTEMPTS) { attempt ->
            try {
                return WriteResult.Written(database.transaction { recordIn(this, observation) })
            } catch (error: Exception) {
                failure = error
                Thread.sleep(RETRY_PAUSE_MS * (attempt + 1))
            }
        }
        return WriteResult.NotWritten(requireNotNull(failure))
    }

    private fun recordIn(db: DatabaseClient, observation: IdentityObservation): ObservationOutcome {
        val realm = observation.player.realm.id
        val uuid = observation.player.uuid.toString()
        val at = observation.observedAt.toEpochMilli()
        val key = observation.name.lowercase(Locale.ROOT)

        val raised = db.execute(
            "UPDATE $NAMES SET last_seen = ? WHERE realm = ? AND uuid = ? AND name_key = ? AND last_seen < ?",
            listOf(at, realm, uuid, key, at),
        )
        if (raised == 0 &&
            db.query("SELECT 1 FROM $NAMES WHERE realm = ? AND uuid = ? AND name_key = ?", listOf(realm, uuid, key)).isEmpty()
        ) {
            db.execute(
                "INSERT INTO $NAMES (realm, uuid, name_key, last_seen) VALUES (?, ?, ?, ?)",
                listOf(realm, uuid, key, at),
            )
        }

        val moved = db.execute(
            "UPDATE $CURRENT SET name = ?, authority = ?, observed_at = ? WHERE realm = ? AND uuid = ? AND observed_at <= ?",
            listOf(observation.name, observation.authority.name, at, realm, uuid, at),
        )
        if (moved > 0) return ObservationOutcome.RECORDED
        if (db.query("SELECT 1 FROM $CURRENT WHERE realm = ? AND uuid = ?", listOf(realm, uuid)).isNotEmpty()) {
            return ObservationOutcome.OLDER_THAN_STORED
        }
        db.execute(
            "INSERT INTO $CURRENT (realm, uuid, name, authority, observed_at) VALUES (?, ?, ?, ?, ?)",
            listOf(realm, uuid, observation.name, observation.authority.name, at),
        )
        return ObservationOutcome.RECORDED
    }

    private fun Row.text(column: String): String = requireNotNull(string(column)) { "Column $column is empty" }

    private fun Row.toObservation(): IdentityObservation = IdentityObservation(
        player = PlayerId.of(Realm.of(text("realm")), UUID.fromString(text("uuid"))),
        name = text("name"),
        authority = IdentityAuthority.valueOf(text("authority")),
        observedAt = Instant.ofEpochMilli(requireNotNull(long("observed_at"))),
    )

    private companion object {
        const val BINDING = "punisherx_identity_binding"
        const val CURRENT = "punisherx_identity_current"
        const val NAMES = "punisherx_identity_names"
        const val SLOT = 1
        const val RECORD_ATTEMPTS = 5
        const val RETRY_PAUSE_MS = 20L
    }
}
