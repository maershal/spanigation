# Stan implementacji

Ostatnia aktualizacja: 2026-12-25. **Etapy 01–07 ukończone, M1 przyjęte przez właściciela, etap 08 w toku.** Z importu gotowe są limit wpisywanej odpowiedzi (07b), porównanie paczki z biblioteką (07a), ekran ze szkicem (07c), zatwierdzanie (08a), cofanie ostatniej zmiany (08b) oraz zgoda związana z wydaniem talii (08c). Lista czasowników z wyszukiwaniem (09b) jest gotowa i przyjęta przez właściciela. Ekran hasła z tabelami czasów (10) jest gotowy, a jego układ przyjęty przez właściciela. Gęstsze tabele i wspólne elementy interfejsu czekają na jego odbiór. Baza (dziś w wersji 12) pamięta wyłączenia z ćwiczeń i ulubione, nowe rundy pomijają wyłączone (11a), a przełączniki i filtry listy są na ekranie (11b, P05) i czekają na odbiór właściciela. Wygoda rundy (P02: cofanie oceny, podpowiedzi, opcje ćwiczeń) czeka na odbiór właściciela, tak samo jak nowe sposoby odpowiadania (P03) i quizy (P04). „Zmień zestaw” wybiera czasy, osoby, zaimki, częstość, regularność, końcówkę, czasowniki zwrotne i ulubione; czeka na odbiór właściciela.

## Co działa
- Ikona aplikacji i ekran ładowania pokazują obraz od właściciela: siłacza na tle hiszpańskiej flagi. Ekran ładowania zostaje do chwili, gdy aplikacja zna wybrany motyw.
- Aplikacja przy pierwszym uruchomieniu zapisuje w pustej bazie całą zatwierdzoną bibliotekę: 550 haseł, 44 725 form, 48 874 objaśnienia, 16 notek, 495 zdań z luką i 6507 przykładów. Kolejne uruchomienia niczego nie powielają, a instalacja, która już coś ma, sama się nie zmienia. Brakujące zatwierdzone paczki proponuje karta „Paczki z aplikacji” w „Importuj paczkę”: pojedynczo z podglądem albo razem przez „Dodaj wszystkie”, zawsze za zgodą.
- Ekran „Dzisiaj” rozpoczyna rundę, wznawia przerwaną i kończy ją. Na górze ma cel dnia ułożony z płytek, wybór długości rundy i „Ćwicz”, a pod nim zestaw, Ścieżkę i „2 minuty gramatyki”. Motyw, zawartość biblioteki, import, cofanie zmian i szczegóły wersji są w „Ustawieniach” pod kołem zębatym. Po północy, zmianie zegara lub strefy i po powrocie do aplikacji sam pokazuje nową rundę lub najbliższy termin, tak samo jak podsumowanie rundy.
- „Zmień zestaw” na ekranie „Dzisiaj” ma dwa kroki. W pierwszym wybiera się czasy, osoby lub pojedyncze zaimki, czasowniki (miejsca w rankingu, ulubione, własne listy, pojedyncze hasła), typ zmiany, regularność, końcówkę i liczbę pytań, w drugim sposób odpowiadania. Pasek na dole od razu liczy karty i ma „Zapisane”, „Zapisz” i „Ćwicz”, a z Quizów „Zastosuj”. Liczba pytań i sposób dotyczą jednej rundy. Wyjście strzałką niczego nie zmienia, a otwartą rundę aplikacja kończy dopiero po pytaniu.
- Zestaw można zapisać pod nazwą, wczytać, nadpisać, usunąć i od razu ćwiczyć. Czasownik dodaje się do własnych list także na jego ekranie.
- Ekran „Ćwicz” prowadzi rundę od 5 do 30 kart, domyślnie 10: w myślach, z odkryciem przez stuknięcie całej karty i oceną „Powtórz” lub „Umiem” albo z wpisywaniem i sprawdzeniem. Po odpowiedzi karta od razu pokazuje budowę formy i regułę. Karta w myślach wypełnia wolną część ekranu i nie przesuwa się po odkryciu. Rundę kończy podsumowanie.
- „Wybieram” daje najwyżej cztery opcje, a „Ze słuchu” czyta bezokolicznik zamiast go pokazywać. Gdy opcji lub głosu es-ES brakuje, karta jest zadana w myślach i mówi o tym. Z klawiaturą sprzętową działają skróty.
- „Mówię” rozpoznaje odpowiedź na głos, tylko na telefonie i bez zapisywania nagrania. Zalicza poprawną formę, a po każdym innym wyniku można mówić ponownie, wybrać „Powiedziałem dobrze” albo odkryć odpowiedź i ocenić się samemu. Gdy telefon nie rozpoznaje hiszpańskiego bez internetu, tego sposobu nie ma, a opcje ćwiczeń mówią dlaczego.
- Sposób odpowiadania wybiera się jednym przyciskiem w nagłówku. W „Wpisuję” stuknięcie samogłoski we wpisanym słowie stawia lub zdejmuje akcent, a *ñ* i *ü* mają osobne przyciski. Po wyborze opcji, trafieniu głosem i odpowiedzi w quizie przyciski nie zmieniają miejsca.
- Po błędzie we wpisanej odpowiedzi, w ćwiczeniach i quizach, karta pokazuje poprawną formę nad wpisaną, litera pod literą, i podaje przyczynę, gdy jest pewna, np. regułę akcentu, inny czasownik, brak zaimka lub zmiany w temacie. „Krok po kroku” otwiera budowę formy w książce, jeśli forma ma objaśnienie.
- „Cofnij ocenę” cofa ostatnią ocenę: samoocenę z następnej karty lub podsumowania, wpisaną odpowiedź przed „Dalej”. Termin wraca do poprzedniego, a cofnięta ocena zostaje w historii.
- „Podpowiedź” najpierw podaje typ zmiany i grupę czasownika, a za drugim razem początek odpowiedzi. Tylko drugi krok jest pomocą.
- Ikona nad kartą otwiera opcje: ukryte znaczenie, zasada dla samego akcentu, tempo i samoczynne czytanie odpowiedzi, długość rundy. Bez głosu es-ES jest tam tylko rada, jak go zainstalować.
- „Książka” na karcie pokazuje odmianę czasownika w danym czasie, budowę formy i notkę „O czasie”. Otwarta przed odpowiedzią liczy się jako pomoc, po odkryciu niczego nie zmienia.
- „Ściąga” to ikona w nagłówku każdego ćwiczenia. Nad kartą pokazuje końcówki, typowe nieregularności i słowa-sygnały czasu albo tabele, grafiki i uwagi z przewodnika. W „Ćwicz”, quizach, „Jakie słowo pasuje?” i quizie kroku „Ścieżki nauki” otwarta przed odpowiedzią liczy się jako pomoc. W zaliczeniu poziomu i w kamieniach jej nie ma.
- „Posłuchaj” czyta głosem es-ES działającym offline. Bez takiego głosu przycisku nie ma.
- Każda odpowiedź i wpisywany tekst są na bieżąco zapisywane w bazie, więc przerwana runda wraca w to samo miejsce. Tekst znika z bazy, gdy przestaje być potrzebny; nieudany zapis widać na karcie i można go ponowić.
- Talia jest zatwierdzona na podstawie raportu subagenta `spanish-checker` i działa w wersji próbnej oraz codziennej. Zgoda dotyczy tylko tego wydania; nowsze zatwierdzone aplikacja proponuje w imporcie, a sama niczego nie podmienia. Walencja i Madryt nie są wczytywane.
- Aplikacja umie ocenić odpowiedź, zapisać ją raz i wyliczyć termin powtórki. Potrafi też ułożyć rundę do 30 pytań, zapisać ją i wznowić.
- „Importuj paczkę” w „Ustawieniach” i w nagłówku Biblioteki przyjmuje JSON ze schowka lub z pliku i pokazuje różnice albo usterki. Poprawną paczkę można zapisać jako szkic, wznowić po restarcie i odrzucić. Szkic nie zmienia biblioteki ani nauki.
- Szkic można zatwierdzić na końcu podglądu, po decyzji przy każdym konflikcie i potwierdzeniu. Nowe karty odmiany wchodzą wtedy do nauki; zdania trafiają do quizów.
- „Cofnij zmianę treści” w „Ustawieniach” pojawia się, gdy jest co cofnąć. Pokazuje skutki i po potwierdzeniu cofa tylko najnowszą zmianę. Przy starszej podaje, co ją blokuje i w jakiej kolejności cofać. Oceny, terminy i dziennik zmian zostają.

- „Biblioteka” na dolnym pasku pokazuje wszystkie hasła A–Z z polskim znaczeniem. Szuka po bezokoliczniku, formie i znaczeniu, także w środku słowa, a przy trafieniu przez odmianę podaje znalezioną formę i otwiera hasło na jej czasie. Listę można zamienić na siatkę, a „Przejdź do…” prowadzi do litery. Stąd też otwiera się import.
- Stuknięcie hasła otwiera jego tabele czasów w zakładkach „Oznajmujący”, „Łączący” i „Inne”. Można rozwinąć kilka czasów i osób naraz. Czasy bez danych są wymienione z nazwy, a „? O czasie” przy każdym czasie pokazuje tabelę końcówek i notkę, jeśli jest w bibliotece. Rzadsze czasy odsłania „Pokaż czasy zaawansowane”. Powrót z notki, obrót i ponowne uruchomienie wracają w to samo miejsce.
- Pod czasami hasła jest karta „Przykłady (N)” ze zdaniami ze wszystkich czasów i filtrem czasu, gdy biblioteka jakieś ma. Zdanie ma wyróżnioną formę, osobę i czas, przekład, „Dlaczego?” i „Posłuchaj”.
- Karta ćwiczenia pokazuje po odpowiedzi zdanie z formą, o którą pytała, gdy biblioteka ma do niej przykład. Przykłady ma wszystkie 550 czasowników, po jednym zdaniu na czas. Czterech czasów dodanych 2026-12-24 (*condicional*, zakazy, *subjuntivo presente*, *pluscuamperfecto*) brakuje jeszcze w przykładach czasowników od 101. do 400. w kolejności listy.
- Strzałki, powrót, „Posłuchaj” i sekcje wyglądają tak samo na wszystkich ekranach. W telefonie trzymanym poziomo sekcje stoją w kolumnie z lewej strony.
- Rozwinięta forma pokazuje znaczek typu zmiany, działanie od bezokolicznika do formy, regułę i do czterech podobnych form, np. przy *tengo*: *me pongo, vengo, salgo, valgo*. Tak samo w książce i w tabelach czasów.
- Listę można ułożyć A–Z albo według częstości użycia, z numerem miejsca i nagłówkami co 100.
- „Quizy” na dolnym pasku pytają zdaniami z luką: wpisywanymi albo w myślach. Można wybrać poziom i temat, wznowić przerwany quiz i powtórzyć błędy. Po odpowiedzi jest pełne zdanie, ocena, „Dlaczego?” i „Posłuchaj”. Czas i osobę ukrywa się tylko w zdaniach, w których na to pozwolono.
- „Zobacz wszystkie czasy” w książce otwiera te same tabele, gdy hasło ma formy w co najmniej dwóch czasach.

- Na ekranie czasownika i w książce przełącznik „W ćwiczeniach” wyłącza całe hasło albo jedną formę, a gwiazdka dodaje hasło do ulubionych. Lista ma filtry „Wszystkie”, „W ćwiczeniach”, „Wyłączone” i „Ulubione” oraz „Włącz wszystko”. Wyłączone hasło zostaje na liście i w wyszukiwarce. Gdy z powodu wyłączeń nie ma czego ćwiczyć, „Dzisiaj” mówi o tym i prowadzi do ich listy.

- „Postępy” na dolnym pasku pokazują cel dzienny, serię dni, mapę ostatnich 12 tygodni z liczbą odpowiedzi w wybranym dniu, samodzielne odpowiedzi według sposobu i czasu dla wybranego okresu, trudne formy oraz to, ile form stoi na każdym kroku powtórek. Trudna forma otwiera się od razu w swojej odmianie. „Dzisiaj” ma cel ułożony z 20 płytek ze znakami ćwiczonych czasów i liczby w skrótach. Ten sam mur, wynik według czasu i klikalna lista „Do powtórki” są na końcu rundy i quizu.

- U góry „Postępów” stoją seria dni, skuteczność i ukończone rundy, a pod nimi orientacyjny pasek pokrycia A1–C2, który nie jest egzaminem CEFR. Czasy można ułożyć od najsłabszych lub najdawniej ćwiczonych, a stuknięcie czasu rozpoczyna jego rundę. „Mądre powtórki” zbierają błędy do poprawy, dawno niećwiczone czasy i wzorce zmian. Otwarta runda jest zamykana dopiero po potwierdzeniu.

- „Macierz pomyłek” w „Postępach” pokazuje, które czasy, osoby i konkretne formy są podawane zamiast innych, z ostatnich 30 dni albo z całej historii. Czasy tworzą siatkę „pytanie × Twój wpis”; stuknięte pole pokazuje mylone formy, rundę z tej pary i przewodnik. „Runda snajperska” ćwiczy do 10 form z najczęściej mylonych par, a „Ćwicz tę parę” jedną parę. Pomyłki sprzed wersji 7 bazy są w osobnej sekcji.

- „Ćwicz tylko *hacer*” na ekranie czasownika rozpoczyna rundę z jednego czasownika, a „Mapa opanowania” pokazuje dla każdego czasu i osoby, czy forma jest nowa, w nauce czy pewna.

- „Poradnik” na dolnym pasku zbiera wszystkie przewodniki. Wyszukiwarka szuka naraz w tematach i w 20 czasach, bez polskich znaków i akcentów. Kobaltowa karta „Koniugacje i czasy” otwiera „Mapę czasów”, listę czasów i cztery najczęstsze czasy. Szuka też w ramkach i tabelach, od trzech znaków, i otwiera przewodnik na znalezionej sekcji. Tematy stoją na kafelkach według działu lub poziomu, a przeczytane oznacza się przełącznikiem na końcu przewodnika. Nad nimi widać, ile przewodników jest przeczytanych, a „Tylko nieprzeczytane” ukrywa resztę.

- Przewodnik gramatyczny ma u góry przyciski sekcji i cienki pasek postępu czytania, a na końcu kartę „Dalej w dziale” z następnym nieprzeczytanym przewodnikiem.

- „Przewodnik po czasach” w Poradniku opisuje 20 czasów: regułę, końcówki, nieregularności, częste określenia i zdanie z *hablar*. Przykład prowadzi do odmiany czasownika, gdy hasło jest w bibliotece. Czas bez danych mówi, że notki i form jeszcze nie zaimportowano.

- Ikona w nagłówku „Przewodnika po czasach” zamienia listę na „Mapę czasów”: 18 czasów osobowych wokół linii „teraz”, a niżej *gerundio* i *participio*. Czasy wybrane w „Zmień zestaw” mają znacznik. Znak czasu jest też na karcie, w „Postępach” i w „Mapie opanowania”, a osoby stoją tam w siatce 2×3.

- Poradnik ma dwadzieścia przewodników gramatycznych z tabelami, pułapkami i przykładami, przyjętych przez właściciela. Pięć ma quiz z form czasowników, a piętnaście quiz „Jakie słowo pasuje?”. Prowadzą do czasowników i czasów, a czasownik, notka i książka prowadzą do nich. Otwarty z rundy wraca do tej samej karty. Na końcu jest quiz z pięciu zdań. Starsza instalacja musi najpierw przyjąć w imporcie paczkę `grammar-quiz-01`.

- „Przypomnienie” w „Ustawieniach” raz dziennie, o wybranej porze, pokazuje powiadomienie z liczbą dzisiejszych odpowiedzi. Milczy po osiągnięciu celu dziennego. Domyślnie jest wyłączone, a gdy telefon blokuje powiadomienia, karta mówi o tym i prowadzi do ustawień systemu.

- „Ćwiczenia” w „Quizach” mają pierwszą pozycję, „Sojusznik czy zdrajca?”. Karta pokazuje polską podpowiedź i zdanie, a użytkownik decyduje, czy jej ufa, mówi zdanie i dopiero potem je odsłania. Wynik rundy nie zmienia powtórek ani celu dziennego.
- „Jakie słowo pasuje?” pyta zdaniami z luką o brakujące słowo lub zwrot, z wyborem spośród dwóch do czterech odpowiedzi, i od razu wyjaśnia regułę. Z piętnastu przewodników otwiera się quiz do danego tematu, a z „Ćwiczeń” w „Quizach” runda z tematów dodanych do powtórek albo ze wszystkich. Słowo można wybrać lub wpisać, a wpisana może być też inna poprawna odpowiedź z listy. Zdania wracają według własnej kolejki FSRS: najpierw błędy, potem zaległe, na końcu nowe. Powtórki czasowników, statystyki i cel dzienny się nie zmieniają.

- W przewodniku z tym quizem „Powtarzaj ten temat (FSRS)” dodaje temat do powtórek. Poradnik pokazuje „Opanowane: Y z M”, znacznik na kafelku i „Powtórz gramatykę (K)”, gdy coś czeka.

- „Domino”, druga pozycja w „Ćwiczeniach”, prosi o zmianę osoby w całym zdaniu, np. *yo* na *vosotros*. Użytkownik sam znajduje kafelki do zmiany. Sprawdzenie i podpowiedź wskazują kafelek, a nie właściwą formę.

- Ćwiczenia i Poradnik prowadzą do siebie nawzajem. „Sojusznik czy zdrajca?” i „Domino” po odsłonięciu rozwiązania pokazują pasujący przewodnik, a przewodnik ma kartę „Poćwicz w ćwiczeniach”. Runda otwarta z przewodnika bierze najpierw jego karty lub zdania i dopełnia się pozostałymi, a „Nowa runda” losuje już ze wszystkich.

- „Sudoku czasowników” w „Ćwiczeniach” to plansza z sześcioma wymieszanymi osobami i trzema lub czterema kolumnami, w której osoby, czasowniki i czasy są ukryte. Codziennie jest nowa plansza, a w „Dowolne” użytkownik wybiera rodzaj, rozmiar, trudność i pulę czasowników. Podpowiedzi dodają 30 sekund do czasu. Formy z błędem można od razu poćwiczyć w zwykłej rundzie. Samo Sudoku nie zmienia powtórek, statystyk ani celu dziennego.

- „Krzyżówka” w „Ćwiczeniach” to osiem krzyżujących się form na planszy 9×9, codziennie nowa albo dowolna. Użytkownik wybiera hasło z listy i wpisuje całą formę; aplikacja pokazuje, z czym się nie zgadza, a „Sprawdź planszę” odróżnia dobrą formę, sam akcent i błąd. Formy z błędem lub podpowiedzią można od razu poćwiczyć w zwykłej rundzie. Sama krzyżówka nie zmienia powtórek, statystyk ani celu dziennego.

- „Suwak czasu” w przewodniku „Indefinido vs imperfecto” zmienia czas zdania razem z położeniem zdarzenia na osi. W „Ćwicz” użytkownik ustawia pasek do podanego zdania. Wynik zostaje tylko na ekranie.
- Jedenaście przewodników ma grafikę: scenki, oś czasu, słowa pocięte na sylaby, drzewko wyboru *muy* lub *mucho* albo granicę między *saber* i *conocer*. Przy dużym tekście części stają jedna pod drugą.

- „Kopia zapasowa” w „Ustawieniach” zapisuje całą bazę, ustawienia i przeczytane przewodniki do jednego pliku w wybranym miejscu. Sukces ogłasza dopiero po ponownym odczytaniu tego pliku i porównaniu sumy SHA-256. Plik nie jest zaszyfrowany.

- „Odtwórz kopię” w tej samej karcie czyta taki plik, sprawdza go w całości na boku i pokazuje „obecnie → po odtworzeniu”. Dopiero po potwierdzeniu zastępuje bibliotekę, oceny, terminy, szkice, trwającą rundę, przeczytane przewodniki i ustawienia. Zły plik niczego nie zmienia, a przerwane odtworzenie kończy się przy następnym uruchomieniu, zanim pokaże się nauka.

- „Ścieżka nauki” z karty na „Dzisiaj” prowadzi przez 46 poziomów i 9 kamieni milowych. Można zacząć od dowolnego. Poziom ma lekcję, quizy po 5 pytań i zaliczenie z 10 pytań od 80%, a kamień sprawdza zdania z luką. Gdy nie ma paczki, krok prowadzi do importu. Runda ścieżki nie rusza otwartej rundy „Ćwicz” ani quizu.

Nie ma jeszcze zapisywania kilku zestawów pod nazwą ani ręcznego poprawiania wpisów.

- Po rundzie płytki celu wskakują po kolei i wita siłacz, a dobra odpowiedź lekko wibruje. „Efekty po odpowiedzi” w „Ustawieniach” to wyłączają.
- „2 minuty gramatyki” na „Dzisiaj” proponują jedno krótkie ćwiczenie, inne każdego dnia. „Co pamiętasz dłużej” w „Postępach” porównuje ostatnie 7 dni z poprzednimi: formy nowe powyżej 30 dni w pamięci, czas o największej poprawie i błędy akcentu.

## Gramatyka dnia i dowód postępu (2026-12-28)

[Decyzja](DECISIONS.md) 350. Baza zostaje w wersji 11, `attempts`, `content/` i `docs/` bez zmian, bez nowych uprawnień i bibliotek. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Powtórek gramatyki (GR03) nie ma jeszcze w kodzie, więc karta wybiera tylko spośród czterech ćwiczeń. `VerbSudokuRepository` podaje teraz stan planszy także jako `Flow`, żeby karta zmieniła się zaraz po powrocie z Sudoku.

Wykonane w chmurze:
- 609 testów jednostkowych po połączeniu z `main`, lint bez błędów, `assembleDebug` i kompilacja testów na emulator. W pierwszym przebiegu nowy test miał złe dane; po poprawce powtórzono tylko dwie nowe klasy.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `StatsDaoTest`, `ProgressFlowTest`, `DailyGrammarTest`, `DailyGrammarNavigationTest` i testy Sudoku. Nie przeszły trzy testy `VerbSudokuFlowTest`, które nie przechodzą tam także na `main`.
- Zrzuty obejrzane w obu motywach oraz na 320 dp z tekstem 200%.

Emulator (API 37) na `fa3af24`, 181 z 181 w pierwszym przebiegu: `StatsDaoTest` 20, `ProgressFlowTest` 17, `PracticeFlowTest` 114, `MainActivityTest` 22, `DailyGrammarTest` 5, `DailyGrammarNavigationTest` 1, `HardestFormTest` 2. Później zmieniły się tylko dokumenty.

Wcześniejszy przebieg na `c877b43` dał 198 z 213. Jeden błąd był w tej zmianie (powtórzony tekst w „Postępach”) i jest poprawiony. Pozostałe 14 (klawiatura, fokus okna, czas oczekiwania) się nie powtórzyło; prawdopodobną przyczyną był komunikat systemu na przeciążonym emulatorze. W tamtym przebiegu przeszły też `EndRoundTest`, `CourseFlowTest`, testy Sudoku i nawigacji luk, Domina i „Sojusznik czy zdrajca?”. Po połączeniu z `main` na emulatorze ich nie powtórzono.

Krzyżówka w rotacji karty (2026-12-29, [decyzja](DECISIONS.md) 353): 633 testy jednostkowe, lint bez błędów, `assembleDebug` i kompilacja testów na emulator. W Robolectric, poza repozytorium, przeszły `DailyGrammarNavigationTest` 2, `DailyGrammarTest` 5, `HardestFormTest` 2 i trzy klasy krzyżówki 21. Emulator (API 37) na `79f78ce`, 29 z 29 w pierwszym przebiegu: `DailyGrammarNavigationTest` 2, `DailyGrammarTest` 5, trzy klasy krzyżówki 21, `VerbSudokuNavigationTest` 1. Potem dołączono tylko `main` z PR 129. `ProgressFlowTest`, `PracticeFlowTest` i `StatsDaoTest` po dodaniu krzyżówki nie były powtarzane.

Wymagające właściciela: próba na telefonie i TalkBack.

## „Dodaj wszystkie” w imporcie (2026-12-26)

[Decyzja](DECISIONS.md) 343. Baza, treść paczek, `docs/`, biblioteki i uprawnienia bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Wykonane w chmurze:
- 565 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `ImportFlowTest` 18 z 18, `StarterDeckTest` 21 z 21, `PackApprovalTest` 12 z 12. Jeden z nowych testów dokłada 15 paczek z wersji 0.2.0 do biblioteki z 0.1.0: żadna nie wymaga decyzji i wynik ma 550 haseł oraz 44 725 form.
- Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Emulator na `5eee665`: `ImportFlowTest`, `StarterDeckTest`, `PackApprovalTest` i `MainActivityTest`, 73 z 73. Ręcznie, po aktualizacji z buildu debug odpowiadającego 0.1.0: 15 z 15 paczek w ok. 2 min 15 s, 550 haseł i 44 725 form. Po „Przerwij” przy ósmej paczce siedem zostało, a ponowne dodawanie dołożyło pozostałe osiem.

Po tym przebiegu przycisk „Przerwij” stoi nad tytułem paczki, żeby się nie przesuwał, a ekran nie gaśnie w trakcie dodawania. Tę zmianę sprawdzono tylko w Robolectric (`ImportFlowTest` 18 z 18).

Niewykonane: telefon (w tym czas dodawania), TalkBack.

## Spokojniejsze „Dzisiaj” i efekty po odpowiedzi (2026-12-28)

[Decyzje](DECISIONS.md) 356–357. Długość rundy wybiera się nad „Ćwicz”, zestaw zajmuje jeden wiersz, a skróty do błędów i zdań oraz najtrudniejsza forma zniknęły z „Dzisiaj”. Po rundzie płytki wskakują po kolei i wita siłacz, a dobra odpowiedź wibruje. Baza bez zmian; doszedł klucz ustawień `effects`, który trafia też do kopii prywatnej. Specyfikacja opisuje nowy układ „Dzisiaj” i efekty, za zgodą właściciela z 2026-12-28. Treści hiszpańskiej nie zmieniono, więc `spanish-checker` nie był potrzebny.

Wykonane w chmurze:
- 647 testów jednostkowych po połączeniu z PR 125–131, lint, `assembleDebug` i kompilacja testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium i przed tym połączeniem: 372 testy ekranów, ustawień i kopii. Po poprawkach nie przechodzi sześć: cztery z `PracticeFlowTest` nie przechodzą też bez tej zmiany, a `turnedPhoneKeepsTheQueryAndTheSections` i `MigrationTest` to znane ograniczenia symulacji.
- Zrzuty „Dzisiaj”, podsumowania i „Ustawień” obejrzane; „Dzisiaj” i podsumowanie w obu motywach oraz na 320 dp z tekstem 200%.

Wykonane na emulatorze (Android 17, API 37), na `d5338d8`: 272 testy z klas `EffectsTest`, `DailyGrammarTest`, `DailyGrammarNavigationTest`, `EndRoundTest`, `PracticeFlowTest`, `QuizFlowTest`, `ProgressFlowTest`, `SettingsRepositoryTest`, `StatsDaoTest`, `BackupTest`, `RestoreTest` i `MainActivityTest`. 271 przeszło od razu, a `EffectsTest.switchedOffTheWallIsWholeAtOnce` w powtórce: za pierwszym razem przekroczył czas robienia zrzutu ekranu. Ręcznie: wybór „5 min”, koniec rundy z efektami i bez nich, przełącznik w „Ustawieniach”, bez awarii.

Na świeżej instalacji widać tylko „Zwykła” i „3 min”, bo przy limicie 10 nowych form dłuższe rundy miałyby tyle samo kart (tak mówi specyfikacja). Raz, tuż po „Zakończ”, „Dzisiaj” pokazało przez chwilę stan sprzed rundy; na `main` ekran działa tak samo.

Niewykonane: cały zestaw na emulatorze, telefon (w tym wibracja), TalkBack.

## Powtórki gramatyki (GR03, 2026-12-28)

[Decyzja](DECISIONS.md) 354. Baza przeszła do wersji 12 (`grammar_tracked_guides`, `grammar_reviews`) zwykłą automatyczną migracją. `attempts`, `review_states`, statystyki czasowników, treść hiszpańska, `docs/`, biblioteki i uprawnienia bez zmian. `spanish-checker` nie był uruchamiany, bo nie ma nowej treści.

