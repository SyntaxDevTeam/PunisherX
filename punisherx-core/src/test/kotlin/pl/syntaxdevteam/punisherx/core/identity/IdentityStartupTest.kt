package pl.syntaxdevteam.punisherx.core.identity

import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import pl.syntaxdevteam.punisherx.core.port.InMemoryIdentityBindingStore
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IdentityStartupTest {

    private val auto = IdentitySettings(AuthoritySetting.AUTO, null)
    private val offlineNode = NodeIdentityFacts(onlineMode = false, ForwardingState.ABSENT, ServerId.of("survival"))
    private val onlineNode = NodeIdentityFacts(onlineMode = true, ForwardingState.ABSENT, ServerId.of("lobby"))
    private val survivalBinding = IdentityBinding(Realm.of("survival"), IdentityNamespace.UNAUTHENTICATED)

    private fun establish(settings: IdentitySettings, facts: NodeIdentityFacts, store: InMemoryIdentityBindingStore) =
        runSuspend { IdentityStartup.establish(settings, facts, store) }

    @Test
    fun `the first node stores the binding of the data`() {
        val store = InMemoryIdentityBindingStore()
        val result = assertIs<IdentityEstablishment.Established>(establish(auto, offlineNode, store))
        assertTrue(result.newlyBound)
        assertEquals(IdentityContext(IdentityAuthority.OFFLINE, Realm.of("survival")), result.context)
        assertEquals(survivalBinding, store.current)
    }

    @Test
    fun `a later node inherits the stored realm without writing`() {
        val store = InMemoryIdentityBindingStore(survivalBinding)
        val other = offlineNode.copy(serverId = ServerId.of("creative"))
        val result = assertIs<IdentityEstablishment.Established>(establish(auto, other, store))
        assertFalse(result.newlyBound)
        assertEquals(Realm.of("survival"), result.context.realm)
    }

    @Test
    fun `a node that loses the race resolves again with the winner`() {
        val store = InMemoryIdentityBindingStore().apply { raceWinner = survivalBinding }
        val other = offlineNode.copy(serverId = ServerId.of("creative"))
        val result = assertIs<IdentityEstablishment.Established>(establish(auto, other, store))
        assertFalse(result.newlyBound)
        assertEquals(Realm.of("survival"), result.context.realm)
        assertEquals(survivalBinding, store.current)
    }

    @Test
    fun `losing the race to another namespace stops start-up`() {
        val store = InMemoryIdentityBindingStore().apply { raceWinner = survivalBinding }
        val result = assertIs<IdentityEstablishment.Rejected>(establish(auto, onlineNode, store))
        assertEquals(IdentityProblem.NAMESPACE_MISMATCH, result.problem)
    }

    @Test
    fun `a rejected configuration stores nothing`() {
        val store = InMemoryIdentityBindingStore()
        val trusted = IdentitySettings(AuthoritySetting.TRUSTED_PROXY, null)
        val result = assertIs<IdentityEstablishment.Rejected>(establish(trusted, offlineNode, store))
        assertEquals(IdentityProblem.FORWARDING_ABSENT, result.problem)
        assertNull(store.current)
    }

    @Test
    fun `an unavailable store stops start-up instead of guessing`() {
        val store = InMemoryIdentityBindingStore().apply { unavailable = true }
        assertIs<IdentityEstablishment.StorageUnavailable>(establish(auto, offlineNode, store))
    }
}
