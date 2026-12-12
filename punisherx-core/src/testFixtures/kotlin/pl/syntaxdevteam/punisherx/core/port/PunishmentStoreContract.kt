package pl.syntaxdevteam.punisherx.core.port

import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.identity.IpAddress
import pl.syntaxdevteam.punisherx.api.identity.PlayerId
import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentId
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Behaviour every [PunishmentStore] must have (decision 45). A storage adapter's test extends this class and
 * returns a new, empty store from [newStore]; the in-memory fake and every SyntaxDB engine run the same checks.
 */
abstract class PunishmentStoreContract {

    /** Returns a new store without any punishments. */
    protected abstract fun newStore(): PunishmentStore

    protected val now: Instant = Instant.parse("2026-12-10T12:00:00Z")

    private val player = PunishmentTarget.Player(PlayerId.of(Realm.ONLINE, UUID.fromString("5d0f8c1e-3a4b-4c6d-8e9f-0a1b2c3d4e5f")))

    private fun punishment(
        type: PunishmentType = PunishmentType.BAN,
        target: PunishmentTarget = player,
        issuedAt: Instant = now.minus(Duration.ofMinutes(5)),
        expiresAt: Instant? = now.plus(Duration.ofHours(1)),
        scope: PunishmentScope = PunishmentScope.Network,
        id: PunishmentId = PunishmentId.of(UUID.randomUUID()),
        reason: String = "contract reason",
    ) = Punishment(id, type, target, scope, reason, Actor.Console, issuedAt, expiresAt)

    private fun <T> found(result: ReadResult<T>): T = assertIs<ReadResult.Found<T>>(result).value

    private fun PunishmentStore.store(punishment: Punishment): Punishment {
        val result = runSuspend { insert(punishment, OperationId.random()) }
        return assertIs<WriteResult.Written<Punishment>>(result).value
    }

    @Test
    fun `a stored punishment is read back unchanged`() {
        val store = newStore()
        val ban = punishment()

        val written = runSuspend { store.insert(ban, OperationId.random()) }

        assertEquals(WriteResult.Written(ban), written)
        assertEquals(ban, found(runSuspend { store.findById(ban.id) }))
    }

    @Test
    fun `reading a missing punishment finds nothing rather than failing`() {
        val store = newStore()

        assertEquals(null, found(runSuspend { store.findById(PunishmentId.of(UUID.randomUUID())) }))
        assertEquals(null, found(runSuspend { store.findByOperation(OperationId.random()) }))
        assertEquals(emptyList(), found(runSuspend { store.findActive(player, now) }))
    }

    @Test
    fun `repeating an operation returns the first result and stores nothing new`() {
        val store = newStore()
        val operation = OperationId.random()
        val first = punishment()
        val retry = punishment(reason = "other")

        runSuspend { store.insert(first, operation) }
        val repeated = runSuspend { store.insert(retry, operation) }

        assertEquals(WriteResult.AlreadyWritten(first), repeated)
        assertEquals(null, found(runSuspend { store.findById(retry.id) }))
        assertEquals(listOf(first), found(runSuspend { store.findActive(player, now) }))
    }

    @Test
    fun `a punishment is found by the operation that stored it`() {
        val store = newStore()
        val operation = OperationId.random()
        val ban = punishment()

        runSuspend { store.insert(ban, operation) }

        assertEquals(ban, found(runSuspend { store.findByOperation(operation) }))
    }

    @Test
    fun `active punishments are those not expired at the given time`() {
        val store = newStore()
        val permanent = store.store(punishment(expiresAt = null))
        val running = store.store(punishment(expiresAt = now.plusSeconds(1)))
        store.store(punishment(expiresAt = now))
        store.store(punishment(issuedAt = now.minus(Duration.ofDays(2)), expiresAt = now.minus(Duration.ofDays(1))))

        assertEquals(setOf(permanent, running), found(runSuspend { store.findActive(player, now) }).toSet())
    }

    @Test
    fun `a punishment issued after the given time is still active`() {
        val store = newStore()
        val fromFastClock = store.store(punishment(issuedAt = now.plus(Duration.ofMinutes(2)), expiresAt = now.plus(Duration.ofHours(1))))

        assertEquals(listOf(fromFastClock), found(runSuspend { store.findActive(player, now) }))
    }

    @Test
    fun `kicks are never active`() {
        val store = newStore()
        store.store(punishment(type = PunishmentType.KICK, expiresAt = null))

        assertEquals(emptyList(), found(runSuspend { store.findActive(player, now) }))
    }

