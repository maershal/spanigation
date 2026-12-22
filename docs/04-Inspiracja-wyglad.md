# Inspiracja: wygląd, wyjaśnienia i opcje

Status: materiał poglądowy. Obowiązuje [specyfikacja](01-Wymagania.md); przyjęte punkty są już do niej wpisane.

Bierzemy układ i pomysły. Teksty, ikony i grafiki tworzymy własne.

## Źródła

1. **Wcześniejsze źródło:** 7 zrzutów ekranu innej aplikacji do odmiany, przekazanych przez właściciela 2026-12-20. Tych siedmiu plików nie ma w repozytorium. Został ich opis w części „Co było na siedmiu zrzutach”.
2. **Wzorce właściciela Z01–Z05**, w repozytorium od 2026-12-21:
   - Z01 [karta ćwiczenia](Inspiration/01-practice-card.png)
   - Z02 [objaśnienia form](Inspiration/02-form-explanations.png)
   - Z03 [o czasie](Inspiration/03-about-tense.png)
   - Z04 [tabele odmiany](Inspiration/04-conjugation-tables.png)
   - Z05 [lista czasowników](Inspiration/05-verb-list.png)
3. **Spanigation:** zrzuty ze stanu na 2026-12-22, nagranie z 2026-12-21, sprzed zmian układu:
   - S01 [Dzisiaj](Screenshots/01-home.png)
   - S02 [pytanie](Screenshots/02-card.png)
   - S03 [odsłonięcie](Screenshots/03-answer.png)
   - S04 [książka](Screenshots/04-book.png)
   - S05 [wpisywanie](Screenshots/05-typing.png)
   - S06 [wynik wpisu](Screenshots/06-typed-result.png)
   - S07 [Biblioteka](Screenshots/07-library.png)
   - S08 [tabele czasów](Screenshots/08-verb-tenses.png)
   - nagranie V01–V12: [MP4](Screenshots/demo.mp4) i [GIF](Screenshots/demo.gif), ten sam przebieg w dwóch formatach

## Mapa Z → S i V → W → test

W1–W6 to decyzje właściciela z 2026-12-21, zapisane w [DECISIONS](../DECISIONS.md) 52–60. Kolumna „Test” wskazuje warunki w [rozdziale H](01-Wymagania.md), części „Warunki odbioru W1–W6”.

| Wzorzec | Spanigation | Nagranie | Decyzja | Rozdział 01 | Etap | Test |
|---|---|---|---|---|---|---|
| Z01 | S02, S03, S05, S06 | V02–V03 (4–8 s), V07–V12 (27–48 s) | W1 | B01, B03, C „Ćwicz” | poprawka 06 | H04 |
| Z01–Z05 (pasek) | S01 | V01 (0 s) | W2 | C „Mapa ekranów”, „Dzisiaj” | poprawka 06; pasek od drugiej sekcji | H04, H07 |
| Z02 | S04 | V04 (14 s), V06 (23 s) | W3 | B02, C „Książka”, D „Zapis” | poprawka 07 z migracją | H05 |
| Z03 | S04 (początek notki) | V05 (20 s) | W4 | B02, B03, C „Książka”, E „Książka” | poprawka 07 | H05 |
| Z04 | brak ekranu | brak | W5 | C „Biblioteka”, E „Rejestr” | 10–11 | H06, H07 |
| Z05; przełącznik z Z02 | S01 (tylko liczniki) | brak | W6 | C „Zestawy”, „Biblioteka”, D, G02 | 10–11 | H06, H07 |

### Co widać, a czego nie wiadomo

| Wzorzec | Widać na zdjęciu | Nie wynika ze zdjęcia | Uzgodniono |
|---|---|---|---|
| Z01 | Karta z instrukcją w środku, trzy ikony pod nią, „Cel dzienny 0 / 50” | Reakcja na dotyk, znaczenie zegara, sposób liczenia celu | Cała karta odsłania; cel i historia odłożone |
| Z02 | Jednocześnie rozwinięte *yo* i *nosotros*, bloki, pole „Włączona w ćwiczeniach” | Znaczenie gwiazdek i zasady plakietek nieregularności | Kilka osób naraz; bez gwiazdek i plakietek |
| Z03 | Opis, dwa pełne przykłady i fragment trzeciego, surowe `<code>` | Łączna liczba przykładów | Wszystkie przykłady z naszych danych, bez znaczników |
| Z04 | Trzy zakładki, dwa rozwinięte czasy, „?” przy każdym widocznym czasie | Skutek dotknięcia i gestów | Kilka czasów naraz; „?” tylko przy istniejącej notce |
| Z05 | Wyszukiwanie, filtry włączenia, ucięte „Sorto…”, przedziały do 1750 | Opcje sortowania, źródło kolejności | A–Z, filtry razem z wyłączeniami, bez zmyślonego rankingu |

