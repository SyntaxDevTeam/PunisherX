package pl.syntaxdevteam.punisher.players

import pl.syntaxdevteam.punisher.PunisherX
import org.bukkit.event.player.PlayerJoinEvent
import java.io.File
import java.security.Key
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.text.Charsets.UTF_8
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import pl.syntaxdevteam.punisher.identity.canonicalIp

class PlayerIPManager(private val plugin: PunisherX, val geoIPHandler: GeoIPHandler) {

    data class PlayerInfo(
        val playerName: String,
        val playerUUID: String,
        val playerIP: String,
        val geoLocation: String,
        val lastUpdated: String
    )

    private val cacheFile = File(plugin.dataFolder, "cache")
    private val secretKey: Key = generateKey()
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        .withZone(ZoneId.systemDefault())

    private val useDatabase = plugin.config.getString("playerCache.storage")
        ?.equals("database", ignoreCase = true) == true

    private val separator = "|"

    init {
        if (!useDatabase && !cacheFile.exists()) {
            cacheFile.parentFile.mkdirs()
            cacheFile.createNewFile()
        }
    }

    fun handlePlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        val playerName = player.name
        val playerUUID = player.uniqueId.toString()
        val playerIP = player.address?.address?.hostAddress?.let { canonicalIp(it) }

        if (playerIP == null || plugin.proxyAddresses.excluded(playerIP)) return

