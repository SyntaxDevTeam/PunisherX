# PunisherX 1.x — dane: schemat SQL, pliki stanu i próbki do testów migracji

Dokument zadania P0.3b (strategia §P0.3, §6 Skok VII). Opisuje, **jakie dane zostawia PunisherX 1.x** na
wszystkich deklarowanych silnikach bazy oraz w plikach, jak schemat zmieniał się między wydaniami i jak
interpretować zapisane wartości. Jest podstawą narzędzia migracji 1.x → 2.0 (Skok VII) i adaptera storage
(Skok I/II). Syntetyczne próbki danych leżą w [`tests/fixtures/1x/`](../../tests/fixtures/1x/README.md).

Dokument opisuje stan faktyczny 1.x, nie docelowy model 2.0. Docelowy model powstaje w Skoku II.
Decyzje z §11 zatwierdzono formalnie w [DECISIONS.md](DECISIONS.md) §6 (P0.4).

## 0. Punkt odniesienia i metoda

| Element | Wartość |
|---|---|
| Kod 1.x | `main` @ `ea0d966`. Schemat, kopia zapasowa i rejestr tożsamości są identyczne z wydaniem `v1.9.0-R0.4` (26.11.2026) — `git diff v1.9.0-R0.4 ea0d966` dla `PunisherDatabaseSchema.kt`, `DatabaseBackup.kt` i pakietu `identity/` jest pusty. |
| Edycje | `PunisherDatabaseSchema.kt`, `DatabaseBackup.kt`, `PunishmentUndoStore.kt`, `MarkedPunishmentStore.kt` i `IdentityRegistryStore.kt` są **identyczne** w Paper i Spigot (`diff` bez różnic). Różnice edycji dotyczą plików poza bazą (§6) oraz migracji kont, która istnieje tylko w Paper (FEATURE-CATALOG TZ-08). |
| Biblioteka bazy | SyntaxDB `0.1.0-R0.1-SNAPSHOT` (od 1.9.0). Wcześniej SyntaxCore (1.5–1.8) i własny JDBC (≤ 1.4). |
| Historia schematu | Odczytana z tagów `v1.4.3`, `v1.5.0`, `v1.6.0`, `v1.7.0`, `v1.8.0`, `v1.9.0`, `v1.9.0-R0.4` (`git show <tag>:…/DatabaseHandler.kt`). |

Jak ustalono DDL dla każdego silnika:

| Silnik | Źródło DDL | Pewność |
|---|---|---|
| SQLite | `PunisherDatabaseSchema.create` na pustej bazie, odczyt `sqlite_master`. Plik [`schema/sqlite.sql`](../../tests/fixtures/1x/schema/sqlite.sql) jest sprawdzany testem `Legacy1xFixtureTest` w obu edycjach. | wykonane, test w buildzie |
| MySQL/MariaDB | `PunisherDatabaseSchema.create` na jednorazowej MariaDB 11.8.9 w `/tmp` (sposób uruchomienia: BASELINE §2), `SHOW CREATE TABLE` i `information_schema.STATISTICS`. | wykonane (sonda) |
| PostgreSQL | Bloki budowniczego z `PunisherDatabaseSchema.create` skompilowane dialektem PostgreSQL SyntaxDB (`SchemaEditor.compileCreateTable`, bez połączenia). Ta sama metoda dla dialektu SQLite daje DDL identyczny z bazą utworzoną przez 1.x. | skompilowane, nie wykonane — brak serwera lokalnie |
| SQL Server | Jak PostgreSQL, dialektem SQL Server. | skompilowane, nie wykonane — brak serwera lokalnie |

Sondy (tymczasowy `TmpProbeP03bTest` w `punisherx-paper`, usunięty przed commitem) sprawdziły dodatkowo:
schematy sprzed 1.5 po uruchomieniu kodu 1.9 (SQLite i MariaDB, U-78), import próbek na MariaDB
(wszystkie 15 tabel, emoji w powodzie, kanonizacja BANIP) oraz strefę czasową `reports.filedAt` (U-79).

## 1. Silniki i połączenie

| `database.type` | Silnik SyntaxDB | Uwagi |
|---|---|---|
| `sqlite` (domyślny) | SQLite | Plik `plugins/PunisherX/<database.sql.dbname>` **bez rozszerzenia** (ta sama ścieżka co w SyntaxCore). Domyślny `config.yml` ma `dbname: "my_database"`; bez klucza — nazwa pluginu. |
| `mysql`, `mariadb` | MySQL | `mariadb` to alias. Połączenie z `characterEncoding=UTF-8`. Nowe tabele `DEFAULT CHARSET=utf8mb4`. |
| `postgresql` (`pgsql`) | PostgreSQL | Nazwy kolumn w zapytaniach 1.x są małymi literami (`PunisherDatabaseSchema.column`). |
| `mssql` | SQL Server | Przy imporcie `SET IDENTITY_INSERT … ON` dla tabel z `id`. |
| `h2` | — | Odrzucany przy starcie (usunięty w 1.9.0); dane H2 trzeba było wcześniej przenieść. |

