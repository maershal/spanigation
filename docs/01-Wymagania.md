# Trener hiszpańskiego na Androida

**Specyfikacja wykonawcza 1.0 · PL → es-ES · prywatna aplikacja dla jednej osoby**
Status: projekt do wdrożenia, nie gotowa aplikacja. Dokument zastępuje wcześniejszy szkic 0.3. Wersja formatu treści jest niezależna: `schemaVersion: 1`.

> **Najważniejsza decyzja:** zadaniem jest przywołanie z pamięci **jednej formy**, nie przejście po tabeli. W nowej serii: *conseguir · él* → *comer · vosotros* → *hacer · tú*. Tabela sześciu osób żyje w książce. Zdania z lukami są odrębnym quizem. Do treningu nie potrzeba klawiatury ani połączenia z AI.

**Jak czytać dokument.** Inwestuj najpierw w codzienny trening. Zobacz [prototyp](demo.html), potem rozdziały A-C. D i E opisują reguły, których implementacja nie może domyślać się z wyglądu. F prowadzi od próbek do słownika. G i H służą wdrożeniu i odbiorowi.

| Część | Pytanie, na które odpowiada |
|---|---|
| A · Zakres i decyzje | Co ma działać i kiedy uznać etap za skończony? |
| B · Nauka | Co widzę na karcie, jak się uczę i jak dobierany jest poziom? |
| C · Wygląd | Jak rozmieścić elementy na małym ekranie i obsłużyć wszystkie stany? |
| D · Powtórki | Kiedy i dlaczego konkretna forma wróci? |
| E · Dane | Co przyjmuje importer, jak działają wersje i jak nie stracić postępów? |
| F · Słownik | Skąd biorą się czasowniki, odmiany, tłumaczenia i przykłady? |
| G · Implementacja | Gdzie trzymać stan, jak przywrócić kopię i co z przyszłą wtyczką? |
| H · Odbiór | Co sprawdzić przed korzystaniem na co dzień? |

## A · Zakres i decyzje

### Uzgodnione z użytkownikiem

- **A01.** Osobna aplikacja na Androida, hiszpański z Hiszpanii, polskie znaczenia i wyjaśnienia. Uwzględnia *tú, vosotros/as, usted, ustedes*. Przyjąć polski interfejs. Bez wymuszania wariantów z *vos*.
- **A02.** Domyślny tryb **Ćwicz**: mówię w myślach → odsłaniam → 👍 Umiem lub 👎 Powtórz → automatycznie następna karta. W opcjach **Wpisuję**. Domyślnie wymieszane czasowniki i osoby. Książka dostępna bez przerywania sesji.
- **A03.** Uczę się też, *dlaczego* forma tak wygląda i *kiedy* jej używać. Osobne quizy w kontekście, ze szczególnym naciskiem na uzupełnianie luk i polskie objaśnienia.
- **A04.** Krótka diagnoza na początek, pełna ręczna kontrola trudności, stopniowo 2 000 częstych czasowników oraz około 20 kategorii gramatycznych. To cele biblioteki, nie warunek instalacji pilota.
- **A05.** Sam dodaję treści od różnych agentów przez skopiowanie polecenia i import danych. Docelowo agent będzie mógł zostawić paczkę w kolejce do sprawdzenia. Żaden konkretny model ani abonament nie jest niezbędny.

### Przyjęte decyzje projektowe, możliwe do zmiany

Natywny projekt w **prywatnym repozytorium poza Google3**. Kotlin, Jetpack Compose z Material 3, lokalna baza Room, brak serwera, logowania, reklam i telemetrii. Aplikacja nie prosi o internet ani o pełny dostęp do plików. O mikrofon prosi dopiero przy pierwszej odpowiedzi w sposobie „Mówię”. Minimalny Android 8.0 (API 26) to propozycja do potwierdzenia na urządzeniu przed napisaniem kodu. Wybrany czas i poziom zapamiętujemy. Seria domyślnie liczy 10 pytań, a tempo i progi powtórek są parametrami do dostrojenia, nie gwarancją skuteczności nauki.

| Kamień milowy | Do czego nadaje się wynik | Warunek przejścia |
|---|---|---|
| **M0 · etap 00-01** | Pusty projekt uruchamia się na telefonie lub emulatorze. | Działa kompilacja, znane są wersje, wiadomo jak uruchomić testy. |
| **M1 · 02-07** | Pierwsza używalna talia: 12 haseł, 72 formy, jeden czas, obie odpowiedzi, książka, wznawianie i powtórki. | Od uruchomienia do wyniku bez sieci. Dane po ponownym otwarciu nie znikają. |
| **M2 · 08-13** | Wersja codzienna: biblioteka, import, quizy, diagnoza, filtry, postępy, kopia i aktualizacje. Cel treści: 100 haseł × 4 kategorie startowe, nie 100 losowych czasowników pod nazwą „top 100". | Odbiór funkcji i treści oddzielnie. Bez zweryfikowanego rankingu lub pokrycia publikujemy tylko oznaczoną wersję próbną z rzeczywistymi licznikami. |
| **M3 · 14** | Rozbudowa partiami do 500, 1 000 i 2 000 haseł oraz 20 kategorii. | Dla każdej partii źródła, metryki pokrycia, raport rozbieżności i test cofnięcia. |
| **M4 · 15, opcjonalnie** | Połączenie z wybranym agentem. | Zgoda, możliwość odłączenia, tylko szkice, wciąż działający import ręczny. |

**Poza pierwszą wersją:** ocena jakości wymowy, swobodne tłumaczenie całych wypowiedzi przez model, społeczność, płatności, synchronizacja wielu urządzeń, automatyczna publikacja odpowiedzi AI i sklep Play. Nie tworzyć nieaktywnych przycisków do tych funkcji.

## B · Projekt nauki

### B01. Co użytkownik przećwiczy w pięć minut

1. Na ekranie **Dzisiaj** widzi „Ćwicz" lub „Wznów · karta 4/10". Wybrany zestaw jest jawny, np. „Indefinido · wszystkie osoby · 10 kart". Nie musi codziennie konfigurować treningu.
2. Widzi **conseguir** — *zdobyć, uzyskać*; **Indicativo · Pretérito perfecto simple (indefinido)** i **él**. Nie podpowiadamy formy, długości słowa ani pierwszej litery. Użytkownik mówi ją w myślach lub na głos. Niczego nie nagrywamy.
3. Stuknięcie karty z napisem „Stuknij, aby pokazać odpowiedź" odsłania **él consiguió**. Nie ocenia. Użytkownik porównuje i jednym stuknięciem zaznacza wynik. Kolejne pytanie, np. **comer · vosotros**, nie ujawnia odpowiedzi, dopóki nie zostanie osobno odsłonięte.
4. W „Wpisuję" wpisuje bez zaimka osobowego: `comisteis`, nie `vosotros comisteis`. „Sprawdź" lub Enter zapisuje **jedną** ocenę. „Nie wiem" również kończy próbę. „Dalej" wyłącznie przesuwa kartę. Podwójne stuknięcie, obrót, zmiana trybu i przywrócenie po ubiciu procesu nie mogą naliczyć wyniku ponownie.
5. Po sesji widzi, które pary ma powtórzyć, nie tylko procent. Po błędzie w *hacer · tú* wraca właśnie *hacer · tú*; nową rundę losuje się niezależnie. Filtry i sposób odpowiadania pozostają.

**Pełna osoba a zaimek na ekranie.** *Él, ella, usted* to osobne widoczne wskazówki do tej samej formy 3sg. Odpowiednio *ellos, ellas, ustedes* → 3pl. Zapisz dokładne brzmienie wskazówki do powtórki, ale nie zakładaj trzech terminów na tę samą odmianę. W *imperativo* tylko rzeczywiści adresaci, np. *usted*, nie *él*; zakaz zawiera `no`. Dla form nieosobowych bez sztucznego „yo".

### B02. Książka jako wyjaśnienie, nie dodatkowy test

Wejście zaczyna od wskazanej osoby. Na górze pełna forma, pod nią segmenty i krótkie objaśnienie zmiany. Pozostałe osoby można porównywać, także kilka naraz, bez zmiany bieżącego pytania. Otworzenie rozwiązania przed odpowiedzią jest pomocą. Po odsłonięciu to już analiza odpowiedzi. Wróć do tego samego tekstu, pozycji i stanu oceny. Podczas wpisywania nie kasuj szkicu.

| Osoba | Układ bloków dla *conseguir* w *indefinido* | Odpowiedź |
|---|---|---|
| yo | cons · e · gu · ~~ir~~ + **í** | conseguí |
| tú | cons · e · gu · ~~ir~~ + **iste** | conseguiste |
| él / ella / usted | cons · **e → i** · gu · ~~ir~~ + **ió** | consiguió |
| nosotros/as | cons · e · gu · ~~ir~~ + **imos** | conseguimos |
| vosotros/as | cons · e · gu · ~~ir~~ + **isteis** | conseguisteis |
| ellos / ellas / ustedes | cons · **e → i** · gu · ~~ir~~ + **ieron** | consiguieron |

Dla *él*: „W tym czasie *conseguir* zmienia **e** na **i** tylko w trzeciej osobie obu liczb. Odrzuć *-ir*, do *consigu-* dodaj *-ió*". Dla *vosotros*: „Tutaj **e** zostaje. Do *consegu-* dodaj *-isteis*". Przy *hiciste/hizo* wyjaśnij nieregularny temat. Dla *habéis vuelto* pokaż formę *haber* i nieregularny imiesłów, dla *levántate/no te levantes* miejsce zaimka i akcent. Nie wymyślaj pozornej regularności dla *fui*. Bez sprawdzonych bloków pokaż pełną odpowiedź oraz uczciwy brak analizy.

**Notka dla czasu, niezależna od czasownika.** *Pretérito indefinido* przedstawia zdarzenie jako zamkniętą całość, od pojedynczego faktu po kilkuletni okres. Określenia *ayer, anoche, el año pasado, a las ocho* sugerują ramy, ale same nie wybierają czasu. Reguła filmu: *imperfecto* buduje tło (co trwało lub zwykle się działo?), *indefinido* przesuwa akcję (co się wydarzyło?). Nie utożsamiaj mechanicznie hiszpańskiego czasu z polskim aspektem. Nawet kilka lat można ująć jako całość.

| Przykład | Tłumaczenie | Dlaczego |
|---|---|---|
| Ayer **comí** pizza. | Wczoraj jadłem pizzę. | Jeden posiłek oglądany jako całość. |
| Javier **llegó** a las ocho. | Javier przyjechał o ósmej. | Konkretny moment dotarcia na miejsce. |
| A las ocho **comía** pizza cuando **llegó** Javier. | O ósmej jadłem pizzę, kiedy przyjechał Javier. | Jedzenie to tło, przyjazd to wydarzenie. |
| **Viví** tres años en Madrid. | Mieszkałem trzy lata w Madrycie. | Długi okres też można ująć jako zakończony rozdział. |

### B03. Ocena wpisów i quizów

- Zachowaj oryginalną próbę do pokazania. Gdy po normalizacji różni się od pokazanego wzorca, pokaż oba, także przy innym poprawnym wariancie. Identycznego wpisu nie powtarzaj. Do porównania: Unicode NFC, małe litery zgodnie z hiszpańską pisownią, usunięcie skrajnych spacji, scalenie wewnętrznych odstępów. Nie usuwaj automatycznie zaimków, znaków interpunkcyjnych ani słów. Sam pusty tekst nie ocenia. Podpowiedzi systemowej klawiatury wyłącz w miarę możliwości.
- Najpierw sprawdź **wszystkie** zatwierdzone odpowiedzi. Jeśli brak trafienia, sprawdź, czy wpis jest inną znaną formą tego hasła, np. *hablo* zamiast *habló*. Wtedy pokaż różnicę osoby lub czasu i sklasyfikuj jako pomyłkę formy. Polskie znaczenie konkretnej formy podawaj tylko z zatwierdzonych danych; paczka v1 ich nie zawiera. Dopiero potem rozpoznawaj błąd akcentu przez porównanie bez kreski nad samogłoską. Nie zrównuj `ñ/n` ani `ü/u`. Np. `consiguio` → wskaż brak akcentu; `conseguió` → wskaż zmianę tematu; `habéis vuelto` w jednej luce jest poprawne. Nie oceniaj synchronicznie przez usługę AI.
- Quiz sprawdza **lukę**, nie całe tłumaczenie. Prosty wariant ujawnia bezokolicznik, czas i osobę; trudniejszy ukrywa wyłącznie wskazówki zatwierdzone podczas redakcji. Jeśli kilka czasów jest sensownych, podaj czas lub zaakceptuj właściwe warianty. *¿Vosotros ya ___ de la excursión?* nie może być swobodnym testem jednego czasu bez wskazówki. Po ocenie daj zdanie, naturalny polski przekład i wyjaśnienie. Zgłoszenie niejasności wyłącza zadanie; oznacz kwestionowaną próbę jako niewliczaną i odtwórz stan z historii, zamiast kasować zdarzenie.
- Później: *ser/estar*, *por/para*, zaimki i wybór trybu. Nie koduj przyimka jako czasownika. Dla pytań niezwiązanych z formą przygotuj oddzielny typ ćwiczenia i migrację formatu w kolejnym wydaniu.

### B04. Test wstępny i kontrola trudności

**Proponowany punkt startowy**, nie egzamin CEFR: 12 wcześniej sprawdzonych pytań, po 3 w każdej grupie. A: regularne *presente*; B: częste nieregularne i zaimkowe; C: *indefinido/imperfecto*; D: *perfecto compuesto* oraz kontrast w kontekście. Co najmniej jedno *vosotros* i jedno *usted/ustedes*. Diagnoza jest opcjonalna, daje się przerwać i powtórzyć, nie zmienia terminów nauki ani statystyk regularnych sesji. Jeśli brakuje zatwierdzonych pozycji (np. M1), nie udawaj pełnego testu: pokaż zestaw próbny i ręczny wybór.

Wynik w każdej grupie: 0–1/3 bez pomocy → zaproponuj podstawy, 2/3 → utrwalaj, 3/3 → dodaj trudniejsze przykłady. Wskaż pierwszą słabszą grupę, a przy remisie prostszą. Przy 3/3 we wszystkich zaproponuj cztery czasy mieszane. Pokaż konkretne ustawienia przed zastosowaniem. Odrzucenie nie wraca automatycznie po każdym starcie. Po dwóch porównywalnych sesjach po 10 pytań z co najmniej 9 trafieniami bez pomocy zaproponuj **jedną** zmianę. Nie ukrywaj kategorii w kartach odmiany. Duża pula haseł, trudny czas i brak wskazówek to trzy niezależne decyzje.

**Dane startowe.** Talia 12 × 6 służy do uruchomienia i testowania, a nie do ustalania częstości. [Madryt](madryt-demo.json) jest osobną paczką quizową. Wspólne zasoby mają te same ID; wynik łączenia opisano w H. Przykładowe treści to materiał do sprawdzenia językowego, nie korpus źródłowy.

## C · Wygląd i obsługa aplikacji

Na ekranie telefonu najwięcej miejsca zajmuje pytanie. Polskie znaczenie i hiszpańskie słowo stoją nad kartą, a kategoria i osoba na niej. **W trybie domyślnym wystarczają dwa stuknięcia:** pierwsze odsłania odpowiedź, drugie ją ocenia. Książka jest zawsze pod ręką, ale tabela odmiany nie zastępuje kolejnych, wymieszanych pytań.

Interfejs powstaje natywnie w Kotlinie, w Jetpack Compose z Material 3. Polskie polecenia, hiszpańskie przykłady, ikony i objaśnienia są dostępne offline. Makiety pokazują kolejność elementów, nie narzucają stałych wysokości. Nawiasy kwadratowe oznaczają przyciski, znak ✓ przy opcji oznacza wybór.

### Mapa ekranów

Docelowo dolny pasek ma pięć pozycji z ikoną i podpisem. Pojawia się dopiero, gdy działają co najmniej dwie sekcje, i pokazuje tylko działające. W telefonie trzymanym poziomo te same pozycje stoją w kolumnie z lewej strony. Nie ma pustych zakładek ani pozycji „Kup Pro". Ustawienia otwiera się z Dzisiaj. Przełączanie zachowuje pozycję przewinięcia, wyszukiwanie i wybór w każdej sekcji. Podczas testu, treningu i quizu pasek znika. Górna strzałka i systemowe „Wstecz" prowadzą do tego samego miejsca; przy otwartej klawiaturze systemowe „Wstecz" najpierw ją chowa.

