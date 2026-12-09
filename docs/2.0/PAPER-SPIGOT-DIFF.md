# PunisherX 2.0 — różnice Paper / Spigot w 1.x

Klasyfikacja różnic między edycjami Paper i Spigot PunisherX 1.x (§2.1 i §5 P0.2 strategii). Celem jest
odróżnienie różnicy **technicznej** (inne API platformy) od **funkcjonalnej** (inne zachowanie dla użytkownika)
i od **błędu** — tak, żeby 2.0 nie przyjmowało żadnej edycji za automatyczny wzorzec i nie kopiowało błędów.

| Część | Zakres | Zadanie | Stan |
|---|---|---|---|
| 1 | Kod Kotlin w `src/main`: 98 różniących się par i pliki bez odpowiednika | P0.2e | **gotowe** (§0–§7) |
| 2 | Zasoby: tłumaczenia, `config.yml`, szablony, GUI, katalog uprawnień — klucze o różnej semantyce | P0.2f | **gotowe** (§8–§14) |

Dokument uzupełnia [FEATURE-CATALOG.md](FEATURE-CATALOG.md): identyfikatory pozycji katalogu (np. `DL-01`, `IP-02`,
`TZ-08`) i ustaleń (`U-n`) odnoszą się do niego, a nowe ustalenia kontynuują jego numerację (U-59…). Numery
decyzji (40…) kontynuują listę decyzji katalogu przeznaczoną do `DECISIONS.md` (P0.4).

## 0. Punkt odniesienia, metoda i legenda

- Kod: drzewo `rework/2.0` = `main` @ `ea0d966` (kod pluginów niezmieniony na gałęziach 2.0).
- Zakres: `punisherx-paper/src/main` i `punisherx-spigot/src/main`. Zestaw źródeł `paperModern` (tylko Paper)
  i testy nie są parami — opisano je w §4.
- Pary wyznaczono po ścieżkach względnych w `src/main/kotlin`, różnicę — porównaniem bajtowym (`cmp`), rozmiar
  — liczbą wierszy `<`/`>` w `diff`. Następnie automatycznie wydzielono pary różniące się **wyłącznie** wierszami
  `import` i pustymi wierszami (`diff -bB` po usunięciu importów: 36 par) oraz **wyłącznie** białymi znakami
  (porównanie po usunięciu wszystkich białych znaków: 4 pary). Pozostałe 58 par przeanalizowano ręcznie
  (`diff -b`) z odczytem kontekstu w obu edycjach.
- Odtworzenie liczb (z katalogu głównego repozytorium):

  ```sh
  P=punisherx-paper/src/main/kotlin; S=punisherx-spigot/src/main/kotlin
  comm -12 <(cd $P && find . -name '*.kt' | sort) <(cd $S && find . -name '*.kt' | sort) \
    | while read f; do cmp -s "$P/$f" "$S/$f" || echo "$f"; done | wc -l    # 98
  ```

- Ustalenia oznaczone „analiza kodu” nie zostały potwierdzone uruchomieniem; testy regresji powstają razem
  z kodem 2.0 w zadaniu wskazanym w kolumnie „Wymaganie 2.0”.

**Klasyfikacja** (kolumna „Klasa”; para może mieć kilka klas, do zestawień liczona jest najpoważniejsza
w kolejności B-S/B-P > F > T):

| Klasa | Znaczenie |
|---|---|
| **T** — techniczna | Inne API platformy, kompatybilność wersji, formatowanie lub refaktoryzacja; zachowanie dla użytkownika takie samo (lub różni się wyłącznie kosmetycznie). W 2.0 znika w adapterze. |
| **F** — funkcjonalna | Świadomie inne zachowanie, zwykle wynikające z możliwości platformy (dialogi Paper, Folia, migracja kont). W 2.0 rozstrzygane decyzją: możliwość platformy w katalogu możliwości albo wspólne zachowanie. |
| **B-S** / **B-P** — błąd Spigot / błąd Paper | Jedna edycja zachowuje się błędnie względem drugiej (brak poprawki, brak zabezpieczenia, zbędna praca). 2.0 przyjmuje zachowanie poprawnej edycji jako wzorzec (§5). |

## 1. Liczby i wynik klasyfikacji

Liczby z §2.1 strategii potwierdzone na `ea0d966`:

| Wskaźnik | Paper | Spigot | Porównanie |
|---|---:|---:|---:|
| Wszystkie pliki w `src/main` | 160 | 158 | 150 wspólnych ścieżek, 38 par identycznych |
| Pliki Kotlin w `src/main` | 139 | 136 | 133 wspólne ścieżki |
| Pary Kotlin identyczne / różne | — | — | 35 / 98 |
| Pliki Kotlin bez odpowiednika | 6 | 3 | 9 (§4) |

Wynik klasyfikacji 98 różniących się par:

| Rodzaj różnicy | Pary | Klasa |
|---|---:|---|
| Tylko importy i puste wiersze | 36 | T |
| Tylko białe znaki (formatowanie) | 4 | T |
| Różnice kodu wyłącznie techniczne | 30 | T |
| Różnice funkcjonalne (bez błędu) | 10 | F |
| Błąd Paper (Spigot zachowuje się poprawnie) | 6 | B-P |
| Błąd Spigot (Paper zachowuje się poprawnie) | 12 | B-S |
| **Razem** | **98** | |

Wniosek: 70 z 98 par (71%) różni się wyłącznie technicznie — to koszt utrzymywania dwóch kopii, a nie dwóch
zachowań. Realne rozbieżności skupiają się w kilku miejscach: limity `punisherx.max.*` (7 par), dialogi Paper
(7 par), Folia (6 par), migracja kont (4 pary + 2 pliki bez odpowiednika), zapis i diagnostyka błędów. Błędy
występują w **obu** edycjach (12 Spigot, 6 Paper), więc żadna nie jest wzorcem całościowo (§5).

## 2. Wzorce różnic technicznych

Powtarzalne różnice techniczne (kolumna „Wzorce” w §3). Wszystkie znikają z kodu wspólnego, gdy wspólna warstwa
korzysta z portów core i jednego modelu komunikatów (decyzje 41–42).

| ID | Wzorzec | Paper | Spigot | Pary w §3 | Docelowo w 2.0 |
|---|---|---|---|---:|---|
| W-1 | Importy | Typy Paper API (np. `io.papermc.paper.command.brigadier.*`) | Rozszerzenia `pl.syntaxdevteam.punisher.compatibility.*` z `SpigotComponentBridge.kt` (`sendMessage(Component)`, `kick`, `displayName`, `lore`, `title()`) | 73 | kod wspólny nie importuje API platformy (I.4) |
| W-2 | Typy komend | `BasicCommand`, `CommandSourceStack` z Paper; rzutowanie `stack.sender as Player` | Te same nazwy jako własny shim (`SpigotCommand.kt`) + `SpigotCommandAdapter`; inteligentne rzutowanie | 16 | jedna definicja komend, adaptery rejestracji (decyzja 1) |
| W-3 | Metadane pluginu | `pluginMeta` | `description` | 5 | adapter cyklu życia (I.3) |
| W-4 | Komunikaty wielowierszowe (kick, odmowa logowania) | `multilineComponent` (bez końcowego `\n`) | budowanie `Component.text()` z `\n` po **każdym** wierszu (także ostatnim), poza `OnlinePunishmentWatcher` — różnica kosmetyczna | 4 | jeden sposób składania komunikatów w common |
| W-5 | Zdarzenie czatu | `AsyncChatEvent` + `PlainTextComponentSerializer` | `AsyncPlayerChatEvent.message` | 2 | adapter zdarzeń; reguły MUTE w core (II.5) |
| W-6 | Profile graczy i listy banów | `createProfile`, `BanListType`, `playerProfile`, `lastSeen` | `createPlayerProfile`, `BanList.Type`, `ownerProfile`, `lastPlayed` | 4 | adapter; brak fallbacku do listy banów platformy (decyzja 9) |
| W-7 | Folia | gałęzie `ServerEnvironment.isFoliaBased()` z harmonogramami globalnym/regionu/encji/asynchronicznym | brak (Spigot nie ma Folii) | 6 | port synchronizacji (I.3), implementacja Folia (IV.8) |
| W-8 | Dialogi Paper ≥ 1.21.7 | flaga `DIALOGS`, `DialogSupport`, `PaperModernFeatures` ładowane refleksyjnie, fallback do GUI/czatu | brak | 8 | katalog możliwości + selektor widoku (decyzje 19–20, 43) |
| W-9 | Nullowalność `ItemMeta` | `item.itemMeta` bez sprawdzenia (adnotacje Paper) | `?: return` | 3 | adapter GUI |
| W-10 | Formatowanie i refaktoryzacja | łamanie wierszy, `when` | jeden wiersz, `mapOf`, krótsze nazwy | 9 | bez znaczenia (kod jednej implementacji) |

