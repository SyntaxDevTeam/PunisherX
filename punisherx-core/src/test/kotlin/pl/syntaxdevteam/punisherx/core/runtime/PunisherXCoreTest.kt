package pl.syntaxdevteam.punisherx.core.runtime

import pl.syntaxdevteam.punisherx.api.PunisherXVersion
import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.core.port.InMemoryPunishmentStore
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.RecordingCoreLogger
import pl.syntaxdevteam.punisherx.core.port.TestPlatform
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A test with fake ports starts core and calls its service, the way a platform adapter does. */
class PunisherXCoreTest {

    private val platform = TestPlatform()
    private val target = PunishmentTarget.Player(PlayerId.of(Realm.ONLINE, UUID.fromString("7c2e9a10-5b3d-4f68-9a1e-2d4c6b8a0f13")))

    private fun ban(expiresIn: Duration) = Punishment(
        PunishmentId.of(UUID.randomUUID()), PunishmentType.BAN, target, PunishmentScope.Network, "test", Actor.Console,
        platform.clock.instant(), platform.clock.instant().plus(expiresIn),
    )

    private fun start() = PunisherXCore.start(platform.ports, platform.store)

    @Test
    fun `status reports the product version and the platform`() {
        val status = start().status()

        assertEquals(PunisherXVersion.current, status.productVersion)
        assertEquals(platform.ports.environment.platformName, status.platformName)
        assertEquals(platform.ports.environment.capabilities, status.capabilities)
    }

    @Test
    fun `active punishments are read by the platform clock`() {
        val core = start()
        runSuspend { platform.store.insert(ban(Duration.ofHours(1)), OperationId.random()) }

        val before = assertIs<ReadResult.Found<List<Punishment>>>(runSuspend { core.activePunishments(target) })
        platform.clock.advance(Duration.ofHours(2))
        val after = assertIs<ReadResult.Found<List<Punishment>>>(runSuspend { core.activePunishments(target) })

        assertEquals(1, before.value.size)
        assertTrue(after.value.isEmpty())
    }

    @Test
    fun `a storage failure is reported, not hidden as no punishments`() {
        val core = start()
        platform.store.failure = InMemoryPunishmentStore.Failure.UNAVAILABLE

        assertIs<ReadResult.Unavailable>(runSuspend { core.activePunishments(target) })
    }

    @Test
    fun `start and stop are logged and stop is idempotent`() {
        val core = start()
        assertTrue(core.isRunning)

        core.stop()
        core.stop()

        assertFalse(core.isRunning)
        assertEquals(1, platform.logger.entries().count { it.level == RecordingCoreLogger.Level.INFO && "stopped" in it.message })
    }

    @Test
    fun `a stopped core refuses calls`() {
        val core = start()
        core.stop()

        assertFailsWith<IllegalStateException> { core.status() }
        assertFailsWith<IllegalStateException> { runSuspend { core.activePunishments(target) } }
    }
}
