-- PunisherX 1.x synthetic fixture – DatabaseBackup format (/prx export, dump/backup.sql).
-- Source of truth for the layout: punisherx-*/src/main/kotlin/.../databases/DatabaseBackup.kt @ ea0d966.
-- All data is synthetic: offline UUIDs v3 of FixXxx names, IPs from RFC 5737 / RFC 3849 documentation ranges.
-- Timestamps: T0 = 1767225600000 (2026-01-01T00:00:00Z); "far future" = 4102444800000 (2100-01-01T00:00:00Z).
-- Scenario ids (S01...) are described in tests/fixtures/1x/README.md.

-- identity domain binding: realm "fixture", offline namespace (S12)
INSERT INTO player_identity_domain (id, domain) VALUES (1, 'fixture:offline');
-- identity observations; FixOldNick is observed under the old and the migrated UUID (S12, S13)
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'FixAlpha', 'fixalpha', 'offline', 1767657600000, 3);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '19f9004a-df99-3677-8b92-3a181c155133', 'FixBravo', 'fixbravo', 'offline', 1767312000000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f', 'FixCharlie', 'fixcharlie', 'offline', 1767571200000, 2);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', 'ebbcf053-124a-3bf6-a732-8217a2932873', 'FixDelta', 'fixdelta', 'offline', 1767636000000, 2);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '812bea49-047b-35d0-91e4-eafabb109a55', 'FixEcho', 'fixecho', 'offline', 1767744000000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '73d0c26e-4e92-3a97-b6f2-4f820b9ef3a5', 'FixFoxtrot', 'fixfoxtrot', 'offline', 1767744000000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '69392183-46ef-3e03-8187-c530385de8e6', 'FixGolf', 'fixgolf', 'offline', 1767830400000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '813549fc-85eb-3bef-bf27-be00c6277182', 'FixHotel', 'fixhotel', 'offline', 1767916800000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', 'c4555f83-b18c-3f30-ba87-25d4d8b858c3', 'FixIndia', 'fixindia', 'offline', 1764633600000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '3c6eef24-ce49-3dcf-be3f-392ab292654d', 'FixOldNick', 'fixoldnick', 'offline', 1766361600000, 4);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '5d9a3f1e-2b4c-4d6e-8f10-123456789abc', 'FixOldNick', 'fixoldnick', 'offline', 1768089600000, 1);
INSERT INTO player_identities (realm_id, player_uuid, canonical_name, normalized_name, authority, last_confirmed_at, version) VALUES ('fixture', '82a13f82-89bf-350e-8d71-c973ed0171bf', 'FixReporter', 'fixreporter', 'offline', 1767830400000, 5);

