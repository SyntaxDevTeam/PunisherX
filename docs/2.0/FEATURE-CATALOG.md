# PunisherX 2.0 — katalog funkcji 1.x

Katalog zachowań PunisherX 1.x, z którego korzysta przebudowa 2.0 (§5 P0.2 strategii). Każda pozycja
wskazuje stan w edycji Paper, Spigot i w PunisherX-Proxy-Bridge, istniejące testy, różnice oraz
**decyzję docelową** dla 2.0.

| Część | Zakres | Zadanie | Stan |
|---|---|---|---|
| 1 | Komendy, aliasy, uprawnienia, flagi | P0.2a | **ten dokument — gotowe** (§1–§7) |
| 2 | Kary, szablony `/punish`, eskalacja, undo, mark, antycheat, notatki, raporty | P0.2b | **ten dokument — gotowe** (§8–§18) |
| 3 | GUI, książki, dialogi Paper, integracje, konfiguracje, języki, backup, reload, metryki, API | P0.2c | **ten dokument — gotowe** (§19–§31) |
| 4 | Tożsamość, ograniczenia IP, Jail | P0.2d | **ten dokument — gotowe** (§32–§37) |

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
| C-03 | `/unban` | `<ip\|gracz\|uuid> [--silent]` | `punisherx.cmd.unban` | tak | tak | — | K (gracz, pojedynczy IP, prywatność IP), P `RemovalCommandSilentTest` | Gdy gracz nie ma bana, odbanowanie po nazwie zdejmuje bany IP jego adresów — semantyka do potwierdzenia w II.7 (§10 D-01). | zachować | tak |
| C-04 | `/mute` | `<gracz> (czas) <powód> [flagi kar]` | `punisherx.cmd.mute` | tak | tak | — | K (czasowy/permanentny, błąd zapisu, marki) | Węzeł bez `default` w deskryptorach (U-7). Spigot bez limitów (U-6). | zachować; poprawić U-6, U-7 | warunkowo (§4.3) |
| C-05 | `/unmute` | `<gracz> [--silent]` | `punisherx.cmd.unmute` | tak | tak | — | K, P `RemovalCommandSilentTest` | — | zachować | warunkowo |
| C-06 | `/warn` | `<gracz> (czas) <powód> [flagi kar]` | `punisherx.cmd.warn` | tak | tak | — | K (czasowy/permanentny, liczba ostrzeżeń, eskalacja) | Spigot bez limitów (U-6). | zachować; poprawić U-6 | tak |
| C-07 | `/unwarn` | `<gracz> [--silent]` | `punisherx.cmd.unwarn` | tak | tak | — | K (usuwa tylko ostatnie), P `RemovalCommandSilentTest` | Usuwa ostatnie ostrzeżenie (nie wybrane po ID). | zachować | tak |
| C-08 | `/kick` | `<gracz\|all> <powód> [--force] [--silent] [--mark…]` | `punisherx.cmd.kick` | tak | tak | — | K (zapis historii wg `kick.history`) | Cel `all` wyrzuca wszystkich poza wykonującym. Ochrona celu przez `hasWithBypass` (inna funkcja niż w BAN — U-8). Zapis historii tylko gdy `kick.history: true`. | zachować; poprawić U-8 | tak |
| C-09 | `/jail` | `<gracz> (czas) <powód> [flagi kar]` | `punisherx.cmd.jail` | tak | tak | — | K (offline jail, brak lokalizacji), P `JailUtilsTest`, P+S `JailClockTest` | Spigot bez limitów (U-6). Szczegóły Jail — §34. | zachować; poprawić U-6 | nie |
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
| C-21 | `/note` | `add <gracz> <tekst>` \| `list <gracz> (strona)` \| `remove <gracz> <id>` | odczyt: `punisherx.see.notes` lub zarządzanie; `add/remove`: `punisherx.manage.notes` | tak | tak | — | P+S `StaffNotesDatabaseTest` (warstwa bazy), brak testu komendy | Tekst 3–500 znaków, bez znaków sterujących. | zachować (szczegóły §15) | tak |
| C-22 | `/report` | `(gracz) (powód)` | brak (każdy gracz); limit `reports.max-open-per-reporter` | tak (+dialog wg `reports.player-interface`) | tak (GUI) | — | P `ReportMessagesTest` (komunikaty GUI), brak testu komendy | Tylko gracz. | zachować (szczegóły §16) | tak (bez GUI świata) |
| C-23 | `/reports` | `gui\|book (strona)` \| `list\|history (strona)` \| `view <id>` \| `resolve\|reject <id> <notatka>` | odczyt: `punisherx.see.reports`; zmiany: `punisherx.manage.reports` | tak (+dialogi wg `reports.admin-interface`) | tak (GUI/książka) | — | brak testu komendy | Konsola: domyślnie `list`. | zachować (szczegóły §16) | tak (bez GUI) |
| C-24 | `/panel` | bez argumentów | `punisherx.cmd.panel` (`hasWithManage`) | tak (tylko gracz) | tak (tylko gracz) | — | `GuiRuntimeTest` (GUI, nie komenda) | — | zachować (GUI — P0.2c) | nie |
| C-25 | `/punisherx`, `/prx` | podkomendy §3 | `punisherx.cmd.prx`, `help` bez uprawnień | tak | tak | — | `DatabaseBackupCommandContract` (export/import, 10) | **`punisherx.cmd.prx` ma `default: true`** — każdy gracz przechodzi bramkę podkomend administracyjnych (U-1). | zachować; poprawić U-1 | tak |
| C-26 | `/langfix` | bez argumentów | `punisherx.cmd.prx` | tak | tak | — | brak | Jednorazowa konwersja `{}`→`<>` w pliku języka 1.x; podlega U-1 (każdy gracz może przepisać plik języka). | przenieść do narzędzia migracji 1.x→2.0 (VII.1); komendę wycofać | nie |
| C-27 | `/cache` | bez argumentów, tylko konsola | brak w kodzie (Spigot: `punisherx.cmd.prx`) | tak | tak | — | brak | Wypisuje do logu odszyfrowane rekordy cache IP. | przenieść do `/prx diag` (tylko konsola, bez danych osobowych — §33 IP-07); komendę wycofać | tak (diagnostyka) |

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
| F-03 | `--mark`, `--mark=<nazwa>` | kary jak F-02 | Oznacza karę znacznikiem antycheata (`default` bez nazwy); wstrzymany znacznik blokuje karę; wielokrotny/błędny znacznik — odmowa. | tak | tak | P+S `PunishmentCommandOptionsTest`, K (marki), `MarkedPunishmentActionsTest` | zachować (szczegóły §14) |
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
| P-09 | `punisherx.view_ip`, `punisherx.privacy.hide_ip` | `false` | wyświetlanie IP (`IpVisibility`) | `IpVisibilityTest` (7) | — | zachować (szczegóły prywatności — §33 IP-06, P0.4) |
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

---

# Część 2 — kary, szablony, eskalacja, undo, mark, notatki, raporty (P0.2b)

Punkt odniesienia i legenda testów jak w §0. Dodatkowe źródła tej części: klasy komend kar i cofania,
`commands/PunishmentCommandOptions.kt`, `commands/PunishmentCommandUtils.kt`, `common/PunishmentActionExecutor.kt`,
`templates/PunishTemplateManager.kt`, `resources/punish-templates.yml`, `config.yml` (`actions`, `kick`, `mute`,
`reports`, `gui.punish`), `databases/{DatabaseHandler,PunisherDatabaseSchema,PunishmentUndoStore,MarkedPunishmentStore}.kt`,
`basic/{PunishmentChecker,PunishmentManager,TimeHandler}.kt`, nasłuchiwacze logowania (`LegacyLoginListener`,
`ModernLoginListener`/`PaperModernFeatures`), `gui/GuiPunishmentService.kt`, `reports/ReportService.kt`,
`commands/{NoteCommand,ReportCommand,ReportsCommand}.kt`, wiki `ANTICHEAT-MARKS.md`, `REPORTS.md`, `CONFIGS.md`.

Pliki `PunishmentUndoStore.kt` i `MarkedPunishmentStore.kt` są identyczne w obu edycjach; `PunishmentActionExecutor`,
`PunishmentCommandOptions`, `PunishTemplateManager` i komendy cofania różnią się tylko technicznie (API platformy).
Różnice funkcjonalne Paper/Spigot w tej części: limity `punisherx.max.*` (U-6, także w szablonach), fallback bana
(`createProfile` vs `createPlayerProfile` — ta sama semantyka), dialogi Paper (`/change-reason`, raporty). Pełna
analiza różnic plików — P0.2e.

Ustalenia U-12, U-13 i U-20 potwierdzono jednorazową sondą w kontrakcie `SyntaxDbCommandContract` (prawdziwy SQLite,
obie edycje: `./gradlew :punisherx-{paper,spigot}:test --tests '*SyntaxDbCommandIntegrationTest*'`); sondy nie dodano
do repozytorium — testy regresji powstaną z kodem 2.0 (II.7, III.1).

## 8. Wspólny przebieg nałożenia kary w 1.x

Każda komenda kary (C-01, 02, 04, 06, 08, 09) i każdy poziom szablonu (C-13) powtarza ten sam ciąg kroków we własnej
kopii kodu (komenda, `PunishCommand.apply*`, `GuiPunishmentService.apply` — trzy implementacje na edycję, sześć łącznie).

| Krok | Zachowanie 1.x | Uwagi |
|---|---|---|
| 1. Uprawnienie wykonującego | `hasWithLegacy(<cmd>)` | U-2 (P0.2a). |
| 2. Flagi | `PunishmentCommandOptions.parse` usuwa `--force`, `--silent`, `--mark…`; `allowMark` odrzuca błędny/powtórzony/wstrzymany znacznik (zapytanie do bazy). | F-01…F-04. |
| 3. Cel | `resolvePlayerUuidOrNotify` — nick tylko dla bieżących sesji lokalnych, offline wymaga UUID (szczegóły §32 TZ-03). | |
| 4. Ochrona celu | Tylko gdy cel online; `--force` pomija. Funkcja zależy od komendy (U-8). | |
| 5. Czas | `parseTimeAndReason`: pierwszy token po celu jest czasem, jeśli pasuje do `\d+[smhd]`; brak = bezterminowo (`end = -1`). | U-24. |
| 6. Limit czasu | Paper: `exceedsMaxTime` (`punisherx.max.<typ>.<czas>`); Spigot: brak (U-6). | |
| 7. Zapis aktywnej kary | `punishments` (`addPunishment`); przy `--mark` — transakcja `MarkedPunishmentStore.record` (aktywna + historia + znacznik). Webhook Discord wysyłany z wnętrza `addPunishment`. | U-16. |
| 8. Zapis historii | Osobny `INSERT` do `punishmenthistory` (`addPunishmentHistory`, błąd tylko logowany); w szablonie `addTemplatePunishmentHistory` (historia + `punishment_templates` w jednej transakcji, ale osobnej od kroku 7). | U-16. |
| 9. Powiadomienie proxy | BAN/BANIP: wywołanie `proxyBridgeMessenger.notifyBan/notifyIpBan` — od 1.9.0 metody puste (bez kolejki `bridge_events` i bez wiadomości pluginu); proxy egzekwuje bany wyłącznie z tabeli `punishments` ([BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md) §2, §5). | U-76. |
| 10. Efekt na graczu | BAN/BANIP/KICK: `kick()` gracza online; MUTE/WARN/JAIL: komunikat do celu (pomijany przy `--silent`); JAIL: teleport przed zapisem (§34 J-03, U-50). | |
| 11. Komunikaty | Wykonujący: komunikat sukcesu lub `silent_success`; ogłoszenie dla posiadaczy `punisherx.see.<typ>` (bez wykonującego) i DiscordSRV — pomijane przy `--silent`. | |
| 12. Akcje automatyczne | `actions.<klucz>` i progi ostrzeżeń jako komendy konsoli (§12). | U-18, U-19. |

Decyzja (przebieg): **poprawić** — jeden przypadek użycia „nałóż karę” w core (§3.2 strategii) z etapami:
autoryzacja → walidacja (cel, czas, limit, znacznik, ochrona) → **jedna transakcja** (aktywna kara, wpis historii,
pochodzenie: komenda/szablon/znacznik/API/GUI, poziom szablonu) → wynik decyzji → efekty platformowe i powiadomienia
jako osobny wynik efektu (II.8). Komenda, szablon, GUI, dialog, API i akcje automatyczne wywołują ten sam przypadek
użycia (§3.2); żadna ścieżka nie ma własnej kopii reguł.

## 9. Typy kar

Egzekwowanie: „logowanie” — Spigot: `AsyncPlayerPreLoginEvent`; Paper ≥ 1.21.7: `AsyncPlayerPreLoginEvent`
i `PlayerConnectionValidateLoginEvent` (`src/paperModern`, ładowane przez `PaperModernFeatures`); Paper < 1.21.7:
`PlayerLoginEvent`, odczyt `getPunishments(uuid)` + `getPunishmentsByIP(ip)`;
„czat” — `PunishmentChecker.onPlayerChat` (zapytanie SQL na każdą wiadomość).

| ID | Typ | Nakładanie (1.x) | Egzekwowanie (1.x) | Paper | Spigot | Bridge | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|---|---|
| K-01 | BAN | `/ban`, szablon, GUI, akcje; rekord z `uuid` gracza. Przy błędzie zapisu (bez `--mark`) **fallback do listy banów platformy** `PROFILE` (U-15). | Odmowa wejścia przy logowaniu; wyrzucenie gracza online przy nałożeniu. Baza niegotowa → odmowa wejścia (`db_not_ready`); błąd zapytania przy gotowej bazie → wpuszczenie (U-14). | tak | tak | egzekwuje z bazy (odczyt) | K (trwały/permanentny, marki, błąd zapisu), P `UnconfirmedIdentityCommandTest`, `PunishmentMaxTimeTest` | Wygaśnięcie = usunięcie wiersza z `punishments` przy dowolnym odczycie (U-25). | zachować; poprawić U-14, U-15, U-16 | tak |
| K-02 | BANIP | `/banip` (IP / gracz / UUID), szablon (wszystkie znane IP gracza); jeden rekord na adres, w kolumnie `uuid` zapisany adres IP. | Logowanie: dopasowanie kanonicznego IP; wyrzucenie gracza-celu online. | tak | tak | egzekwuje z bazy | P `BanIpCommandTest`, K (wszystkie IP, błąd zapisu, deduplikacja w szablonie, częściowa awaria) | Częściowy zapis wielu IP bez wycofania (U-16). Bez fallbacku platformy. Powiązanie kont i prywatność IP — §33 (U-47). | zachować; poprawić U-16; kontrakt celu w II.6 | tak |
| K-03 | MUTE | `/mute`, szablon, GUI, akcje. | Czat: anulowanie wiadomości z komunikatem; opcjonalnie komendy prywatne (`mute.pm`, lista `mute.cmd`, `MuteCommandMatcher`); DiscordSRV (`block-muted-chat`, odczyt `isChatRestricted`). Błąd bazy → wiadomość przepuszczona (U-14). JAIL z `jail.restrictions.mute` działa jak MUTE. | tak | tak | — | K, `MuteCommandMatcherTest`, `DiscordSrvChatHookTest` | SQL przy każdej wiadomości i komendzie (U-26). Akcja `actions.mute` z domyślnej konfiguracji nigdy się nie wykonuje (U-18). | zachować; poprawić U-14, U-18, U-26 (stan z cache, II.5) | warunkowo (§4.3) |
| K-04 | WARN | `/warn`, szablon, GUI, akcje; może być czasowe. Po zapisie liczona liczba **aktywnych** ostrzeżeń (`warn_no`) i uruchamiane progi (§12). | Brak efektu poza komunikatem; skutki przez progi `actions.warn.count`. | tak | tak | — | K (czasowe/permanentne, liczba, eskalacja), `GuiWarnMessageTest` | Ostrzeżenie z szablonu uruchamia też progi liczby ostrzeżeń (podwójna eskalacja — U-19). | zachować; poprawić U-19 | tak |
| K-05 | KICK | `/kick <gracz\|all>`, szablon, GUI, akcje. Brak aktywnej kary; historia tylko przy `kick.history: true`, z szablonu i z `--mark` zawsze. | Rozłączenie sesji gracza online. | tak | tak | — | K (historia wg opcji, oznaczony kick) | Cel offline (podany UUID): brak sesji, a mimo to zapis historii, ogłoszenie „wyrzucony” i akcje `kicked` (U-20). | zachować; poprawić U-20 (KICK wymaga sesji — §6 Skok II) | tak |
| K-06 | JAIL | `/jail`, szablon, GUI, akcje; teleport do więzienia przed zapisem; tryb Adventure. | Ruch (powrót w promień), komendy (`jail.allowed_commands`), czat (`jail.restrictions.mute`), logowanie (przywrócenie), zegar `online_time_only`. Szczegóły — §34. | tak | tak | — | K (offline, brak lokalizacji, nieudany zapis oznaczonego), `JailClockTest`, `JailUtilsTest` | Brak lokalizacji: komenda i szablon kończą się **bez komunikatu** dla wykonującego (tylko log debug; GUI pokazuje `set_error`) — U-27. Nieudany zapis bez `--mark` zostawia gracza w więzieniu bez kary w bazie (U-50). | zachować (backend); poprawić U-27 | nie (§4.3) |

Wspólne cechy typów w 1.x: aktywne kary tego samego typu mogą się nakładać (wiele wierszy), odczyt bierze wszystkie
aktywne; kara jest aktywna, gdy `end == -1` lub `end > now` (`PunishmentManager`); zakres `server` (`network` lub
nazwa serwera) filtruje odczyt i zapis (§32 TZ-06). Decyzja: **zachować** nakładanie się kar i zakresy; wygaśnięcie jako
stan wyliczany z czasu, a nie kasowanie wiersza przy odczycie (U-25).

