# PunisherX 2.0 — strategiczny plan migracji i przebudowy

**SyntaxDevTeam · 9 grudnia 2026 r.**  
**Status:** rekomendowany plan do realizacji na nowej gałęzi; nie jest raportem z wykonanej implementacji.  
**Proponowana gałąź:** `rework/2.0`  
**Punkt odniesienia:** PunisherX `main`, commit `ea0d96612cf8d1cd611dae7049eaee557575f29a`; PunisherX Proxy Bridge `main`, commit `4e05f3fa20bc25a05d9742f97d4725b857c65c31`.

## 1. Cel strategiczny

PunisherX ma przestać być dwiema niemal niezależnymi implementacjami pluginu moderacyjnego. Docelowo ma być jednym produktem, z jednym źródłem reguł moderacji, wspólnym modelem danych, wspólnymi usługami i wspólnym API, dostępnym na różnych platformach Minecraft.

Różnica między Paper, Spigotem, Folią, Velocity i BungeeCordem powinna dotyczyć wyłącznie tego, jak dana platforma przyjmuje polecenia, dostarcza komunikaty, obsługuje graczy i egzekwuje decyzje. Nie powinna dotyczyć tego, co znaczy ban, kto może go nałożyć, kiedy wygasa, jak zapisuje się jego historię ani jak rozpoznaje się gracza.

**Główna zasada: jedna funkcjonalność — jedna implementacja jej reguł — tyle adapterów, ile rzeczywiście wymaga środowisko.**

Nie chodzi o jeden uniwersalny JAR ani o porzucenie natywnych możliwości Paper. Jeden projekt może dostarczać kilka samodzielnych JAR-ów, bez kopiowania zawartej w nich logiki w repozytorium. To, że wspólny kod znajdzie się w kilku dystrybuowanych plikach, nie jest duplikacją źródeł.

### Po czym poznamy, że projekt osiągnął cel?

- Naprawa błędu w regułach bana, mute, historii lub szablonach jest wprowadzana w jednym miejscu i trafia do wszystkich obsługujących ją platform.
- Dodanie funkcji moderacyjnej nie wymaga przepisywania jej na Spigot, Paper i proxy. Każda platforma otrzymuje jedynie niezbędny sposób jej udostępnienia.
- Plugin zainstalowany wyłącznie na proxy może samodzielnie nakładać i cofać podstawowe kary, rozpoznawać graczy, przechowywać historię i udostępniać API, bez instalowania Bukkit na backendach.
- Plugin na backendzie działa samodzielnie również bez proxy, a w sieci współpracuje z proxy bez konfliktów, podwójnego zapisu i rozdwojenia historii.
- Jail, GUI ekwipunku, teleportacja, dialogi i inne funkcje specyficzne dla świata gry nie obciążają samodzielnego proxy.
- Zewnętrzni twórcy integracji korzystają z jednego udokumentowanego API, niezależnego od mechanizmu bazy danych i klas konkretnej platformy.
- Istniejące funkcje i dane użytkowników nie znikają w wyniku przebudowy bez jawnej, zaakceptowanej decyzji.

---

## 2. Diagnoza projektu na podstawie GitHub

### 2.1. Skala duplikacji

Porównanie drzew Git przypiętych do aktualnych commitów `main`, z wykorzystaniem ścieżek względnych i identyfikatorów zawartości plików (blob SHA):

| Wskaźnik | Paper | Spigot | Porównanie |
|---|---:|---:|---:|
| Wszystkie pliki w `src/main` | 160 | 158 | 150 wspólnych ścieżek, 38 par identycznych |
| Pliki Kotlin w `src/main` | 139 | 136 | 133 wspólne ścieżki |
| Pary Kotlin o identycznej zawartości | — | — | 35 z 133 |
| Pary Kotlin o różnej zawartości | — | — | 98 z 133 |
| Pliki Kotlin bez odpowiednika w drugiej edycji | 6 | 3 | 9 łącznie |

Oznacza to, że 98 spośród 133 par (73,7%) ma już różną zawartość, choć obie edycje mają w znacznej mierze tak samo zorganizowane klasy. Nie jest to pomiar podobieństwa wiersz po wierszu ani dowód na 98 błędów. Różnice bywają prawidłowe, np. inne API platformy. Wynik pokazuje jednak, że automatyczne skopiowanie jednej edycji do drugiej nie jest bezpieczną metodą migracji.

Porównanie obejmuje `src/main`, a nie dodatkowy zestaw źródeł `paperModern`, testy czy katalogi kompilacji. Dla Paper istnieje także osobna warstwa nowoczesnych funkcji i dialogów. Wspólny katalog `tests/server/kotlin` zawiera 14 plików — projekt już posiada zalążek wspólnych kontraktów testowych, który warto wykorzystać.

### 2.2. Najważniejsze obserwacje i wnioski

| Obszar | Stan obecny | Wniosek dla migracji |
|---|---|---|
| Struktura Gradle | `settings.gradle.kts` dopuszcza dwa moduły: Paper i Spigot. | Brakuje wspólnych modułów produkcyjnych; wybór platformy w kompilacji nie rozwiązuje duplikacji. |
| Nakładanie kar | Obie wersje `BanCommand` zawierają własny przebieg operacji i zapis historii; Paper używa BasicCommand. | Komendy, GUI i API powinny kierować do jednej usługi kar; Paper zachowa natywny Brigadier. |
| `PunishmentManager` | W sprawdzonym Paper to niewielka klasa rozpoznająca aktywność kary, nie kompletne centrum moderacji. | Nie wystarczy przenieść tej klasy do core; trzeba zebrać rozproszoną logikę decyzji. |
| `DatabaseHandler` | W Paper ma ponad tysiąc wierszy i łączy SyntaxDB, konfigurację Bukkit, tożsamość, historię, notatki oraz zegar Jail. | Wydzielić wspólne zasady dostępu do danych i jeden adapter SyntaxDB; nie przenosić obecnej monolitycznej klasy bez zmian. |
| API | Istniejące `PunisherXApi` ma asynchroniczne operacje odczytu, w tym historię, status mute/jail i notatki. Implementacja odwołuje się do `DatabaseHandler`; API jest rejestrowane przez Bukkit ServicesManager. | Nie tworzymy API od zera funkcjonalnie: zachowujemy potrzebne możliwości, projektując niezależne, wersjonowane kontrakty i jednolitą ścieżkę operacji zapisu. |
| GUI | `GuiPunishmentService` wykonuje nakładanie i cofanie kar; ma zależności od graczy, lokalizacji i Jail. | Zachować interfejs użytkownika, ale usunąć z niego alternatywną logikę nakładania kar. |
| Cache i egzekwowanie | `PunishmentCache` w Paper łączy Caffeine, stan Jail, lokalizacje i lokalny zapis. `PunishmentChecker` obsługuje zdarzenia czatu, komend, wejścia i ruchu. | Rozdzielić wspólny stan kar od lokalnego stanu świata i adapterów zdarzeń. |
| Tożsamość | Obie edycje mają modele tożsamości i rejestr; Paper posiada dodatkowo `PunisherIdentityMigrationStore` i `PunisherXIdentityMigrationService`. | Nie uznawać Paper ani Spigota za automatycznie nadrzędne źródło wszystkich funkcji. Zweryfikować funkcje bez odpowiednika, szczególnie migrację tożsamości. |
| Warstwa platformowa | Paper ma m.in. natywne komponenty, `DialogSupport`, `PaperModernFeatures` i `FoliaRunnable`; Spigot ma własny adapter komponentów, komend i logowania. | Wspólna warstwa Bukkit powinna zachować rzeczywiste różnice w adapterach, zamiast sprowadzać Paper do możliwości Spigota. |
| Zasoby i integracje | W obu edycjach istnieją konfiguracje, tłumaczenia, szablony, GUI, DiscordSRV, webhooki, PlaceholderAPI, FastStats. | Jedno źródło wspólnych zasobów, osobne rozszerzenia platformowe; integracje opcjonalne, bez duplikacji polityk. |
| Budowanie i dystrybucja | Root projektu deklaruje `1.9.1-DEV`; katalog produktów CI obejmuje Paper i Spigot. Paper ma dodatkowy zestaw źródeł `paperModern`; obie edycje mają odrębne mechanizmy ładowania bibliotek. | Wspólna wersja, testy i reguły publikacji; osobne pakowanie i testy uruchomienia każdego produktu. |

