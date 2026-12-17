package pl.syntaxdevteam.punisher

import pl.syntaxdevteam.punisher.compatibility.bedrock.BedrockIntegration
import pl.syntaxdevteam.punisher.compatibility.bedrock.ProxyAddresses
import org.bukkit.Bukkit
import pl.syntaxdevteam.core.permission.RoleBundles
import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.java.JavaPlugin
import pl.syntaxdevteam.core.SyntaxCore
import pl.syntaxdevteam.core.logging.Logger
import pl.syntaxdevteam.core.manager.PluginManagerX
import pl.syntaxdevteam.core.platform.ServerEnvironment
import pl.syntaxdevteam.core.stats.StatsCollector
import pl.syntaxdevteam.core.update.GitHubSource
import pl.syntaxdevteam.core.update.ModrinthSource
import pl.syntaxdevteam.punisher.api.PunisherXApi
import pl.syntaxdevteam.punisher.basic.*
import pl.syntaxdevteam.punisher.bridge.OnlinePunishmentWatcher
import pl.syntaxdevteam.punisher.bridge.ProxyBridgeMessenger
import pl.syntaxdevteam.punisher.commands.CommandManager
import pl.syntaxdevteam.punisher.common.CommandLoggerPlugin
import pl.syntaxdevteam.punisher.common.ConfigManager
import pl.syntaxdevteam.punisher.common.PunishmentActionExecutor
import pl.syntaxdevteam.punisher.compatibility.VersionChecker
import pl.syntaxdevteam.punisher.compatibility.VersionCompatibility
import pl.syntaxdevteam.punisher.compatibility.platform.SchedulerAdapter
import pl.syntaxdevteam.punisher.config.ConfigurationValidationException
import pl.syntaxdevteam.punisher.config.ConfigurationPreflight
import pl.syntaxdevteam.punisher.config.ConfigurationValidationReport
import pl.syntaxdevteam.punisher.databases.*
import pl.syntaxdevteam.punisher.gui.GuiPunishmentService
import pl.syntaxdevteam.punisher.gui.GuiSearchService
import pl.syntaxdevteam.punisher.gui.materials.GuiMaterialResolver
import pl.syntaxdevteam.punisher.hooks.DiscordBridge
import pl.syntaxdevteam.punisher.hooks.DiscordWebhook
import pl.syntaxdevteam.punisher.hooks.HookHandler
import pl.syntaxdevteam.punisher.identity.PunisherXIdentityMigrationService
import pl.syntaxdevteam.punisher.listeners.PlayerJoinListener
import pl.syntaxdevteam.punisher.loader.PluginRegistrations
import pl.syntaxdevteam.punisher.loader.PluginInitializer
import pl.syntaxdevteam.punisher.players.*
import pl.syntaxdevteam.punisher.reports.ReportService
import pl.syntaxdevteam.punisher.stats.FastStatsBridge
import pl.syntaxdevteam.punisher.teleport.SafeTeleportService
import pl.syntaxdevteam.punisher.templates.PunishTemplateManager
import java.util.UUID
import java.io.File
import org.bukkit.command.CommandSender
import org.bukkit.plugin.ServicePriority
import pl.syntaxdevteam.punisher.books.BookManager
import pl.syntaxdevteam.punisher.gui.GuiRuntime
import pl.syntaxdevteam.punisher.identity.IdentityNotResolvedException
import pl.syntaxdevteam.punisher.identity.IdentityResolution
import pl.syntaxdevteam.punisher.identity.IdentitySettings
import pl.syntaxdevteam.punisher.identity.LegacyPlayerNames
import pl.syntaxdevteam.punisher.identity.PlayerIdentity
import pl.syntaxdevteam.punisher.identity.PlayerIdentityDirectory
import pl.syntaxdevteam.punisher.messages.PunisherMessages

class PunisherX : JavaPlugin(), Listener {
    private val fastStatsBridge: FastStatsBridge by lazy {
        FastStatsBridge(this, "face5edae5524c9d98184b87d9f48aeb")
    }

    @Volatile
    var commandsRegistered: Boolean = false
    private lateinit var pluginInitializer: PluginInitializer

    lateinit var logger: Logger
    val bookManager = BookManager()

    fun nameMetadata(name: String, colorKey: String) = if (::hookHandler.isInitialized) hookHandler.nameMetadata(name, colorKey) else null

    lateinit var messageHandler: PunisherMessages
    lateinit var pluginsManager: PluginManagerX

    lateinit var pluginConfig: FileConfiguration
    lateinit var statsCollector: StatsCollector

    lateinit var punishmentChecker: PunishmentChecker
    lateinit var playerJoinListener: PlayerJoinListener

