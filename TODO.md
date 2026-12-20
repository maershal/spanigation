# Do zrobienia i znane problemy

## Przed codziennym użyciem
- [ ] Decyzja: kto sprawdza hiszpański w `content/` i `docs/madryt-demo.json`.
- [ ] Porównać formy z dle.rae.es w przeglądarce; strona blokuje automatyczny odczyt.
- [ ] Zgoda na poprawki polskich tekstów pochodzących z `docs/`: Madryt 01.09 (przekład *salir por*), Madryt 01.01 i Walencja 01.01 („akcent nad e”).

## Przed etapem 03
- [ ] Dobrać KSP2 i Room 2.x do AGP 9.5.3 i Kotlina 2.2.10, potwierdzić kompilacją.
- [ ] Utworzyć `JsonContentPackReader` w `AppContainer` i dołączyć talię startową do APK.

## Przed etapem 08
- [ ] Ponowna kontrola objaśnień i zdań już będących w bibliotece, gdy paczka zmienia ich hasło lub formę.
- [ ] Zmierzyć odczyt paczki bliskiej 5 MiB na telefonie.

## Przed etapem 04
- [ ] Pełny prompt 04 (punkty 1 i 2 mają urwane fragmenty).

## Przed odbiorem M1
- [ ] Model telefonu i wersja Androida właściciela.
- [ ] Próba na Androidzie 8.0 (API 26); brak obrazu emulatora.
- [ ] TalkBack na ekranie ćwiczeń.

## Dokumentacja źródłowa
- [ ] Urwany tekst w `docs/01-Wymagania.md`, wiersze 430 i 474, oraz w `docs/02-Przygotowanie.md`.
- [ ] Brak dokumentów 00 i 03 oraz promptów od 05.

## Znane ostrzeżenia
- Lint proponuje nowszy Compose i Kotlin. Wersje są celowe, patrz [DECISIONS.md](DECISIONS.md) 5 i 6.
