# Do zrobienia i znane problemy

## Przed codziennym użyciem
- [ ] Właściciel: kopia klucza podpisu i hasła poza komputerem. Bez nich nie da się aktualizować wersji release.
- [ ] Podnosić `versionCode` przy każdym wydaniu release; w 0.5.0 jest 5.
- [x] Decyzja: hiszpański sprawdza subagent `spanish-checker` (reguła w CLAUDE.md).
- [ ] Porównać formy z dle.rae.es w przeglądarce; strona blokuje automatyczny odczyt.
- [x] Porównać formy talii z otwartymi źródłami: 72 z 72 zgodne z angielskim Wikisłownikiem i Wikidata (R01).
- [ ] Zgoda na poprawki polskich tekstów pochodzących z `docs/`: Madryt 01.09 (przekład *salir por*), Madryt 01.01 i Walencja 01.01 („akcent nad e”).

- [x] Talia startowa zatwierdzona i włączona. Wersja próbna, która wczytała ją wcześniej jako przykład, zachowa stare oznaczenie do wyczyszczenia danych.
- [ ] Opcjonalne uwagi subagenta do talii: przykład w pułapce i kontrast z *perfecto compuesto* w notce, pełniejsze znaczenia *aprender* i *conseguir*, powód pisowni *hizo*, zbieżność form *nosotros* z presente.

## Po powtórkach gramatyki (decyzja 354)
- [x] Emulator: `MigrationTest`, `RestoreTest`, `BackupTest`, `GuideHubFlowTest`, `GapQuizFlowTest`, `GapQuizNavigationTest`, `GrammarFlowTest`, `DailyGrammarNavigationTest` (2026-12-29).
- [ ] Właściciel, na telefonie: przed aktualizacją zrobić kopię prywatną, bo baza przechodzi do wersji 12.
- [ ] Właściciel, na telefonie: kilka rund z wpisywaniem, z klawiaturą i paskiem akcentów; z TalkBackiem, czy przed odpowiedzią nie słychać szukanego słowa.
- [x] Lista innych poprawnych odpowiedzi do wpisywania: właściciel wybrał jej przygotowanie 2026-12-29 (decyzja 361).

## Po dodatkowych odpowiedziach (decyzja 361)
- [x] Właściciel przyjął listę 119 odpowiedzi (2026-12-29). Skróty 13 plików są w `APPROVED_EXERCISES`.
- [x] Emulator: `GapQuizFlowTest`, `GapQuizNavigationTest` (2026-12-29).
- [ ] Decyzja właściciela: *Señora Ruiz, ¿le llevo al aeropuerto?* (grzecznościowe *leísmo*) jest teraz błędem, bo przewodnik uczy *la*.

## Po doborze nowych form (decyzja 346)
- [x] Emulator: `SessionRepositoryTest`, `PracticeStorageTest`, `PracticeFlowTest` oraz pomiar startu rundy i odświeżenia „Dzisiaj” przed zmianą i po niej (2026-12-28).
- [ ] Zmierzyć start rundy na telefonie w wersji release. Na emulatorze (debug) pierwszy start po otwarciu bazy trwa ok. 1,2 s, a przed zmianą 1,3–1,6 s; budżet G02 to 1 s.
- [ ] Właściciel, na telefonie: czy pierwsze rundy z pełnego zestawu nie są za trudne. Są w nich od razu różne czasy, także *subjuntivo* i rozkazy; „Zmień zestaw” zawęża pulę.

## Po historii na Ścieżce (decyzja 360)
- [x] Emulator: `StoryFlowTest`, `StoryNavigationTest` i `CourseFlowTest` (2026-12-29).
- [ ] Właściciel, na telefonie: czytanie odcinków 1–7, odsłuch całej sceny i TalkBack.
- [x] Odcinek 2 na emulatorze: `StoryNavigationTest` i `StoryFlowTest` (2026-12-29).
- [x] Odcinek 3 na emulatorze: `StoryNavigationTest` i `StoryFlowTest` (2026-12-29).
- [x] Odcinek 4 na emulatorze: `StoryNavigationTest` i `StoryFlowTest` (2026-12-29).
- [x] Odcinek 5 na emulatorze: `StoryNavigationTest` i `StoryFlowTest` (2026-12-29).
- [x] Odcinek 6 na emulatorze: `StoryNavigationTest` i `StoryFlowTest` (2026-12-29).
- [x] Odcinek 7 na emulatorze: `StoryNavigationTest` i `StoryFlowTest` (2026-12-29).
- [ ] Odcinek 8 (Bilbao, konstrukcje *ir a*, *estar* + *gerundio*, *acabar de* i formy nieosobowe): tekst i opisy obrazków, potem zgoda właściciela.
- [ ] Zgoda na dopisek o historii w `docs/01-Wymagania.md`, wiersz „Dzisiaj” w mapie ekranów.
- [ ] Ewentualnie zapamiętywać, które odcinki są przeczytane.

## Po spokojniejszym „Dzisiaj” i efektach (decyzje 356–357)
- [x] Emulator: `PracticeFlowTest`, `QuizFlowTest`, `EffectsTest`, `DailyGrammarTest`, `DailyGrammarNavigationTest`, `MainActivityTest`, `SettingsRepositoryTest`, `StatsDaoTest`, `BackupTest`, `RestoreTest` (2026-12-29).
- [ ] Zaraz po „Zakończ” „Dzisiaj” może mignąć stanem sprzed rundy. Sprawdzić na telefonie.
- [ ] TalkBack: wybór długości rundy, wiersz zestawu i podsumowanie z płytkami.
- [ ] Właściciel, na telefonie: siła wibracji, tempo płytek i to, czy na „Dzisiaj” niczego nie brakuje.

## Po rundzie na czas i rytmie kart (decyzje 348–349)
- [x] Emulator: `SessionRepositoryTest`, `PracticeFlowTest`, `EndRoundTest`, `MainActivityTest` (2026-12-29).
- [ ] Właściciel, na telefonie: czy po kilku rundach „5 min” trwa mniej więcej pięć minut.

## Po dziennym limicie nowych form (decyzja 347)
- [x] Testy na emulatorze: `SessionRepositoryTest`, `SettingsRepositoryTest`, `PracticeFlowTest`, `BackupTest`, `RestoreTest`, `MainActivityTest` (2026-12-29).
- [ ] `MainActivityTest.restoredBackupBringsTheRoundBack` bywa za wolny na obciążonym emulatorze: czeka 90 s na kopię, a zaliczony przebieg trwał 154 s.
- [ ] Obejrzeć „Nowe formy dziennie” w opcjach ćwiczeń i komunikat o wyczerpanym limicie na 320 dp z tekstem 200% i z TalkBackiem.
- [ ] Właściciel, na telefonie: czy 10 nowych form dziennie to dobra liczba, obok zaległych powtórek i celu dnia.

## Po ochronie szkicu (02a)
- [x] 96 testów na emulatorze (2026-12-22).
- [ ] Obejrzeć komunikat o niezapisanym tekście w obu motywach i na 320 dp z tekstem 200%.
- [ ] Decyzja właściciela: jednorazowe porządki w tekstach pozostawionych przez wcześniejsze wersje. Gotowe polecenie SQL jest w `PracticeStorageTest` (`PROPOSED_CLEANUP`); aplikacja go nie wykonuje.
- [ ] Zgoda na doprecyzowanie `docs/01-Wymagania.md`, B03: zdanie „Gdy po normalizacji różni się…” pomija wielkość liter, a decyzja 63 każe pokazać *APRENDISTE* obok *aprendiste*. Propozycja: „Gdy różni się od pokazanego wzorca czymś więcej niż odstępami…”.

## Po aktualnych terminach (02b)
- [x] Nowy zrzut `docs/Screenshots/01-home.png` ze zwiniętym motywem i szczegółami wersji (2026-12-22).
- [x] Napis „Mieszane czasowniki i osoby” pod kartą ma ten sam warunek co na Dzisiaj (decyzja 67). Przy jednej osobie karta mówi np. „Tylko *tú*” (2026-12-23).

## Po karcie jak w Z01 (03)
- [ ] Zgoda na zmianę `docs/01-Wymagania.md`, B01 i C „Ćwicz”: plakietka karty używa krótkiej nazwy dla `ind.pret` (decyzja 70), a tekst i makieta nadal podają pełną.
- [x] Nowe zrzuty 02, 03, 05 i 06 w `docs/Screenshots/` (2026-12-22).
- [ ] Nagranie `demo.mp4` i `demo.gif` pokazuje układ z 2026-12-21. Nowe wymaga też nowej tabeli „Przebieg nagrania” w `docs/04-Inspiracja-wyglad.md`.
- [ ] Profil emulatora `Spanigation_Odbior` powstał do odbioru ręcznego. Usunąć, gdy przestanie być potrzebny.
- [ ] Bardzo wysoki ekran, np. tablet: karta w myślach nie ma górnej granicy wysokości.