Szczegóły, które ustalono przy pracy:
- Ręczny wybór „Wybór” lub „Wpisz słowo” zostaje do wyjścia z ekranu. Bez niego pytanie z krokiem 2 lub wyższym jest do wpisania.
- Runda z jednego przewodnika i runda ze wszystkich tematów nie mają limitu nowych pytań, runda z dodanych tematów ma 5.
- Wyłączenie tematu z powtórek zostawia to, co wiadomo o jego pytaniach.
- Karta „2 minuty gramatyki” proponuje to ćwiczenie zawsze, gdy czekają pytania z dodanych tematów, także przed rozpoczętym Sudoku i Krzyżówką.
- Gdy zapis się nie uda, pytanie zostaje otwarte. Wpis równy błędnej opcji jest błędem także wtedy, gdy różni się tylko akcentem.

Wykonane w chmurze: testy jednostkowe po wciągnięciu `main` (645), lint, `assembleDebug` i kompilacja testów na emulator, bez błędów. Na symulowanym Androidzie (Robolectric), poza repozytorium: `GapQuizFlowTest` (23), `GapQuizNavigationTest` (4), `GuideHubFlowTest` (22), `GrammarFlowTest` (35), `GrammarNavigationTest` (7), `QuizFlowTest` (31), `RestoreTest` (26) i `BackupTest` (17), wszystkie przeszły. Klasy `MigrationTest` nie da się tam uruchomić. Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Wykonane na emulatorze (Android 17, API 37), na `061906f`: 143 ze 143 testów z klas `MigrationTest` (14), `RestoreTest` (26), `BackupTest` (17), `GapQuizFlowTest` (23), `GapQuizNavigationTest` (4), `GuideHubFlowTest` (22), `GrammarFlowTest` (35) i `DailyGrammarNavigationTest` (2).

Niewykonane: cały zestaw na emulatorze, telefon, TalkBack.

## Quizy dla ośmiu pozostałych przewodników (2026-12-28)

[Decyzja](DECISIONS.md) 352. Osiem plików, 88 zdań. Treść właściciel przyjął 2026-12-28. Baza, przewodniki, ekrany i siedem wcześniejszych quizów bez zmian. Opis quizu na karcie przewodnika mówi teraz ogólnie o „brakującym słowie lub zwrocie”, bo nowe quizy pytają też o przymiotniki i rzeczowniki.

Wykonane w chmurze: testy jednostkowe, lint i kompilacja testów na emulator, bez błędów. `spanish-checker` przeczytał 88 pytań z każdą błędną odpowiedzią wstawioną w lukę. Wszystkie odpowiedzi z klucza były poprawne, a po uwagach zmieniono 13 pytań. Ponowna kontrola tych 13: bez uwag.

Wykonane na emulatorze (Android 17, API 37), na `7f0e272`: `GapQuizNavigationTest` 3 z 3, `GapQuizFlowTest` 9 z 9 i `GrammarNavigationTest` 7 z 7. Ręcznie: cały quiz „Różne znaczenia se” oraz pierwsze pytanie w siedmiu pozostałych. Nic nie jest ucięte i nigdzie nie ma etykiety szkicu.

Niewykonane: ciemny motyw i duży tekst w nowych quizach, telefon, TalkBack.

## Krzyżówka (2026-12-28)

[Decyzja](DECISIONS.md) 351. Baza zostaje w wersji 11. Treść hiszpańska, zatwierdzone paczki, `docs/`, biblioteki i uprawnienia bez zmian, więc `spanish-checker` nie był potrzebny.

Uwagi do polecenia:
- Kod sprawdzano na `e7e0a13`, a praca powstała na `04a4c31`. Potem doszły PR 125, 126 i 128 (decyzje 347–350). Żadna z tych zmian nie koliduje z krzyżówką.
- W bibliotece jest 13 228 pasujących form 522 czasowników. Na 200 ziaren każde daje poprawną planszę.
- Sama talia startowa ma za mało krótkich form: planszę daje 26 ze 100 ziaren, w pozostałych dniach widać spokojny komunikat.
- Niesprawdzone, ale dobre hasło zapisuje się jako niesprawdzone. Błędne wpisy przetrwają zamknięcie aplikacji przez system, ale nie wyjście z ekranu, bo nie trafiają na dysk.

Wykonane w chmurze:
- 632 testy jednostkowe po połączeniu z PR 125, 126 i 128, lint (bez uwag do nowych plików), `assembleDebug` i kompilacja testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: trzy klasy krzyżówki 21 z 21, `LibraryRepositoryTest` 45 z 45, `StatsDaoTest` 19 z 19. W `PracticeFlowTest` nie przeszły 4 ze 110, a w `VerbSudokuFlowTest` 3 z 15; te same siedem nie przechodzi tam na `main` bez zmian.
- Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Wykonane na emulatorze (Android 17, API 37), na `a18ae24`: 212 z 212 testów z trzech klas krzyżówki, `LibraryRepositoryTest`, `StatsDaoTest`, `VerbSudokuFlowTest` i `PracticeFlowTest`. Ręcznie: wpisywanie na klawiaturze ekranowej, konflikt i trzy wyniki. Po zamknięciu procesu przez system wróciły wszystkie wpisy, a po wymuszonym zatrzymaniu plansza i dobre hasła. Na zrzutach i w drzewie dostępności nie było niewpisanych odpowiedzi.

To sprawdzenie pokazało, że przy otwartej klawiaturze hasło z góry siatki jest poza ekranem, a przy 320 dp z tekstem 200% nie widać siatki wcale. Dlatego pola aktywnego hasła stoją teraz także między opisem a polem wpisywania, dopóki klawiatura jest otwarta. Pilnują tego dwa nowe testy, dla każdego hasła planszy.

Emulator po poprawce, na `76017ec`: trzy klasy krzyżówki 21 z 21. Z prawdziwą klawiaturą, przy 411 dp i przy 320 dp z tekstem 200%, widać cały rząd pól i pole wpisywania dla haseł z góry i z dołu siatki. Przy 320 dp z tekstem 200% „Wstaw” bywa pod klawiaturą, gdy opis hasła jest długi. Wtedy wystarczy klawisz ✓ albo przewinięcie.

Po połączeniu z PR 128 emulatora nie uruchamiano. W Robolectric przeszły na połączonym kodzie trzy klasy krzyżówki (21), `StatsDaoTest` (21) i `LibraryRepositoryTest` (45).

Niewykonane: telefon, TalkBack.

## Runda na czas i rytm kart (2026-12-28)

[Decyzje](DECISIONS.md) 348–349, rozdział D specyfikacji. „Dzisiaj” ma rundy na 3, 5 i 10 minut. Liczba kart wynika z tempa ostatnich odpowiedzi. Zwykłe rundy i Quizy zaczynają się i kończą łatwiejszą kartą, a trudne rozdzielają. Baza zostaje w wersji 11, a zapisane rundy wznawiają się bez zmian.

Na 500 losowych rundach każdej długości, z tymi samymi kartami przed zmianą i po niej, liczba sąsiednich kart tej samej osoby i tego samego czasownika nigdy nie wzrosła:

| Karty w rundzie | Szansa na pierwszej i ostatniej karcie | Sąsiednie pary trudnych kart |
|---|---|---|
| 8 | 0,633 → 0,704 | 1,60 → 0,69 |
| 20 | 0,624 → 0,697 | 4,85 → 1,95 |

Wykonane w chmurze, bez błędów: 599 testów jednostkowych, lint i kompilacja testów na emulator. W Robolectric przeszły `SessionRepositoryTest` (42), `EndRoundTest` i testy nowego wiersza z `PracticeFlowTest`. Wygląd pierwszej wersji wiersza (dziś zastąpionej wyborem nad „Ćwicz”) obejrzany na 411 dp oraz na 320 dp z tekstem 130% i 200%.

Wykonane na emulatorze (Android 17, API 37), na `e2697c8`: `SessionRepositoryTest` 42 z 42, `EndRoundTest` 1 z 1, `PracticeFlowTest` 114 ze 114 i `MainActivityTest` 22 z 22.

Niewykonane: pozostałe klasy na emulatorze, telefon, TalkBack.

## Dzienny limit nowych form (2026-12-28)

[Decyzja](DECISIONS.md) 347, rozdział D specyfikacji. „Ćwicz” na „Dzisiaj” i „Nowa runda” zaczynają domyślnie najwyżej 10 nowych form dziennie. Limit zmienia się w opcjach ćwiczeń, a „Ćwicz więcej nowych” na „Dzisiaj” pozwala go przekroczyć. Które formy wejdą do rundy, decyduje nadal reguła z decyzji 346. Baza zostaje w wersji 11; doszedł klucz ustawień `new_per_day`, który trafia też do kopii prywatnej.

Wykonane w chmurze, bez błędów: 584 testy jednostkowe, lint, `assembleDebug` i kompilacja testów na emulator. W Robolectric przeszły `SessionRepositoryTest`, `SettingsRepositoryTest`, `BackupTest`, `RestoreTest` oraz testy limitu i opcji z `PracticeFlowTest`.

Wykonane na emulatorze (Android 17, API 37), na `b52c20c`: każdy z 220 testów klas `SessionRepositoryTest`, `SettingsRepositoryTest`, `BackupTest`, `RestoreTest`, `PracticeFlowTest` i `MainActivityTest` ma zaliczony przebieg, ale 15 dopiero po powtórce. W pierwszym przebiegu 14 padło na braku fokusu lub czasie oczekiwania, a na emulatorze wisiało okno „System UI isn't responding”. Po jego ponownym uruchomieniu nie przeszedł tylko `restoredBackupBringsTheRoundBack` (90 s oczekiwania na kopię), który osobno przeszedł. Żaden test nie padł dwa razy, więc `main` nie sprawdzano.

Niewykonane: wygląd na 320 dp z tekstem 200%, telefon, TalkBack.

## Dobór nowych form według przydatności (2026-12-28)

[Decyzja](DECISIONS.md) 346, rozdział D specyfikacji. Wolne miejsca w „Ćwicz” wypełnia `NewCardChoice`: częste czasowniki w czasach, końcówkach i osobach, których użytkownik prawie nie ćwiczył. Powtórki, filtry, układanie kart i Quizy działają jak dotąd. Baza zostaje w wersji 11, a zapisane rundy wznawiają się bez zmian.

Pierwsze trzy rundy z pełnego zestawu (44 725 form), w kolejności wyboru:

1. *soy, hubo, estás, se van, teníamos, diciendo, habéis hecho, puede, di, ve*
2. *seré, se iba, has estado, van a tener, hayamos, sabido, dijisteis, hablaba, ha venido, te pusiste*
3. *sería, váyase, no tengas, estamos, habían, queriendo, creéis, estoy haciendo, dirá, vas a pasar*

Wykonane w chmurze: 583 testy jednostkowe (w tym wszystkie wektory ze zlecenia), lint, `assembleDebug` i kompilacja testów na emulator, bez błędów. Próba 20 klas testów emulatora w Robolectric: `SessionRepositoryTest` i `PracticeStorageTest` przeszły. W `PracticeFlowTest` nie przeszło 5 ze 110: cztery nie przechodzą tam tak samo na `main`, a `quickBackAfterUnfoldingLosesNothing` pada tylko pod obciążeniem i osobno przeszedł. Klasy `MigrationTest` nie da się tam uruchomić.

W `PracticeFlowTest` pierwsza runda jest zawężona do tych samych dziesięciu form co dawniej, więc sens testów się nie zmienił.

Wykonane na emulatorze (Android 17, API 37), na `a569cf8`: `SessionRepositoryTest` 39 z 39, `PracticeStorageTest` 15 z 15 i `PracticeFlowTest` 110 ze 110.

Pomiar tam, pełny zestaw bez historii nauki, wersja debug, po 10 prób w dwóch przebiegach każdej wersji, na zmianę:

| Czas w ms | `main` (b19d87d) | Nowa reguła |
|---|---|---|
| Start rundy: pierwszy w przebiegu | 1578 i 1287 | 1181 i 1172 |
| Start rundy: pozostałe | 745–998 | 760–904 |
| Start rundy: mediana | 931 i 804 | 822 i 781 |
| Odświeżenie „Dzisiaj”: pierwsze w przebiegu | 2259 i 1840 | 2492 i 2339 |
| Odświeżenie „Dzisiaj”: mediana | 810 i 664 | 787 i 774 |

Przebiegi tej samej wersji różnią się o 130–150 ms, więc mniejszej różnicy ten pomiar nie wykryje. Pierwszy start przekracza 1 s z G02, także przed zmianą. Budżet G02 dotyczy telefonu i wersji zbliżonej do release, czego nie zmierzono.

Niewykonane: telefon, TalkBack, pomiar przy dużej historii nauki.

## Powtórki według FSRS-6 (2026-12-27)

[Decyzje](DECISIONS.md) 344 i 345. Termin każdej karty wynika z jej własnej historii, a nie ze stałej tabeli. Baza przeszła do wersji 11 (trzy kolumny w `review_states`), a terminy przeliczają się raz z zapisanych odpowiedzi. Rozdział D specyfikacji zmieniony za zgodą właściciela. Treść hiszpańska, biblioteki i uprawnienia bez zmian.

Symulator `StudySimulation` uczy dwóch sztucznych uczniów prawdziwym planerem rund przez 150 dni, po 20 odpowiedzi dziennie. Stałe i pętla dnia pochodzą z `powtorki.py` właściciela. Średnie dla 15 osób każdego rodzaju:

| Uczeń | Pamięta: stare odstępy | Pamięta: FSRS-6 | Zysk | Trafność powtórek |
|---|---|---|---|---|
| A, krzywa potęgowa | 362 | 403 | 11,2% | 0,898 |
| B, słabnące ślady | 394 | 457 | 15,9% | 0,928 |

Sam `powtorki.py`, z prostą kolejką zamiast planera i 40 osobami, daje 12,8% i 16,4%.

Różnice względem polecenia:
- Ekran po nieudanym starcie ma nowy tytuł „Dokończ przygotowanie danych” i ogólniejszy tekst, bo teraz może dotyczyć także przeliczania terminów, a nie tylko odtwarzania kopii.
- W rozdziale D zmienił się też przykład z drugim zdaniem: trafienie przed terminem może jego datę oddalić (wcześniej jej nie zmieniało).

Wykonane w chmurze:
- 573 testy jednostkowe, w tym wektory A–D, tabela z rozdziału D, 1000 losowych historii i symulator (7 s); lint (bez nowych ostrzeżeń), `assembleDebug` i kompilacja testów na emulator, bez błędów.
- Emulator (API 37) na `bff56ef`, cały zestaw: 745 z 746 testów przeszło, 0 błędów. Pominięty jest `InstalledVoiceTest`, bo emulator nie ma głosu es-ES. Później doszedł tylko symulator i dokumenty, kod aplikacji się nie zmienił.
- Zmiana terminów na danych testowych: we wszystkich 126 historiach od 1 do 6 odpowiedzi (trafienie albo pomyłka, każda w dniu starego terminu) termin zmienia się w 32: 14 później, 18 wcześniej. 63 kończą się pomyłką i dalej czekają na poprawkę.

Niewykonane: telefon, TalkBack.

Wymagające właściciela: na telefonie zrobić kopię prywatną przed aktualizacją, potem porównać liczbę kart i ocen oraz odtworzyć starą kopię w wersji próbnej.

## Demo wideo (2026-12-26)

Pionowy film o aplikacji (1080 × 1920, 60 s, 30 kl./s) jest w [video/](video/README.md), zrobiony w Remotion ([decyzja](DECISIONS.md) 342). Właściciel zatwierdził podgląd, a MP4 dostał poza repozytorium. Kod aplikacji, `content/` i `docs/` bez zmian.

Wykonane: kontrola typów, `npm run check` (liczby, formy i zdania zgodne z `content/` i `BundledLibraryTest`), przegląd klatek gotowego pliku co 2 sekundy, pomiar głośności muzyki. Testów aplikacji nie uruchamiano, bo jej kod się nie zmienił. `spanish-checker` nie był potrzebny: hiszpańskie formy i zdania pochodzą z zatwierdzonych plików.

## Sudoku czasowników (2026-12-26)

[Decyzja](DECISIONS.md) 341. Baza zostaje w wersji 10. Treść hiszpańska, zatwierdzone paczki, `docs/`, biblioteki i uprawnienia bez zmian.

Różnice względem polecenia:
- Solver sprawdza jednoznaczność wobec całej biblioteki, a nie tylko wybranej puli, i nie zakłada, że gracz zna kolidujące pary. To mocniejsza gwarancja.
- W 8 czasach kolidują tylko trzy z siedmiu par: *crear/creer*, *ir/ser* i *sentarse/sentirse*. Reguła obejmuje wszystkie siedem.
- Niesprawdzone i błędne wpisy przetrwają zamknięcie aplikacji przez system, ale nie wyjście z ekranu, bo nie trafiają na dysk.

Wykonane w chmurze:
- 565 testów jednostkowych, lint (bez ostrzeżeń w nowych plikach), `assembleDebug` i kompilacja testów na emulator, bez błędów. Generator sprawdzono dla każdego rozmiaru, rodzaju, trudności i puli, po 12 ziaren.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `VerbSudokuFlowTest` 15 z 15, `VerbSudokuNavigationTest` 1 z 1 na wbudowanej bibliotece, `DataStoreVerbSudokuRepositoryTest` 3 z 3, `LibraryRepositoryTest` 44 z 44, `DominoFlowTest` 16 z 16 i `ConfusionFlowTest` 10 z 10. W kopii testu zegar Androida przesuwa sam test.
- Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Emulator na `ed3fb76` (2026-12-26): 88 z 89 testów z `VerbSudokuFlowTest`, `VerbSudokuNavigationTest`, `DataStoreVerbSudokuRepositoryTest`, `LibraryRepositoryTest`, `ConfusionFlowTest` i `DominoFlowTest`. `VerbSudokuNavigationTest` stukał strzałkę powrotu poza widokiem, bez przewinięcia do niej; test poprawiono, a na `c0c49d7` trzy klasy Sudoku przeszły 19 z 19. Ręcznie: stoper staje w tle i przy zgaszonym ekranie, a pole, „Wstaw” i akcenty widać nad klawiaturą przy 411 dp i przy 320 dp z tekstem 200%.

Niewykonane: telefon, TalkBack. `spanish-checker` nie był uruchamiany, bo nie ma nowej treści hiszpańskiej.

## Quizy „Jakie słowo pasuje?” (2026-12-26)

[Decyzje](DECISIONS.md) 330 i 331. Siedem plików, 80 zdań. Baza, schemat paczki, przewodniki i uprawnienia bez zmian. Treść wszystkich 80 zdań właściciel przyjął 2026-12-26.

Wykonane:
- Testy lokalne (545): jeden nowy nie przeszedł i wykrył, że poprawna odpowiedź stała zawsze w tym samym miejscu. Po poprawce nowe testy powtórzono i przeszły. Lint i kompilacja, także testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `GapQuizFlowTest`, `GapQuizNavigationTest`, `GrammarFlowTest`, `GrammarNavigationTest`, `GuideHubFlowTest`, `QuizFlowTest` i `AllyNavigationTest` przeszły. Zrzuty w obu motywach i na 320 dp z tekstem 200% obejrzano.
- `spanish-checker`: 80 pytań z każdą błędną odpowiedzią wstawioną w lukę, a poprawki przeczytane ponownie. Zmieniono cztery zestawy odpowiedzi oraz kilka objaśnień i przekładów. Dwie ostatnie zmiany w zdaniu o oknie wpisano dokładnie tak, jak podał trzeci raport.

- Emulator, na `100ea43`: `GapQuizFlowTest`, `GapQuizNavigationTest`, `GrammarFlowTest`, `GrammarNavigationTest`, `QuizFlowTest` i `SectionBarTest`, 92 z 92. Quiz „Muy czy mucho” przejrzano ręcznie na 320 dp z tekstem 200% w obu motywach.

Niewykonane: telefon, TalkBack.

## Przygotowanie treści

Szkice w repozytorium, 2026-12-25: dziesięć paczek czasów z fal B i C oraz 37 plików z partiami zdań są w [drafts/](drafts/README.md). Aplikacja i `content/` są bez zmian, więc testów Androida nie uruchamiano.

Krok CF-0, 2026-12-22: przyjęte decyzje po raporcie o źródłach danych są w rozdziale F specyfikacji i w [DECISIONS](DECISIONS.md) 116–120. Zmieniły się tylko dokumenty, instrukcja `spanish-checker` i `.gitignore`; kod, schemat paczki i `content/` są bez zmian. Testów aplikacji nie uruchamiano, narzędzia do treści jeszcze nie ma. Kolejność kroków: [ROADMAP](ROADMAP.md).

Krok CF-1, 2026-12-22: [narzędzie](tools/content-factory/README.md) odmienia 25 czasowników we wszystkich 20 kategoriach: 2635 form, 65 uzasadnionych wyłączeń i 2834 objaśnienia budowy. Paczka jest szkicem w `out/`, poza Git i poza aplikacją.

Wykonane testy:
- 123 testy narzędzia, z formami wpisanymi ręcznie. 72 formy i bloki talii startowej wychodzą identycznie, tak samo 8 form paczki Madryt.
- Paczka jest zgodna ze schematem v1 i powtarzalna co do bajtu. Bloki odtwarzają bezokolicznik i odpowiedź.
- Porównanie z angielskim Wikisłownikiem dla 25 czasowników i 21 próbnych: 2395 z 2398 pozycji jednakowych. Różnice to warianty Wikisłownika: *escripto*, *hay*, *pago*.
- Porównanie ze SpanishDict dla 25 czasowników: 2416 z 2442. Różnice to dodatkowe przyjęte warianty (*voy a levantarme*, *vayamos*) i *hay*.
- `spanish-checker`: wszystkie formy z przeglądu poprawne. Cztery fałszywe lub nieprecyzyjne reguły w objaśnieniach poprawiono i sprawdzono ponownie.

Niewykonane: *acabar de* i rozkazy zaimkowe w Wikisłowniku (nie ma ich w tym źródle), ocena osoby biegłej w hiszpańskim z Hiszpanii.

Partia 1, 2026-12-22: 25 czasowników w czterech czasach, w osobnych paczkach `content/czasowniki-25-*.json` ([decyzja](DECISIONS.md) 124). Razem 594 formy, 546 objaśnień budowy i 6 wyłączeń *haber* w perfecto. 72 formy powtarzają talię startową słowo w słowo. Paczki czekają na zatwierdzenie właściciela i nie są wbudowane w aplikację.

Wykonane testy:
- 133 testy narzędzia, 187 lokalnych testów aplikacji i lint, bez błędów.
- 223 testy na emulatorze (API 37) bez błędów, 1 pominięty: odsłuch wymagający głosu es-ES. Nowy test importuje cztery paczki po kolei: 289, 144, 288 i 294 nowe wpisy, bez zmian i konfliktów, a wcześniejsza ocena zostaje. Ponowny import niczego nie dodaje, a późniejszy Madryt nie zmienia haseł.
- Ręcznie na emulatorze: wybór pliku, podgląd, szkic i zatwierdzenie presente oraz perfecto, lista 25 haseł, tabela *levantarse*, wyłączenia *haber* i karta w rundzie.
- `spanish-checker` przeczytał wszystkie 522 nowe formy: bez błędów w formach i znaczeniach. Błędne zdanie w 23 objaśnieniach poprawiono i sprawdzono ponownie.

Niewykonane: import na telefonie właściciela, ocena osoby biegłej w hiszpańskim z Hiszpanii.

Prompty R02–R10, 2026-12-22 ([decyzje](DECISIONS.md) 126–128):

| Prompt | Wynik |
|---|---|
| R02 | Zasady źródeł były w rozdziale F. Doszedł rejestr z licencją, wersją i dozwolonymi operacjami oraz przypadki w H |
| R03 | Kontrola plików, manifest szkicu, zliczanie i ranking na danych próbnych. Prawdziwych korpusów nie pobrano |
| R04 | Silnik był gotowy. Doszło 10 czasowników i polecenie `compare` |
| R05 | Notki „O czasie” dla presente, imperfecto i perfecto w paczkach `czasowniki-25-*` |
| R06 | `content/granada-01.json`: 8 zdań dla 4 form. Zależą od czterech paczek `czasowniki-25-*` |
| R07 | Audyt `spanish-checker`: 240 form, notki i zdania bez błędów. Dwie reguły pisowni (*busqué*, *llegué*) były zbyt ogólne; po poprawce druga kontrola bez błędów |
| R08 | 35 ze 100 rodzin. Partia 2 w `content/czasowniki-26-35-*.json`: 240 form, 238 objaśnień, bez rang |
| R09 | Niewykonane: brak przyjętego progu 100, rankingu i kopii prywatnej (etap 12) |
| R10 | Polecenia `plan`, `draft` i `status`. Żadne nie zatwierdza ani nie publikuje |

Wykonane testy:
- 198 testów narzędzia, 187 lokalnych testów aplikacji i lint, bez błędów.
- Porównanie 46 czasowników z zapisanym Wikisłownikiem: 2395 z 2398 pozycji jednakowych, trzy różnice przyjęte wcześniej. Siedem nowych czasowników (*poder, querer, saber, venir, dar, ver, llegar*) nie ma zapisanych plików; ich presente, imperfecto, indefinido i imiesłów sprawdził na stronach Wikisłownika `spanish-checker`.
- Emulator (API 37), 223 testy w trzech przebiegach, bo pierwszy nie był czysty: 218 przeszło, 1 pominięty (głos es-ES), 4 z błędem. Trzy błędy dała aplikacja pozostawiona po ręcznym imporcie, czwarty to przekroczony czas zamykania ekranu. Po usunięciu aplikacji powtórzono obie klasy z błędami: 60 z 61 testów przeszło. Ostatni, `allTensesOpenFromTheBookAndReturnToIt`, był znany jako niestabilny; po poprawce czekania przeszedł trzy razy z rzędu. Jednego czystego przebiegu całości po poprawce nie było.
- Test importu wczytuje po kolei osiem paczek czasowników i zdania: 35 haseł, 834 formy, 784 objaśnienia, 4 notki i 8 zdań, bez konfliktów, a wcześniejsza ocena zostaje.

Ranking i pierwsza setka (CF-3), 2026-12-23 ([decyzje](DECISIONS.md) 129–132):
- Policzone źródła: COR92 (443 nagrania, 1,04 mln słów po oczyszczeniu, 153 034 czasowniki) i ParlaMint-ES 5.0 (450 posiedzeń, 22,5 mln słów, 2 989 074 czasowniki). Wynik, decyzje i cytowania: [tools/content-factory/ranking/](tools/content-factory/ranking/). Korpusy, model i Stanza są tylko w `private-data/`.
- Paczki `content/czasowniki-36-105-*.json`: 70 czasowników, 1664 formy, 1664 objaśnienia i 16 wyłączeń (*ocurrir*). Razem 105 czasowników, w tym cała pierwsza setka rankingu z jednym jawnym pominięciem (*aprobar*).
- `content/miejsca-w-rankingu-1-35.json` dopisuje pozycje 35 wcześniejszym czasownikom i niczego więcej nie zmienia.
- Kontrola próbek z korpusów, wykonana przez AI: właściwy bezokolicznik miało 98 ze 100 czasowników w każdym źródle, a wśród 100 słów odrzuconych z każdego źródła nie było pominiętego czasownika. Poza liczeniem zostało 1,7% słów COR92 oznaczonych jako czasownik (głównie *eh*) i 0,6% z ParlaMint.
- Porównanie z zapisanym Wikisłownikiem: 154 czasowniki, 8142 pozycje, bez niewyjaśnionych różnic. Wcześniejsze siedem bez plików też jest już porównane.
- `spanish-checker` w dwóch częściach przeczytał wszystkie 1664 formy i objaśnienia: bez błędów. Przyjęto dziewięć sugestii (osiem znaczeń i zdanie o zmianie i na y); druga kontrola zmienionych wpisów też bez błędów.
- Testy: 377 narzędzia, 187 lokalnych aplikacji i lint bez błędów. Emulator (API 37), jeden pełny przebieg na czystym urządzeniu: 223 testy, 222 przeszły, 1 pominięty (głos es-ES). Potem zmieniły się tylko opisy w paczkach, więc na ostatecznych plikach powtórzono testy lokalne i 11 testów importu, bez błędów. Test importu wczytuje wszystkie 14 plików: 105 haseł, 2498 form, 2448 objaśnień, 4 notki i 8 zdań.