    @Volatile
    lateinit var databaseHandler: DatabaseHandler
    lateinit var timeHandler: TimeHandler
    lateinit var geoIPHandler: GeoIPHandler
    lateinit var punishmentManager: PunishmentManager
    lateinit var cache: PunishmentCache
    lateinit var punishmentActionBarNotifier: PunishmentActionBarNotifier
    lateinit var punisherXApi: PunisherXApi
    lateinit var hookHandler: HookHandler
    lateinit var discordWebhook: DiscordWebhook
    lateinit var commandLoggerPlugin: CommandLoggerPlugin
    lateinit var commandManager: CommandManager
    lateinit var playerIPManager: PlayerIPManager
    lateinit var versionChecker: VersionChecker
    lateinit var versionCompatibility: VersionCompatibility
    lateinit var guiMaterialResolver: GuiMaterialResolver
    lateinit var guiPunishmentService: GuiPunishmentService
    lateinit var guiSearchService: GuiSearchService
    lateinit var actionExecutor: PunishmentActionExecutor
    lateinit var schedulerAdapter: SchedulerAdapter
    lateinit var safeTeleportService: SafeTeleportService
    lateinit var cfg: ConfigManager
    lateinit var proxyBridgeMessenger: ProxyBridgeMessenger
    lateinit var onlinePunishmentWatcher: OnlinePunishmentWatcher
    lateinit var punishTemplateManager: PunishTemplateManager
    lateinit var discordBridge: DiscordBridge
    val reportService: ReportService by lazy(LazyThreadSafetyMode.NONE) { ReportService(this) }

    /** roles.yml roles as punisherx.role.<role> (SyntaxCore role bundles); null while disabled. */
    private var roleBundles: RoleBundles? = null

    override fun onEnable() {
        SyntaxCore.registerUpdateSources(
            GitHubSource("SyntaxDevTeam/PunisherX"),
            ModrinthSource("VCNRcwC2")
        )
        SyntaxCore.init(this, versionType = "paper")
        localPlayerSkins.initialize(File(dataFolder, "skin-cache"))

        // First boot must leave an editable default file, even if identity validation fails.
        // Bukkit only copies the bundled config when the file does not already exist.
        saveDefaultConfig()

        // Language YAML is deliberately excluded here: MessageHandler must be able to
        // preserve a broken translation and start on its bundled in-memory fallback.
        val startupValidation = validateConfiguration(includeLanguageFiles = false)
        if (!startupValidation.valid) {
            startupValidation.issues.forEach { issue ->
                super.getLogger().severe(
                    "[Config validation] ${startupValidation.relativePath(issue.file)}: ${issue.error}"
                )
            }
            super.getLogger().severe("PunisherX startup aborted. No existing configuration was migrated. Fix the reported settings and restart the server.")
            server.pluginManager.disablePlugin(this)
            return
        }

        initializePlugin()
        server.servicesManager.register(
            PunisherXIdentityMigrationService::class.java,
            PunisherXIdentityMigrationService(this),
            this,
            ServicePriority.Normal,
        )
        roleBundles = RoleBundles(this, "punisherx").also { it.start() }
        versionChecker.checkAndLog()
        fastStatsBridge.ready()
    }

    /**
     * Validates runtime YAML files without modifying them.
     */
    fun validateConfiguration(includeLanguageFiles: Boolean = true): ConfigurationValidationReport =
        ConfigurationPreflight(this).validate(includeLanguageFiles)

    /**
     * Reloads PunisherX only after a successful read-only YAML preflight.
     * If validation fails, the currently running plugin instance remains untouched.
     */
    fun onReload() {
        val validation = validateConfiguration()
        if (!validation.valid) {
            validation.issues.forEach { issue ->
                logger.err("[Config validation] ${validation.relativePath(issue.file)}: ${issue.error}")
            }
            throw ConfigurationValidationException(
                "Reload aborted before applying changes: ${validation.compactMessage()}"
            )
        }
        reloadMyConfig()
        roleBundles?.reload()
    }

    override fun onDisable() {
        roleBundles?.close()
        roleBundles = null
        identityDirectory = null
        legacyPlayerNames = null
        if (::databaseHandler.isInitialized) server.onlinePlayers.forEach {
            databaseHandler.updateJailClock(it.uniqueId.toString(), pause = true)
        }
        localPlayerSkins.close()
        HandlerList.unregisterAll(this as Plugin)
        cancelPluginTasks()
        server.servicesManager.unregisterAll(this)
        val _ = runCatching { fastStatsBridge.shutdown() }
        if (::pluginInitializer.isInitialized) {
            pluginInitializer.onDisable()
        }
        if (this::proxyBridgeMessenger.isInitialized) {
            val _ = runCatching { proxyBridgeMessenger.unregisterChannel() }
        }
    }

    val guiRuntime = GuiRuntime(this)
    val localPlayerSkins = LocalPlayerSkins()

    @Volatile private var identityDirectory: PlayerIdentityDirectory? = null
    private var legacyPlayerNames: LegacyPlayerNames? = null

    val playerIdentities: PlayerIdentityDirectory
        get() = requireNotNull(identityDirectory) { "Identity directory is not initialized" }

    fun resetPlayerIdentities() {
        resetPlayerIdentities(IdentitySettings.create(
            config.getString("identity.realm"), config.getString("identity.authority"), server.onlineMode))
    }