## Po porównaniu osób (04)
- [ ] Właściciel ocenia na telefonie, czy porównywanie osób sprawdza się na jednym ekranie (decyzje 39 i 55).
- [x] Nowy zrzut `docs/Screenshots/04-book.png` z dwiema rozwiniętymi osobami (2026-12-22).

## Po notce „O czasie” (05a)
- [ ] Na telefonie z TalkBackiem: w książce wybrać czytanie po nagłówkach i przejść O czasie → Sens → Wskazówki → Kontrast → Pułapka → Przykłady; posłuchać, czy zdania hiszpańskie czyta głos hiszpański.
- [ ] Hiszpańskie słowa wewnątrz polskich akapitów notki (*ayer*, *imperfecto*) czyta polski głos, bo format v1 ich nie oznacza. Ewentualnie razem z zakresem wyróżnianej formy.

## Po odsłuchu (05b)
- [ ] Właściciel, na telefonie w trybie samolotowym: czy na karcie widać „Posłuchaj”; przed odkryciem słychać bezokolicznik, po odkryciu formę; w książce formę i zdanie z przykładu. Czy wymowa jest z Hiszpanii (*c* w *hiciste* jak angielskie *th* w *think*). Drugie stuknięcie i wyjście z aplikacji mają uciszać.
- [ ] Gdy przycisku nie ma: telefon nie ma głosu es-ES bez sieci. Jego instalacja w ustawieniach systemu należy do właściciela.

## Po limicie odpowiedzi (07b)
- [ ] Na telefonie: wkleić do pola za długi tekst i sprawdzić, czy komunikat widać nad klawiaturą, a TalkBack go czyta.
- [ ] Gdy komunikat o limicie już widać, TalkBack nie powtarza go przy kolejnym odrzuconym znaku.

## Po porównaniu paczki (07a)
- [x] Właściciel potwierdził reguły z decyzji 81–83 (2026-12-22).
- [x] Nieaktualne porównanie po cofnięciu partii wykrywa liczba cofniętych partii (decyzja 89).
- [x] Odczyt 5 MiB z jednego pola `drafts.content`: działa porcjami, bez migracji (decyzja 84).

## Po szkicu importu (07c)
- [ ] Na telefonie: wkleić paczkę skopiowaną z innej aplikacji, wybrać plik z dysku w chmurze i anulować wolny odczyt.
- [ ] Na telefonie z TalkBackiem: posłuchać, czy słychać zmianę ekranu na „Podgląd paczki” i „Nic nie zapisano” oraz czy zdania czyta głos hiszpański.
- [ ] Decyzja właściciela: czy i kiedy usuwać z bazy odrzucone szkice. Dziś zostają, każdy do 5 MiB.
- [ ] Zmierzyć na telefonie kontrolę paczki bliskiej 5 MiB; na emulatorze trwa ok. 2 s.
- [x] Kopia prywatna (etap 12) musi czytać szkice porcjami, jak `DraftDao`.

- [ ] Książka: „Wstecz” wciśnięte w chwili zapisywania rozwiniętej osoby jest pomijane i trzeba je powtórzyć. Stan sprzed importu, wykryty przez niestabilny test.

## Po zatwierdzaniu (08a)
- [x] Cofanie ostatniej zmiany (08b, decyzje 94–98).
- [ ] Decyzje przy konfliktach żyją w pamięci do zatwierdzenia; po zamknięciu aplikacji trzeba je wybrać ponownie. Zapis w szkicu wymaga migracji.
- [ ] Poprawiania szkicu w aplikacji nie ma: niepasującą paczkę trzeba odrzucić, poprawić poza telefonem i zaimportować ponownie.
- [ ] Zmierzyć na telefonie zatwierdzenie paczki bliskiej 5 MiB; na emulatorze też go nie mierzono.
- [ ] Na telefonie z TalkBackiem: wybór decyzji, przejście do zatwierdzenia i komunikat o zmienionej bibliotece.

## Po cofaniu (08b)
- [x] Testy cofania na jednorazowym emulatorze (2026-12-22).
- [ ] Obejrzeć ekran cofania w obu motywach i na 320 dp z tekstem 200%.
- [ ] Na telefonie z TalkBackiem: lista zmian, podgląd skutków, powód blokady i komunikat „Zmiana cofnięta”.
- [ ] Ręczna korekta (etapy 10–11) ma zapisywać partię z wpisami `changes`. Cofanie już ją obsługuje, ale dziś takie wpisy tworzą tylko testy.

## Po zgodzie na wydanie talii (08c)
- [ ] Przy każdej zmianie `content/talia-startowa-01.json`: pełny raport `spanish-checker`, zgoda właściciela na to wydanie, dopiero potem nowy skrót w `APPROVED_STARTER_DECK`.
- [ ] Odrzuconej propozycji talii nie da się przywrócić w aplikacji; wraca dopiero z następnym wydaniem albo po ręcznym imporcie pliku.
- [ ] Wpis usunięty z nowszej talii zostaje w bibliotece, bo paczka v1 nie umie wycofywać.
- [ ] Obejrzeć propozycję nowszej talii w obu motywach, na 320 dp z tekstem 200% i z TalkBackiem.

## Przed etapem 08
- [ ] Zgłoszenie niejasnego zdania ma w jednej transakcji wyłączyć treść i wywołać `voidAttempt` (etap 09).
- [ ] Talia wbudowana: wczytanie do biblioteki, która ma już takie same hasła (np. z Madrytu), jest dziś odrzucane w całości. Użyć reguł różnic z importu.
- [x] Nakładanie nowszej wersji talii wbudowanej: propozycja w imporcie, z podglądem i cofaniem (08c, decyzja 100).
- [x] Format wartości „przed” i „po” w tabeli `changes`: `recordSnapshot` (08a). Wczytanie talii startowej nie tworzy tych wpisów.
- [x] Wykrywanie kolizji formy z wyłączeniem `notApplicable`, w obie strony (07a). Decyzję zapisuje zatwierdzenie (08a).
- [x] Wskazanie objaśnień i zdań, których dotyka zmiana hasła lub formy (07a). Niespójny zestaw blokuje zatwierdzenie (08a).
- [ ] Zmierzyć odczyt paczki bliskiej 5 MiB na telefonie.

## Po etapie 06
- [x] Karta w nowym układzie: rozdział C „Ćwicz”, decyzja 38.
- [x] Decyzja właściciela: przy wpisie będącym inną formą ekran podaje osobę i czas, bez polskiego znaczenia (decyzja 58). Kod już tak działa.
- [x] Decyzja właściciela: plakietka zachowuje pełną nazwę z rejestru (decyzja 53). Przykłady w specyfikacji poprawione.

## Po etapie 07
- [x] „Książka” i „Posłuchaj” na karcie oraz zapis pomocy.
- [ ] Sprawdzić, czy telefon właściciela ma głos es-ES działający offline, i posłuchać go.
- [x] Decyzja właściciela: w przykładach notki wyróżnione jest całe zdanie (decyzja 57).
- [ ] Później, osobna zmiana formatu paczki: zakres wyróżnianej formy w zdaniu.
- [ ] Ustawienia mają wyjaśniać, jak doinstalować głos es-ES (rozdział C „Wymowa”). Zrobić razem z ekranem Ustawień.
- [ ] Właściciel ocenia na telefonie książkę na jednym ekranie (decyzja 39).

## Poprawki po porównaniu z wzorcami
W1, W2 (zwijane sekcje), W3 i W4 są w kodzie i zostały przyjęte razem z M1 (decyzja 78). Warunki odbioru: rozdział H, H04 i H05.
- [x] W1: cała karta jako przycisk odkrycia, stała wysokość karty.
- [x] W1: pokazać wpis, gdy jest innym poprawnym wariantem niż wzorzec.
- [x] W1: podpowiedzi klawiatury wyłączone w Gboard na emulatorze (decyzja 61).
- [ ] W1: sprawdzić na telefonie właściciela, czy klawiatura też nie podpowiada i czy wygodnie wpisuje się *ñ* oraz akcenty.
- [x] W2: zwinąć motyw i szczegóły wersji na Dzisiaj; „Wersja próbna” zostaje widoczna.
- [x] W3: zgoda właściciela na migrację bazy 1 → 2 (2026-12-21).
- [x] W3: kilka rozwiniętych osób, zapis zbioru, test otwartej książki ze starej bazy.
- [x] W3 i W4: różne nazwy przycisków „Posłuchaj” dla czytnika ekranu.
- [x] W4: kontrast przed pułapką.

