"""Writes pack format v1. The same input always gives the same bytes."""

import json
from dataclasses import dataclass
from pathlib import Path

from .engine import CATEGORIES, FIVE, conjugate, is_regular
from .lexicon import (
    CORE, FIFTH, FOURTH, NO_COMMANDS, NO_COMMANDS_FIFTH, NO_COMMANDS_SIXTH, NO_JUST_DONE,
    NO_JUST_DONE_LATER, NO_PROGRESSIVE, NO_PROGRESSIVE_LATER, NO_PROHIBITIONS,
    NO_PROHIBITIONS_FIFTH, NO_PROHIBITIONS_SIXTH, SECOND, SIXTH, THIRD, Verb,
)
from .notes import NOTES
from .ranking import ranks
from .whole import explain

TOOL = Path(__file__).resolve().parents[1]
LIMIT = 5 * 1024 * 1024
FREQUENCY = ("Kolejność: częstość w wybranych źródłach, własne obliczenie z korpusów COR92 (Språkbanken) "
             "i ParlaMint-ES 5.0 (CLARIN.SI), oba CC BY 4.0.")
LEARNT = CORE + SECOND + THIRD + FOURTH
CHECKED = ("Formy i objaśnienia z własnego silnika odmiany; proste formy porównane z angielskim Wikisłownikiem. "
           "{} napisane przez AI. Sprawdzone przez AI (spanish-checker) 2026-12-23. " + FREQUENCY)
NOT_TAUGHT = "Polecenie twierdzące z tym czasownikiem jest w codziennym języku rzadkie lub nienaturalne, dlatego go tu nie uczymy."
# They have no cards with commands yet, but people do say *estate quieto* or *importa el archivo*, so it is a gap in the
# library and not a form to rule out.
COMMANDS_IN_USE = frozenset({"estar", "importar", "perderse", "querer"})
START = (("presente", "ind.pres"), ("indefinido", "ind.pret"), ("imperfecto", "ind.impf"), ("perfecto", "ind.perf"))

DRAFT = "Formy i objaśnienia z własnego silnika odmiany. Znaczenia i notka napisane przez AI. Szkic, niezatwierdzony do nauki. "
# Every form comes from the engine. The simple tenses were compared with Wiktionary once, these packs were not.
ACCEPTED = ("Formy i objaśnienia z własnego silnika odmiany. Znaczenia i notka napisane przez AI. "
            "Sprawdzone przez AI (spanish-checker) 2026-12-24. ")
NEWEST = ("Formy i objaśnienia z własnego silnika odmiany. Znaczenia napisane przez AI. "
          "Sprawdzone przez AI (spanish-checker) 2026-12-26. ")
# The owner's word from 2026-12-24 and 2026-12-26. The text stands in every pack of the wave.
PUBLISHED_WAVES = {"A": ACCEPTED, "B": ACCEPTED.replace("2026-12-24", "2026-12-26")}
TITLES = {"estar-gerundio": "estar + gerundio"}
# One category in one pack, from the most useful to the rarest: wave, name, category, verbs without natural cards.
WAVES = (
    ("A", "pluscuamperfecto", "ind.plup", frozenset()),
    ("A", "condicional", "ind.cond", frozenset()),
    ("A", "zakazy", "imp.neg", NO_PROHIBITIONS),
    ("A", "subjuntivo-presente", "subj.pres", frozenset()),
    ("B", "gerundio", "nf.ger", frozenset()),
    ("B", "participio", "nf.part", frozenset()),
    ("B", "subjuntivo-imperfecto", "subj.impf", frozenset()),
    ("B", "ir-a", "peri.ir_a", frozenset({"haber"})),
    ("B", "estar-gerundio", "peri.estar_ger", NO_PROGRESSIVE),
    ("B", "acabar-de", "peri.acabar_de", NO_JUST_DONE),
    ("C", "futuro-compuesto", "ind.futperf", frozenset()),
    ("C", "condicional-compuesto", "ind.condperf", frozenset()),
    ("C", "subjuntivo-perfecto", "subj.perf", frozenset()),
    ("C", "subjuntivo-pluscuamperfecto", "subj.plup", frozenset()),
)


