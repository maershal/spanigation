# Od pustego projektu do aplikacji na telefonie

**Pierwszy cel: zobaczyć na telefonie lub emulatorze ekran z szablonu Android Studio.** Dzięki temu wiesz, że komputer potrafi zbudować i zainstalować aplikację, zanim dojdą baza danych i logika ćwiczeń. Sam szablon nie zawiera jeszcze lekcji. Klikalny prototyp pokazuje zachowanie kart, ale nie jest projektem Androida ani instalatorem.

Pracujesz na własnym komputerze, w zwykłym katalogu, **poza google3**. To instrukcja dla Android Studio i Gradle, nie dla Blaze ani firmowego środowiska. Pierwsza konfiguracja, synchronizacja i kompilacja wymagają internetu do pobrania narzędzi i bibliotek. Gotowy trener ma działać **bez sieci, serwera, konta i klucza do AI**. Do prób na własnym sprzęcie nie potrzebujesz publikacji w Google Play.

## Co przygotować i skąd pobrać

Zacznij od [wymagań sprzętowych Android Studio](https://developer.android.com/studio/install). Podane poniżej minima zależą od wydania. Jeśli oficjalna tabela dla pobranej wersji się różni, obowiązuje tabela producenta. Sprawdź również procesor i grafikę. Minimum dla samego edytora to 8 GB RAM i 8 GB wolnego miejsca, a z emulatorem odpowiednio 16 GB i 16 GB. Zostaw zapas na biblioteki i obrazy systemu. Jeśli komputer ma mało pamięci, wybierz telefon i kabel USB do przesyłania danych.

**Pobierz [Android Studio z oficjalnej strony](https://developer.android.com/studio)** w wydaniu stabilnym, nie Canary ani Preview. Wybierz pakiet dla swojego systemu:

- **Windows 10 lub nowszy, x64:** uruchom instalator `.exe` i przejdź przez kreator.
- **macOS 12 lub nowszy:** wybierz Apple Silicon albo Intel zgodnie z informacjami o Macu. Otwórz `.dmg`, przeciągnij Android Studio do Aplikacji i uruchom.
- **Linux x86-64:** sprawdź w instrukcji wymagane biblioteki dystrybucji, w tym glibc 2.31 lub nowszą. Rozpakuj `.tar.gz`, otwórz terminal w `android-studio/bin` i uruchom `./studio`.

Przy pierwszym uruchomieniu wybierz standardową konfigurację. Zapoznaj się z licencjami, zaakceptuj je, jeśli się zgadzasz, i poczekaj na zakończenie pobierania. Nie instaluj bibliotek Androida jako wtyczek edytora.

| Co | Kiedy potrzebne | Jak uzyskać i do czego służy |
|---|---|---|
| Android Studio i JDK, czyli narzędzia Javy | Konieczne w tej instrukcji | Studio zawiera JDK o nazwie JetBrains Runtime (JBR). Gradle potrzebuje Javy, choć aplikację piszesz w Kotlinie. |
| Zestaw narzędzi Android SDK: Platform, Build-Tools, Platform-Tools i Command-line Tools | Konieczny zestaw startowy | [SDK Manager](https://developer.android.com/studio/intro/update) pobiera platformę oraz narzędzia budowania i komunikacji z urządzeniem, m.in. `adb`. |
| [Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html) | Konieczny | Jest w projekcie. Skrypt `gradlew` lub `gradlew.bat` sam pobiera wskazaną wersję Gradle. Nie instaluj globalnego Gradle. |
| Emulator i obraz Androida | Testowe, zamiast telefonu | SDK Manager i Device Manager. Jeden obraz na początek wystarczy. |
| Sterownik USB producenta | Opcjonalny | Na Windows, jeśli telefon nie jest widoczny. Używaj odsyłaczy z [instrukcji podłączania telefonu](https://developer.android.com/studio/run/device). |
| Magazyn kluczy do podpisu | Dopiero przed stałą instalacją | Utworzysz go w Studio. Nie pobieraj gotowego klucza z internetu. |

## Utwórz projekt i sprawdź SDK

Jeśli masz już zaufany projekt źródłowy, wybierz **Open** i wskaż katalog zawierający `settings.gradle.kts` oraz skrypty Wrappera, nie sam podkatalog `app`. Nie twórz drugiego projektu. Jeśli zaczynasz od zera:

1. Wybierz **New Project → Phone and Tablet → [Empty Activity](https://developer.android.com/develop/ui/compose/setup)**. Nie wybieraj *Empty Views Activity*. Potrzebujesz interfejsu Jetpack Compose.
2. Wpisz nazwę, np. `Hiszpanski`, oraz wybierz lokalny katalog. Zapisz identyfikator aplikacji (`applicationId`), który odróżnia ją od innych programów na telefonie. Dla wersji używanej na co dzień zachowaj go przy wszystkich aktualizacjach.
3. Wybierz **Kotlin**, konfigurację **Kotlin DSL** i **Minimum SDK: API 26 — [Android 8.0](https://developer.android.com/about/versions/oreo/android-8.0)**. Niektóre pola szablon ustawia sam. Kliknij **Finish**.
4. W `app/build.gradle.kts` sprawdź `minSdk = 26`. Nie ustawiaj pozostałych numerów na 26. `compileSdk` określa dostępne przy kompilacji API, a `targetSdk` informuje system, dla jakiego poziomu zachowań Androida przygotowano aplikację. Zostaw stabilne wartości z szablonu.
5. W **Tools → SDK Manager** zapisz ścieżkę *Android SDK Location*. Na karcie **SDK Platforms** sprawdź platformę odpowiadającą `compileSdk`, a na **SDK Tools** pozycje z tabeli. Zainstaluj brakujące składniki przez **Apply**. Do kompilacji nie potrzebujesz osobnej platformy 26 tylko dlatego, że to minimum.
6. Poczekaj na **Gradle Sync**. Synchronizacja odczytuje konfigurację i pobiera zależności. Po zmianach wybieraj **Sync Now**.

**Przed pierwszą instalacją na własnym telefonie** rozdziel wersje próbną i codzienną. W `app/build.gradle.kts`, wewnątrz `android → buildTypes`, w bloku `getByName("debug")` ustaw `applicationIdSuffix = ".debug"`. Jeżeli bloku jeszcze nie ma, dodaj go obok `release`, nie w jego środku. [Warianty](https://developer.android.com/build/build-variants) mają wtedy różne identyfikatory i osobne dane. Zsynchronizuj projekt. Jeśli nie chcesz jeszcze edytować konfiguracji, pierwszą próbę wykonaj na emulatorze.

## Wybierz jedno urządzenie do pierwszej próby

**Telefon.** Sprawdź wersję Androida. W ustawieniach telefonu znajdź „Numer kompilacji” i stuknij go siedem razy. W [opcjach programistycznych](https://developer.android.com/studio/debug/dev-options) włącz **Debugowanie USB**. Podłącz odblokowany telefon i potwierdź połączenie tylko ze swoim komputerem. Po zakończeniu pracy możesz wyłączyć debugowanie. Nie potrzebujesz odblokowania programu rozruchowego ani roota.

**Emulator.** Wybierz **View → Tool Windows → Device Manager → + → [Create Virtual Device](https://developer.android.com/studio/run/managing-avds)**. Wskaż telefon, pobierz zalecany stabilny obraz Androida z API co najmniej 26, zgodny z procesorem komputera, i wybierz **Finish**. Uruchom urządzenie trójkątem i poczekaj na ekran główny Androida. Później przetestuj też najstarszą obsługiwaną wersję na zgodnym emulatorze lub telefonie.

Na pasku Studio wybierz konfigurację **app**, właściwe urządzenie i **[Run ▶](https://developer.android.com/studio/run)**. Gdy zobaczysz ekran szablonu, zamknij aplikację i otwórz ją ponownie z ikony. To pierwsze potwierdzenie, że działa instalacja, a nie tylko podgląd edytora.

## Zbuduj pierwszy APK i uruchom testy

**APK** to plik instalacyjny Androida. Otwórz **Terminal** w Studio w głównym katalogu projektu. Korzystaj tylko z kolumny dla swojego systemu. Wykonuj po jednym wierszu. Przy instalacji i testach urządzeniowych zostaw podłączone tylko wybrane urządzenie.

| Cel | Linux lub macOS | Windows PowerShell |
|---|---|---|
| Sprawdź Gradle i Javę | `./gradlew --version` | `.\gradlew.bat --version` |
| Zbuduj APK bez telefonu | `./gradlew :app:assembleDebug` | `.\gradlew.bat :app:assembleDebug` |
| Zainstaluj wersję próbną | `./gradlew :app:installDebug` | `.\gradlew.bat :app:installDebug` |
| Uruchom testy lokalne i analizę kodu | `./gradlew :app:testDebugUnitTest :app:lintDebug` | `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug` |
| Uruchom testy na urządzeniu | `./gradlew :app:connectedDebugAndroidTest` | `.\gradlew.bat :app:connectedDebugAndroidTest` |

Po `assembleDebug` szukaj **BUILD SUCCESSFUL** i w standardowym projekcie pliku `app/build/outputs/apk/debug/app-debug.apk`. Po `installDebug` uruchom aplikację z ikony. Przejrzyj raporty w `app/build/reports`. Komunikat `NO-SOURCE` nie oznacza, że sprawdzono działanie funkcji. Przykładowe testy szablonu również nie sprawdzają trenera.

Dokumentacja poleceń: [budowanie APK](https://developer.android.com/build/building-cmdline), [testy Gradle](https://developer.android.com/studio/test/command-line), [analiza Lint](https://developer.android.com/studio/write/lint).

## Co dodać do działającego szablonu

Biblioteki pobiera **Gradle**, nie użytkownik. W [konfiguracji projektu](https://developer.android.com/build) zachowaj `google()` i `mavenCentral()` dla bibliotek oraz `gradlePluginPortal()` obok nich dla wtyczek. W [katalogu wersji](https://developer.android.com/build/dependencies) `gradle/libs.versions.toml` wpisuj konkretne wersje w `[versions]`, nazwy bibliotek w `[libraries]`, a identyfikatory wtyczek w `[plugins]`. W `app/build.gradle.kts` włączaj wtyczki w `plugins`, a biblioteki w `dependencies`. Nie dodawaj drugi raz pozycji obecnych w szablonie.

Poniższe nazwy to identyfikatory, a nie polecenia terminala. „Konieczne” oznacza potrzebne do planowanej aplikacji, nie do samej próby z pustym ekranem. Domyślny zakres biblioteki to `implementation`. Dodawaj po jednej grupie, synchronizuj i ponawiaj `assembleDebug`.

| Zakres | Identyfikatory Gradle | Rola w trenerze |
|---|---|---|
| Konieczne: wtyczki | `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `com.google.devtools.ksp`, `org.jetbrains.kotlin.plugin.serialization` | Budowanie APK, kompilator Compose, generowanie kodu Room i obsługa klas `@Serializable`. |
| Konieczne: ekran | `androidx.activity:activity-compose`, `androidx.compose.ui:ui`, `androidx.compose.material3:material3` | Karty, pola odpowiedzi, przyciski i motyw Material 3. Zostaw włączone `buildFeatures.compose`. |
| Konieczne: wersje Compose | `androidx.compose:compose-bom` przez `platform(...)` | [BOM](https://developer.android.com/develop/ui/compose/bom) uzgadnia wersje bibliotek Compose, ale sam ich nie dodaje. Użyj go także w `androidTestImplementation`. |
| Konieczne: stan | `androidx.lifecycle:lifecycle-viewmodel-compose`, `androidx.lifecycle:lifecycle-runtime-compose`, `org.jetbrains.kotlinx:kotlinx-coroutines-android` | [ViewModel](https://developer.android.com/jetpack/androidx/releases/lifecycle) i [Flow](https://developer.android.com/kotlin/flow): ekran obserwuje zmiany stanu sesji. |
| Konieczne: przejścia | `androidx.navigation:navigation-compose` | [Nawigacja](https://developer.android.com/jetpack/androidx/releases/navigation) między treningiem, książką i pozostałymi ekranami. |
| Konieczne: baza | `androidx.room:room-runtime`, `androidx.room:room-compiler` wyłącznie w `ksp(...)` | [Room 2.x](https://developer.android.com/jetpack/androidx/releases/room) przechowuje treść i postępy. Wybierz tę samą stabilną wersję dla wszystkich składników Room. |
| Konieczne: ustawienia i wymiana danych | `androidx.datastore:datastore-preferences`, `org.jetbrains.kotlinx:kotlinx-serialization-json` | [DataStore Preferences](https://developer.android.com/jetpack/androidx/releases/datastore) pamięta np. sposób odpowiedzi. [JSON](https://kotlinlang.org/docs/serialization.html) służy do importu i eksportu. |
| Opcjonalne: podgląd | `androidx.compose.ui:ui-tooling-preview`, `androidx.compose.ui:ui-tooling` w `debugImplementation` | Podgląd kart w edytorze. Zachowaj, jeśli korzystasz z `@Preview`. |
| Testowe: `testImplementation` | `junit:junit`, `org.jetbrains.kotlinx:kotlinx-coroutines-test` | [Testy lokalne](https://developer.android.com/training/testing/local-tests) sprawdzania odpowiedzi, powtórek i [korutyn](https://developer.android.com/kotlin/coroutines/test). |
| Testowe: `androidTestImplementation` | `androidx.test:runner`, `androidx.test.ext:junit`, `androidx.compose.ui:ui-test-junit4`, `androidx.room:room-testing` | [Testy urządzeniowe](https://developer.android.com/jetpack/androidx/releases/test) ekranów i migracji. Dla [createComposeRule](https://developer.android.com/develop/ui/compose/testing) dodaj `androidx.compose.ui:ui-test-manifest` w `debugImplementation`. |

Nie kopiuj przypadkowej tabeli wersji z rozmowy. Pierwszy agent ma przypiąć działający zestaw ze stabilnego szablonu na Twoim komputerze i dołączyć jego numery do raportu. Do czasu tej próby nie ma potwierdzonej kompilacją kombinacji wersji.

Na początku przekazuj bazę i repozytoria do obiektów przez konstruktory. To ręczne wstrzykiwanie zależności; nie wymaga osobnej biblioteki.

## Jak dobrać zgodne wersje

- **Studio → Android Gradle Plugin (AGP) → Gradle → Java.** Zachowaj działający zestaw z szablonu. Przed aktualizacją sprawdź [obsługę API](https://developer.android.com/studio/releases), sekcję *Compatibility* dla [wybranego AGP](https://developer.android.com/build/releases/gradle-plugin) i kolumnę *Support for running Gradle* w [tabeli Javy](https://docs.gradle.org/current/userguide/compatibility.html). Wersję Gradle wskazuje `distributionUrl` w `gradle/wrapper/gradle-wrapper.properties`.
- **Kotlin i kompilatory.** Od AGP 9.0 [Kotlin jest domyślnie wbudowany](https://developer.android.com/build/migrate-to-built-in-kotlin). Nie dokładaj wtedy `org.jetbrains.kotlin.android` ze starego poradnika. Wersje wtyczek [Compose](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler) i [serializacji](https://github.com/Kotlin/kotlinx.serialization) dopasuj do faktycznie używanego Kotlina. Biblioteka JSON ma odrębną numerację.
- **KSP i Room.** Użyj KSP2, nie `kapt`. [Od KSP 2.3.0](https://developer.android.com/build/migrate-to-ksp) numer nie musi zawierać wersji Kotlina. Zgodność sprawdź w [notach wydania KSP](https://github.com/google/ksp/releases), zamiast składać numer samodzielnie.
- **Biblioteki.** Wybieraj kolumnę [Stable Release](https://developer.android.com/jetpack/androidx/versions), bez `+`, `alpha`, `beta` czy `rc`. BOM Compose nie wersjonuje AGP, Kotlina, Room, Activity, Lifecycle ani Navigation. Zachowaj konfigurację i Wrapper razem z kodem, żeby dało się odtworzyć kompilację na innym komputerze.

## Jak zachować postępy przy aktualizacjach

Wariant `debug` już ma automatyczny podpis testowy. **Nie używaj go do wielomiesięcznej nauki.** Wersja codzienna (`release`) otrzymuje własny, stały podpis. Jeśli używasz dwóch identyfikatorów, próby z wersji testowej nie przejdą automatycznie do codziennej.

1. Do codziennego użytku wybierz **Build → Generate Signed Bundle / APK → APK** i moduł `app`. Nie wybieraj AAB, którego nie instalujesz bezpośrednio na telefonie.
2. Za pierwszym razem wybierz **Create new**, podaj lokalizację magazynu `.jks` poza projektem, alias klucza, hasła, wymagane dane certyfikatu i ważność przynajmniej 25 lat. Wybierz `release`, katalog docelowy i zakończ [podpisywanie](https://developer.android.com/studio/publish/app-signing). Zabezpiecz kopię magazynu poza komputerem; alias i hasła zachowaj w menedżerze haseł. Nie wysyłaj ich agentowi.
3. Otwórz terminal w `platform-tools` wewnątrz zapisanego katalogu SDK. Sprawdź `./adb devices` lub w PowerShell `.\adb.exe devices`. Przy jednym własnym telefonie ze statusem `device` wykonaj `./adb install -r "/pełna/ścieżka/app-release.apk"` albo `.\adb.exe install -r "C:\pełna\ścieżka\app-release.apk"`. Zastąp przykładową ścieżkę rzeczywistą. [Opcja `-r`](https://developer.android.com/tools/adb) pozwala ponownie zainstalować zgodny pakiet z zachowaniem danych.
4. Przed aktualizacją wyeksportuj pełną kopię nauki poza urządzenie. Zachowaj `applicationId`, zwiększ [versionCode](https://developer.android.com/studio/publish/versioning), podpisz **tym samym kluczem** i zainstaluj bez odinstalowywania poprzedniej wersji. Wcześniej sprawdź migrację bazy na danych testowych. Kopia klucza umożliwia aktualizacje, ale nie odtwarza postępów.

## Gdy coś nie działa

| Objaw | Co sprawdzić najpierw |
|---|---|
| `SDK location not found` lub brak platformy | Porównaj `sdk.dir` w lokalnym `local.properties` z *Android SDK Location*. Doinstaluj platformę `compileSdk` i sprawdź licencje w SDK Managerze. |
| Studio działa, terminal nie znajduje Javy | Wskaż w `JAVA_HOME` katalog zgodnego JDK zawierający `bin`, nie samo `bin`. Na czas sesji: `export JAVA_HOME="/ścieżka/do/JDK"` albo w PowerShell `$env:JAVA_HOME = 'C:\ścieżka\do\JDK'`. Podstaw rzeczywistą ścieżkę. Porównaj `--version` z [ustawieniami Gradle w Studio](https://developer.android.com/build/jdks); nowy projekt może określać też [JVM procesu Gradle](https://docs.gradle.org/current/userguide/gradle_daemon.html). |
| `Could not resolve` lub błąd synchronizacji | Wyłącz tryb offline Gradle na czas pobierania. Sprawdź połączenie, pierwszy brakujący identyfikator, wersję i repozytorium. Nie wyłączaj sprawdzania certyfikatów. |
| Błąd `kotlin` albo brak wygenerowanej bazy Room | Wyklucz podwójną wtyczkę Kotlin. Sprawdź zgodność KSP, jego włączenie w `app` i zakres `ksp(...)` kompilatora. Przeczytaj pierwszy błąd w oknie Build. |
| Emulator nie startuje | Sprawdź [wirtualizację](https://developer.android.com/studio/run/emulator-acceleration): WHPX na Windows, KVM na Linuksie, Hypervisor.Framework na macOS. Alternatywa: telefon. |
| Brak urządzenia lub `unauthorized` | Zmień kabel, odblokuj telefon, potwierdź połączenie. Na Windows sprawdź sterownik, na Ubuntu reguły `udev` i członkostwo w `plugdev`. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Sprawdź podpis i wariant. Nie odinstalowuj aplikacji z wynikami i nie czyść jej danych. Odszukaj właściwy klucz. |

## Co zainstalować dopiero do obróbki słownika

**Nie jest to część aplikacji Android.** W etapach 00-09 wystarczą dołączone próbki; importer i trening nie wymagają Pythona. Gdy poprosisz agenta o przygotowanie własnego rankingu (etap 10), wybierz jeden z wariantów:

| Potrzeba | Narzędzie na komputerze | Kiedy można pominąć |
|---|---|---|
| Historia kodu i możliwość wycofania zmian | [Git](https://git-scm.com/downloads) i lokalne repozytorium; zdalny serwis nie jest wymagany. Nie śledź kluczy, kopii osobistych ani niezweryfikowanych licencyjnie korpusów. | Można użyć innego prywatnego systemu wersjonowania. |
| Warsztat słownikowy | [Python 3](https://www.python.org/downloads/), np. 3.11 lub 3.12, po sprawdzeniu zgodności z modelem. Oddzielne [środowisko venv](https://docs.python.org/3/library/venv.html) w prywatnym projekcie danych. | Przy samym imporcie gotowych paczek. |
| Wczytanie gotowych tabel CoNLL-U, XML, TSV, JSON | Biblioteka standardowa Pythona: `csv`, `json`, `unicodedata`, `bz2`, `xml.etree.ElementTree`, `pathlib`, `hashlib`. Nie potrzebujesz od razu Pandas ani zewnętrznej bazy. | Gdy nie przygotowujesz rankingu. |
| Opcjonalna kontrola paczek na komputerze | [jsonschema](https://python-jsonschema.readthedocs.io/en/stable/validate/) z obsługą `Draft202012Validator`. Nie wykryje brakującej formy w bazie ani nienaturalnego zdania. | Przy testowaniu wyłącznie walidatorem aplikacji. |
| Analiza wypowiedzi COR92 | [Stanza](https://stanfordnlp.github.io/stanza/installation_usage.html) i osobno [model hiszpański](https://huggingface.co/stanfordnlp/stanza-es), procesory `tokenize,mwt,pos,lemma`. Sprawdź dostępne miejsce, pakiet dla procesora oraz licencję narzędzia i danych modelu przed pobraniem. | Gotowe oznaczenia CoNLL-U nie wymagają ponownej analizy. |
| Kontrola porównawcza | [Verbecc](https://github.com/bretttolbert/verbecc) w osobnym środowisku, opcjonalnie. Weryfikuj wersję i warunki użycia, nie przenoś jego bazy do aplikacji. | Jeśli stosujesz inne niezależne sprawdzanie reguł. |

Na prywatnym komputerze najpierw sprawdź `python3 --version` lub `py -3 --version`. Środowisko do obróbki danych tworzysz poza projektem aplikacji: `python3 -m venv .venv` lub `py -3 -m venv .venv`. Wskaż je w swoim narzędziu do zarządzania Pythonem. Dodawaj paczki dopiero po sprawdzeniu ich instrukcji i wymagań, zapisując rozstrzygnięte wersje, wariant modelu i osobne zależności warsztatu. Nie instaluj ich globalnie. Do kontroli Stanza posłuż się krótką miniaturą z F, zanim przetworzysz cały zbiór. W modelu `tokenize → mwt → pos → lemma` interesują nas wyrazy wraz z częścią mowy i lematem, nie generowanie zdań.

## Kiedy można iść dalej

- [ ] **Środowisko:** synchronizacja i `assembleDebug` kończą się powodzeniem, a ekran szablonu otwiera się na urządzeniu.
- [ ] **Po wdrożeniu ćwiczeń:** w trybie samolotowym, z wyłączonym Wi-Fi, można ukończyć sesję i po ponownym otwarciu zobaczyć zapisane wyniki. W [scalonym manifeście](https://developer.android.com/build/manage-manifests) wariantu `release` nie ma `android.permission.INTERNET`.
- [ ] **Przed stałym użyciem:** zainstalowano drugą podpisaną wersję nad pierwszą na danych próbnych. Własne zdanie, ustawienia i termin powtórki pozostały bez zmian. Osobno sprawdzono odtworzenie kopii na czystej instalacji testowej.
