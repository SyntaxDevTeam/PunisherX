# PunisherX 2.0 — rejestr decyzji

Rejestr decyzji architektonicznych i biznesowych przebudowy 2.0. Zamyka etap P0 (§5 P0.4 strategii):
potwierdza produkty, macierz platform i Java, właściciela operacji w sieci, kompatybilność komend i API,
sposób przenoszenia danych, minimalny zakres proxy, zasady fail-open/fail-closed, kwestie IP, retencji,
prywatności i zaufania między usługami oraz rozbieżności wobec wcześniejszego planu 2.0.

**Status wszystkich decyzji w tym dokumencie:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09).
Właściciel projektu (WieszczY85) 9.12.2026 przekazał agentowi zatwierdzanie decyzji projektowych.
Data zatwierdzenia: 2026-12-10, o ile przy decyzji nie podano innej.

**Punkt odniesienia:** strategia [STRATEGY-PL.md](STRATEGY-PL.md) (`main` @ `ea0d966`), dokumenty P0:
[FEATURE-CATALOG.md](FEATURE-CATALOG.md), [PAPER-SPIGOT-DIFF.md](PAPER-SPIGOT-DIFF.md),
[BRIDGE-ANALYSIS.md](BRIDGE-ANALYSIS.md), [BASELINE.md](BASELINE.md), [DATA-1X.md](DATA-1X.md).

## 0. Zasady rejestru

- **Identyfikatory.** `S-xx` — decyzje z §10 strategii; `P-xx` — platformy i Java; `F-xx` — polityka awarii;
  `Y-xx` — IP, retencja, prywatność, zaufanie; `R-xx` — rozbieżności wobec
  [`../PUNISHERX-2.0-ARCHITECTURE-PL.md`](../PUNISHERX-2.0-ARCHITECTURE-PL.md); `1`…`63` — decyzje
  z inwentaryzacji P0 (numeracja z dokumentów źródłowych, §6); `B-xx` — decyzje ze stanu bazowego (§6.2);
  `O-xx` — sprawy przekazane do etapów (§7); `SK1-xx`, `SK2-xx`, … — decyzje podjęte w skokach realizacji I, II, … (§8).
- **Zmiana decyzji.** Właściciel może zmienić każdą decyzję komentarzem w PR. Zmiana zatwierdzona później
  (przez właściciela lub przez agenta w kolejnym etapie) dostaje **nowy wpis** z polem „Zastępuje”.
  Stary wpis zostaje i dostaje status „zastąpiona przez …”. Wpisów nie usuwa się.
- **Pierwszeństwo.** Strategia jest źródłem prawdy dla celu i zakresu. Ten rejestr rozstrzyga sprawy, które
  strategia zostawia do potwierdzenia. W razie sprzeczności z dokumentem roboczym P0 obowiązuje ten rejestr,
  a dokument roboczy trzeba poprawić.
- **Decyzja to nie wykonanie.** Wpis określa kierunek i ograniczenia. Szczegóły techniczne (nazwy kluczy,
  klas, tabel) ustala etap wskazany w polu „Realizacja”, bez zmiany sensu decyzji.
- **Weryfikacja.** Decyzje dotyczące zachowania mają test w etapie realizacji. Decyzja, której nie da się
  potwierdzić testem w zadeklarowanym zakresie, wraca do rejestru jako nowy wpis z korektą.

---

## 1. Decyzje strategiczne (§10 strategii)

### S-01. Gałąź, wersja i utrzymanie 1.x

- **Decyzja:** przebudowa na `rework/2.0` (z `main` @ `ea0d966`) i piętrowych gałęziach etapów
  `agent/2.0-<etap>`. Wersja gałęzi 2.0: `2.0.0-DEV`. Linia 1.x na `main` przyjmuje wyłącznie poprawki
  bezpieczeństwa, utraty danych i krytyczne błędy. Każda istotna poprawka 1.x trafia do
  [BACKPORTS.md](BACKPORTS.md). Po wydaniu stabilnego 2.0.0 linia 1.x dostaje takie poprawki jeszcze
  co najmniej przez 6 miesięcy. Koniec utrzymania ogłaszamy z wyprzedzeniem w README i na stronach wydań.
- **Uzasadnienie:** §5 P0.1 i §8 strategii („ograniczone utrzymanie 1.x po migracji”). Bez okresu przejściowego
  serwery, które nie mogą od razu migrować (sieć z bridge, nietypowy silnik bazy), zostałyby bez poprawek
  bezpieczeństwa. Bez daty końcowej utrzymanie dwóch linii nie miałoby końca.
- **Rozważone alternatywy:** praca bezpośrednio na `main` za flagami — odrzucone, bo łamie stabilność 1.x;
  natychmiastowe zakończenie 1.x przy wydaniu 2.0 — odrzucone, bo przenosi ryzyko migracji na użytkowników;
  utrzymanie bez terminu — odrzucone (§8, rozjazd linii).
- **Realizacja:** P0.1 (zrobione). Długość okresu utrzymania właściciel może zmienić przed wydaniem (VII).

### S-02. Produkty i platformy

- **Decyzja:** cztery artefakty uruchomieniowe (§4.1): `PunisherX-Paper` (Paper, Folia i zweryfikowane forki),
  `PunisherX-Spigot`, `PunisherX-Velocity`, `PunisherX-BungeeCord`, oraz artefakt deweloperski
  `PunisherX-API` w repozytorium Maven. Folia nie ma osobnego produktu. Fork jest wspierany wyłącznie po
  przejściu smoke testu, nie na podstawie nazwy. Wersje i Java — §2 (P-01…P-07).
- **Uzasadnienie:** §3.2, §4.1 i runda 1 §9 strategii (jeden projekt, odrębne artefakty). Różne wymagania Java
  (Velocity 4 — Java 25) i różne bootstrapy wykluczają jeden JAR.
- **Rozważone alternatywy:** jeden uniwersalny JAR — odrzucone (konflikt Java, bibliotek i bootstrapu);
  osobny artefakt Folia — odrzucone, bo port synchronizacji (decyzja 42) pokrywa różnice; rezygnacja ze Spigota
  lub BungeeCord — odrzucone, bo strategia traktuje obie platformy jako równorzędne cele.
- **Realizacja:** I.1 (moduły), I.6/I.7 (Paper), IV.7 (Spigot), V.2/V.4 (proxy), VII.5 (pakowanie, CI).

### S-03. Właściciel operacji w sieci

- **Decyzja:**
  1. Każda operacja ma dokładnie jeden zapis autorytatywny we wspólnym trwałym magazynie. Równoległe operacje
     serializuje baza (blokada lub porównanie wersji celu, ograniczenia unikalności), nie pamięć procesu.
     Nie ma drugiej kopii decyzji w innym magazynie ani na liście banów platformy (U-15).
  2. Kary w zakresie `network` zapisuje pełne proxy, jeśli jest wdrożone. W trybie bridge-only zapisuje je
     backend, a proxy tylko czyta i egzekwuje.
  3. Kary w zakresie serwera i wszystkie funkcje świata (Jail, lokalizacje, GUI) zapisuje backend.
  4. Gdy w sieci działa kilka pełnych proxy, wszystkie są równorzędnymi właścicielami zakresu `network`
     przez wspólną bazę. Nie ma wyboru lidera ani automatycznego przejmowania roli.
  5. Węzeł bez prawa do danego zakresu nie zapisuje kary w tym zakresie. Przekazuje żądanie właścicielowi
     przez uwierzytelniony kanał (VI.1) albo odrzuca je z jasnym komunikatem. Gdy właściciel jest
     niedostępny, operacja jest odrzucana. Nie ma zapisu awaryjnego w innym miejscu.
- **Uzasadnienie:** §4.2, §6 Skok VI strategii, runda 2 §9 („jedna logiczna decyzja, wiele uprawnionych
  efektów”). Serializacja w bazie działa także przy wielu proxy i po restarcie, w przeciwieństwie do blokad
  w pamięci. Zakaz zapisu awaryjnego usuwa ryzyko rozdwojenia historii.
- **Rozważone alternatywy:** niezależny zapis na proxy i backendzie z późniejszym scalaniem — odrzucone (podwójne
  kary, §4.2); jeden centralny proces koordynujący — odrzucone dla 2.0.0 (dodatkowy element infrastruktury,
  §4.2 „nie oznacza konieczności uruchomienia osobnego procesu”); automatyczny failover — odrzucony bez projektu
  (§4.2).
- **Realizacja:** II.2/II.8 (serializacja i idempotencja w storage), VI.1 (kanał i autoryzacja węzłów),
  VI.5 (testy sieci mieszanej).

### S-04. Zakres MUTE na proxy

- **Decyzja:** samodzielne proxy egzekwuje MUTE tylko na ścieżkach, które rzeczywiście przechwytuje i dla
  których test potwierdza blokadę. Katalog możliwości proxy raportuje każdą ścieżkę osobno (czat,
  komendy z listy, wiadomości prywatne proxy), ze stanem „obsługiwane”, „ograniczone” albo
  „nieobsługiwane”. Ograniczenia znane z góry (np. podpisany czat, którego proxy nie może bezpiecznie
  zablokować bez rozłączenia klienta) są domyślnie „nieobsługiwane”, dopóki test nie wykaże inaczej.
  Pełny MUTE w sieci zapewnia backend z PunisherX. Komenda MUTE na samodzielnym proxy zapisuje karę
  i podaje administratorowi, na których ścieżkach ją egzekwuje.
- **Uzasadnienie:** §4.3 i §8 strategii („brak obietnicy pełnego proxy-only mute”). Rzetelny raport z katalogu
  możliwości spełnia zasadę „nie reklamować funkcji szerszej niż udowodnione możliwości”.
- **Rozważone alternatywy:** brak MUTE na proxy — odrzucone (część ścieżek da się egzekwować, a kara jest
  potrzebna dla sieci z backendami); deklarowanie pełnego MUTE — odrzucone (fałszywa gwarancja).
- **Realizacja:** I.2 (katalog możliwości), V.3 (zakres i testy), VI.5 (sieć mieszana).

### S-05. Komendy i API 1.x

- **Decyzja:** nazwy komend, aliasy domyślne, semantyka kar i nazwy uprawnień o niezmienionym znaczeniu zostają
  (decyzje 1–8). Składnię zmieniamy tylko jawnie, przez `COMMANDS.md` z wpisami migracyjnymi (III.5).
  Kierunek składni — R-06. Nowe publiczne API jest osobnym, wersjonowanym artefaktem bez klas platform
  (decyzja 30), oznaczonym jako przedpremierowe do stabilnego wydania. O cienkiej fasadzie starego API
  odczytowego rozstrzyga III.7 na podstawie testu z typowymi integracjami. Fasada nie może utrzymywać starego
  silnika ani `DatabaseHandler`.
- **Uzasadnienie:** §6 Skok III i §10 strategii. Administratorzy i automaty (antycheaty, inne pluginy)
  wywołują komendy tekstem, więc każda zmiana składni ma koszt poza PunisherX.
- **Rozważone alternatywy:** nowa składnia i API bez zgodności (stary plan, R-05/R-06) — odrzucone jako domyślne;
  pełna zgodność binarna starego API — odrzucona (wymagałaby utrzymania modeli 1.x, strategia: „nie obiecywać
  bez testów”).
- **Realizacja:** III.5, III.6, III.7.

### S-06. Migracja danych 1.x

- **Decyzja:** osobne narzędzie migracji: sprawdzenie wersji źródła, kopia, migracja próbna, raport zgodności,
  import do nowego schematu, porównanie danych, jawne przełączenie (decyzje 59–63, MR-01…MR-16).
  Pierwszy start 2.0 nigdy nie zmienia tabel 1.x. Jeśli 2.0 wykryje dane 1.x bez schematu 2.0, nie startuje
  „na pustej bazie”. Przechodzi w stan „wymagana migracja”: odrzuca zapisy, a logowanie obsługuje wg F-01.
  Administrator wybiera migrację albo jawnie potwierdza świeżą instalację. Zgodność ze starym bridge
  zapewnia widok (decyzja 51). Powrót na 1.x jest możliwy z kopii. Kary nałożone już w 2.0 obsługuje
  procedura wycofania z VII (zatrzymanie operacji i rejestr zmian albo zaakceptowana utrata).
- **Uzasadnienie:** §2.4, §6 Skok VII i §10 strategii. Start na pustej bazie po aktualizacji zdjąłby po cichu
  wszystkie bany. Stan „wymagana migracja” jest bezpieczniejszy, nawet kosztem czasowej odmowy wejść.
- **Rozważone alternatywy:** automatyczna konwersja przy starcie — odrzucona (§6 Skok VII); brak migracji, import
  tylko na zamówienie (stary plan, R-01) — odrzucony (§1 strategii: dane nie znikają bez decyzji); start
  na pustej bazie z ostrzeżeniem — odrzucony (cicha utrata egzekwowania).
- **Realizacja:** VII.1–VII.3; wykrywanie danych 1.x — I.5/II.2 (schemat z wersją, decyzja 52).

### S-07. Magazyny danych

- **Decyzja:** 2.0 wspiera silniki deklarowane w 1.x: SQLite, MySQL, MariaDB, PostgreSQL i Microsoft SQL Server,
  wyłącznie przez SyntaxDB (jeden adapter storage). Wsparcie silnika ogłaszamy dopiero po przejściu testów
  integracyjnych na prawdziwym silniku (schemat, transakcje, blokady, migracja 1.x, Unicode, backup).
  MariaDB testujemy osobno, choć korzysta ze ścieżki MySQL. H2 i DuckDB nie są magazynem 2.0. Sieć wymaga
  silnika sieciowego; SQLite tylko dla instalacji jednowęzłowych (decyzja 58).
- **Uzasadnienie:** §6 Skok VII i §10 strategii („nie zakładać wsparcia nowego silnika bez testów”; „nie zastępować
  istniejących silników bez zgody”). Lokalnie da się testować SQLite i MariaDB (BASELINE §2). PostgreSQL
  i SQL Server wymagają usług w CI (VII.2).
- **Rozważone alternatywy:** ograniczenie do SQLite + MySQL/MariaDB — odrzucone (usuwa wspierane silniki bez
  decyzji użytkowników); dodanie H2 — odrzucone (§8, rozszerzenie zakresu).
- **Realizacja:** I.5 (SQLite), II.2 (MariaDB), VII.2 (pełna macierz w CI).

### S-08. Polityka awarii

- **Decyzja:** jawna polityka per operacja, opisana w §3 (F-01…F-10). Zapis kary nigdy nie działa w trybie
  fail-open. Jedyny przełącznik administratora dotyczy dopuszczania nowych wejść bez wiarygodnego stanu.
  Ma bezpieczną wartość domyślną i jest widoczny w logu i diagnostyce.
- **Uzasadnienie i alternatywy:** §3.
- **Realizacja:** II.2, II.8, VI.3.

### S-09. Przyszłość starego bridge

- **Decyzja:** bridge 1.2.x pozostaje produktem przejściowym linii 1.x i nie dostaje nowych funkcji (decyzja 50).
  2.0 zastępuje go trybem bridge-only artefaktów proxy (VI.4). Zgodność na czas wymiany zapewnia widok
  `punishments` (decyzja 51). Archiwizacja repozytorium bridge to praca człowieka po potwierdzeniu adopcji
  (VI.6, zablokowane w planie).
- **Uzasadnienie i alternatywy:** BRIDGE-ANALYSIS §10, §2.3 i §6 Skok VI strategii.
- **Realizacja:** VI.4, VI.6.

### S-10. REST i kolejne platformy

- **Decyzja:** poza zakresem 2.0.0: REST/zdalne API, panel WWW, nowe silniki baz, platformy spoza S-02
  (Fabric, Sponge, Minestom, Waterfall, Velocity 3), wiele więzień na serwer, podział produktu na edycje.
  Każde z nich wymaga osobnej decyzji po stabilizacji 2.0.