### 2.3. Proxy nie jest obecnie pełnym PunisherX

Proxy Bridge jest odrębnym repozytorium i zawiera dwa moduły: Velocity i BungeeCord. Według jego aktualnego README most jest dodatkiem do backendów, korzysta ze wspólnej bazy MySQL i egzekwuje sieciowe bany UUID/IP. PunisherX na backendzie jest właścicielem tabeli kar, a bridge używa odczytu. W aktualnej dokumentacji bridge nie wykonuje migracji schematu ani zapisów zdarzeń. Egzekwowanie dotyczy wejścia, zmian serwera i okresowej kontroli graczy online.

W kodzie znajdują się m.in. osobne `BridgeDatabase` (Velocity) oraz `BridgeBanRepository` (BungeeCord). W PunisherX istnieje `ProxyBridgeMessenger`, którego sprawdzone metody powiadomień są obecnie puste (`Unit`); nie należy na podstawie jego nazwy zakładać, że działa jako bezpieczny kanał synchronizacji.

**Wniosek:** pełna edycja proxy nie powinna polegać na rozbudowywaniu dwóch niezależnych kopii bridge. Należy przenieść wspólne reguły moderacji do nowego projektu, a proxy uczynić równorzędną platformą. Istniejący bridge warto tymczasowo pozostawić jako produkt kompatybilny z 1.x, a później zastąpić go trybem bridge-only opartym na tym samym rdzeniu lub wycofać po zapewnieniu ścieżki aktualizacji.

### 2.4. Relacja z wcześniejszym planem 2.0

W repozytorium jest już obszerny dokument `docs/PUNISHERX-2.0-ARCHITECTURE-PL.md` z 30 października 2026 r. Zawiera wartościowe założenia dotyczące jednej ścieżki wykonywania kar, Brigadiera, SyntaxDB, cache, współbieżności, identyfikacji i audytu. Nie należy go ignorować ani bezkrytycznie wdrażać.

Niniejszy plan jest jego **aktualizacją strategiczną**, a nie kolejną szczegółową specyfikacją klas. W szczególności zmienia trzy założenia: (1) Paper i Spigot są równorzędnymi celami przebudowy, (2) proxy ma być samodzielnym produktem, a nie tylko mostem, (3) mimo dopuszczenia zmian niekompatybilnych w 2.0 użytkownicy 1.x powinni otrzymać kontrolowaną ścieżkę przeniesienia danych. Poprzedni dokument nie zakładał warstwy zgodności ani automatycznej migracji przy uruchomieniu. Nie oznacza to, że należy rezygnować z przenoszenia danych: rekomenduję osobny, jawny i odwracalny proces, a nie automatyczną konwersję produkcji.

---

## 3. Docelowa architektura: jeden produkt, kilka warstw

### 3.1. Proponowany podział

| Moduł / warstwa | Odpowiedzialność | Czego nie powinien robić |
|---|---|---|
| `punisherx-api` | Publiczne modele, kontrakty odczytu i kontrolowanego zapisu, zdarzenia, wyniki, informacje o możliwościach. | Ujawniać SQL, Bukkit Player, obiekt proxy, cache czy implementację silnika. |
| `punisherx-common` | Wspólne modele wewnętrzne, reguły czysto pomocnicze, wspólne identyfikatory, walidacja czasu i danych, klucze tłumaczeń, katalog funkcji. | Stać się magazynem wszystkiego, zawierać decyzje moderacyjne należące do core lub zależeć od platform. |
| `punisherx-core` | Jedyna implementacja przypadków użycia: nakładanie, cofanie, zmiana, historia, szablony, egzekwowanie reguł, uprawnienia, audyt, cache stanu i koordynacja efektów. | Rejestrować komendy konkretnej platformy, znać świat Minecraft, otwierać GUI, pisać bezpośrednio do SQL. |
| `punisherx-storage` | Jeden adapter SyntaxDB, trwałość danych, schemat, migracja, backup, transakcje, dostęp do historii i mechanizm współdzielenia stanu. | Samodzielnie decydować, czy kara jest dozwolona, lub wywoływać efekty na graczach. |
| `punisherx-bukkit` | Wspólny kod dla Paper i Spigota: funkcje świata, Jail, GUI, książki, część zdarzeń, integracje backendowe, wspólna obsługa lokalnych efektów. | Powielać reguły kar z core, zawierać bezwarunkowe odwołania do API tylko Paper. |
| `punisherx-paper` | Bootstrap Paper, natywny Brigadier, Adventure, dialogi, adaptery logowania/czatu, obsługa schedulerów Paper/Folia, pakowanie. | Utrzymywać własną kopię usług moderacyjnych lub GUI wspólnego z Bukkit. |
| `punisherx-spigot` | Bootstrap, natywne mechanizmy komend Spigot, adapter komponentów, czatu, logowania i wykonywania zadań, pakowanie. | Udawać Paper lub kopiować logikę core/Bukkit. |
| `punisherx-proxy` | Wspólna logika środowiska proxy: sesje, transfery, egzekwowanie w sieci, kontrola dostępnych funkcji, tryby full i bridge-only, delegacja do backendów. | Implementować drugą politykę kar albo zależeć od Bukkit. |
| `punisherx-velocity` | Adapter Velocity: start, komendy, zdarzenia, sesje, komunikaty i pakowanie. | Powielać usługi proxy lub core. |
| `punisherx-bungeecord` | Adapter BungeeCord: analogiczne obowiązki przy użyciu jego natywnego API. | Powielać usługi proxy lub core. |

To docelowy podział odpowiedzialności, a nie nakaz tworzenia dziesięciu pustych modułów na pierwszym commicie. Na starcie potrzebne są API, common, core oraz minimalny dostęp do danych i pierwsza platforma. Pozostałe warstwy dołączają wraz z ich funkcjami. Nie tworzymy osobnych modułów Gradle dla banów, mute, notatek, cache i każdej integracji — porządkujemy je wewnątrz odpowiednich warstw.

### 3.2. Kierunek zależności (schemat poglądowy)

```text
                      PunisherX API
                           ↑
                         Common
                           ↑
                          Core
                      ↑          ↑
                   Storage    adaptery środowisk
                              /                \
                           Bukkit              Proxy
                          /      \            /     \
                       Paper    Spigot    Velocity  BungeeCord
```

Strzałka oznacza zależność w stronę stabilniejszego kontraktu lub wspólnej logiki. `Storage` realizuje kontrakty wymagane przez core; core nie importuje jego implementacji. Adaptery platformowe składają gotowy produkt z właściwych warstw i storage. Moduł publicznego API nie zależy od common; common może używać publicznych modeli, ale nie powinien ich powielać. Gdy model jest publiczny, jego właścicielem jest API. Folia nie wymaga osobnego produktu, jeśli adapter Paper może zapewnić poprawne wykonanie i testy na obu platformach. To samo dotyczy zgodnych forków — wsparcie deklarujemy na podstawie weryfikacji, nie nazwy.

### 3.3. Interfejsy i abstrakcje — tylko tam, gdzie zmniejszają koszt utrzymania

W projekcie występują trzy różne rodzaje granic: publiczne API dla integracji, wewnętrzne kontrakty usług moderacyjnych oraz kontrakty umożliwiające wymianę platformy i magazynu danych. Nie muszą być identyczne.

Wspólne kontrakty są szczególnie potrzebne do rozpoznania gracza i jego sesji, uprawnień, czasu, trwałości danych, odczytu stanu kar, wykonywania efektów na graczach, komunikatów, synchronizacji sieciowej i cyklu życia pluginu. To naturalne punkty, w których istnieją różne implementacje lub potrzeba niezależnego testowania.

Dla poszczególnych typów kar warto użyć wspólnego kontraktu specjalizacji: każda kara posiada te same ogólne etapy decyzji, ale inne wymagania i efekty. Nie należy budować osobnego kompletnego silnika dla każdej komendy. BAN, MUTE, WARN, KICK i BANIP dzielą wspólny przebieg; Jail jest dodatkową specjalizacją backendową.

