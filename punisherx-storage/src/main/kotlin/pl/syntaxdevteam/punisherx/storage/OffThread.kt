package pl.syntaxdevteam.punisherx.storage

import pl.syntaxdevteam.punisherx.core.port.ReadResult
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Runs blocking JDBC work of the adapters on [executor], never on the caller, so core may call the ports from any
 * coroutine. A rejected task becomes a value through `rejected` instead of an exception.
 */
internal class OffThread(private val executor: Executor) {

    /** Runs a read; any failure becomes [ReadResult.Unavailable]. */
    suspend fun <T> read(block: () -> T): ReadResult<T> =
        run({ ReadResult.Unavailable(it) }) {
            try {
                ReadResult.Found(block())
            } catch (error: Exception) {
                ReadResult.Unavailable(error)
            }
        }

    /** Runs [block], which must turn its own failures into values. */
    suspend fun <T> run(rejected: (Throwable) -> T, block: () -> T): T = suspendCoroutine { continuation ->
        try {
            executor.execute { continuation.resume(block()) }
        } catch (error: RuntimeException) {
            continuation.resume(rejected(error))
        }
    }
}
