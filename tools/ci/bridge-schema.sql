-- Disposable smoke fixture for the SELECT-only proxy bridge startup contract.
-- Production migrations remain owned by the backend plugin.
CREATE TABLE IF NOT EXISTS punishments (
    uuid VARCHAR(255) NOT NULL,
    punishmentType VARCHAR(32) NOT NULL,
    reason TEXT NOT NULL,
    endTime BIGINT NOT NULL,
    server VARCHAR(64) NOT NULL,
    start BIGINT NOT NULL
);