### Przebieg nagrania

Odczytane z klatek obu formatów. Klatki nie dowodzą gestu, wybranej oceny, działania głosu, szybkości ani zapisu w bazie.

| V | Czas | Widać |
|---|---|---|
| V01 | 0 s | Dzisiaj, „Wznów · karta 3/10” |
| V02 | 4 s | *vivir · nosotros*, ocenione 2 |
| V03 | 8 s | *vivimos* odsłonięte, ocenione 2 |
| V04 | 14 s | Książka, rozwinięte *nosotros/as* |
| V05 | 20 s | „O czasie” do początku pierwszego przykładu |
| V06 | 23 s | Ta sama odsłonięta karta, nadal ocenione 2 |
| V07 | 27 s | *tener · vosotros*, ocenione 3 |
| V08 | 31 s | *tuvisteis* odsłonięte |
| V09 | 35 s | *trabajar · yo*, ocenione 4 |
| V10 | 40 s | Puste pole i klawiatura |
| V11 | 44 s | Wpis „comi”; pasek klawiatury podpowiada „comí” |
| V12 | 48 s | *trabajé*, „Do powtórki”, „Twoja odpowiedź: comi”, ocenione 5 |

## Co było na siedmiu zrzutach

Wcześniejszy opis z 2026-12-20. Domysły („zapewne”) i opisane gesty dotyczą tamtych zrzutów. Nie są dowodem dla Z01–Z05.

### 1. Karta ćwiczenia
- Polskie znaczenie mniejszym, szarym tekstem, pod nim duży, pogrubiony bezokolicznik. Oba poza kartą.
- Duża karta z mocno zaokrąglonymi rogami. Nazwa czasu w kolorowej plakietce na jej górnej krawędzi.
- W karcie tylko zaimek, linia na odpowiedź i „Stuknij, aby pokazać odpowiedź”.
- Pod kartą trzy równe przyciski z ikonami: zegar ze strzałką (zapewne poprzednie karty), książka, głośnik.
- Na górze cienki pasek „Cel dzienny 0 / 50”.

### 2. Książka otwarta z karty
Jeden przewijany ekran:
1. Bezokolicznik w nagłówku, obok głośnik. Niżej znaczenie i „Zobacz wszystkie czasy”.
2. Tabela sześciu osób dla czasu z karty. Nietypowe litery są wyróżnione kolorem, np. publi**qu**é.
3. Wiersz osoby z karty jest od razu rozwinięty. Zawiera plakietkę „Regularna”, gwiazdki (zapewne stopień opanowania), bloki `public − ar + aron`, regułę jednym zdaniem, pole „Włączona w ćwiczeniach” i głośnik. Inne osoby rozwija stuknięcie.
4. „O tym czasie”.
5. „Zgłoś błąd”.

### 3. Wyjaśnienie czasu
- Krótki akapit: co czas wyraża, typowe określenia i zastrzeżenie, że same nie wybierają czasu.
- „Łatwo pomylić z…” oraz reguła filmu w dwóch punktach: tło i akcja.
- Ostrzeżenie przed utożsamianiem z polskim aspektem.
- Trzy przykłady. Każdy ma zdanie z głośnikiem, tłumaczenie kursywą i jedno zdanie „dlaczego”.
- Najważniejsze słowa pogrubione, hiszpańskie wtrącenia kursywą.

### 4. Wszystkie czasy czasownika
- Zakładki: Oznajmujący, Łączący, Inne (formy nieosobowe i rozkazy).
- Przełącznik „Włączony w ćwiczeniach” dla całego czasownika.
- Czasy jako zwijane sekcje, przy większości znak „?” prowadzący do wyjaśnienia czasu.
- Stuknięcie formy odtwarza wymowę, przesunięcie w lewo usuwa ją z ćwiczeń.

## Zgodne ze specyfikacją — można brać od razu

