# PunisherX 1.x — syntetyczne próbki danych

Wejście dla testów migracji 1.x → 2.0 (Skok VII), adaptera zgodności z bridge 1.2.x i testów adaptera
storage. Opis schematu, reguły interpretacji (MR-01…MR-16) i ustalenia: [`docs/2.0/DATA-1X.md`](../../../docs/2.0/DATA-1X.md).

**Wszystkie dane są syntetyczne.** Nie ma tu danych produkcyjnych ani zanonimizowanych — te są zadaniem
P0.3d dla człowieka. Gracze `FixXxx` mają UUID offline v3 (`UUID.nameUUIDFromBytes("OfflinePlayer:<nick>")`),
adresy pochodzą z zakresów dokumentacyjnych (192.0.2.0/24, 198.51.100.0/24, 2001:db8::/32).
Czasy: `T0 = 1767225600000` (2026-01-01T00:00:00Z), „bez końca w praktyce” = `4102444800000` (2100-01-01).

Punkt odniesienia: `main` @ `ea0d966` (= `v1.9.0-R0.4` dla schematu).

## Pliki

| Plik | Zawartość |
|---|---|
| `schema/sqlite.sql` | DDL SQLite odczytany z bazy utworzonej przez 1.x. Pilnowany testem. |
| `schema/mysql.sql` | `SHOW CREATE TABLE` z MariaDB 11.8.9. |
| `schema/postgresql.sql`, `schema/sqlserver.sql` | DDL skompilowany dialektami SyntaxDB z bloków `PunisherDatabaseSchema` (nie wykonany na serwerze). |
| `schema/legacy.sql` | Układy ≤ 1.4 (SQLite `TEXT`, `endTime VARCHAR(32)`) i 1.5–1.6 (bez `server`). |
| `dataset/backup.sql` | Zestaw w formacie `/prx export` (`dump/backup.sql`), 15 tabel, 69 wierszy, komentarze przy scenariuszach. |
| `files/cache` | Pamięć IP w pliku: 4 linie AES/ECB (domyślny klucz 1.x `1234567890ABCDEF`), te same co `playercache` w zestawie. |
| `files/jail_cache.json` | Stan Jail zapisany przez Paper (`world` + `worldKey`). |
| `files/jail_cache.spigot.json` | Ten sam stan zapisany przez Spigot (tylko `world`, jedna kara bez miejsca powrotu). |
| `files/jail_cache.legacy.json` | Format historyczny `{"<uuid>": <endTime>}`. |
| `files/ip-privacy.yml` | Preferencje ukrywania IP (`UUID: true/false`). |
| `files/config.paper.yml`, `files/config.spigot.yml` | Klucze `config.yml` z danymi: lokalizacje Jail/zwolnienia/spawnu, `server`, `identity`, `playerCache`. |

Jawna treść linii `files/cache` (format `nick|uuid|ip|miasto, kraj|czas`):

```text
FixAlpha|2bc1dba9-8ad2-3093-b99f-289b5c380183|192.0.2.1|Testville, Testland|2026-01-01 12:00:00
FixDelta|ebbcf053-124a-3bf6-a732-8217a2932873|192.0.2.10|Testville, Testland|2026-01-03 09:15:00
FixDelta|ebbcf053-124a-3bf6-a732-8217a2932873|2001:db8::10|Unknown, Unknown|2026-01-04 18:30:00
FixEcho|812bea49-047b-35d0-91e4-eafabb109a55|192.0.2.10|Testville, Testland|2026-01-05 07:00:00
```

## Gracze

| Nick | UUID | Scenariusze |
|---|---|---|
| FixAlpha | `2bc1dba9-8ad2-3093-b99f-289b5c380183` | S01, S14, S15, S16, S17 |
| FixBravo | `19f9004a-df99-3677-8b92-3a181c155133` | S02, S03, S15 |
| FixCharlie | `ad79e19c-ee97-34a4-bd2a-49af6bd2542f` | S04 |
| FixDelta | `ebbcf053-124a-3bf6-a732-8217a2932873` | S05, S14 |
| FixEcho | `812bea49-047b-35d0-91e4-eafabb109a55` | S06, S14 |
| FixFoxtrot | `73d0c26e-4e92-3a97-b6f2-4f820b9ef3a5` | S07 |
| FixGolf | `69392183-46ef-3e03-8187-c530385de8e6` | S08, S15 |
| FixHotel | `813549fc-85eb-3bef-bf27-be00c6277182` | S18 |
| FixIndia | `c4555f83-b18c-3f30-ba87-25d4d8b858c3` | S10 |
| FixOldNick (stary) | `3c6eef24-ce49-3dcf-be3f-392ab292654d` | S13 |
| FixOldNick (nowy) | `5d9a3f1e-2b4c-4d6e-8f10-123456789abc` (nie v3 — cel migracji) | S13 |
| FixReporter | `82a13f82-89bf-350e-8d71-c973ed0171bf` | S15 |

