package pl.syntaxdevteam.punisherx.core.identity

import pl.syntaxdevteam.punisherx.api.identity.Realm
import pl.syntaxdevteam.punisherx.api.punishment.ServerId
import java.util.Locale

/** Value of the `identity.authority` setting (TZ-01). */
enum class AuthoritySetting {
    /** Follow the server: online mode gives [IdentityAuthority.ONLINE], offline mode [IdentityAuthority.OFFLINE]. */
    AUTO,
    ONLINE,
    OFFLINE,
    TRUSTED_PROXY;

    companion object {

        /** Reads the configuration text (`auto`, `online`, `offline`, `trusted-proxy`); blank means [AUTO]. */
        fun parse(text: String?): AuthoritySetting? = when (text?.trim()?.lowercase(Locale.ROOT)) {
            null, "", "auto" -> AUTO
            "online" -> ONLINE
            "offline" -> OFFLINE
            "trusted-proxy" -> TRUSTED_PROXY
            else -> null
        }
    }
}

/** Who vouches for the player UUIDs seen by this node. */
enum class IdentityAuthority(val namespace: IdentityNamespace) {
    /** The server authenticates players with Mojang itself. */
    ONLINE(IdentityNamespace.AUTHENTICATED),

    /** Nobody authenticates players; UUIDs are derived from nicknames and can be claimed by anyone. */
    OFFLINE(IdentityNamespace.UNAUTHENTICATED),

    /** An authenticating proxy forwards player UUIDs to this backend (the administrator's declaration, TZ-01). */
    TRUSTED_PROXY(IdentityNamespace.AUTHENTICATED),
}

/**
 * Whether the UUIDs of a realm come from authentication. A database holds one namespace for good: mixing
 * authenticated and unauthenticated UUIDs would let an offline player claim the account of an online one (TZ-02).
 */
enum class IdentityNamespace { AUTHENTICATED, UNAUTHENTICATED }

/** What the platform adapter can tell about proxy forwarding on this node (decision 33, U-46). */
enum class ForwardingState {
    /** Forwarding from an authenticating proxy is configured and active. */
    VERIFIED,

    /** The platform shows that no forwarding is configured. */
    ABSENT,

    /** The platform cannot tell. */
    UNKNOWN,
}

/** Identity domain stored with the data: every node that shares a database must agree on it (TZ-02, TZ-09). */
data class IdentityBinding(val realm: Realm, val namespace: IdentityNamespace)

/** Identity configuration of this node, as read from its settings. [realm] `null` means "not set". */
data class IdentitySettings(val authority: AuthoritySetting, val realm: Realm?)

/** Facts about this node reported by the platform adapter. */
data class NodeIdentityFacts(
    val onlineMode: Boolean,
    val forwarding: ForwardingState,
    /** Own server id, used as the default realm of unauthenticated nodes; `null` on a node without one. */
    val serverId: ServerId?,
)

/** The resolved identity domain of this node: the realm every UUID it sees belongs to, and who vouches for it. */
data class IdentityContext(val authority: IdentityAuthority, val realm: Realm) {

    val namespace: IdentityNamespace
        get() = authority.namespace

    val binding: IdentityBinding
        get() = IdentityBinding(realm, namespace)
}

/** Why the identity configuration cannot be used; start-up stops with this problem (TZ-01). */
enum class IdentityProblem {
    ONLINE_REQUIRES_ONLINE_MODE,
    OFFLINE_REQUIRES_OFFLINE_MODE,

    /** A server in online mode authenticates players itself and cannot receive forwarded identities. */
    TRUSTED_PROXY_REQUIRES_OFFLINE_MODE,

    /** `trusted-proxy` is declared, but the platform shows no proxy forwarding (U-46). */
    FORWARDING_ABSENT,

    /** The realm `online` holds Mojang accounts only; unauthenticated UUIDs must use another realm. */
    ONLINE_REALM_RESERVED,

    /** The configured realm differs from the realm stored with the data. */
    REALM_MISMATCH,

