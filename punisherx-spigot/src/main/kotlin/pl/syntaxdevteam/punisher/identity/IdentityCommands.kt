package pl.syntaxdevteam.punisher.identity

import pl.syntaxdevteam.punisher.compatibility.*
import org.bukkit.command.CommandSender
import pl.syntaxdevteam.punisher.PunisherX
import java.util.UUID

fun PunisherX.resolvePlayerUuidOrNotify(identifier: String, sender: CommandSender): UUID? =
    resolveIdentityOrNotify(identifier, sender)?.uuid

fun PunisherX.resolveIdentityOrNotify(identifier: String, sender: CommandSender): PlayerIdentity? {
    val result = resolvePlayerIdentity(identifier)
    if (result is IdentityResolution.Resolved) {
        auditIdentityChoice(sender, result.identity, identifier)
        return result.identity
    }

    val key = when (result) {
        IdentityResolution.Ambiguous -> "identity_ambiguous"
        IdentityResolution.Unavailable -> "identity_unavailable"
        else -> "identity_unconfirmed"
    }
    sender.sendMessage(messageHandler.stringMessageToComponent("error", key))
    return null
}

fun PunisherX.findConfirmedPlayerUuid(identifier: String): UUID? =
    (resolveCurrentPlayerIdentity(identifier) as? IdentityResolution.Resolved)?.identity?.uuid

fun PunisherX.resolveModerationTarget(identifier: String, sender: CommandSender): ModerationTarget? {
    canonicalIp(identifier)?.let { return ModerationTarget.IpTarget(it) }
    return resolveIdentityOrNotify(identifier, sender)?.let { ModerationTarget.PlayerTarget(it.uuid, it.canonicalName ?: identifier) }
}
