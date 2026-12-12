package pl.syntaxdevteam.punisherx.common.identity

import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IdentityTextTest {

    private fun address(text: String) = IdentityText.parseAddress(text)?.toString()

    @Test
    fun `reads IPv4 literals`() {
        assertEquals("192.168.0.1", address("192.168.0.1"))
        assertEquals("0.0.0.0", address(" 0.0.0.0 "))
        assertEquals("255.255.255.255", address("255.255.255.255"))
        assertEquals(IpAddress.Family.IPV4, IdentityText.parseAddress("10.0.0.1")?.family)
    }

    @Test
    fun `reads IPv6 literals in canonical form`() {
        assertEquals("2001:db8::1", address("2001:0DB8:0000:0000:0000:0000:0000:0001"))
        assertEquals("::1", address("::1"))
        assertEquals("::", address("::"))
        assertEquals("1:2:3:4:5:6:7:0", address("1:2:3:4:5:6:7::"))
        assertEquals("fe80::1", address("fe80::1%eth0"))
        assertEquals("::102:304", address("::1.2.3.4"))
        assertEquals("2001:db8::a00:1", address("2001:db8:0:0:0:0:10.0.0.1"))
    }

    @Test
    fun `an IPv4-mapped IPv6 literal is the IPv4 address`() {
        assertEquals("10.1.2.3", address("::ffff:10.1.2.3"))
        assertEquals("10.1.2.3", address("::FFFF:0a01:0203"))
    }

    @Test
    fun `other text is not an address and nothing is resolved`() {
        listOf(
            "", "localhost", "example.com", "1.2.3", "1.2.3.4.5", "256.0.0.1", "01.2.3.4", "1.2.3.-4", "1.2.3.4 5",
            "1::2::3", ":1:2:3:4:5:6:7", "1:2:3:4:5:6:7:8:9", "1:2:3:4:5:6:7", "12345::1", "g::1", "1:2:3:4:5:6:7::8",
            "::1.2.3", "1.2.3.4::", "%eth0", "fe80::1%", "[::1]", "Steve",
        ).forEach { assertNull(IdentityText.parseAddress(it), it) }
    }

    @Test
    fun `reads canonical UUIDs only`() {
        val uuid = UUID.fromString("0f1e2d3c-4b5a-4968-8776-655443322110")
        assertEquals(uuid, IdentityText.parseUuid("0f1e2d3c-4b5a-4968-8776-655443322110"))
        assertEquals(uuid, IdentityText.parseUuid("0F1E2D3C-4B5A-4968-8776-655443322110"))
        listOf("1-2-3-4-5", "0f1e2d3c4b5a49688776655443322110", "0f1e2d3c-4b5a-4968-8776-65544332211", "Steve")
            .forEach { assertNull(IdentityText.parseUuid(it), it) }
    }

    @Test
    fun `knows the nickname form`() {
        assertTrue(IdentityText.isPlayerName("Steve_01"))
        assertTrue(IdentityText.isPlayerName("abc"))
        listOf("ab", "a".repeat(17), "Ste ve", "Stéve", "Steve-1", "").forEach { assertFalse(IdentityText.isPlayerName(it), it) }
    }
}