- **Uzasadnienie:** §8 („2.0 odchodzi w niekontrolowane rozszerzenia”) i runda 3 §9 strategii.
  Waterfall jest wycofany przez autorów. Velocity 3 nie jest celem obecnego bridge (Velocity 4).
- **Rozważone alternatywy:** REST w 2.0.0 jako zamiennik API — odrzucone (§6 Skok III: osobna decyzja
  o uwierzytelnianiu i ochronie danych).
- **Realizacja:** brak w 2.0.0.

---

## 2. Macierz platform, wersji i Java

### P-01. Macierz docelowa

Stan na 2026-12-10. „Najwyższa” oznacza najwyższą wersję znaną w chwili decyzji. Nowsze wersje dochodzą po
smoke teście i nie wymagają nowego wpisu, o ile nie zmieniają minimum.

| Artefakt | Platforma | Minimalna wersja | Najwyższa wersja | Bajtkod | Java uruchomienia | Weryfikacja |
|---|---|---|---|---|---|---|
| `PunisherX-Paper` | Paper | 1.20.6 | 26.3 | 21 | 21+ oraz wymaganie danej wersji serwera | smoke min/max: I.7, IV.9; dialogi od 1.21.7 (P-05) |
| `PunisherX-Paper` | Folia | wersje z testem IV.8 | wersje z testem IV.8 | 21 | jak Paper | IV.8 (scheduler, wiele regionów) |
| `PunisherX-Paper` | forki (np. Canvas) | wersje z testem | wersje z testem | 21 | jak Paper | smoke test każdego deklarowanego forka (P-06) |
| `PunisherX-Spigot` | Spigot | 1.20.6 | 26.3 | 21 | 21+ oraz wymaganie danej wersji serwera | IV.7, IV.9 |
| `PunisherX-Velocity` | Velocity 4 | 4.x z testem V.2 | 4.x z testem V.2 | 25 | 25+ (wymaganie Velocity 4) | V.2, V.5 |
| `PunisherX-BungeeCord` | BungeeCord | wersja API z testem V.4 (punkt wyjścia: 26.1, jak bridge) | jw. | 21 | 21+ | V.4, V.5 |
| `PunisherX-API` | biblioteka (JVM) | — | — | 21 | 21+ | III.6 (integracja Kotlin i Java) |

### P-02. Java we wspólnych modułach

- **Decyzja:** `punisherx-api`, `punisherx-common`, `punisherx-core`, `punisherx-storage`, `punisherx-bukkit`,
  `punisherx-proxy` oraz adaptery Paper, Spigot i BungeeCord celują w bajtkod Java 21. Tylko adapter
  Velocity może celować w Java 25. Wspólny moduł nie może używać API nowszego niż Java 21. Pilnuje tego
  `jvmToolchain(21)`/`release 21` we wspólnej regule budowania (I.1).
- **Uzasadnienie:** §5 P0.4 strategii („wspólne moduły nie mogą wymusić Java 25 na artefakcie mającym działać na
  Java 21”). Velocity 4 i tak wymaga Java 25, więc wyższy cel w samym adapterze niczego nie wyklucza.
- **Rozważone alternatywy:** wszystko na Java 25 — odrzucone (wyklucza Paper/Spigot 1.20.6–1.21.x na Java 21);
  adapter Velocity też na 21 — dopuszczalne, ale bez korzyści. Wybór zostawiony V.2, z warunkiem ≤ 25.
- **Realizacja:** I.1, I.4 (kontrola granic), I.7 (smoke test na Java 21).

### P-03. Minimalna wersja Minecraft dla backendu

- **Decyzja:** 2.0 utrzymuje minimum 1.x: 1.20.6 dla Paper i Spigota. Różnice między wersjami obsługuje katalog
  możliwości (decyzja 43), a nie kopie kodu. Natywne drzewo Brigadier Paper jest dostępne od 1.20.6
  (`LifecycleEvents.COMMANDS`), więc minimum nie blokuje pełnego Brigadiera. Podniesienie minimum to
  osobny wpis. Uzasadnieniem musi być konkretne API, którego brak wymagałby drugiej implementacji reguły.
- **Uzasadnienie:** 1.x deklaruje 1.20.6–26.3 (README). Podniesienie minimum przy okazji przebudowy usunęłoby
  wspierane serwery bez korzyści dla architektury. 1.20.6 jest też pierwszą linią wymagającą Java 21,
  zgodnie z P-02.
- **Rozważone alternatywy:** „jedna wybrana linia API, bez fallbacków” (stary plan, R-15) — odrzucona jako domyślna;
  minimum 1.21.x — odrzucone na tym etapie (brak API, które by tego wymagało; do ponownej oceny w IV, jeśli
  smoke test 1.20.6 ujawni koszt).
- **Realizacja:** I.7 (smoke test minimalnej wersji na Java 21), IV.9.

### P-04. Minimalna Java w testach

- **Decyzja:** CI uruchamia smoke test Paper na Java 21 z najwyższą wersją serwera, która jeszcze działa na Java 21
  (linia 1.21.x), oraz na najwyższej wersji serwera z wymaganą przez nią Javą. Testy jednostkowe wspólnych
  modułów biegną na toolchainie 21.
- **Uzasadnienie:** nowsze linie serwera wymagają nowszej Javy (pomiar startu 26.3 w BASELINE §6 wykonano na
  Corretto 25). Sam test na najnowszym serwerze nie dowodzi więc działania na Java 21.
- **Realizacja:** I.7, VII.5.

### P-05. Dialogi i nowsze API Paper

- **Decyzja:** dialogi Paper i nowsze zdarzenia logowania działają od Paper 1.21.7, wykrywane przez katalog
  możliwości. Kod korzystający z nowszego API jest izolowany w adapterze Paper (wzorzec `paperModern`,
  decyzja 20). Starsze Paper i Spigot dostają odpowiednik GUI/czat (§4.3 strategii).
- **Realizacja:** IV.4.

### P-06. Forki i środowiska zgodne

- **Decyzja:** fork jest deklarowany jako wspierany tylko po przejściu smoke testu startu, przeładowania
  i zamknięcia w tej samej procedurze co Paper. Brak testu nie blokuje uruchomienia, ale README go nie
  wymienia. 1.x potwierdziło Canvas 26.2. Ten wynik nie przechodzi automatycznie na 2.0.
- **Uzasadnienie:** §3.2 strategii („wsparcie deklarujemy na podstawie weryfikacji, nie nazwy”).
- **Realizacja:** IV.9, VII.5.

### P-07. Biblioteki uruchomieniowe

- **Decyzja:** każdy artefakt ma jeden model dostarczania bibliotek (pakowanie albo loader platformy). Ten sam
  moduł nie łączy obu modeli, żeby nie powstały dwie kopie SyntaxDB, Kotlin, Adventure ani klas API
  w różnych classloaderach. Biblioteki ładowane przy starcie mają niezmienne wersje. Start z wypełnioną
  pamięcią podręczną bibliotek nie wymaga sieci (U-82). Klasy `punisherx-api` mają jedną tożsamość
  w JVM serwera.
- **Uzasadnienie:** §8 strategii (konflikty bibliotek), U-82 (SNAPSHOT-y rozwiązywane przy każdym starcie), stary
  plan §12.1 (zbieżny, R-17).
- **Realizacja:** I.6 (Paper), IV.7 (Spigot), V.2/V.4 (proxy), VII.5 (kontrola zawartości JAR-ów).

---

## 3. Zasady fail-open / fail-closed

Pojęcia: **wiarygodny stan** = wynik odczytu z bazy zakończony powodzeniem albo migawka stanu celu w cache
nie starsza niż `max-state-age`, odświeżana z bazy. **Stan nieznany** = brak wiarygodnego stanu
(błąd zapytania, przekroczony czas, baza niedostępna, brak migawki). Stan nieznany nigdy nie oznacza
„brak kary” (U-14).

| ID | Sytuacja | Zachowanie 2.0 | Konfigurowalne | Stan 1.x (dla porównania) |
|---|---|---|---|---|
| F-01 | Nowe wejście gracza (backend: logowanie; proxy: wejście do sieci) przy stanie nieznanym | **Odmowa** z komunikatem „usługa moderacji chwilowo niedostępna”. Aktywna kara znana z cache jest egzekwowana zawsze. | Tak: `DENY` (domyślnie) albo `ALLOW` | Backend wpuszcza przy błędzie zapytania (U-14), odmawia przy „baza niegotowa”; bridge odmawia (U-74). |
| F-02 | Gracz już połączony, baza niedostępna | Sesja nie jest przerywana z powodu awarii. Kary znane z cache są egzekwowane do ich `expiresAt` (nie do wygaśnięcia wpisu cache). | Nie | Strażnik pomija kontrolę; bridge przy transferze rozłącza (U-74). |
| F-03 | Przejście gracza między serwerami w sieci (proxy) przy stanie nieznanym | Jak F-02: brak rozłączenia z powodu awarii, egzekwowanie kar znanych z cache. Odmowa tylko wtedy, gdy znana aktywna kara obejmuje serwer docelowy. | Nie | Bridge rozłącza przy błędzie (U-74). |
| F-04 | Czat i komendy gracza (MUTE, ograniczenia Jail) | Wyłącznie odczyt z pamięci, bez SQL w zdarzeniu. Brak migawki gracza online traktujemy jako stan nieznany i stosujemy tryb z F-01 (`DENY` blokuje wiadomość z komunikatem i odświeża stan w tle, `ALLOW` przepuszcza). | Pośrednio (F-01) | Zapytanie SQL w zdarzeniu; przy błędzie przepuszcza (U-14). |
| F-05 | Nałożenie, cofnięcie, zmiana kary przy niedostępnej bazie | **Zawsze fail-closed:** brak zapisu = jednoznaczna porażka. Brak efektu, ogłoszenia, akcji i komunikatu sukcesu. Brak zapisu zastępczego (lista banów platformy, plik). | Nie | BAN zapisuje ban platformy i zgłasza sukces (U-15). |
| F-06 | Utrata odpowiedzi po wysłaniu zapisu (przekroczony czas, zerwane połączenie) | Wynik „nieznany — sprawdzam”. Uzgodnienie po identyfikatorze operacji. Brak ślepego ponowienia tworzącego drugą karę. | Nie | Brak identyfikatora operacji. |
| F-07 | Zapis udany, efekt nieudany (rozłączenie, teleport, komunikat) | Kara obowiązuje. Wynik dla wykonawcy: „zapisano, efekt oczekuje / nie powiódł się”. Efekt ponawiany tylko dla tej samej sesji albo, w przypadku Jail, przy następnym wejściu. | Nie | Częściowo: sukces zgłaszany przed efektem. |
| F-08 | Powiadomienia i integracje (webhook, DiscordSRV, kanał sieciowy) | Błąd nie cofa kary. Ponawiane jest tylko dostarczenie. Stan sieci uzgadnia się okresowo z bazy, więc utrata powiadomienia nie wyłącza kary (§6 Skok VI). | Liczba i odstęp ponowień | Webhook wysyłany w trakcie zapisu (U-16). |
| F-09 | Start pluginu bez dostępnej bazy | Plugin zostaje włączony w stanie „niegotowy”: odrzuca zapisy, logowanie obsługuje wg F-01, ponawia połączenie z rosnącym odstępem i informuje administratora (log, `/prx diag`). Nie wyłącza się, bo wyłączenie oznaczałoby brak egzekwowania. | Odstęp ponowień | Odmowa wejść przy „baza niegotowa”. |
| F-10 | Błędna konfiguracja przy przeładowaniu | Zostaje poprzednia, poprawna konfiguracja; błąd zgłaszany z miejscem w pliku. Przy starcie: plugin startuje tylko z poprawną konfiguracją, inaczej przechodzi w stan „niegotowy” (F-09). | Nie | Przeładowanie zachowuje działającą instancję (zbieżne). |

**Granice konfiguracji (obowiązują zawsze):**

1. `ALLOW` w F-01 niczego nie zdejmuje. Kary znane z cache nadal obowiązują. Każde wpuszczenie bez
   wiarygodnego stanu trafia do logu (z ograniczeniem częstotliwości) i licznika w diagnostyce, a przy
   starcie pojawia się ostrzeżenie o trybie `ALLOW`.
2. `max-state-age` ma wartość domyślną 60 s i górny limit. Dokładne wartości ustala VI.3 na podstawie pomiaru
   uzgadniania (decyzja 57). Wartość nie może być „nieskończona”.
3. Polityki nie da się ustawić osobno per gracz ani per uprawnienie. Przy wejściu uprawnienia z pluginów
   uprawnień bywają jeszcze niedostępne, więc taki wyjątek byłby obejściem.
4. Tę samą politykę stosują wszystkie platformy. Różnica może wynikać tylko z braku danej ścieżki na
   platformie (katalog możliwości), a nie z innej reguły.

- **Uzasadnienie:** §6 Skok VI strategii („brak zapisu nie oznacza sukcesu, brak cache nie jest dowodem braku bana”;
  „kary już potwierdzone nie mogą przestać działać”); U-14, U-15, U-16, U-74; stary plan §13.3 (zbieżny, R-12).
  Domyślne `DENY` w F-01 odpowiada zachowaniu bridge i backendu 1.x przy niegotowej bazie, a usuwa wyjątek
  fail-open przy błędzie zapytania. Niezrywanie istniejących sesji (F-02/F-03) spełnia obietnicę wiki bridge
  i chroni dostępność serwera przy krótkiej awarii.
- **Rozważone alternatywy:** fail-open domyślnie (dostępność ponad egzekwowanie) — odrzucone: każda awaria bazy
  otwiera serwer dla zbanowanych; rozłączanie wszystkich graczy przy awarii — odrzucone (nieproporcjonalne,
  kary znane z cache nadal działają); polityka per serwer w zakresie sieci — odrzucone (różne skutki tej samej
  awarii, U-74).
- **Realizacja:** II.2 (odczyt rozróżniający brak i nieznane, F-05, F-06), II.5 (F-04), II.8 (F-07),
  IV.6 (F-08), VI.3 (konfiguracja, testy, F-01–F-03), I.6 (F-09, F-10).

---

## 4. IP, retencja, prywatność i zaufanie między usługami

### Y-01. Przechowywanie adresów IP

- **Decyzja:** adresy IP są przechowywane w postaci kanonicznej (jedna funkcja w common, decyzja 34), bez
  szyfrowania aplikacyjnego. Ochronę zapewniają kontrola dostępu (uprawnienia odczytu IP, Y-05), minimalizacja
  (Y-02, Y-03) i retencja (Y-04). Pozorne szyfrowanie stałym kluczem z 1.x (U-41) zostaje usunięte.
  Dokumentacja dla administratora mówi wprost, że IP leżą w bazie jawnie, a za dostęp do bazy i kopii
  odpowiada administrator.
- **Uzasadnienie:** klucz zapisany obok danych nie chroni przed nikim, kto ma dostęp do bazy lub kopii (U-41).
  Za to wprowadza w błąd i psuje odczyt po zmianie klucza. Indeksowane wyszukiwanie po IP (BANIP, powiązane
  konta, decyzja 55) wymaga stabilnego klucza wyszukiwania.
- **Rozważone alternatywy:** szyfrowanie kluczem administratora z osobnym indeksem wyszukiwania — odrzucone dla
  2.0.0 (utrata klucza = utrata danych, złożoność migracji między silnikami, ochrona tylko przed kradzieżą
  samej bazy). Może wrócić jako osobna decyzja (S-10). Pozostawienie AES z kluczem z konfiguracji —
  odrzucone (ten sam problem co U-41).
- **Realizacja:** II.1 (kanonizacja, obserwacje), VII.1 (migracja odszyfrowuje `cache`/`playercache`
  kluczem 1.x i zgłasza rekordy nieczytelne).

### Y-02. Zakres obserwacji IP i geolokalizacji

