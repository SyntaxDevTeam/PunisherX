package pl.syntaxdevteam.punisherx.core.port

import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Runs [block] and waits for its result on the calling thread, failing after [timeout]. Lets tests call
 * `suspend` ports without a coroutine library; a suspended call may resume on any thread.
 */
fun <T> runSuspend(timeout: Duration = Duration.ofSeconds(10), block: suspend () -> T): T {
    val result = CompletableFuture<T>()
    block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome ->
        outcome.fold(result::complete, result::completeExceptionally)
    })
    try {
        return result.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
    } catch (failure: ExecutionException) {
        throw failure.cause ?: failure
    }
}