## 10. Cofanie i zmiana kar

| ID | Operacja | Zachowanie 1.x | Audyt (kto/kiedy) | Wpływ na eskalację | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 |
|---|---|---|---|---|---|---|---|---|---|
| D-01 | `/unban <gracz>` | Usuwa wszystkie aktywne BAN gracza; jeśli brak — szuka banów IP na adresach przypisanych do nicku i zdejmuje je. `/unban <ip>` — bany danego adresu. | brak (tylko log komend) | brak (historia nietknięta) | tak | tak | K, `RemovalCommandSilentTest` | Ban z fallbacku platformy (U-15) nie jest zdejmowany. Rozszerzenie na IP po nazwie — do decyzji w II.6/II.7. | poprawić: audyt cofnięcia (U-17) |
| D-02 | `/unmute <gracz>` | Usuwa wszystkie aktywne MUTE. | brak | brak | tak | tak | K | — | poprawić (U-17) |
| D-03 | `/unwarn <gracz>` | Usuwa **najnowsze** aktywne WARN (bez wyboru ID); obniża liczbę dla progów. | brak | szablon: brak; progi: tak (liczba aktywnych) | tak | tak | K („usuwa tylko ostatnie”) | — | zachować semantykę „najnowsze”, dodać cofanie po ID; audyt (U-17) |
| D-04 | `/unjail <gracz>` | Zdejmuje JAIL, teleport wg `unjail.spawn_type_select` — §34 J-02, J-09. | brak | brak | tak | tak | `RemovalCommandSilentTest` | Wymaga wpisu w pamięci cache Jail, nie w bazie (U-48); tryb gry zawsze `SURVIVAL` (U-49). | poprawić: cofnięcie przez core niezależne od stanu lokalnego (§34 J-09, II.7) |
| D-05 | `/clearall <gracz>` | Usuwa aktywne BAN, MUTE, WARN w bieżącym zakresie; historia zostaje. Komunikat: „wszystkie aktywne kary”. | brak | brak | tak | tak | K | **Nie zdejmuje JAIL ani BANIP** wbrew komunikatowi (U-17). | poprawić: jawny zakres typów (lista w komunikacie i w COMMANDS.md), audyt |
| D-06 | `/change-reason <id> <powód>` | `UPDATE punishmenthistory SET reason` po ID (3–255 znaków); Paper bez argumentów otwiera dialog. | brak | zmienia dopasowanie wpisów bez szablonu (U-22) | tak (+dialog) | tak | K („aktualizuje historię”) | **ID z komunikatu kary i z `/check` to ID aktywnej kary, nie historii** (U-12); aktywna kara zachowuje stary powód; po zmianie `/unpunish` i cofanie z GUI nie zdejmują aktywnej kary (U-13). | poprawić: jeden identyfikator kary, zmiana powodu aktywnej kary i historii w jednej operacji z audytem (II.7) |
| D-07 | `/unpunish <gracz> <szablon>` | §13. | `punishment_undos` | tak | tak | tak | P `UnpunishCommandTest`, `PunishmentUndo{Store,Integration}Test`, K | — | §13 |
| D-08 | `/unmark …` | §14. | `punishment_undos` + `punishment_mark_pauses` | tak | tak | tak | K, `MarkedPunishmentContractTest` | — | §14 |
| D-09 | Cofnięcie z GUI (przeglądarka kar) | `undoActivePunishment`: dokładnie wybrana aktywna kara (porównanie całego wiersza, odrzuca nieaktualne wpisy), z wpisem historii i jej wkładem w eskalację; BANIP z szablonu — wszystkie IP zdarzenia. | `punishment_undos` | tak | tak | tak | P `GuiPunishmentUndoTest` | Inna semantyka niż D-01…D-05 dla tej samej czynności (U-17). | zachować semantykę GUI jako wzorzec dla wszystkich cofnięć |
| D-10 | Usunięcie danych gracza (GUI `ConfirmDeleteGUI`) | `deletePlayerData`: kasuje aktywne kary, historię, wpisy szablonów, cofnięć i znaczników gracza w zakresie. | brak | zeruje | tak | tak | brak | Zostawia notatki, zgłoszenia i `bridge_events` (U-23). Twarde usunięcie bez kopii. | przenieść do jawnej operacji retencji/RODO (P0.4) z audytem i pełnym zakresem danych |
| D-11 | Wygaśnięcie | Wiersz aktywnej kary kasowany przy pierwszym odczycie po terminie (`getPunishments`), także w ścieżce `/check`, czatu, logowania. | — | brak (historia liczy się dalej) | tak | tak | pośrednio K | U-25. | poprawić: wygaśnięcie wyliczane, bez zapisu przy odczycie; sprzątanie osobnym zadaniem |

Cofnięcia D-01…D-05 nie wywołują akcji automatycznych. Ogłoszenia (poza `--silent`) są niespójne: `/unban`
i `/unjail` — w grze (`punisherx.see.unban`/`unjail`) i przez DiscordSRV; `/unmute`, `/unwarn` — tylko DiscordSRV
(i komunikat do celu przy `/unmute`); `/clearall` — tylko komunikat do celu. Nie mają odpowiednika w historii — po `/unban` historia pokazuje bana jak wygasłego
w terminie lub nadal „trwającego” do końca okresu.

## 11. Szablony `/punish`

| ID | Element | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| T-01 | Plik | `punish-templates.yml`, sekcja `templates`; kopiowany z zasobów przy braku; istniejący plik bez automatycznej aktualizacji. 12 przykładowych szablonów (Griefing, Spam, …). Separator ścieżek wyłączony — nazwy mogą zawierać kropki i spacje. | tak | tak | P `PunishBrigadier*Test`, `PunishCommandCompletionTest` | Brak walidacji przy wczytaniu/`/prx validate`: nieznany typ lub czas wychodzi dopiero przy użyciu (`invalid_type`, `invalid_time`). | zachować format; poprawić: walidacja przy starcie, reloadzie i `validate` | tak |
| T-02 | Szablon | `reason` (wymagany — bez niego szablon „nie istnieje”) + poziomy `1…n` (`punish`: ban/banip/mute/warn/kick/jail, `time`: format §4 F-07 lub `permanent`/brak = bezterminowo). Nazwa bez rozróżniania wielkości liter. | tak | tak | K | `permanent` działa tylko w szablonach (U-24). | zachować | tak |
| T-03 | Wybór poziomu | Bez argumentu: liczba niecofniętych wpisów historii szablonu dla gracza + 1. Z argumentem `(poziom)` ≥ 1: wymuszony. Poziom ponad maksimum — **najwyższy zdefiniowany poziom ≤ żądanego** (ostatni poziom powtarzany); luki w numeracji — najbliższy niższy. | tak | tak | K („clamp to last level”), P `UnpunishCommandTest` | Błąd odczytu historii przerywa komendę (nie resetuje do poziomu 1) — dobre zachowanie do zachowania. | zachować | tak |
| T-04 | Wykonanie poziomu | Kara jak komenda bezpośrednia (§8) z powodem szablonu; ochrona celu sprawdzana dla typu poziomu; limit czasu na Paper (`punisherx.max.<typ>`). BANIP — wszystkie znane IP gracza. KICK — zawsze wpis historii (eskalacja), także przy `kick.history: false`. | tak | tak (bez limitów) | K (wszystkie typy, BANIP, błędy), P `PunishmentMaxTimeTest`, `PunishCommandFlagsTest` | Trzecia kopia logiki kar (`PunishCommand.apply*`). | poprawić: jeden przypadek użycia (§8) | tak, bez JAIL — jawna odmowa przed zapisem (§4.3) |
| T-05 | Uprawnienia | `punisherx.cmd.punish` dla wszystkich szablonów i typów — szablon z BAN nie wymaga `punisherx.cmd.ban`. | tak | tak | K | Brak uprawnień per szablon. | zachować węzeł; rozważyć w III.1 węzły per szablon (`punisherx.punish.<szablon>`) — decyzja w III.1 | tak |
| T-06 | Tożsamość szablonu w historii | Tabela `punishment_templates` (`historyId`, nazwa małymi literami, UUID gracza). Wpisy historii sprzed tej tabeli (bez wiersza szablonu) liczone, gdy `uuid` i **powód równy bieżącemu `reason` szablonu**. | tak | tak | P `PunishmentUndoStoreTest` | Zmiana nazwy szablonu zeruje drabinę; zmiana `reason` w pliku lub `/change-reason` zmienia liczenie starych wpisów (U-22). Brak okna przedawnienia — wygasłe kary liczą się zawsze. | poprawić: stabilny identyfikator szablonu, jawna polityka przedawnienia (domyślnie: bez przedawnienia, jak 1.x); migracja starych wpisów z raportem (VII.1) | tak |

## 12. Eskalacja i akcje automatyczne

| ID | Mechanizm | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 |
|---|---|---|---|---|---|---|---|
| E-01 | Drabina szablonu | T-03: kolejne użycie tego samego szablonu wobec gracza wybiera wyższy poziom; liczone niecofnięte wpisy historii w zakresie serwera (BANIP wielu IP = jedno zdarzenie). | tak | tak | K (eskalacja, BANIP), `PunishmentUndoStoreTest` | Równoległe `/punish` na dwóch serwerach mogą wybrać ten sam poziom (odczyt i zapis bez blokady). | zachować; poprawić współbieżność (II.8, ryzyko „podwójne kary i eskalacja” §9) |
| E-02 | Progi ostrzeżeń | `actions.warn.count.<n>`: po każdym WARN liczba aktywnych ostrzeżeń gracza (`getActiveWarnCount`, zakres serwera); wykonywany próg równy liczbie albo **najwyższy próg ≤ liczby**. Starsza sekcja `warn.actions` czytana, gdy brak nowej. Placeholdery `{player}`, `{warn_no}`. | tak | tak | K (eskalacja), P `PunishmentActionExecutorSilentTest` | Każde ostrzeżenie powyżej najwyższego progu ponownie wykonuje jego komendy; ostrzeżenia z szablonu też uruchamiają progi (U-19). Wygasłe/cofnięte ostrzeżenia nie liczą się. | zachować progi; poprawić: semantyka „próg osiągnięty pierwszy raz” vs „co najmniej” jako jawna opcja, domyślnie zgodna z 1.x; decyzja o łączeniu z drabiną szablonów w III.1 |
| E-03 | Akcje po karze | `actions.<klucz>` — komenda lub lista: `banned`, `ip_banned`, `muted`, `kicked`, `jailed` (komendy i szablony); GUI dodatkowo `warned`. Placeholdery wg kary (`{player}`, `{reason}`, `{time}`, `{id}` …). | tak | tak | `PunishmentActionExecutorSilentTest`, `MarkedPunishmentActionsTest` | Domyślna konfiguracja i wiki opisują `actions.mute` — **nigdy nie wykonywane** (kod szuka `muted`); `warned` nieudokumentowane (U-18). | poprawić: zamknięta lista kluczy w schemacie konfiguracji, walidacja nieznanych kluczy, migracja `mute`→`muted` (VII.1) |
| E-04 | Wykonanie akcji | Tekst komendy z podstawionymi placeholderami wykonywany jako konsola (`dispatchCommand`). Dla komend PunisherX (także aliasów i `punisherx:`) dopisuje `--silent` przy cichej karze i zastępuje `--mark` znacznikiem źródłowym. Komendy innych pluginów — bez zmian. | tak | tak | `PunishmentActionExecutorSilentTest`, `MarkedPunishmentActionsTest` | Wewnętrzna eskalacja przez tekst własnych komend (parsowanie, aliasy, uprawnienia konsoli). Placeholdery bez ucieczki — powód kary trafia do tekstu komendy innego pluginu (wstrzyknięcie argumentów, U-28). | poprawić: kary następcze PunisherX jako bezpośrednie wywołanie przypadku użycia core z dziedziczeniem `silent`/`mark` (§6 Skok III: „nie uzależniać podstawowych operacji wewnętrznych od wywoływania własnych komend jako tekstu”); komendy innych pluginów zostają jako akcje konfigurowalne z bezpiecznym podstawianiem |
| E-05 | Akcje przy cofaniu | Brak (cofnięcie nie uruchamia akcji i nie cofa efektów zewnętrznych, np. potrącenia waluty). | tak | tak | wiki ANTICHEAT-MARKS | — | zachować (udokumentować) |

## 13. Undo szablonu (`/unpunish`)

| ID | Element | Zachowanie 1.x | Testy | Decyzja 2.0 |
|---|---|---|---|---|
| UN-01 | Wybór | Najnowszy niecofnięty wpis historii danego szablonu i gracza w dostępnych zakresach (wpisy bez tabeli szablonów — po UUID i powodzie). BANIP — wszystkie wiersze tego samego zdarzenia. | P `UnpunishCommandTest` (9), `PunishmentUndoStoreTest` | zachować |
| UN-02 | Skutek | W jednej transakcji: wpis `punishment_undos` (kto, kiedy; klucz główny blokuje podwójne cofnięcie), usunięcie odpowiadającej aktywnej kary dopasowanej **po wszystkich polach zdarzenia** (nie po ID), usunięcie nieprzetworzonych `bridge_events` bana, jeśli nie ma innego bana. Historia zostaje z oznaczeniem cofnięcia; poziom drabiny spada o 1. | K (cofanie eskalacji), `PunishmentUndoIntegrationTest` | zachować (wzorzec audytowanego cofnięcia); poprawić dopasowanie przez stabilny identyfikator kary zamiast porównania pól (U-13) |
| UN-03 | Jail | Zwolnienie z cache tylko, gdy gracz nie ma innego aktywnego JAIL. | K („unmark leaves another active jail”) | zachować (II.7: cofanie nie zdejmuje innych aktywnych kar) |
| UN-04 | Komunikaty | Tylko prywatne potwierdzenie wykonującego (`success`/`silent_success`), bez ogłoszenia i bez DiscordSRV. | `UnpunishCommandTest` | zachować; ujednolicić z D-01…D-05 w III.5 |
| UN-05 | Wpływ na proxy | Rozłączenie już wykonane nie jest cofane; kolejka bridge oczyszczana tylko z nieprzetworzonych zdarzeń (od 1.9.0 bez znaczenia — bridge czyta tylko `punishments`, BRIDGE-ANALYSIS §5). | wiki | zachować brak cofania rozłączenia; kolejki nie przenosić (decyzja 53) |

## 14. Znaczniki antycheata (`--mark`, `/unmark`)

Funkcja pozwala antycheatowi wywoływać zwykłe komendy kar ze znacznikiem detekcji, a administratorowi cofnąć
wszystkie kary błędnej detekcji i zablokować kolejne. Implementacja (`MarkedPunishmentStore`) jest najbardziej
dopracowaną częścią modelu danych 1.x i jest punktem odniesienia dla 2.0.

| ID | Element | Zachowanie 1.x | Paper | Spigot | Testy | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|
| M-01 | Znacznik | `--mark` (= `default`) lub `--mark=<nazwa>`; nazwa 1–64 znaki `[A-Za-z0-9][A-Za-z0-9_.:-]*`, normalizowana do małych liter; dokładnie jeden; niezależny od powodu i nicku. Obsługiwane: `/ban`, `/banip`, `/mute`, `/warn`, `/jail`, `/kick` (też `all`), `/punish`. | tak | tak | P+S `PunishmentCommandOptionsTest`, K | zachować | tak (bez JAIL) |
| M-02 | Zapis | Jedna transakcja z blokadą wiersza `punishment_mark_lock` (serializacja między serwerami): sprawdzenie wstrzymania, aktywna kara (KICK bez aktywnej), historia, `punishment_marks` (historyId, activeId, UUID gracza), opcjonalnie wpis szablonu. Błąd → odmowa bez fallbacku platformy i bez powiadomienia proxy. Oznaczony KICK zawsze w historii. | tak | tak | `MarkedPunishmentContractTest` (11), K | zachować jako wzorzec transakcji nałożenia kary (§8) | tak |
| M-03 | Wstrzymanie | `/unmark pause <znacznik>`: w jednej transakcji trwałe wstrzymanie (`punishment_mark_pauses`, zakres serwera) i cofnięcie dotychczasowych kar detekcji; kolejne komendy z tym znacznikiem odmawiane (`--force` nie omija). `resume` usuwa wstrzymanie tylko z bieżącego zakresu; nie przywraca kar. Przetrwa restart. | tak | tak | K (pauza/wznowienie) | zachować | tak |
| M-04 | Cofanie | `/unmark <gracz\|all> (znacznik)`: wszystkie oznaczone kary gracza/wszystkich (opcjonalnie jednej detekcji) w dostępnych zakresach; audyt w `punishment_undos`; historia zachowana; usuwa aktywną karę po ID **i** polach zdarzenia; czyści nieprzetworzone `bridge_events`. Wynik = liczba wpisów historii. | tak | tak | K, `MarkedPunishmentActionsTest` | zachować; potwierdzenie dla `all` bez znacznika (operacja masowa, §7 „ograniczenia operacji zbiorczych”) — III.2 | tak |
| M-05 | Dziedziczenie | Akcje automatyczne PunisherX (E-04) dziedziczą znacznik źródłowy (zastępuje znacznik akcji); komendy innych pluginów i komendy zdejmowania kar — bez zmian. | tak | tak | `MarkedPunishmentActionsTest` | zachować (realizacja przez core, nie tekst) | tak |
| M-06 | Zakresy | Lokalny zakres cofa swoje i `network`; `network` — wszystko. Wstrzymanie `network` obejmuje wszystkie serwery, lokalne — ten serwer i komendy w zakresie `network`. | tak | tak | K | zachować; opis w modelu zakresów (II.1) | tak |
| M-07 | Uprawnienia | `punisherx.cmd.unmark` dla cofania, wstrzymania i wznowienia; nakładanie — uprawnienie komendy kary. Brak osobnego węzła dla `pause`/`resume`. | tak | tak | — | zachować; rozważyć osobny węzeł dla `all`/`pause` w III.2 | tak |

