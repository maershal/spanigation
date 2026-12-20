# Stan implementacji

Ostatnia aktualizacja: 2026-12-20. **Etapy 01 i 02 ukończone, etap 03 gotowy do odbioru, etap 04 nierozpoczęty.**

## Co działa
- Aplikacja przy pierwszym uruchomieniu zapisuje talię startową w bazie na telefonie: 12 haseł, 72 formy, 72 objaśnienia, 1 notkę i 0 zdań z luką. Kolejne uruchomienia niczego nie powielają.
- Ekran startowy pokazuje te liczby, oznaczenie przykładu i wybór motywu, który jest zapamiętywany.
- W wersji próbnej talia jest oznaczonym przykładem. Wersja codzienna jej nie wczyta, dopóki człowiek nie zatwierdzi języka.
- Baza ma już tabele rund, pytań, ocen i powtórek, ale nic ich jeszcze nie używa.

Nie ma jeszcze przeglądania słownika na ekranie, ćwiczeń, importu ani powtórek. Preferowana metoda odpowiedzi jest zapisywana w kodzie, bez przełącznika na ekranie.

## Kontrakt dla etapu 04

- Odczyt treści: `LibraryRepository` (`domain/library`), ustawienia: `SettingsRepository` (`domain/settings`). Oba tworzy `AppContainer`.
- Tabele nauki: [LearningEntities.kt](android/app/src/main/java/io/github/maershal/spanigation/data/db/LearningEntities.kt). Nie mają jeszcze DAO ani repozytorium.
- Ocena w jednej transakcji: najpierw `attempts` (daje `seq`), potem `review_states` z `lastSeq`, na końcu faza w `session_occurrences`. Druga ocena tego samego wystąpienia jest odrzucana przez bazę.
- `dueDay` i `localDay` to liczba dni od 1970-01-01 (`LocalDate.toEpochDay()`). Próba pamięta stan sprzed oceny, żeby dało się ją unieważnić.
- `searchKey` służy tylko do wyszukiwania. Do oceniania używaj `answerKey`.
- Zmiana encji wymaga nowej wersji bazy, migracji i testu.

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
| Release po R8, na emulatorze, podpis próbny | Uruchamia się i informuje, że talia czeka na sprawdzenie |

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
- Zatwierdzenie językowe przez człowieka. Agent `spanish-checker` nie znalazł błędów w trzech paczkach, a 72 formy talii porównał z Wikisłownikiem; RAE było niedostępne.
- Prawdziwa migracja: wersja 1 bazy nie ma poprzedniczki. Testy pilnują schematu początkowego i odmowy przy nieznanej wersji.
- Szybkość bazy przy 2000 haseł oraz czas i pamięć przy paczce bliskiej 5 MiB.
- Android 8.0 (API 26) i prywatny telefon.
- TalkBack.
- Podpis wersji release stałym kluczem.

## Uwaga o środowisku
Emulator na tym komputerze startuje powoli (pierwszy raz ok. 6 minut) i bywa, że pokazuje „System UI isn't responding". To okno systemu emulatora: wybierz „Wait".