400 czasowników do A2 i wczesnego B1, 2026-12-23 ([decyzje](DECISIONS.md) 134–136):
- `content/czasowniki-106-400-*.json`: 295 czasowników w presente, indefinido, imperfecto i perfecto. `czasowniki-1-400-futuro.json`: futuro simple dla wszystkich 400. `czasowniki-1-400-rozkazy.json`: rozkazy 342 czasowników. Dwie nowe notki „O czasie”.
- Porównanie z zapisanym Wikisłownikiem: 406 czasowników, 21 423 pozycje, bez niewyjaśnionych różnic. Nie obejmuje czasów złożonych i rozkazów z zaimkiem; te przeczytał tylko `spanish-checker`.
- `spanish-checker` w trzech częściach znalazł dwa błędy: znaczenie *aprobar* i liczbę mnogą *nevar*. Po poprawkach dwie kolejne kontrole zmienionych wpisów bez błędów.
- Testy: 663 narzędzia, 187 lokalnych aplikacji i lint bez błędów. Na emulatorze 11 testów importu: wszystkie 20 paczek po kolei dają 400 haseł, 13 576 form, 13 503 objaśnienia, 6 notek i 8 zdań, bez konfliktów. Pełnego zestawu testów na emulatorze nie powtarzano, bo kod aplikacji się nie zmienił.
- Ułożenie rundy z 400 haseł w sześciu kategoriach trwało na emulatorze 0,4–1,2 s (pięć prób).
- Telefon właściciela: aplikacja zaktualizowana bez utraty danych, potem na jego polecenie zaimportowane i zatwierdzone wszystkie 20 paczek z `content/` (bez Walencji). Baza po imporcie: 400 haseł, 13 576 form, 13 503 objaśnienia, 6 notek, 8 zdań, `integrity_check` bez błędów. Odpowiedzi, terminy powtórek i przerwana runda bez zmian.

Niewykonane: runda z 400 czasownikami na telefonie, ocena osoby biegłej w hiszpańskim z Hiszpanii.

## Zmiany W1–W6

2026-12-21 właściciel zatwierdził zmiany wymagań W1–W6 po porównaniu wzorców Z01–Z05 ze zrzutami i nagraniem ([mapa](docs/04-Inspiracja-wyglad.md), [decyzje](DECISIONS.md) 52–60). W1, W3, W4 i zwijane sekcje z W2 są już w kodzie.

| Zmiana | Wymagania | Kod | Odbiór właściciela |
|---|---|---|---|
| W1 · Karta | Uzgodnione | Gotowe | Przyjęte z M1 |
| W2 · Nawigacja | Uzgodnione | Zwijane sekcje i pasek z dwiema sekcjami gotowe; Ustawienia później | Przyjęte z M1, bez paska i Ustawień |
| W3 · Kilka osób w książce | Uzgodnione, zgoda na migrację 2026-12-21 | Gotowe, baza w wersji 2 | Przyjęte z M1; ocena układu książki na telefonie czeka |
| W4 · O czasie | Uzgodnione | Gotowe | Przyjęte z M1 |
| W5 · Wszystkie czasy | Uzgodnione | Gotowe (10) | Układ przyjęty 2026-12-22 |
| W6 · Lista i wyłączenia | Uzgodnione | Lista i wyszukiwanie (09b); wyłączenia w bazie i w doborze rund (11a), przełączniki, liczniki i filtry (11b) | Lista przyjęta 2026-12-22; przełączniki czekają |

## Odbiór M1

Właściciel przyjął M1 2026-12-22 na podstawie prób na emulatorze, przed próbą na telefonie ([decyzja](DECISIONS.md) 78). Wersja `e8583c3`, wariant próbny, API 37, dwa nowe profile emulatora. Próby ręczne w trybie samolotowym.

| Próba | Wynik |
|---|---|
| Testy lokalne | 118 z 118 |
| Testy na emulatorze | 117 przeszło, 1 pominięty: test prawdziwego głosu, bo profil nie miał głosu es-ES |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |
| Ręcznie: pierwsza runda i poprawka | 10 czasowników, osoby 2/2/2/2/1/1, 9 z 10; wróciła tylko pomylona forma. 11 prób, 10 kluczy, jeden termin |
| Ręcznie: książka w trakcie wpisu, obrót, tło, zakończenie procesu | Te same wiersze, wpis, kursor i pomoc; fokus na „Książka” |
| Ręcznie: jedna odpowiedź z pomocą i 9 samodzielnych | 9 z 10, jedna pomoc, jedna poprawka |
| Ręcznie: 320 dp z tekstem 200%, oba motywy | Wszystko osiągalne; z otwartą klawiaturą obejrzany tylko ciemny |
| Ręcznie: TalkBack, karta, ocena, książka i powrót | Kolejność jak na ekranie, bloki pominięte, reguła to jeden przystanek; mowy nie słuchano |

Niesprawdzone przy odbiorze: telefon, brzmienie wymowy, Android 8.0, szybkość (G02).

## Znaki czasów, Mapa czasów i siatka osób (2026-12-24)

[Decyzja](DECISIONS.md) 263. Baza, uprawnienia, biblioteki i `content/` bez zmian. W `docs/01-Wymagania.md` jedno zdanie w brzmieniu właściciela.

| Próba | Wynik |
|---|---|
| Testy lokalne (366), lint i kompilacja, także testów na emulator | Bez błędów, w tym nowy `TenseSignsTest`: 20 czasów na mapie i formy zgodne z tabelami oraz wbudowanymi paczkami. Lint ma jedno nowe ostrzeżenie: `modifier` stoi w `TenseTile` na końcu, jak w opisie etapu |
| Testy ekranów na symulowanym Androidzie (Robolectric), poza repozytorium, 183 testy | Nowe przechodzą: mapa i lista, 320 dp z tekstem 200% w obu motywach, zaznaczenie zestawu, brak znaku przy ukrytym czasie, `MasteryCardTest`. Siedem starszych nie przechodzi tam także bez tej zmiany. `permissionGivenAfterAnsweringUnlocksTheSwitch` raz przekroczył czas i dwa razy przeszedł po powtórzeniu |
| Emulator na `01e91e3`: `TenseGuideFlowTest`, `QuizFlowTest`, `PracticeFlowTest`, `VerbFlowTest`, `ProgressFlowTest`, `MasteryCardTest`, `MainActivityTest`, `GrammarNavigationTest` | 184 ze 185. Nie przeszedł `everythingIsReachableOnSmallScreenWithLargeText`: błąd testu z etapu o wygodzie karty, poprawiony tam w `e52f3f7` |
| Zrzuty: mapa w obu motywach i przy 320 dp z tekstem 200%, karta, quiz, „Postępy”, „Mapa opanowania” | Obejrzane, nic nie jest ucięte |

- Na ekranie węższym niż 360 dp i przy tekście powyżej 130% karta nie ma znaku ani siatki, bo zasłoniłyby zaimek. Mapa ma wtedy jedną kolumnę.
- `spanish-checker` potwierdził 20 form z mapy i ich miejsca. Zgłosił nagłówek „Gdyby…” nad *condicional* (po *si* stoi *subjuntivo*) i niepełną notkę o *hablara*. Za zgodą właściciela (2026-12-25) nagłówek to „Co by było, gdyby…”, a notka mówi też o teraźniejszości: *ojalá hablara ahora*. Po tej zmianie `TenseGuideFlowTest` przeszedł na emulatorze 8 z 8 (`5db7793`).

Niewykonane: TalkBack.

Wymagające właściciela: czytelność znaków 32–40 dp na Pixelu 8 Pro w obu motywach.

## Wygoda karty i akcent na samogłosce (2026-12-24)

[Decyzja](DECISIONS.md) 262. Baza zostaje w wersji 7, bez nowych uprawnień i bibliotek. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny. W `docs/01-Wymagania.md` tylko zmiany w brzmieniu właściciela.

| Próba | Wynik |
|---|---|
| Testy lokalne, lint i kompilacja, także testów na emulator | Bez błędów, w tym nowy `AccentToggleTest` i kontrast samogłosek w `PaletteContrastTest` |
| `PracticeFlowTest`, `QuizFlowTest`, `MainActivityTest`, `GrammarNavigationTest` na symulowanym Androidzie (Robolectric), poza repozytorium | Nowe testy przechodzą. Sześć starszych nie przechodzi tam także bez tej zmiany: trzy czekają na prawdziwą klawiaturę, jeden na obrót telefonu, dwa to `accentCanBeCorrectedOnce` i `bookSwitchesTheFormOffAndMarksTheVerb` |
| Emulator, commit 99d9f34: `PracticeFlowTest`, `QuizFlowTest`, `MainActivityTest`, `GrammarNavigationTest` | 134 ze 135. Zawiódł `everythingIsReachableOnSmallScreenWithLargeText`, bo test nie przewijał strony do paska akcentu; po poprawce testu (e52f3f7) 2 z 2 |
| Emulator, po połączeniu z PR 76 i 77 (na gałęzi PR 80, commit 01e91e3) | Te same klasy: 144 ze 145, zawiódł tylko ten sam test, jeszcze bez poprawki |
| Zrzuty: 320, 360, 411 i 448 dp, tekst 100–200%, oba motywy | Obejrzane, nic nie jest ucięte |

Niewykonane: TalkBack, prawdziwy telefon.

Wymagające właściciela: Pixel 8 Pro z prawdziwym Gboardem w obu motywach, TalkBack na pasku akcentu.

Ograniczenie: na niższym telefonie (ok. 411 × 860 dp) dłuższa reguła i przykład po wyborze opcji stoją pod przyciskami, trzeba do nich przewinąć.

## Szlify UX i podgląd dnia na mapie aktywności

2026-12-25 ([decyzja](DECISIONS.md) 312). Pięć pozycji z TODO, trzy brakujące znaki czasów i wybór dnia na mapie aktywności. Wersja bazy się nie zmienia. Uprawnienia, `docs/`, `content/` i `APPROVED_*` bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Wykonane w chmurze:
- 485 testów lokalnych, lint i kompilacja, także testów na emulator, bez błędów, po połączeniu z PR 93–97, 99 i 104.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `SectionBarTest`, `TenseGuideFlowTest`, `GrammarFlowTest`, `DominoFlowTest`, `QuizFlowTest`, `ProgressFlowTest` i nowy `HardestFormTest` przeszły. W `PracticeFlowTest` nie przeszły cztery testy, które nie przechodzą tam także bez tych zmian: trzy czekają na prawdziwą klawiaturę, czwarty to `bookSwitchesTheFormOffAndMarksTheVerb`. Trzy inne nie przeszły tylko w długim przebiegu, a osobno przeszły.
- Zrzuty: tabela końcówek, dolny pasek i mapa aktywności na 320 dp z tekstem 200% oraz na 411 dp, każdy ekran w jednym lub dwóch motywach.

Wykonane na emulatorze, na `3031090` (przed połączeniem z PR 97): `SectionBarTest`, `TenseGuideFlowTest`, `GrammarFlowTest`, `DominoFlowTest`, `PracticeFlowTest`, `QuizFlowTest`, `ProgressFlowTest`, `HardestFormTest` i `MainActivityTest`, 228 z 229.
- `PracticeFlowTest.longWordIsScrolledWhileTheOtherKeysStay` nie przeszedł, a w dwóch powtórkach raz przeszedł i raz nie. Po ustaniu przewijania układ jest dobry przy klawiaturach od 340 do 460 dp (sprawdzone w Robolectric). Prawdopodobnie test ścigał się z otwieraną klawiaturą, bo linia „Czas” obniżyła klawisze. Test używa teraz klawiatury o stałej wysokości, jak sąsiednie. Powtórka na `3182c92`, po połączeniu z PR 97: ten test 5 z 5 z rzędu, a całe `PracticeFlowTest` i `MainActivityTest` 124 z 124, bez pominiętych. Na `9ee6089`, po połączeniu z PR 99 i 104: `DominoFlowTest` 16 z 16, a `changedTileComesBackIntoView` 3 z 3 z rzędu.
- „Wpisuję” na 320 dp z tekstem 200%, oba motywy: „Czas: …”, pole, znaki i komunikat widać razem, a z „Sprawdź” tylko górną krawędź. Wcześniej „Sprawdź” było widać od razu. Zostaje do oceny właściciela.
- Suwak czasu na 320 dp z tekstem 200%, oba motywy: skrajne godziny mają odstęp od ramki.

Niewykonane: telefon, TalkBack.

Różnice wobec opisu etapu:
- W przypiętej kolumnie zaimki są mniejsze, gdy najdłuższy nie mieści się w 42% szerokości. Inaczej *nosotros* i *ustedes* łamały się w środku słowa.
- Wysokość wierszy mierzy `onSizeChanged` zamiast `onGloballyPositioned`, bo to drugie działa przy każdym przesunięciu tabeli.
- Przy tekście powyżej 130% liczba odpowiedzi stoi nad przyciskami dni, a nie między nimi.
- Skrajne godziny w Suwaku czasu są dosunięte do brzegów tylko wtedy, gdy podpisy nie mieszczą się w jednym rzędzie. Przy zwykłym tekście nie dotykają ramki, a dosunięte nie stałyby pod swoimi kreskami.
- Test przeciągania w Suwaku czasu szuka osi przed każdym gestem, bo ekran przewija się teraz do zdania.

Wymagające właściciela: wygoda na 320 dp z tekstem 200% w obu motywach, mapa aktywności z TalkBackiem i pole „Wpisuję” z otwartym Gboardem na Pixelu 8 Pro.

## Postępy i „Mądre powtórki”

2026-12-25 ([decyzja](DECISIONS.md) 314). Wskaźniki, pasek A1–C2, sortowanie i start rundy z wiersza czasu oraz ekran `progress/smart`. Wersja bazy, DataStore, uprawnienia, biblioteki, `content/` i `APPROVED_*` bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny. W `docs/01-Wymagania.md` dopisano tylko jedno zdanie w brzmieniu właściciela.

Wykonane w chmurze:
- 480 testów lokalnych (przed połączeniem z PR 97, 98 i 101), lint bez błędów i kompilacja, także testów na emulator.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `StatsDaoTest`, `ProgressFlowTest`, `SmartPracticeFlowTest`, `ConfusionFlowTest` i `SessionRepositoryTest` przeszły. W `MainActivityTest` nie przeszedł tylko `turnedPhoneKeepsTheQueryAndTheSections`, czyli znane ograniczenie symulacji. W `VerbFlowTest` nie przeszedł `unfoldingATenseReadsOnlyThatOneUntilTheLibraryChanges`, który nie przechodzi tam także bez tych zmian, a `narrowDarkScreenWithLargeTextReachesEverything` nie przeszedł w długim przebiegu, a osobno przeszedł.
- Zrzuty obu ekranów w obu motywach na 411 dp oraz na 320 dp z tekstem 200%.

Emulator, na `9ae72f2`: `StatsDaoTest`, `SessionRepositoryTest`, `ProgressFlowTest`, `SmartPracticeFlowTest`, `VerbFlowTest`, `ConfusionFlowTest` i `MainActivityTest`, 124 z 124. Po połączeniu z odtwarzaniem kopii, na `c95da57`: `MainActivityTest` i `SmartPracticeFlowTest`, 27 z 28. `roundsStartFromTheProgressAndLeadBackToIt` nie przeszedł w 2 z 3 uruchomień, bo stukał „Zakończ rundę”, zanim „Dzisiaj” odczytało nową rundę. Błąd odtworzono w Robolectric z opóźnionym odczytem, a poprawiony test tam przeszedł, na emulatorze 5 z 5 na `245130e`. Po połączeniu z PR 98, na `b3e8394`: `ProgressFlowTest` i `MainActivityTest`, 33 z 34. `restoredBackupBringsTheRoundBack` nie doczekał się zapisu kopii w 30 s. W porównaniu na zmianę nie przeszedł też raz na `main` (`eba3669`), a zapis trwa tam 26–30 s, więc trzy kroki z kopią mają teraz limit 90 s. Na `a00c999`, 36 z 37: test rund znowu nie przeszedł. Przyczyną był błąd aplikacji: „Dzisiaj” po powrocie przez chwilę pokazuje rundę zastąpioną z „Postępów” i „Zakończ rundę” nic wtedy nie robiło. Teraz kończy tę rundę, która jest otwarta (`EndRoundTest`), a test stuka od razu, bez czekania. Na `a00ed39`: `EndRoundTest` i `MainActivityTest` 22 z 22, a test rund dodatkowo 5 z 5. `StatsDaoTest` (16 z 16) i `ProgressFlowTest` (13 z 13) przeszły na `2714a64`. „Dzisiaj” czyta przy okazji tylko serię i najtrudniejszą formę zamiast całych „Postępów”.

Niewykonane: telefon, TalkBack.

Zasady szacunku i zachowania:
- Każdy czas danego poziomu waży tyle samo, przewodniki dają 20% wyniku, a forma w nauce liczy się za 0,35 formy pewnej. Poziom B2 obejmuje też 5 czasów, których nie ma jeszcze w aplikacji, więc dziś nie dojdzie do 100%.
- Próg 80% w wierszu czasu czytnik ekranu dostaje jako stan wiersza, a nie jako opis zastępujący jego tekst.
- „Odśwież wszystkie wygasające” pojawia się od dwóch takich czasów. Przy jednym robiłby to samo co przycisk czasu.
- Każda runda rozpoczęta w „Postępach”, także „Powtórz błędy”, wraca do „Postępów”.

Wymagające właściciela: Pixel 8 Pro w obu motywach (wskaźniki, pasek A1–C2, trzyczęściowy pasek błędów) i TalkBack.

## Grafiki w przewodnikach

2026-12-26 ([decyzja](DECISIONS.md) 340). Po jednej grafice w 11 przewodnikach, wybranych przez właściciela ze szkiców. Dotychczasowe teksty przewodników, `docs/`, baza i uprawnienia są bez zmian.

Wykonane w chmurze:
- 537 testów lokalnych, lint bez błędów i kompilacja, także testów na emulator.
- `GrammarFlowTest` (z 4 nowymi testami), `GrammarNavigationTest` i `GuideHubFlowTest` w Robolectric, bez błędów. To nie zastępuje emulatora.
- Obejrzane zrzuty każdej grafiki: 411 dp w obu motywach, 360 dp z tekstem 115% i 320 dp z tekstem 200%.
- `spanish-checker`: 2 błędy i 5 uwag, poprawione poza jedną (*la carpeta* zostaje wśród słów podobnych do polskich, z dopiskiem „ang.”); ponowna kontrola bez błędów.

Na emulatorze (2026-12-26, po scaleniu): `GrammarFlowTest` i `GrammarNavigationTest` bez błędów. `GuideHubFlowTest` nie był tam uruchamiany.

Wymagające właściciela: obejrzenie grafik na Pixelu 8 Pro w obu motywach i TalkBack.

## Przewodniki gramatyczne, fala 2

2026-12-25 ([decyzja](DECISIONS.md) 300). Pięć nowych plików w `content/grammar/`, napisanych od zera. `docs/`, baza (wersja 7) i uprawnienia są bez zmian. Właściciel przyjął treść 2026-12-25, więc w kodzie aplikacji doszło tylko 5 skrótów w `APPROVED_GUIDES`.

Wykonane w chmurze:
- 437 testów lokalnych, lint i kompilacja, także testów na emulator, bez błędów.
- Test przewodników w narzędziu do treści, 4 z 4. Pozostałych testów narzędzia nie powtarzano, bo jego kod się nie zmienił.
- Formy czasowników sprawdzone przez `factory show`.
- `spanish-checker`: 2 błędy i 12 uwag, wszystkie uwzględnione; ponowna kontrola całości bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `GrammarFlowTest`, `GrammarNavigationTest` i `GuideHubFlowTest`, bez błędów.

Wykonane na emulatorze, razem z falą 1 i poprawką przewijania Poradnika:
- `GrammarFlowTest`, `GrammarNavigationTest`, `GuideHubFlowTest`, `ScreenColumnTest` i `MainActivityTest`: 58 z 58, bez powtórek.
- Przegląd 5 nowych przewodników na 411 dp w jasnym motywie, a „Muy czy mucho” także w ciemnym: wszystko się mieści. Napisu „Szkic do sprawdzenia” nie ma przy żadnym z 20.
- 320 dp z tekstem 200%, „Zdania z si”: tabele się mieszczą, a końcówki od ramki „Condicional tylko raz” nie obejrzano.

Niewykonane: telefon, TalkBack.

## Przewodniki gramatyczne, fala 1

2026-12-25 ([decyzja](DECISIONS.md) 299). Dziesięć nowych plików w `content/grammar/`, napisanych od zera. Z serwisu SpanishDict przeczytano tylko listę tytułów tematów, bez treści przewodników. Pięć dotychczasowych przewodników, `docs/`, baza (wersja 7) i uprawnienia są bez zmian. Właściciel przyjął treść 2026-12-25, więc w kodzie aplikacji doszło tylko 10 skrótów w `APPROVED_GUIDES`.

Wykonane w chmurze:
- 437 testów lokalnych, lint i kompilacja, także testów na emulator, bez błędów.
- 880 testów narzędzia do treści, bez błędów.
- Formy czasowników sprawdzone przez `factory show`.
- `spanish-checker`: 7 błędów i 19 uwag w pierwszej kontroli. Błędy poprawiono, uwagi uwzględniono; ponowna kontrola i kontrola ostatnich zmian bez błędów. Ramka o *tener* ma brzmienie zaproponowane przez kontrolę, za zgodą właściciela.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `GrammarFlowTest`, `GrammarNavigationTest` i `GuideHubFlowTest`, bez błędów, także na 320 dp z tekstem 200%.

Wykonane na emulatorze, przed połączeniem z poprawką przewijania Poradnika (PR 89):
- `GrammarFlowTest`, `GrammarNavigationTest` i `GuideHubFlowTest`: 36 z 36, bez powtórek.
- Przegląd 10 nowych przewodników na 411 dp w jasnym motywie: wszystko się mieści, a napisu „Szkic do sprawdzenia” nie ma w żadnym z 15.
- 320 dp z tekstem 200%, dwa przewodniki: nic się nie ucina, ale przewijania jest dużo.

Niewykonane: ciemny motyw, telefon, TalkBack.

Różnica wobec opisu etapu: *el puente* i „ten most” mają ten sam rodzaj, więc w tabeli różnic z polskim stoi jako wyjątek, a zamiast „ten samochód” jest „to auto”.

## Kreator i zapisane zestawy

2026-12-25, [decyzje](DECISIONS.md) 315–317. „Zmień zestaw” w dwóch krokach, wybór wielu czasowników i typu zmiany formy, zapisane zestawy i własne listy. Baza przechodzi z wersji 8 do 9: dochodzą tylko puste tabele `saved_sets` i `verb_lists`. Bez nowych uprawnień, bibliotek i treści hiszpańskiej.

Wykonane testy:
- 484 testów lokalnych, lint oraz kompilacja wersji próbnej i codziennej.
- Próba ekranów i bazy bez emulatora, w kopii poza repozytorium (Robolectric): `SavedSetsRepositoryTest`, `LibraryRepositoryTest`, `BackupTest`, `RestoreTest`, `PracticeSetFlowTest`, `VerbFlowTest` oraz test zestawu z `MainActivityTest`. Okno nazwy było tam zastąpione arkuszem, bo to środowisko zawiesza się na polu tekstowym w oknie. Jeden test `VerbFlowTest` nie przechodzi tam od dawna.
- Zrzuty ekranu w obu motywach oraz przy 320 dp i tekście 200%.
- Emulator (2026-12-26): 273 z 276 testów, w tym migracja 8 → 9 i okno nazwy. Jeden błąd był prawdziwy: klawiatura zasłaniała znaleziony czasownik w arkuszu, co poprawiono. Dwa miały zbyt ostry próg wysokości.
- Po poprawkach na emulatorze przeszły `PracticeSetFlowTest` i `MainActivityTest`. Dwa niestabilne testy czekają teraz na koniec ruchu klawiatury i przeszły po 5 razy z rzędu. Szukanie, „Nowa lista” i „Edytuj” sprawdzono też ręcznie.

Wymagają właściciela: TalkBack i wygoda arkuszy na telefonie ([TODO](TODO.md)).

## Kopia prywatna: odtwarzanie

2026-12-25 ([decyzje](DECISIONS.md) 303–306). Baza przechodzi z wersji 7 do 8: dochodzi tylko pusta tabela `pending_restore`. `docs/01-Wymagania.md`, `content/`, uprawnienia i biblioteki bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Sprawdzone:
- Testy lokalne: 463 z 463. Lint bez nowych błędów, wersja próbna i release kompilują się.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `RestoreTest` 18 z 18, `BackupTest` 16 z 16, `BackupFlowTest` 19 z 19 (także 320 dp z tekstem 200% w obu motywach), `SettingsRepositoryTest`, `ReminderFlowTest`, `GrammarNavigationTest` i testy importu.
- Tam też próba z rozdziału G03 w całej aplikacji (`MainActivityTest.restoredBackupBringsTheRoundBack`): zapis na trzeciej karcie, dalsza nauka, odtworzenie i „Wznów · karta 3/10” z tym samym pytaniem.
- Na emulatorze (`2d829ae`): 82 z 82, w tym migracja 7 → 8 i próba G03 w całej aplikacji. Wcześniej próba G03 nie przeszła, bo sprawdzanie trwało ponad 30 s; teraz plik jest czytany raz zamiast dwa razy, a wiersze trafiają do bazy grupami.
- Na emulatorze (`fe365a7`), po zmianie przewijania podglądu: `BackupFlowTest` i próba G03, 20 z 20. Ręcznie: odtworzenie po odinstalowaniu z „Wznów · karta 3/10” i tą samą kartą, motywem i przewodnikiem, rezygnacja, zapis obecnej kopii z podglądu, odmowa przy uciętym pliku oraz 411 i 320 dp w obu motywach.
- Czas na emulatorze, kopia 25 MB: sprawdzanie 16–25 s w wersji próbnej i 13–30 s w codziennej, zastępowanie 14–25 s i 6–20 s. Komputer był obciążony, stąd rozrzut. Przed przyspieszeniem wersja próbna potrzebowała 48–54 s i 27–32 s.

Niewykonane: pomiar i odsłuch z TalkBackiem na telefonie. Na telefonie właściciela niczego nie odtwarzano.

## Kopia prywatna: eksport

2026-12-25 ([decyzje](DECISIONS.md) 301 i 302). Baza, uprawnienia, biblioteki i `content/` bez zmian. W `docs/01-Wymagania.md` jedno zdanie w brzmieniu właściciela.

Format: nagłówek, `settings`, `guide_progress`, wiersze 22 tabel i `end`. Długie teksty są czytane porcjami, bo Android nie czyta naraz wiersza większego niż ok. 2 MB.

Reguła na przyszłość: nowa tabela i nowy klucz w obu plikach DataStore wchodzą do kopii same. Zmiany eksportu wymaga kolumna innego typu niż `INTEGER` i `TEXT`, nowy typ ustawienia oraz nowy plik DataStore. Tabela z niedozwoloną kolumną przerywa eksport błędem.

Wykonane w chmurze:
- 452 testy lokalne, lint bez nowych ostrzeżeń, kompilacja debug, release i testów na emulator.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `BackupTest` i `BackupFlowTest`, 26 z 26. Kopia całej wbudowanej biblioteki ma tam 25 MB i powstaje w ok. 2 s.
- Na tym samym Androidzie 55 starszych testów (`MainActivityTest`, `ReminderFlowTest`, `ImportFlowTest`, `PackImportTest`, repozytoria ustawień i przewodników): 53 przeszły. Obrotu telefonu nie da się tam sprawdzić, a `startScreenShowsPracticeAndTrialBuild` przekroczył czas przy obciążonej maszynie i przeszedł po powtórzeniu.
- Zrzuty karty w obu motywach na 411 dp i na 320 dp z tekstem 200%.

Emulator na `b90efdb`: `BackupTest`, `BackupFlowTest`, `MainActivityTest`, `ReminderFlowTest`, `SettingsRepositoryTest`, `DataStoreGuideProgressRepositoryTest` i `ImportFlowTest`, 74 z 74 bez powtórek. Ręcznie: zapis przez systemowe okno do Pobranych, rezygnacja, obrót i zmiana motywu przy otwartym oknie, ubicie procesu pod oknem, runda z wpisanym tekstem i wersja release podpisana kluczem debug, wszystko poprawnie. W sprawdzonym dzienniku aplikacji nie ma treści, nazwy pliku ani adresu; dziennika z pierwszego zapisu nie sprawdzono.

