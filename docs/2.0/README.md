# PunisherX 2.0 — dokumentacja przebudowy

Ten katalog zbiera dokumenty robocze przebudowy PunisherX 2.0. Dotyczy wyłącznie gałęzi `rework/2.0`
i gałęzi etapów pochodzących od niej. Linia 1.x (`main`) nie jest opisywana tutaj i pozostaje produktem
utrzymaniowym.

**Stan:** prace w toku. Żaden dokument w tym katalogu nie oznacza, że opisana funkcja 2.0 jest gotowa
do użycia produkcyjnego.

## Indeks dokumentów

| Dokument | Zawartość | Status |
|---|---|---|
| [STRATEGY-PL.md](STRATEGY-PL.md) | Strategiczny plan migracji i przebudowy (źródło prawdy dla zakresu, etapów i bramek jakości). Kopia dokumentu z 9.12.2026, punkt odniesienia `main` @ `ea0d966`. | obowiązujący |
| [README.md](README.md) | Ten indeks, model gałęzi i zasady przenoszenia poprawek z 1.x. | obowiązujący |
| [BACKPORTS.md](BACKPORTS.md) | Rejestr poprawek 1.x (`main`) do przeniesienia do 2.0: format wpisu, procedura przeglądu, bieżący stan. | obowiązujący |
| [FEATURE-CATALOG.md](FEATURE-CATALOG.md) | Katalog funkcji 1.x: komendy, uprawnienia, kary, GUI, integracje, tożsamość, Jail — z decyzją docelową. | gotowy: komendy, aliasy, uprawnienia, flagi (P0.2a); kary, szablony, eskalacja, undo, mark, notatki, raporty (P0.2b); GUI, dialogi, książki, integracje, konfiguracje, języki, backup, reload, metryki, API (P0.2c); tożsamość, IP, Jail (P0.2d) |
| [PAPER-SPIGOT-DIFF.md](PAPER-SPIGOT-DIFF.md) | Klasyfikacja różnic między edycjami Paper i Spigot (kod i zasoby). | gotowy: kod Kotlin — 98 par i pliki bez odpowiednika (P0.2e); zasoby — konfiguracja, języki, szablony, deskryptory, katalog uprawnień (P0.2f) |
| [BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md) | Ograniczenia PunisherX-Proxy-Bridge i jego zależność od schematu 1.x. | gotowy: kontrakt schematu, zachowanie Velocity/BungeeCord, ograniczenia, pozostałości w 1.x, testy regresji, mieszanie wersji (P0.2g) |
| [BASELINE.md](BASELINE.md) | Stan bazowy 1.x: wyniki testów obu edycji i bridge, ostrzeżenia buildu, indeks znanych błędów U-1…U-83, pomiary startu, pamięci i kosztu czatu/komend/logowania (surowe wyniki w `baseline/`, narzędzia: `tools/baseline/startup.py`, `BaselineLookupCostTest`). | gotowy (P0.3a, P0.3b, P0.3c) |
| [DATA-1X.md](DATA-1X.md) | Dane 1.x: schemat SQL wszystkich silników, historia schematu, pliki stanu, format `/prx export`, reguły interpretacji dla migracji (MR-01…MR-16), syntetyczne próbki w [`tests/fixtures/1x/`](../../tests/fixtures/1x/README.md). | gotowy (P0.3b) |
| [DECISIONS.md](DECISIONS.md) | Rejestr decyzji architektonicznych i biznesowych 2.0 (z uzasadnieniem i alternatywami). | gotowy (P0.4); uzupełniany w kolejnych etapach |
| `BAN-SLICE-REVIEW.md` | Ocena pionowego przekroju BAN. | planowany (Skok II) |
| `COMMANDS.md` | Ostateczna składnia komend 2.0 i wpisy migracyjne. | planowany (Skok III) |
| `FINAL-AUDIT.md` | Końcowy audyt przebudowy (§11 strategii). | planowany (Skok VII) |

Dokumenty powiązane spoza katalogu:

- [`../PUNISHERX-2.0-ARCHITECTURE-PL.md`](../PUNISHERX-2.0-ARCHITECTURE-PL.md) — wcześniejszy plan architektury 2.0
  (30.10.2026). Strategia jest jego aktualizacją (§2.4): nie wdrażamy go bezkrytycznie, a rozbieżności
  zapisujemy w `DECISIONS.md`.
- [`../permission-catalog.md`](../permission-catalog.md), [`../privacy-and-jail.md`](../privacy-and-jail.md) —
  dokumentacja zachowań 1.x, źródło dla katalogu funkcji.

