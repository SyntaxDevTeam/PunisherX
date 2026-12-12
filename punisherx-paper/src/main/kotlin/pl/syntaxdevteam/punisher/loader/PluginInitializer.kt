package pl.syntaxdevteam.punisher.loader

import dev.triumphteam.gui.TriumphGui
import org.bukkit.plugin.ServicePriority
import org.bukkit.scheduler.BukkitRunnable
import pl.syntaxdevteam.core.SyntaxCore
import pl.syntaxdevteam.message.SyntaxMessages
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.api.PunisherXApi
import pl.syntaxdevteam.punisher.api.PunisherXApiImpl
import pl.syntaxdevteam.punisher.basic.PunishmentActionBarNotifier
import pl.syntaxdevteam.punisher.basic.PunishmentCache
import pl.syntaxdevteam.punisher.basic.PunishmentChecker
import pl.syntaxdevteam.punisher.basic.PunishmentManager
import pl.syntaxdevteam.punisher.basic.TimeHandler
import pl.syntaxdevteam.punisher.commands.CommandManager
import pl.syntaxdevteam.punisher.common.CommandLoggerPlugin
import pl.syntaxdevteam.punisher.common.ConfigManager
import pl.syntaxdevteam.punisher.common.PunishmentActionExecutor
import pl.syntaxdevteam.core.platform.ServerEnvironment
import pl.syntaxdevteam.punisher.databases.DatabaseHandler
import pl.syntaxdevteam.punisher.compatibility.VersionCompatibility
import pl.syntaxdevteam.punisher.gui.materials.GuiMaterialResolver
import pl.syntaxdevteam.punisher.gui.GuiPunishmentService
import pl.syntaxdevteam.punisher.gui.GuiSearchService
import pl.syntaxdevteam.punisher.hooks.DiscordSrvChatHook
import pl.syntaxdevteam.punisher.hooks.DiscordWebhook
import pl.syntaxdevteam.punisher.hooks.HookHandler
import pl.syntaxdevteam.punisher.listeners.ReloadListener
import pl.syntaxdevteam.punisher.listeners.LegacyLoginListener
import pl.syntaxdevteam.punisher.compatibility.PaperModernFeatures
import pl.syntaxdevteam.punisher.listeners.PlayerJoinListener
import pl.syntaxdevteam.punisher.placeholders.PlaceholderHandler
import pl.syntaxdevteam.punisher.players.*
import pl.syntaxdevteam.punisher.compatibility.platform.BukkitSchedulerAdapter
import pl.syntaxdevteam.punisher.teleport.SafeTeleportService
import pl.syntaxdevteam.punisher.bridge.OnlinePunishmentWatcher
import pl.syntaxdevteam.punisher.bridge.ProxyBridgeMessenger
import pl.syntaxdevteam.punisher.compatibility.VersionChecker
import pl.syntaxdevteam.punisher.hooks.DiscordBridge
import pl.syntaxdevteam.punisher.templates.PunishTemplateManager
import java.io.File
import java.util.Locale
import pl.syntaxdevteam.punisher.gui.stats.PlayerStatsService
import pl.syntaxdevteam.punisher.messages.PunisherMessages

class PluginInitializer(private val plugin: PunisherX) {
    private var databaseHandler: DatabaseHandler? = null
    private var discordSrvChatHook: DiscordSrvChatHook? = null

    fun onEnable() {
        val t0 = System.currentTimeMillis()
        setUpLogger()
        plugin.logger.diag("[TIMING] after setUpLogger: ${System.currentTimeMillis() - t0}ms")
        setupConfig()
        plugin.logger.diag("[TIMING] after setupConfig: ${System.currentTimeMillis() - t0}ms")
        setupDatabase()
        plugin.logger.diag("[TIMING] after setupDatabase: ${System.currentTimeMillis() - t0}ms")
        setupHandlers()
        plugin.logger.diag("[TIMING] after setupHandlers: ${System.currentTimeMillis() - t0}ms")
        registerEvents()
        plugin.logger.diag("[TIMING] after registerEvents: ${System.currentTimeMillis() - t0}ms")
        registerCommands()
        plugin.logger.diag("[TIMING] after registerCommands: ${System.currentTimeMillis() - t0}ms")
        checkForUpdates()
        plugin.logger.diag("[TIMING] onEnable complete: ${System.currentTimeMillis() - t0}ms")
    }

    fun onDisable() {
        runCatching { discordSrvChatHook?.unregister() }
            .onFailure { plugin.logger.warning("Failed to unregister DiscordSRV chat hook: ${it.message}") }
        discordSrvChatHook = null
        val _ = runCatching { plugin.onlinePunishmentWatcher.stop() }
        val _ = runCatching { plugin.punishmentActionBarNotifier.stop() }
        val _ = runCatching { plugin.server.servicesManager.unregister(PunisherXApi::class.java, plugin.punisherXApi) }
        databaseHandler?.closeConnection()
        plugin.logger.err(plugin.pluginMeta.name + " " + plugin.pluginMeta.version + " has been disabled ☹️")
    }

