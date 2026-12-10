package pl.syntaxdevteam.punisherx.api.identity

import java.net.InetAddress

/**
 * IPv4 or IPv6 address in canonical form.
 *
 * Canonical form means that one network address has exactly one value: an IPv4-mapped IPv6 address
 * (`::ffff:a.b.c.d`) is the IPv4 address `a.b.c.d`, and an IPv6 scope (zone) is dropped. [toString] returns
 * dotted decimal for IPv4 and the RFC 5952 text for IPv6 (lowercase, no leading zeros, the longest run of
 * zero groups shortened to `::`).
 *
 * Values are built from address bytes or from an [InetAddress]; parsing text typed by users is a separate,
 * validated step outside the public model.
 */
public class IpAddress private constructor(private val octets: ByteArray) {

    /** Address family. */
    public enum class Family { IPV4, IPV6 }

    /** Family of this address after canonicalization. */
    public val family: Family
        get() = if (octets.size == IPV4_LENGTH) Family.IPV4 else Family.IPV6

    /** Copy of the canonical address bytes: 4 for IPv4, 16 for IPv6. */
    public fun toByteArray(): ByteArray = octets.copyOf()

    /** Canonical text of the address. */
    override fun toString(): String = if (family == Family.IPV4) ipv4Text() else ipv6Text()

    override fun equals(other: Any?): Boolean = other is IpAddress && other.octets.contentEquals(octets)

    override fun hashCode(): Int = octets.contentHashCode()

    private fun ipv4Text(): String = octets.joinToString(".") { (it.toInt() and 0xff).toString() }

    private fun ipv6Text(): String {
        val groups = IntArray(IPV6_LENGTH / 2) { ((octets[2 * it].toInt() and 0xff) shl 8) or (octets[2 * it + 1].toInt() and 0xff) }
        // RFC 5952 4.2: shorten the longest run of at least two zero groups; on a tie, the first run.
        var bestStart = -1
        var bestLength = 1
        var index = 0
        while (index < groups.size) {
            if (groups[index] != 0) {
                index++
                continue
            }
            val start = index
            while (index < groups.size && groups[index] == 0) index++
            if (index - start > bestLength) {
                bestStart = start
                bestLength = index - start
            }
        }
        if (bestStart < 0) return groups.joinToString(":") { Integer.toHexString(it) }
        val head = groups.copyOfRange(0, bestStart).joinToString(":") { Integer.toHexString(it) }
        val tail = groups.copyOfRange(bestStart + bestLength, groups.size).joinToString(":") { Integer.toHexString(it) }
        return "$head::$tail"
    }

    public companion object {

        private const val IPV4_LENGTH = 4
        private const val IPV6_LENGTH = 16

        /**
         * Returns the address with the given bytes (4 for IPv4, 16 for IPv6).
         *
         * @throws IllegalArgumentException when the array has another length.
         */
        @JvmStatic
        public fun of(bytes: ByteArray): IpAddress {
            require(bytes.size == IPV4_LENGTH || bytes.size == IPV6_LENGTH) {
                "IP address must have 4 or 16 bytes, got ${bytes.size}"
            }
            if (bytes.size == IPV6_LENGTH && isIpv4Mapped(bytes)) {
                return IpAddress(bytes.copyOfRange(IPV6_LENGTH - IPV4_LENGTH, IPV6_LENGTH))
            }
            return IpAddress(bytes.copyOf())
        }

        /** Returns the canonical form of [address]; no name resolution takes place. */
        @JvmStatic
        public fun of(address: InetAddress): IpAddress = of(address.address)

        private fun isIpv4Mapped(bytes: ByteArray): Boolean =
            (0 until 10).all { bytes[it].toInt() == 0 } && bytes[10].toInt() == -1 && bytes[11].toInt() == -1
    }
}