- **Decyzja:** obserwacja to wiersz `realm, UUID, adres kanoniczny, źródło, pierwsza obserwacja, ostatnia
  obserwacja`. Nie zapisujemy nicku przy adresie (nick ma rejestr tożsamości, TZ-05). Nie zapisujemy też
  geolokalizacji. GeoIP, jeśli jest włączone, wylicza kraj/miasto przy wyświetlaniu z lokalnej bazy
  (decyzja 37) i podlega tym samym uprawnieniom co adres. Adres zapisujemy tylko z wiarygodnego źródła:
  bezpośrednie połączenie albo zweryfikowane przekazywanie zaufanego proxy (decyzja 33).
- **Uzasadnienie:** minimalizacja danych. Zapisana geolokalizacja to dodatkowa dana osobowa, która się
  dezaktualizuje, a w razie potrzeby da się ją wyliczyć ponownie.
- **Rozważone alternatywy:** zapis „miasto, kraj” jak w 1.x — odrzucone (powielona dana bez potrzeby
  przechowywania). Migracja 1.x pomija pole geolokalizacji i zgłasza to w raporcie.
- **Realizacja:** II.1, IV.6 (GeoIP), VII.1.

### Y-03. Dane w logach, diagnostyce i telemetrii

- **Decyzja:** zwykłe logi, `/prx diag`, raporty błędów i telemetria nie zawierają pełnych adresów IP, treści
  notatek, powodów kar ani sekretów połączeń. Logi mogą zawierać UUID i identyfikator operacji.
  `/cache` z 1.x zastępuje diagnostyka bez danych osobowych (decyzja 36).
- **Realizacja:** wszystkie etapy (przegląd w VII), I.6 (logowanie startu i diagnostyka).

### Y-04. Retencja

| Dane | Domyślnie | Konfiguracja | Zasada |
|---|---|---|---|
| Obserwacje IP | 180 dni od ostatniej obserwacji | Liczba dni albo jawne `never` | Sprzątanie idempotentnym zadaniem. Adres będący celem aktywnej kary BANIP jest w rekordzie kary, więc usunięcie obserwacji go nie zdejmuje. |
| Historyczne obserwacje nicku | Jak obserwacje IP | Jak obserwacje IP | Ostatnia znana obserwacja konta zostaje, dopóki istnieją dane gracza (potrzebna do rozpoznawania celu). |
| Aktywne kary | Do wygaśnięcia lub cofnięcia | Nie | Nigdy nie są usuwane przez retencję. |
| Historia kar (wygasłe, cofnięte) i audyt | Bez automatycznego usuwania | Opcjonalna liczba dni (dotyczy tylko kar nieaktywnych) | Historia moderacji jest podstawą eskalacji i odwołań. Retencja nie może osierocić aktywnej kary ani stanu eskalacji szablonu (wpływ na drabinę opisany w decyzji 13). |
| Notatki administracyjne | Bez automatycznego usuwania | Opcjonalna liczba dni | Usuwanie ręczne z audytem (decyzja 18). |
| Zgłoszenia graczy | Zamknięte: bez automatycznego usuwania | Opcjonalna liczba dni dla zamkniętych | Otwarte zgłoszenia nie są usuwane przez retencję. |
| Zaległe dostarczenia powiadomień | Do potwierdzenia lub limitu prób | Limit prób | Po przekroczeniu limitu wpis jest oznaczany, nie gubiony bez śladu. |
| Pliki kopii i eksportu | Bez automatycznego usuwania | Nie (zarządza administrator) | Pliki z datą, bez nadpisywania. Opis zawartości mówi wprost, że zawiera dane osobowe (decyzja 29). |

- **Uzasadnienie:** U-42 (brak retencji IP w 1.x). 180 dni wystarcza do wykrywania obchodzenia banów, a jest
  znacznie krótsze niż przechowywanie bezterminowe. Historia kar zostaje domyślnie, bo jej usunięcie zmienia
  decyzje moderacyjne (eskalacja), a to rozstrzyga administrator.
- **Rozważone alternatywy:** brak retencji jak w 1.x — odrzucone (U-42); krótka retencja IP (30 dni) — odrzucona
  jako domyślna (osłabia wykrywanie obejść; administrator może ją skrócić); automatyczne usuwanie historii —
  odrzucone jako domyślne.
- **Realizacja:** II.1 (IP, nicki), III.3/III.4 (historia, notatki, zgłoszenia), VI.2 (dostarczenia).

### Y-05. Widoczność i dostęp

- **Decyzja:** reguły `IpVisibility` 1.x zostają jako polityka core, wspólna dla komend, GUI, dialogów, API
  i powiadomień (decyzja 36). Ochrona po UUID nie ma obejścia. Globalny wyłącznik obejmuje konsolę.
  Ograniczenie OP działa jak w 1.x. Publiczne API zwraca adresy IP i notatki personelu tylko wtedy, gdy
  administrator jawnie włączy to dla integracji (decyzja 30). W przeciwnym razie zwraca wynik „brak dostępu”
  odróżnialny od „brak danych”. Podpowiedzi komend nie ujawniają adresów osobie bez uprawnienia.
  Powiadomienia (Discord, webhook) redagują IP według tej samej polityki (decyzja 24).
- **Realizacja:** II.1, III.6, IV.3, IV.6.

### Y-06. Usunięcie danych gracza

- **Decyzja:** jedna operacja core „usuń dane gracza” (decyzja 21) z osobnym uprawnieniem (domyślnie `op`,
  nazwa w III.5). Przed zatwierdzeniem pokazuje podgląd z liczbą usuwanych rekordów. Zakres: aktywne kary
  i historia, obserwacje IP i nicków, notatki o graczu, zgłoszenia złożone przez gracza i przeciw niemu,
  stan eskalacji szablonów, znaczniki, preferencje prywatności i lokalny stan Jail. Zapisywany jest
  audyt operacji (kto, kiedy, UUID, liczby usuniętych rekordów) bez usuniętej treści. Wpis audytu zostaje
  także po usunięciu. Na sieci usunięcie obejmuje wszystkie zakresy, do których wykonawca ma prawo,
  a zakresy pominięte są wymienione w wyniku.
- **Uzasadnienie:** U-32 (1.x: zbyt słabe uprawnienie, brak audytu, niepełny zakres). Kompletny zakres jest
  warunkiem rzetelnego realizowania żądań usunięcia danych.
- **Rozważone alternatywy:** zachowanie aktywnych kar przy usuwaniu — odrzucone jako jedyny tryb. Administrator,
  który chce utrzymać ban, nie wykonuje usunięcia, a sam podgląd pokazuje, że kary zostaną zdjęte.
- **Realizacja:** III.4 (core), IV.3 (GUI).

### Y-07. Telemetria i połączenia wychodzące

- **Decyzja:** jeden nadrzędny przełącznik obejmuje wszystkie kanały telemetrii (statystyki SyntaxCore, metryki
  FastStats, raporty błędów). Domyślna wartość jest jak w 1.x (włączone), ale dokumentacja wymienia
  wysyłane dane. Raporty błędów zawierają tylko rzeczywiste wyjątki (bez ostrzeżeń konfiguracji i braku
  opcjonalnych pluginów) i nie zawierają danych z Y-03. PunisherX nie zmienia konfiguracji innych
  komponentów (koniec dopisywania `submitMetrics=true`, U-36). Sprawdzanie aktualizacji i test połączenia
  w `/prx diag` mają osobne, opisane przełączniki.
- **Uzasadnienie:** decyzja 27, U-34, U-36. Zmiana domyślnej wartości telemetrii to decyzja biznesowa
  wykraczająca poza migrację. Zachowanie wartości 1.x przy pełnej przejrzystości i jednym wyłączniku
  usuwa problem prywatności bez zmiany modelu.
- **Rozważone alternatywy:** telemetria domyślnie wyłączona (opt-in) — odrzucona w 2.0.0 (zmiana biznesowa bez
  związku z architekturą; właściciel może ją zmienić osobnym wpisem); utrzymanie dwóch przełączników —
  odrzucone (U-36).
- **Realizacja:** IV.6.

### Y-08. Zaufanie między usługami

- **Decyzja:**
  1. **Baza jest granicą zaufania.** Każdy, kto ma prawo zapisu do bazy PunisherX, jest w pełni zaufany.
     Dokumentacja mówi to wprost. Tryb bridge-only używa konta tylko do odczytu (VI.4).
  2. **Węzły w sieci** mają identyfikator serwera i identyfikator instalacji (decyzja 52). Polecenia między
     węzłami (przekazanie żądania do właściciela zakresu, S-03) wymagają uwierzytelnienia węzła wspólnym
     sekretem instalacji, którego nie zna żaden klient. Mechanizm (np. podpis wiadomości lub kanał przez
     bazę) wybiera VI.1.
  3. **Wiadomości od klienta gry** (kanały pluginów, pakiety, czat) nigdy nie inicjują kar ani zmian konfiguracji
     i nie są transportem poleceń między węzłami. Transport nie może zakładać obecności gracza.
  4. **Adres i UUID za proxy** przyjmujemy tylko przy jawnie zadeklarowanym zaufanym przekazywaniu. Adapter
     zgłasza, czy przekazywanie jest aktywne. BANIP adresu proxy i pętli zwrotnej jest odrzucany (decyzja 33).
  5. **Integracje w tym samym JVM** są zaufanym kodem. API zapisu wymaga kontekstu wykonawcy i stosuje politykę
     uprawnień, ale nie jest piaskownicą. Dokumentacja API mówi to wprost (§6 Skok III).
  6. **Panel Discord** działa jako wykonawca z tożsamością Discord i kontrolą ról przy każdej interakcji.
     Do czasu spełnienia tych warunków jest domyślnie wyłączony (decyzja 25).
- **Uzasadnienie:** §6 Skok VI i §8 strategii (odtworzenie podatności w komunikacji proxy — waga krytyczna);
  BRIDGE-ANALYSIS (pusty `ProxyBridgeMessenger`, decyzja 53).
- **Rozważone alternatywy:** zaufanie wiadomościom kanału pluginu z proxy bez uwierzytelnienia — odrzucone
  (klient może podszyć się pod kanał); certyfikaty TLS między węzłami — odrzucone dla 2.0.0 jako nadmiarowe
  przy wspólnej bazie jako granicy zaufania.
- **Realizacja:** VI.1, VI.4, III.6, IV.6.

---

## 5. Rozbieżności wobec `docs/PUNISHERX-2.0-ARCHITECTURE-PL.md`

Stary plan (30.10.2026, `main` @ `5c421b5`) pozostaje materiałem źródłowym. Jego szczegółowe propozycje
(kontrakty usług, statusy operacji, zasady cache, schemat `px2_`) są punktem wyjścia dla etapów, o ile
poniższa tabela nie stanowi inaczej. Zgodność oznacza przyjęcie kierunku, a nie każdej liczby. Wartości
liczbowe starego planu traktujemy jako parametry startowe do pomiaru.

| ID | Temat | Stary plan | Decyzja 2.0 | Uzasadnienie |
|---|---|---|---|---|
| R-01 | Dane 1.x i warstwy zgodności | Bez warstw zgodności i bez migracji; importer tylko na osobne zlecenie (§1, §12.4, §17). | Obowiązkowe, osobne narzędzie migracji (S-06) i widok zgodności dla bridge 1.2.x (decyzja 51). Zgodność: brak automatycznej konwersji przy starcie, osobny schemat 2.0. | §2.4 strategii zmienia to założenie wprost; §1 strategii — dane nie znikają bez decyzji. |
| R-02 | Priorytet platform | Paper/Folia pierwsze; Spigot i Bungee jako osobna decyzja o zakresie (§3, §17). | Paper, Spigot, Velocity i BungeeCord są równorzędnymi celami (S-02). Paper jest pierwszym hostem, nie wzorcem (decyzja 40). | §2.4 (1) i runda 1 §9 strategii. |
| R-03 | Proxy | Moduły `*-bridge` jako egzekwowanie i synchronizacja sieci (§3). | Samodzielny produkt proxy z pełną moderacją oraz tryb bridge-only (S-02, S-09). | §2.4 (2) i §2.3 strategii. |
| R-04 | Moduły Gradle | `domain`, `application`, `api`, `storage-syntaxdb`, `runtime`, adaptery (§3). | `api`, `common`, `core`, `storage`, `bukkit`, `paper`, `spigot`, `proxy`, `velocity`, `bungeecord` (§3.1 strategii). `domain`+`application` → `core` (modele wspólne w `common`/`api`). `runtime` (Caffeine, executory, zegar) → pakiety core i adapterów, nie osobny moduł. Moduły powstają z funkcjami. | §3.1 i runda 1 §9 strategii (kilka znaczących warstw); warstwa `bukkit` usuwa drugą kopię GUI i Jail. |
| R-05 | Publiczne API | API wersji 2; dotychczasowe API nie ogranicza zgodności (§15). | Nowe, wersjonowane API bez klas platform (zgodność kierunku) oraz ocena cienkiej fasady starego API odczytowego w III.7 (S-05). | §6 Skok III strategii. |
| R-06 | Składnia: powód wielowyrazowy | Obowiązkowy cudzysłów, żeby flagi były osobnymi węzłami Brigadiera (§6.1, §17). | **Bez obowiązkowego cudzysłowu.** Powód wielowyrazowy bez cudzysłowu działa jak w 1.x. Cudzysłów jest dozwolony. Flagi rozpoznaje jeden wspólny parser z jasnymi regułami (decyzja 3, F-04 katalogu). Na Paper drzewo Brigadier ma typowane węzły celu i czasu, a powód z flagami obsługuje argument z podpowiedziami flag. Ostateczne reguły: III.5. | Automaty (antycheaty, konsole, inne pluginy) wywołują `/ban <gracz> <czas> <powód…>` bez cudzysłowu. Obowiązkowy cudzysłów łamałby je po cichu (powód skrócony do jednego słowa albo błąd). §6 Skok III strategii: zmiany cytowania tylko jawnie. Pełne drzewo Brigadier zostaje dla wszystkich argumentów poza samym powodem. |
| R-07 | Jednostki czasu | `s/m/h/d/w`, formy złożone, bez miesięcy i lat (§6.1). | Jednostki 1.x (`s/m/h/d`) zostają. Przepełnienie, zero i wartości ujemne są błędem (U-59). Rozszerzenia (`w`, formy złożone) tylko jako decyzja III.5 z wpisem migracyjnym. | Zgodność z 1.x (S-05); poprawa błędu U-59 jest niezależna od składni. |
| R-08 | KICK z czasem | Niedozwolony (§5.3, §17). | Zgodnie: KICK dotyczy sesji, bez czasu (decyzja 16, II.4). | Zbieżne z §6 Skok II strategii. |
| R-09 | BANIP — rozszerzanie na powiązania | Domyślnie `depth=1` (konto i bezpośrednie powiązania), zawsze podgląd i token (§7, §17). | Domyślnie **bez rozszerzania**: cel to podany adres albo znane adresy wskazanego konta. Rozszerzenie na powiązane konta tylko jawne (flaga/opcja), ograniczone i potwierdzane podglądem (decyzja 35). Potwierdzenie jest wymagane, gdy plan obejmuje więcej niż wprost wskazany cel. Limity starego planu (64 IP, 256 kont, głębokość ≤ 3) są wartościami startowymi. | §6 Skok II strategii: „rozszerzenie na powiązane konta jawne, ograniczone i potwierdzane; współdzielony adres nie jest dowodem tożsamości”. |
| R-10 | Potwierdzenia operacji szerokich | Token 60 s, jednorazowy, przypisany do wykonawcy, `/prx confirm`; `--force` nie zastępuje zgody (§7.3, §11.2, §17). | Zgodnie (kierunek): BANIP z rozszerzeniem, masowe cofanie, `kick all`, undo znacznika, import nadpisujący, usunięcie danych gracza (Y-06). `--force` pomija wyłącznie ochronę celu (z osobnym uprawnieniem, decyzja 5), nigdy potwierdzenia. Nazwy komend: III.5. | §3.4 krok 3 strategii. |
| R-11 | Cache i gorące ścieżki | Zasady poprawności 1–10 (§8), liczby startowe. | Zgodnie (kierunek): brak SQL w czacie/ruchu/komendach, brak trafienia w cache = stan nieznany (F-01, F-04), baza autorytetem. Liczby (rozmiary, TTL) z pomiarów (B-05). | §6 Skok II strategii; BASELINE §6. |
| R-12 | Polityka niedostępności | Tabela §13.3. | Zgodnie, z doprecyzowaniem w §3 tego rejestru (F-01 konfigurowalne, F-02/F-03 bez rozłączania). | §6 Skok VI strategii („wybór polityki świadomy, widoczny i testowany”). |
| R-13 | Stan Jail | `jail_cache.json` nie przechodzi; stan Jail w bazie (§8). | Zgodnie: stan kary i zegara w core/storage, lokalny stan świata w trwałym magazynie `punisherx-bukkit` (decyzja 39). Migracja czyta `jail_cache.json` (decyzja 44). Jedno więzienie na serwer (bez flagi `--jail <id>`, S-10). | Zbieżne; wiele więzień to rozszerzenie zakresu. |
| R-14 | Synchronizacja sieci | Outbox per odbiorca, stan dostarczeń (§13.1). | Kierunek przyjęty, z zastrzeżeniem: powiadomienia tylko przyspieszają, gwarancję daje uzgadnianie z bazy (decyzja 57, F-08). Proxy bridge-only zapisuje własny stan lokalnie, nie w bazie wspólnej (Y-08). Szczegóły: VI.2. | §6 Skok VI strategii. |
| R-15 | Minimalna platforma i Java | Jedna wybrana linia API, bez dawnych fallbacków (§3, §17). | Minimum 1.x (1.20.6, Java 21) zostaje. Różnice obsługuje katalog możliwości (P-01…P-03). | §5 P0.4 strategii („utrzymać co najmniej obecny cel zgodności”). |
| R-16 | Flagi | `--scope`, `--jail`, `--related-depth`, osobne `punisherx.flag.*`; forma `--mark=wartość` nie musi być utrzymywana (§6.3). | Flagi 1.x (`--silent`, `--force`, `--mark`) zostają. `--force` wymaga osobnego uprawnienia (decyzja 5). Nowe flagi tylko dla istniejących funkcji (`--scope` — jeśli III.5 tak zdecyduje, rozszerzenie BANIP — R-09; bez `--jail`, R-13). Forma `--mark=wartość` przyjmowana dalej, chyba że III.5 zdecyduje inaczej z wpisem migracyjnym. | S-05; zgodność automatów korzystających z `--mark=`. |
| R-17 | SyntaxDB i silniki | SyntaxDB jedynym adapterem; MariaDB testowana osobno; H2 i DuckDB poza zakresem; jeden model dostarczania bibliotek (§12.1). | Zgodnie (S-07, P-07). | Zbieżne ze strategią. |
| R-18 | `/langfix` | Nie przenosić (§14). | Funkcja trafia do narzędzia migracji 1.x→2.0, nie jako komenda 2.0 (decyzja 7). | Pliki języków 1.x mogą wymagać naprawy przy migracji. Poza migracją komenda jest zbędna. |
| R-19 | Podział Light/Standard/Premium | Poza etapem (§1). | Zgodnie: poza 2.0.0 (S-10). | §8 strategii. |
| R-20 | Model wykonania | Wewnętrznie `suspend`, publiczne API przez `CompletionStage`; zakaz `GlobalScope`/`commonPool` (§9). | Kierunek przyjęty. Szczegóły kontraktów: I.3 (porty), III.6 (API). | Zbieżne; nie wymaga zmiany strategii. |
| R-21 | Aktywne kary tego samego typu | Niezależne rekordy; ograniczenie trwa do zakończenia wszystkich pasujących kar (§17). | Zgodnie: nakładające się kary dozwolone, wygaśnięcie lub cofnięcie jednej nie zdejmuje pozostałych (decyzje 11, 12). | §6 Skok II strategii (II.7: wygaśnięcie lub cofnięcie nie zdejmuje innych aktywnych kar tego samego typu). Semantykę `/unban <gracz>` (dziś zdejmuje wszystkie aktywne BAN gracza, D-01) ustala II.7 jako jawną operację masową. |

