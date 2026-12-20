# Stan implementacji

Ostatnia aktualizacja: 2026-12-20. **Etapy 01–04 ukończone, etapy 05 i 06 gotowe do odbioru, etap 07 nierozpoczęty.**

## Co działa
- Aplikacja przy pierwszym uruchomieniu zapisuje talię startową w bazie na telefonie: 12 haseł, 72 formy, 72 objaśnienia, 1 notkę i 0 zdań z luką. Kolejne uruchomienia niczego nie powielają.
- Ekran „Dzisiaj” rozpoczyna rundę, wznawia przerwaną, kończy ją i powtarza błędy. Niżej pokazuje zawartość biblioteki i wybór motywu.
- Ekran „Ćwicz” prowadzi rundę do 10 kart: w myślach z oceną 👍/👎 albo z wpisywaniem i sprawdzeniem. Kończy ją podsumowanie.
- Każda odpowiedź i wpisywany tekst są od razu w bazie, więc przerwana runda wraca w to samo miejsce.
- Talia jest zatwierdzona na podstawie raportu subagenta `spanish-checker` i działa w wersji próbnej oraz codziennej. Walencja i Madryt nie są wczytywane.
- Aplikacja umie ocenić odpowiedź, zapisać ją raz i wyliczyć termin powtórki. Potrafi też ułożyć rundę do 10 pytań, zapisać ją i wznowić.

Nie ma jeszcze książki, wymowy, przeglądania słownika, wyboru zestawu, quizów ani importu.

## Kontrakt dla etapu 07

- Karta i pytania: `ui/practice`. `PracticeViewModel` po każdym poleceniu zapisuje je w bazie i czyta rundę od nowa, więc ekran zawsze pokazuje stan z bazy. Nowe polecenia dodawaj przez `command { … }`.
- Przed odkryciem lub sprawdzeniem `CardStage` nie zawiera rozwiązania. Zachowaj to, bo inaczej trafi do drzewa dostępności.
- `PracticeStep.Card.key` wskazuje wystąpienie, a identyfikator formy do książki jest w `SessionQuestion.item`.
- Baza ma już miejsce na pomoc (`helped`), a wynik i podsumowanie ją uwzględniają. Brakuje polecenia, które ją zapisuje: dodaj je razem z książką, bo w etapie 06 nic nie udziela pomocy.
- Przyciski „Książka” i „Posłuchaj” z rozdziału C czekają na działającą książkę i wymowę.
- `SessionRepository`: `overview` (ekran Dzisiaj), `start`, `resume`, `reveal`, `saveDraft`, `advance`, `attempts`, `setAnswerMethod`, `close`. „Powtórz błędy” to `start` z `correctionsOnly = true`.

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
- TalkBack.
- Podpis wersji release stałym kluczem.

## Uwaga o środowisku
Emulator na tym komputerze startuje powoli (pierwszy raz ok. 6 minut) i bywa, że pokazuje „System UI isn't responding". To okno systemu emulatora: wybierz „Wait".
