# Narzędzie do treści

Działa na komputerze, bez sieci i poza projektem Androida. Tworzy formy czasowników razem z blokami budowy i zapisuje je jako paczkę v1. Zasady: rozdział F [specyfikacji](../../docs/01-Wymagania.md) i [decyzje](../../DECISIONS.md) 116–125.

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
| Pełny zestaw testowy w `out/` (20 kategorii) | `.venv\Scripts\python -X utf8 -m factory export zestaw-wzorcowy-25` |
| Testy | `.venv\Scripts\python -m pytest -q` |

Samo narzędzie potrzebuje tylko biblioteki standardowej Pythona. `pytest` i `jsonschema` służą testom.

## Budowa

- [lexicon.py](factory/lexicon.py): ręcznie wpisane cechy czasowników. `CORE` to zestaw 25, `PROBES` tylko sprawdza reguły i nie trafia do paczek.
- [engine.py](factory/engine.py): reguły odmiany, bloki i objaśnienia.
- [spelling.py](factory/spelling.py): sylaby i akcent po dołączeniu zaimka.
- [export.py](factory/export.py): zapis paczki v1, zawsze identyczny co do bajtu.

Hasło jest regularne, gdy zmienia się najwyżej pisownia (*busqué*). Zmiana i na y (*leyó*) i nieregularny imiesłów dają „nieregularny”.

## Dodawanie czasownika

1. Dopisz go w `lexicon.py` ze wszystkimi nieregularnościami. Czasownik spoza listy kończy się błędem, żeby nieregularny nie przeszedł jako regularny.
2. Dopisz do testów formy wpisane ręcznie, nie skopiowane z silnika.
3. Porównaj całą tabelę z niezależnym źródłem.

Zawartość paczek opisuje `RELEASES` w `export.py`. Pliku w `content/` nie poprawiaj ręcznie: zmień dane i wyeksportuj go ponownie. Paczka z `out/` jest szkicem. Do nauki trafia dopiero po porównaniu ze źródłami, raporcie `spanish-checker` i zgodzie właściciela.
