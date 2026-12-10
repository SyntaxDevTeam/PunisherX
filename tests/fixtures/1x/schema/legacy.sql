-- Older PunisherX 1.x layouts that still exist on upgraded installations.
-- 1.x only runs CREATE TABLE IF NOT EXISTS plus two in-place changes (server column, name -> VARCHAR(64)),
-- so column types from the version that first created a table are kept. Copied from the tagged sources;
-- see docs/2.0/DATA-1X.md §4. Statements are grouped by version and engine; run only one group.

-- ===== ≤ 1.4.x (v1.4.3, DatabaseHandler.createTables) – SQLite =====
-- start/endTime are TEXT; values are compared as text (DATA-1X.md U-80).
CREATE TABLE IF NOT EXISTS punishments (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, uuid TEXT, reason TEXT, operator TEXT, punishmentType TEXT, start TEXT, endTime TEXT);
CREATE TABLE IF NOT EXISTS punishmenthistory (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, uuid TEXT, reason TEXT, operator TEXT, punishmentType TEXT, start TEXT, endTime TEXT);

-- ===== ≤ 1.4.x – MySQL/MariaDB =====
-- endTime is VARCHAR(32); name VARCHAR(32) is widened to 64 by 1.9.
CREATE TABLE IF NOT EXISTS punishments (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(32), uuid VARCHAR(36), reason VARCHAR(255), operator VARCHAR(16), punishmentType VARCHAR(16), start BIGINT, endTime VARCHAR(32)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;
CREATE TABLE IF NOT EXISTS punishmenthistory (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(32), uuid VARCHAR(36), reason VARCHAR(255), operator VARCHAR(16), punishmentType VARCHAR(16), start BIGINT, endTime VARCHAR(32)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

-- ===== ≤ 1.4.x – PostgreSQL =====
CREATE TABLE IF NOT EXISTS punishments (id SERIAL PRIMARY KEY, name VARCHAR(32), uuid VARCHAR(36), reason VARCHAR(255), operator VARCHAR(16), punishmentType VARCHAR(16), start BIGINT, endTime VARCHAR(32));
CREATE TABLE IF NOT EXISTS punishmenthistory (id SERIAL PRIMARY KEY, name VARCHAR(32), uuid VARCHAR(36), reason VARCHAR(255), operator VARCHAR(16), punishmentType VARCHAR(16), start BIGINT, endTime VARCHAR(32));

-- ===== 1.5.0 – 1.6.x (SyntaxCore TableSchema) – SQLite; MySQL/PostgreSQL use INT AUTO_INCREMENT / SERIAL ids =====
-- endTime becomes BIGINT for new installs; no server column yet (added by 1.7.0 with ALTER TABLE ... DEFAULT 'network').
CREATE TABLE IF NOT EXISTS punishments (id INTEGER PRIMARY KEY AUTOINCREMENT, name VARCHAR(32), uuid VARCHAR(36), reason VARCHAR(255), operator VARCHAR(16), punishmentType VARCHAR(16), start BIGINT, endTime BIGINT);
CREATE TABLE IF NOT EXISTS punishmenthistory (id INTEGER PRIMARY KEY AUTOINCREMENT, name VARCHAR(32), uuid VARCHAR(36), reason VARCHAR(255), operator VARCHAR(16), punishmentType VARCHAR(16), start BIGINT, endTime BIGINT);
CREATE TABLE IF NOT EXISTS playercache (id INTEGER PRIMARY KEY AUTOINCREMENT, data TEXT);
-- 1.6.0 adds:
CREATE TABLE IF NOT EXISTS reports (id INTEGER PRIMARY KEY AUTOINCREMENT, player VARCHAR(36), suspect VARCHAR(36), reason TEXT, filedAt DATETIME DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS bridge_events (id INTEGER PRIMARY KEY AUTOINCREMENT, action VARCHAR(16) NOT NULL, target VARCHAR(64) NOT NULL, reason TEXT, endTime BIGINT NOT NULL, processed TINYINT DEFAULT 0, processedAt BIGINT);