Pozostałe klucze: `database.sql.host`, `port` (domyślny port silnika), `dbname`, `username` (domyślnie
`ROOT`), `password`, opcjonalny `database.sql.jdbc-url`. Pula HikariCP `PunisherX-<typ>`, limit połączenia 30 s.

## 2. Tabele — przegląd

`PunisherDatabaseSchema.tables` wymienia 15 tabel. Szesnasta, `punishment_mark_lock`, służy tylko do blokady
i nie trafia do kopii zapasowej.

| Tabela | Klucz główny | Rola | Zapis w 1.x | Od wersji |
|---|---|---|---|---|
| `punishments` | `id` | Kary aktywne (także wygasłe, jeszcze nieusunięte). | komendy, GUI, `/punish`, znaczniki; usuwanie: wygaśnięcie przy odczycie, `/un*`, undo, migracja kont | ≤ 1.4 |
| `punishmenthistory` | `id` | Historia — każde nałożenie, także KICK. Niezmienna poza zmianą powodu, migracją kont i usuwaniem danych gracza. | jak wyżej | ≤ 1.4 |
| `punishment_templates` | `historyId` | Tożsamość szablonu `/punish` dla wpisu historii (drabina eskalacji). | `PunishmentUndoStore.record`, `MarkedPunishmentStore.record` | 1.9.0 |
| `punishment_undos` | `historyId` | Audyt cofnięcia wpisu historii (kto, kiedy). | `/unpunish`, GUI, cofanie znaczników | 1.9.0 |
| `punishment_marks` | `historyId` | Znacznik antycheata wpisu historii i ID kary aktywnej (`NULL` dla KICK). | `--mark` | 1.9.0 |
| `punishment_mark_pauses` | (`mark`, `server`) | Wstrzymane znaczniki na danym zakresie serwera. | `/unmark pause`, `/unmark resume` | 1.9.0 |
| `punishment_mark_lock` | `id` | Jeden wiersz `id = 1`; `UPDATE … SET id = id` serializuje znaczniki między serwerami. | start pluginu | 1.9.0 |
| `playercache` | `id` | Pamięć IP, gdy `playerCache.storage: database` (§6.1). | wejście gracza | 1.5.0 |
| `reports` | `id` | Zgłoszenia graczy. | `/report` | 1.6.0 |
| `report_resolutions` | `reportId` | Decyzja w sprawie zgłoszenia (`RESOLVED`/`REJECTED`). | `/reports resolve\|reject`, GUI | 1.8.0 |
| `staff_notes` | `id` | Notatki administracji. | `/note add` (FEATURE-CATALOG C-21) | 1.9.0-R0.4 |
| `bridge_events` | `id` | Kolejka starego mostu proxy. W 1.9 nikt jej nie zapisuje produkcyjnie (U-76); wiersze mogą pochodzić z 1.6–1.8. | — | 1.6.0 |
| `punisherx_identity_migrations` | `migration_id` | Migracje kont (Paper): źródło, cel, stan `PREPARED`/`COMPLETED`/`ROLLED_BACK`. | migracja kont | 1.8.0 |
| `punisherx_identity_migration_items` | (`migration_id`, `entity_type`, `entity_key`) | Dziennik zmienionych wierszy: `PUNISHMENT`, `HISTORY`, `MARK`, `TEMPLATE`, `REPORTER`, `SUSPECT`, `BRIDGE`, `NOTE`. | migracja kont | 1.8.0 |
| `player_identity_domain` | `id` | Jeden wiersz `id = 1`, `domain = "<realm>:online|offline"` — wiązanie bazy z domeną tożsamości. | start pluginu | 1.9.0-R0.4 |
| `player_identities` | (`realm_id`, `player_uuid`) | Rejestr obserwacji: ostatni nick, autorytet, czas, wersja (CAS). Nie służy do rozpoznawania nicków. | wejście gracza | 1.9.0-R0.4 |

Spigot tworzy tabele migracji kont, choć nie ma samej migracji — są puste, chyba że baza była używana przez Paper.

## 3. Kolumny i znaczenie wartości

### 3.1. `punishments` i `punishmenthistory` (ten sam układ)

| Kolumna | Typ (bieżący) | Znaczenie i kodowanie |
|---|---|---|
| `id` | autoinkrement | **Niezależne liczniki** w obu tabelach — ID kary aktywnej nie wskazuje wpisu historii (U-12). |
| `name` | VARCHAR(64) | Cel **tak, jak go wpisano**: nick, jawny UUID (36 znaków — powód poszerzenia z 32 w 1.9) albo adres przy `/banip <ip>`. Nie jest identyfikatorem. |
| `uuid` | VARCHAR(36) | UUID gracza **albo adres IP** dla `BANIP`. Aktywne `BANIP` są kanonizowane (Guava, IPv6 skrócony) przy starcie i imporcie; historia zachowuje wpisaną postać. Długi IPv6 się nie mieści (U-70). |
| `reason` | VARCHAR(255) | Tekst powodu. W MySQL jawnie `utf8mb4`. |
| `operator` | VARCHAR(16) | Nazwa nadawcy komendy (`CONSOLE` dla konsoli), bez UUID. |
| `punishmentType` | VARCHAR(16) | `BAN`, `BANIP`, `MUTE`, `WARN`, `JAIL`, `KICK` (KICK tylko w historii). W PostgreSQL kolumna `punishmenttype`. |
| `start` | BIGINT | Epoka w ms (UTC). |
| `endTime` | BIGINT | Epoka w ms. `-1` = bezterminowo. **`< -1` w `punishments`** = wstrzymany Jail (`jail.online_time_only`): `-(pozostałe_ms + 2)`; historia zachowuje pierwotny koniec. `KICK`: `endTime = start`. Przepełnienie przy bardzo długich czasach możliwe (U-59). W PostgreSQL `endtime`. |
| `server` | VARCHAR(64) DEFAULT `'network'` | Zakres: `network` (cała sieć) albo nazwa serwera z `config.yml` `server` (małe litery). Odczyty filtrują `server = <zakres> OR server = 'network'`. |