## Przed Biblioteką (etapy 10–11)
- [x] W5: tabela wszystkich czasów, sprawdzona na jawnych danych testowych (10).
- [x] 10: właściciel przyjął układ tabel czasów z krótkim napisem „? O czasie” (2026-12-22, decyzja 111).
- [ ] 10, na telefonie z TalkBackiem: posłuchać, czy słychać „rozwinięte” i „zwinięte” oraz czy nazwy czasów i formy czyta głos hiszpański.
- [x] W6: ekran listy z wyszukiwaniem (09b).
- [x] 09b: wszystkie testy na jednorazowym emulatorze (2026-12-22).
- [x] 09b: lista i pasek w obu motywach, na 320 dp z tekstem 200%, z klawiaturą i z TalkBackiem.
- [ ] 09b, na telefonie z TalkBackiem: posłuchać, czy hasła czyta głos hiszpański, a znaczenia polski, i czy słychać liczbę wyników.
- [x] 09b: właściciel przyjął listę (2026-12-22).
- [x] 09b, zakresy wyników przy długiej liście (P06, decyzja 182): od 200 wyników przycisk „Przejdź do…” z listą istniejących liter, np. „A (143)”, zamiast setek i bocznego paska.
- [x] Ekran hasła: wiersz listy jest przyciskiem (10).
- [x] 09a: wszystkie testy na jednorazowym emulatorze, w tym nowe w `LibraryRepositoryTest` (2026-12-22).
- [ ] 09a: zmierzyć na telefonie p95 wyszukiwania przy 2000 haseł (G02, cel 300 ms). Każde zapytanie czyta klucze wszystkich aktywnych haseł; gdyby było za wolno, zaproponować kolumnę ze znormalizowanym znaczeniem i migrację.
- [ ] Sortowanie według rangi: decyzja właściciela, gdy pojawią się dane. Hasła bez rangi jako osobna grupa „brak danych”.
- [x] W2: dolny pasek razem z drugą działającą sekcją (09b, „Dzisiaj” i „Biblioteka”).
- [x] W6: tabela wyłączeń z ćwiczeń, migracja 2 → 3 i dobór nowych rund (11a, decyzje 113–115).
- [x] W6: przełączniki „W ćwiczeniach”, liczba x/y, „Włącz wszystkie formy” i filtry listy (11b).
- [x] 11b: gdy pula jest pusta przez wyłączenia, „Dzisiaj” ma wskazać je jako powód i prowadzić do ich listy (C „Wyłączenie z ćwiczeń”).
- [x] 11a: test `allTensesOpenFromTheBookAndReturnToIt` ma czekać na rozwinięcie wiersza, zamiast sprawdzać je od razu po stuknięciu.
- [x] Kopia prywatna (etap 12) musi obejmować tabele `practice_exclusions` i `favorites` (G03, P08). Bez nich przywrócenie włączyłoby z powrotem wszystkie formy i zgubiło ulubione.

## Po wspólnych elementach interfejsu
- [x] Nowe zrzuty 04, 07 i 08 w `docs/Screenshots/` (2026-12-23).
- [ ] Na telefonie z TalkBackiem: głośnik ma się nazywać „Posłuchaj: …” z czytanym tekstem, a słowo „strzałka” nie może paść w tabelach, książce, notce ani na liście.
- [ ] Zrzuty 02, 03, 05 i 06 pokazują jeszcze stary znak ✓ i przyciski bez ikon. Odświeżyć przy następnej zmianie karty.

## Po Postępach (P07)
- [x] Testy na emulatorze, razem z nowymi `StatsDaoTest` i `ProgressFlowTest` (2026-12-24).
- [x] `docs/01-Wymagania.md`, rozdział C: usunięte zdanie, że cel dzienny nie należy do tej wersji (zgoda właściciela 2026-12-24).
- [ ] Właściciel ocenia na telefonie, czy cel domyślny 20 i układ ekranu są wygodne.
- [ ] Na telefonie z TalkBackiem: czy podsumowanie mapy aktywności wystarcza bez oglądania siatki.
- [ ] Zmierzyć otwieranie „Postępów” na telefonie po dłuższej nauce.
- [x] Kopia prywatna (P08) ma objąć też cel dzienny z ustawień.

## Odłożone do osobnej decyzji
- [x] Cel dzienny (P07, decyzja 186).
- [ ] Historia kart (W2).
- [ ] Kiedyś: usunąć rząd cyfr z klawiatury przy wpisywaniu (skutek decyzji 61). Najpierw wypróbować inny typ pola, np. adres strony lub e-mail, i sprawdzić, czy Gboard nadal nie podpowiada „comí”.

## Prompty
- [ ] Prompt 08. Prompty 05–07 nie są zapisane w `docs/prompty/`; były tylko w rozmowie.

## Po wyborze zestawu
- [ ] Właściciel: wypróbować „Zmień zestaw” na telefonie z 400 czasownikami.
- [x] Regularność, czasowniki zwrotne i ulubione w zestawie (P05).
- [ ] Reszta zestawu ze specyfikacji: poziomy i „Zapisz zestaw”.
- [x] Zawężenie osób pomija gerundio i participio, bo nie mają osoby. Ekran to mówi i pozwala je dołączyć (P09, decyzja 197).
- [ ] Obejrzeć ekran poziomo i z TalkBackiem.

## Po wygodzie rundy (P02)
- [ ] Właściciel: wypróbować na telefonie cofanie oceny, podpowiedź i opcje ćwiczeń. Aktualizacja przenosi bazę do wersji 4 i starsza wersja aplikacji już jej nie otworzy.
- [ ] Na telefonie z głosem es-ES: posłuchać trzech temp i czytania odpowiedzi od razu.
- [ ] Na telefonie z TalkBackiem: arkusz opcji, oba kroki podpowiedzi i komunikat „Prawie!”.
- [ ] Zgoda na zmiany `docs/01-Wymagania.md`: B01 (podpowiedź na życzenie zamiast zakazu pierwszej litery), C (runda do 30 kart, „Nic nie odzywa się samo, chyba że użytkownik to włączy”, napis „Z pomocą · wróci do powtórki”), D (najwyżej tyle kart, ile wybrano; łagodniejsze zasady akcentu; cofanie ostatniej oceny).
- [ ] Decyzja właściciela: biblioteka nie ma trybu łączącego, więc *hablara* zamiast *hablará* albo *me levante* zamiast *me levanté* wygląda jak sam błąd akcentu i łagodniejsze zasady go wybaczą. Zniknie, gdy dojdą te formy; do tego czasu pomaga zasada „Licz jako błąd”.
- [ ] Specyfikacja, wiersz 476, zabrania zaliczać uproszczone porównanie. „Uznaj odpowiedź” robi to na życzenie z P02; doprecyzować razem ze zmianami powyżej.
- [ ] Przenieść opcje ćwiczeń także do ekranu Ustawień (P08).

## Po nowych sposobach odpowiadania (P03)
- [ ] Właściciel: wypróbować na telefonie „Wybieram” i „Ze słuchu” z prawdziwym głosem es-ES.
- [ ] Zgoda na zmiany `docs/01-Wymagania.md`: G01a (pięć grup wyników zamiast trzech: samoocena, ze słuchu, wpisane, wybór z opcji, quizy), wiersz 278 (te same wiersze w podsumowaniu), wiersz 203 (przełącznik z czterema sposobami, a „Ze słuchu” tylko z głosem es-ES) i „Nic nie odzywa się samo” (wyjątek dla kart ze słuchu).
- [ ] Bez głosu es-ES karta „Ze słuchu” przez ok. 2 s po powrocie do aplikacji szuka głosu, a potem zmienia układ. Ocenić, czy to przeszkadza.
- [ ] Sprawdzić skróty na prawdziwej klawiaturze: tablet lub Chromebook.
- [ ] Na telefonie z TalkBackiem: karta ze słuchu (głos aplikacji może nałożyć się na czytnik), oznaczenia opcji i menu sposobów przy dużym tekście.

## Po rozkładzie form i kolejności listy
- [ ] Właściciel: obejrzeć na telefonie nowy rozkład form i listę według częstości.
- [ ] Zgoda na zmianę `docs/01-Wymagania.md`, wiersz 233. Propozycja: „Litery, które odbiegają od wzoru regularnego, są w tabeli bursztynowe i pogrubione: zamienione, dodane w temacie (*tengo*) i nietypowe końcówki”. Dziś mowa tylko o literach z bloku zamiany.
- [ ] „Podobnie” dla form różniących się tylko końcówką: *leyó*, *oíste*, *ten*, *sal*.
- [ ] Obejrzeć ekran poziomo i z TalkBackiem.
- [x] Czasowniki 401–430 zatwierdzone przez właściciela na telefonie i wbudowane w aplikację.
- [x] Oceny i terminy giną po odinstalowaniu. Chroni je kopia prywatna, zapisana wcześniej poza aplikacją (etap 12).

## Po usunięciu wąskich gardeł
- [x] P05: filtr „bez zwrotnych” ma użyć `FormFilter.NON_PRONOMINAL_OR_UNKNOWN`, nie samego `false` (decyzja 158).
- [x] Karta „Paczki z aplikacji” pokazuje tytuły paczek i ma „Dodaj wszystkie” (decyzja 343).
- [ ] Właściciel, przy następnym wydaniu z nowymi paczkami: „Dodaj wszystkie” na telefonie i czas dodawania.
- [ ] Zmierzyć na telefonie „Dzisiaj” i „Zmień zestaw” przy 550 czasownikach.
- [ ] Karta „Paczki z aplikacji” i postęp dodawania z TalkBackiem.

