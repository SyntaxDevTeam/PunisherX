package pl.syntaxdevteam.punisher.identity

import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

// Only confirmed sessions or records can supply a UUID. Keep prefixes in the lookup key.
internal fun isPlayerName(name: String): Boolean =
    name.length in 1..64 && (simpleName.matches(name) || prefixedName.matches(name))

private val simpleName = Regex("[A-Za-z0-9_]+(?: [A-Za-z0-9_]+)*")
private val prefixedName = Regex("(?:[A-Za-z_][A-Za-z0-9_]*)?[.!*+~#@-]+[A-Za-z0-9_]+(?: [A-Za-z0-9_]+)*")

// A selector or a multi-word gamertag must never become a command argument.
internal fun actionTarget(name: String, uuid: UUID): String =
    if (!isPlayerName(name) || ' ' in name || name.startsWith('@') || name.startsWith("--")) uuid.toString() else name

data class PlayerIdentity(val realm: String, val uuid: UUID, val canonicalName: String?, val authority: String)
sealed interface IdentityResolution {
    data class Resolved(val identity: PlayerIdentity) : IdentityResolution
    data object NotFound : IdentityResolution
    data object Ambiguous : IdentityResolution
    data object Unavailable : IdentityResolution
}

class IdentityNotResolvedException(val resolution: IdentityResolution) : IllegalArgumentException("Player identity is not confirmed; specify a canonical UUID")

data class IdentitySettings(val realm: String, val authority: String, val onlineDomain: Boolean) {
    companion object {
        fun create(realm: String?, authority: String?, onlineMode: Boolean): IdentitySettings {
            val source = (authority ?: "auto").lowercase(Locale.ROOT)
            require(source in setOf("auto", "online", "offline", "trusted-proxy")) { "Invalid identity.authority" }
            require(source != "online" || onlineMode) { "identity.authority=online requires online-mode" }
            require(source != "offline" || !onlineMode) { "identity.authority=offline requires offline-mode" }
            val online = source == "online" || source == "trusted-proxy" || (source == "auto" && onlineMode)
            require((online && source != "trusted-proxy") || !realm.isNullOrBlank()) {
                "Offline and trusted-proxy identity modes require an explicit identity.realm"
            }
            val domain = realm?.takeIf { it.isNotBlank() } ?: "online"
            require(domain.matches(Regex("[a-z0-9][a-z0-9_.-]{0,63}"))) { "identity.realm must be a lowercase domain identifier of up to 64 characters" }
            val effective = if (source == "auto") if (online) "online" else "offline" else source
            return IdentitySettings(domain, effective, online)
        }
    }
}

/** Current sessions and join observations that have not yet reached the database. */
class PlayerIdentityDirectory(val settings: IdentitySettings) {
    private val sessions = ConcurrentHashMap<UUID, PlayerIdentity>()
    private val pending = ConcurrentHashMap<UUID, PlayerIdentity>()

    fun joined(uuid: UUID, name: String) {
        sessions[uuid] = PlayerIdentity(settings.realm, uuid, name, settings.authority)
    }

    internal fun observe(uuid: UUID, name: String): PlayerIdentity =
        PlayerIdentity(settings.realm, uuid, name, settings.authority).also {
            pending[uuid] = it
            sessions[uuid] = it
        }

    internal fun persisted(identity: PlayerIdentity) {
        pending.computeIfPresent(identity.uuid) { _, latest -> if (latest === identity) null else latest }
    }

    fun left(uuid: UUID) { sessions.remove(uuid) }

    fun resolve(identifier: String): IdentityResolution {
        val explicit = runCatching { UUID.fromString(identifier) }.getOrNull()
            ?.takeIf { it.toString().equals(identifier, ignoreCase = true) }
        if (explicit != null) return IdentityResolution.Resolved(PlayerIdentity(settings.realm, explicit, sessions[explicit]?.canonicalName, "explicit-uuid"))
        if (!isPlayerName(identifier)) return IdentityResolution.NotFound
        val matches = sessions.values.filter { it.canonicalName.equals(identifier, ignoreCase = true) }
        return when (matches.size) {
            0 -> IdentityResolution.NotFound
            1 -> IdentityResolution.Resolved(matches.single())
            else -> IdentityResolution.Ambiguous
        }
    }

    internal fun resolveKnown(
        identifier: String,
        findRecorded: (String) -> List<PlayerIdentity>,
        findLegacy: (String) -> Set<UUID>,
        supersedesLegacyProfile: (UUID) -> Boolean,
        findName: (UUID) -> String? = { null },
    ): IdentityResolution {
        val current = resolve(identifier)
        if (current is IdentityResolution.Resolved && current.identity.canonicalName == null) {
            val identity = current.identity
            val name = sessions[identity.uuid]?.canonicalName ?: pending[identity.uuid]?.canonicalName
                ?: findName(identity.uuid)?.takeIf(::isPlayerName)
            return IdentityResolution.Resolved(identity.copy(canonicalName = name))
        }
        if (current != IdentityResolution.NotFound || !isPlayerName(identifier)) return current

        val name = identifier.lowercase(Locale.ROOT)
        val unpersisted = pending.toMap()
        // SQL collations may consider distinct prefixes equivalent.
        val recorded = findRecorded(name).filter {
            it.uuid !in unpersisted && it.canonicalName.equals(name, ignoreCase = true)
        }
        val candidates = recorded + unpersisted.values.filter { it.canonicalName.equals(name, ignoreCase = true) }
        val result = when (candidates.size) {
            0 -> {
                // Older sources cannot bring back an alias superseded by a join observation.
                val legacy = findLegacy(name).filter { it !in unpersisted && !supersedesLegacyProfile(it) }
                when (legacy.size) {
                    0 -> IdentityResolution.NotFound
                    1 -> IdentityResolution.Resolved(PlayerIdentity(settings.realm, legacy.single(), identifier, "local-history"))
                    else -> IdentityResolution.Ambiguous
                }
            }
            1 -> IdentityResolution.Resolved(candidates.single())
            else -> IdentityResolution.Ambiguous
        }
        // A player may have joined while the offline lookup was in progress.
        return resolve(identifier).takeUnless { it == IdentityResolution.NotFound } ?: result
    }
}
