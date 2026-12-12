package pl.syntaxdevteam.punisherx.common.time

import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import java.time.Duration

/**
 * Reads punishment durations typed by users in the 1.x format: a whole number followed by one unit,
 * `s` (seconds), `m` (minutes), `h` (hours) or `d` (days), case-insensitive, for example `30m` or `7D`.
 *
 * Text that only looks like a duration is never silently accepted: zero, negative values, numbers that
 * overflow and lengths above [PunishmentDuration.MAX_LENGTH] are [OutOfRange] (1.x accepted zero and could
 * overflow, U-59). Text of another shape is [NotDuration], so a command can treat it as the start of the reason.
 */
object DurationText {

    /** Result of [parse]. */
    sealed interface Result

    /** A valid duration. */
    data class Parsed(val duration: PunishmentDuration.Temporary) : Result

    /** The text has the shape of a duration but its value is not allowed. */
    data class OutOfRange(val text: String) : Result

    /** The text is not a duration. */
    data object NotDuration : Result

    private val SHAPE = Regex("(-?)([0-9]+)([smhd])")

    /** Parses [text]; surrounding whitespace is ignored. */
    fun parse(text: String): Result {
        val match = SHAPE.matchEntire(text.trim().lowercase()) ?: return NotDuration
        val (sign, digits, unit) = match.destructured
        val amount = digits.toLongOrNull() ?: return OutOfRange(text)
        if (sign.isNotEmpty() || amount == 0L) return OutOfRange(text)
        val seconds = try {
            Math.multiplyExact(amount, unitSeconds(unit.single()))
        } catch (_: ArithmeticException) {
            return OutOfRange(text)
        }
        val length = Duration.ofSeconds(seconds)
        if (length > PunishmentDuration.MAX_LENGTH) return OutOfRange(text)
        return Parsed(PunishmentDuration.of(length))
    }

    private fun unitSeconds(unit: Char): Long = when (unit) {
        's' -> 1L
        'm' -> 60L
        'h' -> 3_600L
        'd' -> 86_400L
        else -> error("Unit '$unit' is excluded by the pattern")
    }
}
