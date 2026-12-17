package pl.syntaxdevteam.punisher.api
import pl.syntaxdevteam.punisher.compatibility.*

import pl.syntaxdevteam.punisher.databases.DatabaseHandler
import pl.syntaxdevteam.punisher.databases.PunishmentData
import pl.syntaxdevteam.punisher.databases.StaffNoteData
import java.util.UUID
import java.util.concurrent.CompletableFuture

class PunisherXApiImpl(private val databaseProvider: () -> DatabaseHandler) : PunisherXApi {

    constructor(databaseHandler: DatabaseHandler) : this({ databaseHandler })

    private val databaseHandler: DatabaseHandler
        get() = databaseProvider().also {
            check(it.isReady()) { "PunisherX database is not ready" }
        }

    override fun getLastTenPunishmentHistory(uuid: String): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            databaseHandler.getPunishmentHistory(uuid, limit = 10)
        }
    }

    override fun getLastTenActivePunishments(uuid: String): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            databaseHandler.getPunishments(uuid, limit = 10)
        }
    }

    override fun getActivePunishments(uuid: String, type: String?): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            val allPunishments = databaseHandler.getPunishments(uuid)
            if (type == null || type.equals("ALL", ignoreCase = true)) {
                allPunishments
            } else {
                allPunishments.filter { it.type.equals(type, ignoreCase = true) }
            }
        }
    }

    override fun getPunishmentHistory(uuid: String, type: String?): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            val allPunishmentHistory = databaseHandler.getPunishmentHistory(uuid)
            if (type == null || type.equals("ALL", ignoreCase = true)) {
                allPunishmentHistory
            } else {
                allPunishmentHistory.filter { it.type.equals(type, ignoreCase = true) }
            }

        }
    }

    override fun getBannedPlayers(limit: Int, offset: Int): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            databaseHandler.getBannedPlayers(limit, offset)
        }
    }

    override fun getHistoryBannedPlayers(limit: Int, offset: Int): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            databaseHandler.getHistoryBannedPlayers(limit, offset)
        }
    }

    override fun getJailedPlayers(limit: Int, offset: Int): CompletableFuture<List<PunishmentData>> {
        return CompletableFuture.supplyAsync {
            databaseHandler.getJailedPlayers(limit, offset)
        }
    }

    override fun isMuted(uuid: String): CompletableFuture<Boolean> {
        return CompletableFuture.supplyAsync {
            val db = databaseHandler
            db.getPunishments(uuid).any { it.type.equals("MUTE", ignoreCase = true) } || db.hasLinkedMute(uuid)
        }
    }

    override fun getStaffNotes(uuid: String, limit: Int, offset: Int): CompletableFuture<List<StaffNoteData>> {
        require(limit in 1..50 && offset >= 0)
        val playerId = UUID.fromString(uuid)
        return CompletableFuture.supplyAsync {
            databaseHandler.getStaffNotes(playerId, limit, offset)
        }
    }

    override fun isJailed(uuid: String): CompletableFuture<Boolean> {
        return CompletableFuture.supplyAsync {
            databaseHandler.getPunishments(uuid).any { it.type.equals("JAIL", ignoreCase = true) }
        }
    }
}