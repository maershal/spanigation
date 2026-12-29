# Plan etapów

Zakres i warunki odbioru: [specyfikacja, rozdziały A i H](docs/01-Wymagania.md).

| Kamień | Etap | Status |
|---|---|---|
| M0 | 00 · Audyt środowiska | Ukończony |
| M0 | 01 · Natywny szkielet | Ukończony |
| M1 | 02 · Kontrakt treści | Ukończony |
| M1 | 03 · Baza Room | Ukończony |
| M1 | 04 · Ocena i terminy | Ukończony |
| M1 | 05 · Plan rundy | Ukończony |
| M1 | 06 · Ćwicz | Ukończony |
| M1 | 07 · Książka i wymowa | Ukończony |
| M2 | 08–13 · Import, quizy, biblioteka, postępy, kopie, wydanie | Brak promptów |
| M3 | 14 · Rozbudowa słownika | Przygotowanie w toku, patrz „Przygotowanie treści” |
| M4 | 15 · Opcjonalny agent | Brak promptu |

## Kolejność najbliższych zadań

Numery etapów się nie zmieniają. W1–W6 to uzgodnione wymagania ([decyzje](DECISIONS.md) 52–60). Stan kodu: [PROGRESS](PROGRESS.md).

1. **Zrobione przed odbiorem M1:** poprawki W1, W3, W4 i zwinięte sekcje z W2 są w kodzie. Ochrona szkicu (02a), aktualne terminy i bezpieczna zmiana motywu (02b), karta wypełniająca ekran (03), kontrola poleceń książki (04), odstępy i testy notki (05a) oraz odsłuch odporny na awarie silnika mowy (05b) też.
2. **Odbiór M1:** przyjęty 2026-12-22 ([decyzja](DECISIONS.md) 78). Próba na telefonie i ocena układu książki zostały do zrobienia, patrz [TODO](TODO.md).
3. **Import** (etap 08). Gotowe są: limit odpowiedzi zgodny z paczką (07b, [decyzja](DECISIONS.md) 79), porównanie paczki z biblioteką bez zapisu (07a, decyzje 80–83) ekran importu z trwałym szkicem (07c, decyzje 84–87), zatwierdzanie szkicu (08a, decyzje 88–93), cofanie ostatniej zmiany (08b, decyzje 94–98) oraz zgoda językowa związana z wydaniem talii i propozycja nowszej talii (08c, decyzje 99–100). Następny krok wybiera właściciel.
4. **Lista czasowników i tabele czasów** (W6 bez wyłączeń, W5). Gotowy jest odczyt wyszukiwarki (09a, [decyzje](DECISIONS.md) 101–103). Ekran listy i dolny pasek (09b, decyzje 104–107) są gotowe i przyjęte przez właściciela 2026-12-22. Ekran hasła z tabelami czasów (W5, etap 10, decyzje 108–112) jest gotowy, układ przyjęty przez właściciela 2026-12-22. Zagęszczenie tabel i wspólne elementy interfejsu ([decyzja](DECISIONS.md) 133) są w kodzie i czekają na odbiór właściciela. Karta „Przykłady” ze zdaniami z biblioteki (decyzja 148) jest gotowa; dodawanie własnych przykładów jeszcze nie.
5. **Wyłączenia z ćwiczeń** (reszta W6). Gotowe są zapis w bazie, migracja 2 → 3 i dobór nowych rund (11a, [decyzje](DECISIONS.md) 113–115). Przełączniki, liczniki x/y i filtry listy (11b, decyzje 175–178) są w kodzie i czekają na odbiór właściciela.
6. **Zmień zestaw.** Pierwsza wersja z czasami, osobami i częstością ([decyzje](DECISIONS.md) 137–139) jest w kodzie i czeka na odbiór właściciela. Regularność, zwrotność, końcówki, zaimki i ulubione doszły w P05. Poziomy i zapisane zestawy zostają na później.
7. **Rozkład form i kolejność listy.** Działanie ze znaczkiem typu zmiany, podobne formy i lista według częstości ([decyzje](DECISIONS.md) 140–143) są na telefonie właściciela i czekają na jego odbiór. Wszystkie 430 zatwierdzonych czasowników jest wbudowanych w aplikację.
8. **Wygoda rundy** (P02). Cofanie oceny, podpowiedzi, zasada akcentu, ukryte znaczenie, tempo wymowy i długość rundy ([decyzje](DECISIONS.md) 149–156) są w kodzie i czekają na odbiór właściciela.
9. **Wydajność przed P02–P10.** Lżejsze liczenie, pamięć stron książki i propozycje brakujących paczek ([decyzje](DECISIONS.md) 157–161) są w kodzie.
10. **Nowe sposoby odpowiadania** (P03). Wybór z opcji, karty ze słuchu i skróty klawiaturowe ([decyzje](DECISIONS.md) 162–167) są w kodzie i czekają na odbiór właściciela.
11. **Quizy** (etap 09, P04). Sekcja „Quizy” ze zdaniami z luką, filtrami i ukrywaniem wskazówek ([decyzje](DECISIONS.md) 168–171) jest w kodzie i czeka na odbiór właściciela.
12. **Filtry, wyłączenia i ulubione** (P05 z 11b, [decyzje](DECISIONS.md) 172–178). W kodzie, czekają na odbiór właściciela.
13. **Wyszukiwanie i biblioteka** (P06). Szukanie w środku słów, kolejność trafień, siatka, „Przejdź do…”, odznaki i szybki odsłuch ([decyzje](DECISIONS.md) 179–184) są w kodzie. 88 brakujących objaśnień jest w `content/` i w aplikacji (decyzja 237). Opis „Nie dotyczy” przy rozkazach 58 czasowników też (decyzja 257).
14. **Postępy** (P07). Cel dzienny, seria dni, mapa aktywności, skuteczność, trudne formy i kroki powtórek ([decyzje](DECISIONS.md) 186–192) są w kodzie i czekają na odbiór właściciela.
15. **Przewodniki po czasach** (P09). Tabele końcówek, grupy nieregularne i zdania z *hablar* dla 20 czasów, czasy zaawansowane i formy nieosobowe w „Zmień zestaw” ([decyzje](DECISIONS.md) 193–199) są w kodzie i czekają na odbiór właściciela.
16. **Przewodniki gramatyczne** (P10). Pięć tematów z tabelami, pułapkami, linkami do czasowników i czasów oraz quizem ([decyzje](DECISIONS.md) 200–205) jest w kodzie, a treść przyjął właściciel. Quizy kontrastowe nie zdradzają odpowiedzi (decyzja 261).
17. **Przykłady zdań** (E01). Pole `examples` w paczce, import samych przykładów, lista przy czasowniku i zdanie na karcie po odpowiedzi ([decyzje](DECISIONS.md) 206–216) są w kodzie i czekają na odbiór właściciela. Narzędzie do tworzenia treści (E02, decyzje 217–219) jest gotowe, a 2338 zdań dla 400 czasowników jest w paczkach `przyklady-*` (decyzje 258 i 259). Od 2026-12-26 biblioteka ma 550 czasowników i 6507 zdań (decyzje 320 i 321).
18. **Nowy wygląd** (U01). Kolory i kroje „Kobalt i szafran”, „Ustawienia”, wyjaśnienie na karcie, runda z jednego czasownika i mapa opanowania ([decyzje](DECISIONS.md) 220–227) są w kodzie i czekają na odbiór właściciela.
19. **Macierz pomyłek** (C03). Zapis formy podanej zamiast właściwej, ekran pomyłek w „Postępach” i Runda snajperska ([decyzje](DECISIONS.md) 228–236) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
20. **Odpowiadanie głosem.** Sposób „Mówię” z rozpoznawaniem mowy tylko na telefonie ([decyzje](DECISIONS.md) 247–255 i 260) jest w kodzie, po testach na emulatorze i próbie właściciela na jego telefonie (2026-12-24).
21. **Przypomnienia o nauce** (N01). Jedno powiadomienie dziennie o wybranej porze ([decyzje](DECISIONS.md) 238–243) jest w kodzie, po testach na emulatorze, i czeka na odbiór właściciela.
22. **Wygoda karty i akcent na samogłosce.** Sposób odpowiadania w nagłówku, stałe miejsce przycisków i akcent stawiany w wpisanym słowie ([decyzja](DECISIONS.md) 262) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
23. **Znaki czasów i Mapa czasów.** Znak dla każdej z 20 kategorii, mapa w Przewodniku i siatka osób 2×3 ([decyzja](DECISIONS.md) 263) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
24. **Siatka pomyłek, mur celu i koniec rundy.** Czasy w siatce „pytanie × wpis”, znaki czasów w murze i nowe podsumowanie ([decyzja](DECISIONS.md) 264) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
25. **Dodatkowe ćwiczenia.** Karta „Ćwiczenia” w „Quizach” i pierwsze z nich, „Sojusznik czy zdrajca?” ([decyzje](DECISIONS.md) 290 i 291), są w kodzie. Treść 40 kart przyjął właściciel.
26. **Domino.** Zmiana osoby w całym zdaniu ([decyzja](DECISIONS.md) 292) jest w kodzie, po testach na emulatorze. Treść 25 wzorów zdań przyjął właściciel.
27. **Suwak czasu.** Blok `timeline` w przewodniku „Indefinido vs imperfecto” z trybami „Odkrywaj” i „Ćwicz” ([decyzja](DECISIONS.md) 293) jest w kodzie, po testach na emulatorze. Treść 10 scen przyjął właściciel.
28. **Poradnik.** Piąta zakładka z wyszukiwarką tematów i czasów, kartą „Koniugacje i czasy”, kafelkami przewodników i oznaczaniem przeczytanych ([decyzje](DECISIONS.md) 294–296) jest w kodzie, przeszedł testy na emulatorze i czeka na odbiór właściciela.
29. **Przewodniki gramatyczne, fala 1.** Dziesięć tematów spoza samej odmiany: rzeczowniki, zaimki osobowe, przymiotniki, pytania i przeczenia, przyimki, wymowa i akcent, *gustar*, *lo/la/le*, *hace/desde/llevar* i fałszywi przyjaciele ([decyzja](DECISIONS.md) 299). Przeszły `spanish-checker`, a treść przyjął właściciel.
30. **Przewodniki gramatyczne, fala 2.** Pięć tematów: *saber* i *conocer*, znaczenia *se*, zdania z *si*, czasowniki z przyimkami oraz *muy* i *mucho* ([decyzja](DECISIONS.md) 300). Przeszły `spanish-checker`, a treść przyjął właściciel.
31. **Kopia prywatna.** Eksport do jednego pliku ze sprawdzeniem ([decyzje](DECISIONS.md) 301 i 302) jest w kodzie, po testach na emulatorze. Odtwarzanie całości z podglądem ([decyzje](DECISIONS.md) 303–306) jest w kodzie, po testach na emulatorze, i czeka na odbiór właściciela.
32. **Nawigacja w Poradniku.** Postęp czytania, filtr nieprzeczytanych, szukanie w ramkach i tabelach, przyciski sekcji i „Dalej w dziale” ([decyzja](DECISIONS.md) 310) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
33. **Poradnik i ćwiczenia.** Linki do przewodników po odsłonięciu rozwiązania i karta „Poćwicz w ćwiczeniach” w przewodniku ([decyzja](DECISIONS.md) 311) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
34. **Szlify UX i podgląd dnia na mapie aktywności.** Przypięte osoby w tabeli końcówek, zwarty dolny pasek, przewijanie w Suwaku czasu i Domino, nazwa czasu przy polu „Wpisuję” i brakujące znaki czasów ([decyzja](DECISIONS.md) 312) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
35. **Wyjaśnianie błędów.** Porównanie liter, przyczyna błędu, „Krok po kroku” i „Powiedziałem dobrze” ([decyzja](DECISIONS.md) 313) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
36. **Postępy i „Mądre powtórki”.** Trzy wskaźniki, orientacyjny pasek A1–C2, sortowanie czasów z rundą po stuknięciu oraz ekran „Mądre powtórki” ([decyzja](DECISIONS.md) 314) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
37. **Runda „W zdaniu”.** Zdania z luką i ukrytym czasem, z objaśnieniem, skąd go poznać ([decyzja](DECISIONS.md) 318). Jest w kodzie, po testach na emulatorze, a paczkę przyjął właściciel. Czeka na jego odbiór.
38. **Kreator i zapisane zestawy.** Dwa kroki „Zmień zestaw”, wybór wielu czasowników i typu zmiany, zapisane zestawy i własne listy ([decyzje](DECISIONS.md) 315–317) są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
39. **Ścieżka nauki.** 46 poziomów i 9 kamieni milowych bez kłódek, z osobną rundą i postępem w bazie ([decyzja](DECISIONS.md) 319), są w kodzie, po testach na emulatorze, i czekają na odbiór właściciela.
40. **Grafiki w przewodnikach.** Jedenaście schematów i rysunków ([decyzja](DECISIONS.md) 340) wybranych przez właściciela ze szkiców jest w kodzie. Po testach na emulatorze czekają na odbiór właściciela.
41. **Sudoku czasowników.** Dzienna i dowolna łamigłówka z ukrytymi osobami, czasownikami i czasami ([decyzja](DECISIONS.md) 341) jest w kodzie, po testach na emulatorze, i czeka na odbiór właściciela.
42. **„Dodaj wszystkie” w imporcie.** Wszystkie brakujące paczki z aplikacji po jednym potwierdzeniu ([decyzja](DECISIONS.md) 343). W kodzie, po testach na emulatorze, czeka na odbiór właściciela.
43. **Powtórki według FSRS-6.** Odstęp liczony dla każdej karty z jej historii, z jednorazowym przeliczeniem terminów i starych kopii ([decyzje](DECISIONS.md) 344–345). W kodzie, z symulatorem dwóch uczniów, po testach na emulatorze. Czeka na odbiór właściciela.
44. **Dobór nowych form według przydatności.** Wolne miejsca w „Ćwicz” zajmują częste czasowniki w mało ćwiczonych wzorcach ([decyzja](DECISIONS.md) 346). W kodzie, po testach i pomiarze na emulatorze. Czeka na odbiór właściciela.
45. **Dzienny limit nowych form.** Do 10 nowych form dziennie, z wyborem w opcjach ćwiczeń ([decyzja](DECISIONS.md) 347). W kodzie, po testach na emulatorze. Czeka na odbiór właściciela.
46. **Runda na czas i rytm kart.** Rundy na 3, 5 i 10 minut dobrane do tempa, łatwe karty na początku i na końcu ([decyzje](DECISIONS.md) 348–349). W kodzie, po testach na emulatorze. Czeka na odbiór właściciela.
47. **Gramatyka dnia i dowód postępu.** Karta „2 minuty gramatyki” na „Dzisiaj” i karta „Co pamiętasz dłużej” w „Postępach” ([decyzje](DECISIONS.md) 350 i 353). W kodzie, czeka na odbiór właściciela.
48. **Krzyżówka.** Dzienna i dowolna plansza 9×9 z form czasowników ([decyzja](DECISIONS.md) 351). W kodzie, po testach na emulatorze. Czeka na odbiór właściciela.
49. **Powtórki gramatyki (GR03).** „Jakie słowo pasuje?” z kolejką FSRS i wpisywaniem, „Powtórz gramatykę” i „Opanowane” w Poradniku ([decyzja](DECISIONS.md) 354). W kodzie, po testach na emulatorze. Czeka na odbiór właściciela. Inne poprawne odpowiedzi do wpisywania ([decyzja](DECISIONS.md) 361) mają treść przyjętą przez właściciela.
50. **Ściąga w ćwiczeniach.** Tabele czasów i przewodników w każdym ćwiczeniu, bez zaliczeń; przed odpowiedzią jako pomoc ([decyzja](DECISIONS.md) 355). W kodzie, po testach na emulatorze. Czeka na odbiór właściciela.
51. **Spokojniejsze „Dzisiaj” i efekty po odpowiedzi.** Długość rundy nad „Ćwicz”, mniej skrótów, płytki wpadające po kolei, wibracja i siłacz po rundzie ([decyzje](DECISIONS.md) 356–357). W kodzie, po testach na emulatorze. Czeka na odbiór właściciela.
52. **Historia na Ścieżce nauki.** Odcinki 1 „Niebieski klucz z Segowii”, 2 „Wiatraki z Consuegry”, 3 „Latarniczka z A Coruñi”, 4 „Nowe zdanie w Granadzie”, 5 „Zgubiona mapa w Cuence”, 6 „Sekret Salamanki” i 7 „List z Girony” przy kamieniach 1–7, z obrazkami, lukami i pytaniami ([decyzja](DECISIONS.md) 360), są w kodzie. Czekają na odbiór właściciela. Odcinki 8–9 powstaną po kolei, każdy z osobną zgodą ([plan](drafts/historia/plan.md)).

