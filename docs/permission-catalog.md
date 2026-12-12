# Katalog uprawnień (`permissions.json`)

Każdy build modułu Paper lub Spigot zapisuje `build/catalog/permissions.json` w katalogu tego modułu
(zadanie Gradle `generatePermissionCatalog`, część `check`, więc także `build` i `buildAll`).
Katalog czyta generator ról na https://syntaxdevteam.pl/role-generator: administrator serwera
zaznacza, co może każda ranga, i dostaje gotowe komendy LuckPerms (grupy, rodzice, uprawnienia).
PunisherX nie zależy od generatora ani od FoundationX; katalog to tylko plik z buildu.

## Skąd się bierze

Jedyne źródło uprawnień to deskryptory pluginu; nic nie jest zapisane dwa razy:

| Źródło | Co daje |
|--------|---------|
| `punisherx-paper/src/main/resources/paper-plugin.yml` i `punisherx-spigot/src/main/resources/plugin.yml` | lista **wszystkich** uprawnień z `description` i `default` (także tych, które opisuje PermissionChecker, i każdego węzła wzorca); oba pliki muszą deklarować to samo |
| `punisherx-paper/src/main/catalog/permission-catalog.yml` | kategoria, opis polski, stare nazwy (`replaces`), `since`, gotowe role (szablony), wzorce (`patterns`) |

Wzorzec `punisherx.max.<type>.<time>` (limit czasu kar) kod składa w locie, ale jego konkretne
węzły (`punisherx.max.ban.7d`…) też są zadeklarowane w deskryptorach – z `default: false`, bo
`exceedsMaxTime` czyta `effectivePermissions`, a operator dostałby limit z każdego węzła `op`.
Wzorzec w `patterns` pokrywa nazwy składane w kodzie i daje tym węzłom kategorię i opis polski;
`values` sprawdza, że każda kombinacja jest zadeklarowana.

Uprawnienia z gwiazdką (`punisherx.cmd.*`) nie trafiają do katalogu jako osobne pozycje;
generator i LuckPerms traktują je jako wildcardy.

## Role jako jedno uprawnienie (`roles.yml`)

PunisherX rejestruje każdą rolę z `plugins/PunisherX/roles.yml` jako uprawnienie
`punisherx.role.<rola>` z uprawnieniami roli jako dziećmi (SyntaxCore `RoleBundles`, jak w
FoundationX). Ranga dostaje cały zestaw jedną komendą:

```
lp group moderator permission set punisherx.role.moderator true
```

Jeśli przy starcie brakuje pliku, PunisherX kopiuje domyślny `roles.yml` z JAR-a. Oba moduły
generują go z tych samych szablonów w `permission-catalog.yml` także przy samodzielnym buildzie.
`/punisherx reload` czyta plik ponownie. Format (`include`,
`węzeł`, `-węzeł`, `punisherx.cmd.*`, `@defaults`) jest ten sam co w generatorze ról na
SyntaxDevTeam.pl, który przy tym katalogu daje gotowy `roles.yml` do pobrania.

## Co sprawdza build

`generatePermissionCatalog` przerywa build i wypisuje wszystkie problemy naraz, gdy:

- `paper-plugin.yml` i `plugin.yml` Spigota deklarują różne uprawnienia albo różne `default`;
- uprawnienie w którymś deskryptorze nie ma `description`;
- kombinacja `values` wzorca nie jest zadeklarowana w deskryptorze;
- uprawnienie z `paper-plugin.yml` nie ma kategorii albo polskiego opisu (własnego wpisu ani pasującego wzorca);
- `permission-catalog.yml` opisuje uprawnienie, którego `paper-plugin.yml` nie deklaruje;
- **kod sprawdza węzeł `"punisherx.…"`, którego `paper-plugin.yml` nie deklaruje i który nie jest
  starą nazwą z `replaces`** – serwer nie zarejestrowałby takiego uprawnienia (brak `default`,
  opisu i podpowiedzi w LuckPerms). Wyjątki, które nie są uprawnieniami, można wpisać do
  `ignoreSourceNodes`;
- kod składa węzeł w locie (`"punisherx.max.$type"`, `"punisherx.x." + y`), a żaden wzorzec
  z `patterns` go nie opisuje;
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

`pl.syntaxdevteam.permission-catalog` jest wspólna dla pluginów SyntaxDevTeam: repozytorium
SyntaxDevTeam/sdt-gradle-plugins, publikowana w Nexusie SDT (`maven-releases`). Wersja w
`gradle/libs.versions.toml` (`permission-catalog`).
