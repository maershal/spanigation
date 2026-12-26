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
| Cztery nowsze czasy dla 401–430 | `.venv\Scripts\python -X utf8 -m factory export czasowniki-401-430-kolejne-czasy` |
| Czasowniki 431–550, dziesięć czasów | `.venv\Scripts\python -X utf8 -m factory export czasowniki-431-550` |
| Miejsca w rankingu dla pierwszych 35 | `.venv\Scripts\python -X utf8 -m factory export miejsca-w-rankingu-1-35` |
| Kontrola pliku paczki | `.venv\Scripts\python -X utf8 -m factory check <plik> --with <paczki, od których zależy>` |
| Porównanie z zapisanym Wikisłownikiem | `.venv\Scripts\python -X utf8 -m factory compare ..\..\private-data\wiktionary` |
| Plan kolejnej partii, bez zapisu | `.venv\Scripts\python -X utf8 -m factory plan --verbs 50 --sentences 10` |
| Szkic jednej paczki w `out/drafts/` | `.venv\Scripts\python -X utf8 -m factory draft czasowniki-26-35-presente` |
| Czasy z fal A i B dla 400 (nazwy w `WAVES`) | `.venv\Scripts\python -X utf8 -m factory export czasowniki-1-400-condicional` |
| Sześć czasów z fali B dla 401–550 | `.venv\Scripts\python -X utf8 -m factory export czasowniki-401-550-kolejne-czasy` |
| Szkic jednego z czterech czasów z fali C | `.venv\Scripts\python -X utf8 -m factory draft czasowniki-1-400-futuro-compuesto` |
| 25 zdań do przewodników gramatycznych, `content/grammar-quiz-01.json` | `.venv\Scripts\python -X utf8 -m factory grammar-quiz` |
| Zdania rundy „W zdaniu” z wyboru w `in-sentence-01.tsv`, `content/w-zdaniu-01.json` | `.venv\Scripts\python -X utf8 -m factory.in_sentence` |
| Raport o objaśnieniach form nieregularnych i rozkazach, których nie uczymy, w `out/missing_builds_report.md` | `.venv\Scripts\python -X utf8 -m factory gaps` |
| Batche form do zdań: `s` 400, `m` 2338, `l` 4676 zdań | `.venv\Scripts\python -X utf8 -m factory export-example-batches --tier m --out out/examples/batches` |
| Kontrola odpowiedzi modelu | `.venv\Scripts\python -X utf8 -m factory validate-example-batch --batch <batch> --response <odpowiedź> --accepted-out <przyjęte> --retry-out <poprawki>` |
| Paczka z przyjętych zdań | `.venv\Scripts\python -X utf8 -m factory build-example-pack --accepted-dir out/examples/accepted --pack-id <id> --title-pl <tytuł> --source <źródło>` |
| Stan szkiców | `.venv\Scripts\python -X utf8 -m factory status` |
| Pełny zestaw testowy w `out/` (20 kategorii) | `.venv\Scripts\python -X utf8 -m factory export zestaw-wzorcowy-25` |
| Testy | `.venv\Scripts\python -m pytest -q` |

Odmiana, eksport, porównanie i plan potrzebują tylko biblioteki standardowej Pythona. `check`, `draft` i `build-example-pack` używają `jsonschema`, a testy także `pytest`.

## Budowa

- [lexicon.py](factory/lexicon.py): ręcznie wpisane cechy czasowników. `CORE` to zestaw 25, `SECOND` druga partia, `THIRD` reszta pierwszej setki, `FOURTH` czasowniki 106–400, `FIFTH` czasowniki 401–430, `SIXTH` czasowniki 431–550. `NO_COMMANDS` i `NO_COMMANDS_FIFTH` to czasowniki bez kart z rozkazem, `NO_PROHIBITIONS` bez kart z zakazem, a `NO_PROGRESSIVE` i `NO_JUST_DONE` bez kart z *estar* + *gerundio* i *acabar de*. `PROBES` tylko sprawdza reguły i nie trafia do paczek.
- [engine.py](factory/engine.py): reguły odmiany, bloki i objaśnienia.
- [whole.py](factory/whole.py): szkice objaśnień dla form, które silnik zostawia bez bloków (*soy*, *voy*), i raport o nich.
- [spelling.py](factory/spelling.py): sylaby i akcent po dołączeniu zaimka.
- [notes.py](factory/notes.py): wspólne notki „O czasie”.
- [export.py](factory/export.py): zapis paczki v1, zawsze identyczny co do bajtu.
- [check.py](factory/check.py): schemat, powiązania, bloki, luki i miejsce formy w przykładach `examples`. Nie zastępuje kontroli językowej.
- [examples_export.py](factory/examples_export.py), [examples_validate.py](factory/examples_validate.py), [examples_build.py](factory/examples_build.py): przykłady zdań, opisane niżej.
- [sources.py](factory/sources.py): do czego wolno użyć źródła. [compare.py](factory/compare.py): porównanie z Wikisłownikiem.
- [ranking.py](factory/ranking.py): zliczanie i kolejność według rozdziału F. [lemmas.py](factory/lemmas.py): naprawa bezokoliczników wymyślonych przez tager.
- [corpus/](corpus/): przygotowanie korpusów, opisane niżej. [ranking/](ranking/): wynik.
- [drafts.py](factory/drafts.py): plan i szkice. Folder szkicu ma w nazwie skrót treści, więc powtórka niczego nie nadpisuje.

