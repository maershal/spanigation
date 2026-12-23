# Historia zmian

## 0.1.0 — w przygotowaniu

- Natywny szkielet: Kotlin, Jetpack Compose, Material 3, Android 8.0 i nowsze.
- Jasny i ciemny motyw według specyfikacji.
- Ekran startowy z informacją o wersji próbnej.
- Osobny identyfikator wersji próbnej.
- Wyłączone systemowe kopie danych w chmurze.
- Odczyt i kontrola paczek treści v1 z polskim raportem błędów (jeszcze bez ekranu).
- Talia startowa i Walencja jako paczki JSON; Walencja czeka na zatwierdzenie.
- Baza Room: słownik, książka, zdania, historia zmian oraz miejsce na rundy, oceny i powtórki.
- Talia startowa, po kontroli językowej, wczytuje się przy pierwszym uruchomieniu obu wersji.
- Ekran startowy pokazuje zawartość biblioteki i pozwala wybrać motyw.
- Ocenianie odpowiedzi z rozpoznaniem braku akcentu i innej formy oraz terminy powtórek 1–120 dni (jeszcze bez ekranu).
- Układanie rund do 10 pytań: powtórki według terminu, różne czasowniki, wyrównane osoby, zapis i wznawianie bez ponownego losowania (jeszcze bez ekranu).
- Ekran „Dzisiaj”: rozpoczęcie, wznowienie i zakończenie rundy oraz powtórka błędów.
- Ekran „Ćwicz”: karty w myślach i wpisywane, hiszpańskie znaki, wskazanie różnicy w odpowiedzi, podsumowanie. Przerwana runda wraca razem z wpisywanym tekstem.
- Książka otwierana z karty: odmiana sześciu osób, bloki budowy z regułą, notka o czasie z przykładami. Zajrzenie przed odpowiedzią oznacza powtórkę.
- „Posłuchaj” na karcie i w książce, jeśli telefon ma głos es-ES działający bez internetu.
- Odpowiedź odkrywa stuknięcie całej karty, która nie zmienia przy tym wysokości.
- Wpisany inny poprawny wariant widać obok wzorca.
- Klawiatura nie podpowiada słów przy wpisywaniu odpowiedzi, o ile respektuje prośbę aplikacji.
- Na ekranie „Dzisiaj” motyw i szczegóły wersji są zwinięte.
- W notce o czasie kontrast stoi przed pułapką, a przyciski „Posłuchaj” w książce mają różne nazwy dla czytnika ekranu.
- W książce można rozwinąć kilka osób naraz albo zwinąć wszystkie, a układ wraca po ponownym uruchomieniu.
- Baza przechodzi z wersji 1 do 2 bez utraty rund, ocen i terminów. Starsza wersja aplikacji nie otworzy już takiej bazy.
- Wpisywany tekst jest usuwany z bazy, gdy przestaje być potrzebny: po „Dalej”, „Nie wiem”, odkryciu, pominięciu pytania i zakończeniu rundy.
- Gdy wpisywanego tekstu nie uda się zapisać, karta mówi o tym i pozwala ponowić zapis. Książka otwiera się dopiero po zapisaniu tekstu.
- Szybki powrót do rundy nie gubi ostatnich znaków, których zapis jeszcze trwał.
- „Dzisiaj” i podsumowanie same pokazują nową rundę lub najbliższy termin po północy, zmianie zegara lub strefy i po powrocie do aplikacji.
- „Różne czasowniki i osoby” widać tylko wtedy, gdy runda naprawdę taka jest.
- Przy ponad 10 zaległych błędach przycisk mówi, ile z nich weźmie runda, a podsumowanie oddziela wyniki rundy od wszystkich zaległych.
- Nieudany zapis motywu nie zamyka aplikacji: zostaje poprzedni motyw i można ponowić zapis.
- Poprawna odpowiedź zapisana inaczej niż wzorzec, np. wielkimi literami, jest pokazana jako „Twój wpis”.
- Karta w myślach wypełnia wolną część ekranu, ma krótszą nazwę czasu na plakietce, a po odkryciu nic się na ekranie nie przesuwa.
- Książka odrzuca spóźnione polecenia do poprzedniej karty lub zakończonej rundy oraz formy spoza pokazanego hasła i czasu.
- Sekcje notki „O czasie” są wyraźniej oddzielone.
- „Posłuchaj” działa znowu po awarii silnika mowy, a po powrocie do aplikacji pojawia się dopiero po potwierdzeniu głosu es-ES. Na karcie czytnik ekranu mówi, co zostanie przeczytane.
- Wpisywana odpowiedź może mieć do 120 znaków, tyle samo co w paczce. Dłuższy tekst nie jest ucinany: pole zostaje bez zmian, a aplikacja podaje limit.
- Porównanie paczki z biblioteką: nowe, zmienione, identyczne i konfliktowe wpisy, wartości przed i po oraz zależne zdania i objaśnienia. Niczego nie zapisuje.
- „Importuj paczkę” na karcie Biblioteka: wklejenie lub wybór pliku JSON, podgląd różnic, raport usterek do skopiowania oraz szkic, który przetrwa zamknięcie aplikacji.
- Zatwierdzanie szkicu: osobna decyzja przy każdym konflikcie, ponowna kontrola całego wyniku i potwierdzenie. Zapis jest w całości albo wcale, a oceny i terminy powtórek zostają. Jeśli biblioteka zmieniła się od podglądu, aplikacja niczego nie zapisuje i pokazuje nowe różnice.
- „Cofnij zmianę treści”: podgląd skutków i cofnięcie najnowszej zmiany po potwierdzeniu. Oceny, terminy i historia zmian zostają, a talii startowej cofnąć się nie da. Przy starszej zmianie aplikacja wymienia wpisy, które ją blokują, i kolejność cofania.
- Zgoda językowa dotyczy konkretnego wydania talii startowej, więc zmieniony plik jej nie dziedziczy. Nowszą zatwierdzoną talię aplikacja proponuje w „Importuj paczkę”: z podglądem różnic, osobną zgodą i możliwością cofnięcia. Bez zgody uczysz się z dotychczasowej.
- Wyszukiwanie haseł po bezokoliczniku, formie i każdym polskim znaczeniu, także bez akcentów i polskich znaków (jeszcze bez ekranu).
- Nowa sekcja „Biblioteka”: lista wszystkich czasowników A–Z z wyszukiwaniem po hiszpańsku i po polsku, także po odmienionej formie. Przełącza ją dolny pasek, który znika na czas rundy.
- Tabele czasów hasła, otwierane z listy: trzy zakładki, kilka rozwiniętych czasów i osób naraz, „? O czasie” przy czasach z notką i lista czasów bez danych.
- „Zobacz wszystkie czasy” w książce, gdy hasło ma formy w co najmniej dwóch czasach. Powrót prowadzi do tej samej karty.
- Baza przechodzi do wersji 3 i pamięta czasowniki oraz formy wyłączone z ćwiczeń. Nowe rundy je pomijają, a trwająca runda, oceny i terminy zostają bez zmian (jeszcze bez przełączników na ekranie). Starsza wersja aplikacji nie otworzy już takiej bazy.
- Gęstsze tabele czasów: hasło ze znaczeniem i głośnikiem w jednym wierszu, niższe wiersze osób dotykalne na całej wysokości. Na zwykłym ekranie mieści się cały czas z jedną rozwiniętą osobą.
- Jednakowe na wszystkich ekranach: strzałki rozwijania i przejścia, „Wróć”, „Posłuchaj” i zaznaczenie wyboru. Znaki tekstowe zastąpiły ikony, których czytnik ekranu nie wymawia.
- W telefonie trzymanym poziomo „Dzisiaj” i „Biblioteka” stoją w kolumnie z lewej strony. Podpisy sekcji i zakładek nie łamią się w środku słowa przy dużym tekście.
- „Zmień zestaw”: wybór czasów, osób i częstości czasowników do następnych rund, z liczbą pasujących kart. „Dzisiaj” pokazuje wybrany zestaw, a gdy trwa runda ze starszym, mówi o tym.
- Rozkład formy wygląda jak działanie, np. *ten + g − er + o*, ze znaczkiem typu zmiany i podobnymi formami innych czasowników. Zmienione litery są wyróżnione w tabeli dokładniej, także dodane (*tengo*).
- Listę czasowników można ułożyć według częstości użycia, z miejscami i przedziałami po 100. Aplikacja pamięta wybór.
- Paczka z 30 kolejnymi czasownikami, m.in. *detener, poseer, adquirir, garantizar*, w sześciu czasach i trybach.
- Nowa instalacja ma od razu wszystkie 430 zatwierdzonych czasowników, bez importowania paczek.
- Napis pod kartą mówi „Mieszane czasowniki i osoby” tylko wtedy, gdy to prawda. W rundzie z jedną osobą podaje tę osobę.
- „Przykłady” na ekranie czasownika: zdania z wyróżnioną formą, przekładem, wyjaśnieniem i odsłuchem.
- Nowa instalacja ma od razu 75 zdań dla 25 najczęstszych czasowników, bez importowania paczek.
- Podgląd paczki pokazuje zdanie z wielką literą, gdy zaczyna je wstawiona forma.

