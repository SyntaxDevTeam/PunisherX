> Tożsamość gracza: komendy moderacyjne przyjmują nick gracza online oraz gracza offline znanego serwerowi lub wspólnej bazie PunisherX. Podaj pełny UUID, jeśli nick jest nieznany albo pasuje do kilku kont. IP jest osobnym typem celu. Puste `identity.realm` jest automatycznie rozwiązywane na podstawie domeny bazy (lub początkowego zakresu `server` dla offline/trusted-proxy). Zaufanie do proxy nadal wymaga jawnej konfiguracji zabezpieczonego przekazywania tożsamości.

## Podstawowe komendy

* `/ban <gracz> (czas) <powód> [--force] [--silent]` — banuje i natychmiast wyrzuca gracza, jeśli jest online; przy problemie z bazą używa listy banów Paper `PROFILE` jako fallback.
* `/banip <ip|gracz|uuid> (czas) <powód> [--force] [--silent]` — banuje IP powiązane z celem i wyrzuca cele online. Nieudany zapis IP w bazie nie tworzy zastępczego bana platformy.
* `/unban <ip|gracz|uuid> [--silent]` — zdejmuje bany po nazwie gracza, IP lub UUID, łącznie z powiązanymi IP w bazie.
* `/jail <gracz> (czas) <powód> [--force] [--silent]` — teleportuje gracza do skonfigurowanego więzienia (z uwzględnieniem bypassa, chyba że użyto `--force`) i zapisuje poprzednią pozycję do zwolnienia.
* `/unjail <gracz> [--silent]` — usuwa aktywną karę więzienia z cache i teleportuje gracza do lokalizacji wyjścia z więzienia, jeśli jest ustawiona.
* `/setjail <radius>` — zapisuje lokalizację nadawcy i promień jako obszar więzienia w `config.yml`.
* `/setunjail` — zapisuje lokalizację nadawcy jako punkt po wyjściu z więzienia używany przez `/unjail`.
* `/mute <gracz> (czas) <powód> [--force] [--silent]` / `/unmute <gracz> [--silent]` — nakłada/zdejmuje muta na czat, z opcjonalnym `--force`, który ignoruje bypass dla graczy online.
* `/warn <gracz> (czas) <powód> [--force] [--silent]` / `/unwarn <gracz> [--silent]` — dodaje lub usuwa ostrzeżenia, obsługując ostrzeżenia czasowe wyzwalające akcje z konfiguracji.
* `/kick <gracz> <powód> [--force] [--silent]` — natychmiast wyrzuca gracza z serwera z podanym powodem.
* `/clearall <gracz> [--silent]` — usuwa aktywne kary gracza oraz powiadamia go, jeśli jest online.
* `/change-reason <penalty_id> <new_reason>` — aktualizuje zapisany powód istniejącej kary.
* `/check <gracz> <all|warn|mute|ban|jail>` — wyświetla aktywne kary (lub dane własne gracza), filtrowane po typie.
* `/history <gracz> (strona)` — stronicowana historia wszystkich kar danego gracza.
* `/banlist (strona) [--h]` — stronicowana lista aktualnie zbanowanych graczy; `--h` pokazuje bany historyczne.

## Staff Notes — prywatne notatki administracji

* `/note add <gracz|uuid> <treść>` — zapisuje obserwację (3–500 znaków) wraz z autorem, datą i serwerem.
* `/note list <gracz|uuid> [strona]` — stronicowana lista notatek, od najnowszych.
* `/note remove <gracz|uuid> <id>` — usuwa wyłącznie notatkę wskazanego gracza.
* Odczyt wymaga `punisherx.see.notes`, dodawanie i usuwanie — `punisherx.manage.notes`. Uprawnienie do zarządzania obejmuje również odczyt.
* Skrót dostępny jest w panelu zarządzania graczem. Notatki **nie są karami**, nie są wysyłane graczowi i nie wpływają na eskalację. Są zapisywane w SyntaxDB, uwzględniane w kopiach bazy i udostępniane zaufanym pluginom przez `PunisherXApi.getStaffNotes`.

