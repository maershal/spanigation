# Narzędzie do treści

Działa na komputerze, bez sieci i poza projektem Androida. Tworzy formy czasowników razem z blokami budowy i zapisuje je jako paczkę v1. Zasady: rozdział F [specyfikacji](../../docs/01-Wymagania.md) i [decyzje](../../DECISIONS.md) 116–136.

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
| Jeden czas kolejnych 70 czasowników, z miejscami w rankingu | `.venv\Scripts\python -X utf8 -m factory export czasowniki-36-105-presente` (i pozostałe czasy) |
| Jeden czas czasowników 106–400 | `.venv\Scripts\python -X utf8 -m factory export czasowniki-106-400-presente` (i pozostałe czasy) |
| Futuro i rozkazy dla 400 | `.venv\Scripts\python -X utf8 -m factory export czasowniki-1-400-futuro` (lub `czasowniki-1-400-rozkazy`) |
| Czasowniki 401–430, wszystkie czasy naraz | `.venv\Scripts\python -X utf8 -m factory export czasowniki-401-430` |
| Miejsca w rankingu dla pierwszych 35 | `.venv\Scripts\python -X utf8 -m factory export miejsca-w-rankingu-1-35` |
| Kontrola pliku paczki | `.venv\Scripts\python -X utf8 -m factory check <plik> --with <paczki, od których zależy>` |
| Porównanie z zapisanym Wikisłownikiem | `.venv\Scripts\python -X utf8 -m factory compare ..\..\private-data\wiktionary` |
| Plan kolejnej partii, bez zapisu | `.venv\Scripts\python -X utf8 -m factory plan --verbs 50 --sentences 10` |
| Szkic jednej paczki w `out/drafts/` | `.venv\Scripts\python -X utf8 -m factory draft czasowniki-26-35-presente` |
| Szkic jednego z 14 dalszych czasów dla 400 czasowników (nazwy w `WAVES`) | `.venv\Scripts\python -X utf8 -m factory draft czasowniki-1-400-condicional` |
| 25 zdań do przewodników gramatycznych, `content/grammar-quiz-01.json` | `.venv\Scripts\python -X utf8 -m factory grammar-quiz` |
| Szkic rozkazów, których nie uczymy, i raport o objaśnieniach form nieregularnych w `out/missing_builds_report.md` | `.venv\Scripts\python -X utf8 -m factory gaps` |
| Stan szkiców | `.venv\Scripts\python -X utf8 -m factory status` |
| Pełny zestaw testowy w `out/` (20 kategorii) | `.venv\Scripts\python -X utf8 -m factory export zestaw-wzorcowy-25` |
| Testy | `.venv\Scripts\python -m pytest -q` |

Odmiana, eksport, porównanie i plan potrzebują tylko biblioteki standardowej Pythona. `check` i `draft` używają `jsonschema`, a testy także `pytest`.

## Budowa

- [lexicon.py](factory/lexicon.py): ręcznie wpisane cechy czasowników. `CORE` to zestaw 25, `SECOND` druga partia, `THIRD` reszta pierwszej setki, `FOURTH` czasowniki 106–400, `FIFTH` czasowniki 401–430. `NO_COMMANDS` i `NO_COMMANDS_FIFTH` to czasowniki bez kart z rozkazem, `NO_PROHIBITIONS` bez kart z zakazem, a `NO_PROGRESSIVE` i `NO_JUST_DONE` bez kart z *estar* + *gerundio* i *acabar de*. `PROBES` tylko sprawdza reguły i nie trafia do paczek.
- [engine.py](factory/engine.py): reguły odmiany, bloki i objaśnienia.
- [whole.py](factory/whole.py): szkice objaśnień dla form, które silnik zostawia bez bloków (*soy*, *voy*), i raport o nich.
- [spelling.py](factory/spelling.py): sylaby i akcent po dołączeniu zaimka.
- [notes.py](factory/notes.py): wspólne notki „O czasie”.
- [export.py](factory/export.py): zapis paczki v1, zawsze identyczny co do bajtu.
- [check.py](factory/check.py): schemat, powiązania, bloki, luki i miejsce formy w przykładach `examples`. Nie zastępuje kontroli językowej.
- [sources.py](factory/sources.py): do czego wolno użyć źródła. [compare.py](factory/compare.py): porównanie z Wikisłownikiem.
- [ranking.py](factory/ranking.py): zliczanie i kolejność według rozdziału F. [lemmas.py](factory/lemmas.py): naprawa bezokoliczników wymyślonych przez tager.
- [corpus/](corpus/): przygotowanie korpusów, opisane niżej. [ranking/](ranking/): wynik.
- [drafts.py](factory/drafts.py): plan i szkice. Folder szkicu ma w nazwie skrót treści, więc powtórka niczego nie nadpisuje.

Hasło jest regularne, gdy zmienia się najwyżej pisownia (*busqué*). Zmiana i na y (*leyó*) i nieregularny imiesłów dają „nieregularny”.

## Ranking

„Częstość w wybranych źródłach” to 70% COR92 (nagrania z lat 1991–1992) i 30% ParlaMint-ES 5.0 (debaty parlamentu). To nie jest lista najczęstszych słów w rozmowach w Hiszpanii.

- [ranking.tsv](ranking/ranking.tsv): pierwsze 1000 rodzin, liczniki `nC` i `nP`, liczba dokumentów, miejsce w samym COR92 i przy wagach 50/50.
- [decisions.tsv](ranking/decisions.tsv): poprawki ręczne z powodem.
- [manifest.json](ranking/manifest.json): cytowania, wersje, licencje, sumy kontrolne, model, kontrola i ograniczenia. Przy udostępnianiu rankingu zachowaj te cytowania (oba zbiory: CC BY 4.0).

Odtworzenie wymaga plików z manifestu w `private-data/ranking/` i osobnego środowiska ze Stanza (wersje w `private-data/ranking/requirements.lock`):

```powershell
python -X utf8 corpus/cor92_extract.py
..\..\private-data\ranking\.venv\Scripts\python -X utf8 corpus/cor92_tag.py 1 200 a 3
..\..\private-data\ranking\.venv\Scripts\python -X utf8 corpus/cor92_tag.py 200 444 b 3
python -X utf8 corpus/parlamint_read.py
.venv\Scripts\python -X utf8 corpus/rank.py
```

Oznaczanie COR92 zajęło na tym komputerze ok. 25 minut przy obu częściach naraz.

## Dodawanie czasownika

1. Dopisz go w `lexicon.py` ze wszystkimi nieregularnościami. Czasownik spoza listy kończy się błędem, żeby nieregularny nie przeszedł jako regularny.
2. Dopisz do testów formy wpisane ręcznie, nie skopiowane z silnika.
3. Porównaj całą tabelę z niezależnym źródłem.

Zawartość paczek opisuje `RELEASES` w `export.py`. Pliku w `content/` nie poprawiaj ręcznie: zmień dane i wyeksportuj go ponownie. Zdania, np. `content/granada-01.json`, są pisane bezpośrednio w pliku. Paczka z `out/` jest szkicem. Wynik kontroli wpisuje człowiek do `review.json` obok szkicu: `{"sha256": "<skrót z manifestu>", "checker": "clean", "owner": "accepted"}` albo `"rejected"`. Do nauki treść trafia dopiero po porównaniu ze źródłami, raporcie `spanish-checker` i zgodzie właściciela.
