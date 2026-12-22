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
| 17 | 2026-12-20 | KSP 2.3.16 zamiast 2.2.10-2.0.2 przypiętego przez AGP 9.5.3 | Starsze KSP nie działa z wbudowanym Kotlinem bez flagi obejściowej; AGP 9.5.3 przyjmuje nowsze |
| 18 | 2026-12-20 | Żaden klucz obcy nie kasuje kaskadowo; treść się wyłącza, nie usuwa | Wyniki nauki nie mogą zniknąć razem z treścią (E) |
| 19 | 2026-12-20 | Stan powtórek, wystąpienia i próby trzymają ID treści bez klucza obcego | ID wskazuje formę albo zdanie, zależnie od rodzaju; zmiana treści nie rusza wyników |
| 20 | 2026-12-20 | Jedna ocena na wystąpienie i jedna otwarta runda danego rodzaju pilnowane indeksem bazy | Błąd w kodzie ekranu nie zapisze drugiej oceny |
| 21 | 2026-12-20 | „Przykład” albo „zatwierdzone” to cecha paczki zapisana lokalnie, nie pole JSON | Paczka nie może sama nadać sobie zaufania (G01) |
| 22 | 2026-12-20 | Talia wbudowana wczytuje się raz; zmieniona wersja nie jest nakładana | Różnice wymagają podglądu i reguł konfliktów z etapu 08 |
| 23 | 2026-12-20 | Talię i paczki testowe kopiuje do zasobów zadanie Gradle | Jedno źródło w `content/`; Madryt i Walencja trafiają tylko do APK testowego |
| 24 | 2026-12-20 | Wybór motywu na ekranie startowym do czasu ekranu Ustawień | Ustawienie ma widoczny skutek; metoda odpowiedzi nie ma jeszcze przełącznika, bo nic by nie robił |
| 25 | 2026-12-20 | Hiszpański sprawdza subagent `spanish-checker` | Decyzja właściciela; jedna stała procedura dla każdej zmiany treści |
| 26 | 2026-12-20 | Pozytywny raport `spanish-checker` wystarcza do włączenia talii startowej w wersji codziennej | Decyzja właściciela; raport bez błędów, 72 formy potwierdzone w SpanishDict, RAE było niedostępne |
| 27 | 2026-12-20 | Unieważnienie odtwarza termin z pozostałych ważnych prób, a nie z kopii stanu sprzed oceny | Działa też dla próby w środku historii i jest zgodne z B03 |
| 28 | 2026-12-20 | Zbędny lub źle postawiony akcent (*fuí*) to błąd akcentu, a brak `ñ` lub `ü` nie | B03: pomijany jest tylko akcent ostry nad samogłoską |
| 29 | 2026-12-20 | Wpis oceniany jest względem odpowiedzi zamrożonych w rundzie, a inne formy hasła czytane są z biblioteki | Użytkownik odpowiada na pytanie, które widział |
| 30 | 2026-12-20 | Pomoc i sposób odpowiedzi pochodzą z zapisanego pytania, nie z wywołania | Błąd ekranu nie zamieni próby z pomocą w samodzielną |
| 31 | 2026-12-20 | Nowe karty dobiera przepływ o minimalnym koszcie, kolejność przegląd podzbiorów | Algorytm z rozdziału D; zgodności z pełną enumeracją pilnują testy |
| 32 | 2026-12-20 | Losowość z `java.util.Random`, a nie z `kotlin.random` | Jej algorytm jest udokumentowany, więc ziarno znaczy to samo po aktualizacji Kotlina |
| 33 | 2026-12-20 | Niedokończona runda blokuje nową tego samego rodzaju, dopóki nie zostanie jawnie zamknięta | Podwójne stuknięcie ani zmiana filtrów nie gubi trwającej rundy |
| 34 | 2026-12-20 | O zmianie klucza decyduje porównanie odpowiedzi, nie numer wersji treści | Poprawka tłumaczenia nie może usunąć pytania z rundy |
| 35 | 2026-12-20 | W quizie nie losuje się zaimka, a filtr zaimków przepuszcza zdanie tylko przy wszystkich zaimkach danej osoby | Paczka nie zapisuje, o kim jest zdanie; wylosowane *ella* mogłoby mu przeczyć |
| 36 | 2026-12-20 | Wylosowany zaimek zachowuje tylko karta „Do poprawy” | Rozdział D mówi o powtórce błędu; zwykła powtórka ma ćwiczyć wszystkie wskazówki |
| 37 | 2026-12-20 | Ostatnie zdanie notki o *pretérito indefinido* brzmi „Nie utożsamiaj mechanicznie hiszpańskiego czasu z polskim aspektem. Nawet kilka lat można ująć jako całość.” (B02, `talia-startowa-01.json`) | Decyzja właściciela; zastępuje „To nie jest prosty odpowiednik polskiego aspektu.”, bo mówi, czego unikać, i pasuje do przykładu *Viví tres años*; `spanish-checker` nie zgłosił błędów |
| 38 | 2026-12-20 | Układ karty według [inspiracji](docs/04-Inspiracja-wyglad.md), kolory bez zmian | Decyzja właściciela; obecna paleta ma sprawdzony kontrast |
| 39 | 2026-12-20 | Książka jako jeden przewijany ekran z rozwijanymi osobami, na próbę | Decyzja właściciela „spróbujemy”; ocena na telefonie w etapie 07, w razie czego wracają dwie zakładki |
| 40 | 2026-12-20 | Wymowa przez systemowy syntezator, tylko głos es-ES działający offline | Decyzja właściciela; nie wymaga `INTERNET` ani nowej biblioteki |
| 41 | 2026-12-20 | Wyłączenie czasownika lub formy z ćwiczeń zapisywane osobno, nie przez `active` | Decyzja właściciela; nieaktywna treść znika też z wyszukiwania, a wyłączona ma w nim zostać |
| 42 | 2026-12-20 | Po zmianie ekranu ćwiczeń stuknięcia są pomijane przez 300 ms | Drugie stuknięcie celowało w poprzedni ekran; bez tego odkryłoby następną kartę |
| 43 | 2026-12-20 | Wpisywany tekst zapisuje zakres korutyn aplikacji, a nie ekranu | Ostatnie znaki mają się zapisać także przy zamykaniu ekranu |
| 44 | 2026-12-20 | Pasek postępu pokazuje tylko ocenione karty, bez kolorów wyniku | Wynik rundy należy do podsumowania |
| 45 | 2026-12-20 | Polską odmianę liczebników wybiera kod, nie `plurals` | Androidowe `plurals` idą za językiem telefonu, a interfejs jest zawsze polski |
| 46 | 2026-12-20 | „Książka” i „Posłuchaj” pojawią się na karcie dopiero w etapie 07 | Nie pokazujemy nieaktywnych przycisków |
| 47 | 2026-12-20 | „Budowa formy” i „O czasie” to dwie części jednego ekranu, choć prompt 07 mówi o dwóch widokach | Rozdział C i decyzja 39 są nadrzędne; ocena na telefonie |
| 48 | 2026-12-20 | Czytnik ekranu dostaje zdanie reguły z danych, a bloki są dla niego ukryte | Jedna instrukcja zamiast listy fragmentów (C „Dostępność”) |
| 49 | 2026-12-20 | Każdy blok ma podpis: stałe, zamień, usuń, dodaj; spacja w bloku to ␣ | Kolor nie może być jedyną informacją, a spacja w *habéis vuelto* byłaby niewidoczna |
| 50 | 2026-12-20 | Po powrocie z książki fokus ma przycisk „Książka”, a nie pole | Wymaganie z rozdziału C; wpis i kursor czekają w polu |
| 51 | 2026-12-20 | Testy przepływu ćwiczeń wyłączają systemową klawiaturę, poza próbą małego ekranu | Klawiatura pojawiała się z losowym opóźnieniem i przesuwała przyciski pod stuknięciem testu; tekst wpisują same testy |
| 52 | 2026-12-21 | W1: cała karta jest jedynym przyciskiem odkrycia, z instrukcją w środku i stałą wysokością | Decyzja właściciela po porównaniu z Z01; zastępuje osobny przycisk z makiety w C, reszta układu z decyzji 38 zostaje |
| 53 | 2026-12-21 | W1: wpis widać obok wzorca, gdy się od niego różni, także jako inny poprawny wariant; plakietka zachowuje pełną nazwę czasu z rejestru | Decyzja właściciela; powtórzenie identycznego wpisu nic nie wnosi. Rozstrzyga otwartą sprawę nazwy na plakietce |
| 54 | 2026-12-21 | W2: cztery sekcje docelowo, pasek dopiero od dwóch działających; Ustawienia z Dzisiaj, a do ich powstania motyw zwinięty na Dzisiaj | Decyzja właściciela; bez pustych zakładek i „Kup Pro”. Doprecyzowuje 24; cel dzienny i historia odłożone |
| 55 | 2026-12-21 | W3: w książce można rozwinąć kilka osób naraz, a ich zbiór przetrwa zakończenie procesu | Decyzja właściciela po porównaniu z Z02; zastępuje jeden otwarty wiersz. Próba jednego ekranu z decyzji 39 trwa |
| 56 | 2026-12-21 | W3 wymaga pierwszej migracji bazy, z wersji 1 do 2, a wyłączenia dostaną następną | Kolumna `bookFormId` mieści jedną osobę i nie odróżnia „wszystkie zwinięte” od „zamknięta”. Zmienia tylko kolejność migracji z planu do decyzji 41. **Kod migracji wymaga osobnej zgody właściciela** |
| 57 | 2026-12-21 | W4: notka w kolejności sens, wskazówki, kontrast, pułapka, wszystkie przykłady; wyróżnione jest całe zdanie hiszpańskie | Decyzja właściciela; paczka v1 nie wskazuje formy w zdaniu, precyzyjne wyróżnienie to osobna zmiana danych |
| 58 | 2026-12-21 | W4: przy pomyłce formy podajemy osobę i czas, bez polskiego znaczenia tej formy | Decyzja właściciela; danych o znaczeniach form nie ma, a tłumaczeń nie zgadujemy. Zastępuje przykład „mówię / mówił” w C i D |
| 59 | 2026-12-21 | W5: wszystkie czasy hasła w zakładkach Oznajmujący, Łączący, Inne; „?” tylko przy notce, link z książki od dwóch kategorii | Decyzja właściciela po porównaniu z Z04; nazwy i osoby z rejestru, bez martwych ikon i pustych tabel |
| 60 | 2026-12-21 | W6: lista A–Z z filtrami Wszystkie, Włączone, Wyłączone; wyłączenie działa od następnej rundy, a formy mają osobną drogę powrotu | Decyzja właściciela po porównaniu z Z05; doprecyzowuje 41. Zero form to „Brak danych”, nie wyłączenie |
| 61 | 2026-12-21 | Pole odpowiedzi zgłasza klawiaturze typ „hasło widoczne”, a „Sprawdź” samo przewija się nad klawiaturę | Podpowiedź „comí” zdradza akcent, a Gboard ignoruje samą flagę „bez podpowiedzi”. Koszt widoczny w Gboard: dodatkowy rząd cyfr i wyłączony mikrofon klawiatury. Wygląd pola i zapis bez zmian |
| 62 | 2026-12-21 | Właściciel zgodził się na migrację 1 → 2. Room sam przebudowuje tabelę, a krok po niej zamienia jedną formę na listę JSON w `openBookForms` | Zmiana nazwy kolumny poleceniem SQL nie działa na Androidzie 8.0, a Room kopiuje wiersze i sprawdza powiązania. Osobna tabela dla kilku ID byłaby nadmiarem |
| 63 | 2026-12-22 | „Twój wpis” widać, gdy różni się od wzorca czymkolwiek poza odstępami i zapisem Unicode, więc także wielkością liter | Polecenie właściciela z przykładem *APRENDISTE*; doprecyzowuje 53. Ocena bez zmian, nadal pomija wielkość liter |
| 64 | 2026-12-22 | Tekst wpisu czyści to samo polecenie SQL, które zmienia fazę, a przy zamknięciu rundy ta sama transakcja | G02: próba tekstowa służy tylko bieżącej informacji zwrotnej. Nie da się zmienić fazy i zapomnieć o tekście |
| 65 | 2026-12-22 | Szkice zapisuje po kolei jeden `DraftKeeper` na aplikację, a ekran przed odczytem rundy czeka na trwający zapis | Uzupełnia 43: nowo otwarty ekran nie może wczytać starszego tekstu niż ten, który jest w drodze. Po awarii tekst czeka w pamięci, więc zakończenie procesu go gubi |
| 66 | 2026-12-22 | „Dzisiaj” i podsumowanie przeliczają dostępność po zmianie bazy oraz po sygnale systemu o nowym dniu, zmianie zegara lub strefy i po powrocie do aplikacji. Bez odpytywania, alarmów i pracy w tle | Samo przejście północy niczego nie zapisuje w bazie, więc ekran pokazywał wczorajszy stan. Plan rundy, terminy i otwarta runda bez zmian |
| 67 | 2026-12-22 | „Różne czasowniki i osoby” widać tylko, gdy następna runda ma co najmniej dwa czasowniki i dwie osoby; inaczej sama liczba kart | Obietnica przy jednym czasowniku lub jednej osobie była nieprawdziwa. Sprawdza to ten sam planer, bez zapisu |
| 68 | 2026-12-22 | Przy ponad 10 zaległych przycisk brzmi „Powtórz błędy · 10 z 12 form”, a podsumowanie osobno nazywa wyniki rundy i wszystkie zaległe błędy w zestawie | Runda ma najwyżej 10 pytań; lista w podsumowaniu dotyczy tylko jednej rundy |
| 69 | 2026-12-22 | Nieudany zapis motywu zostawia poprzedni, pokazuje komunikat także przy zwiniętej karcie i przycisk ponowienia | `IOException` z DataStore zamykał dotąd aplikację |
| 70 | 2026-12-22 | Plakietka karty pokazuje „Indicativo · Pretérito indefinido” tylko dla `ind.pret`; książka, „Dzisiaj”, podsumowanie, informacja zwrotna i rejestr zachowują pełną nazwę | Decyzja właściciela; długa nazwa zajmowała dwa wiersze i dominowała nad osobą. Zastępuje w tym zakresie 53. `spanish-checker` bez uwag |
| 71 | 2026-12-22 | Karta w myślach zajmuje całą wolną wysokość, a miejsce na pytanie o ocenę i oba przyciski jest zarezerwowane przed odkryciem. „Wpisuję” i wynik wpisu pozostają zwarte | Z01 i W1; po odkryciu nic się nie przesuwa, a przyciski leżą poza miejscem poprzedniego stuknięcia |
| 72 | 2026-12-22 | Ochrona 300 ms z decyzji 42 zostaje bez zmian, także dla książki i powrotu z niej | Test z ręcznie przesuwanym zegarem: po 299 ms przycisk jest widoczny, ale pomijany, po 300 ms działa. Wpisywanie nie jest wstrzymywane; kolizji z zamierzonym użyciem nie znaleziono |
| 73 | 2026-12-22 | Rozwijanie, zwijanie i zamykanie książki działa tylko dla bieżącego pytania otwartej rundy, a rozwinąć można tylko formę tego samego hasła i czasu | Otwarcie sprawdzało to już wcześniej, reszta poleceń nie: spóźnione polecenie zmieniało zapis poprzedniej karty lub zamkniętej rundy, a obce ID trafiało do bazy |
| 74 | 2026-12-22 | Ostatnio oglądany wiersz nie jest zapisywany. Po wznowieniu wraca cały zbiór, a widok ustawia się na osobie z karty, jeśli jest rozwinięta | Rozdział D wymaga tylko otwarcia i zbioru, a osobna kolumna to kolejna migracja, która wymaga zgody właściciela |
| 75 | 2026-12-22 | Reguły odsłuchu są w `OfflineSpeaker`, a wywołania Androida w `AndroidSpeechEngine`. Połączenie bez odpowiedniego głosu jest zamykane, a następne powstaje przy powrocie do aplikacji | Reguły da się sprawdzić bez urządzenia. Martwy silnik nie odpowiada już nigdy, a użytkownik może w tym czasie zainstalować głos lub wybrać inny silnik |
| 76 | 2026-12-22 | Nazwy przycisków dla czytnika ekranu zostają w postaci „Posłuchaj: *salió*, él / ella / usted”, na karcie „Posłuchaj: *conseguir*” | Rozdział C „Wymowa” wymaga nazwy z czytanym tekstem. „Posłuchaj formy dla tú” i „Posłuchaj przykładu 2” z polecenia 05b były tylko przykładami |
| 77 | 2026-12-22 | Budżet 200 ms z G02 liczy się od oceny do narysowania kolejnej karty. Ochrona 300 ms z decyzji 42 i 72 zostaje i nie wlicza się do budżetu | Właściciel przyjął rekomendację z odbioru M1; karta gotowa na stuknięcie w 200 ms wykluczałaby się z tą ochroną. Szybkości jeszcze nie zmierzono |
| 78 | 2026-12-22 | M1 (etapy 02–07) przyjęte. Książka zostaje na razie na jednym ekranie | Decyzja właściciela po próbach na emulatorze, przed próbą na telefonie. Ocena układu książki na telefonie z decyzji 39 nadal czeka. M1 nie obejmuje importu, biblioteki ani kopii |
| 79 | 2026-12-22 | Wpisywana odpowiedź może mieć tyle, ile odpowiedź w paczce v1: 120 punktów kodowych, liczonych po złożeniu do NFC. Jedna reguła `fitsAnswer` w `domain` obejmuje klawiaturę, wklejanie i pasek znaków, a luka w quizie ma użyć tej samej. Zmiana ponad limit jest odrzucana w całości, z komunikatem | Pole miało osobną granicę 60 jednostek UTF-16, więc dłuższej odpowiedzi z importu nie dałoby się wpisać. *é* wysłane jako litera i osobny akcent nie może zajmować dwóch miejsc |
| 80 | 2026-12-22 | Paczkę porównuje z biblioteką czysty `PackComparer` w `domain`, na wycinku biblioteki odczytanym w jednej transakcji. Wpis z konfliktem liczy się tylko jako konflikt, a wynik niczego nie zatwierdza | Każdy wpis jest policzony raz. Reguły da się sprawdzić bez bazy, a duży słownik nie trafia cały do pamięci |
| 81 | 2026-12-22 | Konfliktem jest każda zmiana listy `answers`, także samej kolejności i dodanie wariantu, oraz zmiana dopuszczonych form w zdaniu. Zmiana formy docelowej zdania pozwala tylko zostawić stan obecny: potrzebne jest nowe ID | Rozdział E: zmieniona odpowiedź to osobna decyzja, a pierwsza odpowiedź jest pokazywana. Zmieniony cel to nowe pytanie |
| 82 | 2026-12-22 | Zmiana bezokolicznika przy tym samym ID to konflikt, który wolno zastąpić tylko jako poprawkę pisowni | Program nie odróżni literówki od innego czasownika, a inny czasownik wymaga nowego ID |
| 83 | 2026-12-22 | Możliwa kopia to zdanie o tym samym celu i treści pod innym ID, bez względu na wielkość liter i odstępy. Wycofane zdania się nie liczą, a wycofany wpis o tym samym ID jest zmianą, która go przywraca | Druga kolejka powtórek powstaje tylko przy aktywnym zdaniu |
| 84 | 2026-12-22 | Szkic trzyma dokładny tekst paczki w jednym polu `drafts.content`, a odczyt idzie porcjami po 256 tys. znaków. Baza zostaje w wersji 2 | Android nie czyta naraz wiersza większego niż ok. 2 MB. Próba na emulatorze: pełne 5 MiB zapisuje się i wraca bez migracji |
| 85 | 2026-12-22 | Otwarty szkic jest zawsze sprawdzany i porównywany od nowa. Otwarcie niczego nie zapisuje, także nowej podstawy porównania | Biblioteka mogła się zmienić. Szkic, który przestał pasować, zostaje na liście z raportem |
| 86 | 2026-12-22 | Ten sam tekst czeka na liście tylko raz. Odrzucony szkic znika z listy, ale zostaje w bazie z datą odrzucenia | Podwójne stuknięcie nie powiela paczki, a aplikacja nie usuwa danych sama |
| 87 | 2026-12-22 | Wklejanie to przycisk, który raz czyta tekst ze schowka, bez pola do edycji. Niezapisany podgląd żyje tylko w pamięci | Pole z 5 MiB zawiesiłoby ekran i nie zmieściłoby się w stanie zapisywanym przez system. Trwały jest dopiero szkic |
| 88 | 2026-12-22 | Zatwierdzenie bez nowej wersji bazy. Szkic jest zatwierdzony, gdy istnieje partia z jego `draftId`; decyzje przy konfliktach to wiersze `DECISION` w tabeli `changes` | Unikatowy `draftId` pilnuje jednego zapisu, a osobna kolumna wymagałaby migracji i zgody |
| 89 | 2026-12-22 | Stan biblioteki z podglądu to najnowsza partia, liczba cofniętych partii i całe wyliczone porównanie. Transakcja liczy je od nowa i przy każdej różnicy przerywa zapis, a poprzednie decyzje przepadają | Cofnięcie nie tworzy nowej partii, więc sam jej numer nie wystarcza. Decyzje dotyczyły innych różnic |
| 90 | 2026-12-22 | Wpis poprawiony ręcznie albo zmieniony po zapisaniu szkicu jest osobnym konfliktem, także przy samej zmianie tłumaczenia | Rozdział E: starsza paczka nie zastępuje późniejszej korekty bez wyraźnej zgody. Wieku paczki nie da się poznać, więc ręczna poprawka pyta zawsze |
| 91 | 2026-12-22 | Zastąpienie odpowiedzi lub bezokolicznika wycofuje objaśnienia, które przestają pasować; są wymienione przy konflikcie. Zdanie bez formy blokuje zatwierdzenie | Objaśnienie dotyczy konkretnej odpowiedzi, a paczka v1 nie umie go usunąć, więc blokada uniemożliwiłaby każdą poprawkę formy z talii. Zdań nie wycofujemy po cichu (H) |
| 92 | 2026-12-22 | Zatwierdzenie bez zmian zapisuje partię bez zmian treści. Nie jest krokiem do cofnięcia | Ponowne „Zatwierdź” musi oddać ten sam wynik także po restarcie, a decyzje o pozostawieniu wpisów mają zostać w dzienniku |
| 93 | 2026-12-22 | Zmiana odpowiedzi lub wycofanie formy usuwa zgody na ukrywanie wskazówek we wszystkich zdaniach z tą formą; zmiana zdania unieważnia zgodę nowym numerem wersji | Samo zdanie nie dostaje wtedy nowej wersji, bo paczka go nie wymienia. Cofnięcie nie przywraca zgody |
| 94 | 2026-12-22 | Cofnąć można tylko najnowszą niecofniętą partię, która ma wpisy zmian treści, bez względu na to, czy to import, czy ręczna korekta. Talia bazowa i zatwierdzenie bez zmian takich wpisów nie mają | Dziennik sam odróżnia podstawę od aktualizacji, bez osobnego oznaczenia i migracji |
| 95 | 2026-12-22 | Cofnięcie nie tworzy partii: ustawia `revertedAt`, co zmienia wersję biblioteki (decyzja 89). Wpisy dostają wyższy numer wersji, a przywrócone także numer partii sprzed zmiany; dodane zostają w bazie jako nieaktywne | Dziennik i historia nauki zostają całe, a po cofnięciu nowszej zmiany wcześniejszą też da się cofnąć |
| 96 | 2026-12-22 | Blokadą jest wpis zmieniony później albo aktywny wpis, który po cofnięciu przestałby pasować. Podgląd wymienia je i podaje kolejność. Późniejszej zmiany bez wpisu w dzienniku aplikacja nie cofnie wcale | Bez kaskady: niczego poza wskazaną zmianą nie wycofujemy po cichu |
| 97 | 2026-12-22 | Zgoda dotyczy obejrzanego podglądu z numerem partii. Transakcja liczy go od nowa, a ponowienie dla cofniętej już partii oddaje ten sam wynik | Podwójne stuknięcie ani ponowienie po restarcie nie sięgną poprzedniej partii |
| 98 | 2026-12-22 | Cofnięcie, które zmienia odpowiedź lub aktywność formy, usuwa zgody na ukrywanie wskazówek we wszystkich zdaniach z tą formą, także gdy wraca dawny klucz | Zgoda była wydana dla innego klucza; przywracanie jej wymagałoby zgadywania (decyzja 93) |
| 99 | 2026-12-22 | Zgoda językowa na talię startową dotyczy jednego wydania: `talia-startowa-01`, SHA-256 `53594783…ecc3703` po zamianie CRLF na LF (`APPROVED_STARTER_DECK`). Zastępuje flagę z decyzji 26. Zmieniony plik jest w release niedopuszczony, a w debug najwyżej przykładem | Sama flaga przechodziła na każdą następną wersję pliku. Skrót rozpoznaje wydanie, nie dowodzi poprawności języka. Dowód: pełny raport `spanish-checker` z 2026-12-20 (decyzja 26); potem zmieniły się tylko opis `source` i zdanie notki, a to zdanie subagent sprawdził osobno i zatwierdził właściciel (decyzja 37) |
| 100 | 2026-12-22 | Nowszą zatwierdzoną talię aplikacja tylko proponuje w imporcie, ze zwykłym podglądem, szkicem, zatwierdzeniem i cofnięciem. Odrzucona nie wraca, po cofnięciu jest proponowana znowu. Niezatwierdzonej nie proponuje także wersja próbna | Polecenie 08c; doprecyzowuje 22. Zatwierdzenie importu oznacza treść jako zatwierdzoną, więc niesprawdzona talia zyskałaby to oznaczenie. Rozpoznanie działa na istniejących tabelach, bez migracji |
| 101 | 2026-12-22 | Jedna wyszukiwarka `LibraryRepository.search` zamiast osobnych list haseł i form. Hasła łączy po ID przed podziałem na strony, a dopasowane formy dołącza tylko do haseł z tej strony. Dopasowuje początek bezokolicznika, odpowiedzi albo znaczenia oddzielonego przecinkiem lub średnikiem | Hasło trafione na kilka sposobów zajmuje jedno miejsce, a *fui* nadal prowadzi do *ir* i *ser*. Początek działa tak samo w obu językach i nie zwraca wszystkiego dla „się” |
| 102 | 2026-12-22 | Polskie znaczenie normalizuje kod przy odczycie, bez nowej kolumny i migracji. Zapytanie czyta wtedy krótkie klucze wszystkich aktywnych haseł, a pełne dane tylko dla strony | SQLite nie umie zdjąć polskich znaków. Przy docelowych 2000 haseł to mały odczyt; jeśli pomiar G02 pokaże inaczej, kolumna wymaga zgody na migrację |
| 103 | 2026-12-22 | Wyszukiwanie pomija wielkość liter i znaki: *ñ* = *n*, *ü* = *u*, *ó* = *o*. Polskie *ł* ma własną regułę w `meaningKey`, bo NFD go nie rozkłada. Lista idzie według alfabetu hiszpańskiego, *ñ* po *n*, potem według ID. Klucze zapisane w bazie, `answerKey` i ocena bez zmian. Sortowania według rangi nie ma | Kolejność nie zależy od wersji Androida. Talia nie ma rang, a specyfikacja nie pozwala ich zgadywać |
| 104 | 2026-12-22 | Dolny pasek pokazuje „Dzisiaj” i „Biblioteka”, a w rundzie, imporcie i cofaniu znika. Jest własny, nie z Material. „Wstecz” z Biblioteki przełącza na Dzisiaj, zamiast zamykać listę | Decyzja 54: druga sekcja już działa. Pasek Material ma stałą wysokość i ucina podpisy przy tekście 200%, a zwykłe „Wstecz” gubiłoby zapytanie i przewinięcie |
| 105 | 2026-12-22 | Lista doczytuje po 50 haseł, zawsze od początku jednym zapytaniem z rosnącym limitem. Nowe zapytanie anuluje poprzednie razem z jego odpowiedzią | Import w trakcie przewijania nie powtórzy ani nie zgubi hasła na granicy stron. Zapytanie i limit przetrwają zakończenie procesu, więc przewinięcie ma dokąd wrócić |
| 106 | 2026-12-22 | Przy haśle widać formy równe zapytaniu, a gdy ich nie ma, pierwszą pasującą i liczbę pozostałych. Gdy zapytanie jest początkiem bezokolicznika, form niepełnych nie widać | *fui* ma pokazać *fui*, a nie także *fuiste* i *fuimos*. Przy „sal” hasło *salir* tłumaczy się samo |
| 107 | 2026-12-22 | Wiersz hasła nie jest przyciskiem i nie ma strzałki. „Kolejność: A–Z” to napis, a filtrów włączenia i zakresów nie ma | Pełnego hasła i wyłączeń jeszcze nie ma (decyzja 60), jest jedno sortowanie, a zakresy wymagają zgody właściciela |
| 108 | 2026-12-22 | Wiersz listy otwiera hasło i ma „›”. Tabele z Biblioteki zachowują dolny pasek, otwarte z książki go nie mają | Zastępuje część decyzji 107: pełne hasło już jest. W trakcie rundy paska nie ma (decyzja 104) |
| 109 | 2026-12-22 | „Zobacz wszystkie czasy” widać w książce od dwóch czasów z formami; same braki się nie liczą. Tabele tylko czytają bibliotekę i nie znają rundy | Do książki wchodzi się dopiero po zapisaniu pomocy, więc tabele nie omijają tego zapisu ani nie zmieniają pytania |
| 110 | 2026-12-22 | Czasy bez danych są wymienione z nazwy pod tabelami, bez rozwijania. Pełna treść jest czytana tylko dla otwartych czasów | 20 pustych tabel udawałoby pełną bibliotekę |
| 111 | 2026-12-22 | Przycisk notki pokazuje „? O czasie”, a czytnik ekranu słyszy „O czasie: [nazwa]”. Notka zajmuje osobny widok | Nazwa stoi obok w nagłówku; powtórzona zabrałaby drugi wiersz. Przyjęte przez właściciela 2026-12-22 |
| 112 | 2026-12-22 | Hasło i zakładki stoją nad listą, a przy powiększonym tekście lub niskim ekranie przewijają się razem z nią. Zakładki są wtedy jedna pod drugą | Przyklejony nagłówek zasłaniałby wiersze, a na 320 dp z tekstem 200% zajął ponad pół ekranu |
| 113 | 2026-12-22 | Migrację 2 → 3 zlecił właściciel w poleceniu 11a. Room sam dodaje pustą tabelę `practice_exclusions` z kluczem `(kind, itemId)`; pozostałych tabel nie zmienia | Zgoda, o której mówi decyzja 56. Brak wiersza to brak wyłączenia, więc stare dane nie wymagają przeliczenia |
| 114 | 2026-12-22 | Wyłączenia odejmuje czysta reguła `PracticeExclusions.allows` od kandydatów do rundy. Zdanie sprawdza się tylko po formie docelowej. Planer i wznawianie rundy ich nie znają | Jedno miejsce obejmuje karty, zdania zastępcze, zaległości, liczniki i najbliższy termin, a otwarta runda nie traci pytania. Plany dla tych samych kandydatów są bez zmian, więc wersja planera też |
| 115 | 2026-12-22 | Tabela wyłączeń nie ma klucza obcego, a import, korekta i cofnięcie jej nie dotykają. Wpis zostaje także przy wycofanej treści | Rodzaj decyduje, której tabeli dotyczy ID. Przywrócone hasło ma wrócić z tym samym ustawieniem (E) |
| 116 | 2026-12-22 | Treści powstają hybrydowo: formy i bloki tworzy silnik reguł, otwarte zbiory je porównują, AI pisze tylko szkice znaczeń, zdań i objaśnień | Decyzja właściciela po raporcie R01. Na próbce 23 czasowników Wikidata miała 23 błędne pozycje z 1127, a Verbecc źle odmienia *agredir*, więc jedno źródło nie wystarcza |
| 117 | 2026-12-22 | Narzędzie do treści leży w `tools/content-factory/`, a pobrane źródła i treści tylko dla właściciela w `private-data/`, pomijanym przez Git | Decyzja właściciela: jedno repozytorium zamiast osobnego. Repozytorium jest publiczne, więc w `content/` może być tylko treść własna |
| 118 | 2026-12-22 | Próg 25 czasowników: talia startowa i 13 haseł właściciela, wszystkie 20 kategorii, najpierw jako zestaw testowy | Obejmuje najważniejsze rodzaje nieregularności, zanim ten sam silnik obsłuży setki haseł |
| 119 | 2026-12-22 | SpanishDict tylko za zgodą wydawcy i tylko prywatnie: skrypt i pobrane dane zostają w `private-data/`, poza repozytorium i udostępnianą aplikacją. `spanish-checker` nadal nie otwiera serwisu | Regulamin zakazuje automatów, ale właściciel przekazał, że wydawca zgodził się na skrypt pod warunkiem prywatności i braku zarobku. Wszystkie 72 formy talii potwierdzono osobno w angielskim Wikisłowniku i Wikidata |
| 120 | 2026-12-22 | Na początek narzędzie używa tylko biblioteki standardowej Pythona, pytest i jsonschema. Stanza i duże pliki korpusów wymagają osobnej zgody przy progu 100 | Decyzja właściciela; silnik i kontrola formatu niczego więcej nie potrzebują |

## Biblioteki dodane w etapie 03

| Biblioteka | Po co |
|---|---|
| Room 2.8.5 i wtyczka Gradle, KSP 2.3.16 | Baza, eksport schematów, generowanie kodu |
| DataStore Preferences 1.3.0 | Motyw i preferowana metoda odpowiedzi |
| Lifecycle ViewModel Compose i Runtime Compose | Stan ekranu; wcześniej przychodziły pośrednio |
| Room Testing (tylko testy) | Test schematów i migracji |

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
