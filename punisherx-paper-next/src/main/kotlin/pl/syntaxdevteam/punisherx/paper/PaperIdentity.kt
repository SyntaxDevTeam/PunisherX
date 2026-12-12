package pl.syntaxdevteam.punisherx.paper

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.AuthoritySetting
import pl.syntaxdevteam.punisherx.core.identity.ForwardingState
import pl.syntaxdevteam.punisherx.core.identity.IdentityContext
import pl.syntaxdevteam.punisherx.core.identity.IdentitySettings
import pl.syntaxdevteam.punisherx.core.port.CoreLogger
import pl.syntaxdevteam.punisherx.core.port.IdentityObservation
import pl.syntaxdevteam.punisherx.core.port.IdentityObservations
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock

/** Inputs of the identity policy as Paper sees them (decision SK2-02). The rules themselves live in core. */
internal object PaperIdentity {

    /** Paper global configuration, relative to the server directory (default `--paper-settings-directory`). */
    private const val PAPER_GLOBAL = "config/paper-global.yml"
    private const val SPIGOT = "spigot.yml"

    /**
     * Whether proxy forwarding is configured on this server: Velocity modern forwarding in Paper or BungeeCord
     * forwarding in Spigot. A missing or unreadable file, or a key without a value, means the server cannot tell.
     */
    fun forwarding(serverDirectory: Path): ForwardingState =
        forwarding(
            velocity = flag(serverDirectory.resolve(PAPER_GLOBAL), "proxies.velocity.enabled"),
            bungeeCord = flag(serverDirectory.resolve(SPIGOT), "settings.bungeecord"),
        )

    fun forwarding(velocity: Boolean?, bungeeCord: Boolean?): ForwardingState = when {
        velocity == true || bungeeCord == true -> ForwardingState.VERIFIED
        velocity == false && bungeeCord == false -> ForwardingState.ABSENT
        else -> ForwardingState.UNKNOWN
    }

    /** Reads `identity.authority` and `identity.realm`; returns an error text instead when a value is invalid. */
    fun settings(config: ConfigurationSection): Result<IdentitySettings> {
        val authorityText = config.getString("identity.authority")
        val authority = AuthoritySetting.parse(authorityText)
            ?: return Result.failure(IllegalArgumentException("identity.authority '$authorityText' is not auto, online, offline or trusted-proxy"))
        val realmText = config.getString("identity.realm")?.trim()?.takeIf { it.isNotEmpty() }
        val realm = realmText?.let { text ->
            runCatching { Realm.of(text) }.getOrElse {
                return Result.failure(IllegalArgumentException("identity.realm '$text' is not a valid realm id"))
            }
        }
        return Result.success(IdentitySettings(authority, realm))
    }

    private fun flag(file: Path, path: String): Boolean? {
        if (!Files.isRegularFile(file)) return null
        val yaml = YamlConfiguration()
        return try {
            yaml.load(file.toFile())
            if (yaml.isBoolean(path)) yaml.getBoolean(path) else null
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Records the nickname of every player who joins in the observation registry (TZ-05). The write runs on the
 * storage pool; a failure is only logged, because the registry gives hints and never blocks a join.
 */
internal class IdentityObserver(
    private val context: IdentityContext,
    private val observations: IdentityObservations,
    private val clock: Clock,
    private val logger: CoreLogger,
) : Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        val observation = IdentityObservation(
            PlayerId.of(context.realm, player.uniqueId),
            player.name,
            context.authority,
            clock.instant(),
        )
        launchDetached(
            block = { observations.record(observation) },
            onResult = { result ->
                when (result) {
                    is WriteResult.NotWritten -> logger.warn("Could not record the name of ${player.name}: ${result.cause}")
                    is WriteResult.Unknown -> logger.warn("Recording the name of ${player.name} may have failed: ${result.cause}")
                    else -> Unit
                }
            },
            onFailure = { logger.error("Recording the name of ${player.name} failed", it) },
        )
    }
}