Pełna instrukcja i przykłady: [Notatki administracji](STAFF-NOTES.md).

## Szablony kar i panel

* `/punish <gracz> <szablon> (poziom) [--force] [--silent]` — nakłada karę z `punish-templates.yml`. Bez podania poziomu wybiera kolejny poziom eskalacji na podstawie historii kar. Wymaga `punisherx.cmd.punish`.
* `/unpunish <gracz> <szablon> [--silent]` — cofa ostatnią niecofniętą karę z tej drabinki i usuwa jej wpływ na eskalację. Wymaga `punisherx.cmd.unpunish`. Działa również po wygaśnięciu kary lub zwykłym `/unmute`/`/unban`. Każde wywołanie cofa jedno zdarzenie; ban kilku IP jest jednym zdarzeniem. Historia pozostaje i otrzymuje oznaczenie cofnięcia. Nazwy ze spacjami można podać w cudzysłowie, np. `/unpunish Alex "Spam na czacie"`.
* Nowe wpisy historii są powiązane z nazwą szablonu, więc szablony o takim samym powodzie mają osobne liczniki, a zmiana powodu nie psuje cofania. Starsze wpisy zachowują dopasowanie po powodzie, również dla kar ręcznych o tym powodzie. Zmiana nazwy lub usunięcie szablonu zrywa powiązanie z jego nową historią. Cofnięcie nie odwraca wykonanego wyrzucenia gracza ani zewnętrznych komend/akcji wywołanych karą.
* `/panel` — otwiera panel moderacji; wymaga `punisherx.cmd.panel` lub uprawnień zarządzania. Poszczególne akcje nadal sprawdzają własne uprawnienia.
* Panel gracza udostępnia wyszukiwanie, szczegóły kar i szybkie nakładanie kar z szablonów. Szybkie kary wymagają `punisherx.cmd.punish`, a edycja presetów czasu i powodu — `punisherx.manage` lub `punisherx.manage.*`. Presety są zapisywane w `gui.punish.times` i `gui.punish.reasons` w `config.yml`.

## Zgłoszenia graczy

| Komenda | Działanie | Uprawnienie |
| --- | --- | --- |
| `/report` | Wybór gracza i powodu w formularzu lub GUI ekwipunku. | Dostępne graczom; brak osobnej permisji. |
| `/report <gracz>` | Wybór powodu dla wskazanego gracza. | Dostępne graczom. |
| `/report <gracz> <powód>` | Wysłanie zgłoszenia z własnym powodem. | Dostępne graczom. |
| `/reports` | Otwarcie skrzynki zgłoszeń; w konsoli lista. | `punisherx.see.reports` lub uprawnienia zarządzania zgłoszeniami. |
| `/reports gui (strona)` | Otwarcie przeglądarki zgłoszeń. | Ten sam dostęp do odczytu; tylko gracze. |
| `/reports book (strona)` | Książkowa skrzynka zgłoszeń niezależnie od konfiguracji. | Odczyt zgłoszeń; tylko gracz. |
| `/reports list (strona)` | Przegląd otwartych zgłoszeń. | Ten sam dostęp do odczytu. |
| `/reports view <id>` | Szczegóły zgłoszenia i decyzji, jeśli zostało zamknięte. | Ten sam dostęp do odczytu. |
| `/reports history (strona)` | Historia rozpatrzonych i odrzuconych zgłoszeń. | Ten sam dostęp do odczytu. |
| `/reports resolve <id> <uzasadnienie>` | Zamknięcie zgłoszenia jako rozpatrzonego. | `punisherx.manage.reports` lub uprawnienia zarządzania. |
| `/reports reject <id> <uzasadnienie>` | Zamknięcie zgłoszenia jako odrzuconego. | Ten sam dostęp do zarządzania. |

