package pl.syntaxdevteam.punisher.compatibility.bedrock

import org.bukkit.configuration.ConfigurationSection
import pl.syntaxdevteam.punisher.identity.canonicalIp
import java.util.UUID

/** Diagnostics count distinct concurrent accounts only. Shared NAT is not proof of proxying. */
internal class ProxyAddresses(
    private val excluded: Set<String> = emptySet(),
    private val threshold: Int = 0,
    private val warning: (String) -> Unit = {},
) {
    private val sessions = mutableMapOf<UUID, String>()
    private val counts = mutableMapOf<String, Int>()
    private var lastWarning: Long? = null

    fun excluded(address: String) = excluded.isNotEmpty() && canonicalIp(address) in excluded

    @Synchronized
    fun join(id: UUID, raw: String?) {
        if (threshold < 2) return
        leave(id)
        val address = raw?.let(::canonicalIp) ?: return
        sessions[id] = address
        val count = (counts[address] ?: 0) + 1
        counts[address] = count
        val now = System.nanoTime()
        if (count < threshold || lastWarning?.let { now - it < 300_000_000_000L } == true) return
        lastWarning = now
        warning("$count concurrent players share one address. Check Velocity/BungeeCord/Geyser IP forwarding before using IP bans. Shared NAT is also possible.")
    }

    @Synchronized
    fun leave(id: UUID) {
        val address = sessions.remove(id) ?: return
        val remaining = counts.getValue(address) - 1
        if (remaining == 0) counts.remove(address) else counts[address] = remaining
    }

    companion object {
        fun load(config: ConfigurationSection, warn: (String) -> Unit): ProxyAddresses {
            val root = "integration.bedrock.proxy"
            val excluded = config.getStringList("$root.infrastructure-addresses").mapNotNull {
                canonicalIp(it.trim()).also { ip -> if (ip == null) warn("Ignoring invalid literal in $root.infrastructure-addresses") }
            }.toSet()
            val threshold = if (config.getBoolean("$root.warn-about-shared-ip", true))
                config.getInt("$root.shared-ip-threshold", 5).coerceAtLeast(2) else 0
            return ProxyAddresses(excluded, threshold, warn)
        }
    }
}
