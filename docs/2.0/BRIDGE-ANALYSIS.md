# PunisherX 2.0 — analiza PunisherX-Proxy-Bridge

Ograniczenia obecnego mostu proxy i jego zależność od schematu PunisherX 1.x (§2.3 i §5 P0.2 strategii,
zadanie P0.2g). Dokument opisuje stan, nie projekt: wymagania i decyzje dla 2.0 są w §8–§10, a ich
realizacja należy do Skoków V–VII.

Dokument uzupełnia [FEATURE-CATALOG.md](FEATURE-CATALOG.md) (pozycje `TZ-…`, `IP-…`, `I-12`, ustalenia
U-54 i U-55) i [PAPER-SPIGOT-DIFF.md](PAPER-SPIGOT-DIFF.md). Nowe ustalenia kontynuują numerację (U-70…),
decyzje — listę przeznaczoną do `DECISIONS.md` (50…).

## 0. Punkt odniesienia i metoda

- Bridge: `SyntaxDevTeam/PunisherX-Proxy-Bridge` `main` @ `4e05f3f` (ten sam commit co w strategii),
  wersja `1.2.1-R0.1-SNAPSHOT`, klon tylko do odczytu w `/tmp`. Żadne zmiany nie trafiły do tamtego
  repozytorium (zmiany w bridge — VI.6, zadanie dla człowieka).
- PunisherX 1.x: `rework/2.0` = `main` @ `ea0d966` (kod pluginów bez zmian).
- Przeczytano cały kod produkcyjny obu modułów (6 plików Kotlin, 1167 wierszy łącznie z testami), deskryptory,
  domyślne `bridge.properties`, testy, `tools/ci`, workflow, README, CHANGELOG i wiki EN/PL.
- Po stronie PunisherX: `PunisherDatabaseSchema`, `DatabaseHandler` (zapis, odczyt, cofanie, zakres),
  `ProxyBridgeMessenger`, `OnlinePunishmentWatcher`, `BanIpCommand`, `IdentityRegistryStore`,
  `PunishmentUndoStore`, `MarkedPunishmentStore`, `PunisherIdentityMigrationStore`, `DatabaseBackup`.
- Uruchomienie: `./gradlew buildAll --console=plain` w klonie bridge — BUILD SUCCESSFUL, 14 testów zielonych
  (Velocity `BridgeDatabaseContractTest` 9, BungeeCord `BridgeBanRepositoryTest` 5). Testy runtime
  (prawdziwy Velocity/BungeeCord + MariaDB/MySQL) wymagają CI lub lokalnego MariaDB — lokalnie niedostępne.
- Sonda: tymczasowy test w klonie (usunięty po uruchomieniu) wywołał `BridgeDatabase.findActiveBan`
  na SQLite: (a) BANIP zapisany jako `2001:db8::1` znaleziony dla adresu kanonicznego, **nie** znaleziony
  dla adresu w postaci JDK `2001:db8:0:0:0:0:0:1` (potwierdzenie U-54 na kodzie bridge); (b) wiersz
  z `server = NULL` nie jest egzekwowany; (c) wiersz z `start` późniejszym niż zegar proxy nie jest
  egzekwowany (podstawa U-72).

## 1. Czym jest bridge

| Element | Velocity | BungeeCord |
|---|---|---|
| Moduł / artefakt | `punisherx-velocity-bridge`, `PunisherX-Velocity-Bridge-<v>.jar` (CI: `PunisherXBridge-Velocity`) | `punisherx-bungee-bridge`, `PunisherX-BungeeCord-Bridge-<v>.jar` (CI: `PunisherXBridge-BungeeCord`) |
| API / Java | Velocity API 4.3.1, toolchain Java 25 | BungeeCord API `26.1-R0.1-SNAPSHOT`, toolchain Java 21 |
| Klasy | `PunisherXVelocityBridge` (zdarzenia, harmonogram, komunikaty), `BridgeDatabase` (SQL), `BridgeConfig`, `VelocityLibraryLoader`, `BridgeEvent` (martwy) | `PunisherXBridgePlugin` (wszystko poza SQL), `BridgeBanRepository` (SQL) |
| Biblioteki bazy | pobierane przy starcie przez Libby (SyntaxDB core, HikariCP, MySQL Connector/J, Protobuf) do `plugins/punisherxbridge/lib/`; JAR < 10 MB (limit Hangar, sprawdzany w buildzie) | wbudowane w JAR (SyntaxDB z HikariCP i sterownikami MySQL, PostgreSQL, SQLite, MSSQL — choć używany jest tylko MySQL) |
| Konfiguracja | `plugins/punisherxbridge/bridge.properties`: `host` (wymagany, pusty = błąd), `port` (1–65535), `database`, `username`, `password`, `poll-interval-ms` (min 200); obsługa BOM UTF-8 | `plugins/PunisherXBridge/bridge.properties`: te same klucze, bez walidacji (pusty `host` → `localhost`, zły port → 3306), bez obsługi BOM |
| Komendy / uprawnienia | brak | brak |
| Kanał `punisherx:bridge` | rejestrowany; każda wiadomość oznaczana jako obsłużona i porzucana | rejestrowany; każda wiadomość anulowana i porzucana |
| Wersjonowanie | jedna wersja obu modułów; zgodność: bridge 1.2.x wymaga PunisherX ≥ 1.9.0 (README) | jw. |
| CI | `buildexplorer.yml`: build, testy, smoke start/stop/restart z izolowanym MySQL 8.4 (`tools/ci/bridge-schema.sql`), publikacja do Build Explorer | jw. (BungeeCord z Jenkinsa, bieżący build) |