## 3. Pary plików o różnej zawartości

Ścieżki względem `src/main/kotlin/pl/syntaxdevteam/punisher/`. „Δ” — liczba różniących się wierszy (`diff`),
„Wiersze” — długość pliku Paper / Spigot. Odwołania w kolumnie „Docelowo w 2.0”: numery decyzji z katalogu
(1–39) i z §7 (40–45), zadania z `PLAN.md`.

| ID | Plik | Δ | Wiersze P / S | Wzorce | Różnice poza wzorcami | Klasa | Docelowo w 2.0 |
|---|---|---:|---|---|---|---|---|
| PS-001 | `api/PunisherXApiImpl.kt` | 1 | 89 / 90 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-002 | `api/PunisherXApi.kt` | 2 | 90 / 90 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-003 | `basic/AuthorUseNotifier.kt` | 3 | 23 / 24 | W-1, W-3 | — | T | bez zmian; nazwa i wersja z adaptera |
| PS-004 | `basic/JailUtils.kt` | 78 | 283 / 231 | — | Paper zapisuje i czyta świat jako `world_key` (`namespace:key`) + `world` (nazwa) z dopasowaniem bez wielkości liter; Spigot tylko `world`. Paper na Folii pomija skan bezpiecznej lokalizacji przy wyznaczaniu miejsca zwolnienia. Spigot sprawdza dostępność EssentialsX Spawn przed użyciem (§35 katalogu). | T, B-P | lokalizacje w `punisherx-bukkit` jako klucz świata + nazwa (decyzja 39); migracja czyta oba formaty (decyzja 44) |
| PS-005 | `basic/PunishmentActionBarNotifier.kt` | 27 | 131 / 118 | W-1, W-7 | — | T | harmonogram przez port synchronizacji (I.3, decyzja 42) |
| PS-006 | `basic/PunishmentCache.kt` | 66 | 290 / 246 | W-1 | Paper: kopia/migracja/wycofanie wpisów `jail_cache.json` przy migracji kont (TZ-08); `StoredLocation` z `worldKey` i nullowalnym `world`. Spigot: brak migracji kont, `world` wymagane. | F | stan lokalny Jail w trwałym magazynie `punisherx-bukkit` (decyzja 39); migracja kont w core (decyzja 38); dwa formaty pliku w VII.1 |
| PS-007 | `basic/PunishmentChecker.kt` | 12 | 299 / 297 | W-1, W-5 | — | T | egzekwowanie MUTE z cache stanu kar (II.5); zdarzenie czatu w adapterze |
| PS-008 | `basic/TimeHandler.kt` | 15 | 130 / 125 | — | Paper: `Math.multiplyExact` → `NumberFormatException` przy przepełnieniu (P `TimeHandlerTest`); Spigot mnoży bez kontroli (U-59). | B-S | jeden parser czasu w common z testem przepełnienia (I.2) |
| PS-009 | `books/BookManager.kt` | 15 | 52 / 61 | — | Paper `openBook(Book)` (Adventure); Spigot buduje `WRITTEN_BOOK` przez `BookMeta`, tytuł obcinany do 32 znaków, strony przez `BungeeComponentSerializer`. | T | adapter książek w `punisherx-bukkit` z wariantem Paper/Spigot (IV.1) |
| PS-010 | `books/ReportBookService.kt` | 3 | 125 / 126 | W-1, W-6 | — | T | bez zmian (adapter) |
| PS-011 | `bridge/OnlinePunishmentWatcher.kt` | 40 | 100 / 94 | W-1, W-4, W-7 | — | T | egzekwowanie przez core + port efektów (II.2) |
| PS-012 | `commands/BanCommand.kt` | 12 | 104 / 102 | W-1, W-2, W-6 | Limit `punisherx.max.ban` tylko na Paper (U-6). | B-S | przypadek użycia „nałóż karę” w core (decyzja 9), limity w core (decyzja 8) |
| PS-013 | `commands/BanIpCommand.kt` | 12 | 141 / 141 | W-1, W-2, W-4 | Limit `punisherx.max.banip` tylko na Paper (U-6). | B-S | jak PS-012 |
| PS-014 | `commands/BanListCommand.kt` | 32 | 124 / 94 | W-1, W-2, W-8 | Dialog listy (DL-01) tylko Paper; Paper ogranicza stronę do ≥ 1, Spigot nie (U-10). | F, B-S | zapytanie w core; walidacja argumentów we wspólnej definicji komendy; widok przez selektor (decyzja 19) |
| PS-015 | `commands/CacheCommand.kt` | 4 | 33 / 31 | W-2 | `sendRichMessage` vs `sendMessage` dla stałego tekstu. | T | przenieść do `/prx diag` (decyzja 7) |
| PS-016 | `commands/ChangeReasonCommand.kt` | 30 | 91 / 65 | W-1, W-2, W-8, W-10 | Dialog zmiany powodu (DL-02) tylko Paper. | F | przypadek użycia w core; widok przez selektor (decyzja 19) |
| PS-017 | `commands/CheckCommand.kt` | 45 | 148 / 107 | W-1, W-2, W-8 | Dialog listy (DL-01) tylko Paper. | F | jak PS-016 |
| PS-018 | `commands/ClearAllCommand.kt` | 5 | 58 / 57 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-019 | `commands/CommandManager.kt` | 390 | 365 / 49 | — | Paper: rejestracja w `LifecycleEvents.COMMANDS`, drzewa Brigadier `/punish`/`/unpunish`, aliasy konfigurowalne z `config.yml`. Spigot: 28 wpisów `plugin.yml` przypiętych do `SpigotCommandAdapter`, aliasy stałe (§1, §5 katalogu). | T, F | jedna definicja komend, adaptery generują rejestrację i aliasy (decyzje 1–2) |
| PS-020 | `commands/DatabaseBackupCommands.kt` | 1 | 52 / 53 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-021 | `commands/HistoryCommand.kt` | 32 | 137 / 111 | W-1, W-2, W-8 | Dialog listy (DL-01) tylko Paper; strona ≥ 1 tylko Paper (U-10). | F, B-S | jak PS-014 |
| PS-022 | `commands/JailCommand.kt` | 6 | 126 / 124 | W-1, W-2 | Limit `punisherx.max.jail` tylko na Paper (U-6). | B-S | jak PS-012 |
| PS-023 | `commands/KickCommand.kt` | 5 | 146 / 145 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-024 | `commands/MuteCommand.kt` | 6 | 92 / 90 | W-1, W-2 | Limit `punisherx.max.mute` tylko na Paper (U-6). | B-S | jak PS-012 |
| PS-025 | `commands/NoteCommand.kt` | 3 | 112 / 111 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-026 | `commands/PanelCommand.kt` | 5 | 23 / 22 | W-1, W-2 | — | T | bez zmian (adapter) |
| PS-027 | `commands/PlaceholderFixCommand.kt` | 3 | 47 / 46 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-028 | `commands/PunishCommand.kt` | 43 | 513 / 512 | W-1, W-2, W-6 | Paper: `executeParsed` dla argumentów zdekodowanych przez Brigadier (bez ponownego parsowania cudzysłowów) i limit czasu poziomu szablonu (`parseTemplateTime(type)`, U-6, T-04). Spigot: parsowanie cudzysłowów z tablicy argumentów, brak limitu. | B-S | szablony w core (III.1) przez ten sam przypadek użycia co komendy |
| PS-029 | `commands/PunisherRootCommand.kt` | 3 | 64 / 63 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-030 | `commands/PunisherXCommands.kt` | 160 | 460 / 308 | W-3 | Paper: `/prx diag` raportuje biblioteki (`paper-libraries.yml` + sondy klas, R-05); Spigot nie. | F | diagnostyka w common, lista bibliotek dostarczana przez adapter ładowania (I.6) |
| PS-031 | `commands/PunishmentCommandOptions.kt` | 3 | 43 / 44 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-032 | `commands/PunishmentCommandUtils.kt` | 28 | 131 / 117 | W-1, W-2, W-4 | `exceedsMaxTime` istnieje tylko w Paper (U-6, P-10). | B-S | limity w core (decyzja 8) |
| PS-033 | `commands/ReportCommand.kt` | 19 | 99 / 84 | W-1, W-2, W-8 | Dialog zgłoszenia (DL-03) tylko Paper. | F | jak PS-016 |
| PS-034 | `commands/ReportsCommand.kt` | 27 | 160 / 137 | W-8 | Dialogi skrzynki i szczegółów zgłoszeń (DL-04) tylko Paper. | F | jak PS-016 |
| PS-035 | `commands/SetjailCommand.kt` | 5 | 75 / 74 | W-1, W-2 | — | T | bez zmian (adapter) |
| PS-036 | `commands/SetSpawnCommand.kt` | 5 | 59 / 58 | W-1, W-2 | — | T | bez zmian (adapter) |
| PS-037 | `commands/TimeSuggestionProvider.kt` | 1 | 8 / 9 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-038 | `commands/UnBanComman.kt` | 5 | 124 / 123 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-039 | `commands/UnjailCommand.kt` | 5 | 94 / 93 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-040 | `commands/UnmarkCommand.kt` | 4 | 59 / 59 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-041 | `commands/UnMuteCommand.kt` | 5 | 58 / 57 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-042 | `commands/UnpunishCommand.kt` | 4 | 58 / 58 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-043 | `commands/UnWarnCommand.kt` | 5 | 50 / 49 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-044 | `commands/WarnCommand.kt` | 6 | 95 / 93 | W-1, W-2 | Limit `punisherx.max.warn` tylko na Paper (U-6). | B-S | jak PS-012 |
| PS-045 | `common/CommandLoggerPlugin.kt` | 1 | 65 / 66 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-046 | `common/ConfigManager.kt` | 3 | 593 / 594 | W-1 | Domyślna stopka embedu DscBridge: `PunisherX • Paper` / `PunisherX • Spigot`. | T | nazwa platformy z adaptera |
| PS-047 | `common/PunishmentActionExecutor.kt` | 1 | 106 / 107 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-048 | `compatibility/platform/SchedulerAdapter.kt` | 39 | 65 / 38 | W-7 | Spigot: `runTaskLater` z minimum 1 tick; Paper poza Folią przekazuje opóźnienie bez zmian. | T | port synchronizacji w core (I.3), implementacje Bukkit/Folia (IV.1, IV.8) |
| PS-049 | `compatibility/VersionChecker.kt` | 4 | 63 / 63 | W-10 | — (tylko formatowanie) | T | bez zmian (kod wspólny) |
| PS-050 | `compatibility/VersionCompatibility.kt` | 6 | 31 / 29 | W-8 | Flaga `DIALOGS` (≥ 1.21.7) tylko Paper. | T | katalog możliwości platformy (I.2, decyzja 43) |
| PS-051 | `databases/DatabaseHandler.kt` | 53 | 1047 / 1014 | W-10 | Paper: `inspect/migrate/rollbackIdentityMigration` (TZ-08). Spigot: błąd inicjalizacji bazy logowany razem z wyjątkiem (ślad stosu), Paper — sam komunikat. | F | adapter SyntaxDB w storage (I.5); migracja kont w core (decyzja 38) |
| PS-052 | `databases/PunishmentData.kt` | 1 | 29 / 30 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-053 | `gui/admin/AdminListGUI.kt` | 7 | 118 / 117 | W-10 | — (tylko formatowanie) | T | bez zmian (kod wspólny) |
| PS-054 | `gui/admin/ConfigGUI.kt` | 1 | 90 / 91 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-055 | `gui/GuiPunishmentService.kt` | 81 | 176 / 151 | W-1, W-10 | Tylko refaktoryzacja (`when` → `mapOf`, `if (!success) return` → `if (success) {…}`); zachowanie identyczne. | T | GUI jako cienki klient core (decyzja 19, U-21) |
| PS-056 | `gui/GuiSearchService.kt` | 8 | 54 / 54 | W-5 | — | T | wejście tekstowe w adapterze |
| PS-057 | `gui/input/GuiTextInputService.kt` | 27 | 66 / 41 | W-8 | Paper wybiera wejście przez dialog (≥ 1.21.7, ładowanie refleksyjne, fallback do czatu, DL-05); Spigot zawsze czat. | F | selektor widoku z jawnym fallbackiem (decyzja 19) |
| PS-058 | `gui/interfaces/BaseGUI.kt` | 7 | 130 / 131 | W-1, W-9 | — | T | bez zmian (adapter) |
| PS-059 | `gui/materials/GuiMaterialResolver.kt` | 1 | 83 / 84 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-060 | `gui/player/action/ConfirmDeleteGUI.kt` | 1 | 36 / 37 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-061 | `gui/player/action/PlayerActionGUI.kt` | 5 | 97 / 98 | W-1 | Argument nazwany vs pozycyjny (`history = true`). | T | bez zmian |
| PS-062 | `gui/player/action/PlayerPunishmentsGUI.kt` | 1 | 58 / 59 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-063 | `gui/player/action/PunishPresetManageGUI.kt` | 1 | 332 / 333 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-064 | `gui/player/action/PunishReasonGUI.kt` | 1 | 83 / 84 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-065 | `gui/player/action/PunishTimeGUI.kt` | 1 | 75 / 76 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-066 | `gui/player/action/PunishTypeGUI.kt` | 1 | 59 / 60 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-067 | `gui/player/action/QuickPunishGUI.kt` | 15 | 179 / 178 | W-1 | Paper: `performCommand("punish …")` z cudzysłowami dla nazw z odstępami; Spigot: `PluginCommand.execute` z tablicą argumentów (fallback `performCommand` bez cudzysłowów, nieosiągalny przy poprawnym `plugin.yml`). Obie edycje poprawnie obsługują nazwy z odstępami, ale obie wykonują komendę tekstową (U-21). | T | wywołanie przypadku użycia szablonu w core (decyzja 19) |
| PS-068 | `gui/player/OfflinePlayerListGUI.kt` | 19 | 194 / 189 | W-10 | — (tylko formatowanie) | T | bez zmian (kod wspólny) |
| PS-069 | `gui/player/PlayerListGUI.kt` | 11 | 122 / 119 | W-10 | — (tylko formatowanie) | T | bez zmian (kod wspólny) |
| PS-070 | `gui/PunisherMain.kt` | 1 | 117 / 118 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-071 | `gui/punishments/PunishedListGUI.kt` | 11 | 44 / 41 | W-1, W-10 | — | T | bez zmian |
| PS-072 | `gui/punishments/PunishmentBrowserGUI.kt` | 44 | 78 / 66 | W-1, W-10 | — | T | bez zmian |
| PS-073 | `gui/report/ReportInboxGUI.kt` | 4 | 46 / 48 | W-1, W-9 | — | T | bez zmian |
| PS-074 | `gui/report/ReportOfflineGUI.kt` | 1 | 102 / 103 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-075 | `gui/report/ReportPlayerGUI.kt` | 1 | 83 / 84 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-076 | `gui/report/ReportReasonGUI.kt` | 3 | 91 / 92 | W-1, W-9 | — | T | bez zmian |
| PS-077 | `gui/stats/PlayerStats.kt` | 5 | 213 / 214 | W-1 | Ostatnia lokalizacja z `playerdata`: Paper `Bukkit.getWorld(NamespacedKey)`, Spigot `Bukkit.getWorld(key.key)` — API Spigota nie ma przeciążenia z kluczem (U-60). | B-S | rozpoznawanie świata w jednym miejscu `punisherx-bukkit` (jak PS-004) |
| PS-078 | `hooks/DiscordBridge.kt` | 28 | 467 / 459 | W-1 | Stopka (jak PS-046); maksymalne zdrowie: Paper przestarzałe `maxHealth`, Spigot atrybut z rejestru (`max_health`/`generic.max_health`). | T | integracja w adapterze, dane gracza przez port (IV.6) |
| PS-079 | `hooks/DiscordSrvNotifications.kt` | 2 | 22 / 22 | — | Paper zabezpiecza się przed `null` z `pluginManager`. | T | bez zmian |
| PS-080 | `hooks/DiscordWebhook.kt` | 2 | 403 / 403 | — | Paper wykonuje zbędne zapytanie HTTP o zapasowy awatar i ignoruje wynik (U-61); Spigot zwraca adres od razu. | B-P | subskrybent zdarzeń po zatwierdzeniu (decyzja 24), bez zbędnych zapytań |
| PS-081 | `hooks/HookHandler.kt` | 39 | 278 / 305 | — | Paper zgłasza brak EssentialsX, PlaceholderAPI i MiniPlaceholders do FastStats zawsze; Spigot zgłasza brak EssentialsX tylko, gdy jest wybrany jako źródło (`unjail.spawn_type_select.set`, `spawn.use_external_set`), resztę loguje w trybie debug; Spigot ma `isEssentialsSpawnAvailable()` (U-34, I-10). | B-P | wzorcem zachowanie Spigota: zgłaszać tylko wymaganą, brakującą integrację (decyzja 23) |
| PS-082 | `identity/IdentityCommands.kt` | 1 | 27 / 28 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-083 | `listeners/LegacyLoginListener.kt` | 10 | 71 / 77 | W-1, W-4 | W Spigocie klasa nie jest rejestrowana (martwy kod, U-64); w Paper używana tylko < 1.21.7. | T | egzekwowanie logowania w adapterze na wspólnej decyzji core (II.2) |
| PS-084 | `listeners/PlayerJoinListener.kt` | 1 | 44 / 45 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-085 | `listeners/ReloadListener.kt` | 8 | 23 / 25 | — | Paper: `ServerResourcesReloadedEvent` (reload datapacków); Spigot: `ServerLoadEvent` typu `RELOAD` (`/reload`) (RL-02, U-37). | F | wycofać automatyczne powiązanie (decyzja 28) |
| PS-086 | `loader/PluginInitializer.kt` | 54 | 301 / 275 | W-3, W-7 | Paper wybiera nasłuch logowania wg wersji (≥ 1.21.7 `paperModern`, starsze `LegacyLoginListener`), Spigot zawsze własny `ModernLoginListener` (`AsyncPlayerPreLoginEvent`) (IP-01, §35); Spigot ustawia nieużywane pole `uuidManager` (U-64). | T | cykl życia przez port (I.3), punkt startu Paper (I.6), Spigot (IV.7) |
| PS-087 | `permissions/PermissionChecker.kt` | 1 | 242 / 243 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-088 | `placeholders/PlaceholderHandler.kt` | 7 | 164 / 165 | W-3 | — | T | bez zmian (adapter) |
| PS-089 | `players/CryptoUtils.kt` | 1 | 12 / 13 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-090 | `players/GeoIPHandler.kt` | 21 | 159 / 162 | W-1 | Spigot: zgłaszanie do FastStats zakomentowane (§35, U-36) i zamknięcie połączenia HTTP w `finally` (Paper nie zamyka — U-63); inne treści logów. | T, B-P | integracja opcjonalna z jedną polityką telemetrii (decyzje 27, 37) |
| PS-091 | `players/LocalPlayerSkins.kt` | 4 | 55 / 55 | W-6 | — | T | bez zmian (adapter) |
| PS-092 | `players/PlayerIPManager.kt` | 82 | 318 / 248 | W-1 | Paper: zapis atomowy (plik tymczasowy + `ATOMIC_MOVE` lub transakcja `replacePlayerCacheLinesTransactional`), błąd zapisu propagowany; migracja kont (TZ-08). Spigot: `writeText("")` + dopisywanie linia po linii lub `overwritePlayerCache` (§35, IP-02). | B-S, F | obserwacje IP jako wiersze storage (decyzja 34) |
| PS-093 | `PunisherX.kt` | 60 | 293 / 283 | W-3, W-7 | Spigot dziedziczy po `SpigotPluginBootstrap` (ładowanie bibliotek) i tworzy `BookManager`/`LocalPlayerSkins` w `onLoad`; `SyntaxCore.init(versionType)`; rejestracja `PunisherXIdentityMigrationService` tylko Paper (API-08); `reportError`: Paper tylko FastStats, Spigot dodatkowo log `SEVERE` ze śladem stosu (U-62). | F, B-P | punkt startu na nowych modułach (I.6); raportowanie błędów w common (decyzja 41) |
| PS-094 | `reports/ReportService.kt` | 5 | 123 / 124 | W-1 | Tylko treść komentarza KDoc. | T | bez zmian (III.4) |
| PS-095 | `stats/FastStatsBridge.kt` | 14 | 56 / 56 | W-1 | Spigot łapie `Throwable`, Paper tylko `Exception` (U-63); folder pluginów: Paper `server.pluginsFolder` z fallbackiem, Spigot `dataFolder.parentFile`. | T, B-P | jeden przełącznik telemetrii, bez modyfikacji konfiguracji FastStats (decyzja 27) |
| PS-096 | `stats/FastStatsConfigMigrator.kt` | 1 | 60 / 61 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |
| PS-097 | `teleport/SafeTeleportService.kt` | 38 | 157 / 133 | W-7 | Folia: wyszukiwanie miejsca w regionie celu i `teleportAsync` (tylko Paper). | T | port efektów na graczach (I.3), Folia (IV.8) |
| PS-098 | `templates/PunishTemplateManager.kt` | 1 | 101 / 102 | W-1 | — (tylko importy / puste linie) | T | bez zmian (kod wspólny) |