## Po filtrach, wyłączeniach i ulubionych (P05)
- [ ] Właściciel: wypróbować na telefonie nowe filtry, przełączniki „W ćwiczeniach” i gwiazdkę. Aktualizacja przenosi bazę do wersji 5 i starsza wersja aplikacji już jej nie otworzy.
- [ ] Na telefonie z TalkBackiem: gwiazdka, przełącznik hasła i formy, filtry listy.
- [ ] Gdy na ekranie czasownika jest rozwinięta forma, wyłączenie całego czasownika zsuwa przełącznik z objaśnieniem pod dolną krawędź. Przewinąć wtedy samą listę.
- [ ] Quiz bez pasujących zdań i „Zmień zestaw” nie mówią jeszcze, że powodem mogą być wyłączenia; mówi to tylko „Dzisiaj”. Karta „Zestaw” nie wymienia wtedy czasów.

## Po wyszukiwaniu i bibliotece (P06)
- [x] Objaśnienia 88 form sprawdzone przez `spanish-checker` i za zgodą właściciela przeniesione do `content/objasnienia-form-nieregularnych.json` (2026-12-24, decyzja 237).
- [x] Paczka wbudowana w aplikację (`APPROVED_LIBRARY`) za zgodą właściciela (2026-12-24).
- [ ] Na telefonie właściciela zatwierdzić obie paczki, `objasnienia-form-nieregularnych` i `rozkazy-nie-dotyczy`, z listy w imporcie: istniejąca biblioteka nie zmienia się sama.
- [x] „Nie dotyczy” przy rozkazach 58 czasowników, także rzadkich, za zgodą właściciela w `content/rozkazy-nie-dotyczy.json` i w aplikacji (2026-12-24, decyzja 257).
- [ ] Dodać karty z rozkazem dla *estar*, *importar*, *perderse* i *querer* albo zostawić „Brak danych”.
- [ ] Obejrzeć siatkę, odznaki i „Przejdź do…” w obu motywach, na 320 dp z tekstem 200% i z TalkBackiem.
- [ ] Zmierzyć na telefonie szukanie w środku słów.
- [ ] *Leyó*, *oíste* i *ten* nie mają podobnych form, bo `changedForms` pomija zmiany samej końcówki.

## Przed quizami (etap 09)
- [x] Pole luki używa `fitsAnswer` i `keepWithinLimit` (decyzja 79), bez własnego limitu (P04).
- [ ] Zdanie nie mówi, którego zaimka dotyczy, np. *ellos* czy *ustedes*. Filtr samego *ustedes* pomija więc zdania w 3. osobie. Quiz mówi teraz, dlaczego nic nie pasuje (decyzja 171). Ustalić, jak to oznaczać.
- [x] Przy ukrytym czasie runda zamraża także pozostałe dopuszczone formy zdania (decyzja 169).

## Po quizach (P04)
- [ ] Właściciel: wypróbować quiz na telefonie, także przerwanie w połowie, „Posłuchaj” i „Powtórz błędy”.
- [ ] Zdecydować, czy quiz ma brać zdania z zestawu z „Dzisiaj” (decyzja 171), czy z całej biblioteki.
- [x] Ekrany quizu i trzy sekcje paska obejrzane na emulatorze w obu motywach i z tekstem 200% (2026-12-24).
- [ ] Przy tekście 200% i długim zdaniu klawiatura zasłania dół pola odpowiedzi. Przewijać tak, aby całe pole było nad nią.
- [ ] Sprawdzić quiz z TalkBackiem i na ekranie 320 dp z tekstem 200%.
- [ ] Zgodę na ukrywanie czasu i osoby można dać tylko po odpowiedzi wpisanej. W quizie w myślach ocena od razu otwiera następne zdanie.
- [ ] Cofnięcie oceny po zmianie zgody może pominąć to zdanie bez oceny, gdy zmieniły się dopuszczone odpowiedzi.

## Przygotowanie treści (po R01)
- [x] CF-1: silnik odmiany i zestaw 25 czasowników w `tools/content-factory/`.
- [x] Właściciel: przejrzeć i zatwierdzić paczki `content/czasowniki-25-*.json`, najlepiej po jednym czasie (decyzja 124). Zatwierdzone na telefonie na jego polecenie (2026-12-23).
- [x] Notki „O czasie” dla presente, imperfecto i perfecto: są w paczkach `czasowniki-25-*` (2026-12-22).
- [x] Właściciel: przejrzeć i zatwierdzić `content/czasowniki-26-35-*.json`, a po czterech paczkach `czasowniki-25-*` także `content/granada-01.json`. Zdania poczekają w bibliotece na quizy. Zatwierdzone na telefonie na jego polecenie (2026-12-23).
- [x] Korpusy COR92 i ParlaMint-ES pobrane, Stanza zainstalowana w `private-data/`, ranking policzony (2026-12-23).
- [x] Właściciel: przejrzeć i zatwierdzić `content/czasowniki-36-105-*.json`, potem `content/miejsca-w-rankingu-1-35.json`. Zatwierdzone na telefonie na jego polecenie (2026-12-23).
- [x] Właściciel: zatwierdzić na telefonie `content/czasowniki-106-400-*.json`, `czasowniki-1-400-futuro.json` i `czasowniki-1-400-rozkazy.json`. Zatwierdzone na telefonie na jego polecenie (2026-12-23).
- [ ] Pluscuamperfecto, condicional i presente de subjuntivo dla 400 czasowników, gdy właściciel dojdzie do dalszego B1. Formy są w silniku; brakuje kontroli i notek.
- [x] Właściciel ocenił styl i trudność próbki `content/zdania-01.json`: pasują (2026-12-23).
- [x] `content/zdania-01.json` i `content/zdania-02.json` zatwierdzone na telefonie na polecenie właściciela i wbudowane w aplikację (2026-12-23).
- [ ] Właściciel: przejrzeć zdania w kartach „Przykłady” i podać te, które nie pasują.
- [ ] Zdania z luką dla czasowników z miejsc 26–100 (CF-4): po 3 na czasownik, w partiach po 50–60.
- [x] Sekcja „Przykłady” na ekranie czasownika (decyzja 148, 2026-12-23).
- [ ] Na telefonie: rozwinąć „Przykłady”, posłuchać zdania i przejść kartę z TalkBackiem.
- [ ] Quiz: w `zdania-01` nie ukrywać czasu w 04, 05, 07, 08, 13, 14, 15, 18 i 20 ani osoby w 03, 14, 17, 18 i 20, bo pasują tam też inne formy. W `zdania-02` nie ukrywać czasu w 02, 04, 05, 07, 10–13, 15, 17, 19, 20, 22, 24, 30–32, 34–36, 39–41, 46, 48, 49 i 52 ani osoby w 02, 09, 10, 12, 14, 21 i 49.
- [ ] Zgoda na zmianę `docs/01-Wymagania.md`, F: nadal podaje, że nie wykonano zliczeń na korpusach.
- [ ] Ranking: *ser* i *ir* oraz *ver* i *venir* mają wspólne formy (*fui*, *ven*), których tager nie rozdziela. Poprawić przed progiem 500.
- [x] Czasowniki opisane bez paczki: są w partii 4, poza *garantizar*.
- [x] Wybór czasów, osób i częstości do rundy: „Zmień zestaw” (2026-12-23).
- [x] CF-2: polecenie `compare` i rejestr źródeł (2026-12-22).
- [ ] CF-2: zapisać wersje Wikidata i Verbecc, jeśli mają wejść do porównania.
- [ ] Decyzja właściciela: repozytorium na GitHubie jest publiczne, a rozdział A specyfikacji zakłada prywatne.
- [x] Próba SpanishDict na 25 czasownikach (decyzja 119): z 2400 porównanych pozycji 2353 jednakowe z Wikisłownikiem lub regułą. 43 z 47 różnic to rzadkie *escripto* w Wikisłowniku.
- [x] CF-1: rozstrzygnąć *vamos* / *vayamos* w rozkazie *ir* i zapis gerundio z zaimkiem (*levantándose*), decyzja 123.
- [ ] Właściciel: kopia zapasowa `private-data/`, gdy coś w nim będzie. Git jej nie robi.
- [ ] Przy następnym wydaniu talii startowej poprawić w `source` wzmiankę o SpanishDict. Sama zmiana pliku unieważnia zgodę na wydanie.
- [ ] Znaleźć osobę biegłą w hiszpańskim z Hiszpanii do oceny próbki zdań, najpóźniej przy progu 100.
- [ ] Przed progiem 500: gdzie trzymać objaśnienia form. Przy 2000 czasowników wszystkie zajęłyby ok. 70 MiB (szacunek ze średniej z talii).