Jedna komenda `/punish` z BANIP zapisuje **po jednym wierszu na znany adres** gracza z tym samym `start`,
`name`, `operator` i `server`. Kod 1.x grupuje je po tych polach (eskalacja, undo).

### 3.2. Tabele powiązane z historią

| Tabela | Kolumny | Uwagi |
|---|---|---|
| `punishment_templates` | `historyId` INTEGER, `templateName` VARCHAR(255) (małe litery), `playerUuid` VARCHAR(36) | Wpis historii bez wiersza tutaj liczy się do drabiny po (`uuid`, `reason`) — zgodność ze starszymi danymi. |
| `punishment_undos` | `historyId`, `undoneBy` VARCHAR(64), `undoneAt` BIGINT | Cofnięty wpis historii zostaje; usuwany jest tylko wiersz aktywny dopasowany **po polach zdarzenia** (`uuid`, typ, `start`, `server`, `operator`, `reason`, `endTime`). |
| `punishment_marks` | `historyId`, `activeId` BIGINT NULL, `mark` VARCHAR(64) (małe litery, `[a-z0-9][a-z0-9_.:-]{0,63}`), `playerUuid` | `activeId` wskazuje `punishments.id`; usunięcie sprawdza też pola zdarzenia. |
| `punishment_mark_pauses` | `mark`, `server`, `pausedBy`, `pausedAt` | Wstrzymanie dotyczy zakresu, na którym je ustawiono. |

### 3.3. Pozostałe tabele

| Tabela | Kolumny | Uwagi |
|---|---|---|
| `playercache` | `id`, `data` TEXT | Jedna zaszyfrowana linia na parę (UUID, IP), format jak plik `cache` (§6.1). |
| `reports` | `id`, `player` VARCHAR(36) (zgłaszający), `suspect` VARCHAR(36), `reason` TEXT, `filedAt` znacznik czasu z `DEFAULT CURRENT_TIMESTAMP` | `filedAt` jest **bez strefy** i ma inny typ na każdym silniku (§3.4, U-79). |
| `report_resolutions` | `reportId`, `status` (`RESOLVED`/`REJECTED`), `handledBy`, `note` VARCHAR(255), `handledAt` BIGINT | Brak wiersza = zgłoszenie otwarte. |
| `staff_notes` | `id`, `player_uuid`, `author` VARCHAR(64), `content` TEXT (3–500 znaków), `created_at` BIGINT, `server` VARCHAR(64) NOT NULL | Brak wartości domyślnej `server`. |
| `bridge_events` | `id`, `action` (`BAN`/`BANIP`), `target`, `reason`, `endTime`, `processed` (0/1), `processedAt` | Nie przechodzi do 2.0 (BRIDGE-ANALYSIS decyzja 53). |
| `punisherx_identity_migrations` | `migration_id`, `source_uuid`, `target_uuid`, `state` | Stan `COMPLETED` oznacza, że wiersze z dziennika mają już docelowy UUID. |
| `punisherx_identity_migration_items` | `migration_id`, `entity_type`, `entity_key` VARCHAR(64) | `entity_key` to ID wiersza w tabeli wskazanej typem. |
| `player_identity_domain` | `id` = 1, `domain` VARCHAR(80) | Np. `online:online`, `survival:offline`, `net:online` (trusted-proxy). Import z inną domeną jest odrzucany. |
| `player_identities` | `realm_id`, `player_uuid`, `canonical_name` VARCHAR(16), `normalized_name`, `authority` (`online`/`offline`/`trusted-proxy`), `last_confirmed_at`, `version` | Ten sam nick może występować przy wielu UUID (np. po migracji konta). |

### 3.4. Typy na silnikach

