package pl.syntaxdevteam.punisherx.storage

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.core.identity.IdentityBinding
import pl.syntaxdevteam.punisherx.core.identity.IdentityNamespace
import pl.syntaxdevteam.punisherx.core.port.IdentityBindingStore
import pl.syntaxdevteam.punisherx.core.port.IdentityBindingStoreContract
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The SQLite binding must pass the same contract as the in-memory one (decision SK2-02). */
class SyntaxDbIdentityBindingTest : IdentityBindingStoreContract() {

    @TempDir
    lateinit var directory: Path

    private val fixture by lazy { SqliteFixture(directory.resolve("identity.db")) }

    override fun newStore(): IdentityBindingStore = fixture.identityStore()

    @AfterEach
    fun close() = fixture.close()

    private val binding = IdentityBinding(Realm.of("network"), IdentityNamespace.AUTHENTICATED)

    @Test
    fun `the binding survives a restart and schema creation is repeatable`() {
        assertEquals(WriteResult.Written(binding), runSuspend { fixture.identityStore().bindIfAbsent(binding) })
        val reopened = fixture.identityStore().also { it.createSchema() }
        assertEquals(ReadResult.Found(binding), runSuspend { reopened.load() })
    }

    @Test
    fun `two nodes on one database get the first binding`() {
        val first = fixture.identityStore()
        val second = fixture.identityStore()
        val other = IdentityBinding(Realm.of("survival"), IdentityNamespace.UNAUTHENTICATED)
        assertEquals(WriteResult.Written(binding), runSuspend { first.bindIfAbsent(binding) })
        assertEquals(WriteResult.AlreadyWritten(binding), runSuspend { second.bindIfAbsent(other) })
    }

    @Test
    fun `a closed database is unavailable, not unbound`() {
        val store = fixture.identityStore()
        fixture.closeDatabases()
        assertIs<ReadResult.Unavailable>(runSuspend { store.load() })
        assertIs<WriteResult.NotWritten>(runSuspend { store.bindIfAbsent(binding) })
    }
}
