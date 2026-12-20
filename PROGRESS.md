# Stan implementacji

Ostatnia aktualizacja: 2026-12-20. **Etap 01 gotowy do odbioru, etap 02 nierozpoczęty.**

## Co działa
- Aplikacja uruchamia się na emulatorze i pokazuje jeden ekran z informacją o wersji próbnej.
- Jasny i ciemny motyw podąża za systemem.
- Jest podział na pakiety `ui`, `domain`, `data` oraz `AppContainer`.

Nie ma jeszcze słownika, bazy, ćwiczeń, ustawień ani powtórek.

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
- Android 8.0 (API 26) i prywatny telefon.
- TalkBack.
- Pełna kompilacja i podpis wersji release.

## Uwaga o środowisku
Emulator na tym komputerze startuje powoli (pierwszy raz ok. 6 minut) i bywa, że pokazuje „System UI isn't responding". To okno systemu emulatora: wybierz „Wait".