Kolejność i zadania etapów wynikają z §5–§7 strategii: P0 (przygotowanie), Skok I (szkielet i kontrakty),
II (silnik kar, tożsamość, trwałość), III (wspólna moderacja i API), IV (Bukkit, Paper/Folia, Spigot),
V (proxy), VI (integracja sieciowa), VII (migracja i wydanie).

## Moduły 2.0

Stan po I.3 (szkielet, podstawowe pojęcia i porty platformowe, bez funkcji). Kierunek zależności — §3.2 strategii. Decyzje: SK1-01…SK1-12 w
[DECISIONS.md](DECISIONS.md#81-skok-i--szkielet-i-kontrakty).

| Moduł | Pakiet | Zależy od | Rola |
|---|---|---|---|
| `punisherx-api` | `pl.syntaxdevteam.punisherx.api` | — | Publiczne API (przedpremierowe), Kotlin `explicitApi`, reguły zgodności z Javą (SK1-02). |
| `punisherx-common` | `pl.syntaxdevteam.punisherx.common` | `punisherx-api` | Wspólne modele wewnętrzne, walidacja, klucze komunikatów. |
| `punisherx-core` | `pl.syntaxdevteam.punisherx.core` | `punisherx-common` | Jedyna implementacja przypadków użycia; porty platform i trwałości. |
| `punisherx-paper`, `punisherx-spigot` | `pl.syntaxdevteam.punisher` | — | Edycje 1.x, punkt odniesienia do czasu IV.9. |

Moduły wspólne stosują wtyczkę konwencji `punisherx.kotlin-module` z `buildSrc` (Java 21, ostrzeżenia jako
błędy, `verifyBytecodeLevel` w `check`) i są zawsze dołączane do buildu. `-Ppunisherx.build.modules`
wybiera tylko moduły platform.

Podstawowe pojęcia (I.2, decyzje SK1-05…SK1-09):

| Pakiet | Zawartość |
|---|---|
| `api.identity` | `Realm`, `PlayerId` (realm + UUID), `IpAddress` (postać kanoniczna), `Actor` (gracz, konsola, akcja automatyczna, integracja). |
| `api.punishment` | `PunishmentType`, `PunishmentTarget` (konto albo adres), `PunishmentScope` i `ServerId`, `PunishmentDuration`, `PunishmentId`, `Punishment`. |
| `api.operation` | `OperationResult` (zapisano / odrzucono / wynik nieznany), `OperationError` i `ErrorCode`, `EffectReport`. |
| `api.platform` | `CapabilityCatalog`, `PlatformCapability`, `CapabilitySupport`. |
| `common.message` | `MessageKey`, `Message`, katalog `MessageKeys`. |
| `common.time` | `DurationText` — odczyt czasu kary w formacie 1.x. |

Porty platformowe w core (I.3, decyzje SK1-10…SK1-12) — pakiet `core.port`:

| Port | Rola |
|---|---|
| `PlatformPorts`, `PlatformEnvironment` | Komplet portów przekazywany przez adapter przy starcie; nazwa i wersja platformy, katalog danych, `CapabilityCatalog`. |
| `PlayerSessions` | Migawka połączonych graczy (`PlayerSession`, `SessionId` nowy przy każdym połączeniu). |
| `PermissionChecker` | `GRANTED`/`DENIED`/`UNKNOWN` dla gracza i węzła; reguły w core. |
| `java.time.Clock` | Jedyne źródło czasu core. |
| `PunishmentStore` | Trwałość kar: zapis idempotentny po `OperationId`, odczyty z wynikiem „nieznane” (`ReadResult`, `WriteResult`). |
| `PlayerEffects`, `MessageDelivery` | Rozłączenie sesji i komunikaty (`EffectOutcome`); po zapisie decyzji, bez wpływu na nią. |
| `TaskScheduler` | Wątki platformy: tło, globalnie, dla sesji, zadania cykliczne (Folia w adapterze). |
| `CoreLogger` | Log pluginu, błędy ze śladem stosu. |

`punisherx-core` publikuje `testFixtures` (`testFixtures(project(":punisherx-core"))`): `TestPlatform` (atrapy
wszystkich portów), `InMemoryPunishmentStore`, `MutableClock`, `runSuspend` i `PunishmentStoreContract` — zestaw
testów, który dziedziczy test każdej implementacji magazynu.

## Model gałęzi

```text
main  ──●── (1.x: poprawki bezpieczeństwa i krytyczne błędy)
         \
          rework/2.0  ── gałąź integracyjna 2.0 (z main @ ea0d966)
             \
              agent/2.0-p0 ── agent/2.0-skok-1 ── agent/2.0-skok-2 ── …   (piętrowe gałęzie etapów)
```

- `main` pozostaje linią 1.x. Nie scalamy do niej połowicznie przebudowanych etapów. Gałąź 2.0 trafi do
  `main` dopiero po kryterium odbioru Skoku VII (§6 strategii).
- `rework/2.0` to gałąź integracyjna 2.0. Nie commitujemy na nią bezpośrednio — zmiany wchodzą wyłącznie
  przez przeglądane PR-y.
- Każdy etap ma własną gałąź `agent/2.0-<etap>` i jeden PR (tytuł `[2.0] <etap> — <temat>`).
  Gałęzie są piętrowe: kolejny etap startuje z końcówki poprzedniego, a jego PR celuje w gałąź poprzedniego
  etapu, dopóki tamten PR nie zostanie scalony do `rework/2.0`. Po scaleniu poprzedniego etapu do bieżącej
  gałęzi wchodzi `origin/rework/2.0` przez merge (bez rebase i force-push), a baza PR zmienia się na
  `rework/2.0`.
- PR etapu pozostaje szkicem do czasu wykonania wszystkich zadań etapu; jego opis zawiera cel etapu,
  listę zadań z checkboxami, podjęte decyzje i sposób weryfikacji.
- Każdy commit na gałęzi etapu pozostawia projekt w stanie, który się buduje (`./gradlew buildAll`)
  i przechodzi testy (`python3 -m unittest discover -s tools/ci -p "test_*.py"`).
- Buildy DEV z gałęzi 2.0 muszą być jednoznacznie odróżnialne od 1.x (root `build.gradle.kts` deklaruje `2.0.0-DEV` od P0.1b; kanał Build Explorer: `dev`).
  Na `main` (1.x) pozostaje wersja 1.x — zmiany wersji nie są przenoszone między liniami.

## Przenoszenie poprawek z 1.x do 2.0

Gałąź 2.0 przebudowuje architekturę, więc poprawki z `main` w większości nie dają się przenieść
mechanicznie. Zasady (§5 P0.1 strategii):

1. **Każda istotna poprawka z `main` po `ea0d966` trafia do rejestru** [`BACKPORTS.md`](BACKPORTS.md): commit,
   opis problemu, test (istniejący lub wymagany) i status. Istotna = poprawka błędu, bezpieczeństwa,
   utraty danych lub zachowania widocznego dla użytkownika. Zmiany czysto dokumentacyjne, CI 1.x
   i podbicia wersji wpisujemy tylko wtedy, gdy dotyczą też 2.0.
2. **Nie wykonujemy merge'ów `main` → `rework/2.0`**, które zmieniałyby całe drzewa kopii źródeł
   (`punisherx-paper`, `punisherx-spigot`). Przeniesienie polega na odtworzeniu poprawki we właściwej
   warstwie 2.0 (core, storage, adapter), razem z testem odtwarzającym błąd.
3. **Poprawka w regule moderacji trafia do 2.0 raz** — do wspólnej implementacji — niezależnie od tego,
   ile edycji 1.x musiało ją powielić.
4. **Jeżeli warstwa docelowa jeszcze nie istnieje**, wpis dostaje status „oczekuje” ze wskazaniem etapu,
   w którym poprawka zostanie uwzględniona; przy realizacji tego etapu wpis jest zamykany.
5. **Jeżeli poprawka nie dotyczy 2.0** (np. kod usunięty w przebudowie), wpis dostaje status
   „nie dotyczy” z uzasadnieniem — nie znika z rejestru.
6. Dopuszczalne jest `git cherry-pick` pojedynczego commita, gdy dotyczy plików wspólnych dla obu linii
   (np. dokumentacja, `tools/ci`) i nie wprowadza kodu 1.x do nowych modułów. Także wtedy wpis trafia
   do rejestru.

7. **Rejestr jest przeglądany przy zamknięciu każdego etapu** (przed oznaczeniem PR etapu jako gotowego)
   i przed PR `rework/2.0` → `main` — procedura w [`BACKPORTS.md`](BACKPORTS.md#procedura-przeglądu).

Status wpisu w rejestrze: `do analizy` → `oczekuje (etap)` → `przeniesione (commit/PR 2.0)` albo
`nie dotyczy (uzasadnienie)`.
