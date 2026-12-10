package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.platform.CapabilityCatalog
import java.nio.file.Path
import java.time.Clock

/**
 * What the platform tells core about itself when the plugin starts.
 *
 * [platformName] and [platformVersion] are for diagnostics only; behaviour depends on [capabilities], never on a
 * name or version (decision 43). [dataDirectory] is the plugin folder; core keeps its local files there.
 */
class PlatformEnvironment(
    val platformName: String,
    val platformVersion: String,
    val dataDirectory: Path,
    val capabilities: CapabilityCatalog,
) {

    init {
        require(platformName.isNotBlank()) { "Platform name must not be blank" }
        require(platformVersion.isNotBlank()) { "Platform version must not be blank" }
    }

    override fun toString(): String = "PlatformEnvironment($platformName $platformVersion)"
}

/**
 * Everything a platform adapter hands to core (strategy §3.3): one object, so a new platform plugs in by
 * supplying these ports and nothing else, and a test can run core with in-memory fakes.
 *
 * Lifecycle: the adapter builds the ports when the plugin is enabled, starts core with them and stops core when
 * the plugin is disabled, before the ports become unusable. Time always comes from [clock] (decision 62); core
 * never reads the system clock directly, so expiry is testable. Storage is not a platform port: the product
 * assembles it next to these ports ([PunishmentStore]).
 */
class PlatformPorts(
    val environment: PlatformEnvironment,
    val clock: Clock,
    val sessions: PlayerSessions,
    val permissions: PermissionChecker,
    val effects: PlayerEffects,
    val messages: MessageDelivery,
    val scheduler: TaskScheduler,
    val logger: CoreLogger,
)
