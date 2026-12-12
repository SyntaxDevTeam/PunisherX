package pl.syntaxdevteam.punisherx.core.moderation

import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** What memory knows about the punishments of one target, read without touching storage (F-01, F-02). */
sealed class CachedState {

    /** Nothing is known about the target. Never read as "no punishment" (U-14). */
    object Unknown : CachedState() {
        override fun toString(): String = "Unknown"
    }

    /**
     * [active] are the punishments known to be in effect at the time of the read, by their own `expiresAt`
     * (never by the age of the cache entry). [reliable] is `true` when the snapshot is a complete storage read
     * not older than `max-state-age`, so a punishment missing from [active] is really not there; otherwise only
     * the listed punishments are certain (decision §3 "wiarygodny stan").
     */
    class Known(val active: List<Punishment>, val reliable: Boolean) : CachedState() {
        override fun toString(): String = "Known(${active.size} active, reliable=$reliable)"
    }
}

/**
 * In-memory snapshots of active punishments per target (strategy §6 Skok II, decision SK2-04). Storage stays the
 * authority: the cache only holds what a successful storage read or a confirmed commit returned, and it never
 * turns a failed read into an empty state.
 *
 * Consistency rules: a load takes a [LoadTicket] before it reads storage, and its result is dropped when a commit
 * for the same target was recorded after the ticket (or the information about such a commit was evicted), so a
 * slow load never hides a newer punishment. Commits merge into the snapshot. Expiry is checked on every read
 * against the punishment's `expiresAt`; there is no time-based eviction, and a permanent punishment never
 * disappears because of the cache. The number of targets is bounded by [capacity], least recently used first.
 *
 * Thread-safe; all methods are short and non-blocking apart from one lock.
 */
class ActivePunishmentCache(
    private val clock: Clock,
    private val maxStateAge: Duration,
    private val capacity: Int,
) {

    init {
        require(!maxStateAge.isNegative && !maxStateAge.isZero) { "max-state-age must be positive" }
        require(capacity >= 1) { "Cache capacity must be at least 1" }
    }

    /** Taken before a storage read; ties the read's result to the commits recorded before it began. */
    class LoadTicket internal constructor(internal val sequence: Long, internal val startedAt: Instant)

    /**
     * [loadedAt] is the start of the storage read the snapshot is based on, or `null` when the entry only holds
     * punishments from commits seen on this node (incomplete: absence proves nothing).
     */
    private class Entry(val punishments: List<Punishment>, val loadedAt: Instant?, val revision: Long)

    private val lock = Any()
    private var sequence = 0L
    private var evictedRevision = 0L
    private val entries = object : LinkedHashMap<PunishmentTarget, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PunishmentTarget, Entry>): Boolean {
            if (size <= capacity) return false
            evictedRevision = maxOf(evictedRevision, eldest.value.revision)
            return true
        }
    }

    /** Starts a load; pass the ticket to [completeLoad] with what storage returned. */
    fun beginLoad(): LoadTicket = synchronized(lock) { LoadTicket(sequence, clock.instant()) }

    /**
     * Publishes [active], the result of a successful storage read for [target] begun with [ticket]. Returns
     * `false` when the result was dropped because a newer commit for the target is known (rule 5 of §8).
     */
    fun completeLoad(target: PunishmentTarget, ticket: LoadTicket, active: List<Punishment>): Boolean =
        synchronized(lock) {
            val current = entries[target]
            val newerCommit = if (current != null) current.revision > ticket.sequence else evictedRevision > ticket.sequence
            if (newerCommit) return false
            if (current?.loadedAt != null && current.loadedAt.isAfter(ticket.startedAt)) return false
            entries[target] = Entry(active.filterNot { it.type.isSessionBound }, ticket.startedAt, ticket.sequence)
            true
        }

    /** Merges [punishment], confirmed as stored, into the snapshot of its target (creating an incomplete one). */
    fun recordCommitted(punishment: Punishment) {
        if (punishment.type.isSessionBound) return
        synchronized(lock) {
            val revision = ++sequence
            val current = entries[punishment.target]
            entries[punishment.target] = if (current == null) {
                Entry(listOf(punishment), null, revision)
            } else {
                Entry(current.punishments.filterNot { it.id == punishment.id } + punishment, current.loadedAt, revision)
            }
        }
    }

    /** What is known about [target] now. A read counts as use for the eviction order. */
    fun snapshot(target: PunishmentTarget): CachedState {
        val now = clock.instant()
        val entry = synchronized(lock) { entries[target] } ?: return CachedState.Unknown
        val reliable = entry.loadedAt != null && !now.isAfter(entry.loadedAt.plus(maxStateAge))
        return CachedState.Known(entry.punishments.filter { it.isInEffectAt(now) }, reliable)
    }

    /**
     * Drops the snapshot of [target], for example when its session ends. A load already in progress may still
     * publish a snapshot afterwards; it is correct and is evicted like any other entry.
     */
    fun forget(target: PunishmentTarget) {
        synchronized(lock) {
            entries.remove(target)?.let { evictedRevision = maxOf(evictedRevision, it.revision) }
        }
    }

    /** Number of targets with a snapshot. */
    fun size(): Int = synchronized(lock) { entries.size }
}
