package pl.syntaxdevteam.punisher.compatibility.bedrock

import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import pl.syntaxdevteam.punisher.PunisherX
import pl.syntaxdevteam.punisher.commands.*
import pl.syntaxdevteam.punisher.gui.PunisherMain
import pl.syntaxdevteam.punisher.permissions.PermissionChecker as Permissions
import pl.syntaxdevteam.punisher.permissions.PermissionChecker.PermissionKey as Key
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

private typealias Button = Pair<String, () -> Unit>

/** One command invocation. Never parse client input as a command line. */
internal class BedrockMenus private constructor(
    private val plugin: PunisherX,
    private val stack: CommandSourceStack,
    private val player: Player,
    private val integration: BedrockIntegration,
    private val fallback: () -> Unit,
) {
    companion object {
        fun open(plugin: PunisherX, stack: CommandSourceStack, feature: String,
                 fallback: () -> Unit, screen: BedrockMenus.() -> Unit): Boolean {
            val player = stack.sender as? Player ?: return false
            if (!plugin.isBedrock(player)) return false
            val path = "integration.bedrock.forms"
            if (!plugin.config.getBoolean("$path.enabled", true) ||
                !plugin.config.getBoolean("$path.$feature", true)) return false
            try {
                BedrockMenus(plugin, stack, player, plugin.bedrock, fallback).screen()
            } catch (error: Exception) {
                plugin.logger.warning("Cannot open Bedrock $feature form: ${error.message}")
                return false
            }
            return true
        }
    }

    private val db get() = plugin.databaseHandler
    private val date = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
    private fun label(key: String) = plugin.messageHandler.stringMessageToStringNoPrefix("bedrock", key)
    private fun literal(value: String) = value.replace(Regex("[§\\p{Cc}\\p{Cf}]"), " ")
    private fun denied() = player.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "no_permission"))
    private fun invalid() = player.sendMessage(label("invalid"))
    private fun manage(key: Key) = Permissions.hasWithManage(player, key)
    private fun read(key: Key) = Permissions.hasWithSee(player, key)
    private fun allowed(key: Key) = Permissions.hasWithLegacy(player, key)
    private fun canNotes() = manage(Key.MANAGE_NOTES) || read(Key.SEE_NOTES)
    private fun canReports() = manage(Key.MANAGE_REPORTS) || read(Key.SEE_REPORTS)
    private fun name(id: UUID) = literal(plugin.server.getOfflinePlayer(id).name ?: id.toString())

    private fun show(form: NativeForm) {
        val id = player.uniqueId
        val token = integration.sessions.begin(id)
        val sent = integration.send(id, form) { action ->
            if (action == null) {
                integration.sessions.consume(id, token)
            } else if (plugin.isEnabled && plugin.bedrock === integration) {
                plugin.schedulerAdapter.runForPlayer(player, Runnable {
                    if (!integration.sessions.consume(id, token) || !plugin.isEnabled ||
                        plugin.bedrock !== integration || !player.isOnline || plugin.server.getPlayer(id) !== player) return@Runnable
                    try {
                        action.run()
                    } catch (error: Exception) {
                        plugin.logger.warning("Bedrock form action failed: ${error.message}")
                        player.sendMessage(plugin.messageHandler.stringMessageToComponent("error", "db_error"))
                    }
                })
            }
        }
        if (!sent && integration.sessions.consume(id, token)) fallback()
    }

    private fun menu(title: String, body: String, buttons: List<Button>) {
        show(NativeForm.Menu(title, body, buttons.map { it.first }) { buttons[it].second() })
    }

    private fun confirm(body: String, action: () -> Unit) =
        show(NativeForm.Confirm(label("confirm"), body, label("accept"), label("cancel"), action))

    private fun page(title: String, number: Int, entries: List<Button>, more: Boolean,
                     extras: List<Button>, navigate: (Int) -> Unit) {
        val buttons = entries.toMutableList()
        if (number > 1) buttons += label("previous") to { navigate(number - 1) }
        if (more) buttons += label("next") to { navigate(number + 1) }
        buttons += extras
        menu("$title · $number", if (entries.isEmpty()) label("empty") else "", buttons)
    }

    fun panel() {
        if (!manage(Key.PANELS_COMMAND)) return denied()
        val buttons = mutableListOf<Button>()
        buttons += label("online") to { targets(false, false) }
        buttons += label("offline") to { targets(false, true) }
        if (canReports() && plugin.config.getBoolean("integration.bedrock.forms.reports", true)) buttons += label("reports") to { reports() }
        buttons += label("inventory") to {
            if (manage(Key.PANELS_COMMAND)) PunisherMain(plugin).open(player) else denied()
        }
        menu("PunisherX", "", buttons)
    }

    private fun targets(reporting: Boolean, offline: Boolean, number: Int = 1) {
        if (!reporting && !manage(Key.PANELS_COMMAND)) return denied()
        val now = System.currentTimeMillis()
        val players: List<OfflinePlayer> = if (offline) {
            Bukkit.getOfflinePlayers().filter { !it.isOnline && !it.name.isNullOrBlank() &&
                (!reporting || now - it.lastSeen in 0..3_600_000L) }
        } else plugin.server.onlinePlayers.filter { player.canSee(it) }
        val rows = players.filterNot { reporting && it.uniqueId == player.uniqueId }
            .sortedBy { it.name?.lowercase() }.drop((number - 1) * 10).take(11)
        val entries = rows.take(10).map { target ->
            val id = target.uniqueId
            literal(target.name ?: id.toString()) to { if (reporting) report(id) else actions(id) }
        }
        page(label(if (offline) "offline" else "online"), number, entries, rows.size > 10,
            listOf(label("back") to { if (reporting) report(null) else panel() })) { targets(reporting, offline, it) }
    }

    private fun actions(id: UUID) {
        if (!manage(Key.PANELS_COMMAND)) return denied()
        val buttons = mutableListOf<Button>()
        if (plugin.config.getBoolean("integration.bedrock.forms.punishments", true)) {
            for (key in listOf(Key.BAN, Key.BANIP, Key.MUTE, Key.WARN, Key.KICK, Key.JAIL)) {
                if (allowed(key)) buttons += label(key.name.lowercase()) to { punish(id, key) }
            }
        }
        if (allowed(Key.HISTORY)) buttons += label("history") to {
            HistoryCommand(plugin, plugin.playerIPManager).execute(stack, arrayOf(id.toString()))
        }
        if (canNotes()) buttons += label("notes") to { NoteCommand(plugin).execute(stack, arrayOf("list", id.toString())) }
        buttons += label("back") to { panel() }
        menu(name(id), id.toString(), buttons)
    }

    private fun punish(id: UUID, key: Key) {
        if (!manage(Key.PANELS_COMMAND) || !allowed(key)) return denied()
        val title = label(key.name.lowercase()) + " · " + name(id)
        val fields = if (key == Key.KICK) listOf(label("reason")) else listOf(label("duration"), label("reason"))
        show(NativeForm.Input(title, fields) { values ->
            val reason = values.last()
            val time = if (key == Key.KICK) "" else values.first()
            val seconds = time.takeIf { it.isNotEmpty() }?.let { runCatching { plugin.timeHandler.parseTime(it) }.getOrNull() }
            if (!validReason(reason) || reason.startsWith("--") || reason.any { it == '§' } ||
                (time.isNotEmpty() && (seconds == null || seconds !in 1..(Long.MAX_VALUE - System.currentTimeMillis()) / 1000)) ||
                (time.isEmpty() && key != Key.KICK && runCatching { plugin.timeHandler.parseTime(reason) }.isSuccess)) {
                invalid()
                return@Input
            }
            if (!manage(Key.PANELS_COMMAND) || !allowed(key)) return@Input denied()
            val duration = if (key == Key.KICK) "" else time.ifEmpty { label("permanent") }
            confirm("$title\n$id\n$duration\n$reason") {
                if (!manage(Key.PANELS_COMMAND) || !allowed(key)) return@confirm denied()
                val command = when (key) {
                    Key.BAN -> BanCommand(plugin)
                    Key.BANIP -> BanIpCommand(plugin)
                    Key.MUTE -> MuteCommand(plugin)
                    Key.WARN -> WarnCommand(plugin)
                    Key.KICK -> KickCommand(plugin)
                    Key.JAIL -> JailCommand(plugin)
                    else -> return@confirm
                }
                command.execute(stack, listOf(id.toString(), time, reason).filter { it.isNotEmpty() }.toTypedArray())
            }
        })
    }

    private fun validReason(text: String) = text.length in 3..255 && text.none { it.isISOControl() }

    fun report(id: UUID?) {
        if (id == null) {
            menu(label("report"), "", listOf(label("online") to { targets(true, false) },
                label("recent") to { targets(true, true) }))
            return
        }
        val target = name(id)
        show(NativeForm.Input(target, listOf(label("reason"))) { values ->
            val reason = values.single()
            if (!validReason(reason)) return@Input invalid()
            confirm("$target\n$id\n${literal(reason)}") {
                ReportCommand(plugin).execute(stack, arrayOf(id.toString(), reason))
            }
        })
    }

    fun reports(number: Int = 1, closed: Boolean = false) {
        if (!canReports()) return denied()
        val size = plugin.config.getInt("reports.page-size", 10).coerceIn(1, 50)
        if (number !in 1..Int.MAX_VALUE / size) return invalid()
        val rows = db.getReports(size + 1, (number - 1) * size, closed)
        val entries = rows.take(size).map { row ->
            "#${row.id} · ${name(row.suspect)}" to { details(row.id, number, closed) }
        }
        val switch = label(if (closed) "reports" else "closed") to { reports(1, !closed) }
        page(label(if (closed) "closed" else "reports"), number, entries, rows.size > size, listOf(switch)) {
            reports(it, closed)
        }
    }

    fun details(id: Int, number: Int = 1, closed: Boolean = false) {
        if (!canReports()) return denied()
        val row = db.getReports(reportId = id).firstOrNull() ?: return invalid()
        val buttons = mutableListOf<Button>()
        if (row.status == "OPEN" && manage(Key.MANAGE_REPORTS)) {
            for (verb in listOf("resolve", "reject")) buttons += label(verb) to {
                show(NativeForm.Input("#$id · ${label(verb)}", listOf(label("note"))) { values ->
                    val note = values.single()
                    if (!validReason(note)) return@Input invalid()
                    confirm("#$id · ${label(verb)}\n${literal(note)}") {
                        ReportsCommand(plugin).execute(player, arrayOf(verb, id.toString(), note))
                    }
                })
            }
        }
        buttons += label("back") to { reports(number, closed) }
        val body = "${name(row.player)} → ${name(row.suspect)}\n${row.suspect}\n${date.format(row.filedAt)}\n" +
            literal(row.reason) + "\n" + literal(row.status + " " + row.handledBy.orEmpty() + " " + row.note.orEmpty())
        menu("#$id", body, buttons)
    }

    fun history(id: UUID, number: Int) {
        if (id != player.uniqueId && !allowed(Key.HISTORY)) return denied()
        if (number !in 1..Int.MAX_VALUE / 10) return invalid()
        val rows = db.getPunishmentHistory(id.toString(), 11, (number - 1) * 10)
        val entries = rows.take(10).map { row ->
            val title = "#${row.id} · ${literal(row.type)} · ${date.format(Instant.ofEpochMilli(row.start))}"
            title to {
                if (id != player.uniqueId && !allowed(Key.HISTORY)) denied()
                else {
                    val end = if (row.end < 0) label("permanent") else date.format(Instant.ofEpochMilli(row.end))
                    val status = if (row.undone) label("undone") else end
                    menu(title, "${name(id)}\n$status\n${literal(row.reason)}",
                        listOf(label("back") to { history(id, number) }))
                }
            }
        }
        page(label("history") + " · " + name(id), number, entries, rows.size > 10, emptyList()) { history(id, it) }
    }

    fun notes(id: UUID, number: Int) {
        if (!canNotes()) return denied()
        val rows = db.getStaffNotes(id, 11, (number - 1) * 10)
        val entries = rows.take(10).map { row ->
            val title = "#${row.id} · ${literal(row.author)} · ${date.format(Instant.ofEpochMilli(row.createdAt))}"
            title to {
                if (!canNotes()) denied()
                else {
                    val buttons = mutableListOf<Button>()
                    if (manage(Key.MANAGE_NOTES)) buttons += label("remove") to {
                        confirm(label("remove") + " · " + title) {
                            NoteCommand(plugin).execute(stack, arrayOf("remove", id.toString(), row.id.toString()))
                        }
                    }
                    buttons += label("back") to { notes(id, number) }
                    menu(title, literal(row.content), buttons)
                }
            }
        }
        val extras = mutableListOf<Button>()
        if (manage(Key.MANAGE_NOTES)) extras += label("add") to { addNote(id) }
        page(label("notes") + " · " + name(id), number, entries, rows.size > 10, extras) { notes(id, it) }
    }

    fun addNote(id: UUID) {
        if (!manage(Key.MANAGE_NOTES)) return denied()
        show(NativeForm.Input(name(id), listOf(label("note"))) { values ->
            val content = values.single()
            if (content.length !in 3..500 || content.any { it.isISOControl() }) return@Input invalid()
            confirm("${name(id)}\n$id\n${literal(content)}") {
                NoteCommand(plugin).execute(stack, arrayOf("add", id.toString(), content))
            }
        })
    }
}
