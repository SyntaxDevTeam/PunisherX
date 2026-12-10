-- PunisherX 1.x schema on MySQL/MariaDB: SHOW CREATE TABLE after PunisherDatabaseSchema.create (ea0d966) on MariaDB 11.8.9.
-- The collation shown is the server default (utf8mb4_uca1400_ai_ci on MariaDB 11.8); MySQL 8 reports utf8mb4_0900_ai_ci.
-- punishments, punishmenthistory and bridge_events come from raw SQL (INT ids); other tables from the SyntaxDB builder (BIGINT ids).
-- Startup also runs: INSERT INTO punishment_mark_lock (id) SELECT 1 WHERE NOT EXISTS (...).
CREATE TABLE `bridge_events` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `action` varchar(16) NOT NULL,
  `target` varchar(64) NOT NULL,
  `reason` text DEFAULT NULL,
  `endTime` bigint(20) NOT NULL,
  `processed` tinyint(4) DEFAULT 0,
  `processedAt` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `player_identities` (
  `realm_id` varchar(64) NOT NULL,
  `player_uuid` varchar(36) NOT NULL,
  `canonical_name` varchar(16) NOT NULL,
  `normalized_name` varchar(16) NOT NULL,
  `authority` varchar(24) NOT NULL,
  `last_confirmed_at` bigint(20) NOT NULL,
  `version` bigint(20) NOT NULL,
  PRIMARY KEY (`realm_id`,`player_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `player_identity_domain` (
  `id` int(11) NOT NULL,
  `domain` varchar(80) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `playercache` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `data` text DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punisherx_identity_migration_items` (
  `migration_id` varchar(36) NOT NULL,
  `entity_type` varchar(32) NOT NULL,
  `entity_key` varchar(64) NOT NULL,
  PRIMARY KEY (`migration_id`,`entity_type`,`entity_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punisherx_identity_migrations` (
  `migration_id` varchar(36) NOT NULL,
  `source_uuid` varchar(36) NOT NULL,
  `target_uuid` varchar(36) NOT NULL,
  `state` varchar(24) NOT NULL,
  PRIMARY KEY (`migration_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishment_mark_lock` (
  `id` int(11) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishment_mark_pauses` (
  `mark` varchar(64) NOT NULL,
  `server` varchar(64) NOT NULL,
  `pausedBy` varchar(64) NOT NULL,
  `pausedAt` bigint(20) NOT NULL,
  PRIMARY KEY (`mark`,`server`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishment_marks` (
  `historyId` int(11) NOT NULL,
  `activeId` bigint(20) DEFAULT NULL,
  `mark` varchar(64) NOT NULL,
  `playerUuid` varchar(36) NOT NULL,
  PRIMARY KEY (`historyId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishment_templates` (
  `historyId` int(11) NOT NULL,
  `templateName` varchar(255) NOT NULL,
  `playerUuid` varchar(36) NOT NULL,
  PRIMARY KEY (`historyId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishment_undos` (
  `historyId` int(11) NOT NULL,
  `undoneBy` varchar(64) NOT NULL,
  `undoneAt` bigint(20) NOT NULL,
  PRIMARY KEY (`historyId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishmenthistory` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `name` varchar(64) DEFAULT NULL,
  `uuid` varchar(36) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `operator` varchar(16) DEFAULT NULL,
  `punishmentType` varchar(16) DEFAULT NULL,
  `start` bigint(20) DEFAULT NULL,
  `endTime` bigint(20) DEFAULT NULL,
  `server` varchar(64) DEFAULT 'network',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `punishments` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `name` varchar(64) DEFAULT NULL,
  `uuid` varchar(36) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `operator` varchar(16) DEFAULT NULL,
  `punishmentType` varchar(16) DEFAULT NULL,
  `start` bigint(20) DEFAULT NULL,
  `endTime` bigint(20) DEFAULT NULL,
  `server` varchar(64) DEFAULT 'network',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `report_resolutions` (
  `reportId` int(11) NOT NULL,
  `status` varchar(16) NOT NULL,
  `handledBy` varchar(64) NOT NULL,
  `note` varchar(255) NOT NULL,
  `handledAt` bigint(20) NOT NULL,
  PRIMARY KEY (`reportId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `reports` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `player` varchar(36) DEFAULT NULL,
  `suspect` varchar(36) DEFAULT NULL,
  `reason` text DEFAULT NULL,
  `filedAt` datetime(6) DEFAULT current_timestamp(6),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
CREATE TABLE `staff_notes` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `player_uuid` varchar(36) NOT NULL,
  `author` varchar(64) NOT NULL,
  `content` text DEFAULT NULL,
  `created_at` bigint(20) NOT NULL,
  `server` varchar(64) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;
