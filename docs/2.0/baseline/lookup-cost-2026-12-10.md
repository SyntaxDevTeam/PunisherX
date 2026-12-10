# Pomiar kosztu zapytań 1.x — wyniki surowe (2026-12-10)

Wygenerowane przez `BaselineLookupCostTest` (opis metody: [BASELINE.md §6](../BASELINE.md#6-pomiary-bazowe)). Czasy w mikrosekundach.

JVM OpenJDK 64-Bit Server VM 21.0.12.1, 8 CPU, Linux amd64

| Silnik | Wiersze `punishments` | Indeks `uuid` | Operacja | n | mediana µs | p95 µs | p99 µs | średnia µs |
|---|---:|---|---|---:|---:|---:|---:|---:|
| SQLite | 1000 | nie (1.x) | czat/komenda – gracz bez kar | 2000 | 249 | 417 | 505 | 267 |
| SQLite | 1000 | nie (1.x) | czat/komenda – gracz z aktywnym MUTE | 2000 | 264 | 400 | 487 | 281 |
| SQLite | 1000 | nie (1.x) | logowanie – gracz bez kar | 2000 | 323 | 494 | 552 | 348 |
| SQLite | 1000 | nie (1.x) | logowanie – aktywny BAN | 2000 | 321 | 542 | 623 | 362 |
| SQLite | 1000 | nie (1.x) | logowanie – aktywny BANIP | 2000 | 290 | 502 | 574 | 349 |
| SQLite | 1000 | nie (1.x) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 370 | 519 | 655 | 390 |
| SQLite | 1000 | nie (1.x) | tick strażnika, 50 graczy online | 200 | 14137 | 17160 | 23385 | 14620 |
| SQLite | 1000 | nie (1.x) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 1575 | 3157 | 4510 | 1596 |
| SQLite | 1000 | tak (próba) | czat/komenda – gracz bez kar | 2000 | 67 | 119 | 146 | 83 |
| SQLite | 1000 | tak (próba) | czat/komenda – gracz z aktywnym MUTE | 2000 | 89 | 127 | 174 | 96 |
| SQLite | 1000 | tak (próba) | logowanie – gracz bez kar | 2000 | 149 | 240 | 297 | 175 |
| SQLite | 1000 | tak (próba) | logowanie – aktywny BAN | 2000 | 148 | 234 | 280 | 166 |
| SQLite | 1000 | tak (próba) | logowanie – aktywny BANIP | 2000 | 156 | 220 | 288 | 173 |
| SQLite | 1000 | tak (próba) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 272 | 363 | 448 | 280 |
| SQLite | 1000 | tak (próba) | tick strażnika, 50 graczy online | 200 | 6935 | 9817 | 16091 | 7346 |
| SQLite | 1000 | tak (próba) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 958 | 2140 | 3638 | 994 |
| SQLite | 10000 | nie (1.x) | czat/komenda – gracz bez kar | 2000 | 734 | 956 | 1307 | 773 |
| SQLite | 10000 | nie (1.x) | czat/komenda – gracz z aktywnym MUTE | 2000 | 750 | 972 | 1253 | 789 |
| SQLite | 10000 | nie (1.x) | logowanie – gracz bez kar | 2000 | 1609 | 2067 | 2511 | 1655 |
| SQLite | 10000 | nie (1.x) | logowanie – aktywny BAN | 2000 | 1561 | 2455 | 2739 | 1676 |
| SQLite | 10000 | nie (1.x) | logowanie – aktywny BANIP | 2000 | 1520 | 2112 | 2790 | 1613 |
| SQLite | 10000 | nie (1.x) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 1244 | 1527 | 1929 | 1281 |
| SQLite | 10000 | nie (1.x) | tick strażnika, 50 graczy online | 64 | 76343 | 96703 | 100825 | 78865 |
| SQLite | 10000 | nie (1.x) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 7173 | 18876 | 26379 | 7145 |
| SQLite | 10000 | tak (próba) | czat/komenda – gracz bez kar | 2000 | 75 | 119 | 143 | 87 |
| SQLite | 10000 | tak (próba) | czat/komenda – gracz z aktywnym MUTE | 2000 | 103 | 170 | 186 | 113 |
| SQLite | 10000 | tak (próba) | logowanie – gracz bez kar | 2000 | 141 | 207 | 305 | 164 |
| SQLite | 10000 | tak (próba) | logowanie – aktywny BAN | 2000 | 154 | 243 | 285 | 175 |
| SQLite | 10000 | tak (próba) | logowanie – aktywny BANIP | 2000 | 148 | 243 | 274 | 167 |
| SQLite | 10000 | tak (próba) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 249 | 381 | 482 | 288 |
| SQLite | 10000 | tak (próba) | tick strażnika, 50 graczy online | 200 | 6645 | 8827 | 14776 | 7215 |
| SQLite | 10000 | tak (próba) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 739 | 1804 | 3038 | 770 |
| SQLite | 100000 | nie (1.x) | czat/komenda – gracz bez kar | 465 | 10104 | 13779 | 18439 | 10751 |
| SQLite | 100000 | nie (1.x) | czat/komenda – gracz z aktywnym MUTE | 457 | 10541 | 13097 | 17786 | 10941 |
| SQLite | 100000 | nie (1.x) | logowanie – gracz bez kar | 234 | 20514 | 27894 | 33380 | 21428 |
| SQLite | 100000 | nie (1.x) | logowanie – aktywny BAN | 205 | 24210 | 29651 | 35277 | 24468 |
| SQLite | 100000 | nie (1.x) | logowanie – aktywny BANIP | 235 | 20659 | 25245 | 29464 | 21321 |
| SQLite | 100000 | nie (1.x) | czat – wygasły MUTE (odczyt usuwa wiersz) | 443 | 10768 | 13398 | 15071 | 11105 |
| SQLite | 100000 | nie (1.x) | tick strażnika, 50 graczy online | 30 | 1054939 | 1169476 | 1210805 | 1071713 |
| SQLite | 100000 | nie (1.x) | czat – 8 wątków równolegle (czas wywołania) | 440 | 91134 | 159199 | 181889 | 91752 |
| SQLite | 100000 | tak (próba) | czat/komenda – gracz bez kar | 2000 | 67 | 77 | 121 | 75 |
| SQLite | 100000 | tak (próba) | czat/komenda – gracz z aktywnym MUTE | 2000 | 87 | 116 | 160 | 91 |
| SQLite | 100000 | tak (próba) | logowanie – gracz bez kar | 2000 | 125 | 200 | 253 | 146 |
| SQLite | 100000 | tak (próba) | logowanie – aktywny BAN | 2000 | 175 | 266 | 320 | 189 |
| SQLite | 100000 | tak (próba) | logowanie – aktywny BANIP | 2000 | 157 | 256 | 334 | 193 |
| SQLite | 100000 | tak (próba) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 225 | 339 | 425 | 248 |
| SQLite | 100000 | tak (próba) | tick strażnika, 50 graczy online | 200 | 7031 | 10470 | 13984 | 7600 |
| SQLite | 100000 | tak (próba) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 829 | 1857 | 3217 | 845 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | czat/komenda – gracz bez kar | 2000 | 878 | 1273 | 1452 | 941 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | czat/komenda – gracz z aktywnym MUTE | 2000 | 718 | 1116 | 1414 | 780 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | logowanie – gracz bez kar | 2000 | 1241 | 1757 | 2065 | 1303 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | logowanie – aktywny BAN | 2000 | 1245 | 1818 | 1978 | 1314 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | logowanie – aktywny BANIP | 2000 | 1208 | 1802 | 2039 | 1277 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 1027 | 1440 | 1686 | 1119 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | tick strażnika, 50 graczy online | 80 | 61554 | 71283 | 80349 | 62674 |
| MariaDB (sterownik MySQL) | 1000 | nie (1.x) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 979 | 2403 | 5888 | 1245 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | czat/komenda – gracz bez kar | 2000 | 226 | 320 | 357 | 239 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | czat/komenda – gracz z aktywnym MUTE | 2000 | 245 | 394 | 443 | 270 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | logowanie – gracz bez kar | 2000 | 398 | 526 | 627 | 411 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | logowanie – aktywny BAN | 2000 | 459 | 616 | 702 | 473 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | logowanie – aktywny BANIP | 2000 | 509 | 686 | 954 | 547 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 949 | 1167 | 1341 | 922 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | tick strażnika, 50 graczy online | 200 | 19097 | 24706 | 34662 | 20023 |
| MariaDB (sterownik MySQL) | 1000 | tak (próba) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 306 | 556 | 715 | 344 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | czat/komenda – gracz bez kar | 1202 | 3910 | 6024 | 7066 | 4162 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | czat/komenda – gracz z aktywnym MUTE | 1199 | 3928 | 5566 | 7205 | 4172 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | logowanie – gracz bez kar | 645 | 7356 | 9514 | 11592 | 7753 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | logowanie – aktywny BAN | 611 | 7761 | 10672 | 13574 | 8191 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | logowanie – aktywny BANIP | 590 | 7708 | 13083 | 14294 | 8482 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | czat – wygasły MUTE (odczyt usuwa wiersz) | 1107 | 3987 | 5494 | 7140 | 4255 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | tick strażnika, 50 graczy online | 30 | 399596 | 433931 | 434086 | 399735 |
| MariaDB (sterownik MySQL) | 10000 | nie (1.x) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 4072 | 6406 | 8086 | 4355 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | czat/komenda – gracz bez kar | 2000 | 206 | 267 | 305 | 226 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | czat/komenda – gracz z aktywnym MUTE | 2000 | 227 | 313 | 375 | 242 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | logowanie – gracz bez kar | 2000 | 414 | 497 | 595 | 431 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | logowanie – aktywny BAN | 2000 | 415 | 479 | 539 | 424 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | logowanie – aktywny BANIP | 2000 | 418 | 588 | 763 | 455 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 554 | 755 | 926 | 586 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | tick strażnika, 50 graczy online | 200 | 20531 | 24981 | 32695 | 21063 |
| MariaDB (sterownik MySQL) | 10000 | tak (próba) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 293 | 535 | 678 | 327 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | czat/komenda – gracz bez kar | 140 | 34758 | 41717 | 46275 | 35900 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | czat/komenda – gracz z aktywnym MUTE | 136 | 35986 | 42036 | 44551 | 36907 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | logowanie – gracz bez kar | 69 | 69337 | 83163 | 92494 | 72764 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | logowanie – aktywny BAN | 65 | 74747 | 95107 | 107419 | 77107 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | logowanie – aktywny BANIP | 65 | 77668 | 86437 | 94394 | 76967 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | czat – wygasły MUTE (odczyt usuwa wiersz) | 136 | 35758 | 39971 | 41355 | 36524 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | tick strażnika, 50 graczy online | 30 | 3650821 | 3910042 | 3969919 | 3682678 |
| MariaDB (sterownik MySQL) | 100000 | nie (1.x) | czat – 8 wątków równolegle (czas wywołania) | 1048 | 36488 | 53972 | 65522 | 38312 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | czat/komenda – gracz bez kar | 2000 | 198 | 268 | 310 | 208 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | czat/komenda – gracz z aktywnym MUTE | 2000 | 237 | 292 | 353 | 246 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | logowanie – gracz bez kar | 2000 | 470 | 613 | 708 | 483 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | logowanie – aktywny BAN | 2000 | 385 | 504 | 578 | 403 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | logowanie – aktywny BANIP | 2000 | 413 | 597 | 699 | 466 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | czat – wygasły MUTE (odczyt usuwa wiersz) | 2000 | 530 | 754 | 867 | 578 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | tick strażnika, 50 graczy online | 200 | 19995 | 26686 | 36984 | 21333 |
| MariaDB (sterownik MySQL) | 100000 | tak (próba) | czat – 8 wątków równolegle (czas wywołania) | 4000 | 319 | 584 | 720 | 388 |

| Pamięć IP (`playerCache.storage`) | Rekordy | Operacja | n | mediana µs | p95 µs | p99 µs | średnia µs |
|---|---:|---|---:|---:|---:|---:|---:|
| file | 1000 | wejście powracającego gracza (`handlePlayerJoin`) | 200 | 5607 | 8617 | 18264 | 6073 |
| file | 10000 | wejście powracającego gracza (`handlePlayerJoin`) | 200 | 45138 | 57905 | 70337 | 46515 |
| file | 50000 | wejście powracającego gracza (`handlePlayerJoin`) | 42 | 237140 | 262747 | 287141 | 238406 |
| database | 1000 | wejście powracającego gracza (`handlePlayerJoin`) | 200 | 8654 | 13103 | 15784 | 9113 |
| database | 10000 | wejście powracającego gracza (`handlePlayerJoin`) | 144 | 67741 | 79834 | 96479 | 69807 |
| database | 50000 | wejście powracającego gracza (`handlePlayerJoin`) | 30 | 374612 | 418982 | 430383 | 376645 |
