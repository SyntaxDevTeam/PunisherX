package pl.syntaxdevteam.punisherx.core.identity

import pl.syntaxdevteam.punisherx.core.port.IdentityBindingStore
import pl.syntaxdevteam.punisherx.core.port.ReadResult
import pl.syntaxdevteam.punisherx.core.port.WriteResult

/** Result of [IdentityStartup.establish]. */
sealed class IdentityEstablishment {

    /** The node may start in [context]. [newlyBound] is true when this node stored the binding of the data. */
    data class Established(
        val context: IdentityContext,
        val warnings: List<IdentityWarning>,
        val newlyBound: Boolean,
    ) : IdentityEstablishment()

    /** The configuration cannot be used with this platform or with the data; start-up stops. */
    data class Rejected(val problem: IdentityProblem) : IdentityEstablishment()

    /** The binding could not be read or stored; start-up stops rather than guess the domain (U-14). */
    data class StorageUnavailable(val cause: Throwable) : IdentityEstablishment()
}

/**
 * Start-up step that fixes the identity domain of a node: reads the stored binding, applies [IdentityPolicy], and
 * stores the binding when the data has none. When another node stored a binding first, the policy runs again
 * with that binding, so the first committed binding wins for every node (TZ-02, decision SK2-02).
 */
object IdentityStartup {

    suspend fun establish(
        settings: IdentitySettings,
        facts: NodeIdentityFacts,
        bindings: IdentityBindingStore,
    ): IdentityEstablishment {
        val stored = when (val read = bindings.load()) {
            is ReadResult.Found -> read.value
            is ReadResult.Unavailable -> return IdentityEstablishment.StorageUnavailable(read.cause)
        }
        val accepted = when (val first = IdentityPolicy.resolve(settings, facts, stored)) {
            is IdentityResolution.Rejected -> return IdentityEstablishment.Rejected(first.problem)
            is IdentityResolution.Accepted -> first
        }
        val toStore = accepted.bindingToStore
            ?: return IdentityEstablishment.Established(accepted.context, accepted.warnings, newlyBound = false)

        return when (val write = bindings.bindIfAbsent(toStore)) {
            is WriteResult.Written -> IdentityEstablishment.Established(accepted.context, accepted.warnings, newlyBound = true)
            is WriteResult.AlreadyWritten -> when (val again = IdentityPolicy.resolve(settings, facts, write.value)) {
                is IdentityResolution.Rejected -> IdentityEstablishment.Rejected(again.problem)
                is IdentityResolution.Accepted -> IdentityEstablishment.Established(again.context, again.warnings, newlyBound = false)
            }
            is WriteResult.NotWritten -> IdentityEstablishment.StorageUnavailable(write.cause)
            is WriteResult.Unknown -> IdentityEstablishment.StorageUnavailable(write.cause)
        }
    }
}