Abstrakcyjne klasy są uzasadnione, gdy rzeczywiście istnieje wspólny, stabilny przebieg działania, a implementacje różnią się tylko fragmentem. Nie wprowadzamy klasy abstrakcyjnej dla każdej klasy ani osobnych interfejsów typu `IWhatever`, jeśli nie reprezentują granicy odpowiedzialności. Preferowane są małe kontrakty i składanie usług zamiast wielopoziomowego dziedziczenia.

**Test zdrowej abstrakcji:** czy dodanie kolejnej platformy wymaga jedynie podłączenia jej możliwości, czy wymaga zmiany reguł moderacji? Jeśli druga odpowiedź jest prawdziwa bez istotnego powodu biznesowego, granica została źle zaprojektowana.

### 3.4. Wspólny przebieg operacji

Niezależnie od tego, czy administrator korzysta z komendy, GUI, dialogu, zewnętrznego API, automatyzacji ostrzeżeń czy antycheata, operacja trafia do tego samego przypadku użycia w core.

1. Rozpoznanie wykonawcy, źródła i celu operacji.
2. Sprawdzenie uprawnień, odporności, zakresu, możliwości platformy i poprawności danych.
3. Podjęcie decyzji oraz, dla operacji masowych lub ryzykownych, uzyskanie wymaganego potwierdzenia.
4. Zapis decyzji, historii, audytu i informacji potrzebnych do dalszego egzekwowania.
5. Aktualizacja wspólnego stanu kar i jego synchronizacja.
6. Wykonanie efektu na właściwej platformie (np. rozłączenie, ograniczenie czatu, teleportacja).
7. Przekazanie prawdziwego wyniku, powiadomień i zdarzeń integracyjnych.

Nie wolno potwierdzić zapisania kary, zanim zapis zakończy się powodzeniem. Nie wolno też zgłosić pełnego sukcesu teleportacji albo rozłączenia, jeśli faktycznie zapisano jedynie decyzję, a efekt czeka na wykonanie. Ponowienie operacji nie może tworzyć drugiej kary ani powtarzać nieodwracalnego efektu wobec nowej sesji.

---

## 4. Produkty i tryby działania

### 4.1. Cztery docelowe artefakty uruchomieniowe

- `PunisherX-Paper-<version>.jar` — Paper oraz zweryfikowane środowiska Folia i kompatybilne forki.
- `PunisherX-Spigot-<version>.jar` — natywny Spigot.
- `PunisherX-Velocity-<version>.jar` — pełna moderacja proxy albo tryb bridge-only.
- `PunisherX-BungeeCord-<version>.jar` — analogiczny produkt dla BungeeCord.

Dodatkowo osobny artefakt deweloperski `PunisherX-API` w repozytorium Maven. Nie jest piątym pluginem do folderu `plugins/`. Biblioteki wewnętrzne nie powinny wymagać ręcznej instalacji przez administratora.

### 4.2. Tryby wdrożenia

| Tryb | Gdzie działa PunisherX | Kto podejmuje decyzje i zapisuje kary | Co egzekwuje |
|---|---|---|---|
| Standalone backend | Jeden Paper/Folia lub Spigot | Lokalna instancja | Pełny zakres dostępny dla backendu, w tym Jail. |
| Standalone proxy | Velocity lub BungeeCord, bez PunisherX na serwerach gry | Instancja proxy | Kary możliwe w granicach proxy; bez Jail, GUI i dostępu do świata. |
| Sieć z backendami | Proxy i wybrane backendy | Jeden logiczny właściciel decyzji o karze w danym zakresie; wspólny trwały stan | Proxy egzekwuje sieciowe bany, backend egzekwuje funkcje świata i kanały, które obsługuje. |
| Bridge-only | Proxy współpracujące z pełną instalacją backendową | Backend / autorytatywna instalacja sieciowa; proxy tylko odczyt i egzekwowanie | Co najmniej BAN/BANIP w zakresie sieciowym; ewentualne rozszerzenia dopiero po uzgodnieniu kontraktu. |

Rekomendowany model sieciowy: jeden wspólny model danych i dokładnie jeden autorytatywny zapis każdej operacji. Preferowany właściciel kar sieciowych to pełne proxy, jeżeli jest wdrożone jako centralna usługa; przy trybie bridge-only pozostaje nim backend. Kary lokalne i funkcje świata mają właściciela backendowego. Wszystkie instancje używają tych samych usług core, ale nie każda ma prawo wykonywać każdą operację. Nie oznacza to konieczności uruchomienia osobnego procesu centralnego w trybie standalone.

Nie dopuszczamy sytuacji, w której proxy i backend niezależnie zapisują tę samą karę, każdy z własnym identyfikatorem. Równoległe polecenia różnych administratorów muszą być kontrolowane przez wspólny trwały stan. W sieci z wieloma proxy trzeba potwierdzić spójność między węzłami i sposób obsługi niedostępności właściciela; nie zakładamy automatycznego failover bez projektu.

### 4.3. Zakres funkcji w produktach

Legenda: **Tak** — cel migracji; **Warunkowo** — zależy od kanału, konfiguracji lub współpracującego backendu; **Nie** — nie jest funkcją samodzielnego proxy.

| Funkcja | Paper/Folia | Spigot | Samodzielne proxy |
|---|---|---|---|
| BAN, BANIP, KICK, WARN | Tak | Tak | Tak |
| MUTE | Tak | Tak | Warunkowo: kanały i komendy rzeczywiście kontrolowane przez proxy |
| Cofanie, historia, wyszukiwanie, zmiana powodu | Tak | Tak | Tak |
| Szablony, automatyczna eskalacja, znaczniki antycheata | Tak | Tak | Tak, w zakresie obsługiwanych kar |
| Notatki administracyjne i zgłoszenia tekstowe | Tak | Tak | Tak — docelowo, bez GUI świata |
| Tożsamość, obserwacje IP, relacje kont, GeoIP | Tak | Tak | Tak dla wiarygodnych dostępnych danych; bez informacji o świecie |
| Uprawnienia i ochrona danych | Tak | Tak | Tak, z adapterem platformy |
| Jail, unjail, zegar Jail, miejsce powrotu | Tak | Tak | Nie; delegacja wyłącznie w trybie sieciowym z backendem |
| Panel ekwipunku, książki, lokalizacje | Tak | Tak | Nie |
| Dialogi Paper | Tak na obsługiwanych wersjach | Nie; odpowiednik GUI/czat | Nie |
| Discord webhook i powiadomienia ogólne | Tak | Tak | Tak, bez wymogu konkretnego pluginu Bukkit |
| DiscordSRV, PlaceholderAPI, spawn EssentialsX itp. | Zgodnie z kompatybilnością | Zgodnie z kompatybilnością | Nie bez dedykowanej integracji proxy |

Mute na samym proxy **nie gwarantuje** zablokowania każdej wiadomości na backendzie, kanału innego pluginu lub Discorda. Należy określić rzeczywiście przechwytywane ścieżki i testować je na każdej platformie. Pełne egzekwowanie sieciowe może wymagać PunisherX lub zaufanego adaptera na backendach. Nie wolno reklamować funkcji szerszej niż udowodnione możliwości.

Polecenia dotyczące świata nie powinny w ogóle być rejestrowane w samodzielnym proxy. Jeżeli szablon zawiera Jail albo inny efekt niedostępny w danym środowisku, nie może zostać po cichu pominięty. Administrator otrzymuje jednoznaczną informację przed zapisaniem kary. Funkcje nieobsługiwane są jawnie raportowane również przez API.

---

## 5. Etap przygotowawczy — fundament decyzji, jeszcze bez przepisywania funkcji

**Cel:** rozpocząć 2.0 z pełnym obrazem zachowań 1.x i bez ryzyka naruszenia stabilnej gałęzi.

### P0.1. Organizacja prac