| Rodzaj kolumny | SQLite | MySQL/MariaDB | PostgreSQL | SQL Server |
|---|---|---|---|---|
| `id` w `punishments`, `punishmenthistory`, `bridge_events` | `INTEGER PRIMARY KEY AUTOINCREMENT` | `INT AUTO_INCREMENT` (surowy SQL) | `BIGINT GENERATED BY DEFAULT AS IDENTITY` | `BIGINT IDENTITY(1,1)` |
| `id` w `playercache`, `reports`, `staff_notes` | jak wyżej | `BIGINT AUTO_INCREMENT` | jak wyżej | jak wyżej |
| `historyId`, `reportId`, `id` (domena, blokada) | `INTEGER` | `INT` | `INTEGER` | `INTEGER` |
| tekst ograniczony | `VARCHAR(n)` | `VARCHAR(n)` utf8mb4 | `VARCHAR(n)` | `NVARCHAR(n)` |
| tekst długi | `TEXT` | `TEXT` | `TEXT` | `NVARCHAR(MAX)` |
| `filedAt` | `TEXT` (`YYYY-MM-DD HH:MM:SS`, UTC) | `DATETIME(6)` | `TIMESTAMP` (bez strefy) | `DATETIME2` |
| `processed` | `INTEGER` | `TINYINT` (surowy SQL) | `INTEGER` | `INTEGER` |
| nazwy kolumn | jak w kodzie | jak w kodzie | **małe litery** | jak w kodzie |

Pełny DDL: [`schema/sqlite.sql`](../../tests/fixtures/1x/schema/sqlite.sql),
[`schema/mysql.sql`](../../tests/fixtures/1x/schema/mysql.sql),
[`schema/postgresql.sql`](../../tests/fixtures/1x/schema/postgresql.sql),
[`schema/sqlserver.sql`](../../tests/fixtures/1x/schema/sqlserver.sql).
Kolacja MySQL pochodzi z ustawień serwera (MariaDB 11.8: `utf8mb4_uca1400_ai_ci`), a tabele z ≤ 1.4 mają
`utf8mb4_general_ci`. Tabele utworzone przed 1.9 mogą mieć inne kodowanie niż utf8mb4 (CHANGELOG 1.9.0).

## 4. Klucze, indeksy i integralność

- Każda tabela ma **tylko klucz główny**. Nie ma indeksów pomocniczych (MariaDB: `information_schema.STATISTICS`
  zawiera wyłącznie `PRIMARY`). Zapytania po `uuid`, `punishmentType`, `player`, `suspect`, `player_uuid`
  przeszukują całą tabelę (U-71).
- **Nie ma kluczy obcych.** Powiązania `historyId → punishmenthistory.id`, `activeId → punishments.id`,
  `reportId → reports.id`, `migration_id` utrzymuje wyłącznie kod. Zależności:

```text
punishmenthistory.id ─┬─ punishment_templates.historyId
                      ├─ punishment_undos.historyId
                      └─ punishment_marks.historyId ── activeId ──> punishments.id
punishments ··· (brak klucza) ··· punishmenthistory   dopasowanie po polach zdarzenia, U-12/U-13
reports.id ── report_resolutions.reportId
punisherx_identity_migrations.migration_id ── punisherx_identity_migration_items.migration_id
```

- Kolumny referencyjne są 32-bitowe (`INTEGER`), a ID w PostgreSQL/SQL Server i część ID w MySQL są
  64-bitowe (U-80). Przy rozmiarach serwerów Minecraft to bez skutku, ale narzędzie migracji nie może
  zakładać jednego typu.
- Możliwe są **osierocone** wiersze: wpis historii bez szablonu (dane sprzed 1.9), kara aktywna bez historii
  (import lub dane sprzed historii), `activeId` wskazujący usuniętą karę, znaczniki i szablony BANIP
  (`uuid` = adres) pozostające po „usuń dane gracza”, które kasuje po UUID gracza.

## 5. Zmiany schematu w 1.x

### 5.1. Historia wydań

| Wersja (data tagu) | Zmiana |
|---|---|
| ≤ 1.4.x (`v1.4.3`, 19.07.2025) | `punishments`, `punishmenthistory`. SQLite: wszystkie kolumny `TEXT` (także `start`, `endTime`). MySQL/PostgreSQL/H2: `name VARCHAR(32)`, `endTime VARCHAR(32)`, `start BIGINT`. MySQL z `utf8mb4_general_ci`. |
| 1.5.0 (03.10.2025) | SyntaxCore `TableSchema`; nowe instalacje: `endTime BIGINT`, ID `INTEGER AUTOINCREMENT` / `SERIAL` / `INT AUTO_INCREMENT` (także dla MSSQL — U-81). Tabela `playercache`. |
| 1.6.0 (07.12.2025) | `reports` (`filedAt` zależny od silnika), `bridge_events`. |
| 1.7.0 (04.04.2026) | Kolumna `server` (`ALTER TABLE … ADD COLUMN server VARCHAR(64) DEFAULT 'network'`) w obu tabelach kar, uzupełnianie `NULL`. |
| 1.8.0 (08.10.2026) | `report_resolutions`; tabele migracji kont (Paper). |
| 1.9.0 (04.11.2026) | SyntaxDB. Tabele zakładane budowniczym (nowe instalacje dostają typy z §3.4). `name` poszerzane do 64. `punishment_templates`, `punishment_undos`, `punishment_marks`, `punishment_mark_pauses`, `punishment_mark_lock`. Usunięte H2. |
| 1.9.0-R0.4 (26.11.2026) | `player_identity_domain`, `player_identities`, `staff_notes`. Stan na `main` @ `ea0d966`. |

### 5.2. Co 1.9 robi przy każdym starcie

Kolejność w `PluginInitializer` (`openConnection` → `createTables` → `bindIdentityDomain`):

