# Narzędzie do treści

Działa na komputerze, bez sieci i poza projektem Androida. Tworzy formy czasowników razem z blokami budowy i zapisuje je jako paczkę v1. Zasady: rozdział F [specyfikacji](../../docs/01-Wymagania.md) i [decyzje](../../DECISIONS.md) 116–128.

## Przygotowanie (raz)

```powershell
python -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt
```

## Polecenia

Uruchamiaj je w katalogu `tools/content-factory`.

| Cel | Polecenie |
|---|---|
| Wszystkie formy czasownika | `.venv\Scripts\python -X utf8 -m factory show levantarse` |
| Jeden czas 25 czasowników w `content/` | `.venv\Scripts\python -X utf8 -m factory export czasowniki-25-presente` (albo `-indefinido`, `-imperfecto`, `-perfecto`) |
| Jeden czas kolejnych 10 czasowników | `.venv\Scripts\python -X utf8 -m factory export czasowniki-26-35-presente` (i pozostałe czasy) |
| Kontrola pliku paczki | `.venv\Scripts\python -X utf8 -m factory check <plik> --with <paczki, od których zależy>` |
| Porównanie z zapisanym Wikisłownikiem | `.venv\Scripts\python -X utf8 -m factory compare ..\..\private-data\wiktionary` |
| Plan kolejnej partii, bez zapisu | `.venv\Scripts\python -X utf8 -m factory plan --verbs 50 --sentences 10` |
| Szkic jednej paczki w `out/drafts/` | `.venv\Scripts\python -X utf8 -m factory draft czasowniki-26-35-presente` |
| Stan szkiców | `.venv\Scripts\python -X utf8 -m factory status` |
| Pełny zestaw testowy w `out/` (20 kategorii) | `.venv\Scripts\python -X utf8 -m factory export zestaw-wzorcowy-25` |
| Testy | `.venv\Scripts\python -m pytest -q` |

Odmiana, eksport, porównanie i plan potrzebują tylko biblioteki standardowej Pythona. `check` i `draft` używają `jsonschema`, a testy także `pytest`.

## Budowa

- [lexicon.py](factory/lexicon.py): ręcznie wpisane cechy czasowników. `CORE` to zestaw 25, `SECOND` druga partia, `PROBES` tylko sprawdza reguły i nie trafia do paczek.
- [engine.py](factory/engine.py): reguły odmiany, bloki i objaśnienia.
- [spelling.py](factory/spelling.py): sylaby i akcent po dołączeniu zaimka.
- [notes.py](factory/notes.py): wspólne notki „O czasie”.
- [export.py](factory/export.py): zapis paczki v1, zawsze identyczny co do bajtu.
- [check.py](factory/check.py): schemat, powiązania, bloki i luki. Nie zastępuje kontroli językowej.
- [sources.py](factory/sources.py): do czego wolno użyć źródła. [compare.py](factory/compare.py): porównanie z Wikisłownikiem.
- [ranking.py](factory/ranking.py): zliczanie i kolejność według rozdziału F. Sprawdzone na danych próbnych, korpusów jeszcze nie ma.
- [drafts.py](factory/drafts.py): plan i szkice. Folder szkicu ma w nazwie skrót treści, więc powtórka niczego nie nadpisuje.

Hasło jest regularne, gdy zmienia się najwyżej pisownia (*busqué*). Zmiana i na y (*leyó*) i nieregularny imiesłów dają „nieregularny”.

## Dodawanie czasownika

1. Dopisz go w `lexicon.py` ze wszystkimi nieregularnościami. Czasownik spoza listy kończy się błędem, żeby nieregularny nie przeszedł jako regularny.
2. Dopisz do testów formy wpisane ręcznie, nie skopiowane z silnika.
3. Porównaj całą tabelę z niezależnym źródłem.

Zawartość paczek opisuje `RELEASES` w `export.py`. Pliku w `content/` nie poprawiaj ręcznie: zmień dane i wyeksportuj go ponownie. Zdania, np. `content/granada-01.json`, są pisane bezpośrednio w pliku. Paczka z `out/` jest szkicem. Wynik kontroli wpisuje człowiek do `review.json` obok szkicu: `{"sha256": "<skrót z manifestu>", "checker": "clean", "owner": "accepted"}` albo `"rejected"`. Do nauki treść trafia dopiero po porównaniu ze źródłami, raporcie `spanish-checker` i zgodzie właściciela.
