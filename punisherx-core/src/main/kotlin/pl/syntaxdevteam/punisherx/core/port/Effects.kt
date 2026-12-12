package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.operation.EffectStatus
import pl.syntaxdevteam.punisherx.common.message.Message

/**
 * What happened when the platform carried out one effect. The adapter returns only after the attempt is over;
 * an effect handed to another node is reported by core, not by the adapter.
 */
enum class EffectOutcome {
    /** Carried out. */
    APPLIED,

    /** The session the effect was meant for has ended; nothing was done to any other session. */
    SESSION_ENDED,

    /** The platform failed to carry it out. */
    FAILED,
    ;

    /** Status reported to the executor in the operation result. */
    fun toStatus(): EffectStatus = when (this) {
        APPLIED -> EffectStatus.APPLIED
        SESSION_ENDED -> EffectStatus.SKIPPED_SESSION_ENDED
        FAILED -> EffectStatus.FAILED
    }
}

/**
 * Port: effects of recorded decisions on connected players.
 *
 * Core calls it only after the decision is durably recorded (strategy §3.4), and the result never changes the
 * recorded decision (decision F-07). The adapter switches to the thread the platform requires (region thread on
 * Folia) and acts only on the given session, never on a later connection of the same player. Effects that need
 * the game world (Jail teleport) belong to the Bukkit layer, not to this port.
 */
fun interface PlayerEffects {

    /** Disconnects [session], showing [reason] to the player. */
    suspend fun disconnect(session: SessionId, reason: Message): EffectOutcome
}

/** Who receives a message. Recipients chosen by permission are resolved in core through [PermissionChecker]. */
sealed class MessageRecipient {

    /** One connected player. */
    class Session(val id: SessionId) : MessageRecipient() {

        override fun equals(other: Any?): Boolean = other is Session && other.id == id

        override fun hashCode(): Int = id.hashCode()

        override fun toString(): String = "Session($id)"
    }

    /** The server or proxy console. */
    object Console : MessageRecipient() {
        override fun toString(): String = "Console"
    }
}

/**
 * Port: delivery of messages.
 *
 * Core passes a [Message] (key and arguments, decision 41); the adapter picks the language, renders the text with
 * the platform's own components (Adventure on Paper and Velocity, a bridge on Spigot and BungeeCord) and sends it.
 * Failed delivery is reported, never thrown, and never undoes a recorded decision (decision F-08).
 */
fun interface MessageDelivery {

    /** Sends [message] to [recipient]. */
    suspend fun send(recipient: MessageRecipient, message: Message): EffectOutcome
}