Od stuknięcia do okna wyboru mijało na emulatorze 12,5–13,8 s w wersji debug i 4,4 s w release (jeden pomiar), przy kopii 25 MB.

Wymagające właściciela: zapis na telefonie do jego pamięci i na dysk w chmurze, TalkBack.

## Poradnik

2026-12-25 ([decyzje](DECISIONS.md) 294–296). Piąta zakładka zastępuje listę „Gramatyka” i menu „Przewodniki i import” w Bibliotece. Baza zostaje w wersji 7, a uprawnienia, plik `settings`, `content/` i `APPROVED_GUIDES` bez zmian. W `docs/01-Wymagania.md` zmieniono tylko pięć miejsc wskazanych przez właściciela.

Wykonane w chmurze:
- 435 testów lokalnych, lint i kompilacja, także testów na emulator, bez błędów. Lint nie ma nowych ostrzeżeń.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `GuideHubFlowTest`, `DataStoreGuideProgressRepositoryTest`, `SectionBarTest`, `TenseGuideFlowTest`, `GrammarFlowTest`, `GrammarNavigationTest`, `LibraryFlowTest`, `MainActivityTest`, `ConfusionFlowTest` i `AllyNavigationTest`. Nie przechodzi tylko `turnedPhoneKeepsTheQueryAndTheSections`, bo obrotu telefonu nie da się tam sprawdzić.
- Zrzuty obejrzane na 411 dp w obu motywach, na 360 i 320 dp oraz na 320 dp z tekstem 200%.

Emulator na `70fab60`: `SectionBarTest`, `MainActivityTest`, `LibraryFlowTest`, `TenseGuideFlowTest`, `GrammarFlowTest`, `GrammarNavigationTest`, `GuideHubFlowTest`, `DataStoreGuideProgressRepositoryTest`, `ConfusionFlowTest`, `AllyNavigationTest` i `DominoNavigationTest`, 111 ze 111 testów bez powtórek i pominięć, razem z obrotem telefonu. Obejrzano tam zakładkę w obu motywach: na 411 dp podpisy paska stoją w jednym rzędzie, a na 320 dp z tekstem 200% w trzech, bez łamania w słowie i ucinania.

Zauważone na emulatorze: pasek w trzech rzędach zajmuje ok. 1/3 ekranu 320 dp (niepoprawione), a zmiana motywu przy otwartym Poradniku przewijała go na górę (2 na 2 próby). To drugie poprawiono w osobnym PR za zgodą właściciela z 2026-12-25: ekran czeka chwilę na przewodniki, bo bez kafelków strona była za krótka na zapisaną pozycję. Dwa nowe testy, `placeSurvivesARestart` i `guidesKeepTheirPlaceAfterRecreation`, na symulowanym Androidzie nie przechodzą bez poprawki, a z nią przechodzą. Emulator na `8721edd`: `MainActivityTest`, `GuideHubFlowTest` i `GrammarNavigationTest`, 36 z 36, ale ręczna próba pokazała, że z samego dołu lista cofa się o ok. 130 dp. Nowa aktywność poznaje wysokość pasków dopiero po pierwszych klatkach, więc `ScreenColumn` przez chwilę pilnuje teraz zapisanego miejsca. Dotyczy to wszystkich ekranów, które go używają. Sprawdzają to `ScreenColumnTest` i ten sam `guidesKeepTheirPlaceAfterRecreation`, teraz z samego dołu. Emulator na `abd42d0`: `MainActivityTest`, `ScreenColumnTest`, `GuideHubFlowTest`, `GrammarNavigationTest`, `GrammarFlowTest`, `TenseGuideFlowTest`, `QuizFlowTest` i `PracticeFlowTest`, 195 ze 195. Ręcznie na 411 dp: lista zostaje w miejscu po zmianie motywu z dołu, znad dołu i ze środka oraz po obrocie tam i z powrotem. Przy zmianie motywu z samego dołu przez dwie klatki nagrania widać przeskok.

Niewykonane: telefon, TalkBack.

Różnice wobec opisu etapu: „Indefinido vs imperfecto” ma sześć sekcji, bo doszedł Suwak czasu. „przesz” znajduje osiem czasów, a nie cztery jak na makiecie, bo opis etapu nadaje słowo „przeszły” ośmiu. Na 360 dp skróty czasów stoją 2 × 2, przyciski jeden pod drugim, a „Przeczytane” pod tytułem kafelka, bo obok siebie by się nie zmieściły.

## Nawigacja w Poradniku

2026-12-25 ([decyzja](DECISIONS.md) 310). Zbiorczy postęp i filtr nieprzeczytanych, szukanie w ramkach i tabelach ze skokiem do sekcji, przyciski sekcji, pasek czytania i „Dalej w dziale”. Baza zostaje w wersji 7, a uprawnienia, biblioteki, `guide_progress`, `content/` i `APPROVED_GUIDES` bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny. W `docs/01-Wymagania.md` zmieniono tylko wiersz „Poradnik”, w brzmieniu właściciela.

Wykonane w chmurze:
- Testy lokalne, lint i kompilacja, także testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `GuideHubFlowTest`, `GrammarFlowTest`, `GrammarNavigationTest`, `ScreenColumnTest` i `MainActivityTest`. Nie przechodzi tylko `turnedPhoneKeepsTheQueryAndTheSections`, bo obrotu telefonu nie da się tam sprawdzić.
- Zrzuty obejrzane na 411 dp w obu motywach i na 320 dp z tekstem 200%.

Emulator na `42d3a57`, z 15 przewodnikami: te same pięć klas, 72 z 72 bez powtórek i pominięć. Ręcznie na 411 dp: „aburrido” otwiera „Ser vs estar” na sekcji z przymiotnikami, obrót tam i z powrotem zachowuje miejsce, a pasek czytania stoi tuż pod paskiem stanu w obu motywach. Po wciągnięciu 5 przewodników fali 2 i eksportu kopii powtórzono tylko testy lokalne i Robolectric.

Niewykonane: telefon, TalkBack.

Różnice wobec opisu etapu: przywracanie przewinięcia pyta o zgodę przy każdym ruchu (`canRestore`), a nie dostaje jej raz jako wartość, bo inaczej mogłoby cofnąć skok, zanim ekran się przerysuje. Filtr czyści się też po odznaczeniu jedynego przeczytanego przewodnika. Liczniki działów liczą również przewodniki ukryte filtrem.

## Suwak czasu

2026-12-25 ([decyzja](DECISIONS.md) 293). Nowy blok `timeline` w `grammar-v1` i sekcja „Suwak czasu” w przewodniku „Indefinido vs imperfecto”. Baza zostaje w wersji 7, a uprawnienia, `docs/` i pozostałe cztery przewodniki bez zmian. Właściciel przyjął treść 10 scen, więc nowy skrót przewodnika jest w `APPROVED_GUIDES`.

Wykonane w chmurze:
- Testy lokalne: 396 z 396 po wpisaniu skrótu. Lint i kompilacja, także testów na emulator, bez błędów.
- Testy narzędzia do treści: 880, bez błędów.
- 30 wyróżnionych form zgodnych z `factory show`.
- `spanish-checker` trzy razy: formy bez błędów. Poprawiono jedno objaśnienie i etykiety zdarzeń, a scenę z pociągiem napisano od nowa; ostatnia kontrola bez uwag.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `GrammarFlowTest` (17, w tym usunięty potem test napisu „Szkic do sprawdzenia”) i `GrammarNavigationTest` (4), w tym przeciąganie, odtworzenie stanu i 320 dp z tekstem 200% w obu motywach.
- Zrzuty obejrzane w obu motywach.

Emulator na `4027054`, przed wpisaniem skrótu: `GrammarFlowTest` i `GrammarNavigationTest`, 21 z 21. Ręcznie: przeciąganie w bok i przewijanie strony nie przeszkadzają sobie, także przy 320 dp z tekstem 200%.

Niewykonane: telefon, TalkBack, odsłuch prawdziwym głosem.

## Sojusznik czy zdrajca?

2026-12-25 ([decyzje](DECISIONS.md) 290 i 291). Baza zostaje w wersji 7, uprawnienia i schemat paczki bez zmian. Właściciel przyjął treść 40 kart, więc jej skrót jest w `APPROVED_EXERCISES`.

Wykonane w chmurze:
- Testy lokalne, lint i kompilacja, także testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `AllyFlowTest`, `AllyNavigationTest` i `QuizFlowTest`. Pierwszy przebieg wykrył błąd w dwóch testach dużego tekstu; po poprawce testu oba przeszły.
- `spanish-checker` przeczytał 40 kart dwa razy. Jedno objaśnienie poprawiono, trzy uściślono, druga kontrola bez błędów.
- Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Emulator na `fe5269c`: `AllyFlowTest`, `AllyNavigationTest`, `QuizFlowTest` i `PracticeFlowTest`, 125 ze 125 testów. Pełny zestaw na `bd2894a`, po połączeniu z PR 78, 80 i 81: 478 z 480 przeszło. Pominięty `InstalledVoiceTest`, bo emulator nie ma głosu es-ES. Nie przeszedł `ReminderFlowTest.notificationSpeaksAboutTodayAndDisappearsWhenHidden`: według wątku prowadzącego emulator to wyścig w teście, poprawiany w PR 83.

Niewykonane: telefon, TalkBack, odsłuch prawdziwym głosem.

## Domino

2026-12-25 ([decyzja](DECISIONS.md) 292). Baza zostaje w wersji 7, uprawnienia, biblioteki i schemat paczki bez zmian. Formy czasowników pochodzą z `LibraryRepository.verbEntry`; zdanie, do którego brakuje czasownika lub formy, jest pomijane. Właściciel przyjął treść 25 wzorów (125 par zdań), siatki osób i chwilę pokazania „Dlaczego?”, więc skrót pliku jest w `APPROVED_EXERCISES`.

Różnice względem polecenia:
- Zamiast `SpanishKeys`, którego już nie ma (decyzja 262), pod polem stoi pasek akcentu z ekranu „Ćwicz”.
- Siatki osób z makiety są użyte, bo są już w aplikacji (decyzja 263).
- „Dlaczego?” widać dopiero po rozwiązaniu, a nie po pierwszym sprawdzeniu jak na makiecie. Wcześniej zdradzałoby pułapki.

Wykonane w chmurze:
- 408 testów lokalnych, lint i kompilacja, także testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `DominoFlowTest`, `DominoNavigationTest`, `AllyNavigationTest` i `QuizFlowTest` przeszły.
- `spanish-checker` przeczytał 25 wzorów i 125 par zdań. Błędów nie znalazł, uwagi naniesiono. Druga kontrola całości i trzecia, dwóch ostatnio zmienionych wzorów, bez błędów.
- Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Emulator na `9fac0c5`: `DominoFlowTest`, `DominoNavigationTest`, `AllyNavigationTest`, `PracticeFlowTest` i `QuizFlowTest`, 145 ze 146 testów. `DominoFlowTest.formCanBeTypedAndItsAccentPutWithTheBar` raz nie przeszedł, a w dwóch powtórkach przeszedł. Prawdopodobna przyczyna to stuknięcie w kafelek, zanim klawiatura przestała przesuwać ekran. Od tego czasu „Wstaw” zamyka klawiaturę, „Wpisuję” od razu ją otwiera, a test czeka, aż ekran się zatrzyma.

Powtórka na `4558e8a`, po tej poprawce: `DominoFlowTest` i `DominoNavigationTest`, 14 z 14 testów, a wcześniej zawodny test przeszedł 3 na 3. Klawiatura sprawdzona ręcznie w jasnym motywie, także przy 320 dp z tekstem 200%. Samego połączenia z Suwakiem czasu nie uruchamiano na emulatorze; testy lokalne (416), lint i kompilacja przeszły.

Test z wpisywaniem formy raz padł jeszcze na `588e053` (brak „Dobrze!”), a dwie powtórki przeszły. Prawdziwa klawiatura otwiera się na emulatorze po losowym czasie i odsuwa przyciski spod stuknięć testu. `DominoFlowTest` nie otwiera jej więcej, tak jak `QuizFlowTest`. Kod aplikacji bez zmian: na symulowanym Androidzie „Sprawdź ponownie” rusza się tylko, gdy zasłania je jeszcze zamykana klawiatura, a potem stoi w miejscu. Emulator na `ce4ab82`: `DominoFlowTest` 12 z 12, a ten test pięć razy z rzędu 5 z 5. Po dołączeniu odsyłaczy do przewodników 15 testów tej klasy przeszło na symulowanym Androidzie, bez powtórki na emulatorze.

Niewykonane: telefon, TalkBack, odsłuch prawdziwym głosem.

## Ścieżka nauki

2026-12-25 ([decyzja](DECISIONS.md) 319). Baza przechodzi z wersji 9 do 10: nowa tabela `course_progress`, pozostałe bez zmian. Uprawnienia, biblioteki, `content/` i skróty `APPROVED_*` bez zmian. W specyfikacji są tylko dwa dopisane zdania z polecenia.

Różnice względem polecenia:
- Poziom 30 nazywa się „oboczności i wyjątki”, a nie „i 6 wyjątków”, bo wyjątkiem jest też *saber* (*sepa*).
- Kamienie nie losują zdań z tematu „Subjuntivo vs indicativo”, bo wymagają wyboru trybu, a nie samej formy.
- Zapis rundy pamięta, czy to zaliczenie poziomu. Dzięki temu wznowiona runda zalicza się tak samo jak nieprzerwana.
- Polskie tłumaczenie zdania widać dopiero po sprawdzeniu, zgodnie ze specyfikacją.

`spanish-checker` sprawdził wszystkie lekcje dwa razy. Nie znalazł błędnych form ani akcentów, a zbyt ogólne objaśnienia poprawiono po obu raportach. Trzecie sprawdzenie zmienionych lekcji nie dało uwag.

Wykonane w chmurze:
- 496 testów lokalnych, lint bez błędów i nowych ostrzeżeń, kompilacja wersji próbnej i testów na emulator.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `CourseFlowTest`, `SessionRepositoryTest`, `ReviewRepositoryTest`, `StatsDaoTest`, `BackupTest`, `RestoreTest` i `MainActivityTest`, 137 ze 138 testów. Nie działa tam `MainActivityTest.turnedPhoneKeepsTheQueryAndTheSections`, tak samo jak przed tą zmianą. Cztery inne testy zawiodły w pierwszym pełnym przebiegu i przeszły w powtórce: trzy po poprawieniu samych testów, a `startScreenSurvivesRecreation` bez zmian, więc zapewne przez obciążenie. Zrzuty obejrzano w obu motywach oraz przy 320 dp z tekstem 200%.
- Po połączeniu z PR 98, 100 i 101: 528 testów lokalnych, lint i kompilacja bez błędów, a na symulowanym Androidzie te same klasy i `SmartPracticeFlowTest`. Nie działa nadal tylko `turnedPhoneKeepsTheQueryAndTheSections`. `accentFollowsTheSettingAndTheGuideOpens` przeszedł po poprawieniu testu, a `restoredBackupBringsTheRoundBack` w powtórce bez zmian.
- Po połączeniu z PR 102 i 103, z migracją 9 → 10: 534 testów lokalnych, lint i kompilacja bez błędów. Na symulowanym Androidzie te same klasy i `SavedSetsRepositoryTest`: nie działa tylko wspomniany test obrotu.

Emulator, na `6bb71d7` (2026-12-26): 277 z 277 testów w dziesięciu klasach, w tym `MigrationTest` 12 z 12 z migracją 9 → 10.

Kamienie 6 i 7 (2026-12-26): po rozbudowie biblioteki pytają zdaniami, mają ich 61 i 68. Kamień wymaga teraz zdań w każdym ze swoich czasów. Inaczej na starszej bibliotece kamień 6 dałoby się zaliczyć jednym zdaniem. `spanish-checker` nie znalazł błędów. Testy lokalne, lint i kompilacja przeszły, a na symulowanym Androidzie `CourseFlowTest`.

Poziomy regularne (2026-12-26) pomijają czasowniki, które w danym czasie mają oboczność, np. *demostramos*, *enviamos*, *pedí*. Forma jest regularna, ale jej objaśnienie mówi o zmianie, której początkujący jeszcze nie zna. Tych form ścieżka nie pyta na żadnym poziomie, są nadal w „Ćwicz”. To wybór koordynatora, czeka na potwierdzenie właściciela.

Emulator, na `afefbe7` (2026-12-26): `CourseFlowTest` 10 z 10, a ręcznie kamień 6 na pełnej bibliotece (pięć zakazów i pięć zdań z *condicional*) oraz zaliczenie poziomu 1.

Niewykonane: telefon i TalkBack.

## Poradnik i ćwiczenia

2026-12-25 ([decyzja](DECISIONS.md) 311). Baza zostaje w wersji 7. Uprawnienia, biblioteki, `content/`, skróty `APPROVED_*` i specyfikacja bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Mapa powiązań zna 16 przewodników i wszystkie są już w aplikacji. Szesnasty, „Zdania z si”, doszedł do podpowiedzi „jeśli” za zgodą właściciela. Cztery podpowiedzi „Sojusznika” i 15 zdań „Domina” nie mają linku, bo żaden przewodnik ich nie objaśnia.

Różnice względem polecenia:
- Skąd otwarto ćwiczenie, mówi `guideId` w jego trasie, a nie poprzedni ekran na stosie. Etykieta powrotu jest ta sama, a nie zależy od chwili, w której ekran się rysuje.
- Przewodnik otwarty z ćwiczenia, do którego weszło się z innego przewodnika, zostaje w sekcji tamtego przewodnika, a nie w „Quizach”. Inaczej pasek zaznaczałby „Quizy”, których pod spodem nie ma, i stuknięcie w nie nic by nie robiło.

Wykonane w chmurze:
- 469 testów lokalnych, lint i kompilacja, także testów na emulator, bez błędów. Kolejność rundy „Sojusznika” bez priorytetu porównano z wynikiem kodu sprzed zmiany.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `AllyFlowTest`, `AllyNavigationTest`, `DominoFlowTest`, `DominoNavigationTest`, `GrammarFlowTest` i `GrammarNavigationTest`, 66 z 66 testów, w tym układ przy 320 dp z tekstem 200% w obu motywach.

Emulator, sześć tych samych klas na `588e053`: 57 z 58 testów. `DominoFlowTest.formCanBeTypedAndItsAccentPutWithTheBar` raz nie doczekał się „Dobrze!”, a w dwóch powtórkach przeszedł. Był niestabilny już wcześniej, a przyczyny nie ustalono. Po połączeniu z nawigacją Poradnika, na `d476819`: `GrammarFlowTest` i `GrammarNavigationTest`, 35 z 35. Pozostałych czterech klas na `d476819` nie powtórzono. Ręcznie na `d476819`, przy 411 dp: z przewodnika do „Domina”, stamtąd do obu przewodników i z powrotem do tego samego zdania oraz do tego samego miejsca przewodnika.

Niewykonane: telefon, TalkBack.

## Wyjaśnianie błędów

2026-12-25 ([decyzja](DECISIONS.md) 313). Schemat bazy, uprawnienia, biblioteki, `content/` i `APPROVED_*` bez zmian. W specyfikacji jedno zdanie za zgodą właściciela. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Różnice względem polecenia:
- Przy wyborze z opcji przyczyna i „Krok po kroku” stoją na karcie tylko wtedy, gdy mieszczą się w zachowanym miejscu. W przeciwnym razie są na końcu ekranu, żeby opcje i „Dalej” nie zmieniły położenia.
- Dla form nieosobowych nie ma zdania „dobra osoba, inny czas”, bo nie mają osoby.
- Pomyłka w *haber*, która daje inną formę tego samego czasownika (*hemos vuelto*), ma tylko opis osoby i czasu, bez osobnego dopisku o *haber*.

Wykonane w chmurze:
- Testy lokalne, lint i kompilacja, także testów na emulator, bez błędów. Reguły akcentu sprawdzono na wszystkich 10 931 akcentowanych wyrazach zatwierdzonej biblioteki: *hiato* 5966, *aguda* 4513, *esdrújula* 446, *dé* i *sé* 6, żadnego poza regułami.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `QuizFlowTest`, `ReviewRepositoryTest` i `LibraryRepositoryTest` przeszły. W `PracticeFlowTest` pięć testów nie przechodzi tam także bez tej zmiany albo jest tam niestabilnych (klawiatura ekranowa, przełącznik w książce, szybki powrót z książki). `accentCanBeCorrectedOnce` i `unrecognisedAnswerCanBeConfirmedAndTakenBack` nie przechodzą tam czasem pod obciążeniem, pierwszy także na `main`: stuknięcie w trakcie zapisu poprzedniego polecenia jest pomijane.
- Zrzuty obejrzane w obu motywach i przy 320 dp z tekstem 200%.

Wykonane na emulatorze, bez pominiętych i bez powtórek:
- `61d0a81`: `PracticeFlowTest`, `QuizFlowTest`, `ReviewRepositoryTest` i `LibraryRepositoryTest`, 197 z 197.
- `e0f1dea`, po połączeniu z `main`: `PracticeFlowTest` 109 z 109 i `QuizFlowTest` 28 z 28.

Niewykonane: telefon, TalkBack.

## Odpowiadanie głosem

2026-12-24 ([decyzje](DECISIONS.md) 247–255). Baza zostaje w wersji 7, `content/` i biblioteki bez zmian. Nowe uprawnienie `RECORD_AUDIO`, nadal bez `INTERNET`. W `docs/01-Wymagania.md` trzy zmiany za zgodą właściciela.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | Bez błędów, w tym nowe `SpokenAnswerTest` i `OnDeviceSpeechInputTest` |
| `PracticeFlowTest`, `ReviewRepositoryTest`, `SessionRepositoryTest` w Robolectric | 141 ze 147 po poprawce testu i powtórzeniu nieudanych. Sześć pozostałych nie przechodzi tam także bez tej zmiany |
| Testy na emulatorze, commit 52656d3: `PracticeFlowTest`, `ReviewRepositoryTest`, `SessionRepositoryTest`, `StatsDaoTest` | 156 z 156, bez pominiętych |

Telefon właściciela (Pixel 8 Pro, Android 17), 2026-12-24: aktualizacja do `19db996` zachowała postępy (baza 5 → 7, porównane wiersze). Właściciel sprawdził „Mówię” i ocenił, że jest okej. Mowę rozpoznaje tam `com.google.android.as`, pakiet bez uprawnienia `INTERNET`; współpracuje z `com.google.android.as.oss`, który je ma.

Niewykonane: tryb samolotowy, pomiar skuteczności (np. *hablo* i *habló*), odmowa zgody na mikrofon, TalkBack. Rozpoznawanie w testach to atrapa.

### Poprawka: pierwsza propozycja i wcześniejsze sprawdzenie

2026-12-24 ([decyzja](DECISIONS.md) 260). O trafieniu decyduje tylko pierwszy tekst z telefonu. Rozpoznawanie jest sprawdzane przy pierwszym wejściu aplikacji na pierwszy plan, bez mikrofonu, a połączenie zamyka się po odpowiedzi. Wyjście z ekranu nie kasuje znanego wyniku. Bez zmian w układzie ćwiczeń, uprawnieniach, bazie i specyfikacji.

| Próba | Wynik |
|---|---|
| Testy lokalne, lint, `assembleDebug`, kompilacja testów na emulator | 350 testów, wszystkie przeszły; lint bez błędów |
| `ReviewRepositoryTest`, `PracticeFlowTest`, `MainActivityTest` na emulatorze, commit ac12846 | 129 ze 130 od razu, bez pominiętych. `tenMixedCardsGiveExactlyTenAttempts` nie zdążył zamknąć ekranu, a w dwóch powtórkach przeszedł. Ten sam komunikat dał wcześniej inny test tej klasy przy PR 73; przyczyny nie ustalono. W logu bez awarii aplikacji |

Dla właściciela na Pixelu 8 Pro: czy „Mówię” widać od razu na pierwszej karcie i jak często trzeba powtarzać odpowiedź.

## Zdania do sześciu najnowszych czasów i konstrukcji

2026-12-26 ([decyzja](DECISIONS.md) 321), na polecenie właściciela. Kod aplikacji i schemat bez zmian.

| Paczka | Zawartość |
|---|---|
| `przyklady-1-200-najnowsze-czasy` | 1141 zdań dla 200 najczęstszych czasowników: *subjuntivo imperfecto*, *gerundio*, *participio*, *ir a*, *estar* + *gerundio*, *acabar de* |
| `zdania-04` | 125 zdań z luką z objaśnieniem, wybranych z powyższych, po 18–22 na czas lub konstrukcję |

- Zdania napisał Sonnet, a `spanish-checker` (Opus) przeczytał wszystkie. 73 zmieniono i przeczytano drugi raz, bez błędów. Ostatnią uwagę stylistyczną naniesiono bez trzeciego czytania.
- 12 form nie ma zdania, bo nikt tak nie mówi, np. *acabo de funcionar*, *acabamos de sentirnos*. To 11 form z *acabar de* i jedna z *ir a* (*nacer*).
- Czasowniki takie jak *costar*, *significar* i *importar* mają w tych czasach zdania w 3. osobie.
- W narzędziu doszła opcja `--latest-tenses` i kontrola zaimka przy *voy a levantarme*, *levantándose* i *levantado*.
- Testy zdań w narzędziu (129), testy lokalne aplikacji (565 z 565), lint i kompilacja testów ekranowych bez błędów.
- Emulator, na `8e463e0`: `StarterDeckTest`, `QuizFlowTest` i `MainActivityTest`, 74 z 74. Baza ma 45,1 MB (wcześniej 44,7), próbny APK 21,1 MB. Pierwsze wczytanie trwało 29, 42 i 83 s, więc wpływu paczek nie da się ocenić. Karta z *gerundio* i *participio* nie pokazuje osoby.

Niewykonane: zdania dla pozostałych 350 czasowników, telefon właściciela, ocena osoby biegłej w hiszpańskim z Hiszpanii.

## Cztery nowsze czasy w zdaniach dla czasowników 101–400

2026-12-26 ([decyzja](DECISIONS.md) 321), na polecenie właściciela. Paczka `przyklady-101-400-nowsze-czasy`: 1170 zdań w *pluscuamperfecto*, *condicional*, *subjuntivo presente* i zakazach dla 300 czasowników, które ich nie miały. Kod aplikacji i schemat bez zmian.

- Zdania napisał Sonnet, a `spanish-checker` (Opus) przeczytał wszystkie. 99 zmieniono i przeczytano drugi raz, bez błędów. Dwie ostatnie uwagi naniesiono bez trzeciego czytania.
- *Apetecer*, *consistir*, *costar*, *significar*, *afectar* i *sonar* mają zdania w 3. osobie, bo w innych brzmiały sztucznie.
- *Notar* nie ma zdania z zakazem: *no noten* nie występuje naturalnie. To jedyna taka para w bibliotece.
- Testy zdań w narzędziu (122), testy lokalne aplikacji (535 z 535), lint i kompilacja testów ekranowych bez błędów.
- Emulator, na `88e67e3`: `StarterDeckTest` i `MainActivityTest`, 42 z 42. Baza ma 28,3 MB (wcześniej 27,8), próbny APK 20,7 MB, a pierwsze wczytanie trwa 30–32 s, tyle co przed zmianą.

Niewykonane: telefon właściciela, ocena osoby biegłej w hiszpańskim z Hiszpanii.

## 550 czasowników i zdania w dziesięciu czasach

2026-12-26 ([decyzje](DECISIONS.md) 320 i 321), na polecenie właściciela. Kod aplikacji i schemat bez zmian: doszły paczki, a w narzędziu wybór czasów i paczki do zdań.

| Paczka | Zawartość |
|---|---|
| `czasowniki-401-430-kolejne-czasy` | 30 czasowników, 675 form w czterech nowszych czasach |
| `czasowniki-431-550` | 120 nowych czasowników, 6865 form w dziesięciu czasach |
| `przyklady-1-100-nowsze-czasy` | 384 zdania: 100 najczęstszych czasowników, cztery nowsze czasy |
| `przyklady-401-430` | 293 zdania, dziesięć czasów |
| `przyklady-431-550` | 1181 zdań, dziesięć czasów |
| `zdania-03` | 128 zdań z luką z objaśnieniem, wybranych z pierwszych 384 |

