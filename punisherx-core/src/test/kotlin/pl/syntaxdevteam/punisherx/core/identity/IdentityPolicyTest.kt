package pl.syntaxdevteam.punisherx.core.identity

import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class IdentityPolicyTest {

    private val survival = ServerId.of("survival")

    private fun facts(onlineMode: Boolean, forwarding: ForwardingState = ForwardingState.UNKNOWN, server: ServerId? = survival) =
        NodeIdentityFacts(onlineMode, forwarding, server)

    private fun accepted(settings: IdentitySettings, facts: NodeIdentityFacts, stored: IdentityBinding? = null) =
        assertIs<IdentityResolution.Accepted>(IdentityPolicy.resolve(settings, facts, stored))

    private fun problem(settings: IdentitySettings, facts: NodeIdentityFacts, stored: IdentityBinding? = null) =
        assertIs<IdentityResolution.Rejected>(IdentityPolicy.resolve(settings, facts, stored)).problem

    @Test
    fun `reads the authority setting`() {
        assertEquals(AuthoritySetting.AUTO, AuthoritySetting.parse(null))
        assertEquals(AuthoritySetting.AUTO, AuthoritySetting.parse(" "))
        assertEquals(AuthoritySetting.TRUSTED_PROXY, AuthoritySetting.parse("Trusted-Proxy"))
        assertEquals(AuthoritySetting.OFFLINE, AuthoritySetting.parse("offline"))
        assertNull(AuthoritySetting.parse("premium"))
    }

    @Test
    fun `auto follows the server mode and picks the 1_x default realms`() {
        val online = accepted(IdentitySettings(AuthoritySetting.AUTO, null), facts(onlineMode = true))
        assertEquals(IdentityContext(IdentityAuthority.ONLINE, Realm.ONLINE), online.context)
        assertEquals(IdentityBinding(Realm.ONLINE, IdentityNamespace.AUTHENTICATED), online.bindingToStore)

        val offline = accepted(IdentitySettings(AuthoritySetting.AUTO, null), facts(onlineMode = false))
        assertEquals(IdentityContext(IdentityAuthority.OFFLINE, Realm.of("survival")), offline.context)

        val noServer = accepted(IdentitySettings(AuthoritySetting.AUTO, null), facts(onlineMode = false, server = null))
        assertEquals(IdentityPolicy.NETWORK_REALM, noServer.context.realm)
    }

    @Test
    fun `an explicit authority must match the server mode`() {
        assertEquals(IdentityProblem.ONLINE_REQUIRES_ONLINE_MODE, problem(IdentitySettings(AuthoritySetting.ONLINE, null), facts(false)))
        assertEquals(IdentityProblem.OFFLINE_REQUIRES_OFFLINE_MODE, problem(IdentitySettings(AuthoritySetting.OFFLINE, null), facts(true)))
        assertEquals(
            IdentityProblem.TRUSTED_PROXY_REQUIRES_OFFLINE_MODE,
            problem(IdentitySettings(AuthoritySetting.TRUSTED_PROXY, null), facts(true)),
        )
    }

    @Test
    fun `trusted proxy is checked against what the platform reports`() {
        val settings = IdentitySettings(AuthoritySetting.TRUSTED_PROXY, Realm.of("net"))
        assertEquals(IdentityProblem.FORWARDING_ABSENT, problem(settings, facts(false, ForwardingState.ABSENT)))

        val unverified = accepted(settings, facts(false, ForwardingState.UNKNOWN))
        assertEquals(listOf(IdentityWarning.FORWARDING_UNVERIFIED), unverified.warnings)
        assertEquals(IdentityNamespace.AUTHENTICATED, unverified.context.namespace)

        assertEquals(emptyList(), accepted(settings, facts(false, ForwardingState.VERIFIED)).warnings)
    }

    @Test
    fun `trusted proxy may keep Mojang accounts in the online realm`() {
        val result = accepted(IdentitySettings(AuthoritySetting.TRUSTED_PROXY, Realm.ONLINE), facts(false, ForwardingState.VERIFIED))
        assertEquals(IdentityContext(IdentityAuthority.TRUSTED_PROXY, Realm.ONLINE), result.context)
    }

    @Test
    fun `unauthenticated uuids never enter the online realm`() {
        assertEquals(IdentityProblem.ONLINE_REALM_RESERVED, problem(IdentitySettings(AuthoritySetting.OFFLINE, Realm.ONLINE), facts(false)))
    }

    @Test
    fun `the stored binding is inherited and nothing new is stored`() {
        val stored = IdentityBinding(Realm.of("lobby"), IdentityNamespace.UNAUTHENTICATED)
        val result = accepted(IdentitySettings(AuthoritySetting.AUTO, null), facts(false), stored)
        assertEquals(Realm.of("lobby"), result.context.realm)
        assertNull(result.bindingToStore)
        assertNull(accepted(IdentitySettings(AuthoritySetting.OFFLINE, Realm.of("lobby")), facts(false), stored).bindingToStore)
    }

    @Test
    fun `a binding from another realm or namespace stops start-up`() {
        val stored = IdentityBinding(Realm.of("lobby"), IdentityNamespace.UNAUTHENTICATED)
        assertEquals(IdentityProblem.REALM_MISMATCH, problem(IdentitySettings(AuthoritySetting.OFFLINE, Realm.of("other")), facts(false), stored))
        assertEquals(IdentityProblem.NAMESPACE_MISMATCH, problem(IdentitySettings(AuthoritySetting.AUTO, null), facts(true), stored))
        val online = IdentityBinding(Realm.ONLINE, IdentityNamespace.AUTHENTICATED)
        assertEquals(IdentityProblem.NAMESPACE_MISMATCH, problem(IdentitySettings(AuthoritySetting.AUTO, null), facts(false), online))
    }
}