Pary z samymi importami oznaczono wyłącznie wzorcem W-1, także gdy importowane są typy komend Paper (W-2).

## 4. Pliki bez odpowiednika w drugiej edycji

### 4.1. Kotlin w `src/main` (9 plików)

| ID | Edycja | Plik | Wiersze | Rola | Klasa | Docelowo w 2.0 |
|---|---|---|---:|---|---|---|
| PX-01 | Paper | `compatibility/ComponentUtils.kt` | 14 | `multilineComponent` — składanie wielowierszowych komunikatów (W-4), 5 wywołań. | T | jedna funkcja w common |
| PX-02 | Paper | `compatibility/DialogSupport.kt` | 13 | Sprawdzenie, czy dla nadawcy można otworzyć dialog listy (`dialogs.use-list-views` + flaga `DIALOGS`) bez ładowania klas Dialog API (W-8). | F | selektor widoku (decyzja 19), katalog możliwości (decyzja 43) |
| PX-03 | Paper | `compatibility/PaperModernFeatures.kt` | 36 | Interfejs funkcji Paper ≥ 1.21.7 (nasłuch logowania, dialogi list, zmiany powodu, zgłoszeń) ładowany refleksyjnie z zestawu źródeł `paperModern` (§4.3). | F | izolacja refleksyjna zachowana w `punisherx-paper` (decyzja 20) |
| PX-04 | Paper | `compatibility/platform/FoliaRunnable.kt` | 141 | Odpowiednik `BukkitRunnable` dla harmonogramów Folii. **Nieużywany w kodzie produkcyjnym** — odwołuje się do niego tylko `FoliaRunnableTest` (U-64). | T | usunąć; Folia przez port synchronizacji (decyzja 42) |
| PX-05 | Paper | `identity/PunisherIdentityMigrationStore.kt` | 309 | Transakcyjna migracja danych kary między UUID (inspekcja, migracja, wycofanie) na tabelach SyntaxDB (TZ-08). | F | migracja kont w core/storage dla wszystkich platform (decyzja 38, U-56) |
| PX-06 | Paper | `identity/PunisherXIdentityMigrationService.kt` | 84 | Usługa w `ServicesManager` dla zewnętrznych narzędzi migracji kont, koordynuje bazę, pamięć IP i `jail_cache.json` (API-08). | F | kontrakt w API 2.0 (III.6, decyzja 38) |
| PX-07 | Spigot | `commands/SpigotCommand.kt` | 39 | Shim `BasicCommand`/`CommandSourceStack` + `SpigotCommandAdapter` (`CommandExecutor`/`TabCompleter`), dzięki któremu klasy komend kompilują się bez zmian (W-2). | T | jedna definicja komend, adapter rejestracji Spigota (decyzja 1, IV.7) |
| PX-08 | Spigot | `compatibility/SpigotComponentBridge.kt` | 89 | Most Adventure → BungeeCord chat / tekst legacy: wysyłanie wiadomości, kick, odmowa logowania, tytuły i opisy przedmiotów, tworzenie ekwipunków (W-1). Ma test `SpigotComponentBridgeTest`. | T | wzorzec adaptera komunikatów Spigota (decyzja 41) |
| PX-09 | Spigot | `listeners/ModernLoginListener.kt` | 109 | Egzekwowanie BAN/BANIP przy logowaniu w `AsyncPlayerPreLoginEvent` (IP-01). Paper ma klasę o tej samej nazwie, ale w `paperModern` i z innym API (§4.3). | T | adapter logowania na wspólnej decyzji core (II.2) |