1. `CREATE TABLE IF NOT EXISTS` dla wszystkich tabel — **istniejące tabele nie są zmieniane** (poza 2 i 3).
2. `ensureTargetNameCapacity`: jeśli `name` ma 1–63 znaki, `ALTER … VARCHAR(64)` (poza SQLite, gdzie długość nie jest egzekwowana).
3. `ensureScope`: dodanie brakującej kolumny `server` i `UPDATE … SET server = 'network' WHERE server IS NULL`.
4. Wstawienie wiersza blokady `punishment_mark_lock (1)`, odporne na równoległy start kilku serwerów.
5. `bindIdentityDomain`: zapis lub sprawdzenie `player_identity_domain`; niezgodność zatrzymuje start.
6. `normalizeActiveAddresses`: kanonizacja `uuid` aktywnych `BANIP` i nieprzetworzonych `bridge_events` w jednej transakcji.

Nie istnieje tabela wersji schematu ani dziennik migracji. Stan schematu wynika z wersji, która **pierwsza**
utworzyła tabelę, oraz z kroków 2–3. Dlatego bazy z ≤ 1.4 mają do dziś `endTime` tekstowy (U-78).
Gotowe DDL starszych układów: [`schema/legacy.sql`](../../tests/fixtures/1x/schema/legacy.sql).

### 5.3. Zmiany formatów plików

- `jail_cache.json`: stary format `{"<uuid>": <endTime>}` jest czytany i przy zapisie zamieniany na
  `{"<uuid>": {"endTime": …, "returnLocation": …}}` (§6.2).
- `config.yml`: Paper zapisuje lokalizacje z `world` i `world_key`, Spigot tylko `world`; Paper czyta oba
  warianty (PAPER-SPIGOT-DIFF ZK-04, decyzja 44). `/setspawn` nadal zapisuje historyczną sekcję `spawn.location`.
- Kopie `/prx export` ze starszych wersji: kolumny bez nazw i liczby w cudzysłowach są akceptowane (§7).

## 6. Dane poza bazą

| Plik (`plugins/PunisherX/`) | Zawartość | Edycje | Próbka |
|---|---|---|---|
| `cache` | Pamięć IP, gdy `playerCache.storage: file` (domyślnie). | obie | [`files/cache`](../../tests/fixtures/1x/files/cache) |
| `jail_cache.json` | Stan Jail: koniec kary i miejsce powrotu. | obie (różny zapis lokalizacji) | `files/jail_cache*.json` |
| `ip-privacy.yml` | `UUID: true/false` — czy gracz przy ostatnim wejściu miał jawnie nadane `punisherx.privacy.hide_ip`. | obie | [`files/ip-privacy.yml`](../../tests/fixtures/1x/files/ip-privacy.yml) |
| `config.yml` | Dane zmieniane w grze: `jail.location`, `unjail.unjail_location`, `spawn.location`, `jail.online_time_only`; ustawienia `server`, `identity.*`, `playerCache.storage`, `database.*`. | obie | `files/config.paper.yml`, `files/config.spigot.yml` |
| `punish-templates.yml` | Szablony i drabiny `/punish` (format: FEATURE-CATALOG T-01…T-06). | obie | — (domyślny plik w zasobach) |
| `identity-migration-backups/<id>/` | Kopie `cache` i `jail_cache.json` sprzed migracji konta. | Paper | — |
| `dump/backup.sql` | Ostatni `/prx export` (§7). | obie | [`dataset/backup.sql`](../../tests/fixtures/1x/dataset/backup.sql) |
| baza GeoIP | Pobierana baza MaxMind. Nie jest danymi moderacji i nie podlega migracji. | obie | — |

### 6.1. Pamięć IP (`cache` i `playercache`)

- Linia jawna: `nick|uuid|ip|miasto, kraj|yyyy-MM-dd HH:mm:ss` (czas w strefie JVM serwera). Adres kanonizowany przy zapisie i odczycie.
- Linia zapisana: AES w trybie domyślnym JDK (`AES/ECB/PKCS5Padding`), heksadecymalnie małymi literami.
  Klucz z `AES_KEY` (16 znaków) lub stały `1234567890ABCDEF` (U-41). ECB ujawnia powtórzenia: w próbce
  linie tego samego gracza mają identyczny pierwszy blok, a te same adresy — identyczne bloki w środku.
- Jedna linia na parę (UUID, IP); nowe wejście z tym samym adresem zastępuje linię.
- Migracja musi znać klucz. Jeśli administrator ustawił własny `AES_KEY`, a narzędzie go nie dostanie,
  pamięci IP nie da się odczytać — trzeba to zgłosić, a nie pominąć po cichu.

### 6.2. `jail_cache.json`

```json
{"<uuid>": {"endTime": 1767751200000,
            "returnLocation": {"world": "world", "worldKey": "minecraft:overworld",
                               "x": 12.5, "y": 70.0, "z": -8.5, "yaw": 90.0, "pitch": 0.0}}}
```

