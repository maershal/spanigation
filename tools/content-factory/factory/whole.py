"""Draft explanations for the forms that the engine leaves without blocks: soy, voy, he, estoy.

A form that comes from another word is one replacement of the whole infinitive, never a made-up split.
Only where the infinitive really gives the stem are the stem and the ending shown.
"""

from .engine import PRONOUN, REGULAR_FORM, STRESS, Answer, Block, Form, _tidy

TENSES = {"ind.pres": "presente", "ind.pret": "indefinido", "ind.impf": "imperfecto"}
WHO = {"3sg": "usted", "1pl": "nosotros", "3pl": "ustedes"}
STEM, WHOLE = "rdzeń i końcówka", "zamiana całego słowa"

# Endings after the stem of the infinitive, with the reason. The other forms have no such stem.
_ESTAR = "W presente czasownika estar akcent pada na końcówkę, dlatego -{} ma tu znak akcentu."
_FROM_SUBJUNCTIVE = "Rozkaz dla {} to forma z presente de subjuntivo."
KEPT = {
    "estar.pres.1sg": ("oy", "Nieregularna forma yo: zamiast -o jest -oy."),
    "estar.pres.2sg": ("ás", _ESTAR.format("ás")),
    "estar.pres.3sg": ("á", _ESTAR.format("á")),
    "estar.pres.1pl": ("amos", REGULAR_FORM),
    "estar.pres.2pl": ("áis", REGULAR_FORM),
    "estar.pres.3pl": ("án", _ESTAR.format("án")),
    "haber.pres.2pl": ("éis", REGULAR_FORM),
    "dar.imp.aff.3sg": ("é", _FROM_SUBJUNCTIVE.format("usted") + " Znak akcentu odróżnia dé od przyimka de."),
    "dar.imp.aff.1pl": ("emos", _FROM_SUBJUNCTIVE.format("nosotros")),
    "dar.imp.aff.3pl": ("en", _FROM_SUBJUNCTIVE.format("ustedes")),
}
ACCENTS = {"sé": "Znak akcentu odróżnia sé od zaimka se."}
# The only command with two answers. The common one comes first.
LET_US_GO = {
    "vamos": "W rozkazie dla nosotros ir ma zwykle tę samą formę co w presente.",
    "vayamos": f"{_FROM_SUBJUNCTIVE.format('nosotros')} Częściej mówi się {{}}.",
}


def explain(form: Form, answer: Answer) -> tuple[str, tuple[Block, ...], str]:
    """The way of explaining, the blocks and the Polish rule of an answer without blocks."""
    verb = form.verb
    if form.id in KEPT:
        ending, why = KEPT[form.id]
        inf = verb.base[-2:]
        return (STEM, _tidy([("keep", verb.root), ("remove", inf), ("add", ending)]),
                f"{why} Odrzuć -{inf}, do {verb.root}- dodaj -{ending}.")
    if answer.text == "idos":
        return (STEM, (("keep", "i"), ("remove", "r"), ("remove", "se"), ("add", "d"), ("add", "os")),
                "Rozkaz dla vosotros to id z zaimkiem os. Tylko w tym czasowniku -d zostaje przed os.")
    if answer.text == "iros":
        return (STEM, (("keep", "ir"), ("replace", "se", "os")),
                "To bezokolicznik ir z zaimkiem os. Tak często mówi się zamiast idos i norma to dopuszcza.")
    if not verb.pronominal:
        return WHOLE, (("replace", verb.lemma, answer.text),), f"{_why(form, answer.text)} Zapamiętaj: {answer.text}."
    pronoun = PRONOUN[form.person]
    if form.category != "imp.aff":
        text = answer.text.removeprefix(f"{pronoun} ")
        return (WHOLE, (("add", f"{pronoun} "), ("replace", verb.base, text), ("remove", "se")),
                f"Zaimek {pronoun} stoi przed czasownikiem. {_why(form, text)} Zapamiętaj: {answer.text}.")
    text = answer.text.removesuffix(pronoun)
    how = f"Zaimek {pronoun} dołącz na końcu."
    if form.person == "1pl":
        how += f" Przed {pronoun} znika -s."
    if form.person != "2sg":
        how += STRESS
    return (WHOLE, (("replace", verb.base, text), ("remove", "se"), ("add", pronoun)),
            f"{_why(form, answer.text)} {how} Zapamiętaj: {answer.text}.")


def _why(form: Form, text: str) -> str:
    """Never calls a form more irregular than it is."""
    lemma = form.verb.base
    if form.category == "imp.aff":
        if form.person == "2sg":
            why = "Krótka, nieregularna forma rozkazu dla tú."
        elif form.person == "1pl" and lemma == "ir":
            common = form.answers[0].text
            return LET_US_GO["vamos" if text == common else "vayamos"].format(common)
        else:
            why = f"Rozkaz dla {WHO[form.person]} to nieregularna forma z presente de subjuntivo."
    elif form.category == "ind.pret":
        why = "Ser i ir mają w indefinido te same, całkowicie nieregularne formy."
    elif lemma in ("dar", "saber"):
        why = "Nieregularna forma yo."
    elif lemma == "haber":
        why = "W presente wszystkie formy haber poza habéis są nieregularne."
    else:
        why = f"{lemma.capitalize()} ma w {TENSES[form.category]} formy, których nie da się utworzyć z bezokolicznika."
    return f"{why} {ACCENTS[text]}" if text in ACCENTS else why


