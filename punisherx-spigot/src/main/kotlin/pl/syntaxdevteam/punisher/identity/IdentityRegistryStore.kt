package pl.syntaxdevteam.punisher.identity

import java.sql.Connection
import java.sql.SQLException
import java.util.Locale
import java.util.UUID

/** Stores confirmed joins inside the database identity realm. */
internal object IdentityRegistryStore {
    fun bind(connection: Connection, settings: IdentitySettings) {
        val domain = settings.realm + if (settings.onlineDomain) ":online" else ":offline"
        try {
            connection.prepareStatement("INSERT INTO player_identity_domain (id, domain) SELECT 1, ? WHERE NOT EXISTS (SELECT 1 FROM player_identity_domain WHERE id = 1)").use {
                it.setString(1, domain); it.executeUpdate()
            }
        } catch (error: SQLException) {
            // Concurrent first start: accept only an independently confirmed matching binding.
            if (boundDomain(connection) != domain) throw error
        }
        check(boundDomain(connection) == domain) { "Identity domain mismatch: use a separate database for different realms or online/offline namespaces" }
    }

    /**
     * Blank realms are automatic, not an assertion of proxy trust. The database
     * is authoritative for shared installations, even when backend scopes differ.
     * Never rewrite an existing binding or cross an online/offline namespace.
     */
    fun resolveAndBind(connection: Connection, realm: String?, authority: String?, onlineMode: Boolean, scope: String): IdentitySettings {
        val explicit = realm?.takeIf { it.isNotBlank() }
        if (explicit != null) {
            return IdentitySettings.create(explicit, authority, onlineMode).also { bind(connection, it) }
        }

        val normalizedScope = scope.trim().lowercase(Locale.ROOT)
            .takeIf { it.matches(Regex("[a-z0-9][a-z0-9_.-]{0,63}")) } ?: "network"
        val requested = IdentitySettings.create(normalizedScope, authority, onlineMode)
        val initial = if (requested.onlineDomain && requested.authority != "trusted-proxy") requested.copy(realm = "online") else requested

        // Use the first committed binding rather than a backend's scope when
        // several backends initialize the same database at the same time.
        val existing = boundDomain(connection)
        if (existing == null) {
            try {
                bind(connection, initial)
            } catch (error: Exception) {
                if (boundDomain(connection) == null) throw error
            }
        }
        val domain = checkNotNull(boundDomain(connection)) { "Identity domain binding was not persisted" }
        val separator = domain.lastIndexOf(':')
        check(separator > 0) { "Invalid stored identity domain" }
        val mode = domain.substring(separator + 1)
        check(mode == if (requested.onlineDomain) "online" else "offline") {
            "Identity domain mismatch: configured authority does not match the database online/offline namespace"
        }
        val resolved = IdentitySettings.create(domain.substring(0, separator), authority, onlineMode)
        bind(connection, resolved)
        return resolved
    }

    private fun boundDomain(connection: Connection): String? =
        connection.createStatement().use { statement ->
            statement.executeQuery("SELECT domain FROM player_identity_domain WHERE id = 1").use { if (it.next()) it.getString(1) else null }
        }

    /** Normalize only active IP targets. Account UUIDs and immutable punishment history remain untouched. */
    fun normalizeActiveAddresses(connection: Connection) {
        val previous = connection.autoCommit
        connection.autoCommit = false
        try {
            val rows = connection.createStatement().use { statement ->
                statement.executeQuery("SELECT id, uuid FROM punishments WHERE punishmentType = 'BANIP'").use { rows ->
                    buildList { while (rows.next()) add(rows.getLong(1) to rows.getString(2)) }
                }
            }
            for ((id, raw) in rows) {
                val canonical = raw?.let(::canonicalIp) ?: continue
                if (canonical != raw) connection.prepareStatement("UPDATE punishments SET uuid = ? WHERE id = ? AND uuid = ? AND punishmentType = 'BANIP'").use {
                    it.setString(1, canonical); it.setLong(2, id); it.setString(3, raw); it.executeUpdate()
                }
            }
            val pending = connection.createStatement().use { statement ->
                statement.executeQuery("SELECT id, target FROM bridge_events WHERE action = 'BANIP' AND processed = 0").use { rows ->
                    buildList { while (rows.next()) add(rows.getLong(1) to rows.getString(2)) }
                }
            }
            for ((id, raw) in pending) {
                val canonical = raw?.let(::canonicalIp) ?: continue
                if (canonical != raw) connection.prepareStatement("UPDATE bridge_events SET target = ? WHERE id = ? AND target = ? AND action = 'BANIP' AND processed = 0").use {
                    it.setString(1, canonical); it.setLong(2, id); it.setString(3, raw); it.executeUpdate()
                }
            }
            connection.commit()
        } catch (error: Exception) { connection.rollback(); throw error }
        finally { connection.autoCommit = previous }
    }