- Paper zapisuje `world` i `worldKey`, Spigot tylko `world`. `returnLocation` może nie istnieć.
- Format historyczny: `{"<uuid>": <endTime>}`.
- `endTime` to koniec „ścienny” z chwili nałożenia lub ostatniego wejścia. **Nie** jest kodowany jak
  wstrzymany Jail w bazie i może być nieaktualny po pauzie. Źródłem prawdy o czasie kary jest
  `punishments.endTime`, a plik jest jedynym źródłem miejsca powrotu.

## 7. Format kopii `/prx export` (`dump/backup.sql`)

- Tekst UTF-8: jedna instrukcja `INSERT INTO <tabela> (<kolumny>) VALUES (…);` na wiersz. Kolejność tabel
  jak w `DatabaseBackup.columns`, bez `punishment_mark_lock`. Komentarze `--` są dopuszczalne.
- Wartości: `NULL`, liczby bez cudzysłowu, tekst w `'…'` z podwojonym apostrofem. Znaki nowej linii są dosłowne.
- Import akceptuje wyłącznie tę gramatykę (nie wykonuje dowolnego SQL), sprawdza nazwy kolumn z listą
  dozwolonych i robi wszystko w jednej transakcji. Konflikt klucza wycofuje całość.
- Podczas importu: kanonizacja `uuid` aktywnych `BANIP`, konwersja `filedAt` na `Timestamp` (poza SQLite),
  `IDENTITY_INSERT` (SQL Server), `setval` sekwencji (PostgreSQL), odrzucenie innej domeny tożsamości.
- Eksport z bazy zachowuje ID, więc plik nadaje się jako **neutralne wobec silnika wejście migracji**.
  Narzędzie 2.0 powinno jednak umieć czytać też bezpośrednio bazę (decyzja 59), bo eksport nie obejmuje
  plików z §6.

## 8. Reguły interpretacji danych 1.x dla migracji

Reguły są wymaganiami dla narzędzia migracji (Skok VII) i testów na próbkach z §9.

Prefiks `MR-` odróżnia reguły migracji od znaczników M-01…M-07 z FEATURE-CATALOG.

| ID | Reguła |
|---|---|
| MR-01 | **Kara aktywna ↔ historia.** Łączyć po polach zdarzenia (`uuid`, typ, `start`, `server`, `operator`, `reason`, `endTime`), jak `PunishmentUndoStore.undoActive`, nigdy po ID. Więcej niż jedno dopasowanie → raport niejednoznaczności. Kara aktywna bez historii → import jako kara bez historii z oznaczeniem pochodzenia „1.x, brak historii”. |
| MR-02 | **Wstrzymany Jail.** `endTime < -1` w `punishments` → pozostały czas `-endTime - 2` ms, zegar wstrzymany. Historia zawiera pierwotny koniec. |
| MR-03 | **Wygasłe wiersze w `punishments`.** Kara z `endTime` w przeszłości (i nie `-1`, nie `< -1`) jest historyczna, nie aktywna. 1.x usuwa ją dopiero przy odczycie. |
| MR-04 | **Cel BANIP.** `punishmentType = 'BANIP'` → `uuid` to adres (kanonizować; historia może mieć postać niekanoniczną). `name` to wpisany cel (nick lub adres) i nie identyfikuje konta. Wiersze BANIP z jednego `/punish` grupować po (`name`, `start`, `operator`, `server`, typ). |
| MR-05 | **Drabina eskalacji.** Wpis z `punishment_templates` należy do szablonu `templateName` gracza `playerUuid`. Wpis bez szablonu liczy się po (`uuid`, `reason`). Wpisy z `punishment_undos` się nie liczą. |
| MR-06 | **Cofnięcia.** `punishment_undos` przenosić jako zdarzenia cofnięcia z autorem i czasem; nie usuwać wpisu historii. |
| MR-07 | **Zakres.** `server = 'network'` → cała sieć; inna wartość → zakres serwera (małe litery). `NULL` nie występuje po 1.7, ale w razie wystąpienia traktować jak `network` (zachowanie `ensureScope`). |
| MR-08 | **Czas.** `start`, `endTime`, `*At` w ms UTC. `reports.filedAt` nie ma strefy: narzędzie przyjmuje jawny parametr strefy dla MySQL/PostgreSQL/SQL Server, a dla SQLite zakłada UTC (U-79). |
| MR-09 | **Typy z dawnych wersji.** Czytać `start`/`endTime` także z kolumn tekstowych (SQLite `TEXT`, `VARCHAR(32)`), z konwersją liczbową i raportem wartości nieliczbowych (U-78). |
| MR-10 | **Tożsamość.** `player_identity_domain` wyznacza realm i namespace online/offline całej bazy. Bez niej (bazy sprzed R0.4) realm jest **nieznany** i administrator musi go podać — nie zgadujemy. |
| MR-11 | **Migracje kont.** `COMPLETED` → dane już na docelowym UUID; przenieść migrację jako zdarzenie audytu. `PREPARED` → niedokończona, zgłosić. `ROLLED_BACK` → tylko audyt. |
| MR-12 | **Znaczniki.** `punishment_marks` przenosić z wpisem historii; `activeId` weryfikować polami zdarzenia (jak 1.x), nie samym ID. Wstrzymania przenosić z zakresem. |
| MR-13 | **Pamięć IP.** Odszyfrować kluczem podanym przez administratora (domyślnie stałym z 1.x); linie nie do odczytania zgłosić z licznikiem. Po imporcie 2.0 nie przechowuje danych w tej postaci (decyzja 34). |
| MR-14 | **Jail poza bazą.** Miejsce powrotu z `jail_cache.json` (oba warianty i format historyczny), koniec kary z bazy (MR-02). Wpis pliku bez kary w bazie i odwrotnie → raport. |
| MR-15 | **`bridge_events`.** Nie importować; zgłosić liczbę wierszy z `processed = 0` (BRIDGE-ANALYSIS decyzja 53). |
| MR-16 | **Brakujące informacje** (np. UUID operatora, powód cofnięcia, strefa czasowa) oznaczać jako nieznane i wymieniać w raporcie zgodności (strategia §6 Skok VII). |