| Sekcja | Co użytkownik może zrobić |
|---|---|
| **Dzisiaj** | Ćwicz → karta ↔ Książka → powrót do tej samej karty. Po ostatniej ocenie: podsumowanie. Osobno: Zmień zestaw, Ustawienia. Powtórz błędy jest w podsumowaniu rundy i w Postępach. Opcjonalnie: Ścieżka nauki (poziomy i kamienie milowe bez blokowania ręcznego «Ćwicz»). |
| **Quizy** | Zdania z lukami → poziom i zestaw → pytanie → wyjaśnienie → następne pytanie lub podsumowanie. Osobno: lista dodatkowych ćwiczeń offline. |
| **Poradnik** | Wyszukiwarka tematów (także ramek i tabel od 3 znaków, ze skokiem do sekcji) i 20 czasów, wyróżniona karta „Koniugacje i czasy” (Mapa czasów i lista czasów), zbiorczy postęp czytania i filtr nieprzeczytanych, przewodniki gramatyczne według działu lub poziomu (ze skokiem do sekcji, paskiem czytania i kartą „Dalej w dziale”) oraz oznaczanie przeczytanych. |
| **Biblioteka** | Szukaj → hasło → wszystkie czasy lub przykłady → powrót do tej samej listy. Dodaj → ręcznie lub z paczki → podgląd → szkic → zatwierdzenie. |
| **Postępy** | Okres → wyniki według sposobu odpowiedzi → lista trudnych form → powtórka lub podgląd w bibliotece. |

#### Pierwsze uruchomienie i Dzisiaj

Ekran powitalny pokazuje jedną przykładową kartę i opis „Odpowiedz w myślach, odkryj formę, oceń się". Bez rejestracji. **Zrób krótki test** prowadzi do proponowanych 12 pytań, od prostych form po wybór czasu w kontekście. Licznik pokazuje rzeczywistą długość testu. Przy niepełnej bibliotece aplikacja proponuje krótszy test z dostępnego materiału. „Pomiń i wybierz poziom" jest widoczne od początku. Na czystej instalacji można też wybrać „Odtwórz kopię".

Po teście użytkownik widzi konkretne zalecenie, np. „Zacznij od presente i indefinido. W quizach pokażemy nazwę czasu", oraz uzasadnienie z odpowiedzi. „Zastosuj" prowadzi do Dzisiaj, „Zmień" otwiera ręczny wybór poziomu. To propozycja ustawień, nie ocena CEFR. Ustawienia pozwalają powtórzyć test, zmienić poziom, sposób odpowiadania i motyw oraz zarządzać kopiami. Karta «Ścieżka nauki» na ekranie Dzisiaj prowadzi do opcjonalnego kursu krok po kroku; użytkownik może zacząć od dowolnego poziomu lub korzystać wyłącznie z ręcznego zestawu.

```text
Dzisiaj                                          [⚙]
czwartek, 24 grudnia

┌───────────────────────────────────────────────┐
│ ▣ ▣ ▣ ▣ ▣      12                             │
│ ▣ ▣ ▣ ▣ ▣      z 20 na dziś                   │
│ ▣ ▣ □ □ □      Seria: 3 dni                   │
│ □ □ □ □ □                                     │
│ (• Zwykła)   ( 3 min )   ( 5 min )   ( 10 min )│
│ [                  Ćwicz                    ] │
│        10 kart · Różne czasowniki i osoby     │
│ Zestaw                          [Zmień zestaw]│
│ Presente, Pretérito imperfecto                │
│ Wszystkie osoby                               │
└───────────────────────────────────────────────┘
14 form przekroczyło w tym tygodniu 30 dni…     [>]
Ścieżka nauki · Poziom 10 z 46                  [>]
2 minuty gramatyki · Jakie słowo pasuje?        [>]

(Dzisiaj)    Quizy    Poradnik    Biblioteka    Postępy
```

„Wstecz" z karty wstrzymuje rundę bez oceny. Na ekranie Dzisiaj główny przycisk brzmi wtedy „Wznów · karta 4/10". Analogicznie „Wznów quiz" czeka w Quizach. Jeśli na dziś wyczerpano materiał, pokaż najbliższy termin i „Zmień zestaw". Bez odliczania, serii dni i ekranów gratulacyjnych pomiędzy kartami.

Najwyżej na ekranie stoi kobaltowe pole z celem dnia i przyciskiem „Ćwicz" lub „Wznów". Cel pokazuje ściana 20 płytek: pierwsza odpowiedź układa pierwszą, ostatnia czeka na cały cel. Czytnik ekranu słyszy w tym miejscu jedno zdanie z liczbami. Po rundzie płytki zdobyte w tej rundzie wskakują po kolei i wita siłacz z ikony aplikacji. Dobra odpowiedź daje lekką wibrację. Na kartach nic się nie rusza. Wszystko wyłącza przełącznik „Efekty po odpowiedzi" w Ustawieniach. Motyw, liczby Biblioteki, import, cofanie zmian i szczegóły wersji są w Ustawieniach, pod kołem zębatym; napis „Wersja próbna" jest tam widoczny bez rozwijania. Runda liczy najwyżej 10 kart. Historia kart nie należy do tej wersji i wymaga osobnej decyzji.

**Przypomnienie o nauce** jest domyślnie wyłączone; włącza się je w Ustawieniach. Raz dziennie, o wybranej porze, pokazuje jedno powiadomienie z liczbą dzisiejszych odpowiedzi. Nie przychodzi, gdy cel dnia jest osiągnięty, i nie straszy utratą serii. O zgodę na powiadomienia aplikacja prosi dopiero przy włączeniu, a bez niej nauka działa bez zmian. Po restarcie telefonu przypomnienie ustawia się samo.

### Język wizualny

Styl „Kobalt i szafran" (wybór właściciela z 2026-12-24) zastępuje morską zieleń prototypu: chłodne tło, spokojne karty z dużymi zaokrągleniami, jedno kobaltowe pole na ekranie i szafranowy przycisk główny. Motyw płytek azulejo pojawia się przy celu dnia oraz jako małe znaki czasów (kropka, fala, gwiazda, obrys, grot, rozwidlenie) obok nazw kategorii. Kolory nie zależą od tapety. Motyw domyślnie podąża za systemem; można wymusić jasny lub ciemny.

| Rola | Jasny | Ciemny |
|---|---|---|
| Tło ekranu | `#EEF1FB` | `#0D1230` |
| Karta, powierzchnia pola | `#FFFFFF` | `#1A2150` |
| Tekst główny | `#10163A` | `#F2F4FF` |
| Dopiski, ramki pól | `#4A5380` | `#B6BEE8` |
| Linki, ikony, fokus | `#2340D9` | `#AFBBFF` |
| Tło zaznaczenia | `#DDE3FF` | `#2B3780` |
| Pole główne (cel dnia, karta rundy, otwarta sekcja) | `#2340D9` | `#2540DC` |
| Tekst na polu głównym | `#FFFFFF` | `#FFFFFF` |
| Spokojna część pola głównego | `#1B2FA8` | `#1B2FA8` |
| Akcja główna, rozwiązanie na polu głównym | `#FFC53D` | `#FFC53D` |
| Napis na akcji głównej | `#131A3D` | `#131A3D` |
| Sukces, dodanie końcówki | `#00694A` | `#86E3BD` |
| Błąd, usunięcie | `#A8371F` | `#FFA28C` |
| Pomoc, zamiana | `#7D4A00` | `#FFCE8A` |

Na karcie kontrast tekstu głównego wynosi około **17,5:1** w motywie jasnym i **13,9:1** w ciemnym. Wymagamy minimum 4,5:1 dla tekstu i 3:1 dla istotnych obrysów, ikon oraz znacznika fokusu względem sąsiedniej powierzchni. Na tle zaznaczenia używamy głównego tekstu, zaznaczenie potwierdza też znacznik wyboru albo grubszy napis na wypełnionym kształcie. Kolory wyników dotyczą ikon i napisów na karcie; kolor nigdy nie jest jedyną informacją.

#### Typografia, siatka i dotyk

- Nagłówki i bezokoliczniki: **Bricolage Grotesque**, reszta: **Figtree**. Oba kroje są na licencji OFL i w aplikacji, z polskimi i hiszpańskimi znakami. Rozmiar / wysokość wiersza w sp: bezokolicznik na karcie i w książce **44/52**, osoba, wynik i tytuł sekcji **34/42**, tytuł pozostałych ekranów i nagłówek tabel czasów **28/34**, kategoria **20/28**, tekst i przyciski **16/24**, etykiety **14/20**. Słowa kluczowe pogrubione. Bez wersalików w długich nazwach czasów.
- Rytm 4 dp. Marginesy boczne 16 dp, wnętrze karty 20 dp, odstępy 8 dp w grupie i 16–24 dp między grupami. Narożniki pola głównego 32 dp, karty 24 dp, przycisków 18 dp. Jedna kolumna do 560 dp szerokości, wyśrodkowana także w poziomie. Treść nie wchodzi pod paski systemowe.
- Każdy cel dotyku ma co najmniej 48 × 48 dp. Główna akcja zajmuje całą szerokość, minimum 56 dp wysokości. Pomocnicze akcje mają obrys lub postać linku tekstowego. Naciśnięcie daje krótką reakcję wizualną; bez obracania karty, przymusowego gestu i oczekiwania na animację. Dwa przyciski oceny są równorzędne.

### Ćwicz — od pytania do oceny

```text
[←] Ćwicz
Karta 1 z 10                          Oceniono: 0
[—] · · · · · · · · ·
[✓ W myślach      ] [      Wpisuję       ]

           zdobyć, uzyskać
              conseguir

  ┌─[ Indicativo · Pretérito perfecto ]───┐
  │   [ simple (indefinido)           ]   │
  │                                       │
  │                  él                   │
  │              __________               │
  │                                       │
  │    Stuknij, aby pokazać odpowiedź     │
  └───────────────────────────────────────┘
Najpierw odpowiedz w myślach lub na głos.

        [Książka]      [Posłuchaj]

        Mieszane czasowniki i osoby
```

Układ wzorowany na [inspiracji](04-Inspiracja-wyglad.md), w kolorach z tabeli powyżej. Karta jest kobaltowym polem głównym z białym pismem. Znaczenie jest mniejsze i w kolorze dopisków, bezokolicznik duży i pogrubiony. Nazwa kategorii tworzy plakietkę na górnej krawędzi karty, białą z kobaltowym napisem; długa zawija się, nie jest skracana. Używamy pełnej nazwy z rejestru w rozdziale E.

Przed odkryciem **cała karta jest jednym przyciskiem**, z instrukcją w środku; osobnego przycisku odkrycia nie ma. „Książka" i „Posłuchaj" leżą poza kartą i jej nie odkrywają. Pytanie nie zmienia położenia; karta „W myślach", „Wybieram" i „Mówię" zajmuje wolną wysokość ekranu, a po odpowiedzi przyciski zostają na stałym miejscu u dołu. W trybie „Wpisuję" karta nie jest przyciskiem i pozostaje zwarta, żeby przy otwartej klawiaturze pole, pasek akcentu oraz „Nie wiem" i „Sprawdź" były osiągalne.

Licznik pozycji nie jest licznikiem ocen. Bieżący odcinek wyróżnia obrys, wypełnione odcinki oznaczają zakończone próby. Pasek nie służy do skakania między pytaniami. Podpis pod kartą opisuje rzeczywisty zestaw, np. „Tylko vosotros" lub „Powtórka trudnych form". W zwykłej rundzie po *conseguir · él* mogą nastąpić *comer · vosotros*, *hacer · tú*, *hablar · yo*. Przy formie nieosobowej znika zaimek, pozostaje nazwa kategorii i miejsce na odpowiedź.

#### Stany karty

1. **Pytanie w myślach.** Luka ma stałą szerokość, niezależną od długości rozwiązania. Klawiatura się nie otwiera. Dopiero stuknięcie karty zastępuje lukę podkreśloną, szafranową formą: **él consiguió**.
2. **Odkrycie bez oceny.** Licznik nadal wskazuje zero. Karta przestaje być przyciskiem, a pod nią pojawia się „Czy Twoja odpowiedź była poprawna?" i para przycisków: po lewej **Powtórz** z ikoną powtórki, po prawej **Umiem** z ikoną zatwierdzenia. Na karcie, pod formą, pojawia się budowa formy z krótką regułą; miejsce na nią jest zarezerwowane już przy pytaniu, więc nic się nie przesuwa. Gdy karta pokazuje przykład zdania, z wyjaśnienia zostaje sama budowa. Na ekranie zbyt małym na to wyjaśnienie stoi na końcu ekranu, pod „Książką". Jedno naciśnięcie zapisuje ocenę i przesuwa kartę. Szybkie powtórne stuknięcie nie ocenia następnego pytania.
3. **Wpisuję.** Etykieta pola wskazuje, co pominąć, np. „Wpisz formę bez él". Przy czasownikach zaimkowych dodatkowa wskazówka: „Zachowaj *me, te, se, nos, os*, jeśli należą do odpowiedzi". Mieszczą się też *habéis vuelto* i *os levantáis*. Pod polem widać wpisane słowo, w którym każda samogłoska jest przyciskiem stawiającym lub zdejmującym znak akcentu, a obok stoją osobne przyciski **ñ** i **ü** (wstawiają znak w miejscu kursora). Gdy pole jest puste, widać neutralną podpowiedź, że po wpisaniu słowa można stuknąć samogłoskę; wszystkie samogłoski wyglądają jednakowo i niczego nie podpowiadają. „Sprawdź" działa także przez Enter. Puste pole wywołuje komunikat „Wpisz formę albo wybierz «Nie wiem»", bez oceny.
4. **Po sprawdzeniu.** Na karcie pozostają wzorcowa forma, budowa formy z regułą, diagnoza i próba, jeśli różni się od wzorca, np. „Sprawdź akcent: *teneis* → *tenéis*". Identycznego wpisu nie powtarzamy. Przy *hablo/habló* wyjaśnienie podaje osobę i czas wpisanej formy, bez jej polskiego znaczenia. Wpis niepodobny do żadnej formy hasła, np. „comi" zamiast *trabajé*, to „Do powtórki", nie błąd akcentu. „Nie wiem" odsłania rozwiązanie i oznacza powtórkę. Wynik zapisuje się raz, po „Sprawdź" lub „Nie wiem". Jedyna akcja przejścia to „Dalej", na końcu „Podsumowanie"; nigdy druga samoocena.

Przełącznik sposobu odpowiadania stoi w nagłówku ekranu jako jeden przycisk rozwijający listę dostępnych sposobów. Przed odkryciem zmienia sposób odpowiedzi bez utraty wpisu ani kolejności kart. Aplikacja pamięta wybór także w ustawieniach. Po pokazaniu rozwiązania przełącznik jest zablokowany do następnej karty; książka nadal działa.

### Książka — jedno stuknięcie od karty

```text
[← Wróć do karty]     conseguir       [Posłuchaj]
zdobyć, uzyskać

Indicativo · Pretérito perfecto simple (indefinido)
  v yo                              conseguí
      cons  ·  e  ·  gu  ·  ir  +  í
      Tutaj e zostaje. Odrzuć -ir i dodaj -í.
      [Posłuchaj]
  > tú                           conseguiste
✓ v él / ella / usted             consiguió
      cons  ·  e → i  ·  gu  ·  ir  +  ió
      Zmień e na i, odrzuć -ir i dodaj -ió.
      [Posłuchaj]
  > nosotros/as                 conseguimos
  > vosotros/as               conseguisteis
  > ellos / ellas / ustedes    consiguieron

O czasie
Sens · Wskazówki · Kontrast · Pułapka · Przykłady

[              Wróć do karty              ]
```

Książka to **jeden przewijany ekran**: tabela osób, niżej „O czasie". Przy pierwszym otwarciu rozwinięty jest tylko wiersz osoby z karty. Znak ✓ ma on stale, także po zwinięciu. Każdy wiersz rozwija się i zwija niezależnie, więc można porównać kilka osób; żadne stuknięcie nie zmienia pytania. Makieta pokazuje stan po rozwinięciu także *yo*. Książka ze wszystkimi wierszami zwiniętymi to nadal otwarta książka. To układ próbny: właściciel ocenia go na telefonie przy odbiorze etapu 07. Jeśli się nie sprawdzi, wracają dwie zakładki: „Budowa formy" i „O czasie".

Każda zachowana część ma neutralne tło. Zamianę pokazują strzałka i bursztynowy napis. Usunięty fragment jest przekreślony, a dodaną końcówkę wyróżniają plus i zieleń. Litery z bloku zamiany są też w tabeli bursztynowe i pogrubione. W *indefinido* wymianę **e → i** widać tylko przy *consiguió* i *consiguieron*. Dla *habéis conseguido* widać dwie części, dla *levántate* miejsce zaimka. Bez sprawdzonego rozkładu pokaż pełną formę z podpisem „Brak objaśnienia budowy".

„O czasie" zawiera kolejno sens, wskazówki, kontrast, np. *imperfecto* jako tło, *indefinido* jako wydarzenie, oraz pułapkę. Dalej wszystkie przykłady z notki, co najmniej dwa: zdanie po hiszpańsku, tłumaczenie i „Dlaczego?". W wersji 1 wyróżnione jest całe zdanie hiszpańskie, bo paczka nie wskazuje w nim formy. Tekst jest pokazywany dosłownie, bez znaczników HTML. Na końcu ponownie „Wróć do karty". Wgląd w rozwiązanie przed odpowiedzią dodaje do karty trwały komunikat „Z pomocą książki · wróci do powtórki". Po odkryciu nie zmienia wyniku.