### 4.2. Pozostałe pliki `src/main` bez odpowiednika

| Edycja | Plik | Rola | Gdzie opisane |
|---|---|---|---|
| Paper | `java/.../loader/SyntaxLoader.java`, `resources/paper-libraries.yml` | Ładowanie bibliotek przez `PluginLoader` Paper. | KF-07; techniczna (I.6) |
| Spigot | `java/.../inits/loader/LibraryLoader.java`, `SpigotBootstrapPreloader.java`, `SpigotPluginBootstrap.java`, `resources/spigot-libraries.yml` | Własne pobieranie i ładowanie bibliotek przed `onEnable` (stąd `lateinit` w `PunisherX.kt`, PS-093). | KF-07; techniczna (IV.7) |
| Paper | `resources/paper-plugin.yml` | Deskryptor Paper (sekcja `commands:` nieużywana, §1 katalogu). | §12 (ZD-01…ZD-06) |
| Spigot | `resources/plugin.yml` | Deskryptor Spigot (komendy z uprawnieniami i aliasami). | §12 (ZD-01…ZD-06) |
| Paper | `catalog/permission-catalog.yml` | Katalog uprawnień publikowany przez CI. | §12 (ZD-03), U-69 |

### 4.3. Zestaw źródeł `paperModern` (tylko Paper)

