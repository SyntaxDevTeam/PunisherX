# PunisherX 2.0 — katalog funkcji 1.x

Katalog zachowań PunisherX 1.x, z którego korzysta przebudowa 2.0 (§5 P0.2 strategii). Każda pozycja
wskazuje stan w edycji Paper, Spigot i w PunisherX-Proxy-Bridge, istniejące testy, różnice oraz
**decyzję docelową** dla 2.0.

| Część | Zakres | Zadanie | Stan |
|---|---|---|---|
| 1 | Komendy, aliasy, uprawnienia, flagi | P0.2a | **ten dokument — gotowe** |
| 2 | Kary, szablony `/punish`, eskalacja, undo, mark, antycheat, notatki, raporty | P0.2b | planowane |
| 3 | GUI, książki, dialogi Paper, integracje, konfiguracje, języki, backup, reload, metryki, API | P0.2c | planowane |
| 4 | Tożsamość, ograniczenia IP, Jail | P0.2d | planowane |

## 0. Punkt odniesienia, źródła i legenda

- Kod: drzewo `rework/2.0` = `main` @ `ea0d966` (kod pluginów nie był zmieniany na gałęziach 2.0 do chwili
  sporządzenia katalogu). Bridge: `SyntaxDevTeam/PunisherX-Proxy-Bridge` @ `4e05f3f` (odczyt).
- Źródła: `punisherx-paper/src/main/resources/paper-plugin.yml`, `punisherx-spigot/src/main/resources/plugin.yml`,
  `commands/CommandManager.kt` obu edycji, wszystkie klasy w `commands/`, `permissions/PermissionChecker.kt`,
  `config.yml` (`aliases`), `lang/messages_en.yml` (klucze `usage`), `punisherx-paper/src/main/catalog/permission-catalog.yml`,
  `docs/permission-catalog.md`, wiki (`docs/WIKI/PL/COMMANDS.md`, `PERMISSIONS.md`), testy w `punisherx-*/src/test`
  i wspólne `tests/server/kotlin` (kompilowane do testów obu modułów, `build.gradle.kts`).
- Zachowanie uprawnień w punktach U-1…U-3 potwierdzono jednorazowym testem sondującym z atrapą gracza, której
  `hasPermission` zwraca wartości `default` z deskryptora (wzorzec jak w `PunishmentReadPermissionsTest`).
  Sondy nie dodano do repozytorium — właściwe testy regresji powstaną razem z kodem 2.0 (II.2, III.5).

**Decyzja docelowa** (zgodnie z §5 P0.2):

| Decyzja | Znaczenie |
|---|---|
| **zachować** | 2.0 zachowuje zachowanie użytkowe (składnię, semantykę); implementacja i tak przechodzi przez core. |
| **poprawić** | Funkcja zostaje, ale 1.x ma błąd lub niespójność, której 2.0 **nie** kopiuje (opis w kolumnie „Różnice” lub w §6). |
| **przenieść** | Funkcja zostaje, ale w innym miejscu (inna komenda, narzędzie migracji, warstwa). |
| **wycofać** | 2.0 świadomie usuwa funkcję; wymagany wpis migracyjny w `COMMANDS.md` (III.5) i dokumentacji (VII.4). |

Decyzje zatwierdza agent (delegacja właściciela 2026-12-09); decyzje o charakterze architektonicznym trafiają
dodatkowo do `DECISIONS.md` (P0.4) z uzasadnieniem i alternatywami. Kolumna „Proxy 2.0” wynika z §4.3 strategii:
**tak** — komenda rejestrowana w samodzielnym proxy, **nie** — komenda świata/GUI, w proxy nierejestrowana.

Oznaczenia testów: `K` — wspólny kontrakt `tests/server/kotlin/.../SyntaxDbCommandContract.kt` (42 testy, uruchamiany
w obu modułach przez `SyntaxDbCommandIntegrationTest`), `P`/`S` — testy tylko w module Paper/Spigot.

## 1. Mechanizmy rejestracji komend

| Platforma | Jak rejestruje | Konsekwencje |
|---|---|---|
| Paper | `CommandManager` w zdarzeniu `LifecycleEvents.COMMANDS`; 26 komend jako `BasicCommand` (bez `permission()`), `/punish` i `/unpunish` jako drzewa Brigadier z `requires(...)`. Aliasy z sekcji `aliases` w `config.yml` (rejestrowane jako osobne komendy). | Sekcja `commands:` w `paper-plugin.yml` **nie jest używana przez serwer** (pluginy Paper nie rejestrują komend z deskryptora) — jest tylko metadanymi i różni się od faktycznej rejestracji (brak `cache`, `prx`, `unmark`). Bramka uprawnień wyłącznie w kodzie komend. Komendy BasicCommand są widoczne w podpowiedziach dla wszystkich. |
| Spigot | `plugin.yml` (`commands:` z `permission` i `aliases`) + `SpigotCommandAdapter` udający paperowe `BasicCommand`/`CommandSourceStack` (`SpigotCommand.kt`). | **Dwie bramki**: uprawnienie komendy z `plugin.yml` (sprawdza serwer) **i** sprawdzenie w kodzie. Gdy węzły się różnią, potrzebne są oba (§6 U-4, U-5). Aliasy na sztywno w `plugin.yml`; sekcja `aliases` w `config.yml` jest ignorowana. |
| Bridge | Brak komend i brak uprawnień (`bungee.yml`, Velocity `@Plugin`). Kanał `punisherx:bridge` nie przyjmuje poleceń kar. | Bridge nie ma odpowiedników żadnej pozycji z §2–§5; egzekwuje tylko bany z bazy. Nie respektuje węzłów `punisherx.bypass.*` (brak dostępu do uprawnień backendu). |

