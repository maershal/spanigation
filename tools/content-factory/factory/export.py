"""Writes pack format v1. The same input always gives the same bytes."""

import json
from dataclasses import dataclass
from pathlib import Path

from .engine import CATEGORIES, conjugate, is_regular
from .lexicon import CORE, FIFTH, FOURTH, NO_COMMANDS, NO_COMMANDS_FIFTH, SECOND, THIRD, Verb
from .notes import NOTES
from .ranking import ranks

TOOL = Path(__file__).resolve().parents[1]
LIMIT = 5 * 1024 * 1024
FREQUENCY = ("Kolejność: częstość w wybranych źródłach, własne obliczenie z korpusów COR92 (Språkbanken) "
             "i ParlaMint-ES 5.0 (CLARIN.SI), oba CC BY 4.0.")
LEARNT = CORE + SECOND + THIRD + FOURTH
CHECKED = ("Formy i objaśnienia z własnego silnika odmiany; proste formy porównane z angielskim Wikisłownikiem. "
           "{} napisane przez AI. Sprawdzone przez AI (spanish-checker) 2026-12-23. " + FREQUENCY)
START = (("presente", "ind.pres"), ("indefinido", "ind.pret"), ("imperfecto", "ind.impf"), ("perfecto", "ind.perf"))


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
    # The older packs stay as they are; this one only adds places to their verbs.
    Release("miejsca-w-rankingu-1-35", "Miejsca w rankingu – pierwsze 35 czasowników", FREQUENCY,
            TOOL.parents[1] / "content", (), CORE + SECOND, ranked=True),
)}


def _block(block) -> dict[str, str]:
    if block[0] == "replace":
        return {"op": "replace", "from": block[1], "to": block[2]}
    return {"op": block[0], "text": block[1]}


def build_pack(release: Release) -> dict:
    pack = {
        "schemaVersion": 1, "packId": release.id, "titlePl": release.title, "locale": "es-ES", "source": release.source,
        "verbs": [], "forms": [], "exercises": [], "builds": [], "notApplicable": [],
    }
    if release.notes and (notes := [NOTES[c] for c in release.categories if c in NOTES]):
        pack["notes"] = notes
    places = ranks() if release.ranked else {}
    for verb in release.verbs:
        if not verb.pl:
            raise ValueError(f"{verb.lemma} has no Polish meaning")
        entry = {"id": verb.id, "lemma": verb.lemma, "pl": verb.pl,
                 "regularity": "regular" if is_regular(verb.lemma) else "irregular"}
        if verb.base in places:  # an everyday verb may be missing from both sources
            entry["rank"] = places[verb.base]
        pack["verbs"].append(entry | ({"pronominal": True} if verb.pronominal else {}))
        forms, gaps = conjugate(verb.lemma)
        for form in forms:
            if form.category not in release.categories or (form.category == "imp.aff" and verb.lemma in release.no_commands):
                continue
            pack["forms"].append({"id": form.id, "verbId": verb.id, "category": form.category,
                                  "person": form.person, "answers": [a.text for a in form.answers]})
            pack["builds"] += [
                {"formId": form.id, "answer": a.text, "rulePl": a.rule, "blocks": [_block(b) for b in a.blocks]}
                for a in form.answers if a.blocks]
        pack["notApplicable"] += [
            {"verbId": verb.id, "category": c, "person": p, "reasonPl": reason} for (c, p), reason in gaps.items()
            if c in release.categories]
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
