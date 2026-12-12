package pl.syntaxdevteam.punisherx.core.moderation

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.EffectKind
import pl.syntaxdevteam.punisherx.api.operation.EffectReport
import pl.syntaxdevteam.punisherx.api.operation.EffectStatus
import pl.syntaxdevteam.punisherx.api.operation.ErrorCode
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import pl.syntaxdevteam.punisherx.common.message.MessageKeys
import pl.syntaxdevteam.punisherx.core.port.InMemoryPunishmentStore
import pl.syntaxdevteam.punisherx.core.port.TestPlatform
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** BAN slice of the punishment service (II.2a), on fake ports: decision, record, effect and login gate. */
class BanServiceTest {

    private val platform = TestPlatform()
    private val moderator = PlayerId.of(Realm.ONLINE, UUID.fromString("0b1f6c3a-2d4e-4a5b-8c6d-7e8f9a0b1c2d"))
    private val target = PlayerId.of(Realm.ONLINE, UUID.fromString("7c2e9a10-5b3d-4f68-9a1e-2d4c6b8a0f13"))
    private val moderatorActor = Actor.Player(moderator, "Moderator")

    private fun core(settings: ModerationSettings = ModerationSettings()) =
        PunisherXCore.start(platform.ports, platform.store, settings)

    private fun request(
        actor: Actor = Actor.Console,
        duration: PunishmentDuration = PunishmentDuration.permanent(),
        reason: String = "cheating",
        scope: PunishmentScope = PunishmentScope.Network,
        operation: OperationId = OperationId.random(),
    ) = BanRequest(operation, actor, target, duration, reason, scope)

    private fun committed(result: OperationResult<Punishment>): OperationResult.Committed<Punishment> =
        assertIs<OperationResult.Committed<Punishment>>(result)

    private fun rejectedWith(code: ErrorCode, result: OperationResult<Punishment>) {
        assertEquals(code, assertIs<OperationResult.Rejected<Punishment>>(result).error.code)
        assertEquals(emptyList(), platform.store.stored())
        assertEquals(emptyList(), platform.effects.disconnects())
    }

