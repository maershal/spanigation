"""One shared note for each tense. Drafts written by AI, reviewed like every other Polish text."""


def _note(category: str, meaning: str, cues: str, contrast: str, pitfall: str, *examples: tuple[str, str, str]) -> dict:
    return {"category": category, "meaningPl": meaning, "cuesPl": cues, "pitfallPl": pitfall, "contrastPl": contrast,
            "examples": [{"es": es, "pl": pl, "whyPl": why} for es, pl, why in examples]}


# The note for ind.pret lives in the starter deck.
NOTES = {note["category"]: note for note in (
    _note("ind.pres",
          "Presente opisuje to, co dzieje się teraz, co regularnie się powtarza albo jest stale prawdziwe. "
          "Może też mówić o zaplanowanej, bliskiej przyszłości.",
          "Określenia ahora, todos los días, normalmente, los lunes często towarzyszą presente, ale same nie wybierają czasu.",
          "Trabajo en casa to zwyczaj albo stan. Estoy trabajando podkreśla czynność, która właśnie trwa.",
          "Polskie „zrobię” wygląda jak czas teraźniejszy, ale mówi o przyszłości. Po hiszpańsku hago to „robię”, "
          "a „zrobię” to zwykle voy a hacer albo haré.",
          ("Trabajo en casa los viernes.", "W piątki pracuję w domu.", "Stały zwyczaj, powtarzany co tydzień."),
          ("Vivimos en Sevilla desde hace dos años.", "Mieszkamy w Sewilli od dwóch lat.",
           "Sytuacja zaczęła się wcześniej i trwa do dziś."),
          ("¿Qué haces? Leo el periódico.", "Co robisz? Czytam gazetę.", "Czynność w chwili rozmowy."),
          ("Mañana salimos a las ocho.", "Jutro wychodzimy o ósmej.", "Zaplanowana, bliska przyszłość.")),
    _note("ind.impf",
          "Pretérito imperfecto pokazuje przeszłość od środka: tło, stan, zwyczaj albo czynność w toku, "
          "bez wskazywania jej końca.",
          "Określenia antes, de pequeño, todos los veranos, mientras często towarzyszą imperfecto, ale same nie wybierają czasu.",
          "Reguła filmu: imperfecto buduje tło (co trwało lub zwykle się działo?), indefinido przesuwa akcję (co się wydarzyło?).",
          "Samo długie trwanie nie wystarcza. Gdy podajesz zamknięty okres, np. tres años, zwykle potrzebujesz indefinido: "
          "viví tres años en Madrid.",
          ("De pequeño vivía cerca del mar.", "W dzieciństwie mieszkałem blisko morza.", "Dawny stan bez wskazania końca."),
          ("Todos los veranos íbamos a la playa.", "Każdego lata jeździliśmy na plażę.", "Powtarzający się dawny zwyczaj."),
          ("Leía en el sofá cuando sonó el teléfono.", "Czytałem na kanapie, kiedy zadzwonił telefon.",
           "Czytanie to tło, telefon to wydarzenie."),
          ("Eran las diez y llovía.", "Była dziesiąta i padało.", "Godzina i pogoda opisują tło.")),
    _note("ind.perf",
          "Pretérito perfecto compuesto łączy przeszłość z teraźniejszością: zdarzenie należy do okresu, który jeszcze trwa, "
          "albo jego skutek jest ważny teraz.",
          "Określenia hoy, esta semana, todavía no, alguna vez często towarzyszą perfecto, ale same nie wybierają czasu.",
          "W większości Hiszpanii powiesz hoy he comido pronto, ale ayer comí pronto. Dzisiejszy dzień jeszcze trwa, "
          "wczorajszy jest zamknięty.",
          "Nie rozdzielaj haber i imiesłowu: ya lo he visto, nie he ya visto. Imiesłów po haber się nie odmienia: ella ha vuelto.",
          ("Hoy he desayunado en casa.", "Dziś jadłem śniadanie w domu.", "Dzisiejszy dzień jeszcze trwa."),
          ("¿Has estado alguna vez en Granada?", "Byłeś kiedyś w Granadzie?", "Pytanie o doświadczenie z całego życia do teraz."),
          ("Todavía no hemos comprado las entradas.", "Jeszcze nie kupiliśmy biletów.", "Brak biletów jest ważny teraz."),
          ("He perdido las llaves y no puedo entrar.", "Zgubiłem klucze i nie mogę wejść.", "Skutek trwa: nadal stoję przed drzwiami.")),
)}