-- active punishments; ids are independent of punishmenthistory ids (U-12)
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (1, 'FixAlpha', '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'Cheating (S01)', 'FixAdmin', 'BAN', 1767225600000, -1, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (2, 'FixBravo', '19f9004a-df99-3677-8b92-3a181c155133', 'Spam (S02)', 'FixAdmin', 'MUTE', 1767229200000, 4102444800000, 'survival');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (3, 'FixBravo', '19f9004a-df99-3677-8b92-3a181c155133', 'Spam, expired but not yet cleaned (S03)', 'FixAdmin', 'MUTE', 1767225600000, 1767312000000, 'survival');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (4, 'FixCharlie', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f', 'Spam', 'FixAdmin', 'WARN', 1767398400000, 4102444800000, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (5, 'FixCharlie', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f', 'Spam', 'FixAdmin', 'WARN', 1767571200000, -1, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (6, 'FixDelta', '192.0.2.10', 'Ban evasion (S05)', 'CONSOLE', 'BANIP', 1767657600000, -1, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (7, 'FixDelta', '2001:db8::10', 'Ban evasion (S05)', 'CONSOLE', 'BANIP', 1767657600000, -1, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (8, 'FixEcho', '812bea49-047b-35d0-91e4-eafabb109a55', 'Griefing (S06 paused jail)', 'FixAdmin', 'JAIL', 1767744000000, -3600002, 'survival');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (9, 'FixFoxtrot', '73d0c26e-4e92-3a97-b6f2-4f820b9ef3a5', 'Griefing (S07)', 'FixAdmin', 'JAIL', 1767747600000, -1, 'survival');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (10, 'FixGolf', '69392183-46ef-3e03-8187-c530385de8e6', 'X-ray (S08)', 'FixAdmin', 'BAN', 1767830400000, 4102444800000, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (11, '813549fc-85eb-3bef-bf27-be00c6277182', '813549fc-85eb-3bef-bf27-be00c6277182', 'Spam 🐉 «Zażółć gęślą jaźń» O''Brien', 'FixAdmin', 'MUTE', 1767916800000, 4102444800000, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (12, 'FixIndia', 'c4555f83-b18c-3f30-ba87-25d4d8b858c3', 'Legacy active-only warning (S10)', 'FixAdmin', 'WARN', 1764633600000, -1, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (13, '2001:DB8:0:0:0:0:0:20', '2001:DB8:0:0:0:0:0:20', 'Proxy abuse (S11)', 'CONSOLE', 'BANIP', 1768003200000, -1, 'network');
INSERT INTO punishments (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (14, 'FixOldNick', '5d9a3f1e-2b4c-4d6e-8f10-123456789abc', 'Toxicity (S13)', 'FixAdmin', 'WARN', 1768089600000, 4102444800000, 'network');

-- immutable history; one /punish BANIP writes one row per known IP with the same start (S05)
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (1, 'FixIndia', 'c4555f83-b18c-3f30-ba87-25d4d8b858c3', 'Old ban, expired and removed (S10)', 'FixAdmin', 'BAN', 1762041600000, 1762128000000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (2, 'FixAlpha', '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'Kick before ban (S01)', 'FixAdmin', 'KICK', 1767222000000, 1767222000000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (3, 'FixAlpha', '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'Cheating (S01)', 'FixAdmin', 'BAN', 1767225600000, -1, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (4, 'FixBravo', '19f9004a-df99-3677-8b92-3a181c155133', 'Spam, expired but not yet cleaned (S03)', 'FixAdmin', 'MUTE', 1767225600000, 1767312000000, 'survival');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (5, 'FixBravo', '19f9004a-df99-3677-8b92-3a181c155133', 'Spam (S02)', 'FixAdmin', 'MUTE', 1767229200000, 4102444800000, 'survival');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (6, 'FixCharlie', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f', 'Spam', 'FixAdmin', 'WARN', 1767398400000, 4102444800000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (7, 'FixCharlie', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f', 'Spam', 'FixAdmin', 'WARN', 1767484800000, 4102444800000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (8, 'FixCharlie', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f', 'Spam', 'FixAdmin', 'WARN', 1767571200000, -1, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (9, 'FixDelta', '192.0.2.10', 'Ban evasion (S05)', 'CONSOLE', 'BANIP', 1767657600000, -1, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (10, 'FixDelta', '2001:db8::10', 'Ban evasion (S05)', 'CONSOLE', 'BANIP', 1767657600000, -1, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (11, 'FixEcho', '812bea49-047b-35d0-91e4-eafabb109a55', 'Griefing (S06 paused jail)', 'FixAdmin', 'JAIL', 1767744000000, 1767751200000, 'survival');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (12, 'FixFoxtrot', '73d0c26e-4e92-3a97-b6f2-4f820b9ef3a5', 'Griefing (S07)', 'FixAdmin', 'JAIL', 1767747600000, -1, 'survival');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (13, 'FixGolf', '69392183-46ef-3e03-8187-c530385de8e6', 'X-ray (S08)', 'FixAdmin', 'BAN', 1767830400000, 4102444800000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (14, 'FixGolf', '69392183-46ef-3e03-8187-c530385de8e6', 'X-ray (S08)', 'FixAdmin', 'KICK', 1767830400000, 1767830400000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (15, '813549fc-85eb-3bef-bf27-be00c6277182', '813549fc-85eb-3bef-bf27-be00c6277182', 'Spam 🐉 «Zażółć gęślą jaźń» O''Brien', 'FixAdmin', 'MUTE', 1767916800000, 4102444800000, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (16, '2001:DB8:0:0:0:0:0:20', '2001:DB8:0:0:0:0:0:20', 'Proxy abuse (S11)', 'CONSOLE', 'BANIP', 1768003200000, -1, 'network');
INSERT INTO punishmenthistory (id, name, uuid, reason, operator, punishmentType, start, endTime, server) VALUES (17, 'FixOldNick', '5d9a3f1e-2b4c-4d6e-8f10-123456789abc', 'Toxicity (S13)', 'FixAdmin', 'WARN', 1768089600000, 4102444800000, 'network');

-- template identity of history rows (S04 ladder "spam", S05 "cheating")
INSERT INTO punishment_templates (historyId, templateName, playerUuid) VALUES (6, 'spam', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f');
INSERT INTO punishment_templates (historyId, templateName, playerUuid) VALUES (7, 'spam', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f');
INSERT INTO punishment_templates (historyId, templateName, playerUuid) VALUES (8, 'spam', 'ad79e19c-ee97-34a4-bd2a-49af6bd2542f');
INSERT INTO punishment_templates (historyId, templateName, playerUuid) VALUES (9, 'cheating', 'ebbcf053-124a-3bf6-a732-8217a2932873');
INSERT INTO punishment_templates (historyId, templateName, playerUuid) VALUES (10, 'cheating', 'ebbcf053-124a-3bf6-a732-8217a2932873');
-- history 7 (spam level 2) was undone; its active row was deleted (S04)
INSERT INTO punishment_undos (historyId, undoneBy, undoneAt) VALUES (7, 'FixAdmin', 1767488400000);
-- anti-cheat marks: BAN keeps its active id, KICK has none (S08); a paused mark on one server (S09)
INSERT INTO punishment_marks (historyId, activeId, mark, playerUuid) VALUES (13, 10, 'xray-wave-1', '69392183-46ef-3e03-8187-c530385de8e6');
INSERT INTO punishment_marks (historyId, activeId, mark, playerUuid) VALUES (14, NULL, 'xray-wave-1', '69392183-46ef-3e03-8187-c530385de8e6');
INSERT INTO punishment_mark_pauses (mark, server, pausedBy, pausedAt) VALUES ('xray-wave-2', 'survival', 'FixAdmin', 1767834000000);

-- playerCache.storage=database: AES/ECB hex lines "name|uuid|ip|geo|lastUpdated", default key (S14, U-41)
INSERT INTO playercache (id, data) VALUES (1, 'f82ec517f9d50df5ba9564fb1a5803fc8eb98202465998a6a126eae403fc89c2e4247f9d765ccb9f981eb461b61a4257edd2c2af1b956d050f1a01e50d5ab9ed5118b5ce0594255a32f03abe51bcc196516f4363616f334702aea0c0ac877e64');
INSERT INTO playercache (id, data) VALUES (2, '9f0e005e68403944112c444da188f115dc6404830b09589802e677e07182c79131edd6f5e5aa7e9f651ab25a0c0a950be5ac026cf24456ee50c7cd7100c1cfc9f812c55091c121a4b10664ab0adb20ec28988377a41c38fe35f7b9c19476dbbc64e51ce411e54d519dd59fe37381d4f5');
INSERT INTO playercache (id, data) VALUES (3, '9f0e005e68403944112c444da188f115dc6404830b09589802e677e07182c79111212610b569a71f74ab9983b2f346880647b8ce26839a94ecd4b69de9b69534d7ab261854044b0f3f9ba1a46fdde2414093073c4146d2582a2f2d7b73226aa1');
INSERT INTO playercache (id, data) VALUES (4, '633640d34c2095c2172113a6aacfe5fe7d1ced71d6bdf7139e98107ba0e05c058870e5c4882b21058313f99d912b3ed5edf14890f792044d63c5caf1142fc4e65118b5ce0594255a32f03abe51bcc1965dedd8d833852dc840d9e12c9704621c');

-- reports: open, resolved, rejected (S15); filedAt is a zone-less timestamp text
INSERT INTO reports (id, player, suspect, reason, filedAt) VALUES (1, '82a13f82-89bf-350e-8d71-c973ed0171bf', '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'Flying near spawn', '2026-01-01 10:00:00');
INSERT INTO reports (id, player, suspect, reason, filedAt) VALUES (2, '82a13f82-89bf-350e-8d71-c973ed0171bf', '19f9004a-df99-3677-8b92-3a181c155133', 'Spamming chat', '2026-01-02 11:30:00');
INSERT INTO reports (id, player, suspect, reason, filedAt) VALUES (3, '82a13f82-89bf-350e-8d71-c973ed0171bf', '69392183-46ef-3e03-8187-c530385de8e6', 'Possible x-ray', '2026-01-07 08:00:00');
INSERT INTO report_resolutions (reportId, status, handledBy, note, handledAt) VALUES (2, 'RESOLVED', 'FixAdmin', 'Muted for spam', 1767319200000);
INSERT INTO report_resolutions (reportId, status, handledBy, note, handledAt) VALUES (3, 'REJECTED', 'FixAdmin', 'No evidence found', 1767837600000);

-- staff notes, including a multi-line note on another server scope (S16)
INSERT INTO staff_notes (id, player_uuid, author, content, created_at, server) VALUES (1, '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'FixAdmin', 'Suspected alt of FixBravo', 1767236400000, 'network');
INSERT INTO staff_notes (id, player_uuid, author, content, created_at, server) VALUES (2, '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'FixMod', 'Line one
Line two', 1767240000000, 'survival');

-- legacy bridge queue: one pending, one processed (S17)
INSERT INTO bridge_events (id, action, target, reason, endTime, processed, processedAt) VALUES (1, 'BAN', '2bc1dba9-8ad2-3093-b99f-289b5c380183', 'Cheating (S01)', -1, 0, NULL);
INSERT INTO bridge_events (id, action, target, reason, endTime, processed, processedAt) VALUES (2, 'BANIP', '192.0.2.10', 'Ban evasion (S05)', -1, 1, 1767657601000);

-- Paper identity migration FixOldNick old offline UUID -> new UUID, completed with journal (S13)
INSERT INTO punisherx_identity_migrations (migration_id, source_uuid, target_uuid, state) VALUES ('9b2f6c1e-0000-4000-8000-00000000f001', '3c6eef24-ce49-3dcf-be3f-392ab292654d', '5d9a3f1e-2b4c-4d6e-8f10-123456789abc', 'COMPLETED');
INSERT INTO punisherx_identity_migration_items (migration_id, entity_type, entity_key) VALUES ('9b2f6c1e-0000-4000-8000-00000000f001', 'HISTORY', '17');
INSERT INTO punisherx_identity_migration_items (migration_id, entity_type, entity_key) VALUES ('9b2f6c1e-0000-4000-8000-00000000f001', 'PUNISHMENT', '14');