---

## 6. Decyzje z inwentaryzacji P0

Decyzje 1–63 powstały w zadaniach P0.2a–P0.3b. Pełna treść, uzasadnienie i odrzucone alternatywy są
w dokumentach źródłowych (kolumna „Źródło”). Ten rejestr zatwierdza je w całości, z doprecyzowaniami
w kolumnie „Uwagi”. Status każdej pozycji: zatwierdzone przez agenta (delegacja właściciela 2026-12-09).

### 6.1. Decyzje 1–63

| Nr | Obszar | Decyzja (skrót) | Źródło | Realizacja | Uwagi |
|---|---|---|---|---|---|
| 1 | komendy | Jedna definicja komend we wspólnej warstwie; adaptery generują rejestrację (Paper: pełny Brigadier). | FEATURE-CATALOG §7 | III.5 | Powód — R-06. |
| 2 | aliasy | Jeden konfigurowalny mechanizm aliasów na wszystkich platformach. | FEATURE-CATALOG §7 | III.5, IV.5 | — |
| 3 | składnia | Nazwy i składnia 1.x zostają; zmiany tylko przez `COMMANDS.md`. | FEATURE-CATALOG §7 | III.5 | S-05. |
| 4 | uprawnienia | Jeden model: bez ukrytych przepustek, `bypass` = ochrona, jawne `default`, każdy węzeł użyty. | FEATURE-CATALOG §7 | III.5, IV.5 | — |
| 5 | uprawnienia | Administracja domyślnie `op`; `punisherx.migrate`; `--force` z osobnym uprawnieniem. | FEATURE-CATALOG §7 | III.2, III.5 | — |
| 6 | uprawnienia | Węzły `legacyToNew`, `punisherx.check`, `punisherx.owner` wycofane z dokumentacją migracji. | FEATURE-CATALOG §7 | III.5, VII.4 | — |
| 7 | komendy | `/langfix` → narzędzie migracji; `/cache` → `/prx diag`. | FEATURE-CATALOG §7 | VII.1, IV.5 | R-18, Y-03. |
| 8 | uprawnienia | Limity `punisherx.max.*` i podgląd własnych kar w core, jednakowo na platformach. | FEATURE-CATALOG §7 | II.2, III.3 | — |
| 9 | kary | Jeden przypadek użycia „nałóż karę”; zapis w jednej transakcji; efekty osobnym wynikiem; brak fallbacku do list platformy. | FEATURE-CATALOG §18 | II.2, II.8 | F-05. |
| 10 | kary | Jeden identyfikator kary dla stanu aktywnego i historii. | FEATURE-CATALOG §18 | II.2 | — |
| 11 | cofanie | Każde cofnięcie z audytem i zachowaniem historii; nie zdejmuje innych kar tego typu. | FEATURE-CATALOG §18 | II.7, III.1 | — |
| 12 | czas | Wygaśnięcie wyliczane z czasu, bez kasowania przy odczycie; nakładające się kary dozwolone. | FEATURE-CATALOG §18 | II.2, II.8 | — |
| 13 | szablony | Format `punish-templates.yml` zachowany, walidacja, stabilny identyfikator, drabina bez przedawnienia domyślnie. | FEATURE-CATALOG §18 | III.1 | Y-04 (retencja historii a drabina). |
| 14 | akcje | Kary następcze przez core; komendy innych pluginów jako akcje z bezpiecznym podstawianiem. | FEATURE-CATALOG §18 | III.1 | — |
| 15 | antycheat | Znaczniki: transakcja z blokadą, wstrzymanie, zakresy, audyt. | FEATURE-CATALOG §18 | III.2 | — |
| 16 | kary | KICK wymaga sesji; efekty niedostępne odrzucane przed zapisem. | FEATURE-CATALOG §18 | II.4, III.1 | R-08. |
| 17 | awarie | Polityka fail-open/fail-closed jawna i konfigurowalna. | FEATURE-CATALOG §18 | VI.3 | Rozstrzygnięte w §3 (F-01…F-10). |
| 18 | notatki, zgłoszenia | Walidacja i limity 1.x; zakres jako decyzja III.4; atomowe limity; audyt usunięć. | FEATURE-CATALOG §18 | III.4 | Y-04. |
| 19 | widoki | GUI, dialog, książka, czat, Discord jako cienkie klienty core; jeden klucz wyboru widoku. | FEATURE-CATALOG §31 | IV.3, IV.4 | — |
| 20 | widoki | GUI i książki w `punisherx-bukkit`, dialogi w `punisherx-paper`; nic na proxy. | FEATURE-CATALOG §31 | IV.3, IV.4 | P-05. |
| 21 | dane | „Usuń dane gracza” jako operacja core z uprawnieniem, potwierdzeniem, audytem. | FEATURE-CATALOG §31 | III.4 | Rozstrzygnięte w Y-06. |
| 22 | konfiguracja | Jeden model, zapis atomowy, dane z gry poza `config.yml`, migracje wersjonowane. | FEATURE-CATALOG §31 | IV.5 | — |
| 23 | integracje | Opcjonalne adaptery z testem „plugin nieobecny”; martwe integracje usunięte. | FEATURE-CATALOG §31 | IV.6 | — |
| 24 | powiadomienia | Subskrybenci zdarzeń po zatwierdzeniu, wspólna polityka `silent` i redakcji. | FEATURE-CATALOG §31 | IV.6 | Y-05, F-08. |
| 25 | Discord | Panel DscBridgeAPI przez core z kontrolą ról; domyślnie wyłączony do spełnienia warunków. | FEATURE-CATALOG §31 | IV.6 | Y-08. |
| 26 | PlaceholderAPI | Identyfikatory `prx_*` zachowane, odczyt z cache. | FEATURE-CATALOG §31 | IV.6 | — |
| 27 | telemetria | Jeden przełącznik, opis danych, brak zmian cudzej konfiguracji. | FEATURE-CATALOG §31 | IV.6 | Rozstrzygnięte w Y-07. |
| 28 | reload | Jawny zakres, bez restartu bazy przy niezmienionych ustawieniach. | FEATURE-CATALOG §31 | IV.5 | F-10. |
| 29 | backup | Pliki z datą, opis zawartości, bezpieczny parser jako wzorzec, część narzędzia migracji. | FEATURE-CATALOG §31 | VII.1 | Y-04. |
| 30 | API | Osobny artefakt bez klas implementacji; „brak” ≠ „błąd”; notatki za zgodą administratora. | FEATURE-CATALOG §31 | III.6, III.7 | Y-05 (także IP). |
| 31 | języki | EN źródłem kluczy, test kompletności, jeden zestaw plików. | FEATURE-CATALOG §31 | IV.5 | Rozszerzone przez 47. |
| 32 | tożsamość | Realm + UUID + autorytet w core; nick nigdy identyfikatorem; jawne potwierdzenie konta spoza sesji. | FEATURE-CATALOG §37 | II.1 | — |
| 33 | tożsamość | `trusted-proxy` z raportem adaptera; BANIP adresu proxy/pętli odrzucany. | FEATURE-CATALOG §37 | II.1, II.6 | Y-08. |
| 34 | IP | Jedna kanonizacja w common; obserwacje jako wiersze z retencją; koniec pozornego szyfrowania. | FEATURE-CATALOG §37 | II.1 | Rozstrzygnięte w Y-01, Y-02, Y-04. |
| 35 | BANIP | Rozszerzanie na powiązania jawne, ograniczone, potwierdzane; odczyty po realm+UUID lub adresie. | FEATURE-CATALOG §37 | II.6, II.7 | R-09. |
| 36 | IP | `IpVisibility` jako polityka core; diagnostyka bez danych osobowych. | FEATURE-CATALOG §37 | II.1, IV.3 | Y-05, Y-03. |
| 37 | GeoIP | Opcjonalne, z aktualizacją bazy; pusty klucz = wyłączone. | FEATURE-CATALOG §37 | IV.6 | Y-02 (bez zapisu geolokalizacji). |
| 38 | tożsamość | Migracja kont jako operacja core dla wszystkich platform z pełnym zakresem danych. | FEATURE-CATALOG §37 | II.1, III.6 | — |
| 39 | Jail | Core: kara i zegar; `punisherx-bukkit`: lokalny stan świata w trwałym magazynie; decyzja przed efektem; jedno więzienie na serwer. | FEATURE-CATALOG §37 | IV.2 | R-13. |
| 40 | parzystość | Żadna edycja nie jest wzorcem; zachowanie wybierane per różnica. | PAPER-SPIGOT-DIFF §7 | II–IV | — |
| 41 | komunikaty | Model komunikatu i port w common; raportowanie błędów: log zawsze, telemetria opcjonalnie. | PAPER-SPIGOT-DIFF §7 | I.2, I.3, IV.7 | O-04. Doprecyzowane: SK1-10 (port w core). |
| 42 | Folia | Wyłącznie przez port synchronizacji; usunięcie `FoliaRunnable`. | PAPER-SPIGOT-DIFF §7 | I.3, IV.8 | Doprecyzowane: SK1-10 („dla lokalizacji” w bukkit). |
| 43 | możliwości | Katalog możliwości platformy zamiast flag wersji. | PAPER-SPIGOT-DIFF §7 | I.2 | P-03, P-05, S-04. |
| 44 | dane lokalne | Lokalizacje jako klucz świata + nazwa; migracja czyta oba warianty. | PAPER-SPIGOT-DIFF §7 | IV.2, VII.1 | — |
| 45 | parzystość | Kontrakty testów dla każdej platformy. | PAPER-SPIGOT-DIFF §7 | I–IV | — |
| 46 | zasoby | Jeden zestaw zasobów; ustawienia bez skutku zgłaszane raz. | PAPER-SPIGOT-DIFF §14 | IV.5 | — |
| 47 | języki | Klucze komunikatów jako stałe z testem w buildzie. | PAPER-SPIGOT-DIFF §14 | I.2, IV.5 | — |
| 48 | deskryptory | Deskryptory i katalog uprawnień generowane z jednej definicji. | PAPER-SPIGOT-DIFF §14 | III.5, IV.5 | — |
| 49 | konfiguracja | Bez opcji ukrytych; formaty historyczne czyta tylko migracja. | PAPER-SPIGOT-DIFF §14 | IV.5, VII.1 | — |
| 50 | bridge | Stary bridge przejściowy; zastępuje go tryb bridge-only. | BRIDGE-ANALYSIS §10 | VI.4, VI.6 | S-09. |
| 51 | bridge | Widok `punishments` zgodny z bridge 1.2.x tworzony przez migrację. | BRIDGE-ANALYSIS §10 | VII.1, VI.4 | — |
| 52 | schemat | Jawna wersja schematu i identyfikator instalacji sprawdzane przy starcie. | BRIDGE-ANALYSIS §10 | I.5, II.2 | S-06, Y-08. |
| 53 | bridge | Przenosimy wzorce i testy BT-01…BT-13, nie kod; `bridge_events` nie przechodzi. | BRIDGE-ANALYSIS §10 | V.5, VII.1 | — |
| 54 | czas | Egzekwowanie bez filtra `start <= now`; kontrola rozjazdu zegara węzła. | BRIDGE-ANALYSIS §10 | VI.2, VI.3 | — |
| 55 | schemat | Indeksy pod odczyty aktywnych kar. | BRIDGE-ANALYSIS §10 | II.2 | B-05. |
| 56 | schemat | Typowany cel (gracz/adres); kolumna adresu ≥ 45 znaków. | BRIDGE-ANALYSIS §10 | II.6 | — |
| 57 | sesje | Uzgadnianie z cache zamiast `OnlinePunishmentWatcher`. | BRIDGE-ANALYSIS §10 | II.8, VI.2 | F-02, F-03. |
| 58 | proxy | Proxy na wspólnym adapterze storage; sieć wymaga silnika sieciowego. | BRIDGE-ANALYSIS §10 | V.2, VII.2 | S-07. |
| 59 | migracja | Źródło migracji: baza 1.x (po kopii) + pliki; `/prx export` drugim źródłem. | DATA-1X §11 | VII.1 | — |
| 60 | migracja | `tests/fixtures/1x/` kontraktem testów migracji i widoku bridge. | DATA-1X §11 | VII.1, VII.2 | — |
| 61 | migracja | Tolerancyjny odczyt wg MR-01…MR-16, braki jako „nieznane”. | DATA-1X §11 | VII.1 | Y-02 (geolokalizacja pomijana). |
| 62 | czas | Czas jako ms epoki UTC; strefa `filedAt` parametrem migracji. | DATA-1X §11 | I.2, VII.1 | — |
| 63 | schemat | Schemat 2.0 z kluczami obcymi, indeksami i wersją. | DATA-1X §11 | I.5, II.2 | — |