@dataclass(frozen=True)
class Release:
    id: str
    title: str
    source: str
    folder: Path
    categories: tuple[str, ...] = CATEGORIES
    verbs: tuple[Verb, ...] = CORE
    notes: bool = False
    ranked: bool = False
    no_commands: frozenset[str] = frozenset()  # verbs of this pack that get no cards with commands
    no_prohibitions: frozenset[str] = frozenset()  # the same for prohibitions
    left_out: frozenset[tuple[str, str]] = frozenset()  # the same for any category: its code and a verb
    says_no_commands: bool = False  # this pack itself says why verbs in no_commands have no commands
    only_gaps: bool = False  # instead of forms, says why verbs in no_commands have no commands
    only_unexplained: bool = False  # only forms that the engine leaves without blocks, with explanations written by hand


RELEASES = {release.id: release for release in (
    Release("zestaw-wzorcowy-25", "Zestaw wzorcowy – 25 czasowników",
            "Własny silnik odmiany, tools/content-factory. Szkic do testów, niezatwierdzony do nauki.", TOOL / "out"),
    # One tense each: the app cannot limit a round to one tense yet, so the owner adds them one by one.
    *(Release(f"czasowniki-25-{name}", f"25 czasowników – {name}",
              "Formy i objaśnienia z własnego silnika odmiany, porównane z angielskim Wikisłownikiem. "
              f"{'Znaczenia i notka' if category in NOTES else 'Znaczenia'} napisane przez AI. "
              "Sprawdzone przez AI (spanish-checker) 2026-12-22.",
              TOOL.parents[1] / "content", (category,), notes=True)
      for name, category in START),
    *(Release(f"czasowniki-26-35-{name}", f"Czasowniki 26–35 – {name}",
              "Formy i objaśnienia z własnego silnika odmiany. Znaczenia napisane przez AI. "
              "Sprawdzone przez AI (spanish-checker) 2026-12-22.",
              TOOL.parents[1] / "content", (category,), SECOND)
      for name, category in START),
    *(Release(f"czasowniki-36-105-{name}", f"Czasowniki 36–105 – {name}",
              "Formy i objaśnienia z własnego silnika odmiany, porównane z angielskim Wikisłownikiem. "
              f"Znaczenia napisane przez AI. Sprawdzone przez AI (spanish-checker) 2026-12-23. {FREQUENCY}",
              TOOL.parents[1] / "content", (category,), THIRD, ranked=True)
      for name, category in START),
    *(Release(f"czasowniki-106-400-{name}", f"Czasowniki 106–400 – {name}", CHECKED.format("Znaczenia"),
              TOOL.parents[1] / "content", (category,), FOURTH, ranked=True)
      for name, category in START),
    Release("czasowniki-1-400-futuro", "400 czasowników – futuro simple", CHECKED.format("Znaczenia i notka"),
            TOOL.parents[1] / "content", ("ind.fut",), LEARNT, notes=True, ranked=True),
    Release("czasowniki-1-400-rozkazy", "Rozkazy – imperativo afirmativo", CHECKED.format("Znaczenia i notka"),
            TOOL.parents[1] / "content", ("imp.aff",), tuple(v for v in LEARNT if v.lemma not in NO_COMMANDS),
            notes=True, ranked=True),
    # The app can limit a round to chosen tenses now, so these verbs come with all of them at once.
    Release("czasowniki-401-430", "Czasowniki 401–430 – sześć czasów i trybów", CHECKED.format("Znaczenia"),
            TOOL.parents[1] / "content", tuple(c for _, c in START) + ("ind.fut", "imp.aff"), FIFTH, ranked=True,
            no_commands=NO_COMMANDS_FIFTH),
    Release("czasowniki-401-430-kolejne-czasy", "Czasowniki 401–430 – cztery kolejne czasy i tryby", NEWEST + FREQUENCY,
            TOOL.parents[1] / "content", tuple(c for wave, _, c, _ in WAVES if wave == "A"), FIFTH, ranked=True,
            no_prohibitions=NO_PROHIBITIONS_FIFTH),
    Release("czasowniki-431-550", "Czasowniki 431–550 – dziesięć czasów i trybów", NEWEST + FREQUENCY, TOOL.parents[1] / "content",
            tuple(c for _, c in START) + ("ind.fut", "imp.aff") + tuple(c for wave, _, c, _ in WAVES if wave == "A"), SIXTH, ranked=True,
            no_commands=NO_COMMANDS_SIXTH, no_prohibitions=NO_PROHIBITIONS_SIXTH, says_no_commands=True),
    Release("czasowniki-401-550-kolejne-czasy", "Czasowniki 401–550 – sześć kolejnych czasów i konstrukcji", NEWEST + FREQUENCY,
            TOOL.parents[1] / "content", tuple(c for wave, _, c, _ in WAVES if wave == "B"), FIFTH + SIXTH, ranked=True,
            left_out=frozenset((c, v) for c, verbs in (("peri.estar_ger", NO_PROGRESSIVE_LATER), ("peri.acabar_de", NO_JUST_DONE_LATER))
                               for v in verbs)),
    # The older packs stay as they are; this one only adds places to their verbs.
    Release("miejsca-w-rankingu-1-35", "Miejsca w rankingu – pierwsze 35 czasowników", FREQUENCY,
            TOOL.parents[1] / "content", (), CORE + SECOND, ranked=True),
    # The remaining fourteen categories. A wave moves from drafts to content/ only after the owner accepts it.
    *(Release(f"czasowniki-1-400-{name}",
              "Zakazy – imperativo negativo" if category == "imp.neg" else f"400 czasowników – {TITLES.get(name, name.replace('-', ' '))}",
              PUBLISHED_WAVES.get(wave, DRAFT) + FREQUENCY,
              TOOL.parents[1] / "content" if wave in PUBLISHED_WAVES else TOOL / "out",
              (category,), tuple(v for v in LEARNT if v.lemma not in left_out), notes=True, ranked=True)
      for wave, name, category, left_out in WAVES),
    # The packs above leave these forms without blocks. The forms are repeated only because explanations need them.
    Release("objasnienia-form-nieregularnych", "Objaśnienia form nieregularnych",
            "Bloki i objaśnienia napisane przez AI. Sprawdzone przez AI (spanish-checker) 2026-12-24. " + FREQUENCY,
            TOOL.parents[1] / "content", tuple(c for _, c in START) + ("ind.fut", "imp.aff"), LEARNT + FIFTH, ranked=True,
            no_commands=NO_COMMANDS | NO_COMMANDS_FIFTH, only_unexplained=True),
    # Says why these verbs have no cards with commands. It repeats the verbs and adds no forms.
    Release("rozkazy-nie-dotyczy", "Rozkazy, których nie uczymy",
            "Uzasadnienia napisane przez AI. Sprawdzone przez AI (spanish-checker) 2026-12-24. " + FREQUENCY,
            TOOL.parents[1] / "content", ("imp.aff",),
            tuple(v for v in LEARNT + FIFTH if v.lemma in (NO_COMMANDS | NO_COMMANDS_FIFTH) - COMMANDS_IN_USE), ranked=True,
            no_commands=NO_COMMANDS | NO_COMMANDS_FIFTH, only_gaps=True),
)}


