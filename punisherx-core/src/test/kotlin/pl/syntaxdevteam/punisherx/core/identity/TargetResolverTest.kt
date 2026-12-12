package pl.syntaxdevteam.punisherx.core.identity

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.common.identity.IdentityText
import pl.syntaxdevteam.punisherx.core.port.FakePlayerSessions
import pl.syntaxdevteam.punisherx.core.port.IdentityObservation
import pl.syntaxdevteam.punisherx.core.port.InMemoryIdentityObservations
import pl.syntaxdevteam.punisherx.core.port.MutableClock
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class TargetResolverTest {

    private val now = Instant.parse("2026-12-12T12:00:00Z")
    private val survival = Realm.of("survival")
    private val context = IdentityContext(IdentityAuthority.OFFLINE, survival)
    private val sessions = FakePlayerSessions(MutableClock(now))
    private val observations = InMemoryIdentityObservations()
    private val resolver = TargetResolver(context, sessions, observations)

    private val players = setOf(PunishmentTarget.Kind.PLAYER)
    private val both = setOf(PunishmentTarget.Kind.PLAYER, PunishmentTarget.Kind.ADDRESS)
    private val uuid = UUID.fromString("0f1e2d3c-4b5a-4968-8776-655443322110")

    private fun resolve(text: String, accepts: Set<PunishmentTarget.Kind> = players) = runSuspend { resolver.resolve(text, accepts) }

    private fun observe(player: PlayerId, name: String, minutesAgo: Long) = runSuspend {
        observations.record(IdentityObservation(player, name, IdentityAuthority.OFFLINE, now.minus(Duration.ofMinutes(minutesAgo))))
    }

    @Test
    fun `an address literal is an address target only where addresses are accepted`() {
        val resolved = assertIs<TargetResolution.Resolved>(resolve("::ffff:10.0.0.7", both))
        assertEquals(PunishmentTarget.Address(IdentityText.parseAddress("10.0.0.7")!!), resolved.target)
        assertEquals(ResolutionSource.ADDRESS_LITERAL, resolved.source)
        assertEquals(TargetResolution.Invalid("10.0.0.7", InvalidTarget.ADDRESS_NOT_ACCEPTED), resolve("10.0.0.7"))
        assertEquals(
            TargetResolution.Invalid("Steve", InvalidTarget.PLAYER_NOT_ACCEPTED),
            resolve("Steve", setOf(PunishmentTarget.Kind.ADDRESS)),
        )
    }

    @Test
    fun `a uuid belongs to this node's realm unless a realm is written`() {
        val local = assertIs<TargetResolution.Resolved>(resolve(uuid.toString().uppercase()))
        assertEquals(PunishmentTarget.Player(PlayerId.of(survival, uuid)), local.target)
        assertEquals(ResolutionSource.EXPLICIT_ID, local.source)
        assertNull(local.session)

        val online = assertIs<TargetResolution.Resolved>(resolve("online:$uuid"))
        assertEquals(PunishmentTarget.Player(PlayerId.of(Realm.ONLINE, uuid)), online.target)
        assertEquals(TargetResolution.Invalid("Online:$uuid", InvalidTarget.NOT_A_TARGET), resolve("Online:$uuid"))
    }

    @Test
    fun `an explicit uuid reports the current session of the account`() {
        val session = sessions.connect(PlayerId.of(survival, uuid), "Steve")
        assertEquals(session, assertIs<TargetResolution.Resolved>(resolve(uuid.toString())).session)
    }

    @Test
    fun `a nickname of exactly one current session resolves to it`() {
        val session = sessions.connect(PlayerId.of(survival, uuid), "Steve")
        val resolved = assertIs<TargetResolution.Resolved>(resolve(" steve "))
        assertEquals(PunishmentTarget.Player(session.player), resolved.target)
        assertEquals(ResolutionSource.ONLINE_SESSION, resolved.source)
        assertSame(session, resolved.session)
    }

    @Test
    fun `a nickname used by sessions from two realms is ambiguous`() {
        sessions.connect(PlayerId.of(survival, uuid), "Steve")
        sessions.connect(PlayerId.of(Realm.ONLINE, UUID.randomUUID()), "STEVE")
        assertEquals(2, assertIs<TargetResolution.Ambiguous>(resolve("Steve")).sessions.size)
    }

    @Test
    fun `text that is no target is invalid and an unseen nickname unknown`() {
        assertEquals(TargetResolution.Invalid("St eve", InvalidTarget.NOT_A_TARGET), resolve("St eve"))
        assertEquals(TargetResolution.Invalid("example.com", InvalidTarget.NOT_A_TARGET), resolve("example.com", both))
        assertEquals(TargetResolution.Unknown("Nobody"), resolve("Nobody"))
    }

    @Test
    fun `an offline nickname needs confirmation, with renamed accounts last`() {
        val renamed = PlayerId.of(survival, UUID.randomUUID())
        val current = PlayerId.of(survival, UUID.randomUUID())
        observe(renamed, "Steve", 120)
        observe(renamed, "Stefan", 60)
        observe(current, "Steve", 90)
        observe(PlayerId.of(Realm.ONLINE, UUID.randomUUID()), "Steve", 1)

        val unconfirmed = assertIs<TargetResolution.Unconfirmed>(resolve("Steve"))
        assertEquals(listOf(current, renamed), unconfirmed.candidates.map { it.player })
        assertEquals(listOf(true, false), unconfirmed.candidates.map { it.usesName("Steve") })
        assertEquals("Stefan", unconfirmed.candidates[1].currentName)
    }

    @Test
    fun `confirmation picks an offered candidate and nothing else`() {
        val candidate = PlayerId.of(survival, UUID.randomUUID())
        observe(candidate, "Steve", 10)
        val unconfirmed = assertIs<TargetResolution.Unconfirmed>(resolve("Steve"))

        val confirmed = resolver.confirm(unconfirmed, candidate)
        assertEquals(PunishmentTarget.Player(candidate), confirmed?.target)
        assertEquals(ResolutionSource.CONFIRMED_OBSERVATION, confirmed?.source)
        assertNull(resolver.confirm(unconfirmed, PlayerId.of(survival, UUID.randomUUID())))
    }

    @Test
    fun `a registry outage is unavailable, never unknown`() {
        observations.unavailable = true
        assertIs<TargetResolution.Unavailable>(resolve("Steve"))
        sessions.connect(PlayerId.of(survival, uuid), "Steve")
        assertIs<TargetResolution.Resolved>(resolve("Steve"))
    }
}