    @Test
    fun `ban by a permitted player is recorded and disconnects the online target`(): Unit = runSuspend {
        platform.permissions.grant(moderator, ModerationPermissions.issue(PunishmentType.BAN))
        platform.sessions.connect(target, "Target")

        val result = committed(core().ban(request(actor = moderatorActor, reason = "  cheating  ")))

        val ban = result.value
        assertEquals(PunishmentType.BAN, ban.type)
        assertEquals(PunishmentTarget.Player(target), ban.target)
        assertEquals("cheating", ban.reason)
        assertEquals(moderatorActor, ban.issuedBy)
        assertEquals(platform.clock.instant(), ban.issuedAt)
        assertNull(ban.expiresAt)
        assertEquals(listOf(ban), platform.store.stored())
        assertEquals(listOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.APPLIED)), result.effects)
        val disconnect = platform.effects.disconnects().single()
        assertEquals(MessageKeys.BAN_SCREEN_PERMANENT, disconnect.reason.key)
        assertEquals("cheating", disconnect.reason.arguments["reason"])
        assertNull(platform.sessions.find(target))
    }

    @Test
    fun `temporary ban expires by the platform clock`(): Unit = runSuspend {
        val core = core()
        val ban = committed(core.ban(request(duration = PunishmentDuration.of(Duration.ofHours(1))))).value

        assertEquals(platform.clock.instant().plus(Duration.ofHours(1)), ban.expiresAt)
        assertIs<LoginDecision.Denied>(core.checkLogin(target))
        platform.clock.advance(Duration.ofMinutes(59))
        val denied = assertIs<LoginDecision.Denied>(core.checkLogin(target))
        assertEquals(MessageKeys.BAN_SCREEN_TEMPORARY, denied.message.key)
        assertEquals(ban.expiresAt.toString(), denied.message.arguments["expires_at"])
        platform.clock.advance(Duration.ofMinutes(1))
        assertTrue(assertIs<LoginDecision.Allowed>(core.checkLogin(target)).stateKnown)
    }

    @Test
    fun `player without the permission or with an unknown answer is refused`(): Unit = runSuspend {
        val core = core()
        val denied = assertIs<OperationResult.Rejected<Punishment>>(core.ban(request(actor = moderatorActor)))
        assertEquals("punisherx.cmd.ban", denied.error.details["permission"])
        rejectedWith(ErrorCode.PERMISSION_DENIED, denied)

        platform.permissions.markUnknown(moderator)
        rejectedWith(ErrorCode.PERMISSION_DENIED, core.ban(request(actor = moderatorActor)))
    }

    @Test
    fun `protection node is only protection and holds for every executor`(): Unit = runSuspend {
        platform.permissions.grant(target, ModerationPermissions.protection(PunishmentType.BAN))
        // Protection grants nothing to its holder (U-2).
        platform.permissions.grant(moderator, ModerationPermissions.protection(PunishmentType.BAN))
        val core = core()

        rejectedWith(ErrorCode.PERMISSION_DENIED, core.ban(request(actor = moderatorActor)))
        rejectedWith(ErrorCode.TARGET_PROTECTED, core.ban(request(actor = Actor.Console)))
        rejectedWith(ErrorCode.TARGET_PROTECTED, core.ban(request(actor = Actor.Integration("AntiCheat"))))
    }

    @Test
    fun `unknown protection of an offline target is not protection`(): Unit = runSuspend {
        platform.permissions.markUnknown(target)

        val result = committed(core().ban(request()))

        assertEquals(listOf(result.value), platform.store.stored())
        assertEquals(emptyList(), result.effects)
    }

    @Test
    fun `blank or too long reason is an invalid request`(): Unit = runSuspend {
        val core = core()
        rejectedWith(ErrorCode.INVALID_REQUEST, core.ban(request(reason = "   ")))
        rejectedWith(ErrorCode.INVALID_REQUEST, core.ban(request(reason = "x".repeat(PunishmentService.MAX_REASON_LENGTH + 1))))
        committed(core.ban(request(reason = "x".repeat(PunishmentService.MAX_REASON_LENGTH))))
    }

    @Test
    fun `storage failure rejects the ban without any effect`(): Unit = runSuspend {
        platform.sessions.connect(target, "Target")
        platform.store.failure = InMemoryPunishmentStore.Failure.UNAVAILABLE

        rejectedWith(ErrorCode.STORAGE_UNAVAILABLE, core().ban(request()))

        assertTrue(platform.sessions.find(target) != null)
    }

    @Test
    fun `lost write confirmation is unknown and a retry with the same operation records one ban`(): Unit = runSuspend {
        platform.sessions.connect(target, "Target")
        val core = core()
        val first = request()
        platform.store.failure = InMemoryPunishmentStore.Failure.WRITE_UNKNOWN

        assertIs<OperationResult.Unknown<Punishment>>(core.ban(first))
        assertEquals(emptyList(), platform.effects.disconnects())

        platform.store.failure = InMemoryPunishmentStore.Failure.NONE
        val retried = committed(core.ban(request(reason = "other text", operation = first.operationId)))

        assertEquals(platform.store.stored().single(), retried.value)
        assertEquals("cheating", retried.value.reason)
        assertEquals(listOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.APPLIED)), retried.effects)
    }

    @Test
    fun `retry after success records nothing new and has no effect without a session`(): Unit = runSuspend {
        platform.sessions.connect(target, "Target")
        val core = core()
        val request = request()

        val first = committed(core.ban(request))
        val second = committed(core.ban(request))

        assertEquals(first.value, second.value)
        assertEquals(1, platform.store.stored().size)
        assertEquals(1, platform.effects.disconnects().size)
        assertEquals(emptyList(), second.effects)
    }

    @Test
    fun `failed disconnect does not undo the recorded ban`(): Unit = runSuspend {
        platform.sessions.connect(target, "Target")
        platform.effects.failing = true

        val result = committed(core().ban(request()))

        assertEquals(listOf(EffectReport(EffectKind.DISCONNECT, EffectStatus.FAILED)), result.effects)
        assertTrue(result.hasIncompleteEffects())
        assertEquals(listOf(result.value), platform.store.stored())
    }

    @Test
    fun `server scoped ban applies only on its server`(): Unit = runSuspend {
        platform.sessions.connect(target, "Target")
        val lobby = ServerId.of("lobby")
        val elsewhere = core(ModerationSettings(localServer = ServerId.of("survival")))

        val result = committed(elsewhere.ban(request(scope = PunishmentScope.Server(lobby))))

        assertEquals(emptyList(), result.effects)
        assertIs<LoginDecision.Allowed>(elsewhere.checkLogin(target))
        assertIs<LoginDecision.Allowed>(core(ModerationSettings(localServer = null)).checkLogin(target))
        assertIs<LoginDecision.Denied>(core(ModerationSettings(localServer = lobby)).checkLogin(target))
    }

    @Test
    fun `login shows the longest of overlapping bans`(): Unit = runSuspend {
        val core = core()
        committed(core.ban(request(duration = PunishmentDuration.of(Duration.ofDays(1)), reason = "short")))
        committed(core.ban(request(reason = "forever")))
        committed(core.ban(request(duration = PunishmentDuration.of(Duration.ofDays(7)), reason = "week")))

        val denied = assertIs<LoginDecision.Denied>(core.checkLogin(target))

        assertEquals("forever", denied.punishment?.reason)
        assertEquals(3, platform.store.stored().size)
    }

    @Test
    fun `unknown state at login follows the configured policy`(): Unit = runSuspend {
        platform.store.failure = InMemoryPunishmentStore.Failure.UNAVAILABLE

        val denied = assertIs<LoginDecision.Denied>(core().checkLogin(target))
        assertEquals(MessageKeys.LOGIN_STATE_UNAVAILABLE, denied.message.key)
        assertNull(denied.punishment)

        val allowed = core(ModerationSettings(unknownStatePolicy = UnknownStatePolicy.ALLOW)).checkLogin(target)
        assertEquals(false, assertIs<LoginDecision.Allowed>(allowed).stateKnown)
    }

    @Test
    fun `ban survives a restart of core on the same store`(): Unit = runSuspend {
        val first = core()
        committed(first.ban(request()))
        first.stop()

        assertIs<LoginDecision.Denied>(core().checkLogin(target))
    }

    @Test
    fun `parallel requests with one operation record one ban, with distinct operations one ban each`() {
        val core = core()
        val shared = request()
        val threads = 8
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val start = CountDownLatch(1)
            val sameOperation = (1..threads).map { pool.submit<OperationResult<Punishment>> { start.await(); runSuspend { core.ban(shared) } } }
            start.countDown()
            val values = sameOperation.map { committed(it.get(10, TimeUnit.SECONDS)).value }.toSet()
            assertEquals(1, values.size)
            assertEquals(1, platform.store.stored().size)

            val distinct = (1..threads).map { pool.submit<OperationResult<Punishment>> { runSuspend { core.ban(request()) } } }
            distinct.forEach { committed(it.get(10, TimeUnit.SECONDS)) }
            assertEquals(1 + threads, platform.store.stored().size)
        } finally {
            pool.shutdown()
        }
    }
}
