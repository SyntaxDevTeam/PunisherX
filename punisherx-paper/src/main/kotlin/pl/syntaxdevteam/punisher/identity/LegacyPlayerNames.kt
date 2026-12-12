package pl.syntaxdevteam.punisher.identity

import org.bukkit.Server
import pl.syntaxdevteam.punisher.players.PlayerIPManager
import java.util.Locale
import java.util.UUID

/** Player data from before the join registry was introduced. The index is built once per reload. */
internal class LegacyPlayerNames(
    private val server: Server,
    cachedPlayers: () -> List<PlayerIPManager.PlayerInfo>,
) {
    private data class Candidate(val uuid: UUID, val observedJoin: Boolean)

    private val byName by lazy {
        val joined = cachedPlayers().mapNotNull { record ->
            val uuid = runCatching { UUID.fromString(record.playerUUID) }.getOrNull()
                ?.takeIf { it.toString().equals(record.playerUUID, ignoreCase = true) }
            uuid?.let { it to record.playerName }
        }.toMap()
        val names = joined.toMutableMap()
        // Bukkit supplies known names where available, including players with world data.
        // Prefer those names over older IP cache entries for the same UUID.
        server.offlinePlayers.forEach { player -> player.name?.let { names[player.uniqueId] = it } }
        names.entries.groupBy(
            { it.value.lowercase(Locale.ROOT) },
            { Candidate(it.key, it.key in joined) },
        )
    }

    fun find(normalizedName: String): Set<UUID> =
        byName[normalizedName].orEmpty().mapNotNullTo(mutableSetOf()) { candidate ->
            val player = server.getOfflinePlayer(candidate.uuid)
            val matchingName = player.name?.equals(normalizedName, ignoreCase = true) ?: true
            // A server profile alone is not evidence that a player actually joined.
            candidate.uuid.takeIf { matchingName && (candidate.observedJoin || player.hasPlayedBefore()) }
        }
}
