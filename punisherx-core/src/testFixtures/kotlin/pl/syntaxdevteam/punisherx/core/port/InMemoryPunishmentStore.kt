package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import java.io.IOException
import java.time.Instant

/**
 * [PunishmentStore] kept in memory, for tests of core. Passes `PunishmentStoreContract`.
 *
 * [failure] simulates a storage outage: reads return [ReadResult.Unavailable] and writes return the chosen
 * failure without storing anything ([Failure.WRITE_UNKNOWN] stores the punishment, like a commit whose
 * confirmation was lost).
 */
class InMemoryPunishmentStore : PunishmentStore {

    /** Simulated storage failure. */
    enum class Failure {
        /** Storage works. */
        NONE,

        /** Reads fail; writes report [WriteResult.NotWritten] and store nothing. */
        UNAVAILABLE,

        /** Reads fail; writes are stored but report [WriteResult.Unknown]. */
        WRITE_UNKNOWN,
    }

    @Volatile
    var failure: Failure = Failure.NONE

    private val lock = Any()
    private val byId = LinkedHashMap<PunishmentId, Punishment>()
    private val byOperation = HashMap<OperationId, PunishmentId>()

    /** Every stored punishment, in insertion order, whatever [failure] is set to. */
    fun stored(): List<Punishment> = synchronized(lock) { byId.values.toList() }

    override suspend fun insert(punishment: Punishment, operation: OperationId): WriteResult<Punishment> {
        val failureNow = failure
        if (failureNow == Failure.UNAVAILABLE) return WriteResult.NotWritten(outage())
        synchronized(lock) {
            byOperation[operation]?.let { existing -> return WriteResult.AlreadyWritten(byId.getValue(existing)) }
            check(punishment.id !in byId) { "Punishment ${punishment.id} is already stored by another operation" }
            byId[punishment.id] = punishment
            byOperation[operation] = punishment.id
        }
        return if (failureNow == Failure.WRITE_UNKNOWN) WriteResult.Unknown(outage()) else WriteResult.Written(punishment)
    }

    override suspend fun findById(id: PunishmentId): ReadResult<Punishment?> =
        read { byId[id] }

    override suspend fun findByOperation(operation: OperationId): ReadResult<Punishment?> =
        read { byOperation[operation]?.let(byId::get) }

    override suspend fun findActive(target: PunishmentTarget, at: Instant): ReadResult<List<Punishment>> =
        read {
            byId.values
                .filter { it.target == target && !it.type.isSessionBound && (it.expiresAt?.isAfter(at) ?: true) }
                .sortedWith(compareBy<Punishment> { it.issuedAt }.thenBy { it.id.value.toString() })
        }

    override suspend fun findHistory(target: PunishmentTarget, page: PageRequest): ReadResult<HistoryPage> =
        read {
            val all = byId.values
                .filter { it.target == target }
                .sortedWith(compareByDescending<Punishment> { it.issuedAt }.thenByDescending { it.id.value.toString() })
            val items = all.drop(page.offset).take(page.limit)
            HistoryPage(items, all.size > page.offset + items.size)
        }

    private fun <T> read(query: () -> T): ReadResult<T> {
        if (failure != Failure.NONE) return ReadResult.Unavailable(outage())
        return ReadResult.Found(synchronized(lock, query))
    }

    private fun outage() = IOException("Simulated storage outage")
}
