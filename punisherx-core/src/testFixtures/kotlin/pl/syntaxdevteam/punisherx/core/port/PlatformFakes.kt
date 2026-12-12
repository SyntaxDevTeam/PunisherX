package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import pl.syntaxdevteam.punisherx.common.message.Message
import java.time.Clock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.RejectedExecutionException

/** [PlayerSessions] backed by a map; tests connect and disconnect players by hand. */
class FakePlayerSessions(private val clock: Clock) : PlayerSessions {

    private val sessions = ConcurrentHashMap<SessionId, PlayerSession>()

    /** Connects [player] with a new session and returns it. A player already connected is disconnected first. */
    fun connect(player: PlayerId, name: String, address: IpAddress? = null, server: ServerId? = null): PlayerSession {
        find(player)?.let { disconnect(it.id) }
        val session = PlayerSession(SessionId.random(), player, name, address, server, clock.instant())
        sessions[session.id] = session
        return session
    }

    /** Ends session [id]; returns `false` when it had already ended. */
    fun disconnect(id: SessionId): Boolean = sessions.remove(id) != null

    override fun find(player: PlayerId): PlayerSession? = sessions.values.firstOrNull { it.player == player }

    override fun find(id: SessionId): PlayerSession? = sessions[id]

    override fun findByName(name: String): List<PlayerSession> = sessions.values.filter { it.name.equals(name, ignoreCase = true) }

    override fun all(): List<PlayerSession> = sessions.values.toList()
}

/** [PermissionChecker] with explicit grants: everything not granted is denied, unless marked unknown. */
class FakePermissionChecker : PermissionChecker {

    private val granted = ConcurrentHashMap.newKeySet<Pair<PlayerId, PermissionNode>>()
    private val unknown = ConcurrentHashMap.newKeySet<PlayerId>()

    /** Grants [node] to [player]. */
    fun grant(player: PlayerId, node: PermissionNode) {
        granted += player to node
    }

    /** Makes every check for [player] answer [PermissionState.UNKNOWN], like an offline player without lookup. */
    fun markUnknown(player: PlayerId) {
        unknown += player
    }

    override suspend fun check(player: PlayerId, node: PermissionNode): PermissionState = when {
        player in unknown -> PermissionState.UNKNOWN
        (player to node) in granted -> PermissionState.GRANTED
        else -> PermissionState.DENIED
    }
}

/** [PlayerEffects] acting on [FakePlayerSessions]: a disconnect ends the session and is recorded. */
class RecordingPlayerEffects(private val sessions: FakePlayerSessions) : PlayerEffects {

    /** A disconnect that was carried out. */
    class Disconnect(val session: SessionId, val reason: Message)

    private val log = CopyOnWriteArrayList<Disconnect>()

    /** When `true`, every disconnect fails and changes nothing. */
    @Volatile
    var failing: Boolean = false

    /** Disconnects carried out so far. */
    fun disconnects(): List<Disconnect> = log.toList()

    override suspend fun disconnect(session: SessionId, reason: Message): EffectOutcome {
        if (failing) return EffectOutcome.FAILED
        if (!sessions.disconnect(session)) return EffectOutcome.SESSION_ENDED
        log += Disconnect(session, reason)
        return EffectOutcome.APPLIED
    }
}

/** [MessageDelivery] that records messages to the console and to sessions still connected. */
class RecordingMessageDelivery(private val sessions: PlayerSessions) : MessageDelivery {

    /** A delivered message. */
    class Delivery(val recipient: MessageRecipient, val message: Message)

    private val log = CopyOnWriteArrayList<Delivery>()

    /** When `true`, every delivery fails. */
    @Volatile
    var failing: Boolean = false

    /** Messages delivered so far. */
    fun delivered(): List<Delivery> = log.toList()

    override suspend fun send(recipient: MessageRecipient, message: Message): EffectOutcome {
        if (failing) return EffectOutcome.FAILED
        if (recipient is MessageRecipient.Session && sessions.find(recipient.id) == null) return EffectOutcome.SESSION_ENDED
        log += Delivery(recipient, message)
        return EffectOutcome.APPLIED
    }
}

/**
 * [TaskScheduler] that runs nothing by itself: tests run queued tasks with [runPending] and repeating tasks with
 * [runRepeatingOnce], on the test thread, so ordering is deterministic. [shutdown] mimics a disabled plugin.
 */
class ManualTaskScheduler(private val sessions: PlayerSessions) : TaskScheduler {

    private class Repeating(val task: Runnable) : ScheduledTask {
        @Volatile
        var cancelled = false

        override fun cancel() {
            cancelled = true
        }
    }

    private val pending = ConcurrentLinkedQueue<Runnable>()
    private val repeating = CopyOnWriteArrayList<Repeating>()

    @Volatile
    private var shut = false

    /** Rejects every later task, like a platform that is disabling the plugin. */
    fun shutdown() {
        shut = true
    }

    /** Runs queued tasks, including tasks they queue, until none is left; returns how many ran. */
    fun runPending(): Int {
        var count = 0
        while (true) {
            val task = pending.poll() ?: return count
            task.run()
            count++
        }
    }

    /** Runs every repeating task that is not cancelled once; returns how many ran. */
    fun runRepeatingOnce(): Int {
        repeating.removeIf { it.cancelled }
        repeating.forEach { it.task.run() }
        return repeating.size
    }

    override fun runAsync(task: Runnable) {
        enqueue(task)
    }

    override fun runGlobal(task: Runnable) {
        enqueue(task)
    }

    override fun runForSession(session: SessionId, task: Runnable, whenSessionEnded: Runnable) {
        enqueue { if (sessions.find(session) != null) task.run() else whenSessionEnded.run() }
    }

    override fun scheduleRepeating(initialDelay: Duration, period: Duration, task: Runnable): ScheduledTask {
        rejectIfShut()
        require(!initialDelay.isNegative) { "Initial delay must not be negative: $initialDelay" }
        require(!period.isNegative && !period.isZero) { "Period must be positive: $period" }
        return Repeating(task).also { repeating += it }
    }

    private fun enqueue(task: Runnable) {
        rejectIfShut()
        pending += task
    }

    private fun rejectIfShut() {
        if (shut) throw RejectedExecutionException("The platform is disabling PunisherX")
    }
}

/** [CoreLogger] that keeps every entry for assertions. */
class RecordingCoreLogger : CoreLogger {

    /** Log level of an entry. */
    enum class Level { INFO, WARN, ERROR }

    /** One log entry. */
    class Entry(val level: Level, val message: String, val cause: Throwable?)

    private val log = CopyOnWriteArrayList<Entry>()

    /** Entries logged so far. */
    fun entries(): List<Entry> = log.toList()

    override fun info(message: String) {
        log += Entry(Level.INFO, message, null)
    }

    override fun warn(message: String) {
        log += Entry(Level.WARN, message, null)
    }

    override fun error(message: String, cause: Throwable?) {
        log += Entry(Level.ERROR, message, cause)
    }
}