Decyzja (rejestracja): **poprawić** — w 2.0 jedna definicja komend w warstwie wspólnej (nazwa, argumenty, uprawnienie,
dostępność na platformie), z której adaptery generują: na Paper natywne drzewo Brigadier z `requires` dla każdej
komendy (§2.2 strategii), na Spigot rejestrację z jednym węzłem uprawnienia, na proxy rejestrację tylko komend
dostępnych na proxy. Deskryptor nie może opisywać innego zestawu komend niż faktycznie rejestrowany (test w III.5).

## 2. Komendy

Składnia według kodu (`<…>` wymagane, `(…)` opcjonalne). „Węzeł w kodzie” to klucz `PermissionChecker` sprawdzany
w komendzie; „Węzeł Spigot” to `permission` z `plugin.yml`, jeśli różny. Flagi opisuje §4.

| ID | Komenda | Składnia 1.x | Węzeł w kodzie (Spigot, jeśli inny) | Paper | Spigot | Bridge | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|---|---|
| C-01 | `/ban` | `<gracz> (czas) <powód> [--force] [--silent] [--mark[=nazwa]]` | `punisherx.cmd.ban` | tak | tak | — (egzekwuje bany z bazy) | K (trwały/permanentny ban, marki, błąd zapisu), P `UnconfirmedIdentityCommandTest`, P+S `SilentConfirmationTest` | Spigot nie ma limitów `punisherx.max.*` (U-6). Ochrona celu tylko dla graczy online (U-8). | zachować; poprawić U-6, U-8 | tak |
| C-02 | `/banip` | `<ip\|gracz\|uuid> (czas) <powód> [flagi kar]` | `punisherx.cmd.banip` | tak | tak | — (egzekwuje bany IP z bazy) | P `BanIpCommandTest` (5), K (zapis wszystkich IP, błąd zapisu), `IpVisibilityTest` | Spigot bez limitów czasu (U-6). Rozszerzanie na powiązane konta bez potwierdzenia — temat II.6. | zachować; poprawić U-6 | tak |
| C-03 | `/unban` | `<ip\|gracz\|uuid> [--silent]` | `punisherx.cmd.unban` | tak | tak | — | K (gracz, pojedynczy IP, prywatność IP), P `RemovalCommandSilentTest` | Odbanowanie po nazwie zdejmuje też bany powiązanych IP — semantyka do potwierdzenia w II.7. | zachować | tak |
| C-04 | `/mute` | `<gracz> (czas) <powód> [flagi kar]` | `punisherx.cmd.mute` | tak | tak | — | K (czasowy/permanentny, błąd zapisu, marki) | Węzeł bez `default` w deskryptorach (U-7). Spigot bez limitów (U-6). | zachować; poprawić U-6, U-7 | warunkowo (§4.3) |
| C-05 | `/unmute` | `<gracz> [--silent]` | `punisherx.cmd.unmute` | tak | tak | — | K, P `RemovalCommandSilentTest` | — | zachować | warunkowo |
| C-06 | `/warn` | `<gracz> (czas) <powód> [flagi kar]` | `punisherx.cmd.warn` | tak | tak | — | K (czasowy/permanentny, liczba ostrzeżeń, eskalacja) | Spigot bez limitów (U-6). | zachować; poprawić U-6 | tak |
| C-07 | `/unwarn` | `<gracz> [--silent]` | `punisherx.cmd.unwarn` | tak | tak | — | K (usuwa tylko ostatnie), P `RemovalCommandSilentTest` | Usuwa ostatnie ostrzeżenie (nie wybrane po ID). | zachować | tak |
| C-08 | `/kick` | `<gracz\|all> <powód> [--force] [--silent] [--mark…]` | `punisherx.cmd.kick` | tak | tak | — | K (zapis historii wg `kick.history`) | Cel `all` wyrzuca wszystkich poza wykonującym. Ochrona celu przez `hasWithBypass` (inna funkcja niż w BAN — U-8). Zapis historii tylko gdy `kick.history: true`. | zachować; poprawić U-8 | tak |
| C-09 | `/jail` | `<gracz> (czas) <powód> [flagi kar]` | `punisherx.cmd.jail` | tak | tak | — | K (offline jail, brak lokalizacji), P `JailUtilsTest`, P+S `JailClockTest` | Spigot bez limitów (U-6). Szczegóły Jail — P0.2d. | zachować; poprawić U-6 | nie |
| C-10 | `/unjail` | `<gracz> [--silent]` | `punisherx.cmd.unjail` | tak | tak | — | P `RemovalCommandSilentTest` | — | zachować | nie |
| C-11 | `/setjail` | `<promień>` (liczba > 0; środek = pozycja gracza; `usage` w deskryptorach błędnie `/unban radius <radius>`) | `punisherx.manage.set_jail` (`hasWithManage`) | tak (tylko gracz) | tak (tylko gracz) | — | brak testu komendy | Błędny `usage` w deskryptorach (U-11). | zachować; poprawić U-11 | nie |
| C-12 | `/setunjail` | bez argumentów | `punisherx.manage.set_spawn` (`hasWithLegacy`) | tak (tylko gracz) | tak (tylko gracz) | — | brak | Inny tryb sprawdzania niż `/setjail` (Legacy vs Manage) — U-9. | zachować; poprawić U-9 | nie |
| C-13 | `/punish` | `<gracz> <szablon> (poziom) [--force] [--silent] [--mark…]` | `punisherx.cmd.punish` | tak, Brigadier | tak, BasicCommand | — | P `PunishBrigadier{Completion,Usage}Test`, P+S `PunishCommandCompletionTest`, P `PunishCommandFlagsTest`, P `PunishmentMaxTimeTest`, K (szablony, eskalacja, IP, marki) | Spigot nie sprawdza limitów czasu szablonów (U-6). Paper nie parsuje drugi raz nazw w cudzysłowie (Brigadier). | zachować; poprawić U-6 | tak (bez efektów świata) |
| C-14 | `/unpunish` | `<gracz> <szablon> [--silent]` | `punisherx.cmd.unpunish` | tak, Brigadier | tak | — | P `UnpunishCommandTest` (9), K (cofanie eskalacji) | — | zachować | tak |
| C-15 | `/unmark` | `<gracz\|all> (mark) [--silent]` lub `<pause\|resume> <mark>` | `punisherx.cmd.unmark` | tak | tak | — | K (marki, pauza/wznowienie), `MarkedPunishmentActionsTest` | Na Paper nieobecna w `paper-plugin.yml` (metadane). Opis uprawnienia różni się między deskryptorami (jedyna różnica deklaracji uprawnień). | zachować | tak |
| C-16 | `/change-reason` | `<id_kary> <nowy_powód>` | `punisherx.cmd.change_reason` | tak (+dialog Paper przy ≤1 argumencie) | tak | — | K (aktualizacja, błędne ID) | Paper bez argumentów otwiera dialog (`dialogs.use-change-reason`). | zachować | tak |
| C-17 | `/clearall` | `<gracz> [--silent]` | `punisherx.cmd.clear_all` (Spigot: `punisherx.cmd.clearall`) | tak | tak | — | K (usuwa ban/mute/warn w zakresie), P `RemovalCommandSilentTest` | Na Spigot potrzebne dwa różne węzły (U-4). | zachować; poprawić U-4 | tak |
| C-18 | `/check` | `<gracz> <all\|ban\|jail\|mute\|warn>` | `punisherx.cmd.check` lub stary `punisherx.check`; własny nick bez uprawnień (Spigot: `punisherx.check`) | tak (+dialog listy) | tak | — | K (typ i zakres), `PunishmentReadPermissionsTest` | Na Spigot podgląd własnych kar nie działa dla zwykłego gracza, bo blokuje go `punisherx.check` z `plugin.yml` (U-5). `usage` w deskryptorach pomija `jail`. | zachować; poprawić U-5 | tak |
| C-19 | `/history` | `<gracz> (strona)` | `punisherx.cmd.history`; własny nick bez uprawnień | tak (+dialog) | tak | — | K (prywatność, stronicowanie), `PunishmentReadPermissionsTest` | Spigot: jak U-5 (bramka `punisherx.cmd.history` blokuje podgląd własnej historii); strona nie jest ograniczona do ≥1 (U-10). | zachować; poprawić U-5, U-10 | tak |
| C-20 | `/banlist` | `(strona) [--h]` | `punisherx.cmd.banlist` | tak (+dialog) | tak | — | K (aktywne i historia) | Spigot: strona bez ograniczenia ≥1 (U-10). Opis Paper w rejestracji kopiuje tekst `/history`. | zachować; poprawić U-10 | tak |
| C-21 | `/note` | `add <gracz> <tekst>` \| `list <gracz> (strona)` \| `remove <gracz> <id>` | odczyt: `punisherx.see.notes` lub zarządzanie; `add/remove`: `punisherx.manage.notes` | tak | tak | — | P+S `StaffNotesDatabaseTest` (warstwa bazy), brak testu komendy | Tekst 3–500 znaków, bez znaków sterujących. | zachować (szczegóły P0.2b) | tak |
| C-22 | `/report` | `(gracz) (powód)` | brak (każdy gracz); limit `reports.max-open-per-reporter` | tak (+dialog wg `reports.player-interface`) | tak (GUI) | — | P `ReportMessagesTest` (komunikaty GUI), brak testu komendy | Tylko gracz. | zachować (szczegóły P0.2b) | tak (bez GUI świata) |
| C-23 | `/reports` | `gui\|book (strona)` \| `list\|history (strona)` \| `view <id>` \| `resolve\|reject <id> <notatka>` | odczyt: `punisherx.see.reports`; zmiany: `punisherx.manage.reports` | tak (+dialogi wg `reports.admin-interface`) | tak (GUI/książka) | — | brak testu komendy | Konsola: domyślnie `list`. | zachować (szczegóły P0.2b) | tak (bez GUI) |
| C-24 | `/panel` | bez argumentów | `punisherx.cmd.panel` (`hasWithManage`) | tak (tylko gracz) | tak (tylko gracz) | — | `GuiRuntimeTest` (GUI, nie komenda) | — | zachować (GUI — P0.2c) | nie |
| C-25 | `/punisherx`, `/prx` | podkomendy §3 | `punisherx.cmd.prx`, `help` bez uprawnień | tak | tak | — | `DatabaseBackupCommandContract` (export/import, 10) | **`punisherx.cmd.prx` ma `default: true`** — każdy gracz przechodzi bramkę podkomend administracyjnych (U-1). | zachować; poprawić U-1 | tak |
| C-26 | `/langfix` | bez argumentów | `punisherx.cmd.prx` | tak | tak | — | brak | Jednorazowa konwersja `{}`→`<>` w pliku języka 1.x; podlega U-1 (każdy gracz może przepisać plik języka). | przenieść do narzędzia migracji 1.x→2.0 (VII.1); komendę wycofać | nie |
| C-27 | `/cache` | bez argumentów, tylko konsola | brak w kodzie (Spigot: `punisherx.cmd.prx`) | tak | tak | — | brak | Wypisuje do logu odszyfrowane rekordy cache IP. | przenieść do `/prx diag` (tylko konsola, z polityką prywatności IP — P0.2d); komendę wycofać | tak (diagnostyka) |

