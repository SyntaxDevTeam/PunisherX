package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class InMemoryPunishmentStoreTest : PunishmentStoreContract() {

    override fun newStore(): PunishmentStore = InMemoryPunishmentStore()

    private val ban = Punishment(
        PunishmentId.of(UUID.randomUUID()),
        PunishmentType.BAN,
        PunishmentTarget.Player(PlayerId.of(Realm.ONLINE, UUID.randomUUID())),
        PunishmentScope.Network,
        "outage test",
        Actor.Console,
        now,
        null,
    )

    @Test
    fun `an unavailable store stores nothing and never answers no punishment`() {
        val store = InMemoryPunishmentStore().apply { failure = InMemoryPunishmentStore.Failure.UNAVAILABLE }

        assertIs<WriteResult.NotWritten>(runSuspend { store.insert(ban, OperationId.random()) })
        assertIs<ReadResult.Unavailable>(runSuspend { store.findActive(ban.target, now) })
        assertIs<ReadResult.Unavailable>(runSuspend { store.findById(ban.id) })
        assertEquals(emptyList(), store.stored())
    }

    @Test
    fun `a lost confirmation stores the punishment and reports an unknown outcome`() {
        val store = InMemoryPunishmentStore().apply { failure = InMemoryPunishmentStore.Failure.WRITE_UNKNOWN }
        val operation = OperationId.random()

        assertIs<WriteResult.Unknown>(runSuspend { store.insert(ban, operation) })

        store.failure = InMemoryPunishmentStore.Failure.NONE
        assertEquals(ReadResult.Found(ban), runSuspend { store.findByOperation(operation) })
    }
}
