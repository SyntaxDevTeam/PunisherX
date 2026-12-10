# PunisherX 2.0 — rejestr przenoszenia poprawek z 1.x

Rejestr poprawek wprowadzonych na linii 1.x (`main`) po rozgałęzieniu przebudowy, które trzeba
uwzględnić w 2.0. Zasady przenoszenia opisuje [README.md](README.md#przenoszenie-poprawek-z-1x-do-20)
(wymóg §5 P0.1 strategii: każda istotna poprawka jest odnotowana wraz z testem i statusem).

**Punkt odniesienia:** `rework/2.0` powstała z `main` @ `ea0d966`
(`ea0d96612cf8d1cd611dae7049eaee557575f29a`, 2026-12-09, merge PR #111). Rejestr obejmuje
wszystkie commity osiągalne z `origin/main`, ale nie z `ea0d966`.

## Bieżący stan

| Sprawdzono | `origin/main` | Commity po `ea0d966` | Otwarte PR-y do `main` | Wpisy wymagające działania |
|---|---|---|---|---|
| 2026-12-09 | `ea0d966` | 0 | 0 | 0 |
| 2026-12-10 | `ea0d966` | 0 | 0 | 0 |

Ostatnio przeanalizowany commit `main`: **`ea0d966`**. Kolejne sprawdzenie zaczyna się od tego commita;
po analizie aktualizuj tę wartość i dopisz wiersz do tabeli stanu.

## Procedura przeglądu

Przegląd wykonuje się co najmniej przy zamknięciu każdego etapu (przed oznaczeniem PR etapu jako gotowego)
oraz przed PR `rework/2.0` → `main`.

1. Pobierz stan zdalny i wypisz commity do analizy (bez merge'ów, które same niczego nie zmieniają):

   ```bash
   git fetch origin
   git log --no-merges --reverse --format='%h %ad %s' --date=short <ostatnio-przeanalizowany>..origin/main
   ```

   Sprawdź też otwarte PR-y kierowane do `main` (`gh pr list --base main`) — trafią na listę obserwacji,
   a do rejestru po scaleniu.
2. Dla każdego commita zdecyduj, czy jest **istotny** (poprawka błędu, bezpieczeństwa, utraty danych lub
   zachowania widocznego dla użytkownika). Zmiany wyłącznie dokumentacyjne, CI 1.x i podbicia wersji
   rejestruj tylko, gdy dotyczą także 2.0. Commity nieistotne nie dostają wpisu, ale są objęte
   „ostatnio przeanalizowanym commitem”.
3. Dla istotnego commita dodaj wpis (format poniżej) ze statusem `do analizy`, a po ocenie — właściwym
   statusem docelowym.
4. Zaktualizuj tabelę „Bieżący stan” i „Ostatnio przeanalizowany commit”.

## Format wpisu

Każdy wpis to jeden wiersz tabeli „Rejestr”. Identyfikator `BP-NNN` jest nadawany kolejno i nie jest
używany ponownie.

| Pole | Zawartość |
|---|---|
| ID | `BP-001`, `BP-002`, … |
| Commit 1.x | Skrócony SHA commita na `main` (oraz numer PR 1.x, jeśli jest). Poprawka z kilku commitów — wszystkie SHA. |
| Opis | Problem widziany przez użytkownika lub administratora i istota poprawki (nie opis zmienionych plików). |
| Obszar 2.0 | Warstwa docelowa wg §3 strategii: `api`, `common`, `core`, `storage`, `bukkit`, `paper`, `spigot`, `proxy`, `velocity`, `bungee`, `docs`, `tools/ci`. |
| Test | Test odtwarzający błąd: istniejący w 1.x (ścieżka) i/lub wymagany w 2.0 (nazwa lub opis scenariusza). Wpis ze statusem „przeniesione” musi wskazywać test 2.0. |
| Status | Jedna z wartości poniżej. |
| Uwagi | Uzasadnienie statusu, powiązania z innymi wpisami, link do PR 2.0. |

Statusy:

- `do analizy` — commit zarejestrowany, ocena przeniesienia jeszcze nie wykonana.
- `oczekuje (<etap>)` — poprawka dotyczy 2.0, ale warstwa docelowa jeszcze nie istnieje; podaj etap
  (np. `oczekuje (Skok II)`), w którym zostanie uwzględniona. Realizacja tego etapu zamyka wpis.
- `przeniesione (<commit/PR 2.0>)` — poprawka odtworzona we właściwej warstwie 2.0 z testem.
- `nie dotyczy (<uzasadnienie>)` — np. kod usunięty w przebudowie, zachowanie zastąpione nowym kontraktem.
  Wpis nie znika z rejestru.

Przykład wypełnionego wiersza (ilustracyjny, nie dotyczy rzeczywistego commita):

| ID | Commit 1.x | Opis | Obszar 2.0 | Test | Status | Uwagi |
|---|---|---|---|---|---|---|
| BP-000 | `abc1234` (#000) | Wygaśnięcie mute zdejmowało też inne aktywne mute tego gracza. | `core` | 1.x: brak; 2.0: test wygaśnięcia jednej z dwóch aktywnych kar tego samego typu | `oczekuje (Skok II)` | Reguła z II.7; obie edycje 1.x poprawione osobno, w 2.0 jedna implementacja. |

## Rejestr

| ID | Commit 1.x | Opis | Obszar 2.0 | Test | Status | Uwagi |
|---|---|---|---|---|---|---|
| — | — | Brak poprawek do przeniesienia: `origin/main` = `ea0d966` (punkt rozgałęzienia). | — | — | — | Stan na 2026-12-09. |

## Lista obserwacji

Otwarte PR-y do `main`, które po scaleniu trzeba będzie ocenić. Stan na 2026-12-09: brak.