## 3. Podkomendy `/punisherx` (`/prx`)

Implementacja: `PunisherRootCommand` (dodaje `validate`) → `PunishesXCommands` (literówka w nazwie klasy). Wszystkie
poza `help` sprawdzają `punisherx.cmd.prx` przez `hasWithLegacy` (U-1, U-2).

| ID | Podkomenda | Zachowanie 1.x | Paper | Spigot | Testy | Decyzja 2.0 |
|---|---|---|---|---|---|---|
| R-01 | `help (strona)` | Lista z `command-help.commands` w pliku języka, 12 pozycji na stronę. | tak | tak | brak | zachować (lista generowana z definicji komend, nie z pliku języka) |
| R-02 | `version` | Nazwa, autorzy, strona, wersja. | tak | tak | brak | zachować |
| R-03 | `validate` | Walidacja YAML i ustawień tożsamości bez zmian w plikach. | tak | tak | pośrednio `IdentityConfigurationPreflightTest` | zachować |
| R-04 | `reload` | Walidacja i przeładowanie; błąd YAML przerywa przed wyłączeniem instancji. | tak | tak | `PunisherXApiReloadTest` (P, API po reloadzie) | zachować (zakres reloadu — P0.2c) |
| R-05 | `diag`, `diagnostics` | Środowisko, baza (health check), połączenie z `example.com`, pamięć; Paper dodatkowo biblioteki z `paper-libraries.yml`. | tak (+biblioteki) | tak | brak | zachować; połączenie zewnętrzne tylko jawnie (prywatność — P0.4) |
| R-06 | `export` / `import` | Kopia bazy do/z pliku, jedna operacja naraz, praca poza wątkiem komendy, import dopisuje rekordy. | tak | tak | `DatabaseBackupCommandContract` (10) | zachować; osobne uprawnienie (U-1) |
| R-07 | `migrate <z> <do> [--force]` | Migracja między silnikami SyntaxDB; potwierdzenie przez ponowienie lub `--force`. | tak | tak | `SyntaxDbMigrationTest`, `MySqlMigrationContractTest` (warstwa bazy) | zachować; wymagać `punisherx.migrate` (zadeklarowane, nieużywane — U-3). Migracja 1.x→2.0 to osobne narzędzie (VII.1). |