Powód i uzasadnienie decyzji muszą mieć 3–255 znaków. Nie można zgłosić siebie ani ponownie zgłosić tego samego gracza, gdy wcześniejsze zgłoszenie pozostaje otwarte. `reports.max-open-per-reporter` ogranicza liczbę otwartych zgłoszeń autora (domyślnie `3`). Zamknięcie zwalnia miejsce i nie nakłada automatycznie kary. Strony są numerowane od `1`. Wszystkie operacje administracyjne poza `gui` i `book` działają również w konsoli.

## Narzędzia administracyjne

`/prx` jest aliasem `/punisherx`. Poniższe operacje administracyjne wymagają `punisherx.cmd.prx`; na Paper `/prx help` jest obsługiwane osobno.

| Komenda | Działanie |
| --- | --- |
| `/prx help (strona)` | Pomoc dotycząca komend. |
| `/prx version` | Informacje o pluginie i wersji. |
| `/prx validate` | Sprawdzenie `config.yml`, `punish-templates.yml`, `DBAPI_config.yml` i wybranych tłumaczeń bez zmiany plików. |
| `/prx reload` | Walidacja YAML i przeładowanie pluginu. Błędny YAML zatrzymuje operację przed wyłączeniem działającej instancji. |
| `/prx diag` lub `/prx diagnostics` | Diagnostyka środowiska; na Paper także bibliotek załadowanych podczas działania. |
| `/prx export` | Eksport bazy danych. |
| `/prx import` | Import bazy danych. |
| `/prx migrate <źródło> <cel> [--force]` | Migracja między typami baz. Najpierw skonfiguruj połączenie docelowe; powtórz komendę, aby potwierdzić, lub użyj `--force`. |
| `/langfix` | Konwersja starszych placeholderów tłumaczeń. Wymaga `punisherx.cmd.prx`. |
| `/cache` | Najnowsze wpisy cache IP graczy dla każdego UUID. Tylko konsola. |

Migracja bazy jest niezależna od usługi migracji UUID na Paper używanej przez AuthGatewayX. Ta druga jest API integracji, a nie podkomendą `/prx migrate`.

## Platformy i składnia

Paper 1.21.7+ może używać natywnych dialogów dla zgłoszeń, `/banlist`, `/history`, `/check` i `/change-reason`. Na obsługiwanym Paper `/change-reason` lub `/change-reason <id>` może otworzyć formularz; nadal działa `/change-reason <id> <nowy_powód>`. Dialogami sterują `reports.use-dialogs`, `reports.admin-use-dialogs`, `dialogs.use-change-reason` i `dialogs.use-list-views`. Starszy Paper i Spigot używają GUI ekwipunku lub czatu. `/reports list` również może otworzyć natywny dialog, gdy jest włączony.

Aliasy w `config.yml` udostępniają alternatywne nazwy obsługiwanych komend. Na Spigot rejestracja komend dodatkowo sprawdza uprawnienia z `plugin.yml`; różnice dotyczące starszych węzłów opisuje strona [Uprawnienia](PERMISSIONS.md).

`<argument>` jest wymagany, `(argument)` opcjonalny, a `[--force]` to opcjonalna flaga. Przykłady czasu: `30s`, `10m`, `2h`, `7d`. Pominięcie czasu oznacza karę bezterminową. W obsługujących tę flagę komendach kar `--force` pomija ochronę celu; przy migracji bazy pomija potwierdzenie.

`--silent` wycisza wiadomości dla ukaranego i ogłoszenia kary na czacie. Wykonujący
otrzymuje prywatne potwierdzenie z informacją o trybie cichym. Jego treść można zmienić
w polu `silent_success` w sekcji danej komendy w pliku językowym. Działa również dla `kick all`, cofania kar oraz wszystkich typów kar
z `/punish`. Błędy pozostają widoczne dla wykonującego. Ekran rozłączenia przy kicku
lub banie, egzekwowanie kary, historia i logi pozostają aktywne. Kolejne komendy kar
PunisherX uruchamiane przez skonfigurowane akcje dziedziczą `--silent`; komunikaty
innych pluginów i własnych akcji podlegają ich ustawieniom.

