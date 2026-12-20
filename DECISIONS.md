# Decyzje architektoniczne

| Nr | Data | Decyzja | Powód |
|---|---|---|---|
| 1 | 2026-12-20 | Specyfikacja 01 jest nadrzędna, prototyp poglądowy | Różnią się m.in. kolorami i chwilą zapisu oceny |
| 2 | 2026-12-20 | Jeden moduł Gradle, granice wyznaczają pakiety | Projekt utrzymuje jedna osoba (G01) |
| 3 | 2026-12-20 | Ręczne przekazywanie zależności w `AppContainer` | Biblioteka DI nie jest potrzebna w tej skali |
| 4 | 2026-12-20 | Identyfikator `io.github.maershal.spanigation`, debug z sufiksem `.debug` | Stały adres dla aktualizacji; próby nie mieszają się z postępami |
| 5 | 2026-12-20 | AGP, Gradle i Kotlin zostają z szablonu Studio | Skompilowany zestaw; Kotlin 2.2.10 to domyślna wersja dla AGP 9.5 |
| 6 | 2026-12-20 | Compose BOM 2026.09.00 zamiast 2026.12.00 | Nowsze wydania wymagają SDK 37.1, zainstalowany jest 37.0 |
| 7 | 2026-12-20 | Stałe kolory zamiast kolorów z tapety | Wymaganie z rozdziału C |
| 8 | 2026-12-20 | Systemowe kopie w chmurze i transfer między urządzeniami wyłączone | Dane wychodzą tylko przez świadomy eksport (G03) |

## Biblioteki dodane w etapie 01

| Biblioteka | Po co |
|---|---|
| Compose BOM, UI, Material 3 | Ekrany i motyw |
| Activity Compose | Uruchomienie Compose w aktywności |
| Core KTX, Lifecycle Runtime | Pochodzą z szablonu; Lifecycle przyda się sesjom |
| Navigation Compose | Wymagana w etapie 01; na razie jeden ekran |
| JUnit, AndroidX Test, Espresso, Compose UI Test | Testy lokalne i na emulatorze |