## 4. Flagi i argumenty specjalne

| ID | Flaga / argument | Gdzie | Zachowanie 1.x | Paper | Spigot | Testy | Decyzja 2.0 |
|---|---|---|---|---|---|---|---|
| F-01 | `--silent` | kary (C-01, 02, 04, 06, 08, 09, 13) i cofanie (C-03, 05, 07, 10, 14, 15, 17) | Bez komunikatów do celu i ogłoszeń; wykonujący dostaje prywatne potwierdzenie (`silent_success`). Dziedziczone przez akcje progów ostrzeżeń. | tak | tak | P+S `SilentConfirmationTest`, P `RemovalCommandSilentTest`, P `PunishCommandFlagsTest`, P `PunishmentActionExecutorSilentTest`, `MarkedPunishmentActionsTest` | zachować |
| F-02 | `--force` | kary (C-01, 02, 04, 06, 08, 09, 13) | Pomija ochronę celu (`punisherx.bypass.*`). **Nie wymaga żadnego dodatkowego uprawnienia.** | tak | tak | P `PunishCommandFlagsTest` | poprawić: pominięcie ochrony wymaga osobnego uprawnienia (U-8) |
| F-03 | `--mark`, `--mark=<nazwa>` | kary jak F-02 | Oznacza karę znacznikiem antycheata (`default` bez nazwy); wstrzymany znacznik blokuje karę; wielokrotny/błędny znacznik — odmowa. | tak | tak | P+S `PunishmentCommandOptionsTest`, K (marki), `MarkedPunishmentActionsTest` | zachować (szczegóły P0.2b) |
| F-04 | Parser flag | wszystkie komendy z F-01…F-03 | `PunishmentCommandOptions.parse`: flagi w dowolnym miejscu, usuwane przed analizą argumentów; tylko dokładne tokeny są flagami. Komendy cofania akceptują i ignorują `--force`/`--mark` (poza `/unmark`). | tak | tak | P+S `PunishmentCommandOptionsTest` | poprawić: jeden parser w warstwie wspólnej, nieobsługiwana flaga = błąd składni |
| F-05 | `--h` | `/banlist` | Lista historyczna zamiast aktywnej. | tak | tak | K | zachować (nazwa do przeglądu w III.5) |
| F-06 | `--force` | `/prx migrate` | Pomija drugie potwierdzenie migracji. | tak | tak | brak | zachować |
| F-07 | Czas `(czas)` | kary | Format `TimeHandler` (`30s`, `10m`, `2h`, `7d` …); brak czasu = bezterminowo; pierwszy token po celu jest czasem, jeśli się parsuje, inaczej należy do powodu. W szablonach `permanent` = bezterminowo. | tak | tak | P `TimeHandlerTest` | poprawić: jawny, jednoznaczny typ argumentu czasu (Brigadier/wspólna definicja); słowo `permanent` dopuszczalne w komendach i szablonach jednakowo |
| F-08 | Cel `all` | `/kick` | Wyrzuca wszystkich online poza wykonującym, z ochroną celów. | tak | tak | brak | zachować (z potwierdzeniem do rozważenia w III.5) |
| F-09 | Cel `all`, `pause`, `resume` | `/unmark` | Zob. C-15. | tak | tak | K | zachować |

