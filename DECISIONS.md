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
| 9 | 2026-12-20 | Kontrola struktury napisana ręcznie w Kotlinie, bez silnika JSON Schema w aplikacji | Działa bez sieci, daje polskie komunikaty i nie dokłada dużej zależności; zgodność ze schematem pilnuje test |
| 10 | 2026-12-20 | Własny ścisły skaner JSON przed kotlinx.serialization | Biblioteka po cichu przyjmuje powtórzone pola i część tekstu bez cudzysłowów |
| 11 | 2026-12-20 | Odczyt i kontrola spójności to dwa kroki | Baza wczytuje tylko brakujące hasła i formy, a `domain` nie zależy od Room |
| 12 | 2026-12-20 | Komunikaty o usterkach i nazwy kategorii są w Kotlinie, nie w `strings.xml` | Raport powstaje w czystej warstwie bez Androida; teksty ekranów nadal w zasobach |
| 13 | 2026-12-20 | Treść w domenie zapisywana w Unicode NFC | Ten sam tekst w innym zapisie nie tworzy pozornej zmiany |
| 14 | 2026-12-20 | Paczki wejściowe w `content/`, poza `docs/` | `docs/` to niezmieniane materiały źródłowe |
| 15 | 2026-12-20 | kotlinx.serialization 1.9.0 zamiast nowszej | Ostatnia zbudowana z Kotlinem 2.2; od 1.10 wymaga biblioteki standardowej 2.3 |
| 16 | 2026-12-20 | `regularity` opisuje całą odmianę; *escribir* jest `irregular` | Nieregularny imiesłów *escrito*; filtr nie może sugerować pełnej regularności |

## Biblioteki dodane w etapie 02

| Biblioteka | Po co |
|---|---|
| kotlinx.serialization JSON i wtyczka Kotlina | Odczyt paczek treści |
| networknt json-schema-validator (tylko testy) | Porównanie ręcznej kontroli ze schematem |

## Biblioteki dodane w etapie 01

| Biblioteka | Po co |
|---|---|
| Compose BOM, UI, Material 3 | Ekrany i motyw |
| Activity Compose | Uruchomienie Compose w aktywności |
| Core KTX, Lifecycle Runtime | Pochodzą z szablonu; Lifecycle przyda się sesjom |
| Navigation Compose | Wymagana w etapie 01; na razie jeden ekran |
| JUnit, AndroidX Test, Espresso, Compose UI Test | Testy lokalne i na emulatorze |