## Po podpowiedziach w quizach kontrastowych
- [x] Testy na emulatorze: `QuizFlowTest`, `GrammarFlowTest`, `GrammarNavigationTest` (30 z 30).
- [ ] Na telefonie: tematy „Ser vs estar”, „Indefinido vs imperfecto” i „Subjuntivo vs indicativo” z zakładki Quizy; czy TalkBack czyta wybór hiszpańskim głosem.
- [ ] Przy najbliższej zmianie tekstów przewodników: przenieść wybór czasu z `GrammarQuizCues.kt` do bloku quizu w `grammar-v1`.

## Po przewodnikach i szkicach 14 czasów (P09)
- [x] Testy na emulatorze: siedem klas dotkniętych tą zmianą przeszło we wspólnym przebiegu z kolejnymi PR (2026-12-24).
- [x] Fala A (*pluscuamperfecto*, *condicional*, zakazy, *subjuntivo presente*) w aplikacji za zgodą właściciela, po kontroli każdej paczki (decyzja 256).
- [x] Fala B (sześć paczek dla 1–400 i jedna dla 401–550) w aplikacji na polecenie właściciela, po kontroli każdej paczki (decyzja 322).
- [ ] Fala C, 4 paczki: kontrola `spanish-checker` każdej paczki i zgoda właściciela, potem dopisanie fali do `PUBLISHED_WAVES` i `APPROVED_LIBRARY`.
- [ ] Objaśnienia budowy dla 33 form z fali B, których wzorzec nie tłumaczy: *yendo*, *yéndose*, *estar* + *yendo*, *pudiendo*, *fuera*. Z fali A brakuje ich 61.
- [x] Kamienie milowe 8 i 9 pytają zdaniami z paczki `zdania-04` (2026-12-26).
- [x] Przykłady zdań (E02) obejmują czasy z fali A (`LATER_PACKS` w `examples_export.py`, 2026-12-26).
- [ ] Od nowej paczki zdanie „Wymowa się nie zmienia” mogłoby brzmieć „Wymowa tej spółgłoski się nie zmienia”. Wspólne z zatwierdzonymi paczkami, więc osobna decyzja.
- [ ] Uruchomić `factory compare` na komputerze z `private-data/wiktionary`. W chmurze tych plików nie ma. Czasów złożonych i konstrukcji to porównanie nie obejmuje.
- [x] Decyzja właściciela: osobna, krótsza lista pominięć dla zakazów (decyzja 199).
- [ ] Sprawdzić w dle.rae.es *friais*, *riais* i *imprimido*.
- [ ] Czasowniki 401–550 nie mają jeszcze czterech czasów z fali C (pozostałe mają od 2026-12-26).
- [ ] Na telefonie z TalkBackiem: czy wiersz tabeli końcówek jest jednym przystankiem i czyta go głos hiszpański.
- [ ] Budżet pamięci przed wbudowaniem fali C; pomiary po fali A. Wszystkie 14 paczek to 17,7 MiB JSON, ok. 0,9 MiB po spakowaniu i 28 311 form:
  - [x] rozmiar APK: fala A dodaje 0,35 MiB, fala B 0,65 MiB,
  - [x] rozmiar bazy (emulator): fala A dodaje ok. 65%, z 12,1 do 19,9 MB,
  - [x] rozmiar bazy (emulator): fala B dodaje ok. 58%, z 28,3 do 44,7 MB; kopia prywatna ma 51,4 MB zamiast ok. 25 MB, a zapis, sprawdzenie i odtworzenie trwają po ok. 40 s,
  - [ ] Decyzja właściciela: czy kopia prywatna ma zapisywać tylko dane użytkownika, bez biblioteki, która jest w aplikacji (zmiana formatu),
  - [ ] czas zapisu i odtworzenia kopii prywatnej z większą biblioteką, na telefonie,
  - [ ] czas i szczyt pamięci pierwszego wczytania na telefonie; na emulatorze czasy są zbyt rozrzucone, żeby porównać wersje,
  - [ ] czas ułożenia rundy i otwarcia „Zmień zestaw” przy ok. 43 tysiącach form,
  - [ ] czas otwarcia czasownika ze wszystkimi 20 czasami.

## Po przewodnikach gramatycznych (P10)
- [x] Pełne przejście `spanish-checker` przez pięć przewodników przed przyjęciem (dwie pełne kontrole i kontrola poprawek). Każda późniejsza zmiana tekstu wymaga następnej.
- [x] Właściciel przyjął treść pięciu przewodników i 25 zdań (2026-12-24).
- [x] Paczka `grammar-quiz-01` wbudowana w aplikację na polecenie właściciela, razem z 5 formami z paczek P09 (2026-12-24). *Esté* nie ma objaśnienia budowy, tak jak w szkicu P09.
- [ ] Telefon właściciela: starsza instalacja dostanie paczkę jako propozycję w „Importuj paczkę”.
- [x] Testy na emulatorze: `GrammarFlowTest`, `GrammarNavigationTest` i `LibraryFlowTest` (2026-12-24).
- [ ] Sprawdzić w dle.rae.es *vestíos*, *digámoselo*, *acérquese* i *supe*.
- [ ] Na telefonie z TalkBackiem: czy wiersz tabeli jest jednym przystankiem, a hiszpańskie fragmenty czyta głos hiszpański.
- [ ] *Por* i *para* ćwiczy się dziś tylko w całym zdaniu. Luka w miejscu przyimka wymaga zmiany schematu paczki.

## Po przykładach zdań (E01)
- [x] Testy na emulatorze: cały zestaw, razem z PR 58, 60–62, 65 i 66 (wyniki w [PROGRESS.md](PROGRESS.md)).
- [x] Zdania dla 400 czasowników: 2338 w pięciu paczkach `content/przyklady-*.json` (2026-12-24).
- [x] Zdania dla 30 haseł z paczki `czasowniki-401-430` i dla 120 nowych czasowników (2026-12-26).
- [x] Zdania w *condicional*, zakazach, *subjuntivo presente* i *pluscuamperfecto* dla pozostałych 300 z pierwszych 400 czasowników (2026-12-26).
- [x] Emulator: `StarterDeckTest` z 5366 przykładami.
- [x] Zdania w *subjuntivo imperfecto*, *gerundio*, *participio*, *ir a*, *estar* + *gerundio* i *acabar de* dla 200 najczęstszych czasowników (2026-12-26).
- [ ] To samo dla pozostałych 350 czasowników (`export-example-batches --latest-tenses`).
- [x] Emulator: `StarterDeckTest` i `MainActivityTest` z 6507 przykładami i 495 zdaniami z luką.
- [x] Emulator: `StarterDeckTest`, `MainActivityTest` i `LibraryRepositoryTest` z biblioteką 550 czasowników.
- [x] Porównać czasowniki 401–550 z Wikisłownikiem (`factory compare`): bez błędów (2026-12-26).
- [ ] Telefon właściciela: przyjąć nowe paczki w „Importuj paczkę”.
- [x] Pole `examples` opisane w `docs/01-Wymagania.md` (format v1), za zgodą właściciela z 2026-12-24.
- [ ] Na telefonie: rozwinąć „Przykłady”, przefiltrować czas, posłuchać zdania na karcie i przejść oba miejsca z TalkBackiem.

## Przed etapem 14
- [ ] Zmierzyć planowanie na telefonie przy 2000 haseł; w razie potrzeby grupować kandydatów już w zapytaniu.

## Po ikonie i ekranie ładowania
- [ ] Na telefonie: ikona na ekranie głównym, ekran ładowania i ikona jednobarwna („Ikony z motywem” w ustawieniach tapety).
- [ ] Ekran ładowania na Androidzie 8–11 ma osobny układ (`splash_window.xml`), którego nie sprawdzono. Razem z próbą na API 26.
- [ ] Obraz ma 512 px. Do sklepu lub większego ekranu ładowania przydałby się oryginał co najmniej 1024 px.

## Pozostało po odbiorze M1
- [x] Telefon właściciela: Pixel 8 Pro.
- [ ] Wersja Androida na tym telefonie. Decyzja właściciela: czy podnieść `minSdk` i zrezygnować z próby na Androidzie 8.0.
- [ ] Próba na Androidzie 8.0 (API 26); brak obrazu emulatora.
- [ ] TalkBack: karta i książka sprawdzone na emulatorze po fokusie, bez słuchania mowy. Zostają cała runda i telefon.
- [ ] Zmierzyć na telefonie czas od oceny do narysowania kolejnej karty (G02, decyzja 77).
- [ ] Profile emulatora `Spanigation_M1_Testy` i `Spanigation_M1_Reczny` powstały do odbioru M1. Usunąć, gdy przestaną być potrzebne.
- [ ] Próba na telefonie: pomyłka → książka → powrót → powtórka.