Siedem plików kompilowanych osobno na nowszym Paper API i ładowanych refleksyjnie przez `PaperModernFeatures`:
`compatibility/PaperModernFeaturesImpl.kt`, `listeners/ModernLoginListener.kt` (nasłuch pre-login + walidacja
konfiguracji, ≥ 1.21.7), `dialogs/PunishmentListDialogService.kt` (DL-01), `dialogs/ChangeReasonDialogService.kt`
(DL-02), `dialogs/ReportDialogService.kt` (DL-03), `dialogs/ReportManagementDialogService.kt` (DL-04),
`gui/input/PaperDialogTextInputService.kt` (DL-05). Wszystkie to możliwości platformy (F) bez odpowiednika
w Spigocie; decyzje 19–20 katalogu i 43 poniżej.

## 5. Zachowanie wzorcowe dla różnic F i B

Dla każdej różnicy, która zmienia zachowanie, 2.0 wybiera jedno zachowanie wspólne albo jawnie oznacza
możliwość platformy. Wynik pokazuje, że wzorcem bywa raz Paper, raz Spigot.

| Obszar | Pary | Wzorzec dla 2.0 | Uzasadnienie |
|---|---|---|---|
| Limity `punisherx.max.*` w komendach i szablonach | PS-012, 013, 022, 024, 028, 032, 044 | **Paper**, w core dla wszystkich platform | Spigot deklaruje węzły, ale ich nie egzekwuje (U-6). |
| Przepełnienie czasu kary | PS-008 | **Paper** | Spigot przyjmuje przepełnioną wartość (U-59). |
| Numer strony ≥ 1 | PS-014, 021 | **Paper** | Spigot przekazuje ujemne przesunięcie do SQL (U-10). |
| Atomowy zapis pamięci IP | PS-092 | **Paper** (docelowo wiersze storage, decyzja 34) | Spigot czyści plik przed zapisem (§35 katalogu). |
| Rozpoznanie świata z klucza | PS-004, 006, 077 | **Paper** (klucz + nazwa) | Nazwa świata nie wystarcza do rozpoznania wymiarów (U-60); klucz jest stabilny. |
| Zgłaszanie brakujących integracji | PS-081 | **Spigot** | Paper zgłasza brak opcjonalnych pluginów jako błędy (U-34). |
| Sprawdzenie dostępności EssentialsX | PS-004, 081 | **Spigot** | §35 katalogu. |
| Raportowanie błędów (log lokalny ze śladem stosu) | PS-093, 051 | **Spigot** | Paper wysyła ślad stosu tylko do FastStats (U-62). |
| Odporność na brak biblioteki telemetrii, zamykanie połączeń | PS-095, 090 | **Spigot** | U-63. |
| Awatar w webhooku | PS-080 | **Spigot** | Paper wykonuje zbędne zapytanie (U-61). |
| Dialogi (listy, zmiana powodu, zgłoszenia, pole tekstowe) | PS-014, 016, 017, 021, 033, 034, 057 | **możliwość platformy** Paper ≥ 1.21.7 z fallbackiem GUI/czat | Decyzje 19–20; ten sam przypadek użycia core niezależnie od widoku. |
| Folia | PS-005, 011, 048, 086, 093, 097 | **możliwość platformy** Paper/Folia | Port synchronizacji (decyzja 42), testy IV.8. |
| Migracja kont | PS-006, 051, 092, 093, PX-05, PX-06 | **wspólne** dla wszystkich platform | Spigot dziś bez migracji (U-56, decyzja 38). |
| Aliasy konfigurowalne | PS-019 | **Paper**, na wszystkich platformach | Decyzja 2. |
| Diagnostyka bibliotek w `/prx diag` | PS-030 | **Paper**, na wszystkich platformach | Lista bibliotek z adaptera ładowania (I.6). |
| Reload serwera | PS-085 | **żadna** — automatyczne powiązanie wycofane | Decyzja 28, U-37. |

## 6. Ustalenia (błędy i niespójności 1.x)

Ustalenia już opisane w katalogu, potwierdzone tą analizą: U-6 (limity), U-10 (strony), U-34 (integracje),
U-36 (telemetria GeoIP), U-37 (reload), U-56 (migracja kont tylko Paper), U-57 (logowanie na starszym Paper)
oraz różnice z §35 katalogu. Nowe:

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-59 | niska | Spigot: `TimeHandler.parseTime` mnoży liczbę przez mnożnik jednostki bez kontroli przepełnienia. Np. `9223372036854775807d` daje `-86400` s (przepełnienie `Long`), więc kara zostaje zapisana jako już wygasła; inne duże wartości dają dowolne czasy. Paper zgłasza `NumberFormatException` („Time is too large”) i ma test. W **obu** edycjach kolejne kroki (`parseTime(…) * 1000` i dodanie bieżącego czasu w komendach) nie są chronione — Paper przepuszcza `9223372036854775807s` (test oczekuje `Long.MAX_VALUE` sekund), po czym iloczyn w milisekundach się przepełnia. | `TimeHandler` (diff), `BanCommand` i pozostałe komendy (`System.currentTimeMillis() + parseTime(…) * 1000`), P `TimeHandlerTest`; wartości wyliczone arytmetycznie, skutek w komendzie — analiza kodu | Jeden parser czasu w common z typem czasu trwania, jawną górną granicą i testem przepełnienia na każdym kroku (I.2). |
| U-60 | niska | Spigot: odczyt ostatniej lokalizacji gracza z pliku `playerdata` szuka świata po części ścieżki klucza wymiaru (`Bukkit.getWorld("overworld")`), bo API Spigota nie ma `getWorld(NamespacedKey)`. Dla świata głównego, Netheru i Endu (`minecraft:overworld` itd., nazwy `world`, `world_nether`, …) świat nie zostaje znaleziony: wyświetlany jest surowy klucz wymiaru, a lokalizacja jest niedostępna. Dotyczy ścieżki zapasowej (gdy brak zapisanej lokalizacji wylogowania). | `PlayerStats.getLastLocation/getLastLocationString` (diff), `javap` na `spigot-api` 1.20.6–26.3 (tylko `getWorld(String)` i `getWorld(UUID)`); analiza kodu | Rozpoznawanie świata w jednym miejscu `punisherx-bukkit` (klucz + nazwa, porównanie z `World.getKey()` tam, gdzie dostępne) (IV.1). |
| U-61 | niska | Paper: przy wyborze awatara webhooka, gdy główny adres jest niedostępny, wykonywane jest drugie zapytanie HTTP (`isUrlReachable(fallback)`), którego wynik jest ignorowany (`if (…) fallback else fallback`) — każde powiadomienie czeka dodatkowo do `avatarTimeoutMs`. Spigot zwraca adres zapasowy od razu. | `DiscordWebhook` (diff) | Powiadomienia jako subskrybenci zdarzeń po zatwierdzeniu, bez blokujących zapytań poza wysyłką (decyzja 24, IV.6). |
| U-62 | niska (diagnostyka) | Paper: `reportError` przekazuje wyjątek wyłącznie do FastStats. Wywołania (46) poprzedza zwykle wpis z samym komunikatem, więc ślad stosu nie trafia do logu serwera — administrator bez dostępu do FastStats (lub z wyłączoną telemetrią) nie ma danych do diagnozy. Spigot dodatkowo loguje `SEVERE` z wyjątkiem; podobnie przy błędzie inicjalizacji bazy (`DatabaseHandler`). | `PunisherX.reportError`, `DatabaseHandler` (diff) | Jedna ścieżka raportowania błędów w common: log lokalny ze śladem stosu zawsze, telemetria opcjonalnie (decyzja 27, 41). |
| U-63 | niska | Paper: `FastStatsBridge.ready()` łapie tylko `Exception` — `LinkageError` (np. brak lub niezgodna biblioteka FastStats) przerwie włączanie pluginu, a Spigot w tej sytuacji wyłącza metryki. `GeoIPHandler` w Paper nie zamyka połączenia HTTP po pobraniu bazy (Spigot — w `finally`). | `FastStatsBridge`, `GeoIPHandler` (diff); analiza kodu | Integracje opcjonalne izolowane od startu (decyzja 23); zasoby sieciowe zamykane zawsze (IV.6). |
| U-64 | niska (martwy kod) | Spigot: `LegacyLoginListener` nigdy nie jest rejestrowany (Spigot używa wyłącznie `ModernLoginListener`), pole `PunisherX.uuidManager` jest ustawiane, ale nieużywane. Paper: `FoliaRunnable` (141 wierszy) nie jest używany poza własnym testem. | grep odwołań w `src/main` obu edycji | Brak martwego kodu w nowych modułach; stare ścieżki usuwane w IV.9. |