Utworzyć nową gałąź `rework/2.0` z aktualnego, zapisanego commita `main`. Zachować `main` jako linię utrzymaniową 1.x, zdolną przyjmować poprawki bezpieczeństwa i krytyczne błędy. Nie scalać połowicznie przebudowanych etapów do `main`. Dla dużych skoków używać osobnych PR-ów kierowanych do gałęzi 2.0, przeglądanych i weryfikowanych przed połączeniem.

Ustalić zasady przenoszenia poprawek 1.x: każda istotna poprawka musi zostać odnotowana w rejestrze 2.0 wraz z testem i statusem. Nie wykonywać bezrefleksyjnych merge'ów zmieniających całe drzewa kopii źródeł.

### P0.2. Inwentaryzacja i katalog zachowań

Zbudować jeden katalog funkcji: komendy, aliasy, uprawnienia, kary, flagi, szablony, GUI, raporty, notatki, antycheat, integracje, konfiguracje, języki, identyfikacja, migracje tożsamości, ograniczenia IP, zachowania Jail, backup, reload, sieć, API i metryki. Każda pozycja musi wskazywać Paper, Spigot, bridge, istniejące testy, różnice i docelową decyzję (zachować, poprawić, przenieść, świadomie wycofać).

Nie zakładać, że Paper jest wzorcem wszystkich zachowań. Sprawdzić 98 różniących się par Kotlin oraz wyjątkowe pliki platformowe. Odróżnić różnicę techniczną od różnicy funkcjonalnej i od błędu. Porównać zasoby językowe, katalog uprawnień i konfiguracje, szczególnie klucze o odmiennej semantyce. Spisać ograniczenia Proxy Bridge i jego zależność od schematu 1.x.

### P0.3. Utrwalenie stanu wyjściowego

Wykonać bazowe testy obu edycji i bridge, zachować wyniki oraz zanonimizowane próbki konfiguracji i baz. Osobno sprawdzić SQL, historię, aktywne kary, tożsamości offline/premium/trusted-proxy, szablony, oznaczenia, notatki, raporty i stan Jail. Udokumentować znane błędy, aby nie uznać ich później za regresję ani nie kopiować ich jako wymaganego zachowania.

Zmierzyć czasy obsługi operacji, koszt czatu i logowania, obciążenie bazy, pamięć i czas startu na powtarzalnym scenariuszu. Nie przyjmować losowych celów wydajnościowych bez pomiarów. Uzgodnić minimalny poziom wydajności i dopuszczalny margines regresji po uzyskaniu danych bazowych.

### P0.4. Zamrożenie zakresu i decyzji biznesowych

Potwierdzić cztery docelowe produkty, macierz wersji, zasady właściciela operacji w sieci, kompatybilność API i komend, sposób przenoszenia danych, minimalny zakres proxy oraz zasady fail-open/fail-closed. Rozstrzygnąć także kwestie IP, retencji, prywatności i zaufania między usługami. Rozbieżności między aktualnym zachowaniem a starym planem 2.0 muszą zostać zapisane jako decyzje, nie pozostawione przypadkowi.

W zakresie Java utrzymać co najmniej obecny cel zgodności edycji serwerowych (Java 21; odrębnie wymagania danego silnika gry), a dla Velocity 4 uwzględnić obecną deklarację Java 25. BungeeCord według obecnego bridge wymaga Java 21+. Wspólne moduły nie mogą wymusić Java 25 na artefakcie mającym działać na Java 21. Szczegółowa macierz musi zostać potwierdzona testami.

**Warunek zakończenia P0:** zapisany punkt odniesienia, rejestr funkcji i decyzji, bazowe testy, znane ograniczenia, plan danych i uzgodniona macierz platform. Nie rozpoczynać masowej ekstrakcji bez katalogu zachowań. Gałąź 1.x pozostaje nietknięta.

---

## 6. Duże skoki etapowe realizacji

Każdy skok kończy się działającym, mierzalnym przyrostem, a nie tylko deklaracją ukończenia prac. Testy powstają wraz z funkcją, a nie dopiero na końcu. Nazwy etapów nie oznaczają zobowiązania do dat wydania.

### Skok I — nowy szkielet projektu i kontrakty

**Cel:** uruchomić fundament pozwalający rozwijać jeden produkt bez zależności od konkretnego silnika Minecraft.

**Zakres:** utworzenie rzeczywistych modułów API, common i core, minimalnego adaptera danych oraz pierwszego punktu uruchomienia Paper. Wprowadzenie jednolitej wersji produktu, wspólnych reguł budowania, katalogu funkcji, kluczy komunikatów, podstawowych pojęć kary, celu, wykonawcy, zakresu, czasu i wyniku operacji. Zaprojektowanie granicy API publicznego i wewnętrznych usług oraz portów platformowych. Sprawdzić Kotlin/Java, cykl startu i zamknięcia, ładowanie bibliotek i poprawne uruchomienie na minimalnej wspieranej Javie.

W tym etapie nie należy przenosić całego `DatabaseHandler` ani kopiować istniejącego pluginu do core. Wspólna warstwa ma od początku być niezależna od Bukkit i proxy. Stary kod może służyć jako punkt odniesienia lub izolowane źródło zachowań; nie może stać się drugą aktywną implementacją nowej usługi.

Włączyć prosty automat kontroli granic, aby przypadkowe odwołanie do Paper, Bukkit, BungeeCord lub Velocity nie przedostało się do API/common/core. CI dla gałęzi rework ma budować i testować faktycznie istniejące moduły, bez publikowania niekompletnego produktu jako stabilnego.

**Kryterium odbioru:** wspólne moduły budują i testują się bez środowiska Minecraft, minimalny Paper uruchamia się i zamyka, API nie ujawnia klas platformowych, a niezależny test może wywołać usługę core. Brak deklarowania gotowości do produkcji.

### Skok II — wspólny silnik kar, tożsamość i trwałość danych

**Cel:** stworzyć pierwszą rzeczywistą, kompletną ścieżkę nakładania kary od decyzji do egzekwowania, zanim przeniesione zostaną wszystkie funkcje.

**Zakres:** zacząć od BAN jako pionowego przekroju: identyfikacja, uprawnienia, decyzja, trwały zapis, historia, cache, wygaśnięcie, odczyt przez API i faktyczne rozłączenie/odmowa wejścia w Paper. Ten przekrój ma zweryfikować, czy zaprojektowane granice rzeczywiście działają. Następnie na tej samej podstawie dodać WARN, MUTE, KICK, BANIP oraz cofanie i zmianę powodu.

Wypracować jeden model tożsamości i zakresu kar. Nick nie jest trwałym identyfikatorem, a UUID z różnych domen zaufania nie można bezwarunkowo traktować jako tego samego konta. Zachować koncepcję realm i autorytetu tożsamości; obsłużyć nieznany oraz niejednoznaczny cel, zmiany nicku, migracje kont i adresy IPv4/IPv6. Dla BANIP zachować możliwość wskazania IP, UUID lub nicku zgodnie z ostatecznym kontraktem. Rozszerzenie kary na powiązane konta powinno być jawne, ograniczone i potwierdzane; współdzielony adres nie jest dowodem tożsamości.

Zbudować jeden magazyn danych przez SyntaxDB: trwały stan kar, historię, operacje, identyfikację i audyt. Oddzielić wynik decyzji od wyniku efektu. Zabezpieczyć równoległe operacje, wielokrotne żądania, restart i awarię po zapisaniu decyzji. KICK dotyczy konkretnej sesji, a nie przyszłego połączenia. Wygaśnięcie i cofanie kar nie mogą zdejmować innych aktywnych ograniczeń tego samego typu.

Przebudować cache tak, aby szybki odczyt stanu nie wymagał kosztownego zapytania do SQL przy każdej wiadomości lub ruchu. Baza pozostaje trwałym autorytetem; cache nie może stać się drugim niezależnym źródłem prawdy. Lokalny stan Jail zostanie wydzielony osobno. Na tym etapie powstaje również bezpieczny mechanizm dostępu do aktywnego stanu dla logowania i jego kontrolowanej aktualizacji.

**Kryterium odbioru:** wszystkie podstawowe typy kar poza Jail działają przez jedną usługę w Paper; testy obejmują historię, restart, czas, cofanie, błędy bazy, równoległość i ponowienia. Żadna funkcja nie wymaga obecności klas Bukkit w core. Działający prototyp BAN ma być odebrany przed masowym dodawaniem pozostałych typów.

