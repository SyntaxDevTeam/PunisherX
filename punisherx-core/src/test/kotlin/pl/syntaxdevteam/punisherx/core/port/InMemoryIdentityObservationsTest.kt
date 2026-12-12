package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.IdentityAuthority
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class InMemoryIdentityObservationsTest : IdentityObservationsContract() {

    override fun newRegistry(): IdentityObservations = InMemoryIdentityObservations()

    private val player = PlayerId.of(Realm.ONLINE, UUID.randomUUID())

    @Test
    fun `an unavailable registry answers unavailable, never nobody`() {
        val registry = InMemoryIdentityObservations().apply { unavailable = true }
        val observation = IdentityObservation(player, "Steve", IdentityAuthority.ONLINE, Instant.EPOCH)
        assertIs<WriteResult.NotWritten>(runSuspend { registry.record(observation) })
        assertIs<ReadResult.Unavailable>(runSuspend { registry.findByName(Realm.ONLINE, "Steve", 5) })
        assertIs<ReadResult.Unavailable>(runSuspend { registry.latest(player) })
    }

    @Test
    fun `an observation carries a real nickname`() {
        assertFailsWith<IllegalArgumentException> { IdentityObservation(player, "no spaces", IdentityAuthority.OFFLINE, Instant.EPOCH) }
    }
}