## 7. Podsumowanie decyzji dla P0.4 i kolejnych etapów

Do zapisania w `DECISIONS.md` (P0.4) jako decyzje zatwierdzone przez agenta:

40. **Żadna edycja nie jest wzorcem całościowo.** Dla każdej różnicy F/B obowiązuje zachowanie wskazane w §5;
    tam, gdzie wzorcem jest Spigot (zgłaszanie integracji, raportowanie błędów, odporność telemetrii), 2.0
    przyjmuje je również dla Paper. Każde ustalenie B z tego dokumentu dostaje test regresji w zadaniu,
    które przenosi daną funkcję (kolumna „Wymaganie 2.0”). Alternatywa „Paper jako wzorzec, Spigot dorównuje”
    odrzucona — 6 z 18 błędów jest po stronie Paper.
41. **Komunikaty i raportowanie błędów w common.** Kod wspólny operuje na modelu komunikatu (Adventure jako
    format wewnętrzny) i porcie komunikatów (I.3); adapter Spigota tłumaczy na API Spigota (wzorzec:
    `SpigotComponentBridge`), adapter Paper używa natywnego Adventure. Raportowanie błędów: zawsze log lokalny
    ze śladem stosu, telemetria opcjonalnie. Wzorce W-1, W-4, W-5, W-9 znikają z kodu wspólnego.
    Alternatywa „Adventure platform dla Bukkit w adapterze Spigota” — do oceny w IV.7 (zależność zewnętrzna
    vs utrzymanie własnego mostu); zasada portu obowiązuje niezależnie od wyboru.
42. **Folia przez port synchronizacji.** Logika nie zawiera gałęzi `isFoliaBased()`; port synchronizacji
    (I.3) ma operacje „globalnie”, „dla gracza”, „dla lokalizacji”, „asynchronicznie”, a adapter Paper wybiera
    implementację Folia lub Bukkit. Usunięcie nieużywanego `FoliaRunnable` (U-64).
43. **Katalog możliwości platformy zamiast flag wersji w komendach.** Dostępność dialogów, natywnego Brigadier,
    Folii i nasłuchu pre-login opisuje katalog możliwości (I.2) wypełniany przez adapter przy starcie; komendy
    i widoki pytają katalog, nie wersję serwera.
44. **Formaty danych lokalnych.** Lokalizacje świata zapisywane jako klucz `namespace:key` + nazwa (wzorzec
    Paper, U-60); narzędzie migracji (VII.1) czyta oba warianty `config.yml` (`world` / `world` + `world_key`)
    i `jail_cache.json` (Paper: `worldKey`, `world` nullowalne; Spigot: tylko `world`) — próbki obu wariantów
    w `tests/fixtures/1x/` (P0.3b).
45. **Parzystość jako test, nie konwencja.** Zachowania wspólne sprawdzają kontrakty uruchamiane dla każdej
    platformy (rozwinięcie `tests/server/kotlin` i `PlatformParityTest`); różnice dopuszczalne tylko jako
    pozycje katalogu możliwości (decyzja 43).

---

# Część 2 — zasoby (P0.2f)

## 8. Zasoby: punkt odniesienia i metoda

- Zakres: `src/main/resources` obu edycji (konfiguracja, tłumaczenia, szablony kar, konfiguracja panelu
  DscBridgeAPI, deskryptory pluginu, listy bibliotek) oraz `punisherx-paper/src/main/catalog/permission-catalog.yml`.
  GUI nie ma własnych plików zasobów — układ i napisy są w kodzie (§3, L-03 katalogu) i w sekcjach `gui*`
  plików języka (§11).
- Porównanie plików: `diff -rq` obu katalogów `resources`. Porównanie treści YAML: skrypt spłaszczający plik do
  par „ścieżka-liść → wartość” (`yaml.safe_load`, PyYAML 6.0.2) i porównujący zbiory kluczy oraz wartości.
  Różnice samych komentarzy i kolejności nie zmieniają zbioru par — opisano je osobno, bo trafiają do plików
  użytkowników przy pierwszym starcie i przy aktualizacji konfiguracji (KF-02).
- Semantyka kluczy: (a) klucze `config.yml` czytane w kodzie — wyszukanie literałów ścieżek w wywołaniach
  `getString/getInt/getBoolean/getLong/getDouble/getStringList/getConfigurationSection/contains/set/…`
  w `src/*/kotlin` każdej edycji, z ręcznym sprawdzeniem ścieżek składanych dynamicznie (`"aliases.$it"`,
  `"actions.$actionKey"`); (b) klucze komunikatów — literały kategorii i klucza w wywołaniach
  `messageHandler.*` (łącznie z zestawem `paperModern`), porównane z plikami `messages_en.yml`; wywołania
  z kluczem zmiennym (43 w Paper, 27 w Spigot) sprawdzono ręcznie tylko dla kluczy różniących edycje.
- Skutek brakującego klucza potwierdzono tymczasowym testem-sondą w `punisherx-paper` (prawdziwy
  `MessageHandler` przez `TestMessages`, plik EN jako zasób domyślny): brakujący klucz renderuje się jako
  tekst `Message not found!`. Sondę usunięto przed commitem.
- Uprawnienia: porównanie sekcji `permissions` deskryptorów (`default`, `description`, `children`) i zbiorów
  węzłów `"punisherx.…"` występujących jako literały w kodzie każdej edycji.

## 9. Przegląd plików zasobów

| ID | Plik | Paper / Spigot | Wynik porównania | Klasa | Gdzie |
|---|---|---|---|---|---|
| ZS-01 | `config.yml` | 378 / 371 wierszy | **Ten sam zbiór 125 kluczy-liści i te same wartości domyślne** (ta sama `config-version`). Różnią się komentarze (opis dialogów, `essx`: „EssentialsF” vs „FoliEssentials”) i kolejność sekcji (`name-formatting`, `privacy` na końcu pliku w Spigot). Różna jest semantyka części kluczy — §10. | T + F | §10 |
| ZS-02 | `config_V104.yml`, `config_V141.yml` | identyczne | Szablony historycznych wersji dla migracji `ConfigManager` (KF-02). | — | KF-02 |
| ZS-03 | `punish-templates.yml` | identyczne | Szablony `/punish` (§11 katalogu). | — | T-01…T-06 |
| ZS-04 | `DBAPI_config.yml` | 1 wiersz różnicy | Stopka embedu: `PunisherX • Paper` / `PunisherX • Spigot` — kosmetyczne oznaczenie platformy (por. PS-046). | T | I-04 |
| ZS-05 | `lang/messages_<kod>.yml` (12 języków) | wszystkie pary różne | Zbiory kluczy różnią się o 1–7 kluczy na język; wartości wspólnych kluczy identyczne poza jedną (PL). Klucze używane w kodzie a brakujące w plikach — w obu edycjach. | T + F + B-P + B-S | §11 |
| ZS-06 | `paper-plugin.yml` / `plugin.yml` | tylko w jednej edycji | Te same 90 uprawnień (te same `default`, jeden opis różny); różne sekcje komend, aliasów i zależności. | T + F | §12 |
| ZS-07 | `paper-libraries.yml` / `spigot-libraries.yml` | tylko w jednej edycji | Te same biblioteki bazowe, bazy danych i GeoIP; Spigot dodatkowo `adventure-platform-*`, serializery Adventure i `net.kyori:option` (Adventure nie jest częścią Spigota), jawne `faststats core`/`config` (loader Spigota nie rozwiązuje zależności przechodnich) i własną kolejność ładowania (Kotlin pierwszy, SyntaxCore po MessageHandler); Paper dodaje repozytoria `paper`/`central-mirror` i korzysta z `MavenLibraryResolver`, Spigot — z `addMavenCentral()` loadera. `messageHandler-paper` vs `messageHandler-spigot`. | T | §12, KF-07 |
| ZS-08 | `catalog/permission-catalog.yml` | tylko Paper | Metadane generatora ról (kategorie, opisy PL, `replaces`); walidacja `generatePermissionCatalog` w `check` obejmuje wyłącznie deskryptor i kod Paper. | T (ryzyko B-S) | §12, U-69 |

