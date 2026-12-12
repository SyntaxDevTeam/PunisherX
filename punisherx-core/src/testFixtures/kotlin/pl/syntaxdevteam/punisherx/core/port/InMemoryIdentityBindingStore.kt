package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.core.identity.IdentityBinding
import java.io.IOException

/**
 * In-memory [IdentityBindingStore] for tests. [unavailable] simulates a storage outage; [raceWinner], when set,
 * is stored by "another node" just before this store's next [bindIfAbsent], so the caller loses the race.
 */
class InMemoryIdentityBindingStore(initial: IdentityBinding? = null) : IdentityBindingStore {

    @Volatile
    var unavailable: Boolean = false

    @Volatile
    var raceWinner: IdentityBinding? = null

    private val lock = Any()
    private var stored: IdentityBinding? = initial

    val current: IdentityBinding?
        get() = synchronized(lock) { stored }

    override suspend fun load(): ReadResult<IdentityBinding?> {
        if (unavailable) return ReadResult.Unavailable(outage())
        return ReadResult.Found(current)
    }

    override suspend fun bindIfAbsent(binding: IdentityBinding): WriteResult<IdentityBinding> {
        if (unavailable) return WriteResult.NotWritten(outage())
        synchronized(lock) {
            raceWinner?.let { winner -> if (stored == null) stored = winner }
            raceWinner = null
            val existing = stored
            if (existing != null) return WriteResult.AlreadyWritten(existing)
            stored = binding
            return WriteResult.Written(binding)
        }
    }

    private fun outage() = IOException("Simulated storage outage")
}