Operatorzy: `FixAdmin`, `FixMod`, `CONSOLE`. Zakresy: `network`, `survival`. Domena tożsamości: `fixture:offline`.

## Scenariusze

ID wierszy: `p` = `punishments.id`, `h` = `punishmenthistory.id`. ID w obu tabelach są celowo różne (U-12).

| ID | Scenariusz | Wiersze | Oczekiwanie (1.x / reguła migracji) |
|---|---|---|---|
| S01 | KICK, potem stały BAN sieciowy | h2 (KICK, `endTime = start`), p1/h3 (BAN, `-1`) | BAN aktywny na każdym zakresie. |
| S02 | Czasowy MUTE na `survival` | p2/h5 | Aktywny do 2100 tylko na `survival` i `network`. |
| S03 | Wygasły MUTE nadal w `punishments` | p3/h4 (koniec T0+1 d) | 1.x usuwa go przy odczycie; migracja: tylko historia (MR-03). |
| S04 | Drabina `spam`: 3 × WARN | h6, h7, h8 + `punishment_templates`; h7 w `punishment_undos`; p4 (z h6), p5 (z h8) | Eskalacja = 2; aktywne ostrzeżenia = 2; h7 cofnięty przez FixAdmin (MR-05, MR-06). |
| S05 | `/punish` BANIP `cheating` na dwa adresy | p6/h9 `192.0.2.10`, p7/h10 `2001:db8::10`, ten sam `start` | Jedno zdarzenie, dwa cele adresowe (MR-04). |
| S06 | Wstrzymany Jail | p8 `endTime = -3600002`, h11 (pierwotny koniec T0+6 d+2 h), `jail_cache.json` | Pozostała 1 h, zegar wstrzymany (MR-02). |
| S07 | Stały Jail | p9/h12 (`-1`), `jail_cache.json` (Nether), wariant Spigot bez miejsca | Miejsce powrotu tylko z pliku (MR-14). |
| S08 | Znacznik `xray-wave-1` | p10/h13 (BAN, `activeId = 10`), h14 (KICK, `activeId = NULL`) | MR-12. |
| S09 | Wstrzymany znacznik | `punishment_mark_pauses` (`xray-wave-2`, `survival`) | Wstrzymany na `survival`. |
| S10 | Wpisy bez pary | h1 (wygasły BAN, bez kary aktywnej), p12 (WARN bez historii) | MR-01: p12 importowany z oznaczeniem braku historii. |
| S11 | Niekanoniczny IPv6 | p13/h16 `2001:DB8:0:0:0:0:0:20` | Po imporcie/starcie p13 = `2001:db8::20`, h16 bez zmian (MR-04). |
| S12 | Tożsamość | `player_identity_domain` = `fixture:offline`, 12 × `player_identities` | Realm `fixture`, namespace offline (MR-10). |
| S13 | Migracja konta | `punisherx_identity_migrations` `COMPLETED` (stary → nowy UUID), dziennik: HISTORY 17, PUNISHMENT 14; p14/h17 już na nowym UUID | Nick `FixOldNick` przy dwóch UUID — nie rozpoznawać nicka z rejestru (MR-11). |
| S14 | Pamięć IP | `playercache` 1–4 i `files/cache` | Odszyfrowanie domyślnym kluczem (MR-13). |
| S15 | Zgłoszenia | `reports` 1 (otwarte), 2 (`RESOLVED`), 3 (`REJECTED`) | `filedAt` bez strefy (MR-08). |
| S16 | Notatki | `staff_notes` 1 (`network`), 2 (wieloliniowa, `survival`) | — |
| S17 | Kolejka mostu | `bridge_events` 1 (zaległe), 2 (przetworzone) | Nie importować, zgłosić 1 zaległe (MR-15). |
| S18 | Cel jako UUID, Unicode | p11/h15: `name` = UUID (36 znaków), powód z polskimi znakami, emoji i apostrofem | Wymaga `name VARCHAR(64)` i utf8mb4. |

## Weryfikacja

`Legacy1xFixtureTest` w `punisherx-paper` i `punisherx-spigot` (uruchamiany przez `./gradlew buildAll`)
sprawdza próbki prawdziwym kodem 1.x: zgodność `schema/sqlite.sql` z DDL tworzonym przez 1.x, pokrycie
wszystkich tabel, UUID offline, import przez `/prx import` i odczyty 1.x, odszyfrowanie `files/cache`
oraz wczytanie wszystkich wariantów `jail_cache.json`.

Zmiana schematu 1.x albo formatu plików bez aktualizacji próbek kończy się błędem buildu.
Zmiany próbek opisuj w `docs/2.0/DATA-1X.md` i w tym pliku.
