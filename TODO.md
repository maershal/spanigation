# Do zrobienia i znane problemy

## Przed codziennym użyciem
- [x] Decyzja: hiszpański sprawdza subagent `spanish-checker` (reguła w CLAUDE.md).
- [ ] Porównać formy z dle.rae.es w przeglądarce; strona blokuje automatyczny odczyt.
- [ ] Zgoda na poprawki polskich tekstów pochodzących z `docs/`: Madryt 01.09 (przekład *salir por*), Madryt 01.01 i Walencja 01.01 („akcent nad e”).

- [x] Talia startowa zatwierdzona i włączona. Wersja próbna, która wczytała ją wcześniej jako przykład, zachowa stare oznaczenie do wyczyszczenia danych.
- [ ] Opcjonalne uwagi subagenta do talii: przykład w pułapce i kontrast z *perfecto compuesto* w notce, pełniejsze znaczenia *aprender* i *conseguir*, powód pisowni *hizo*, zbieżność form *nosotros* z presente.

## Przed etapem 08
- [ ] Zgłoszenie niejasnego zdania ma w jednej transakcji wyłączyć treść i wywołać `voidAttempt` (etap 09).
- [ ] Talia wbudowana: wczytanie do biblioteki, która ma już takie same hasła (np. z Madrytu), jest dziś odrzucane w całości. Użyć reguł różnic z importu.
- [ ] Nakładanie nowszej wersji talii wbudowanej; skrót treści jest już zapisywany w `import_batches`.
- [ ] Format wartości „przed” i „po” w tabeli `changes`. Wczytanie talii startowej nie tworzy tych wpisów.
- [ ] Kolizja nowej formy z wyłączeniem `notApplicable` już zapisanym w bibliotece (i odwrotnie).
- [ ] Ponowna kontrola objaśnień i zdań już będących w bibliotece, gdy paczka zmienia ich hasło lub formę.
- [ ] Zmierzyć odczyt paczki bliskiej 5 MiB na telefonie.

## Po etapie 06
- [x] Karta w nowym układzie: rozdział C „Ćwicz”, decyzja 38.
- [ ] Decyzja właściciela: przy wpisie będącym inną formą rozdział C podaje polski sens (*hablo* „mówię”, *habló* „mówił/mówiła”). Dane nie mają znaczeń poszczególnych form, więc ekran podaje osobę i czas.
- [ ] Decyzja właściciela: plakietka pokazuje pełną nazwę z rejestru, „Pretérito perfecto simple (indefinido)”, a przykłady w rozdziale C krótszą, „Pretérito indefinido”.

## Po etapie 07
- [x] „Książka” i „Posłuchaj” na karcie oraz zapis pomocy.
- [ ] Sprawdzić, czy telefon właściciela ma głos es-ES działający offline, i posłuchać go.
- [ ] Decyzja właściciela: rozdział C chce wyróżnić formę w przykładach notki, ale paczka v1 nie mówi, które to słowo. Potrzebne nowe pole w formacie albo rezygnacja. Na razie całe zdanie jest pogrubione.
- [ ] Ustawienia mają wyjaśniać, jak doinstalować głos es-ES (rozdział C „Wymowa”). Zrobić razem z ekranem Ustawień.
- [ ] Właściciel ocenia na telefonie książkę na jednym ekranie (decyzja 39).

## Przed Biblioteką (etapy 10–11)
- [ ] Tabela wyłączeń z ćwiczeń i pierwsza prawdziwa migracja bazy (decyzja 41). Wcześniej nie pokazywać przełącznika.

## Prompty
- [ ] Prompt 08. Prompty 05–07 nie są zapisane w `docs/prompty/`; były tylko w rozmowie.

## Przed quizami (etap 09)
- [ ] Zdanie nie mówi, którego zaimka dotyczy, np. *ellos* czy *ustedes*. Filtr samego *ustedes* pomija więc zdania w 3. osobie. Ustalić, jak to oznaczać.
- [ ] Runda zamraża tylko odpowiedzi formy docelowej, czyli zakłada pytanie z podanym czasem. Przy ukrywaniu czasu dodać pozostałe dopuszczone formy.

## Przed etapem 14
- [ ] Zmierzyć planowanie na telefonie przy 2000 haseł; w razie potrzeby grupować kandydatów już w zapytaniu.

## Przed odbiorem M1
- [ ] Model telefonu i wersja Androida właściciela.
- [ ] Próba na Androidzie 8.0 (API 26); brak obrazu emulatora.
- [ ] TalkBack na ekranie ćwiczeń i w książce.
- [ ] Próba na telefonie: pomyłka → książka → powrót → powtórka.

## Dokumentacja źródłowa
- [ ] Urwany tekst w `docs/01-Wymagania.md`, wiersze 430 i 474, oraz w `docs/02-Przygotowanie.md`.
- [ ] Brak dokumentów 00 i 03 oraz promptów od 06.

## Znane ostrzeżenia
- Lint proponuje nowszy Compose i Kotlin. Wersje są celowe, patrz [DECISIONS.md](DECISIONS.md) 5 i 6.
