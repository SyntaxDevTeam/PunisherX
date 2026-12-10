package pl.syntaxdevteam.punisherx.core.port

import java.time.Duration

/** A repeating task started by [TaskScheduler.scheduleRepeating]. */
fun interface ScheduledTask {

    /** Stops further runs. A run in progress finishes. Calling it again does nothing. */
    fun cancel()
}

/**
 * Port: the threads of the platform (decision 42).
 *
 * Core never checks for Folia or a server version; the adapter picks the scheduler. Every method may be called
 * from any thread. After the platform has started disabling the plugin, every method throws
 * [java.util.concurrent.RejectedExecutionException] instead of dropping the task silently, so nothing waits for
 * a task that will never run. Running code for a world location is a game-world concern and belongs to the
 * Bukkit layer.
 */
interface TaskScheduler {

    /** Runs [task] on a background thread, never on a game or region thread. Blocking I/O belongs here. */
    fun runAsync(task: Runnable)

    /** Runs [task] on the thread that owns global server state (the main thread; the global region on Folia). */
    fun runGlobal(task: Runnable)

    /**
     * Runs [task] on the thread that owns [session]'s player (the main thread; the player's region on Folia).
     * When the session has ended, or ends before the task can run, [whenSessionEnded] runs instead on a
     * background thread. Exactly one of the two runs.
     */
    fun runForSession(session: SessionId, task: Runnable, whenSessionEnded: Runnable)

    /**
     * Runs [task] on a background thread after [initialDelay] and then every [period] until cancelled. Runs never
     * overlap; a run that takes longer than [period] delays the next one.
     */
    fun scheduleRepeating(initialDelay: Duration, period: Duration, task: Runnable): ScheduledTask
}
