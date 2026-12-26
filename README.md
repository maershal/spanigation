# Spanigation

Prywatny, natywny trener hiszpańskiego (es-ES) na Androida, z polskim interfejsem. Działa bez internetu, konta i serwera.

Wymagania: [docs/01-Wymagania.md](docs/01-Wymagania.md). Stan prac: [PROGRESS.md](PROGRESS.md).

## Zrzuty ekranu

Wersja 0.2.0 (tag `v0.2.0`), z emulatora, na przykładowych danych.

| **Dzisiaj**<br><img src="docs/Screenshots/0.2.0/01-home.png" width="240" alt="Dzisiaj"> | **Ćwicz**<br><img src="docs/Screenshots/0.2.0/02-answer.png" width="240" alt="Ćwicz"> | **Ścieżka nauki**<br><img src="docs/Screenshots/0.2.0/03-path.png" width="240" alt="Ścieżka nauki"> |
|---|---|---|
| **Quizy**<br><img src="docs/Screenshots/0.2.0/04-quizzes.png" width="240" alt="Quizy"> | **Sudoku czasowników**<br><img src="docs/Screenshots/0.2.0/05-sudoku.png" width="240" alt="Sudoku czasowników"> | **Poradnik**<br><img src="docs/Screenshots/0.2.0/06-guide.png" width="240" alt="Poradnik"> |
| **Biblioteka**<br><img src="docs/Screenshots/0.2.0/07-library.png" width="240" alt="Biblioteka"> | **Tabele czasów**<br><img src="docs/Screenshots/0.2.0/08-verb.png" width="240" alt="Tabele czasów"> | **Postępy**<br><img src="docs/Screenshots/0.2.0/09-stats.png" width="240" alt="Postępy"> |

## Uruchomienie

W Android Studio otwórz katalog `android/`, poczekaj na Gradle Sync, wybierz emulator i **Run**.

W PowerShell, z katalogu `android/`:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Ostatnie polecenie wymaga włączonego emulatora i odinstalowuje z niego wersję próbną po testach. Przy kilku urządzeniach ustaw `$env:ANDROID_SERIAL`, żeby testy nie trafiły na prywatny telefon.

APK: `android/app/build/outputs/apk/debug/app-debug.apk`. Raport lint: `android/app/build/reports/lint-results-debug.html`.

## Paczki treści

[content/](content/) zawiera talię startową, Walencję, 550 czasowników w dziesięciu czasach i trybach (`czasowniki-*.json`), ich miejsca w rankingu (`miejsca-w-rankingu-1-35.json`, reszta w samych paczkach) oraz zdania `granada-01.json`, `zdania-*.json`, `grammar-quiz-01.json` i przykłady `przyklady-*.json` w formacie [paczka-v1](docs/paczka-v1.schema.json). Talia startowa, wszystkie 550 czasowników, miejsca w rankingu, Granada, `zdania-*.json`, `grammar-quiz-01.json` i `przyklady-*.json` są zatwierdzone i wbudowane w aplikację: wczytuje je nowa instalacja, a starsza dostaje brakujące jako propozycje w imporcie. Walencja czeka na zatwierdzenie. Skróty wbudowanych paczek są w [BundledLibrary.kt](android/app/src/main/java/io/github/maershal/spanigation/domain/library/BundledLibrary.kt) i podlegają tej samej zasadzie co talia startowa. Po zmianie treści uruchom agenta Claude Code [spanish-checker](.claude/agents/spanish-checker.md). Zgoda na talię startową dotyczy jednego wydania, rozpoznawanego po skrócie w [StarterDeck.kt](android/app/src/main/java/io/github/maershal/spanigation/domain/library/StarterDeck.kt). Po zmianie pliku test nie przechodzi, a wersja codzienna nie wczyta talii, dopóki właściciel nie zatwierdzi nowego wydania; nie podmieniaj skrótu wcześniej. Testy lokalne czytają te pliki oraz [Madryt](docs/madryt-demo.json).

Przewodniki gramatyczne są w [content/grammar/](content/grammar/) w formacie `grammar-v1`, osobnym od paczek. Aplikacja pokazuje je jako szkice, dopóki ich skrótów nie ma w `APPROVED_GUIDES` w [Grammar.kt](android/app/src/main/java/io/github/maershal/spanigation/domain/grammar/Grammar.kt).

Talię startową kopiuje do APK zadanie Gradle, więc poprawiaj tylko plik w `content/`.

Szkice, których aplikacja nie czyta, są w [drafts/](drafts/README.md).

Nowe czasowniki przygotowuje osobne [narzędzie do treści](tools/content-factory/README.md) w Pythonie.

## Baza danych

Schematy Room leżą w [android/app/schemas](android/app/schemas) i są częścią repozytorium. Przy zmianie encji podnieś `VERSION`, dodaj migrację i test; zasady są w [SpanigationDatabase.kt](android/app/src/main/java/io/github/maershal/spanigation/data/db/SpanigationDatabase.kt). Nie edytuj zapisanych schematów.

## Warianty

| Wariant | Identyfikator | Do czego |
|---|---|---|
| debug | `io.github.maershal.spanigation.debug` | Próby; ma osobne dane |
| release | `io.github.maershal.spanigation` | Codzienna nauka; podpisana stałym kluczem właściciela |

### Podpisanie wersji release

Klucz i hasło leżą na komputerze właściciela, poza repozytorium: `spanigation-release.p12` i `haslo.txt`. Nigdy ich nie commituj. Gradle nie zna klucza, więc buduje plik bez podpisu. W PowerShell, z katalogu `android/`, po ustawieniu `$klucz` na katalog z kluczem:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleRelease
$apk = 'app\build\outputs\apk\release'
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" sign --ks "$klucz\spanigation-release.p12" --ks-key-alias spanigation --ks-pass "file:$klucz\haslo.txt" --out "$apk\app-release.apk" "$apk\app-release-unsigned.apk"
```

Android przyjmie aktualizację tylko z tym samym kluczem. SHA-256 certyfikatu zaczyna się od `f79d27fc` i kończy na `151c746d`; pokazuje go `apksigner verify --print-certs`. Danych wersji release nie da się skopiować przez `run-as`.

## Wersje narzędzi

| Element | Wersja |
|---|---|
| Android Studio | 2026.2.3 Patch 1 |
| JDK | 25 (JBR z Android Studio) |
| Gradle / AGP | 9.6.0 / 9.5.3 |
| Kotlin i wtyczka Compose | 2.2.10 (Kotlin wbudowany w AGP) |
| KSP / Room | 2.3.16 / 2.8.5 |
| compileSdk / targetSdk / minSdk | 37.0 / 37 / 26 |

Wersje bibliotek: [libs.versions.toml](android/gradle/libs.versions.toml). Uzasadnienia: [DECISIONS.md](DECISIONS.md).