## 15. Notatki administracyjne (`/note`)

| ID | Element | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| N-01 | Charakter | Prywatna obserwacja personelu; **nie jest karą**, nie wpływa na eskalację, nie jest werdyktem antycheata. | tak | tak | — | — | zachować | tak |
| N-02 | Dodanie | `add <gracz\|uuid> <tekst>`: 3–500 znaków, bez znaków sterujących, autor 1–64 znaki; zapis z zakresem serwera; wymaga gotowej bazy. | tak | tak | P+S `StaffNotesDatabaseTest` | Brak testu komendy. | zachować | tak |
| N-03 | Lista | `list <gracz> (strona)`: 10 na stronę, od najnowszych; tekst wyświetlany dosłownie (bez MiniMessage, bez wstrzykiwania kliknięć); linki stron. | tak | tak | `StaffNotesDatabaseTest` | **Odczyt bez filtra zakresu serwera** — notatki z innych serwerów widoczne (z etykietą serwera), inaczej niż kary (U-23). | zachować; zakres notatek — jawna decyzja w III.4 (domyślnie: widoczne w całej sieci jak w 1.x, z etykietą) | tak |
| N-04 | Usunięcie | `remove <gracz> <id>`: twarde usunięcie; ID musi należeć do wskazanego gracza. Brak audytu poza logiem komend. | tak | tak | `StaffNotesDatabaseTest` | — | zachować; audyt usunięcia (III.4) | tak |
| N-05 | Uprawnienia i API | Odczyt: `punisherx.see.notes` lub zarządzanie; zmiany: `punisherx.manage.notes`. API 1.x udostępnia odczyt notatek. | tak | tak | — | — | zachować; API — P0.2c | tak |

## 16. Zgłoszenia graczy (`/report`, `/reports`)

| ID | Element | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| Z-01 | Złożenie | `/report (gracz) (powód)` — tylko gracz; bez argumentów interfejs wg `reports.player-interface` (AUTO/GUI/DIALOG/BOOK). Reguły w `ReportService` (wspólne dla GUI, dialogu, książki): nie na siebie, powód 3–255 bez znaków sterujących, jedno otwarte zgłoszenie na parę zgłaszający–podejrzany, limit `reports.max-open-per-reporter` (domyślnie 3). | tak (+dialog) | tak (GUI) | P `ReportMessagesTest` | Sprawdzenie i zapis synchronizowane tylko w jednej JVM — przy wspólnej bazie wielu serwerów możliwe duplikaty i przekroczenie limitu (U-23). | zachować reguły; poprawić atomowość (III.4) | tak (bez GUI świata) |
| Z-02 | Powiadomienie | Do zgłaszającego (z liczbą otwartych zgłoszeń na podejrzanego) i do personelu online z `punisherx.see.reports`. | tak | tak | `ReportMessagesTest` | Tylko lokalny serwer. | zachować; powiadomienia sieciowe — VI.2 | tak |
| Z-03 | Przegląd | `/reports gui\|book (strona)`, `list\|history (strona)` (rozmiar `reports.page-size` 1–50), `view <id>`; konsola domyślnie `list`. Zgłoszenia **bez zakresu serwera** (globalne dla bazy). | tak (+dialogi) | tak (GUI/książka) | brak testu komendy | — | zachować; zakres — decyzja w III.4 | tak (tekst) |
| Z-04 | Rozpatrzenie | `resolve\|reject <id> <notatka>` (3–255 znaków): wpis `report_resolutions` (status, kto, notatka, kiedy); klucz główny blokuje dwie decyzje; zamknięcie pozwala zgłaszającemu złożyć kolejne. Uprawnienie `punisherx.manage.reports`. | tak | tak | brak | `deleteReport` istnieje, ale nie jest używane. Zgłoszenie nie jest powiązane z nałożoną karą. | zachować; powiązanie zgłoszenie→kara jako opcja w III.4 | tak |

## 17. Ustalenia części 2 (błędy i niespójności 1.x)

