"""Builds every form together with the blocks that explain it.

Blocks turn the infinitive into the answer. Whole irregular tables (soy, voy) carry no blocks,
because there is no honest analysis to show.
"""

from dataclasses import dataclass, replace

from .lexicon import VERBS, Verb
from .spelling import ACCENTED, PLAIN, attach, nfc, nuclei, stressed_vowel

SIX = ("1sg", "2sg", "3sg", "1pl", "2pl", "3pl")
FIVE = SIX[1:]
BOOT = ("1sg", "2sg", "3sg", "3pl")
PRONOUN = dict(zip(SIX, ("me", "te", "se", "nos", "os", "se")))
COMPOUND = {
    "ind.perf": "ind.pres", "ind.plup": "ind.impf", "ind.futperf": "ind.fut", "ind.condperf": "ind.cond",
    "subj.perf": "subj.pres", "subj.plup": "subj.impf",
}
PERIPHRASES = {"peri.ir_a": ("ir", " a "), "peri.estar_ger": ("estar", " "), "peri.acabar_de": ("acabar", " de ")}
CATEGORIES = (
    "ind.pres", "ind.pret", "ind.impf", "ind.perf", "ind.plup", "ind.fut", "ind.futperf", "ind.cond",
    "ind.condperf", "subj.pres", "subj.perf", "subj.impf", "subj.plup", "imp.aff", "imp.neg",
    "nf.ger", "nf.part", *PERIPHRASES,
)
PRESENT = {
    "ar": "o as a amos áis an", "er": "o es e emos éis en", "ir": "o es e imos ís en",
}
SUBJUNCTIVE = {"ar": "e es e emos éis en", "er": "a as a amos áis an", "ir": "a as a amos áis an"}
PRETERITE = {
    "ar": "é aste ó amos asteis aron", "er": "í iste ió imos isteis ieron", "ir": "í iste ió imos isteis ieron",
}
STRONG_PRETERITE = "e iste o imos isteis ieron"
IMPERFECT = {
    "ar": "aba abas aba ábamos abais aban", "er": "ía ías ía íamos íais ían", "ir": "ía ías ía íamos íais ían",
}
FUTURE = "é ás á emos éis án"
WEAK = {("e", "ie"): "i", ("o", "ue"): "u", ("e", "i"): "i"}
REGULAR = "Odmiana regularna w tym czasie."
REGULAR_FORM = "Ta forma jest regularna."
NO_REASON = (REGULAR, REGULAR_FORM)
ONE_SYLLABLE = "Forma jednosylabowa nie ma znaku akcentu."
# Friais and riais: only the spelling counts them as one syllable, and dé in the same tense does have an accent.
ONE_WRITTEN_SYLLABLE = "W pisowni to jedna sylaba, dlatego ta forma nie ma znaku akcentu."
HIATUS = "Akcent nad í pokazuje, że to osobna sylaba."
SUBJ = "presente de subjuntivo"
STRESS = " Znak akcentu pokazuje, że nacisk zostaje na tej samej sylabie."
AUXILIARIES = {"acabar": Verb("acabar")}

Block = tuple[str, ...]  # (op, text) or ("replace", from, to)


@dataclass(frozen=True)
class Answer:
    text: str
    blocks: tuple[Block, ...] | None = None
    why: str = ""
    how: str = ""
    kinds: frozenset[str] = frozenset({"regular"})

    @property
    def rule(self) -> str:
        return " ".join(part for part in (self.why, self.how) if part)


@dataclass(frozen=True)
class Form:
    verb: Verb
    category: str
    person: str
    answers: tuple[Answer, ...]

    @property
    def id(self) -> str:
        return f"{self.verb.id}.{self.category.removeprefix('ind.')}.{self.person}"


def source_of(blocks) -> str:
    return "".join(b[1] for b in blocks if b[0] != "add")


def result_of(blocks) -> str:
    return "".join(b[-1] for b in blocks if b[0] != "remove")


def _tidy(blocks) -> tuple[Block, ...]:
    """Drop empty blocks and turn replacements that change nothing into kept text."""
    out = []
    for block in blocks:
        if block[0] == "replace":
            old, new = block[1:]
            block = ("keep", old) if old == new else ("add", new) if not old else ("remove", old) if not new else block
        if block[1]:
            out.append(block)
    return tuple(out)