Bridge nie ma zależności kodu od PunisherX. Jedynym kontraktem jest wspólna baza MySQL/MariaDB.

## 2. Kontrakt schematu 1.x używany przez bridge

### 2.1. Co bridge czyta

Jedno zapytanie (obie implementacje, różnią się tylko obsługą braku adresu IP), partiami po 128 sesji:

```sql
SELECT uuid, punishmentType, reason, endTime FROM punishments
WHERE server = 'network' AND start <= ? AND (endTime = -1 OR endTime > ?)
  AND ((punishmentType = 'BAN' AND uuid IN (…uuid…)) OR (punishmentType = 'BANIP' AND uuid IN (…ip…)))
ORDER BY start DESC
```

Velocity przy starcie dodatkowo wykonuje `SELECT uuid, punishmentType, reason, endTime, server, start FROM
punishments WHERE 1 = 0` — brak którejkolwiek kolumny blokuje gotowość (fail-closed, §3 BR-07).

| Element | Wymóg bridge | Zapis w PunisherX 1.x | Uwagi |
|---|---|---|---|
| Silnik | MySQL/MariaDB (`jdbc:mysql://` na sztywno) | SQLite (domyślnie), MySQL, MariaDB, PostgreSQL, MSSQL | Bridge działa tylko z MySQL/MariaDB (U-77). |
| Tabela | `punishments` (nazwa dosłowna, małe litery) | aktywne kary wszystkich typów | `punishmenthistory`, `punishment_undos`, `player_identity_domain` nie są czytane. |
| `uuid` | UUID gracza (`UUID.toString()`, małe litery) dla BAN; tekst adresu IP dla BANIP | BAN: UUID; BANIP: adres kanoniczny Guava (`canonicalIp`, skrócony IPv6) | MySQL `VARCHAR(36)` — za krótkie dla części adresów IPv6 (U-70). Bridge porównuje adres w postaci JDK — IPv6 nie pasuje (U-54). |
| `punishmentType` | dokładnie `BAN` albo `BANIP` | wielkie litery | Inne typy (MUTE, WARN, JAIL, KICK) ignorowane. |
| `server` | dokładnie `network` | `server` z `config.yml` po `trim().lowercase()`, domyślnie `network`; kolumna `DEFAULT 'network'` | Kary lokalne (`server: survival` itd.) nie są egzekwowane na proxy — zgodnie z modelem 1.x. `NULL` nie jest egzekwowany (sonda). |
| `start` | ms epoki, `≤` zegar **proxy** | `System.currentTimeMillis()` backendu w chwili kary | Rozjazd zegarów opóźnia egzekwowanie (U-72). |
| `endTime` | `-1` = bez końca, inaczej ms epoki `>` zegar proxy | `-1` albo `start + czas`; JAIL używa kodowania `< -1` (zegar `online_time_only`, §34) | Kodowanie JAIL nie dotyczy bridge, ale każda zmiana znaczenia `-1` łamie kontrakt. |
| `reason` | tekst wyświetlany w komunikacie | `VARCHAR(255)` utf8mb4 | Wyświetlany przez `Component.text`/`TextComponent` (bez interpretacji formatowania). |
| Cofnięcie | **brak wiersza** = brak kary | `/unban`, `/unpunish`, `/unmark`, GUI: `DELETE` z `punishments` (historia i `punishment_undos` zostają) | Bridge zakłada, że w `punishments` są tylko kary niecofnięte. |
| Wygaśnięcie | z czasu (`endTime`) | backend kasuje wygasłe wiersze przy odczycie (`getPunishments`) | Wygasłe wiersze graczy, którzy nie wracają, zostają w tabeli (U-71). |
| Wybór kary | najnowszy `start`; BAN po UUID ma pierwszeństwo przed BANIP | — | Wpływa tylko na treść komunikatu. |
| Konto | `SELECT` na `punishments` | backend zakłada i migruje schemat | Grant na poziomie tabeli: zmiana nazwy tabeli odbiera dostęp. |