## 5. Aliasy

| ID | Komenda | Alias domyślny | Paper (z `config.yml` → `aliases`) | Spigot (`plugin.yml`) | Decyzja 2.0 |
|---|---|---|---|---|---|
| A-01 | `check` | `cx` | konfigurowalny | stały | zachować |
| A-02 | `history` | `hx` | konfigurowalny | stały | zachować |
| A-03 | `kick` | `kx` | konfigurowalny | stały | zachować |
| A-04 | `warn` / `unwarn` | `wx` / `uw` | konfigurowalne | stałe | zachować |
| A-05 | `mute` / `unmute` | `mx` / `um` | konfigurowalne | stałe | zachować |
| A-06 | `jail` / `unjail` | `j` / `uj` | konfigurowalne | stałe | zachować |
| A-07 | `ban` / `banip` / `unban` | `bx` / `bip` / `ub` | konfigurowalne (komentarz: nie używać `ban-ip`) | stałe | zachować |
| A-08 | `clearall` | `ca` | konfigurowalny | stały | zachować |
| A-09 | `setjail` / `setunjail` | `sjail` / `sunjail` | konfigurowalne | stałe | zachować |
| A-10 | `panel` | `px` | konfigurowalny | stały | zachować |
| A-11 | `change-reason` | — | obsługiwany klucz, brak domyślnego aliasu | brak | zachować możliwość |
| A-12 | `punish`, `unpunish` | — | kod rejestracji zakomentowany (Brigadier) | brak | poprawić: aliasy dostępne dla każdej komendy |
| A-13 | `prx` | alias `punisherx` | osobna rejestracja tej samej klasy | osobna komenda w `plugin.yml` | zachować jako alias |