def _respell(blocks, target: str) -> tuple[Block, ...]:
    """Change accents in the result so that it reads as target; lengths are equal."""
    out, at = [], 0
    for block in blocks:
        if block[0] == "remove":
            out.append(block)
            continue
        text = block[-1]
        wanted = target[at : at + len(text)]
        at += len(text)
        if text == wanted:
            out.append(block)
        elif block[0] == "keep":
            i = next(i for i, (a, b) in enumerate(zip(text, wanted)) if a != b)
            out += [("keep", text[:i]), ("replace", text[i], wanted[i]), ("keep", text[i + 1 :])]
        else:
            out.append((*block[:-1], wanted))
    return _tidy(out)


@dataclass(frozen=True)
class Stem:
    """Pairs (infinitive part, form part) plus the reasons why they differ."""

    pieces: tuple[tuple[str, str], ...]
    why: str = ""
    kinds: frozenset[str] = frozenset()

    @property
    def text(self) -> str:
        return "".join(new for _, new in self.pieces)


def _split_at_vowel(verb: Verb, new: str) -> tuple[tuple[str, str], ...]:
    at = verb.root.rindex(verb.change[0])
    old = verb.root[at]
    return (verb.root[:at],) * 2, (old, new), (verb.root[at + 1 :],) * 2


def _plain_stem(verb: Verb) -> Stem:
    return Stem(_split_at_vowel(verb, verb.change[0]) if verb.change else ((verb.root, verb.root),))


def _special_stem(verb: Verb, stem: str, why: str, kind: str) -> Stem:
    root = verb.root
    if stem.startswith(root):
        pieces = ((root, root), ("", stem[len(root) :]))
    elif stem.startswith(root[:-1]) and len(root) > 3:
        pieces = ((root[:-1], root[:-1]), (root[-1], stem[len(root) - 1 :]))
    else:
        pieces = ((root, stem),)
    return Stem(pieces, why, frozenset({kind}))


def _spelled(verb: Verb, stem: Stem, ending: str) -> Stem:
    """Keep the sound of the last consonant: busqué, consigo, empecé."""
    first = ending[0].translate(PLAIN)
    if verb.group == "ar" and first == "e":
        rules = (("gu", "gü"), ("c", "qu"), ("g", "gu"), ("z", "c"))
    elif verb.group != "ar" and first in "ao":
        rules = (("gu", "g"), ("g", "j"), ("c", "z"))
    else:
        return stem
    old, last = stem.pieces[-1]
    if old != last:
        return stem
    for a, b in rules:
        if last.endswith(a):
            head = last[: -len(a)]
            pieces = (*stem.pieces[:-1], (head, head), (a, b))
            why = f"{stem.why} Przed {first} piszemy tu {b} zamiast {a}. Wymowa się nie zmienia.".strip()
            return Stem(pieces, why, stem.kinds | {"spelling"})
    return stem


def _drop_se(verb: Verb) -> list[Block]:
    return [("remove", "se")] if verb.pronominal else []


def _join(verb: Verb, stem: Stem, ending: str, regular: str = REGULAR) -> Answer:
    text, why, kinds = stem.text, stem.why, set(stem.kinds)
    vowel_end = text[-1:] in tuple("aeou") and not text.endswith(("gu", "qu"))  # the u of gu, qu is silent
    if vowel_end and ending[:2] in ("ió", "ie") and verb.group != "ar":
        ending = "y" + ending[1:]
        why = f"{why} Litera i bez akcentu między samogłoskami zmienia się tu w y.".strip()
        kinds.add("y")
    elif text and text[-1] in "aeo" and ending[0] == "i" and ending[1:2] not in tuple("aeoó"):
        ending = "í" + ending[1:]
        why = f"{why} {HIATUS}".strip()
        kinds.add("hiatus")
    elif text and text[-1] in "ií" and verb.group == "ir" and ending[0] == "i":
        ending = ending[1:]
    whole = text + ending
    if len(nuclei(whole)) == 1 and ending.translate(PLAIN) != ending:
        reason = ONE_WRITTEN_SYLLABLE if ending == "áis" and verb.group == "ir" else ONE_SYLLABLE
        ending = ending.translate(PLAIN)  # rio, riais, vi, veis
        why = f"{why} {reason}".strip()
        kinds.add("one syllable")
    inf = verb.base[-2:]
    blocks = _tidy([*(("replace", a, b) for a, b in stem.pieces),
                    ("remove", inf), *_drop_se(verb), ("add", ending)])
    where = f"do {text}- dodaj -{ending}" if text else f"dodaj -{ending}"
    cut = f"{inf} i -se" if verb.pronominal else inf
    return Answer(text + ending, blocks, why or regular, f"Odrzuć -{cut}, {where}.",
                  frozenset(kinds or {"regular"}))