Wykonane testy:
- `spanish-checker` (Opus) przeczytał wszystkie 1858 zdań i 128 objaśnień napisanych przez Sonneta. Ok. 175 poprawiono, a zmienione zdania przeczytał drugi raz. Zostało jedno graniczne, ale poprawne: *No detecte los billetes falsos a ojo*.
- Znaczenia i nieregularności 120 czasowników: jeden błąd, *manifestar* bez zmiany e na ie. Poprawiony, a 21 nieregularnych tabel jest wpisanych ręcznie w testach.
- Testy narzędzia, testy lokalne aplikacji, lint i kompilacja testów ekranowych bez błędów. Po pierwszym przebiegu powtórzono tylko testy, które nie przeszły przez zmienione liczby.
- Po połączeniu z PR 102, 103 i 105: 534 z 534 testów lokalnych i lint bez błędów.
- Emulator, na `8f076fe`: 78 z 79, w tym `LibraryRepositoryTest`. `MainActivityTest` miał błędny oczekiwany tekst. Na `e7012a5`, po poprawce i połączeniu: `MainActivityTest`, `StarterDeckTest`, `QuizFlowTest` i `CourseFlowTest`, 83 z 83.
- Porównanie z Wikisłownikiem (pliki Kaikki z 2026-12-26): czasowniki 401–430, 1620 pozycji, i 431–550, 6475 pozycji, bez niewyjaśnionych różnic. Jedyne 14 różnic to *colar*: Wikisłownik podaje też *colo*, *cola* z innego czasownika „nadać beneficjum”. Nie obejmuje czasów złożonych (ich imiesłowy są porównane) ani rozkazów twierdzących *comportarse*.
- Pomiary na emulatorze, na `8f076fe`: baza ma 27,8 MB (wcześniej 20,7), próbny APK 19,7 MB (wcześniej 19,5), a pierwsze wczytanie na spokojnym komputerze trwa 31,8 s (wcześniej 24,1 i 24,9 s). Na obciążonym komputerze było to 75–85 s.

Niewykonane:
- Czas pierwszego wczytania większej biblioteki na telefonie. Ocena osoby biegłej w hiszpańskim z Hiszpanii.

## Przykłady zdań dla 400 czasowników

2026-12-24 ([decyzje](DECISIONS.md) 258 i 259). Pięć paczek `content/przyklady-*.json`: 2338 zdań, po jednym na każdy z sześciu czasów, które czasownik ma. Kod aplikacji i schemat bez zmian.

| Paczka | Zdania |
|---|---|
| `przyklady-1-25` | 164 |
| `przyklady-26-100` | 463 |
| `przyklady-101-200` | 537 |
| `przyklady-201-300` | 371 |
| `przyklady-301-400`, także dalsze miejsca i hasła bez miejsca | 803 |

- Właściciel przejrzał zdania 1–25. Pozostałe weszły za jego zgodą po samej kontroli AI.
- Kontrola narzędzia: przyjęte wszystkie. Reguła R14 odrzuca poprawne polskie zdania bez polskich liter, np. „Dacie mi swój numer telefonu?”. Takie zdania przeredagowano, reguły nie zmieniono.
- `spanish-checker` przeczytał wszystkie. Znalazł 37 błędów, głównie w przekładach, i ponad 100 uwag. Błędy poprawiono, uwagi naniesiono poza kilkoma stylistycznymi, a ponowna kontrola zmienionych zdań nie wykazała błędów.
- *Consistir* i *apetecer* mają zdania tylko w 3. osobie, bo w innych brzmią sztucznie.
- Testy w chmurze: 880 narzędzia, 346 lokalnych aplikacji, lint i kompilacja, także testów na emulator, bez błędów. Wszystkie pięć paczek jest w APK.
- Emulator na `26497a8`: 155 z 155 testów (`StarterDeckTest`, `MainActivityTest`, `VerbFlowTest`, `PracticeFlowTest`). Na 8 obejrzanych kartach ze wszystkich sześciu czasów wyróżniona jest właściwa forma, a skrypt potwierdził to dla wszystkich 2338 zdań.
- Przy 320 dp i tekście 200% do przycisków oceny pod zdaniem trzeba przewinąć.
- „Przykłady” przy *ser* są czytelne w ciemnym motywie, a przy 320 dp i tekście 200% nic się nie ucina.
- Baza na emulatorze urosła o 3,2%, z 19,9 do 20,6 MB. Pierwsze wczytanie w dwóch parach pomiarów trwało prawie tyle samo co przed zmianą (24,6 i 23,9 s; 12,5 i 13,0 s). Trzeciej pary nie porównano, bo dzieliły ją prawie trzy godziny (14,2 i 27,8 s). Różnicy rzędu sekundy te pomiary nie wykryją.

Niewykonane: telefon właściciela, ocena osoby biegłej w hiszpańskim z Hiszpanii.

## Narzędzia do przykładów zdań (E02)