Decyzja (aliasy): **poprawić** — jeden mechanizm na wszystkich platformach: sekcja `aliases` w konfiguracji
z tymi samymi wartościami domyślnymi; alias jest przekierowaniem do tej samej definicji komendy (to samo drzewo
Brigadier na Paper, nie osobna instancja klasy). Spigot zyskuje konfigurowalność (sposób rejestracji
dynamicznej — IV.7). Konflikt aliasu z komendą innego pluginu ma być zgłaszany w logu, a nie po cichu nadpisywany.

## 6. Uprawnienia

Obie edycje deklarują ten sam zestaw 90 węzłów (pilnuje tego `generatePermissionCatalog`, `docs/permission-catalog.md`);
jedyna różnica deklaracji to opis `punisherx.cmd.unmark`. Bridge nie ma uprawnień.

### 6.1. Model sprawdzania w 1.x (`PermissionChecker`, identyczny w obu edycjach)

| Funkcja | Przepuszcza zawsze | Dodatkowo |
|---|---|---|
| `has` | konsola, OP, `*`, `punisherx.*`, `punisherx.owner` | węzeł klucza |
| `hasWithBypass` | konsola, OP, `*`, `punisherx.cmd.*` | **gracz z `punisherx.bypass`**, potem `has` |
| `hasWithManage` | konsola, OP, `*`, `punisherx.manage.*`, gracz z `punisherx.manage` | `has` |
| `hasWithSee` | konsola, OP, `*`, `punisherx.see.*`, gracz z `punisherx.see` | `has` |
| `hasWithLegacy` | konsola, OP, `*`, `punisherx.*` | stary węzeł z mapy (z ostrzeżeniem na czacie), potem `hasWithBypass` |

Węzły zbiorcze (`punisherx.cmd.*`, `.see.*`, `.manage.*`, `.bypass.*`, `punisherx.manage`, `punisherx.see`) działają
dzięki specjalnym przypadkom w kodzie, a nie przez `children` w deskryptorze — menedżer uprawnień ich nie widzi
jako dzieci, a różne funkcje honorują różne węzły zbiorcze.

Decyzja (model): **poprawić** — jedna funkcja rozstrzygająca uprawnienie w warstwie wspólnej (port uprawnień, I.3),
bez ukrytych przepustek. Węzły zbiorcze jako `children` w deskryptorach (Bukkit) i jawna lista w adapterach proxy.
Ochrona przed karą (`bypass`) nigdy nie jest uprawnieniem do wykonania czegokolwiek.

### 6.2. Węzły

| ID | Węzeł / grupa | `default` | Używany w | Testy | Różnice / uwagi | Decyzja 2.0 |
|---|---|---|---|---|---|---|
| P-01 | `punisherx.cmd.{ban,banip,unban,jail,unjail,mute,unmute,warn,unwarn,kick,punish,unpunish,unmark,change_reason,history,banlist,panel}` | `op` (oprócz `cmd.mute`: brak) | C-01…C-24 | K „commands without permissions never persist”, `PunishmentReadPermissionsTest` | `cmd.mute` bez `default` (U-7). | zachować nazwy; poprawić U-7 |
| P-02 | `punisherx.cmd.check` / `punisherx.check` (stary, zadeklarowany) | `op` / `op` | C-18 | `PunishmentReadPermissionsTest` | Spigot wymaga starego `punisherx.check` jako bramki komendy (U-5). | zachować `cmd.check`; `punisherx.check` wycofać |
| P-03 | `punisherx.cmd.clear_all` | `op` | C-17 | K | Spigot: komenda wymaga niezadeklarowanego `punisherx.cmd.clearall` (U-4). | zachować `cmd.clear_all` |
| P-04 | `punisherx.cmd.prx` | **`true`** | C-25, C-26, C-27 (Spigot) | `DatabaseBackupCommandContract` (atrapa bez uprawnień — nie odzwierciedla `default: true`) | U-1. | poprawić: rozdzielić pomoc (dla wszystkich) od administracji (`op`) |
| P-05 | `punisherx.migrate` | `op` | **nigdzie** | — | U-3. | poprawić: bramka `/prx migrate` |
| P-06 | `punisherx.manage.{set_jail,set_spawn,notes,reports}`, `punisherx.manage`, `punisherx.manage.*` | `op` | C-11, C-12, C-21, C-23, C-24 | brak testów uprawnień | `set_spawn` sprawdzany przez `hasWithLegacy`, `set_jail` przez `hasWithManage` (U-9). | zachować; poprawić U-9 |
| P-07 | `punisherx.see.{ban,banip,unban,jail,unjail,mute,unmute,warn,unwarn,kick,notes,reports,update}`, `punisherx.see`, `punisherx.see.*` | `op` | ogłoszenia kar (`sendBroadcast`), C-21, C-23, powiadomienia o aktualizacji | brak testów ogłoszeń wg uprawnień | — | zachować |
| P-08 | `punisherx.bypass`, `punisherx.bypass.{warn,mute,ban,banip,jail,kick}`, `punisherx.bypass.*` | `false` | ochrona celu w C-01, 02, 04, 06, 08, 09, 13 | P `PunishCommandFlagsTest` (odporność przy `--silent`) | U-2 (eskalacja), U-8 (offline, `--force`, OP). Bridge ich nie respektuje. | poprawić U-2, U-8 |
| P-09 | `punisherx.view_ip`, `punisherx.privacy.hide_ip` | `false` | wyświetlanie IP (`IpVisibility`) | `IpVisibilityTest` (7) | — | zachować (szczegóły prywatności — P0.2d, P0.4) |
| P-10 | `punisherx.max.<typ>.<czas>` (typy `ban,banip,jail,mute,warn`; czasy `1h,6h,1d,3d,7d,14d,30d`; 35 węzłów) | `false` | Paper: `exceedsMaxTime` | P `PunishmentMaxTimeTest`, P `PunishCommandFlagsTest` | **Spigot deklaruje węzły, ale ich nie egzekwuje** (U-6). Limit zabrania też kar bezterminowych. Czyta `effectivePermissions` (dowolny węzeł wzorca, nie tylko zadeklarowane). | zachować; egzekwowanie w core dla wszystkich platform |
| P-11 | `punisherx.owner` | `false` | `has` | brak | Dubluje `punisherx.*`; nie przepuszcza w `hasWithLegacy` przed mapą starych węzłów, ale ostatecznie przez `has`. | wycofać (wpis migracyjny: `punisherx.*` lub rola `punisherx.role.admin`) |
| P-12 | `punisherx.role.<rola>` | z `roles.yml` | SyntaxCore `RoleBundles` | brak w repo | Generowane dynamicznie, opis w `docs/permission-catalog.md`. | zachować (szczegóły P0.2c) |
| P-13 | Stare węzły (33 w mapie `legacyToNew`): `punisherx.{warn,unwarn,mute,unmute,ban,banip,unban,clearall,jail,unjail,setjail,kick,check,view_ip,history,banlist,prx,version,reload}`, `punisherx.see.warns`, `punisherx.update.notify`, `punisherx.bypass.*` (stare = nowe) | niezadeklarowane (poza `punisherx.check`) | `hasWithLegacy` | `PunishmentReadPermissionsTest` | Komunikat 1.x zapowiada usunięcie w 2.0. `punisherx.setjail` mapuje na `set_jail`, ale `/setjail` nie używa `hasWithLegacy`, więc stary węzeł tam nie działa. | wycofać; mapowanie do dokumentacji migracji i `replaces` w katalogu uprawnień |

