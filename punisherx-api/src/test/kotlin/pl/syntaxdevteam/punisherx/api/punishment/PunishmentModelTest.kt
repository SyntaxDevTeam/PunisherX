package pl.syntaxdevteam.punisherx.api.punishment

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PunishmentModelTest {

    private val issuedAt = Instant.parse("2026-12-10T12:00:00Z")
    private val player = PunishmentTarget.Player(PlayerId.of(Realm.ONLINE, UUID.fromString("0f6e1c52-8d2a-4c3e-9a1b-7d5e3f2a1c40")))
    private val address = PunishmentTarget.Address(IpAddress.of(byteArrayOf(192.toByte(), 0, 2, 44)))

    private fun punishment(
        type: PunishmentType = PunishmentType.BAN,
        target: PunishmentTarget = player,
        expiresAt: Instant? = issuedAt.plus(Duration.ofHours(1)),
    ) = Punishment(
        id = PunishmentId.of(UUID.fromString("3b0c6a8e-2f4d-4e1a-8c7b-9d6e5f4a3b21")),
        type = type,
        target = target,
        scope = PunishmentScope.Network,
        reason = "griefing",
        issuedBy = Actor.Console,
        issuedAt = issuedAt,
        expiresAt = expiresAt,
    )

    @Test
    fun `only BAN_IP targets an address`() {
        PunishmentType.entries.forEach { type ->
            val expectedKind = if (type == PunishmentType.BAN_IP) PunishmentTarget.Kind.ADDRESS else PunishmentTarget.Kind.PLAYER
            assertEquals(expectedKind, type.targetKind, type.name)
        }
        assertFailsWith<IllegalArgumentException> { punishment(type = PunishmentType.BAN, target = address) }
        assertFailsWith<IllegalArgumentException> { punishment(type = PunishmentType.BAN_IP, target = player) }
        punishment(type = PunishmentType.BAN_IP, target = address)
    }

    @Test
    fun `only KICK is session-bound and it takes no expiry`() {
        assertEquals(listOf(PunishmentType.KICK), PunishmentType.entries.filter { it.isSessionBound })
        assertFailsWith<IllegalArgumentException> { punishment(type = PunishmentType.KICK) }

        val kick = punishment(type = PunishmentType.KICK, expiresAt = null)

        assertFalse(kick.isPermanent)
        assertFalse(kick.isInEffectAt(issuedAt))
    }

    @Test
    fun `expiry must be after the issue time`() {
        assertFailsWith<IllegalArgumentException> { punishment(expiresAt = issuedAt) }
        assertFailsWith<IllegalArgumentException> { punishment(expiresAt = issuedAt.minusSeconds(1)) }
    }

    @Test
    fun `temporary punishment is in effect from issue until expiry`() {
        val ban = punishment(expiresAt = issuedAt.plusSeconds(60))

        assertFalse(ban.isInEffectAt(issuedAt.minusMillis(1)))
        assertTrue(ban.isInEffectAt(issuedAt))
        assertTrue(ban.isInEffectAt(issuedAt.plusSeconds(59)))
        assertFalse(ban.isInEffectAt(issuedAt.plusSeconds(60)))
        assertFalse(ban.isPermanent)
    }

    @Test
    fun `permanent punishment has no expiry`() {
        val ban = punishment(expiresAt = null)

        assertTrue(ban.isPermanent)
        assertTrue(ban.isInEffectAt(issuedAt.plus(Duration.ofDays(365_000))))
    }

    @Test
    fun `text form leaves out the reason and the full address`() {
        val text = punishment(type = PunishmentType.BAN_IP, target = address).toString()

        assertFalse("griefing" in text, text)
        assertFalse("192.0.2.44" in text, text)
    }

    @Test
    fun `duration must be positive and at most the maximum`() {
        assertFailsWith<IllegalArgumentException> { PunishmentDuration.of(Duration.ZERO) }
        assertFailsWith<IllegalArgumentException> { PunishmentDuration.of(Duration.ofSeconds(-1)) }
        assertFailsWith<IllegalArgumentException> { PunishmentDuration.of(PunishmentDuration.MAX_LENGTH.plusNanos(1)) }

        assertEquals(PunishmentDuration.MAX_LENGTH, PunishmentDuration.of(PunishmentDuration.MAX_LENGTH).length)
        assertEquals(PunishmentDuration.of(Duration.ofMinutes(5)), PunishmentDuration.of(Duration.ofSeconds(300)))
    }

    @Test
    fun `duration gives the expiry of a punishment`() {
        assertNull(PunishmentDuration.permanent().expiresAt(issuedAt))
        assertSame(PunishmentDuration.Permanent, PunishmentDuration.permanent())
        assertEquals(issuedAt.plus(Duration.ofDays(7)), PunishmentDuration.of(Duration.ofDays(7)).expiresAt(issuedAt))
        // The longest duration still fits epoch milliseconds for any realistic issue time.
        PunishmentDuration.of(PunishmentDuration.MAX_LENGTH).expiresAt(issuedAt).toEpochMilli()
    }

    @Test
    fun `server scope applies on its server only and network everywhere`() {
        val lobby = ServerId.of("lobby")
        val survival = ServerId.of("survival-1")

        assertTrue(PunishmentScope.Network.appliesTo(lobby))
        assertTrue(PunishmentScope.Server(lobby).appliesTo(lobby))
        assertFalse(PunishmentScope.Server(lobby).appliesTo(survival))
        assertEquals(PunishmentScope.Server(ServerId.of("lobby")), PunishmentScope.Server(lobby))
        assertEquals("network", PunishmentScope.Network.toString())
    }

    @Test
    fun `server id uses the identifier format and reserves network`() {
        listOf("", "Lobby", "network", "lobby 1", "-lobby", "x".repeat(65)).forEach { id ->
            assertFailsWith<IllegalArgumentException>(id) { ServerId.of(id) }
        }
        assertEquals("eu.survival_2", ServerId.of("eu.survival_2").id)
    }
}
