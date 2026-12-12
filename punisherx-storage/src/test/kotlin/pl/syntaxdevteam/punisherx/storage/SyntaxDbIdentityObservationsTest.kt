package pl.syntaxdevteam.punisherx.storage

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.IdentityAuthority
import pl.syntaxdevteam.punisherx.core.port.IdentityObservation
import pl.syntaxdevteam.punisherx.core.port.IdentityObservations
import pl.syntaxdevteam.punisherx.core.port.IdentityObservationsContract
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The SQLite registry must pass the same contract as the in-memory one (decision SK2-02). */
class SyntaxDbIdentityObservationsTest : IdentityObservationsContract() {

    @TempDir
    lateinit var directory: Path

    private val fixture by lazy { SqliteFixture(directory.resolve("identity.db")) }

    override fun newRegistry(): IdentityObservations = fixture.identityStore()

    @AfterEach
    fun close() = fixture.close()

    private val steve = PlayerId.of(Realm.of("survival"), UUID.fromString("5a0c1e8e-31d4-4bb4-9c3d-0d6a2f1b7e11"))

    @Test
    fun `observations survive a restart and keep millisecond precision`() {
        val seen = IdentityObservation(steve, "Steve", IdentityAuthority.OFFLINE, Instant.parse("2026-12-12T10:00:00.123456Z"))
        assertIs<WriteResult.Written<*>>(runSuspend { fixture.identityStore().record(seen) })
        val reopened = fixture.identityStore()
        val latest = assertIs<ReadResult.Found<IdentityObservation?>>(runSuspend { reopened.latest(steve) }).value
        assertEquals(seen.copy(observedAt = Instant.parse("2026-12-12T10:00:00.123Z")), latest)
        val byName = assertIs<ReadResult.Found<List<IdentityObservation>>>(runSuspend { reopened.findByName(steve.realm, "sTeVe", 5) })
        assertEquals(listOf(steve), byName.value.map { it.player })
    }

    @Test
    fun `a closed database answers unavailable, never nobody`() {
        val store = fixture.identityStore()
        fixture.closeDatabases()
        assertIs<ReadResult.Unavailable>(runSuspend { store.latest(steve) })
        assertIs<ReadResult.Unavailable>(runSuspend { store.findByName(steve.realm, "Steve", 5) })
        val seen = IdentityObservation(steve, "Steve", IdentityAuthority.OFFLINE, Instant.EPOCH)
        assertIs<WriteResult.NotWritten>(runSuspend { store.record(seen) })
    }
}
