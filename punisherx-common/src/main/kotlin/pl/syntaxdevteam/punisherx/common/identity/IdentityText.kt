package pl.syntaxdevteam.punisherx.common.identity

import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import java.util.UUID

/**
 * Reads identifiers typed by users: address literals, UUIDs and player nicknames.
 *
 * This is the only text parser for these values, used by every platform (decision 34, TZ-07). It never resolves
 * names (no DNS, no Mojang lookups): text that is not a literal is not an address.
 */
object IdentityText {

    private val UUID_FORMAT = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val PLAYER_NAME = Regex("[A-Za-z0-9_]{3,16}")
    private const val IPV6_GROUPS = 8

    /**
     * Returns the address written as an IPv4 or IPv6 literal, or `null` for any other text.
     *
     * IPv4 is four decimal octets without leading zeros (`010.0.0.1` is rejected, as it reads as octal in some
     * tools). IPv6 accepts `::` once, an embedded IPv4 tail and a zone after `%` (dropped, as [IpAddress] has no
     * zone). Surrounding whitespace is ignored. An IPv4-mapped IPv6 literal gives the IPv4 address.
     */
    fun parseAddress(text: String): IpAddress? {
        val literal = text.trim()
        return when {
            literal.contains(':') -> parseIpv6(literal)?.let(IpAddress::of)
            literal.contains('.') -> parseIpv4(literal)?.let(IpAddress::of)
            else -> null
        }
    }

    /**
     * Returns the UUID written in the canonical 8-4-4-4-12 hexadecimal form (any letter case), or `null`.
     * Shortened forms accepted by [UUID.fromString], such as `1-2-3-4-5`, are rejected.
     */
    fun parseUuid(text: String): UUID? {
        val value = text.trim()
        return if (UUID_FORMAT.matches(value)) UUID.fromString(value) else null
    }

    /** Whether [text] has the form of a Minecraft nickname: 3–16 letters, digits or `_` (the 1.x rule, TZ-03). */
    fun isPlayerName(text: String): Boolean = PLAYER_NAME.matches(text)

    private fun parseIpv4(text: String): ByteArray? {
        val parts = text.split('.')
        if (parts.size != 4) return null
        val bytes = ByteArray(4)
        parts.forEachIndexed { index, part ->
            if (part.isEmpty() || part.length > 3 || !part.all { it in '0'..'9' }) return null
            if (part.length > 1 && part[0] == '0') return null
            val value = part.toInt()
            if (value > 255) return null
            bytes[index] = value.toByte()
        }
        return bytes
    }

    private fun parseIpv6(text: String): ByteArray? {
        val zoneStart = text.indexOf('%')
        if (zoneStart == 0 || zoneStart == text.length - 1) return null
        val address = if (zoneStart > 0) text.substring(0, zoneStart) else text

        val gap = address.indexOf("::")
        if (gap >= 0 && address.indexOf("::", gap + 1) >= 0) return null
        val head = if (gap >= 0) address.substring(0, gap) else address
        val tail = if (gap >= 0) address.substring(gap + 2) else ""
        val headGroups = groups(head, allowIpv4Tail = gap < 0) ?: return null
        val tailGroups = groups(tail, allowIpv4Tail = true) ?: return null

        val total = headGroups.size + tailGroups.size
        if (gap < 0 && total != IPV6_GROUPS) return null
        if (gap >= 0 && total > IPV6_GROUPS - 1) return null

        val all = IntArray(IPV6_GROUPS)
        headGroups.forEachIndexed { index, value -> all[index] = value }
        tailGroups.forEachIndexed { index, value -> all[IPV6_GROUPS - tailGroups.size + index] = value }
        val bytes = ByteArray(16)
        all.forEachIndexed { index, value ->
            bytes[2 * index] = (value shr 8).toByte()
            bytes[2 * index + 1] = value.toByte()
        }
        return bytes
    }

    /** Splits a colon-separated run of hex groups; an IPv4 tail counts as two groups. Empty text is no groups. */
    private fun groups(text: String, allowIpv4Tail: Boolean): List<Int>? {
        if (text.isEmpty()) return emptyList()
        val parts = text.split(':')
        val result = ArrayList<Int>(IPV6_GROUPS)
        parts.forEachIndexed { index, part ->
            if (index == parts.lastIndex && part.contains('.')) {
                if (!allowIpv4Tail) return null
                val ipv4 = parseIpv4(part) ?: return null
                result += ((ipv4[0].toInt() and 0xff) shl 8) or (ipv4[1].toInt() and 0xff)
                result += ((ipv4[2].toInt() and 0xff) shl 8) or (ipv4[3].toInt() and 0xff)
                return result
            }
            if (part.isEmpty() || part.length > 4) return null
            if (!part.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
            result += part.toInt(16)
        }
        return result
    }
}