    fun resetPlayerIdentities(settings: IdentitySettings) {
        legacyPlayerNames = LegacyPlayerNames(server) {
            if (!this::playerIPManager.isInitialized) emptyList()
            else runCatching { playerIPManager.getLatestDecryptedRecords() }
                .onFailure { logger.warning("Could not read the legacy player cache: ${it.message}") }
                .getOrDefault(emptyList())
        }
        identityDirectory = PlayerIdentityDirectory(settings)
    }

    fun observePlayerIdentity(uuid: UUID, name: String) {
        val directory = playerIdentities
        val identity = directory.observe(uuid, name)
        val observedAt = System.currentTimeMillis()
        schedulerAdapter.runAsync {
            if (identityDirectory !== directory || !isEnabled) return@runAsync
            runCatching { databaseHandler.recordIdentityObservation(identity, observedAt) }
                .onSuccess { directory.persisted(identity) }
                .onFailure { logger.warning("Could not record player identity observation: ${it.message}") }
        }
    }

    internal fun auditIdentityChoice(sender: CommandSender, identity: PlayerIdentity, identifier: String) {
        if (this::logger.isInitialized) {
            logger.debug("Identity choice: operator=${sender.name}, input=$identifier, realm=${identity.realm}, uuid=${identity.uuid}, source=${identity.authority}")
        }
    }

    internal fun resolveCurrentPlayerIdentity(identifier: String): IdentityResolution =
        identityDirectory?.resolve(identifier) ?: IdentityResolution.Unavailable

    fun resolvePlayerIdentity(identifier: String): IdentityResolution {
        val directory = identityDirectory ?: return IdentityResolution.Unavailable
        val legacy = legacyPlayerNames ?: return IdentityResolution.Unavailable
        val realm = directory.settings.realm
        return try {
            val result = directory.resolveKnown(
                identifier,
                { name -> databaseHandler.findObservedPlayers(realm, name) },
                legacy::find,
                { uuid -> databaseHandler.supersedesLegacyProfile(realm, uuid) },
                { uuid -> databaseHandler.findObservedName(realm, uuid) },
            )
            if (identityDirectory === directory) result else IdentityResolution.Unavailable
        } catch (error: Exception) {
            if (this::logger.isInitialized) logger.warning("Could not look up player identity: ${error.message}")
            IdentityResolution.Unavailable
        }
    }

    /** Resolve explicit UUIDs and names supported by server join or player records. */
    fun resolvePlayerUuid(identifier: String): UUID =
        when (val result = resolvePlayerIdentity(identifier)) {
            is IdentityResolution.Resolved -> result.identity.uuid
            else -> throw IdentityNotResolvedException(result)
        }

    private fun reloadMyConfig() {
        PluginRegistrations.unregisterForReload(this)
        cancelPluginTasks()
        guiRuntime.reset()
        pluginInitializer.onDisable()
        val _ = runCatching { proxyBridgeMessenger.unregisterChannel() }
        reloadConfig()
        initializePlugin()
    }

    @Volatile internal var proxyAddresses = ProxyAddresses()
        private set

    @Volatile internal var bedrock = BedrockIntegration()
        private set

    internal fun isBedrock(player: org.bukkit.entity.Player): Boolean = bedrock.isBedrock(player.uniqueId)

    private fun initializePlugin() {
        val removed = PluginRegistrations.clearStale(this) { owner -> cancelPluginTasks(owner) }
        if (removed > 0) {
            super.getLogger().warning("Removed stale registrations from $removed previous PunisherX instance(s).")
        }
        pluginInitializer = PluginInitializer(this)
        try {
            pluginInitializer.onEnable()
            bedrock = BedrockIntegration.load(this, identityDirectory?.settings?.onlineDomain == true)
            proxyAddresses = ProxyAddresses.load(config) { logger.warning(it) }
            server.onlinePlayers.forEach { proxyAddresses.join(it.uniqueId, it.address?.address?.hostAddress) }
        } catch (error: Exception) {
            // A plugin with no database must not keep accepting punishment commands.
            server.pluginManager.disablePlugin(this)
            throw error
        }
    }

    private fun cancelPluginTasks(owner: Plugin = this) {
        if (ServerEnvironment.isFoliaBased()) {
            tryCancelScheduler("getGlobalRegionScheduler", owner)
            tryCancelScheduler("getRegionScheduler", owner)
            tryCancelScheduler("getAsyncScheduler", owner)
        } else {
            server.scheduler.cancelTasks(owner)
        }
    }

    private fun tryCancelScheduler(methodName: String, owner: Plugin) {
        try {
            val scheduler = server.javaClass.getMethod(methodName).invoke(server) ?: return
            scheduler.javaClass.getMethod("cancelTasks", Plugin::class.java).invoke(scheduler, owner)
        } catch (_: Throwable) {
            reportError(Throwable("Failed to cancel tasks using $methodName, falling back to standard cancellation."))
        }
    }

    fun getServerName(): String =
        messageHandler.stringMessageToStringNoPrefix("GUI", "PunisherMain.serwerInfo.name")

    fun reportError(throwable: Throwable) {
        fastStatsBridge.trackError(throwable)
    }
}