„Zobacz wszystkie czasy" pojawia się w książce dopiero, gdy hasło ma formy w co najmniej dwóch kategoriach. Prowadzi do tabeli opisanej przy Bibliotece i wraca do tej samej książki.

### Wymowa

„Posłuchaj" odtwarza tekst systemowym syntezatorem Androida. Nic nie odzywa się samo i nic nie wpływa na ocenę.

- **Na karcie** przed odkryciem lub sprawdzeniem czyta wyłącznie bezokolicznik, potem wzorcową formę. Nigdy nie czyta wpisu użytkownika.
- **W książce** czyta bezokolicznik, formę z rozwiniętego wiersza albo zdanie z przykładu. Każdy przycisk ma dla czytnika ekranu własną nazwę z czytanym tekstem, a przy formie także z osobą, np. „Posłuchaj: *salió*, él / ella / usted". Sama forma nie wystarcza, bo bywa wspólna dla kilku osób. Forma i tak jest tam widoczna, więc reguła pomocy się nie zmienia. W książce i tabelach czasów przycisk to sama ikona głośnika.
- Użyj wyłącznie zainstalowanego głosu `es-ES`, który nie wymaga sieci. Nie zastępuj go innym wariantem hiszpańskiego. Gdy go brak, nie pokazuj przycisków; Ustawienia wyjaśniają, że głos można doinstalować w systemie.
- Przejście do innej karty, wyjście z ekranu i ponowne stuknięcie zatrzymują odtwarzanie. Błąd syntezatora nie blokuje nauki.
- Aplikacja nadal nie ma uprawnienia `INTERNET`. Do wymowy manifest deklaruje jedynie zapytanie o systemową usługę syntezy mowy.

### Odpowiadanie głosem

W sposobie „Mówię” użytkownik wypowiada formę, a telefon rozpoznaje słowa. Jakości wymowy aplikacja nie ocenia.

- Mikrofon włącza się tylko po stuknięciu przycisku i wyłącza po jednej odpowiedzi, a także po wyjściu z ekranu lub zmianie karty.
- Mowę rozpoznaje wyłącznie systemowa usługa działająca na urządzeniu, z zainstalowanym językiem `es-ES`. Aplikacja nigdy nie przełącza się na rozpoznawanie przez internet i nadal nie ma uprawnienia `INTERNET`. Bez takiej usługi sposobu „Mówię” nie ma na liście. Gdy brakuje tylko języka, opcje ćwiczeń pozwalają zlecić systemowi jego pobranie.
- Aplikacja nie zapisuje nagrania ani rozpoznanego tekstu, także w dzienniku.
- Rozpoznana poprawna forma jest trafieniem. Każdy inny wynik niczego nie ocenia, bo mógł zawinić telefon: widać usłyszany tekst i można powiedzieć formę jeszcze raz albo odkryć odpowiedź i ocenić się samemu. Po komunikacie o nierozpoznanej formie można też jednorazowo wybrać «Powiedziałem dobrze», co zapisuje pojedyncze trafienie ze sposobem `SPOKEN` i zatrzymuje kartę na widocznej wzorcowej odpowiedzi z możliwością użycia «Cofnij ocenę».
- Zaimek osobowy przed formą jest pomijany, a zapisy, które brzmią tak samo, są równe, np. *tuvo* i *tubo*. *Hablo* zamiast *habló* nie jest trafieniem.
- Podsumowanie i „Postępy” liczą te odpowiedzi osobno.

### Zestawy i quizy

„Zmień zestaw" otwiera pełny ekran. U góry „Łatwo / Standardowo / Trudno / Własny", niżej rozwijane grupy: częstość, osoby, kategorie, regularność, czasowniki zaimkowe, ulubione i ostatnie błędy. Nazwa grupy pokazuje liczbę wyborów. Można zaznaczyć całe *Indicativo*, pojedyncze czasy albo konstrukcje z *haber* osobno dla każdego trybu. *Vosotros* i *ustedes* są niezależne. Przy rozkazach *yo* jest niedostępne z objaśnieniem. W quizie dochodzą temat i poziom zdania.

Po każdym wyborze na dole ekranu aktualizuje się liczba dostępnych kart lub zdań. W dolnym pasku stoją „Zapisane”, „Zapisz” oraz „Ćwicz” (albo „Zastosuj” przy wejściu z ekranu Quizy). Przy małej puli: „Dostępne 4 karty. Ćwicz 4 / Zmień filtry". Przy zerowej: „Brak pasujących kart" i możliwość wyczyszczenia ograniczeń. Anulowanie nie zmienia aktywnego zestawu. Zmiany dotyczą nowej rundy, nie tasują trwającej.

**Wyłączenie z ćwiczeń.** Cały czasownik albo jedną jego formę można wyłączyć widocznym przełącznikiem „W ćwiczeniach": czasownik w haśle Biblioteki, formę w rozwiniętym wierszu tabeli, także w książce. Przesunięcie wiersza może być skrótem, nigdy jedynym sposobem. Wyłączenie działa od następnej rundy, również dla „Powtórz błędy" i zdań, których celem jest ta forma. Treść pozostaje w Bibliotece i wyszukiwaniu, a wyniki i terminy czekają bez zmian na ponowne włączenie. Trwająca runda się nie zmienia. Oba przełączniki są niezależne: włączenie czasownika nie włącza form wyłączonych osobno. Hasło pokazuje więc liczbę włączonych form i osobną akcję „Włącz wszystkie formy". Przełączników i filtrów włączenia nie pokazujemy, dopóki ta funkcja nie działa. Przy zerowej puli wskaż wyłączenia jako możliwy powód i prowadź do ich listy.

```text
[←] Zdania z lukami                      3 z 10
Transport · ir · tú
Cuando vivías en Madrid, ¿cómo ____
normalmente al trabajo?

Twoja odpowiedź: fuiste
W tym kontekście: ibas
Dawny zwyczaj → imperfecto.
Fuiste pasuje do jednej podróży.

Kiedy mieszkałeś w Madrycie, jak zwykle
jeździłeś do pracy?
[Pokaż odmianę] [Zgłoś niejasne pytanie]
[                  Dalej                  ]
```

Przed sprawdzeniem zamiast wyjaśnienia widać pole i pasek znaków. Łatwy wariant podaje bezokolicznik, osobę i czas tylko w pytaniach sprawdzonych pod kątem jednoznaczności. Standardowy pomija czas, trudny także osobę. Wskazówki znikają. Po pomyłce aplikacja może raz podstawić inne zatwierdzone zdanie z tą formą zgodnie z regułami D. Zgłoszenie pozwala wyłączyć niejasne zadanie bez kary. Jeśli brak zatwierdzonych zdań, ekran proponuje zmianę filtrów lub przejście do Ćwicz.

Dodatkowe ćwiczenia. Poniżej filtrów quizu stoi karta «Ćwiczenia» z działającymi trybami (np. «Sojusznik czy zdrajca?»). Ich zasoby leżą w `content/exercises/` poza paczkami v1 i wymagają tej samej zgody właściciela co przewodniki gramatyczne; do czasu zgody pokazują napis «Szkic do sprawdzenia». W pierwszej wersji nie zmieniają powtórek ani celu dziennego.

### Wyniki, biblioteka i bezpieczny import

**Koniec sesji** pokazuje liczbę samodzielnych trafień względem prób. Osobne wiersze: samoocena, odpowiedzi wpisane, quizy. Poniżej: próby z pomocą, błędy akcentu i lista do powtórki z osobą i kategorią. Koniec rundy pokazuje też mur celu dnia i wynik według czasu, a pozycje z listy do powtórki otwierają hasło na danym czasie. Oznaczenia mogą się pokrywać, więc nie sumujemy wierszy. „Powtórz błędy" uruchamia krótką rundę, „Nowa runda" losuje kolejne pytania z wybranego zestawu, „Zakończ" wraca do sekcji. Postępy pokazują te same miary dla dnia, tygodnia lub miesiąca. Bez prób zamiast „0%" pojawia się „Jeszcze bez odpowiedzi". Propozycję zwiększenia trudności można odrzucić bez zmiany filtrów. Postępy pokazują też trzy skrócone wskaźniki (seria dni, skuteczność, ukończone rundy), orientacyjny pasek pokrycia A1–C2 (szacunek na podstawie opanowanych form i przeczytanych przewodników — nie egzamin CEFR, z zaznaczeniem zakresu jeszcze nieobecnego w bazie), datę ostatniego ćwiczenia i sortowanie przy czasach oraz ekran „Mądre powtórki” (błędy do wyczyszczenia, dawno niećwiczone czasy i wzorce zmian).

**Biblioteka** pokazuje liczbę haseł, pokrycie sprawdzonych form i liczbę zatwierdzonych zdań. Wyszukiwanie obejmuje bezokolicznik, formę i polskie znaczenie; *fui* prowadzi do *ir* i *ser*. Hasło ma znaczenie, ranking, typ odmiany, ulubione, tabelę i przykłady. „Nie dotyczy", „Brak formy" i „Brak objaśnienia" są odrębnymi stanami. Można dodać lub poprawić własny przykład albo odmianę.

**Lista czasowników** pokazuje bezokolicznik i polskie znaczenie, w kolejności A–Z. Inne sortowanie pojawia się tylko dla danych, które istnieją; brakującego rankingu nie zgadujemy. Powrót z hasła zachowuje zapytanie, filtry i przewinięcie. Indeks boczny lub przedziały mają sens dopiero przy długiej liście i wymagają dostępnej alternatywy dla precyzyjnego dotyku.

| Filtr | Co obejmuje |
|---|---|
| Wszystkie | Każde aktywne hasło. Hasło bez form ma opis „Brak danych", co nie oznacza wyłączenia. |
| Włączone | Hasło jest włączone i ma co najmniej jedną włączoną formę. Częściowe ma oznaczenie x/y, gdzie y to liczba dostępnych form. |
| Wyłączone | Wyłączone jest całe hasło albo wszystkie jego dostępne formy. |

**Wszystkie czasy hasła** mają trzy zakładki: **Oznajmujący**, **Łączący** i **Inne** (rozkazy, formy nieosobowe, konstrukcje). Czasy to zwijane sekcje i kilka może być otwartych naraz. Osoby stoją z lewej, odpowiedzi z prawej; nazwy i dozwolone osoby pochodzą z rejestru w rozdziale E. Kategoria bez form ma opis „Brak danych" zamiast pustej tabeli. „?" pojawia się tylko przy istniejącej notce, a powrót z niej zachowuje zakładkę, rozwinięcie i przewinięcie.

**Import** rozpoczyna wybór tematu, poziomu i form oraz „Kopiuj polecenie". Można też od razu wkleić wynik lub wybrać plik JSON. Podgląd pokazuje źródło, liczby nowych, zmienionych, identycznych i konfliktowych wpisów, pełne uzupełnione zdania oraz przyczynę i „Kopiuj raport". Jeden błędny rekord wystarcza, by zablokować całą paczkę. Konflikt ze sprawdzoną formą wymaga osobnej decyzji. Poprawne szkice wymagają zatwierdzenia przed nauką. Użytkownik widzi „Nic nie zapisano", identyfikator wpisu. Cofnięcie importu zachowuje historię. Ponowny identyczny import kończy się „Bez zmian". Odtwarzanie pełnej kopii jest osobną akcją w ustawieniach; przed zastąpieniem danych wymaga potwierdzenia.

### Dostępność, powrót i odbiór

TalkBack odczytuje pozycję, hasło, znaczenie, kategorię i osobę. Rozwiązania przed odkryciem nie ma wśród elementów dostępności. Po odkryciu fokus przechodzi na odpowiedź, po ocenie na nowe pytanie. Hiszpańskie fragmenty mają oznaczenie języka es-ES. Karta przed odkryciem jest jednym przyciskiem, który odczytuje kategorię, osobę i instrukcję. Wiersze książki podają stan „rozwinięta" lub „zwinięta". Bloki odczytywane są jako jedna instrukcja słowna. Ikony z podpisami nie powtarzają etykiet. Przy powiększeniu tekstu przyciski i kolumny tabeli układają się pionowo. Jeśli podpisy nawigacji przestają się mieścić w jednym rzędzie, pasek dobiera największą liczbę kolumn, w której żaden podpis nie łamie się w połowie słowa (przy pięciu pozycjach 3 + 2, a przy bardzo dużym tekście 2 + 2 + 1). Pozwalamy przewijać ekran w pionie zamiast obcinać treść.

#### Kryteria odbioru na telefonie

- [ ] Przy szerokości 320 dp, skali tekstu 200% i otwartej klawiaturze pole, znaki i „Sprawdź" pozostają osiągalne. Oba motywy zachowują czytelność.
- [ ] Z TalkBack można ukończyć rundę bez przedwczesnego usłyszenia formy. Powrót z książki przywraca kartę, fazę, wpis, kursor i fokus przy przycisku książki.
- [ ] Obrót, wyjście i ponowne uruchomienie offline przywracają kolejność, pozycję, tryb, wpis, oznaczenie pomocy i stan odkrycia lub sprawdzenia. Nie powstaje dodatkowa ocena.
- [ ] W mieszanej rundzie po zmianie sposobu odpowiedzi i wizycie w książce pozostaje ta sama kombinacja. Po jednym 👎 dla *hacer · tú* i dziewięciu samodzielnych 👍 wraca wyłącznie *hacer · tú*.
- [ ] „Posłuchaj" przed odkryciem nie zdradza formy. W trybie samolotowym działa z głosem offline, a bez głosu es-ES przycisku nie ma.
- [ ] Nieudany zapis próby pozostawia widoczną kartę z „Spróbuj ponownie". Błędny import nie zmienia biblioteki. Pusty bank zdań nie blokuje kart odmiany.

## D · Powtórki i mieszanie kart

**Pomyłka w *hiciste* sprowadza z powrotem *hacer · indefinido · tú*, a nie sześć osób czasownika *hacer*.** Zmiana z „W myślach" na „Wpisuję" nie ukrywa błędu. W quizie można natomiast dostać inne zdanie, żeby sprawdzić, czy pamięta się formę, a nie tekst pytania.

### Co dokładnie pamięta aplikacja

| Rodzaj nauki | Klucz postępu | Co współdzieli termin |
|---|---|---|
| Ćwicz | `formId`, czyli `forms[].id` | Oba sposoby odpowiedzi, wszystkie zatwierdzone warianty odpowiedzi i etykiety tej samej osoby gramatycznej. |
| Quizy | `exerciseId`, czyli `exercises[].id` | To samo zdanie na różnych poziomach podpowiedzi. Inne zdanie ma własny termin, nawet gdy wymaga tej samej formy. |
| Test startowy | Brak wpisu w harmonogramie | Próby diagnostyczne nie zmieniają postępów ani kolejki. |

Klucz zawsze zawiera też rodzaj nauki. Nie wyprowadzaj go z napisu na ekranie: *fui* występuje w odmianie zarówno *ir*, jak i *ser*. Dane osoby, kategorii i hasła odczytuj z rekordu formy, nie przez dzielenie ID po kropkach. W quizie celem jest `formIds[0]`. Za odpowiedź uznaną w danym kontekście przyznaj jeden wynik dla zdania, nigdy serię zaliczeń dla powiązanych form.

Dla każdego klucza zachowaj szczebel `step`, lokalną datę `dueDay`, numer ostatniej ważnej próby `lastSeq` oraz pamięć karty: trwałość, trudność i dzień ostatniej odpowiedzi. Status wynika z tych danych:

- **Nowa** — brak ocen. Samo wylosowanie karty tego nie zmienia.
- **Do poprawy** — `step = 0` po nieudanej lub wspomaganej próbie; karta dostępna od kolejnej rundy.
- **Na dziś** — `step > 0` i `dueDay ≤ dzisiaj`, także po długiej przerwie.
- **Zaplanowana** — `step > 0` i termin jeszcze nie nadszedł.

Nieaktywna treść zachowuje stan, ale znika z losowania. Filtry tylko ograniczają widok kolejki. Nie zerują postępów. Wyłączenie z ćwiczeń to osobne ustawienie, a nie nieaktywność: od następnej rundy usuwa kartę z puli, z „Powtórz błędy" i z licznika błędów do powtórki, ale nie zmienia stanu, terminu ani historii.

### Od odpowiedzi do terminu