## Przygotowanie treści

Osobny tor, niezależny od ekranów. Zasady: [decyzje](DECISIONS.md) 116–128 i rozdział F [specyfikacji](docs/01-Wymagania.md).

| Krok | Zakres | Status |
|---|---|---|
| CF-0 | Zapis decyzji | Ukończony |
| CF-1 | Silnik odmiany i zestaw 25 czasowników | Ukończony |
| Partia 1 | 25 czasowników w czterech czasach, paczka na czas | Gotowa, czeka na zatwierdzenie właściciela |
| CF-2 | Polecenie `compare`, rejestr źródeł, kontrola plików (R02–R04) | Ukończony dla Wikisłownika; Wikidata i Verbecc czekają na zapis wersji |
| Partia 2 | 10 kolejnych czasowników, trzy notki „O czasie” i 8 zdań (R05–R08) | Gotowa, czeka na zatwierdzenie właściciela |
| R10 | Plan bez zapisu i wersjonowane szkice | Ukończony |
| CF-3 | Ranking 100 czasowników | Ukończony; ranking na podstawie COR92 i ParlaMint-ES |
| Partia 3 | 70 czasowników z pozycjami, razem 105 | Zatwierdzona na telefonie właściciela |
| Partia 4 | 295 czasowników do A2 i wczesnego B1, futuro i rozkazy, razem 400 | Zatwierdzona na telefonie właściciela |
| P09 | 14 brakujących czasów dla 400 czasowników, paczka na czas, z notkami | Fala A (4 czasy) w aplikacji, decyzja 256; fala B (6 paczek) w aplikacji także dla 401–550, decyzja 322; fala C jako szkice w `drafts/` |
| P10 | Pięć przewodników gramatycznych i paczka 25 zdań do nich | Przyjęte przez właściciela i wbudowane w aplikację |
| Quizy słów | 80 zdań z luką do siedmiu przewodników spoza odmiany | Przyjęte przez właściciela i wbudowane w aplikację |
| Quizy słów 2 | 88 zdań z luką do pozostałych ośmiu przewodników | Przyjęte przez właściciela i wbudowane w aplikację |
| CF-4 | Znaczenia, zdania i notki dla 100 czasowników | Znaczenia i cztery notki gotowe; 75 zdań dla 25 najczęstszych czasowników zatwierdzone i wbudowane; zostają zdania dla miejsc 26–100 |
| CF-5 | Pomiary i projekt formatu v2 przed progiem 500 | Po CF-4 |
| R09 | Skalowanie do 500, 1000 i 2000 | Częściowo: 400 na życzenie właściciela. Dalej wstrzymane do czasu kopii prywatnej (etap 12) |