Kontynuacja tabeli z §6.3. Wszystkie trafią do listy znanych błędów w `BASELINE.md` (P0.3a). U-12…U-15 dotyczą
poprawności danych lub egzekwowania także w linii 1.x — zgłoszone właścicielowi w PR etapu P0.

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-12 | **wysoka** | `/change-reason <id>` zmienia wiersz `punishmenthistory` o tym ID, a użytkownik widzi ID aktywnej kary (`punishments`) w komunikacie po nałożeniu kary, w `/check` i w webhooku — to niezależne liczniki. Zmieniany jest więc **inny wpis historii** (np. wcześniejszy kick), a aktywna kara (powód widoczny przy logowaniu, na czacie) nigdy nie dostaje nowego powodu. | sonda (obie edycje): kick z historią (hist. #1) + ban (akt. #1, hist. #2) → `/change-reason 1` zmienia KICK #1, powód bana bez zmian | Jeden identyfikator kary widoczny dla użytkownika; zmiana powodu dotyczy kary (aktywnej i historii) w jednej transakcji z audytem (II.7). |
| U-13 | **wysoka** | Po zmianie powodu wpisu historii `/unpunish` oznacza wpis jako cofnięty i obniża drabinę, ale **nie usuwa aktywnej kary** (dopasowanie aktywnej kary po polach, w tym po powodzie) — komenda zgłasza sukces, gracz pozostaje ukarany. To samo dotyczy cofnięcia z GUI (`undoActive` nie znajduje historii, usuwa tylko aktywną karę, drabina zostaje). | sonda (obie edycje): `/punish` MUTE → `/change-reason <hist>` → `/unpunish` ⇒ aktywnych 1, cofnięć 1, poziom 0 | Powiązanie aktywnej kary i historii przez stabilny identyfikator, nie przez porównanie pól; test „zmiana powodu, potem cofnięcie”. |
| U-14 | **wysoka (fail-open)** | `getPunishments`/`getPunishmentsByIP` przy błędzie zapytania zwracają pustą listę. Gdy baza jest „gotowa”, ale zapytanie zawiedzie, zbanowany gracz **wchodzi na serwer**, wyciszony **pisze na czacie**, a hook DiscordSRV przepuszcza wiadomości. Tylko stan „baza niegotowa” odmawia wejścia. Polityka nie jest jawna ani konfigurowalna. | `DatabaseHandler.getPunishments`, `LegacyLoginListener`, `ModernLoginListener`, `PunishmentChecker` | Jawna polityka fail-open/fail-closed per operacja (decyzja P0.4, implementacja VI.3); odczyt rozróżnia „brak kar” od „nie wiadomo”. |
| U-15 | średnia | BAN przy błędzie zapisu (bez `--mark`) nakłada ban na liście platformy (`PROFILE`), a następnie kontynuuje jak sukces: wysyła wykonującemu `db_error` **i** komunikat sukcesu, ogłoszenie, akcje `banned`, powiadomienie proxy, próbę zapisu historii. Ban platformy jest niewidoczny dla PunisherX (`/check`, `/unban`, historia, API, bridge). MUTE/WARN/JAIL/BANIP w tej sytuacji przerywają. | `BanCommand`, `PunishCommand.applyBan`, K („template IP failure never falls back”) | Brak ukrytych ścieżek zapisu poza magazynem PunisherX; błąd zapisu = jednoznaczna porażka bez efektów (II.2). |
| U-16 | średnia | Zapisy nieatomowe: aktywna kara i historia to osobne operacje (błąd historii tylko logowany → aktywna kara bez historii); BANIP wielu adresów zapisuje część IP i zgłasza błąd bez wycofania; webhook Discord wysyłany z wnętrza zapisu aktywnej kary. Wyjątek: ścieżka `--mark` (jedna transakcja). | `DatabaseHandler.addPunishment/addPunishmentHistory`, `BanIpCommand`, K („partial template IP failure”) | Jedna transakcja na decyzję (aktywna kara + historia + pochodzenie); efekty i powiadomienia po zatwierdzeniu (II.8). |
| U-17 | średnia | Niespójne cofanie: `/unban`, `/unmute`, `/unwarn`, `/unjail`, `/clearall` kasują aktywne kary **bez audytu** (kto, kiedy) i bez wpływu na drabinę szablonu, a `/unpunish`, `/unmark` i GUI zapisują cofnięcie. `/clearall` nie zdejmuje JAIL ani BANIP, choć komunikat mówi o wszystkich aktywnych karach. | klasy komend, `PunishmentUndoStore`, K | Jedno cofnięcie w core z audytem i jawnym wpływem na eskalację; zakres `/clearall` jawny (III.3). |
| U-18 | średnia | Klucz akcji `actions.mute` w domyślnym `config.yml` i w wiki (PL/EN `CONFIGS.md`) nigdy nie jest wykonywany — kod używa `actions.muted`. GUI używa nieudokumentowanego `warned`. Pozostałe klucze (`banned`, `ip_banned`, `jailed`) nieopisane. | `PunishmentActionExecutor` (wywołania), `config.yml`, wiki | Zamknięta, udokumentowana lista kluczy akcji ze schematem i walidacją; migracja `mute`→`muted` (VII.1). |
| U-19 | niska | Progi ostrzeżeń: „najwyższy próg ≤ liczby” powtarza akcję najwyższego progu przy każdym kolejnym ostrzeżeniu (np. domyślnie 8. i 9. ostrzeżenie ponownie wykonują ban 30d z progu 7). Ostrzeżenie z szablonu podnosi też liczbę dla progów, więc działa podwójna eskalacja. Zachowanie nieopisane. | `PunishmentActionExecutor.executeThresholdCommands` | Semantyka progów jawna i opisana; decyzja o łączeniu drabiny szablonu i progów (III.1). |
| U-20 | średnia | `/kick` celu offline (podanego UUID) „udaje” wyrzucenie: zapis historii (przy `kick.history: true`), ogłoszenie, akcje `kicked` (domyślnie `eco take {player} 1000`). | `KickCommand` | KICK wymaga aktywnej sesji; brak sesji = jednoznaczny wynik bez efektów (§6 Skok II). |
| U-21 | średnia | GUI to osobna implementacja nakładania kar (`GuiPunishmentService`): bez limitów `punisherx.max.*`, bez `--silent`/`--mark`, bez publikacji DiscordSRV, czas `perm` zamiast `permanent`; `gui.punish.use_force: true` w domyślnej konfiguracji wyłącza ochronę celu w GUI (wartość domyślna w kodzie: `false`). | `GuiPunishmentService`, `PunishTypeGUI`, `config.yml` | GUI wywołuje ten sam przypadek użycia co komendy; pominięcie ochrony wymaga uprawnienia (U-8), nie przełącznika konfiguracji (IV.3). |
| U-22 | niska | Tożsamość drabiny szablonu: nazwa szablonu (zmiana nazwy zeruje drabinę) oraz dla starych wpisów — równość powodu z `reason` szablonu (zmiana tekstu w pliku lub `/change-reason` usuwa wpisy z drabiny albo je dodaje). Wpisy liczą się bez przedawnienia. | `PunishmentUndoStore.eligible` | Stabilny identyfikator szablonu niezależny od nazwy wyświetlanej i powodu; przedawnienie jako jawna opcja (III.1). |
| U-23 | niska | Zakresy i spójność danych pomocniczych: notatki zapisywane z zakresem, ale czytane i usuwane bez filtra; zgłoszenia bez zakresu; limit zgłoszeń sprawdzany nieatomowo między serwerami; `deleteReport` nieużywane; „usuń dane gracza” w GUI pomija notatki, zgłoszenia i `bridge_events`. | `DatabaseHandler` (notatki, zgłoszenia, `deletePlayerData`) | Jawna polityka zakresu dla notatek i zgłoszeń (III.4); atomowe ograniczenia; retencja/usuwanie danych gracza jako jedna operacja (P0.4). |
| U-24 | niska | Czas: tylko jednostki `s/m/h/d`; `0s` przyjmowane (kara natychmiast nieaktywna, ale zapisana i ogłoszona); `permanent` działa tylko w szablonach (w `/ban Steve permanent …` staje się częścią powodu), GUI używa `perm`; `sekundy × 1000` bez kontroli przepełnienia (możliwy ujemny `endTime`, kolidujący z kodowaniem wstrzymanego zegara Jail `< -1`). | `TimeHandler`, `parseTimeAndReason`, `GuiPunishmentService` | Jeden typ czasu trwania we wspólnej definicji: dodatni, z górną granicą, jednakowe słowo „bezterminowo” (F-07). |
| U-25 | niska | Odczyt z efektem ubocznym: każde `getPunishments` kasuje wygasłe wiersze aktywnych kar (także `/check`, czat, logowanie); równoległe serwery kasują te same wiersze. | `DatabaseHandler.getPunishments` | Wygaśnięcie wyliczane z czasu; sprzątanie osobnym, idempotentnym zadaniem (II.2). |
| U-26 | niska (wydajność) | Każda wiadomość czatu i każda komenda gracza wykonuje zapytanie SQL o kary (MUTE/JAIL). | `PunishmentChecker.onPlayerChat/onPlayerCommand` | Szybki odczyt stanu bez SQL na wiadomość (II.5); pomiar bazowy w P0.3c. |
| U-27 | niska | `/jail` i szablon JAIL bez skonfigurowanej lokalizacji więzienia kończą się bez żadnego komunikatu dla wykonującego (tylko log debug). | `JailCommand`, `PunishCommand.applyJail` | Każda odmowa z jednoznacznym wynikiem dla wykonującego (§34 J-03, IV.2). |
| U-28 | niska (bezpieczeństwo) | Akcje automatyczne podstawiają powód i nick do tekstu komendy bez ucieczki; powód zawierający np. flagi lub dodatkowe argumenty zmienia znaczenie komendy innego pluginu wykonywanej przez konsolę. Ryzyko ograniczone do osób z uprawnieniem do kar. | `PunishmentActionExecutor.dispatchCommands` | Dane traktowane jako tekst (§7 „Bezpieczeństwo”); bezpieczne podstawianie argumentów w akcjach (III.1). |

## 18. Podsumowanie decyzji części 2 dla P0.4 i kolejnych etapów

Do zapisania w `DECISIONS.md` (P0.4) jako decyzje zatwierdzone przez agenta:

9. Jeden przypadek użycia „nałóż karę” w core dla komend, szablonów, GUI, dialogów, API i akcji automatycznych;
   zapis decyzji (aktywna kara, historia, pochodzenie) w jednej transakcji; efekty i powiadomienia jako osobny wynik.
   Brak fallbacku do list banów platformy.
10. Jeden identyfikator kary widoczny dla użytkownika i wspólny dla aktywnego stanu i historii; zmiana powodu
    i cofnięcie operują na tym identyfikatorze (nie na porównaniu pól).
11. Każde cofnięcie (komendy `un*`, `/clearall`, `/unpunish`, `/unmark`, GUI, API) zapisuje audyt (kto, kiedy, skąd)
    i zachowuje historię; wpływ na eskalację szablonu określony jawnie (domyślnie: cofnięcie usuwa wkład w drabinę,
    jak w `/unpunish` 1.x); cofnięcie nie zdejmuje innych aktywnych kar tego samego typu.
12. Wygaśnięcie wyliczane z czasu, bez kasowania przy odczycie; nakładające się kary tego samego typu dozwolone.
13. Szablony: format `punish-templates.yml` zachowany, walidacja przy starcie/reloadzie/`validate`, stabilny
    identyfikator szablonu, drabina bez przedawnienia domyślnie (jak 1.x), przedawnienie jako opcja.
14. Akcje automatyczne: kary następcze PunisherX przez core (dziedziczenie `silent`/`mark`), komendy innych pluginów
    jako konfigurowalne akcje z bezpiecznym podstawianiem; zamknięta lista kluczy (`mute`→`muted` w migracji).
15. Znaczniki antycheata (transakcja z blokadą, wstrzymanie, zakresy, audyt) przenoszone jako wzorzec modelu danych.
16. KICK wymaga sesji; JAIL i inne efekty niedostępne na platformie odrzucane jawnie przed zapisem (także w szablonach).
17. Polityka fail-open/fail-closed dla logowania, czatu i komend jawna i konfigurowalna (rozstrzygnięcie w P0.4).
18. Notatki i zgłoszenia: reguły walidacji i limity z 1.x zachowane; zakres sieć/serwer jako jawna decyzja w III.4,
    atomowe limity zgłoszeń, audyt usunięć.

---

# Część 3 — GUI, książki, dialogi Paper, integracje, konfiguracje, języki, backup, reload, metryki, API (P0.2c)

Punkt odniesienia i legenda jak w §0. Dodatkowe źródła tej części: pakiety `gui/**`, `books/**`, `compatibility/**`,
`hooks/**`, `placeholders/**`, `stats/**`, `api/**`, `common/ConfigManager.kt`, `config/ConfigurationPreflight.kt`,
`databases/DatabaseBackup.kt`, `commands/{PanelCommand,DatabaseBackupCommands,PunisherXCommands}.kt`,
`loader/PluginInitializer.kt`, `listeners/ReloadListener.kt`, `PunisherX.kt` obu edycji, zestaw źródeł
`punisherx-paper/src/paperModern` (dialogi, nowoczesne logowanie), zasoby `config.yml`, `DBAPI_config.yml`,
`lang/messages_*.yml`, deskryptory (`dependencies`/`softdepend`), wiki `API.md`, `PLACEHOLDERS.md`, `CONFIGS.md`,
`REPORTS.md`. SyntaxCore (`StatsCollector`, sprawdzanie aktualizacji) oceniono tylko na podstawie nazw klas i stałych
w JAR-ze `syntaxcore-1.5.1-R0.1-SNAPSHOT` — zachowanie biblioteki do potwierdzenia przy integracji (IV.5).

Pliki pakietu `gui/**` mają w obu edycjach ten sam zestaw (25 par różni się zawartością — klasyfikacja w P0.2e);
funkcjonalnie Spigot nie ma dialogów (`paperModern`) i używa GUI/czatu tam, gdzie Paper otwiera dialog.
Ustalenia tej części pochodzą z analizy kodu; tam, gdzie zachowanie zależy od biblioteki zewnętrznej lub nie
zostało potwierdzone uruchomieniem, zaznaczono to w kolumnie „Dowód”.

Kolumna „Proxy 2.0” wynika z tabeli §4.3 strategii: panel ekwipunku, książki, lokalizacje i dialogi — **nie**;
webhook i powiadomienia ogólne — **tak**; DiscordSRV, PlaceholderAPI, EssentialsX — **nie** bez dedykowanej integracji.

## 19. Warstwa prezentacji w 1.x — przegląd

| Mechanizm | Gdzie | Wybór w 1.x | Uwagi |
|---|---|---|---|
| GUI ekwipunku (TriumphGui) | Paper, Spigot | `/panel`; zgłoszenia wg `reports.player-interface`/`admin-interface` | Jeden kod w obu edycjach (różnice techniczne). Generacja `GuiRuntime` zamyka otwarte okna po zmianie polityki prywatności i przy reloadzie. |
| Dialogi Paper (`io.papermc.paper.dialog`) | Paper/Folia ≥ 1.21.7 | flaga `DIALOGS` w `VersionCompatibility` + klucze `dialogs.*`, `reports.*` | Ładowane refleksyjnie z `paperModern` (`PaperModernFeatures.load`), aby starszy Paper nie ładował klas Dialog API. Błąd otwarcia dialogu → log i powrót do GUI. |
| Książki (`BookManager`) | Paper, Spigot | tylko zgłoszenia przy `BOOK` | Przyciski jako jednorazowe tokeny `/report __prx:book <uuid>` ważne 5 min, kasowane przy otwarciu nowej książki i wyjściu gracza. |
| Czat (komponenty) | Paper, Spigot, konsola | domyślnie dla komend list (`/check`, `/history`, `/banlist`), zawsze dla konsoli | Wejście tekstowe GUI (`GuiSearchService`) przez przechwycenie kolejnej wiadomości czatu (`cancel`/`anuluj`). |
| Pasek akcji (`PunishmentActionBarNotifier`) | Paper, Spigot | `notifications.punishment_bar.*` | Odliczanie aktywnego MUTE/JAIL co `period_ticks`. |

Decyzja (prezentacja): **poprawić** — każdy widok (GUI, dialog, książka, czat, Discord) wywołuje przypadek użycia
core i wyświetla jego wynik; żaden widok nie wykonuje komend tekstowych jako API ani nie zawiera reguł kar.
Wybór widoku: jeden klucz na funkcję (`AUTO|GUI|DIALOG|BOOK|CHAT`) z jawnym, logowanym fallbackiem, gdy platforma
nie ma danej możliwości (katalog możliwości platformy — I.2). Stare klucze `use-dialogs`/`admin-use-dialogs`/
`dialogs.use-*` przechodzą przez migrację konfiguracji (VII.1).

## 20. GUI ekwipunku (`/panel`)

Wejście: `/panel` (`punisherx.cmd.panel` przez `hasWithManage` — C-24 w §2). Ekrany niżej nie sprawdzają tego
węzła ponownie; każdy przycisk sprawdza (lub nie) własne uprawnienie w chwili kliknięcia.

| ID | Ekran / akcja | Zachowanie 1.x | Uprawnienie przy akcji | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|---|
| G-01 | Menu główne (`PunisherMain`) | Informacje o serwerze (nazwa z pliku języka, kary dzisiaj, czas działania, TPS przez refleksję), wejścia do list, kar i konfiguracji. Dane ładowane asynchronicznie. | — | tak | tak | brak | „Łącznie graczy” = liczba odszyfrowanych rekordów pamięci IP (pełny odczyt pliku/bazy przy każdym otwarciu). | zachować (dane z usług core/diagnostyki) | nie |
| G-02 | Lista graczy online / offline / personelu (`PlayerListGUI`, `OfflinePlayerListGUI`, `AdminListGUI`) | Głowy graczy, IP i geolokalizacja w opisie wg `IpVisibility`; personel = gracze z dowolnym węzłem `punisherx*`; wyszukiwanie. | widoczność IP: `punisherx.view_ip` + `privacy.ip.*` | tak | tak | `IpVisibilityTest` (7) | `AdminListGUI` ma teksty nawigacji na sztywno po polsku. Szczegóły IP/geo — §33 (IP-04, IP-05, U-45). | zachować; poprawić teksty (U-33) | nie |
| G-03 | Akcje gracza (`PlayerActionGUI`) | Kara (kreator), szybka kara (szablony), cofnij, historia, notatki, aktywne kary, teleport, usuń dane, powrót. | wg przycisku (G-04…G-10) | tak | tak | `GuiArchitectureTest` | Przycisk „cofnij” otwiera listę aktywnych kar **bez** sprawdzenia `punisherx.cmd.check`, którego wymaga przycisk „aktywne kary” prowadzący do tego samego widoku (U-33). | zachować; poprawić U-33 | nie |
| G-04 | Kreator kary (`PunishTypeGUI` → `PunishTimeGUI` → `PunishReasonGUI`) | Typ (BAN/JAIL/MUTE/WARN, KICK od razu), czas i powód z presetów `gui.punish.times`/`reasons`; zapis przez `GuiPunishmentService`. | węzeł typu kary (`hasWithLegacy`), ochrona celu pomijana przy `gui.punish.use_force: true` (domyślnie w pliku) | tak | tak | `GuiWarnMessageTest`, `GuiPunishmentUndoTest` | Osobna implementacja nakładania kar — U-21 (§17). | poprawić (wywołanie core; U-21) | nie |
| G-05 | Szybka kara (`QuickPunishGUI`) | Lista szablonów z podglądem następnego poziomu drabiny; kliknięcie wykonuje `performCommand("punish <uuid> <szablon>")`. | `punisherx.cmd.punish` | tak | tak | brak | Podgląd poziomu liczony osobnym zapytaniem; wykonanie przez komendę tekstową (cudzysłowy ucieczką). | poprawić (wywołanie core z tym samym podglądem) | nie |
| G-06 | Zarządzanie presetami (`PunishPresetManageGUI`) | Dodaj/edytuj/usuń czasy i powody; wejście tekstowe przez dialog (Paper ≥ 1.21.7) lub czat; zapis do `config.yml` przez BoostedYAML. | `punisherx.manage` (`hasWithManage`) | tak (dialog) | tak (czat) | brak | Komunikaty na sztywno po angielsku. Zapis całego `config.yml` drugą biblioteką — utracone aktualizacje (U-31). | poprawić (presety jako dane konfiguracji z jednym zapisem; U-31) | nie |
| G-07 | Kary gracza (`PlayerPunishmentsGUI`) | Aktywne (z przejściem do szczegółów) lub historia (z informacją o cofnięciu: kto, kiedy); stronicowanie po 45. | historia: `punisherx.cmd.history` | tak | tak | brak | Teksty po angielsku na sztywno; powód wstawiany do MiniMessage bez ucieczki (U-33). | zachować; poprawić U-33 | nie |
| G-08 | Przeglądarka kar (`PunishedListGUI` → `PunishmentBrowserGUI` → `PunishmentDetailsGUI` → `ConfirmUndoGUI`) | Aktywne kary z filtrem typu i wyszukiwaniem po nicku (czat), szczegóły, cofnięcie z potwierdzeniem (jednokrotne kliknięcie). | lista: `punisherx.see` lub `punisherx.cmd.banlist`; cofnięcie: węzeł `un*` typu | tak | tak | `GuiPunishmentUndoTest` | Cofnięcie przez `GuiPunishmentService.revoke` (U-13). `BanListGUI`, `JailListGUI` to nieużywane nakładki. | zachować; poprawić U-13; usunąć martwe klasy | nie |
| G-09 | Teleport do gracza | Do gracza online albo do ostatniej zapisanej lokalizacji wylogowania (`logout-locations/<uuid>.json`), bezpieczny teleport. | `punisherx.manage` | tak | tak | `PlayerStatsServiceTest` | Statystyki gry czytane z `world/stats/<uuid>.json` — ścieżka na sztywno (świat musi nazywać się `world`). | zachować (bukkit); poprawić ścieżkę świata | nie |
| G-10 | Usuń dane gracza (`ConfirmDeleteGUI`) | Wyrzuca gracza, w jednej transakcji kasuje (w bieżącym zakresie serwera) aktywne kary, historię, cofnięcia, marki i powiązania szablonów, potem wpisy pamięci IP. | `punisherx.cmd.clear_all` | tak | tak | brak | Bez audytu i kopii; pomija notatki, zgłoszenia, `bridge_events` (U-23); uprawnienie `/clearall` otwiera trwałe usuwanie całej historii (U-32). | poprawić (operacja core z audytem i osobnym uprawnieniem; U-32) | nie |
| G-11 | Konfiguracja (`ConfigGUI`, `ConfigGuiSettings`) | Ustawienie `unjail`/`jail` w miejscu gracza; przełączniki `privacy.ip.enabled`, `privacy.ip.restrict_operators`, `jail.restrictions.mute`, `jail.restrictions.commands`, `jail.online_time_only` (blokowany przy aktywnych karach Jail); lista `privacy.ip.hidden_players`. Zapis `saveConfig()` (Bukkit). | prywatność: `punisherx.manage`; Jail: `punisherx.manage.set_jail`; unjail: `punisherx.manage.set_spawn` (`hasWithLegacy`) | tak | tak | `ConfigGuiSettingsTest` (6, P), `PrivacyConfigMigrationTest` | Zmiana prywatności resetuje otwarte GUI (dobry wzorzec). Zapis drugą biblioteką niż presety (U-31). | zachować; poprawić U-31 | nie |
| G-12 | Notatki z GUI | Zamyka GUI i wykonuje `performCommand("note list <uuid>")`. | `punisherx.see.notes` lub `punisherx.manage.notes` | tak | tak | brak | GUI jako klient komendy tekstowej. | poprawić (widok notatek z usługi core) | nie |
| G-13 | Zgłoszenia w GUI (`ReportSelectorGUI`, `ReportPlayerGUI`, `ReportOfflineGUI`, `ReportReasonGUI`, `ReportInboxGUI`) | Wybór gracza (online / offline z ostatniej godziny), powodu, skrzynka zgłoszeń personelu. Reguły w `ReportService` (Z-01…Z-04). | zgłoszenie: `punisherx.cmd.report`; skrzynka: `punisherx.see.reports`/`punisherx.manage.reports` | tak | tak | `ReportMessagesTest` (2) | — | zachować | nie |
| G-14 | Wejście tekstowe (`GuiSearchService`, `GuiTextInputService`) | Paper ≥ 1.21.7: pole dialogu; inaczej przechwycenie następnej wiadomości czatu (anulowanie słowem `cancel`/`anuluj`, czyszczenie przy wyjściu). | — | tak (dialog/czat) | tak (czat) | brak | Przechwycenie czatu działa niezależnie od wyciszenia (MUTE) — wiadomość nie trafia na czat, więc bez skutków ubocznych. | zachować (adapter wejścia per platforma) | nie |
| G-15 | Materiały zależne od wersji (`GuiMaterialResolver`) | Wybór pierwszego istniejącego materiału (`IRON_CHAIN`/`CHAIN`/`IRON_BARS`). | — | tak | tak | `GuiMaterialResolverTest` (3) | — | zachować | nie |

## 21. Dialogi Paper (`paperModern`, Paper/Folia ≥ 1.21.7)

| ID | Dialog | Wywołanie i klucz | Zachowanie | Fallback (starszy Paper, Spigot, konsola) | Testy | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|
| DL-01 | Lista kar (`PunishmentListDialogService`) | `/check`, `/history`, `/banlist` od gracza; `dialogs.use-list-views` (domyślnie `true`), `dialogs.list-page-size` (1–20) | Strony z wpisami kar i nawigacją. | lista na czacie | brak bezpośrednich | zachować | nie |
| DL-02 | Zmiana powodu (`ChangeReasonDialogService`) | `/change-reason` z ≤ 1 argumentem; `dialogs.use-change-reason` | Formularz ID + nowy powód, zapis tą samą metodą co komenda (U-12 dotyczy także dialogu). | komenda z argumentami | brak | zachować; poprawić U-12 (wspólny przypadek użycia) | nie |
| DL-03 | Zgłoszenie (`ReportDialogService`) | `/report` bez pełnych argumentów; `reports.player-interface` (`AUTO` → `reports.use-dialogs`) | Wybór celu i powodu w formularzu. | GUI (G-13) lub książka przy `BOOK` | `ReportMessagesTest` | zachować | nie |
| DL-04 | Skrzynka i szczegóły zgłoszeń (`ReportManagementDialogService`) | `/reports`; `reports.admin-interface` (`AUTO` → `reports.admin-use-dialogs`) | Lista otwartych/zamkniętych, szczegóły, rozpatrzenie. | GUI lub książka | brak | zachować | nie |
| DL-05 | Pole tekstowe (`PaperDialogTextInputService`) | presety GUI (G-06) | Dialog z polem tekstowym, limit długości. | czat (G-14) | brak | zachować | nie |

Decyzja (dialogi): **przenieść** do `punisherx-paper` jako implementacje widoków tych samych przypadków użycia co
GUI/komendy (IV.4), wybierane przez katalog możliwości platformy; refleksyjne ładowanie `paperModern` zostaje
wzorcem izolacji nowszego API. Dialogi nie dostają własnej logiki zapisu.

## 22. Książki

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Testy | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|
| B-01 | Transport (`BookManager`) | Sesja na gracza: tokeny akcji (UUID) w `clickEvent` `/report __prx:book <token>`, ważność 5 min, pojedyncze użycie, przechwycenie komendy z najwyższym priorytetem. | tak | tak | `BookManagerTest` (3, P) | zachować jako wzorzec (bukkit) | nie |
| B-02 | Zgłoszenie książką (`ReportBookService`) | Wybór celu (online + offline z ostatniej godziny, 4 na stronę), powodu (`reports.reasons`, a gdy pusta — `gui.punish.reasons`), potwierdzenie; zapis przez `ReportService`. | tak | tak | pośrednio `ReportMessagesTest` | zachować | nie |
| B-03 | Skrzynka zgłoszeń książką | `/reports book`; podgląd i rozpatrzenie przy `admin-interface: BOOK`. | tak | tak | brak | zachować | nie |

## 23. Integracje

| ID | Integracja | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| I-01 | Webhook Discord (`DiscordWebhook`, `webhook.discord.*`) | Embed (tytuł, opis, pola, kolory per typ, obrazy z URL/nicku/base64) wysyłany przy zapisie **aktywnej** kary (`addPunishment`, ścieżka `--mark`); HTTP asynchronicznie (`CompletableFuture.runAsync`), synchronicznie przy `debug: diag`; awatar sprawdzany zapytaniami do mc-heads/minotar. | tak | tak | brak | Ignoruje `--silent`; brak powiadomień o KICK (zapis tylko w historii) mimo koloru `kick`, o cofnięciach i zmianach; brak filtrowania treści; błędy tylko w logu debug (U-29). Wysyłka z wnętrza zapisu (U-16). | poprawić (subskrybent zdarzeń po zatwierdzeniu; wspólna polityka `silent`/treści z DiscordSRV; U-29) | tak |
| I-02 | DiscordSRV — powiadomienia (`DiscordSrvNotifications`, `integration.discordsrv.notifications.*`) | Tekst do kanału DiscordSRV dla `warn/mute/kick/ban/banip/jail/un*`; respektuje `--silent`; redaguje IPv4/IPv6, znaki sterujące, `@`, znaczniki Markdown; limit 1900 znaków; operator i powód opcjonalnie. | tak | tak | `DiscordSrvNotificationPolicyTest` (3, P+S) | Wywoływane z komend (`PunishmentCommandUtils`, `/unmute`, `/unwarn`), nie z GUI (U-21). | zachować politykę jako wspólną dla wszystkich kanałów powiadomień | nie (bez integracji proxy) |
| I-03 | DiscordSRV — blokada czatu wyciszonych (`DiscordSrvChatHook`) | Anuluje `GameChatMessagePreProcessEvent` dla graczy z MUTE/JAIL (`block-muted-chat`). | tak | tak | `DiscordSrvChatHookTest` (4, P+S) | Fail-open przy błędzie bazy (U-14). | zachować; odczyt z cache stanu (II.5) | nie |
| I-04 | DscBridgeAPI — panel moderacji na Discordzie (`DiscordBridge`, `DBAPI_config.yml`) | Komenda slash (domyślnie `/punish <nick>`) dla ról `role_ids` na kanale `channel_id` wysyła embed z danymi gracza (zdrowie, pozycja, ping, czas gry) i przyciskami; przycisk wykonuje jako **konsola** komendę z szablonu (`ban {nick} 1h …`). Kontekst panelu ważny 6 h. | tak | tak | brak | Nick bez walidacji w komendzie konsoli, przyciski bez kontroli roli klikającego w kodzie PunisherX, kontekst wielokrotnego użytku, wykonawca w historii = konsola (U-30). Migracja konfiguracji oznaczona w kodzie jako eksperymentalna. | poprawić (wywołanie core z wykonawcą = konto Discord, walidacja celu, kontrola roli przy każdej interakcji); domyślnie wyłączone do czasu spełnienia (U-30) | nie |
| I-05 | PlaceholderAPI (`PlaceholderHandler`, prefiks `prx`) | `mute/warn/jail_remaining_time`, `total_active_punishments`, `total_punishments`, `active_punishments_list(_<nick>)`, `punishment_history_list(_<nick>)`; format wg `placeholders.message_format`, limit `placeholders.punishment_list_limit`. | tak | tak | brak | Zapytania SQL synchronicznie przy każdym żądaniu; `*_remaining_time` puste dla kar bezterminowych; listy kar dowolnego gracza przez sufiks (U-35). | zachować identyfikatory; poprawić U-35 (odczyt z cache) | nie |
| I-06 | MiniPlaceholders | Tylko wykrycie pluginu (`checkMiniPlaceholderAPI`, nigdzie niewywoływane); brak placeholderów. | martwe | martwe | — | U-34 | wycofać (albo zaimplementować w IV.6 jako realna integracja) | nie |
| I-07 | LuckPerms | Prefiks/sufiks/kolor nazwy (`name-formatting.*`) tylko dla użytkowników już załadowanych w LP (bez zapytań na wątku serwera); grupa główna. | tak | tak | `MessageHandlerIntegrationTest` (pośrednio) | — | zachować (adapter) | warunkowo (LP na proxy — V.2) |
| I-08 | Vault / VaultUnlocked | Kod wykrywania zakomentowany; pola `chat`/`permission` zawsze `null`. | martwe | martwe | — | U-34. Zadeklarowane w `dependencies`/`softdepend`. | wycofać | nie |
| I-09 | LPC | Tylko wpis w deskryptorach. | martwe | martwe | — | U-34 | wycofać | nie |
| I-10 | EssentialsX Spawn | Źródło `essx` miejsca zwolnienia z Jail (`unjail.spawn_type_select.set`). | tak | tak | brak | Paper zgłasza brak EssentialsX jako błąd (log + FastStats) zawsze; Spigot tylko, gdy `essx` jest wybrane (U-34). | zachować (bukkit, Jail — §34 J-02); zgłaszać tylko wymaganą, brakującą integrację | nie |
| I-11 | Akcje komend innych pluginów (`actions.*`) | Opisane w §12 (E-01…E-05). | tak | tak | K | U-18, U-28 | jak §12 | warunkowo |
| I-12 | Powiadomienia proxy (`ProxyBridgeMessenger`, `OnlinePunishmentWatcher`) | Kanał `punisherx:bridge` i obserwacja kar online. | tak | tak | — | Opis i ograniczenia — [BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md) (kanał pusty od 1.9.0 — §5; watcher — §5, U-71). | wg VI.1–VI.4 | — |

Decyzja (integracje): **poprawić** — każda integracja to opcjonalny adapter z jednym punktem rejestracji i testem
„plugin nieobecny”; brak opcjonalnego pluginu = log na poziomie debug, nie błąd telemetrii. Powiadomienia
(webhook, DiscordSRV, proxy, przyszłe) są subskrybentami zdarzeń wysyłanych **po** zatwierdzeniu decyzji, ze wspólną
polityką `silent`, redakcji danych i zakresu (III.6, IV.6). Martwe integracje (I-06, I-08, I-09) są usuwane
z deskryptorów i kodu, chyba że IV.6 dostarczy realną funkcję.

## 24. Konfiguracja

| ID | Element | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| KF-01 | `config.yml` (wersja 172) | Sekcje: `server`, `language`, `database`, `playerCache`, `kick`, `actions`, `mute`, `aliases`, `jail`, `unjail`, `notifications`, `reports`, `dialogs`, `name-formatting`, `gui`, `privacy`, `geoDatabase`, `integration`, `webhook`, `placeholders`, `update`, `debug`, `stats`, `identity`. | tak | tak (sekcja `dialogs` obecna, ale bez działania — brak dialogów; `aliases` ignorowane — §5) | `PrivacyConfigMigrationTest`, `IdentityConfigurationPreflightTest` (7) | Te same klucze i wartości domyślne w obu edycjach; różna semantyka części kluczy — [PAPER-SPIGOT-DIFF.md §10](PAPER-SPIGOT-DIFF.md#10-configyml-te-same-klucze-różna-semantyka). | poprawić (jeden schemat wspólny + rozszerzenia platformowe; walidacja schematu) | osobna konfiguracja proxy |
| KF-02 | Migracja `config.yml` (`ConfigManager`, BoostedYAML) | Wersja z klucza `config-version` lub komentarza; przy wersji < 172 kopia `config.yml.<wersja>.bak`, automatyczna aktualizacja z szablonu i łańcuch migracji (1.0.4 … 1.6.8) przy starcie **i reloadzie**; plik bez wersji traktowany jak 1.4.1. | tak | tak | brak testu łańcucha | Szablony `config_V104.yml`, `config_V141.yml` w zasobach. | zachować model (kopia + migracja wersjonowana) dla konfiguracji; migracja 1.x→2.0 jako jawne narzędzie (VII.1) | — |
| KF-03 | Walidacja przed startem/reloadem (`ConfigurationPreflight`) | Odczyt tylko do odczytu wszystkich YAML (start bez plików języka); błąd → start przerwany bez migracji, reload przerwany przed zmianami; `/prx validate` (R-03). | tak | tak | `IdentityConfigurationPreflightTest` (7) | Dobry wzorzec. | zachować | tak |
| KF-04 | Zapisy konfiguracji z gry | `/setjail`, `/setunjail`, `ConfigGUI` → Bukkit `saveConfig()`; presety GUI → BoostedYAML `cfg.config.save()`; szablony → osobny plik. | tak | tak | `ConfigGuiSettingsTest` | Dwie kopie `config.yml` w pamięci zapisywane całymi plikami (U-31). Dane zmieniane w grze (lokalizacje, presety, ukryci gracze) mieszkają w pliku konfiguracyjnym administratora. | poprawić (dane stanu poza `config.yml`, jeden atomowy zapis; U-31) | — |
| KF-05 | `punish-templates.yml` | Opisane w §11 (T-01…T-06). | tak | tak | K | — | jak §11 | tak |
| KF-06 | `DBAPI_config.yml` | Konfiguracja panelu DscBridgeAPI (I-04), kopiowana przy pierwszym użyciu. | tak | tak | brak | — | jak I-04 | nie |
| KF-07 | Biblioteki uruchomieniowe (`paper-libraries.yml`, `spigot-libraries.yml`) | Lista bibliotek ładowanych przez `SyntaxLoader`, wersje wstrzykiwane z katalogu wersji Gradle. | tak | tak | — | Szczegóły ładowania bibliotek — I.6. | przenieść (adaptery platform) | osobny mechanizm proxy |

## 25. Języki i komunikaty

| ID | Element | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| L-01 | Pliki `lang/messages_<kod>.yml` | 12 języków: AR, DE, EN, ES, FR, IT, KO, NL, PL, PT, RU, UA; wybór `language`; obsługa przez MessageHandler (SyntaxCore). EN: 380 kluczy-liści. | tak | tak | `LanguageResourceIntegrityTest` (2, P+S), `MessageHandlerIntegrationTest` (4) | Kompletność wobec EN: DE/ES/FR/IT/PT/UA brakuje 28 (Spigot 29), RU 31 (32), NL 33 (34), AR 1 (2), PL 1 (2), KO 0 (1); KO i PL mają klucze nadmiarowe (U-40). Komentarz w `config.yml` wymienia `UK`, plik to `messages_ua.yml`; KO niewymieniony. | poprawić (EN źródłem kluczy, test kompletności raportujący braki, jeden zestaw dla wszystkich platform) | tak (osobne klucze tylko dla funkcji proxy) |
| L-02 | Stare placeholdery `{x}` w plikach języka | Ostrzeżenie co 10 s do czasu naprawy, zgłoszenie do FastStats; `/langfix` (C-27) konwertuje. | tak | tak | brak | — | przenieść do narzędzia migracji (decyzja 7 w §7) | — |
| L-03 | Teksty poza plikami języka | GUI: ok. 38 napisów po angielsku i nawigacja `AdminListGUI` po polsku na sztywno; komunikaty presetów po angielsku; `getServerName()` czyta nazwę serwera z pliku języka. | tak | tak | brak | U-33 | poprawić (wszystkie teksty jako klucze komunikatów — I.2) | — |
| L-04 | Formatowanie nazw (`name-formatting`, LuckPerms) | Placeholdery `<operator_display>`, `<player_display>`, prefiksy/sufiksy, kolor z metadanej LP. | tak | tak | `MessageHandlerIntegrationTest` | — | zachować | warunkowo |

## 26. Backup i przenoszenie bazy

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| BK-01 | `/prx export` | Zrzut 16 tabel (kary, historia, cofnięcia, marki, szablony, pamięć IP, zgłoszenia, notatki, `bridge_events`, tożsamości, migracje tożsamości) jako `INSERT` do **stałego** pliku `dump/backup.sql` (zapis przez plik tymczasowy). | tak | tak | `DatabaseBackupCommandContract` (10), `SyntaxDbBackupContractTest` (7), `IdentityBackupTest` | Każdy eksport nadpisuje poprzedni; plik zawiera dane osobowe (pamięć IP, notatki) bez informacji o tym (U-38). | poprawić (pliki z datą, bez nadpisywania; opis zawartości; storage — I.5/VII.1) | tak |
| BK-02 | `/prx import` | Parser tylko `INSERT` (bez wykonywania dowolnego SQL), walidacja tabel/kolumn, jedna transakcja, zgodność domeny tożsamości; dopisuje rekordy. | tak | tak | jw. | Cache kar nie jest odświeżany po imporcie (do potwierdzenia w P0.3a). | zachować model bezpieczeństwa parsera; tryb importu jawny (pusta baza / scalanie) | tak |
| BK-03 | `/prx migrate <z> <do>` | Opisane w R-07 (§3). | tak | tak | `SyntaxDbMigrationTest` | — | jak R-07 | tak |

## 27. Reload

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| RL-01 | `/prx reload` | Walidacja (KF-03) → wyrejestrowanie nasłuchiwaczy i zadań, zamknięcie GUI, zamknięcie bazy, ponowne `PluginInitializer.onEnable()` (konfiguracja z migracją, baza, usługi, zdarzenia, API, PlaceholderAPI, DiscordSRV). Błąd inicjalizacji po udanej walidacji (np. baza) **wyłącza plugin**. | tak | tak | `PunisherXApiReloadTest` (2, P) | Komendy i aliasy rejestrowane tylko raz (`commandsRegistered`) — zmiana `aliases` wymaga restartu (U-37). | poprawić: jawny zakres reloadu (konfiguracja, języki, szablony, integracje), bez zamykania bazy, gdy ustawienia bazy się nie zmieniły; zmiany wymagające restartu zgłaszane wprost | tak |
| RL-02 | Reload serwera | Paper: `ServerResourcesReloadedEvent` (`/minecraft:reload`, datapacki); Spigot: `ServerLoadEvent` typu `RELOAD` (`/reload`) — oba wywołują pełny reload PunisherX (RL-01). | tak | tak (inny wyzwalacz) | brak | Na Paper reload datapacków restartuje połączenie z bazą pluginu moderacji (U-37). | wycofać automatyczne powiązanie (reload PunisherX tylko jawnie) | — |

## 28. Metryki, telemetria i połączenia wychodzące

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| MT-01 | SyntaxCore `StatsCollector` | `stats.enabled` (domyślnie `true`); wysyłka na `syntaxdevteam.pl/metrics/v1/collect/`; w JAR-ze klasy `ExternalIpLookup`, `GeoLocationResolver`, `RuntimeDetailsResolver` i plik `stats.dat`. | tak | tak | — | Zakres danych do potwierdzenia w kodzie SyntaxCore (dowód: nazwy klas i stałe w JAR-ze). Brak opisu w dokumentacji pluginu (U-36). | poprawić: opis wysyłanych danych w dokumentacji, jeden nadrzędny przełącznik (P0.4 prywatność) | tak (jeśli SyntaxCore wspiera proxy) |
| MT-02 | FastStats (`FastStatsBridge`) | Metryki i śledzenie błędów (`reportError` w wielu miejscach); token w kodzie; przed startem dopisuje `configVersion=1` i **`submitMetrics=true`** do współdzielonego `plugins/faststats/config.properties`, jeśli brak klucza. Niezależne od `stats.enabled`. | tak | tak (inna ścieżka folderu pluginów, łapie `Throwable`) | `FastStatsConfigMigratorTest` (4, P) | Brak pluginów opcjonalnych i ostrzeżenia konfiguracyjne raportowane jako błędy (U-34, U-36). | poprawić: nie modyfikować konfiguracji współdzielonej z innymi pluginami; zgłaszać tylko wyjątki; jeden przełącznik (P0.4) | tak |
| MT-03 | Sprawdzanie aktualizacji (SyntaxCore) | `update.check-for-updates`, `auto-download` (domyślnie `false`), źródła Hangar/GitHub/Modrinth. | tak | tak | — | — | zachować (adapter) | tak |
| MT-04 | `/prx diag` — połączenie zewnętrzne | Test połączenia z `example.com` (R-05). | tak | tak | — | — | jak R-05 | tak |
| MT-05 | GeoIP (MaxMind) | `geoDatabase.licenseKey`; pobranie bazy GeoLite2 z kluczem w URL; geolokalizacja IP w GUI. | tak | tak | — | Szczegóły IP i prywatności — §33 IP-05, U-58. | wg §33 IP-05 / P0.4 | nie |
| MT-06 | Powiadomienie autora (`AuthorUseNotifier`) | Wiadomość powitalna wyłącznie dla jednego UUID autora; bez uprawnień. | tak | tak | — | — | zachować (adapter bukkit, bez uprawnień) | nie |

## 29. Publiczne API 1.x (`PunisherXApi`)

Rejestracja: Bukkit `ServicesManager` (`ServicePriority.Normal`), wyrejestrowanie przy wyłączeniu i reloadzie.
Artefakt Maven `pl.syntaxdevteam.punisher:PunisherX` to **cały zacieniony JAR Paper** (POM o nazwie `punisherx-api`);
osobnego artefaktu API nie ma. Wszystkie metody zwracają `CompletableFuture` z `supplyAsync` (wspólna pula JVM).

| ID | Metoda | Zachowanie 1.x | Paper | Spigot | Testy | Uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|
| API-01 | `getLastTenPunishmentHistory(uuid)` | 10 ostatnich wpisów historii. | tak | tak | `PunisherXApiReloadTest` (pośrednio) | Zwraca wewnętrzny `PunishmentData` (typ jako `String`, `end = -1` bezterminowo, kodowanie wstrzymanego zegara Jail `end < -1` widoczne dla integracji). | zastąpić modelem `punisherx-api` (III.6); fasada starego odczytu — decyzja w III.7 | tak |
| API-02 | `getLastTenActivePunishments(uuid)` | 10 aktywnych kar. | tak | tak | jw. | Odczyt kasuje wygasłe wiersze (U-25). | jw. | tak |
| API-03 | `getActivePunishments(uuid, type)` / `getPunishmentHistory(uuid, type)` | Filtr typu (`ALL` domyślnie). | tak | tak | jw. | Typ jako dowolny `String`. | jw. (typ jako enum/zamknięty zbiór) | tak |
| API-04 | `getBannedPlayers` / `getHistoryBannedPlayers` / `getJailedPlayers(limit, offset)` | Listy stronicowane. | tak | tak | jw. | — | jw. | tak (bez Jail) |
| API-05 | `isMuted(uuid)` / `isJailed(uuid)` | Czy istnieje aktywna kara danego typu. | tak | tak | jw. | Błąd bazy ⇒ `false` (fail-open, U-14/U-39). | jw.; wynik odróżnia „nie” od „nie wiadomo” | tak (`isJailed` — nie dotyczy) |
| API-06 | `getStaffNotes(uuid, limit 1–50, offset)` | Notatki personelu „dla zaufanych integracji”. | tak | tak | jw. | Dostępne dla każdego pluginu na serwerze bez kontroli (U-39). | zachować funkcję za jawną zgodą administratora (konfiguracja) — III.6 | tak |
| API-07 | Zdarzenia, zapis, możliwości platformy | Brak — API tylko do odczytu, bez zdarzeń po zmianie i bez informacji o możliwościach. | — | — | — | — | nowe w III.6 (odczyt, kontrolowane nakładanie/cofanie, zdarzenia po faktycznej zmianie, możliwości, błędy) | tak |
| API-08 | `PunisherXIdentityMigrationService` | Usługa migracji tożsamości rejestrowana w `ServicesManager` (tylko Paper). | tak | nie | — | Opis — §32 TZ-08 (U-56). | przenieść do core/storage, kontrakt w API (§37 decyzja 38, III.6) | — |

## 30. Ustalenia części 3 (błędy i niespójności 1.x)

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-29 | średnia (prywatność) | Webhook Discord nie zna `--silent`: kary nałożone „po cichu” są publikowane na kanale Discord, a DiscordSRV w tej samej sytuacji milczy. Webhook nie obejmuje KICK (zapis tylko w historii), cofnięć ani zmian powodu i nie filtruje treści (DiscordSRV redaguje IP i Markdown); błędy wysyłki widać tylko w logu debug. | `DiscordWebhook.sendPunishmentWebhook` (brak parametru `silent`), wywołania w `DatabaseHandler.addPunishment`/`addMarkedPunishment`; `DiscordSrvNotificationPolicy.render` | Jeden mechanizm powiadomień po zatwierdzeniu decyzji ze wspólną polityką `silent`, redakcji i zestawu zdarzeń (IV.6). |
| U-30 | średnia (bezpieczeństwo) | Panel DscBridgeAPI: wartość `nick` z komendy slash jest wstawiana bez walidacji do szablonu komendy wykonywanej przez **konsolę** (np. nick `Steve --force` dopisuje flagę, a konsola pomija ochronę celu i limity czasu); przyciski panelu w kodzie PunisherX nie sprawdzają roli klikającego (rola sprawdzana tylko przy komendzie slash), kontekst jest wielokrotnego użytku przez 6 h; w historii wykonawcą jest konsola zamiast konta Discord. | `DiscordBridge.startDscBridge` (`registerInteractionHandler`, `applyPlaceholders`, `dispatchServerCommand`); analiza kodu — kontrola ról po stronie DscBridgeAPI niezweryfikowana | Panel wywołuje przypadek użycia core z wykonawcą = tożsamość Discord, walidacją celu i kontrolą uprawnień przy każdej interakcji; do tego czasu domyślnie wyłączony (IV.6). |
| U-31 | średnia | `config.yml` ma dwie niezależne kopie w pamięci zapisywane całymi plikami: BoostedYAML (`cfg`, presety GUI) i Bukkit (`config`, `/setjail`, `/setunjail`, `ConfigGUI`). Presety aktualizują też widok Bukkit, ale nie odwrotnie — np. `/setjail`, a potem edycja presetu zapisuje plik ze starą lokalizacją więzienia; zmiana znika po reloadzie/restarcie. | `PunishPresetManager.persist`, `ConfigGUI`, `ConfigGuiSettings.save`, `SetjailCommand`, `SetSpawnCommand`; analiza kodu (do potwierdzenia testem w IV.5) | Jeden model konfiguracji z jednym zapisem; dane zmieniane w grze poza plikiem administratora (IV.5). |
| U-32 | średnia | „Usuń dane gracza” w GUI wymaga tylko `punisherx.cmd.clear_all`, wyrzuca gracza i trwale kasuje kary, **całą historię** i pamięć IP bez audytu i kopii (a pomija notatki, zgłoszenia, `bridge_events` — U-23). `/clearall` nie kasuje historii, więc to samo uprawnienie daje w GUI znacznie szerszą operację. | `ConfirmDeleteGUI`, `PlayerActionGUI`, `DatabaseHandler.deletePlayerData` | Usunięcie danych gracza jako operacja core z osobnym uprawnieniem, potwierdzeniem, audytem i kompletnym zakresem (P0.4 retencja). |
| U-33 | niska | GUI: przycisk „cofnij” pokazuje aktywne kary bez `punisherx.cmd.check` (wymaganego przez przycisk „aktywne kary” do tego samego widoku); notatki i szybkie kary wykonywane jako komendy tekstowe (`performCommand`); ok. 38 tekstów na sztywno po angielsku i nawigacja `AdminListGUI` po polsku; powód i operator wstawiane do MiniMessage bez ucieczki; `BanListGUI`/`JailListGUI` nieużywane; statystyki z `world/stats` (ścieżka na sztywno). | klasy `gui/**`, `PlayerStats.kt` | Każda akcja sprawdza uprawnienie w core przy wykonaniu; teksty jako klucze komunikatów; dane jako tekst (IV.3). |
| U-34 | niska | Martwe integracje (Vault/VaultUnlocked — kod zakomentowany, MiniPlaceholders — samo wykrycie, LPC — tylko deskryptor) oraz zgłaszanie braku opcjonalnych pluginów (Paper: EssentialsX zawsze, obie edycje: PlaceholderAPI, MiniPlaceholders) jako ostrzeżeń **i błędów do FastStats**. | `HookHandler` obu edycji, `paper-plugin.yml`, `plugin.yml` | Integracje opcjonalne bez fałszywych błędów; usunięcie martwych deklaracji (IV.6). |
| U-35 | niska (wydajność) | PlaceholderAPI wykonuje zapytania SQL synchronicznie w `onPlaceholderRequest` (zwykle wątek główny, odświeżanie tablic wyników), bez cache; `*_remaining_time` zwraca pusty tekst dla kar bezterminowych; listy kar dowolnego gracza dostępne przez sufiks `_<nick>`. | `PlaceholderHandler` | Odczyt z cache stanu kar (II.8); jawna semantyka „bezterminowo”; decyzja o placeholderach innych graczy (IV.6). |
| U-36 | średnia (prywatność) | Dwa kanały telemetrii o różnych przełącznikach: `stats.enabled` (SyntaxCore) i FastStats (metryki + błędy), przy czym PunisherX sam dopisuje `submitMetrics=true` do współdzielonej konfiguracji FastStats; brak opisu wysyłanych danych w dokumentacji. | `FastStatsBridge`, `FastStatsConfigMigrator`, `config.yml` `stats`, JAR SyntaxCore | Jeden nadrzędny przełącznik, opis danych, brak modyfikacji konfiguracji innych komponentów (P0.4). |
| U-37 | niska | Reload: pełna reinicjalizacja z zamknięciem i ponownym otwarciem bazy; błąd inicjalizacji wyłącza plugin; aliasy i komendy nie są przeładowywane; reload datapacków (`/minecraft:reload`) uruchamia reload PunisherX (Paper; Spigot reaguje na `/reload`). | `PunisherX.onReload/reloadMyConfig`, `PluginInitializer.registerCommands`, `ReloadListener` | Jawny zakres reloadu; zmiany wymagające restartu zgłaszane wprost; brak powiązania z reloadem zasobów serwera (IV.5). |
| U-38 | niska | Backup zawsze do `dump/backup.sql` (nadpisywany bez historii); plik zawiera dane osobowe bez informacji dla administratora. | `DatabaseHandler.exportDatabase`, `DatabaseBackup` | Pliki kopii z datą, opis zawartości i retencji (VII.1, P0.4). |
| U-39 | niska | API 1.x: błąd bazy daje pustą listę lub `false` (np. `isMuted`); ujawnia wewnętrzny `PunishmentData` z kodowaniem czasu Jail; notatki personelu dostępne dla każdego pluginu; artefakt Maven to cały JAR Paper. | `PunisherXApiImpl`, `PunishmentData`, `build.gradle.kts` (`publishing`) | Osobny artefakt `punisherx-api` bez klas implementacji, wyniki z błędami, kontrola dostępu do danych wrażliwych (III.6). |
| U-40 | niska | Tłumaczenia niekompletne i rozjechane między edycjami (od 1 do 34 brakujących kluczy wobec EN, klucze nadmiarowe w KO/PL); niespójny kod języka ukraińskiego (`UK` w komentarzu, `ua` w pliku). | skrypt porównujący klucze-liście `lang/messages_*.yml` obu edycji | Test kompletności tłumaczeń wobec EN; jeden zestaw plików (IV.5; różnice między edycjami — PAPER-SPIGOT-DIFF.md §11). |

## 31. Podsumowanie decyzji części 3 dla P0.4 i kolejnych etapów

Do zapisania w `DECISIONS.md` (P0.4) jako decyzje zatwierdzone przez agenta:

19. Widoki (GUI, dialog, książka, czat, panel Discord) są cienkimi klientami przypadków użycia core: nie zawierają
    reguł kar, nie wykonują komend tekstowych jako API, każda akcja sprawdza uprawnienie w core w chwili wykonania.
    Wybór widoku: jeden klucz na funkcję (`AUTO|GUI|DIALOG|BOOK|CHAT`) z jawnym fallbackiem wg katalogu możliwości.
20. GUI ekwipunku i książki w `punisherx-bukkit` (IV.3), dialogi w `punisherx-paper` (IV.4) z refleksyjną izolacją
    nowszego API; żaden z nich nie jest rejestrowany na proxy.
21. „Usuń dane gracza” jako jedna operacja core z osobnym uprawnieniem, potwierdzeniem, audytem i pełnym zakresem
    danych (zasady retencji — P0.4).
22. Konfiguracja: jeden model i jeden zapis atomowy na plik; dane zmieniane w grze (lokalizacje Jail, presety, lista
    ukrytych graczy) przechowywane poza `config.yml` administratora; walidacja przed startem/reloadem zachowana;
    migracje konfiguracji wersjonowane z kopią (wzorzec 1.x), migracja 1.x→2.0 jako jawne narzędzie (VII.1).
23. Integracje jako opcjonalne adaptery z testem „plugin nieobecny”; brak opcjonalnego pluginu nie jest błędem;
    martwe integracje (Vault, VaultUnlocked, MiniPlaceholders, LPC) usunięte, o ile IV.6 nie dostarczy funkcji.
24. Powiadomienia (webhook, DiscordSRV, proxy) jako subskrybenci zdarzeń po zatwierdzeniu decyzji, ze wspólną
    polityką `silent`, redakcji danych i zestawu zdarzeń (polityka DiscordSRV 1.x jako punkt wyjścia).
25. Panel DscBridgeAPI: wywołanie core z wykonawcą = tożsamość Discord, walidacją celu i kontrolą ról przy każdej
    interakcji; do czasu spełnienia tych warunków integracja domyślnie wyłączona.
26. PlaceholderAPI: identyfikatory `prx_*` zachowane dla zgodności, odczyt wyłącznie z cache stanu kar.
27. Telemetria: jeden nadrzędny przełącznik, udokumentowany zakres danych, brak modyfikacji konfiguracji innych
    komponentów, zgłaszanie tylko rzeczywistych wyjątków (rozstrzygnięcie prywatności — P0.4).
28. Reload: jawny zakres (konfiguracja, języki, szablony, integracje), bez restartu połączenia z bazą przy
    niezmienionych ustawieniach bazy, zmiany wymagające restartu zgłaszane wprost; brak automatycznego reloadu
    przy reloadzie zasobów serwera (`/minecraft:reload`).
29. Backup: pliki kopii z datą (bez nadpisywania), opis zawartości, bezpieczny parser `INSERT` 1.x jako wzorzec,
    jawny tryb importu; część narzędzia migracji (VII.1).
30. API: osobny artefakt `punisherx-api` bez klas implementacji (zgodnie z §3.2 strategii), wyniki rozróżniające
    „brak” od „błędu”, dostęp do notatek personelu za zgodą administratora; ocena fasady starego API odczytowego
    w III.7 na podstawie API-01…API-06.
31. Języki: EN źródłem kluczy, test kompletności tłumaczeń, wszystkie teksty interfejsu jako klucze komunikatów,
    jeden zestaw plików dla platform (różnice między edycjami i klucze brakujące w kodzie — PAPER-SPIGOT-DIFF.md §11, U-65…U-67).

---

# Część 4 — tożsamość, ograniczenia IP, Jail (P0.2d)

Punkt odniesienia i legenda jak w §0. Dodatkowe źródła tej części: pakiet `identity/**` obu edycji
(`PlayerIdentity.kt`, `IdentityRegistryStore.kt`, `IdentityCommands.kt`, `ModerationTarget.kt`, w Paper także
`PunisherIdentityMigrationStore.kt` i `PunisherXIdentityMigrationService.kt`), `players/PlayerIPManager.kt`,
`players/GeoIPHandler.kt`, `permissions/IpVisibility.kt`, `listeners/{PlayerJoinListener,LegacyLoginListener,ModernLoginListener}.kt`
(Paper: `ModernLoginListener` w zestawie `paperModern`), `basic/{PunishmentCache,PunishmentChecker,JailUtils,JailClock}.kt`,
`commands/{JailCommand,UnjailCommand,SetjailCommand,SetSpawnCommand,BanIpCommand,UnBanComman,CheckCommand,HistoryCommand}.kt`,
`databases/DatabaseHandler.kt` (zakres `server`, `updateJailClock`, `playercache`), `PunisherX.kt` (rejestr sesji,
usługa migracji), sekcje `config.yml`: `server`, `playerCache`, `jail`, `unjail`, `privacy`, `geoDatabase`, `identity`;
wiki `COMMANDS.md`, `CONFIGS.md`. Bridge: `BridgeDatabase.kt` (Velocity), `BridgeBanRepository.kt` (BungeeCord),
`PunisherXVelocityBridge.kt` @ `4e05f3f` (odczyt; pełna analiza bridge — [BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md)).

Testy tej części: `PlayerIdentityTest` (4, P+S), `IdentityRegistryStoreTest` (7, P+S), `IdentityConfigurationPreflightTest`
(7, P+S), `IdentityBackupTest` (1, P+S), `OfflineIdentityTest` (1, P), `UnconfirmedIdentityCommandTest` (1, P),
`PunisherIdentityMigrationStoreTest` (1, P), `IpVisibilityTest` (7, wspólny `tests/server`), `BanIpCommandTest` (P),
`JailClockTest` (2, P+S), `JailClockDatabaseTest` (3, wspólny), `JailUtilsTest` (3, P), kontrakt `K` (BANIP, Jail offline,
brak lokalizacji, nieudany zapis oznaczonego Jail, `unmark` przy drugim aktywnym Jail).

Ustalenie U-54 (format IPv6 w bridge) potwierdzono uruchomieniem: `InetAddress.getByName("2001:db8::1").getHostAddress()`
w JDK zwraca `2001:db8:0:0:0:0:0:1`, a PunisherX zapisuje BANIP w formie Guava `2001:db8::1`. Pozostałe ustalenia
pochodzą z analizy kodu (kolumna „Dowód”); te, które zależą od czasu (wygasanie wpisów Caffeine) lub od kolejności
zdarzeń w sieci, oznaczono „do potwierdzenia testem” — testy regresji powstaną razem z kodem 2.0 (II.1, II.6, IV.2).

Kolumna „Proxy 2.0” wynika z tabeli §4.3 strategii: tożsamość, obserwacje IP, relacje kont i GeoIP — **tak** dla
wiarygodnych danych dostępnych w proxy; Jail, unjail, zegar Jail i miejsce powrotu — **nie** (delegacja wyłącznie
w trybie sieciowym z backendem, Skok VI).

## 32. Tożsamość gracza

Model 1.x (identyczny kod w obu edycjach poza migracją kont, TZ-08): konto to para **realm + UUID**; nick i adres nigdy
nie są zastępczym identyfikatorem konta. Baza jest trwale związana z jedną domeną tożsamości (`realm:online` albo
`realm:offline`) w tabeli `player_identity_domain`; serwer o innej domenie nie wystartuje na tej bazie.

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Bridge | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|---|
| TZ-01 | Autorytet tożsamości (`identity.authority`) | `auto` (wg `online-mode`), `online` (wymaga `online-mode=true`), `offline` (wymaga `false`), `trusted-proxy` (jawne oświadczenie administratora, że UUID pochodzą z uwierzytelnionego przekazywania proxy). Walidacja przy starcie i w preflight; błędna wartość blokuje start. | tak | tak | brak modelu: używa UUID nadanego przez proxy | `PlayerIdentityTest`, `IdentityConfigurationPreflightTest` | `trusted-proxy` jest tylko deklaracją — 1.x nie sprawdza konfiguracji przekazywania (U-46). | zachować; poprawić U-46 (sprawdzenie możliwe dla platformy, jawne ostrzeżenie) | tak (autorytetem jest samo proxy) |
| TZ-02 | Realm i wiązanie bazy (`identity.realm`, `player_identity_domain`) | Pusty realm: tryb online → `online`, offline/trusted-proxy → wartość `server` (lub `network`). Pierwsze zatwierdzone wiązanie wygrywa przy równoległym starcie wielu backendów; kolejne serwery dziedziczą realm z bazy; jawny realm musi zgadzać się z zapisanym; przestrzeni online/offline nie można mieszać. | tak | tak | brak — bridge nie czyta `player_identity_domain` (U-55) | `IdentityRegistryStoreTest` (7), `IdentityBackupTest` | — | zachować koncepcję (wymóg §6 Skok II); w 2.0 realm jako pole modelu tożsamości, nie tylko wiązanie całej bazy (II.1) | tak |
| TZ-03 | Rozpoznanie celu komendy | Kolejno: literał IP (TZ-07; tylko komendy przyjmujące IP), UUID w zapisie kanonicznym (wielkość liter dowolna), nick 3–16 znaków `[A-Za-z0-9_]` **wyłącznie z bieżących sesji na tym serwerze**. Wynik: rozpoznany / nieznany / niejednoznaczny (dwie sesje o tym samym nicku bez względu na wielkość liter) / niedostępny (rejestr nie gotowy). Brak rozpoznania → komunikat `identity_unconfirmed`/`identity_ambiguous`/`identity_unavailable` **przed** jakimkolwiek efektem. Brak zapytań do Mojang, historii, cache IP czy syntetycznych UUID offline. | tak | tak | — | `PlayerIdentityTest`, `OfflineIdentityTest`, `UnconfirmedIdentityCommandTest` (P) | Cel offline lub na innym serwerze sieci wymaga pełnego UUID (wiki `COMMANDS.md`); dla `/unban` praktycznie zawsze UUID (U-53). | zachować regułę „nick nie jest identyfikatorem”; poprawić U-53: jawne, potwierdzane wyszukiwanie w rejestrze obserwacji (II.1) | tak |
| TZ-04 | Audyt wyboru celu | `auditIdentityChoice`: wykonawca, wejście, realm, UUID, źródło — **tylko log debug**. | tak | tak | — | brak | Brak trwałego śladu, kto i na jakiej podstawie wybrał konto. | poprawić: źródło rozpoznania celu zapisywane w decyzji kary (II.1, II.2) | tak |
| TZ-05 | Rejestr obserwacji (`player_identities`) | Przy wejściu (asynchronicznie) zapis `realm, UUID, nick, autorytet, czas` z kontrolą wersji (CAS, 5 prób); starsza obserwacja nie nadpisuje nowszej; ten sam nick u dwóch UUID nie scala kont. **Nieużywany do rozpoznawania celów** (celowo). | tak | tak | — | `IdentityRegistryStoreTest` | Dane zbierane, ale bez użytku i bez retencji (U-53, P0.4). | zachować jako źródło podpowiedzi i jawnie potwierdzanego wyboru; retencja wg P0.4 | tak |
| TZ-06 | Zakres kar (`server`) | Każda kara ma `server` = zakres zapisującego serwera; odczyt na serwerze o zakresie `X` widzi `X` i `network` (zakres `network` widzi wszystko). Zakres dotyczy także BANIP, Jail i zegara Jail. | tak | tak | tylko `server = 'network'` | K („typ i zakres”) | Zakres jest tekstem z konfiguracji serwera — brak rejestru zakresów i walidacji literówek; bridge ignoruje kary lokalne (zgodnie z założeniem). | zachować semantykę „lokalny / sieciowy”; zakresy i identyfikatory serwerów jako jawny model (VI.1) | tak |
| TZ-07 | Cel IP (`ModerationTarget.IpTarget`) | `canonicalIp`: wyłącznie literał IPv4/IPv6 (Guava `InetAddresses`), bez DNS, zapis kanoniczny (skrócony IPv6). Przy starcie `normalizeActiveAddresses` normalizuje aktywne BANIP i nieprzetworzone `bridge_events` (historia nietknięta). | tak | tak | **brak normalizacji** (U-54) | `IdentityRegistryStoreTest` (IPv6), `BanIpCommandTest` | Adres IPv4-mapped (`::ffff:a.b.c.d`) Guava sprowadza do IPv4 (`a.b.c.d`) — sprawdzone uruchomieniem (Guava 33.6). | zachować (jedna funkcja kanonizacji w common, używana przez wszystkie platformy); poprawić U-54 | tak |
| TZ-08 | Migracja tożsamości konta (`PunisherXIdentityMigrationService`) | Tylko Paper: usługa w Bukkit ServicesManager (brak komendy) dla zewnętrznego narzędzia. `inspect` / `migrate` / `rollback` z identyfikatorem migracji: w jednej transakcji SERIALIZABLE (poza SQLite) zamienia UUID w `punishments`, `punishmenthistory`, `punishment_marks`, `punishment_templates`, `reports` (zgłaszający i podejrzany), `bridge_events`, `staff_notes`, z dziennikiem pozycji (`punisherx_identity_migration_items`) umożliwiającym dokładne wycofanie; osobno pamięć IP i `jail_cache.json` z kopiami w `identity-migration-backups/<id>/`. Kolizja celu w cache Jail → `BLOCKED`. | **tak** | **brak** | — | `PunisherIdentityMigrationStoreTest` (P) | Spigot nie ma odpowiednika (§2.1 strategii). Zakres pomija m.in. `player_identities`, `punishment_undos`, `ip-privacy.yml` i `privacy.ip.hidden_players` (U-56). Trzy magazyny bez wspólnej transakcji — kompensacja przy błędzie. | przenieść do core/storage jako jedna operacja dla wszystkich platform z pełnym zakresem danych (II.1, VII.1); kontrakt usługi dla integracji — III.6 | tak |
| TZ-09 | Kopia i import bazy a domena | Eksport zawiera etykietę domeny; import do bazy o innej domenie lub bez etykiety jest odrzucany atomowo. | tak | tak | — | `IdentityBackupTest` (P+S) | — | zachować (VII.1) | tak |

Decyzja (tożsamość): **zachować i rozszerzyć** — model realm + UUID + autorytet trafia do core (II.1) jako jedyne
miejsce rozpoznawania celów dla komend, GUI, API i proxy; nick nigdy nie jest identyfikatorem; wybór konta spoza
bieżących sesji tylko jako jawnie potwierdzony wynik z rejestru obserwacji; migracja kont jako operacja core.

## 33. Adresy IP, obserwacje i powiązane konta

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Bridge | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|---|
| IP-01 | Egzekwowanie BANIP przy logowaniu | Paper ≥ 1.21.7: `AsyncPlayerPreLoginEvent` (decyzja) + `PlayerConnectionValidateLoginEvent` (ponowne odrzucenie z cache decyzji 30 s); Paper < 1.21.7: `PlayerLoginEvent` (synchronicznie, U-57); Spigot: `AsyncPlayerPreLoginEvent`. Adres z `event.address` (po przekazaniu przez proxy), kanonizowany; dopasowanie aktywnych BAN (UUID) i BANIP (adres) w zakresie serwera. Baza niegotowa → odmowa; błąd zapytania → wpuszczenie (U-14). | tak | tak | tak: `remoteAddress` klienta, tylko zakres `network` | K, `BanIpCommandTest` | Brak kontroli, czy adres pochodzi z przekazywania proxy (U-46). | zachować; poprawić U-14, U-46 | tak |
| IP-02 | Pamięć IP (`PlayerIPManager`) | Przy każdym wejściu (po logowaniu) asynchronicznie: rekord `nick\|UUID\|IP\|„miasto, kraj”\|czas` szyfrowany AES i zapisany w pliku `cache` (domyślnie, osobno na każdym serwerze) lub w tabeli `playercache` (`playerCache.storage: database`, wspólnie dla serwerów jednej bazy). Jeden rekord na parę UUID–IP; ponowne wejście z tym samym adresem przepisuje cały zbiór. | tak | tak (zapis nieatomowy) | brak | brak testów jednostkowych | Pozorne szyfrowanie stałym kluczem (U-41), brak retencji (U-42), utracone aktualizacje przy wspólnej bazie i koszt O(n) (U-43), usuwanie nie działa w trybie `database` (U-44). Paper zapisuje plik atomowo (plik tymczasowy + przeniesienie), Spigot nie. | poprawić: obserwacje IP jako dane storage z indeksem, retencją i kontrolą dostępu (II.1, II.6, P0.4); migracja pliku `cache` 1.x (VII.1) | tak (obserwacje z proxy są wiarygodne) |
| IP-03 | BANIP gracza i „powiązane konta” | `/banip <gracz\|uuid>` i szablony: ban **wszystkich adresów kiedykolwiek** zapisanych dla UUID, po jednym wierszu na adres, bez okna czasu, listy i potwierdzenia. Brak funkcji wyszukiwania kont na tym samym adresie (`getPlayersByIP` służy tylko do decyzji o ukryciu IP). BANIP adresu blokuje każde konto z tego adresu, ale wyrzuca tylko wskazanego gracza online. | tak | tak | egzekwuje wszystkie wiersze BANIP | K (wszystkie IP, deduplikacja w szablonie), `BanIpCommandTest` | U-47. W trybie `file` lista adresów zależy od serwera, na którym wydano komendę. | poprawić: rozszerzenie na adresy i konta powiązane jawne, ograniczone (okno czasu, lista), potwierdzane; współdzielony adres nie jest dowodem tożsamości (§6 Skok II, II.6) | tak |
| IP-04 | Odczyty IP po nicku | `/check` i `/history` pokazują IP i lokalizację z **najnowszego rekordu o tym nicku** (nie UUID); `/unban <nick>` bez bana konta zdejmuje BANIP adresów zapisanych dla nicku; listy GUI (`PlayerListGUI`, `AdminListGUI`) — też po nicku. | tak | tak | — | K („unban by name never reveals resolved IP”) | U-45. | poprawić: wszystkie odczyty IP po realm + UUID (II.1) | tak |
| IP-05 | GeoIP (MaxMind GeoLite2-City) | Klucz `geoDatabase.licenseKey`; jednorazowe pobranie archiwum przy starcie, jeśli brak pliku (klucz w URL), potem bez aktualizacji; wyszukiwanie miasta i kraju przy każdym wejściu (asynchronicznie). Brak klucza → ostrzeżenie, funkcja wyłączona. | tak (błędy zgłaszane do FastStats) | tak (zgłaszanie zakomentowane) | brak | brak | U-58. Domyślna wartość `LICENSEKEY` jest traktowana jak klucz (próba pobrania i błąd 401). | zachować jako opcjonalną integrację (IV.6), z aktualizacją bazy i jawną informacją o przetwarzaniu (P0.4) | tak (dane z proxy) |
| IP-06 | Widoczność IP (`IpVisibility`) | `privacy.ip.enabled` (globalny wyłącznik, także dla konsoli), `privacy.ip.restrict_operators` (OP potrzebuje jawnie nadanego `punisherx.view_ip`), `privacy.ip.hidden_players` (UUID lub nicki), jawnie nadane `punisherx.privacy.hide_ip` (preferencja zapamiętywana w `ip-privacy.yml` przy wejściu i wyjściu — działa też offline). Adres współdzielony z chronionym kontem jest ukrywany (`[hidden]`). Polityka prezentacji — nie wpływa na egzekwowanie. | tak | tak | — | `IpVisibilityTest` (7), `PrivacyConfigMigrationTest`, K | Ochrona po nicku w `hidden_players` przenosi się na nowego właściciela nicku; zapis pliku przy każdym wejściu/wyjściu (U-57). | zachować regułę (dobry wzorzec 1.x); przenieść do core jako polityka dostępu do danych wrażliwych, ochrona po UUID; reguły w P0.4 | tak |
| IP-07 | Diagnostyka `/cache` | Wypisuje do logu konsoli wszystkie odszyfrowane rekordy (C-27). | tak | tak | — | brak | Pełny zrzut danych osobowych do logu serwera, z pominięciem `IpVisibility`. | przenieść do `/prx diag` bez wypisywania adresów (liczniki, stan) — dane osobowe tylko przez widoki z kontrolą dostępu | tak |
| IP-08 | Usuwanie danych IP | Tylko „usuń dane gracza” w GUI (U-32) — usuwa rekordy UUID z pamięci IP. | tak | tak | — | brak | W trybie `database` nie działa (U-44). | poprawić: część operacji „usuń dane gracza” w core (decyzja 21) i retencji (P0.4) | tak |

Decyzja (IP): **poprawić** — obserwacje adresów to dane osobowe przechowywane przez storage (indeks po realm + UUID
i po adresie, czas pierwszej/ostatniej obserwacji, retencja), z dostępem wyłącznie przez politykę widoczności core;
pozorne szyfrowanie zastąpione kontrolą dostępu i minimalizacją; BANIP i relacje kont zgodnie z §6 Skok II.

## 34. Jail

Jail to specjalizacja backendowa (§4.1, §6 Skok IV strategii): stan kary w bazie (`punishments`/`punishmenthistory`,
typ `JAIL`), a stan świata lokalnie na serwerze: jedno więzienie (środek + promień) w `config.yml` i miejsce powrotu
w `jail_cache.json` + pamięci (Caffeine).

| ID | Funkcja | Zachowanie 1.x | Paper | Spigot | Bridge | Testy | Różnice / uwagi | Decyzja 2.0 | Proxy 2.0 |
|---|---|---|---|---|---|---|---|---|---|
| J-01 | Miejsce więzienia (`/setjail <promień>`, GUI `ConfigGUI`) | Jedno więzienie na serwer: pozycja gracza + promień > 0 zapisane w `jail.location`/`jail.radius` w `config.yml` (zapis Bukkit, U-31). Paper zapisuje nazwę świata i klucz `namespace:key`, Spigot tylko nazwę. | tak | tak | — | `JailUtilsTest` (P) | Różnica techniczna (klucze światów Paper). Wartość domyślna w pliku (`world`, 100/64/200) wygląda na skonfigurowaną. | zachować; lokalizacje jako dane backendu poza `config.yml` administratora (decyzja 22, IV.2); wiele więzień — poza zakresem 2.0.0 | nie |
| J-02 | Miejsce zwolnienia (`/setunjail`, `unjail.spawn_type_select`) | Źródła w kolejności: wybrane w `set` (`unjail` = `unjail.unjail_location`, `last_location` = miejsce sprzed kary z `jail_cache.json`, `bed`, `essx` = spawn EssentialsX, `world` = spawn pierwszego świata), potem stare klucze i domyślna kolejność; dla każdego kandydata szukane najbliższe bezpieczne miejsce (Folia: bez skanu — wynik bez sprawdzenia). | tak | tak (EssentialsX sprawdzany przed użyciem) | — | `JailUtilsTest` (Folia) | Folia może teleportować w niebezpieczne miejsce; brak informacji, które źródło użyto. | zachować listę źródeł; jawny wynik „brak bezpiecznego miejsca”; Folia — bezpieczne wyszukiwanie w wątku regionu (IV.8) | nie |
| J-03 | Nałożenie Jail | Komenda, szablon, GUI: gracz online — teleport do więzienia i tryb `ADVENTURE` **przed** zapisem; potem zapis kary (+ historia), wpis do cache z miejscem powrotu, komunikaty, akcja `jailed`. Gracz offline lub na innym serwerze — tylko zapis; przy `online_time_only` kara startuje wstrzymana. Brak lokalizacji więzienia → koniec bez komunikatu (U-27). | tak | tak (bez limitu czasu, U-6) | — | K (offline, brak lokalizacji, nieudany zapis oznaczonego) | Nieudany zapis bez `--mark` zostawia gracza w więzieniu w trybie Adventure bez kary (U-50); `--mark` przywraca miejsce i tryb. | poprawić: najpierw trwała decyzja w core, potem efekt świata z jawnym wynikiem efektu (rozdział decyzja/efekt — II.8, IV.2) | nie |
| J-04 | Stan lokalny Jail (`PunishmentCache`) | `jail_cache.json` (UUID → koniec kary, miejsce powrotu) wczytywany przy starcie do Caffeine z `expireAfterAccess(1 h)` i limitem 1000 wpisów; plik przepisywany w całości przy każdej zmianie (nieatomowo). | tak | tak (bez klucza świata) | — | K („unmark leaves another active jail”), `JailUtilsTest` | Wpisy graczy offline wypadają z pamięci po godzinie (U-48). Stan dubluje koniec kary z bazy. | przeprojektować: lokalny stan świata (tylko miejsce powrotu i poprzedni tryb gry) w trwałym magazynie backendu; stan kary wyłącznie z core/cache stanu kar (II.8, IV.2) | nie |
| J-05 | Egzekwowanie w trakcie kary | Ruch (`PlayerMoveEvent`): wyjście poza promień → teleport do środka i komunikat; komendy: blokada poza `jail.allowed_commands` (`*` = wszystkie) przy `jail.restrictions.commands`, `punisherx.bypass.jail` zwalnia z blokady; czat: jak MUTE przy `jail.restrictions.mute`; pasek akcji z odliczaniem. | tak | tak | — | brak testów blokady komend i ruchu Jail | Komendy i czat — zapytanie SQL na każde zdarzenie (U-26); ruch — z cache Jail. | zachować reguły; odczyt stanu z cache stanu kar (II.5, II.8) | nie |
| J-06 | Zegar Jail (`jail.online_time_only`) | `false`: odliczanie czasu rzeczywistego. `true`: przy wyjściu gracza (i przy wyłączeniu pluginu dla graczy online) koniec kary zapisywany jako ujemna pozostała długość (`endTime < -1`), przy wejściu wznawiany; odczyty pokazują termin „jakby wznowiony”. Kara nałożona na gracza nieobecnego na tym serwerze startuje wstrzymana. Przełącznik w `ConfigGUI` blokowany przy aktywnych karach Jail. | tak | tak | nie dotyczy | `JailClockTest` (2, P+S), `JailClockDatabaseTest` (3) | Kodowanie w `endTime` koliduje z ujemnym czasem z przepełnienia (U-24) i wycieka do API (API-01); brak koordynacji między serwerami i po awarii (U-52). | poprawić: jawny model zegara (stan „wstrzymany”, pozostały czas, wersja) w core, migracja kodowania 1.x (VII.1); semantyka w sieci — VI.2 | nie |
| J-07 | Wejście gracza | Wznowienie zegara; jeśli aktywny Jail — wpis do cache (miejsce powrotu = bieżąca pozycja, gdy brak wpisu w pamięci), teleport do więzienia i `ADVENTURE`; jeśli brak kary, a gracz stoi w promieniu więzienia — teleport do miejsca zwolnienia i `SURVIVAL`. Brak lokalizacji więzienia lub zwolnienia → ostrzeżenie w logu i zgłoszenie błędu do FastStats przy **każdym** wejściu (U-51). | tak | tak | — | brak | — | zachować przywracanie po restarcie/wejściu (wymóg §6 Skok IV); poprawić U-48, U-51 | nie |
| J-08 | Koniec kary | Wykrywany wyłącznie przy ruchu gracza online po terminie: usunięcie najnowszego wiersza JAIL, teleport wg J-02, tryb `SURVIVAL`, komunikat do gracza i do posiadaczy `punisherx.see.unjail` (sprawdzane bezpośrednio `hasPermission`). Gracz offline — sprzątanie przy wejściu (J-07). | tak | tak | — | brak | Stojący gracz pozostaje w więzieniu po terminie; tryb gry zawsze `SURVIVAL` (U-49). | poprawić: wygaśnięcie wyliczane z czasu i zwolnienie z harmonogramu, przywrócenie poprzedniego trybu gry (IV.2) | nie |
| J-09 | `/unjail <gracz>` (D-04) | Wymaga wpisu w **pamięci** cache (nie w bazie); gracz online — teleport do miejsca zwolnienia, `SURVIVAL`, potem usunięcie kary (najnowszy wiersz JAIL) i wpisu cache; offline — tylko usunięcie. Bez audytu (U-17). | tak | tak | — | `RemovalCommandSilentTest` | Po wypadnięciu wpisu z pamięci (U-48) odpowiada „gracz nie jest ukarany”, choć kara trwa. | poprawić: cofnięcie przez core (II.7) niezależne od stanu lokalnego; efekt świata przy najbliższym wejściu, jeśli gracz offline | nie |
| J-10 | Jail w sieci serwerów | Kara z zakresem `server`; każdy backend ze wspólną bazą egzekwuje ją we **własnym** więzieniu; miejsce powrotu tylko na serwerze, który je zapisał; zegar wstrzymywany/wznawiany przez wyjścia i wejścia na dowolnym serwerze zakresu. | tak | tak | nie egzekwuje | brak | U-52 (kolejność zdarzeń przy przejściu między serwerami). | zachować semantykę lokalnego efektu; delegacja i zegar w sieci — VI.1, VI.2 | nie (delegacja — Skok VI) |
| J-11 | Migracja konta a Jail | Paper: przeniesienie wpisu `jail_cache.json` w ramach TZ-08 z kopią; kolizja z istniejącym wpisem celu blokuje migrację. | tak | brak | — | `PunisherIdentityMigrationStoreTest` (pośrednio) | jak TZ-08 | jak TZ-08 | nie |

Decyzja (Jail): **zachować funkcję, przeprojektować stan** — core zna istnienie, czas i stan zegara kary Jail; warstwa
`punisherx-bukkit` (IV.2) przechowuje wyłącznie lokalny stan świata (miejsce powrotu, poprzedni tryb gry, lokalizacje
więzienia i zwolnienia) w trwałym magazynie bez obiektów Bukkit, wykonuje efekty i raportuje ich wynik; zwolnienie
z harmonogramu, nie z ruchu gracza; restart, wejście, wyjście i koniec kary pokryte testami (kryterium §6 Skok IV).

## 35. Różnice Paper / Spigot w tej części

| Obszar | Paper | Spigot | Klasyfikacja (pełna klasyfikacja kodu: [PAPER-SPIGOT-DIFF.md](PAPER-SPIGOT-DIFF.md)) |
|---|---|---|---|
| Migracja kont (TZ-08, J-11) | usługa + magazyn + kopie IP/Jail | brak | funkcjonalna — brak odpowiednika |
| Logowanie (IP-01) | dwa nasłuchy (≥ 1.21.7: pre-login + walidacja; starsze: `PlayerLoginEvent`) | `AsyncPlayerPreLoginEvent` | techniczna (API platformy); dla starszego Paper — wydajnościowa (U-57) |
| Światy (J-01, J-02, J-04) | klucz `namespace:key` + nazwa, Folia bez skanu bezpieczeństwa | tylko nazwa świata | techniczna |
| Limit czasu Jail (J-03) | `punisherx.max.jail` | brak (U-6) | błąd Spigot |
| Zapis pamięci IP (IP-02) | atomowy | nieatomowy | błąd Spigot (utrata pliku przy awarii zapisu) |
| GeoIP (IP-05) | błędy zgłaszane do FastStats | zgłaszanie zakomentowane | techniczna / polityka telemetrii (U-36) |
| Spawn EssentialsX (J-02) | bez sprawdzenia dostępności | sprawdzenie przed użyciem | błąd Paper (niewielki — źródło pomijane po `null`) |

## 36. Ustalenia części 4 (błędy i niespójności 1.x)

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-41 | **wysoka (prywatność)** | Pamięć IP jest „szyfrowana” kluczem `1234567890ABCDEF` wpisanym w kod (o ile nie ustawiono nieudokumentowanej zmiennej środowiskowej `AES_KEY`), transformacją `AES` (w JDK: ECB, deterministyczna). Każdy z dostępem do pliku `cache`, tabeli `playercache` lub kopii bazy odczyta nicki, UUID, IP i lokalizacje; wiki opisuje dane jako „szyfrowane IP”. Zmiana `AES_KEY` po fakcie czyni stare rekordy nieczytelnymi (błąd w logu i zgłoszenie do FastStats dla każdej linii przy każdym odczycie). | `PlayerIPManager.generateKey/encrypt/decrypt`, wiki `CONFIGS.md` | Ochrona danych IP przez kontrolę dostępu, minimalizację i retencję, a nie pozorne szyfrowanie; rzetelny opis w dokumentacji; ewentualne szyfrowanie tylko z kluczem zarządzanym przez administratora (P0.4). |
| U-42 | średnia (prywatność) | Brak retencji obserwacji IP: każda para UUID–IP z geolokalizacją i nickiem przechowywana bezterminowo; jedyny sposób usunięcia to „usuń dane gracza” w GUI (U-32, U-44). | `PlayerIPManager` (brak sprzątania), `config.yml` | Konfigurowalna retencja z wartością domyślną, sprzątanie idempotentnym zadaniem (P0.4, II.1). |
| U-43 | średnia | Każde wejście gracza odczytuje i odszyfrowuje cały zbiór rekordów, a dla znanej pary UUID–IP przepisuje go w całości (tryb `database`: `DELETE` wszystkich wierszy + wstawienie wszystkich w transakcji). `@Synchronized` działa tylko w jednej JVM, więc serwery dzielące bazę mogą wzajemnie skasować świeżo dodane rekordy (utracona aktualizacja). Odczyty (`/check`, `/history`, panel, ukrywanie IP dla każdej pozycji listy) też są O(n) z deszyfrowaniem. | `PlayerIPManager.savePlayerInfo/readLines`, `DatabaseHandler.replacePlayerCacheLinesTransactional`; analiza kodu (do potwierdzenia testem współbieżności w II.1) | Obserwacje jako wiersze z kluczem i indeksami (upsert), bez przepisywania zbioru; pomiar bazowy kosztu wejścia (P0.3c). |
| U-44 | średnia | `deletePlayerInfo` w trybie `playerCache.storage: database` czyta rekordy z bazy, ale wynik zapisuje do **pliku** `cache`: dane IP w bazie nie są usuwane (GUI zgłasza usunięcie danych gracza), a plik dostaje kopię pozostałych rekordów z bazy. | `PlayerIPManager.deletePlayerInfo` (obie edycje); analiza kodu | Usuwanie danych jako operacja storage z testem dla każdego trybu przechowywania (decyzja 21). |
| U-45 | niska | Odczyty IP po nicku zamiast po UUID: `/check`, `/history` i listy GUI pokazują IP/lokalizację najnowszego rekordu o danym nicku (może należeć do innego konta, które wcześniej używało nicku); `/unban <nick>` bez bana konta zdejmuje BANIP wszystkich adresów zapisanych dla nicku. | `CheckCommand`, `HistoryCommand`, `UnBanComman`, `PlayerListGUI`, `AdminListGUI` (`getPlayerInfoByName`, `getPlayerIPsByName`) | Odczyty danych IP wyłącznie po realm + UUID; cofanie BANIP tylko dla jawnie wskazanych adresów lub zdarzenia (II.6, II.7). |
| U-46 | średnia (bezpieczeństwo sieci) | Adres gracza brany z `event.address` bez kontroli, czy backend za proxy ma włączone przekazywanie adresu. Przy błędnej konfiguracji wszyscy gracze mają adres proxy: BANIP jednego gracza blokuje wszystkich, pamięć IP wiąże wszystkie konta, a „ukrywanie IP” chroni adres proxy. `identity.authority: trusted-proxy` jest wyłącznie deklaracją administratora. | `LegacyLoginListener`, `ModernLoginListener`, `PlayerIPManager.handlePlayerJoin`, `IdentitySettings.create`; analiza kodu | Adapter platformy raportuje, czy adres i UUID pochodzą z uwierzytelnionego przekazywania (gdy platforma to udostępnia); BANIP adresu proxy/pętli zwrotnej odrzucany; test „prawidłowy adres za proxy” (§7 strategii, II.6, V.2). |
| U-47 | średnia | BANIP gracza obejmuje wszystkie adresy kiedykolwiek zaobserwowane dla UUID — bez okna czasu, bez listy przed zatwierdzeniem i bez potwierdzenia — w tym adresy dzielone (szkoła, CGNAT, VPN), co blokuje osoby trzecie; w trybie `file` zestaw adresów zależy od serwera wykonującego komendę. | `BanIpCommand`, `PunishCommand` (BANIP z szablonu), `PlayerIPManager.getPlayerIPsByUUID` | Rozszerzanie na adresy i konta powiązane jawne, ograniczone i potwierdzane (§6 Skok II, II.6). |
| U-48 | **wysoka** | Stan lokalny Jail trzymany w Caffeine z `expireAfterAccess(1 h)` (max 1000): wpis gracza offline wypada z pamięci po godzinie bez dostępu (plik zostaje do restartu). Skutki: `/unjail <uuid>` odpowiada „gracz nie jest ukarany”, choć kara w bazie trwa; przy ponownym wejściu brak wpisu w pamięci powoduje zapis bieżącej pozycji (w więzieniu) jako miejsca powrotu, co nadpisuje zapisane w pliku `last_location`. | `PunishmentCache` (konfiguracja Caffeine, `isPlayerInCache`, `addOrUpdatePunishment`), `UnjailCommand`, `PlayerJoinListener`; analiza kodu (do potwierdzenia testem z kontrolowanym zegarem w IV.2) | Stan kary tylko z core/cache stanu kar z bazą jako autorytetem; lokalne miejsce powrotu w trwałym magazynie bez wygasania; `/unjail` niezależny od stanu lokalnego (II.7, IV.2). |
| U-49 | średnia | Koniec kary Jail wykrywany tylko przy ruchu gracza (stojący lub AFK gracz zostaje po terminie); po zwolnieniu i `/unjail` tryb gry zawsze `SURVIVAL` (gracz w `CREATIVE` przed karą traci tryb; poprzedni tryb nie jest zapisywany poza ścieżką `--mark`). | `PunishmentChecker.onPlayerMove`, `PunishmentCache.removePunishment`, `UnjailCommand` | Zwolnienie z harmonogramu; przywrócenie zapisanego trybu gry (IV.2). |
| U-50 | średnia | Jail bez `--mark`: teleport i tryb `ADVENTURE` przed zapisem; przy błędzie zapisu gracz zostaje w więzieniu w trybie Adventure bez kary w bazie i bez wpisu cache (może odejść; przy następnym wejściu jest przenoszony do miejsca zwolnienia). | `JailCommand.finalizePunishment`, `PunishCommand.applyJail`, `GuiPunishmentService` | Najpierw trwała decyzja, potem efekt świata; nieudany efekt raportowany osobno (II.8, IV.2). |
| U-51 | niska | Brak skonfigurowanej lokalizacji więzienia lub zwolnienia (np. świat o innej nazwie niż `world`) generuje przy **każdym** wejściu gracza ostrzeżenie w logu i zgłoszenie błędu do FastStats, także gdy Jail nie jest używany. | `PunishmentChecker.processPlayerJoinLocation` | Walidacja przy starcie/reloadzie z jednym komunikatem; Jail niedostępny = jawna odmowa przy nakładaniu (U-27) (IV.2, IV.5). |
| U-52 | średnia | Zegar `online_time_only` w sieci: wstrzymanie przy wyjściu i wznowienie przy wejściu działają na wspólnych wierszach bez koordynacji, więc przy przejściu między serwerami kolejność „wejście na B, potem wyjście z A” może wstrzymać zegar w trakcie gry na B (do następnego wejścia); awaria serwera (bez `onDisable`) nie wstrzymuje zegara; kara nałożona na gracza grającego na innym serwerze startuje wstrzymana. | `DatabaseHandler.updateJailClock/addPunishment`, `PlayerJoinListener`; analiza kodu (do potwierdzenia testem sieci w VI.5) | Zegar oparty o sesje z jednym właścicielem stanu i odporny na kolejność zdarzeń (VI.2); semantyka udokumentowana. |
| U-53 | niska (UX) | Nick rozpoznawany wyłącznie z bieżących sesji na tym serwerze: cel offline lub na innym serwerze sieci wymaga pełnego UUID, a `/unban` praktycznie zawsze (zbanowany gracz nie jest online). Rejestr `player_identities` jest zbierany, ale nie służy nawet do podpowiedzi. | `PlayerIdentityDirectory.resolve`, `IdentityRegistryStore`, wiki `COMMANDS.md` | Bezpieczna reguła zostaje; dodać jawnie potwierdzany wybór z rejestru obserwacji z pokazaniem realm/UUID/ostatniej obserwacji (II.1, III.5). |
| U-54 | **wysoka (bridge)** | Bridge porównuje adres klienta w formie `getHostAddress()` JDK (IPv6 nieskrócony, np. `2001:db8:0:0:0:0:0:1`), a PunisherX zapisuje BANIP w formie kanonicznej Guava (`2001:db8::1`) i normalizuje stare wpisy przy starcie. **BANIP na adres IPv6 nie jest egzekwowany przez bridge** (Velocity i BungeeCord). | potwierdzone uruchomieniem (`jshell`); `PunisherXVelocityBridge` (`remoteAddress.address.hostAddress`), `BridgeDatabase`/`BridgeBanRepository` (`uuid IN (…)`), `IdentityRegistryStore.normalizeActiveAddresses` | Jedna funkcja kanonizacji adresu w common, używana przez wszystkie platformy (TZ-07); test kontraktu IPv6 w proxy (V.5). Potwierdzone sondą na kodzie bridge (BRIDGE-ANALYSIS §0, BR-10); kandydat do poprawki w bridge 1.x. |
| U-55 | średnia (bridge) | Bridge nie sprawdza wiązania domeny tożsamości (`player_identity_domain`): proxy w trybie online używa UUID online także wtedy, gdy baza jest związana z przestrzenią offline (i odwrotnie) — BAN po UUID nie trafia w konto lub trafia w inne. | brak odwołań do `player_identity_domain`/realm w bridge @ `4e05f3f` | Proxy 2.0 korzysta z tego samego modelu tożsamości i odmawia pracy przy niezgodnej domenie (V.1, VI.1). Szczegóły — BRIDGE-ANALYSIS BR-09, BT-13. |
| U-56 | niska | Migracja konta (Paper) pomija `player_identities`, `punishment_undos`, preferencje `ip-privacy.yml` i wpisy `privacy.ip.hidden_players`; trzy magazyny (baza, pamięć IP, cache Jail) bez wspólnej transakcji — spójność zależy od kompensacji; Spigot nie ma migracji (dane po zmianie konta zostają na starym UUID). | `PunisherIdentityMigrationStore.migrate`, `PunisherXIdentityMigrationService`; analiza kodu | Migracja konta jako operacja core/storage na wszystkich platformach z pełną listą danych i testem kompletności (II.1, VII.1). |
| U-57 | niska (wydajność) | Paper < 1.21.7: zapytania SQL o kary w `PlayerLoginEvent` na wątku głównym; `IpVisibility.rememberPreference` wczytuje i zapisuje `ip-privacy.yml` synchronicznie przy każdym wejściu i wyjściu; `jail_cache.json` przepisywany w całości przy każdej zmianie. | `LegacyLoginListener`, `PlayerJoinListener`, `IpVisibility`, `PunishmentCache` | Brak operacji blokujących na wątku głównym (§7); pomiar bazowy w P0.3c. |
| U-58 | niska | GeoIP: klucz licencji w adresie URL (może trafić do logów pośredników); baza pobierana tylko przy braku pliku i nigdy nie aktualizowana (warunki licencji GeoLite2 dotyczące aktualizacji — do potwierdzenia przy IV.6); domyślna wartość `LICENSEKEY` traktowana jak klucz. | `GeoIPHandler` | Pobieranie z uwierzytelnieniem poza URL, harmonogram aktualizacji, pusty klucz = funkcja wyłączona bez błędów (IV.6). |

## 37. Podsumowanie decyzji części 4 dla P0.4 i kolejnych etapów

Do zapisania w `DECISIONS.md` (P0.4) jako decyzje zatwierdzone przez agenta:

32. Tożsamość: model realm + UUID + autorytet w core jako jedyne miejsce rozpoznawania celów (komendy, GUI, API,
    proxy); nick nigdy nie jest identyfikatorem; konto spoza bieżących sesji wybierane tylko jako jawnie potwierdzony
    wynik z rejestru obserwacji; źródło rozpoznania zapisywane w decyzji kary (II.1). Wiązanie bazy z domeną
    tożsamości zachowane i egzekwowane także w proxy.
33. `trusted-proxy`: pozostaje jawnym oświadczeniem administratora, ale adapter platformy zgłasza, czy przekazywanie
    adresu/UUID jest aktywne (gdy platforma to udostępnia); BANIP adresu proxy i pętli zwrotnej odrzucany.
34. Adresy IP: jedna funkcja kanonizacji w common (literały IPv4/IPv6, bez DNS) używana przez backend i proxy;
    obserwacje IP jako wiersze storage (realm, UUID, adres, pierwsza/ostatnia obserwacja) z indeksami i retencją;
    usunięcie pozornego szyfrowania stałym kluczem na rzecz kontroli dostępu i minimalizacji (zasady — P0.4).
35. BANIP i powiązane konta: rozszerzenie kary na adresy lub konta powiązane jawne, ograniczone (okno czasu, lista
    przed zatwierdzeniem) i potwierdzane; współdzielony adres nie jest dowodem tożsamości; odczyty i cofanie BANIP
    po realm + UUID lub jawnych adresach, nigdy po nicku (II.6, II.7).
36. Widoczność IP: reguły `IpVisibility` 1.x zachowane jako polityka core (ochrona po UUID, globalny wyłącznik,
    ograniczenie OP); `/cache` zastąpione diagnostyką bez danych osobowych.
37. GeoIP: opcjonalna integracja z aktualizacją bazy i pustym kluczem jako „wyłączone”; dane geolokalizacji podlegają
    tej samej retencji co obserwacje IP.
38. Migracja kont: jedna operacja core/storage dla wszystkich platform z pełną listą danych (w tym rejestr
    obserwacji, cofnięcia, preferencje prywatności, stan lokalny Jail) i testem kompletności; kontrakt dla
    zewnętrznych narzędzi w API (III.6).
39. Jail: core przechowuje istnienie, czas i stan zegara kary; `punisherx-bukkit` przechowuje wyłącznie lokalny stan
    świata (lokalizacje, miejsce powrotu, poprzedni tryb gry) w trwałym magazynie bez wygasania i bez obiektów Bukkit;
    decyzja zapisywana przed efektem świata; zwolnienie z harmonogramu; `/unjail` przez core niezależnie od stanu
    lokalnego; jawny model zegara `online_time_only` zamiast kodowania w `endTime` (migracja w VII.1); w sieci —
    lokalny efekt na każdym backendzie, zegar i delegacja w VI.2. Jedno więzienie na serwer jak w 1.x.