REPORT = """# Brakujące objaśnienia form i rozkazy, których nie uczymy

Szkic przygotowany przez narzędzie. Nic z niego nie jest w aplikacji ani w `content/`.

## Skąd braki

W zatwierdzonych paczkach {count} odpowiedzi nie ma objaśnienia budowy: {verbs}. Silnik celowo zostawia je bez bloków (`blocks = None`), żeby nie uczyć fałszywego podziału.

## Propozycja

- **{whole} odpowiedzi: zamiana całego słowa.** Bezokolicznik nie daje tu rdzenia albo forma jest zbyt krótka na uczciwy podział. Zaimek przy irse jest osobnym blokiem.
- **{stem} odpowiedzi: rdzeń i końcówka.** Bezokolicznik daje tu rdzeń: est-, hab-, d-, i-.

Różnica wobec zlecenia: *habéis*, *dé*, *demos* i *den* mają rdzeń i końcówkę, a nie zamianę całego słowa, bo są zbudowane jak *coméis*, *hable*, *hablemos* i *hablen*; *dé* ma tylko dodatkowy znak akcentu. Zamiana pokazałaby je w aplikacji jako „Silnie nieregularna”, a to nieprawda. *Doy* zostało zgodnie ze zleceniem całą zamianą. Uczciwy byłby też podział d + oy, jak w *estoy*; wtedy aplikacja połączyłaby obie formy w „Podobnie”.

| Forma | Odpowiedź | Sposób | Bloki | Objaśnienie |
|---|---|---|---|---|
{rows}

## Rozkazy, których nie uczymy

Paczka `szkic-rozkazy-nie-dotyczy` ma {gaps} wpisów „Nie dotyczy” dla {silent} czasowników, po jednym na osobę. {own} wpisów ma własny, wcześniejszy powód (np. *llover*, *soler*); pozostałe dostają: „{reason}”

Różnica wobec zlecenia: z listy 62 czasowników bez kart z rozkazem szkic pomija {in_use}. Ich polecenia są w zwykłym użyciu: *¡Estate quieto!*, *Importa el archivo*, *¡Piérdete!*, *Quiéreme*. „Nie dotyczy” byłoby tu nieprawdą, więc zostaje „Brak danych” do czasu dodania form.

Do decyzji: „Nie dotyczy” znaczy w aplikacji, że formy nie ma. Przy większości tych czasowników polecenie twierdzące istnieje, tylko jest rzadkie albo książkowe, np. *Sepa usted que…*. Dlatego powód mówi „rzadkie lub nienaturalne”, a nie „nie istnieje”. Do rozstrzygnięcia, czy to wystarcza na wpis „Nie dotyczy”, zwłaszcza przy *saber*. Późniejsze dodanie takiej formy wymaga najpierw wycofania wpisu „Nie dotyczy”.

Czasowniki: {silent_verbs}.

## Osobna uwaga: „Podobnie”

*Leyó*, *oíste* i *ten* nadal nie mają w aplikacji podobnych form, bo zapytanie `changedForms` pomija zmiany samej końcówki. Ten szkic tego nie zmienia.

## Co dalej

1. `spanish-checker` czyta obie paczki z `out/`.
2. Właściciel zatwierdza je po raporcie.
3. Dopiero wtedy trafiają do `content/` i do `APPROVED_LIBRARY`.
"""


def shown(blocks) -> str:
    signs = {"keep": "{}", "add": "+ {}", "remove": "− {}", "replace": "{} → {}"}
    return " · ".join(signs[b[0]].format(*(t.strip() for t in b[1:])) for b in blocks)


def report(forms: list[Form], gaps: list[dict], default: str, in_use: frozenset[str]) -> str:
    rows, ways, verbs = [], [], {}
    for form in forms:
        for answer in form.answers:
            if not answer.blocks:
                way, blocks, rule = explain(form, answer)
                ways.append(way)
                verbs[form.verb.lemma] = verbs.get(form.verb.lemma, 0) + 1
                rows.append(f"| `{form.id}` | {answer.text} | {way} | {shown(blocks)} | {rule} |")
    silent = list(dict.fromkeys(g["verbId"] for g in gaps))
    return REPORT.format(
        count=len(rows), verbs=", ".join(f"{v} {n}" for v, n in sorted(verbs.items(), key=lambda item: -item[1])),
        whole=ways.count(WHOLE), stem=ways.count(STEM), rows="\n".join(rows), gaps=len(gaps), silent=len(silent),
        own=sum(g["reasonPl"] != default for g in gaps), in_use=", ".join(sorted(in_use)), reason=default, silent_verbs=", ".join(silent))
