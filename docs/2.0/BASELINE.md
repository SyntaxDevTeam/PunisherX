# PunisherX 2.0 — stan bazowy 1.x

Stan bazowy PunisherX 1.x, do którego porównujemy przebudowę 2.0 (§5 P0.3 strategii). Zawiera wyniki
testów obu edycji i PunisherX-Proxy-Bridge oraz listę znanych błędów 1.x. Na tej podstawie:

- nie przenosimy do 2.0 błędów 1.x (każdy z §5 ma w źródłowym dokumencie „Wymaganie 2.0”),
- nie uznajemy za regresję 2.0 zachowania, które w 1.x było już błędne lub którego 1.x nie testował,
- liczby z §3 są punktem odniesienia przy ocenie pokrycia kontraktami 2.0 (§7 strategii).

| Część | Zakres | Zadanie | Stan |
|---|---|---|---|
| §1–§5 | Punkt odniesienia, wyniki testów, ostrzeżenia buildu, znane błędy | P0.3a | gotowa |
| §6 | Pomiary bazowe (czas startu, koszt czatu i logowania przy aktywnych karach) | P0.3c | planowana |

Schemat danych 1.x i syntetyczne próbki danych opisuje [DATA-1X.md](DATA-1X.md) (P0.3b, próbki w `tests/fixtures/1x/`).

## 1. Punkt odniesienia i środowisko