### Skok III — pełna wspólna moderacja i API

**Cel:** doprowadzić wspólne funkcje do poziomu gotowego do użycia przez różne interfejsy i platformy.

**Zakres:** przenieść szablony `/punish`, automatyczną eskalację ostrzeżeń, undo szablonu, flagi `--silent`, `--force`, `--mark`, znaczniki antycheata i blokadę wadliwych checków, zapytania `/check`, `/history`, `/banlist`, `/clearall`, notatki i zgłoszenia. Zasady uprawnień i dostępności danych muszą być wspólne dla komend, API i przyszłego GUI. Zachować automatyczne akcje konfigurowane przez administratora, ale nie uzależniać podstawowych operacji wewnętrznych od wywoływania własnych komend jako tekstu.

Ustalić ostateczną, udokumentowaną składnię komend i zachowanie opcji. Na Paper wykorzystać pełne drzewo Brigadier zgodnie z poprzednim planem; na Spigocie i proxy stosować najlepsze natywne mechanizmy platformy, ze wspólnymi regułami walidacji i semantyką. Nie wymuszać identycznej technologii rejestracji. Zmiany składni wymagające innego cytowania powodów lub nazw flag muszą być jawne i opisane w migracji, nie wprowadzane przy okazji.

Rozbudować API jako produkt dla integratorów. Odczyt i kontrolowane nakładanie/cofanie kar, zapytania o status i historię, zdarzenia po faktycznej zmianie, możliwości platformy, wyniki i błędy muszą mieć stabilne kontrakty. API zewnętrzne ma udostępniać wyłącznie operacje wspierane publicznie, nie całą powierzchnię wewnętrznego core. Zapis wymaga kontekstu wykonawcy i zaufania integracji; nie jest obejściem polityki uprawnień. Zaufany kod działający w tym samym JVM nie stanowi jednak silnie izolowanego sandboxa — należy to opisać uczciwie.

Rozważyć cienki adapter starego API odczytowego dla popularnych integracji, o ile nie powoduje utrzymywania starego silnika. Nie obiecywać pełnej zgodności binarnej bez testów. REST API nie jest konieczne do zakończenia migracji; ewentualne udostępnienie zdalne jest późniejszą, odrębną decyzją dotyczącą uwierzytelniania, autoryzacji i ochrony danych.

**Kryterium odbioru:** podstawowa moderacja, historia, szablony, cofanie, notatki i raporty działają bez GUI przez wspólne usługi, publiczny artefakt API pozwala stworzyć testową integrację w Kotlin i Java, a komenda i API zwracają równoważne wyniki dla tego samego uprawnionego żądania. API przed wydaniem stabilnym pozostaje oznaczone jako przedpremierowe.

### Skok IV — Bukkit, pełny Paper/Folia i przeniesienie Spigota

**Cel:** usunąć duplikację funkcji backendowych bez utraty natywnych zalet Paper i pełnego wsparcia Spigota.

**Zakres:** wydzielić `punisherx-bukkit` jako miejsce wspólnego GUI, książek, funkcji świata, lokalnych integracji i obsługi efektów na serwerach gry. Przenieść Jail, unjail, ustawienia miejsc, teleportację, zegar i zachowanie przy wejściu, wyjściu, restarcie i końcu kary. Core rozumie istnienie i stan kary Jail, ale operacje świata i zasady przechowywania lokalizacji powrotu należą do warstwy backendowej; model trwały nie zawiera obiektów Bukkit.

Przenieść GUI panelu, historii, list graczy, przeglądarki kar, raportów, konfiguracji i presetów, tak aby każda operacja modyfikująca stan korzystała z tego samego core. Zachować użyteczne GUI Paper i Spigot, zamiast przebudowywać wygląd bez związku z migracją. Natywne dialogi Paper mają wykorzystywać te same przypadki użycia co GUI, ale ich implementacja zostaje w adapterze Paper. Starsze Paper i Spigot otrzymują istniejące odpowiedniki GUI/czat.

Ujednolicić konfiguracje, języki, komunikaty, uprawnienia i integracje backendowe. MessageHandler oraz SyntaxCore stosować w odpowiednich adapterach, nie jako sposób przemycenia zależności platformowej do core. Sprawdzić DiscordSRV, webhooki, PlaceholderAPI, FastStats i inne deklarowane integracje również przy ich braku. Zachować poprawne zachowanie MiniMessage, a na Spigocie jego bezpieczny odpowiednik.

Dołączyć Spigota najpierw przez pionowy przekrój BAN i odczyt historii, następnie pozostałe funkcje wspólne, a na końcu elementy specyficzne dla Spigota. Nie portować 2.0 z Paper klasę po klasie. Testować Paper/Folia i Spigot od momentu, gdy ich pierwszy przekrój działa. Dla Folii sprawdzić scheduler i poprawność operacji świata przy wielu regionach; samo oznaczenie kompatybilności nie wystarcza.

**Kryterium odbioru:** pełna lista funkcji backendowych z P0 jest odhaczona dla obu platform albo ma zaakceptowany wyjątek; komendy, GUI i API nie implementują własnych reguł kar. Każdy artefakt uruchamia się na deklarowanych środowiskach i po restarcie zachowuje stan, w tym Jail. Żadna kopia starych usług nie pozostaje aktywną ścieżką wykonania.

### Skok V — pełne PunisherX na proxy

**Cel:** udostępnić równorzędną edycję moderacyjną działającą bez instalacji PunisherX na backendzie.

**Zakres:** zbudować wspólną warstwę `punisherx-proxy`, a następnie adapter Velocity. Wykorzystać doświadczenia obecnego bridge dotyczące wiarygodnego rozpoznawania adresu klienta, sprawdzania banów na wejściu i transferze oraz kontroli połączonych sesji. Zamiast rozbudowywać niezależną bazę bridge dołączyć istniejący core, storage i API. Wdrożyć BAN, BANIP, WARN, KICK, historię, odwołania, szablony, notatki i raporty tekstowe oraz MUTE w udowodnionym zakresie. Uwzględnić zarządzanie i uprawnienia konsoli oraz graczy.

Samodzielne proxy musi mieć własną konfigurację, możliwość inicjalizacji i utrzymania magazynu, rozpoznawanie celów, komunikaty i rejestrację API. Nie może odwoływać się do plików konfiguracyjnych backendu, zakładać dostępności Bukkit ani uruchamiać funkcji Jail. Wyraźnie odróżnić pełny tryb zapisu od bridge-only.

Po potwierdzeniu Velocity dodać BungeeCord jako adapter tej samej warstwy proxy. Zasady kar nie ulegają zmianie wraz z dodaniem BungeeCord. Wykorzystać kontrakty testowe obu starych bridge jako przypadki regresji, nie przenosić mechanizmów bez weryfikacji. Pierwsze prace nad pionowym przekrojem proxy można wykonać już po skoku II, aby wcześnie wykryć przeciek zależności backendowych; pełny odbiór proxy pozostaje w tym skoku.

**Kryterium odbioru:** na osobnej instancji Velocity i BungeeCord bez PunisherX na backendzie można nałożyć, sprawdzić, cofnąć i egzekwować obsługiwane kary; dane przetrwają restart; nieobsługiwane funkcje są jawnie niedostępne. Pluginy proxy nie zawierają zależności uruchomieniowej od Bukkit. Zakres mute jest udokumentowany i przetestowany.

### Skok VI — integracja sieciowa i zastąpienie starych mostów

**Cel:** połączyć pełne produkty w spójny system bez podwójnych decyzji i bez zagrożenia wynikającego z niezaufanych komunikatów.

**Zakres:** ujednolicić sposób przekazywania operacji między proxy i backendem, aktualizacji stanu oraz egzekwowania kar lokalnych i sieciowych. Zdefiniować identyfikatory serwerów, realm, właścicieli decyzji i reguły autoryzacji. Rozróżnić trwałą decyzję, przyjęcie przez docelowy węzeł i wykonanie efektu. W sieci z różnymi platformami nie może powstawać niezależna historia tej samej kary.

