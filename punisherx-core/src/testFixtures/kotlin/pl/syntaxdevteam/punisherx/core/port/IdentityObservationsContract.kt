package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.IdentityAuthority
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Behaviour every [IdentityObservations] implementation must have (the in-memory fake and the SyntaxDB adapter).
 */
abstract class IdentityObservationsContract {

    /** Returns a new registry without any observations. */
    protected abstract fun newRegistry(): IdentityObservations

    private val now: Instant = Instant.parse("2026-12-12T12:00:00Z")
    private val alice = PlayerId.of(Realm.ONLINE, UUID.fromString("0f1e2d3c-4b5a-4968-8776-655443322110"))
    private val bob = PlayerId.of(Realm.ONLINE, UUID.fromString("1a2b3c4d-5e6f-4a0b-9c1d-2e3f4a5b6c7d"))
    private val offlineAlice = PlayerId.of(Realm.of("survival"), alice.uuid)

    private fun seen(player: PlayerId, name: String, minutesAgo: Long) =
        IdentityObservation(player, name, IdentityAuthority.ONLINE, now.minus(Duration.ofMinutes(minutesAgo)))

    private fun IdentityObservations.store(observation: IdentityObservation): ObservationOutcome =
        assertIs<WriteResult.Written<ObservationOutcome>>(runSuspend { record(observation) }).value

    private fun <T> found(result: ReadResult<T>): T = assertIs<ReadResult.Found<T>>(result).value

    @Test
    fun `an unknown account has no observation and an unknown name no accounts`() {
        val registry = newRegistry()
        assertNull(found(runSuspend { registry.latest(alice) }))
        assertEquals(emptyList(), found(runSuspend { registry.findByName(Realm.ONLINE, "Alice", 10) }))
    }

    @Test
    fun `the newest observation is the current name`() {
        val registry = newRegistry()
        assertEquals(ObservationOutcome.RECORDED, registry.store(seen(alice, "Alice", 30)))
        assertEquals(ObservationOutcome.RECORDED, registry.store(seen(alice, "Alicja", 10)))
        assertEquals("Alicja", found(runSuspend { registry.latest(alice) })?.name)
    }

    @Test
    fun `an older observation does not replace the current name but joins the history`() {
        val registry = newRegistry()
        registry.store(seen(alice, "Alicja", 10))
        assertEquals(ObservationOutcome.OLDER_THAN_STORED, registry.store(seen(alice, "Alice", 30)))
        assertEquals("Alicja", found(runSuspend { registry.latest(alice) })?.name)
        val byOldName = found(runSuspend { registry.findByName(Realm.ONLINE, "alice", 10) })
        assertEquals(listOf(alice), byOldName.map { it.player })
        assertEquals("Alicja", byOldName.single().name)
    }

    @Test
    fun `a reused name returns every account, newest first, and never merges them`() {
        val registry = newRegistry()
        registry.store(seen(alice, "Steve", 60))
        registry.store(seen(alice, "Alicja", 40))
        registry.store(seen(bob, "Steve", 5))
        val result = found(runSuspend { registry.findByName(Realm.ONLINE, "STEVE", 10) })
        assertEquals(listOf(bob, alice), result.map { it.player })
        assertEquals(listOf("Steve", "Alicja"), result.map { it.name })
        assertEquals(1, found(runSuspend { registry.findByName(Realm.ONLINE, "steve", 1) }).size)
    }

    @Test
    fun `realms are separate even for the same uuid`() {
        val registry = newRegistry()
        registry.store(seen(alice, "Alice", 10))
        registry.store(seen(offlineAlice, "Alice", 5))
        assertEquals(listOf(alice), found(runSuspend { registry.findByName(Realm.ONLINE, "Alice", 10) }).map { it.player })
        assertEquals(listOf(offlineAlice), found(runSuspend { registry.findByName(Realm.of("survival"), "Alice", 10) }).map { it.player })
    }

    @Test
    fun `concurrent observations of one account settle on the newest`() {
        val registry = newRegistry()
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..40L).map { minute -> Callable { runSuspend { registry.record(seen(alice, "Name$minute", minute)) } } }
            pool.invokeAll(tasks).forEach { assertIs<WriteResult.Written<ObservationOutcome>>(it.get()) }
        } finally {
            pool.shutdownNow()
        }
        assertEquals("Name1", found(runSuspend { registry.latest(alice) })?.name)
        assertEquals(1, found(runSuspend { registry.findByName(Realm.ONLINE, "Name40", 10) }).size)
    }
}