    /** The node's namespace differs from the namespace stored with the data. */
    NAMESPACE_MISMATCH,
}

/** Something the administrator should know, which does not stop start-up. */
enum class IdentityWarning {
    /** `trusted-proxy` is declared and the platform cannot confirm forwarding. */
    FORWARDING_UNVERIFIED,
}

/** Result of [IdentityPolicy.resolve]. */
sealed class IdentityResolution {

    /**
     * The configuration is usable. When [bindingToStore] is not `null`, the data has no binding yet: storage
     * stores it so that the first committed binding wins, then start-up resolves again with the stored one.
     */
    data class Accepted(
        val context: IdentityContext,
        val bindingToStore: IdentityBinding?,
        val warnings: List<IdentityWarning>,
    ) : IdentityResolution()

    data class Rejected(val problem: IdentityProblem) : IdentityResolution()
}

/**
 * Rules that turn the identity settings, the platform facts and the stored binding into the identity domain
 * of this node (TZ-01, TZ-02, decisions 32 and 33). A pure function: platform adapters gather the inputs and
 * storage keeps the binding.
 */
object IdentityPolicy {

    /** Realm of nodes without a server id and of the network (proxy) when nothing else is configured. */
    val NETWORK_REALM: Realm = Realm.of("network")

    fun resolve(settings: IdentitySettings, facts: NodeIdentityFacts, stored: IdentityBinding?): IdentityResolution {
        val authority = when (settings.authority) {
            AuthoritySetting.AUTO -> if (facts.onlineMode) IdentityAuthority.ONLINE else IdentityAuthority.OFFLINE
            AuthoritySetting.ONLINE ->
                if (facts.onlineMode) IdentityAuthority.ONLINE else return reject(IdentityProblem.ONLINE_REQUIRES_ONLINE_MODE)
            AuthoritySetting.OFFLINE ->
                if (!facts.onlineMode) IdentityAuthority.OFFLINE else return reject(IdentityProblem.OFFLINE_REQUIRES_OFFLINE_MODE)
            AuthoritySetting.TRUSTED_PROXY ->
                if (!facts.onlineMode) IdentityAuthority.TRUSTED_PROXY else return reject(IdentityProblem.TRUSTED_PROXY_REQUIRES_OFFLINE_MODE)
        }
        val warnings = mutableListOf<IdentityWarning>()
        if (authority == IdentityAuthority.TRUSTED_PROXY) {
            when (facts.forwarding) {
                ForwardingState.ABSENT -> return reject(IdentityProblem.FORWARDING_ABSENT)
                ForwardingState.UNKNOWN -> warnings += IdentityWarning.FORWARDING_UNVERIFIED
                ForwardingState.VERIFIED -> Unit
            }
        }

        if (stored != null && stored.namespace != authority.namespace) return reject(IdentityProblem.NAMESPACE_MISMATCH)
        if (stored != null && settings.realm != null && settings.realm != stored.realm) {
            return reject(IdentityProblem.REALM_MISMATCH)
        }
        val realm = settings.realm ?: stored?.realm ?: defaultRealm(authority, facts)
        if (realm == Realm.ONLINE && authority.namespace == IdentityNamespace.UNAUTHENTICATED) {
            return reject(IdentityProblem.ONLINE_REALM_RESERVED)
        }
        val context = IdentityContext(authority, realm)
        return IdentityResolution.Accepted(context, if (stored == null) context.binding else null, warnings.toList())
    }

    // 1.x: an online server uses `online`; others use their server name, or `network` without one (TZ-02).
    private fun defaultRealm(authority: IdentityAuthority, facts: NodeIdentityFacts): Realm = when {
        authority == IdentityAuthority.ONLINE -> Realm.ONLINE
        facts.serverId != null -> Realm.of(facts.serverId.id)
        else -> NETWORK_REALM
    }

    private fun reject(problem: IdentityProblem) = IdentityResolution.Rejected(problem)
}