### 2.2. Skutek zmian schematu po stronie backendu

| Zmiana w backendzie | Skutek w bridge 1.2.x |
|---|---|
| Usunięcie lub zmiana nazwy tabeli albo jednej z sześciu kolumn | Błąd zapytania → **odmowa wszystkich nowych logowań i transferów w sieci** (fail-closed), istniejące sesje bez kontroli. |
| Pozostawienie cofniętych lub wygasłych wierszy w `punishments` z flagą (zamiast `DELETE`) | Cofnięte bany **nadal egzekwowane** (bridge nie zna flagi). |
| Inna postać wartości: `ban` zamiast `BAN`, `Network` zamiast `network`, inne kodowanie `endTime`, sekundy zamiast milisekund, UUID bez myślników | Ciche nieegzekwowanie albo egzekwowanie nieskończone — bez błędu. |
| Przeniesienie aktywnego stanu do nowej tabeli bez aktualizacji `punishments` | Bridge egzekwuje zamrożony stan 1.x: nowe bany pominięte, cofnięte w 2.0 nadal aktywne. |
| Dodanie kolumn, indeksów, nowych tabel | Bez wpływu. |

Wniosek: każda zmiana modelu kar w 2.0 (jeden identyfikator kary, wygaśnięcie wyliczane bez kasowania,
nowe typy celu — decyzje 10, 12, 32, 34) łamie bridge 1.2.x albo po cichu, albo blokadą całej sieci.
Kompatybilność musi być rozstrzygnięta jawnie (§9, decyzje 51–52).

## 3. Zachowanie (Velocity i BungeeCord)

| ID | Element | Velocity | BungeeCord | Uwagi |
|---|---|---|---|---|
| BR-01 | Logowanie | `LoginEvent` (async): zapytanie SQL dla UUID + `remoteAddress.address.hostAddress`; ban → `denied` z komunikatem | `LoginEvent` z `registerIntent`, zapytanie w `runAsync`; brak UUID/adresu → odmowa | Obie bez JDBC na wątku zdarzeń sieci. |
| BR-02 | Transfer na backend | `ServerPreConnectEvent` (async): zapytanie SQL na żywo; ban → odmowa transferu **i rozłączenie** | `ServerConnectEvent`: tylko migawka z ostatniego uzgadniania (`cachedBans`), bez SQL | Na BungeeCord ban nałożony po ostatniej migawce nie blokuje transferu do następnego cyklu (cykl i tak rozłączy). |
| BR-03 | Uzgadnianie sesji | co `poll-interval-ms` (domyślnie 1000, min 200): wszyscy gracze proxy partiami po 128; ban → rozłączenie, jeśli adres sesji nadal równy migawce | jw.; dodatkowo odświeża `cachedBans` i stan zdrowia bazy; przy braku graczy `SELECT 1` | Brak współdzielonej kolejki — każde proxy czyta niezależnie (poprawka 1.2.0 względem `bridge_events.processed`). |
| BR-04 | Kanał pluginu | wiadomości porzucane | wiadomości anulowane (jawnie także od klienta) | Poprawka bezpieczeństwa 1.2.0: wcześniej BungeeCord wykonywał podrobione polecenia BAN. |
| BR-05 | Komunikat | stały, angielski: `PunisherX <TYP>`, `Reason: …`, `Duration: …` (`Permanent` dla `end < 0`) | jw., `Permanent` tylko dla `end == -1` | Niezależny od `ban.kick_message` i języka backendu (U-75). |
| BR-06 | Awaria bazy przy logowaniu/transferze | odmowa z `PunisherX: unable to verify access. Please retry shortly.`; transfer — odmowa **i rozłączenie** | jw.; transfer przy `databaseHealthy = false` — rozłączenie | Wiki: „istniejące sesje nie są rozłączane z powodu awarii” — nie dotyczy próby transferu (U-74). |
| BR-07 | Start bez bazy | konfiguracja błędna → brak harmonogramu i wszystkie logowania odrzucane do restartu; baza niedostępna → ponowienia co ≥ 5 s z cyklu uzgadniania, logowania odrzucane do skutku | baza niedostępna → logowania odrzucane, cykl próbuje połączyć ponownie | Fail-closed dla nowych wejść. |
| BR-08 | Awaria w trakcie | cykl uzgadniania loguje błąd (limit 1 na 30 s), sesje zostają | jw. | Fail-open dla istniejących sesji. |
| BR-09 | Tożsamość | UUID nadany przez proxy (online/offline wg konfiguracji proxy) | jw. | Brak sprawdzenia `player_identity_domain`/realm (U-55). |
| BR-10 | Adres IP | `InetAddress.getHostAddress()` (IPv6 nieskrócony), bez kanonizacji | jw. | U-54. |
| BR-11 | Zamknięcie | anulowanie zadania, zamknięcie puli | anulowanie, wyrejestrowanie kanału i nasłuchu, zamknięcie puli | — |

