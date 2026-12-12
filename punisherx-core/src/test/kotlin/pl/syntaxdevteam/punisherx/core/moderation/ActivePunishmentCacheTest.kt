package pl.syntaxdevteam.punisherx.core.moderation

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.core.port.MutableClock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Consistency rules of the active punishment cache (SK2-04, §8 rules 1–5 and 7). */
class ActivePunishmentCacheTest {

    private val clock = MutableClock(Instant.parse("2026-12-12T12:00:00Z"))
    private val maxStateAge = Duration.ofSeconds(60)
    private val cache = ActivePunishmentCache(clock, maxStateAge, capacity = 3)

    private fun player(n: Int) = PunishmentTarget.Player(PlayerId.of(Realm.ONLINE, UUID(0, n.toLong())))

    private val target = player(1)

    private fun ban(
        expiresAt: Instant? = null,
        type: PunishmentType = PunishmentType.BAN,
        on: PunishmentTarget = target,
    ) = Punishment(PunishmentId.of(UUID.randomUUID()), type, on, PunishmentScope.Network, "reason", Actor.Console, clock.instant(), expiresAt)

    private fun known(state: CachedState) = assertIs<CachedState.Known>(state)

    @Test
    fun `nothing cached is unknown, an empty load is a reliable empty state`() {
        assertEquals(CachedState.Unknown, cache.snapshot(target))

        assertTrue(cache.completeLoad(target, cache.beginLoad(), emptyList()))

        val state = known(cache.snapshot(target))
        assertEquals(emptyList(), state.active)
        assertTrue(state.reliable)
    }

    @Test
    fun `a snapshot stops being reliable after max-state-age but keeps known punishments until their expiry`() {
        val permanent = ban()
        val temporary = ban(expiresAt = clock.instant().plus(Duration.ofMinutes(10)))
        cache.completeLoad(target, cache.beginLoad(), listOf(permanent, temporary))

        clock.advance(maxStateAge)
        assertTrue(known(cache.snapshot(target)).reliable)

        clock.advance(Duration.ofSeconds(1))
        val stale = known(cache.snapshot(target))
        assertFalse(stale.reliable)
        assertEquals(listOf(permanent, temporary), stale.active)

        clock.advance(Duration.ofMinutes(10))
        assertEquals(listOf(permanent), known(cache.snapshot(target)).active)
    }

    @Test
    fun `a commit without a snapshot is known but not reliable`() {
        val committed = ban()

        cache.recordCommitted(committed)

        val state = known(cache.snapshot(target))
        assertEquals(listOf(committed), state.active)
        assertFalse(state.reliable)
    }

    @Test
    fun `a load begun before a commit never hides it`() {
        val ticket = cache.beginLoad()
        val committed = ban()
        cache.recordCommitted(committed)

        assertFalse(cache.completeLoad(target, ticket, emptyList()))

        assertEquals(listOf(committed), known(cache.snapshot(target)).active)
    }

    @Test
    fun `a commit merges into a reliable snapshot and a repeated commit is stored once`() {
        cache.completeLoad(target, cache.beginLoad(), emptyList())
        val committed = ban()

        cache.recordCommitted(committed)
        cache.recordCommitted(committed)

        val state = known(cache.snapshot(target))
        assertEquals(listOf(committed), state.active)
        assertTrue(state.reliable)
    }

    @Test
    fun `an older load does not replace a newer one`() {
        val older = cache.beginLoad()
        clock.advance(Duration.ofSeconds(5))
        val newerBan = ban()
        cache.completeLoad(target, cache.beginLoad(), listOf(newerBan))

        assertFalse(cache.completeLoad(target, older, emptyList()))

        assertEquals(listOf(newerBan), known(cache.snapshot(target)).active)
    }

    @Test
    fun `session-bound punishments are never cached`() {
        cache.recordCommitted(ban(type = PunishmentType.KICK))
        assertEquals(CachedState.Unknown, cache.snapshot(target))

        cache.completeLoad(target, cache.beginLoad(), listOf(ban(type = PunishmentType.KICK)))
        assertEquals(emptyList(), known(cache.snapshot(target)).active)
    }

    @Test
    fun `capacity evicts the least recently used target and a load racing an evicted commit is dropped`() {
        val ticket = cache.beginLoad()
        cache.recordCommitted(ban(on = player(2)))
        cache.completeLoad(player(3), cache.beginLoad(), emptyList())
        cache.completeLoad(player(4), cache.beginLoad(), emptyList())
        cache.snapshot(player(2))
        cache.completeLoad(player(5), cache.beginLoad(), emptyList())

        assertEquals(3, cache.size())
        assertEquals(CachedState.Unknown, cache.snapshot(player(3)))
        assertIs<CachedState.Known>(cache.snapshot(player(2)))

        cache.forget(player(2))
        assertFalse(cache.completeLoad(player(2), ticket, emptyList()))
        assertEquals(CachedState.Unknown, cache.snapshot(player(2)))
    }

    @Test
    fun `invalid settings are refused`() {
        assertFailsWith<IllegalArgumentException> { ActivePunishmentCache(clock, Duration.ZERO, 1) }
        assertFailsWith<IllegalArgumentException> { ActivePunishmentCache(clock, maxStateAge, 0) }
        assertFailsWith<IllegalArgumentException> { ModerationSettings(maxStateAge = Duration.ofMinutes(11)) }
    }
}
