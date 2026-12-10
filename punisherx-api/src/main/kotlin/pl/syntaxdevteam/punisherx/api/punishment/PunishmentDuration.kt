package pl.syntaxdevteam.punisherx.api.punishment

import java.time.Duration
import java.time.Instant

/**
 * Requested length of a punishment: permanent or a positive time span of at most [MAX_LENGTH].
 *
 * Session-bound types ([PunishmentType.isSessionBound]) take no duration at all.
 */
public sealed class PunishmentDuration {

    /** Returns the expiry of a punishment issued at [issuedAt], or `null` when it never expires. */
    public abstract fun expiresAt(issuedAt: Instant): Instant?

    /** No expiry. */
    public object Permanent : PunishmentDuration() {

        override fun expiresAt(issuedAt: Instant): Instant? = null

        override fun toString(): String = "Permanent"
    }

    /** Expires after [length]. */
    public class Temporary internal constructor(
        /** Positive length, at most [MAX_LENGTH]. */
        public val length: Duration,
    ) : PunishmentDuration() {

        override fun expiresAt(issuedAt: Instant): Instant = issuedAt.plus(length)

        override fun equals(other: Any?): Boolean = other is Temporary && other.length == length

        override fun hashCode(): Int = length.hashCode()

        override fun toString(): String = "Temporary($length)"
    }

    public companion object {

        /**
         * Longest accepted duration: 365 000 days (about 1000 years). Longer values are rejected instead of
         * overflowing; anything this long is effectively permanent. The bound keeps every expiry within the
         * range of epoch milliseconds and SQL date types.
         */
        @JvmField
        public val MAX_LENGTH: Duration = Duration.ofDays(365_000)

        /** Returns the permanent duration. */
        @JvmStatic
        public fun permanent(): PunishmentDuration = Permanent

        /**
         * Returns a duration of [length].
         *
         * @throws IllegalArgumentException when [length] is zero, negative or longer than [MAX_LENGTH].
         */
        @JvmStatic
        public fun of(length: Duration): Temporary {
            require(!length.isNegative && !length.isZero) { "Punishment duration must be positive: $length" }
            require(length <= MAX_LENGTH) { "Punishment duration must not exceed $MAX_LENGTH: $length" }
            return Temporary(length)
        }
    }
}
