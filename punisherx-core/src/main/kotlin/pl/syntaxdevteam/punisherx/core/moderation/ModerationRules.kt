package pl.syntaxdevteam.punisherx.core.moderation

import pl.syntaxdevteam.punisherx.api.punishment.PunishmentScope
import pl.syntaxdevteam.punisherx.api.punishment.PunishmentType
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import pl.syntaxdevteam.punisherx.core.port.PermissionNode

/**
 * Permission nodes of punishment operations, declared once for every platform (decision 4). Using a type needs
 * its command node; a target holding the protection node cannot be given that type. Protection is never a
 * permission to do anything (U-2).
 */
object ModerationPermissions {

    /** Node an executing player needs to issue [type]. */
    fun issue(type: PunishmentType): PermissionNode = PermissionNode("punisherx.cmd.${nodeName(type)}")

    /** Node that protects a target from [type]. */
    fun protection(type: PunishmentType): PermissionNode = PermissionNode("punisherx.bypass.${nodeName(type)}")

    private fun nodeName(type: PunishmentType): String = when (type) {
        PunishmentType.BAN_IP -> "banip"
        else -> type.name.lowercase()
    }
}

/**
 * What a new connection meets when the punishment state of the player cannot be read (decision F-01).
 * Punishments known to be active are enforced in both modes.
 */
enum class UnknownStatePolicy {
    /** Refuse the connection with "moderation temporarily unavailable" (default). */
    DENY,

    /** Let the player in; every such admission is logged. */
    ALLOW,
}

/**
 * Settings of the moderation use cases on one node.
 *
 * [localServer] is the server this node is, used to decide whether a server-scoped punishment applies here;
 * `null` on a stand-alone server without a configured id, where only network-wide punishments apply.
 */
class ModerationSettings(
    val localServer: ServerId? = null,
    val unknownStatePolicy: UnknownStatePolicy = UnknownStatePolicy.DENY,
) {

    /** `true` when a punishment with [scope] restricts players on this node. */
    fun appliesHere(scope: PunishmentScope): Boolean = when (scope) {
        PunishmentScope.Network -> true
        is PunishmentScope.Server -> localServer != null && scope.appliesTo(localServer)
    }
}
