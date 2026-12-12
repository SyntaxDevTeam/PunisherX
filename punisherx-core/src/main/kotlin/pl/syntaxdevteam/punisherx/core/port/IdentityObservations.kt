package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.common.identity.IdentityText
import pl.syntaxdevteam.punisherx.core.identity.IdentityAuthority
import java.time.Instant

/**
 * One sighting of an account under a nickname: who connected, with which name, vouched for by whom, and when.
 * Nicknames change and can be reused by another account later, so an observation is a hint, never an identifier
 * (decision 32, TZ-05).
 */
data class IdentityObservation(
    val player: PlayerId,
    val name: String,
    val authority: IdentityAuthority,
    val observedAt: Instant,
) {

    init {
        require(IdentityText.isPlayerName(name)) { "Observed name must be a Minecraft nickname" }
    }
}

/** Effect of [IdentityObservations.record]. */
enum class ObservationOutcome {
    /** The observation is the newest one of its account and is now its current name. */
    RECORDED,

    /** A newer observation was already stored; the name was added to the account's name history only. */
    OLDER_THAN_STORED,
}

/**
 * Port: the registry of observed nicknames per account (implemented over SyntaxDB, II.1b).
 *
 * The registry never merges accounts: the same nickname seen with two UUIDs stays two accounts, and an older
 * observation never replaces a newer current name, whatever order concurrent writes arrive in. It only feeds
 * suggestions that a moderator confirms explicitly ([pl.syntaxdevteam.punisherx.core.identity.TargetResolver]).
 * The same behaviour is checked for every implementation by the `IdentityObservationsContract` suite.
 */
interface IdentityObservations {

    /** Stores [observation]; safe to call concurrently for the same account. */
    suspend fun record(observation: IdentityObservation): WriteResult<ObservationOutcome>

    /** Returns the newest observation of [player], or `null` when the account was never seen. */
    suspend fun latest(player: PlayerId): ReadResult<IdentityObservation?>

    /**
     * Returns, for each account in [realm] ever seen with [name] (ignoring case), its newest observation, which
     * may carry a different name when the account changed it later. Order: newest first, at most [limit] entries.
     */
    suspend fun findByName(realm: Realm, name: String, limit: Int): ReadResult<List<IdentityObservation>>
}