Oprzeć współdzielenie stanu na trwałych danych i mechanizmie uzgadniania stanu po restarcie, rozłączeniu, utracie komunikatu lub opóźnieniu. Szybkie powiadomienia mogą przyspieszać egzekwowanie, ale nie być jedyną gwarancją. Nie zakładać obecności gracza potrzebnego do transportu wiadomości. Wszelkie polecenia pochodzące z komunikacji sieciowej muszą pochodzić z uwierzytelnionych, uprawnionych instancji; wiadomości od klienta nie mogą inicjować kar ani zmian konfiguracji. Nie przywracać starego mechanizmu bridge tylko po to, aby szybciej osiągnąć kompatybilność.

Ustalić procedurę niedostępności bazy i sieci: brak zapisu nie oznacza sukcesu, brak cache nie jest dowodem braku bana. Wybór polityki logowania przy awarii (odmowa, kontrolowana degradacja) powinien być świadomy, widoczny i testowany. Kary już potwierdzone nie mogą przestać działać tylko z powodu utraty chwilowego kanału powiadomień. Nie obiecywać natychmiastowej spójności wszystkich instancji przy pełnym rozłączeniu.

Wdrożyć tryb bridge-only z ograniczonym kontem odczytowym. Ustalić kompatybilność schematu 1.x/2.0; obecny bridge jest sprzężony z tabelą `punishments`, więc nawet zmiana kolumn może go złamać. Nie zezwalać na niepotwierdzone mieszanie wersji. Na etapie przejściowym stary bridge pozostaje dostępny dla 1.x; po przejściu na 2.0 użytkownik otrzymuje jeden z nowych artefaktów lub jawnie wersjonowany kompatybilny bridge. Dopiero po potwierdzeniu adopcji archiwizować stare repozytorium lub ograniczyć je do dystrybucji legacy.

**Kryterium odbioru:** testowa sieć mieszana Paper/Spigot + Velocity, a oddzielnie BungeeCord, udowadnia poprawność BAN/BANIP, lokalnych i sieciowych zakresów, MUTE w deklarowanym zakresie oraz delegacji Jail. Symulacje utraty bazy, restartu, opóźnień i duplikatów nie powodują podwójnych kar, niezaufanych operacji ani fałszywych sukcesów. Stary bridge nie jest wymagany do działania pełnego PunisherX 2.0.

### Skok VII — migracja użytkowników, stabilizacja i wydanie 2.0

**Cel:** zmienić architekturę bez zmuszania użytkowników do utraty historii i bez niekontrolowanego ryzyka dla serwerów produkcyjnych.

**Zakres:** dopracować odrębny proces aktualizacji z 1.x: sprawdzenie wersji źródłowej, kopia zapasowa, próbna migracja, raport zgodności, import do kopii/nowego magazynu, porównanie danych i kontrolowane przełączenie. Nie uruchamiać destrukcyjnej konwersji automatycznie przy pierwszym starcie pluginu.

Zachować aktywne i historyczne kary, czasy i zakresy, identyfikatory oraz pochodzenie, notatki, raporty, szablony, stan eskalacji/undo, znaczniki, obserwacje IP i konfiguracje tożsamości, w tym lokalny stan Jail potrzebny do zwolnienia graczy. Jeśli format 1.x nie pozwala odzyskać którejś informacji, oznaczyć ją jako nieznaną i zgłosić to administratorowi; nie wymyślać brakujących wartości. Sprawdzić migrację dla każdego deklarowanego silnika bazy oraz konfiguracji, które rzeczywiście są obsługiwane. W szczególności obecne README wymienia SQLite, MySQL, MariaDB, PostgreSQL i SQL Server; rozszerzenia takie jak H2 powinny mieć własną decyzję, a nie zastępować istniejących silników bez zgody.

Zaplanować okno przełączenia: zatrzymać zapisy 1.x, wykonać końcową kopię, przenieść i zweryfikować dane, następnie przełączyć backendy i proxy w uzgodnionej kolejności. Zapewnić możliwość powrotu na 1.x z kopii. Jeżeli w 2.0 powstały już nowe kary, prosty rollback może je utracić; procedura musi przewidywać zatrzymanie nowych operacji i kontrolowane odtworzenie/rejestr zmian lub zaakceptowaną utratę, a nie obiecywać automatycznej zgodności wstecznej.

Przeprowadzić testy regresji, obciążenia, kompatybilności, bezpieczeństwa i migracji. Wydać dokumentację dla administratorów oraz integratorów API (PL/EN), macierz platform, zakresy proxy, listę zmian niekompatybilnych, instrukcję migracji i wycofania. Zrealizować pilotaż na nieprodukcyjnej sieci lub kopii danych; dopiero potem ograniczony pilotaż produkcyjny.

Ujednolicić CI z jednym numerem wersji, czterema produktami, wspólnymi testami kontraktów, odrębnymi smoke testami uruchomieniowymi i kontrolą zawartości JAR-ów. Aktualizować katalog produktów Build Explorer wraz z dojrzewaniem adapterów; buildy z gałęzi 2.0 mają być jawnie odseparowane od stabilnych artefaktów 1.x. DEV publikować do Build Explorer, SNAPSHOT po rozszerzonej weryfikacji także jako GitHub pre-release, wydanie stabilne dopiero po finalnym odbiorze. Zachować schemat nazewnictwa produktu, platformy, wersji i opcjonalnej rewizji.

**Kryterium odbioru:** udokumentowane przejście z reprezentatywnych instalacji 1.x i powrót z kopii, wszystkie bramki wydania zaliczone, cztery produkty i API mają zweryfikowane pakowanie i dokumentację, nie ma krytycznych regresji ani niezamkniętych problemów bezpieczeństwa. Dopiero wtedy PR gałęzi 2.0 do `main`, wydanie i przejście na utrzymanie nowej architektury.

---

## 7. Plan kontrolny i zależności etapów

| Kamień milowy | Rezultat | Warunek następnego kroku |
|---|---|---|
| P0 — przygotowanie | Inwentaryzacja i decyzje | Uzgodnione kryteria, stan bazowy |
| I — szkielet | API/common/core bez platformy | Niezależne testy, start pierwszej platformy |
| II — silnik | Wspólne podstawowe kary | Zweryfikowany pionowy BAN i pełna trwałość podstaw |
| III — moderacja | Wspólny zestaw usług i API | Brak alternatywnych ścieżek zapisu |
| IV — backend | Pełny Paper/Folia i Spigot | Parzystość funkcji lub jawne wyjątki |
| V — proxy | Velocity i BungeeCord standalone | Dowód działania bez backendowego pluginu |
| VI — sieć | Spójna moderacja rozproszona | Testy awarii, bezpieczeństwa i zakresów |
| VII — wydanie | Migracja i stabilne 2.0 | Wszystkie bramki jakości i dokumentacja |

Prace nad wspólnym GUI i pierwszym adapterem proxy mogą nakładać się czasowo, jeśli kontrakt silnika jest już stabilny. Projekt nie powinien jednak budować pełnego zestawu adapterów, zanim pierwszy pionowy przypadek użycia udowodni poprawność granic. Nie należy też czekać do końca prac nad Paper z pierwszym testem Spigota lub proxy — koszt wykrycia nieprawidłowej abstrakcji byłby wtedy najwyższy.

### Bramki jakości obowiązujące w każdym skoku

- Jedna implementacja reguł na przypadek użycia; rozbieżności platformowe mają opisany powód.
- Nowa funkcja posiada wspólny test zachowania i odrębny test adaptera tam, gdzie wymaga go platforma.
- Brak nieuzasadnionych zależności od platformy w API/common/core/storage oraz zależności od Bukkit w proxy.
- Każde potwierdzenie sukcesu odpowiada rzeczywistemu stanowi. Nie ma podwójnego zapisu, niejawnego obejścia uprawnień i wycieku danych prywatnych.
- Konfiguracje, zasoby językowe i publiczne API nie są utrzymywane w równoległych kopiach. Dopuszczalne są różnice deklaracji i zasobów niezbędne konkretnej platformie.
- Działające produkty są budowane i testowane na deklarowanym środowisku. Sama kompilacja nie jest odbiorem funkcjonalności.
- Zmiana zachowania 1.x ma wpis w katalogu migracji. Znany błąd można świadomie poprawić, nie uznając jego zachowania za wymóg zgodności.