def _full(verb: Verb, key: str) -> list[tuple[Answer, ...]] | None:
    if key not in verb.full:
        return None
    return [tuple(Answer(t, kinds=frozenset({"full"})) for t in cell.split("/")) for cell in verb.full[key].split()]


def _changed(verb: Verb, new: str, why: str, kind: str = "vowel") -> Stem:
    if new == "i" and verb.root.endswith("e") and kind == "stressed":
        new = "í"
    if new in ("í", "ú"):
        why += f" Akcent nad {new} pokazuje, że to osobna sylaba."
    return Stem(_split_at_vowel(verb, new), why, frozenset({"vowel"}))


def _where(verb: Verb, persons: str) -> str:
    """Names the persons, unless the verb has only the third one: nieva, duele."""
    return "" if "1sg" in verb.gaps else f" w formach {persons}"


def _honest(cells: dict[str, tuple[Answer, ...]]) -> dict[str, tuple[Answer, ...]]:
    """A tense is called regular only when all six persons are; otherwise only the form is."""
    if all(a.why == REGULAR for answers in cells.values() for a in answers):
        return cells
    return {p: tuple(replace(a, why=REGULAR_FORM) if a.why == REGULAR else a for a in answers)
            for p, answers in cells.items()}


def _present(verb: Verb) -> dict[str, tuple[Answer, ...]]:
    if full := _full(verb, "ind.pres"):
        return dict(zip(SIX, full))
    out = {}
    for person, ending in zip(SIX, PRESENT[verb.group].split()):
        if cell := _full(verb, f"ind.pres.{person}"):
            out[person] = cell[0]
            continue
        stem = _plain_stem(verb)
        if person == "1sg" and verb.yo:
            stem = _special_stem(verb, verb.yo, f"Dla yo {verb.lemma} ma nieregularny temat {verb.yo}-.", "yo")
        elif verb.change:
            a, b = verb.change
            persons = "tú, él i ellos" if verb.yo and b not in verb.yo else "yo, tú, él i ellos"
            if person not in BOOT:
                stem = replace(stem, why=f"Tutaj {a} zostaje. W tym czasie {verb.lemma} zmienia {a} na {b} "
                                         f"tylko w formach {persons}.")
            else:
                stem = _changed(verb, b, f"W tym czasie {verb.lemma} zmienia {a} na {b}{_where(verb, persons)}.", "stressed")
        if verb.glide and person in BOOT and not (person == "1sg" and verb.yo):
            stem = Stem((*stem.pieces, ("", "y")), "W tej formie przed końcówką pojawia się y.", frozenset({"y"}))
        out[person] = (_join(verb, _spelled(verb, stem, ending), ending),)
    return _honest(out)