Wniosek: poza tłumaczeniami i deskryptorami zasoby obu edycji są **treściowo zgodne** — konfiguracja
i szablony kar są wymienne między platformami (komentarz w Spigot: „Kept here so Paper and Spigot configurations
remain interchangeable”). To właściwość do zachowania w 2.0 (decyzja 46). Rozjazdy dotyczą znaczenia kluczy,
nie ich obecności.

## 10. `config.yml`: te same klucze, różna semantyka

Klucze obecne w obu szablonach, które jedna z edycji czyta inaczej albo wcale.

| ID | Klucz | Paper | Spigot | Klasa | Docelowo w 2.0 |
|---|---|---|---|---|---|
| ZK-01 | `aliases.*` (16 kluczy) | Rejestruje aliasy komend z konfiguracji (A-01…A-13); te same wartości rozpoznają komendy kar w akcjach automatycznych (`PunishmentActionExecutor.isPunishmentCommand`). | Aliasy są **stałe** w `plugin.yml`; klucze czytane **tylko** przez `isPunishmentCommand`. Zmiana np. `aliases.ban` na `b` nie tworzy `/b`, a jednocześnie `bx` przestaje być rozpoznawany jako komenda kary w akcjach (bez dopisania `--mark`). | F (+ B-S w akcjach) | jeden mechanizm aliasów na wszystkich platformach (decyzja 2); kary następcze przez core, nie przez tekst komend (decyzja 14), więc aliasy służą wyłącznie rejestracji |
| ZK-02 | `dialogs.use-change-reason`, `dialogs.use-list-views`, `dialogs.list-page-size` | Włączają dialogi DL-01, DL-02 na Paper ≥ 1.21.7. | Nieczytane; komentarz szablonu Spigota mówi o tym tylko dla `use-change-reason` i sekcji raportów. | F | jeden klucz wyboru widoku z fallbackiem (decyzja 19); ustawienia bez skutku na danej platformie zgłaszane raz przy wczytaniu (decyzja 46) |
| ZK-03 | `reports.use-dialogs`, `reports.admin-use-dialogs` | Przy `player-interface`/`admin-interface` = `AUTO` decydują o dialogach DL-03, DL-04. | Nieczytane. | F | jak ZK-02 |
| ZK-04 | `reports.player-interface`, `reports.admin-interface` (`AUTO`, `GUI`, `DIALOG`, `BOOK`) | Wszystkie wartości; `DIALOG` bez obsługi dialogów → GUI, przy błędzie otwarcia dialogu → GUI z ostrzeżeniem w logu. | `BOOK` → książka, każda inna wartość → GUI (zgodnie z komentarzem szablonu „Spigot uses GUI when DIALOG is selected”). | F | wartości i fallback opisane katalogiem możliwości (decyzja 43) |
| ZK-05 | `jail.location.*`, `unjail.unjail_location.*` | Czyta `world_key` (klucz wymiaru) i `world` (nazwa); `/setjail`, `/setunjail` zapisują oba. | Czyta i zapisuje tylko `world`. Plik zapisany przez Paper działa w Spigot (nazwa), odwrotnie też (Paper wraca do nazwy). | T (konsekwencja U-60) | klucz + nazwa, migracja obu wariantów (decyzja 44) |
| ZK-06 | `language` | Kody z komentarza: `EN, PL, NL, ES, FR, DE, RU, UK, IT, PT, AR`; plik ukraiński to `messages_ua.yml`, `KO` niewymieniony (U-40). | jak Paper | — (wspólne) | jeden rejestr języków z kodami zgodnymi z plikami (IV.5) |

Klucze **czytane w kodzie obu edycji, ale nieobecne w szablonie** (opcje ukryte; walidacja KF-03 i dokumentacja
ich nie znają): `database.sql.jdbc-url` (nadpisanie adresu JDBC), `bridge.watchdog_period_ticks` (okres
`OnlinePunishmentWatcher`), `fallback-language` (język zapasowy przy `language: auto`). Klucze **formatów
historycznych** przenoszone przez migrację `ConfigManager` (KF-02): `warn.actions` → `actions.warn.count`,
`spawn.*` → `unjail.*`, `mute_cmd`/`mute_pm`. Dwa z nich są także używane w trakcie działania:
`PunishmentActionExecutor` czyta `warn.actions` obok `actions.warn.count`, a `JailUtils` czyta
`spawn.release_sources`, `spawn.release_priority`, `spawn.use_external_set.*` i `spawn.location` (zapasowe
miejsce zwolnienia), zaś `/setunjail` i `ConfigGUI` **zapisują** lokalizację podwójnie — w `unjail.unjail_location`
i w `spawn.location` („legacy keys for backwards compatibility”). Obie grupy są w obu edycjach takie same — U-68.

## 11. Pliki języka

### 11.1. Liczby kluczy-liści

| Język | Paper | Spigot | Tylko Paper | Tylko Spigot | Inne wartości wspólnych kluczy |
|---|---:|---:|---|---|---|
| EN | 380 | 380 | `error.max_time` | `reports.already-reported` | 0 |
| PL | 386 | 379 | `error.max_time`, 6 × `change-reason.dialog_*` | — | 1 (`command-help.navigation`: cudzysłów `"` vs `'` w znaczniku `click` — oba poprawne w MiniMessage) |
| KO | 387 | 380 | `error.max_time`, 6 × `change-reason.dialog_*` | — | 0 |
| AR | 379 | 378 | `error.max_time` | — | 0 |
| DE, ES, FR, IT, PT, UA | 352 | 351 | `error.max_time` | — | 0 |
| RU | 349 | 348 | `error.max_time` | — | 0 |
| NL | 348 | 347 | `error.max_time` | — | 0 |

Braki wobec EN (28–34 klucze w DE…NL) opisuje L-01/U-40 katalogu; tu istotne jest, że różnice **między
edycjami** sprowadzają się do trzech grup:

| ID | Różnica | Znaczenie | Klasa | Docelowo w 2.0 |
|---|---|---|---|---|
| ZL-01 | `error.max_time` tylko w plikach Paper | Komunikat przekroczenia limitu `punisherx.max.*`; Spigot limitów nie egzekwuje (U-6), więc brak klucza jest spójny z brakiem funkcji. | B-S (wtórny wobec U-6) | limity w core dla wszystkich platform; jeden zestaw plików (decyzja 46) |
| ZL-02 | `change-reason.dialog_*` (6) tylko w Paper PL i KO | Teksty dialogu zmiany powodu (DL-02). **Brak w EN i 9 pozostałych językach** — dialog domyślnie włączony na Paper ≥ 1.21.7 pokazuje `Message not found!` zamiast tytułu, etykiet i przycisków (U-66). | B-P | test kompletności kluczy wobec kodu i EN (decyzja 47) |
| ZL-03 | `reports.already-reported` tylko w Spigot EN | Pozostałość: kod obu edycji używa `reports.already-reported-target`; klucz nieużywany. | T (martwy tekst) | usunięty; test kluczy nieużywanych (decyzja 47) |

Pliki Spigota zawierają też teksty funkcji, których Spigot nie ma: 12 kluczy dialogów zgłoszeń w sekcji
`reports` (`dialog-*`, `no-targets`, `invalid-form`) — w kodzie Spigota nie są używane. W 2.0 to nie błąd, tylko
konsekwencja jednego zestawu plików: klucz istnieje, platforma bez dialogów go nie wyświetla (decyzja 46).

### 11.2. Klucze używane w kodzie, nieobecne w plikach (obie edycje)

Pięć kluczy z literałów w kodzie **obu** edycji nie występuje w `messages_en.yml` (ani w większości języków);
użytkownik dostaje `Message not found!` (potwierdzone sondą dla EN i PL):

| Klucz w kodzie | Gdzie i kiedy | Obecny w plikach | Uwagi |
|---|---|---|---|
| `banip.not_found` | `/banip <gracz>` i szablon `/punish` z BANIP, gdy gracz nie ma zapisanego adresu IP (`BanIpCommand`, `PunishCommand`) | nigdzie | |
| `error.invalid_radius` | `/setjail <promień>` z promieniem niebędącym liczbą > 0 (`SetjailCommand`) | nigdzie | Tekst istnieje pod `setjail.invalid_radius` — błędna kategoria w kodzie. |
| `error.not_a_player` | `/panel` z konsoli (`PanelCommand`) | nigdzie | Inne komendy używają `error.console`. |
| `history.no_permission` | `/history` innego gracza bez uprawnienia (`HistoryCommand`) | nigdzie | Inne komendy używają `error.no_permission`. |
| `change-reason.invalid_reason` | `/change-reason` z pustym powodem (`ChangeReasonCommand`) | tylko PL i KO | |

