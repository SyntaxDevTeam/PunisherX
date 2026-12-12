package pl.syntaxdevteam.punisherx.storage

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.common.message.MessageKeys
import pl.syntaxdevteam.punisherx.core.moderation.BanRequest
import pl.syntaxdevteam.punisherx.core.moderation.LoginDecision
import pl.syntaxdevteam.punisherx.core.port.HistoryPage
import pl.syntaxdevteam.punisherx.core.port.PageRequest
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.TestPlatform
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import java.nio.file.Path
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** BAN slice over a real SQLite file: the ban, its history and the login gate survive a restart (II.2b). */
class BanRestartTest {

    @TempDir
    lateinit var directory: Path

    private val fixture by lazy { SqliteFixture(directory.resolve("punisherx.db")) }
    private val target = PlayerId.of(Realm.ONLINE, UUID.fromString("7c2e9a10-5b3d-4f68-9a1e-2d4c6b8a0f13"))

    @AfterEach
    fun close() = fixture.close()

    private suspend fun banOnFirstStart(platform: TestPlatform, duration: Duration): Punishment {
        val core = PunisherXCore.start(platform.ports, fixture.punishmentStore())
        val request = BanRequest(OperationId.random(), Actor.Console, target, PunishmentDuration.of(duration), "cheating")
        val ban = assertIs<OperationResult.Committed<Punishment>>(core.ban(request)).value
        core.stop()
        return ban
    }

    @Test
    fun `a ban refuses login and is in the history after a restart, until it expires`(): Unit = runSuspend {
        val ban = banOnFirstStart(TestPlatform(), Duration.ofHours(1))
        fixture.closeDatabases()

        val restarted = TestPlatform()
        val core = PunisherXCore.start(restarted.ports, fixture.punishmentStore())

        assertEquals(ban, assertIs<LoginDecision.Denied>(core.checkLogin(target)).punishment)
        val history = assertIs<ReadResult.Found<HistoryPage>>(core.history(PunishmentTarget.Player(target), PageRequest.first(10)))
        assertEquals(HistoryPage(listOf(ban), hasMore = false), history.value)

        restarted.clock.advance(Duration.ofHours(1))
        assertTrue(assertIs<LoginDecision.Allowed>(core.checkLogin(target)).stateKnown)
        assertEquals(listOf(ban), assertIs<ReadResult.Found<HistoryPage>>(core.history(PunishmentTarget.Player(target), PageRequest.first(10))).value.items)
    }

    @Test
    fun `after a restart a database failure refuses login and a ban loaded before it still applies`(): Unit = runSuspend {
        val ban = banOnFirstStart(TestPlatform(), Duration.ofHours(1))
        fixture.closeDatabases()

        val restarted = TestPlatform()
        val core = PunisherXCore.start(restarted.ports, fixture.punishmentStore())
        val other = PlayerId.of(Realm.ONLINE, UUID.randomUUID())
        assertIs<LoginDecision.Denied>(core.checkLogin(target))
        fixture.closeDatabases()

        assertEquals(ban, assertIs<LoginDecision.Denied>(core.checkLogin(target)).punishment)
        val unknown = assertIs<LoginDecision.Denied>(core.checkLogin(other))
        assertEquals(MessageKeys.LOGIN_STATE_UNAVAILABLE, unknown.message.key)
        assertIs<ReadResult.Unavailable>(core.history(PunishmentTarget.Player(target), PageRequest.first(10)))
    }
}