Hasło jest regularne, gdy zmienia się najwyżej pisownia (*busqué*). Zmiana i na y (*leyó*) i nieregularny imiesłów dają „nieregularny”.

## Przykłady zdań

Zdania pisze zewnętrzny model. Narzędzie niczego nie wysyła: daje mu pliki z formami i sprawdza to, co wróciło. Formy pochodzą wprost z zatwierdzonych paczek w `content/`.

1. `export-example-batches` zapisuje `batch_001.json` i dalsze, od najczęstszych czasowników. `--tier s` to jedno zdanie w *presente* na czasownik, `m` jedno na każdy czas czasownika, `l` dwa. Osoby się zmieniają, także *vosotros*. `--include-401-430` dodaje czasowniki 401–430 i nie zmienia wyboru dla pozostałych. `--later-tenses` bierze tylko *pluscuamperfecto*, *condicional*, *subjuntivo presente* i zakazy, `--latest-tenses` tylko *imperfecto de subjuntivo*, *gerundio*, *participio*, *ir a*, *estar* + *gerundio* i *acabar de*, `--top 100` tylko 100 najczęstszych czasowników, a `--pack czasowniki-431-550` tylko formy jednej paczki.
2. Model odpowiada obiektem `{"batchId": "batch_001", "items": [{"id", "formId", "answer", "es", "pl"}]}`; `register` (`neutral`, `colloquial`, `formal`) jest opcjonalne.
3. `validate-example-batch` dzieli odpowiedź: przyjęte zdania dostają `targetStart` i `targetEnd`, a odrzucone i brakujące trafiają do kolejki poprawek z powodami. Plik poprawek podaje się w następnej próbie jako `--batch`, z nową nazwą `--accepted-out`.
4. `build-example-pack` łączy przyjęte pliki, sprawdza paczkę razem z biblioteką i podaje pokrycie oraz SHA-256. Większą niż `--max-bytes` (domyślnie 1 MiB) dzieli na części, a z `--split-by-rank` także według miejsc w rankingu.

```powershell
$f = ".venv\Scripts\python"
& $f -X utf8 -m factory validate-example-batch --batch out/examples/batches/batch_001.json --response out/examples/responses/batch_001.json --accepted-out out/examples/accepted/batch_001.json --retry-out out/examples/retry/retry_batch_001.json --seen-sentences out/examples/accepted
& $f -X utf8 -m factory validate-example-batch --batch out/examples/retry/retry_batch_001.json --response out/examples/responses/batch_001-2.json --accepted-out out/examples/accepted/batch_001-2.json --retry-out out/examples/retry/retry_batch_001-2.json --seen-sentences out/examples/accepted
```

- `--seen-sentences` odrzuca zdania, które są już w podanym folderze. Bez niego powtórki między batchami wykryje dopiero `build-example-pack`.
- `--resume-dir out/examples/accepted` eksportuje tylko brakujące zdania, z kolejnymi numerami batchy. Użyj wtedy nowego folderu `--out`.
- Przyjętego pliku i innych batchy narzędzie nie zastąpi bez `--force`.
- Odpowiedź w bloku ` ``` ` jest odrzucana, chyba że podasz `--strip-fences`.
- Kod wyjścia 0 oznacza zapisany wynik, także gdy cała odpowiedź była zła. Kod 2 oznacza brak pliku, uszkodzony batch albo złe opcje.
- `--with-library` tylko nazywa to, co `build-example-pack` robi zawsze: sprawdza powiązania z `content/`.

| Reguły | Co sprawdzają |
|---|---|
| R01–R03 | Poprawny JSON bez powtórzonych kluczy, właściwe pola, każde `id` dokładnie raz |
| R04–R05 | Forma i odpowiedź z biblioteki, bez form „nie dotyczy” i rozkazów, których nie uczymy |
| R06 | Bez emoji, ukrytych znaków i nietypowych spacji; tekst w NFC |
| R07–R08 | Forma w zdaniu dokładnie raz, jako osobne słowa, z tymi samymi akcentami |
| R09–R11 | 5–18 słów po hiszpańsku i 3–22 po polsku, bez szablonów, znaczników i wielokropków, poprawne `¿?` i `¡!` |
| R12 | Zaimek zwrotny obecny i niepowtórzony |
| R13–R14 | Bez voseo i słów spoza Hiszpanii; przekład wygląda na polski |
| R15 | Bez powtórzonych zdań |

Reguły nie widzą sensu, naturalności ani zgodności przekładu. Paczka z `out/` jest szkicem: przed zatwierdzeniem potrzebuje raportu `spanish-checker` i zgody właściciela.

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
