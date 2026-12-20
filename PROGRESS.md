# Stan implementacji

Ostatnia aktualizacja: 2026-12-20. **Etap 01 ukończony, etap 02 gotowy do odbioru, etap 03 nierozpoczęty.**

## Co działa
- Aplikacja uruchamia się na emulatorze i pokazuje jeden ekran z informacją o wersji próbnej.
- Jasny i ciemny motyw podąża za systemem.
- Jest podział na pakiety `ui`, `domain`, `data` oraz `AppContainer`.
- Warstwa Kotlin czyta i sprawdza paczki treści v1. Nie jest jeszcze podłączona do ekranu ani bazy, więc w aplikacji nic się nie zmieniło.
- W `content/` są talia startowa (12 haseł, 72 formy, 72 objaśnienia, 1 notka) i Walencja (8 zdań). **Treść czeka na sprawdzenie językowe.**

Nie ma jeszcze słownika, bazy, ćwiczeń, ustawień ani powtórek.

## Kontrakt dla etapu 03

Pakiet `domain/content`, wywołania blokujące, poza głównym wątkiem:

1. `ContentPackReader.read(plik lub tekst)` sprawdza odczyt i strukturę, zwraca `ParsedPack`. Implementacja: `data/content/JsonContentPackReader`.
2. `PackValidator.missingFrom(paczka)` podaje ID haseł i form, które trzeba wczytać z bazy do `KnownContent`.
3. `PackValidator.validate(paczka, znane)` sprawdza spójność, zwraca `ValidPack`.

Do bazy zapisuj wyłącznie `ValidPack`, w jednej transakcji. Odrzucenie (`PackResult.Rejected`) zawiera etap kontroli oraz usterki: kod, ścieżkę, ID i polski komunikat. Walidator nie porównuje paczki z wcześniejszą treścią i nie zastępuje zatwierdzenia przez człowieka.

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
- Odczyt paczek na urządzeniu z Androidem oraz czas i pamięć przy paczce bliskiej 5 MiB; testy działają na komputerze.
- Android 8.0 (API 26) i prywatny telefon.
- TalkBack.
- Pełna kompilacja i podpis wersji release.

## Uwaga o środowisku
Emulator na tym komputerze startuje powoli (pierwszy raz ok. 6 minut) i bywa, że pokazuje „System UI isn't responding". To okno systemu emulatora: wybierz „Wait".