    @Test
    fun `active punishments of one type are all returned in issue order`() {
        val store = newStore()
        val later = store.store(punishment(issuedAt = now.minus(Duration.ofMinutes(1))))
        val earlier = store.store(punishment(issuedAt = now.minus(Duration.ofMinutes(10)), scope = PunishmentScope.Server(ServerId.of("lobby"))))
        val sameTimeB = store.store(punishment(type = PunishmentType.MUTE, issuedAt = now.minus(Duration.ofMinutes(5)), id = PunishmentId.of(UUID.fromString("b0000000-0000-4000-8000-000000000000"))))
        val sameTimeA = store.store(punishment(type = PunishmentType.MUTE, issuedAt = now.minus(Duration.ofMinutes(5)), id = PunishmentId.of(UUID.fromString("a0000000-0000-4000-8000-000000000000"))))

        assertEquals(listOf(earlier, sameTimeA, sameTimeB, later), found(runSuspend { store.findActive(player, now) }))
    }

    @Test
    fun `active punishments match the exact target only`() {
        val store = newStore()
        val ban = store.store(punishment())
        val offlineTwin = PunishmentTarget.Player(PlayerId.of(Realm.of("offline"), player.id.uuid))
        store.store(punishment(target = offlineTwin))
        val address = PunishmentTarget.Address(IpAddress.of(byteArrayOf(198.toByte(), 51, 100, 7)))
        val banIp = store.store(punishment(type = PunishmentType.BAN_IP, target = address))

        assertEquals(listOf(ban), found(runSuspend { store.findActive(player, now) }))
        assertEquals(listOf(banIp), found(runSuspend { store.findActive(address, now) }))
    }

    @Test
    fun `history of a target without punishments is an empty last page`() {
        val store = newStore()

        assertEquals(HistoryPage(emptyList(), hasMore = false), found(runSuspend { store.findHistory(player, PageRequest.first(10)) }))
    }

    @Test
    fun `history keeps every punishment newest first, expired and kicks included`() {
        val store = newStore()
        val expired = store.store(punishment(issuedAt = now.minus(Duration.ofDays(3)), expiresAt = now.minus(Duration.ofDays(2))))
        val kick = store.store(punishment(type = PunishmentType.KICK, issuedAt = now.minus(Duration.ofDays(1)), expiresAt = null))
        val sameTimeA = store.store(punishment(type = PunishmentType.MUTE, id = PunishmentId.of(UUID.fromString("a0000000-0000-4000-8000-000000000000"))))
        val sameTimeB = store.store(punishment(id = PunishmentId.of(UUID.fromString("b0000000-0000-4000-8000-000000000000"))))
        val fromFastClock = store.store(punishment(issuedAt = now.plus(Duration.ofMinutes(2))))

        val page = found(runSuspend { store.findHistory(player, PageRequest.first(PageRequest.MAX_LIMIT)) })

        assertEquals(HistoryPage(listOf(fromFastClock, sameTimeB, sameTimeA, kick, expired), hasMore = false), page)
    }

    @Test
    fun `history is read in pages`() {
        val store = newStore()
        val all = (1..5).map { store.store(punishment(issuedAt = now.minus(Duration.ofMinutes(it.toLong())))) }

        assertEquals(HistoryPage(all.subList(0, 2), hasMore = true), found(runSuspend { store.findHistory(player, PageRequest(0, 2)) }))
        assertEquals(HistoryPage(all.subList(2, 4), hasMore = true), found(runSuspend { store.findHistory(player, PageRequest(2, 2)) }))
        assertEquals(HistoryPage(all.subList(4, 5), hasMore = false), found(runSuspend { store.findHistory(player, PageRequest(4, 2)) }))
        assertEquals(HistoryPage(all.subList(3, 5), hasMore = false), found(runSuspend { store.findHistory(player, PageRequest(3, 2)) }))
        assertEquals(HistoryPage(emptyList(), hasMore = false), found(runSuspend { store.findHistory(player, PageRequest(9, 2)) }))
    }

    @Test
    fun `history matches the exact target only`() {
        val store = newStore()
        val ban = store.store(punishment())
        val offlineTwin = PunishmentTarget.Player(PlayerId.of(Realm.of("offline"), player.id.uuid))
        store.store(punishment(target = offlineTwin))
        val address = PunishmentTarget.Address(IpAddress.of(byteArrayOf(198.toByte(), 51, 100, 7)))
        val banIp = store.store(punishment(type = PunishmentType.BAN_IP, target = address))

        assertEquals(listOf(ban), found(runSuspend { store.findHistory(player, PageRequest.first(10)) }).items)
        assertEquals(listOf(banIp), found(runSuspend { store.findHistory(address, PageRequest.first(10)) }).items)
    }
}
