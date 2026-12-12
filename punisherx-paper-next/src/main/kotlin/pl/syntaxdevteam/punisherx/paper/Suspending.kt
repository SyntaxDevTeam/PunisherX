package pl.syntaxdevteam.punisherx.paper

import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Runs a `suspend` call of core and waits for it, at most [timeout] ([java.util.concurrent.TimeoutException]).
 * Only where the platform itself expects a blocking answer: plugin start-up (enable must finish before players
 * connect) and the asynchronous pre-login event. Never on a region or main thread; the work runs on the storage pool.
 */
internal fun <T> awaitBlocking(timeout: Duration, block: suspend () -> T): T {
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
