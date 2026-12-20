# Stan implementacji

Ostatnia aktualizacja: 2026-12-20. **Etapy 01–03 ukończone, etap 04 gotowy do odbioru, etap 05 nierozpoczęty.**

## Co działa
- Aplikacja przy pierwszym uruchomieniu zapisuje talię startową w bazie na telefonie: 12 haseł, 72 formy, 72 objaśnienia, 1 notkę i 0 zdań z luką. Kolejne uruchomienia niczego nie powielają.
- Ekran startowy pokazuje te liczby i wybór motywu, który jest zapamiętywany.
- Talia jest zatwierdzona na podstawie raportu subagenta `spanish-checker` i działa w wersji próbnej oraz codziennej. Walencja i Madryt nie są wczytywane.
- Aplikacja umie ocenić odpowiedź, zapisać ją raz i wyliczyć termin powtórki. Nie ma jeszcze ekranu ani rund, więc w aplikacji tego nie widać.

Nie ma jeszcze przeglądania słownika na ekranie, ćwiczeń, losowania rund ani importu. Preferowana metoda odpowiedzi jest zapisywana w kodzie, bez przełącznika na ekranie.

## Kontrakt dla etapu 05

`ReviewRepository` (`domain/learning`, w `AppContainer` jako `reviews`):
- `grade(wystąpienie, odpowiedź)` zapisuje w jednej transakcji ocenę, termin i fazę. Powtórzone wywołanie zwraca pierwszą ocenę (`AlreadyRecorded`) i niczego nie zmienia.
- `voidAttempt(seq)` unieważnia próbę bez kasowania i przelicza termin z pozostałych prób. `rebuildStates()` odtwarza wszystkie terminy z historii.
- `ReviewSchedule.status(stan, dzisiaj)` daje: nowa, do poprawy, na dziś, zaplanowana.

Plan rundy musi zapisać `sessions` i `session_occurrences`, bo ocenianie z nich korzysta:
- `openKind` równe `kind` i `currentPosition` wskazujące bieżące pytanie.
- `answerSnapshot`: lista JSON dopuszczalnych odpowiedzi, np. `["hablara","hablase"]`. Dla zdania z podanym czasem tylko odpowiedzi celu, bez podanego czasu suma wszystkich wskazanych form.
- 👍/👎 wymaga fazy `REVEALED` i metody `IN_MIND`; wpis i „Nie wiem” wymagają `QUESTION` i `TYPED`.
- 👍/👎 od razu przesuwa `currentPosition`. Po wpisie pytanie zostaje w fazie `CHECKED`, a przesuwa je dopiero „Dalej”.
- Etapy 05–06 muszą dodać: zapis planu, odkrycie, flagę pomocy, szkic, „Dalej”, zamknięcie rundy oraz pominięcie pytania, którego klucz zmieniono lub wycofano przed oceną.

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
- Szybkość bazy przy 2000 haseł oraz czas i pamięć przy paczce bliskiej 5 MiB.
- Android 8.0 (API 26) i prywatny telefon.
- TalkBack.
- Podpis wersji release stałym kluczem.

## Uwaga o środowisku
Emulator na tym komputerze startuje powoli (pierwszy raz ok. 6 minut) i bywa, że pokazuje „System UI isn't responding". To okno systemu emulatora: wybierz „Wait".
