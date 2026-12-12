package pl.syntaxdevteam.punisherx.core.moderation

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.common.message.MessageKeys
import pl.syntaxdevteam.punisherx.core.port.HistoryPage
import pl.syntaxdevteam.punisherx.core.port.InMemoryPunishmentStore.Failure
import pl.syntaxdevteam.punisherx.core.port.PageRequest
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.TestPlatform
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** BAN slice, II.2b: history reads and the cache of active punishments when storage fails (F-01, F-02). */
class BanCacheAndHistoryTest {

    private val platform = TestPlatform()
    private val target = PlayerId.of(Realm.ONLINE, UUID.fromString("7c2e9a10-5b3d-4f68-9a1e-2d4c6b8a0f13"))
    private val targetKey = PunishmentTarget.Player(target)

    private fun core(policy: UnknownStatePolicy = UnknownStatePolicy.DENY) =
        PunisherXCore.start(platform.ports, platform.store, ModerationSettings(unknownStatePolicy = policy))

    private suspend fun PunisherXCore.banFor(duration: Duration?, reason: String = "cheating"): Punishment {
        val length = if (duration == null) PunishmentDuration.permanent() else PunishmentDuration.of(duration)
        val result = ban(BanRequest(OperationId.random(), Actor.Console, target, length, reason))
        return assertIs<OperationResult.Committed<Punishment>>(result).value
    }

    private fun refusedAsUnavailable(decision: LoginDecision) {
        val denied = assertIs<LoginDecision.Denied>(decision)
        assertEquals(MessageKeys.LOGIN_STATE_UNAVAILABLE, denied.message.key)
        assertNull(denied.punishment)
    }

    @Test
    fun `a ban known from the cache refuses login during an outage until its own expiry`(): Unit = runSuspend {
        val core = core(UnknownStatePolicy.ALLOW)
        val ban = core.banFor(Duration.ofHours(2))
        platform.store.failure = Failure.UNAVAILABLE

        platform.clock.advance(Duration.ofHours(1))
        assertEquals(ban, assertIs<LoginDecision.Denied>(core.checkLogin(target)).punishment)
        assertEquals(listOf(ban), assertIs<CachedState.Known>(core.cachedState(targetKey)).active)

        platform.clock.advance(Duration.ofHours(1))
        assertEquals(false, assertIs<LoginDecision.Allowed>(core.checkLogin(target)).stateKnown)
        assertEquals(emptyList(), assertIs<CachedState.Known>(core.cachedState(targetKey)).active)
    }

    @Test
    fun `a ban loaded at login is enforced from the cache after storage fails`(): Unit = runSuspend {
        val writer = core()
        val ban = writer.banFor(null)
        val reader = core()
        assertIs<LoginDecision.Denied>(reader.checkLogin(target))

        platform.store.failure = Failure.UNAVAILABLE
        platform.clock.advance(Duration.ofDays(30))

        assertEquals(ban, assertIs<LoginDecision.Denied>(reader.checkLogin(target)).punishment)
    }

    @Test
    fun `a reliable cached state admits during a short outage, a stale one falls back to the policy`(): Unit = runSuspend {
        val core = core()
        assertTrue(assertIs<LoginDecision.Allowed>(core.checkLogin(target)).stateKnown)
        platform.store.failure = Failure.UNAVAILABLE

        platform.clock.advance(ModerationSettings.DEFAULT_MAX_STATE_AGE)
        assertTrue(assertIs<LoginDecision.Allowed>(core.checkLogin(target)).stateKnown)

        platform.clock.advance(Duration.ofSeconds(1))
        refusedAsUnavailable(core.checkLogin(target))
    }

    @Test
    fun `without anything cached an outage follows the policy`(): Unit = runSuspend {
        platform.store.failure = Failure.UNAVAILABLE

        refusedAsUnavailable(core().checkLogin(target))
        assertEquals(CachedState.Unknown, core().cachedState(targetKey))
    }

    @Test
    fun `an expired ban does not refuse login and a new ban is seen without a restart`(): Unit = runSuspend {
        val core = core()
        core.banFor(Duration.ofMinutes(5))
        platform.clock.advance(Duration.ofMinutes(5))
        assertTrue(assertIs<LoginDecision.Allowed>(core.checkLogin(target)).stateKnown)

        val second = core.banFor(Duration.ofMinutes(5), reason = "again")
        platform.store.failure = Failure.UNAVAILABLE

        assertEquals(second, assertIs<LoginDecision.Denied>(core.checkLogin(target)).punishment)
    }

    @Test
    fun `forgetting a target drops what memory knew`(): Unit = runSuspend {
        val core = core()
        core.banFor(null)
        core.forgetCached(targetKey)
        platform.store.failure = Failure.UNAVAILABLE

        refusedAsUnavailable(core.checkLogin(target))
    }

    @Test
    fun `history lists bans newest first, including expired ones, and reports outages`(): Unit = runSuspend {
        val core = core()
        val first = core.banFor(Duration.ofMinutes(1), reason = "first")
        platform.clock.advance(Duration.ofMinutes(2))
        val second = core.banFor(null, reason = "second")

        val page = assertIs<ReadResult.Found<HistoryPage>>(core.history(targetKey, PageRequest.first(10))).value
        assertEquals(HistoryPage(listOf(second, first), hasMore = false), page)
        val firstPage = assertIs<ReadResult.Found<HistoryPage>>(core.history(targetKey, PageRequest.first(1))).value
        assertEquals(listOf(second), firstPage.items)
        assertTrue(firstPage.hasMore)

        platform.store.failure = Failure.UNAVAILABLE
        assertIs<ReadResult.Unavailable>(core.history(targetKey, PageRequest.first(10)))
        assertFalse(platform.store.stored().isEmpty())
    }
}