        plugin.schedulerAdapter.runAsync(Runnable {
            val country = geoIPHandler.getCountry(playerIP)
            val city = geoIPHandler.getCity(playerIP)
            val geoLocation = "$city, $country"
            val lastUpdated = dateFormatter.format(Instant.now())

            savePlayerInfo(playerName, playerUUID, playerIP, geoLocation, lastUpdated)
        })
    }

    private fun getPlayerInfo(playerName: String, playerUUID: String, playerIP: String): PlayerInfo? {
        return searchCache(playerName, playerUUID, playerIP)
    }

    @Synchronized
    private fun savePlayerInfo(playerName: String, playerUUID: String, playerIP: String, geoLocation: String, lastUpdated: String) {
        val dataLine = "$playerName$separator$playerUUID$separator$playerIP$separator$geoLocation$separator$lastUpdated"
        val encryptedData = encrypt(dataLine)
        val lines = readLines()
        val retained = lines.filter { line ->
            val info = parsePlayerInfo(decrypt(line))
            info == null || !info.playerUUID.equals(playerUUID, ignoreCase = true) || info.playerIP != playerIP
        }
        if (retained.size == lines.size) appendLine(encryptedData)
        else overwriteLinesStrict(retained + encryptedData)
    }

    private fun generateKey(): Key {
        val keyString = System.getenv("AES_KEY") ?: "1234567890ABCDEF" // test fallback

        require(keyString.length == 16) { "AES key must be exactly 16 characters long" }
        return SecretKeySpec(keyString.toByteArray(UTF_8), "AES")
    }


    private fun encrypt(data: String): String {
        val cipher = Cipher.getInstance("AES")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return cipher.doFinal(data.toByteArray(UTF_8)).toHexString()
    }

    private fun decrypt(data: String): String {
        if (data.isBlank()) {
            return ""
        }

        if (data.length % 2 != 0) {
            plugin.logger.err("Failed to decrypt data: invalid hex length -> $data")
            plugin.reportError(IllegalArgumentException("Invalid encrypted hex length in player cache line"))
            return ""
        }

        return try {
            val bytes = hexStringToByteArray(data)
            val cipher = Cipher.getInstance("AES")
            cipher.init(Cipher.DECRYPT_MODE, secretKey)
            String(cipher.doFinal(bytes), UTF_8)
        } catch (e: Exception) {
            plugin.logger.err("Failed to decrypt data: $data -> $e")
            plugin.reportError(e)
            ""
        }
    }

    fun getAllDecryptedRecords(): List<PlayerInfo> {
        return readLines().mapNotNull { line ->
            try {
                val decrypted = decrypt(line)
                parsePlayerInfo(decrypted)
            } catch (e: Exception) {
                plugin.logger.err("Error decrypting line: $line -> $e")
                plugin.reportError(e)
                null
            }
        }
    }


    fun getLatestDecryptedRecords(): List<PlayerInfo> {
        val latestByUuid = linkedMapOf<String, PlayerInfo>()

        readLines().asReversed().forEach { line ->
            val info = parsePlayerInfo(decrypt(line)) ?: return@forEach
            latestByUuid.putIfAbsent(info.playerUUID.lowercase(Locale.ROOT), info)
        }

        return latestByUuid.values.toList()
    }

    fun getPlayerIPByName(playerName: String): String? {
        plugin.logger.debug("Fetching IP for player: $playerName")
        val ip = getPlayerInfoByName(playerName)?.playerIP
        plugin.logger.debug("Found IP for player $playerName: $ip")
        return ip
    }

    fun getPlayerInfoByName(playerName: String): PlayerInfo? {
        plugin.logger.debug("Fetching cached info for player: $playerName")
        val info = searchCache(playerName, "", "")
        plugin.logger.debug("Found cached info for $playerName: $info")
        return info
    }

    fun getPlayerIPByUUID(playerUUID: String): String? {
        plugin.logger.debug("Fetching IP for UUID: $playerUUID")
        val info = searchCache("", playerUUID, "")
        val ip = info?.playerIP
        plugin.logger.debug("Found IP for UUID $playerUUID: $ip")
        return ip
    }

    fun getPlayerIPsByName(playerName: String): List<String> {
        plugin.logger.debug("Fetching all IPs for player: $playerName")
        return getAllDecryptedRecords()
            .filter { it.playerName.equals(playerName, ignoreCase = true) }
            .map { it.playerIP }
            .also { plugin.logger.debug("Found IPs for player $playerName: $it") }
    }

    fun getPlayerIPsByUUID(playerUUID: String): List<String> {
        plugin.logger.debug("Fetching all IPs for UUID: $playerUUID")
        return getAllDecryptedRecords()
            .filter { it.playerUUID.equals(playerUUID, ignoreCase = true) && !plugin.proxyAddresses.excluded(it.playerIP) }
            .map { it.playerIP }
            .also { plugin.logger.debug("Found IPs for UUID $playerUUID: $it") }
    }

    fun deletePlayerInfo(playerUUID: UUID) {
        val lines = readLines()
        val filtered = lines.filter { line ->
            val info = parsePlayerInfo(decrypt(line))
            info?.playerUUID != playerUUID.toString()
        }
        cacheFile.writeText("")
        filtered.forEach { cacheFile.appendText("$it\n") }
        plugin.logger.debug("Removed player info for UUID: $playerUUID")
    }

    private fun searchCache(playerName: String, playerUUID: String, playerIP: String): PlayerInfo? {
        plugin.logger.debug("Searching cache")
        val lines = readLines()
        plugin.logger.debug("Number of lines in cache: ${lines.size}")
        for (line in lines.asReversed()) {
            val decryptedLine = decrypt(line)
            plugin.logger.debug("Decrypted line: $decryptedLine")
            val info = parsePlayerInfo(decryptedLine)
            if (info != null &&
                (playerName.isEmpty() || info.playerName.equals(playerName, ignoreCase = true)) &&
                (playerUUID.isEmpty() || info.playerUUID.equals(playerUUID, ignoreCase = true)) &&
                (playerIP.isEmpty() || info.playerIP.equals(playerIP, ignoreCase = true))
            ) {
                plugin.logger.debug("Match found: $decryptedLine")
                return info
            }
        }
        plugin.logger.debug("No match found in cache")
        return null
    }


    fun getPlayersByIP(targetIP: String): List<PlayerInfo> {
        return getAllDecryptedRecords().filter { it.playerIP == (canonicalIp(targetIP) ?: targetIP) }
    }

    private fun parsePlayerInfo(decryptedLine: String): PlayerInfo? {
        val parts = decryptedLine.split(separator).map { it.trim() }
        return if (parts.size >= 5) {
            PlayerInfo(
                playerName = parts[0],
                playerUUID = parts[1],
                playerIP = canonicalIp(parts[2]) ?: parts[2],
                geoLocation = parts[3],
                lastUpdated = parts[4]
            )
        } else {
            plugin.logger.err("Invalid record format: $decryptedLine")
            plugin.reportError(IllegalArgumentException("Invalid player cache record format"))
            null
        }
    }

    private fun readLines(): List<String> =
        if (useDatabase) plugin.databaseHandler.getPlayerCacheLines() else cacheFile.readLines()

    private fun appendLine(encryptedData: String) {
        if (useDatabase) plugin.databaseHandler.savePlayerCacheLine(encryptedData)
        else cacheFile.appendText("$encryptedData\n")
    }

    internal fun identityMigrationEvidence(sourceUuid: UUID): Int =
        readLines().count { line ->
            parsePlayerInfo(decrypt(line))?.playerUUID.equals(sourceUuid.toString(), ignoreCase = true)
        }

    internal fun migrateIdentityCache(migrationId: UUID, sourceUuid: UUID, targetUuid: UUID): Int {
        require(sourceUuid != targetUuid)
        val original = readLines()
        val backup = identityMigrationBackup(migrationId)
        if (!backup.exists()) {
            backup.parentFile.mkdirs()
            backup.writeText(original.joinToString(separator = "\n", postfix = if (original.isEmpty()) "" else "\n"))
        }
        var changed = 0
        val migrated = original.map { encrypted ->
            val info = parsePlayerInfo(decrypt(encrypted))
            if (info == null || !info.playerUUID.equals(sourceUuid.toString(), ignoreCase = true)) {
                encrypted
            } else {
                changed++
                encrypt(
                    listOf(
                        info.playerName,
                        targetUuid.toString(),
                        info.playerIP,
                        info.geoLocation,
                        info.lastUpdated,
                    ).joinToString(separator),
                )
            }
        }
        if (changed > 0) overwriteLinesStrict(migrated)
        return changed
    }

    internal fun rollbackIdentityCache(migrationId: UUID): Boolean {
        val backup = identityMigrationBackup(migrationId)
        if (!backup.exists()) return false
        val lines = backup.readLines()
        overwriteLinesStrict(lines)
        return true
    }

    private fun identityMigrationBackup(migrationId: UUID): File =
        File(plugin.dataFolder, "identity-migration-backups/$migrationId/player-cache.txt")

    private fun overwriteLines(lines: List<String>) {
        runCatching { overwriteLinesStrict(lines) }
            .onFailure { plugin.logger.err("Failed to overwrite player cache: ${it.message}") }
    }

    private fun overwriteLinesStrict(lines: List<String>) {
        if (useDatabase) {
            plugin.databaseHandler.replacePlayerCacheLinesTransactional(lines)
        } else {
            val temp = File(cacheFile.parentFile, ".${cacheFile.name}.identity-migration.tmp")
            temp.writeText(lines.joinToString(separator = "\n", postfix = if (lines.isEmpty()) "" else "\n"))
            try {
                Files.move(
                    temp.toPath(),
                    cacheFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    temp.toPath(),
                    cacheFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                temp.delete()
            }
        }
    }
}