### 6.2. Decyzje ze stanu bazowego (P0.3)

| Nr | Decyzja | Uzasadnienie i odrzucone alternatywy | Źródło |
|---|---|---|---|
| B-01 | Testy 1.x utrwalające zachowanie zmieniane w 2.0 (np. `--force` bez uprawnienia) nie są przenoszone dosłownie. Zmiana takiego zachowania nie jest regresją. Różnice widoczne dla administratora trafiają do not migracyjnych. | Bez tej zasady stan bazowy utrwalałby błędy (§7 strategii: „znany błąd można świadomie poprawić”). | BASELINE §5, PROGRESS P0.3a |
| B-02 | Ustalenie „do potwierdzenia testem” wymaga w swoim etapie najpierw odtworzenia problemu albo opisu, dlaczego się nie udało. | Chroni przed naprawianiem nieistniejących błędów i przed pomijaniem rzeczywistych. | BASELINE §5, PROGRESS P0.3a |
| B-03 | Próbki 1.x (`tests/fixtures/1x/`) sprawdza `Legacy1xFixtureTest` w modułach 1.x (tylko testy, bez zmian kodu 1.x). | Tylko kod 1.x potwierdza wierność próbek. Generowanie próbek kodem 1.x w testach 2.0 odrzucono (decyzja 60). | DATA-1X §9, PROGRESS P0.3b |
| B-04 | Narzędzia pomiaru zostają w repozytorium (`tools/baseline/startup.py` poza CI, `BaselineLookupCostTest` opt-in). Mierzona jest część bazodanowa handlerów, a nie pełny serwer z graczami. | Pozwala zmierzyć 2.0 tą samą metodą. Jednorazowe skrypty w `/tmp` odrzucono (brak porównania). Pełny serwer z botami jest poza zasięgiem lokalnie. | BASELINE §6, PROGRESS P0.3c |
| B-05 | **Zasada porównania wydajności 2.0 z 1.x:** te same skrypty i scenariusze, ta sama maszyna, jedna sesja. Bez progów bezwzględnych. Regresją jest wynik 2.0 gorszy od 1.x ponad rozrzut pomiaru (poza zakresem min–max 1.x). Start porównujemy w fazie włączenia i pamięci, nie w fazie pobierania bibliotek. Ścieżki gorące 2.0 (czat, komenda, logowanie, uzgadnianie sesji) nie mogą zależeć liniowo od liczby wszystkich kar; sprawdza to ten sam test na 1 000 i 100 000 wierszy. | §5 P0.3 strategii („nie przyjmować losowych celów”); U-71, U-83. Progi bezwzględne odrzucono, bo nie wynikają z danych. | BASELINE §6.6 |

---

## 7. Sprawy przekazane do etapów

Te sprawy nie blokują etapów. Kierunek wyznacza rejestr, a szczegół rozstrzyga wskazane zadanie nowym wpisem
w tym dokumencie.

| ID | Sprawa | Kierunek z rejestru | Etap |
|---|---|---|---|
| O-01 | Storage jako moduł `punisherx-storage` czy pakiet | §3.1 strategii przewiduje moduł; rozstrzygnięcie przy pierwszym adapterze. | I.5 |
| O-02 | Język modułu API (Kotlin/Java) i zależność od biblioteki standardowej Kotlin | API wygodne z Javy, bez konstrukcji tylko dla Kotlina w sygnaturach; jedna tożsamość klas (P-07). | I.1, III.6 — **rozstrzygnięte: SK1-02** |
| O-03 | Ostateczna składnia komend, nazwy nowych uprawnień i flag | R-06, R-07, R-16, decyzje 1–6. | III.5 |
| O-04 | Adventure platform dla Spigota czy własny most | Decyzja 41: port komunikatów niezależnie od wyboru. | IV.7 |
| O-05 | Mechanizm uwierzytelnienia węzłów i kanał żądań do właściciela zakresu | S-03, Y-08. | VI.1 |
| O-06 | Wartości `max-state-age`, limity ponowień, nazwy kluczy polityki awarii | §3. | VI.3 |
| O-07 | Fasada starego API odczytowego | S-05. | III.7 |
| O-08 | Forma narzędzia migracji (komenda w pluginie, osobny program, oba) | S-06, decyzje 59–63. | VII.1 |
| O-09 | Zakres notatek i zgłoszeń (sieć/serwer) | Decyzja 18. | III.4 |

## 8. Decyzje skoków realizacji

Decyzje podjęte w trakcie skoków I–VII. Status jak w całym rejestrze: zatwierdzone przez agenta
(delegacja właściciela 2026-12-09), data przy każdej decyzji.

### 8.1. Skok I — szkielet i kontrakty

#### SK1-01. Wspólne reguły budowania w `buildSrc`

- **Data:** 2026-12-10 (I.1).
- **Decyzja:** moduły niezależne od platformy (`punisherx-api`, `punisherx-common`, `punisherx-core`, później
  `punisherx-storage`) stosują jedną wtyczkę konwencji `punisherx.kotlin-module` z `buildSrc`. Wtyczka ustawia
  `jvmToolchain(21)` (P-02), ostrzeżenia kompilatora jako błędy, JUnit Platform z `kotlin-test` i zadanie
  `verifyBytecodeLevel` podpięte pod `check`. Zadanie odrzuca klasy z bajtkodem nowszym niż Java 21, także gdy
  moduł później nadpisze toolchain. Wtyczka Kotlin Gradle ma jedną wersję w całym buildzie: `buildSrc` zależy
  od `libs.kotlin.gradle.plugin`, a root nie deklaruje już `kotlin.jvm` w `plugins {}`. Moduły 1.x
  (`kotlin("jvm")` bez wersji) korzystają z tej samej wtyczki. Grupa i wersja wszystkich modułów pochodzą
  z roota (jedna wersja produktu).
- **Uzasadnienie:** §6 Skok I („wspólne reguły budowania, jedna wersja produktu”). `buildSrc` trafia na
  classpath wszystkich skryptów, więc moduły 1.x i 2.0 dostają tę samą klasę wtyczki Kotlin. Kontrola bajtkodu
  sprawdzona negatywnie: moduł z `jvmToolchain(25)` kończy `check` błędem.
- **Rozważone alternatywy:** osobny build `build-logic` (`includeBuild`) — odrzucony na teraz: wymaga drugiej
  deklaracji wtyczki Kotlin dla modułów 1.x albo ryzykuje dwie kopie wtyczki w różnych classloaderach; zaleta
  (mniejsze unieważnianie konfiguracji) jest mała przy rzadko zmienianych regułach. Do ponownej oceny po
  usunięciu modułów 1.x (IV.9). Blok `subprojects {}` w roocie — odrzucony: niejawna konfiguracja, która
  objęłaby też moduły platform o innym celu Java (Velocity, P-02).
- **Realizacja:** I.1.

#### SK1-02. Język i reguły modułu API (rozstrzyga O-02)

- **Data:** 2026-12-10 (I.1).
- **Decyzja:** `punisherx-api` jest pisany w Kotlinie w trybie `explicitApi()` (każda publiczna deklaracja ma
  jawną widoczność i typ). Biblioteka standardowa Kotlin jest zależnością API. Na serwerze dostarcza ją
  PunisherX, z jedną tożsamością klas (P-07). Publiczne sygnatury API nie zawierają konstrukcji
  niewygodnych lub niedostępnych z Javy:
  - funkcji `suspend` ani typów `kotlinx.coroutines`;
  - klas `value`/`inline` (nazwy metod z sufiksem) ani `kotlin.Result`;
  - `kotlin.time.Duration` i `kotlin.time.Instant` — używamy `java.time.Duration` i `java.time.Instant`;
  - typów funkcyjnych Kotlin w miejscach wywołań zwrotnych — używamy `fun interface`;
  - argumentów domyślnych bez `@JvmOverloads` lub budowniczego;
  - członków `object`/`companion` bez `@JvmStatic` (lub `@JvmField` dla stałych niebędących `const`);
  - publicznych `const val` dla wartości zmiennych między wydaniami, bo kompilator wkleja je do kodu integratora.

  Zgodność z Javą potwierdzają testy pisane w Javie w module API (od I.2) i integracja testowa w III.6.
- **Uzasadnienie:** cały kod PunisherX i SyntaxDevTeam jest w Kotlinie. Drugi język w rdzeniu projektu podnosi
  koszt utrzymania. Kotlin sam generuje adnotacje `@NotNull`/`@Nullable`, które widzi Java. Powyższe reguły
  usuwają konstrukcje, które utrudniają użycie API z Javy.
- **Rozważone alternatywy:** API w Javie (rekordy, klasy zapieczętowane, adnotacje JSpecify) — brak zależności
  od biblioteki Kotlin dla integratorów, ale drugi język w projekcie, ręczne adnotacje nullowości i inny styl
  niż reszta kodu; odrzucone. Kotlin bez reguł — odrzucone (§10 strategii: API wygodne z Javy).
- **Realizacja:** I.1 (tryb `explicitApi`), I.2 (pierwsze typy z testami w Javie), III.6 (integracja Kotlin
  i Java, ewentualna walidacja ABI).

#### SK1-03. Pakiet główny modułów 2.0

- **Data:** 2026-12-10 (I.1).
- **Decyzja:** moduły 2.0 używają pakietu `pl.syntaxdevteam.punisherx` (`…punisherx.api`, `…punisherx.common`,
  `…punisherx.core`; kolejne warstwy analogicznie). Kod 1.x zostaje w `pl.syntaxdevteam.punisher`. Grupa
  Maven pozostaje `pl.syntaxdevteam.punisher`, a nazwy artefaktów to nazwy modułów (`punisherx-api` itd.).
- **Uzasadnienie:** do IV.9 moduły 1.x i 2.0 współistnieją, a moduł Paper 1.x ma własne
  `pl.syntaxdevteam.punisher.api.PunisherXApi`. Osobny pakiet wyklucza kolizje nazw klas na jednym
  classpath i zostawia stare nazwy dla ewentualnej fasady starego API (O-07, III.7).
- **Rozważone alternatywy:** ponowne użycie `pl.syntaxdevteam.punisher.api` — odrzucone (kolizja z 1.x, myląca
  „zgodność” nazw przy niezgodnym API, S-05); zmiana grupy Maven — odrzucona (bez korzyści, rozbija
  dotychczasowe współrzędne).
- **Realizacja:** I.1.

#### SK1-04. Moduły wspólne w buildzie i wersja produktu

- **Data:** 2026-12-10 (I.1).
- **Decyzja:** `punisherx-api`, `punisherx-common` i `punisherx-core` są zawsze dołączane w
  `settings.gradle.kts`. Właściwość `punisherx.build.modules` wybiera tylko moduły platform. `buildAll` buduje
  najpierw moduły wspólne, potem włączone platformy. Wersja produktu jest wkompilowana w API
  (`PunisherXVersion.current`, generowana z wersji roota). Nie jest odczytywana z zasobu ani publikowana
  jako `const`.
- **Uzasadnienie:** każda platforma 2.0 zależy od modułów wspólnych, więc nie ma sensu ich wyłączać. Testy
  modułów wspólnych biegną w każdym buildzie CI. Wartość wkompilowana nie zależy od zasobów, które mogą
  zgubić się przy pakowaniu.
- **Rozważone alternatywy:** aliasy `api`/`common`/`core` w `punisherx.build.modules` — odrzucone (możliwość
  zbudowania platformy bez jej zależności); wersja z zasobu `properties` — odrzucona (ścieżka błędu
  w czasie działania).
- **Realizacja:** I.1.

#### SK1-05. Podstawowe pojęcia: właściciel i postać modeli

- **Data:** 2026-12-10 (I.2).
- **Decyzja:** publiczne pojęcia mają jednego właściciela — `punisherx-api`: tożsamość (`Realm`, `PlayerId`
  = realm + UUID, `IpAddress`, `Actor`), kara (`PunishmentType`, `PunishmentTarget`, `PunishmentScope`,
  `ServerId`, `PunishmentDuration`, `PunishmentId`, `Punishment`), wynik operacji i katalog możliwości.
  `punisherx-common` dodaje tylko to, czego API nie publikuje: klucze komunikatów i odczyt czasu z tekstu.
  Postać modeli:
  - zwykłe klasy z ręcznym `equals`/`hashCode`/`toString`, bez `data class` (generowane `copy` ma argumenty
    domyślne, a `componentN` wiąże kolejność pól z ABI — SK1-02);
  - warianty jako klasy zapieczętowane (`PunishmentTarget`, `PunishmentScope`, `Actor`, `OperationResult`).
    Test w Javie potwierdza wyczerpujący `switch` bez gałęzi `default` (Java 21 widzi je jako `sealed`);
  - fabryki `of(...)` z `@JvmStatic` walidują dane. Niepoprawne dane od programisty kończą się
    `IllegalArgumentException`; dane wpisane przez użytkownika czyta common z wynikiem bez wyjątków
    (`DurationText`);
  - `Realm` i `ServerId` mają format `identity.realm` z 1.x (`[a-z0-9][a-z0-9_.-]{0,63}`); `network` jest
    zastrzeżone dla zakresu sieciowego. Zakres serwera obejmuje własny serwer, sieciowy — każdy (TZ-06);
  - `PunishmentTarget` rozdziela konto i adres (decyzja 56); tylko `BAN_IP` celuje w adres;
  - `IpAddress` ma jedną postać kanoniczną: adres IPv4 zapisany jako IPv6 (`::ffff:a.b.c.d`) to adres IPv4,
    strefa IPv6 jest pomijana, tekst IPv6 wg RFC 5952. Powstaje z bajtów lub `InetAddress` bez rozwiązywania
    nazw. Odczyt adresu wpisanego przez użytkownika należy do II.1 (decyzja 34);
  - `toString()` kary i celu nie zawiera powodu ani pełnego adresu IP (Y-03). Zawiera identyfikatory i UUID.
- **Uzasadnienie:** §3.1–§3.2 strategii (API właścicielem modeli publicznych, common ich nie powiela),
  SK1-02 (wygoda z Javy). Klasy zapieczętowane dają kompilatorowi kontrolę kompletności obsługi
  w Kotlinie i w Javie.
- **Rozważone alternatywy:** modele w common z osobnymi kopiami w API — odrzucone (dwie kopie, §3.2);
  `data class` — odrzucone (powyżej); klasy `value` dla identyfikatorów — odrzucone (SK1-02, nazwy metod
  z sufiksem w Javie); `String` zamiast `Realm`/`ServerId` — odrzucone (brak walidacji literówek, TZ-06).
- **Realizacja:** I.2. Rozpoznawanie celu, autorytet tożsamości i odczyt IP z tekstu — II.1; MR-07 (wartości
  `server` z 1.x spoza formatu) — VII.1.

