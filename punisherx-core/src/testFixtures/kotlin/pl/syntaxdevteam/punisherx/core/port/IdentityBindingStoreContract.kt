package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.IdentityBinding
import pl.syntaxdevteam.punisherx.core.identity.IdentityNamespace
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Behaviour every [IdentityBindingStore] implementation must have (the in-memory fake and the SyntaxDB adapter). */
abstract class IdentityBindingStoreContract {

    /** Returns a new store over data without a binding. */
    protected abstract fun newStore(): IdentityBindingStore

    private val online = IdentityBinding(Realm.ONLINE, IdentityNamespace.AUTHENTICATED)
    private val survival = IdentityBinding(Realm.of("survival"), IdentityNamespace.UNAUTHENTICATED)

    private fun <T> found(result: ReadResult<T>): T = assertIs<ReadResult.Found<T>>(result).value

    @Test
    fun `new data has no binding`() {
        assertNull(found(runSuspend { newStore().load() }))
    }

    @Test
    fun `the first binding is stored and read back`() {
        val store = newStore()
        assertEquals(WriteResult.Written(survival), runSuspend { store.bindIfAbsent(survival) })
        assertEquals(survival, found(runSuspend { store.load() }))
    }

    @Test
    fun `a stored binding is never replaced`() {
        val store = newStore()
        runSuspend { store.bindIfAbsent(online) }
        assertEquals(WriteResult.AlreadyWritten(online), runSuspend { store.bindIfAbsent(survival) })
        assertEquals(WriteResult.AlreadyWritten(online), runSuspend { store.bindIfAbsent(online) })
        assertEquals(online, found(runSuspend { store.load() }))
    }

    @Test
    fun `concurrent nodes agree on one binding`() {
        val store = newStore()
        val candidates = (1..12).map { IdentityBinding(Realm.of("realm$it"), IdentityNamespace.UNAUTHENTICATED) }
        val pool = Executors.newFixedThreadPool(6)
        val results = try {
            pool.invokeAll(candidates.map { binding -> Callable { runSuspend { store.bindIfAbsent(binding) } } }).map { it.get() }
        } finally {
            pool.shutdownNow()
        }
        val winner = found(runSuspend { store.load() })
        assertEquals(1, results.count { it is WriteResult.Written })
        results.forEach { result ->
            val value = when (result) {
                is WriteResult.Written -> result.value
                is WriteResult.AlreadyWritten -> result.value
                else -> error("Unexpected result $result")
            }
            assertEquals(winner, value)
        }
    }
}