2026-12-24 ([decyzje](DECISIONS.md) 217–219, [opis](tools/content-factory/README.md#przykłady-zdań)). Trzy nowe polecenia w `tools/content-factory`: eksport form, kontrola odpowiedzi modelu z kolejką poprawek i składanie paczek `examples`. Aplikacja, `content/` i schemat bez zmian.

Wykonane w chmurze:
- Testy narzędzia (873, w tym 118 nowych), bez błędów.
- Eksport: 400, 2338 i 4676 zdań dla 400 czasowników, 2514 z czasownikami 401–430.
- Cała droga na sztucznych odpowiedziach: sześć batchy, poprawki, wznowienie i dwie paczki, które przeszły `factory check`.
- 75 polskich przekładów z `zdania-01` i `zdania-02` przechodzi regułę „wygląda na polski”.

Niewykonane: próba z prawdziwym modelem i import takiej paczki w telefonie. `spanish-checker` nie był potrzebny: nie doszła żadna treść dla ucznia.

## Przykłady zdań (E01)

2026-12-24 ([decyzje](DECISIONS.md) 206–216). Schemat paczki ma za zgodą właściciela pole `examples`. Baza ma wersję 6. Paczki w `content/`, ich skróty i uprawnienia bez zmian.

Wykonane w chmurze:
- Testy lokalne (306), lint i kompilacja, także testów na emulator, bez błędów; lint zgłasza tylko nowsze wersje bibliotek.
- Testy narzędzia (754), bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium, cały zestaw 696 testów. Przeszły wszystkie nowe: migracja 5 → 6 z zachowaniem wierszy, import i cofnięcie samych przykładów bez zmiany haseł i form, lista z filtrem, karta z przykładem dopiero po odpowiedzi, przyciski oceny w tym samym miejscu, 320 dp z tekstem 200%. Dziesięć starszych nie przeszło: dwa przeszły po powtórzeniu, a osiem tak samo zawodzi tam na kodzie sprzed tych zmian. `InstalledVoiceTest` przerwano, bo wymaga prawdziwego głosu.
- Zrzuty karty i ekranu czasownika obejrzane w obu motywach i przy tekście 200%.

Na emulatorze (API 37), na gałęzi łączącej tę zmianę z PR 58, 60–62, 65 i 66: na `b2dc8b3` 408 z 413 testów przeszło, 1 pominięty (głos es-ES), 4 błędy układu dotyczyły nowego wyglądu z PR 65. Po ich poprawce, na `159964a`, siedem klas od nowa: 165 z 165. Pozostałych klas nie powtarzano, a samej wersji z PR 63 osobno nie uruchamiano.

Niewykonane: testy na telefonie, TalkBack, odsłuch prawdziwym głosem. `spanish-checker` nie był potrzebny: nie doszła żadna treść dla ucznia, zdania są tylko w testach.

Pole `examples` jest też opisane w `docs/01-Wymagania.md`, za zgodą właściciela z 2026-12-24.

## Przewodniki gramatyczne (P10)

2026-12-24 ([decyzje](DECISIONS.md) 200–205). Baza bez migracji. `docs/`, schemat paczki i uprawnienia bez zmian. Biblioteka dostała 24. paczkę, `grammar-quiz-01`. Tekst przewodników i 25 zdań napisano od zera.

Wykonane w chmurze:
- Testy lokalne (293), lint i kompilacja, także testów na emulator, bez błędów; lint zgłasza tylko nowsze wersje bibliotek.
- Testy narzędzia (741) i `factory check` paczki `grammar-quiz-01` razem z zatwierdzonymi paczkami, bez błędów.
- `spanish-checker` trzy razy: formy bez błędów, uwagi naniesione, ostatnia kontrola poprawek bez błędów. *Vestíos*, *digámoselo*, *acérquese* i *supe* nie mają potwierdzenia w dle.rae.es.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: 12 z 12 nowych testów w `GrammarFlowTest` i `GrammarNavigationTest`, w tym tabele i pułapki na 320 dp z tekstem 200% w obu motywach oraz powrót z przewodnika do tej samej karty. Starsze testy ekranów, których dotyczy zmiana: z 185 nie przeszło 11. Trzy to znane ograniczenia symulacji, sześć tak samo zawodzi bez tych zmian, a `accentCanBeCorrectedOnce` i `quickBackAfterUnfoldingLosesNothing` przeszły po powtórzeniu.
- Zrzuty obejrzane w obu motywach i przy tekście 200%.

Emulator, 2026-12-24, we wspólnym przebiegu na gałęzi PR 63: `GrammarFlowTest`, `GrammarNavigationTest` i `LibraryFlowTest` przeszły.

Niewykonane: próba na telefonie, TalkBack.

Właściciel przyjął treść pięciu przewodników i 25 zdań 2026-12-24, więc „Szkic do sprawdzenia” zniknął. Tego samego dnia zgodził się wbudować zdania razem z 5 formami z niezatwierdzonych paczek P09.

## Podpowiedzi w quizach kontrastowych (2026-12-24)

[Decyzja](DECISIONS.md) 261. Baza zostaje w wersji 7. `docs/01-Wymagania.md`, `content/` i `APPROVED_GUIDES` bez zmian. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny.

Zdania quizów „Ser czy estar?”, „Indefinido czy imperfecto?” i „Który tryb?” pokazują przed odpowiedzią wybór zamiast właściwego bezokolicznika lub czasu, niezależnie od tego, skąd zaczęto quiz. Pozostałe zdania mają podpowiedzi jak dotąd. Gdy przewodników nie da się odczytać, quiz działa ze zwykłymi podpowiedziami.

Wykonane:
- 350 testów lokalnych, w tym 4 nowe w `GrammarQuizCuesTest`, lint i kompilacja, także testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `QuizFlowTest`, `GrammarFlowTest` i `GrammarNavigationTest`, 30 z 30. Nowe plakietki obejrzano na zrzutach na 320 dp z tekstem 200% w obu motywach: mieszczą się w dwóch wierszach.

Na emulatorze, na `b97a022`: te same trzy klasy, 30 z 30 bez powtórek. Obejrzano tam też pierwszą kartę quizu „Indefinido czy imperfecto?”.

Wymagające właściciela: przejście trzech quizów na telefonie, także z TalkBackiem.

## Przewodniki i szkice 14 czasów (P09)

2026-12-24. Pierwsze cztery z 14 paczek są w aplikacji, opis niżej. Poniższe liczby dotyczą szkiców wszystkich 14. Szkice dla 400 czasowników powstają w `tools/content-factory/out/`: 28 311 form, 33 953 objaśnienia i 14 notek, razem 17,7 MiB, największa 2,33 MiB. PR #61 nie zmienił `APPROVED_LIBRARY` ani `copyBundledPacks`.

Wykonane:
- Testy narzędzia (737), testy lokalne aplikacji (280), lint i kompilacja bez błędów. `BundledLibraryTest` przechodzi bez zmian.
- `factory draft` i `factory check --with` zatwierdzone paczki: 14 z 14 bez błędów.
- `spanish-checker`: wszystkie formy bez błędów; uwagi do notek i przewodników naniesione w trzech rundach. Ostatnich, przepisanych z raportu poprawek nie czytał ponownie.
- Testy ekranów, których dotyczy zmiana, na symulowanym Androidzie (Robolectric), poza repozytorium. Nowe przechodzą. Z 11 starszych, które zawiodły, 3 to znane ograniczenia symulacji, 6 nie przechodzi też bez tych zmian, 1 zawodzi losowo także bez nich, a `quickBackAfterUnfoldingLosesNothing` przeszedł po powtórzeniu.

Niewykonane:
- Testy na telefonie. Na emulatorze (API 37, 2026-12-24), na gałęzi łączącej tę zmianę z kolejnymi PR, przeszły w całości `TenseGuideFlowTest`, `VerbFlowTest`, `PracticeFlowTest`, `LibraryFlowTest` i `MainActivityTest` (159964a) oraz `PracticeSetFlowTest` i `LibraryRepositoryTest` (b2dc8b3).
- `factory compare`: w chmurze nie ma `private-data/wiktionary`.

### Fala A w aplikacji

2026-12-24 ([decyzja](DECISIONS.md) 256). *Pluscuamperfecto*, *condicional*, zakazy i *subjuntivo presente* są w `content/` i na liście `APPROVED_LIBRARY`: 8906 form, 8857 objaśnień i 4 notki. Pięć z tych form i cztery objaśnienia biblioteka miała już z `grammar-quiz-01`, z tą samą treścią. Baza bez migracji.

Wykonane:
- `spanish-checker` przeczytał każdą paczkę osobno: wszystkie formy poprawne. Poprawiono notkę o *subjuntivo* i objaśnienie *friais*, *riais*, a poprawki sprawdził ponownie. Część ocen to osąd modelu, bo wiele stron się nie otworzyło.
- Testy narzędzia, testy lokalne aplikacji, lint i kompilacja bez błędów.
- Paczki zajmują w APK 0,35 MiB (4,79 MiB przed spakowaniem).
- Emulator (API 37): `MainActivityTest` 17 z 17 na c21db50. Na db315d7, przed dołączeniem PR 73 i 74, przeszło bez błędów siedem innych klas, w tym `StarterDeckTest`; razem z `MainActivityTest` 126 z 127, a jedyny błąd to stara liczba kart w teście, poprawiona w c21db50.
- Pomiar na emulatorze, wersja próbna, czysta instalacja, po trzy przebiegi bez fali A i z nią (a8b7717, db315d7). Baza bez pliku `-wal` rośnie z 12,1 do 19,9 MB (ok. 65%). Najwyższa zauważona pamięć to 122–130 i 131–134 MB; krótszy szczyt mógł umknąć. Zapis całej biblioteki w teście trwał 8,7–24,2 s i 13,4–21,2 s. Czasy tej samej wersji różnią się prawie trzykrotnie, więc nie wiadomo, czy wczytywanie, start rundy i „Zmień zestaw” zwolniły.

Niewykonane: `factory compare`, ocena osoby biegłej w hiszpańskim, telefon właściciela.

### Fala B w aplikacji

2026-12-26 ([decyzja](DECISIONS.md) 322). *Gerundio*, *participio*, *subjuntivo imperfecto*, *ir a*, *estar* + *gerundio* i *acabar de* są w `content/` i na liście `APPROVED_LIBRARY`: sześć paczek dla czasowników 1–400 i jedna, `czasowniki-401-550-kolejne-czasy`, dla pozostałych 150. Razem 13 673 nowe formy, 17 856 objaśnień i 6 notek. „Ścieżka nauki” ma poziomy 33–46. Baza bez migracji.

Wykonane:
- `spanish-checker` przeczytał wszystkie formy i wzorce objaśnień z siedmiu paczek: żadnej błędnej formy. Poprawiono uzasadnienie przy *soler* i listy czasowników bez naturalnych kart, a poprawki i lekcje nowych poziomów sprawdził ponownie. Bloki budowy oglądał wyrywkowo. Część ocen to osąd modelu, bo wiele stron się nie otworzyło.
- Testy narzędzia, testy lokalne aplikacji, lint i kompilacja bez błędów.
- Paczki zajmują w APK 0,65 MiB (8,65 MiB przed spakowaniem).
- Emulator, efe3b92 (razem z PR 109): osiem klas, 166 ze 167. Jedyny błąd to stara liczba form bez objaśnienia w `LibraryRepositoryTest`, poprawiona potem na 94. Na 92a9ba7 `LibraryRepositoryTest` i `MainActivityTest` przechodzą, 65 z 65.
- Pomiar na tym emulatorze: baza po czystej instalacji rośnie z 28,3 do 44,7 MB (ok. 58%), tak samo na jeden rekord jak przy fali A. Pierwsze wczytanie trwa ok. 41–43 s, o jedną trzecią dłużej. Raz trwało 129 s, gdy cały emulator działał wolno, więc testy czekają teraz do 240 s.

Niewykonane: `factory compare`, ocena osoby biegłej w hiszpańskim, telefon właściciela.

## Postępy (P07)

2026-12-24 ([decyzje](DECISIONS.md) 186–192). Baza zostaje w wersji 5, bez migracji. W `docs/` zniknęło tylko, za zgodą właściciela, zdanie o celu dziennym poza tą wersją. `content/` i biblioteki bez zmian. Nowe teksty nie zawierają hiszpańskiego, więc `spanish-checker` nie był potrzebny.

| Próba | Wynik |
|---|---|
| Kompilacja aplikacji i testów na emulator, lint, w chmurze | Bez błędów; lint zgłasza tylko nowsze wersje |
| Testy lokalne | 269 z 269, w tym seria, okresy, procenty i mapa |
| Nowe testy na symulowanym Androidzie (Robolectric, kopia poza repozytorium) | `StatsDaoTest` i `ProgressFlowTest` przechodzą, `SectionBarTest` i `SettingsRepositoryTest` też |
| Starsze testy tamże: rundy, powtórki, quizy, biblioteka, cała aplikacja | Przebiegi objęły `PracticeFlowTest`, `MainActivityTest`, `LibraryFlowTest`, `ReviewRepositoryTest`, `SessionRepositoryTest`, `PracticeStorageTest` i `QuizFlowTest`. Nie przeszło 8 testów. Sześć tak samo nie przechodzi bez tych zmian, `accentCanBeCorrectedOnce` bez nich też zawodzi co kilka prób (2 z 8), a `bookOpenedBeforeAnsweringCountsAsHelp` ma znany błąd testu (PR 59). To nie zastępuje emulatora |
| Zapytania statystyk przy 100 000 odpowiedzi i 15 480 formach, SQLite na komputerze | Najwolniejsze („Trudne formy”) 0,26 s, wszystkie razem ok. 0,5 s. Na telefonie nie mierzono |
| Zrzuty ekranu „Postępy” | Obejrzane w obu motywach, na 320 dp z tekstem 200% oraz z paskiem czterech sekcji w dwóch rzędach |
| Testy na emulatorze, wspólny przebieg dla całego stosu zmian (PR 58, 60–63 i 65, `b2dc8b3`) | 413: 408 przeszło, 1 pominięty (głos es-ES), 4 błędy układu z PR 65. Po ich poprawce `ProgressFlowTest`, `MainActivityTest` i `PracticeFlowTest` przeszły na `159964a`. Samej wersji z PR 60 osobno nie uruchamiano |

Niewykonane jeszcze: TalkBack i telefon właściciela.

## Wyszukiwanie i biblioteka (P06)

2026-12-24 ([decyzje](DECISIONS.md) 179–185). Baza bez migracji. `docs/`, `content/`, `APPROVED_STARTER_DECK`, `APPROVED_LIBRARY` i biblioteki bez zmian.

| Próba | Wynik |
|---|---|
| Kompilacja wersji próbnej i lint, w chmurze | Bez błędów; lint zgłasza tylko nowsze wersje bibliotek |
| Testy lokalne | 260 z 260 |
| Testy ekranów i bazy na symulowanym Androidzie (Robolectric, kopia robocza poza repozytorium) | Testy biblioteki, wyszukiwarki, hasła i książki przechodzą, poza 10 przypadkami, które tak samo nie przechodzą bez tych zmian. Migracji i obrotu telefonu nie da się tam sprawdzić. To nie zastępuje emulatora |
| Zrzuty listy, siatki, skoku do litery i trafienia przez formę | Obejrzane w jasnym motywie; lista także w ciemnym na 320 dp z tekstem 200% |
| Narzędzie treści, `pytest` | 704 testy bez błędów, uruchomione w częściach |
| `factory check` na obu szkicach | Bez błędów |
| `spanish-checker`, dwa szkice, raport i 10 tekstów interfejsu | Wszystkie formy poprawne; cztery uwagi do objaśnień i powodów poprawione |

Emulator (API 37), 2026-12-24:

| Próba | Wynik |
|---|---|
| Wszystkie klasy na `292bf63`, w dwóch częściach, bo za pierwszym razem przerwał je błąd sterownika grafiki emulatora | 348 testów: 345 przeszło (3 dopiero przy powtórce), 2 niestabilne, 1 pominięty z braku głosu es-ES |
| Oba niestabilne: tekst 200% na 320 dp, klawiatura wysuwa się po wpisaniu | Prawdziwa usterka: tytuł zostawał i spychał wynik pod klawiaturę. Poprawione, z osobnym testem |
| `LibraryFlowTest` po poprawce, scalony z następnymi zmianami | Trzy razy 21 z 21 |
| Ekrany: lista, siatka, skok do litery, odznaki, „ued”, „salio”, „salimos”, książka ze strzałką, tekst 200% z klawiaturą | Działają. Przy „salimos” w siatce druga forma chowa się pod klawiaturą; na liście widać obie |

Paczka `content/objasnienia-form-nieregularnych.json` (88 objaśnień, [decyzja](DECISIONS.md) 237), 2026-12-24: `factory check` razem z biblioteką bez błędów, 874 testy narzędzia, a typ zmiany każdej formy zgadza się z jej regułą w testach lokalnych. Za osobną zgodą właściciela jest wbudowana w aplikację: razem 25 paczek i 14 625 objaśnień. Testy lokalne i lint bez błędów. Emulator (API 37), `StarterDeckTest` i `MainActivityTest` na `b42cf05`: 37 z 37. Od 2026-12-24 jest w aplikacji na telefonie właściciela i czeka tam na zatwierdzenie w imporcie.

Paczka `content/rozkazy-nie-dotyczy.json` (290 wpisów „Nie dotyczy” dla 58 czasowników, [decyzja](DECISIONS.md) 257), 2026-12-24: treść taka sama jak w szkicu, który sprawdził `spanish-checker`; `factory check` razem z biblioteką bez błędów. Wbudowana w aplikację: razem 26 paczek. Emulator (API 37), `StarterDeckTest` i `MainActivityTest` na `647e958`: 37 z 37.

Niesprawdzone: brzmienie „Posłuchaj” (emulator nie ma głosu es-ES), okno liter i książka w ciemnym motywie i przy 200%, TalkBack, telefon właściciela.

## Filtry, wyłączenia i ulubione (P05, 11b)

2026-12-23 ([decyzje](DECISIONS.md) 172–178). Baza przechodzi z wersji 4 do 5: dochodzi pusta tabela `favorites`. `docs/`, `content/` i biblioteki bez zmian.

| Próba | Wynik |
|---|---|
| Kompilacja, testy lokalne, lint, `INTERNET` | 249 z 249; lint bez błędów, 5 ostrzeżeń o nowszych wersjach bibliotek; uprawnienia brak |
| Schemat bazy | `5.json` różni się od `4.json` tylko tabelą `favorites`, wersją i skrótem |
| Liczenie puli na SQLite ze schematem bazy i wbudowanymi paczkami | Pierwsze 400 czasowników: 346 bez zwrotnych, 54 zwrotne, 256/73/71 na `-ar/-er/-ir`. Cała biblioteka (430): 376, 54, 275/81/74 |
| `spanish-checker`, nowe teksty | Bez błędów; trzy drobne uwagi do polskich zdań poprawione |
| Testy na emulatorze (API 37), commit 42a497b | 335: 334 przeszły, 1 pominięty (głos es-ES). Pełny przebieg przerwała awaria systemu emulatora; klasy, których nie ukończył, powtórzono w całości na świeżym |
| Obejrzane ekrany: zestaw, biblioteka, czasownik, książka, „Dzisiaj” | Jasny i ciemny motyw oraz tekst 200% (w ciemnym) bez ucięć. Znaleziona usterka: z listy otwartej przez „Pokaż wyłączone” nie dało się wrócić na „Dzisiaj”. Poprawiona, z testem |
| Po poprawkach, commit ed15968: `MainActivityTest`, `VerbFlowTest`, `LibraryFlowTest`, `QuizFlowTest` | 54 z 54. Dwa testy tuż po instalacji na świeżym emulatorze przekroczyły najpierw 30 s oczekiwania na bibliotekę; powtórzona cała klasa przeszła |
| Ręcznie: powrót z „Pokaż wyłączone” zakładką, przyciskiem wstecz i przez „Quizy”; pojedyncze zaimki, także z tekstem 200% | Działa, nic się nie ucina |

Niewykonane: prawdziwy głos es-ES, TalkBack i telefon właściciela.

## Quizy z luką (P04)

2026-12-23 ([decyzje](DECISIONS.md) 168–171). Baza zostaje w wersji 4. `docs/`, `content/`, lista zatwierdzonych paczek i biblioteki bez zmian. Hiszpańskich treści nie zmieniano, więc `spanish-checker` nie był potrzebny.

| Próba | Wynik |
|---|---|
| Kompilacja aplikacji i testów na emulator | Bez błędów i bez nowych ostrzeżeń |
| Testy lokalne | 243 z 243, w tym zapis ukrytych wskazówek w filtrze rundy |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach bibliotek; uprawnienia brak |
| Zapytania o formy alternatywne, zgody i wybór zdań na bazie SQLite ze schematu wersji 4 | Forma wycofana pominięta, zgoda dla starszej wersji zdania nie działa |
| Testy na emulatorze (API 37, 2026-12-24) | 320 testów: 319 udanych, 0 błędów, pominięty `InstalledVoiceTest`. Nowe i zmienione klasy: 91 z 91 |
| Ekrany quizu, jasny i ciemny motyw | Przy tekście 100% nic się nie ucina, pole i „Sprawdź” mieszczą się nad klawiaturą. Przy 200% trzy sekcje paska stoją w jednym rzędzie |

Znane ograniczenie: przy tekście 200% i długim zdaniu klawiatura zasłania dół pola odpowiedzi, a pasek liter i „Sprawdź” są pod nią.

Niewykonane: odsłuch zdania prawdziwym głosem es-ES (na emulatorze przycisku nie było), TalkBack, telefon właściciela.

## Sprawdzone przy nowych sposobach odpowiadania (P03)

2026-12-23 ([decyzje](DECISIONS.md) 162–167). Baza zostaje w wersji 4. `docs/`, `content/` i biblioteki bez zmian.

| Próba | Wynik |
|---|---|
| Testy lokalne | 242 z 242, w tym dobór opcji: powtarzalność, brak powtórzeń, wykluczenie wszystkich poprawnych wariantów, mała pula |
| Kompilacja aplikacji i testów na emulator, lint | Bez błędów |
| Testy na emulatorze, API 37, jeden pełny przebieg | 300: 299 przeszło, 1 pominięty (głos es-ES, którego emulator nie ma) |
| Obejrzane ekrany | „Wybieram” przed odpowiedzią i po błędnej, w obu motywach; karta bez głosu; menu przy tekście 200%. Dwie usterki menu poprawione: nazwa niedostępnego sposobu na przycisku i nierówne napisy |

Niewykonane: karta „Ze słuchu” z prawdziwym głosem es-ES, prawdziwa klawiatura, TalkBack, telefon właściciela.

## Sprawdzone przy wygodzie rundy (P02)

2026-12-23 ([decyzje](DECISIONS.md) 149–156). Baza przechodzi z wersji 3 do 4. `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 224 testy i lint bez błędów. Lint ostrzega tylko o nowszych wersjach bibliotek |
| Testy na emulatorze | Wszystkie 278 testów w trzech przebiegach: 277 przeszło, 1 pominięty (głos es-ES, którego emulator nie ma). W pierwszym przebiegu dwa nowe testy miały błąd w sobie, nie w aplikacji; po poprawce ich klasy przeszły w całości |
| Migracja 3 → 4 | Oceny bez zmian. Druga ważna ocena tego samego pytania odrzucona, nowa po cofnięciu przyjęta. Nowa baza ma ten sam indeks co przeniesiona |
| Cofnięcie oceny | Termin taki sam jak przed oceną, dla samooceny i wpisywania; przelicza się tak samo z całej historii |
| Rundy 5, 10, 12, 13, 15, 20 i 30 kart | Po 50 ziaren na długość: różne czasowniki, wyrównane osoby, żadnych sąsiadów z tą samą osobą, plan powtarzalny. Plan 10 kart dla ziarna 7 jest taki jak w wersji 1 |
| Obejrzane ekrany z pełną biblioteką | Oba kroki podpowiedzi, cofanie, arkusz opcji, ukryte znaczenie i komunikat „Prawie!”. Arkusz w obu motywach, podpowiedź i arkusz także na 320 dp z tekstem 200% |
| `spanish-checker`, nowe teksty | Dziewięć uwag, wszystkie poprawione; druga kontrola bez błędów w aplikacji |

Niewykonane: telefon właściciela, trzy tempa i samoczynne czytanie prawdziwym głosem (sprawdzone na atrapie silnika), TalkBack ze słuchu, ekran poziomo.

## Sprawdzone przy wydajności przed P02–P10

2026-12-23 ([decyzje](DECISIONS.md) 157–161), PR #52. Schemat bazy, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu. PR scalono, zanim skończyły się testy na emulatorze.

| Próba | Wynik |
|---|---|
| Kompilacja, testy lokalne i lint (`bdca696` i `8bcf976`) | 218 testów i lint bez błędów, 5 ostrzeżeń |
| Zgodność prognozy mieszanej rundy z pełnym planem | Ten sam wynik dla 3000 losowych małych pul i 60 dużych |
| Testy na emulatorze, pełny przebieg (`bdca696`) | 262: 238 przeszło, 1 pominięty (głos es-ES), 23 z błędem. Okno „System UI isn't responding” zasłoniło aplikację i zabrało jej fokus, więc nie działał m.in. schowek. Cztery błędy ekranu startowego to najpewniej zbyt wolne wczytywanie na przeciążonym komputerze |
| Powtórka na świeżym emulatorze (`8bcf976`, wersja scalona) | 155 testów z 8 klas, w tym wszystkie klasy z błędami: wszystkie przeszły |

Niewykonane: pozostałe 107 testów na `8bcf976` (na `bdca696` przeszły, poza jednym pominiętym), ponowne testy po połączeniu z wygodą rundy (PR #50) i pomiar szybkości. Dla właściciela: karta „Paczki z aplikacji” i szybkość na telefonie ([TODO](TODO.md)).

## Sprawdzone przy wyborze zestawu

Pierwsza wersja „Zmień zestaw”, 2026-12-23 ([decyzje](DECISIONS.md) 137–139). Baza, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 195 testów, w tym 8 nowych, i lint bez błędów |
| Testy na emulatorze, jeden pełny przebieg | 246, w tym 9 nowych: 244 przeszły, 1 pominięty (głos es-ES), 1 z błędem. Błąd był w nowym teście: czekał na „Ćwicz”, a po wcześniejszych testach przycisk miał napis „Ćwicz 9”. Po poprawce testu cała jego klasa przeszła, 12 z 12; całości nie powtarzano |
| Liczenie kart przy 400 hasłach i 13 576 formach | 117–157 ms dla wszystkiego, 20–43 ms dla zawężonego zestawu (po trzy próby) |
| Pełna biblioteka, ciemny motyw; talia startowa, jasny motyw | Obejrzane na zrzutach, bez usterek |
| 320 dp z tekstem 200%, ciemny motyw | Test: wszystkie wybory osiągalne i mają co najmniej 48 dp, lista zajmuje co najmniej połowę wysokości. Zrzutu nie oglądano |
| `spanish-checker`, nowe napisy | Dwie uwagi poprawione: opis źródeł rankingu i warunek zdania o *yo* w rozkazach. Druga kontrola bez uwag |

Telefon właściciela, 2026-12-23: na jego polecenie aplikacja zaktualizowana do tej wersji i uruchomiona. Wszystkie tabele bazy i ustawienia są takie same jak przed aktualizacją, `integrity_check` bez błędów.

Niewykonane: „Zmień zestaw” i runda z nowym zestawem na telefonie, ekran poziomo i TalkBack na nowym ekranie.

## Sprawdzone przy wbudowaniu 75 zdań

2026-12-23. Nowa instalacja dostaje teraz 23 paczki, w tym `zdania-01` i `zdania-02`. Zmieniły się tylko lista paczek i oczekiwane liczby w testach. Istniejącej instalacji to nie dotyczy.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 209 testów i lint bez błędów. Skróty 23 paczek zgadzają się z listą |
| Testy na emulatorze | 40 testów startu, biblioteki i zatwierdzania bez błędów |
| Czas pierwszego zapisu | Porównanie na tym samym emulatorze: bez obu paczek 14,6–14,9 s, z nimi 14,7–15,0 s i raz 29,8 s. Wcześniejsze 10–11 s zmierzono przy mniej zajętym komputerze. Zaraz po starcie emulatora zapis trwał raz 66 s |

Telefon właściciela, 2026-12-23: aplikacja zaktualizowana do wersji z PR 49, tabele i ustawienia bez zmian. Potem na jego polecenie zaimportowane i zatwierdzone `czasowniki-401-430`, `zdania-01` i `zdania-02`, bez konfliktów i bez przejrzenia zdań przez właściciela. Baza: 430 haseł, 14 606 form, 14 533 objaśnienia, 6 notek, 83 zdania, `integrity_check` bez błędów. Odpowiedzi, terminy powtórek i trwająca runda bez zmian. Karta „Przykłady” przy *creer* pokazuje trzy zdania.

Niewykonane: pozostałe testy na emulatorze (kod, który sprawdzają, się nie zmienił), odsłuch zdań i TalkBack na telefonie, ocena zdań przez osobę z Hiszpanii.

## Sprawdzone przy „Przykładach” na ekranie czasownika

2026-12-23 ([decyzja](DECISIONS.md) 148). Schemat bazy, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 209 testów i lint bez błędów, w tym 4 nowe: wielka litera na początku zdania, forma wewnątrz zdania, położenie formy, czytanie na głos tylko rozwiniętych zdań |
| Testy na emulatorze | Wszystkie 254 testy w dwóch przebiegach: 253 przeszły, 1 pominięty (głos es-ES, którego emulator nie ma). Dwa nowe: karta na ekranie czasownika i odczyt zdań z bazy |
| Import obu paczek na emulatorze | `zdania-01`: 20 nowych, `zdania-02`: 55 nowych, bez konfliktów. Obie zatwierdzone w aplikacji z całą biblioteką |
| Obejrzany ekran *creer* | Trzy zdania w kolejności czasów, motyw jasny i ciemny. Wąski ekran 320 dp z tekstem 200% sprawdza test |

Niewykonane: telefon, TalkBack ze słuchu, odczyt zdań głosem es-ES. We wbudowanej bibliotece jest na razie tylko 8 zdań z Granady (*dormir, pedir, vivir, hacer*); przy innych czasownikach karta pojawi się po zatwierdzeniu paczek.

## Sprawdzone przy zdaniach dla 25 czasowników

2026-12-23 ([decyzja](DECISIONS.md) 147). `content/zdania-01.json` (20 zdań) i `content/zdania-02.json` (55): po trzy zdania dla każdego z 25 najczęstszych czasowników, każde do innej formy. Styl próbki właściciel przyjął. Obie paczki zatwierdzone na telefonie na jego polecenie tego samego dnia.

| Próba | Wynik |
|---|---|
| Testy narzędzia | 698 testów bez błędów. Kontrola paczki wykrywa teraz także odpowiedź widoczną poza luką i zdanie powtórzone z wcześniejszej paczki |
| Testy lokalne aplikacji i lint | 205 testów i lint bez błędów, w tym walidator na obu paczkach |
| `spanish-checker` | Hiszpańskie zdania i formy bez błędów. Formy nieregularne potwierdzone w Wikisłowniku, część regularnych tylko wzorcem. Poprawione trzy objaśnienia (01.14, 01.20, 02.15) i dwa przekłady (02.32, 02.35). Ponowna kontrola bez błędów; dwie ostatnie drobne zmiany wprowadzone w brzmieniu podanym przez niego |

Niewykonane: ocena przez osobę z Hiszpanii.

## Sprawdzone przy ikonie i ekranie ładowania

2026-12-23 ([decyzja](DECISIONS.md) 146). Baza, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 205 testów i lint bez błędów |
| Testy na emulatorze, jeden pełny przebieg | 252: 251 przeszło, 1 pominięty (głos es-ES). Pierwsza wersja zawieszała testy ekranów, bo pierwsza klatka czekała na Compose, a Compose na klatkę. Teraz motyw jest odczytany, zanim Compose ruszy |
| Po połączeniu z czasownikami 401–430 | 205 testów lokalnych i lint bez błędów, na emulatorze 36 testów startu, nawigacji i wbudowanej biblioteki bez błędów. Pełnego przebiegu nie powtarzano |
| Ekran ładowania, jasny i ciemny motyw systemu | Obejrzany na zrzutach: cały obraz z zaokrąglonymi rogami na tle aplikacji, potem od razu „Dzisiaj”. |
| Ikona w kole, w informacjach o aplikacji | Obejrzana na zrzucie: twarz, pięść i łokieć mieszczą się w kole |
| Zimny start w wersji próbnej | 1,9–3,0 s w trzech próbach; wcześniej 3–5 s |

Niewykonane: telefon, Android 8–11 (osobny układ ekranu ładowania, brak obrazu emulatora) i jednobarwna ikona w motywie systemowym.

## Sprawdzone przy wbudowaniu czasowników 401–430

2026-12-23. Nowa instalacja dostaje teraz 21 paczek i 430 czasowników. Zmieniły się tylko lista paczek i oczekiwane liczby w testach.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 205 testów i lint bez błędów. Skróty 21 paczek zgadzają się z listą |
| Testy na emulatorze | 40 testów biblioteki, importu i ekranów bez błędów |
| Pierwsze uruchomienie | Sam zapis 10–11 s w teście, w dwóch próbach. 430 haseł widać po 17–21 s od startu, razem z narzutem odczytu ekranu. Przy przeciążonym komputerze zapis trwał raz 52 s, a system raz zgłosił brak odpowiedzi; na spokojnym komputerze się to nie powtórzyło |

Telefon właściciela, 2026-12-23: na jego polecenie aplikacja zaktualizowana do wersji z PR 43–45. Wszystkie 23 tabele i ustawienia były po aktualizacji identyczne, `integrity_check` bez błędów. Czasowniki 401–430 trafiły do biblioteki telefonu dopiero po aktualizacji do wersji z PR 49: baza nie miała wcześniej śladu ich zatwierdzenia.

Niewykonane: pozostałe testy na emulatorze (kod, który sprawdzają, się nie zmienił), odczyt bazy telefonu po tym imporcie (telefon był odłączony) i aktualizacja telefonu do tej wersji. Istniejącej instalacji ta zmiana nie dotyczy.

## Sprawdzone przy wbudowanej bibliotece

2026-12-23 ([decyzja](DECISIONS.md) 145). Baza bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 205 testów i lint bez błędów. Skróty wszystkich 20 paczek zgadzają się z listą |
| Testy na emulatorze | Wszystkie 252 testy, w tym 3 nowe, na końcowej wersji: 251 przeszło, 1 pominięty (głos es-ES). Nie w jednym przebiegu: w pierwszym 19 testów z czterech klas nie przeszło, bo na przeciążonym emulatorze systemowe okno „Pixel Launcher isn't responding” zasłoniło aplikację. Na świeżym emulatorze te klasy przeszły w całości, 88 z 88 |
| Pierwsze uruchomienie | 400 haseł widać po ok. 10 s od startu na emulatorze (sam zapis 13 s w teście). Dzieje się to raz. Zwykły start trwa tyle samo z 400 i z 12 hasłami, ok. 3–5 s w wersji próbnej |

Niewykonane: ponowna instalacja na telefonie. Usunęłaby odpowiedzi i terminy, bo kopii prywatnej jeszcze nie ma.

## Sprawdzone przy czasownikach 401–430

2026-12-23 ([decyzja](DECISIONS.md) 144). Paczka `content/czasowniki-401-430.json` zatwierdzona na telefonie na polecenie właściciela tego samego dnia.

| Próba | Wynik |
|---|---|
| Porównanie prostych form z angielskim Wikisłownikiem | 1620 z 1620 zgodnych |
| Testy narzędzia | 694 bez błędów |
| Testy lokalne aplikacji | Paczka przechodzi walidator, a typy zmian zgadzają się z objaśnieniami |
| `spanish-checker` | 0 błędów. Sześć doprecyzowanych znaczeń i rozkazy *generar* dodane po jego uwagach; druga kontrola zmian bez uwag |

## Sprawdzone przy rozkładzie form i kolejności listy

2026-12-23 ([decyzje](DECISIONS.md) 140–143). Baza, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 202 testy, w tym 7 nowych, i lint bez błędów. Typ zmiany zgadza się z objaśnieniem wszystkich 13 503 form |
| Testy na emulatorze | Pełny przebieg, 249 testów: 1 z błędem i 1 pominięty (głos es-ES). Błąd był w teście, który sprawdzał dawny układ z głośnikiem obok kafelków. Po dostosowaniu do nowego układu przeszedł. Poprawka znaczka przy *vestíos* powstała po tym przebiegu; sprawdzają ją testy lokalne |
| Otwarcie czasu przy 400 hasłach | 5–23 ms bez zmian w temacie, 49–245 ms z szukaniem podobnych form (po dwie próby) |
| Zrzuty przy 400 hasłach | Lista w obu kolejnościach, *tengo*, *tuve*, *he hecho*; jasny i ciemny motyw oraz 320 dp z tekstem 200%: bez usterek |
| `spanish-checker`, typy zmian i podobne formy | Znalazł dwa błędy: *reúnete* było „Regularne”, a po pierwszej poprawce *vestíos* miało „Inny zapis akcentu”. Oba poprawione, trzecia kontrola bez uwag |

Niewykonane: telefon właściciela, ekran poziomo i TalkBack.

## Sprawdzone przy wspólnych elementach interfejsu

Gęstsze tabele czasów i jednakowe elementy ekranów, 2026-12-23 ([decyzja](DECISIONS.md) 133). Baza, `content/` i biblioteki bez zmian; w `docs/` trzy zdania specyfikacji i zrzuty 04, 07 i 08. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne i lint | 187 testów i lint bez błędów |
| Testy na emulatorze | 237, w tym 14 nowych: 236 przeszło, 1 pominięty (głos es-ES). Nie był to jeden czysty przebieg: w połowie zawiesił się system emulatora, a potem, na przeciążonym komputerze, przerwany został jeden test ćwiczenia. Przerwane i niewykonane testy powtórzono bez zmian w kodzie i przeszły |
| 411 × 914 dp z dolnym paskiem, czas z jedną rozwiniętą osobą | Cała tabela i „Brak danych” widoczne naraz |
| Cele dotyku i napisy | Co najmniej 48 dp; żaden tekst ani opis nie zawiera strzałki. Wyjątek: „← Wróć do karty” w książce |
| Przeglądanie tabel, zrzut bazy przed i po | Identyczny |
| Kolumna sekcji przy sześciu gęstościach i tekście 200% | Podpisy w jednej linii. Pierwsza wersja łamała „Biblioteka” przez zaokrąglenie o 1 px; test wykrywa ten błąd |
| Zrzuty: tabela, książka z dwiema osobami, notka i lista, oba motywy, zwykły ekran, 320 dp z tekstem 200%, poziomo | Obejrzane, bez usterek po poprawce kolumny |
| TalkBack na emulatorze, kolejność fokusu na ekranie hasła | Wróć → hasło ze znaczeniem → głośnik → zakładki |

Niewykonane: telefon właściciela i odsłuch mowy TalkBacka.

## Sprawdzone przy wyłączeniach z ćwiczeń (11a)

Dane i domena, bez zmian ekranów, 2026-12-22. Baza przechodzi z wersji 2 do 3; schematy 1 i 2, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, za zgodą właściciela.

| Próba | Wynik |
|---|---|
| Testy lokalne | 186 z 186, w tym 3 nowe: niezależność hasła i formy, formy dodane później, brak zdania zastępczego dla wyłączonego celu |
| Wszystkie testy na emulatorze, jeden przebieg | 219 z 222, 2 nieudane, 1 pominięty (brak głosu es-ES). 9 nowych testów przeszło |
| Powtórka całej klasy `PracticeFlowTest`, bez zmian w kodzie | Przeszła, razem z oboma wcześniej nieudanymi testami |
| Baza w wersji 1 i 2 z oceną, terminem, szkicem i otwartą książką | Po migracji wszystko na miejscu; 6 form → 5 → 0 → 5 → 6, termin ten sam, otwarta runda bez zmian |
| Forma wyłączona w trakcie rundy | Nadal pytana i oceniana; w następnej rundzie i w „Powtórz błędy” jej nie ma, po włączeniu wraca z tym samym stanem |
| Wszystkie hasła wyłączone | Pusta pula, brak terminu, pełna lista w wyszukiwarce |
| Zdania z paczki testowej Madryt | Wyłączony cel usuwa zdanie i jego zastępstwo; po włączeniu podmiana działa jak wcześniej |
| Import, korekta i cofnięcie | Wyłączenia bez zmian |
| Lint | 0 błędów, 5 ostrzeżeń o nowszych wersjach |

Nie przeszły `allTensesOpenFromTheBookAndReturnToIt` (wiersz sprawdzony od razu po stuknięciu, przed zapisem) i `quickReturnWaitsForTheTextOnItsWay` (aktywność nie zamknęła się na czas). Prawdopodobna przyczyna to przeciążony emulator, ale nie jest dowiedziona, a w pełni czystego przebiegu całości nie było. Nie sprawdzano telefonu, kompilacji release ani szybkości przy dużej liczbie wyłączeń.

## Sprawdzone przy tabelach czasów (10)

Ekran hasła i przejście z książki, 2026-12-22. Baza zostaje w wersji 2, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, za zgodą właściciela. Talia startowa ma tylko *pretérito perfecto simple*, więc pozostałe czasy pochodziły z paczek testowych, których nie ma w APK.

| Próba | Wynik |
|---|---|
| Testy lokalne | 183 z 183, w tym 4 nowe: podział 20 kategorii na zakładki, osoby możliwe w danym czasie, próg dwóch czasów |
| Wszystkie testy na emulatorze | 212 z 213, 1 pominięty: prawdziwy głos, bo świeży profil nie miał głosu es-ES; w dwóch wcześniejszych przebiegach ten test przeszedł. 12 nowych: kilka czasów i osób naraz, inne grupy, notka i powrót po obrocie i odtworzeniu, brak głosu, treść zmieniona pod ekranem, błąd odczytu, 320 dp z tekstem 200% w obu motywach, przejście z książki bez zmian w bazie |
| Lint, paczki w APK | 0 błędów, 5 ostrzeżeń o nowszych wersjach; tylko talia startowa |
| Ręcznie: dwa rozwinięte czasy → „?” → powrót | To samo przewinięcie, fokus na przycisku notki |
| Ręcznie: rozkaz, gerundio, dwa warianty, forma bez objaśnienia | Bez *yo*; „Forma nieosobowa”; oba warianty; „Brak objaśnienia budowy” |
| Ręcznie: karta → książka → wszystkie czasy → powrót | Ta sama karta, ten sam licznik i zapisana pomoc |
| Ręcznie: zakończenie procesu przy otwartej tabeli | Tabela wraca z rozwiniętym czasem |
| Ręcznie: oba motywy, 320 dp z tekstem 200% | Wszystko osiągalne; obejrzane na zrzutach |
| Ręcznie: TalkBack, od powrotu do paska | Kolejność jak na ekranie, osoba z formą to jeden przystanek; mowy nie słuchano |

Próba na małym ekranie wykryła, że „Oznajmujący” łamał się w środku wyrazu. Przy powiększonym tekście zakładki stoją teraz jedna pod drugą. Czysty był trzeci pełny przebieg. W pierwszym zawiodły 2 testy: jeden przez paczkę zostawioną po próbie ręcznej, drugi przewijał do stałego przycisku i jest poprawiony. W drugim zawiodły 2 inne, z importu i cofania, na przeciążonym emulatorze; po jego ponownym uruchomieniu przeszły bez zmian w kodzie. Nie sprawdzano telefonu, brzmienia wymowy ani kompilacji release.

## Sprawdzone przy liście czasowników (09b)

Ekran „Biblioteka” i dolny pasek, 2026-12-22. Baza zostaje w wersji 2, `docs/`, `content/` i biblioteki bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, za zgodą właściciela.

| Próba | Wynik |
|---|---|
| Testy lokalne | 179 z 179, w tym 8 nowych: spóźniona odpowiedź, błąd i ponowienie, strony 50/100/120, jedno doczytanie naraz, wybór pokazywanych form |
| Wszystkie testy na emulatorze | 201 z 201, w tym 10 nowych: 12 haseł, polskie znaczenie i forma, 0 wyników, szybkie pisanie, 230 haseł i odtworzenie stanu, import przy otwartym wyszukiwaniu, pusta biblioteka, błąd odczytu, 320 dp z tekstem 200% w obu motywach, przełączanie sekcji w trakcie rundy |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach; brak |
| Ręcznie: oba motywy, zwykły ekran i 320 dp z tekstem 200%, klawiatura Gboard | Wszystko osiągalne; obejrzane na zrzutach |
| Ręcznie: „co” → obrót i przewinięcie → zakończenie procesu | To samo zapytanie, wyniki i miejsce na liście |
| Ręcznie: TalkBack, od tytułu do paska | Kolejność jak na ekranie, hasło to jeden przystanek; mowy nie słuchano |

Próba na emulatorze wykryła dwa błędy, już poprawione: przycisk czyszczenia miał 40 dp zamiast 48, a przy tekście 200% podpisy na pasku stały na różnej wysokości. Nie sprawdzano telefonu, szybkości (p95 z G02) ani kompilacji release.

## Sprawdzone przy wyszukiwarce (09a)

Sam odczyt, bez ekranu: `LibraryRepository.search`, 2026-12-22. Baza zostaje w wersji 2, pliki schematów i `docs/` bez zmian. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu.

| Próba | Wynik |
|---|---|
| Testy lokalne | 171 z 171, w tym 6 nowych: bezokolicznik, znaczenia po przecinku, ł, puste zapytanie, porządek z ñ, jedno hasło mimo kilku trafień |
| Oba nowe zapytania SQL na SQLite na komputerze: schemat 2, talia startowa, *ir*, *ser* i 2000 sztucznych haseł | *salió* i *salio* → *salir*; *fui* → *ir* i *ser*; wycofana forma lub hasło znika. Odpowiedzi szukane po istniejącym indeksie |
| Drugi wynik na granicy strony, hasło trafione na kilka sposobów, pusty wynik | Każde hasło raz, ta sama łączna liczba na każdej stronie |
| Wycofanie i przywrócenie hasła oraz formy | Znikają z wyników i wracają |
| Otwarte wyszukiwanie „wracać” → zatwierdzenie Madrytu → cofnięcie | Brak wyniku → *volver* → brak wyniku, bez ponownego pytania |
| Liczba zapytań przy 4 i przy 2004 hasłach | Taka sama: 3 z tekstem, 2 bez |
| Wszystkie testy na emulatorze | 190 z 191, 1 pominięty: prawdziwy głos, bo profil nie ma głosu es-ES |
| Kompilacja, lint, `INTERNET` | Powodzenie; 0 błędów, 5 ostrzeżeń o nowszych wersjach; brak |

Szybkości (p95 z G02) nie mierzono, telefonu nie używano.

## Sprawdzone przy zgodzie na wydanie talii (08c)

Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, 2026-12-22. Baza zostaje w wersji 2, pliki w `content/` i schematy bez zmian. Zmienione talie to kopie w testach. Wszystkie próby to testy automatyczne.

| Próba | Wynik |
|---|---|
| Obecny plik a dowód zgody | Skrót `53594783…cecc3703`. Pełny raport `spanish-checker` z 2026-12-20 dotyczył wcześniejszego wydania; różnice to opis `source` i jedno zdanie notki, sprawdzone osobno i zatwierdzone (decyzja 37). Subagenta nie uruchamiano ponownie |
| Ten sam plik z LF i CRLF | To samo wydanie, zatwierdzone |
| Zmieniona talia pod tym samym ID albo brak dowodu, czysta baza | Release: nic nie zapisano; debug: jawny przykład |
| Niezatwierdzona, uszkodzona lub nieczytelna talia przy istniejącej | Bez propozycji, nauka działa, baza bez zmian |
| Nowsza zatwierdzona talia, dwa starty, wcześniejszy przykład | Tylko propozycja; baza i oznaczenie przykładu bez zmian |
| Lokalna poprawka i odrzucenie | Osobny konflikt; poprawka zostaje, propozycja nie wraca po restarcie |
| Zgoda → restart → cofnięcie | Zmieniony jeden wpis, potem powrót; próba i termin identyczne. Po cofnięciu propozycja wraca |
| Wszystkie testy razem | 165 lokalnych; na emulatorze 185 z 186, 1 pominięty: prawdziwy głos, bo profil nie ma głosu es-ES |
| Lint, `INTERNET`, paczki w APK debug | 0 błędów, 5 ostrzeżeń o nowszych wersjach; brak; tylko talia startowa |

Nie sprawdzano telefonu, TalkBacka, wyglądu propozycji okiem ani kompilacji release; regułę release sprawdzają testy.

## Sprawdzone przy cofaniu (08b)

Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, 2026-12-22. Baza zostaje w wersji 2, pliki schematów bez zmian. Wszystkie próby to testy automatyczne.

| Próba | Wynik |
|---|---|
| Talia → Madryt → Walencja → ocena luki Walencji → cofnięcie i ponowne otwarcie bazy | 15/79/18 → 15/79/10; te same ID zdań, próby, terminy i dziennik |
| Ponowne dodanie tych samych ID i drugie cofnięcie | Historia nauki wraca do tych samych wpisów, numery wersji tylko rosną |
| Madryt przed Walencją | Zablokowany, z listą 6 zdań i kolejnością |
| Późniejsza ręczna korekta (wpisana przez test), z dziennikiem i bez | Blokuje starszą zmianę; bez dziennika zostaje nietknięta |
| Wielokrotne stuknięcie i ponowienie po restarcie | Cofnięta jedna partia |
| Awaria w połowie i zmiana biblioteki pod podglądem | Baza jak przed próbą |
| Powrót dawnego klucza, poprawka tłumaczenia | Pytanie pominięte bez oceny, zgoda na ukrywanie wskazówek znika; samo tłumaczenie nie rusza planu |
| Oceniona i nieoceniona karta z otwartą książką, po cofnięciu i restarcie | „Brak danych” i zachowana ocena; nieoceniona pominięta bez kary |
| 320 dp z tekstem 200%, ciemny motyw | Podgląd i potwierdzenie osiągalne |
| Wszystkie testy razem | 164 lokalne. Pełny przebieg na emulatorze: 176 z 178, 1 pominięty (prawdziwy głos), 1 nieudany: `UndoFlowTest` na końcu zamykał przyciskiem „Wstecz” własną aktywność. Test poprawiony, cała klasa przechodzi, 6 z 6; pełnego przebiegu nie powtarzano |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Nie sprawdzano telefonu, TalkBacka, wyglądu ekranu okiem ani kompilacji release.

## Sprawdzone przy zatwierdzaniu (08a)

Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, 2026-12-22. Baza zostaje w wersji 2.

| Próba | Wynik |
|---|---|
| Talia → Madryt → ten sam Madryt → Walencja, z ponownym otwarciem bazy po każdym kroku | 12/72/0 → 15/79/10 → 15/79/10 → 15/79/18; 72 objaśnienia, 1 notka; dwa kroki do cofnięcia, nie trzy |
| Postęp *hacer.pret.2pl* i wszystkie tabele nauki | Bez zmian; formy talii bez nowej wersji |
| Ten sam szkic zatwierdzony dwa razy równolegle i ponownie po Walencji | Jedna partia, za każdym razem ten sam wynik |
| Dwa szkice z jednego podglądu, równolegle | Jeden zapisany, drugi dostaje nowe różnice |
| Forma przeciw wyłączeniu | Bez decyzji nic; „pomiń” zapisuje tylko decyzję; „zastąp” wycofuje wyłączenie, z pełnym stanem przed i po |
| Starszy szkic po ręcznej poprawce, po nowszym imporcie i po cofnięciu partii (poprawka i cofnięcie wpisane przez test) | Zapis przerwany; poprawka wymaga osobnej decyzji i zostaje |
| Awaria w połowie zdań i na wpisie dziennika, potem ponowne otwarcie bazy | Wszystkie tabele jak przed próbą, ponowienie działa |
| Zmieniona odpowiedź i wycofana forma w trakcie rundy i quizu | 3 pytania pominięte bez oceny, zgoda na ukrywanie wskazówek znika; zmiana tłumaczenia nie rusza planu |
| Zostawiona lokalna odpowiedź przy objaśnieniu nowej | Zatwierdzenie zablokowane z podaniem wpisu |
| Każdy rodzaj wpisu z dziennika odczytany ponownie jako paczka | Identyczny z oryginałem |
| Wszystkie testy razem | 153 lokalne. Pełny przebieg na emulatorze: 155 z 157, 1 pominięty (prawdziwy głos), 1 nieudany: `MainActivityTest` zastał w aplikacji paczkę zatwierdzoną wcześniej ręcznie. Na czystej instalacji cała ta klasa przechodzi, 8 z 8; pełnego przebiegu nie powtarzano |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |
| Ręcznie: wybór pliku z konfliktem → szkic → „Zastąp” → potwierdzenie | „Nowe wpisy: 20, zmienione: 1” |
| Ręcznie: 320 dp z tekstem 200%, ciemny motyw | Zatwierdzenie i potwierdzenie osiągalne |

Nie sprawdzano telefonu, TalkBacka, czasu zatwierdzania dużej paczki ani kompilacji release.

## Sprawdzone przy szkicu importu (07c)

Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, 2026-12-22. Baza zostaje w wersji 2.

| Próba | Wynik |
|---|---|
| Paczka 5 MiB: kontrola, zapis, ponowne otwarcie bazy, wznowienie | Ten sam tekst i różnice; ok. 2,2 s, 0,1 s i 2 s. Odczyt całego pola naraz kończy się błędem Androida, stąd porcje |
| 5 MiB i 1 bajt, także z pliku o nieznanym rozmiarze lub bez końca | Odmowa, reszta pliku nieczytana |
| Błędne UTF-8, powtórzone pole, nieznana forma, sam adres URL, brak pliku | Odmowa z przyczyną, baza bez zmian |
| Anulowanie zablokowanego i nieskończonego odczytu | Plik zamknięty, wynik nie wraca |
| Brak miejsca | Podgląd zostaje, ponowienie zapisuje szkic |
| Szkic po zmianie biblioteki | Różnice policzone na nowo; gdy zniknęła forma, raport, a szkic zostaje |
| Zapis i odrzucenie w trakcie rundy z oceną | Wszystkie tabele poza `drafts` bez zmian |
| Wszystkie testy razem | 143 lokalne; na emulatorze 143 z 144, 1 pominięty: prawdziwy głos, bo profil nie ma głosu es-ES |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |
| Ręcznie: systemowy wybór pliku, zapis, zakończenie procesu, wznowienie | Szkic na liście i otwiera się |
| Ręcznie: 320 dp z tekstem 200%, ciemny motyw | Wszystko osiągalne |
| Ręcznie: TalkBack, lista szkiców i podgląd | Kolejność jak na ekranie, szkic otwiera podwójne stuknięcie; mowy nie słuchano |

Próba ręczna wykryła błąd, którego nie łapały testy: plik wybrany po tym, jak system zakończył aplikację przy otwartym selektorze, przepadał. Jest poprawiony i sprawdzony ręcznie, bez testu automatycznego. Dwa wcześniejsze pełne przebiegi na emulatorze miały po jednym niepowodzeniu poza importem: test książki wciskał „Wstecz” w trakcie zapisu (poprawiony, 10 z 10 powtórek), a raz Android nie zamknął na czas aktywności testowej (nie powtórzyło się po czystym starcie emulatora). Nie sprawdzano telefonu, plików z chmury ani kompilacji release.

## Sprawdzone przy porównaniu paczki (07a)

Samo porównanie, bez ekranu i zapisu. `LibraryRepository.excerptFor` czyta w jednej transakcji tylko to, czego dotyka paczka, po 900 kluczy, a `PackComparer.compare` sprawdza paczkę i liczy różnice. Baza zostaje w wersji 2. Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, 2026-12-22.

| Próba | Wynik |
|---|---|
| Madryt na talii startowej | Hasła +3, 3 identyczne; formy +7, identyczna *hacer.pret.2pl*; zdania +10; regularność haseł zachowana |
| Walencja w pustej bibliotece i po Madrycie | Odrzucona w całości za brak odwołań; +8 zdań |
| Zmieniona odpowiedź, bezokolicznik, cel zdania, możliwa kopia | Osobne konflikty z dozwolonymi decyzjami; zależne zdania w całości, ze wszystkimi wariantami |
| Forma i wyłączenie, w obie strony | Osobne konflikty; wycofane wpisy nie kolidują |
| Kolejność | Wpisów: bez znaczenia. Odpowiedzi, form w zdaniu i przykładów: różnica |
| Błędny wpis | Cała paczka odrzucona, ze ścieżką i identyfikatorem |
| Cała baza przed porównaniem, po nim i po ponownym otwarciu pliku | Identyczna |
| 1000 haseł i 1000 form | Policzone, także gdy wszystkie formy są zmienione |
| Wszystkie testy razem | 134 lokalne; na emulatorze 128 z 129, 1 pominięty: prawdziwy głos, bo profil nie ma głosu es-ES |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Nie mierzono czasu ani pamięci przy paczce bliskiej 5 MiB. Kompilacji release nie powtarzano.

## Sprawdzone przy limicie odpowiedzi (07b)

Emulator API 37, profil `Spanigation_M1_Testy` tylko do odczytu, wersja próbna, 2026-12-22.

| | Przed | Po |
|---|---|---|
| Limit odpowiedzi w paczce v1 | 120 punktów kodowych | Bez zmian |
| Limit pola i paska znaków | 60 jednostek UTF-16, osobno w dwóch miejscach | 120 punktów kodowych po złożeniu do NFC, jedna reguła `fitsAnswer` |
| Nadmiar | Odrzucany po cichu | Odrzucany w całości: „Tekst bez zmian. Limit: 120 znaków.” |

| Próba | Wynik |
|---|---|
| Testy lokalne: 60, 61, 120 i 121 znaków (*a*, *ñ*, emoji) w paczce i w polu | Obie strony zgodne |
| Testy: litera z osobnym akcentem, znak spoza BMP | Liczone jako jeden znak; kursor nadal w jednostkach UTF-16 |
| Testy: klawiatura, wklejenie, á…ñ i zaznaczenie przy limicie | Nadmiar odrzucony, tekst, kursor i zaznaczenie bez zmian; zaznaczenie zwalnia swoje miejsce |
| Testy: 120 znaków przez Enter i podwójne stuknięcie „Sprawdź” | Jedna próba; po „Dalej” w bazie nie zostaje żaden tekst |
| Test: 120 znaków z kursorem w środku → odtworzenie z pliku bazy → książka → powrót | Ten sam tekst i kursor |
| Ręcznie: zwykły ekran, jasny motyw, klawiatura | Komunikat i całe „Sprawdź” widoczne razem |
| Ręcznie: 320 dp z tekstem 200%, ciemny motyw, klawiatura | Komunikat widoczny, także gdy wcześniej był przewinięty; „Sprawdź” po przewinięciu |
| Wszystkie testy razem | 123 lokalne; na emulatorze 123 z 124, 1 pominięty: prawdziwy głos, bo profil nie ma głosu es-ES |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Próba ręczna wykryła błąd, którego nie łapały testy: kolejne odrzucenie nie przywracało komunikatu przewiniętego poza ekran. Jest poprawiony i ma test. Nie sprawdzano telefonu ani TalkBacka, a wklejanie sprawdza tylko test. Kompilacji release nie powtarzano.

## Sprawdzone przy odsłuchu (05b)

Przyciski i źródła tekstu były gotowe od etapu 07. Zmieniła się obsługa silnika mowy i doszły testy. Emulator API 37, profil `Spanigation_Odbior` tylko do odczytu, wersja próbna, 2026-12-22.

| Problem znaleziony w kodzie | Teraz |
|---|---|
| Spóźniona odpowiedź poprzedniego połączenia lub szukania głosu mogła przywrócić przycisk | Pomijana |
| Silnik, który padł w tle, nie wracał do końca życia procesu | Nowe połączenie przy powrocie |
| Spóźniony koniec pierwszego czytania kończył drugie czytanie tego samego tekstu | Każde czytanie ma własny numer |
| Po powrocie przycisk był widoczny przed ponownym potwierdzeniem głosu | Wraca dopiero po potwierdzeniu |
| Spóźnione stuknięcie mogło przeczytać tekst poprzedniego ekranu | Czytany jest tylko tekst widoczny na bieżącym ekranie |

| Próba | Wynik |
|---|---|
| Reguły, atrapa silnika (10 testów lokalnych) | es-MX, es-US, sieciowy i niezainstalowany es-ES, błąd wyboru, wyjątki silnika: brak przycisku, nauka działa |
| *conseguir · yo* w myślach (atrapa głosu) | Przed odkryciem tylko *conseguir*, także w nazwie przycisku; po odkryciu *conseguí* |
| *conseguir · 3sg*, wpis „conseguio” (atrapa głosu) | Przed „Sprawdź” *conseguir*, potem *consiguió*, w książce *conseguisteis* |
| Zmiana osoby, karty, tło, wyjście, ponowne stuknięcie (atrapa głosu) | Cisza; nic nie rusza samo. Pomoc, pozycja, próby i terminy bez zmian |
| 320 dp z tekstem 200%, dwie osoby rozwinięte | Sprawdzone przyciski odsłuchu osiągalne, co najmniej 48 dp |
| Prawdziwy głos emulatora, tryb samolotowy | Test czyta do końca, zatrzymuje i czyta ponownie; system zgłasza odtwarzanie. **Dźwięku nikt nie słyszał** |
| Ręcznie: silnik mowy ubity w tle, powrót do karty | Przycisk wraca i znowu czyta |
| Wszystkie testy razem | 118 lokalnych, 118 na emulatorze |
| Lint, `INTERNET`, mikrofon | 0 błędów, brak, brak |

Poprzedniego kodu nie uruchamiano dla porównania: problemy wynikają z jego analizy. Kompilacji release nie powtarzano.

## Sprawdzone przy notce „O czasie” (05a)

Treść, kolejność W4 i odsłuch były już gotowe. Zmienił się tylko odstęp nad nagłówkami sekcji, doszły testy. Emulator API 37, profil `Spanigation_Odbior` uruchomiony tylko do odczytu, wersja próbna, 2026-12-22.

| Próba | Wynik |
|---|---|
| Odstęp nad nagłówkiem sekcji i pod nim | Przed: 8 i 8 dp, sekcje się zlewały. Po: 16 i 8 dp |
| Test: cała notka z bazy, w kolejności danych | Sens, wskazówki, kontrast, pułapka, 4 przykłady; w każdym ES, PL, „Dlaczego?”, „Posłuchaj” |
| Test: język i nagłówki | Całe zdanie hiszpańskie oznaczone es-ES; 6 nagłówków dla czytnika ekranu |
| Test: ta sama notka przy 12 hasłach; brak notki i brak objaśnienia formy | Jedna wspólna; dwa różne komunikaty |
| Test: akapit ok. 800 znaków, 320 dp z tekstem 200%, oba motywy | Nic nie wychodzi poza ekran, ostatni przykład i dolny powrót osiągalne |
| Test i ręcznie: przewinięcie do końca i powrót | Ta sama karta, „Z pomocą książki”, 0 prób |
| Ręcznie: 320 dp z tekstem 200%, oba motywy | Obejrzane na zrzutach |
| Ręcznie: TalkBack, od „O czasie” do dolnego powrotu | Kolejność jak na ekranie; przykład to jeden przystanek, „Posłuchaj” osobny |
| Wszystkie testy razem | 108 lokalnych, 115 na emulatorze |
| Lint | 0 błędów |

Skoku TalkBacka po samych nagłówkach nie wykonano gestem, mowy nie odsłuchano. Kompilacji release nie powtarzano.

## Sprawdzone przy porównaniu osób (04)

Kilka osób naraz i migracja 1 → 2 były już gotowe (W3). Doszła kontrola poleceń książki i testy; baza zostaje w wersji 2. Emulator API 37, profil `Spanigation_Odbior`, wersja próbna, 2026-12-22.

| Próba | Przed | Po |
|---|---|---|
| Spóźnione rozwinięcie, zwinięcie lub zamknięcie książki po przejściu dalej albo zakończeniu rundy | Zmieniało zapis | Odrzucone, baza bez zmian |
| Rozwinięcie formy innego hasła, innego czasu lub nieistniejącej | Zapisywane | Odrzucone, baza bez zmian |

| Próba na nowym kodzie | Wynik |
|---|---|
| Dwa wiersze, zwinięcie osoby z karty, odtworzenie z pliku bazy, zwinięcie ostatniego | Wraca ten sam zbiór, ✓ stale przy osobie z karty, książka sama się nie zamyka |
| Reguła ostatnio rozwiniętej osoby | Widoczna bez przewijania, w drzewie dostępności raz |
| Wstecz tuż po rozwinięciu wiersza; rozwinięcie po zamknięciu | Ten sam wpis i kursor, fokus na „Książka”, książka się nie otwiera |
| Poprawny wpis z pomocą | Jedna próba, `step` = 0, jedna poprawka |
| Forma nieosobowa w książce na ekranie | „Forma nieosobowa”, bez zaimka |
| Ręcznie: wpis „abcd” z kursorem po 2. znaku, zwinięte *yo*, rozwinięte *él*, zabicie procesu | Nowy proces, ta sama książka; po powrocie wpis, kursor i fokus bez zmian, 0 prób |
| Wszystkie testy razem | 108 lokalnych, 114 na emulatorze |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Książki z TalkBackiem i na telefonie nie sprawdzano, dźwięku nie słuchano. Kompilacji release nie powtarzano.

## Sprawdzone przy karcie jak w Z01 (03)

Emulator API 37, wersja próbna, 2026-12-22. Próby ręczne na osobnym, czystym profilu.

| Próba | Wynik |
|---|---|
| Odkrycie karty, przed zmianą i po niej | Przed: „Książka” zjeżdżała o 188 px. Po: osoba, „Książka” i podpis w tym samym miejscu |
| Ręcznie: 2 × „Umiem”, „zzzz”, wpis „ab” → Dzisiaj → motyw → „Wznów” → ñ, reszta „Umiem” | „añb”, 9 z 10, wraca tylko 3. karta, potem 1 z 1; w bazie 11 prób, 10 kluczy, żadnego pozostawionego tekstu |
| Ta sama ścieżka jako test w zainstalowanej aplikacji | Przechodzi |
| Stuknięcia w stare miejsce, podwójne stuknięcia, spóźnione polecenia do poprzedniej karty | Bez oceny i bez odkrycia następnej karty |
| Szybka akcja z ręcznie przesuwanym zegarem | Po 299 ms przycisk jest widoczny, ale pomijany; po 300 ms działa. Tak samo Wstecz z książki |
| „trabaje” i „comi” zamiast *trabajé*, ponowne otwarcie | „Sprawdź akcent” oraz „Do powtórki”; za każdym razem jedna próba, bez samooceny |
| Ręcznie: „comi” klawiszami Gboard | Brak podpowiedzi „comí” |
| Ręcznie: 320 dp z tekstem 200%, oba motywy, otwarta klawiatura, obrót odkrytej karty | Wszystko osiągalne, karta wraca odkryta i nieoceniona |
| Ręcznie: TalkBack, karta w myślach | Jeden przystanek i jedno odkrycie, fokus na odpowiedzi, przyciski oceny dopiero po odkryciu |
| Wszystkie testy razem | 108 lokalnych, 110 na emulatorze |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Pierwszy przebieg na emulatorze miał 3 błędy w testach. Jeden z nich to wyścig z otwieraniem klawiatury w starszym teście małego ekranu; test czeka teraz na otwartą klawiaturę. Mowy TalkBacka nie odsłuchano, a książki z TalkBackiem nie sprawdzano. Kompilacji release nie powtarzano.

## Sprawdzone przy aktualnych terminach (02b)

Emulator API 37, wersja próbna, 2026-12-22.

| Próba | Wynik |
|---|---|
| Testy: cała pula na jutro, 23:59 → 00:01, strefa w obie strony, doby 23- i 25-godzinna, ta sama subskrypcja | Właściwa runda lub najbliższy termin |
| Testy: nowy dzień przy rozpoczętej rundzie | Te same karty i zaimki |
| Testy: podsumowanie po zmianie dnia | Wyniki bez zmian, dostępność kolejnej rundy się aktualizuje |
| Testy: 12 zaległych błędów | „Powtórz błędy · 10 z 12 form”, runda 10 kart |
| Ręcznie: zmiana strefy emulatora przy otwartym podsumowaniu i Dzisiaj, także przy aplikacji w tle | Ekran przelicza się w obie strony bez ponownego uruchomienia |
| Ręcznie: katalog ustawień tylko do odczytu → wybór motywu → przywrócenie → „Ponów” | Zostaje poprzedni motyw, komunikat widać także po zwinięciu, ponowienie zapisuje wybór |
| Test całej rundy: na karcie 4 wpis z kursorem → Dzisiaj → zmiana motywu → „Wznów” | Ta sama karta, wpis i kursor, bez nowej oceny |
| Wszystkie testy razem | 108 lokalnych, 104 na emulatorze |
| Lint, `INTERNET` | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Prawdziwej północy nie czekano: ręcznie datę zmieniała strefa. Testy lokalne nie dostały nowych przypadków, bo nowe zachowanie sprawdza się na bazie i ekranie. Nie obejrzano nowych tekstów przy 320 dp z tekstem 200% ani podsumowania z 12 błędami. Kompilacji release nie powtarzano.

## Sprawdzone przy ochronie szkicu (02a)

Emulator API 37, wersja próbna, 2026-12-22.

| Próba | Przed | Po |
|---|---|---|
| Tekst w bazie po „Dalej”, odkryciu, „Nie wiem”, pominięciu i zamknięciu rundy | Zostawał | Pusty, kursor 0 |
| Tekst ocenionej odpowiedzi przed „Dalej” | Zachowany | Zachowany |
| Spóźniony zapis do zamkniętej rundy lub niebieżącej pozycji | Przyjęty | Odrzucony |
| Zapis starszej lub równej wersji | Odrzucony | Odrzucony |
| Proponowane porządki na 12 sztucznych wierszach | — | 10 wyczyszczonych, powtórka nie zmienia nic, zostają bieżące pytanie i wynik |
| Testy lokalne | 101 | 108, w tym 7 nowych: kolejność zapisów, awaria, ponowienie, odmowa, zamknięcie ekranu |
| Testy na emulatorze | 86 | 96 z 96, w tym 10 nowych; jeden pełny przebieg |
| Lint, `INTERNET` | 0 błędów, brak | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak |

Stan „przed” w czterech pierwszych wierszach pochodzi z poleceń SQL starego kodu na oddzielnej bazie SQLite na komputerze. Błąd zapisu, książkę i szybki powrót sprawdzają testy na emulatorze, tylko na nowym kodzie. Wyglądu nowego komunikatu nie obejrzano na zrzutach.

## Kontrakt dla cofania i quizów

- `LibraryRepository.search` to jedyna wyszukiwarka i lista haseł. Oddaje strumień jednej strony z łączną liczbą haseł; filtr listy (`VerbFilter`) działa obok `active`, nie zamiast niego.
- Wyłączenia z ćwiczeń: `LibraryRepository.setInPractice` ustawia jawny stan hasła lub formy, a `practiceExclusions` go oddaje. Pomijają je `formCandidates` i `exerciseCandidates`, więc każdy nowy sposób układania rundy ma brać kandydatów stamtąd. Zdanie liczy się według formy docelowej. `countFormPool(filter, ignoresExclusions = true)` mówi, czy pula jest pusta przez wyłączenia.
- Ulubione: `LibraryRepository.setFavorite` i `favorites`, bez klucza obcego. Wycofane hasło zostaje w `favorites`, a aktywne zapytania je pomijają.
- W `PracticeSetDraft` wybór jest jawny, a w `FormFilter` pusty zbiór znaczy „bez ograniczeń”. Zamienia je tylko `toFilter()`; brak wyboru daje `null`.
- `PackImport.approve` to jedyna droga ze szkicu do biblioteki. W jednej transakcji rozpoznaje ponowienie, liczy porównanie od nowa, sprawdza cały wynik (`PackResolver`) i zapisuje go (`PlanWriter`).
- `ChangeHistory` to jedyna droga cofania. `undo` przyjmuje obejrzany podgląd, w transakcji liczy go od nowa i przy każdej różnicy niczego nie zapisuje. Ręczna korekta (etapy 10–11) ma zapisywać partię z wpisami `changes`, inaczej nie da się jej cofnąć i zablokuje cofnięcie wcześniejszej zmiany.
- `changes`: `recordType` to nazwa `RecordType`, a `before` i `after` mają format z `recordSnapshot`, z numerem wersji, aktywnością i partią. Wiersze `DECISION` to wybory użytkownika, nie zmiany.
- Edycja ręczna ma tworzyć partię `MANUAL`; po niej import pyta o zgodę na zastąpienie wpisu.

- `DraftKeeper` (`domain/learning`) jest jeden na rodzaj rundy i zapisuje wpisywany tekst po kolei. `unsaved` to tekst jeszcze niepotwierdzony przez bazę. Ma jedno miejsce, bo tekst przyjmuje tylko pytanie na ekranie, dlatego quizy mają osobny egzemplarz.
- `LearningDao.setPhase` zmienia fazę i czyści tekst. Wyjątkiem jest `setChecked`, który zachowuje oceniony wpis.
- `BookPage.of` (`domain/library`) składa stronę książki z danych. Rozkład, który nie odtwarza bezokolicznika i odpowiedzi, jest pomijany, a ekran pisze „Brak objaśnienia budowy”.
- `LibraryRepository.bookPage` czyta wszystko w jednej transakcji. Po wycofaniu czasownika strona zostaje, ale bez form.
- `SessionRepository`: `openBook` zapisuje pomoc i otwarcie jednym poleceniem SQL, dalej `setUnfolded` i `closeBook`. Wszystkie trzy działają tylko dla bieżącego pytania otwartej rundy, a `setUnfolded` tylko dla form z tej samej strony. Zbiór rozwiniętych form jest w `session_occurrences.openBookForms` jako lista JSON: brak wartości to zamknięta książka, pusta lista to otwarta ze zwiniętymi wierszami.
- `ReviewRepository.undoLast` cofa tylko to, co wskaże `Session.undoable`, i korzysta z `voidAttempt`. Samo `voidAttempt` nie otwiera pytania ponownie. `LearningDao.attempt(sessionId, position)` oddaje tylko ważną ocenę.
- `ReviewRepository.grade` przyjmuje zasadę akcentu. Wynik `AccentRetry` niczego nie zapisuje; o tym, czy szansa została już użyta, pamięta ekran. Quizy używają tej samej zasady co ćwiczenia.
- `SessionRepository.recordHelp` zapisuje pomoc przed pokazaniem części rozwiązania. `FormHint` nigdy nie zawiera całej odpowiedzi.
- Książka to krok ekranu ćwiczeń (`PracticeStep.Book`), a nie osobny adres nawigacji.
- `Speaker` (`domain/speech`) czyta tekst. `PracticeStep.Card.spoken` pilnuje, żeby przed odkryciem był to tylko bezokolicznik.

## Sprawdzone przy W3

Emulator API 37, wersja próbna, 2026-12-21.

| Próba | Wynik |
|---|---|
| Plik bazy w wersji 1 z otwartą książką, oceną, terminem i wpisem | Ta sama osoba rozwinięta, reszta bez zmian |
| Rzeczywista runda z wersji 1 (4 oceny, 10 kart, książka zamknięta) po aktualizacji aplikacji | Wszystkie tabele z danymi identyczne, powiązania poprawne, „Wznów · karta 5/10” |
| Trzy osoby rozwinięte, odtworzenie z pliku bazy; ręcznie także zabicie procesu | Wraca ten sam zbiór; ✓ przy osobie z karty |
| Wszystkie zwinięte, odtworzenie z pliku bazy | Książka nadal otwarta i zwinięta |
| Powtórzone polecenia zwijania i rozwijania | Bez zmiany wyniku |
| Wpis z kursorem → książka → kilka osób → powrót | Ta sama karta, wpis i kursor |
| 320 dp z tekstem 200%, dwie osoby (test) | Oba powroty osiągalne |
| Jasny i ciemny motyw | Obejrzane na zrzutach |
| Wszystkie testy razem | 101 lokalnych, 86 na emulatorze |
| Lint, `INTERNET`, kompilacja release | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak uprawnienia, powodzenie |

## Sprawdzone przy poprawkach W1, W2 i W4

Emulator API 37, wersja próbna, 2026-12-21.

| Próba | Wynik |
|---|---|
| Stuknięcie brzegu karty; podwójne stuknięcie | Odkrywa bez oceny; pytanie i wysokość karty bez zmian |
| Karta w drzewie dostępności | Jeden przycisk z kategorią, osobą i instrukcją, bez rozwiązania |
| Wpis: identyczny, inny poprawny wariant (*fuese*), „comi” | Pierwszy bez powtórzenia, dwa pozostałe obok wzorca; „comi” bez wzmianki o akcencie |
| Wpis „comi” w Gboard | Brak paska podpowiedzi; „Sprawdź” samo wsuwa się nad wyższą klawiaturę |
| Motyw i szczegóły wersji | Zwinięte, „Wersja próbna” widoczna, wybór motywu zostaje |
| Notka | Sens, wskazówki, kontrast, pułapka, 4 przykłady |
| Przyciski „Posłuchaj” w książce (głos zastępczy w teście) | Każdy ma inną nazwę |
| Oba motywy; 320 dp z tekstem 200% w ciemnym | Obejrzane na zrzutach |
| Wszystkie testy razem | 101 lokalnych, 84 na emulatorze |
| Lint, `INTERNET`, kompilacja release | 0 błędów, 5 ostrzeżeń o nowszych wersjach, brak uprawnienia, powodzenie |

Przy tekście 200% bardzo długa forma może zająć dwa wiersze i wtedy karta rośnie po odkryciu.

## Sprawdzone w etapie 07

Emulator API 37, wersja próbna. Próby ręczne w trybie samolotowym.

| Próba | Wynik |
|---|---|
| 72 rozkłady przez stronę książki, na JVM i z bazy po ponownym otwarciu | Wszystkie odtwarzają bezokolicznik i odpowiedź |
| *conseguir*: e → i tylko w obu trzecich osobach, *vosotros* bez zmiany; *hizo*, *hiciste*, *hablé*, *comieron* | Zgodnie z tabelą B02 |
| Wpis „cosegu” z kursorem po 2. znaku → książka → inna osoba → odtworzenie z pliku bazy → powrót | To samo pytanie, wpis i kursor; fokus na „Książka” |
| Książka przed odpowiedzią i po odkryciu | Przed: próba z pomocą. Po: bez wpływu |
| Błąd zapisu pomocy | Książka się nie otwiera; ponowienie działa |
| *habéis vuelto* w dwóch częściach, *fui* bez rozkładu, *fuera/fuese* z jednym objaśnieniem, brak form, „nie dotyczy”, brak notki | Pokazane wprost, nic nie jest dopowiadane |
| Forma nieosobowa na stronie książki | Tylko test danych na JVM |
| Bloki w drzewie dostępności | Brak; zostaje jedno zdanie reguły |
| Zabicie procesu w książce na innej osobie | Wraca ta sama strona i osoba |
| 320 dp, tekst 200%; jasny i ciemny motyw | Obejrzane na zrzutach |
| „Posłuchaj” przed odkryciem i po nim (głos zastępczy w teście) | Najpierw bezokolicznik, potem forma |
| Wybór głosu na prawdziwej liście 473 głosów emulatora | Żaden es-ES nie jest zainstalowany, przycisku nie ma |
| Wszystkie testy razem | 101 lokalnych, 79 na emulatorze, dwa pełne przebiegi |
| Lint, `INTERNET`, kompilacja release | 0 błędów, brak uprawnienia, powodzenie |

## Sprawdzone w etapie 06

Emulator API 37, tryb samolotowy, wersja próbna.

| Próba | Wynik |
|---|---|
| Odbiór ręczny: 10 kart na przemian w myślach i wpisywanych | Dokładnie 10 prób w bazie, liczone po każdej karcie |
| Podwójne stuknięcie „Umiem” | Jedna próba, następna karta nieodkryta |
| Zabicie procesu na karcie 5 z wpisanym „habl” | Wraca karta 5, ocenione 4, tekst zachowany |
| Puste pole, klawisz ñ, Enter, „Nie wiem” | Puste nie ocenia; reszta działa |
| „Powtórz błędy” po rundzie z 7 błędami | Runda z 7 kart |
| Rozwiązanie w drzewie dostępności przed odkryciem | Brak (test i `uiautomator`) |
| 320 dp, tekst 200%, otwarta klawiatura | Pole, znaki i „Sprawdź” osiągalne po przewinięciu |
| Zwykły ekran 1080 × 2400, otwarta klawiatura | „Sprawdź” widoczne w całości bez przewijania |
| Jasny i ciemny motyw | Obejrzane na zrzutach |
| Wszystkie testy razem | 94 lokalne, 70 na emulatorze |
| Lint, `INTERNET`, kompilacja release | 0 błędów, brak uprawnienia, powodzenie |

## Sprawdzone w etapie 05

| Próba | Wynik |
|---|---|
| Pełna talia bez historii, ziarna 0–999 | Zawsze 10 różnych czasowników, osoby 2/2/2/2/1/1, żadnych jednakowych osób obok siebie |
| Te same dane w innej kolejności, ziarna 0–999 | Identyczny plan; plan dla ziarna 7 taki sam na JVM i na Androidzie |
| 400 nieregularnych pul: dobór kart | Równy najlepszemu ze wszystkich możliwych wyborów |
| 300 nieregularnych pul: kolejność | Równa najlepszej ze wszystkich permutacji |
| Jedna osoba, niepełne tabele, formy nieosobowe, rozkazy | Zgodnie z regułami D |
| Odbiór: błąd w `hacer.pret.2sg` i 9 trafień | „Powtórz błędy” pyta tylko o *hacer · tú*; po restarcie ta sama runda |
| Ponowne otwarcie pliku bazy | Identyczne ID, kolejność i zaimki |
| Pula pusta i skrócona | Pusta: brak rundy w bazie i najbliższy termin. Skrócona: 3 karty przy 3 dostępnych |
| Wycofane pytanie, zmieniony klucz, poprawione tłumaczenie | Dwa pierwsze pominięte bez oceny, trzecie zostaje |
| Quiz: błąd w zdaniu o hotelu | Raz pyta o muzeum i ocenia muzeum; hotel nadal czeka |
| Błąd zapisu w środku planu, 6 równoczesnych startów | Brak śladu; jedna runda |
| Wszystkie testy razem | 88 lokalnych, 53 na emulatorze API 37 |
| Lint, `INTERNET`, kompilacja release | 0 błędów, brak uprawnienia, powodzenie |

## Sprawdzone w etapie 04

| Próba | Wynik |
|---|---|
| Czysta domena na JVM: ocena wpisu i terminy | 13 z 13 nowych testów |
| Trwałość na emulatorze API 37, baza w pliku | 11 z 11 nowych testów |
| Cała symulacja dat z rozdziału D | Na JVM oraz w bazie z ponownym otwarciem pliku po każdej ocenie |
| To samo zdarzenie wysłane ponownie, po restarcie i 8 razy równocześnie | Jedna ocena, jeden termin |
| Błąd zapisu w środku oceniania | Brak śladu, ponowienie działa |
| Wszystkie testy razem | 66 lokalnych, 39 na emulatorze |
| Lint, `INTERNET`, kompilacja release | 0 błędów, brak uprawnienia, powodzenie |

## Sprawdzone w etapie 03

| Próba | Wynik |
|---|---|
| Zgodność Room 2.8.5, KSP 2.3.16, DataStore 1.3.0 z AGP 9.5.3 i Kotlinem 2.2.10 | Kompilacja bez flag obejściowych. KSP 2.2.10-2.0.2 przypięte przez AGP nie działa |
| `assembleDebug`, testy lokalne | Powodzenie, 53 z 53 |
| Testy na emulatorze API 37, baza w pliku na dysku | 28 z 28 |
| Ponowne otwarcie pliku bazy i ponowne wczytanie talii | Wszystkie wiersze bez zmian |
| Zabicie procesu i nowy start w trybie samolotowym | Te same liczby, jeden wpis wczytania |
| Błąd w środku wczytywania, kolizja, uszkodzona paczka | Wcześniejsze dane bez zmian |
| Relacje, błędna unikalność, druga ocena, druga otwarta runda | Odrzucone przez bazę |
| Plik bazy z nowszej wersji | Odmowa otwarcia, dane zachowane |
| Lint | 0 błędów, 5 ostrzeżeń o nowszych wersjach |
| Scalony manifest debug i release | Bez uprawnienia `INTERNET` |
| Release po R8, na emulatorze, podpis próbny | Uruchamia się i wczytuje zatwierdzoną talię |

## Sprawdzone w etapie 02

| Próba | Wynik |
|---|---|
| `assembleDebug` z wtyczką serializacji 2.2.10 | Powodzenie |
| Testy lokalne | 49 z 49 |
| Rejestr | 20 kodów, 108 pozycji na pełne hasło |
| Rozkłady talii startowej | 72 z 72 odtwarzają bezokolicznik i odpowiedź |
| Próbki | Talia, Madryt i Walencja przyjęte; razem 15 haseł i 79 form. Walencja bez Madrytu odrzucona za brak odwołań |
| Zgodność ze schematem JSON | Ten sam werdykt dla 3309 wariantów paczki (758 poprawnych, 2551 błędnych) |
| Lint | 0 błędów, 5 ostrzeżeń o nowszych wersjach |

## Sprawdzone w etapie 01

| Próba | Wynik |
|---|---|
| `assembleDebug` | Powodzenie |
| Testy lokalne (kontrast kolorów) | 2 z 2 |
| Testy na emulatorze API 37 (ekran, odtworzenie aktywności, identyfikator) | 3 z 3 |
| Lint | 0 błędów, 2 ostrzeżenia o nowszych wersjach |
| Scalony manifest debug i release | Bez uprawnienia `INTERNET` |
| Wzrokowo, w trybie samolotowym | Oba motywy; szerokość 320 dp z tekstem 200% w ciemnym |

## Niesprawdzone
- Formy talii w słowniku RAE (blokuje automatyczny odczyt). `spanish-checker` potwierdził wszystkie 72 w SpanishDict. Walencja i Madryt nie są jeszcze zatwierdzone.
- Prawdziwa migracja: wersja 1 bazy nie ma poprzedniczki. Testy pilnują schematu początkowego i odmowy przy nieznanej wersji.
- Szybkość planowania na telefonie. Sam algorytm dla 216 000 kart (2000 pełnych haseł) zajął na komputerze 0,5 s, a przy obciążeniu 1,5 s; odczytu z bazy nie mierzono. Budżet to 1 s.
- Szybkość bazy przy 2000 haseł oraz czas i pamięć przy paczce bliskiej 5 MiB.
- Android 8.0 (API 26) i prywatny telefon.
- TalkBack przez całą rundę i na telefonie; skok po nagłówkach notki; mowa nieodsłuchana.
- Brzmienie „Posłuchaj” dla ucha. Na emulatorze głos es-ES czyta bez sieci, ale działał on bez dźwięku.
- Znak spacji ␣ w blokach na starszych Androidach (na API 37 jest w czcionce).
- Podpis wersji release stałym kluczem (wykonano 2026-12-25, niżej).

## Wersja release na telefonie właściciela (2026-12-25)

Release z `6bf04af`, podpisany stałym kluczem, stoi na Pixelu 8 Pro obok wersji próbnej, z pustą historią. Sprawdzono na telefonie: instalację, pierwsze wczytanie biblioteki (430 haseł, 23 512 kart), listę haseł i otwarcie rundy, bez awarii. Nie sprawdzano oceniania, głosu, importu ani aktualizacji z release na release.

## Wydanie 0.2.0 (2026-12-26)

Release z `67d1907`, tag `v0.2.0`, zainstalowany na Pixelu 8 Pro jako aktualizacja 0.1.0 (baza 7 → 10). Najpierw ta sama aktualizacja przeszła na emulatorze: 5 odpowiedzi, przerwana runda i seria zostały. Na telefonie liczba odpowiedzi, formy do poprawy, zaległe, seria i zestaw są takie same jak przed aktualizacją, bez awarii. Porównano ekrany „Dzisiaj” i „Postępy”; bazy release nie da się skopiować. Nowych paczek na telefonie nie importowano.

## Wydanie 0.3.0 (2026-12-27)

Release z `d2ec726`, tag `v0.3.0`, zainstalowany na Pixelu 8 Pro jako aktualizacja 0.2.0 (baza 10 → 11). Wcześniej aplikacja zapisała i sprawdziła kopię nauki, a ta sama aktualizacja przeszła na emulatorze z 5 odpowiedziami i przerwaną rundą. Na telefonie zostały wszystkie oceny, rundy, seria i zestaw, a liczby haseł, form i zdań się nie zmieniły. Zaległych kart jest 15 zamiast 26, bo terminy przeliczył FSRS-6. Bez awarii. Porównano ekrany „Dzisiaj”, „Postępy” i „Ustawienia”, nie samą bazę.

## Wydanie 0.4.0 (2026-12-29)

Release z `2116f7d`, tag `v0.4.0`, zainstalowany na Pixelu 8 Pro jako aktualizacja 0.3.0 (baza 11 → 12). Wcześniej aplikacja zapisała i sprawdziła kopię nauki. Zostały wszystkie oceny, rundy, najlepsza seria i zestaw, a liczby haseł, form i zdań się nie zmieniły. Bez awarii. Porównano ekrany „Dzisiaj”, „Postępy” i „Ustawienia”, nie samą bazę. Na prośbę właściciela tej aktualizacji nie próbowano wcześniej na emulatorze. Nowych ćwiczeń i historii nie otwierano na telefonie.

## Wydanie 0.5.0 (2026-12-29)

Release z `3db9d6d`, tag `v0.5.0`, zainstalowany na Pixelu 8 Pro jako aktualizacja 0.4.0 (baza zostaje w wersji 12). Wcześniej aplikacja zapisała i sprawdziła kopię nauki. Zostały wszystkie oceny, rundy, najlepsza seria i zestaw, a liczby haseł, form i zdań się nie zmieniły. Bez awarii. Porównano ekrany „Dzisiaj”, „Postępy” i „Ustawienia”, nie samą bazę. Próby na emulatorze nie było, a odcinków 3–5 nie otwierano na telefonie.

## Uwaga o środowisku
Po kilku godzinach testów emulator potrafi zgubić usługi systemu (`Can't find service: activity`), a testy zaczynają wtedy przypadkowo nie przechodzić. Pomaga `adb emu kill` i ponowne uruchomienie.

Emulator na tym komputerze startuje powoli (pierwszy raz ok. 6 minut) i bywa, że pokazuje „System UI isn't responding". To okno systemu emulatora: wybierz „Wait".

## Nowy wygląd „Kobalt i szafran” (U01, 2026-12-24)

Właściciel wybrał wygląd na karcie decyzji. Zmieniły się kolory, kroje pisma, pasek sekcji, „Dzisiaj”, Biblioteka i karta ćwiczenia. Doszły „Ustawienia”, wyjaśnienie na karcie, runda z jednego czasownika i mapa opanowania ([decyzje](DECISIONS.md) 220–227). Baza zostaje w wersji 6.

Wykonane: testy jednostkowe, w tym kontrast palety, kafelki celu i progi mapy, lint oraz kompilacja testów ekranowych. Testy ekranów i bazy uruchomiono także bez emulatora, w Robolectric. Ekrany obejrzano na zrzutach w obu motywach oraz na 320 dp z tekstem 200%.

Na emulatorze (411 × 914 dp), razem z następnym etapem C03: pierwszy przebieg dał 408 z 413. Cztery błędy układu wywołane nowym krojem poprawiono, a powtórka siedmiu klas przeszła 165 z 165. Mapa opanowania i „Ćwicz tylko…” stoją od tego czasu pod czasami, żeby otwarty czas mieścił się na ekranie.

Poprawki po przeglądzie ekranów na emulatorze: przewijanie do pola nad klawiaturą, podpis przy szerokiej tabeli końcówek, dzielenie długich nazw, niższy panel w „Zmień zestaw”, ciaśniejsze „Dzisiaj” i filtry przykładów w jednym rzędzie. Na emulatorze 147 ze 148 testów przeszło od razu, a jeden (`quickReturnWaitsForTheTextOnItsWay`) dopiero w dwóch powtórkach. Po połączeniu z głosem i przypomnieniem sprawdzone testami lokalnymi i w Robolectric, bez emulatora.

Wymagające właściciela: ocena wyglądu na telefonie, także w słońcu, oraz TalkBack na „Dzisiaj” i mapie opanowania.

## Macierz pomyłek i Runda snajperska (C03, 2026-12-24)
Wykonane: 324 testy jednostkowe, lint, kompilacja aplikacji i testów ekranowych, kontrola `spanish-checker` bez błędów. Nowe testy macierzy, zapisu dopasowanych form, rundy i migracji 6 → 7 przeszły bez emulatora, w Robolectric. Ekran obejrzano na zrzutach w obu motywach oraz na 320 dp z tekstem 200%.

W Robolectric nie przeszło 7 testów znanych z wcześniejszych gałęzi (`turnedPhone…` i sześć `PracticeFlowTest`). Trzy testy `PracticeFlowTest`, w tym jeden z tych siedmiu, nie przeszły tylko w długim przebiegu; powtórzone osobno przeszły dwa razy.

Na emulatorze cały zestaw na `b2dc8b3` dał 408 z 413: cztery błędy układu z nowego wyglądu i jeden test pominięty (`InstalledVoiceTest`). Po poprawce, na `159964a`, siedem klas uruchomiono od nowa, w tym te z błędami i `ConfusionFlowTest`: 165 z 165. Pozostałych 20 klas na `159964a` nie powtórzono.

Wymagające właściciela: ocena ekranu na telefonie i TalkBack.

## Siatka pomyłek, mur celu i koniec rundy (2026-12-24)

[Decyzja](DECISIONS.md) 264. Baza zostaje w wersji 7: doszło tylko jedno zapytanie odczytujące `StatsDao.tensesOn(day)`. Bez nowych uprawnień i bibliotek. Nie ma nowej treści hiszpańskiej, więc `spanish-checker` nie był potrzebny. W `docs/01-Wymagania.md` tylko zdanie podane przez właściciela.

Na wąskim ekranie (poniżej 340 dp) i przy tekście powyżej 130% zamiast siatki jest lista tych samych par, bo pola nie zmieściłyby się w 48 dp. Nagłówki siatki to same znaki czasów; nazwy są w szczegółach pary i w opisie dla czytnika ekranu.

| Próba | Wynik |
|---|---|
| Testy lokalne, lint, `assembleDebug`, kompilacja testów na emulator | 372 testy, wszystkie przeszły; lint bez błędów. Kontrast cyfr w polach siatki co najmniej 4,5:1 w obu motywach |
| `ConfusionFlowTest`, `StatsDaoTest`, `ProgressFlowTest`, `QuizFlowTest`, `PracticeFlowTest`, `MainActivityTest`, `VerbFlowTest` na symulowanym Androidzie (Robolectric), poza repozytorium | Nowe testy przeszły. Nie przeszło siedem starszych, znanych z tej symulacji: `turnedPhone…`, `unfoldingATense…` i pięć `PracticeFlowTest`. Dwa kolejne `PracticeFlowTest` nie przeszły tylko w długim przebiegu; osobno przeszły |
| Zrzuty: macierz, koniec rundy i mur w obu motywach oraz na 320 dp z tekstem 200% | Obejrzane, nic nie jest ucięte |
| `ConfusionFlowTest`, `StatsDaoTest`, `MainActivityTest`, `ProgressFlowTest`, `PracticeFlowTest`, `QuizFlowTest` na emulatorze, commit 7975196 | 169 ze 169. W pierwszym przebiegu proces padł w wątku rysowania (SIGSEGV w `RenderThread`) po zastoju całego emulatora; obie przerwane klasy przeszły w powtórce w całości. Przyczyny nie ustalono |

Wymagające właściciela: czytelność siatki i znaków w płytkach muru na Pixelu 8 Pro, TalkBack w macierzy.

## Historia na Ścieżce nauki (2026-12-28)

[Decyzja](DECISIONS.md) 360. Baza, terminy powtórek, statystyki i `docs/` bez zmian. Tekst odcinka 1 zaczęło Muse, a poprawki naniósł Claude. Właściciel zatwierdził tekst 2026-12-28 i dostarczył obrazki.

Wykonane w chmurze:
- 657 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów, po połączeniu z `main` (2026-12-29).
- `spanish-checker` dwa razy; po poprawkach bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `StoryFlowTest` i `StoryNavigationTest` przeszły.
- Zrzuty obejrzane w obu motywach oraz na 320 dp z tekstem 200%.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6), `StoryNavigationTest` (1) i `CourseFlowTest` (11), wszystkie 18 testów przeszło.

Niewykonane: TalkBack, próba na telefonie.

### Odcinek 2, „Wiatraki z Consuegry” (2026-12-29)

Tekst i opisy obrazków napisał Claude, obrazki właściciel zrobił w Muse. Właściciel zatwierdził tekst 2026-12-29. Dziesięć luk: pięć w *perfecto* i pięć w *indefinido*.

- `spanish-checker` dwa razy, bez błędów.
- 657 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6) i `StoryNavigationTest` (1), wszystkie przeszły, jeszcze przed połączeniem z PR 138. Po połączeniu z nim przeszło 658 testów jednostkowych.

