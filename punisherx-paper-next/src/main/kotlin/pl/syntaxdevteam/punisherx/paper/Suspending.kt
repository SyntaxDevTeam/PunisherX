package pl.syntaxdevteam.punisherx.paper

import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Runs a `suspend` call of core and waits for it. Only for plugin start-up, where Paper expects enable to finish
 * before the server accepts players; the work itself runs on the storage pool.
 */
internal fun <T> awaitStartup(timeout: Duration, block: suspend () -> T): T {
    val result = CompletableFuture<T>()
    block.startCoroutine(Continuation(EmptyCoroutineContext) { it.fold(result::complete, result::completeExceptionally) })
    try {
        return result.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
    } catch (failure: ExecutionException) {
        throw failure.cause ?: failure
    }
}

/** Starts a `suspend` call without waiting; [onResult] or [onFailure] runs on the thread that finishes it. */
internal fun <T> launchDetached(block: suspend () -> T, onResult: (T) -> Unit, onFailure: (Throwable) -> Unit) {
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome -> outcome.fold(onResult, onFailure) })
}