## 4. Ograniczenia (zakres funkcji)

| ID | Ograniczenie | Skutek | Kierunek 2.0 |
|---|---|---|---|
| BL-01 | Tylko egzekwowanie BAN/BANIP w zakresie `network`; brak nakładania i cofania kar, historii, `/check`, MUTE, WARN, KICK, JAIL, szablonów, notatek, zgłoszeń, API | Proxy nie jest platformą moderacji; komendy tylko na backendach (wymagany co najmniej jeden backend z PunisherX) | Pełne proxy (Skok V); bridge-only 2.0 (VI.4) |
| BL-02 | Tylko MySQL/MariaDB | Serwery z SQLite (domyślny silnik PunisherX), PostgreSQL lub MSSQL nie mogą używać bridge | Proxy 2.0 na tym samym storage (SyntaxDB) z jawną macierzą silników (decyzja 58) |
| BL-03 | Brak uprawnień i kontekstu backendu | Nie zna `punisherx.bypass.*` (w 1.x ochrona działa tylko przy nakładaniu, więc bez skutku dla egzekwowania); BANIP blokuje każde konto z adresu, także chronione | Polityka BANIP i powiązanych kont w core (decyzja 35) |
| BL-04 | Kary lokalne niewidoczne na proxy | Kara `server: survival` blokuje tylko ten backend; proxy wpuszcza i pozwala na transfer — po stronie backendu odmowa wejścia | Zakresy i delegacja w kontrakcie sieci (VI.1) |
| BL-05 | Opóźnienie egzekwowania do `poll-interval-ms` (domyślnie 1 s) dla graczy online | Gracz zbanowany na innym backendzie zostaje rozłączony przez proxy do ~1 s po zapisie | Powiadomienia przyspieszające + uzgadnianie (VI.2) |
| BL-06 | Komunikaty tylko po angielsku, bez szablonu i formatowania | Inny tekst niż przy odmowie na backendzie | Wspólne klucze komunikatów (decyzja 47) |
| BL-07 | Dwie niezależne implementacje tej samej reguły | Rozjazdy (BR-02, BR-05, konfiguracja, §1) | Jedna warstwa `punisherx-proxy` (§3 strategii) |
| BL-08 | Brak wersji schematu i kontroli zgodności z backendem | Niezgodna wersja backendu wykrywana dopiero błędem SQL albo wcale (§2.2) | Wersja schematu w bazie (decyzja 52) |
| BL-09 | Zależność od zegarów proxy i backendów | U-72 | Decyzja 54 |
| BL-10 | Pierwszy start Velocity wymaga HTTPS do Maven Central i repozytorium snapshotów SyntaxDevTeam (Libby) | Proxy bez wyjścia do internetu nie uruchomi bridge bez ręcznego cache `lib/` | Mechanizm bibliotek proxy w V.2 z tym samym zastrzeżeniem i dokumentacją |

## 5. Pozostałości kontraktu mostu w PunisherX 1.x

Do wersji 1.8 backend wysyłał bany przez kanał pluginu i kolejkę `bridge_events` (z flagą `processed`,
konsumowaną przez pierwszy proxy). Od 1.9.0 / bridge 1.2.0 egzekwowanie opiera się wyłącznie na `punishments`.
W kodzie 1.x zostały:

| Element | Stan w `ea0d966` | Skutek |
|---|---|---|
| `ProxyBridgeMessenger` (`notifyBan`, `notifyIpBan`, `registerChannel`, `unregisterChannel`) | wszystkie metody puste (`Unit`), identyczne w Paper i Spigot; wywoływane z `BanCommand`, `BanIpCommand`, `PunishCommand` (2×) i `GuiPunishmentService` (2×) w obu edycjach | Kanał `punisherx:bridge` **nie jest** rejestrowany na backendzie; wywołania nic nie robią. Opis w FEATURE-CATALOG §9 (krok 9) i I-12 poprawiony. |
| `DatabaseHandler.enqueueBridgeEvent` | brak wywołań w kodzie produkcyjnym (obie edycje); używany tylko w testach kontraktu (`MarkedPunishmentContractTest`, `SyntaxDbFunctionContractTest`) do przygotowania danych | martwy kod produkcyjny |
| Tabela `bridge_events` | tworzona przy starcie (MySQL i pozostałe silniki), w zbiorze `identityTables` | pusta w nowych instalacjach; w starszych — zaległe wiersze sprzed 1.9.0 |
| Czyszczenie `bridge_events` przy cofnięciu (`PunishmentUndoStore`, `MarkedPunishmentStore`) | `DELETE … WHERE processed = 0` | działa na pustej tabeli; bez skutku dla bridge 1.2.x (UN-02, UN-05, M-04) |
| `IdentityRegistryStore.normalizeActiveAddresses` | kanonizuje BANIP w `punishments` **i** nieprzetworzone `bridge_events` | część dla `bridge_events` bez znaczenia |
| `PunisherIdentityMigrationStore` | liczy, przenosi i dziennikuje wiersze `bridge_events` przy migracji konta | bez znaczenia dla egzekwowania |
| `DatabaseBackup` | eksportuje i przywraca `bridge_events` | bez znaczenia |
| `OnlinePunishmentWatcher` (pakiet `bridge`) | na **każdym** backendzie co `bridge.watchdog_period_ticks` (opcja ukryta, domyślnie 20 ticków) dla **każdego** gracza online: `getPunishments(uuid)` + `getPunishmentsByIP(ip)`; aktywny BAN/BANIP → `kick` z `ban.kick_message` | Backendowe odpowiednik uzgadniania BR-03: działa także bez bridge (sieć bez proxy-pluginu), ale kosztem 2 zapytań na gracza na cykl na każdym serwerze, bez indeksów (U-71). Przy błędzie zapytania nie rozłącza (U-14). Na Folii działa na wątku regionu globalnego, wykonując SQL synchronicznie. Koszt cyklu zmierzony w [BASELINE §6.3](BASELINE.md) (U-83). |

## 6. Testy bridge i przypadki regresji dla 2.0

Stan bazowy (lokalnie, `4e05f3f`): 14/14 testów jednostkowych zielonych. Testy runtime nieuruchomione lokalnie
(wymagają MariaDB/MySQL i dystrybucji proxy); w CI uruchamiane z MySQL 8.4.

Przypadki z testów bridge, które proxy 2.0 musi spełniać jako kontrakt regresji (V.5, §6 Skok V strategii):

| ID | Przypadek | Źródło |
|---|---|---|
| BT-01 | Aktywny sieciowy BAN bezterminowy blokuje; powód Unicode/emoji/apostrof/nowa linia zachowany | Velocity `login lookup returns permanent network ban…` |
| BT-02 | Wygasły, lokalny (`server` ≠ network), BANIP dla UUID i MUTE nie blokują | Velocity `…rejects expired local and non BAN…`, Bungee `local expired and future bans…` |
| BT-03 | Przy kilku aktywnych wybierana najnowsza (wpływ na komunikat) | Velocity `…chooses newest active network ban` |
| BT-04 | Sieciowy BANIP blokuje dokładnie ten adres, inny adres — nie | Velocity `current network BANIP…`, Bungee `network UUID and IP bans…` |
| BT-05 | Usunięcie (cofnięcie) kary zdejmuje egzekwowanie przy następnym odczycie | Bungee `network UUID and IP bans…` |
| BT-06 | Kara z przyszłym `start` nie blokuje (w 2.0 — zastąpić przypadkiem rozjazdu zegara, decyzja 54) | oba |
| BT-07 | Dwa niezależne węzły dostają ten sam wynik, bez „konsumowania” zdarzenia | Bungee `two proxies receive the same SQL result…` |
| BT-08 | Partie > 128 sesji bez nieograniczonej liczby parametrów SQL | Bungee `batch size above 128…` |
| BT-09 | Błąd SQL nie wygląda jak „brak kary” (wyjątek, nie pusta lista) | oba `…errors are propagated…`, `SQL failure never looks like an empty ban list` |
| BT-10 | Zamknięta pula: odczyt kary kończy się błędem, zamknięcie idempotentne | Velocity `closed pool…` |
| BT-11 | Runtime: prawdziwe proxy + baza, odmowa logowania TCP, odzyskanie po awarii bazy przy starcie bez restartu, czyste zamknięcie, start z pustym cache bibliotek | `src/runtimeTest`, `tools/ci/smoke.py` |
| BT-12 | (brakujący) BANIP IPv6 w obu zapisach adresu; adres IPv4-mapped | nowy — U-54 |
| BT-13 | (brakujący) niezgodna domena tożsamości → odmowa pracy węzła | nowy — U-55 |

