# Katalog uprawnień (`permissions.json`)

Każdy build modułu Paper zapisuje `punisherx-paper/build/catalog/permissions.json`
(zadanie Gradle `generatePermissionCatalog`, część `check`, więc także `build` i `buildAll`).
Katalog czyta generator ról na https://syntaxdevteam.pl/role-generator: administrator serwera
zaznacza, co może każda ranga, i dostaje gotowe komendy LuckPerms (grupy, rodzice, uprawnienia).
PunisherX nie zależy od generatora ani od FoundationX; katalog to tylko plik z buildu.

## Skąd się bierze

Nic nie jest zapisane dwa razy:

| Źródło | Co daje |
|--------|---------|
| `punisherx-paper/src/main/resources/paper-plugin.yml` | lista uprawnień, `default`, opis angielski |
| `punisherx-paper/src/main/catalog/permission-catalog.yml` | kategoria, opis polski, stare nazwy (`replaces`), `since`, gotowe role (szablony) |

Uprawnienia z gwiazdką (`punisherx.cmd.*`) nie trafiają do katalogu jako osobne pozycje;
generator i LuckPerms traktują je jako wildcardy.

## Co sprawdza build

`generatePermissionCatalog` przerywa build i wypisuje wszystkie problemy naraz, gdy:

- uprawnienie z `paper-plugin.yml` nie ma kategorii albo polskiego opisu;
- `permission-catalog.yml` opisuje uprawnienie, którego `paper-plugin.yml` nie deklaruje;
- **kod sprawdza węzeł `"punisherx.…"`, którego `paper-plugin.yml` nie deklaruje i który nie jest
  starą nazwą z `replaces`** – serwer nie zarejestrowałby takiego uprawnienia (brak `default`,
  opisu i podpowiedzi w LuckPerms). Wyjątki, które nie są uprawnieniami, można wpisać do
  `ignoreSourceNodes`;
- szablon roli wskazuje nieznane uprawnienie albo nieznaną rolę.

## Dodanie lub zmiana uprawnienia

1. Zadeklaruj je w `paper-plugin.yml` (i w `plugin.yml` Spigota) z `description` i `default`.
2. Dodaj wpis w `permission-catalog.yml`: `category` i `pl`; opcjonalnie `since: "<wersja>"`.
3. Zmiana nazwy: usuń starą deklarację, a przy nowej wpisz `replaces: [stara.nazwa]`.
   Generator przepisze zapisane role użytkowników i doda `lp … permission unset <stara>`.
4. Jeśli nowe uprawnienie powinien mieć któryś z gotowych szablonów (`helper`, `moderator`,
   `admin`), dopisz je tam – generator doda je też do zapisanych ról o tej nazwie (jak ConfigManager).

Lokalnie: `./gradlew :punisherx-paper:generatePermissionCatalog`.

## Publikacja

`tools/ci/pipeline.py` (pole `permission_catalog` w `tools/ci/products.json`):

- `stage` kopiuje katalog z przetestowanego buildu do `dist/punisherx-paper/permissions.json`,
  sprawdza, że jego `version` to wersja JAR-a, i zapisuje SHA-256;
- `publish` po wysłaniu JAR-a wysyła katalog na
  `POST https://syntaxdevteam.pl/api/v2/builds/ci/punisherx/permissions` (ten sam
  `BUILD_CI_TOKEN`); ponowne wysłanie tej samej wersji ją zastępuje.

Format: schema 2, opis w miniPORTAL `docs/ROLE_GENERATOR.md` (sekcja 3.1).

## Wtyczka Gradle

`build-logic/` zawiera `pl.syntaxdevteam.permission-catalog` bez kodu specyficznego dla
PunisherX. Gdy drugi plugin SyntaxDevTeam przejdzie na katalog, wtyczkę warto opublikować w
Nexusie SDT i używać przez `id(...) version ...` zamiast kopii.
