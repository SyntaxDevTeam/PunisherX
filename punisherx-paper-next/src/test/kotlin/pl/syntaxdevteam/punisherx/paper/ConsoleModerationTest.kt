package pl.syntaxdevteam.punisherx.paper

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.core.identity.IdentityAuthority
import pl.syntaxdevteam.punisherx.core.identity.IdentityContext
import pl.syntaxdevteam.punisherx.core.identity.TargetResolver
import pl.syntaxdevteam.punisherx.core.port.IdentityObservation
import pl.syntaxdevteam.punisherx.core.port.InMemoryIdentityObservations
import pl.syntaxdevteam.punisherx.core.port.TestPlatform
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ConsoleModerationTest {

    private val platform = TestPlatform()
    private val observations = InMemoryIdentityObservations()
    private val context = IdentityContext(IdentityAuthority.ONLINE, Realm.ONLINE)
    private var core: PunisherXCore? = PunisherXCore.start(platform.ports, platform.store)
    private val console = ConsoleModeration({ core }, TargetResolver(context, platform.sessions, observations))
    private val steve = PlayerId.of(Realm.ONLINE, UUID.fromString("00000000-0000-0000-0000-00000000000a"))

    private fun run(line: String): List<String> = runSuspend { console.handle(line.split(" ")) }

    @Test
    fun `ban arguments are parsed with duration or perm`() {
        assertEquals(
            ConsoleRequest.Ban("Steve", PunishmentDuration.of(Duration.ofHours(2)), "griefing the spawn"),
            ConsoleRequest.parse("ban Steve 2h griefing the spawn".split(" ")),
        )
        assertEquals(PunishmentDuration.permanent(), (ConsoleRequest.parse(listOf("ban", "Steve", "PERM", "x")) as ConsoleRequest.Ban).duration)
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(listOf("ban", "Steve", "griefing", "spawn")))
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(listOf("ban", "Steve", "0m", "x")))
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(listOf("ban", "Steve", "1h")))
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(listOf("unban", "Steve")))
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(emptyList()))
    }

    @Test
    fun `history arguments default to the first page`() {
        assertEquals(ConsoleRequest.History("Steve", 1), ConsoleRequest.parse(listOf("history", "Steve")))
        assertEquals(ConsoleRequest.History("Steve", 3), ConsoleRequest.parse(listOf("history", "Steve", "3")))
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(listOf("history", "Steve", "0")))
        assertIs<ConsoleRequest.Invalid>(ConsoleRequest.parse(listOf("history", "Steve", "two")))
    }

    @Test
    fun `console ban of an online player is recorded, disconnects and shows in history`() {
        platform.sessions.connect(steve, "Steve")

        val reply = run("ban Steve 1h griefing")

        assertTrue(reply.first().startsWith("BAN recorded: BAN"), reply.toString())
        val stored = platform.store.stored().single()
        assertEquals(PunishmentType.BAN, stored.type)
        assertEquals("griefing", stored.reason)
        assertEquals(1, platform.effects.disconnects().size)
        val history = run("history $steve")
        assertTrue(history.first().contains("1 entries"), history.toString())
        assertTrue(history[1].contains(stored.id.toString()), history.toString())
    }

    @Test
    fun `an offline name is never picked automatically`() {
        runSuspend { observations.record(IdentityObservation(steve, "Steve", IdentityAuthority.ONLINE, platform.clock.instant())) }

        val reply = run("ban Steve perm griefing")

        assertTrue(reply.first().contains("not online"), reply.toString())
        assertTrue(reply[1].contains(steve.toString()), reply.toString())
        assertTrue(platform.store.stored().isEmpty())
    }

    @Test
    fun `unknown targets and a stopped core are reported`() {
        assertEquals(listOf("Unknown target: Nobody"), run("ban Nobody 1h x"))
        assertTrue(run("ban 1.2.3.4 1h x").single().startsWith("Invalid target"))
        core = null
        assertEquals(listOf("PunisherX core is not running"), run("history Steve"))
    }
}