def _block(block) -> dict[str, str]:
    if block[0] == "replace":
        return {"op": "replace", "from": block[1], "to": block[2]}
    return {"op": block[0], "text": block[1]}


def _form(form) -> dict:
    return {"id": form.id, "verbId": form.verb.id, "category": form.category, "person": form.person,
            "answers": [a.text for a in form.answers]}


def _build(form, answer: str, rule: str, blocks) -> dict:
    return {"formId": form.id, "answer": answer, "rulePl": rule, "blocks": [_block(b) for b in blocks]}


def unexplained(release: Release) -> list:
    """Forms of this release with at least one answer that the engine does not explain."""
    return [form for verb in release.verbs for form in conjugate(verb.lemma)[0]
            if form.category in release.categories and any(not a.blocks for a in form.answers)
            and not (form.category == "imp.aff" and verb.lemma in release.no_commands)]


def build_pack(release: Release) -> dict:
    pack = {
        "schemaVersion": 1, "packId": release.id, "titlePl": release.title, "locale": "es-ES", "source": release.source,
        "verbs": [], "forms": [], "exercises": [], "builds": [], "notApplicable": [],
    }
    if release.notes and (notes := [NOTES[c] for c in release.categories if c in NOTES]):
        pack["notes"] = notes
    places = ranks() if release.ranked else {}
    drafts = unexplained(release) if release.only_unexplained else []
    for verb in release.verbs:
        if release.only_unexplained and all(form.verb != verb for form in drafts):
            continue
        if not verb.pl:
            raise ValueError(f"{verb.lemma} has no Polish meaning")
        entry = {"id": verb.id, "lemma": verb.lemma, "pl": verb.pl,
                 "regularity": "regular" if is_regular(verb.lemma) else "irregular"}
        if verb.base in places:  # an everyday verb may be missing from both sources
            entry["rank"] = places[verb.base]
        pack["verbs"].append(entry | ({"pronominal": True} if verb.pronominal else {}))
        forms, gaps = conjugate(verb.lemma)
        if release.only_gaps:
            pack["notApplicable"] += [
                {"verbId": verb.id, "category": "imp.aff", "person": p, "reasonPl": gaps.get(("imp.aff", p), NOT_TAUGHT)}
                for p in FIVE]
            continue
        if release.only_unexplained:
            for form in (f for f in drafts if f.verb == verb):
                pack["forms"].append(_form(form))
                for answer in form.answers:
                    if not answer.blocks:
                        _, blocks, rule = explain(form, answer)
                        pack["builds"].append(_build(form, answer.text, rule, blocks))
            continue
        for form in forms:
            if (form.category not in release.categories or (form.category == "imp.aff" and verb.lemma in release.no_commands)
                    or (form.category == "imp.neg" and verb.lemma in release.no_prohibitions)
                    or (form.category, verb.lemma) in release.left_out):
                continue
            pack["forms"].append(_form(form))
            pack["builds"] += [_build(form, a.text, a.rule, a.blocks) for a in form.answers if a.blocks]
        pack["notApplicable"] += [
            {"verbId": verb.id, "category": c, "person": p, "reasonPl": reason} for (c, p), reason in gaps.items()
            if c in release.categories]
        if release.says_no_commands and verb.lemma in release.no_commands:
            pack["notApplicable"] += [{"verbId": verb.id, "category": "imp.aff", "person": p, "reasonPl": NOT_TAUGHT} for p in FIVE]
    return pack


def pack_bytes(release: Release) -> bytes:
    return (json.dumps(build_pack(release), ensure_ascii=False, indent=1) + "\n").encode("utf-8")


def write_pack(release: Release, folder: Path | None = None) -> tuple[Path, dict[str, int]]:
    folder = folder or release.folder
    data = pack_bytes(release)
    pack = json.loads(data)
    if len(data) > LIMIT:
        raise ValueError(f"{release.id} is over 5 MiB")
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / f"{release.id}.json"
    path.write_bytes(data)
    return path, {k: len(v) for k, v in pack.items() if isinstance(v, list)} | {"bytes": len(data)}