## Dokumentacja źródłowa
- [ ] Urwany tekst w `docs/01-Wymagania.md`, wiersze 476 i 520, oraz w `docs/02-Przygotowanie.md`.
- [ ] Brak dokumentów 00 i 03 oraz promptów od 06.

## Znane ostrzeżenia
- Lint proponuje nowszy Compose i Kotlin. Wersje są celowe, patrz [DECISIONS.md](DECISIONS.md) 5 i 6.

## Po nowym wyglądzie (U01)
- [x] Testy ekranowe na emulatorze (2026-12-24).
- [ ] Właściciel ocenia na telefonie wygląd w obu motywach, płytki celu i mapę opanowania.
- [ ] TalkBack: jedno zdanie o celu na „Dzisiaj”, stany pól na mapie opanowania.
- [ ] Nowe zrzuty w `docs/Screenshots/` i nagranie; obecne pokazują poprzedni wygląd.

## Po macierzy pomyłek (C03)
- [x] Testy na emulatorze (2026-12-24).
- [ ] Na telefonie: pomylić formę w trybie „Wpisuję”, otworzyć Postępy → Macierz pomyłek, przejść rundę i sprawdzić, że „Wstecz” wraca do macierzy.
- [ ] TalkBack: czy pary „oczekiwano → podano” są zrozumiałe, a hiszpańskie nazwy czyta głos hiszpański.

## Po odpowiadaniu głosem
- [x] Testy na emulatorze (2026-12-24).
- [x] Na telefonie właściciela (Pixel 8 Pro): „Mówię” działa, według właściciela „jest okej” (2026-12-24).
- [x] Po poprawce „Mówię” (decyzja 260): `ReviewRepositoryTest`, `PracticeFlowTest` i `MainActivityTest` na emulatorze (2026-12-25).
- [ ] `PracticeFlowTest` czasem zgłasza na emulatorze „Activity never becomes requested state [DESTROYED]” (dotąd w dwóch różnych testach). Ustalić przyczynę.
- [ ] Na telefonie właściciela (Pixel 8 Pro): czy po otwarciu pierwszej rundy „Mówię” widać od razu, bez skoku przycisków.
- [ ] Na telefonie właściciela: jak często pierwsza propozycja telefonu wymaga powtórzenia odpowiedzi.
- [ ] Na telefonie: czy rozpoznawanie działa w trybie samolotowym.
- [ ] Na telefonie: czy usługa rozpoznaje pojedyncze formy, zwłaszcza pary *hablo* i *habló*. Skuteczności nie zmierzono.
- [ ] Na telefonie: odmowa i cofnięcie zgody na mikrofon, TalkBack w czasie mówienia.
- [x] Specyfikacja opisuje przełącznik jako jeden przycisk z listą sposobów (decyzja 262).

## Po przypomnieniach (N01)
- [x] Testy na emulatorze: `ReminderFlowTest`, `SettingsRepositoryTest`, `MainActivityTest` (2026-12-24).
- [x] Ręcznie na emulatorze: pytanie o zgodę, odmowa, powiadomienie o wybranej porze, powrót do otwartej aplikacji po stuknięciu, restart urządzenia (2026-12-24).
- [ ] Na telefonie właściciela: czy powiadomienie przychodzi wieczorem, gdy telefon długo leżał nieużywany.
- [ ] TalkBack: przełącznik, pora i okno z dwoma polami.

## Po przeglądzie małych ekranów (PR 73), 320 dp z tekstem 200%
- [x] Szeroka tabela końcówek: przypiąć kolumnę osób, żeby po przesunięciu było widać, czyja jest końcówka.
- [x] „Wpisuję” z klawiaturą: w opisie pola podać też czas, bo polecenie jest wtedy przewinięte poza ekran.
- [ ] „Zmień zestaw”: dolny panel nadal zajmuje około 1/4 ekranu.
- [ ] Te same ekrany w ciemnym motywie; na emulatorze obejrzano tylko jasny.

## Po wygodzie karty i akcencie na samogłosce
- [x] Testy na emulatorze: `PracticeFlowTest`, `QuizFlowTest`, `MainActivityTest`, `GrammarNavigationTest` (2026-12-25).
- [ ] Na telefonie właściciela (Pixel 8 Pro) z Gboardem, w obu motywach: „Nie wiem” i „Sprawdź” nad klawiaturą, stawianie akcentu, „Wybieram” bez przesuwania opcji.
- [ ] Na telefonie z TalkBackiem: nazwy samogłosek i przycisk sposobu odpowiadania.

## Po znakach czasów i Mapie czasów
- [x] Testy na emulatorze (2026-12-25): `TenseGuideFlowTest`, `QuizFlowTest`, `PracticeFlowTest`, `VerbFlowTest`, `ProgressFlowTest`, `MasteryCardTest`, `MainActivityTest`.
- [ ] Na telefonie właściciela (Pixel 8 Pro), w obu motywach: czy znaki 32–40 dp są czytelne i czy dają się odróżnić.
- [x] Decyzja właściciela (2026-12-25): nagłówek „Co by było, gdyby…” nad *condicional* i notka o *hablara* z przykładem *ojalá hablara ahora*.
- [ ] TalkBack: kolejność czytania dwóch stron mapy.

## Po siatce pomyłek i nowym końcu rundy
- [x] Testy na emulatorze: `ConfusionFlowTest`, `StatsDaoTest`, `PracticeFlowTest`, `QuizFlowTest`, `MainActivityTest`, `ProgressFlowTest` (2026-12-25).
- [ ] Koniec rundy: przy „Pretérito perfecto simple (indefinido)” wynik spada pod nazwę czasu, a przy pozostałych stoi po prawej.
- [ ] Na telefonie właściciela (Pixel 8 Pro), w obu motywach: czy cyfry i znaki w siatce oraz znaki w płytkach muru są czytelne.
- [ ] Na telefonie z TalkBackiem: pola siatki („Oczekiwano…, podano…, pomyłki…”) i powrót z hasła do podsumowania.

## Po „Sojusznik czy zdrajca?”
- [x] Zgoda właściciela na treść 40 kart w `content/exercises/ally-or-traitor.json` (2026-12-25).
- [ ] Na telefonie z TalkBackiem: przełączanie głosu PL/ES na karcie i odsłuch po odsłonięciu.
- [ ] Opcjonalna uwaga subagenta do karty `w-02`: „w jaki dzień tygodnia” zamiast „w jaki dzień”.

## Po „Domino”
- [x] Zgoda właściciela na treść 25 wzorów w `content/exercises/domino.json` (2026-12-25).
- [x] Testy na emulatorze: `DominoFlowTest`, `DominoNavigationTest`, `AllyNavigationTest`, `PracticeFlowTest`, `QuizFlowTest` (2026-12-25).
- [x] Przy 320 dp po „Wstaw” ekran zostaje przy polu, więc zmieniony kafelek widać dopiero po przewinięciu w górę.
- [ ] Na telefonie z TalkBackiem: odczyt zmienionego kafelka („Os zamiast Me”) i kafelka w przerywanej ramce („wymaga poprawy”).
- [ ] Na telefonie: wpisywanie formy bez podpowiedzi klawiatury i odsłuch całego zdania.

## Po Suwaku czasu
- [x] Zgoda właściciela na 10 scen w `content/grammar/indefinido-vs-imperfecto.json` (2026-12-25).
- [x] Testy na emulatorze: `GrammarFlowTest`, `GrammarNavigationTest` (2026-12-25).
- [x] Przy 320 dp z tekstem 200% skrajne godziny dotykają ramki osi, a po przesunięciu paska wyróżnione słowo bywa przy dolnej krawędzi ekranu.
- [ ] Na telefonie z TalkBackiem: czytanie trzech przycisków Suwaka czasu i działanie gestu przeciągania w bok obok przewijania ekranu.

## Po Poradniku
- [x] Testy na emulatorze na `70fab60`: 111 ze 111.
- [x] Poradnik zachowuje przewinięcie po zmianie motywu i obrocie telefonu, sprawdzone na emulatorze na `abd42d0`.
- [x] Rozważyć niższy pasek sekcji na 320 dp z tekstem 200%, bo trzy rzędy zajmują ok. 1/3 ekranu.
- [x] Rozważyć włączenie pliku DataStore `guide_progress` do kopii prywatnej (`04`/`05`).
- [ ] Na telefonie z TalkBackiem: czytanie kafelków, liczników „X z Y” i pięciu zakładek na dolnym pasku.
- [x] Oba motywy na 320 dp z tekstem 200% i na 411 dp obejrzane na emulatorze: „Poradnik” i „Biblioteka” nie łamią się w słowie.
- [ ] Obejrzeć oba motywy na telefonie.