Dodatkowo Paper używa `banlist.usage` i `setunjail.usage` w opisach komend (`CommandManager`) — klucze są
we wszystkich plikach obu edycji, Spigot bierze opisy z `plugin.yml`.

## 12. Deskryptory, uprawnienia i katalog uprawnień

| ID | Element | Paper (`paper-plugin.yml`) | Spigot (`plugin.yml`) | Klasa | Docelowo w 2.0 |
|---|---|---|---|---|---|
| ZD-01 | Uprawnienia | 90 węzłów | te same 90 węzłów, te same `default` i `children`; różni się jeden opis (`punisherx.cmd.unmark`) | T | jedna definicja uprawnień, deskryptory generowane (decyzje 1, 3) |
| ZD-02 | Węzły w kodzie | 73 literały `punisherx.…` | te same 73; w obu każdy literał jest zadeklarowany albo jest starym węzłem z `replaces` katalogu, poza wzorcem `punisherx.*` | — | jak ZD-01 |
| ZD-03 | Walidacja katalogu | `generatePermissionCatalog` (w `check`) pilnuje zgodności deskryptor ↔ katalog ↔ kod | brak — zgodność Spigota z katalogiem jest dziś przypadkowa (U-69) | T (ryzyko B-S) | walidacja dla każdej platformy z jednej definicji (decyzja 48) |
| ZD-04 | Komendy i aliasy | Sekcja `commands:` (25 komend, alias tylko `prx`) nieużywana — rejestracja w kodzie (§1 katalogu) | 28 komend z aliasami i uprawnieniami (także `cache`, `prx`, `unmark`) | F | A-01…A-13, decyzje 1–2 katalogu |
| ZD-05 | Zależności | `dependencies.server` (10 opcjonalnych, `load: BEFORE`, DiscordSRV z `join-classpath`); dodatkowo `softdepend: [Folia]` | `softdepend` z tymi samymi 10 pluginami | T | deskryptory generowane z jednej listy integracji (IV.6) |
| ZD-06 | Pola dodatkowe | `localization` (5 języków: en_US, pl_PL, fr_FR, es_ES, de_DE — niezgodne z 12 plikami), `features.debug`, `support`, `has-open-classloader`, `folia-supported`, `loader` | — | T | w deskryptorze tylko pola rozumiane przez platformę; lista języków z rejestru języków (U-69) |

## 13. Ustalenia (zasoby)

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-65 | niska | Pięć kluczy komunikatów używanych w kodzie obu edycji nie istnieje w plikach języka (`banip.not_found`, `error.invalid_radius`, `error.not_a_player`, `history.no_permission`; `change-reason.invalid_reason` tylko PL/KO) — użytkownik widzi `Message not found!` przy BANIP gracza bez znanego IP, błędnym promieniu `/setjail`, `/panel` z konsoli, `/history` bez uprawnienia i pustym powodzie `/change-reason`. | skrypt kluczy (§8), sonda `MessageHandler` | Klucze komunikatów jako stałe/typy (I.2) z testem istnienia w EN (decyzja 47). |
| U-66 | średnia | Paper: dialog zmiany powodu (DL-02, `dialogs.use-change-reason: true` domyślnie, Paper ≥ 1.21.7) korzysta z sześciu kluczy `change-reason.dialog_*`, które istnieją tylko w PL i KO. W EN i 9 pozostałych językach tytuł, opis, etykiety pól i przyciski dialogu to `Message not found!`. Testy (`LanguageResourceIntegrityTest`) sprawdzają składnię i typy wartości, nie obecność kluczy używanych w kodzie. | skrypt kluczy (§8) z `paperModern`, sonda `MessageHandler` (EN) | Test kompletności wobec kodu i EN w buildzie; brak kluczy istniejących tylko w części języków (decyzja 47, IV.4). |
| U-67 | niska | Martwe i niespójne teksty: `reports.already-reported` tylko w Spigot EN (nieużywany), `jail.jail_info_message` tylko w NL (obie edycje, brak w EN); komentarz `config.yml` z kodem `UK` dla pliku `ua` i bez `KO` (U-40). | skrypt kluczy | Test kluczy nieużywanych i nadmiarowych; jeden rejestr języków (decyzja 47). |
| U-68 | niska | Opcje ukryte (`database.sql.jdbc-url`, `bridge.watchdog_period_ticks`, `fallback-language`) czytane w kodzie, nieobecne w szablonie `config.yml` — walidacja przed startem (KF-03) i dokumentacja ich nie obejmują; klucze formatów historycznych (`warn.actions`, `spawn.*`) wciąż odczytywane w trakcie działania obok nowego formatu, a `spawn.location` jest nadal zapisywane przy każdym `/setunjail`. | grep ścieżek w obu edycjach (§10) | Każdy obsługiwany klucz w szablonie z komentarzem i walidacją; formaty historyczne tylko w narzędziu migracji (decyzja 49). |
| U-69 | niska | Spigot: deskryptor `plugin.yml` nie jest objęty walidacją katalogu uprawnień — dziś zgodny (90/90 węzłów, te same `default`), ale bez zabezpieczenia przed rozjazdem. Paper: `paper-plugin.yml` zawiera pola, których schemat deskryptora Paper nie opisuje (`softdepend`, `localization`, `features`, `support`) — analiza wg dokumentacji Paper, bez wpływu na działanie; `localization` wymienia 5 z 12 języków. | porównanie deskryptorów (§8), `punisherx-paper/build.gradle.kts` | Deskryptory obu platform generowane z jednej definicji z walidacją katalogu (decyzja 48). |

## 14. Podsumowanie decyzji (zasoby) dla P0.4

Kontynuacja listy decyzji do `DECISIONS.md`:

46. **Jeden zestaw zasobów dla wszystkich platform.** Szablon `config.yml`, pliki języka i `punish-templates.yml`
    są jednym zasobem wspólnym (moduł common/core); adapter dokłada tylko zasoby właściwe platformie (deskryptor,
    lista bibliotek). Ustawienia funkcji niedostępnych na danej platformie zostają w pliku (konfiguracja
    przenośna między platformami, jak w 1.x), a adapter przy wczytaniu zgłasza raz, informacyjnie, które
    ustawienia nie mają skutku (np. dialogi na Spigocie) — na podstawie katalogu możliwości (decyzja 43).
    Alternatywa „osobne szablony per platforma” odrzucona: to źródło dzisiejszych rozjazdów (ZL-01…ZL-03)
    i utrudnia przeniesienie serwera ze Spigota na Paper.
47. **Klucze komunikatów sprawdzane w buildzie.** Klucze komunikatów są stałymi w kodzie (I.2), a test
    weryfikuje, że każdy klucz używany w kodzie istnieje w EN (EN = źródło kluczy), że w plikach nie ma kluczy
    nieużywanych ani spoza EN oraz raportuje braki w pozostałych językach (rozszerzenie decyzji 31).
    Dynamiczne składanie kluczy tylko z jawnie wyliczonego zbioru (np. typ kary), objętego tym samym testem.
    Alternatywa „tylko test kompletności tłumaczeń wobec EN” odrzucona — nie wykryłaby U-65 ani U-66
    (brakuje kluczy także w EN).
48. **Deskryptory i katalog uprawnień z jednej definicji.** Deskryptory wszystkich platform (uprawnienia,
    komendy, aliasy domyślne, zależności opcjonalne) są generowane w buildzie z jednej definicji komend
    i uprawnień (decyzje 1, 3), a walidacja katalogu uprawnień obejmuje każdą platformę. Listy bibliotek: jedna
    lista wspólna + dodatki adaptera (Spigot: Adventure platform, zgodnie z oceną w IV.7, decyzja 41).
49. **Brak opcji ukrytych i odczytów formatów historycznych w trakcie działania.** Każdy klucz obsługiwany przez
    2.0 jest w szablonie z komentarzem i walidacją; dotychczasowe opcje ukryte (`database.sql.jdbc-url`,
    `bridge.watchdog_period_ticks`, `fallback-language`) przechodzą do szablonu albo są wycofane w IV.5.
    Formaty historyczne (`warn.actions`, `spawn.*`, `mute_cmd`/`mute_pm`, `actions.mute`) czyta wyłącznie
    narzędzie migracji (VII.1). Alternatywa „pozostawić opcje eksperckie poza szablonem” odrzucona — nie
    podlegałyby walidacji (KF-03) ani dokumentacji.