## 9. Próbki `tests/fixtures/1x/`

Wszystkie dane są syntetyczne: gracze `FixXxx` z UUID offline v3 (`UUID.nameUUIDFromBytes("OfflinePlayer:<nick>")`),
adresy z zakresów dokumentacyjnych RFC 5737 i RFC 3849, czasy od `T0 = 2026-01-01T00:00:00Z`, kary „trwające”
do 2100-01-01. Nie ma w nich danych produkcyjnych (te są zadaniem P0.3d dla człowieka).

| Plik | Zawartość |
|---|---|
| `README.md` | Opis próbek, scenariuszy i sposobu użycia. |
| `schema/{sqlite,mysql,postgresql,sqlserver}.sql` | Bieżący DDL 1.x na każdym silniku (§0). |
| `schema/legacy.sql` | DDL układów ≤ 1.4 i 1.5–1.6. |
| `dataset/backup.sql` | Zestaw danych w formacie `/prx export` — wszystkie 15 tabel, 69 wierszy. |
| `files/cache` | Te same 4 linie pamięci IP co w `playercache`, zaszyfrowane domyślnym kluczem. |
| `files/jail_cache.json`, `jail_cache.spigot.json`, `jail_cache.legacy.json` | Zapis Paper, Spigot i format historyczny dla tych samych dwóch kar Jail. |
| `files/ip-privacy.yml` | Preferencje ukrywania IP. |
| `files/config.paper.yml`, `files/config.spigot.yml` | Klucze `config.yml` z danymi (lokalizacje Jail z/bez `world_key`, `spawn.location`, tożsamość, zakres). |

Scenariusze (szczegóły i ID wierszy w README próbek):

| ID | Scenariusz |
|---|---|
| S01 | KICK, potem stały BAN sieciowy; oczekujące zdarzenie mostu; notatki; zgłoszenie. |
| S02 | Aktywny czasowy MUTE na zakresie `survival`. |
| S03 | Wygasły MUTE nadal w `punishments` (MR-03). |
| S04 | Drabina szablonu `spam`: 3 × WARN, środkowy cofnięty (MR-05, MR-06). |
| S05 | `/punish` BANIP szablonu `cheating` na dwa znane adresy (IPv4 i IPv6) z jednym `start` (MR-04). |
| S06 | Wstrzymany Jail (`-3600002`) i pierwotny koniec w historii (MR-02). |
| S07 | Stały Jail; miejsce powrotu w Netherze; wariant Spigot bez miejsca. |
| S08 | Znacznik `xray-wave-1`: BAN z `activeId` i KICK bez (MR-12). |
| S09 | Wstrzymany znacznik `xray-wave-2` na `survival`. |
| S10 | Historia bez kary aktywnej (wygasły BAN) i kara aktywna bez historii (MR-01). |
| S11 | BANIP wpisany jako niekanoniczny IPv6: kanonizowany w `punishments`, surowy w historii. |
| S12 | Domena `fixture:offline` i 12 obserwacji tożsamości (MR-10). |
| S13 | Zakończona migracja konta `FixOldNick` (stary → nowy UUID), ten sam nick przy dwóch UUID (MR-11). |
| S14 | Pamięć IP w bazie i w pliku (MR-13). |
| S15 | Zgłoszenia: otwarte, rozpatrzone, odrzucone; `filedAt` bez strefy (MR-08). |
| S16 | Notatki, w tym wieloliniowa na innym zakresie. |
| S17 | `bridge_events`: zaległe i przetworzone (MR-15). |
| S18 | `name` z jawnym UUID (36 znaków); powód z polskimi znakami, emoji i apostrofem. |

**Weryfikacja próbek.** `Legacy1xFixtureTest` w `punisherx-paper` i `punisherx-spigot` (część `./gradlew buildAll`):

1. DDL SQLite tworzony przez 1.x jest równy `schema/sqlite.sql` — zmiana schematu 1.x bez aktualizacji próbki psuje build.
2. `dataset/backup.sql` zawiera wiersze we wszystkich 15 tabelach, a UUID offline zgadzają się z nickami.
3. Zestaw przechodzi przez prawdziwy `/prx import` 1.x, a odczyty 1.x dają oczekiwane wyniki: liczby wierszy,
   kanonizacja BANIP, eskalacja (2), cofnięcie, aktywne ostrzeżenia, usunięcie wygasłej kary przy odczycie,
   odkodowanie wstrzymanego Jail, wstrzymanie znacznika, zgłoszenia, notatki, powód Unicode.