#### SK1-06. Czas kary

- **Data:** 2026-12-10 (I.2).
- **Decyzja:**
  1. `Punishment.expiresAt: Instant?` — `null` oznacza brak wygaśnięcia (bez `-1`). Czas jako `java.time`
     (decyzja 62, SK1-02).
  2. KICK jest jedynym typem związanym z sesją (`isSessionBound`). Nie przyjmuje czasu, nie ma `expiresAt`
     i nigdy nie ogranicza przyszłych połączeń (R-08, decyzja 16).
  3. `PunishmentDuration` to `Permanent` albo `Temporary` o długości dodatniej i nie większej niż
     `MAX_LENGTH` = 365 000 dni (ok. 1000 lat).
  4. `Punishment.isInEffectAt(now)` liczy obowiązywanie tylko z czasu (decyzja 12): od `issuedAt` do `expiresAt`
     wyłącznie. Cofnięcie dołącza II.7.
  5. `DurationText` czyta format 1.x (`<liczba><s|m|h|d>`, bez rozróżniania wielkości liter). Tekst w kształcie
     czasu z wartością niedozwoloną (zero, liczba ujemna, przepełnienie, ponad `MAX_LENGTH`) jest błędem
     `duration.out-of-range`. Tekst innego kształtu to „nie czas” — komenda traktuje go jako początek powodu.
- **Uzasadnienie:** R-07 i U-59 (zero, wartości ujemne i przepełnienie są błędem). Górna granica zastępuje
  przepełnienie jawną odmową i utrzymuje `expiresAt` w zakresie milisekund epoki i typów dat SQL
  (do roku 9999) dla każdej realnej daty nałożenia. Kara dłuższa niż 1000 lat jest w praktyce bezterminowa.
- **Zmiana zachowania 1.x (do wpisu migracyjnego w `COMMANDS.md`, III.5):** w 1.x
  (`PunishmentCommandUtils.parseTimeAndReason`) `0s` dawało karę wygasłą od razu. Każdy argument, którego
  `TimeHandler.parseTime` nie przyjął, trafiał do powodu, więc powstawała kara **bezterminowa**. Dotyczyło to
  `-5m` (spoza wzorca) i w Paper liczby powodującej przepełnienie (`NumberFormatException`). W Spigocie
  przepełnienie dawało błędny czas (U-59). W 2.0 wszystkie te przypadki to błąd. Czasy powyżej 365 000 dni
  są odrzucane.
- **Rozważone alternatywy:** brak górnej granicy z kontrolą przepełnienia przy dodawaniu do `issuedAt` —
  odrzucone (błąd zależny od daty nałożenia i limity typów dat SQL); niższa granica (np. 100 lat) —
  odrzucone (bez uzasadnienia biznesowego, odrzuca wartości używane w 1.x); `-5m` jako „nie czas” zgodnie
  z 1.x — odrzucone (literówka tworzy po cichu karę bezterminową).
- **Realizacja:** I.2; składnia komend i ewentualne nowe jednostki — III.5 (R-07).

#### SK1-07. Wynik operacji i katalog błędów

- **Data:** 2026-12-10 (I.2).
- **Decyzja:** `OperationResult<T>` ma trzy warianty: `Committed` (decyzja trwale zapisana, z listą
  `EffectReport` — rodzaj efektu i stan `APPLIED`/`PENDING`/`SKIPPED_SESSION_ENDED`/`FAILED`), `Rejected`
  (nic nie zapisano, `OperationError` z `ErrorCode`) i `Unknown` (wynik zapisu nieznany, sprawdzenie po
  `OperationId`, F-06). Nieudany efekt nie zmienia `Committed` w porażkę (F-07). `ErrorCode` to wspólny katalog
  błędów wszystkich wejść; ponawialne są tylko `NOT_READY` i `STORAGE_UNAVAILABLE`. Szczegóły błędu
  (`details`) nie zawierają danych z Y-03.
- **Uzasadnienie:** §3.4 strategii („nie wolno potwierdzić zapisania kary, zanim zapis się powiedzie”, „nie
  zgłaszać pełnego sukcesu efektu, jeśli zapisano tylko decyzję”), decyzje 9 i 30 („brak” ≠ „błąd”).
- **Rozważone alternatywy:** jeden enum stanów ze starego planu §11.1 (`ACCEPTED`, `APPLYING`, …) — odrzucone
  jako typ wyniku: stany pośrednie opisują śledzenie operacji, które dołączy magazyn operacji (II.8);
  wyjątki zamiast `Rejected` — odrzucone (odmowa jest zwykłym wynikiem, obsługa z Javy). Wariant „czeka na
  potwierdzenie” (R-10) dochodzi razem z pierwszą operacją, która go wymaga (II.6/III), żeby nie projektować
  tokenu bez przypadku użycia.
- **Realizacja:** I.2; śledzenie operacji i idempotencja — II.8.

#### SK1-08. Katalog możliwości platformy

- **Data:** 2026-12-10 (I.2).
- **Decyzja:** `PlatformCapability` (enum) z trzema poziomami `CapabilitySupport`: `SUPPORTED`, `LIMITED`,
  `UNSUPPORTED`. Adapter deklaruje każdą możliwość najwyżej raz przy starcie (`CapabilityCatalog.builder()`).
  Możliwość niezadeklarowana to `UNSUPPORTED`. Pierwszy zestaw: `NATIVE_BRIGADIER`, `DIALOGS`,
  `INVENTORY_GUI`, `WORLD_EFFECTS`, `REGION_THREADING`, `ASYNC_LOGIN_CHECK` (decyzje 20, 42, 43, P-05)
  oraz ścieżki MUTE osobno: `MUTE_CHAT`, `MUTE_COMMANDS`, `MUTE_PRIVATE_MESSAGES` (S-04). Nowe pozycje
  dochodzą razem z funkcją, która ich potrzebuje.
- **Uzasadnienie:** decyzja 43 (katalog zamiast flag wersji), S-04 (stan per ścieżka, domyślnie
  „nieobsługiwane”, dopóki test nie wykaże inaczej). Enum daje jedną udokumentowaną listę i kontrolę
  kompilatora. Pojedyncza deklaracja wykrywa błąd adaptera, zamiast po cichu nadpisywać wartość.
- **Rozważone alternatywy:** klucze tekstowe — odrzucone (literówki, brak dokumentacji w jednym miejscu);
  same wartości logiczne — odrzucone (S-04 wymaga stanu „ograniczone”); flagi wersji platformy — odrzucone
  (decyzja 43).
- **Realizacja:** I.2; wypełnienie przez adaptery — I.6 (Paper), IV.7 (Spigot), V.2/V.4 (proxy).

#### SK1-09. Klucze komunikatów

- **Data:** 2026-12-10 (I.2).
- **Decyzja:** `MessageKey` (ścieżka z kropkami, małe litery, cyfry, `_`, `-`) i `Message` (klucz + nazwane
  argumenty) w `punisherx-common` (decyzja 41). Kod używa kluczy wyłącznie przez stałe katalogu
  `MessageKeys`. Stałe rejestrują się same przy deklaracji, a powtórzona ścieżka przerywa inicjalizację.
  `MessageKeys.all` to lista dla kontroli w buildzie. Test sprawdza, że każda stała jest na liście i że każdy
  `ErrorCode` ma własny klucz (`MessageKeys.forError`, wyczerpujący `when`). Porównanie z plikiem EN
  (brakujące i nieużywane klucze, decyzja 47) dochodzi z plikami języków 2.0 (IV.5). Klucze 2.0 mają własną
  przestrzeń nazw (`error.*`, `duration.*`). Przeniesienie tekstów z kluczy 1.x rozstrzyga IV.5.
- **Uzasadnienie:** decyzje 41 i 47; PAPER-SPIGOT-DIFF U-65/U-66 (klucze używane w kodzie, których brakuje
  nawet w EN). Błąd API nie niesie klucza komunikatu (API nie zależy od common), więc tłumaczenie błędów
  ma jedno miejsce.
- **Rozważone alternatywy:** enum kluczy — odrzucony (setki pozycji w jednym typie bez grupowania; katalog
  w obiekcie pozwala dzielić stałe na sekcje przy jednej liście `all`); klucze jako literały w kodzie z testem
  skanującym źródła — odrzucone (kruche, nie wykrywa kluczy budowanych dynamicznie); klucz komunikatu
  w `OperationError` w API — odrzucone (API nie zna plików języków).
- **Realizacja:** I.2; test zgodności z EN i plikami języków — IV.5.

#### SK1-10. Porty platformowe w core

- **Data:** 2026-12-10 (I.3).
- **Decyzja:** porty są małymi interfejsami w `punisherx-core`, pakiet `pl.syntaxdevteam.punisherx.core.port`.
  Adapter platformy przekazuje je razem w jednym obiekcie `PlatformPorts`. Storage (`PunishmentStore`) nie
  należy do portów platformy, bo składa go produkt obok nich (§3.2: core nie zna implementacji storage).

  | Port | Obszar z §3.3 | Zakres |
  |---|---|---|
  | `PlayerSessions` (+ `SessionId`, `PlayerSession`) | tożsamość i sesja | Migawka graczy połączonych z węzłem: po `PlayerId`, `SessionId`, nicku (wiele wyników z różnych realm, decyzja 32), wszyscy. Odczyt bez blokowania. |
  | `PermissionChecker` (+ `PermissionNode`, `PermissionState`) | uprawnienia | Odpowiedź platformy `GRANTED`/`DENIED`/`UNKNOWN` dla gracza i konkretnego węzła. Bez własnych wieloznaczników, map starych węzłów i przepustek (decyzja 4, U-9). Reguły (konsola, `bypass`, limity) rozstrzyga core. |
  | `java.time.Clock` | czas | Jedyne źródło czasu core (decyzja 62). Bez własnego interfejsu. |
  | `PunishmentStore` (+ `ReadResult`, `WriteResult`) | trwałość, odczyt stanu kar | SK1-12. |
  | `PlayerEffects` (+ `EffectOutcome`) | efekty na graczach | Na razie tylko `disconnect(sesja, powód)`. Efekty świata (teleport Jail) należą do `punisherx-bukkit`. |
  | `MessageDelivery` (+ `MessageRecipient`) | komunikaty | Wysłanie `Message` do sesji albo konsoli. Odbiorców wg uprawnień (ogłoszenia dla personelu) wybiera core przez `PermissionChecker`. |
  | `TaskScheduler` (+ `ScheduledTask`) | synchronizacja wątków | `runAsync`, `runGlobal`, `runForSession` (z gałęzią „sesja zakończona”), `scheduleRepeating`. Po wyłączeniu pluginu wyjątek `RejectedExecutionException`, nie ciche porzucenie zadania. |
  | `CoreLogger` | raportowanie błędów | Log lokalny zawsze ze śladem stosu, telemetria opcjonalnie w adapterze (decyzja 41, Y-07). |
  | `PlatformEnvironment` | cykl życia | Nazwa i wersja platformy (tylko diagnostyka), katalog danych, `CapabilityCatalog`. Adapter tworzy porty przy włączeniu pluginu, uruchamia core i zatrzymuje go przy wyłączeniu, zanim porty przestaną działać. |

  Doprecyzowania wcześniejszych decyzji:
  1. **Decyzja 41:** model komunikatu jest w common (SK1-09), a port w core. Port wywołuje wyłącznie core,
     a adaptery i tak zależą od core. Adventure nie wchodzi do modułów wspólnych. Komponenty buduje adapter
     (Paper/Velocity natywnie, Spigot/BungeeCord przez most, O-04).
  2. **Decyzja 42:** port synchronizacji w core ma operacje „asynchronicznie”, „globalnie” i „dla gracza”
     (po `SessionId`). Operacja „dla lokalizacji” dotyczy świata gry, więc trafia do warstwy
     `punisherx-bukkit` (IV.2/IV.8), a nie do core, które nie zna świata (§3.1).
  3. **„Synchronizacja” z §3.3 w znaczeniu sieciowym** (powiadomienia między węzłami) nie ma jeszcze portu.
     Kontrakt powstaje w VI.1/VI.2 razem z pierwszym nadawcą i odbiorcą, bo powiadomienia tylko
     przyspieszają uzgadnianie z bazy (F-08, decyzja 57), a projekt transportu bez przypadku użycia byłby
     „na zapas” (§3.1).
  4. Każdy efekt jest adresowany do `SessionId`, nowego przy każdym połączeniu. Efekt dla zakończonej sesji
     daje `SESSION_ENDED` i nie dotyka następnego połączenia tego samego gracza (F-07, R-08).
- **Uzasadnienie:** §3.3 strategii (małe kontrakty w naturalnych punktach wymiany platformy), test zdrowej
  abstrakcji: nowa platforma dostarcza `PlatformPorts`, reguły moderacji się nie zmieniają. Odpowiedzi
  „nieznane” (`PermissionState.UNKNOWN`, `ReadResult.Unavailable`) nie mogą być pomylone z „brak” (U-14).
- **Rozważone alternatywy:** jeden szeroki interfejs `Platform` — odrzucony (każdy test i adapter zależy od
  wszystkiego). Porty w common — odrzucone, bo common nie zawiera decyzji, a porty istnieją tylko dla core.
  Własny interfejs zegara — odrzucony, bo `java.time.Clock` wystarcza i ma gotowe implementacje testowe.
  Port uprawnień z regułami węzłów zbiorczych w adapterze — odrzucony (rozbieżności Paper/Spigot, U-9).
  Odbiorca „wszyscy z uprawnieniem” w porcie komunikatów — odrzucony, bo reguła widoczności (Y-05, decyzja 24)
  należy do core.
- **Realizacja:** I.3; implementacja Paper — I.6, Spigot — IV.7, proxy — V.2/V.4, Folia — IV.8. Odczyt kont
  offline i autorytet tożsamości — II.1.

#### SK1-11. Model wykonania portów

- **Data:** 2026-12-10 (I.3).
- **Decyzja:**
  1. Porty z możliwym I/O lub zmianą wątku (`PunishmentStore`, `PermissionChecker`, `PlayerEffects`,
     `MessageDelivery`) mają funkcje `suspend` (R-20). Adapter wraca z funkcji po zakończeniu próby.
     Przełączenie na wątek platformy (region gracza na Folii) jest sprawą adaptera.
  2. Porty odczytu z pamięci (`PlayerSessions`, `Clock`) i `CoreLogger` są zwykłymi funkcjami i nie blokują,
     bo działają w obsłudze czatu i logowania (F-04).
  3. `TaskScheduler` przyjmuje `Runnable` (semantyka `Executor`). Core zbuduje na nim własny dyspozytor,
     więc kontrakt nie wiąże adapterów z biblioteką korutyn.
  4. Sygnatury portów nie zawierają typów `kotlinx.coroutines`. Biblioteka korutyn dochodzi do core
     z pierwszym przypadkiem użycia, który jej wymaga (II.2: limity czasu, F-06), bez zmiany portów.
  5. Błędy trwałości, efektów i dostarczenia są wynikiem (`ReadResult`, `WriteResult`, `EffectOutcome`),
     nie wyjątkiem. Wyjątek z adaptera core traktuje jak `FAILED`/`Unavailable` (II.2).
- **Uzasadnienie:** R-20 (wewnętrznie `suspend`, bez `GlobalScope`/`commonPool`), F-04 (czat bez SQL
  i bez czekania), F-05/F-06 (wynik zapisu musi rozróżniać „nie zapisano” i „nie wiadomo”).
- **Rozważone alternatywy:** `CompletableFuture` w portach — odrzucone, bo wewnątrz core obowiązuje `suspend`
  (R-20), a `CompletionStage` zostaje dla publicznego API (III.6). Dodanie `kotlinx-coroutines` już
  w I.3 — odrzucone, bo żadna funkcja jeszcze go nie potrzebuje, a testy wywołują porty helperem
  `runSuspend` z biblioteki standardowej. Wyjątki zamiast wyników — odrzucone (łatwo pominąć „nieznane”).