### Minimalna macierz odbioru przed stabilnym 2.0

| Obszar | Obowiązkowe scenariusze |
|---|---|
| Platformy | Minimalna i najwyższa zadeklarowana wersja Paper i Spigot; istotne wersje pośrednie (np. granica dialogów 1.21.7); Folia; Velocity; BungeeCord; pozostałe forki według deklarowanego wsparcia. |
| Dane | Każdy deklarowany silnik; świeża instalacja, ponowny start, backup, migracja, uszkodzone/niekompletne dane, zachowanie danych 1.x. |
| Reguły | Wszystkie typy i cofnięcia, czas, nakładające się kary, uprawnienia, immunity, zakresy, flagi, masowe operacje, szablony, mark i undo. |
| Tożsamość | Premium/offline/trusted-proxy, zmiana nicku, nieznany/niejednoznaczny cel, IPv4/IPv6, migracja konta, prawidłowy adres za proxy. |
| Sieć | Standalone obu rodzin, bridge-only, mieszane backendy, wiele węzłów, transfer gracza, restart, utrata i powtórzenie powiadomień, awaria DB. |
| API | Kotlin/Java, publiczne odczyty i kontrolowany zapis, brak funkcji na platformie, błędy, wersjonowanie, zdarzenia, integracja nieobecna lub niezgodna. |
| Bezpieczeństwo | Brak eskalacji uprawnień przez GUI/API/sieć, niezaufane wiadomości klienta, ochrona IP/notatek, ograniczenia operacji zbiorczych, dane traktowane jako tekst w komunikatach. |
| Wydajność | Porównywalny scenariusz z P0, koszt czatu/logowania, obciążenie SQL, pamięć, wygasanie kar, poprawne zamknięcie i brak wycieków zadań. |

---

## 8. Największe ryzyka i sposób ich ograniczenia

| Ryzyko | Waga | Działanie zapobiegawcze |
|---|---|---|
| Nowy core staje się kopią Paper, a Spigot nadal wymaga portowania. | Krytyczna | Granice zależności i wczesny test Spigota oraz proxy. |
| Common staje się wielkim katalogiem przypadkowych klas. | Wysoka | Własność każdej funkcji, kryterium przeniesienia i mała liczba warstw. |
| Utrata danych lub niepoprawne zwolnienie gracza z Jail. | Krytyczna | Jawna migracja, kopie, porównanie danych, testy czasu, stanu świata i rollback. |
| Odtworzenie podatności w komunikacji proxy. | Krytyczna | Brak autoryzacji klienta, sprawdzanie tożsamości węzłów, testy złośliwych komunikatów. |
| MUTE działa inaczej, niż oczekuje administrator. | Wysoka | Katalog możliwości i testy przechwytywanych kanałów; brak obietnicy pełnego proxy-only mute. |
| Podwójne kary i eskalacja przez współbieżne instancje. | Krytyczna | Jedna autorytatywna decyzja, kontrola równoległości i ponowień, testy awarii. |
| Wspólne biblioteki powodują konflikty Kotlin/Adventure/SyntaxDB lub klas publicznego API. | Wysoka | Spójne reguły ładowania, pojedyncza tożsamość klas API, testy realnego uruchomienia i zewnętrznej integracji. |
| Przepisanie całego produktu bez dostarczenia działającego przyrostu. | Wysoka | Pionowy BAN, bramki etapów, małe PR-y w ramach dużych skoków. |
| 2.0 odchodzi w niekontrolowane rozszerzenia. | Wysoka | Zakres P0; REST, nowe silniki baz, dodatkowe platformy i nowe systemy GUI tylko jako osobne decyzje po stabilizacji. |
| Gałąź 1.x i 2.0 rozjeżdżają się przez długie utrzymanie. | Wysoka | Rejestr krytycznych poprawek, testy regresji, ograniczone utrzymanie 1.x po migracji. |

---

## 9. Trzy rundy krytycznej weryfikacji decyzji

Poniższe rundy stanowią świadomą analizę alternatyw i ich konsekwencji, a nie trzy niezależne audyty wykonane przez różne osoby. Ocena opiera się na odczytanych źródłach i ma zostać zweryfikowana testami przy realizacji.

### Runda 1 — czy podział rzeczywiście usuwa duplikację?

| Rozważana decyzja | Zarzut / alternatywa | Ostateczny wniosek |
|---|---|---|
| Jeden uniwersalny JAR | Łatwiejsza dystrybucja, ale konflikt wymagań Java, bootstrapu i bibliotek; zbędne zależności na proxy. | Jeden projekt, odrębne artefakty. |
| Tylko common + core + istniejące Paper/Spigot | Wydzielenie logiki kar pozostawiłoby dwie kopie GUI, Jail i integracji Bukkit. | Dodać wspólną warstwę Bukkit. |
| Moduły dla każdej funkcji i każdego kontraktu | Teoretycznie lepsza izolacja, ale wzrost kosztu budowania, testowania i utrzymywania granic. | Kilka znaczących warstw; mniejsze podziały jako pakiety wewnętrzne. |
| Paper jako uniwersalny wzorzec | Szybki start, ale 98 różniących się par Kotlin i funkcje bez odpowiedników wskazują ryzyko regresji. | P0 porównuje zachowania, Paper jest pierwszym hostem, nie definicją całego produktu. |

Wynik: common i core są konieczne, lecz niewystarczające bez wspólnej warstwy Bukkit i proxy. To najważniejsza korekta prostej ekstrakcji kodu.

### Runda 2 — czy projekt działa bez Paper i nie niszczy istniejącego produktu?

| Rozważana decyzja | Zarzut / alternatywa | Ostateczny wniosek |
|---|---|---|
| Przebudowa od zera w jednym wielkim skoku | Czysta architektura, ale długi okres bez działającej wersji i późne wykrywanie wad. | Nowy fundament na osobnej gałęzi, pionowy BAN, następnie migracja rodzin funkcji. |
| Rozbudowa starego Proxy Bridge o nowe kary | Szybki efekt, lecz nowa kopia logiki i dodatkowa zależność od schematu. | Pełne adaptery proxy w głównym projekcie, stary bridge wyłącznie przejściowo. |
| Jednoczesne wykonanie tej samej kary na proxy i backendzie | Prosty odczyt lokalny, ale ryzyko podwójnych zapisów i sprzecznych decyzji. | Jedna logiczna decyzja, wiele uprawnionych efektów. |
| Wspólny API obejmujący każdy typ platformowy | Wygodne dla Bukkit, nieużyteczne dla samodzielnego proxy. | Niezależne API i jawny katalog możliwości; Jail jako funkcja backendowa. |

Wynik: najpierw sprawdzić regułę na jednym pionowym przekroju i jak najwcześniej podłączyć drugi typ środowiska. Współdzielenie rdzenia nie oznacza współdzielenia wszystkich efektów.

### Runda 3 — czy plan pozostanie opłacalny i bezpieczny za kilka lat?

| Rozważana decyzja | Zarzut / alternatywa | Ostateczny wniosek |
|---|---|---|
| Interfejs dla każdej klasy | Zbędny koszt zmian i testów; pozorna elastyczność. | Interfejsy wyłącznie przy realnej granicy, wariancie lub kontrakcie publicznym. |
| Publiczne API identyczne z wewnętrznym | Mniej modeli, lecz każde wewnętrzne przetasowanie łamie integracje. | Stabilna fasada publiczna i wewnętrzne usługi z możliwością ewolucji. |
| Zachowanie całej architektury bazy 1.x | Mniej migracji, lecz zachowuje sprzężenia i ograniczenia 1.x. | Nowy model przy obowiązkowym procesie przeniesienia danych; bez automatycznej destrukcji. |
| Testy i CI dopiero pod koniec | Szybszy początek, największy koszt napraw przy wydaniu. | Bramki w każdym skoku i wspólne kontrakty od pierwszego dnia. |
| Dodanie REST, H2, kolejnych platform i nowych GUI od razu | Atrakcyjne rozszerzenia, lecz rozmywają cel redukcji kosztu utrzymania. | Odłożyć rozszerzenia niepotrzebne do migracji i zatwierdzać je osobno. |