4. `files/cache` odszyfrowuje `PlayerIPManager` 1.x; wszystkie trzy warianty `jail_cache.json` wczytuje
   `PunishmentCache` 1.x z tymi samymi końcami kar.

Import tego samego zestawu na MariaDB 11.8.9 sprawdzono sondą (15 tabel, liczby wierszy, emoji, kanonizacja).
PostgreSQL i SQL Server: niesprawdzone lokalnie (brak serwerów) — do wykonania w CI Skoku VII (§7 strategii,
„każdy deklarowany silnik”).

## 10. Ustalenia

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-78 | niska | Typy kolumn z wersji, która utworzyła tabelę, zostają na zawsze. Bazy z ≤ 1.4 mają `start`/`endTime` jako `TEXT` (SQLite) lub `endTime VARCHAR(32)` (MySQL, PostgreSQL). SQLite porównuje je **tekstowo**: kara z `endTime = '900'` liczy się jako aktywna (`getActiveWarnCount` = 3 zamiast 2). Dla 13-cyfrowych znaczników ms i `-1` wynik jest poprawny, więc skutek praktyczny jest mały. MySQL porównuje liczbowo (wynik poprawny). PostgreSQL prawdopodobnie odrzuca `varchar > bigint` — do potwierdzenia. | sonda na SQLite i MariaDB 11.8.9; PostgreSQL z analizy | Migracja czyta oba typy i konwertuje (MR-09); 2.0 ma jawną wersję schematu (BRIDGE-ANALYSIS decyzja 52). |
| U-79 | średnia | `reports.filedAt` w SQLite zapisuje `CURRENT_TIMESTAMP` (UTC), a 1.x czyta go jako czas lokalny JVM — przy strefie `Europe/Warsaw` zgłoszenie ma czas przesunięty o −60 min. Na pozostałych silnikach typ jest bez strefy i zależy od strefy serwera bazy. | sonda (`addReport` → `getReports`, strefa `Europe/Warsaw`, różnica −60 min) | Czas w 2.0 jako epoka ms UTC; migracja z jawną strefą (MR-08). |
| U-80 | niska | Brak kluczy obcych i niespójne typy ID: `INT` (MySQL, tabele z surowego SQL) obok `BIGINT`, a kolumny referencyjne 32-bitowe. Integralność trzyma tylko kod. Możliwe są osierocone wiersze (§4). | DDL z §3.4 | Klucze obce i jeden typ ID w schemacie 2.0; migracja raportuje sieroty. |
| U-81 | niska | W 1.5–1.8 identyfikator dla SQL Server był generowany jako `INT AUTO_INCREMENT PRIMARY KEY` (składnia MySQL). Jeśli SyntaxCore nie tłumaczył typu, tabele na SQL Server nie mogły powstać przed 1.9 — instalacje MSSQL istnieją wtedy dopiero od 1.9. | analiza kodu `idDefinition()` w `v1.5.0`…`v1.8.0`; do potwierdzenia (brak SQL Server, kod SyntaxCore 1.2.x nieprzeglądany) | Migracja z SQL Server testowana tylko na układzie 1.9. |

## 11. Decyzje (dane 1.x) dla P0.4

59. **Źródło migracji.** Narzędzie migracji 2.0 czyta bazę 1.x bezpośrednio (tylko odczyt, po kopii) oraz
    pliki z §6. Plik `/prx export` jest akceptowany jako drugie źródło, gdy bazy nie da się udostępnić.
    Odrzucone: „tylko `/prx export`” — eksport nie zawiera pamięci IP z pliku, `jail_cache.json` ani
    konfiguracji, a w starszych wersjach nie obejmował wszystkich tabel.
60. **Próbki jako kontrakt.** `tests/fixtures/1x/` jest wejściem każdego testu migracji (Skok VII) i adaptera
    zgodności (widok bridge, decyzja 51). `Legacy1xFixtureTest` zostaje, dopóki moduły 1.x są w repozytorium;
    przy ich usunięciu migruje do testów narzędzia migracji z zamrożonym schematem z `schema/`.
    Odrzucone: generowanie próbek w trakcie testu kodem 1.x — wiązałoby testy 2.0 z kodem 1.x.
61. **Tolerancyjny odczyt i raport zamiast zgadywania.** Wartości spoza kontraktu (tekstowe czasy, nieznany
    typ kary, niekanoniczny adres, brak domeny) są konwertowane według reguł MR-01…MR-16 albo zgłaszane.
    Brakująca informacja jest oznaczana jako nieznana (strategia §6 Skok VII).
62. **Czas jako epoka UTC.** Wszystkie czasy w 2.0 jako ms UTC, także zgłoszenia. Strefa `filedAt` 1.x jest
    jawnym parametrem migracji (U-79). Odrzucone: przyjęcie strefy JVM narzędzia — wynik zależałby od maszyny.
63. **Schemat 2.0 z kluczami obcymi, indeksami i wersją.** Zamiast `CREATE IF NOT EXISTS` bez wersji (U-78,
    U-80, U-71). Szczegóły w I.5 i II.2.
