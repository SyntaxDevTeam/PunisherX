# PunisherX 2.0 — stan bazowy 1.x

Stan bazowy PunisherX 1.x, do którego porównujemy przebudowę 2.0 (§5 P0.3 strategii). Zawiera wyniki
testów obu edycji i PunisherX-Proxy-Bridge oraz listę znanych błędów 1.x. Na tej podstawie:

- nie przenosimy do 2.0 błędów 1.x (każdy z §5 ma w źródłowym dokumencie „Wymaganie 2.0”),
- nie uznajemy za regresję 2.0 zachowania, które w 1.x było już błędne lub którego 1.x nie testował,
- liczby z §3 są punktem odniesienia przy ocenie pokrycia kontraktami 2.0 (§7 strategii).

| Część | Zakres | Zadanie | Stan |
|---|---|---|---|
| §1–§5 | Punkt odniesienia, wyniki testów, ostrzeżenia buildu, znane błędy | P0.3a | gotowa |
| §6 | Pomiary bazowe (start, pamięć, koszt czatu, komend i logowania, pamięć IP) | P0.3c | gotowa |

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
| W-B1 | Gradle: `Invocation of Task.project at execution time has been deprecated` (błąd w Gradle 10, niezgodne z configuration cache) | `verifyDatabaseBundle` w root `build.gradle.kts` (`project.name` w `doLast`) | Wspólne reguły budowania (I.1) bez `Task.project` w fazie wykonania. **Usunięte w I.1:** nazwa projektu, platforma i wersja Kotlin są przechwytywane w fazie konfiguracji. |
| W-B2 | Gradle: `Configuration.setVisible(boolean)` przestarzałe (usunięcie w Gradle 11) | wtyczka zewnętrzna; skrypty repo nie wywołują `isVisible` | Sprawdzić przy aktualizacji wtyczek w I.1. **Źródło ustalone w I.1** (`-Dorg.gradle.deprecation.trace=true`): Dokka 2.3.0 (`org.jetbrains.dokka.gradle.internal.GradleUtilsKt.declarable`), stosowana tylko w modułach 1.x. Moduły wspólne 2.0 jej nie używają; wersję Dokki ocenić przy publikacji API (III.6, VII.5). |
| W-B3 | Kotlin: `'var maxHealth: Double' is deprecated` | `punisherx-paper` `hooks/DiscordBridge.kt:329` | Kod nie przechodzi do 2.0 w tej postaci (panel DscBridgeAPI, decyzja 25). |
| W-B4 | JVM: `Sharing is only supported for boot loader classes because bootstrap classpath has been appended` | agent Mockito (`-javaagent`) w zadaniu `test` obu edycji | Nieszkodliwe; w 2.0 rozważyć testy core bez agenta Mockito. |
| W-B5 | Gradle: `Project with path ':punisherx-paper' could not be found in project ':punisherx-spigot'` (build nie startuje) | `-Ppunisherx.build.modules=spigot`: `processResources` Spigota bierze zasoby z `:punisherx-paper:generatePermissionCatalog`. Wykryte w I.1; dotyczy też 1.x (`main`). | Moduł platformy 2.0 nie może zależeć od innego modułu platformy. Wspólny katalog uprawnień trafia do warstwy wspólnej (IV.5). Domyślny build (`all`) działa. |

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