### 6.3. Ustalenia (błędy i niespójności 1.x)

Ustalenia nie są wymaganym zachowaniem 2.0. Trafią do listy znanych błędów w `BASELINE.md` (P0.3a); U-1 i U-2
dotyczą bezpieczeństwa linii 1.x — poprawka na `main` należy do właściciela (w rejestrze `BACKPORTS.md` zapisuje się
ją dopiero, gdy powstanie na `main`).

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-1 | **krytyczna (bezpieczeństwo)** | `punisherx.cmd.prx` ma `default: true`, a podkomendy administracyjne sprawdzają tylko ten węzeł (na Spigot także bramka `plugin.yml` to ten sam węzeł). Na obu edycjach każdy gracz bez uprawnień może wykonać `/prx reload`, `export`, `import`, `migrate`, `diag`, `validate` oraz `/langfix`. Dokumentacja (wiki) opisuje ten węzeł jako dostęp administracyjny. | deskryptory (oba), `PunishesXCommands.execute`, sonda: zwykły gracz → `hasWithLegacy(PUNISHERX_COMMAND) = true` | Administracja `op`/jawne uprawnienia; test: zwykły gracz z domyślnymi uprawnieniami nie przechodzi żadnej bramki administracyjnej (test oparty na `default` z deskryptora). |
| U-2 | **krytyczna (bezpieczeństwo)** | `hasWithLegacy` kończy się `hasWithBypass`, które przepuszcza gracza z `punisherx.bypass`. Węzeł ochrony przed karami daje więc dostęp do **wszystkich** komend sprawdzanych przez `hasWithLegacy` (ban, banip, clearall, history, prx…). W pełni dotyczy Paper; na Spigot ogranicza to bramka uprawnienia komendy z `plugin.yml` (gracz musi mieć też węzeł komendy), poza komendami z bramką `punisherx.cmd.prx`. Podobnie `punisherx.cmd.*` przepuszcza każdy klucz sprawdzany przez `hasWithLegacy`/`hasWithBypass`, także `manage`/`see`. | `PermissionChecker`, sonda: gracz tylko z `punisherx.bypass` → `BAN`, `BANIP`, `CLEAR_ALL`, `HISTORY` = `true` | Uprawnienie do akcji i ochrona przed karą to rozłączne pojęcia; test macierzy „węzeł → dozwolone akcje”. |
| U-3 | średnia | `punisherx.migrate` zadeklarowany i opisany, ale nigdzie nie sprawdzany. | grep kodu obu edycji | Każdy zadeklarowany węzeł jest używany (kontrola w buildzie). |
| U-4 | średnia | Spigot: `/clearall` wymaga w `plugin.yml` niezadeklarowanego `punisherx.cmd.clearall`, a kod — `punisherx.cmd.clear_all`; moderator potrzebuje obu. Paper: tylko `clear_all`. | `plugin.yml`, `PermissionKey.CLEAR_ALL`, sonda: posiadacz `cmd.clearall` → `false` | Jeden węzeł na komendę, wspólny dla platform. |
| U-5 | średnia | Spigot: bramki `plugin.yml` `/check` (`punisherx.check`) i `/history` (`punisherx.cmd.history`) blokują zwykłemu graczowi podgląd **własnych** kar, który kod dopuszcza i który działa na Paper; moderator z samym `punisherx.cmd.check` nie przejdzie bramki Spigota dla `/check`. | `plugin.yml`, `CheckCommand`/`HistoryCommand` | Reguła „podgląd własnych kar” w core, identyczna na platformach (decyzja o jej zachowaniu — P0.4). |
| U-6 | średnia | Spigot nie implementuje limitów `punisherx.max.*` (brak `exceedsMaxTime` w komendach i szablonach), choć deklaruje te węzły. | `PunishmentCommandUtils` (diff), grep | Limity w core, test kontraktu na obu platformach. |
| U-7 | niska | `punisherx.cmd.mute` bez `default` (Bukkit przyjmuje `op`, ale katalog i generator ról widzą brak wartości). | deskryptory | Każdy węzeł z jawnym `default` (kontrola w buildzie). |
| U-8 | średnia | Ochrona celu: sprawdzana tylko dla graczy online (offline cel jest karany mimo `bypass`); `--force` ją pomija bez żadnego uprawnienia; OP i posiadacz `punisherx.cmd.*` są chronieni niejawnie (skróty w `PermissionChecker`); `/kick` używa innej funkcji (`hasWithBypass`) niż pozostałe (`hasWithLegacy`). | `BanCommand`, `KickCommand`, `PermissionChecker` | Jedna reguła ochrony w core; `--force` wymaga uprawnienia; zachowanie dla celu offline jawne i jednakowe (o ile platforma pozwala sprawdzić uprawnienia offline — decyzja w II.1/II.2). |
| U-9 | niska | Niespójne tryby sprawdzania: `/setjail` — `hasWithManage`, `/setunjail` — `hasWithLegacy`; `/panel` — `hasWithManage` (`punisherx.manage` daje panel). Stary `punisherx.setjail` nie działa w `/setjail`. | klasy komend | Jedna funkcja rozstrzygająca (6.1). |
| U-10 | niska | Spigot: `/history` i `/banlist` nie ograniczają numeru strony do ≥1 (Paper tak) — ujemne przesunięcie w zapytaniu. | diff `HistoryCommand`, `BanListCommand` | Walidacja argumentów we wspólnej definicji komendy. |
| U-11 | niska | Deskryptory: `usage` `/setjail` = `/unban radius <radius>`; `usage` `/check` pomija `jail`; opis rejestracji `/banlist` na Paper kopiuje opis `/history`. | deskryptory, `CommandManager` (Paper) | Składnia i opisy generowane z jednej definicji (III.5). |