def _subjunctive(verb: Verb) -> dict[str, tuple[Answer, ...]]:
    if full := _full(verb, "subj.pres"):
        return dict(zip(SIX, full))
    out = {}
    for person, ending in zip(SIX, SUBJUNCTIVE[verb.group].split()):
        stem = _plain_stem(verb)
        if verb.subj:
            stem = _special_stem(verb, verb.subj, f"W tym czasie {verb.lemma} ma nieregularny temat {verb.subj}-.", "subj")
        elif verb.yo:
            stem = _special_stem(verb, verb.yo, f"Temat {verb.yo}- pochodzi z formy yo w presente: {verb.yo}o.", "yo")
        elif verb.change:
            a, b = verb.change
            weak = WEAK.get(verb.change) if verb.group == "ir" else None
            if weak == b:
                stem = _changed(verb, b, f"W tym czasie {verb.lemma} zmienia {a} na {b} we wszystkich osobach.",
                                "stressed" if person in BOOT else "vowel")
            elif person in BOOT:
                rest = f", a dla nosotros i vosotros {a} na {weak}" if weak else ""
                stem = _changed(verb, b, f"W tym czasie {verb.lemma} zmienia {a} na {b}"
                                          f"{_where(verb, 'yo, tú, él i ellos')}{rest}.")
            elif weak:
                stem = _changed(verb, weak, f"W tym czasie {verb.lemma} zmienia {a} na {weak} dla nosotros i vosotros, "
                                            f"a w pozostałych osobach {a} na {b}.")
            else:
                stem = replace(stem, why=f"Tutaj {a} zostaje. W tym czasie {verb.lemma} zmienia {a} na {b}, "
                                         "ale nie dla nosotros i vosotros.")
        elif verb.glide:
            stem = Stem((*stem.pieces, ("", "y")), "W tym czasie przed końcówką pojawia się y.", frozenset({"y"}))
        out[person] = (_join(verb, _spelled(verb, stem, ending), ending),)
    return _honest(out)


def _preterite(verb: Verb) -> dict[str, tuple[Answer, ...]]:
    if full := _full(verb, "ind.pret"):
        return dict(zip(SIX, full))
    out = {}
    weak = WEAK.get(verb.change) if verb.group == "ir" else None
    endings = (STRONG_PRETERITE if verb.pret else PRETERITE["er" if verb.er_pret else verb.group]).split()
    for person, ending in zip(SIX, endings):
        stem = _plain_stem(verb)
        if verb.pret:
            strong, why = verb.pret, f"W tym czasie {verb.lemma} przyjmuje nieregularny temat {verb.pret}-."
            if person == "3sg" and strong.endswith("c"):
                strong = strong[:-1] + "z"
                why = f"W tym czasie {verb.lemma} ma temat {verb.pret}-, a dla él, ella i usted piszemy {strong}-."
            if person == "3pl" and strong.endswith("j"):
                ending = "eron"
                why += " Taki temat zakończony na j łączy się z -eron, a nie z -ieron."
            stem = Stem(((verb.root, strong),), why, frozenset({"strong"}))
        elif verb.er_pret:
            stem = replace(stem, why=f"W tym czasie {verb.lemma} przyjmuje końcówki czasowników na -er i -ir.",
                           kinds=frozenset({"other endings"}))
        elif weak:
            a = verb.change[0]
            if person in ("3sg", "3pl"):
                stem = _changed(verb, weak, f"W tym czasie {verb.lemma} zmienia {a} na {weak} "
                                            "tylko w trzeciej osobie obu liczb.")
            else:
                stem = replace(stem, why=f"Tutaj {a} zostaje. W tym czasie {verb.lemma} zmienia {a} na {weak} "
                                         "tylko w trzeciej osobie.")
        out[person] = (_join(verb, _spelled(verb, stem, ending), ending),)
    return _honest(out)


def _imperfect(verb: Verb) -> dict[str, tuple[Answer, ...]]:
    if full := _full(verb, "ind.impf"):
        return dict(zip(SIX, full))
    stem = Stem(((verb.root, verb.root),))
    if verb.impf:
        stem = _special_stem(verb, verb.impf, f"W tym czasie {verb.lemma} ma nieregularny temat {verb.impf}-.", "impf")
    return {p: (_join(verb, stem, e),) for p, e in zip(SIX, IMPERFECT[verb.group].split())}


def _on_infinitive(verb: Verb, endings: str) -> dict[str, tuple[Answer, ...]]:
    base, plain = verb.base, verb.base.translate(PLAIN)
    stem = verb.fut or plain
    if verb.fut:
        head = [("replace", base, stem)]
        why, kinds = f"W tym czasie {verb.lemma} ma nieregularny temat {stem}-.", frozenset({"future"})
    else:
        head = [("replace", a, b) for a, b in zip(base, plain)] if base != plain else [("keep", base)]
        why, kinds = REGULAR, frozenset({"regular"})
        if base != plain:
            why = "W tym czasie bezokolicznik traci akcent."
    out = {}
    for person, ending in zip(SIX, endings.split()):
        blocks = _tidy([*head, ("remove", "se" if verb.pronominal else ""), ("add", ending)])
        if verb.pronominal:
            what = f"Odrzuć -se, do {stem}- dodaj -{ending}."
        elif verb.fut or base != plain:
            what = f"Do {stem}- dodaj -{ending}."
        else:
            what = f"Do całego bezokolicznika dodaj -{ending}."
        out[person] = (Answer(stem + ending, _merge(blocks), why, what, kinds),)
    return out


