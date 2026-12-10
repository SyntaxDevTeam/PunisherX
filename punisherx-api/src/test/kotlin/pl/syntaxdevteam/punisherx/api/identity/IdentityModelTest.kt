package pl.syntaxdevteam.punisherx.api.identity

import java.net.InetAddress
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class IdentityModelTest {

    private val uuid = UUID.fromString("5a1c8a5e-1b1f-3c11-9c35-1f3a7e2d4b10")

    @Test
    fun `realm accepts the 1_x identifier format`() {
        assertEquals("survival-1.eu_west", Realm.of("survival-1.eu_west").id)
        assertSame(Realm.ONLINE, Realm.of("online"))
        assertEquals(Realm.of("offline"), Realm.of("offline"))
    }

    @Test
    fun `realm rejects identifiers outside the format`() {
        listOf("", "Online", "-offline", "a b", "x".repeat(65), "realm!").forEach { id ->
            assertFailsWith<IllegalArgumentException>(id) { Realm.of(id) }
        }
        Realm.of("x".repeat(64))
    }

    @Test
    fun `the same uuid in different realms is a different player`() {
        val online = PlayerId.of(Realm.ONLINE, uuid)
        val offline = PlayerId.of(Realm.of("offline"), uuid)

        assertNotEquals(online, offline)
        assertEquals(online, PlayerId.of(Realm.of("online"), uuid))
        assertEquals("online:$uuid", online.toString())
    }

    @Test
    fun `ipv4 address keeps dotted form`() {
        val address = IpAddress.of(byteArrayOf(192.toByte(), 0, 2, 1))

        assertEquals(IpAddress.Family.IPV4, address.family)
        assertEquals("192.0.2.1", address.toString())
    }

    @Test
    fun `ipv4-mapped ipv6 address is the ipv4 address`() {
        val mapped = ByteArray(16).also {
            it[10] = -1
            it[11] = -1
            it[12] = 198.toByte()
            it[13] = 51
            it[14] = 100
            it[15] = 7
        }

        val address = IpAddress.of(mapped)

        assertEquals(IpAddress.Family.IPV4, address.family)
        assertEquals(IpAddress.of(byteArrayOf(198.toByte(), 51, 100, 7)), address)
        assertEquals("198.51.100.7", address.toString())
    }

    @Test
    fun `ipv6 text follows rfc 5952`() {
        val cases = mapOf(
            "2001:db8:0:0:0:0:2:1" to "2001:db8::2:1",
            "2001:db8:0:1:1:1:1:1" to "2001:db8:0:1:1:1:1:1",
            "2001:0:0:1:0:0:0:1" to "2001:0:0:1::1",
            "2001:db8:0:0:1:0:0:1" to "2001:db8::1:0:0:1",
            "0:0:0:0:0:0:0:1" to "::1",
            "0:0:0:0:0:0:0:0" to "::",
            "2001:DB8:AAAA:0:0:0:0:0" to "2001:db8:aaaa::",
            "fe80:0:0:0:0:0:0:abcd" to "fe80::abcd",
        )

        cases.forEach { (literal, canonical) ->
            assertEquals(canonical, IpAddress.of(InetAddress.getByName(literal)).toString(), literal)
        }
    }

    @Test
    fun `scoped ipv6 address drops the zone`() {
        val scoped = java.net.Inet6Address.getByAddress(null, InetAddress.getByName("fe80::1").address, 3)

        assertEquals(IpAddress.of(InetAddress.getByName("fe80::1")), IpAddress.of(scoped))
    }

    @Test
    fun `address value is independent of the caller array`() {
        val bytes = byteArrayOf(203.toByte(), 0, 113, 9)
        val address = IpAddress.of(bytes)
        bytes[3] = 10
        address.toByteArray()[3] = 11

        assertEquals("203.0.113.9", address.toString())
    }

    @Test
    fun `address must have 4 or 16 bytes`() {
        listOf(0, 3, 5, 15, 17).forEach { size ->
            assertFailsWith<IllegalArgumentException>("$size bytes") { IpAddress.of(ByteArray(size)) }
        }
    }

    @Test
    fun `actors validate their identifiers`() {
        val player = PlayerId.of(Realm.ONLINE, uuid)

        assertEquals(Actor.Player(player, "Steve"), Actor.Player(player, "Steve"))
        assertFailsWith<IllegalArgumentException> { Actor.Player(player, " ") }
        assertEquals("warn-escalation", Actor.Automatic("warn-escalation").component)
        assertFailsWith<IllegalArgumentException> { Actor.Automatic("Warn Escalation") }
        assertFailsWith<IllegalArgumentException> { Actor.Integration("") }
        assertNotEquals<Actor>(Actor.Console, Actor.Integration("console"))
    }
}