Niewykonane: TalkBack, próba na telefonie.

### Odcinek 3, „Latarniczka z A Coruñi” (2026-12-29)

Tekst i opisy obrazków napisał Claude, obrazki właściciel zrobił w Muse. Właściciel zatwierdził tekst 2026-12-29. Dziesięć luk w *imperfecto*.

- `spanish-checker` dwa razy, bez błędów.
- 658 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6) i `StoryNavigationTest` (1), wszystkie przeszły.

Niewykonane: TalkBack, próba na telefonie.

### Odcinek 4, „Nowe zdanie w Granadzie” (2026-12-29)

Tekst i opisy obrazków napisał Claude, obrazki właściciel zrobił w Muse. Na obrazku sceny 3 Claude zamalował dwa z jedenastu punktów mapy, żeby było ich dziewięć. Właściciel zatwierdził tekst 2026-12-29. Dziesięć luk w *futuro simple*.

- `spanish-checker` dwa razy; po poprawkach bez błędów.
- 658 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6) i `StoryNavigationTest` (1), wszystkie przeszły.

Niewykonane: TalkBack, próba na telefonie.

### Odcinek 5, „Zgubiona mapa w Cuence” (2026-12-29)

Tekst i opisy obrazków napisał Claude, obrazki właściciel zrobił w Muse. Właściciel zatwierdził tekst 2026-12-29. Dziesięć luk w trybie rozkazującym.

