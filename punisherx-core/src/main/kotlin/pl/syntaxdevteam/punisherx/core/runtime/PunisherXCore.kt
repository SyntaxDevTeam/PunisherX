package pl.syntaxdevteam.punisherx.core.runtime

import pl.syntaxdevteam.punisherx.api.PunisherXVersion
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.platform.CapabilityCatalog
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.core.moderation.BanRequest
import pl.syntaxdevteam.punisherx.core.moderation.CachedState
import pl.syntaxdevteam.punisherx.core.moderation.LoginDecision
import pl.syntaxdevteam.punisherx.core.moderation.ModerationSettings
import pl.syntaxdevteam.punisherx.core.moderation.PunishmentService
import pl.syntaxdevteam.punisherx.core.port.HistoryPage
import pl.syntaxdevteam.punisherx.core.port.PageRequest
import pl.syntaxdevteam.punisherx.core.port.PlatformPorts
import pl.syntaxdevteam.punisherx.core.port.PunishmentStore
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import java.util.concurrent.atomic.AtomicBoolean

/** What a running core reports about itself, for diagnostics and for the platform's start-up log. */
class CoreStatus(
    val productVersion: String,
    val platformName: String,
    val platformVersion: String,
    val capabilities: CapabilityCatalog,
) {

    override fun toString(): String = "CoreStatus(PunisherX $productVersion on $platformName $platformVersion)"
}

/**
 * The running PunisherX core: the one entry point a platform adapter starts when its plugin is enabled and stops
 * when it is disabled (decision SK1-15). Platform adapters and tests call the same object; there is no second
 * start-up path.
 *
 * This is the first service of the skeleton: it reports [status] and reads active punishments through the
 * persistence port. Punishment use cases (Skok II) are added here as further methods, not as new entry points.
 * Core does not start threads and does not own the ports; [stop] only ends this object's use of them.
 */
class PunisherXCore private constructor(
    private val ports: PlatformPorts,
    private val store: PunishmentStore,
    settings: ModerationSettings,
) {

    private val punishments = PunishmentService(ports, store, settings)

    private val running = AtomicBoolean(true)

    /** True from [start] until the first [stop]. */
    val isRunning: Boolean
        get() = running.get()

    /** Describes this core and the platform it runs on. */
    fun status(): CoreStatus {
        requireRunning()
        val environment = ports.environment
        return CoreStatus(
            productVersion = PunisherXVersion.current,
            platformName = environment.platformName,
            platformVersion = environment.platformVersion,
            capabilities = environment.capabilities,
        )
    }

    /**
     * Punishments in force for [target] now, by the platform clock. A storage failure is returned as
     * [ReadResult.Unavailable] and never as an empty list, so callers decide whether to fail open or closed.
     */
    suspend fun activePunishments(target: PunishmentTarget): ReadResult<List<Punishment>> {
        requireRunning()
        return store.findActive(target, ports.clock.instant())
    }

    /** Bans an account; see [PunishmentService.ban]. */
    suspend fun ban(request: BanRequest): OperationResult<Punishment> {
        requireRunning()
        return punishments.ban(request)
    }

    /** Decides whether [player] may connect to this node; see [PunishmentService.checkLogin]. */
    suspend fun checkLogin(player: PlayerId): LoginDecision {
        requireRunning()
        return punishments.checkLogin(player)
    }

    /** What memory knows about [target] now, without storage; see [PunishmentService.cachedState]. */
    fun cachedState(target: PunishmentTarget): CachedState {
        requireRunning()
        return punishments.cachedState(target)
    }

    /** Drops the cached snapshot of [target]; adapters call it when the target's session ends. */
    fun forgetCached(target: PunishmentTarget) {
        requireRunning()
        punishments.forgetCached(target)
    }

    /** One page of the history of [target], newest first; see [PunishmentService.history]. */
    suspend fun history(target: PunishmentTarget, page: PageRequest): ReadResult<HistoryPage> {
        requireRunning()
        return punishments.history(target, page)
    }

    /** Ends the use of the ports. Calling it again does nothing; every other method then throws. */
    fun stop() {
        if (running.compareAndSet(true, false)) {
            ports.logger.info("PunisherX core stopped")
        }
    }

    private fun requireRunning() = check(running.get()) { "PunisherX core is stopped" }

    companion object {

        /** Starts core on [ports] with [store] as its persistence and [settings] for the moderation use cases. */
        fun start(
            ports: PlatformPorts,
            store: PunishmentStore,
            settings: ModerationSettings = ModerationSettings(),
        ): PunisherXCore {
            val core = PunisherXCore(ports, store, settings)
            ports.logger.info("PunisherX core started on ${ports.environment}")
            return core
        }
    }
}