def _merge(blocks) -> tuple[Block, ...]:
    out: list[Block] = []
    for block in blocks:
        if out and block[0] == out[-1][0] == "keep":
            out[-1] = ("keep", out[-1][1] + block[1])
        else:
            out.append(block)
    return tuple(out)


def _past_subjunctive(verb: Verb, ellos: Answer) -> dict[str, tuple[Answer, ...]]:
    out = {}
    base = ellos.text[:-3]
    for i, person in enumerate(SIX):
        answers = []
        for set_ in (("ra", "ras", "ra", "ramos", "rais", "ran"), ("se", "ses", "se", "semos", "seis", "sen")):
            ending = set_[i]
            stem = base[:-1] + base[-1].translate(str.maketrans("ae", "áé")) if person == "1pl" else base
            how = f"Od formy ellos w indefinido ({ellos.text}) odrzuć -ron i dodaj -{ending}."
            blocks = None
            if ellos.blocks:
                added = ellos.blocks[-1][1]
                blocks = (*ellos.blocks[:-1], ("add", stem[len(base) - len(added) + 3 :] + ending))
            why = "" if ellos.kinds == {"regular"} else "Temat jest taki sam jak w tamtej formie."
            if person == "1pl":
                why = f"{why} Akcent pada na {stem[-1]}.".strip()
            answers.append(Answer(stem + ending, blocks, how, why, ellos.kinds))
        out[person] = tuple(answers)
    return out


def _gerund(verb: Verb) -> Answer:
    if full := _full(verb, "nf.ger"):
        return full[0][0]
    stem = _plain_stem(verb)
    weak = WEAK.get(verb.change) if verb.group == "ir" else None
    if weak:
        stem = _changed(verb, weak, f"W gerundio {verb.lemma} zmienia {verb.change[0]} na {weak}.")
    return _join(verb, stem, "ando" if verb.group == "ar" else "iendo", "Regularne gerundio.")


def _participles(verb: Verb) -> tuple[Answer, ...]:
    regular = _join(verb, Stem(((verb.root, verb.root),)), "ado" if verb.group == "ar" else "ido", "Regularny imiesłów.")
    if not verb.part:
        return (regular,)
    tail = ("remove", "se" if verb.pronominal else "")
    return tuple(
        regular if text == regular.text else Answer(
            text, _tidy([("replace", verb.base, text), tail]),
            f"Nieregularny imiesłów: {verb.base} → {text}.", "Zapamiętaj go w całości.", frozenset({"participle"}))
        for text in verb.part
    )


def _with_pronoun(answer: Answer, pronoun: str, cut: str = "") -> Answer:
    """levanta + te -> levántate; cut is the letter lost before the pronoun."""
    form = answer.text[: len(answer.text) - len(cut)]
    # The stress is that of the full form (levantemos), so it is found before cutting.
    word = attach(answer.text, pronoun) if not cut else _attach_cut(answer.text, cut, pronoun)
    blocks = answer.blocks
    if blocks:
        if cut:
            last = blocks[-1]
            blocks = _tidy([*blocks[:-1], (last[0], last[1][: -len(cut)])])
        blocks = (*_respell(blocks, word[: len(form)]), ("add", pronoun))
    how = f"{answer.how} Zaimek {pronoun} dołącz na końcu."
    if cut:
        how += f" Przed {pronoun} znika -{cut}."
    if word[: len(form)] != form:
        how += STRESS
    return replace(answer, text=word, blocks=blocks, how=how)


def _attach_cut(form: str, cut: str, pronoun: str) -> str:
    at = stressed_vowel(form)
    marked = form[:at] + form[at].translate(ACCENTED) + form[at + 1 :]
    return attach(marked[: -len(cut)], pronoun)


def _from_tense(why: str, tense: str) -> str:
    """A command borrows its form, so the reason must name the tense it comes from."""
    return why.replace("W tym czasie", f"W {tense}")


