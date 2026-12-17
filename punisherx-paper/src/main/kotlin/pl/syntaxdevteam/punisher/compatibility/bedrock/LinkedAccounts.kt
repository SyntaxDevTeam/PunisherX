package pl.syntaxdevteam.punisher.compatibility.bedrock

import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.databases.PunishmentData
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** Re-read the current Floodgate session. Neither the name nor a previous login proves a link. */
internal class FloodgateLinks(api: Class<*>, private val enabled: () -> Boolean) {
    private val instance = api.getMethod("getInstance")
    private val player = api.getMethod("getPlayer", UUID::class.java)
    private val raw = player.returnType.getMethod("getJavaUniqueId")
    private val effective = player.returnType.getMethod("getCorrectUniqueId")
    private val linked = player.returnType.getMethod("isLinked")
    private val link = player.returnType.getMethod("getLinkedPlayer")
    private val javaId = link.returnType.getMethod("getJavaUniqueId")
    private val bedrockId = link.returnType.getMethod("getBedrockId")

    fun originalId(session: UUID): UUID? {
        if (!enabled()) return null
        val api = instance.invoke(null) ?: return null
        val account = player.invoke(api, session) ?: return null
        if (linked.invoke(account) != true || effective.invoke(account) != session) return null
        val pair = link.invoke(account) ?: return null
        if (javaId.invoke(pair) != session) return null
        val source = bedrockId.invoke(pair) as? UUID ?: return null
        return source.takeIf { it != session && it != UUID(0, 0) && raw.invoke(account) == it }
    }
}

internal class LinkedAccounts(
    private val lookup: (UUID) -> UUID? = { null },
    private val warning: (String) -> Unit = {},
) {
    private val warned = AtomicBoolean()

    fun restrictions(id: UUID, type: String, load: (UUID) -> List<PunishmentData>): List<PunishmentData> {
        if (type != "BAN" && type != "MUTE") return emptyList()
        return try {
            val source = lookup(id) ?: return emptyList()
            if (source == id) return emptyList()
            val now = System.currentTimeMillis()
            load(source).filter {
                it.uuid == source.toString() && it.type == type && it.start <= now &&
                    (it.end == -1L || it.end > now)
            }
        } catch (_: Exception) {
            unavailable()
        } catch (_: LinkageError) {
            unavailable()
        }
    }

    private fun unavailable(): List<PunishmentData> {
        if (warned.compareAndSet(false, true)) warning("Floodgate link lookup failed. Only the server account will be checked.")
        return emptyList()
    }
}

/** Enforcement-only view. Commands, history, expiry and undo retain the original UUID. */
fun PunisherX.enforcedPunishments(id: UUID, type: String): List<PunishmentData> {
    val own = databaseHandler.getPunishments(id.toString())
    if (type != "BAN" && type != "MUTE") return own
    val extra = bedrock.links.restrictions(id, type) { databaseHandler.getPunishments(it.toString()) }
    return if (extra.isEmpty()) own else own + extra
}
