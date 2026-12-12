package pl.syntaxdevteam.punisherx.paper

import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import net.kyori.adventure.text.Component
import org.bukkit.command.ConsoleCommandSender
import pl.syntaxdevteam.punisherx.api.identity.Actor
import pl.syntaxdevteam.punisherx.api.operation.OperationId
import pl.syntaxdevteam.punisherx.api.operation.OperationResult
import pl.syntaxdevteam.punisherx.api.punishment.Punishment
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentDuration
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentTarget
import pl.syntaxdevteam.punisherx.common.time.DurationText
import pl.syntaxdevteam.punisherx.core.identity.TargetResolution
import pl.syntaxdevteam.punisherx.core.identity.TargetResolver
import pl.syntaxdevteam.punisherx.core.moderation.BanRequest
import pl.syntaxdevteam.punisherx.core.port.PageRequest
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.runtime.PunisherXCore

/** A console request of the temporary `/pxnext` command, or why the arguments are not one. */
internal sealed interface ConsoleRequest {
    data class Ban(val target: String, val duration: PunishmentDuration, val reason: String) : ConsoleRequest
    data class History(val target: String, val page: Int) : ConsoleRequest
    data class Invalid(val problem: String) : ConsoleRequest

    companion object {
        const val USAGE = "Usage: pxnext ban <target> <duration|perm> <reason...> | pxnext history <target> [page]"

        fun parse(args: List<String>): ConsoleRequest = when (args.firstOrNull()?.lowercase()) {
            "ban" -> parseBan(args.drop(1))
            "history" -> parseHistory(args.drop(1))
            else -> Invalid(USAGE)
        }

        private fun parseBan(args: List<String>): ConsoleRequest {
            if (args.size < 3) return Invalid(USAGE)
            val duration = when (args[1].lowercase()) {
                "perm", "permanent" -> PunishmentDuration.permanent()
                else -> when (val parsed = DurationText.parse(args[1])) {
                    is DurationText.Parsed -> parsed.duration
                    is DurationText.OutOfRange -> return Invalid("Duration out of range: ${args[1]}")
                    DurationText.NotDuration -> return Invalid("Expected a duration (30m, 2h, 7d) or perm, got: ${args[1]}")
                }
            }
            return Ban(args[0], duration, args.drop(2).joinToString(" "))
        }

        private fun parseHistory(args: List<String>): ConsoleRequest {
            if (args.size !in 1..2) return Invalid(USAGE)
            val page = args.getOrNull(1)?.toIntOrNull() ?: if (args.size == 2) return Invalid("Page must be a number") else 1
            if (page < 1) return Invalid("Page must be at least 1")
            return History(args[0], page)
        }
    }
}

/**
 * Temporary console entry point to the BAN slice (II.2c), until the shared commands of Skok III replace it. It only
 * translates text to core calls and core results to plain lines: target resolution, the ban itself and the history
 * are core's (strategy §3.4). Console only, so no permission mapping is needed yet; the actor is [Actor.Console].
 */
internal class ConsoleModeration(private val core: () -> PunisherXCore?, private val targets: TargetResolver) {

    suspend fun handle(args: List<String>): List<String> {
        val running = core() ?: return listOf("PunisherX core is not running")
        return when (val request = ConsoleRequest.parse(args)) {
            is ConsoleRequest.Invalid -> listOf(request.problem)
            is ConsoleRequest.Ban -> resolve(request.target, setOf(PunishmentTarget.Kind.PLAYER)) { target ->
                ban(running, (target as PunishmentTarget.Player), request)
            }
            is ConsoleRequest.History -> resolve(request.target, PunishmentTarget.Kind.entries.toSet()) { target ->
                history(running, target, request.page)
            }
        }
    }

    private suspend fun resolve(text: String, accepts: Set<PunishmentTarget.Kind>, then: suspend (PunishmentTarget) -> List<String>): List<String> =
        when (val resolution = targets.resolve(text, accepts)) {
            is TargetResolution.Resolved -> then(resolution.target)
            // A known name of an offline account is never picked automatically (SK2-01): the moderator repeats
            // the command with the exact identifier.
            is TargetResolution.Unconfirmed -> listOf("'$text' is not online; known accounts (repeat with realm:uuid):") +
                resolution.candidates.map { "  ${it.player} last seen as ${it.currentName} at ${it.lastSeen}" }
            is TargetResolution.Ambiguous -> listOf("'$text' matches several online players:") +
                resolution.sessions.map { "  ${it.player} ${it.name}" }
            is TargetResolution.Unknown -> listOf("Unknown target: $text")
            is TargetResolution.Invalid -> listOf("Invalid target '$text': ${resolution.reason}")
            is TargetResolution.Unavailable -> listOf("Target lookup unavailable: ${resolution.cause.javaClass.simpleName}")
        }

    private suspend fun ban(core: PunisherXCore, target: PunishmentTarget.Player, request: ConsoleRequest.Ban): List<String> {
        val operation = OperationId.random()
        return when (val result = core.ban(BanRequest(operation, Actor.Console, target.id, request.duration, request.reason))) {
            is OperationResult.Committed -> listOf("BAN recorded: ${describe(result.value)}") +
                result.effects.map { "  effect ${it.kind}: ${it.status}" }
            is OperationResult.Rejected -> listOf("BAN rejected: ${result.error.code}")
            is OperationResult.Unknown -> listOf("BAN outcome unknown (operation $operation); check the history before repeating")
        }
    }

    private suspend fun history(core: PunisherXCore, target: PunishmentTarget, page: Int): List<String> =
        when (val read = core.history(target, PageRequest((page - 1) * PAGE_SIZE, PAGE_SIZE))) {
            is ReadResult.Unavailable -> listOf("History unavailable: ${read.cause.javaClass.simpleName}")
            is ReadResult.Found -> listOf("History of $target, page $page: ${read.value.items.size} entries" +
                if (read.value.hasMore) " (more on page ${page + 1})" else "") +
                read.value.items.map { "  ${describe(it)}" }
        }

    private fun describe(punishment: Punishment): String =
        "${punishment.type} ${punishment.id} target=${punishment.target} by=${punishment.issuedBy} " +
            "issued=${punishment.issuedAt} expires=${punishment.expiresAt ?: "never"} reason=${punishment.reason}"

    private companion object {
        const val PAGE_SIZE = 10
    }
}

/** Paper registration of [ConsoleModeration]; the reply is sent from the thread that finishes the core call. */
internal class PxNextCommand(private val moderation: ConsoleModeration) : BasicCommand {

    override fun execute(stack: CommandSourceStack, args: Array<String>) {
        val sender = stack.sender
        if (sender !is ConsoleCommandSender) {
            sender.sendMessage(Component.text("pxnext is a temporary console-only command of the 2.0 skeleton"))
            return
        }
        launchDetached(
            block = { moderation.handle(args.toList()) },
            onResult = { lines -> lines.forEach { sender.sendMessage(Component.text(it)) } },
            onFailure = { sender.sendMessage(Component.text("pxnext failed: ${it.javaClass.simpleName}: ${it.message}")) },
        )
    }
}