- **Realizacja:** I.3; dyspozytor i limity czasu — II.2.

#### SK1-12. Port trwałości kar i wspólny kontrakt testów

- **Data:** 2026-12-10 (I.3).
- **Decyzja:**
  1. `PunishmentStore`: `insert(kara, OperationId)`, `findById`, `findByOperation`, `findActive(cel, chwila)`.
     Cofanie, historia i zmiana powodu dochodzą w II.2/II.7 razem z przypadkami użycia.
  2. `ReadResult` = `Found` (także „nic nie znaleziono”: `null`/pusta lista) albo `Unavailable` (stan nieznany).
     `WriteResult` = `Written`, `AlreadyWritten` (ta sama operacja zapisana wcześniej; zwraca zapisany wtedy
     wiersz, nic nowego nie powstaje), `NotWritten`, `Unknown` (F-06). Tekst wyniku zawiera tylko nazwę klasy
     przyczyny, bez komunikatu błędu (Y-03: komunikaty JDBC mogą zawierać adres i dane połączenia).
  3. `findActive` zwraca kary dokładnie tego celu, niewygasłe w podanej chwili (`expiresAt` puste albo
     późniejsze), bez porównania `issuedAt` z chwilą (decyzja 54), bez KICK, ze wszystkich zakresów (zakres
     ocenia core), wszystkie kary tego samego typu (decyzja 12). Kolejność: `issuedAt`, potem tekst
     identyfikatora (ten sam porządek co bajty UUID bez znaku, możliwy w SQL).
  4. Moduł core publikuje `testFixtures` (wtyczka `java-test-fixtures`): `PunishmentStoreContract` (zestaw
     testów, który dziedziczy test każdej implementacji), `InMemoryPunishmentStore` z symulacją awarii,
     atrapy pozostałych portów, `MutableClock`, `runSuspend` i `TestPlatform`, czyli platformę z samych
     atrap do testów core bez Minecrafta. Adapter SQLite (I.5) i kolejne silniki uruchamiają ten sam zestaw.
- **Uzasadnienie:** decyzje 9, 10, 12, 30, 45, 54; F-05, F-06; §3.4 strategii (ponowienie nie tworzy drugiej
  kary). Wspólny kontrakt testów gwarantuje, że atrapa w testach core zachowuje się jak prawdziwy magazyn.
- **Rozważone alternatywy:** atrapy w każdym module testów osobno — odrzucone (rozjazd z kontraktem). Filtr
  `issuedAt <= chwila` jak w 1.x/bridge — odrzucone (decyzja 54). Idempotencja w core zamiast w magazynie —
  odrzucone, bo tylko transakcja magazynu chroni przed wyścigiem dwóch węzłów. Sortowanie po `UUID.compareTo` —
  odrzucone (porównanie ze znakiem, niezgodne z porządkiem w SQL).
- **Realizacja:** I.3; implementacja SQLite — I.5; kolejne operacje i silniki — II.2, II.7, VII.2.

#### SK1-13. Kontrola granic modułów wspólnych

- **Data:** 2026-12-12 (I.4).
- **Decyzja:** zadanie `verifyPlatformBoundary` (w `buildSrc`, podpięte pod `check` każdego modułu z wtyczką
  `punisherx.kotlin-module`) kończy się błędem, gdy: (1) bytecode dowolnego zestawu źródeł (`main`, `test`,
  `testFixtures`) odwołuje się do pakietów Bukkit/Spigot/Paper/Folia/Velocity/BungeeCord/Adventure/Brigadier/NMS
  i bibliotek związanych z platformą – także przez tekst (`Class.forName("org.bukkit...")`); (2) na classpath
  (także `compileOnly`) pojawia się biblioteka platformy; (3) moduł zależy od modułu z wyższej warstwy.
  Reguły są w jednym obiekcie `PlatformBoundary` (moduł nie może poszerzyć własnych zezwoleń); brak reguły dla
  modułu z wtyczką = błąd konfiguracji. Moduł `:punisherx-storage` ma już regułę (api, common, core).
  Testy `buildSrc` (`ClassConstantPoolTest`, `PlatformBoundaryTest`) uruchamiają się przy każdej przebudowie `buildSrc`.
- **Uzasadnienie:** §3 i §7 strategii; sprawdzanie bytecode'u zamiast samych importów wyłapuje też odwołania
  pośrednie i refleksyjne; jedna lista reguł eliminuje ciche rozluźnianie granic.
- **Rozważone alternatywy:** ArchUnit/Konsist – odrzucone (nowa zależność, mniejsze pokrycie classpath);
  grep po importach – odrzucone (omija refleksję i zależności); reguły w skryptach modułów – odrzucone.
- **Realizacja:** I.4; test negatywny: tymczasowe `Class.forName("org.bukkit.Bukkit")` w core → błąd.

#### SK1-14. Adapter trwałości przez SyntaxDB

- **Data:** 2026-12-12 (I.5).
- **Decyzja:**
  1. Osobny moduł `punisherx-storage` (zależy od api, core; SyntaxDB tylko `compileOnly` – biblioteki pobiera
     platforma, jak w Paper/Spigot), klasa `SyntaxDbPunishmentStore(Database, Executor)`. Blokujące JDBC działa na
     przekazanym `Executor` (bez `kotlinx.coroutines`, wystarczy `suspendCoroutine`); odrzucenie zadania przez
     executor (zamknięcie) daje `Unavailable`/`NotWritten`.
  2. Nowe tabele `punisherx_punishments` i `punisherx_operations` (klucz główny = `OperationId`), niezależne od
     tabel 1.x (migracja danych – VII.1). Typy kolumn przenośne (VARCHAR/BIGINT/TEXT), czas jako epoch ms (precyzja
     poniżej ms jest tracona przy zapisie; zwrócona kara jest wersją zapisaną). Schemat tworzy `createSchema()`;
     wersjonowanie migracji schematu dojdzie z II.2.
  3. `insert` w jednej transakcji: odczyt operacji → `AlreadyWritten`, inaczej wstawienie kary i operacji.
     Błąd przed zakończeniem instrukcji = `NotWritten` (po sprawdzeniu, czy operację zapisał równoległy węzeł →
     wtedy `AlreadyWritten`); błąd po wykonaniu instrukcji, czyli przy COMMIT = `Unknown` (F-06).
     `findActive` wyklucza typy związane z sesją (KICK) w SQL.
  4. Test `SyntaxDbPunishmentStoreTest` dziedziczy `PunishmentStoreContract` i dodaje przypadki adaptera
     (aktorzy, adresy, Unicode, brak osieroconej operacji, równoległe powtórzenia, zamknięta baza, zatrzymany executor).
- **Uzasadnienie:** decyzje 9, 45, R-17; strategia §3.1 (storage tylko trzyma dane); osobny moduł pozwala
  kontrolować granice (SK1-13) i dodać silniki w VII.2 bez zmian core.
- **Rozważone alternatywy:** pakiet w core – odrzucone (SyntaxDB wciągnięty do core, granica §3). Mapowanie
  `Dispatchers.IO` – odrzucone (zależność przed II.2). Rozszerzenie tabel 1.x – odrzucone (inne klucze, brak operacji).
- **Realizacja:** I.5; walidacja na MySQL/PostgreSQL/MSSQL/MariaDB – VII.2.

#### SK1-15. Pierwszy punkt uruchomienia Paper i usługa `PunisherXCore`

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (I.6).
- **Decyzja:**
  1. Jeden punkt wejścia core: `PunisherXCore.start(ports, store)` / `stop()` (pakiet `core.runtime`), z usługami
     `status()` i `activePunishments(target)` (czas z zegara portu, awaria bazy = `Unavailable`, nigdy pusta lista).
     Kolejne przypadki użycia dochodzą jako metody tej klasy, nie jako nowe punkty startu. Adapter i test używają tej samej ścieżki.
  2. Nowy moduł `punisherx-paper-next` (alias `paper-next`, w `buildAll`): wtyczka `PunisherXNext` z własnym
     `paper-plugin.yml`, bez kodu z `:punisherx-paper` (1.x pozostaje wydawanym produktem do migracji, VII). Nazwa
     modułu zostanie zamieniona na `punisherx-paper` przy przełączeniu produktu. Artefakt: `PunisherX-Next-Paper-<wersja>.jar` (shadow).
  3. Biblioteki (Kotlin stdlib, SyntaxDB, Hikari, SQLite) pobiera `PluginLoader` Papera z listy
     `punisherx-libraries.txt` (wersje z katalogu wersji Gradle), nie są w jarze. Loader jest napisany w **Javie**:
     działa przed dostępnością stdlib Kotlina (błąd `NoClassDefFoundError: kotlin/Pair` wykryty przy pierwszym uruchomieniu).
  4. Adapter Paper (`PaperPlatform`): sesje z eventów join/quit (nowa sesja przy ponownym wejściu), scheduler na
     schedulerach Paper (async/global/entity – działają też na Folii, bez wykrywania typu serwera), uprawnienia online
     (`UNKNOWN` dla offline), efekty przez scheduler gracza. Teksty komunikatów to na razie klucz (katalog – Skok IV).
     Zadeklarowane możliwości: tylko `REGION_THREADING = LIMITED`; reszta po testach.
  5. Baza w szkielecie: SQLite w katalogu wtyczki (`punisherx-next.db`); wybór silnika i konfiguracja – Skok VII.
- **Uzasadnienie:** strategia §6 Skok I (minimalny Paper uruchamia się i zamyka, niezależny test wywołuje usługę core);
  §3.3 (adapter składa porty), zakaz drugiej aktywnej implementacji (nie kopiujemy 1.x).
- **Rozważone alternatywy:** zmiana `punisherx-paper` w miejscu – odrzucone (miesza 1.x z 2.0, psuje wydawany produkt).
  Loader w Kotlinie ze stdlib w jarze – odrzucone (kolizje bibliotek, sprzeczne z modelem pobierania). Wykrywanie
  Folii w adapterze – odrzucone (decyzja 42).
- **Weryfikacja:** test `PunisherXCoreTest` (fake porty), `PluginPackagingTest`; ręczny start/stop na Paper 1.21.1 + Java 21
  (log: „core started” → „core stopped”, exit 0). Automatyczny smoke w CI – I.7.

#### SK1-16. CI dla gałęzi rework i smoke test szkieletu Paper

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (I.7).
- **Decyzja:** (1) job `verify` (`buildAll` + testy `tools/ci`) już obejmuje nowe moduły na każdej gałęzi, w tym `rework/**`
  i `agent/**`; bez zmian. (2) Nowy job `next-smoke` w `buildexplorer.yml` (Java 21, matryca Paper `1.20.6` = minimum z
  `api-version` i `1.21.1` = referencja) uruchamia `tools/ci/next_smoke.py`: pobiera Paper (ten sam mechanizm co `smoke.py`),
  startuje z jarem `PunisherX-Next-Paper-*`, czeka na „PunisherX core started”, wysyła `stop`, wymaga exit 0, komunikatu
  „core stopped” i braku wzorców błędów ładowania klas (wspólne `runtime_faults`). (3) `next-smoke` niczego nie publikuje i
  nie jest zależnością `publish`; warunek pomijający `rework/**` i `agent/**` w `publish` pozostaje bez zmian.
  (4) Stary `smoke.py`/`products.json` (1.x) nie są rozszerzane o szkielet – zostaną zastąpione przy przełączeniu produktu (VII.5).
- **Uzasadnienie:** §6 Skok I (CI buduje i testuje istniejące moduły, bez publikacji niekompletnego produktu); osobny, prosty
  smoke jest tańszy niż wciąganie szkieletu w sondę 1.x.
- **Rozważone alternatywy:** dopisanie `paper-next` do `products.json` – odrzucone (sonda 1.x, kanały snapshot/publikacja).
- **Weryfikacja:** `test_next_smoke.py` (werdykt), lokalnie Paper 1.20.6 build 151 i 1.21.1 build 133 – OK.

### 8.2. Skok II — silnik kar, tożsamość, trwałość

#### SK2-01. Model tożsamości, autorytetu i rozpoznawania celu w core

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (II.1a).
- **Decyzja:**
  1. `common/identity/IdentityText` – jedyny parser tekstu: literały IPv4/IPv6 (bez DNS; IPv4 bez zer wiodących; IPv6 z `::`,
     ogonem IPv4 i strefą `%…` odrzucaną; IPv4-mapped → IPv4), UUID tylko w postaci 8-4-4-4-12, nick `[A-Za-z0-9_]{3,16}` (TZ-03, TZ-07, decyzja 34).
  2. `core/identity/IdentityPolicy` – czysta funkcja (ustawienia + fakty platformy + zapisane wiązanie → `IdentityContext`
     albo `IdentityProblem`). Reguły 1.x (TZ-01/02) zachowane: `auto` wg `online-mode`; `online`/`offline` muszą zgadzać się z trybem;
     domyślny realm: `online` dla ONLINE, inaczej id serwera lub `network`; wiązanie = realm + przestrzeń
     (`AUTHENTICATED` dla ONLINE i TRUSTED_PROXY, `UNAUTHENTICATED` dla OFFLINE); pierwsze zapisane wiązanie wygrywa, brak jawnego realm → dziedziczenie.
     Zmiany względem 1.x: `trusted-proxy` wymaga `online-mode=false`, a raport adaptera `ForwardingState` (`ABSENT` → odmowa startu,
     `UNKNOWN` → ostrzeżenie) poprawia U-46 (decyzja 33); realm `online` zastrzeżony dla UUID uwierzytelnionych, bo w 2.0 `PlayerId` = realm + UUID
     bez przestrzeni (w 1.x przestrzeń była częścią domeny bazy).
  3. `core/identity/TargetResolver` – jedyne miejsce rozpoznawania celu (komendy, GUI, API, proxy): literał IP (tylko gdy komenda przyjmuje adres),
     `realm:uuid` lub UUID (realm węzła), nick jedynej bieżącej sesji; kilka sesji → `Ambiguous`; brak sesji → rejestr obserwacji
     daje `Unconfirmed` z kandydatami (konta używające nadal nicku najpierw), wybór tylko przez `confirm` spośród oferowanych.
     Błąd odczytu → `Unavailable` (nigdy „nieznany”, U-14). `ResolutionSource` trafi do decyzji kary (poprawka TZ-04, II.2).
  4. Port `IdentityObservations` (rejestr nicków, TZ-05) z kontraktem `IdentityObservationsContract` i fałszywką w testFixtures:
     starsza obserwacja nie zmienia bieżącego nicku, ale trafia do historii nazw; konta nigdy nie są scalane; realmy rozdzielne.
- **Uzasadnienie:** §6 Skok II (jeden model tożsamości, nick nie jest identyfikatorem, nieznany/niejednoznaczny cel, zmiany nicku, IPv4/IPv6),
  decyzje 32–34. Czyste reguły w core są testowalne bez Minecrafta i wspólne dla wszystkich platform.
- **Rozważone alternatywy:** Guava `InetAddresses` w common – odrzucone (zależność tylko dla jednej funkcji, Guava niedostępna na każdej platformie
  w tej samej wersji); `InetAddress.getByName` – odrzucone (może wykonać DNS); automatyczny wybór konta z rejestru przy jednym kandydacie –
  odrzucone (nick może być ponownie użyty, decyzja 32); przestrzeń jako część `PlayerId` – odrzucone (zmiana publicznego API bez potrzeby, realm wystarcza).
- **Poza zakresem:** zapis wiązania i rejestru w SyntaxDB oraz zapis obserwacji przy wejściu w Paper – II.1b; migracja kont – III.6 (decyzja 38);
  odrzucanie BANIP adresów proxy/pętli – II.6.
- **Weryfikacja:** `IdentityTextTest` (6), `IdentityPolicyTest` (8), `TargetResolverTest` (9), `InMemoryIdentityObservationsTest` (8, w tym kontrakt).