    fun findName(connection: Connection, realm: String, uuid: UUID): String? =
        connection.prepareStatement(
            """
            SELECT p.canonical_name FROM player_identities p
            WHERE p.realm_id = ? AND p.player_uuid = ? AND NOT EXISTS (
                SELECT 1 FROM punisherx_identity_migrations m WHERE m.source_uuid = p.player_uuid AND m.state = 'COMPLETED'
            )
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, realm)
            statement.setString(2, uuid.toString())
            statement.executeQuery().use { rows -> if (rows.next()) rows.getString(1) else null }
        }

    fun findByName(connection: Connection, realm: String, normalizedName: String): List<PlayerIdentity> =
        connection.prepareStatement(
            """
            SELECT p.player_uuid, p.canonical_name, p.authority FROM player_identities p
            WHERE p.realm_id = ? AND p.normalized_name = ? AND NOT EXISTS (
                SELECT 1 FROM punisherx_identity_migrations m WHERE m.source_uuid = p.player_uuid AND m.state = 'COMPLETED'
            )
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, realm)
            statement.setString(2, normalizedName)
            statement.executeQuery().use { rows ->
                buildList {
                    while (rows.next()) {
                        add(PlayerIdentity(realm, UUID.fromString(rows.getString(1)), rows.getString(2), rows.getString(3)))
                    }
                }
            }
        }

    fun supersedesLegacyProfile(connection: Connection, realm: String, uuid: UUID): Boolean =
        connection.prepareStatement(
            """
            SELECT player_uuid FROM player_identities WHERE realm_id = ? AND player_uuid = ?
            UNION ALL
            SELECT source_uuid FROM punisherx_identity_migrations WHERE source_uuid = ? AND state = 'COMPLETED'
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, realm)
            statement.setString(2, uuid.toString())
            statement.setString(3, uuid.toString())
            statement.executeQuery().use { it.next() }
        }

    fun record(connection: Connection, identity: PlayerIdentity, observedAt: Long) {
        require(observedAt >= 0)
        val name = requireNotNull(identity.canonicalName)
        require(isPlayerName(name)) { "Unsupported player name format or length" }
        repeat(5) {
            val previous = connection.prepareStatement("SELECT last_confirmed_at, version FROM player_identities WHERE realm_id = ? AND player_uuid = ?").use {
                it.setString(1, identity.realm); it.setString(2, identity.uuid.toString())
                it.executeQuery().use { rows -> if (rows.next()) rows.getLong(1) to rows.getLong(2) else null }
            }
            if (previous != null && previous.first >= observedAt) return
            val inserted = previous == null
            try {
                val sql = if (inserted) "INSERT INTO player_identities (canonical_name, normalized_name, authority, last_confirmed_at, version, realm_id, player_uuid) VALUES (?, ?, ?, ?, 1, ?, ?)"
                    else "UPDATE player_identities SET canonical_name = ?, normalized_name = ?, authority = ?, last_confirmed_at = ?, version = version + 1 WHERE realm_id = ? AND player_uuid = ? AND version = ?"
                val changed = connection.prepareStatement(sql).use {
                    it.setString(1, name); it.setString(2, name.lowercase(Locale.ROOT)); it.setString(3, identity.authority)
                    it.setLong(4, observedAt); it.setString(5, identity.realm); it.setString(6, identity.uuid.toString())
                    if (previous != null) it.setLong(7, previous.second)
                    it.executeUpdate()
                }
                if (changed == 1) return
            } catch (error: SQLException) {
                if (!inserted || it == 4) throw error
                // A concurrent insert won. The next CAS attempt reads that row; never overwrite blindly.
            }
        }
        error("Concurrent identity observation updates did not settle")
    }
}
