"""Compares the engine with Wiktionary tables saved earlier (Kaikki JSONL files). Works offline."""

import json
from collections import defaultdict
from pathlib import Path

from .engine import COMPOUND, PRONOUN, conjugate
from .lexicon import Verb
from .sources import use
from .spelling import attach, nfc

SKIPPED = {"vos-form", "with-vos", "obsolete", "archaic", "dated", "rare"}
PERSONS = {("first-person", "singular"): "1sg", ("second-person", "singular"): "2sg", ("third-person", "singular"): "3sg",
           ("first-person", "plural"): "1pl", ("second-person", "plural"): "2pl", ("third-person", "plural"): "3pl"}
# Decided by hand; anything else that differs has to be explained.
ACCEPTED = {
    ("escribir", "nf.part", "none"): "Wikisłownik dodaje rzadkie escripto",
    ("haber", "ind.pres", "3sg"): "Wikisłownik dodaje nieosobowe hay",
    ("pagar", "nf.part", "none"): "Wikisłownik dodaje przymiotnikowe pago",
    ("apagar", "nf.part", "none"): "Wikisłownik dodaje przymiotnikowe apago",
    ("describir", "nf.part", "none"): "Wikisłownik dodaje descripto, używane w Argentynie i Urugwaju",
    ("elegir", "nf.part", "none"): "Wikisłownik dodaje przymiotnikowe electo",
}
# The source also lists the form with a plain vowel, which we do not teach: (taught, also listed).
PLAIN_TOO = {
    "colar": ("uel", "ol"),  # colo belongs to colar "to confer a benefice", another verb
    "acostarse": ("uest", "ost"),  # acosta belongs to acostar "to come alongside"
    "fregar": ("ieg", "eg"),  # frega is regional, not used in Spain
}


def _person(tags: set[str]) -> str | None:
    return next((p for pair, p in PERSONS.items() if tags.issuperset(pair)), None)


def read_table(path: Path) -> dict[tuple[str, str], set[str]]:
    table = defaultdict(set)
    for line in path.read_text("utf-8").splitlines():
        entry = json.loads(line)
        if entry["pos"] != "verb":
            continue
        for form in entry.get("forms", []):
            tags, word = set(form.get("tags", [])), nfc(form["form"])
            if "infinitive" in tags and "combined-form" not in tags and word.endswith("rse"):
                break  # the table of the pronominal verb follows
            if form.get("source") != "conjugation" or word in ("-", "") or " " in word or tags & (SKIPPED | {"combined-form"}):
                continue
            if key := _cell(tags):
                table[key].add(word)
    return table


def _cell(tags: set[str]) -> tuple[str, str] | None:
    person = _person(tags)
    if "gerund" in tags:
        return None if person else ("nf.ger", "none")
    if "participle" in tags:
        return ("nf.part", "none") if {"masculine", "singular"} <= tags else None
    if "imperative" in tags:
        if "formal" in tags:
            person = "3sg" if "singular" in tags else "3pl"
        return ("imp.neg" if "negative" in tags else "imp.aff", person) if person else None
    if not person or "infinitive" in tags:
        return None
    mood = "subj" if "subjunctive" in tags else "ind"
    for tag, category in (("conditional", "ind.cond"), ("future", f"{mood}.fut"), ("imperfect", f"{mood}.impf"),
                          ("preterite", "ind.pret"), ("present", f"{mood}.pres")):
        if tag in tags:
            return category, person
    return None


def compare(verb: Verb, folder: Path) -> tuple[int, list[str]]:
    """The number of compared cells and the unexplained differences."""
    use("kaikki", "compare")
    source = read_table(folder / f"en-{verb.base}.jsonl")
    compared, different = 0, []
    for form in conjugate(verb.lemma)[0]:
        category, person = form.category, form.person
        if category in COMPOUND or category.startswith("peri.") or (verb.pronominal and category == "imp.aff"):
            continue  # not in this source
        expected = set(source.get(("subj.pres", person) if category == "imp.neg" else (category, person), ()))
        if verb.pronominal and category != "nf.part":
            expected = {attach(w, "se") if category == "nf.ger" else f"{PRONOUN[person]} {w}" for w in expected}
        if category == "imp.neg":
            expected = {f"no {w}" for w in expected}
        if verb.lemma in PLAIN_TOO:
            expected -= {w.replace(*PLAIN_TOO[verb.lemma]) for w in expected if PLAIN_TOO[verb.lemma][0] in w}
        compared += 1
        actual = {a.text for a in form.answers}
        if actual != expected and (verb.lemma, category, person) not in ACCEPTED:
            different.append(f"{form.id}: silnik {sorted(actual)}, źródło {sorted(expected)}")
    return compared, different