Wersja 2 liczy odstęp dla każdej karty osobno, algorytmem **FSRS-6** z domyślnymi wagami z [py-fsrs](https://github.com/open-spaced-repetition/py-fsrs) (licencja MIT). Karta ma dwie liczby. **Trwałość** `S` mówi, po ilu dniach szansa na poprawną odpowiedź spada do 90%. **Trudność** `D` ma od 1 do 10. Następna powtórka wypada po `S` dniach, najwcześniej po 1, najpóźniej po 365. Szansa to szacunek modelu, nie gwarancja, więc nie pokazujemy jej na ekranie. Spóźnione trafienie wydłuża odstęp bardziej niż terminowe, bo świadczy o mocniejszej pamięci.

| Zdarzenie | Ocena | Zapis i skutek |
|---|---|---|
| 👍, poprawny wpis lub głos bez pomocy | 3 | Odstęp z nowej trwałości, liczony od dnia odpowiedzi. |
| Poprawny wybór z opcji bez pomocy | 2 | To samo, ale trwałość rośnie wolniej, bo z czterech opcji można trafić przypadkiem. |
| 👎, błędny wpis, „Nie wiem" | 1 | Szczebel 0, termin dziś, jedna pozycja „Do poprawy". |
| Tylko błąd akcentu | 1 | Ta sama powtórka co po błędzie; osobna informacja zwrotna i osobny licznik. |
| Trafienie z pomocą | 1 | Pokaż „Poprawnie z pomocą", ale ustaw szczebel 0 i termin dziś. Nie wliczaj do samodzielnych trafień. |
| Samo odkrycie w myślach, pusty wpis, wyjście przed oceną | brak | Brak próby i zmiany terminu. Pusty wpis nie zastępuje „Nie wiem". |

**Trafienie nigdy nie przybliża terminu.** Jeśli karta nie czekała na poprawkę, a nowy termin wypada wcześniej niż dotychczasowy, zostaje dotychczasowy. Przycisków „trudne" i „łatwe" nie ma.

**Szczebel tylko opisuje odstęp.** Po trafieniu to liczba progów 1, 3, 7, 14, 30, 60, 120 dni nie większych niż odstęp, np. 2 dni to szczebel 1, 9 dni to 3, 46 dni to 5. Korzystają z niego Postępy i mapa opanowania. O terminie nie decyduje.

Pomoc jest trwałą flagą bieżącego wystąpienia. Ustaw ją, gdy przed samodzielną odpowiedzią pokazano rozwiązanie w książce lub odsłoniono dodatkową podpowiedź. Zwykłe wskazówki wybranego poziomu, klawiatura z akcentami i otwarcie książki **po** odkryciu lub sprawdzeniu nie są pomocą. Pomocą jest też ściąga otwarta przed odpowiedzią. W zaliczeniu poziomu i w kamieniach ściągi nie ma. Błąd z pomocą zachowuje obie informacje, lecz trafia do kolejki tylko raz.

Porównaj cały wpis z każdą dopuszczoną odpowiedzią po normalizacji Unicode NFC, zamianie liter na małe, obcięciu skrajnych i scaleniu wielokrotnych spacji. Jeśli nic nie pasuje, sprawdź najpierw, czy wpis jest inną znaną formą tego samego hasła. Jeśli tak, zaklasyfikuj pomyłkę formy. W przeciwnym razie porównaj wersje bez akcentu ostrego nad samogłoskami. Nie usuwaj wszystkich znaków diakrytycznych: `ñ ≠ n`, `ü ≠ u`. Dla *teneis* pokaż **tenéis**. Dla *hablo* zamiast *habló* podaj osobę i czas wpisanej formy.

```text
w0..w20 = 0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796,
          1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542
zanik   = -w20
czynnik = 0.9^(1/zanik) - 1
progi   = [1, 3, 7, 14, 30, 60, 120]

R(t, S) = (1 + czynnik * t / S)^zanik                 // szansa na poprawną odpowiedź po t dniach
D0(g)   = w4 - e^(w5 * (g - 1)) + 1                   // bez ograniczania

nowaPamięć(pamięć, g, dzień):
    jeśli brak pamięci:
        zwróć (S = w[g-1], D = ogranicz(D0(g), 1, 10), ostatniDzień = dzień)
    t = max(0, dzień - ostatniDzień)                  // pełne dni lokalne
    jeśli t = 0:
        k = e^(w17 * (g - 3 + w18)) * S^(-w19);  jeśli g > 1: k = max(k, 1)
        S' = S * k
    w przeciwnym razie, jeśli g = 1:
        S' = min(w11 * D^(-w12) * ((S+1)^w13 - 1) * e^((1-R) * w14),  S / e^(w17 * w18))
    w przeciwnym razie:
        S' = S * (1 + e^w8 * (11 - D) * S^(-w9) * (e^((1-R) * w10) - 1) * (g = 2 ? w15 : 1))
    D' = ogranicz(w7 * D0(4) + (1 - w7) * (D + (10 - D) * (-w6 * (g - 3)) / 9), 1, 10)
    zwróć (S', D', max(ostatniDzień, dzień))          // S' i D' zaokrąglone do tysięcznych

nowyStan(stan, g, dzień):
    pamięć = nowaPamięć(stan.pamięć, g, dzień)
    jeśli g = 1: zwróć (szczebel 0, termin = dzień, pamięć)
    odstęp = ogranicz(S zaokrąglone do pełnych dni, 1, 365)
    termin = dzień + odstęp dni kalendarzowych
    jeśli stan istnieje i stan.step > 0: termin = max(termin, stan.dueDay)
    zwróć (liczba progów ≤ odstęp, termin, pamięć)
```

Po każdej ocenie zapisz `S` i `D` jako liczby całkowite w tysięcznych, `floor(x * 1000 + 0.5)`, i od nich licz dalej; `S` ma co najmniej 1 tysięczną. Dzięki temu cały stan da się odtworzyć z historii prób co do jednej tysięcznej, także na innym telefonie. Cofnięty zegar niczego nie psuje, bo `ostatniDzień` nigdy się nie zmniejsza.

Przy zmianie wersji reguł aplikacja raz przelicza terminy wszystkich kart z historii prób, zanim pokaże jakikolwiek ekran. Próby i ich oceny zostają bez zmian. Kopię prywatną ze starszą wersją reguł przelicza tak samo przy odtwarzaniu.

`dzień` to data lokalna telefonu w chwili **oceny**, nie rozpoczęcia rundy. Zapisz także moment, strefę i rosnący `seq`; kolejność prób wyniku z `seq`, nie z zegara. Dodawaj dni kalendarzowe, nie doby po 24 godziny. Po zmianie strefy porównaj niezmieniony termin z nową lokalną datą. Północ nie przetasowuje otwartego zestawu.

### Jak powstaje runda

Domyślnie runda liczy 10 pytań. Każdy klucz występuje w niej najwyżej raz. **Nie dopisuj błędów na koniec trwającej rundy.** Użytkownik po podsumowaniu może od razu uruchomić krótką rundę „Powtórz błędy" lub wrócić później. Nie ma automatycznej pętli, nawet przy jednej trudnej karcie.

```text
planuj(rodzaj, filtry, tylkoPoprawki, D, seed):
    pula = aktywne, zatwierdzone i niewyłączone z ćwiczeń po zastosowaniu wszystkich filtrów
    kolejka = z puli: Do poprawy oraz, o ile nie tylkoPoprawki, Na dziś
    ustalone = pierwsze 10 z kolejki według priorytetu
    jeśli rodzaj = Quizy: dobierzInneZdania(ustalone, pula)
    jeśli nie tylkoPoprawki:
        dopełnij z Nowych bez już wybranych kluczy, najwyżej do 10
            i najwyżej do dziennego limitu nowych form
    uporządkuj wybrane karty, zapisz plan i dopiero wtedy pokaż pytanie
```

Priorytet wyboru: najwcześniejszy `dueDay`, przy równej dacie najpierw „Do poprawy", następnie najstarszy `lastSeq`, na końcu ID. Kolejny błąd przesuwa kartę za pozostałe poprawki z tego dnia. W zwykłej rundzie wczorajsza zaległość wygrywa z dzisiejszym błędem. „Powtórz błędy" bierze tylko nierozwiązane poprawki w aktywnych filtrach, bez dopełniania przypadkowymi pytaniami.

#### Dobór nowych kart i kolejność

Na początku rundy zapisz nowe ziarno losowania `seed`. Posortuj dopuszczalne identyfikatory i przetasuj je deterministycznie z tym ziarnem. Tak uzyskana kolejność rozstrzyga remisy. Zapamiętaj wersję algorytmu i wylosowaną etykietę osoby, np. *ella*. Powtórka błędu zachowuje również etykietę, o ile pozwalają na nią filtry; np. wybór wyłącznie *usted* dopuszcza z `3sg` tylko napis *usted*. Nowe losowanie nie gwarantuje, że żadna kombinacja się nie powtórzy.

1. **Zachowaj wybrane powtórki.** Nawet trzy zaległe formy jednego czasownika są ważniejsze niż różnorodność. Dobierz tyle nowych kart, ile mieści się w wolnych miejscach i puli.
2. **W Quizach zmaksymalizuj liczbę różnych `verbId` w całej rundzie.** Dopiero wśród takich rozwiązań wyrównaj liczebności osób, minimalizując sumę kwadratów liczebności. *Él, ella, usted* to wspólny koszyk `3sg`, *ellos, ellas, ustedes* — `3pl`. `none` jest osobnym koszykiem technicznym, nie siódmą osobą. Przy filtrze wyłącznie `2pl` nie dobieraj form bezosobowych.
3. **Ułóż wybrane karty** tak, by zminimalizować liczbę sąsiadujących par tej samej osoby, następnie par tego samego czasownika. `none` nie tworzy pary tej samej osoby. Dopiero wśród takich ułożeń zadbaj o rytm: łatwa karta na początku i na końcu, trudne karty nie obok siebie. Priorytet kolejki decyduje o składzie, nie wymusza kolejności prezentacji.

**Nowe karty w „Ćwicz".** Wolne miejsca zajmują formy, które dają najwięcej: częstych czasowników, w przydatnych czasach i osobach, o wzorcach, których użytkownik jeszcze prawie nie ćwiczył. Karty wybiera się po jednej, zawsze tę o najwyższym wyniku, a po każdej liczy się wyniki od nowa.

```text
wzorce(f)  = czas · czas i końcówka · czas i osoba (bez form bezosobowych) · zwrotny i czas (tylko zwrotne) · czasownik
n_k        = liczba kart ze stanem w puli o wzorcu k + nowe karty wybrane już do tej rundy
nowość(f)  = średnia z 1 / (1 + n_k) po wzorcach f
wynik(f)   = sqrt(wagaCzasu * wagaOsoby / (miejsce w rankingu + 10)) * nowość * 0,5^(karty tej samej osoby już w rundzie)
```

- *Ir* i *irse* to jeden czasownik. Czasownik, który jest już w rundzie, także jako powtórka, wraca dopiero wtedy, gdy w puli nie ma nowych form innych czasowników.
- Hasło bez miejsca w rankingu liczy się jak miejsce 1000. Osoba `none` ma własny koszyk. Remis rozstrzyga mniejsze ID.
- Wybór nie zależy od `seed`, który losuje tylko kolejność kart i etykietę osoby. Runda zamknięta bez odpowiedzi da te same nowe karty.
- Wagi czasów: *presente* 1,0; *indefinido* 0,7; *perfecto* i *imperfecto* 0,6; rozkazy 0,45; *futuro* i *ir a* 0,4; *subjuntivo presente* 0,35; zakazy, *condicional*, *estar + gerundio*, *gerundio* i *participio* 0,3; pozostałe 0,2.
- Wagi osób: `1sg`, `3sg` i `none` 1,0; `2sg` 0,9; `3pl` 0,8; `1pl` 0,7; `2pl` 0,5.

**Dzienny limit.** Zwykła runda z ekranu Dzisiaj i „Nowa runda" po podsumowaniu zaczynają domyślnie najwyżej 10 nowych form dziennie (do wyboru 5, 10, 20, 30 lub bez limitu). Liczy się każda forma, której pierwsza ważna próba jest z dzisiejszą datą lokalną, także z innych rund. Powtórek limit nie dotyczy. Nie dotyczy też rund, które użytkownik sam wskazał: z kreatora zestawu, jednego czasownika, Ścieżki, Postępów i Rundy snajperskiej. Gdy limit jest wyczerpany i nie ma powtórek, Dzisiaj mówi o tym, podaje najbliższy termin i pozwala mimo to ćwiczyć więcej nowych.

Wagi to ocena przydatności na oko, a nie pomiar częstości. Punkt 2 i opis przepływu niżej dotyczą Quizów, punkty 1 i 3 obu rodzajów rund.

**Rytm rundy.** Szansa na poprawną odpowiedź to dla karty ze stanem wartość z FSRS na dziś, dla „Do poprawy" 0,4, a dla nowej 0,5. Karta z szansą poniżej 0,6 jest trudna.

```text
kosztPary(a, b)    = 10000 * (100 * taSamaOsoba + tenSamCzasownik) + (15, gdy obie trudne)
kosztMiejsca(k, i) = zaokrągl(20 * (1 - szansa)) dla pierwszego i ostatniego miejsca, inaczej 0
```

Szukaj najmniejszej sumy. Przy 40 kartach koszty rytmu dają razem najwyżej 625, więc osoby i czasowniki zawsze mają pierwszeństwo. Do 12 kart wynik jest dokładny. Dłuższą rundę ułóż najpierw według samych osób i czasowników, a potem zamieniaj miejscami dowolne dwie karty, dopóki pełny koszt spada. Rytm dotyczy zwykłych rund i Quizów. Runda snajperska i Ścieżka układają karty bez niego.

**Runda na czas.** Nad przyciskiem „Ćwicz" ekran Dzisiaj ma wybór długości: zwykła, 3, 5 albo 10 minut. Liczba kart stoi pod przyciskiem, a po starcie wybór wraca do zwykłej. To zwykła runda o innej długości: ten sam zestaw, dzienny limit nowych form i sposób odpowiadania, a ustawiona długość rundy się nie zmienia. Czas nie jest limitem: runda się nie przerywa i nie pokazuje zegara.

```text
czas karty = od poprzedniej ważnej oceny w tej samej rundzie, a dla pierwszej karty od początku rundy
             (zero i mniej odrzuć, resztę obetnij do 90 s)
środek     = średnia z ostatnich 200 czasów bez n / 10 najkrótszych i n / 10 najdłuższych   // n = liczba czasów
tempo      = (n * środek + 12 * założone) / (n + 12)
założone   = w myślach 9 s, wybór 10 s, ze słuchu 11 s, na głos 12 s, wpisywanie 15 s
karty      = ogranicz(zaokrągl(minuty * 60 / tempo), 3, 40), nie więcej niż jest dziś dostępnych
```

Liczą się tylko formy zadane danym sposobem, bez zdań z Quizów, testu startowego i cofniętych ocen. Gdy dwie rundy miałyby tyle samo kart, zostaje krótszy czas. Przy otwartej rundzie i przy braku kart wyboru nie ma. Założone wartości to punkt startu, nie pomiar.

W Quizach przy pełnych tabelach 12 czasowników w jednym czasie wynik to **10 różnych haseł i rozkład 2-2-2-2-1-1**. Przykładowy początek: *conseguir · él* → *comer · vosotros* → *hacer · tú* → *hablar · yo*. Przy niepełnych danych nie wybieraj zachłannie: jeśli tylko *comer* ma formę *yo*, a *hablar* tylko *tú*, wybranie *comer · tú* może niepotrzebnie zepsuć rozkład.

**Sposób implementacji bez przeglądania wszystkich zestawów.** Dobór nowych kart w Quizach to przepływ o minimalnym koszcie: źródło → czasownik → koszyk osoby → ujście. Każda dostępna forma lub luka daje jedną krawędź o pojemności 1 między czasownikiem a koszykiem. Pierwsze użycie czasownika kosztuje 0, kolejne 101. Dodanie osoby występującej już `n` razy kosztuje `2n + 1`. Uwzględnij początkowe liczebności ustalonych powtórek. Koszty kolejnych użyć modeluj osobnymi krawędziami jednostkowymi. Przy najwyżej 10 kartach suma kwadratów nie przekracza 100, więc zysk z powtórzenia czasownika nigdy nie przeważy różnorodności. Wyślij po jednej jednostce na każde wolne miejsce z dostępną kartą, uwzględniając możliwość zmiany wcześniejszych przydziałów. Remisy rozstrzygaj kolejnością z `seed`.

Do uporządkowania maksymalnie 10 wybranych kart wystarczy zapamiętać najlepszy wynik dla pary `(zbiór pozostałych kart, poprzednia karta)`. Wypróbuj każdą następną kartę, dodaj koszt sąsiedztwa do najlepszego wyniku dla reszty i wybierz najmniejszą sumę. Dla pustego zbioru wynik to 0. Miejsce karty wynika z liczby pozostałych.

Gdy rozwiązania o tym samym koszcie różnią się tylko kolejnością, wybierz je według ziarna. Dla pierwszej wersji ogranicz maksymalną długość rundy do 10. Gdy kiedyś wzrośnie, przelicz stałą kosztu i zmień sposób układania, by uniknąć wykładniczego wzrostu.

Przy jednym zaznaczonym *vosotros* powtarzanie osoby jest poprawne. Przy trzech dostępnych kluczach zaproponuj „Ćwicz 3" albo zmianę filtrów. Przy zerze pokaż najbliższy termin lub brak pasujących materiałów. Nie zmieniaj samowolnie czasu ani poziomu.

#### Inne zdanie w quizie

Po błędzie w zdaniu A szukaj innego zatwierdzonego zdania B z tym samym `formIds[0]`, w tych samych filtrach. Uwzględnij również poprawki po akcencie lub pomocy. Jeśli po błędzie oceniono już inne zdanie z tym celem, wróć do A. W przeciwnym razie na jedną rundę podstaw za A niewybrane jeszcze B: najpierw nowe, potem terminowe, na końcu zaplanowane. W obrębie grupy wybierz najdawniej oceniane, potem ID. Nie podstawiaj zdania wymagającego własnej poprawki. Jeśli jedyne B jest już w planie, nie powielaj go ani nie usuwaj A. Bez kandydata pokaż A.

Przykład: po *teneis* w `madryt-demo-01.01` (hotel) pokaż `madryt-demo-01.04` (muzeum), o ile temat nie jest ograniczony do hotelu. **Oceniaj B, nie A.** Sukces na B przed terminem może jego datę tylko oddalić. A pozostaje do osobnego sprawdzenia w kolejnej rundzie; wyjaśnij to w podsumowaniu. Odmiana `tener.pres.2pl` w „Ćwicz" pozostaje bez zmian.

### Zapis bez podwójnych ocen i wznowienie

W Room utrwal plan z filtrami, kolejnością, wersjami treści i unikalnym identyfikatorem każdego wystąpienia `(sessionId, pozycja)`. Zachowaj indeks, fazę, sposób odpowiedzi, szkic wpisu z pozycją kursora, pomoc i stan książki. Stan książki to informacja, czy jest otwarta, oraz zbiór rozwiniętych osób; zbiór pusty (wszystkie zwinięte) różni się od zamkniętej książki. Oba stany muszą przetrwać zakończenie procesu. Przełączenie trybu działa tylko przed odkryciem lub sprawdzeniem. Po wznowieniu nie losuj ponownie ani nie pokazuj wcześniej ukrytej odpowiedzi.

W jednej transakcji sprawdź oczekiwane wystąpienie i fazę, dodaj próbę z unikalnym kluczem, zapisz stan powtórki oraz nową fazę. 👍/👎 przesuwa od razu. „Sprawdź" lub „Nie wiem" zapisuje ocenę i ekran wyniku; „Dalej" tylko przesuwa widok. Powtórzona komenda dla starego wystąpienia zwraca zapisany stan, bez oceny kolejnej karty. Przy błędzie zapisu nie przesuwaj widoku. Po wyłączeniu zgłoszonego pytania oznacz kwestionowaną próbę w historii jako nieważną, przywróć wcześniejszy stan tego klucza i wyklucz tę próbę ze statystyk. Przed pokazaniem lub wznowieniem nieocenionej pozycji sprawdź, czy nie wycofano treści ani nie zmieniono klucza odpowiedzi. Taką pozycję pomiń bez kary. Korekta tłumaczenia nie zmienia planu.

### Symulacja i testy odbioru

| Data | *hacer · indefinido · tú* | Stan po zdarzeniu |
|---|---|---|
| 26 marca | 👎, następnie osobna runda i samodzielne *hiciste* | Do poprawy, potem szczebel 1, termin 27 marca |
| 27 marca | 👍 bez pomocy | 1, termin 29 marca |
| 28 marca | Inne karty | Bez zmian |
| 29-30 marca | Brak sesji | Nadal na dziś, bez automatycznej kary |
| 31 marca | Poprawny wpis bez pomocy, dwa dni po terminie | 3, termin 9 kwietnia |
| 13 kwietnia | 👍 po wcześniejszym podejrzeniu rozwiązania | 0, do poprawy |
| 14 kwietnia | Samodzielne *hiciste* | 2, termin 17 kwietnia |

Dodatkowe wektory testowe:

- 12 pełnych tabel × 6 osób, brak ocen → 10 różnych czasowników, wszystkie osoby po 1 lub 2 razy, brak sąsiadujących identycznych osób. Te same dane, wersja, data, ustawienia i ziarno → identyczny plan.
- Jedna zaległa forma `hacer.pret.2sg`, filtr `2pl` → pozostaje zaległa poza zestawem. Zmień filtr na `2sg` → wraca, bez dodawania innych osób.
- Nowa karta, trzy samodzielne wpisy w terminie: 1, 3 i 14 marca 2027 → odstępy 2, 11 i 46 dni, termin 29 kwietnia, szczebel 5. Pomyłka 30 kwietnia i poprawa tego samego dnia → 3 dni.
- Nowa karta trafiona w wyborze z opcji → 1 dzień zamiast 2.
- Wpis ` HABÉIS   vuelto ` → trafienie. `consiguio` → błąd akcentu. `ano` zamiast `año` → inny błąd.
- Dwa „Sprawdź", zamknięcie procesu przed „Dalej" i wznowienie → jedna ocena, ten sam ekran wyniku, jeden termin.
- Dwie pełne zwykłe rundy tego samego zestawu z co najmniej 9 samodzielnymi trafieniami na 10 w każdej → zaproponuj jedną zmianę trudności. Rundy naprawcze, skrócone i test nie zastępują pełnych rund. Bez potwierdzenia filtry pozostają niezmienione.

## E · Dane, książka i import treści

**Jeden wpis o odmianie wystarcza do nauki.** Hasło *tener* z tłumaczeniem „mieć" i forma `tener.pres.2pl` z odpowiedzią *tenéis* dają jedną kartę „Ćwicz". Odpowiedź w myślach i wpisywanie korzystają z tego samego klucza. Dwa zdania o hotelu i muzeum z tą formą tworzą dwa oddzielne pytania w „Quizach", nie dwie kolejne karty odmiany. Książka pobiera wynik z tej samej formy. Ani wyjaśnienie, ani tekst zdania nie zastępują klucza odpowiedzi.

### Co zawiera paczka v1

„Biblioteka → Importuj" przyjmuje wklejony tekst lub plik UTF-8. Ten sam format obowiązuje dla materiałów własnych, pracy z dowolnym agentem i gotowej partii słownika. Nie trzeba zakładać kont ani wysyłać danych z telefonu. Import **dodaje lub proponuje poprawki**, nigdy nie zastępuje całej biblioteki.

| Pole | Znaczenie i zasady |
|---|---|
| `schemaVersion`, `locale` | Liczba `1` i tekst `es-ES`. To wersja formatu wymiany, nie wersja bazy telefonu. |
| `packId`, `titlePl`, `source` | Stały identyfikator zestawu, opis po polsku i pochodzenie. Przy większej partii `source` wskazuje wersję i identyfikator manifestu źródeł. Deklaracja nadawcy nie daje uprawnień do zatwierdzania. |
| `verbs` | Hasła: `id`, hiszpański bezokolicznik `lemma`, polskie znaczenie `pl`. Opcjonalne: `rank` od 1, `regularity` (`regular` lub `irregular`) i `pronominal` (wartość logiczna). |
| `forms` | Formy: `id`, `verbId`, `category`, `person`, niepusta lista `answers`. Pierwsza odpowiedź służy do prezentacji, wszystkie zatwierdzone są poprawne. |
| `exercises` | Pytania: `id`, poziom zdania `level` (A1-C2), `topic`, `formIds`, `es`, `pl` i `whyPl`. |
| `notes`, `builds`, `notApplicable` | Opcjonalne listy: notki o kategoriach, objaśnienia budowy i uzasadnione wyłączenia z tabeli. |
| `examples` | Opcjonalna lista przykładów: `id`, `verbId`, `formId`, `answer`, `es`, `pl`, `targetStart`, `targetEnd` oraz opcjonalne `register` i `whyPl`. Miejsce formy liczy się w znakach Unicode po NFC, od zera, z końcem tuż za formą. |

Trzy podstawowe listy są obowiązkowe, ale każda może być pusta. Przynajmniej jedna z siedmiu list musi zawierać wpis. W kolejnym zestawie można przekazać same ćwiczenia wskazujące wcześniejsze formy. Brak opcjonalnego pola nie kasuje poprzedniej wartości. Nieznana regularność lub pozycja w rankingu nie oznacza „regularny" ani „najrzadszy": w odpowiednim filtrze pokaż osobną grupę „brak danych".

#### Identyfikatory raz nadane pozostają stałe

- `packId` i `verbs[].id`: do 64 znaków, małe litery ASCII, cyfry, `-` i `_`, pierwszy znak alfanumeryczny. Zachowaj hiszpańską pisownię w `lemma`; np. ID `oir` nie zastępuje *oír*. Przy kolizji nadaj odrębny identyfikator, nie łącz haseł automatycznie.
- `formId` to `forms[].id`: połącz kropkami `verbId`, kod kategorii **bez początkowego `ind.`**, jeśli występuje, oraz `person`. Przykłady: `tener.pres.2pl`, `conseguir.pret.3sg`, `hablar.subj.impf.1sg`, `hablar.nf.ger.none`. Pełna wartość pola `category` zachowuje prefiks. Nie dopisuj rankingu, wersji, odpowiedzi ani nazwy paczki.
- `exerciseId` to `exercises[].id` do 96 znaków. Zalecany wzór: `madryt-demo-01.06`. Zachowaj go przy korekcie tekstu niezależnie od kolejności rekordów. Nowy kontekst lub zmiana formy docelowej to nowe pytanie, nie przeniesienie poprzednich wyników.

### Rejestr kategorii

| Grupa | Kody w kolejności prezentacji | Nazwy w tej samej kolejności |
|---|---|---|
| Indicativo — start | `ind.pres`, `ind.pret`, `ind.impf`, `ind.perf` | Presente; pretérito perfecto simple (indefinido); pretérito imperfecto; pretérito perfecto compuesto |
| Indicativo — dalsze | `ind.plup`, `ind.fut`, `ind.futperf`, `ind.cond`, `ind.condperf` | Pluscuamperfecto; futuro simple; futuro compuesto; condicional simple; condicional compuesto |
| Subjuntivo | `subj.pres`, `subj.perf`, `subj.impf`, `subj.plup` | Presente; pretérito perfecto compuesto; imperfecto; pluscuamperfecto |
| Imperativo | `imp.aff`, `imp.neg` | Polecenie; zakaz, łącznie z *no* |
| Nieosobowe | `nf.ger`, `nf.part` | Gerundio; participio w formie słownikowej |
| Konstrukcje | `peri.ir_a`, `peri.estar_ger`, `peri.acabar_de` | *Ir a + infinitivo*; *estar + gerundio*; *acabar de + infinitivo*. Pomocnicze w presente de indicativo. |

W tabeli wszystkich czasów zakładka **Oznajmujący** obejmuje obie grupy Indicativo (9 kategorii), **Łączący** grupę Subjuntivo (4), a **Inne** Imperativo, formy nieosobowe i konstrukcje (7).

Zwykłe osoby to `1sg` (*yo*), `2sg` (*tú*), `3sg` (*él, ella, usted*), `1pl` (*nosotros/as*), `2pl` (*vosotros/as*) i `3pl` (*ellos, ellas, ustedes*). W poleceniach nie ma `1sg`, a etykiety trzeciej osoby to *usted* i *ustedes*. Obie formy nieosobowe wymagają `person: "none"`; interfejs nie losuje zaimka. Warianty *hablara* i *hablase* należą do `answers` jednej formy, nie do dwóch kategorii.

Rejestr przechowuje kod, nazwę, grupę, kolejność, dopuszczalne osoby oraz oznaczenie konstrukcji z *haber* dla filtrów. Rozszerzając go, aktualizuj razem schemat, reguły ID i testy, nigdy znaczenie istniejącego kodu. Starszy czytnik zatrzymuje nieznany kod i sugeruje aktualizację. Wypełnianie istniejących kategorii nowym materiałem nie wymaga aktualizacji aplikacji.

Na pełne hasło przypada najwyżej **108 pozycji**: 16 kategorii po 6 osób, 2 po 5 oraz 2 nieosobowe. To maksymalnie 216 000 pozycji dla 2 000 haseł, nie obietnica tylu poprawnych form. Odlicz potwierdzone wyjątki `notApplicable` (`verbId`, `category`, `person`, `reasonPl`). Wyjątku nie twórz dla brakującej odpowiedzi ani dla osoby wykluczonej samą definicją kategorii. Pokazuj oddzielnie „nie dotyczy", „brak danych" i „oczekuje na sprawdzenie".

### Jedna luka i kilka poprawnych odpowiedzi

`es` zawiera dokładnie jeden ciąg `___` i żadnych innych znaków podkreślenia. Do luki musi wejść pełna odpowiedź, np. *os levantáis* albo *habéis vuelto*, bez dopisywania zaimka podmiotowego. `pl` tłumaczy gotowe zdanie, `whyPl` uzasadnia wybór. W podglądzie zastąp lukę kolejno każdą dopuszczalną odpowiedzią. Jeżeli choć jeden wariant nie pasuje do składni lub tłumaczenia, popraw kontekst przed publikacją.

Pierwszy element `formIds[0]` wskazuje cel dla filtrów, książki i szukania kolejnego zdania. Dalsze ID mogą wskazywać inne kategorie tego samego hasła i osoby. Gdy polecenie narzuca kategorię, oceniaj tylko `answers` celu. Bez tej wskazówki akceptuj sumę odpowiedzi wszystkich wskazanych form. Nie przyznawaj za to wyników w „Ćwicz".

Podczas oceniania usuń spacje brzegowe, zamień ciągi białych znaków na pojedyncze spacje, sprowadź tekst do małych liter dla `es-ES` i postaci Unicode NFC. Najpierw sprawdź dokładne trafienie w **dowolny** zaakceptowany wariant. Następnie odróżnij inną znaną formę tego hasła od zwykłego braku akcentu zgodnie z B03; uproszczone porównanie nigdy nie wystarcza do zaliczenia. Nie usuwaj tyldy z *ñ* ani dwóch kropek z *ü*. Jeśli wpisana forma występuje w innym miejscu tabeli, pokaż kontrast, np. *hablo* i *habló*. Tymi uproszczeniami nie porównuj identyfikatorów.

Domyślnie pokaż kategorię oraz osobę, o ile dotyczy. Osobno zatwierdź lokalnie, czy można ukryć kategorię, a następnie także osobę. Przykład *¿Vosotros ya ___ de la excursión a Toledo?* z kluczem *habéis vuelto* pozostaw z podanym *perfecto compuesto*: samo *ya* nie wyklucza innych interpretacji. Jeśli po zmianie treści lub klucza mogą zmienić się dopuszczalne odczytania, przywróć podpowiedzi do ponownej oceny.

### Książka: notka wspólna i budowa konkretnej formy

Jedna notka na `category` zawiera sens (`meaningPl`), wskazówki (`cuesPl`), pułapkę (`pitfallPl`), kontrast (`contrastPl`) i co najmniej dwa różne pełne przykłady `examples` z `es`, `pl`, `whyPl`. Nie mają luk ani harmonogramu powtórek. Format v1 nie wskazuje wyróżnianej formy w `es` ani polskiego znaczenia pojedynczych form; ich dodanie wymaga osobnej zmiany formatu. Nie powielaj notki w każdym haśle.

Jeden obiekt z `builds` objaśnia jedną z odpowiedzi danej formy:

```json
{
  "formId": "conseguir.pret.3sg",
  "answer": "consiguió",
  "rulePl": "W trzeciej osobie indefinido zmień e na i. Odrzuć -ir i dodaj -ió.",
  "blocks": [
    {"op": "keep", "text": "cons"},
    {"op": "replace", "from": "e", "to": "i"},
    {"op": "keep", "text": "gu"},
    {"op": "remove", "text": "ir"},
    {"op": "add", "text": "ió"}
  ]
}
```

Czytaj bloki od lewej, sklejając dwa napisy bez domyślnych separatorów. `keep` dokłada `text` do obu, `remove` tylko do wejścia, `add` tylko do wyniku, a `replace` odpowiednio `from` i `to`. Wejście musi odtwarzać *conseguir*, wynik *consiguió*. Porównuj po normalizacji Unicode NFC z zachowaniem akcentów i spacji. `answer` musi należeć do `answers` wskazanej formy. Dla *habéis vuelto* można dodać `"habéis "` i zastąpić `"volver"` przez `"vuelto"`. Nie wymuszaj sztucznego rozkładu *fui*: bez sprawdzonej budowy pokaż tylko wynik i oznacz brak objaśnienia.

### Import: od podglądu do zatwierdzenia

1. **Odczyt lokalny.** Limit v1: 5 MiB na paczkę w UTF-8. Większą bibliotekę dziel na partie, najpierw hasła i formy, potem zależne zdania. Odrzuć błędne kodowanie, powtórzone nazwy pól, dodatkowy tekst poza obiektem JSON i nieobsługiwaną wersję. Wyświetlaj tekst dosłownie, nie wykonuj zawartości ani nie pobieraj wskazanych źródeł.
2. **Struktura.** [Kontrakt JSON Schema Draft 2020-12](paczka-v1.schema.json) określa typy, dozwolone pola, limity, kody, poprawne osoby i kształt luki. Sprawdzaj te same warunki na telefonie bez sieci. Nieznane pola, w tym próba przesłania statusu zatwierdzenia lub wyników, blokują import.
3. **Spójność.** Sprawdź unikatowość kluczy wewnątrz każdej listy, zgodność ID z polami, warianty odpowiedzi bez powtórzeń po normalizacji, reguły bloków i odwołania do tej paczki lub aktywnej biblioteki. Kolejność rekordów nie ma znaczenia. Nie przyjmuj jednocześnie formy i wyłączenia tej samej pozycji. Brakujące odwołanie blokuje całość, np. `exercises[5].formIds[0] · madryt-demo-01.06 · brak ir.impf.2sg`. Raport można skopiować bez historii ucznia.
4. **Podgląd.** Zlicz osobno nowe, zmienione, identyczne i konfliktowe wpisy każdego rodzaju. Pokaż źródło, wartości przed i po, pełne zdania oraz zależności dotknięte korektą. Błąd blokujący nie zapisuje niczego. Poprawna paczka może zostać zachowana jako szkic; dotychczasowa nauka nadal działa. Wznowienie importu po zamknięciu aplikacji otwiera szkic, nie publikuje go.
5. **Zatwierdzenie.** Sprawdź znaczenie, odmianę, akcenty i kontekst na podstawie wiarygodnego źródła lub własnej weryfikacji. Wymagane jest świadome zatwierdzenie na telefonie, nie usługa AI. Można przyjąć całą sprawdzoną partię naraz. Brak decyzji lub nierozwiązany konflikt wyklucza publikację; popraw szkic i ponów kontrolę albo odrzuć go bez zmiany biblioteki.

#### Jak rozstrzygać różnice

| Sytuacja | Decyzja |
|---|---|
| Ten sam klucz i treść | Pomiń. Kolejność pól obiektu i rekordów w paczce nie ma znaczenia. |
| Ten sam klucz, korekta tłumaczenia | Pokaż zmianę; po akceptacji zachowaj wyniki. Zachowaj kolejność odpowiedzi, odwołań, przykładów i bloków. |
| Różne ID, identyczne zdanie i cel | Pokaż potencjalną kopię. Nie twórz drugiej kolejki automatycznie. Nie łącz różnych haseł tylko dlatego, że oba dają *fui*. Jeżeli zmienia się tożsamość hasła lub cel pytania, wymagaj nowego ID. |
| Zmieniona sprawdzona odpowiedź lub kolizja z wyjątkiem | Osobny konflikt. Pozwól pozostawić stan dotychczasowy albo świadomie zastąpić go po sprawdzeniu. Ponownie sprawdź zależne pytania i objaśnienia; niespójny zestaw nie może wejść do nauki. |

Jeśli błąd dotyczy **samej treści już ocenionej** i użytkownik unieważnia próbę, zastosuj regułę z D. Sama aktualizacja słownika nie przepisuje historii. W jednej transakcji Room porównaj wersję biblioteki z tą z podglądu. Jeśli zaszła zmiana, przerwij zapis i odśwież różnice. W przeciwnym razie zapisz nowe wersje, powiązania, decyzje i dziennik zmiany. Awaria nie może pozostawić połowy paczki. Powtórne stuknięcie „Zatwierdź" dla tego samego szkicu zwraca wynik pierwszego zatwierdzenia. Identyczny import bez zmian nie dodaje wpisu do cofnięcia. Starsza paczka nie zastępuje późniejszej ręcznej korekty bez wyraźnej zgody.

### Model logiczny Room i cofanie

| Obszar | Klucze i odpowiedzialność |
|---|---|
| Słownik | `Verb(id)`, `Category(code)`, `Form(id)` z unikatową trójką `(verbId, category, person)`, `Answer(formId, position)`, `NotApplicable(verbId, category, person)`. Indeksy na lemacie, randze i znormalizowanej odpowiedzi. |
| Quiz | `Exercise(id)`, `ExerciseForm(exerciseId, position, formId)` z kluczem `(exerciseId, position)` i unikatową parą pytanie-forma. Odwrotny indeks po `formId`. Lokalne zgody na ukrywanie wskazówek dotyczą konkretnej wersji. |
| Książka | `Note(category)`, `NoteExample(category, position)`, `Build(formId, answer)` i uporządkowane bloki przypisane do budowy. |
| Zmiany | `Draft`, `ImportBatch(batchId, packId, source, …)`, `Change(batchId, rodzaj, klucz, przed, po)`. `packId` grupuje poprawki; lokalny `batchId` odróżnia zatwierdzenia. |
| Wyłączenia | `PracticeExclusion(rodzaj, id)` dla hasła lub formy. To ustawienie właściciela, odrębne od aktywności treści: nie występuje w paczce, a import ani cofnięcie go nie zmieniają. |
| Nauka | Stan powtórek, sesje i próby odwołują się do stabilnych ID, nie do numerów wierszy importu. Szczegóły w rozdziale o powtórkach. |

W v1 cofaj zmiany treści od najnowszej. Jeśli po imporcie ręcznie poprawiono wpis, przed wycofaniem importu trzeba najpierw cofnąć tę poprawkę. Pokaż skutki przed potwierdzeniem. Przywróć poprzednie wersje w jednej transakcji; wpisy bez poprzednika oznacz jako nieaktywne. Nie usuwaj kaskadowo ocen ani terminów. Wycofana karta nie wchodzi do kolejki, a przywrócenie tej samej umiejętności przywraca jej historię. Sesja pamięta wersję klucza: nieocenione pytanie wycofane lub ze zmienionym kluczem pomiń bez kary. Nie przeliczaj wstecz ocenionych prób.

**Próba odbioru:** w pustej bibliotece po zatwierdzeniu przykładu madryckiego jest 6 haseł, 8 kart odmiany i 10 quizowych zdań. Ponowienie nic nie zmienia. Osiem nowych zdań wskazujących istniejące formy daje 18 pytań i nadal 8 kart. Cofnięcie przywraca 10 pytań, ale zostawia wykonane próby. Osobno sprawdź pełną kopię na czystej instalacji: w przeciwieństwie do paczki treści musi odtworzyć także ustawienia, historię, stan sesji i terminy powtórek.

## F · Skąd wziąć 2 000 czasowników i jak sprawdzić ich odmianę

**Zacznij od dostarczonych 12 tabel w jednym czasie, nie od 2 000 niepewnych haseł.** Równolegle przygotuj na komputerze ranking kandydatów. Korpus, czyli zbiór tekstów lub transkrypcji, odpowiada na pytanie „które czasowniki często występują w tej próbce?". Nie rozstrzyga, jak odmienić każdy z nich, co znaczy po polsku ani czy nadaje się do ćwiczenia w danej sytuacji.

Proponowana nazwa filtra to **„Częstość w wybranych źródłach"**, nie „2 000 najczęstszych w rozmowach w Hiszpanii". `es-ES` oznacza docelową odmianę języka ćwiczeń, a nie pochodzenie każdego nagrania. Poniżej jest plan przygotowania materiału na podstawie dokumentacji wydawców. Nie wykonano zliczeń na korpusach; liczba haseł po weryfikacji pozostaje do zmierzenia.

### Dwa źródła o różnych zaletach

| Źródło i wybór danych | Co wnosi | Co może zniekształcić wynik |
|---|---|---|
| [Språkbanken: COR92](https://sprakbanken.se/en/resources/cor92), plik XML skompresowany bzip2, aktualizacja 2017-11-10, **CC BY 4.0** | Transkrypcje nagrań z lat 1991-1992: rozmowy prywatne, ale też wykłady, radio i telewizja. Wydawca podaje 1 200 830 tokenów. | Dawne słownictwo. Wydawca wprost zaznacza brak informacji o reprezentowanych odmianach hiszpańskiego. Opracowanie zbioru w Madrycie nie dowodzi, że wszyscy mówiący pochodzą z Hiszpanii. |
| [CLARIN ERIC: ParlaMint.ana 5.0](https://hdl.handle.net/11356/2005), następca wydania 4.1, wybierz **ParlaMint-ES.ana.tgz** i tylko reprezentację CoNLL-U, **CC BY 4.0** | Hiszpańska izba niższa, styczeń 2015 – luty 2023. Oznaczone słowa, lematy i części mowy. [Statystyka wydania 4.1, wiersz ES](https://raw.githubusercontent.com/clarin-eric/ParlaMint/v4.1/Build/Metadata/ParlaMint-overview-stats.tsv) | Debata parlamentarna to mowa formalna. Czasowniki dotyczące głosowania i legislacji mogą wyprzedzać codzienne czynności. Nie łącz automatycznie z osobnymi zbiorami regionalnymi ES-CT, ES-GA i ES-PV. |

**Prostsza próba techniczna:** [UD Spanish-GSD](https://github.com/UniversalDependencies/UD_Spanish-GSD) udostępnia już oznaczone części `train`, `dev` i `test`. Do samego liczenia, bez oceny modelu, można wziąć wszystkie trzy razem. [Opis](https://universaldependencies.org/treebanks/es_gsd/index.html) podaje CC BY-SA 4.0, blogi, wiadomości, recenzje i teksty wiki oraz automatyczne, niesprawdzone ręcznie lematy. [Statystyka VERB](https://universaldependencies.org/treebanks/es_gsd/es_gsd-pos-VERB.html) wykazuje 2 270 lematów, nie 2 270 gotowych haseł. To oddzielny eksperyment, nie zastępstwo rankingu rozmów.

Do porównania przydadzą się [UD Spanish-COSER](https://universaldependencies.org/treebanks/es_coser/index.html) z mową wiejską (CC BY-SA 4.0; [tylko 210 lematów VERB w opublikowanej statystyce](https://universaldependencies.org/treebanks/es_coser/es_coser-pos-VERB.html)) oraz prasowy [UD Spanish-AnCora](https://universaldependencies.org/treebanks/es_ancora/index.html). W opisie AnCora nagłówek wskazuje CC BY 4.0, ale tekst wspomina licencję GNU i wymogi cytowania. Do wyjaśnienia z dostawcą pomiń te dane w paczce. Nie traktuj prasy jako próbki spontanicznych rozmów.

### Powtarzalne przygotowanie na komputerze

Wystarczy lokalny warsztat do obróbki tekstu, np. Python, obsługa XML, tabel TSV i JSON oraz hiszpański model językowy do analizy gramatycznej. Aplikacja w Kotlinie ma tylko sprawdzić i wczytać gotowe paczki. Na telefon nie przenoś transkrypcji, narzędzi ani modeli.

**Miejsce i podział ról.** Narzędzie leży w `tools/content-factory/`, poza projektem Androida. Pobrane źródła i treści przeznaczone tylko dla właściciela trafiają do `private-data/`, które Git pomija; w `content/` jest wyłącznie treść własna. Formy i bloki budowy tworzy silnik reguł, a otwarte zbiory służą do ich niezależnego porównania. AI przygotowuje szkice znaczeń, zdań i objaśnień, nigdy klucz odpowiedzi.

1. **Zamroź wejście.** Zachowaj niezmienione archiwa, warunki użycia i sugerowany sposób cytowania. Nadaj każdemu źródłu krótki identyfikator, zapisz datę pozyskania, rozmiar i SHA-256. Sprawdź zawartość po rozpakowaniu. Zmiana pliku pod tym samym adresem wymaga nowego wydania rankingu.
2. **Wyodrębnij wypowiedzi.** W COR92 najpierw obejrzyj strukturę XML na kilku dokumentach. Zachowaj granice dokumentów. Porównaj początek, środek i koniec próbki z wejściem, zwłaszcza interpunkcję i akcenty. Zapisz regułę wybierania treści wypowiedzi, odrzucania metadanych i łączenia fragmentów. Jeżeli nie potrafisz odróżnić wypowiedzi od opisów, zatrzymaj ten etap. Nie zgaduj nazw znaczników.
3. **Oznacz słowa.** Dla tekstu COR92 zastosuj lokalnie [Stanza, model hiszpański](https://huggingface.co/stanfordnlp/stanza-es) i [etapy](https://stanfordnlp.github.io/stanza/pipeline.html) `tokenize → mwt → pos → lemma`. Dzielą tekst na zdania i słowa, rozwijają tokeny wielowyrazowe, oznaczają części mowy i podają formy słownikowe. Zapisz wersję programu, dokładny pakiet i sumy plików modelu. W ParlaMint użyj gotowych oznaczeń, nie analizuj ponownie tych samych wypowiedzi.
4. **Zapisz robocze TSV w UTF-8, normalizacja Unicode NFC.** Jeden wiersz na słowo: `sourceId, documentId, sentenceId, wordId, surface, lemma, upos, features`. Kluczem jest pierwsza czwórka. W [CoNLL-U](https://universaldependencies.org/format.html) bierz wiersze z całkowitym ID; pomijaj komentarze, zakresy typu `3-4` i puste węzły typu `5.1`. Powtarzające się klucze to błąd wejścia. Nie usuwaj powtórzeń wypowiedzianych przez rozmówcę tylko dlatego, że mają identyczną treść.
5. **Rozstrzygnij wyjątki i przelicz.** Druga tabela TSV przechowuje klucz słowa, pierwotną analizę, zmianę lub wykluczenie, powód i decyzję redakcyjną. Nakładaj ją przed każdym zliczeniem, zamiast ręcznie poprawiać wynik końcowy. Błędny klucz po zmianie wydania wymaga ponownej kontroli.

### Co liczymy jako jeden czasownik

Bierz słowa z `UPOS` równym **`VERB` lub `AUX`**. Sumuj oba użycia tego samego lematu, zachowując też osobne liczniki. *Tengo*, *tienes*, *tenéis* zasilają *tener*. W *hemos vuelto* policz jedno *haber* i jedno *volver*, bez trzeciego wpisu za całość. Pominięcie `AUX` zaniżyłoby m.in. pozycję *ser*. Sprowadź lemat do małych liter; nie usuwaj akcentów, `ñ` ani `ü`. Brak lematu, urwany wyraz lub podejrzaną końcówkę skieruj do sprawdzenia. Nie licz rzeczownika *el poder* ani przymiotnika tylko dlatego, że przypomina imiesłów.

- **Niejednoznaczność:** *fui a casa* → *ir*, *fui camarero* → *ser*. Jedno wystąpienie daje najwyżej jeden głos. Gdy kontekst nie rozstrzyga, odłóż je do wyjaśnienia i raportuj wykluczenie. Wyszukiwanie w telefonie działa odwrotnie: *fui* ma prowadzić do obu haseł.
- **Zaimki:** *me levanto*, *levantarse* i *levántate* mogą dotyczyć tej samej rodziny. Nie obcinaj mechanicznie `se`: *se venden pisos* nie uzasadnia nowego hasła *venderse*. Sprawdź też *dímelo* → *decir*, nie *dime*. [Dokumentacja ParlaMint-ES](https://raw.githubusercontent.com/clarin-eric/ParlaMint/v4.1/Samples/ParlaMint-ES/README.md) opisuje błędy wcześniejszej analizy przy dwóch zaimkach doczepionych do czasownika. To przypadek do sprawdzenia również w wybranym wydaniu.
- **Jednostka rankingu:** utrzymuj osobny redakcyjny `familyId`. Zwykle grupuj według podstawowego bezokolicznika. Dla czasowników wyłącznie zaimkowych zachowaj postać słownikową, np. *arrepentirse*. *Ir* i *irse* mogą mieć różne `verbId`, tłumaczenia i karty, ale nie zajmują dwóch miejsc w celu 2 000. W podstawowej paczce wybierz jeden reprezentatywny wariant na rodzinę. Dodatkowe warianty oznacz `pronominal` zgodnie z użyciem, udostępniaj jako uzupełnienie bez własnej pozycji `rank`.

**Kontrola na własnej miniaturze:** *He ido a casa. Fui a casa. Fui camarero. Me he ido.* Po połączeniu *irse* z *ir* oczekuj `ir = 3`, `haber = 2`, `ser = 1`, łącznie sześć słów czasownikowych. Żadne *me* nie tworzy hasła. Następnie oceń ręcznie po 100 trafień i 100 losowych słów odrzuconych przez filtr części mowy z każdego źródła. Zapisz błędy przypisania i pominięcia osobno. Błąd systematyczny, np. gubienie zaimków, wymaga korekty reguły i powtórzenia próby.

### Jak policzyć kolejność

Dla każdego źródła policz `n` — wystąpienia rodziny i `N` — wszystkie przyjęte słowa `VERB` oraz `AUX` **przed** wyborem pierwszych 2 000. Zapisz też liczbę różnych dokumentów. Brak wystąpień rodziny daje zero, ale brak całego źródła lub `N = 0` blokuje obliczenie. Proponowane wagi 70% dla COR92 i 30% dla ParlaMint uprzywilejowują różnorodność sytuacji. To decyzja dydaktyczna, nie zmierzony udział rozmów w życiu ucznia.

**Wynik na 10 000 wystąpień czasownikowych** = `10 000 × (0,7 × nC/NC + 0,3 × nP/NP)`. Nie dodawaj surowych liczników: większy zbiór przesądziłby o wyniku.

| Przykład fikcyjny | COR92, NC = 1 000 | ParlaMint, NP = 10 000 | Wynik |
|---|---:|---:|---:|
| *ir* | 10 | 10 | 73 |
| *tener* | 8 | 20 | 62 |
| *votar* | 1 | 60 | 25 |

Sortuj malejąco bez zaokrąglania, np. według całkowitej `7 × nC × NP + 3 × nP × NC`. Przy remisie preferuj więcej dokumentów COR92, następnie rosnąco stały `familyId` w ASCII. Tabela wynikowa TSV zawiera identyfikator, oba zestawy liczników, mianowniki, rozproszenie, wynik, pozycję i decyzję o włączeniu. Sprawdź, czy sumy liczników dają odpowiednie `N`.

Obejrzyj ręcznie kandydatów poświadczonych tylko w jednym dokumencie, występujących wyłącznie w debatach oraz po 20 miejsc przed i za każdym progiem. Porównaj kolejność z wariantem 50/50. Jeśli specjalistyczny termin ustąpi miejsca codziennemu czasownikowi, odnotuj powód i zachowaj oryginalne pozycje `rank` z lukami. Gdy kandydatów zabraknie, pokaż faktyczny stan i zaplanuj nowe źródło, zamiast uzupełniać listę wymyślonymi pozycjami.

### Oddzielny klucz odpowiedzi i polska redakcja

Przygotuj własne wzorce `-ar`, `-er`, `-ir`, reguły zmian tematu i pisowni oraz tabelę wyjątków powiązanych z osobą i kategorią. Sprawdź reguły w planie Instituto Cervantes, dział 9: [A1-A2](https://cvc.cervantes.es/ensenanza/biblioteca_ele/plan_curricular/niveles/02_gramatica_inventario_a1-a2.htm) i [B1-B2](https://cvc.cervantes.es/ensenanza/biblioteca_ele/plan_curricular/niveles/02_gramatica_inventario_b1-b2.htm). Wyniki porównaj na komputerze z trzema zbiorami: angielskim Wikisłownikiem w postaci danych [Kaikki](https://kaikki.org/dictionary/Spanish/index.html) (CC BY-SA i GFDL), leksemami [Wikidata](https://www.wikidata.org/wiki/Wikidata:Licensing) (CC0) i [Verbecc](https://github.com/bretttolbert/verbecc). Verbecc deklaruje LGPL-3.0, ale nagłówki jego plików z odmianami podają GPL 2 lub nowszą, więc służy wyłącznie do porównania. Potrafi też przewidywać wzorzec nieznanego czasownika; taka prognoza nie potwierdza poprawności. Zgodność zbiorów nie jest dowodem, bo mogą mieć wspólne pochodzenie, a każdy zawiera błędy. Nie kopiuj tabel do aplikacji. Słownik RAE odrzuca automatyczny odczyt i służy do ręcznego rozstrzygania. Rozbieżności rozstrzygaj ręcznie z osobą znającą hiszpański z Hiszpanii.

**Zasady użycia źródeł.** Rejestr w narzędziu zapisuje dla każdego źródła pochodzenie, adres, licencję, wersję i dozwolone operacje. Bez zapisanej zgody na daną operację albo bez znanej wersji narzędzie odmawia użycia. Dwa zbiory z tego samego pochodzenia, np. Wikisłownik i jego kopia w Kaikki, liczą się jako jedno źródło.

| Zakres | Przypadki kontrolne |
|---|---|
| 9 kategorii *indicativo* | *conseguí / consiguió / conseguisteis / consiguieron*; *vosotros habéis vuelto* wobec *ustedes han vuelto*. Sprawdzaj osobno *haber* i nieodmienny imiesłów. |
| 4 *subjuntivo* | Jedno `answers` dla *hablara / hablase*; w złożonym również *hubiera hablado / hubiese hablado*. |
| 2 polecenia | Bez `1sg`; *levantaos / no os levantéis*. Dla `3sg` i `3pl` wyświetlaj *usted / ustedes*. |
| 2 formy nieosobowe | `person: none`; np. *volviendo*, *vuelto*. Nie twórz sześciu kopii. |
| 3 konstrukcje | Pomocnicze w teraźniejszym: *voy a salir*, *estoy leyendo*, *acabo de llegar*. Sprawdź oba dopuszczone położenia zaimka, np. *me voy a levantar / voy a levantarme*. |

Nie mieszaj znaczeń w jednej odpowiedzi. Dla *haber* jako czasownika pomocniczego w `ind.pres` i `3sg` ucz *ha*. Bez osobnej wskazówki nie dopisuj egzystencjalnego *hay* jako wymiennego wariantu; pokaż je w kontrastowym przykładzie.

Dla każdego hasła zapisz własną krótką glosę po polsku, np. *quedar con alguien* — „umówić się z kimś, spotkać się z kimś", *quedarse* — „zostać". Przykład własny: *Ayer quedé con Ana y fuimos al cine.* → „Wczoraj spotkałem się z Aną i poszliśmy do kina". Wyjaśnienie: dwa zamknięte wydarzenia. Zadbaj o zgodność znaczenia z glosą. W quizie sprawdź wszystkie uzupełnienia luki; jeśli inne czasy też pasują, podaj kategorię lub doprecyzuj sytuację. Zdania od AI są szkicami. Brak zdania nie blokuje karty odmiany.

### Wydania i warunki odbioru

| Liczba rodzin | Proponowany warunek przejścia |
|---:|---|
| 12 (demo) | 12 haseł demonstracyjnych, bez fikcyjnych rang. Pełne *indefinido*, sześć osób, 72 sprawdzone pozycje dla czasowników osobowych. |
| 25 (zestaw wzorcowy) | 12 haseł demonstracyjnych oraz *ser, estar, ir, haber, producir, pedir, dormir, decir, levantarse, ponerse, oír, leer, volver*. Wszystkie 20 kategorii, najwyżej 2 700 pozycji, bez rang. Najpierw służy do testów silnika, nie do nauki. |
| 100 | Ranking, polskie znaczenia i cztery kategorie startowe. |
| 500 | Rozszerz *indicativo* do dziewięciu kategorii. Ręczny przegląd całości, budowy i notek. |
| 1 000 | Dodaj cztery *subjuntivo*, polecenia i formy nieosobowe. Przetestuj każdą rodzinę wyjątków na pełnych tabelach wzorcowych. |
| 2 000 | Dołącz trzy konstrukcje, rozlicz wszystkie 20 kategorii. Sprawdź wszystkie warianty, nietypowe akcenty i ograniczenia osób, ponów kontrolę wcześniejszych haseł i test odtworzenia wydania. |

Na jedną podstawową pozycję słownika przypada najwyżej `(9 + 4 + 3) × 6 + 2 × 5 + 2 = 108` miejsc, więc 216 000 dla 2 000 pozycji, **nie gwarantowanych kart**. Raportuj zatwierdzone / (planowane – uzasadnione `notApplicable`). Przykład: 2 400 planowanych, 6 wyłączeń i 2 390 zatwierdzonych daje 2 390/2 394, czyli cztery braki. Nieznana forma nie jest wyłączeniem. Oddzielnie licz objaśnienia, notki i zatwierdzone zdania.

Dla większych wydań sprawdzaj automatycznie wszystkie rekordy, ręcznie wszystkie wyjątki i co najmniej 20 losowanych pełnych tabel regularnych z nowej partii. Błąd wzorca wstrzymuje całą zależną grupę do ponownej kontroli. Bloki muszą odtworzyć odpowiedź z akcentami; konflikt ID, niewłaściwa osoba, nieznane źródło lub nierozstrzygnięty klucz blokują wydanie wadliwej partii. Zachowaj ziarno losowania.

### Ślad pochodzenia i udostępnianie

Trzymaj zatwierdzone hasła, formy i zdania w osobnych roboczych zbiorach JSONL, po jednym obiekcie na wiersz. Osobna ewidencja łączy ID rekordu z rodziną, wzorcem, źródłami, autorem, datą i wynikiem kontroli. Manifest JSON wydania zawiera `releaseId`, `inputs` (cytowanie, URL, wersja, licencja, data, SHA-256), `tools`, `model`, `rulesVersion`, `weights`, `exclusions`, `review`, `coverage` i `outputs` (identyfikatory paczek, zależności, sumy kontrolne). W paczce v1 pole tekstowe `source` wskazuje `releaseId`; nie dodawaj technicznych kolumn do schematu importu. Dziel materiał według haseł lub kategorii na paczki do 5 MiB. Najpierw wczytaj hasła z formami, później zależne od nich zdania. Z tych samych wejść odtwórz identyczne paczki UTF-8 w ustalonej kolejności. Ponowny import nie może mnożyć rekordów ani zmieniać postępów.

Do prywatnej nauki zachowaj dowody pochodzenia już od początku. Przed udostępnieniem, również bezpłatnym, dołącz autorów i cytowania wydawców, odnośniki do źródeł i licencji, zachowane informacje o prawach oraz opis zmian: selekcji, lematyzacji, ważenia i własnej redakcji. Sprawdź oddzielnie prawa do danych, narzędzi, tłumaczeń i przykładów. Dla adaptacji materiału CC BY-SA uwzględnij obowiązek udostępniania na tych samych warunkach; przy niejasnym zakresie zbuduj ponownie ranking bez tego źródła. Jeśli nie masz potwierdzonych praw do dystrybucji, udostępnij samą aplikację z własną paczką demonstracyjną. Nie kopiuj bazy ConjuGato, cudzych objaśnień ani wypowiedzi z korpusu.

**SpanishDict.** Właściciel może sprawdzać w nim pojedyncze formy w przeglądarce. [Regulamin](https://www.spanishdict.com/company/tos) zakazuje automatycznego pobierania i kopiowania, ale według informacji właściciela wydawca zgodził się na skrypt do użytku prywatnego i niezarobkowego. Skrypt pobiera powoli i zatrzymuje się przy odmowie serwisu. Skrypt i pobrane treści zostają w `private-data/`, z oznaczeniem pochodzenia: nie trafiają do repozytorium, `content/` ani do udostępnianej aplikacji.

**Nie dopasowuj rankingu do demonstracji.** Po przygotowaniu właściwego słownika zachowaj stabilne ID wspólnych haseł. Pozycje próbne spoza rankingu mogą zostać osobnym zestawem bez rangi. W liczniku celu uwzględniaj tylko unikatowych reprezentantów rodzin z aktualnego wydania, a nie wszystkie wpisy użytkownika. Przepisz jawnie decyzje o nieużywanych wariantach i zatwierdzone zmiany znaczenia. Nie usuwaj lokalnej historii.

## G · Implementacja, kopie i przyszła wtyczka

### G01. Architektura dla jednego właściciela

**Zacznij od jednego modułu aplikacji.** Granice pakietów i czyste funkcje są ważniejsze od liczby modułów Gradle. Bez backendu, kont, synchronizacji w tle i uruchamiania modeli w telefonie. Nie buduj przeglądarki osadzającej prototyp. Z prototypu bierz zachowanie, nie traktuj jego demonstracyjnej pamięci sesji jako architektury docelowej.

```text
Ekrany Compose    Dzisiaj / Ćwicz / Książka / Quizy / Poradnik / Biblioteka / Postępy
        ↓ zdarzenia                          ↑ niezmienny stan ekranu
ViewModel         rozpocznij · oceń · wznów · sprawdź paczkę · zatwierdź
        ↓                                    ↑ Flow
Domena Kotlin     ocena wpisu · plan serii · SRS · rozkład · kontrola treści
        ↓
Repozytoria       biblioteka · sesje · terminy · import · ustawienia · kopie
        ↓
Room              dane wymagające spójnego zapisu, zatwierdzenia i historii
DataStore         wybór motywu i preferowany tryb, nie karta ani wynik
Selektor Androida odczyt/zapis wyłącznie pliku wybranego przez właściciela
```

- **Kierunek zależności.** Reguły nie importują Androida, Compose, Room ani typów pliku wejściowego. Ekrany nie uruchamiają SQL ani tasowania. Repozytorium tłumaczy model trwały na domenowy. DTO importu nie są encjami bazy. Zależności przekazuj konstruktorami; jeden kontener tworzony z aplikacją wystarczy.
- **Wstrzykiwane zależności.** Zegar, lokalna strefa, generator ID i źródło losowości umożliwiają odtworzenie testu. Przetrwalność sesji wynika z listy wylosowanych wystąpień w Room, a nie wyłącznie z ziarna. Zmiana heurystyki nie modyfikuje sesji w toku.
- **Stan jednej próby.** Rozdziel pytanie, odsłonięcie bez wyniku, sprawdzony wpis oraz koniec. Zapamiętaj identyfikator sesji i pozycję, stan pomocy, treść i wersję odpowiedzi, widoczny zaimek, wersję algorytmu, tryb, szkic, kursor i stan książki. Przywracaj po zamknięciu procesu z Room. Zapisz szkic na bieżąco poza wątkiem UI; nowsza wersja zastępuje starszą, przejście dalej nie może odtworzyć starego wpisu. `SavedStateHandle` to pomoc przy odtwarzaniu interfejsu, nie magazyn historii.
- **Granica transakcji.** Wynik, zmiana harmonogramu i faza sesji należą do jednego zapisu. Domyślny tryb aplikacji w DataStore nie zastępuje sposobu odpowiedzi w otwartej sesji. Preferencja zmieniona poza sesją obowiązuje od kolejnej; zmiana przełącznikiem w sesji aktualizuje też bieżące pytanie przed odkryciem. Kolejność i filtry są zamrożone dla danej rundy. Dopuszczalna jedna otwarta runda odmiany i jedna quizowa. Zanim użytkownik zastąpi otwartą rundę, zaproponuj wznowienie albo zamknięcie z zachowaniem ocenionych prób.
- **Pierwszy start.** Wersjonowana zawartość wbudowana przechodzi walidację w trakcie przygotowania wydania. Wczytaj ją raz, transakcyjnie, z oznaczeniem wersji. Kolejne uruchomienie nie czyści części bazy. Aktualizacja wbudowanych danych respektuje lokalne zmiany. Wersja debug może od razu aktywować zweryfikowaną technicznie talię demonstracyjną jako oznaczony przykład; w wydaniu codziennym aktywuj wyłącznie sprawdzone językowo dane. Nie umieszczaj flag zaufania w JSON.

### G01a. Raportowanie i reguły metryk

Wynik dotyczy prób, a nie liczby odsłon. Wyświetl osobno udział samodzielnych sukcesów w ocenionych próbach dla każdej z trzech grup: karty samoocenione, karty wpisane i quizy. W mianowniku są też błędy, „Nie wiem" i próby z pomocą. Bez treningów diagnostycznych, anulowanych pytań, podglądów i unieważnionych prób. Odsetek licz od rzeczywistych sum, nie średniej procentów poszczególnych sesji. Dla każdego przedziału podaj też liczbę prób; do wykresu dziennego stosuj dzień zapisany w chwili oceny.

Przykład: 6 trafień samodzielnych, 1 poprawna odpowiedź po zajrzeniu do książki, 2 błędy (w tym jeden akcent) i 1 „Nie wiem". **6/10 = 60% samodzielnie**, 1 z pomocą, 1 błąd akcentu. Jeśli wszystkie karty były różne i nie było późniejszych prób, 4 klucze są do poprawy. Licznik zaległości pokaże unikatowe klucze w aktualnym stanie, a nie sumę historycznych błędów. Okresy w v1: dziś, ostatnie 7 i ostatnie 30 dni, wliczając dzisiaj.

### G02. Wydajność, prywatność i odporność

- Oddziel wersję formatu paczki, schematu Room, metody oceniania, harmonogramu i kopii. Zmiana każdego z nich ma jawny numer, notkę zgodności i test migracji. Bez automatycznego kasowania danych po zmianie wersji. Zapisuj historię wersji **treści**, nie pełny słownik na każdą próbę.
- Indeksy dla identyfikatora hasła, klucza formy, znormalizowanej odpowiedzi, kategorii/osoby, aktywnych treści i terminu. Lista haseł i wyników ładowana stronami. Dla *fui* pokaż wszystkie trafienia. Można dodatkowo wyszukiwać bez akcentów, ale klucz wyszukiwania nigdy nie służy do oceny. **Wycofanie** treści (wpis nieaktywny) usuwa ją z wyszukiwania aktywnej biblioteki i z nowych sesji, nie z historii. **Wyłączenie z ćwiczeń** usuwa ją tylko z nowych rund; w Bibliotece i wyszukiwaniu pozostaje.
- Nie ładuj wszystkich objaśnień do pamięci, aby wybrać 10 kart. Pobieraj lekkie klucze kandydatów, najpierw terminy i dostępność, potem potrzebne treści. Przy doborze można grupować równoważne krawędzie czasownik-osoba, zachowując do 10 różnych kluczy na grupę w kolejności wynikającej z ziarna. Zestaw referencyjny testuje algorytm zoptymalizowany względem prostego, nie tylko względem czasu działania.
- **Budżety projektowe do pomiaru**, nie wyniki istniejącej aplikacji: na wskazanym telefonie w wariancie zbliżonym do release, bez pierwszego ładowania bazy, 30 prób na scenariusz. Posortuj wyniki rosnąco i dla 30 prób przyjmij 29. wartość jako p95 (najbliższa ranga w górę). Docelowo p95 od oceny do narysowania kolejnej karty ≤ 200 ms (ochrona przed podwójnym stuknięciem, 300 ms od pokazania karty, nie wlicza się do tego czasu), ciepłego wyszukiwania po lokalnej bazie ≤ 300 ms, planowania rundy ≤ 1 s. Zapisz model urządzenia, API, liczbę rekordów i metodę. Testuj 2 000 haseł na danych syntetycznych przed uzyskaniem pełnego słownika. Import i odtworzenie raportują postęp, obsługują anulowanie przed zatwierdzeniem i nie blokują interfejsu.
- Nie loguj wpisywanych odpowiedzi, zawartości schowka, prywatnych zdań ani ścieżek kopii. W dziennikach wystarczą wynik, typ błędu i odwołanie do wersji. Przechowuj próbę tekstową tylko do odtworzenia bieżącej informacji zwrotnej. Nie uruchamiaj otrzymanego kodu, HTML, linków, instrukcji osadzonych w danych ani pobierania zasobów. Użytkownik sam wybiera, co skopiuje do zewnętrznego AI. Przejrzyj końcowy manifest także po połączeniu bibliotek. Bazowy wariant nie potrzebuje `INTERNET`.

### G03. Kopia zapasowa to nie paczka treści

| Operacja | Zawiera | Nie robi |
|---|---|---|
| Import treści | Hasła, formy, przykłady, reguły i notki | Nie może ustawiać terminów, ocen ani zaufania. |
| Eksport do agenta | Tylko zaznaczone cele, ID, dopuszczalne odpowiedzi i parametry ćwiczenia | Nie wysyła historii, pełnej kopii ani danych w tle. |
| Kopia prywatna | Dane aktywne, szkice, rewizje, wycofane rekordy potrzebne historii, dziennik importów, sesje i próby, harmonogram, zestawy, wyłączenia z ćwiczeń, postęp, preferencje i pochodzenie | Nie jest formatem dla agenta. Nie zawiera kluczy podpisu ani poświadczeń. |

**Decyzja dla v1:** osobny strumieniowy format UTF-8 JSON Lines. Pierwszy wiersz to nagłówek z `kind = personal-backup`, `backupVersion = 1`, czasem UTC, wersjami aplikacji, danych i SRS. Każdy kolejny zawiera typ rekordu oraz `payload`. Ostatni wiersz ma `kind = end`, liczby rekordów na typ i sumę SHA-256 wszystkich wcześniejszych wierszy. Format nie zastępuje autoryzacji i sam nie szyfruje pliku. Dla użytkownika: „Ta kopia zawiera Twoją historię. Zapisz ją w prywatnym miejscu". Nie udostępniaj jej agentowi. Na ekranie wyjaśnij, że systemowy selektor może wskazać również zewnętrznego dostawcę plików. Odtwarzanie wyłącznie w ustawieniach, nigdy w importerze paczek.

1. **Eksport.** Zablokuj nowe zapisy na czas utworzenia spójnego obrazu, zakończ oczekujące zapisy i zbierz ustawienia. Strumieniowo zapisz obraz lokalny → sprawdź odczyt, wersje i sumy liczników → poproś o docelowy dokument Androida → skopiuj i potwierdź zakończenie. Nie kopiuj samego pliku otwartej bazy SQLite. Brak miejsca, odmowa dostępu lub przerwa nie są sukcesem.
2. **Przywrócenie.** Odczytaj do oddzielnej przestrzeni roboczej. Ogranicz wielkość rekordu i całości, sprawdź wolne miejsce, znane typy i wersje, kompletność końca, unikalność, relacje, chronologię prób i stan powtórek. Dla nieznanej nowszej wersji zatrzymaj się. Pokaż datę i liczby „obecnie → po przywróceniu". W v1 tylko jawne zastąpienie, nie niejednoznaczne scalanie historii. Zaproponuj eksport dotychczasowej kopii przed zamianą.
3. **Odporność na przerwę.** W jednej transakcji Room podmień dane i zapisz także oczekujące ustawienia z identyfikatorem przywrócenia. Następnie ustaw DataStore i skasuj znacznik. W razie przerwy przy starcie dokończ tę samą operację przed otwarciem treningu. To nie jest jedna transakcja między dwoma magazynami. Gdy baza nie przeszła walidacji, nie dotykaj żadnego. Nie oznaczaj przywrócenia jako zakończonego, dopóki oba magazyny się nie zgadzają.
4. **Próba generalna.** Na osobnym profilu lub emulatorze przywróć kopię przy otwartym pytaniu, zmianie lokalnego opisu, jednym błędzie i jednym szkicu. Porównaj liczby, ID, etap i terminy, kontynuuj pytanie bez powielenia wyniku. Wyłącz automatyczne kopie chmurowe danych użytkownika w konfiguracji właściwej dla obsługiwanych API. Nie zakładaj, że pojedyncza flaga wyłącza wszystkie przenosiny między urządzeniami każdego producenta.

Podstawa techniczna: [architektura Androida](https://developer.android.com/topic/architecture/recommendations), [zapisywanie stanu](https://developer.android.com/topic/libraries/architecture/saving-states), [dostęp do dokumentów](https://developer.android.com/training/data-storage/shared/documents-files), [kopie systemowe](https://developer.android.com/identity/data/autobackup), [migracje Room](https://developer.android.com/training/data-storage/room/migrating-db-versions).

### G04. Współpraca z agentem

**Na początku:** Biblioteka → wybierz formy, poziom, temat i liczbę → zobacz dane wysyłane → „Kopiuj polecenie". Wklej do dowolnego modelu. Skopiuj sam JSON lub przenieś plik na telefon. Aplikacja pokazuje podgląd, rady naprawcze i szkice. Uprawnienia do pliku tylko przez systemowy selektor, bez skanowania katalogów. Przygotowane wzory: [ćwiczenia](polecenie-dla-agenta.md).

**Przyszłość:** osobny, odłączalny adapter. Najpierw sprawdź, czy **konkretna wersja** Muse, Claude lub innego narzędzia wspiera pliki, wtyczki czy MCP i w jakim środowisku działa. Nie zakładaj, że agent na komputerze widzi prywatną bazę Androida. Najmniejszy krok to eksport zlecenia i odebranie pliku przez „Otwórz za pomocą". Bezpośredni transport wymaga oddzielnej decyzji i testu zgodności. Nie otwieraj bazy ani serwera telefonu do internetu.

| Proponowana operacja | Wejście i wynik | Kontrola właściciela |
|---|---|---|
| `getTargets` | Wybrane ID, opcjonalne etykiety trudności, wersja formatu, limit | Jednorazowy podgląd danych, domyślnie bez treści prywatnych i ocen. |
| `validatePack` | Paczka v1 → raport jak przy wklejeniu | Brak zapisu i publikacji. |
| `submitDraft` | Import po walidacji → identyfikator szkicu lub znany wynik | Powtórne żądanie nie powiela paczki; zmieniony materiał wymaga nowej rewizji. |
| `getStatus` | Status własnego zgłoszenia i błędy rekordu | Bez odczytu innych paczek, historii, kasowania ani przycisku zatwierdzania. |

Przykładowe zlecenie: „Zrób 12 zdań o wynajmie mieszkania z wybranymi trudnymi formami". Użytkownik widzi, które formy opuszczają urządzenie. Odwołanie dostępu natychmiast zatrzymuje nowe zgłoszenia, a ręczny import i nauka offline działają dalej.

## H · Odbiór i śledzenie decyzji

### Scenariusz referencyjny na czystej instalacji

Poniższa tabela wyznacza oczekiwane liczby po **zatwierdzeniu** każdej partii demonstracyjnej, bez innych danych. Przy wbudowanej talii startowej zacznij od pierwszego wiersza i nie licz jej drugi raz. Dane o częstości nie są wymagane dla tego zestawu demonstracyjnego.

| Krok | Hasła | Formy | Luki | Objaśnienia form | Notki |
|---|---:|---:|---:|---:|---:|
| Talia startowa | 12 | 72 | 0 | 72 | 1 |
| + [Madryt](madryt-demo.json) | 15 | 79 | 10 | 72 | 1 |
| Ponowny identyczny Madryt | 15 | 79 | 10 | 72 | 1 |
| + [Walencja](walencja-01.md), tylko ćwiczenia | 15 | 79 | 18 | 72 | 1 |
| Cofnięcie Walencji | 15 | 79 | 10 | 72 | 1 |

Trzy hasła i jedna forma Madrytu są już w talii. Walencja samodzielnie w pustej bazie ma poprawną strukturę, ale brak wymaganych form. W takim przypadku pokaż błędy powiązań i nic nie zapisuj. Po dołączeniu Madrytu wspólny klucz `hacer.pret.2pl` nie może stracić stanu. Zmiana samego polskiego opisu nie resetuje powtórek. Wycofanie zasobu z dalszymi zależnościami wymaga jawnego rozstrzygnięcia, nigdy cichej kaskady usunięć.

### Macierz testów wydania

| ID · etap | Próba i oczekiwany dowód |
|---|---|
| H01 · 00-01 | Zapisany zestaw wersji, czysta kompilacja projektu, uruchomienie na wskazanym API. Bez zależności sieciowych podczas nauki. |
| H02 · 02-03 | Specyfikacja i [schemat v1](paczka-v1.schema.json) zgodne; błędny identyfikator, powtórzony klucz JSON, zły typ, obce pole, niewłaściwa osoba i niezgodne bloki są odrzucane. Restart nie powiela startowych danych. |
| H03 · 04-05 | Przetestuj dokładne daty z D, zmianę strefy i czasu letniego, wyczerpaną pulę, filtry, deterministyczne ziarna i brak łamania ograniczeń. Dla pełnych tabel w pierwszej rundzie sprawdź 10 różnych haseł, 6 osób, brak identycznych sąsiadów. |
| H04 · 06 | Po 👍 i 👎 dla *hacer · tú* na **różnych wystąpieniach** dokładnie dwie próby. Podwójne kliknięcie, obrót i przywrócenie procesu nie dokładają trzeciej. Obie metody dzielą termin. |
| H05 · 07 | Każdy z 72 rozkładów odtwarza bezokolicznik i odpowiedź. Zmiana osoby w książce nie zmienia pytania. Otwarcie przed i po odkryciu daje różny skutek. Wymowa: przed odkryciem tylko bezokolicznik, brak głosu es-ES, tryb samolotowy. Właściciel ocenia układ książki na telefonie. |
| H06 · 08-09 | Tabela stanów powyżej; podgląd bez zapisu, przywrócenie po przerwanym imporcie, poprawka przyrostowa, konflikt, cofnięcie z zależnością. W quizie z jawnym czasem nie akceptuj innego czasu. Zgłoszenie niejasności nie karze. |
| H07 · 10-11 | Liczniki rozróżniają brak, niedopuszczalność i pokrycie. Test można pominąć, nie ustawia postępów. Przywrócenia ustawień nie modyfikuje trwającej rundy. Wyłączona forma nie trafia do nowej rundy, a po włączeniu wraca z tym samym terminem. Bez odpowiedzi nie pokazuj 0% skuteczności. |
| H08 · 12 | Odtworzenie na drugiej instalacji i po przerwanym zapisie, migracja z poprzedniej bazy, obcięty plik i nowsza wersja. Dowód: porównanie identyfikatorów, liczników i terminów, nie samo „plik zapisano". |
| H09 · 13 | Czysty start oraz aktualizacja podpisanym APK na urządzeniu testowym. Tryb samolotowy od pierwszego startu. Mały ekran, duże litery, ciemny motyw, TalkBack, klawiatura i brak miejsca. Sprawdź budżety G02. |
| H10 · 14-15 | Dla każdej większej partii: źródła i uprawnienia, próbka językowa, wydajność i cofnięcie. Dla adaptera: odmowa zgody, odłączenie, duplikat i brak automatycznej publikacji. |
| H10 · źródła treści | Narzędzie odmawia przy braku zgody na operację i przy nieznanej wersji. Ten sam zbiór pod inną nazwą nie jest drugim potwierdzeniem. Bez zliczonych korpusów nie ma rang ani nazwy „top 100”. Nieprzyjęta różnica formy kończy porównanie błędem. |

#### Warunki odbioru W1–W6

Z01–Z05 to wzorce właściciela, a W1–W6 uzgodnione zmiany; powiązania opisuje [inspiracja](04-Inspiracja-wyglad.md). Są to wymagania, nie wykonane testy.

| Test | Powiązanie | Stan początkowy | Czynność | Wynik |
|---|---|---|---|---|
| H04 | Z01 · W1 | Karta w myślach, 0 ocen | Szybkie podwójne stuknięcie karty | Forma odkryta, nadal 0 ocen; pytanie i wysokość karty bez zmian |
| H04 | Z01 · W1 | Wpis: identyczny; inny poprawny wariant; „comi" zamiast *trabajé* | „Sprawdź" | Identyczny widać raz. W pozostałych przypadkach widać wpis i wzorzec; „comi" daje „Do powtórki", nie błąd akcentu |
| H04 | Z01 · W1 | 320 dp, tekst 200%, oba motywy, tryb „Wpisuję" | Otwórz klawiaturę i przewiń | Pole, znaki i „Sprawdź" osiągalne, teksty czytelne |
| H04 | Z01 · W1 | TalkBack, karta nieodkryta | Przejdź po elementach i odkryj kartę | Jeden przycisk odkrycia, formy nie słychać przed odkryciem, potem fokus na odpowiedzi |
| H04 | Z01 · W2 | Runda przerwana na karcie 3 | Dzisiaj → „Wznów" | Ta sama karta. Na Dzisiaj „Wersja próbna" i motyw widoczne w Ustawieniach, szczegóły wersji po rozwinięciu |
| H05 | Z02 · W3 | Książka otwarta z karty | Rozwiń drugą osobę, zakończ proces, wznów; powtórz po zwinięciu wszystkich | Wraca ten sam zbiór, także pusty; ✓ zostaje przy osobie z karty |
| H05 | Z02 · W3 | Wpis z kursorem w środku | Książka → kilka osób → powrót | Ta sama karta, faza, wpis i kursor; fokus na „Książka". Pomoc tylko przy otwarciu przed odpowiedzią |
| H05 | Z02 · W3 | Baza w starej wersji z otwartą książką | Uruchom nową wersję | Książka otwarta na tej samej osobie, oceny i terminy bez zmian |
| H05 | Z02, Z03 · W3, W4 | TalkBack z głosem es-ES, potem telefon bez niego | Przejdź po przyciskach odsłuchu | Każdy ma inną nazwę; bez głosu przycisków nie ma |
| H05 | Z03 · W4 | Notka z 4 przykładami; kategoria bez notki | Przewiń „O czasie" | Sens, wskazówki, kontrast, pułapka i 4 przykłady z „Dlaczego?"; brak notki opisany wprost |
| H05 | Z02, Z03 · W3, W4 | 320 dp, tekst 200%, oba motywy | Rozwiń dwie osoby i przewiń do końca | Cała treść i oba powroty osiągalne |
| H06 | Z04 · W5 | Hasło z jedną kategorią | Zatwierdź paczkę z drugą kategorią tego hasła | „Zobacz wszystkie czasy" pojawia się dopiero teraz |
| H06 | Z02, Z05 · W6 | Wyłączona forma, która jest celem zdania | Zacznij nowy quiz | Zdanie nie wchodzi do rundy |
| H07 | Z04 · W5 | Jawne dane testowe z wieloma czasami | Otwórz dwa czasy, wejdź w „?", wróć | Zakładka, rozwinięcie i przewinięcie bez zmian; rozkazy bez *yo*, formy nieosobowe bez zaimka |
| H07 | Z05 · W6 | Zapytanie, filtr i przewinięta lista | Otwórz hasło i wróć | Lista bez zmian; *fui* znajduje *ir* i *ser*, a polskie znaczenie właściwe hasło |
| H07 | Z02, Z05 · W6 | Trwająca runda, *hacer · tú* do poprawy | Wyłącz tę formę, dokończ rundę, zacznij następną, włącz ją ponownie | Trwająca runda bez zmian, w następnej formy nie ma, potem wraca ze stanem i terminem z ostatniej oceny |
| H07 | Z05 · W6 | Hasła: częściowo wyłączone, z wyłączonymi wszystkimi formami, bez form | Zmieniaj filtry | x/y we Włączonych; drugie w Wyłączonych; trzecie tylko we Wszystkich jako „Brak danych" |
| H07 | Z01–Z05 · W2, W5, W6 | 320 dp, tekst 200%, oba motywy, TalkBack, klawiatura w wyszukiwaniu | Przejdź przez sekcje, listę i tabelę | Wszystko osiągalne i nazwane; pasek tylko z działającymi sekcjami, ukryty podczas rundy |

**Reguła „gotowe".** Rozdziel wynik sprawdzony automatycznie, ręcznie i jeszcze niesprawdzony. Krytyczne: utrata danych, błędny klucz, podwójna ocena, przedwczesne pokazanie odpowiedzi i przypadkowy eksport danych blokują wydanie. Brak emulatora lub korpusu nie zamienia testu w zaliczony. Nowy agent zaczyna od ostatniego raportu, nie od odgadnięcia stanu aplikacji.
