package pl.syntaxdevteam.punisherx.paper

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.common.message.Message
import pl.syntaxdevteam.punisherx.common.message.MessageKeys
import pl.syntaxdevteam.punisherx.core.moderation.BanRequest
import pl.syntaxdevteam.punisherx.core.moderation.CachedState
import pl.syntaxdevteam.punisherx.core.moderation.LoginDecision
import pl.syntaxdevteam.punisherx.core.moderation.UnknownStatePolicy
import pl.syntaxdevteam.punisherx.core.port.RecordingCoreLogger
import pl.syntaxdevteam.punisherx.core.port.TestPlatform
import pl.syntaxdevteam.punisherx.core.port.runSuspend
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore
import java.time.Duration
import java.util.UUID
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaperLoginGateTest {

    private val uuid = UUID.fromString("00000000-0000-0000-0000-00000000000b")
    private val logger = RecordingCoreLogger()

    private fun gate(
        policy: UnknownStatePolicy = UnknownStatePolicy.DENY,
        forget: (PlayerId) -> Unit = {},
        check: suspend (PlayerId) -> LoginDecision,
    ) = PaperLoginGate(Realm.ONLINE, check, forget, policy, Duration.ofMillis(200), logger)

    @Test
    fun `allowed players are admitted and the realm of the domain is asked`() {
        var asked: PlayerId? = null
        assertNull(gate { asked = it; LoginDecision.Allowed(stateKnown = true) }.refusal(uuid, "Alex"))
        assertEquals(PlayerId.of(Realm.ONLINE, uuid), asked)
    }

    @Test
    fun `a refusal without a punishment is not reported as a ban`() {
        val refusal = gate { LoginDecision.Denied(Message(MessageKeys.LOGIN_STATE_UNAVAILABLE), null) }.refusal(uuid, "Alex")
        assertFalse(assertNotNull(refusal).banned)
    }

    @Test
    fun `a stalled or failing check follows the unknown-state policy`() {
        val stalled: suspend (PlayerId) -> LoginDecision = { suspendCoroutine { } }
        assertNotNull(gate(UnknownStatePolicy.DENY, check = stalled).refusal(uuid, "Alex"))
        assertNull(gate(UnknownStatePolicy.ALLOW, check = stalled).refusal(uuid, "Alex"))
        assertNotNull(gate { error("core stopped") }.refusal(uuid, "Alex"))
        assertEquals(3, logger.entries().size)
    }

    @Test
    fun `a ban recorded in core refuses the next login and stays cached`() {
        val platform = TestPlatform()
        val core = PunisherXCore.start(platform.ports, platform.store)
        val player = PlayerId.of(Realm.ONLINE, uuid)
        val banned = runSuspend {
            core.ban(BanRequest(OperationId.random(), Actor.Console, player, PunishmentDuration.permanent(), "cheating"))
        }
        assertIs<OperationResult.Committed<*>>(banned)
        val gate = gate(check = core::checkLogin)

        assertTrue(assertNotNull(gate.refusal(uuid, "Alex")).banned)
        assertIs<CachedState.Known>(core.cachedState(PunishmentTarget.Player(player)))
        core.forgetCached(PunishmentTarget.Player(player))
        assertIs<CachedState.Unknown>(core.cachedState(PunishmentTarget.Player(player)))
    }
}