### Dokumentacja i treść

- Zasady przygotowania słownika: silnik reguł, porównanie z otwartymi źródłami i próg 25 czasowników. `spanish-checker` nie otwiera już SpanishDict ani stron RAE.
- Narzędzie na komputer, które tworzy formy czasowników z objaśnieniem budowy. Nie zmienia aplikacji ani jej treści.
- Cztery paczki do importu: 25 czasowników w presente, indefinido, imperfecto i perfecto, z objaśnieniem budowy. Czekają na zatwierdzenie.
- Notki „O czasie” dla presente, imperfecto i perfecto w paczkach do importu.
- Kolejne 10 czasowników w czterech czasach i 8 zdań z luką, również do zatwierdzenia.
- Narzędzie do treści porównuje formy z zapisanym Wikisłownikiem, sprawdza pliki paczek, planuje kolejną partię i zapisuje wersjonowane szkice.
- Kolejne 70 czasowników w czterech czasach, do zatwierdzenia. Razem jest ich 105, w tym pierwsza setka według częstości w dwóch zbiorach tekstów.
- Mała paczka z miejscami w rankingu dla 35 wcześniejszych czasowników. Jaśniejsze objaśnienie zmiany i na y (*leyó*, *oyó*).
- Razem 400 czasowników do poziomu A2 i wczesnego B1, także w futuro simple i w rozkazach, z notkami o obu. Do zatwierdzenia.
- Nowa ikona aplikacji i ekran ładowania z tym samym obrazem.
- 75 zdań z luką dla 25 najczęstszych czasowników, po trzy na czasownik.
- „Cofnij ocenę”: ostatnią ocenę w rundzie można cofnąć i dać ponownie, a termin powtórki wraca do poprzedniego.
- „Podpowiedź” na karcie: najpierw typ zmiany i grupa czasownika, potem początek odpowiedzi. Dopiero drugi krok liczy się jako pomoc.
- Opcje ćwiczeń pod ikoną nad kartą: ukryte polskie znaczenie, zasada dla samego akcentu, tempo wymowy, czytanie odpowiedzi od razu i długość rundy od 5 do 30 kart.
- Baza przechodzi z wersji 3 do 4 bez zmiany zapisanych ocen. Starsza wersja aplikacji nie otworzy już takiej bazy.
- Starsza instalacja widzi w „Importuj paczkę” zatwierdzone paczki z aplikacji, których jej brakuje. Każda przechodzi przez podgląd, zgodę i możliwość cofnięcia.
- „Dzisiaj”, „Zmień zestaw”, książka i tabele czasów wykonują mniej pracy przy dużej bibliotece.
- Runda z nieczytelnym zapisem filtra otwiera się i można ją dokończyć.
- „Wybieram”: odpowiedź z najwyżej czterech opcji. Po wyborze ikony i kolory pokazują, która była poprawna.
- „Ze słuchu”: karta czyta bezokolicznik zamiast go pokazywać. Bez głosu es-ES działającego offline zmienia się w kartę w myślach i mówi o tym.
- Skróty klawiaturowe w ćwiczeniach: spacja lub Enter (odkryj, dalej), 1 i 2 lub strzałki (ocena), 1–4 (opcje), R (posłuchaj), U (cofnij ocenę), B (książka).
- Podsumowanie rundy osobno liczy odpowiedzi wybrane z opcji i karty ze słuchu.
- „Quizy”: zdania z luką do wpisania albo odpowiedzi w myślach, z wyborem poziomu i tematu. Po odpowiedzi widać całe zdanie i wyjaśnienie, można go posłuchać. Przerwany quiz wraca w to samo miejsce.
- W wybranych zdaniach quiz może ukryć czas lub osobę. Przy ukrytym czasie uznaje każdą formę dopuszczoną w zdaniu.
- „Zmień zestaw” filtruje też według regularności, końcówki bezokolicznika, czasowników zwrotnych, pojedynczych zaimków i ulubionych. Jeden przełącznik pomija *vosotros/as*.
- „W ćwiczeniach”: przełącznik całego czasownika albo jednej formy, na ekranie czasownika i w książce, z licznikiem włączonych form.
- Lista czasowników ma filtry „W ćwiczeniach”, „Wyłączone” i „Ulubione” oraz „Włącz wszystko”. Wyłączone czasowniki nadal da się znaleźć.
- Gdy z powodu wyłączeń nie ma czego ćwiczyć, „Dzisiaj” mówi o tym i prowadzi do ich listy.
- Ulubione czasowniki oznaczane gwiazdką.
- Baza przechodzi z wersji 4 do 5 i pamięta ulubione. Oceny, terminy i wyłączenia zostają bez zmian. Starsza wersja aplikacji nie otworzy już takiej bazy.

### Uzgodnione wymagania, jeszcze nie w aplikacji

- Ostatnia sekcja dolnego paska: Postępy.