**Liczby:** 83 ustalenia (U-1…U-83): 2 krytyczne (U-1, U-2), 7 wysokich (U-12, U-13, U-14, U-41, U-48, U-54,
U-70), 32 średnie, 42 niskie. Obszar: obie edycje 57, tylko Paper 8, tylko Spigot 6, bridge 6, schemat 1.x 5
(w tym 2 wspólne z bridge), Spigot i Paper osobno 1. Sondą, skryptem lub narzędziem JDK potwierdzono 16 ustaleń (U-1, U-2, U-4, U-12, U-13, U-40,
U-54, U-59, U-60, U-65, U-66, U-67, U-70, U-72, U-78, U-79), a pomiarem z §6 kolejne 4 (U-43, U-71, U-82, U-83).
Pozostałe pochodzą z analizy kodu, z czego 4 wprost wymagają testu (U-31, U-43 – współbieżność, U-48, U-52).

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
| U-26 | niska (wydajność) | obie | Zapytanie SQL o kary przy każdej wiadomości czatu i komendzie gracza. | analiza kodu; koszt zmierzony (P0.3c, §6.3) | [FC §17](FEATURE-CATALOG.md) |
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
| U-43 | średnia | obie | Każde wejście czyta i przepisuje cały zbiór rekordów IP. | pomiar (P0.3c, §6.4): koszt liniowy, 50 000 rekordów → ~0,24 s/wejście; współbieżność do potwierdzenia testem w II.1 | [FC §36](FEATURE-CATALOG.md) |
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
| U-71 | średnia (wydajność) | schemat 1.x + bridge | Brak indeksów w `punishments` — pełne skany przy egzekwowaniu. | pomiar (P0.3c, §6.3): koszt liniowy względem liczby wierszy; z indeksem stały | [BA §8](BRIDGE-ANALYSIS.md) |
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
| U-82 | niska (start, dostępność) | obie (zmierzone na Paper) | Biblioteki `-SNAPSHOT` (`syntaxcore`, `syntaxdb-core`, `messageHandler-*`) z repozytoriów snapshotów: każdy start odpytuje 6 repozytoriów (18 żądań `maven-metadata.xml` na Paper) mimo lokalnej kopii, +1,7 s i zależność startu od sieci. | pomiar (P0.3c, §6.2); start bez sieci nie badany | [§6.2](#62-start-zamknięcie-i-pamięć-paper-263) — wymaganie 2.0: wydanie zależy tylko od niezmiennych wersji bibliotek, start z pełną lokalną kopią bez sieci (I.6, KF-07) |
| U-83 | średnia (wydajność) | obie | `OnlinePunishmentWatcher`: cykl co 20 ticków z 2 zapytaniami na gracza online, bez cache i indeksu. Przy 50 graczach cykl trwa 0,4 s (MariaDB, 10 000 kar) do 3,65 s (100 000), czyli dłużej niż okres. Na Folii działa na wątku regionu globalnego. | pomiar (P0.3c, §6.3) | [§6.3](#63-koszt-czatu-komend-i-logowania-część-bazodanowa), [BA §5](BRIDGE-ANALYSIS.md) — wymaganie 2.0: uzgadnianie sesji z cache core, bez SQL na gracza na cykl (decyzja 57) |

Skróty źródeł: FC — [FEATURE-CATALOG.md](FEATURE-CATALOG.md), PSD — [PAPER-SPIGOT-DIFF.md](PAPER-SPIGOT-DIFF.md),
BA — [BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md), D1X — [DATA-1X.md](DATA-1X.md). „Sonda (P0.2)” oznacza tymczasowy test uruchomiony na kodzie 1.x
i usunięty przed commitem (opis w dokumencie źródłowym).

### 5.1. Zgłoszone właścicielowi jako kandydaci do poprawki w 1.x

Zgłoszone w komentarzach PR #112 podczas P0.2 (agent nie zmienia `main` ani repozytorium bridge):
U-1, U-2 (krytyczne), U-12, U-13, U-14, U-18; U-29, U-30, U-31, U-32, U-36; U-41, U-43, U-44, U-48, U-54;
U-59; U-65, U-66; U-70. Stan 2026-12-10: `origin/main` = `ea0d966`, brak nowych commitów i otwartych PR-ów
do `main` (BACKPORTS.md). Żadne ustalenie nie zostało jeszcze poprawione w 1.x.

## 6. Pomiary bazowe

Pomiary z P0.3c: czas startu i zamknięcia, pamięć, koszt obsługi czatu, komend i logowania przy aktywnych
karach, koszt zapytań bazy i zapisu pamięci IP przy wejściu. To **punkt odniesienia, nie cele**. Strategia
(§5 P0.3) każe uzgodnić minimalny poziom i margines regresji dopiero po danych bazowych. Zasadę porównania
proponuje §6.6; zatwierdzona w P0.4 jako [DECISIONS.md](DECISIONS.md) B-05.

Liczby zależą od maszyny (§1: 8 vCPU, 22 GB RAM, dysk sieciowy VM w chmurze). Porównywać wolno tylko
pomiary 1.x i 2.0 wykonane tą samą metodą na tej samej maszynie. Kod 1.x do ponownego pomiaru: `ea0d966`
plus `tools/baseline/startup.py` i `BaselineLookupCostTest` z tej gałęzi.

### 6.1. Metoda

**Start i zamknięcie** (`tools/baseline/startup.py`, poza CI):

- Paper 26.3 build 273 (STABLE, SHA-256 sprawdzony z Fill v3), Corretto 25.0.4, `-Xms2G -Xmx2G`, świat
  płaski, `view-distance=2`, serwer tylko na 127.0.0.1, `online-mode=true`, bez graczy.
- Dwa scenariusze w osobnych katalogach: sam serwer (`server-only`) oraz serwer z
  `PunisherX-Paper-2.0.0-DEV.jar` (kod 1.x, P0.1b). Konfiguracja pluginu domyślna (SQLite, plik `cache`,
  domyślny `geoDatabase.licenseKey`).
- Przed scenariuszami jeden rozruch przygotowawczy wypełnia pamięć podręczną Paper (pobranie i łatanie
  serwera vanilla). Jest ona kopiowana do obu katalogów. Start „zimny” obejmuje więc tylko generowanie
  świata oraz pierwsze uruchomienie pluginu: pobranie bibliotek, utworzenie konfiguracji i bazy.
- Każdy scenariusz: 1 start zimny + 5 ciepłych w tym samym katalogu. Mediana, min i max z ciepłych.
- Znaczniki czasu z log4j z milisekundami (własny `log4j2-baseline.xml`). Mierzone wielkości:
  - `Done (X s)` raportowane przez serwer i czas od uruchomienia procesu do tej linii,
  - faza „Initializing plugins… → Initialized N plugins”, w której Paper rozwiązuje biblioteki pluginu,
  - okno włączenia: od `Enabling PunisherX` do następnej linii serwera (`net.minecraft.*`, `spark`).
    W scenariuszu bez pluginu ten sam odcinek liczony jest od `Done preparing level`,
  - okno wyłączenia (`Disabling PunisherX` → następna linia serwera) i czas od `stop` do końca procesu.
- Pamięć: 5 s po `Done` `jcmd GC.run`, potem `GC.heap_info` (zajęta sterta) oraz `PerfCounter.print`
  (metaspace, liczba wczytanych klas).
- W logach obu scenariuszy nie było wyjątków ani błędów ładowania klas (filtr jak w `tools/ci/smoke.py`).

**Koszt zapytań** (`punisherx-paper/src/test/.../databases/BaselineLookupCostTest.kt`):

- Test uruchamiany ręcznie, domyślnie pomijany (`PUNISHERX_BASELINE_BENCH`). Mikrobenchmark w JUnit, nie JMH:
  `System.nanoTime` wokół wywołania, rozgrzewka do 200 wywołań (najwyżej 1/4 budżetu), potem do 2000 próbek
  lub 5 s, ale co najmniej 30 próbek. JVM testów: Corretto 21.0.12.
- Mierzone są **te metody `DatabaseHandler`, które handlery 1.x wywołują przy każdym zdarzeniu, bez cache**:
  - czat (`PunishmentChecker.onPlayerChat`) i komenda (`onPlayerCommand`): `getPunishments(uuid)`,
  - logowanie (`ModernLoginListener`, `LegacyLoginListener`) i każdy gracz online w cyklu
    `OnlinePunishmentWatcher`: `getPunishments(uuid)` + `getPunishmentsByIP(ip)`.

  Budowanie komunikatów i wysyłka do gracza nie są mierzone. Ten koszt występuje tylko u ukaranych i nie
  zależy od bazy.
- Dane syntetyczne: N = 1 000 / 10 000 / 100 000 aktywnych kar **innych** graczy w `punishments`
  (BAN, MUTE, WARN, JAIL, BANIP po równo; 1/3 bez końca). Do tego cele pomiaru: gracz bez kar, z aktywnym
  MUTE, z aktywnym BAN, aktywny BANIP. Schemat 1.x z `PunisherDatabaseSchema.create`, czyli tylko klucz
  główny (U-71). Każdy rozmiar zmierzono też **próbnie z indeksem `punishments(uuid)`**, żeby oddzielić koszt
  braku indeksu od reszty. Indeks istniał tylko w bazie testowej.
- Silniki: SQLite (plik, pula SyntaxDB/HikariCP jak w pluginie) oraz MariaDB 11.8.9 przez sterownik MySQL
  (jednorazowa instancja na 127.0.0.1 jak w §3.3, pusta baza `p03c`, usunięta po pomiarze).
- Pamięć IP: `PlayerIPManager.handlePlayerJoin` powracającego gracza (ten sam UUID i IP) przy 1 000 /
  10 000 / 50 000 rekordów. `playerCache.storage` = `file` (domyślnie) i `database` (SQLite). Zadanie
  asynchroniczne wykonywane w miejscu, GeoIP bez klucza, więc bez sieci.

Odtworzenie:

```bash
./gradlew :punisherx-paper:shadowJar --console=plain
python3 tools/baseline/startup.py --jar punisherx-paper/build/libs/PunisherX-Paper-2.0.0-DEV.jar \
  --paper 26.3 --java <JDK 25>/bin/java --runs 5 --work /tmp/p03c-startup

PUNISHERX_BASELINE_BENCH=1 PUNISHERX_TEST_MYSQL_URL='jdbc:mysql://127.0.0.1:<port>/<pusta_baza>' \
  ./gradlew :punisherx-paper:test --tests '*BaselineLookupCostTest*' --rerun --console=plain
# wynik: punisherx-paper/build/reports/baseline/lookup-cost.md (=db / =ip uruchamia jedną część)
```

Surowe wyniki: [baseline/startup-paper-26.3-2026-12-10.json](baseline/startup-paper-26.3-2026-12-10.json)
i [baseline/lookup-cost-2026-12-10.md](baseline/lookup-cost-2026-12-10.md) (96 wierszy zapytań i 6 wierszy pamięci IP).

### 6.2. Start, zamknięcie i pamięć (Paper 26.3)

| Wielkość (ciepły start, mediana z 5; zakres) | Sam serwer | Z PunisherX | Różnica |
|---|---:|---:|---:|
| `Done (X s)` raportowane przez serwer | 10,96 s (10,90–11,64) | 13,54 s (13,26–16,33) | **+2,58 s** |
| Od uruchomienia procesu do `Done` | 12,18 s | 14,77 s | +2,58 s |
| Faza rozwiązywania bibliotek pluginów | 310 ms | 2 004 ms (1 896–2 296) | +1,69 s |
| Okno włączenia (od gotowości świata do następnej linii serwera) | 145 ms | 929 ms (862–948) | +0,78 s |
| Okno wyłączenia pluginu | — | 223 ms (197–286) | — |
| Od `stop` do końca procesu | 0,43 s | 0,67 s | +0,24 s |
| Sterta zajęta po pełnym GC | 235,7 MiB | 243,2 MiB | +7,5 MiB |
| Metaspace | 125,7 MiB | 139,9 MiB | +14,2 MiB |
| Wczytane klasy | 27 452 | 29 937 | +2 485 |

| Start zimny (1 próba) | Sam serwer | Z PunisherX | Różnica |
|---|---:|---:|---:|
| `Done (X s)` | 12,74 s | 18,50 s | +5,76 s |
| Faza rozwiązywania bibliotek | 316 ms | 6 029 ms (128 linii `MavenLibraryResolver`, pobieranie JAR-ów) | +5,7 s |
| Okno wyłączenia pluginu | — | 12 ms | — |

Obserwacje:

- **Ciepły start z PunisherX wysyła 18 żądań sieciowych.** To `maven-metadata.xml` dla
  `syntaxdb-core`, `messageHandler-paper` i `syntaxcore` (wersje `-SNAPSHOT`), każde do 6 repozytoriów.
  Dzieje się tak mimo pełnej lokalnej kopii bibliotek. Ta faza odpowiada za ~2/3 narzutu startu. Jej czas
  zależy od sieci i dostępności zewnętrznych repozytoriów. W poprzedniej, przerwanej serii tą samą metodą
  narzut wyniósł +1,44 s (11,71 → 13,16 s), a start zimny +9,4 s. Wyniki startu z pluginem mają więc rozrzut
  sieciowy rzędu sekund → **U-82**.
- Okno włączenia (~0,8 s ponad serwer) obejmuje wczytanie konfiguracji, start puli SQLite, schemat i realm
  tożsamości, języki, role, integracje i sprawdzenie aktualizacji („No updates found.” przed `Done`, czyli
  przed gotowością serwera).
- Po `Done`, asynchronicznie: przy domyślnym `geoDatabase.licenseKey` próba pobrania GeoLite2 kończy się
  `Unauthorized access` (zgodnie z U-58), a baner startowy pojawia się ~4 s po `Done`.
- Ciepłe wyłączenie trwa ~220 ms, zimne 12 ms. Odstęp wypada między `Disabling PunisherX` a zamknięciem puli.
  Przyczyny nie badano. Do sprawdzenia przy zadaniu cyklu życia (I.6) razem z „brakiem wycieków zadań” (§7).
- Nie mierzono: Spigot (BuildTools), Folia, Paper 1.20.6/1.21.x na Java 21, start bez dostępu do sieci.
  Skrypt obsługuje tylko Paper z Fill v3. Te komórki uzupełnić przy smoke testach I.7/IV.

### 6.3. Koszt czatu, komend i logowania (część bazodanowa)

Mediana w µs (pełne p95/p99 i średnie: plik surowy). „bez” = schemat 1.x, „+idx” = próba z indeksem `uuid`.

| Operacja (wywołania SQL) | Silnik | 1 000 bez | 10 000 bez | 100 000 bez | 100 000 +idx |
|---|---|---:|---:|---:|---:|
| Czat/komenda, gracz bez kar (1) | SQLite | 249 | 734 | 10 104 | 67 |
| | MariaDB | 878 | 3 910 | 34 758 | 198 |
| Czat, gracz z aktywnym MUTE (1) | SQLite | 264 | 750 | 10 541 | 87 |
| | MariaDB | 718 | 3 928 | 35 986 | 237 |
| Czat, wygasły MUTE — odczyt kasuje wiersz (1 + DELETE) | SQLite | 370 | 1 244 | 10 768 | 225 |
| | MariaDB | 1 027 | 3 987 | 35 758 | 530 |
| Logowanie, gracz bez kar (2) | SQLite | 323 | 1 609 | 20 514 | 125 |
| | MariaDB | 1 241 | 7 356 | 69 337 | 470 |
| Logowanie, aktywny BAN (2) | SQLite | 321 | 1 561 | 24 210 | 175 |
| | MariaDB | 1 245 | 7 761 | 74 747 | 385 |
| Cykl `OnlinePunishmentWatcher`, 50 graczy online (100) | SQLite | 14 137 | 76 343 | 1 054 939 | 7 031 |
| | MariaDB | 61 554 | 399 596 | 3 650 821 | 19 995 |
| Czat, 8 wątków jednocześnie — czas jednego wywołania | SQLite | 1 575 | 7 173 | 91 134 | 829 |
| | MariaDB | 979 | 4 072 | 36 488 | 319 |

Wnioski z pomiaru:

- **Koszt każdej kontroli rośnie liniowo z liczbą wszystkich aktywnych kar w tabeli, nie kar danego gracza.**
  Przy 10× więcej wierszy jest ~10× drożej (pełny skan, U-71 — teraz potwierdzone pomiarem). Z indeksem
  koszt nie zależy od rozmiaru: ~0,07–0,1 ms SQLite i ~0,2 ms MariaDB na zapytanie.
- Gdzie ten koszt trafia w 1.x (z analizy kodu): `AsyncChatEvent` jest asynchroniczny, więc opóźnia
  wiadomość, ale nie tick. `PlayerCommandPreprocessEvent` gracza i `PlayerLoginEvent` (Paper < 1.21.7, U-57)
  działają na wątku głównym (na Folii na wątku regionu). Przy 100 000 wierszy to 10–35 ms na komendę
  i 20–70 ms na logowanie, wobec budżetu ticku 50 ms (U-26, U-57).
- **Cykl `OnlinePunishmentWatcher` przekracza swój okres.** Domyślny okres to 20 ticków ≈ 1 s. Cykl dla
  50 graczy trwa 0,40 s (MariaDB, 10 000 wierszy), 1,05 s (SQLite, 100 000) i 3,65 s (MariaDB, 100 000).
  Z analizy kodu: na Paperze cykl działa asynchronicznie, ale `checkOnlinePlayers` jest `@Synchronized`.
  Harmonogram uruchamia kolejne cykle co okres, więc czekają one na monitor i zajmują wątki puli
  asynchronicznej. Na Folii cykl działa na wątku regionu globalnego
  ([BRIDGE-ANALYSIS §5](BRIDGE-ANALYSIS.md)). Koszt rośnie z iloczynem liczby graczy
  i wierszy → **U-83**.
- SQLite szereguje równoległe wywołania: przy 8 wątkach jedno wywołanie trwa ~6–9× dłużej niż pojedyncze.
  MariaDB skaluje się lepiej.
- „Wygasła kara” kosztuje dodatkowo DELETE w ścieżce odczytu (1.x kasuje przy odczycie, [DATA-1X MR-03](DATA-1X.md)).
  Z indeksem to więcej niż sam odczyt (MariaDB 0,53 vs 0,2 ms).
- Obciążenie bazy w 1.x = liczba zdarzeń × liczba zapytań na zdarzenie z tabeli (1 na czat/komendę,
  2 na logowanie, 2 na gracza na sekundę przez strażnika), bo żadna ścieżka nie korzysta z cache.

### 6.4. Pamięć IP przy wejściu gracza (U-43)

Mediana w ms na jedno wejście (zadanie asynchroniczne, `@Synchronized` — wejścia są szeregowane).

| `playerCache.storage` | 1 000 rekordów | 10 000 | 50 000 |
|---|---:|---:|---:|
| `file` (domyślnie) | 5,6 | 45,1 | 237,1 |
| `database` (SQLite) | 8,7 | 67,7 | 374,6 |

Koszt rośnie liniowo z liczbą rekordów. Każde wejście odszyfrowuje cały zbiór, a powracający gracz
przepisuje go w całości. Rekordów nie usuwa żadna retencja: jeden na parę (UUID, IP). Przy 50 000 rekordów
masowy powrót 100 graczy po restarcie to ~24 s kolejki zapisu (szacunek z mediany). U-43 przechodzi
z „analizy kodu” na „pomiar”; test współbieżności zostaje w II.1.

### 6.5. Czego nie zmierzono i dlaczego

- Pełnych handlerów z obiektami serwera (komunikaty, kick, teleport Jail) — bez serwera z graczami. Część
  bazodanowa dominuje i jako jedyna zależy od danych.
- PlaceholderAPI (U-35) — wymaga serwera z PAPI i graczem. Zapytania są tego samego rodzaju co w §6.3.
- PostgreSQL i SQL Server — brak lokalnych instancji (§1, §3.3).
- Opóźnienia sieciowe do zdalnej bazy: MariaDB była lokalna, więc liczby to dolna granica dla bazy w sieci.
- Ruch rzeczywisty i dane produkcyjne: P0.3d jest zablokowane. Rozkład danych jest syntetyczny.

### 6.6. Proponowana zasada porównania 2.0 z 1.x (zatwierdzona: DECISIONS.md B-05)

- Te same skrypty i scenariusze (§6.1) uruchamiane dla 1.x (`ea0d966`) i 2.0 na tej samej maszynie, w jednej sesji.
- Bez progów absolutnych. Regresją jest wynik 2.0 gorszy od 1.x w tym samym scenariuszu ponad rozrzut
  pomiaru, czyli poza zakresem min–max 1.x. Dla startu z pluginem porównywać fazę włączenia i pamięć,
  nie fazę bibliotek, dopóki zależy ona od sieci (U-82).
- Ścieżki gorące 2.0 (czat, komenda, logowanie, uzgadnianie sesji) nie mogą zależeć liniowo od liczby
  wszystkich kar w tabeli. Sprawdza to ten sam test na 1 000 i 100 000 wierszy (wymóg z U-71, U-83).
