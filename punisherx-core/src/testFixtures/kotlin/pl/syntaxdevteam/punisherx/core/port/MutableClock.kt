package pl.syntaxdevteam.punisherx.core.port

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** A clock that stands still until a test moves it. Safe to read from several threads. */
class MutableClock(start: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {

    @Volatile
    private var now: Instant = start

    /** Moves the clock forward by [step]. */
    fun advance(step: Duration) {
        require(!step.isNegative) { "A clock only moves forward: $step" }
        synchronized(this) { now = now.plus(step) }
    }

    /** Sets the clock to [instant], also backwards, to simulate a node with a wrong clock. */
    fun set(instant: Instant) {
        now = instant
    }

    override fun instant(): Instant = now

    override fun getZone(): ZoneId = zone

    /** Returns a view in [zone] that follows this clock when a test moves it. */
    override fun withZone(zone: ZoneId): Clock {
        if (zone == this.zone) return this
        val source = this
        return object : Clock() {
            override fun instant(): Instant = source.instant()

            override fun getZone(): ZoneId = zone

            override fun withZone(zone: ZoneId): Clock = source.withZone(zone)
        }
    }
}