| Element | Wartość |
|---|---|
| Kod PunisherX 1.x | `main` @ `ea0d966` (merge PR #111, 2026-12-09). Gałąź `agent/2.0-p0` @ `0db0eb5` różni się w kodzie i skryptach budowania tylko wersją (`1.9.1-DEV` → `2.0.0-DEV`, P0.1b); pozostałe zmiany to dokumenty. Wyniki dotyczą więc kodu 1.x. |
| PunisherX-Proxy-Bridge | `SyntaxDevTeam/PunisherX-Proxy-Bridge` @ `4e05f3f`, klon tylko do odczytu w `/tmp/pxbridge` (ten sam commit co w BRIDGE-ANALYSIS.md). |
| Data pomiaru | 2026-12-10 |
| System | Debian 13, Linux 6.12 (amd64), 8 vCPU, 22 GB RAM |
| Gradle / Kotlin | Gradle 9.9.2 (wrapper), Kotlin 2.4.21; launcher Gradle: Corretto 25.0.4 |
| JVM testów | toolchain Java 21 (`jvmToolchain(21)` w obu modułach; wykryty Corretto 21.0.12) |
| API platform w testach | `paper-api` 1.20.6 (zestaw `paperModern`: 1.21.11, bez testów), `spigot-api` 1.20.6 |
| Bazy danych | SQLite (sqlite-jdbc 3.53.4.0) we wszystkich testach domyślnych; MySQL Connector/J przeciw jednorazowej instancji MariaDB 11.8.9 w `/tmp` (tryb `STRICT_TRANS_TABLES`), tylko dla testu z §3.3 i sondy U-70. Żadne dane produkcyjne nie były używane. |

## 2. Jak odtworzyć

```bash
# Obie edycje od zera (kompilacja, testy, shadowJar, verifyDatabaseBundle)
./gradlew clean buildAll --rerun-tasks --console=plain

# Opcjonalny kontrakt MySQL — wyłącznie PUSTA, jednorazowa baza (test sam to sprawdza)
PUNISHERX_TEST_MYSQL_URL='jdbc:mysql://127.0.0.1:<port>/<pusta_baza>' \
  ./gradlew :punisherx-paper:test --tests '*MySqlMigrationContractTest*' --console=plain

# Testy pipeline CI
python3 -m unittest discover -s tools/ci -p "test_*.py"

# Bridge (w klonie repozytorium PunisherX-Proxy-Bridge)
./gradlew clean buildAll --rerun-tasks --console=plain
```

Jednorazowa MariaDB bez uprawnień administratora systemu:
`mariadb-install-db --no-defaults --datadir=/tmp/<katalog>/data --auth-root-authentication-method=normal`,
potem `/usr/sbin/mariadbd --no-defaults --datadir=… --socket=… --port=<port> --bind-address=127.0.0.1`.
Liczby z §3 policzono z raportów JUnit XML (`*/build/test-results/test/*.xml`).

## 3. Wyniki testów

### 3.1. Podsumowanie

| Zestaw | Klasy | Testy | Zaliczone | Błędy | Pominięte | Czas testów¹ | Wynik |
|---|---|---|---|---|---|---|---|
| `punisherx-paper` (`test`) | 64 | 314 | 313 | 0 | 1² | 14–15 s | zielony |
| `punisherx-spigot` (`test`) | 32 | 197 | 197 | 0 | 0 | 12 s | zielony |
| `punisherx-paper` — `MySqlMigrationContractTest` z MariaDB 11.8 | 1 | 1 | 1 | 0 | 0 | 1,3 s | zielony |
| `tools/ci` (`unittest`) | — | 26 | 26 | 0 | 0 | < 0,1 s | zielony |
| PunisherX-Proxy-Bridge: Velocity | 1 | 9 | 9 | 0 | 0 | 0,4 s | zielony |
| PunisherX-Proxy-Bridge: BungeeCord | 1 | 5 | 5 | 0 | 0 | 0,6 s | zielony |
| **Razem** | | **552** | **551 + 1 z MariaDB** | **0** | | | |

¹ Suma czasów klas testowych z raportów JUnit; cały `./gradlew clean buildAll --rerun-tasks` obu edycji
trwał 1 min 10 s, bridge 12 s.
² `MySqlMigrationContractTest` jest pomijany bez zmiennej `PUNISHERX_TEST_MYSQL_URL`; zaliczony osobnym
przebiegiem z jednorazową MariaDB (wiersz trzeci).

**Testy dodane na gałęzi 2.0 (poza stanem bazowym).** P0.3b dodał `Legacy1xFixtureTest` w obu edycjach
(po 5 testów), który pilnuje próbek `tests/fixtures/1x/` kodem 1.x ([DATA-1X.md §9](DATA-1X.md)). Od tego
commitu pełny przebieg daje Paper 65 klas / 319 testów i Spigot 33 / 202. Liczby w tabeli powyżej dotyczą
kodu `ea0d966` i się nie zmieniają.

**Stabilność.** Testy Paper uruchomiono cztery razy (`--rerun-tasks`), Spigot dwa razy — za każdym razem
te same liczby, bez błędów i bez testów niestabilnych.

**Pominięte w bazowym przebiegu:** pełne testy uruchomieniowe na prawdziwym serwerze (SyntaxLab,
`tools/ci/smoke.py`). W CI działają one tylko dla wersji `SNAPSHOT`. Dla `1.9.1-DEV` (i `2.0.0-DEV`)
zadanie macierzy jest pominięte: run `main` @ `ea0d966` — „Verify repository” sukces, „SyntaxLab” pominięty;
tak samo dla `agent/2.0-p0` @ `0db0eb5`. Nie ma więc bazowego wyniku startu pluginu na serwerze.
Czas startu mierzy P0.3c, a smoke test startu Paper na minimalnej Javie dodaje I.7.

### 3.2. Rozkład testów według pakietów

Liczby „klasy/testy” według pakietu klasy testowej (`pl.syntaxdevteam.punisher.*`):

| pakiet | punisherx-paper klasy/testy | punisherx-spigot klasy/testy |
| `api` | 1/2 | – |
| `basic` | 4/13 | 2/6 |
| `books` | 1/3 | – |
| `commands` | 14/96 | 6/64 |
| `common` | 2/4 | 1/1 |
| `compatibility` | 1/2 | 3/7 |
| `config` | 2/9 | 2/9 |
| `databases` | 12/102 | 9/76 |
| `gui` | 4/4 | 1/1 |
| `gui.admin` | 1/6 | 1/6 |
| `gui.materials` | 1/3 | – |
| `gui.report` | 1/2 | – |
| `gui.stats` | 1/1 | 1/1 |
| `hooks` | 2/7 | 2/7 |
| `identity` | 3/12 | 2/11 |
| `loader` | 3/9 | – |
| `messages` | 2/12 | – |
| `permissions` | 2/8 | 2/8 |
| `platform` | 2/8 | – |
| `players` | 3/6 | – |
| `stats` | 1/4 | – |
| `teleport` | 1/1 | – |

Obserwacje:

- 29 klas testowych występuje w obu edycjach pod tą samą nazwą. Wśród nich jest wspólny kontrakt
  `SyntaxDbCommandContract`: `SyntaxDbCommandIntegrationTest` uruchamia te same 42 przypadki na prawdziwym
  SQLite w każdej edycji. To jedyny dziś mechanizm parzystości edycji uruchamiany na obu platformach.
  Pozostałe wspólne klasy to kopie plików, które mogą się rozjechać.
- 35 klas jest tylko w Paper, m.in. `TimeHandlerTest`, `BanIpCommandTest`, `UnpunishCommandTest`,
  `PunishCommandFlagsTest`, `PunishmentMaxTimeTest`, `PunishmentUndo*Test`, `DatabaseStartupTest`,
  `MessageHandlerIntegrationTest`, `SafeTeleportServiceTest`, `CryptoUtilsTest`. Spigot nie ma testów
  pakietów `api`, `books`, `loader`, `messages`, `platform`, `players`, `stats`, `teleport`,
  `gui.materials`, `gui.report`. Błędy tylko w Spigot U-6 i U-59 dotyczą obszarów, które w Paper mają
  testy (`PunishmentMaxTimeTest`, `TimeHandlerTest`), a w Spigot nie.
- 3 klasy są tylko w Spigot: `PlatformParityTest`, `SpigotComponentBridgeTest` oraz
  `VersionCheckerSupportTest` (w Paper ta sama nazwa jest w pakiecie `loader`).
- Zestaw źródeł `paperModern` (dialogi Paper ≥ 1.21.7, DL-01…DL-05) nie ma żadnych testów. Dotyczy
  go U-66.
- Testy działają na atrapach (Mockito, statyczne `Bukkit`) i prawdziwym SQLite. Nie ma testów z prawdziwym
  serwerem, z czasem sterowanym w testach dla Jail ani testów sieci (kilka backendów na jednej bazie).
  Ustalenia oznaczone w §5 „do potwierdzenia testem” wymagają właśnie takich testów.

### 3.3. Bazy danych poza SQLite

- `MySqlMigrationContractTest` (MySQL Connector/J na MariaDB 11.8.9): klucze Unicode, zapis cofnięcia,
  kopia MySQL → SQLite → MySQL — **zaliczony**.
- PostgreSQL i MSSQL deklarowane przez 1.x nie mają żadnego testu na żywej bazie. Testy obejmują dla nich
  tylko przepisywanie dialektu SQL bez połączenia, np. `LIMIT/OFFSET` dla MSSQL w `SyntaxDbMigrationTest`.
  Opis schematu dla wszystkich silników: [DATA-1X.md](DATA-1X.md).
- **Sonda U-70** (tymczasowy test, usunięty przed commitem): `PunisherDatabaseSchema.create` na pustej bazie
  MariaDB tworzy `punishments.uuid` i `punishmenthistory.uuid` jako `varchar(36)`. Wstawienie wiersza BANIP z
  `2001:db8::1` (11 znaków) się udaje. Z `2a01:4f8:c17:1a2b:3c4d:5e6f:7a8b:9c0d` (37 znaków) kończy się
  w obu tabelach `MysqlDataTruncation: Data too long for column 'uuid'`. U-70 jest więc potwierdzone na
  MySQL/MariaDB. PostgreSQL i MSSQL zostają z analizy kodu.

### 3.4. Bridge

`./gradlew clean buildAll --rerun-tasks` w klonie @ `4e05f3f`: 14/14 (Velocity 9, BungeeCord 5), bez
pominiętych. Klon bez zmian. Testy jednostkowe bridge nie łączą się z żywą bazą. Test start/stop/restart
z prawdziwym proxy i MySQL 8.4 działa tylko w CI repozytorium bridge (BRIDGE-ANALYSIS §0–§1). Lokalnie
go nie uruchamiano.

## 4. Ostrzeżenia buildu (stan bazowy)

Build jest zielony. Poniższe ostrzeżenia już istnieją i nie są regresją 2.0. Nowe moduły 2.0 nie powinny ich
dziedziczyć (§7 strategii: bramki jakości).

| ID | Ostrzeżenie | Źródło | Uwagi dla 2.0 |
|---|---|---|---|
| W-B1 | Gradle: `Invocation of Task.project at execution time has been deprecated` (błąd w Gradle 10, niezgodne z configuration cache) | `verifyDatabaseBundle` w root `build.gradle.kts` (`project.name` w `doLast`) | Wspólne reguły budowania (I.1) bez `Task.project` w fazie wykonania. |
| W-B2 | Gradle: `Configuration.setVisible(boolean)` przestarzałe (usunięcie w Gradle 11) | wtyczka zewnętrzna; skrypty repo nie wywołują `isVisible` | Sprawdzić przy aktualizacji wtyczek w I.1. |
| W-B3 | Kotlin: `'var maxHealth: Double' is deprecated` | `punisherx-paper` `hooks/DiscordBridge.kt:329` | Kod nie przechodzi do 2.0 w tej postaci (panel DscBridgeAPI, decyzja 25). |
| W-B4 | JVM: `Sharing is only supported for boot loader classes because bootstrap classpath has been appended` | agent Mockito (`-javaagent`) w zadaniu `test` obu edycji | Nieszkodliwe; w 2.0 rozważyć testy core bez agenta Mockito. |

## 5. Znane błędy 1.x

Pełny opis, dowody i „Wymaganie 2.0” każdego ustalenia są w dokumentach źródłowych. Poniższa tabela to indeks.

**Zasady dla 2.0:**

1. Zachowania z tej listy **nie kopiujemy**. Test 2.0 dla danego obszaru powinien sprawdzać zachowanie
   poprawne (zgodne z „Wymaganiem 2.0”), a nie zachowanie 1.x.
2. Różnica między 2.0 a 1.x w obszarze z tej listy **nie jest regresją**. Należy ją opisać w notach
   migracyjnych, jeśli administrator może ją zauważyć (np. U-1, U-2, U-18, U-41).
3. Niektóre testy 1.x utrwalają zachowanie, które 2.0 świadomie zmienia. Takich testów nie przenosimy
   dosłownie. Przykład: `PunishCommandFlagsTest` (`force and silent confirm privately…`) oczekuje, że
   `--force` pominie ochronę celu bez osobnego uprawnienia (U-8, decyzja 5 w FEATURE-CATALOG §7).
4. Ustalenia z kolumną „do potwierdzenia testem” są oparte na analizie kodu. Test 2.0 w podanym etapie
   ma najpierw odtworzyć problem na atrapie 1.x albo opisać, dlaczego go nie odtworzono.
5. Jeśli poprawka któregoś błędu pojawi się na `main`, trafia do BACKPORTS.md, a tutaj dopisujemy commit.

**Liczby:** 81 ustaleń (U-1…U-81): 2 krytyczne (U-1, U-2), 7 wysokich (U-12, U-13, U-14, U-41, U-48, U-54,
U-70), 31 średnich, 41 niskich. Obszar: obie edycje 55, tylko Paper 8, tylko Spigot 6, bridge 6, schemat 1.x 5
(w tym 2 wspólne z bridge), Spigot i Paper osobno 1. Sondą, skryptem lub narzędziem JDK potwierdzono 16 ustaleń (U-1, U-2, U-4, U-12, U-13, U-40,
U-54, U-59, U-60, U-65, U-66, U-67, U-70, U-72, U-78, U-79). Pozostałe pochodzą z analizy kodu, z czego 4 wprost
wymagają testu (U-31, U-43, U-48, U-52).

| ID | Waga | Obszar | Skrót | Potwierdzenie | Źródło |
|---|---|---|---|---|---|
| U-1 | **krytyczna (bezpieczeństwo)** | obie | `punisherx.cmd.prx` ma `default: true` — każdy gracz może `/prx reload/export/import/migrate`, `/langfix`. | sonda (P0.2) | [FC §6.3](FEATURE-CATALOG.md) |
| U-2 | **krytyczna (bezpieczeństwo)** | Paper (Spigot częściowo) | `punisherx.bypass` (ochrona przed karą) otwiera komendy sprawdzane przez `hasWithLegacy`. | sonda (P0.2) | [FC §6.3](FEATURE-CATALOG.md) |
| U-3 | średnia | obie | `punisherx.migrate` zadeklarowany, nigdzie nie sprawdzany. | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-4 | średnia | Spigot | `/clearall` wymaga dwóch węzłów (`cmd.clearall` z `plugin.yml` i `cmd.clear_all` z kodu). | sonda (P0.2) | [FC §6.3](FEATURE-CATALOG.md) |
| U-5 | średnia | Spigot | Bramki `plugin.yml` blokują graczowi podgląd własnych kar w `/check` i `/history`. | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-6 | średnia | Spigot | Brak limitów `punisherx.max.*` mimo deklaracji węzłów. | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-7 | niska | obie | `punisherx.cmd.mute` bez jawnego `default`. | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-8 | średnia | obie | Ochrona celu tylko dla graczy online; `--force` pomija ją bez uprawnienia; niejawna ochrona OP. | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-9 | niska | obie | Niespójne tryby sprawdzania uprawnień (`/setjail`, `/setunjail`, `/panel`). | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-10 | niska | Spigot | `/history`, `/banlist` bez walidacji numeru strony ≥ 1. | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-11 | niska | obie | Błędne `usage`/opisy w deskryptorach (`/setjail`, `/check`, `/banlist`). | analiza kodu | [FC §6.3](FEATURE-CATALOG.md) |
| U-12 | **wysoka** | obie | `/change-reason <id>` zmienia wpis historii o ID innej tabeli niż pokazywane użytkownikowi. | sonda (P0.2) | [FC §17](FEATURE-CATALOG.md) |
| U-13 | **wysoka** | obie | Po zmianie powodu `/unpunish` zgłasza sukces, a aktywna kara zostaje. | sonda (P0.2) | [FC §17](FEATURE-CATALOG.md) |
| U-14 | **wysoka (fail-open)** | obie | Fail-open: błąd zapytania o kary daje pustą listę — zbanowany wchodzi, wyciszony pisze. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-15 | średnia | obie | BAN przy błędzie zapisu: ban na liście platformy i dalszy przebieg jak przy sukcesie. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-16 | średnia | obie | Nieatomowe zapisy (kara + historia, BANIP wielu adresów, webhook w trakcie zapisu). | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-17 | średnia | obie | `/unban`, `/unmute`, `/unwarn`, `/unjail`, `/clearall` kasują kary bez audytu i wpływu na drabinę. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-18 | średnia | obie | Klucz `actions.mute` z domyślnej konfiguracji i wiki nigdy nie jest wykonywany (kod: `muted`). | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-19 | niska | obie | Najwyższy próg ostrzeżeń powtarza akcję przy każdym kolejnym ostrzeżeniu. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-20 | średnia | obie | `/kick` gracza offline udaje wyrzucenie (historia, ogłoszenie, akcje). | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-21 | średnia | obie | GUI ma osobną implementację kar bez limitów, flag i części powiadomień. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-22 | niska | obie | Drabina szablonu identyfikowana nazwą/tekstem powodu. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-23 | niska | obie | Zakresy notatek i zgłoszeń niespójne; nieatomowy limit zgłoszeń. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-24 | niska | obie | Parsowanie czasu: tylko `s/m/h/d`, `0s` przyjmowane, `permanent` tylko w szablonach. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-25 | niska | obie | Odczyt kar kasuje wygasłe wiersze (efekt uboczny, wyścig między serwerami). | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-26 | niska (wydajność) | obie | Zapytanie SQL o kary przy każdej wiadomości czatu i komendzie gracza. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-27 | niska | obie | `/jail` bez lokalizacji więzienia kończy się bez komunikatu. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-28 | niska (bezpieczeństwo) | obie | Akcje automatyczne wstawiają powód/nick do komend konsoli bez ucieczki. | analiza kodu | [FC §17](FEATURE-CATALOG.md) |
| U-29 | średnia (prywatność) | obie | Webhook Discord publikuje kary `--silent`; nie obejmuje KICK ani cofnięć. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-30 | średnia (bezpieczeństwo) | obie | Panel DscBridgeAPI: `nick` wstawiany do komendy konsoli bez walidacji. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-31 | średnia | obie | Dwie kopie `config.yml` w pamięci zapisywane całymi plikami (utrata zmian). | analiza kodu; do potwierdzenia testem w IV.5 | [FC §30](FEATURE-CATALOG.md) |
| U-32 | średnia | obie | „Usuń dane gracza” w GUI kasuje historię i IP bez audytu, wymaga tylko `cmd.clear_all`. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-33 | niska | obie | GUI: niespójne uprawnienia przycisków, komendy tekstowe, teksty na sztywno. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-34 | niska | obie | Martwe integracje (Vault, MiniPlaceholders, LPC) i fałszywe zgłoszenia braku pluginów. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-35 | niska (wydajność) | obie | PlaceholderAPI: synchroniczne SQL bez cache. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-36 | średnia (prywatność) | obie | Dwa kanały telemetrii z różnymi przełącznikami; dopisywanie `submitMetrics=true`. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-37 | niska | obie | Reload: pełna reinicjalizacja bazy, brak przeładowania aliasów, reakcja na reload datapacków. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-38 | niska | obie | Backup nadpisuje jeden plik `dump/backup.sql` z danymi osobowymi. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-39 | niska | Paper (API) | API 1.x: błąd bazy = pusta lista/`false`; wewnętrzne typy; artefakt = cały JAR. | analiza kodu | [FC §30](FEATURE-CATALOG.md) |
| U-40 | niska | obie | Tłumaczenia niekompletne i rozjechane między edycjami; kod `UK`/`ua`. | skrypt/narzędzie JDK (P0.2) | [FC §30](FEATURE-CATALOG.md) |
| U-41 | **wysoka (prywatność)** | obie | Pamięć IP „szyfrowana” stałym kluczem w kodzie (AES/ECB). | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-42 | średnia (prywatność) | obie | Brak retencji obserwacji IP. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-43 | średnia | obie | Każde wejście czyta i przepisuje cały zbiór rekordów IP. | analiza kodu; do potwierdzenia testem współbieżności w II.1 | [FC §36](FEATURE-CATALOG.md) |
| U-44 | średnia | obie | `deletePlayerInfo` w trybie `database` nie usuwa danych IP z bazy. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-45 | niska | obie | Odczyty IP po nicku zamiast po UUID. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-46 | średnia (bezpieczeństwo sieci) | obie | Adres gracza bez kontroli przekazywania przez proxy (BANIP adresu proxy blokuje wszystkich). | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-47 | średnia | obie | BANIP gracza obejmuje wszystkie historyczne adresy bez potwierdzenia. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-48 | **wysoka** | obie | Stan Jail w Caffeine wygasa po 1 h — `/unjail` nie widzi kary, gracz nie wraca do więzienia. | analiza kodu; do potwierdzenia testem z kontrolowanym zegarem w IV.2 | [FC §36](FEATURE-CATALOG.md) |
| U-49 | średnia | obie | Koniec Jail wykrywany tylko przy ruchu; po zwolnieniu zawsze `SURVIVAL`. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-50 | średnia | obie | Jail: teleport przed zapisem; przy błędzie zapisu gracz zostaje bez kary w bazie. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-51 | niska | obie | Brak lokalizacji więzienia: ostrzeżenie i raport błędu przy każdym wejściu gracza. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-52 | średnia | obie (sieć) | Zegar `online_time_only` bez koordynacji między serwerami. | analiza kodu; do potwierdzenia testem sieci w VI.5 | [FC §36](FEATURE-CATALOG.md) |
| U-53 | niska (UX) | obie | Nick rozpoznawany tylko z bieżących sesji lokalnych. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-54 | **wysoka (bridge)** | bridge | Bridge porównuje nieskrócony zapis IPv6 z kanonicznym — BANIP IPv6 nie działa na proxy. | skrypt/narzędzie JDK (P0.2) | [FC §36](FEATURE-CATALOG.md) |
| U-55 | średnia (bridge) | bridge | Bridge nie sprawdza domeny tożsamości (online/offline UUID). | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-56 | niska | Paper | Migracja konta pomija część magazynów; brak wspólnej transakcji. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-57 | niska (wydajność) | Paper | Paper < 1.21.7: SQL przy logowaniu na wątku głównym; synchroniczne zapisy plików. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-58 | niska | obie | GeoIP: klucz licencji w URL, baza nigdy nieaktualizowana. | analiza kodu | [FC §36](FEATURE-CATALOG.md) |
| U-59 | niska | Spigot | `TimeHandler.parseTime` bez kontroli przepełnienia `Long`. | skrypt/narzędzie JDK (P0.2) | [PSD §6](PAPER-SPIGOT-DIFF.md) |
| U-60 | niska | Spigot | Ostatnia lokalizacja gracza z `playerdata`: świat szukany po części klucza wymiaru. | skrypt/narzędzie JDK (P0.2) | [PSD §6](PAPER-SPIGOT-DIFF.md) |
| U-61 | niska | Paper | Webhook: zbędne drugie zapytanie HTTP o awatar, wynik ignorowany. | analiza kodu | [PSD §6](PAPER-SPIGOT-DIFF.md) |
| U-62 | niska (diagnostyka) | Paper | `reportError` wysyła stos tylko do FastStats, nie do logu. | analiza kodu | [PSD §6](PAPER-SPIGOT-DIFF.md) |
| U-63 | niska | Paper | `FastStatsBridge.ready()` nie łapie `LinkageError`; niezamknięte połączenia GeoIP. | analiza kodu | [PSD §6](PAPER-SPIGOT-DIFF.md) |
| U-64 | niska (martwy kod) | obie | Martwy kod (`LegacyLoginListener`, `uuidManager` w Spigot; `FoliaRunnable` w Paper). | analiza kodu | [PSD §6](PAPER-SPIGOT-DIFF.md) |
| U-65 | niska | obie | Pięć kluczy komunikatów używanych w kodzie nie istnieje w plikach języka. | sonda (P0.2) | [PSD §13](PAPER-SPIGOT-DIFF.md) |
| U-66 | średnia | Paper | Dialog zmiany powodu bez tekstów w EN i 9 innych językach. | sonda (P0.2) | [PSD §13](PAPER-SPIGOT-DIFF.md) |
| U-67 | niska | obie | Martwe i niespójne teksty w plikach języka. | skrypt/narzędzie JDK (P0.2) | [PSD §13](PAPER-SPIGOT-DIFF.md) |
| U-68 | niska | obie | Ukryte opcje konfiguracji poza szablonem i walidacją. | analiza kodu | [PSD §13](PAPER-SPIGOT-DIFF.md) |
| U-69 | niska | Spigot / Paper | `plugin.yml` poza walidacją katalogu uprawnień; pola spoza schematu w `paper-plugin.yml`. | analiza kodu | [PSD §13](PAPER-SPIGOT-DIFF.md) |
| U-70 | **wysoka (1.x, schemat)** | schemat 1.x | `uuid VARCHAR(36)` nie mieści IPv6 bez grup zerowych — BANIP takiego adresu kończy się błędem na MySQL/MariaDB. | sonda na MariaDB 11.8 (P0.3a, §3.3) | [BA §8](BRIDGE-ANALYSIS.md) |
| U-71 | średnia (wydajność) | schemat 1.x + bridge | Brak indeksów w `punishments` — pełne skany przy egzekwowaniu. | analiza kodu | [BA §8](BRIDGE-ANALYSIS.md) |
| U-72 | średnia (sieć) | bridge | Porównanie czasu backendu z zegarem proxy (rozjazd zegarów). | sonda (P0.2) | [BA §8](BRIDGE-ANALYSIS.md) |
| U-73 | niska | bridge | Rozjazdy implementacji Velocity i BungeeCord. | analiza kodu | [BA §8](BRIDGE-ANALYSIS.md) |
| U-74 | średnia (polityka awarii) | obie + bridge | Różne skutki tej samej awarii bazy (proxy rozłącza, backend wpuszcza). | analiza kodu | [BA §8](BRIDGE-ANALYSIS.md) |
| U-75 | niska | bridge | Komunikaty proxy tylko po angielsku, surowy typ kary. | analiza kodu | [BA §8](BRIDGE-ANALYSIS.md) |
| U-76 | niska | obie | Martwe pozostałości `bridge_events` w 1.x. | analiza kodu | [BA §8](BRIDGE-ANALYSIS.md) |
| U-77 | średnia (zakres) | bridge | Bridge tylko z MySQL/MariaDB; inne silniki bez egzekwowania na proxy. | analiza kodu | [BA §8](BRIDGE-ANALYSIS.md) |
| U-78 | niska | schemat 1.x | Typy kolumn z wersji, która utworzyła tabelę, zostają: bazy z ≤ 1.4 mają `start`/`endTime` tekstowe; SQLite porównuje je tekstowo. | sonda (P0.3b) na SQLite i MariaDB; PostgreSQL do potwierdzenia | [D1X §10](DATA-1X.md) |
| U-79 | średnia | obie | `reports.filedAt` w SQLite zapisany w UTC, czytany jako czas lokalny (przesunięcie o strefę). | sonda (P0.3b) | [D1X §10](DATA-1X.md) |
| U-80 | niska | schemat 1.x | Brak kluczy obcych, niespójne typy ID (`INT`/`BIGINT`), możliwe osierocone wiersze. | DDL (P0.3b) | [D1X §10](DATA-1X.md) |
| U-81 | niska | schemat 1.x | W 1.5–1.8 ID dla SQL Server w składni MySQL — instalacje MSSQL prawdopodobnie dopiero od 1.9. | analiza kodu; do potwierdzenia | [D1X §10](DATA-1X.md) |

Skróty źródeł: FC — [FEATURE-CATALOG.md](FEATURE-CATALOG.md), PSD — [PAPER-SPIGOT-DIFF.md](PAPER-SPIGOT-DIFF.md),
BA — [BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md), D1X — [DATA-1X.md](DATA-1X.md). „Sonda (P0.2)” oznacza tymczasowy test uruchomiony na kodzie 1.x
i usunięty przed commitem (opis w dokumencie źródłowym).

### 5.1. Zgłoszone właścicielowi jako kandydaci do poprawki w 1.x

Zgłoszone w komentarzach PR #112 podczas P0.2 (agent nie zmienia `main` ani repozytorium bridge):
U-1, U-2 (krytyczne), U-12, U-13, U-14, U-18; U-29, U-30, U-31, U-32, U-36; U-41, U-43, U-44, U-48, U-54;
U-59; U-65, U-66; U-70. Stan 2026-12-10: `origin/main` = `ea0d966`, brak nowych commitów i otwartych PR-ów
do `main` (BACKPORTS.md). Żadne ustalenie nie zostało jeszcze poprawione w 1.x.

## 6. Pomiary bazowe

Planowane w P0.3c: czas startu oraz koszt obsługi czatu i logowania przy aktywnych karach, z opisem metody.
Zakres już znany z analizy: U-26 (SQL na każdą wiadomość czatu i komendę), U-35 (PlaceholderAPI), U-43
(pamięć IP przy wejściu), U-57 (Paper < 1.21.7: SQL przy logowaniu na wątku głównym), U-71 (brak indeksów)
oraz `OnlinePunishmentWatcher` (2 zapytania na gracza co 20 ticków).