| Element | Gdzie w specyfikacji |
|---|---|
| Duży bezokolicznik, znaczenie, czas, osoba, linia, odkrycie stuknięciem | B01, C „Ćwicz” |
| Plakietka czasu na krawędzi karty i więcej wolnego miejsca | C nie narzuca dokładnego układu; obok nazwy czasu musi zostać tryb, np. Indicativo |
| Bloki budowy z regułą jednym zdaniem | B02, dane w `builds` |
| Wyróżnienie zmienionych liter w tabeli | Bloki `replace`; kolor roli „Pomoc, zamiana” i dodatkowo pogrubienie, bo kolor nie może być jedyną informacją |
| Wyjaśnienie czasu, reguła filmu, przykłady z „dlaczego” | B02, dane w `notes` |
| Tabela wszystkich czasów czasownika | C „Biblioteka” |
| Ciemny motyw | C „Język wizualny” |

Przy przenoszeniu pilnujemy:
- Stuknięcie książki przed odkryciem nadal oznacza „Z pomocą książki”.
- Sekcję bez danych opisujemy „Brak formy” lub „Nie dotyczy”, nie samą kreską.
- *-ra* i *-se* to u nas dwie odpowiedzi jednej formy, nie dwa osobne czasy.
- Nazwy czasów bierzemy z rejestru w rozdziale E, bez dopisków typu *Pospretérito*.
- Na zrzutach widać surowy znacznik `<code>` w tekście. U nas notki są zwykłym tekstem, więc pogrubienia i kursywa wymagają ustalenia bezpiecznego zapisu.

## Przyjęte przez właściciela 2026-12-20

| Pomysł | Decyzja | Gdzie w specyfikacji |
|---|---|---|
| Wygląd | Układ ze zrzutów, kolory bez zmian | C „Ćwicz” |
| Książka jako jeden ekran z rozwijanymi osobami | Na próbę, ocena w etapie 07; od 2026-12-21 kilka osób naraz (W3) | C „Książka” |
| Głośnik | Tak, systemowy syntezator i głos es-ES offline | C „Wymowa” |
| Wyłączanie czasownika lub formy z ćwiczeń | Tak | C „Zestawy i quizy”, D, E |

## Pominięte lub odłożone

Rekomendacje, których właściciel nie rozstrzygał osobno, chyba że wiersz wskazuje decyzję W. Do tego czasu obowiązuje specyfikacja.

| Pomysł | Problem | Rekomendacja |
|---|---|---|
| Plakietka „Regularna” przy formie | Dane opisują regularność całego czasownika. Z samych bloków nie da się jej bezpiecznie wyliczyć | Odłożyć; wymaga nowego pola w formacie paczki |
| Gwiazdki opanowania | Brak w specyfikacji | Zamiast nich krótki tekst z planu powtórek, np. „Następna powtórka: jutro” |
| Cel dzienny | C: „Bez odliczania, serii dni”. Na karcie jest już „Karta 1 z 10” | W2: odłożony do osobnej decyzji; runda ma najwyżej 10 kart |
| Podgląd poprzednich kart | Brak w specyfikacji; znaczenie ikony zegara niepotwierdzone | W2: odłożony; jeśli powstanie, to tylko do czytania, bez zmiany oceny |
| Pasek na dole podczas ćwiczeń | C chowa go na czas rundy | W2: ukryty podczas rundy, jak w C |
| „Zgłoś błąd” przy formie | Nie ma serwera ani odbiorcy zgłoszeń | Zastąpić własną poprawką w Bibliotece |

„Kup Pro” odpada: płatności są poza zakresem (rozdział A).

## Kiedy to zrobić

| Etap | Elementy |
|---|---|
| 06 · Ćwicz | Układ karty, plakietka czasu, przycisk książki razem z działającą książką |
| 07 · Książka | Tabela, rozwijane osoby, bloki, wyróżnienia, „O tym czasie”, głośnik także na karcie |
| Poprawki 06–07 | W1, W3, W4 i zwinięte sekcje z W2 |
| 08–13 | Wszystkie czasy z zakładkami (W5), lista i wyłączanie z ćwiczeń (W6), dolny pasek (W2) |

Obecna talia ma 12 czasowników i tylko *pretérito indefinido*. „Zobacz wszystkie czasy” pokazujemy więc dopiero, gdy czasownik ma formy w co najmniej dwóch czasach.