    private fun setUpLogger() {
        plugin.pluginConfig = plugin.config
        plugin.logger = SyntaxCore.logger
    }

    /**
     * Sets up the plugin configuration.
     */
    fun setupConfig() {
        // val confFile = File(plugin.dataFolder, "config.yml")
        //        val version = plugin.config.getInt("config-version")
        //        plugin.cfg = ConfigManager(plugin, plugin.logger, confFile.toString(), version.toString(), 141, 150, true)
        plugin.cfg = ConfigManager(plugin)
        plugin.cfg.load()
        plugin.punishTemplateManager = PunishTemplateManager(plugin)
        plugin.punishTemplateManager.load()
    }

    /**
     * Sets up the database connection and creates necessary tables.
     */
    private fun setupDatabase() {
        val database = DatabaseHandler(plugin)
        databaseHandler = database
        plugin.databaseHandler = database
        // Every handler, listener and command installed below can access the database.
        // Finish pool and schema initialization before publishing those consumers,
        // including when PlugMan enables us while players are already online.
        plugin.logger.debug("Initializing ${database.databaseType()} database before enabling handlers.")
        try {
            database.openConnection()
            database.createTables()
            val identitySettings = database.bindIdentityDomain()
            plugin.resetPlayerIdentities(identitySettings)
            plugin.logger.info("[Identity] Active realm: ${identitySettings.realm} (authority: ${identitySettings.authority})")
        } catch (error: Exception) {
            runCatching { database.closeConnection() }.onFailure { error.addSuppressed(it) }
            throw IllegalStateException("Database initialization failed: ${error.message}", error)
        }
    }

    /**
     * Initializes various handlers used by the plugin.
     */
    private fun t(label: String) {
        plugin.logger.diag("[TIMING] $label @ ${System.currentTimeMillis()}")
    }

    private fun setupHandlers() {
        TriumphGui.init(plugin)
        t("before SyntaxMessages.initialize")
        SyntaxMessages.initialize(plugin)
        t("after SyntaxMessages.initialize")
        plugin.messageHandler = PunisherMessages(plugin, SyntaxMessages.messages)
        t("after SyntaxMessages.messages")
        plugin.pluginsManager = SyntaxCore.pluginManagerx
        t("after pluginsManager")
        plugin.timeHandler = TimeHandler(plugin)
        plugin.punishmentManager = PunishmentManager()
        plugin.schedulerAdapter = BukkitSchedulerAdapter(plugin)
        plugin.safeTeleportService = SafeTeleportService(plugin.schedulerAdapter)
        t("before GeoIPHandler")
        plugin.geoIPHandler = GeoIPHandler(plugin)
        t("after GeoIPHandler")
        plugin.cache = PunishmentCache(plugin)
        plugin.punishmentActionBarNotifier = PunishmentActionBarNotifier(plugin).also { it.start() }
        plugin.punisherXApi = PunisherXApiImpl { plugin.databaseHandler }
        t("before HookHandler")
        plugin.hookHandler = HookHandler(plugin)
        t("after HookHandler")
        plugin.discordWebhook = DiscordWebhook(plugin)
        plugin.playerIPManager = PlayerIPManager(plugin, plugin.geoIPHandler)
        plugin.punishmentChecker = PunishmentChecker(plugin)
        plugin.versionChecker = VersionChecker(plugin)
        plugin.versionCompatibility = VersionCompatibility(plugin.versionChecker)
        plugin.guiMaterialResolver = GuiMaterialResolver(plugin.versionChecker.getSemanticVersion())
        plugin.guiPunishmentService = GuiPunishmentService(plugin)
        plugin.guiSearchService = GuiSearchService(plugin)
        plugin.actionExecutor = PunishmentActionExecutor(plugin)
        plugin.proxyBridgeMessenger = ProxyBridgeMessenger(plugin).also { it.registerChannel() }
        plugin.onlinePunishmentWatcher = OnlinePunishmentWatcher(plugin).also { it.start() }
        checkLegacyPlaceholders()
        if (plugin.hookHandler.isDscBridgeAvailable()) {
            plugin.discordBridge = DiscordBridge(plugin)
            plugin.discordBridge.startDscBridge()
        } else {
            plugin.logger.debug("DscBridgeAPI unavailable, skipping DiscordBridge initialization.")
        }
    }

    /**
     * Registers the plugin commands.
     */
    private fun registerCommands(){
        plugin.commandLoggerPlugin = CommandLoggerPlugin(plugin)
        plugin.commandManager = CommandManager(plugin)
        if (plugin.commandsRegistered) return

        plugin.commandManager.registerCommands()
        plugin.commandsRegistered = true
    }

