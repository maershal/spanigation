# Inspiracja: wygląd, wyjaśnienia i opcje

Źródło: 7 zrzutów ekranu innej aplikacji do odmiany, przekazanych przez właściciela 2026-12-20.
Status: materiał poglądowy. Obowiązuje [specyfikacja](01-Wymagania.md); cztery przyjęte punkty są już do niej wpisane.

Bierzemy układ i pomysły. Teksty, ikony i grafiki tworzymy własne. Zrzutów nie ma w repozytorium.

## Co jest na zrzutach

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
| Książka jako jeden ekran z rozwijanymi osobami | Na próbę, ocena w etapie 07 | C „Książka” |
| Głośnik | Tak, systemowy syntezator i głos es-ES offline | C „Wymowa” |
| Wyłączanie czasownika lub formy z ćwiczeń | Tak | C „Zestawy i quizy”, D, E |

## Pominięte lub odłożone

Rekomendacje, których właściciel jeszcze nie rozstrzygał osobno. Do tego czasu obowiązuje specyfikacja.

| Pomysł | Problem | Rekomendacja |
|---|---|---|
| Plakietka „Regularna” przy formie | Dane opisują regularność całego czasownika. Z samych bloków nie da się jej bezpiecznie wyliczyć | Odłożyć; wymaga nowego pola w formacie paczki |
| Gwiazdki opanowania | Brak w specyfikacji | Zamiast nich krótki tekst z planu powtórek, np. „Następna powtórka: jutro” |
| Cel dzienny | C: „Bez odliczania, serii dni”. Na karcie jest już „Karta 1 z 10” | Pominąć |
| Podgląd poprzednich kart | Brak w specyfikacji | Odłożyć; jeśli powstanie, to tylko do czytania, bez zmiany oceny |
| Pasek na dole podczas ćwiczeń | C chowa go na czas rundy | Zostawić jak w C |
| „Zgłoś błąd” przy formie | Nie ma serwera ani odbiorcy zgłoszeń | Zastąpić własną poprawką w Bibliotece |

„Kup Pro” odpada: płatności są poza zakresem (rozdział A).

## Kiedy to zrobić

| Etap | Elementy |
|---|---|
| 06 · Ćwicz | Układ karty, plakietka czasu, przycisk książki razem z działającą książką |
| 07 · Książka | Tabela, rozwijane osoby, bloki, wyróżnienia, „O tym czasie”, głośnik także na karcie |
| 08–13 | Wszystkie czasy z zakładkami, wyłączanie z ćwiczeń |

Obecna talia ma 12 czasowników i tylko *pretérito indefinido*. „Zobacz wszystkie czasy” pokazujemy więc dopiero, gdy czasownik ma formy w co najmniej dwóch czasach.
