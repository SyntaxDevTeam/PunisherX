package pl.syntaxdevteam.punisherx.paper

import net.kyori.adventure.text.Component
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.AsyncPlayerPreLoginEvent
import org.bukkit.event.player.PlayerQuitEvent
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.common.message.Message
import pl.syntaxdevteam.punisherx.common.message.MessageKeys
import pl.syntaxdevteam.punisherx.core.moderation.LoginDecision
import pl.syntaxdevteam.punisherx.core.moderation.UnknownStatePolicy
import pl.syntaxdevteam.punisherx.core.port.CoreLogger
import java.time.Duration
import java.util.UUID

/** Why and with which screen a connection is refused. [banned] selects the platform's "banned" result. */
internal class Refusal(val banned: Boolean, val screen: Component)

/**
 * Applies core's login decision on Paper (F-01, SK2-05). The asynchronous pre-login event asks core before the
 * player is admitted; core reads storage and falls back to its cache, so this class only turns the answer into the
 * platform result. When core does not answer within [timeout] (a stalled store) or fails, the state is unknown and
 * [unknownState] decides, the same rule core applies to an unreadable store.
 *
 * Quit drops the cached snapshot of the player: the cache serves connected players (SK2-04).
 */
internal class PaperLoginGate(
    private val realm: Realm,
    private val check: suspend (PlayerId) -> LoginDecision,
    private val forget: (PlayerId) -> Unit,
    private val unknownState: UnknownStatePolicy,
    private val timeout: Duration,
    private val logger: CoreLogger,
) : Listener {

    @EventHandler(priority = EventPriority.LOW)
    fun onPreLogin(event: AsyncPlayerPreLoginEvent) {
        // A connection another plugin already refused is not checked again.
        if (event.loginResult != AsyncPlayerPreLoginEvent.Result.ALLOWED) return
        val refusal = refusal(event.uniqueId, event.name) ?: return
        val result = if (refusal.banned) AsyncPlayerPreLoginEvent.Result.KICK_BANNED else AsyncPlayerPreLoginEvent.Result.KICK_OTHER
        event.disallow(result, refusal.screen)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        try {
            forget(PlayerId.of(realm, event.player.uniqueId))
        } catch (_: IllegalStateException) {
            // Core already stopped (the plugin is disabling): nothing is cached any more.
        }
    }

    /** The refusal of the player [uuid] named [name], or `null` when they may connect. Blocks the calling thread. */
    fun refusal(uuid: UUID, name: String): Refusal? {
        val player = PlayerId.of(realm, uuid)
        val decision = try {
            awaitBlocking(timeout) { check(player) }
        } catch (error: Exception) {
            if (error is InterruptedException) Thread.currentThread().interrupt()
            logger.warn("Login check of $name ($player) did not finish: ${error.javaClass.simpleName}; policy $unknownState")
            return when (unknownState) {
                UnknownStatePolicy.DENY -> Refusal(banned = false, render(Message(MessageKeys.LOGIN_STATE_UNAVAILABLE)))
                UnknownStatePolicy.ALLOW -> null
            }
        }
        return when (decision) {
            is LoginDecision.Allowed -> null
            is LoginDecision.Denied -> Refusal(banned = decision.punishment != null, render(decision.message))
        }
    }
}