    /**
     * Registers the plugin events.
     */
    private fun registerEvents() {
        val versionChecker = runCatching { plugin.versionChecker }
            .getOrElse {
                VersionChecker(plugin).also { plugin.versionChecker = it }
            }
        PlayerStatsService.initialize(plugin.dataFolder)
        plugin.playerJoinListener = PlayerJoinListener(plugin.playerIPManager, plugin.punishmentChecker, plugin)
        plugin.server.pluginManager.registerEvents(plugin.playerJoinListener, plugin)
        plugin.server.onlinePlayers.forEach { plugin.observePlayerIdentity(it.uniqueId, it.name) }
        plugin.server.pluginManager.registerEvents(plugin.punishmentChecker, plugin)
        registerDiscordSrvChatHook()
        plugin.server.pluginManager.registerEvents(plugin.bookManager, plugin)
        if (versionChecker.isAtLeast("1.21.7")) {
            plugin.server.pluginManager.registerEvents(PaperModernFeatures.load(plugin).loginListener(), plugin)
            plugin.logger.debug("Registered ModernLoginListener for 1.21.7+")
        } else {
            plugin.server.pluginManager.registerEvents(LegacyLoginListener(plugin), plugin)
            plugin.logger.debug("Registered LegacyLoginListener for pre-1.21.7")
        }
        plugin.server.pluginManager.registerEvents(ReloadListener(plugin), plugin)
        plugin.server.pluginManager.registerEvents(plugin.guiSearchService, plugin)
        plugin.server.servicesManager.register(PunisherXApi::class.java, plugin.punisherXApi, plugin, ServicePriority.Normal)
        if (plugin.hookHandler.checkPlaceholderAPI()) {
            PlaceholderHandler(plugin).register()
        }
    }

    private fun registerDiscordSrvChatHook() {
        if (!plugin.config.getBoolean("integration.discordsrv.enabled", true) ||
            !plugin.config.getBoolean("integration.discordsrv.block-muted-chat", true)) return
        if (!plugin.server.pluginManager.isPluginEnabled("DiscordSRV")) return
        runCatching {
            val hook = DiscordSrvChatHook(plugin.punishmentChecker::isChatRestricted)
            hook.register()
            discordSrvChatHook = hook
            plugin.logger.debug("Hooked into DiscordSRV chat relay!")
        }.onFailure {
            plugin.logger.warning("Failed to register DiscordSRV chat hook: ${it.message}")
            plugin.reportError(it)
        }
    }

    /**
     * Checks for updates to the plugin.
     */
    private fun checkForUpdates() {
        plugin.statsCollector = SyntaxCore.statsCollector
        SyntaxCore.updateChecker.checkAsync()
    }


    /**
     * Checks the selected language file for legacy placeholders formatted with curly braces.
     * If found, logs a warning and periodically reminds the console to run the placeholder
     * conversion command or regenerate the file.
     */
    private fun checkLegacyPlaceholders() {
        val lang = plugin.config.getString("language")?.lowercase(Locale.getDefault()) ?: "en"
        val langDir = File(plugin.dataFolder, "lang")
        val candidates = listOf(
            File(langDir, "messages_$lang.yml"),
            File(langDir, "message_$lang.yml")
        )
        val langFile = candidates.firstOrNull { it.exists() } ?: return

        val legacyPattern = Regex("\\{\\w+}")
        val warnMsg =
            "Language file ${langFile.name} uses legacy placeholders with {}. Run /langfix or delete the file to regenerate."

        try {
            val content = langFile.readText(Charsets.UTF_8)
            if (!legacyPattern.containsMatchIn(content)) return
        } catch (e: Exception) {
            plugin.logger.warning("Could not check language file placeholders: ${e.message}")
            plugin.reportError(e)
            return
        }

        plugin.logger.warning(warnMsg)
        plugin.reportError(IllegalStateException(warnMsg))

        val delay = 20L * 10L
        if (ServerEnvironment.isFoliaBased()) {
            plugin.server.globalRegionScheduler.runAtFixedRate(plugin, { task ->
                try {
                    val content = langFile.readText(Charsets.UTF_8)
                    if (legacyPattern.containsMatchIn(content)) {
                        plugin.logger.warning(warnMsg)
                    } else {
                        task.cancel()
                    }
                    } catch (e: Exception) {
                        plugin.logger.warning("Could not check language file placeholders: ${e.message}")
                        plugin.reportError(e)
                        task.cancel()
                    }
                }, delay, delay)
        } else {
            object : BukkitRunnable() {
                override fun run() {
                    try {
                        val content = langFile.readText(Charsets.UTF_8)
                        if (legacyPattern.containsMatchIn(content)) {
                            plugin.logger.warning(warnMsg)
                        } else {
                            cancel()
                        }
                    } catch (e: Exception) {
                        plugin.logger.warning("Could not check language file placeholders: ${e.message}")
                        plugin.reportError(e)
                        cancel()
                    }
                }
            }.runTaskTimer(plugin, delay, delay)
        }
    }
}