def _imperative(verb: Verb, present, subjunctive) -> dict[str, tuple[Answer, ...]]:
    out = {}
    if verb.imp_tu:
        blocks = None
        if verb.imp_tu == verb.root:
            blocks = _tidy([("keep", verb.root), ("remove", verb.base[len(verb.root) :]), *_drop_se(verb)])
        elif len(verb.imp_tu) == len(verb.root) > 2:
            blocks = _tidy([("replace", verb.root, verb.imp_tu), ("remove", verb.base[len(verb.root) :]), *_drop_se(verb)])
        tu = Answer(verb.imp_tu, blocks, "Krótka, nieregularna forma rozkazu dla tú.", f"Zapamiętaj: {verb.imp_tu}.",
                    frozenset({"short"}))
    else:
        el = present["3sg"][0]
        why = "Rozkaz dla tú wygląda jak forma él w presente."
        tu = replace(el, why=why if el.why in NO_REASON else f"{why} {_from_tense(el.why, 'presente')}")
    out["2sg"] = (tu,)
    for person, who in (("3sg", "usted"), ("1pl", "nosotros"), ("3pl", "ustedes")):
        if full := _full(verb, f"imp.aff.{person}"):
            out[person] = full[0]
            continue
        form = subjunctive[person][0]
        why = f"Rozkaz dla {who} to forma z presente de subjuntivo."
        out[person] = (replace(form, why=why if form.why in NO_REASON else f"{why} {_from_tense(form.why, SUBJ)}"),)
    base = verb.base
    how = f"Odrzuć -se, a w {base} zamień końcowe -r na -d." if verb.pronominal else "W bezokoliczniku zamień końcowe -r na -d."
    out["2pl"] = (Answer(base[:-1] + "d", _tidy([("keep", base[:-1]), ("remove", "r"), *_drop_se(verb), ("add", "d")]),
                         "Rozkaz dla vosotros tworzymy zawsze tak samo.", how),)
    if verb.pronominal:
        cuts = {"1pl": "s", "2pl": "d"}
        out = {p: tuple(_with_pronoun(a, PRONOUN[p], cuts.get(p, "")) for a in answers) for p, answers in out.items()}
        if whole := _full(verb, "imp.aff.2pl"):  # idos, not íos
            out["2pl"] = whole[0]
    return {p: out[p] for p in FIVE}


def _prefixed(answer: Answer, prefix: str, why: str, how: str | None = None) -> Answer:
    blocks = (("add", prefix), *answer.blocks) if answer.blocks else None
    return replace(answer, text=prefix + answer.text, blocks=blocks, why=why, how=answer.how if how is None else how)


def _simple(verb: Verb) -> dict[str, dict[str, tuple[Answer, ...]]]:
    present, preterite = _present(verb), _preterite(verb)
    return {
        "ind.pres": present,
        "ind.pret": preterite,
        "ind.impf": _imperfect(verb),
        "ind.fut": _on_infinitive(verb, FUTURE),
        "ind.cond": _on_infinitive(verb, IMPERFECT["er"]),
        "subj.pres": _subjunctive(verb),
        "subj.impf": _past_subjunctive(verb, preterite["3pl"][0]),
    }


def _auxiliary(lemma: str) -> dict[str, dict[str, tuple[Answer, ...]]]:
    return _simple(AUXILIARIES.get(lemma) or VERBS[lemma])


def _periphrasis(verb: Verb, category: str, gerund: Answer) -> dict[str, tuple[Answer, ...]]:
    lemma, link = PERIPHRASES[category]
    helper = _auxiliary(lemma)["ind.pres"]
    reason = ""
    if category == "peri.estar_ger":
        core, name = gerund, f"gerundio {gerund.text}"
        reason = "" if gerund.kinds == {"regular"} or not gerund.blocks else gerund.why
    else:
        core = Answer(verb.base, _tidy([("keep", verb.base), ("remove", "se" if verb.pronominal else "")]))
        name = f"bezokolicznik {verb.base}"
    out = {}
    for person in SIX:
        aux = helper[person][0].text
        middle = f", przyimek {link.strip()}" if link.strip() else ""
        why = f"Połącz {aux} (forma {lemma}){middle} i {name}. {reason}".strip()
        if not verb.pronominal:
            out[person] = (_prefixed(core, aux + link, why, ""),)
            continue
        pronoun = PRONOUN[person]
        front = _prefixed(core, f"{pronoun} {aux}{link}", why, f"Zaimek {pronoun} stoi tu przed formą {lemma}.")
        if category == "peri.estar_ger":
            joined = _with_pronoun(gerund, pronoun)
        else:
            joined = Answer(verb.base + pronoun, _merge(_tidy([("keep", verb.base), ("replace", "se", pronoun)])))
        marked = STRESS if category == "peri.estar_ger" else ""
        out[person] = (front, _prefixed(joined, aux + link, why, f"Zaimek {pronoun} jest tu dołączony na końcu.{marked}"))
    return out