Przypadki dotyczące `bridge_events` (`fetchPendingEvents`, `markProcessed`) opisują nieużywany kontrakt
i nie są przenoszone.

## 7. Wzorce warte przeniesienia do `punisherx-proxy`

1. Trwały stan w bazie jest jedynym autorytetem egzekwowania; każdy węzeł uzgadnia swoje sesje niezależnie,
   bez współdzielonej kolejki z flagą „przetworzone” (lekcja z 1.2.0).
2. Kontrola przy logowaniu **i** przy transferze, plus okresowe uzgadnianie sesji partiami o ograniczonym
   rozmiarze.
3. Rozłączenie po uzgadnianiu tylko, gdy sesja jest nadal tą samą sesją (UUID i adres jak w migawce).
4. Kanał pluginu nie przyjmuje poleceń — wiadomości od klienta i backendu są porzucane (§6 Skok VI: wiadomości
   od klienta nie inicjują kar).
5. Odróżnienie „brak kary” od „nie wiadomo” (wyjątek zamiast pustej listy) — przeciwieństwo backendu 1.x (U-14).
6. Fail-closed dla nowych wejść przy niedostępnej bazie, ponowna inicjalizacja bez restartu proxy,
   ograniczanie powtarzanych logów.
7. JDBC poza wątkiem zdarzeń sieci (Velocity `async = true`, BungeeCord `registerIntent` + `runAsync`).
8. Konto tylko do odczytu dla trybu bridge-only, uprawnienia minimalne.
9. Kontrola rozmiaru artefaktu Velocity (limit Hangar) i manifest bibliotek sprawdzany w buildzie.
10. Testy runtime na prawdziwym proxy z izolowaną bazą (start, odmowa logowania, awaria przy starcie, restart).

Czego nie przenosić: dwóch kopii reguł, porównania adresu bez kanonizacji, komunikatów na sztywno,
filtra `start <= now` jako jedynej ochrony przed karami „z przyszłości”, rozłączania przy nieudanym
transferze z powodu awarii (do rozstrzygnięcia w VI.3), martwego kodu `bridge_events`.

## 8. Ustalenia

Dotychczasowe ustalenia dotyczące bridge: **U-54** (IPv6 — teraz potwierdzone także sondą na kodzie bridge,
§0) i **U-55** (domena tożsamości) — opis w FEATURE-CATALOG §36.