#### SK2-02. Trwałe wiązanie tożsamości, rejestr nicków w SyntaxDB i start tożsamości w Paper

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (II.1b).
- **Decyzja:**
  1. Port `IdentityBindingStore` (`load`, `bindIfAbsent`) + kontrakt `IdentityBindingStoreContract` i fałszywka (z symulacją przegranego wyścigu).
     `core/identity/IdentityStartup.establish` – jedyna procedura startu tożsamości: odczyt wiązania → `IdentityPolicy` → zapis, a przy przegranym
     wyścigu ponowne `resolve` z wiązaniem zwycięzcy. Błąd odczytu/zapisu → `StorageUnavailable` (start zatrzymany, bez zgadywania domeny, U-14).
  2. `SyntaxDbIdentityStore` (moduł storage) implementuje oba porty. Wiązanie: jeden wiersz pod stałym kluczem `slot = 1` – o wyścigu decyduje klucz główny
     (pierwszy zatwierdzony INSERT wygrywa, przegrany odczytuje zwycięzcę). Rejestr: `punisherx_identity_current` (bieżąca nazwa konta; CAS przez
     `UPDATE … WHERE observed_at <= ?`, więc stan tylko idzie naprzód w czasie) i `punisherx_identity_names` (historia nazw, klucz `name_key` małymi
     literami, indeks `(realm, name_key)`). Zapis obserwacji jest idempotentny, więc konflikt równoległego pierwszego INSERT jest ponawiany (do 5 prób).
     Wspólny `OffThread` (wykonanie JDBC na puli) używany też przez `SyntaxDbPunishmentStore`.
  3. `punisherx-paper-next`: ustawienia `identity.authority`/`identity.realm` z `config.yml` (brak → `auto`); `ForwardingState` z plików serwera:
     `config/paper-global.yml` `proxies.velocity.enabled` lub `spigot.yml` `settings.bungeecord` = true → `VERIFIED`; oba false → `ABSENT`;
     brak pliku/klucza lub błąd YAML → `UNKNOWN`. Start czeka na `IdentityStartup` (limit 30 s) i wyłącza wtyczkę przy odrzuceniu; realm sesji
     pochodzi z kontekstu tożsamości (usunięty lokalny realm `offline` z `PaperSessions`). Obserwacja nicku zapisywana asynchronicznie przy
     `PlayerJoinEvent` (MONITOR); błąd tylko logowany – rejestr daje podpowiedzi i nie blokuje wejścia. `serverId = null` (Paper nie ma jeszcze id serwera
     – konfiguracja w Skoku VII), więc domyślny realm offline to `network`.
- **Uzasadnienie:** TZ-02/TZ-05/TZ-09, decyzje 32–33: jedna domena tożsamości na bazę, nick tylko jako podpowiedź, poprawna kolejność zapisów przy
  równoległości; reguły zostają w core, adaptery tylko zbierają fakty i przechowują dane.
- **Rozważone alternatywy:** `INSERT … ON CONFLICT`/`ON DUPLICATE KEY` – odrzucone (składnia zależna od silnika; SyntaxDB obsługuje kilka dialektów);
  wiązanie jako wiersz w ogólnej tabeli ustawień – odrzucone (brak takiej tabeli w 2.0, osobna tabela jest prostsza w migracji);
  `Server.spigot().getPaperConfig()` – odrzucone (przestarzałe API, w nowych wersjach niepełne); zapis obserwacji w `AsyncPlayerPreLoginEvent` –
  odrzucone (wejście może być jeszcze odrzucone, a obserwacja ma potwierdzać faktyczne połączenie).
- **Weryfikacja:** `IdentityStartupTest` (6), `InMemoryIdentityBindingStoreTest` (4), `SyntaxDbIdentityBindingTest` (7), `SyntaxDbIdentityObservationsTest` (8),
  `PaperIdentityTest` (4); smoke Paper 1.21.1 – start i zatrzymanie z ustaloną tożsamością.

#### SK2-03. Usługa kar w core: pionowy przekrój BAN (decyzja, zapis, efekt, bramka logowania)

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (II.2a).
- **Decyzja:**
  1. Jedna usługa `core/moderation/PunishmentService` (wołana przez `PunisherXCore.ban`/`checkLogin`); kolejne typy dochodzą jako jej metody.
     Kolejność: walidacja → uprawnienie wykonawcy → ochrona celu → trwały zapis z `OperationId` → efekty. Cel jest już kontem (`PlayerId`);
     rozpoznanie nicku robi wcześniej `TargetResolver`.
  2. Uprawnienia: `punisherx.cmd.<typ>` dla gracza-wykonawcy (`UNKNOWN` = odmowa). Konsola, `Automatic` i `Integration` działają z mocy
     właściciela serwera, bez sprawdzania węzła. Ochrona: `punisherx.bypass.<typ>` chroni tylko przy jawnym `GRANTED` – jednakowo dla celu online
     i offline oraz każdego wykonawcy; `UNKNOWN` (offline bez wyszukiwania uprawnień) nie chroni. Ochrona nie daje żadnych uprawnień (U-2).
     Pominięcie ochrony (`--force`) z osobnym węzłem – w III.5 (O-03).
  3. Wynik zapisu: `Written`/`AlreadyWritten` → `Committed`; `NotWritten` → `Rejected(STORAGE_UNAVAILABLE)` bez efektów (F-05);
     `Unknown` → `OperationResult.Unknown`; uzgodnienie = ponowienie tego samego żądania z tym samym `OperationId` (nigdy druga kara, F-06).
  4. Rozłączenie przy BAN to egzekwowanie stanu, a nie jednorazowy efekt: ponowienie zapisanej operacji rozłącza gracza, jeśli nadal jest połączony
     i ban obowiązuje tu i teraz. Brak sesji → brak raportu efektu. Błąd efektu → `DISCONNECT=FAILED`, kara zostaje (F-07). KICK (II.4) będzie inny.
  5. Bramka logowania: aktywny BAN obowiązujący na tym węźle odmawia wejścia z ekranem najdłuższej kary (stała przed czasową); odczyt `Unavailable` →
     `UnknownStatePolicy` (domyślnie `DENY`, klucz `login.state-unavailable`; `ALLOW` loguje każde wpuszczenie) – F-01.
  6. Zakres: `ModerationSettings.localServer`; kara z zakresem serwera obowiązuje tylko na węźle o tym id; węzeł bez id egzekwuje tylko kary sieciowe.
  7. Powód: przycięty, 1–512 znaków, inaczej `INVALID_REQUEST` (`field=reason`). Nakładające się bany są dozwolone (decyzja 12).
  8. Klucze komunikatów: `punishment.ban.screen.permanent` (`reason`), `punishment.ban.screen.temporary` (`reason`, `expires_at` ISO-8601),
     `login.state-unavailable`. Formatowanie daty należy do adaptera (język).
- **Uzasadnienie:** §3.4 strategii (jeden przebieg operacji, brak sukcesu przed zapisem), F-01/F-05/F-06/F-07, decyzje 4, 12, 32; U-2, U-8.
- **Rozważone alternatywy:** `UNKNOWN` ochrony = ochrona – odrzucone (bez wtyczki uprawnień nie dałoby się zbanować żadnego gracza offline;
  1.x i tak karało offline); brak ponownego rozłączenia przy ponowieniu – odrzucone (po `Unknown` gracz zostałby na serwerze mimo zapisanego bana);
  osobne klasy usług per typ – odrzucone (rozproszenie wspólnych kroków autoryzacji i zapisu).
- **Weryfikacja:** `BanServiceTest` (15: uprawnienia, ochrona, walidacja, błędy bazy, `Unknown` + ponowienie, równoległość, czas, zakres,
  restart na tym samym magazynie, polityka F-01).

#### SK2-04. Historia kar w porcie trwałości i cache aktywnych kar w core

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (II.2b).
- **Decyzja:**
  1. Port `PunishmentStore.findHistory(target, PageRequest)` → `HistoryPage(items, hasMore)`: wszystkie kary dokładnie tego celu (każdy typ
     i zakres, także wygasłe i KICK), od najnowszej (`issued_at DESC, id DESC`). Stronicowanie `offset/limit` (limit 1–500); `hasMore` z jednego
     wiersza ponad stronę (bez `COUNT`). Indeks celu rozszerzony o `issued_at`. Kontrakt w `PunishmentStoreContract` (fałszywka i SQLite).
  2. Cache `core/moderation/ActivePunishmentCache` (wewnątrz `PunishmentService`): migawka aktywnych kar per cel. Wypełniają go wyłącznie udany
     odczyt bazy (`checkLogin`) i potwierdzony zapis (`Written`/`AlreadyWritten`, scalany do migawki albo tworzący migawkę „niepełną”).
     Odczyt `Unavailable` nigdy nie trafia do cache (§8 zasada 1).
  3. Spójność (§8 zasady 4–5): odczyt bierze bilet (numer ostatniego zapisu + czas startu); wynik jest odrzucany, gdy po bilecie zapisano karę
     tego celu, gdy informację o takim zapisie usunięto z cache (eksmisja/`forget` podnosi próg) albo gdy opublikowano nowszy odczyt.
  4. Wygaśnięcie wyłącznie wg `expiresAt` przy odczycie; brak TTL wpisów; kara stała nie znika z powodu cache. Limit liczby celów (LRU,
     domyślnie 10 000, `ModerationSettings.cacheCapacity`) – wartość startowa do pomiarów (B-05). `forget` przy końcu sesji (II.2c).
  5. Logowanie: baza pierwsza (autorytet). Przy `Unavailable`: ban znany z cache odmawia zawsze (także przy `ALLOW`) do swojego `expiresAt`;
     pełna migawka nie starsza niż `max-state-age` (domyślnie 60 s, limit 10 min, `ModerationSettings.maxStateAge`) = wiarygodny stan → wpuszczenie
     (`stateKnown=true`); w pozostałych przypadkach polityka F-01.
  6. `PunisherXCore.cachedState(target)` (bez bazy; `CachedState.Unknown` ≠ brak kary) dla gorących ścieżek i graczy połączonych (F-02, F-04),
     `forgetCached`, `history`.
- **Uzasadnienie:** §6 Skok II strategii (baza autorytetem, cache nie jest drugim źródłem prawdy), DECISIONS §3 (F-01, F-02, definicja wiarygodnego
  stanu, granica 2), stary plan §8 (zasady 1–5, 7), decyzja 10 (jeden identyfikator dla stanu i historii).
- **Rozważone alternatywy:** Caffeine w core – odłożone (dodatkowa biblioteka do pobrania przez każdą platformę, a potrzebny jest tylko limit LRU
  i koordynacja wersji, których Caffeine i tak nie daje); samo unieważnianie po zapisie – odrzucone (spóźniony odczyt przywróciłby stary stan,
  §8 zasada 5); stronicowanie po kluczu (keyset) – odłożone do API historii (III), offset wystarcza dla GUI/komend; odczyt logowania najpierw
  z cache – odrzucone (cache nie widzi kar z innych węzłów do czasu uzgadniania, II.8/VI.2).
- **Weryfikacja:** `ActivePunishmentCacheTest` (9), `BanCacheAndHistoryTest` (7), kontrakt historii (+4 na fałszywce i SQLite),
  `BanRestartTest` (2: restart na pliku SQLite, awaria bazy po restarcie).

#### SK2-05. Paper: bramka logowania, koniec sesji i tymczasowa komenda konsoli BAN

- **Status:** zatwierdzone przez agenta (delegacja właściciela 2026-12-09). **Data:** 2026-12-12 (II.2c).
- **Decyzja:**
  1. `PaperLoginGate`: `AsyncPlayerPreLoginEvent` (priorytet LOW, pomija połączenia już odrzucone przez inne wtyczki) czeka blokująco
     (`awaitBlocking`, 10 s – poniżej limitu klienta) na `PunisherXCore.checkLogin(realm:uuid)`. Odmowa z karą → `KICK_BANNED`, bez kary
     (stan nieznany) → `KICK_OTHER`. Przekroczenie czasu lub wyjątek (np. core zatrzymany) = stan nieznany → ta sama polityka F-01
     (`ModerationSettings.unknownStatePolicy`), z którą core traktuje niedostępną bazę; adapter nie ma własnej reguły.
  2. `PlayerQuitEvent` → `forgetCached` (cache służy połączonym graczom, SK2-04). Rozłączenie po BAN korzysta z istniejącego portu
     `PaperEffects.disconnect` (scheduler encji, Folia).
  3. Tymczasowa komenda `/pxnext ban <cel> <czas|perm> <powód…>` i `/pxnext history <cel> [strona]` (Brigadier `BasicCommand` przez
     `LifecycleEvents.COMMANDS`, dostępne od 1.20.6), wyłącznie z konsoli (aktor `Actor.Console`, bez mapowania uprawnień). Cel przez
     `TargetResolver` core; nick offline nigdy nie jest wybierany automatycznie – komenda wypisuje kandydatów `realm:uuid`. Czas jawny
     (`DurationText` albo `perm`). Wynik jako zwykłe linie tekstu (katalog komunikatów – Skok IV). Komendę usuwa Skok III.
  4. `TargetResolver` składa adapter (nie `PunisherXCore.start`): do czasu wspólnych komend (III) jedynym użytkownikiem jest ta komenda;
     przeniesienie do core rozstrzygnie II.3.
  5. `next_smoke.py` wykonuje BAN i historię przez konsolę na prawdziwym Paper i wymaga `BAN recorded` oraz `page 1: 1 entries`.
- **Alternatywy odrzucone:** odmowa w `PlayerLoginEvent` (wątek główny – zapytanie do bazy blokowałoby serwer); adapterowy fallback
  „przepuść przy przekroczeniu czasu” (łamie F-01 DENY); komenda w `plugin.yml` (nieobsługiwana dla `paper-plugin.yml`).

## 9. Historia zmian

| Data | Zmiana |
|---|---|
| 2026-12-10 | Utworzenie rejestru (P0.4): S-01…S-10, P-01…P-07, F-01…F-10, Y-01…Y-08, R-01…R-21, decyzje 1–63, B-01…B-05, O-01…O-09. |
| 2026-12-10 | Skok I, I.1: SK1-01…SK1-04; O-02 rozstrzygnięte przez SK1-02. |
| 2026-12-10 | I.2: SK1-05…SK1-09 (podstawowe pojęcia, czas kary, wynik operacji, katalog możliwości, klucze komunikatów). |
| 2026-12-10 | I.3: SK1-10…SK1-12 (porty platformowe, model wykonania portów, port trwałości i kontrakt testów); doprecyzowanie decyzji 41 i 42. |
| 2026-12-12 | I.4: SK1-13 (automat kontroli granic modułów wspólnych). |
| 2026-12-12 | I.5: SK1-14 (adapter trwałości przez SyntaxDB, moduł `punisherx-storage`). |
| 2026-12-12 | I.6: SK1-15 (usługa `PunisherXCore`, moduł `punisherx-paper-next`, loader bibliotek w Javie). |
| 2026-12-12 | I.7: SK1-16 (job `next-smoke`, CI dla gałęzi rework). |
| 2026-12-12 | II.1a: SK2-01 (model tożsamości, autorytetu i rozpoznawania celu w core). |
| 2026-12-12 | II.1b: SK2-02 (trwałe wiązanie tożsamości, rejestr nicków w SyntaxDB, start tożsamości w Paper). |
| 2026-12-12 | II.2a: SK2-03 (usługa kar w core, przekrój BAN: decyzja, zapis, efekt, bramka logowania). |
| 2026-12-12 | II.2b: SK2-04 (historia kar w porcie trwałości, cache aktywnych kar w core). |
| 2026-12-12 | II.2c: SK2-05 (bramka logowania Paper, koniec sesji, tymczasowa komenda konsoli BAN, smoke BAN). |
