package pl.syntaxdevteam.punisherx.storage

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import pl.syntaxdevteam.punisherx.core.port.HistoryPage
import pl.syntaxdevteam.punisherx.core.port.PageRequest
import pl.syntaxdevteam.punisherx.core.port.PunishmentStore
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import pl.syntaxdevteam.syntaxdb.Database
import pl.syntaxdevteam.syntaxdb.row.Row
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Executor

/**
 * [PunishmentStore] over SyntaxDB (decision SK1-14). All blocking JDBC work runs on [executor], never on the
 * caller, so core may call it from any coroutine; failures become [ReadResult.Unavailable] and [WriteResult]
 * values instead of exceptions.
 *
 * Times are stored as epoch milliseconds; finer precision is dropped on write and the value returned from
 * [insert] is the stored (truncated) one.
 */
class SyntaxDbPunishmentStore(
    private val database: Database,
    executor: Executor,
) : PunishmentStore {

    private val offThread = OffThread(executor)

    /** Creates the tables when missing. Blocking: call once at startup, off the game thread. */
    fun createSchema() {
        database.execute(
            """CREATE TABLE IF NOT EXISTS $PUNISHMENTS (
                id VARCHAR(36) PRIMARY KEY, type VARCHAR(16) NOT NULL, target_kind VARCHAR(8) NOT NULL,
                target_realm VARCHAR(64) NOT NULL, target_value VARCHAR(64) NOT NULL, scope VARCHAR(64) NOT NULL,
                reason TEXT NOT NULL, actor_kind VARCHAR(16) NOT NULL, actor_realm VARCHAR(64) NOT NULL,
                actor_uuid VARCHAR(36) NOT NULL, actor_name VARCHAR(64) NOT NULL,
                issued_at BIGINT NOT NULL, expires_at BIGINT)""",
        )
        database.execute(
            "CREATE INDEX IF NOT EXISTS idx_${PUNISHMENTS}_target ON $PUNISHMENTS " +
                "(target_kind, target_realm, target_value, issued_at)",
        )
        database.execute(
            """CREATE TABLE IF NOT EXISTS $OPERATIONS (
                operation_id VARCHAR(36) PRIMARY KEY, punishment_id VARCHAR(36) NOT NULL)""",
        )
    }

    override suspend fun insert(punishment: Punishment, operation: OperationId): WriteResult<Punishment> =
        offThread.run({ WriteResult.NotWritten(it) }) { insertBlocking(punishment, operation) }

    override suspend fun findById(id: PunishmentId): ReadResult<Punishment?> = offThread.read {
        database.query("SELECT * FROM $PUNISHMENTS WHERE id = ?", listOf(id.toString())).firstOrNull()?.toPunishment()
    }

    override suspend fun findByOperation(operation: OperationId): ReadResult<Punishment?> =
        offThread.read { findByOperationBlocking(operation) }

    override suspend fun findActive(target: PunishmentTarget, at: Instant): ReadResult<List<Punishment>> = offThread.read {
        val (realm, value) = target.columns()
        val sessionBound = PunishmentType.entries.filter { it.isSessionBound }.map { it.name }
        val exclusion = if (sessionBound.isEmpty()) "" else "AND type NOT IN (${sessionBound.joinToString(",") { "?" }})"
        database.query(
            "SELECT * FROM $PUNISHMENTS WHERE target_kind = ? AND target_realm = ? AND target_value = ? $exclusion " +
                "AND (expires_at IS NULL OR expires_at > ?) ORDER BY issued_at, id",
            listOf<Any>(target.kind.name, realm, value) + sessionBound + at.toEpochMilli(),
        ).map { it.toPunishment() }
    }

    override suspend fun findHistory(target: PunishmentTarget, page: PageRequest): ReadResult<HistoryPage> = offThread.read {
        val (realm, value) = target.columns()
        // One row past the page tells whether older records follow, without a separate COUNT query.
        val rows = database.query(
            "SELECT * FROM $PUNISHMENTS WHERE target_kind = ? AND target_realm = ? AND target_value = ? " +
                "ORDER BY issued_at DESC, id DESC LIMIT ? OFFSET ?",
            listOf<Any>(target.kind.name, realm, value, page.limit + 1, page.offset),
        ).map { it.toPunishment() }
        HistoryPage(rows.take(page.limit), rows.size > page.limit)
    }

    private fun insertBlocking(punishment: Punishment, operation: OperationId): WriteResult<Punishment> {
        var bodyDone = false
        return try {
            val stored = punishment.truncatedToMillis()
            database.transaction {
                val previous = query(FIND_BY_OPERATION, listOf(operation.toString())).firstOrNull()?.toPunishment()
                val outcome: WriteResult<Punishment> = if (previous != null) {
                    WriteResult.AlreadyWritten(previous)
                } else {
                    execute(INSERT_PUNISHMENT, stored.toParameters())
                    execute(
                        "INSERT INTO $OPERATIONS (operation_id, punishment_id) VALUES (?, ?)",
                        listOf(operation.toString(), stored.id.toString()),
                    )
                    WriteResult.Written(stored)
                }
                bodyDone = true
                outcome
            }
        } catch (error: Exception) {
            // A failure after every statement ran is a failed or unconfirmed COMMIT: the outcome is unknown (F-06).
            if (bodyDone) {
                WriteResult.Unknown(error)
            } else {
                // A concurrent node may have stored the same operation first (unique key): that is a repeat.
                val winner = try {
                    findByOperationBlocking(operation)
                } catch (_: Exception) {
                    null
                }
                if (winner != null) WriteResult.AlreadyWritten(winner) else WriteResult.NotWritten(error)
            }
        }
    }

    private fun findByOperationBlocking(operation: OperationId): Punishment? =
        database.query(FIND_BY_OPERATION, listOf(operation.toString())).firstOrNull()?.toPunishment()

    private companion object {
        const val PUNISHMENTS = "punisherx_punishments"
        const val OPERATIONS = "punisherx_operations"
        const val FIND_BY_OPERATION =
            "SELECT p.* FROM $PUNISHMENTS p JOIN $OPERATIONS o ON o.punishment_id = p.id WHERE o.operation_id = ?"
        const val INSERT_PUNISHMENT = "INSERT INTO $PUNISHMENTS (id, type, target_kind, target_realm, target_value, " +
            "scope, reason, actor_kind, actor_realm, actor_uuid, actor_name, issued_at, expires_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
        const val NO_REALM = ""
        val NO_UUID: String = UUID(0, 0).toString()
    }

    private fun PunishmentTarget.columns(): Pair<String, String> = when (this) {
        is PunishmentTarget.Player -> id.realm.id to id.uuid.toString()
        is PunishmentTarget.Address -> NO_REALM to address.toByteArray().joinToString("") { "%02x".format(it) }
    }

    private fun Punishment.truncatedToMillis(): Punishment = Punishment(
        id, type, target, scope, reason, issuedBy,
        Instant.ofEpochMilli(issuedAt.toEpochMilli()), expiresAt?.let { Instant.ofEpochMilli(it.toEpochMilli()) },
    )

    private fun Punishment.toParameters(): List<Any?> {
        val (targetRealm, targetValue) = target.columns()
        val actor = issuedBy
        val actorColumns: List<String> = when (actor) {
            is Actor.Player -> listOf("PLAYER", actor.id.realm.id, actor.id.uuid.toString(), actor.name)
            Actor.Console -> listOf("CONSOLE", NO_REALM, NO_UUID, "")
            is Actor.Automatic -> listOf("AUTOMATIC", NO_REALM, NO_UUID, actor.component)
            is Actor.Integration -> listOf("INTEGRATION", NO_REALM, NO_UUID, actor.pluginName)
        }
        return listOf(id.toString(), type.name, target.kind.name, targetRealm, targetValue, scope.toString(), reason) +
            actorColumns + listOf(issuedAt.toEpochMilli(), expiresAt?.toEpochMilli())
    }

    private fun Row.toPunishment(): Punishment {
        fun text(column: String): String = requireNotNull(string(column)) { "Column $column is empty" }
        val target = when (PunishmentTarget.Kind.valueOf(text("target_kind"))) {
            PunishmentTarget.Kind.PLAYER ->
                PunishmentTarget.Player(PlayerId.of(Realm.of(text("target_realm")), UUID.fromString(text("target_value"))))
            PunishmentTarget.Kind.ADDRESS -> PunishmentTarget.Address(
                IpAddress.of(text("target_value").chunked(2).map { it.toInt(16).toByte() }.toByteArray()),
            )
        }
        val scopeText = text("scope")
        val scope = if (scopeText == PunishmentScope.Network.toString()) {
            PunishmentScope.Network
        } else {
            PunishmentScope.Server(ServerId.of(scopeText))
        }
        val actor = when (text("actor_kind")) {
            "PLAYER" -> Actor.Player(
                PlayerId.of(Realm.of(text("actor_realm")), UUID.fromString(text("actor_uuid"))),
                text("actor_name"),
            )
            "CONSOLE" -> Actor.Console
            "AUTOMATIC" -> Actor.Automatic(text("actor_name"))
            "INTEGRATION" -> Actor.Integration(text("actor_name"))
            else -> error("Unknown actor kind in storage")
        }
        return Punishment(
            id = PunishmentId.of(UUID.fromString(text("id"))),
            type = PunishmentType.valueOf(text("type")),
            target = target,
            scope = scope,
            reason = text("reason"),
            issuedBy = actor,
            issuedAt = Instant.ofEpochMilli(requireNotNull(long("issued_at"))),
            expiresAt = long("expires_at")?.let { Instant.ofEpochMilli(it) },
        )
    }
}
