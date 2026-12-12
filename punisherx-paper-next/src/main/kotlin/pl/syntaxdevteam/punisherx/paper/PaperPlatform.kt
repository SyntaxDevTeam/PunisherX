package pl.syntaxdevteam.punisherx.paper

import net.kyori.adventure.text.Component
import org.bukkit.plugin.Plugin
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.platform.CapabilityCatalog
import pl.syntaxdevteam.punisherx.api.platform.CapabilitySupport
import pl.syntaxdevteam.punisherx.api.platform.PlatformCapability
import pl.syntaxdevteam.punisherx.common.message.Message
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.port.CoreLogger
import pl.syntaxdevteam.punisherx.core.port.EffectOutcome
import pl.syntaxdevteam.punisherx.core.port.MessageDelivery
import pl.syntaxdevteam.punisherx.core.port.MessageRecipient
import pl.syntaxdevteam.punisherx.core.port.PermissionChecker
import pl.syntaxdevteam.punisherx.core.port.PermissionNode
import pl.syntaxdevteam.punisherx.core.port.PermissionState
import pl.syntaxdevteam.punisherx.core.port.PlatformEnvironment
import pl.syntaxdevteam.punisherx.core.port.PlatformPorts
import pl.syntaxdevteam.punisherx.core.port.PlayerEffects
import pl.syntaxdevteam.punisherx.core.port.SessionId
import java.time.Clock
import java.util.logging.Level
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/** The Paper side of [PlatformPorts]: one object built when the plugin is enabled. */
class PaperPlatform(private val plugin: Plugin, realm: Realm, clock: Clock = Clock.systemUTC()) {

    val sessions = PaperSessions(plugin.server, clock, realm)
    val scheduler = PaperScheduler(plugin, sessions)

    val ports = PlatformPorts(
        environment = PlatformEnvironment(
            platformName = plugin.server.name,
            platformVersion = plugin.server.version,
            dataDirectory = plugin.dataFolder.toPath(),
            capabilities = capabilities(),
        ),
        clock = clock,
        sessions = sessions,
        permissions = PaperPermissions(sessions),
        effects = PaperEffects(sessions, scheduler),
        messages = PaperMessages(plugin, sessions, scheduler),
        scheduler = scheduler,
        logger = PaperLogger(plugin),
    )

    private fun capabilities(): CapabilityCatalog = CapabilityCatalog.builder()
        // Declared only what this skeleton does; capabilities are added when their tests exist.
        .declare(PlatformCapability.REGION_THREADING, CapabilitySupport.LIMITED)
        .build()
}

/** Plain text of a message until the message catalog exists (Skok IV): the key only. */
internal fun render(message: Message): Component = Component.text(message.key.path)

internal class PaperLogger(private val plugin: Plugin) : CoreLogger {
    override fun info(message: String) = plugin.logger.info(message)
    override fun warn(message: String) = plugin.logger.warning(message)
    override fun error(message: String, cause: Throwable?) = plugin.logger.log(Level.SEVERE, message, cause)
}

/** Permissions of online players; an offline or unknown player is [PermissionState.UNKNOWN], never denied by guess. */
internal class PaperPermissions(private val sessions: PaperSessions) : PermissionChecker {
    override suspend fun check(player: PlayerId, node: PermissionNode): PermissionState {
        val session = sessions.find(player) ?: return PermissionState.UNKNOWN
        val online = sessions.playerOf(session.id) ?: return PermissionState.UNKNOWN
        return if (online.hasPermission(node.path)) PermissionState.GRANTED else PermissionState.DENIED
    }
}

internal class PaperEffects(private val sessions: PaperSessions, private val scheduler: PaperScheduler) : PlayerEffects {
    override suspend fun disconnect(session: SessionId, reason: Message): EffectOutcome = suspendCoroutine { continuation ->
        scheduler.runForSession(
            session,
            {
                val player = sessions.playerOf(session)
                if (player == null) {
                    continuation.resume(EffectOutcome.SESSION_ENDED)
                } else {
                    player.kick(render(reason))
                    continuation.resume(EffectOutcome.APPLIED)
                }
            },
            { continuation.resume(EffectOutcome.SESSION_ENDED) },
        )
    }
}

internal class PaperMessages(
    private val plugin: Plugin,
    private val sessions: PaperSessions,
    private val scheduler: PaperScheduler,
) : MessageDelivery {
    override suspend fun send(recipient: MessageRecipient, message: Message): EffectOutcome =
        suspendCoroutine { continuation ->
            when (recipient) {
                MessageRecipient.Console -> scheduler.runGlobal {
                    plugin.server.consoleSender.sendMessage(render(message))
                    continuation.resume(EffectOutcome.APPLIED)
                }
                is MessageRecipient.Session -> scheduler.runForSession(
                    recipient.id,
                    {
                        val player = sessions.playerOf(recipient.id)
                        if (player == null) {
                            continuation.resume(EffectOutcome.SESSION_ENDED)
                        } else {
                            player.sendMessage(render(message))
                            continuation.resume(EffectOutcome.APPLIED)
                        }
                    },
                    { continuation.resume(EffectOutcome.SESSION_ENDED) },
                )
            }
        }
}