W `/punish` można łączyć obie flagi i podać je przed lub po opcjonalnym poziomie:
`/punish Alex spam --force --silent` lub `/punish Alex spam 2 --silent --force`.
`--force` omija odporność celu; samo `--silent` nie zmienia sprawdzania uprawnień.

## Wsparcie antycheatów — oznaczone kary

Dodaj `--mark` lub `--mark=grim.speed` do `/ban`, `/banip`, `/mute`, `/warn`, `/jail`, `/kick` lub `/punish`. Samo `--mark` oznacza znacznik `default`; nazwy checków nie rozróżniają wielkości liter.

- `/unmark <gracz|all> [check] [--silent]` — cofa istniejące oznaczone kary; nie wstrzymuje przyszłych.
- `/unmark pause <check>` — cofa oznaczone kary danego checku i blokuje kolejne aż do ręcznego wznowienia.
- `/unmark resume <check>` — wznawia nakładanie kar przez ten check po naprawie antycheata.

Przykład: `ban Steve 7d Cheating --mark=grim.speed --silent`, a po wykryciu false positive: `/unmark pause grim.speed`.

Wymagane uprawnienie: `punisherx.cmd.unmark`. Blokady przetrwają restart. Ręczne kary pozostają aktywne, historia zachowuje audyt cofnięcia, a cofnięte kary z szablonów przestają zwiększać poziom eskalacji. Automatyczne kary PunisherX dziedziczą znacznik checku. Wyrzuconego gracza nie można automatycznie połączyć ponownie; cofnięcie kicka dotyczy wpisu historii. `--force` nie omija blokady checku. Wznowienie usuwa blokadę tylko w bieżącym zakresie serwera; blokadę `network` należy wznowić w zakresie `network`.

[Szczegóły, zakresy serwerów i ograniczenia](ANTICHEAT-MARKS.md).

Pełny przebieg, książki i ustawienia interfejsu: [Zgłoszenia graczy](REPORTS.md).

## Tłumaczenie pomocy `/prx help`

Całą treść pomocy zmienisz w sekcji `command-help` pliku `lang/messages_<język>.yml`:

- `border`, `header`, `spacer` — ramka, nagłówek i separator.
- `commands` — lista wyświetlanych wpisów. Możesz tłumaczyć opisy i argumenty, zmieniać kolejność, dodawać oraz usuwać wpisy. Nazwy komend i flag muszą pozostać zgodne z kodem.
- `navigation` — numer strony oraz klikalne przyciski poprzedniej i następnej strony.

Dostępne placeholdery nagłówka i nawigacji: `<plugin>`, `<page>`, `<total_pages>`, `<previous_page>`, `<next_page>`. Wartości stron są wyliczane automatycznie; każda strona mieści do 12 wpisów z `commands`. Pusta lista nadal pozwala wyświetlić nagłówek i nawigację strony 1/1. Edycja listy pomocy nie zmienia rejestracji komend ani uprawnień.

Teksty obsługują formatowanie wiadomości pluginu. Argumenty w liście `commands`, np. `<gracz>`, są opisem składni i nie są podstawiane. Placeholdery nagłówka i nawigacji są podstawiane przez kod. Apostrof wewnątrz pojedynczo cytowanej wartości YAML zapisuje się podwójnie. Na przykład:

```yaml
command-help:
  header: '<gold>Komendy <plugin>'
  navigation: '<gray><page>/<total_pages> <click:run_command:''/prx help <next_page>''><white>[Dalej]</white></click>'
  commands:
    - '<gold>/note list <gracz|uuid> (strona) <gray>- <white>Prywatne notatki administracji.'
```

W przykładzie `<gracz|uuid>` jest dosłownym opisem argumentu w `commands`, a `<next_page>` w nawigacji jest podstawianym placeholderem. Zastosuj zmiany przez `/prx reload`; pełne wartości domyślne znajdziesz w pliku językowym dołączonym do JAR.
