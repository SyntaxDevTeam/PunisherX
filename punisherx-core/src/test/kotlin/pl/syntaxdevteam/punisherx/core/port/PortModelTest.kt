package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.EffectStatus
import pl.syntaxdevteam.punisherx.api.platform.CapabilityCatalog
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import java.io.IOException
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

class PortModelTest {

    private val player = PlayerId.of(Realm.ONLINE, UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7"))
    private val address = IpAddress.of(byteArrayOf(203.toByte(), 0, 113, 9))

    @Test
    fun `every connection gets its own session identifier`() {
        assertNotEquals(SessionId.random(), SessionId.random())
        val value = UUID.randomUUID()
        assertEquals(SessionId(value), SessionId(value))
    }

    @Test
    fun `a session names a player and keeps the address out of its text form`() {
        val session = PlayerSession(SessionId.random(), player, "Steve", address, ServerId.of("lobby"), Instant.EPOCH)

        assertFalse(session.toString().contains(address.toString()), session.toString())
        assertFailsWith<IllegalArgumentException> { PlayerSession(SessionId.random(), player, " ", null, null, Instant.EPOCH) }
    }

    @Test
    fun `permission nodes are concrete lowercase paths`() {
        assertEquals("punisherx.cmd.ban", PermissionNode("punisherx.cmd.ban").path)
        assertEquals(PermissionNode("punisherx.bypass.ban"), PermissionNode("punisherx.bypass.ban"))
        listOf("", "punisherx.cmd.*", "punisherx.Cmd.ban", "punisherx..ban", ".punisherx", "punisherx.", "punisherx ban").forEach { path ->
            assertFailsWith<IllegalArgumentException>(path) { PermissionNode(path) }
        }
    }

    @Test
    fun `effect outcomes map onto the reported effect statuses`() {
        assertEquals(
            mapOf(
                EffectOutcome.APPLIED to EffectStatus.APPLIED,
                EffectOutcome.SESSION_ENDED to EffectStatus.SKIPPED_SESSION_ENDED,
                EffectOutcome.FAILED to EffectStatus.FAILED,
            ),
            EffectOutcome.entries.associateWith { it.toStatus() },
        )
    }

    @Test
    fun `storage failures keep the error text out of their text form`() {
        val cause = IOException("jdbc:mysql://db.example:3306/punisherx?password=secret")

        listOf(ReadResult.Unavailable(cause), WriteResult.NotWritten(cause), WriteResult.Unknown(cause)).forEach { result ->
            assertFalse(result.toString().contains("secret"), result.toString())
        }
    }

    @Test
    fun `the platform environment needs a name and a version`() {
        val capabilities = CapabilityCatalog.builder().build()

        assertFailsWith<IllegalArgumentException> { PlatformEnvironment("", "1.21", Path.of("."), capabilities) }
        assertFailsWith<IllegalArgumentException> { PlatformEnvironment("Paper", " ", Path.of("."), capabilities) }
    }
}