def conjugate(lemma: str) -> tuple[list[Form], dict[tuple[str, str], str]]:
    """All forms of a listed verb and the justified gaps in its table."""
    verb = VERBS[lemma]
    simple = _simple(verb)
    gerund, participles = _gerund(verb), _participles(verb)
    table: dict[str, dict[str, tuple[Answer, ...]]] = dict(simple)
    table["imp.aff"] = _imperative(verb, simple["ind.pres"], simple["subj.pres"])
    table["imp.neg"] = {}
    for person in FIVE:
        pronoun = f"{PRONOUN[person]} " if verb.pronominal else ""
        why = "Zakaz to no i forma z presente de subjuntivo."
        table["imp.neg"][person] = tuple(
            _prefixed(a, f"no {pronoun}", (why if a.why in NO_REASON else f"{why} {_from_tense(a.why, SUBJ)}")
                      + (f" Zaimek {pronoun.strip()} stoi przed czasownikiem." if pronoun else ""))
            for a in simple["subj.pres"][person])
    if verb.pronominal:
        for category, cells in simple.items():
            table[category] = {
                p: tuple(_prefixed(a, f"{PRONOUN[p]} ", f"Zaimek {PRONOUN[p]} stoi przed czasownikiem. {a.why}") for a in answers)
                for p, answers in cells.items()}
    haber = _auxiliary("haber")
    for category, tense in COMPOUND.items():
        table[category] = {}
        for person in SIX:
            pronoun = PRONOUN[person] if verb.pronominal else ""
            answers = []
            for part in participles:
                for aux in haber[tense][person]:
                    why = f"Połącz {aux.text} (forma haber) z nieodmiennym imiesłowem {part.text}."
                    how = "Ten imiesłów jest nieregularny." if "participle" in part.kinds else ""
                    if "hiatus" in part.kinds:
                        how = HIATUS
                    if pronoun:
                        how = f"{how} Zaimek {pronoun} stoi przed formą haber.".strip()
                    answers.append(_prefixed(part, f"{pronoun} {aux.text} ".lstrip(), why, how))
            table[category][person] = tuple(answers)
    table["nf.ger"] = {"none": (_with_pronoun(gerund, "se") if verb.pronominal else gerund,)}
    table["nf.part"] = {"none": participles}
    for category in PERIPHRASES:
        table[category] = _periphrasis(verb, category, gerund)

    forms, gaps = [], {}
    for category in CATEGORIES:
        for person, answers in table[category].items():
            reason = verb.gaps.get(category) or verb.gaps.get(person) or verb.gaps.get(f"{category}.{person}")
            if reason:
                gaps[category, person] = reason
                continue
            forms.append(Form(verb, category, person, tuple(_checked(verb, a) for a in answers)))
    return forms, gaps


def _checked(verb: Verb, answer: Answer) -> Answer:
    text = nfc(answer.text)
    if answer.blocks and (nfc(source_of(answer.blocks)), nfc(result_of(answer.blocks))) != (verb.lemma, text):
        raise AssertionError(f"{verb.lemma}: blocks do not rebuild {text}: {answer.blocks}")
    return replace(answer, text=text)


def is_regular(lemma: str) -> bool:
    verb = VERBS[lemma]
    cells = [*_simple(verb).values(), _imperative(verb, _present(verb), _subjunctive(verb)),
             {"g": (_gerund(verb),), "p": _participles(verb)}]
    kinds = set().union(*(a.kinds for table in cells for answers in table.values() for a in answers))
    return kinds <= {"regular", "spelling"}
