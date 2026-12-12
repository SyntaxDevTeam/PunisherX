package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import java.io.IOException
import java.util.Locale

/** In-memory [IdentityObservations] for tests; [unavailable] simulates a storage outage. */
class InMemoryIdentityObservations : IdentityObservations {

    @Volatile
    var unavailable: Boolean = false

    private val lock = Any()
    private val latest = HashMap<PlayerId, IdentityObservation>()
    private val names = HashMap<PlayerId, MutableSet<String>>()

    override suspend fun record(observation: IdentityObservation): WriteResult<ObservationOutcome> {
        if (unavailable) return WriteResult.NotWritten(outage())
        synchronized(lock) {
            names.getOrPut(observation.player) { HashSet() } += observation.name.lowercase(Locale.ROOT)
            val stored = latest[observation.player]
            if (stored != null && stored.observedAt > observation.observedAt) {
                return WriteResult.Written(ObservationOutcome.OLDER_THAN_STORED)
            }
            latest[observation.player] = observation
            return WriteResult.Written(ObservationOutcome.RECORDED)
        }
    }

    override suspend fun latest(player: PlayerId): ReadResult<IdentityObservation?> {
        if (unavailable) return ReadResult.Unavailable(outage())
        return ReadResult.Found(synchronized(lock) { latest[player] })
    }

    override suspend fun findByName(realm: Realm, name: String, limit: Int): ReadResult<List<IdentityObservation>> {
        if (unavailable) return ReadResult.Unavailable(outage())
        val key = name.lowercase(Locale.ROOT)
        val found = synchronized(lock) {
            names.filter { (player, used) -> player.realm == realm && key in used }.keys.map { latest.getValue(it) }
        }
        return ReadResult.Found(found.sortedByDescending { it.observedAt }.take(limit))
    }

    private fun outage() = IOException("Simulated storage outage")
}