- `spanish-checker` dwa razy; po poprawkach bez błędów.
- 658 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6) i `StoryNavigationTest` (1), wszystkie przeszły.

Niewykonane: TalkBack, próba na telefonie.

### Odcinek 6, „Sekret Salamanki” (2026-12-29)

Tekst i opisy obrazków napisał Claude, obrazki właściciel zrobił w Muse. Właściciel zatwierdził tekst 2026-12-29. Dziesięć luk w *condicional simple* i zakazach. Ostatnie zdanie zmieniono z „Detrás de ellos” na „No muy lejos”, żeby pasowało do obrazka.

- `spanish-checker` trzy razy; ostatnia wersja bez błędów.
- 658 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6) i `StoryNavigationTest` (1), wszystkie przeszły.

Niewykonane: TalkBack, próba na telefonie.

### Odcinek 7, „List z Girony” (2026-12-29)

Tekst i opisy obrazków napisał Claude, obrazki właściciel zrobił w Muse. Właściciel zatwierdził tekst 2026-12-29. Dziesięć luk w *subjuntivo presente* i *pluscuamperfecto*.

- `spanish-checker` dwa razy; po poprawkach bez błędów.
- 658 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator bez błędów.

Emulator Android 17 (API 37), 2026-12-29: `StoryFlowTest` (6) i `StoryNavigationTest` (1), wszystkie przeszły w drugim przebiegu. Pierwszy przerwał przeciążony emulator (okno „System UI isn’t responding”), kod się nie zmienił.

Niewykonane: TalkBack, próba na telefonie.

## Przypomnienia o nauce (N01, 2026-12-24)

[Decyzje](DECISIONS.md) 238–243. Baza zostaje w wersji 7. W `docs/01-Wymagania.md` doszedł akapit i zmieniło się jedno zdanie, za zgodą właściciela. `content/` i biblioteki bez zmian. Nowe teksty nie zawierają hiszpańskiego, więc `spanish-checker` nie był potrzebny.

Wykonane w chmurze:
- Testy lokalne (331), lint i kompilacja, także testów na emulator, bez błędów; lint zgłasza tylko nowsze wersje bibliotek.
- W manifeście po połączeniu bibliotek są tylko dwa nowe uprawnienia, `INTERNET` nie ma.
- Na symulowanym Androidzie (Robolectric), poza repozytorium: `ReminderFlowTest` i `SettingsRepositoryTest` przeszły. W `MainActivityTest` nie przeszedł tylko `turnedPhoneKeepsTheQueryAndTheSections`, czyli znane ograniczenie symulacji.
- Zrzuty karty i okna z porą obejrzane w obu motywach oraz na 320 dp z tekstem 200%.

Na emulatorze, na `02db316`: 28 z 29 testów z `ReminderFlowTest`, `SettingsRepositoryTest` i `MainActivityTest` przeszło od razu. `tenseGuidesBelongToTheLibrary` raz nie doczekał się pierwszego wczytania biblioteki, a w obu powtórkach przeszedł.

Ręcznie na emulatorze, na `a74a965`: odmowa zgody i włączenie jej w ustawieniach systemu, powiadomienia o 20:15 (przyszło 20:17) i 20:20 (przyszło 20:21), powrót do otwartej aplikacji, alarm i powiadomienie po restarcie bez otwierania aplikacji, brak alarmu po wyłączeniu. Raz, w trakcie pierwszego wczytywania biblioteki, komunikat o blokadzie był jeszcze widoczny tuż po powrocie z ustawień. Kod sprawdza zgodę przy każdym powrocie; pilnuje tego nowy test `everyReturnToTheScreenAsksTheSystemAgain`, na razie uruchomiony tylko w Robolectric.

Niewykonane: testy na telefonie, TalkBack.

## Runda „W zdaniu” (2026-12-25)

[Decyzja](DECISIONS.md) 318. Baza, terminy powtórek, statystyki i `docs/` bez zmian. Paczka `w-zdaniu-01` (134 zdania z zatwierdzonych przykładów, nowe są tylko objaśnienia) jest wbudowana za zgodą właściciela z 2026-12-25. Istniejąca instalacja dostanie ją z karty „Paczki z aplikacji” w imporcie.

Wykonane lokalnie:
- 514 testów jednostkowych (po wciągnięciu main), lint, `assembleDebug` i kompilacja testów na emulator, z wbudowaną paczką, bez błędów.
- 884 testy narzędzia do treści przed ostatnią poprawką jednego objaśnienia, po niej 4 testy tej paczki.
- `spanish-checker` dwa razy. Po pierwszym odpadło 19 zdań, w tym wszystkie, w których czas miało wskazywać samo *ya*. Dwie poprawki z drugiego raportu naniesiono dokładnie według jego propozycji, bez trzeciego sprawdzenia.

Na emulatorze, na `3e0e118`: 70 z 71 testów z `StarterDeckTest`, `QuizFlowTest` i `MainActivityTest`. Jeden nowy test szukał objaśnienia bez słowa „Dlaczego?”; test poprawiono. Karta na 320 dp z tekstem 200% w obu motywach się nie ucina, a jej opis po tej próbie skrócono. Na `f28545f`: 51 z 52 testów z `QuizFlowTest` i `MainActivityTest`; drugi nowy test mylił przycisk z nowym opisem i też jest poprawiony. Na `b5e6faf`: `QuizFlowTest` 31 z 31.

Niewykonane: TalkBack, próba na telefonie.

## Ściąga w ćwiczeniach (2026-12-29)

[Decyzja](DECISIONS.md) 355. Baza i treść hiszpańska bez zmian. Zasadę pomocy dopisano do wymagań za zgodą właściciela z 2026-12-29. Ściąga pokazuje tylko zatwierdzone już tabele i przewodniki, dlatego `spanish-checker` nie był potrzebny.

- W „Ćwicz”, quizach i quizie kroku „Ścieżki nauki” pomoc jest zapisana, zanim ściąga cokolwiek pokaże. Ukryty czas nie jest zdradzany: otwiera się lista wszystkich czasów.
- W „Jakie słowo pasuje?” też jest pomocą: dobra odpowiedź po ściądze wraca do powtórki jak błąd.
- „Sojusznik czy zdrajca?”, „Domino”, Sudoku i „Krzyżówka” nie mają ocen, więc tam ściąga niczego nie zmienia. W Sudoku nie dodaje czasu, ale stoper idzie dalej.
- W zaliczeniu poziomu i w kamieniach nie ma przycisku, a model ekranu także odmawia otwarcia.
- Poniżej 388 dp szerokości wybór sposobu odpowiadania w „Ćwicz” ma własny wiersz (dotąd poniżej 360 dp).

Wykonane lokalnie:
- 646 testów jednostkowych po połączeniu z `main` z powtórkami gramatyki, lint, `assembleDebug` i kompilacja testów na emulator, bez błędów.
- Na symulowanym Androidzie (Robolectric), poza repozytorium, po połączeniu z `main`: 113 ze 117 testów quizów, Ścieżki, ściągi w „Ćwicz”, ćwiczeń, Sudoku i Krzyżówki. Trzy testy stopera z `VerbSudokuFlowTest` nie przechodzą tam także na `main` z 2026-12-28 bez tej zmiany. `QuizFlowTest.permissionGivenAfterAnsweringUnlocksTheSwitch` raz przekroczył czas, a uruchomiony osobno przeszedł.
- Po dodaniu pomocy w „Jakie słowo pasuje?”: `GapQuizFlowTest` i `CrosswordFlowTest` na Robolectric w całości.
- Zrzuty ekranu obejrzane w jasnym i ciemnym motywie oraz na 320 dp z tekstem 200%.

Na emulatorze, na `293dbde` (2026-12-29): 267 z 267 testów z `PracticeFlowTest`, `QuizFlowTest`, `CourseFlowTest`, `GapQuizFlowTest`, `AllyFlowTest`, `DominoFlowTest`, `VerbSudokuFlowTest`, `CrosswordFlowTest` i `MainActivityTest`. Ręcznie: ściąga w „Ćwicz” się przewija, „Wstecz” zamyka tylko ją, a wpisany tekst i karta zostają. „Zaliczenie” poziomu nie ma ikony.

Do rozważenia: w „Ćwicz” z otwartą klawiaturą ikona w nagłówku i napis „Z pomocą” są poza widokiem, dopóki nie przewinie się ekranu.

Niewykonane: TalkBack, próba na telefonie.

## Inne poprawne odpowiedzi w „Jakie słowo pasuje?” (2026-12-29)

[Decyzja](DECISIONS.md) 361. Przejrzano 168 zdań. 62 z nich, w 13 plikach, dostały razem 119 innych odpowiedzi w polu `alsoRight`. Zdania, przekłady, objaśnienia, dotychczasowe odpowiedzi, baza i `docs/` bez zmian.

- `spanish-checker` w pierwszej rundzie odrzucił 8 ze 116 odpowiedzi. Usunięto je i dopisano 11 z jego propozycji. Druga runda, 119 odpowiedzi: bez błędów. Poza *en dónde* i częściowo *pinturas* ocena jest własna, bez otwartego źródła.
- Właściciel przyjął listę 2026-12-29, więc 13 plików ma nowe skróty w `APPROVED_EXERCISES`.

Wykonane w chmurze: 658 testów jednostkowych, lint, `assembleDebug` i kompilacja testów na emulator, bez błędów. Na symulowanym Androidzie (Robolectric), poza repozytorium: `GapQuizFlowTest` (26) i `GapQuizNavigationTest` (4). Jeden nowy test oczekiwał napisu, którego karta celowo nie pokazuje; po poprawieniu testu przeszedł.

Wykonane na emulatorze (Android 17, API 37), na `ebddd4b`: `GapQuizFlowTest` 26 z 26 i `GapQuizNavigationTest` 4 z 4. Potem doszły tylko skróty przyjętych plików i dokumentacja.

Niewykonane: cały zestaw na emulatorze, telefon, TalkBack.
