# Zasady pracy nad projektem

Na początku sesji przeczytaj [PROGRESS.md](PROGRESS.md) i [TODO.md](TODO.md), potem prompt bieżącego etapu z `docs/prompty/` (lokalny, poza gitem) i wskazane w nim rozdziały [specyfikacji](docs/01-Wymagania.md).

## Źródła prawdy
- `docs/01-Wymagania.md` rozstrzyga wszystkie spory. `docs/demo.html` jest tylko poglądowy.
- Nie zmieniaj plików w `docs/` ani wymagań produktowych bez zgody właściciela. Sprzeczności zgłaszaj z rekomendacją.

## Współpraca
- Rozmowa, interfejs i dokumentacja po polsku. Kod, commity i opisy PR po angielsku.
- Jeden etap naraz. Po raporcie zatrzymaj się i czekaj na zgodę.
- Rozróżniaj testy wykonane, niewykonane i wymagające właściciela.
- Po skończonej pracy commituj na osobnej gałęzi (nie na `main`) i otwórz pull request. Commituj tylko zmiany z tej pracy, bez cudzych plików. Gotowe PR scalaj sam, na autopilocie (stała zgoda właściciela z 2026-12-23).
- Bez zgody: żadnego publikowania poza PR, instalowania oprogramowania, usuwania danych ani instalacji na prywatnym telefonie.
- Po etapie zaktualizuj PROGRESS, ROADMAP, TODO i CHANGELOG, a ważne decyzje dopisz do DECISIONS.

## Język hiszpański
- Hiszpański sprawdza zdefiniowany subagent [spanish-checker](.claude/agents/spanish-checker.md), nie główna sesja. Uruchom go po każdej zmianie hiszpańskiej treści lub jej polskich objaśnień i przed jej zatwierdzeniem.
- Subagent tylko raportuje. Poprawki nanosi główna sesja, potem uruchamia go ponownie.

## Kod
- Jeden moduł `android/app`, pakiet `io.github.maershal.spanigation`: `ui` → `domain` ← `data`.
- `domain` to czysty Kotlin: bez importów Androida, Compose, Room i DTO.
- Zależności przekazuj konstruktorami; tworzy je tylko `AppContainer`.
- Teksty w `res/values/strings.xml`. Hiszpańskie fragmenty oznaczaj językiem es-ES.
- Biblioteki dodawaj dopiero w etapie, który ich używa, tylko stabilne i tylko w katalogu wersji.
- Nie dodawaj uprawnienia `INTERNET`, WebView, nieaktywnych przycisków ani destrukcyjnych migracji bazy.

Polecenia kompilacji i testów: [README.md](README.md).
