# Dodaj własne ćwiczenia z Muse, Claude lub innego agenta

Poniższe polecenie działa jako samodzielny wzór. Skopiuj tekst z ramki, zmień temat i identyfikator paczki. Wynik to **dane dla projektowanej aplikacji**, nie instalator. Przykład zakłada, że [madryt-demo.json](madryt-demo.json) jest już w bibliotece. Nie trzeba udostępniać agentowi historii nauki ani całego słownika.

```text
Przygotuj oryginalne ćwiczenia z hiszpańskiego dla osoby polskojęzycznej.
Wariant: Hiszpania (es-ES). Temat: weekend w Walencji. Poziom A2.
Identyfikator nowej paczki: walencja-01. Tytuł: Weekend w Walencji.
Zwróć tylko jeden poprawny obiekt JSON UTF-8, bez Markdown i komentarzy.

Utwórz 8 różnych ćwiczeń, po dwa dla każdej wskazanej formy.
Masz użyć wyłącznie tych istniejących identyfikatorów i znaczeń:
- tener.pres.2pl | tener | presente | vosotros | tenéis
- hacer.pret.2pl | hacer | indefinido | vosotros | hicisteis
- ir.impf.2sg | ir | imperfecto | tú | ibas
- ir.pret.2sg | ir | indefinido | tú | fuiste

Format odpowiedzi (zastąp wartości w nawiasach ostrych; rozwiń listę):
{
  "schemaVersion": 1,
  "packId": "walencja-01",
  "titlePl": "Weekend w Walencji",
  "locale": "es-ES",
  "source": "AI: do sprawdzenia",
  "verbs": [],
  "forms": [],
  "exercises": [
    {
      "id": "walencja-01.01",
      "level": "A2",
      "topic": "<krótki temat po polsku>",
      "formIds": ["<jeden identyfikator z listy>"],
      "es": "<naturalne zdanie lub krótki dialog z jedną luką ___>",
      "pl": "<pełne, naturalne tłumaczenie uzupełnionego tekstu>",
      "whyPl": "<1-2 krótkie zdania: dlaczego ta osoba i czas lub na czym polega pułapka>"
    }
  ]
}

Numeruj ćwiczenia od .01 do .08. Nie dodawaj nowych form ani haseł.
Aplikacja pokaże bezokolicznik, osobę i czas. Nie wstawiaj ich jako
instrukcji do zdania. Odpowiedź wstawiana w ___ ma pasować bez zmian.
W zadaniach z ir zestaw dawny zwyczaj (ibas) z pojedynczym zakończonym
zdarzeniem (fuiste). Unikaj zdań, w których równie sensowne byłoby ser.
Nie opieraj całej reguły na jednym słowie typu hoy. Unikaj kopii zdań,
nazw prawdziwych osób i danych prywatnych. Sprawdź akcenty, tłumaczenia,
liczbę luk, identyfikatory oraz liczbę ćwiczeń przed zwróceniem JSON.
```

## Jak używać tego wzoru

- **Inny temat:** zmień np. na „szukanie mieszkania", podaj nowy `packId` i zmień prefiks identyfikatorów ćwiczeń. Przy poprawianiu tej samej paczki zachowaj dotychczasowe identyfikatory.
- **Inna odmiana:** aplikacja ma podstawiać do polecenia zaznaczone formy wraz z ich identyfikatorami. To bezpieczniejsze niż proszenie modelu o ponowne tworzenie tabel.
- **Nowe czasowniki i odmiany:** [madryt-demo.json](madryt-demo.json) pokazuje pełny wariant z niepustymi `verbs` i `forms`. Nowe formy wymagają osobnego sprawdzenia przed użyciem do oceniania odpowiedzi.
- **Poprawka:** skopiuj raport błędów i dopisz: „Popraw tylko wskazane wpisy, zachowaj wszystkie ID i zwróć całą poprawioną paczkę jako JSON".
