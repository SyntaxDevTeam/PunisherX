package pl.syntaxdevteam.punisherx.storage

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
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
import pl.syntaxdevteam.punisherx.core.port.PunishmentStore
import pl.syntaxdevteam.punisherx.core.port.PunishmentStoreContract
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import pl.syntaxdevteam.syntaxdb.Database
import pl.syntaxdevteam.syntaxdb.config.DatabaseType
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The SQLite adapter must pass the same contract as every other [PunishmentStore] (decision 45). */
class SyntaxDbPunishmentStoreTest : PunishmentStoreContract() {

    @TempDir
    lateinit var directory: Path

    private var database: Database? = null
    private var executor: ExecutorService? = null

    override fun newStore(): PunishmentStore {
        val db = Database.create(DatabaseType.SQLITE) { file = directory.resolve("punisherx.db").toString() }
        db.start()
        database = db
        val pool = Executors.newFixedThreadPool(2)
        executor = pool
        return SyntaxDbPunishmentStore(db, pool).also { it.createSchema() }
    }

    @AfterEach
    fun close() {
        executor?.shutdownNow()
        database?.close()
    }

    @Test
    fun `schema creation is repeatable`() {
        (newStore() as SyntaxDbPunishmentStore).createSchema()
    }

    private fun sample(
        id: UUID = UUID.randomUUID(),
        target: PunishmentTarget = PunishmentTarget.Address(IpAddress.of(byteArrayOf(10, 0, 0, 7))),
        actor: Actor = Actor.Automatic("anti-spam"),
        scope: PunishmentScope = PunishmentScope.Server(ServerId.of("lobby")),
    ) = Punishment(
        PunishmentId.of(id), PunishmentType.BAN_IP, target, scope, "zażółć gęślą jaźń", actor,
        Instant.parse("2026-12-10T12:00:00.123Z"), null,
    )

    @Test
    fun `addresses, server scopes, actors and unicode reasons survive a round trip`() {
        val store = newStore()
        val actors = listOf(
            Actor.Console, Actor.Automatic("anti-spam"), Actor.Integration("Other Plugin"),
            Actor.Player(PlayerId.of(Realm.of("offline"), UUID.randomUUID()), "Steve"),
        )
        for (actor in actors) {
            val punishment = sample(actor = actor)
            runSuspend { store.insert(punishment, OperationId.random()) }
            assertEquals(ReadResult.Found(punishment), runSuspend { store.findById(punishment.id) })
        }
    }

    @Test
    fun `a failed insert leaves no operation behind`() {
        val store = newStore()
        val first = sample()
        runSuspend { store.insert(first, OperationId.random()) }

        val operation = OperationId.random()
        val result = runSuspend { store.insert(first, operation) }

        assertIs<WriteResult.NotWritten>(result)
        assertEquals(ReadResult.Found(null), runSuspend { store.findByOperation(operation) })
    }

    @Test
    fun `concurrent repeats of one operation store one punishment`() {
        val store = newStore()
        val operation = OperationId.random()
        val target = PunishmentTarget.Address(IpAddress.of(byteArrayOf(10, 0, 0, 7)))
        val results = (1..8).map { Executors.newCachedThreadPool().submit<WriteResult<Punishment>> {
            runSuspend { store.insert(sample(), operation) }
        } }.map { it.get() }

        assertEquals(1, results.count { it is WriteResult.Written })
        assertTrue(results.all { it is WriteResult.Written || it is WriteResult.AlreadyWritten })
        val active = runSuspend { store.findActive(target, Instant.parse("2026-12-10T13:00:00Z")) }
        assertEquals(1, assertIs<ReadResult.Found<List<Punishment>>>(active).value.size)
    }

    @Test
    fun `a closed database reports failure instead of throwing`() {
        val store = newStore()
        database!!.close()

        assertIs<ReadResult.Unavailable>(runSuspend { store.findById(PunishmentId.of(UUID.randomUUID())) })
        assertIs<WriteResult.NotWritten>(runSuspend { store.insert(sample(), OperationId.random()) })
    }

    @Test
    fun `a stopped executor reports failure instead of throwing`() {
        val store = newStore()
        executor!!.shutdownNow()

        assertIs<ReadResult.Unavailable>(runSuspend { store.findById(PunishmentId.of(UUID.randomUUID())) })
        assertIs<WriteResult.NotWritten>(runSuspend { store.insert(sample(), OperationId.random()) })
    }
}
