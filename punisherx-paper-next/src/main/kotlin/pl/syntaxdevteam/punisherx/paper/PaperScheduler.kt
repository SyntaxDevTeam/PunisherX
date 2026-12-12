package pl.syntaxdevteam.punisherx.paper

import org.bukkit.plugin.Plugin
import pl.syntaxdevteam.punisherx.core.port.ScheduledTask
import pl.syntaxdevteam.punisherx.core.port.SessionId
import pl.syntaxdevteam.punisherx.core.port.TaskScheduler
import java.time.Duration
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

/**
 * [TaskScheduler] over the Paper schedulers (async, global region and entity), which also exist on Folia, so no
 * server-type check is needed (decision 42). After [close] every method throws [RejectedExecutionException].
 */
class PaperScheduler(private val plugin: Plugin, private val sessions: PaperSessions) : TaskScheduler {

    @Volatile
    private var closed = false

    /** Called when the plugin starts disabling; later calls are rejected instead of silently dropped. */
    fun close() {
        closed = true
    }

    override fun runAsync(task: Runnable) {
        ensureOpen()
        plugin.server.asyncScheduler.runNow(plugin) { task.run() }
    }

    override fun runGlobal(task: Runnable) {
        ensureOpen()
        plugin.server.globalRegionScheduler.run(plugin) { task.run() }
    }

    override fun runForSession(session: SessionId, task: Runnable, whenSessionEnded: Runnable) {
        ensureOpen()
        val player = sessions.playerOf(session)
        if (player == null) {
            runAsync(whenSessionEnded)
            return
        }
        // The retired callback runs when the player is removed before the task could run.
        val scheduled = player.scheduler.run(plugin, { task.run() }, { runAsync(whenSessionEnded) })
        if (scheduled == null) runAsync(whenSessionEnded)
    }

    override fun scheduleRepeating(initialDelay: Duration, period: Duration, task: Runnable): ScheduledTask {
        ensureOpen()
        val handle = plugin.server.asyncScheduler.runAtFixedRate(
            plugin,
            { task.run() },
            initialDelay.toMillis().coerceAtLeast(1),
            period.toMillis().coerceAtLeast(1),
            TimeUnit.MILLISECONDS,
        )
        return ScheduledTask { handle.cancel() }
    }

    private fun ensureOpen() {
        if (closed) throw RejectedExecutionException("PunisherX is disabling")
    }
}
