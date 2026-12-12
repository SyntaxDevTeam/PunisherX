package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import java.time.Instant

/**
 * Result of reading from storage. "Nothing found" is a [Found] with an empty value; [Unavailable] means the
 * answer is unknown and must never be read as "no punishment" (decisions 30, F-01, U-14).
 */
sealed class ReadResult<out T> {

    /** The read succeeded. */
    class Found<out T>(val value: T) : ReadResult<T>() {

        override fun equals(other: Any?): Boolean = other is Found<*> && other.value == value

        override fun hashCode(): Int = value?.hashCode() ?: 0

        override fun toString(): String = "Found($value)"
    }

    /** The read failed; the state is unknown. */
    class Unavailable(val cause: Throwable) : ReadResult<Nothing>() {
        override fun toString(): String = "Unavailable(${cause.javaClass.simpleName})"
    }
}

/**
 * Result of a write. Only [Written] and [AlreadyWritten] mean the data is durably stored (decisions F-05, F-06).
 */
sealed class WriteResult<out T> {

    /** Stored by this call. */
    class Written<out T>(val value: T) : WriteResult<T>() {

        override fun equals(other: Any?): Boolean = other is Written<*> && other.value == value

        override fun hashCode(): Int = value?.hashCode() ?: 0

        override fun toString(): String = "Written($value)"
    }

    /**
     * The operation was already stored by an earlier call with the same [OperationId]; [value] is what that call
     * stored, which may differ from the repeated request. Nothing new was written.
     */
    class AlreadyWritten<out T>(val value: T) : WriteResult<T>() {

        override fun equals(other: Any?): Boolean = other is AlreadyWritten<*> && other.value == value

        override fun hashCode(): Int = value?.hashCode() ?: 0

        override fun toString(): String = "AlreadyWritten($value)"
    }

    /** Storage reported that nothing was stored. */
    class NotWritten(val cause: Throwable) : WriteResult<Nothing>() {
        override fun toString(): String = "NotWritten(${cause.javaClass.simpleName})"
    }

    /**
     * The write was sent but its outcome is unknown (for example the connection broke before the commit was
     * confirmed). Core checks it later by operation identifier instead of repeating it blindly (decision F-06).
     */
    class Unknown(val cause: Throwable) : WriteResult<Nothing>() {
        override fun toString(): String = "Unknown(${cause.javaClass.simpleName})"
    }
}

/**
 * One page of a history read: skip [offset] records counted from the newest, return at most [limit].
 * Offsets count records, so a punishment recorded between two page reads shifts later pages by one; readers
 * that need a stable listing re-read from the first page.
 */
class PageRequest(val offset: Int, val limit: Int) {

    init {
        require(offset >= 0) { "Page offset must not be negative" }
        require(limit in 1..MAX_LIMIT) { "Page limit must be between 1 and $MAX_LIMIT" }
    }

    override fun equals(other: Any?): Boolean = other is PageRequest && other.offset == offset && other.limit == limit

    override fun hashCode(): Int = 31 * offset + limit

    override fun toString(): String = "PageRequest(offset=$offset, limit=$limit)"

    companion object {
        /** Largest page a single read may return. */
        const val MAX_LIMIT: Int = 500

        /** The first [limit] records. */
        fun first(limit: Int): PageRequest = PageRequest(0, limit)
    }
}

/** A page of punishment history, newest first; [hasMore] is `true` when older records follow this page. */
class HistoryPage(val items: List<Punishment>, val hasMore: Boolean) {

    override fun equals(other: Any?): Boolean = other is HistoryPage && other.items == items && other.hasMore == hasMore

    override fun hashCode(): Int = 31 * items.hashCode() + hasMore.hashCode()

    override fun toString(): String = "HistoryPage(${items.size} items, hasMore=$hasMore)"
}

/**
 * Port: durable punishment records (implemented by the storage adapter over SyntaxDB, I.5).
 *
 * Storage keeps data and keeps it consistent; it never decides whether a punishment is allowed and never calls
 * effects (strategy §3.1). Implementations report failures through [ReadResult] and [WriteResult] instead of
 * throwing, run their I/O off game threads and are safe to call concurrently. The same behaviour is checked for
 * every implementation by the `PunishmentStoreContract` test suite (decision 45).
 */
interface PunishmentStore {

    /**
     * Stores [punishment] as the result of [operation], in one transaction. When [operation] was already stored,
     * returns [WriteResult.AlreadyWritten] with the stored punishment and writes nothing, so a retried request
     * never creates a second punishment (strategy §3.4).
     */
    suspend fun insert(punishment: Punishment, operation: OperationId): WriteResult<Punishment>

    /** Returns the punishment [id], or `null` when there is none. */
    suspend fun findById(id: PunishmentId): ReadResult<Punishment?>

    /** Returns the punishment stored by [operation], or `null` when the operation stored nothing. */
    suspend fun findByOperation(operation: OperationId): ReadResult<Punishment?>

    /**
     * Returns the punishments of exactly [target] that are not expired at [at]: no expiry, or an expiry after [at].
     * The issue time is not compared with [at], so a punishment recorded by a node whose clock runs ahead is still
     * returned (decision 54). Session-bound punishments (KICK) are never returned. Every scope is returned;
     * core applies the scope. Several punishments of one type are all returned (decision 12). Order: by issue
     * time, then by the text form of the identifier (the same as unsigned byte order of the UUID).
     */
    suspend fun findActive(target: PunishmentTarget, at: Instant): ReadResult<List<Punishment>>

    /**
     * Returns the history of exactly [target]: every punishment ever recorded for it, of every type and scope,
     * including expired and session-bound ones (decision 10: one identifier for active state and history).
     * Order: newest issue time first, then by the text form of the identifier, descending. Nothing is ever
     * left out because of the current time.
     */
    suspend fun findHistory(target: PunishmentTarget, page: PageRequest): ReadResult<HistoryPage>
}
