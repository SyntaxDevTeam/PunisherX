-- PunisherX 1.x schema on SQLite, read back from sqlite_master after PunisherDatabaseSchema.create (ea0d966).
-- Identical in punisherx-paper and punisherx-spigot. Checked by Legacy1xFixtureTest. Only primary keys, no secondary indexes.
CREATE TABLE "bridge_events" ("id" INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "action" VARCHAR(16) NOT NULL, "target" VARCHAR(64) NOT NULL, "reason" TEXT NULL, "endTime" BIGINT NOT NULL, "processed" INTEGER NULL DEFAULT 0, "processedAt" BIGINT NULL);
CREATE TABLE "playercache" ("id" INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "data" TEXT NULL);
CREATE TABLE "player_identities" ("realm_id" VARCHAR(64) NOT NULL, "player_uuid" VARCHAR(36) NOT NULL, "canonical_name" VARCHAR(16) NOT NULL, "normalized_name" VARCHAR(16) NOT NULL, "authority" VARCHAR(24) NOT NULL, "last_confirmed_at" BIGINT NOT NULL, "version" BIGINT NOT NULL, PRIMARY KEY ("realm_id", "player_uuid"));
CREATE TABLE "player_identity_domain" ("id" INTEGER NOT NULL PRIMARY KEY, "domain" VARCHAR(80) NOT NULL);
CREATE TABLE "punisherx_identity_migration_items" ("migration_id" VARCHAR(36) NOT NULL, "entity_type" VARCHAR(32) NOT NULL, "entity_key" VARCHAR(64) NOT NULL, PRIMARY KEY ("migration_id", "entity_type", "entity_key"));
CREATE TABLE "punisherx_identity_migrations" ("migration_id" VARCHAR(36) NOT NULL PRIMARY KEY, "source_uuid" VARCHAR(36) NOT NULL, "target_uuid" VARCHAR(36) NOT NULL, "state" VARCHAR(24) NOT NULL);
CREATE TABLE "punishmenthistory" ("id" INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "name" VARCHAR(64) NULL, "uuid" VARCHAR(36) NULL, "reason" VARCHAR(255) NULL, "operator" VARCHAR(16) NULL, "punishmentType" VARCHAR(16) NULL, "start" BIGINT NULL, "endTime" BIGINT NULL, "server" VARCHAR(64) NULL DEFAULT 'network');
CREATE TABLE "punishment_mark_lock" ("id" INTEGER NOT NULL PRIMARY KEY);
CREATE TABLE "punishment_mark_pauses" ("mark" VARCHAR(64) NOT NULL, "server" VARCHAR(64) NOT NULL, "pausedBy" VARCHAR(64) NOT NULL, "pausedAt" BIGINT NOT NULL, PRIMARY KEY ("mark", "server"));
CREATE TABLE "punishment_marks" ("historyId" INTEGER NOT NULL PRIMARY KEY, "activeId" BIGINT NULL, "mark" VARCHAR(64) NOT NULL, "playerUuid" VARCHAR(36) NOT NULL);
CREATE TABLE "punishments" ("id" INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "name" VARCHAR(64) NULL, "uuid" VARCHAR(36) NULL, "reason" VARCHAR(255) NULL, "operator" VARCHAR(16) NULL, "punishmentType" VARCHAR(16) NULL, "start" BIGINT NULL, "endTime" BIGINT NULL, "server" VARCHAR(64) NULL DEFAULT 'network');
CREATE TABLE "punishment_templates" ("historyId" INTEGER NOT NULL PRIMARY KEY, "templateName" VARCHAR(255) NOT NULL, "playerUuid" VARCHAR(36) NOT NULL);
CREATE TABLE "punishment_undos" ("historyId" INTEGER NOT NULL PRIMARY KEY, "undoneBy" VARCHAR(64) NOT NULL, "undoneAt" BIGINT NOT NULL);
CREATE TABLE "report_resolutions" ("reportId" INTEGER NOT NULL PRIMARY KEY, "status" VARCHAR(16) NOT NULL, "handledBy" VARCHAR(64) NOT NULL, "note" VARCHAR(255) NOT NULL, "handledAt" BIGINT NOT NULL);
CREATE TABLE "reports" ("id" INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "player" VARCHAR(36) NULL, "suspect" VARCHAR(36) NULL, "reason" TEXT NULL, "filedAt" TEXT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE "staff_notes" ("id" INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "player_uuid" VARCHAR(36) NOT NULL, "author" VARCHAR(64) NOT NULL, "content" TEXT NULL, "created_at" BIGINT NOT NULL, "server" VARCHAR(64) NOT NULL);