Wynik: docelowy projekt ma mieć niewiele stabilnych granic, a nie maksymalną liczbę abstrakcji. Przebudowa jest udana dopiero wtedy, kiedy zmniejszy koszt kolejnej poprawki i da użytkownikom realnie działające produkty.

---

## 10. Decyzje do formalnego zatwierdzenia przed rozpoczęciem implementacji

| Decyzja | Rekomendowany kierunek | Dlaczego wymaga potwierdzenia |
|---|---|---|
| Gałąź i wersja | `rework/2.0`, linia 1.x nadal utrzymywana | Nie zmieniano repozytorium; nazwę można dostosować. |
| Platformy i artefakty | Paper/Folia, Spigot, Velocity, BungeeCord | Potwierdzić minimalne wersje i kompatybilne forki. |
| Właściciel kar w sieci | Pełne proxy dla sieciowych; backend dla lokalnych i bridge-only | Wymaga zasad dla wielu węzłów i awarii. |
| Zakres MUTE proxy | Tylko rzeczywiście egzekwowane kanały; pełny tryb przez współpracę backendu | Zależy od API i konfiguracji sieci. |
| Komendy i API 1.x | Zachować semantykę; świadomie zmieniać składnię; cienka fasada odczytu, jeśli uzasadniona | Potencjalnie niekompatybilne zmiany w wydaniu major. |
| Migracja | Osobna, kontrolowana, z kopią i raportem | Zmiana wobec części założeń poprzedniego dokumentu. |
| Magazyny danych | Utrzymać deklarowane obecnie silniki, zweryfikować każdy | Nie zakładać wsparcia nowego silnika bez testów. |
| Polityka awarii | Jawna i konfigurowana w granicach bezpieczeństwa | Dostępność serwera i ryzyko obejścia bana. |
| Przyszłość starego bridge | Utrzymanie zgodności 1.x, zastąpienie nowym trybem | Nie usuwać przed zapewnieniem ścieżki użytkownikom. |
| REST i kolejne platformy | Po stabilizacji lub osobny zatwierdzony zakres | Nie wydłużać krytycznej ścieżki migracji. |

## 11. Definicja ukończenia całej przebudowy

PunisherX 2.0 nie jest ukończony, gdy z repozytorium zniknie stary katalog Spigot. Jest ukończony, gdy obie edycje backendowe i obie edycje proxy współdzielą rzeczywiste reguły moderacji, potrafią działać samodzielnie w odpowiednim zakresie i poprawnie współpracują w sieci, API jest stabilne, a użytkownicy mogą bezpiecznie przejść na nową wersję.

Końcowy audyt powinien policzyć ponownie zduplikowane pary źródeł, sprawdzić właściciela każdego przypadku użycia i przeprowadzić ćwiczenie utrzymaniowe: poprawić jedną wspólną regułę (np. wygaśnięcie mute) w jednym miejscu oraz wykazać testami, że poprawka trafia do wszystkich właściwych produktów. Drugie ćwiczenie: dodać efekt dostępny wyłącznie na backendzie bez zmiany kodu Velocity i BungeeCord. Trzecie: wywołać tę samą operację przez komendę, GUI i API, uzyskując zgodną decyzję i pojedynczy zapis.

Nie ustalam arbitralnego procentu docelowej redukcji liczby plików ani liczby wierszy — kod adapterów i testy mogą wzrosnąć, a mimo to koszt utrzymania spaść. Wymaganiem jest usunięcie powielonych **reguł biznesowych**, zasobów i współdzielonych funkcji, nie mechaniczne zmniejszenie repozytorium. Wszystkie pozostałe kopie lub celowe różnice powinny mieć uzasadnienie w katalogu architektury.

## 12. Źródła i granice analizy

Analiza została wykonana przez odczyt metadanych, drzew Git i wybranych źródeł bezpośrednio z GitHub. Odnośniki przypięto do commitów, aby plan można było odtworzyć po kolejnych zmianach w `main`.

### PunisherX

- [Drzewo źródeł — analizowany commit](https://github.com/SyntaxDevTeam/PunisherX/tree/ea0d96612cf8d1cd611dae7049eaee557575f29a)
- [settings.gradle.kts](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/settings.gradle.kts), [root build.gradle.kts](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/build.gradle.kts), [Paper build](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/build.gradle.kts), [Spigot build](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-spigot/build.gradle.kts)
- [README — funkcje i deklarowane platformy](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/README.md)
- [Poprzedni plan 2.0](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/docs/PUNISHERX-2.0-ARCHITECTURE-PL.md), [publiczne API — Wiki](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/docs/WIKI/PL/API.md)
- [BanCommand Paper](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/commands/BanCommand.kt), [BanCommand Spigot](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-spigot/src/main/kotlin/pl/syntaxdevteam/punisher/commands/BanCommand.kt)
- [DatabaseHandler](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/databases/DatabaseHandler.kt), [PunishmentCache](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/basic/PunishmentCache.kt), [PunishmentChecker](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/basic/PunishmentChecker.kt)
- [GuiPunishmentService](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/gui/GuiPunishmentService.kt), [PluginInitializer](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/loader/PluginInitializer.kt), [PlayerIdentity](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/identity/PlayerIdentity.kt)
- [PunisherXApi](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/api/PunisherXApi.kt), [PunisherXApiImpl](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/api/PunisherXApiImpl.kt), [ProxyBridgeMessenger](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/punisherx-paper/src/main/kotlin/pl/syntaxdevteam/punisher/bridge/ProxyBridgeMessenger.kt)
- [Wspólne testy serwerowe](https://github.com/SyntaxDevTeam/PunisherX/tree/ea0d96612cf8d1cd611dae7049eaee557575f29a/tests/server/kotlin), [katalog produktów CI](https://github.com/SyntaxDevTeam/PunisherX/blob/ea0d96612cf8d1cd611dae7049eaee557575f29a/tools/ci/products.json)

### PunisherX Proxy Bridge

- [Drzewo źródeł](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/tree/4e05f3fa20bc25a05d9742f97d4725b857c65c31), [README — kontrakt SQL i zakres bridge](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/blob/4e05f3fa20bc25a05d9742f97d4725b857c65c31/README.md), [settings.gradle.kts](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/blob/4e05f3fa20bc25a05d9742f97d4725b857c65c31/settings.gradle.kts)
- [Velocity BridgeDatabase](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/blob/4e05f3fa20bc25a05d9742f97d4725b857c65c31/punisherx-velocity-bridge/src/main/kotlin/pl/syntaxdevteam/punisher/bridge/velocity/BridgeDatabase.kt), [Bungee BridgeBanRepository](https://github.com/SyntaxDevTeam/PunisherX-Proxy-Bridge/blob/4e05f3fa20bc25a05d9742f97d4725b857c65c31/punisherx-bungee-bridge/src/main/kotlin/pl/syntaxdevteam/punisher/bridge/proxy/BridgeBanRepository.kt)

**Ograniczenia:** porównanie plików jest dokładne na poziomie ścieżek i SHA zawartości wskazanego drzewa, ale nie stanowi pełnego audytu każdej metody ani wszystkich różnic semantycznych. Wybrane klasy analizowano w zakresie ich struktury, zależności i operacji. Nie wykonywano kompilacji, testów runtime, benchmarków, pełnego przeglądu SyntaxDB ani migracji na rzeczywistych bazach. Nie zweryfikowano eksperymentalnej gałęzi komend jako podstawy reworku; przyjęto `main`, ponieważ reprezentuje bieżący produkt i jest gałęzią domyślną. Z tego powodu P0 zawiera te zadania jako warunki odbioru, a nie jako czynności już wykonane. Nie utworzono gałęzi, commitów ani PR-ów — zlecenie dotyczyło przygotowania dokumentu. Nazwy warstw, szczegóły trybów, zakres wersji i decyzje dotyczące migracji są propozycjami do zatwierdzenia, nie twierdzeniami o aktualnym zachowaniu 2.0.