## Po przewodnikach fali 1
- [x] Właściciel przyjął treść 10 przewodników (2026-12-25), a ich skróty są w `APPROVED_GUIDES`.
- [x] Testy na emulatorze: `GrammarFlowTest`, `GrammarNavigationTest` i `GuideHubFlowTest` (36 z 36, 2026-12-25).
- [ ] Obejrzeć nowe przewodniki w ciemnym motywie.
- [ ] Sprawdzić na dle.rae.es: *constipado* („przeziębiony”), *diván* i *contestar*.
- [ ] Na telefonie z TalkBackiem: tabela wymowy w „Alfabet, sylaby i akcent”, w której hiszpański głos czyta pojedyncze litery i końcówki.

## Po przewodnikach fali 2
- [x] Właściciel przyjął treść 5 przewodników (2026-12-25), a ich skróty są w `APPROVED_GUIDES`.
- [x] Testy na emulatorze: `GrammarFlowTest`, `GrammarNavigationTest`, `GuideHubFlowTest`, `ScreenColumnTest` i `MainActivityTest` (58 z 58, 2026-12-25).

## Po eksporcie kopii prywatnej
- [x] Testy na emulatorze: `BackupTest`, `BackupFlowTest`, `MainActivityTest`, `ReminderFlowTest`, `SettingsRepositoryTest`, `DataStoreGuideProgressRepositoryTest`.
- [x] Ręcznie na emulatorze: zapis przez systemowe okno, rezygnacja, ubicie procesu przy otwartym oknie, wersja release i dziennik bez nazwy pliku i adresu.
- [ ] Na telefonie właściciela: zapis do pamięci telefonu i na dysk w chmurze.
- [ ] Na telefonie z TalkBackiem: odczyt przygotowania, zapisu i wyniku.
- [ ] Rozważyć inną nazwę niż „Szkice” w wyniku kopii: liczy tylko szkice paczek, więc przy rundzie z wpisanym tekstem pokazuje 0, choć ten tekst jest w kopii.

## Po odtwarzaniu kopii prywatnej
- [x] Testy na emulatorze: `RestoreTest`, `MigrationTest`, `BackupTest`, `BackupFlowTest`, `MainActivityTest`, `ReminderFlowTest`, `SettingsRepositoryTest`.
- [x] Ręcznie na emulatorze: próba G03 z odinstalowaniem między zapisem a odtworzeniem i rezygnacja z podglądu.
- [ ] Ręcznie: ubicie procesu w trakcie zastępowania. Dziś sprawdza to tylko `RestoreTest`.
- [x] Komunikat o odrzuconym pliku pojawia się na 411 dp pod dolną krawędzią ekranu. Teraz przewija się na widok jak podgląd.
- [x] Po odtworzeniu na karcie zostawały liczby kopii zapisanej wcześniej. Teraz znikają.
- [ ] Zmierzyć na telefonie czas sprawdzania i zastępowania. `restoredBackupBringsTheRoundBack` ma limit 30 s i może nie przejść na obciążonym emulatorze.
- [ ] Odtworzenie na telefonie właściciela: tylko za jego osobną zgodą i po zapisaniu obecnej kopii.
- [ ] Na telefonie z TalkBackiem: odczyt sprawdzania, porównania „obecnie → po odtworzeniu” i wyniku.
- [ ] Bazę, która nie jest plikiem SQLite (np. nadpisaną przypadkowymi bajtami), biblioteka androidx.sqlite usuwa i zakłada od nowa, zanim aplikacja to zauważy. Ścieżka ratunkowa chroni tylko plik, którego nie da się otworzyć z innego powodu, np. z nowszej wersji. Zmiana wymaga decyzji właściciela.
- [ ] Pliki odłożone do `noBackupFilesDir/damaged/` zostają w telefonie. Decyzja właściciela, czy i kiedy je usuwać.
- [ ] Kopia z wersji próbnej, w której talia startowa ma jeszcze stare oznaczenie przykładu, zostanie odrzucona przez wersję codzienną. Tak każe G01. Nie sprawdzono, czy dotyczy to telefonu właściciela.
- [ ] Przy dodawaniu „Zdania, które się starzeje” (prompt `15`): nowa tabela może mieć tylko kolumny `INTEGER` i `TEXT`, jej wyliczenia trzeba dopisać do `ENUM_COLUMNS` i dodać test zapisu i odtworzenia kopii.

## Po nawigacji w Poradniku
- [x] Testy na emulatorze: `GuideHubFlowTest`, `GrammarFlowTest`, `GrammarNavigationTest`, `ScreenColumnTest` i `MainActivityTest` (72 z 72 na `42d3a57`, 2026-12-25).
- [ ] Po obrocie do poziomu widać trochę dalszy fragment sekcji, bez jej tytułu.
- [ ] Właściciel, na Pixelu 8 Pro w obu motywach: wygoda przycisków sekcji i widoczność paska czytania (3 dp).
- [ ] Na telefonie z TalkBackiem: po „Przejdź do sekcji” strona się przewija, ale czytnik zostaje przy przycisku.

## Po połączeniu Poradnika z ćwiczeniami
- [x] Testy na emulatorze: `AllyFlowTest`, `AllyNavigationTest`, `DominoFlowTest`, `DominoNavigationTest`, `GrammarFlowTest`, `GrammarNavigationTest` (2026-12-25).
- [ ] `DominoFlowTest.formCanBeTypedAndItsAccentPutWithTheBar` bywa niestabilny na emulatorze.
- [ ] Po dodaniu przewodnika `rodzajniki`: dopisać go w `ExerciseGuideLinks` do podpowiedzi `rodzajnik`.
- [x] Decyzja właściciela: przewodnik o zdaniach z *si* jest powiązany z podpowiedzią `jesli` (2026-12-25).
- [ ] Na telefonie z TalkBackiem: przycisk przewodnika pod oceną karty i powrót z ćwiczenia do przewodnika.

## Po szlifach UX i mapie aktywności
- [x] Testy na emulatorze: `SectionBarTest`, `TenseGuideFlowTest`, `GrammarFlowTest`, `DominoFlowTest`, `PracticeFlowTest`, `QuizFlowTest`, `ProgressFlowTest`, `HardestFormTest`, `MainActivityTest`.
- [ ] Na telefonie właściciela (Pixel 8 Pro): 320 dp z tekstem 200% w obu motywach, czyli tabela końcówek, dolny pasek i Suwak czasu.
- [ ] Na telefonie z TalkBackiem: „Sprawdź dzień”, „Poprzedni dzień” i „Następny dzień” pod mapą aktywności.
- [ ] Na telefonie z otwartym Gboardem: nazwa czasu nad polem w „Wpisuję” i w quizie.
- [ ] Rozważyć: na 320 dp z tekstem 200% linia „Czas: …” zajmuje do trzech wierszy i spycha „Sprawdź” pod klawiaturę. Zatwierdzić można też z klawiatury.

## Po wyjaśnianiu błędów
- [x] Testy na emulatorze: `PracticeFlowTest`, `QuizFlowTest`, `ReviewRepositoryTest` i `LibraryRepositoryTest` (2026-12-25).
- [ ] Właściciel, na Pixelu 8 Pro: „Powiedziałem dobrze” po prawdziwym nierozpoznaniu mowy i „Cofnij ocenę” po nim.
- [ ] Na telefonie z TalkBackiem: „Poprawna forma” i „Twój wpis” mają być czytane jako całe słowa.
- [ ] Rozważyć nieosobową kolumnę `mistakeCode` w `attempts`, bez surowego tekstu. Wymaga `AutoMigration` i wpisu w `ENUM_COLUMNS`.

## Po Postępach i „Mądrych powtórkach”
- [x] Testy na emulatorze: `StatsDaoTest`, `ProgressFlowTest`, `SmartPracticeFlowTest`, `VerbFlowTest`, `ConfusionFlowTest`, `SessionRepositoryTest`, `MainActivityTest` (124 z 124 na `9ae72f2`, 2026-12-25).
- [ ] Właściciel, na Pixelu 8 Pro w obu motywach: czytelność trzech wskaźników, paska A1–C2 i trzyczęściowego paska błędów.
- [ ] Na telefonie z TalkBackiem: wskaźniki, pasek A1–C2, wiersze czasów z progiem 80% i trzyczęściowy pasek błędów.
- [ ] Przy rundzie z „Postępów” „Dzisiaj” pisze „Ta runda ma jeszcze poprzedni zestaw”, choć zestawu nikt nie zmieniał. Potrzebny osobny tekst.
- [ ] Po dodaniu czasów spoza obecnych 10 albo przewodników B2 i wyżej: zaktualizować zakres w `CefrEstimate`.

## Po rundzie „W zdaniu”
- [x] Zgoda właściciela na paczkę `w-zdaniu-01` (134 zdania z nowymi objaśnieniami, 2026-12-25).
- [x] Testy na emulatorze: `QuizFlowTest`, `StarterDeckTest`, `MainActivityTest` (2026-12-26).
- [ ] Właściciel, na telefonie: runda „W zdaniu” po dodaniu paczki z karty „Paczki z aplikacji”, także z TalkBackiem.
- [ ] Trudniejszy wariant bez bezokolicznika: wymaga zdań, do których pasuje tylko jeden czasownik.
- [ ] Kolejne zdania z przykładów dla czasowników 101–400.
- [ ] Odpowiedź z „ir a” w zdaniach o przyszłości jest dziś błędem. Karta rundy o tym uprzedza.

