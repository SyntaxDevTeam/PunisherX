package pl.syntaxdevteam.punisher.commands

import net.kyori.adventure.text.minimessage.MiniMessage
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.permissions.IpVisibility

/** One console line for every punishment and reversal, whoever issued it. --silent hides chat messages, not logs. */
internal object PunishmentLog {
    private val ISSUED = mapOf(
        "BAN" to "banned", "BANIP" to "IP-banned", "MUTE" to "muted",
        "WARN" to "warned", "JAIL" to "jailed", "KICK" to "kicked"
    )

    fun issued(
        plugin: PunisherX,
        uuid: Any?,
        placeholders: Map<String, String>,
        silent: Boolean = false,
        mark: String? = null,
        template: String? = null,
        online: Boolean = true
    ) {
        val type = placeholders["type"].orEmpty()
        val details = listOfNotNull(
            placeholders["time"]?.takeUnless { type == "KICK" }?.let { "time: $it" },
            "reason: ${placeholders["reason"]?.ifBlank { null } ?: "-"}",
            placeholders["id"]?.let { "ID: $it" },
            template?.let { "template: $it" },
            mark?.let { "mark: $it" },
            "silent".takeIf { silent },
            "player offline".takeUnless { online }
        )
        write(plugin, "${subject(plugin, placeholders["player"].orEmpty(), uuid)} has been ${ISSUED[type] ?: type} " +
            "by ${placeholders["operator"]} (${details.joinToString(", ")})")
    }

    fun reversed(plugin: PunisherX, player: String, uuid: Any?, action: String, operator: String, details: String? = null) =
        write(plugin, "${subject(plugin, player, uuid)} has been $action by $operator" + details?.let { " ($it)" }.orEmpty())

    /** The logger reads MiniMessage and rejects section signs, while names and reasons are plain text. */
    fun write(plugin: PunisherX, line: String) =
        plugin.logger.info(MiniMessage.miniMessage().escapeTags(line.replace(Regex("[\\p{Cntrl}\\u00a7]"), " ")))

    private fun subject(plugin: PunisherX, player: String, uuid: Any?): String =
        if (uuid != null) "Player $player" + if (player == uuid.toString()) "" else " ($uuid)"
        else "IP ${IpVisibility.displayAddress(plugin, plugin.server.consoleSender, player)}"
}
