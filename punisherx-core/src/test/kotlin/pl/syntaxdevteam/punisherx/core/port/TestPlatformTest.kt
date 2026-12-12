package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.common.message.Message
import pl.syntaxdevteam.punisherx.common.message.MessageKey
import java.time.Duration
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.RejectedExecutionException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The fakes behave as the port contracts describe, so core tests built on them prove real behaviour. */
class TestPlatformTest {

    private val platform = TestPlatform()
    private val uuid = UUID.fromString("9a1f4b2c-6d3e-4f5a-8b7c-0d1e2f3a4b5c")
    private val onlinePlayer = PlayerId.of(Realm.ONLINE, uuid)
    private val offlinePlayer = PlayerId.of(Realm.of("offline"), uuid)
    private val reason = Message(MessageKey("test.kick"))

    @Test
    fun `players with the same nickname in different realms are not merged`() {
        platform.sessions.connect(onlinePlayer, "Steve")
        platform.sessions.connect(offlinePlayer, "steve")

        assertEquals(setOf(onlinePlayer, offlinePlayer), platform.sessions.findByName("STEVE").map { it.player }.toSet())
    }

    @Test
    fun `a reconnect is a new session`() {
        val first = platform.sessions.connect(onlinePlayer, "Steve")
        val second = platform.sessions.connect(onlinePlayer, "Steve")

        assertNull(platform.sessions.find(first.id))
        assertEquals(second, platform.sessions.find(onlinePlayer))
        assertEquals(listOf(second), platform.sessions.all())
    }

    @Test
    fun `an effect for an ended session never reaches the next connection`() {
        val old = platform.sessions.connect(onlinePlayer, "Steve")
        val current = platform.sessions.connect(onlinePlayer, "Steve")

        assertEquals(EffectOutcome.SESSION_ENDED, runSuspend { platform.effects.disconnect(old.id, reason) })
        assertEquals(current, platform.sessions.find(onlinePlayer))

        assertEquals(EffectOutcome.APPLIED, runSuspend { platform.effects.disconnect(current.id, reason) })
        assertNull(platform.sessions.find(onlinePlayer))
        assertEquals(listOf(current.id), platform.effects.disconnects().map { it.session })
    }

    @Test
    fun `a failing effect leaves the session connected`() {
        val session = platform.sessions.connect(onlinePlayer, "Steve")
        platform.effects.failing = true

        assertEquals(EffectOutcome.FAILED, runSuspend { platform.effects.disconnect(session.id, reason) })
        assertEquals(session, platform.sessions.find(session.id))
    }

    @Test
    fun `messages reach the console and connected sessions only`() {
        val session = platform.sessions.connect(onlinePlayer, "Steve")

        assertEquals(EffectOutcome.APPLIED, runSuspend { platform.messages.send(MessageRecipient.Console, reason) })
        assertEquals(EffectOutcome.APPLIED, runSuspend { platform.messages.send(MessageRecipient.Session(session.id), reason) })
        assertEquals(EffectOutcome.SESSION_ENDED, runSuspend { platform.messages.send(MessageRecipient.Session(SessionId.random()), reason) })
        assertEquals(listOf(MessageRecipient.Console, MessageRecipient.Session(session.id)), platform.messages.delivered().map { it.recipient })
    }

    @Test
    fun `permissions are denied unless granted and unknown is never granted`() {
        val node = PermissionNode("punisherx.cmd.ban")
        platform.permissions.grant(onlinePlayer, node)
        platform.permissions.markUnknown(offlinePlayer)

        assertEquals(PermissionState.GRANTED, runSuspend { platform.permissions.check(onlinePlayer, node) })
        assertEquals(PermissionState.DENIED, runSuspend { platform.permissions.check(onlinePlayer, PermissionNode("punisherx.cmd.kick")) })
        assertEquals(PermissionState.UNKNOWN, runSuspend { platform.permissions.check(offlinePlayer, node) })
    }

    @Test
    fun `a task for a session runs exactly one of its two branches`() {
        val connected = platform.sessions.connect(onlinePlayer, "Steve")
        val gone = platform.sessions.connect(offlinePlayer, "Alex")
        val ran = mutableListOf<String>()

        platform.scheduler.runForSession(connected.id, { ran += "task" }, { ran += "ended" })
        platform.scheduler.runForSession(gone.id, { ran += "task" }, { ran += "ended" })
        platform.sessions.disconnect(gone.id)

        assertEquals(2, platform.scheduler.runPending())
        assertEquals(listOf("task", "ended"), ran)
    }

    @Test
    fun `cancelled repeating tasks stop and a disabled platform rejects tasks`() {
        var runs = 0
        val task = platform.scheduler.scheduleRepeating(Duration.ZERO, Duration.ofSeconds(1)) { runs++ }

        platform.scheduler.runRepeatingOnce()
        task.cancel()
        task.cancel()
        platform.scheduler.runRepeatingOnce()
        platform.scheduler.shutdown()

        assertEquals(1, runs)
        assertFailsWith<RejectedExecutionException> { platform.scheduler.runAsync {} }
        assertFailsWith<RejectedExecutionException> { platform.scheduler.runGlobal {} }
        assertFailsWith<RejectedExecutionException> { platform.scheduler.runForSession(SessionId.random(), {}, {}) }
        assertFailsWith<RejectedExecutionException> { platform.scheduler.scheduleRepeating(Duration.ZERO, Duration.ofSeconds(1)) {} }
    }

    @Test
    fun `the clock moves only when the test moves it`() {
        val start = platform.ports.clock.instant()
        val zoned = platform.ports.clock.withZone(ZoneId.of("Europe/Warsaw"))

        platform.clock.advance(Duration.ofMinutes(5))

        assertEquals(start.plus(Duration.ofMinutes(5)), platform.ports.clock.instant())
        assertEquals(platform.clock.instant(), zoned.instant())
        assertFailsWith<IllegalArgumentException> { platform.clock.advance(Duration.ofSeconds(-1)) }
    }

    @Test
    fun `the ports handed to core are the fakes the test drives`() {
        val ports = platform.ports

        assertSame(platform.sessions, ports.sessions)
        assertSame(platform.permissions, ports.permissions)
        assertSame(platform.effects, ports.effects)
        assertSame(platform.messages, ports.messages)
        assertSame(platform.scheduler, ports.scheduler)
        assertSame(platform.logger, ports.logger)
        assertEquals("Test", ports.environment.platformName)
    }
}
