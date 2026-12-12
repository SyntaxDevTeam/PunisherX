package pl.syntaxdevteam.punisherx.common.time

import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class DurationTextTest {

    private fun parsed(length: Duration) = DurationText.Parsed(PunishmentDuration.of(length))

    @Test
    fun `reads the 1_x units`() {
        assertEquals(parsed(Duration.ofSeconds(45)), DurationText.parse("45s"))
        assertEquals(parsed(Duration.ofMinutes(30)), DurationText.parse("30m"))
        assertEquals(parsed(Duration.ofHours(12)), DurationText.parse("12h"))
        assertEquals(parsed(Duration.ofDays(7)), DurationText.parse("7d"))
    }

    @Test
    fun `ignores case and surrounding whitespace`() {
        assertEquals(parsed(Duration.ofDays(7)), DurationText.parse(" 7D "))
        assertEquals(parsed(Duration.ofMinutes(5)), DurationText.parse("005m"))
    }

    @Test
    fun `other shapes are not durations`() {
        listOf("", "griefing", "7", "d", "7w", "1h30m", "+5m", "5 m", "1.5h", "m5", "७d").forEach { text ->
            assertEquals(DurationText.NotDuration, DurationText.parse(text), text)
        }
    }

    @Test
    fun `zero and negative values are rejected instead of read as a reason`() {
        listOf("0s", "0d", "000m", "-5m", "-0h").forEach { text ->
            assertEquals(DurationText.OutOfRange(text), DurationText.parse(text), text)
        }
    }

    @Test
    fun `values beyond the maximum length are rejected instead of overflowing`() {
        listOf("365001d", "${Long.MAX_VALUE}d", "${Long.MAX_VALUE}s", "99999999999999999999s").forEach { text ->
            assertEquals(DurationText.OutOfRange(text), DurationText.parse(text), text)
        }
        assertEquals(parsed(PunishmentDuration.MAX_LENGTH), DurationText.parse("365000d"))
    }
}