## Po kreatorze i zapisanych zestawach
- [x] Testy na emulatorze (2026-12-26): `MigrationTest`, `LibraryRepositoryTest`, `SavedSetsRepositoryTest`, `BackupTest`, `RestoreTest`, `MainActivityTest`, `VerbFlowTest`, `PracticeFlowTest`.
- [x] Na emulatorze po poprawkach szukania z klawiaturą i otwierania listy: `PracticeSetFlowTest` i `MainActivityTest`, a także ręcznie (2026-12-26).
- [ ] Rozważyć: słowo wpisane w szukaniu przechodzi do nowej i edytowanej listy, więc od razu widać tylko pasujące czasowniki.
- [x] Na emulatorze, 320 dp z tekstem 200% w ciemnym motywie: ekran jest czytelny i się przewija (2026-12-26).
- [ ] Dolny pasek ma tam 144 dp i miejsce na przyciski systemu, razem nadal około 1/4 ekranu. Dlatego punkt „Zmień zestaw” w części „Po przeglądzie małych ekranów” zostaje otwarty.
- [ ] Ciemny motyw przy 320 dp i tekście 200%: arkusze wyboru, okno nazwy i pytanie przed usunięciem.
- [ ] Na telefonie z TalkBackiem: wiersze „Zmień”, arkusze, przyciski „Edytuj”, „Zmień nazwę” i „Usuń” z nazwą zestawu lub listy.
- [ ] Na telefonie właściciela (Pixel 8 Pro): szukanie czasownika z klawiaturą w arkuszu.

## Po Ścieżce nauki
- [x] Testy na emulatorze (2026-12-26): `MigrationTest`, `SessionRepositoryTest`, `ReviewRepositoryTest`, `StatsDaoTest`, `BackupTest`, `RestoreTest`, `CourseFlowTest`, `MainActivityTest`, `PracticeFlowTest`.
- [ ] Na telefonie z TalkBackiem: lista poziomów (stan „Ukończony” i „Bieżący”), pytanie, wynik i okno o otwartej rundzie.
- [ ] Na 320 dp z tekstem 200% i otwartą klawiaturą karta przewija się do pola i nie widać czasownika. Sprawdzić też „Wpisuję”, a potem np. powtórzyć czasownik nad polem.
- [ ] Przy zakazach dopisać do podpowiedzi pod pytaniem, że formę wpisuje się razem z *no*. Dziś mówi o tym tylko opis kroku.
- [ ] Właściciel: potwierdzić, że poziomy regularne pomijają czasowniki z obocznością, np. *demostramos* (na razie decyzja koordynatora z 2026-12-26).
- [x] Kamienie 6 i 7 pytają zdaniami z paczki `zdania-03` (2026-12-26).
- [ ] Po zatwierdzeniu fali C dopisać poziomy na końcu `CourseCatalog`. Identyfikatory obecnych nie mogą się zmienić, bo są zapisane w bazie.

## Po quizach „Jakie słowo pasuje?”
- [x] Właściciel przyjął 80 zdań (2026-12-26).
- [x] Testy na emulatorze (2026-12-26): 92 z 92.
- [ ] Obejrzeć na 320 dp z tekstem 200% dół ekranu wyniku pod listą błędów.
- [ ] Na telefonie z TalkBackiem: zdanie z luką, odpowiedzi i objaśnienie.
- [ ] Nowe przewodniki, każdy od razu z quizem: *mi / mío* i *este / ese / aquel*, zwroty z *tener*, *que / quien / lo que / donde*, *conmigo* i *para mí*, liczby, godziny i daty.

## Po quizach dla ośmiu pozostałych przewodników
- [x] Właściciel przyjął 88 zdań (2026-12-28).
- [x] Testy na emulatorze (2026-12-29): 19 z 19.
- [ ] Zaraz po instalacji otwarty przewodnik był na emulatorze pusty przez co najmniej 48 s, bez informacji o ładowaniu, prawdopodobnie do końca zapisu biblioteki. Sprawdzić na telefonie i rozważyć napis o wczytywaniu.
- [ ] *Entre tú y yo* nie ma w żadnym przewodniku, a *conmigo*, *contigo*, *para mí* i *sin ti* są w innych niż „Zaimki osobowe i usted”, którego quiz o nie pyta. Rozważyć krótką sekcję o zaimkach po przyimku; zmiana przewodnika wymaga nowej zgody.

## Po grafikach w przewodnikach
- [x] Testy na emulatorze: `GrammarFlowTest` i `GrammarNavigationTest` (2026-12-26).
- [ ] Test na emulatorze: `GuideHubFlowTest`.
- [ ] Na telefonie z TalkBackiem: czy każda scenka jest czytana jako całość, a hiszpańskie słowa czyta głos hiszpański.
- [ ] Pomysły na kolejne grafiki, bez szkiców: rozkazy z zaimkami (klocki), stopniowanie (słupki), *tú* i *usted* (siatka), *subjuntivo* (drzewko wyboru).

## Po Sudoku czasowników
- [x] Testy na emulatorze (2026-12-26): trzy klasy Sudoku 19 z 19, a `LibraryRepositoryTest`, `ConfusionFlowTest` i `DominoFlowTest` 70 z 70.
- [ ] Na telefonie: wygoda przewijania siatki w bok, zwłaszcza 6 × 4, i TalkBack w siatce (kolejność komórek, stany, hiszpański głos).
- [ ] Rozważyć wariant 5-wierszowy dla `imp.aff` i `imp.neg`.
- [ ] Rozważyć siatki z 5–6 kolumnami.
- [ ] Rozważyć dołączenie pliku `verb_sudoku` do kopii prywatnej.
- [ ] Przy 320 dp i tekście 200% nagłówek ekranu łamie słowo „czasowników”. Dotyczy wspólnego `ScreenHeader`.

## Po krzyżówce (decyzja 351)
- [x] Testy na emulatorze: 212 z 212 (2026-12-29).
- [x] Emulator po poprawce widoku nad klawiaturą: 21 z 21 i obie wielkości ekranu z prawdziwą klawiaturą (2026-12-29).
- [ ] Właściciel, na telefonie: czy litery i numery w siatce są czytelne, a z otwartą klawiaturą widać aktywne hasło i pole.
- [ ] Właściciel, z TalkBackiem: lista haseł, zmiana wyniku po „Sprawdź planszę” i hiszpański głos bezokoliczników. Nieznanych liter nie powinno być słychać.
- [ ] Rozważyć dołączenie pliku `verb_crossword` do kopii prywatnej, razem z `verb_sudoku`.

## Po powtórkach FSRS-6
- [x] Symulator dwóch uczniów `StudySimulation.kt` ze stałymi z `powtorki.py` (2026-12-27).
- [x] Pełny zestaw testów na emulatorze (2026-12-27): 745 z 746, jeden pominięty z braku głosu es-ES.
- [ ] Właściciel, na telefonie: przed aktualizacją zrobić kopię prywatną. Po niej liczba kart i ocen ma być ta sama, a „Dzisiaj” ma od razu pokazać przeliczone terminy.
- [ ] Właściciel: odtworzyć starą kopię prywatną w wersji próbnej.
- [ ] Od około 1000 powtórek rozważyć dopasowanie wag do własnej historii.

## Po gramatyce dnia i dowodzie postępu
- [x] Podłączyć zaległe powtórki gramatyki (GR03) jako pierwszy wybór karty „2 minuty gramatyki”.

- [ ] Podłączyć zaległe powtórki gramatyki (GR03) jako pierwszy wybór karty „2 minuty gramatyki”.
- [ ] Na telefonie właściciela: czy liczby w „Co pamiętasz dłużej” zgadzają się z odczuciem i czy „Dzisiaj” nie jest za długie.
- [ ] Na telefonie z TalkBackiem: wiersz pod celem dnia, karta ćwiczenia i nazwa czasu w karcie postępu (hiszpański głos).

## Po ściądze w ćwiczeniach
- [x] Testy na emulatorze (2026-12-29): 267 z 267 w dziewięciu klasach.
- [ ] Rozważyć dostęp do ściągi w „Ćwicz” bez przewijania, gdy klawiatura jest otwarta.
- [ ] Na telefonie z TalkBackiem: fokus po otwarciu i zamknięciu ściągi oraz hiszpański głos w tabelach.
- [x] Za zgodą właściciela z 2026-12-29 dopisane w `docs/01-Wymagania.md`, przy trwałej fladze pomocy: „Pomocą jest też ściąga otwarta przed odpowiedzią. W zaliczeniu poziomu i w kamieniach ściągi nie ma”.