| ID | Waga | Ustalenie | Dowód | Wymaganie 2.0 |
|---|---|---|---|---|
| U-70 | **wysoka (1.x, schemat)** | Kolumna `uuid` w `punishments` i `punishmenthistory` ma `VARCHAR(36)`, a BANIP zapisuje w niej adres kanoniczny. Adres IPv6 bez grup zerowych ma do 39 znaków (np. `2a01:4f8:c17:1a2b:3c4d:5e6f:7a8b:9c0d` — 37, typowe adresy prywatności SLAAC). Na MySQL (Connector/J `jdbcCompliantTruncation`, tryb ścisły), PostgreSQL i MSSQL zapis kończy się błędem — `/banip` takiego adresu zwraca `banip_db_error`; SQLite nie sprawdza długości. `ensureTargetNameCapacity` poszerza tylko `name`. | `PunisherDatabaseSchema` (MySQL DDL i `varchar("uuid", 36)`), `BanIpCommand`, długości policzone (`ipaddress`); potwierdzone sondą na MariaDB 11.8 (BASELINE.md §3.3); PostgreSQL i MSSQL do potwierdzenia (VII.2) | Cel IP jako osobny typ z kolumną mieszczącą każdy zapis tekstowy adresu (decyzja 56); test BANIP pełnego IPv6 dla każdego silnika. Kandydat do poprawki w 1.x. |
| U-71 | średnia (wydajność) | `punishments` nie ma indeksów poza kluczem `id`. Każde zapytanie bridge (logowanie, transfer, uzgadnianie co sekundę) i `OnlinePunishmentWatcher` (2 zapytania na gracza na cykl na każdym backendzie) to pełny skan tabeli. Tabela aktywna zawiera też wygasłe wiersze graczy, którzy nie wrócili (kasowane tylko przy odczycie dla danego gracza). Koszt rośnie z iloczynem liczby graczy i wierszy. | `PunisherDatabaseSchema` (brak `CREATE INDEX`), `BridgeDatabase`, `BridgeBanRepository`, `OnlinePunishmentWatcher`, `DatabaseHandler.getPunishments` | Indeksy pod zapytania egzekwowania, odczyt stanu z cache uzgadnianego (decyzje 55, 57); pomiar 1.x: [BASELINE §6.3](BASELINE.md). |
| U-72 | średnia (sieć) | Wartości `start`/`endTime` pisze zegar backendu, a bridge porównuje je z zegarem proxy (`start <= now`, `endTime > now`). Proxy spóźnione o Δ nie egzekwuje nowego bana przez Δ (sonda), a koniec kary przesuwa się o Δ; ten sam problem między backendami. W 1.x nie istnieją kary z przyszłym `start`, więc filtr `start <= now` tylko szkodzi przy rozjeździe zegarów. | sonda `findActiveBan(…, now = 500)` dla `start = 600` → brak; `BanIpCommand`/`DatabaseHandler` (`System.currentTimeMillis()`) | Decyzja 54; test rozjazdu zegara w VI.5. |
| U-73 | niska | Rozjazdy dwóch implementacji: transfer (SQL na żywo vs migawka), walidacja konfiguracji i BOM tylko w Velocity, `Permanent` dla `end < 0` vs `== -1`, Velocity utrzymuje martwy kod i testy `bridge_events` (`fetchPendingEvents`, `markProcessed`, `BridgeEvent`); BungeeCord dołącza do JAR sterowniki PostgreSQL/SQLite/MSSQL, których nie używa. | §1, §3 (BR-02, BR-05) | Jedna warstwa proxy (BL-07). Uwaga dla bridge 1.x (VI.6). |
| U-74 | średnia (polityka awarii) | Ta sama awaria bazy ma różne skutki zależnie od miejsca kontroli: bridge odrzuca nowe wejścia i **rozłącza** gracza przy próbie transferu, backend 1.x wpuszcza przy błędzie zapytania (U-14), `OnlinePunishmentWatcher` pomija kontrolę. Wiki bridge obiecuje, że awaria nie rozłącza istniejących sesji. | `onServerPreConnect`, `onServerConnect`, U-14, wiki bridge `ADMIN-GUIDE` | Jedna jawna polityka per operacja (logowanie, transfer, sesja, czat) dla wszystkich platform (P0.4, VI.3). |
| U-75 | niska | Komunikaty proxy stałe po angielsku, niezależne od `ban.kick_message`/języka backendu; typ pokazywany surowo (`BANIP`), bez identyfikatora kary. | `banMessage`, `banText`, `disconnect` | Wspólne klucze komunikatów i języki w adapterach proxy (decyzja 47, V.2). |
| U-76 | niska | Martwe pozostałości kontraktu `bridge_events` w PunisherX 1.x (§5): pusty `ProxyBridgeMessenger` wywoływany z 6 miejsc na edycję, nieużywane `enqueueBridgeEvent`, tabela tworzona, czyszczona, normalizowana, migrowana i eksportowana. Nazwa sugeruje działający kanał synchronizacji (§2.3 strategii). | §5 | 2.0 nie tworzy `bridge_events`; narzędzie migracji raportuje zaległe wiersze i ich nie przenosi (decyzja 53). |
| U-77 | średnia (zakres) | Bridge działa tylko z MySQL/MariaDB, a domyślny silnik PunisherX to SQLite; z PostgreSQL/MSSQL sieć nie ma egzekwowania na proxy. | `BridgeConfig.jdbcUrl`, `connectDatabase`, `config.yml` `database.type` | Decyzja 58. |

## 9. Wpływ na 2.0: mieszanie wersji

| Backend | Proxy | Stan | Kierunek |
|---|---|---|---|
| 1.x ≥ 1.9.0 | bridge 1.2.x | wspierane dziś | bez zmian (linia 1.x) |
| 2.0 bez warstwy zgodności | bridge 1.2.x | blokada wszystkich wejść (zmienione kolumny/tabela) albo egzekwowanie zamrożonego stanu 1.x (tabela pozostawiona) | **niedopuszczalne** — decyzja 51 |
| 2.0 z widokiem zgodności `punishments` | bridge 1.2.x | BAN/BANIP sieciowe IPv4 egzekwowane jak dziś; IPv6 jak dziś nie (U-54) | stan przejściowy, decyzja 51 |
| 1.x | proxy 2.0 (full lub bridge-only) | brak wersji schematu 2.0 | odmowa startu z komunikatem — decyzja 52 |
| 2.0 | proxy 2.0 bridge-only | docelowe zastąpienie bridge | VI.4 |
| 2.0 (backendy) + proxy 2.0 full | — | docelowy model sieci (§4.4 strategii) | VI.1–VI.3 |

## 10. Decyzje (bridge) dla P0.4

Kontynuacja listy decyzji do `DECISIONS.md`:

50. **Stary bridge jest produktem przejściowym linii 1.x.** Nie rozbudowujemy go o nowe kary ani tryby
    (§10 strategii, wiersz „Rozbudowa starego Proxy Bridge”). Zastępuje go tryb bridge-only artefaktu proxy 2.0
    (VI.4). Wycofanie lub wersja kompatybilna z 2.0 to decyzja i praca w repozytorium bridge (VI.6, zadanie
    człowieka); do tego czasu 2.0 musi zachować ścieżkę z §9. Alternatywa „rozwijać bridge jako lekki
    produkt obok 2.0” odrzucona — druga kopia reguł i druga zależność od schematu.
51. **Warstwa zgodności dla bridge 1.2.x jako widok.** Przy migracji do 2.0 na MySQL/MariaDB narzędzie migracji
    (VII.1) przenosi tabelę 1.x pod nazwę archiwalną i tworzy widok `punishments` z kolumnami `uuid`,
    `punishmentType`, `reason`, `start`, `endTime`, `server`, zawierający wyłącznie aktywne, niecofnięte
    BAN/BANIP w zakresie `network`, z wartościami w postaci 1.x (typ wielkimi literami, `-1`, ms epoki).
    Widok jest tworzony domyślnie (bo brak warstwy daje blokadę sieci albo egzekwowanie nieaktualnego stanu),
    raport migracji o nim informuje, a osobna operacja go usuwa po wymianie proxy. Kontrakt widoku testuje
    się przypadkami BT-01…BT-10. Szczegóły (nazwy, uprawnienia `SELECT` na widoku) — VI.4.
    Odrzucone: (a) brak zgodności i wymóg jednoczesnej aktualizacji — ryzyko blokady całej sieci przy
    stopniowym wdrażaniu; (b) podwójny zapis do starej tabeli — dwa źródła prawdy (§10 strategii);
    (c) pozostawienie tabeli 1.x bez zmian — cofnięcia w 2.0 nie zdejmowałyby banów na proxy.
52. **Jawna wersja schematu.** Baza 2.0 przechowuje wersję schematu i identyfikator instalacji; każdy węzeł 2.0
    (backend, proxy full, bridge-only) sprawdza ją przy starcie i odmawia pracy przy niezgodności, zamiast
    wykrywać ją błędem SQL (BL-08, §6 Skok VI: „nie zezwalać na niepotwierdzone mieszanie wersji”).
53. **Z bridge przenosimy wzorce z §7, a nie kod.** Przypadki BT-01…BT-13 stają się testami kontraktu proxy
    (V.5). `bridge_events`, `ProxyBridgeMessenger` i `enqueueBridgeEvent` nie przechodzą do 2.0; narzędzie
    migracji raportuje zaległe wiersze `bridge_events` i ich nie importuje (U-76).
54. **Czas egzekwowania.** Egzekwowanie nie odrzuca kar z powodu `start` późniejszego niż zegar węzła (2.0 nie ma
    kar odroczonych; gdyby powstały — osobne pole i reguła). Węzeł przy starcie i okresowo porównuje swój zegar
    z zegarem bazy i ostrzega przy rozjeździe ponad próg; koniec kary liczony z zegara węzła (U-72). Szczegóły
    progu — VI.2/VI.3.
55. **Indeksy pod egzekwowanie.** Schemat 2.0 ma indeksy pod odczyty aktywnych kar (cel, typ, zakres), a stan
    aktywny nie zależy od kasowania przy odczycie (decyzja 12). Wydajność 1.x mierzymy w P0.3c (U-71).
56. **Cel IP w schemacie.** Cel kary jest typowany (gracz/adres), a kolumna adresu mieści każdy zapis tekstowy
    adresu (≥ 45 znaków); zapis wyłącznie w postaci kanonicznej z jednej funkcji common (decyzja 34). Test BANIP
    pełnego IPv6 i IPv4-mapped na każdym silniku (VII.2). Poprawka U-70 dla 1.x zgłoszona jako kandydat.
57. **Uzgadnianie sesji na backendzie.** `OnlinePunishmentWatcher` zastępuje mechanizm uzgadniania core (VI.2)
    czytający stan z cache odświeżanego z bazy, bez zapytań na gracza na cykl i bez SQL na wątku regionu Folii.
58. **Silniki bazy w proxy 2.0.** Proxy (full i bridge-only) korzysta z tego samego adaptera storage (SyntaxDB)
    co backend; tryb sieciowy wymaga silnika sieciowego (MySQL, MariaDB, PostgreSQL, MSSQL), SQLite tylko dla
    proxy samodzielnego bez backendów współdzielących bazę. Macierz potwierdzana testami (VII.2). Alternatywa
    „tylko MySQL jak bridge” odrzucona — wyklucza obsługiwane dziś silniki (U-77).