## 7. Podsumowanie decyzji dla P0.4 i kolejnych etapów

Do zapisania w `DECISIONS.md` (P0.4) jako decyzje zatwierdzone przez agenta:

1. Jedna definicja komend w warstwie wspólnej; adaptery generują rejestrację (Paper: pełne drzewo Brigadier
   dla wszystkich komend, Spigot: `plugin.yml`/rejestracja dynamiczna, proxy: tylko komendy dostępne na proxy).
2. Jeden mechanizm aliasów konfigurowalny na wszystkich platformach, z dotychczasowymi wartościami domyślnymi.
3. Nazwy komend i ich składnia z 1.x zostają; zmiany składni wyłącznie przez `COMMANDS.md` z wpisami migracyjnymi (III.5).
4. Jeden model uprawnień: brak ukrytych przepustek, `bypass` = wyłącznie ochrona, węzły zbiorcze jako `children`,
   każdy węzeł z jawnym `default`, każdy zadeklarowany węzeł użyty w kodzie.
5. Administracja (`/prx` poza `help`) domyślnie `op`; `/prx migrate` wymaga `punisherx.migrate`;
   `--force` przy karach wymaga osobnego uprawnienia (nazwa w III.5).
6. Stare węzły z `legacyToNew`, `punisherx.check` i `punisherx.owner` wycofane w 2.0 z dokumentacją migracji.
7. `/langfix` przeniesione do narzędzia migracji 1.x→2.0, `/cache` do `/prx diag`.
8. Limity `punisherx.max.*` i reguła podglądu własnych kar egzekwowane w core jednakowo na wszystkich platformach.
