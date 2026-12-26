"""Cuts the approved forms into small batches that a cheap language model fills with sentences. Sends nothing anywhere."""

import json
import re
from collections.abc import Iterable, Iterator
from dataclasses import dataclass
from functools import cache
from pathlib import Path

from .check import _unique
from .engine import CATEGORIES
from .export import TOOL
from .lexicon import NO_COMMANDS, NO_COMMANDS_FIFTH, NO_COMMANDS_SIXTH

CONTENT = TOOL.parents[1] / "content"
STARTS = ("presente", "indefinido", "imperfecto", "perfecto")
# The order in which the app stores them: the starter deck, then APPROVED_LIBRARY from BundledLibrary.kt. The packs
# zdania-01 and zdania-02 have no forms. The tenses added later are apart, because the person of every sentence written
# before them depends on the tenses in the library.
APPROVED = (
    "talia-startowa-01", "miejsca-w-rankingu-1-35",
    *(f"czasowniki-{part}-{name}" for part in ("25", "26-35", "36-105", "106-400") for name in STARTS),
    "czasowniki-1-400-futuro", "czasowniki-1-400-rozkazy", "granada-01",
)
FIFTH_PACK = "czasowniki-401-430"
LATER_PACKS = tuple(f"czasowniki-1-400-{name}" for name in ("pluscuamperfecto", "condicional", "zakazy", "subjuntivo-presente")) + (
    "czasowniki-401-430-kolejne-czasy", "czasowniki-431-550") + tuple(f"czasowniki-1-400-{name}" for name in (
    "ir-a", "acabar-de", "gerundio", "estar-gerundio", "participio", "subjuntivo-imperfecto")) + ("czasowniki-401-550-kolejne-czasy",)
LATER = ("ind.plup", "ind.cond", "subj.pres", "imp.neg")
LATEST = ("subj.impf", "nf.ger", "nf.part", "peri.ir_a", "peri.estar_ger", "peri.acabar_de")
SILENT = NO_COMMANDS | NO_COMMANDS_FIFTH | NO_COMMANDS_SIXTH
SIMPLE = ("1sg", "3sg", "3pl", "2sg", "1pl", "2pl")  # which person the smallest set prefers
CYCLE = ("1sg", "3sg", "2sg", "1pl", "3pl", "2pl")
TIERS = {"s": 1, "m": 1, "l": 2}  # sentences for one verb in one category; "s" has the present tense only
DATIVE = "konstrukcja z zaimkiem me/te/le"
HINTS = {"haber": "czasownik posiłkowy", "gustar": DATIVE, "doler": DATIVE, "apetecer": DATIVE, "encantar": DATIVE}
PREFIX = re.compile(r"[a-z0-9][a-z0-9_-]*")


class InputError(ValueError):
    """A file or an option that the pipeline cannot work with. The message is for the owner, in Polish."""


@dataclass(frozen=True)
class Library:
    """The approved packs joined the way the app joins them."""
    packs: tuple[dict, ...]
    verbs: dict[str, dict]
    forms: dict[str, dict]
    gaps: frozenset[tuple[str, str, str]]

    def pairs(self) -> set[tuple[str, str]]:
        return {(f["verbId"], f["category"]) for f in self.forms.values()}


def join(packs: Iterable[dict]) -> Library:
    packs, verbs, forms, gaps = tuple(packs), {}, {}, set()
    for pack in packs:
        for verb in pack["verbs"]:
            # Only the place in the ranking may come later than the verb itself.
            stored = verbs.setdefault(verb["id"], verb)
            if {**stored, "rank": None} != {**verb, "rank": None} or None not in (a := stored.get("rank"), b := verb.get("rank")) and a != b:
                raise InputError(f"{pack['packId']}: inne hasło {verb['id']} niż we wcześniejszej paczce")
            verbs[verb["id"]] = stored | verb
        for form in pack["forms"]:
            if forms.setdefault(form["id"], form) != form:
                raise InputError(f"{pack['packId']}: inna forma {form['id']} niż we wcześniejszej paczce")
        gaps |= {(g["verbId"], g["category"], g["person"]) for g in pack.get("notApplicable", [])}
    return Library(packs, verbs, forms, frozenset(gaps))


@cache
def approved(with_fifth: bool = False, with_later: bool = False) -> Library:
    names = APPROVED + ((FIFTH_PACK,) if with_fifth else ()) + (LATER_PACKS if with_later else ())
    return join(read_json(CONTENT / f"{name}.json") for name in names)


def everything() -> Library:
    return approved(with_fifth=True, with_later=True)


def parse_json(data: bytes):
    """Strict JSON: UTF-8 and no repeated keys. Raises [ValueError]."""
    try:
        return json.loads(data.decode("utf-8"), object_pairs_hook=_unique)
    except RecursionError:
        raise ValueError("zbyt głębokie zagnieżdżenie") from None


def read_json(path: Path):
    try:
        return parse_json(path.read_bytes())
    except OSError as error:
        raise InputError(f"Nie da się otworzyć pliku {path}: {error.strerror}") from None
    except ValueError as error:
        raise InputError(f"Uszkodzony plik {path}: {error}") from None


def encoded(text: str) -> bytes:
    """A model may answer with half of a surrogate pair. It stays a \\u escape, so that the file is still UTF-8."""
    return text.encode("utf-8", "backslashreplace")


def listing(head: dict, items: list[dict]) -> bytes:
    """One item in one line: short for the model, readable in a diff."""
    def compact(value) -> str:
        return json.dumps(value, ensure_ascii=False, separators=(",", ":"))
    start = "".join(f"{compact(key)}:{compact(value)},\n" for key, value in head.items())
    return encoded("{" + start + '"items":[\n' + ",\n".join(map(compact, items)) + "\n]}\n")


def saved_items(folder: Path, skip: Path | None = None) -> Iterator[tuple[Path, str, dict]]:
    """Path, batch ID and record for every accepted sentence in [folder]. Other JSON files there are passed over."""
    for path in sorted(folder.rglob("*.json")):
        if skip is not None and path.resolve() == skip.resolve():
            continue
        saved = read_json(path)
        items = saved.get("items") if isinstance(saved, dict) else None
        for item in items if isinstance(items, list) else []:
            if isinstance(item, dict) and "targetStart" in item and all(isinstance(item.get(k), str) for k in ("id", "es")):
                yield path, str(saved.get("batchId", "")), item


def targets(library: Library, tier: str, prefix: str, categories: tuple[str, ...] = CATEGORIES) -> list[dict]:
    """Every sentence to write, from the most frequent verb. The person depends only on the place of the verb in the
    library, so that adding verbs 401–430 later changes no earlier choice."""
    persons: dict[tuple[str, str], list[str]] = {}
    for form in library.forms.values():
        if form["category"] not in categories:
            continue
        persons.setdefault((form["verbId"], form["category"]), []).append(form["person"])
    found = []
    places = {verb: place for place, verb in enumerate(library.verbs)}
    for verb in sorted(library.verbs.values(), key=lambda v: (v.get("rank") is None, v.get("rank") or 999999, v["id"])):
        for number, category in enumerate(c for c in CATEGORIES if (verb["id"], c) in persons):
            silent = verb["lemma"] in SILENT
            if tier == "s" and category != "ind.pres" or category == "imp.aff" and silent:
                continue
            there = persons[verb["id"], category]
            order = [p for p in (SIMPLE if tier == "s" else CYCLE) if p in there] or there
            first = 0 if tier == "s" else places[verb["id"]] + number
            chosen = [order[(first + step) % len(order)] for step in range(TIERS[tier])]
            for step, person in enumerate(chosen):
                form = library.forms[f"{verb['id']}.{category.removeprefix('ind.')}.{person}"]
                item = {
                    "id": f"{prefix}.{form['id']}.{chosen[:step + 1].count(person):02d}",
                    "verbId": verb["id"], "lemma": verb["lemma"], "pl": verb["pl"], "rank": verb.get("rank"),
                    "pronominal": verb.get("pronominal", False), "category": category, "person": person,
                    "formId": form["id"], "answer": form["answers"][0], "allowedAnswers": form["answers"],
                    "noCommands": silent,
                }
                found.append(item | ({"hintPl": HINTS[verb["lemma"]]} if verb["lemma"] in HINTS else {}))
    return found


def cut(items: list[dict], verbs: int, limit: int) -> list[list[dict]]:
    """Keeps a verb in one batch, unless the verb alone is over the limit."""
    groups: dict[str, list[dict]] = {}
    for item in items:
        groups.setdefault(item["verbId"], []).append(item)
    batches: list[list[dict]] = []
    inside = 0
    for group in groups.values():
        for start in range(0, len(group), limit):
            part = group[start:start + limit]
            if not batches or inside == verbs or len(batches[-1]) + len(part) > limit:
                batches.append([])
                inside = 0
            batches[-1] += part
            inside += 1
    return batches


def export_batches(tier: str, out: Path, batch_verbs: int = 12, max_items: int = 72, with_fifth: bool = False,
                   prefix: str | None = None, resume: Path | None = None, force: bool = False, later: bool = False,
                   top: int | None = None, pack: str | None = None, latest: bool = False) -> list[str]:
    """Writes batch_NNN.json files and returns a summary."""
    prefix = prefix or f"ex-{tier}"
    if batch_verbs < 1 or max_items < 1:
        raise InputError("--batch-verbs i --max-items muszą być dodatnie")
    if not PREFIX.fullmatch(prefix):
        raise InputError("--pack-prefix może mieć tylko małe litery a–z, cyfry, - i _")
    if later and latest:
        raise InputError("Podaj --later-tenses albo --latest-tenses, nie oba naraz")
    if (later or latest) and tier == "s":
        raise InputError("--later-tenses i --latest-tenses nie łączą się z --tier s, bo ten zestaw ma tylko presente")
    categories = LATER if later else LATEST if latest else CATEGORIES
    if top is not None and top < 1:
        raise InputError("--top musi być dodatnie")
    if pack is not None:
        library = everything()
        if pack not in {p["packId"] for p in library.packs}:
            raise InputError(f"Nie ma zatwierdzonej paczki {pack} z formami")
        inside = {form["id"] for p in library.packs if p["packId"] == pack for form in p["forms"]}
        library = Library(library.packs, library.verbs, {i: f for i, f in library.forms.items() if i in inside}, library.gaps)
        wanted = targets(library, tier, prefix, categories)
    else:
        wanted = targets(approved(with_fifth, later or latest), tier, prefix, categories)
    if top is not None:
        chosen = set(list(dict.fromkeys(item["verbId"] for item in wanted))[:top])
        wanted = [item for item in wanted if item["verbId"] in chosen]
    if max(len(item["id"]) for item in wanted) > 96:
        raise InputError("--pack-prefix jest za długi: ID zdania może mieć 96 znaków")
    notes, done, last = [], set(), 0
    if resume is not None:
        if not resume.is_dir():
            notes.append(f"Nie ma jeszcze folderu {resume}, więc niczego nie pominięto.")
        for _, batch, item in saved_items(resume):
            done.add(item["id"])
            # New numbers follow the old ones: the file accepted/batch_001.json must keep its only meaning.
            if number := re.fullmatch(r"batch_(\d+)", batch):
                last = max(last, int(number[1]))
    left = [item for item in wanted if item["id"] not in done]
    files = {}
    for number, items in enumerate(cut(left, batch_verbs, max_items), last + 1):
        name = f"batch_{number:03d}"
        head = {"batchId": name, "tier": tier, "packPrefix": prefix, "locale": "es-ES"}
        files[f"{name}.json"] = listing(head, items)
    old = {path.name: path for path in out.glob("batch_*.json")}
    if any(files.get(name) != path.read_bytes() for name, path in old.items()):
        if not force:
            raise InputError(f"W {out} są już inne batche. Podaj inny folder albo --force, żeby je zastąpić.")
        for name in old.keys() - files.keys():
            old[name].unlink()
    out.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (out / name).write_bytes(data)
    return notes + [
        f"Zdania do napisania: {len(left)} z {len(wanted)}, już przyjęte: {len(wanted) - len(left)}.",
        f"Czasowniki: {len({item['verbId'] for item in left})}, "
        f"pary czasownik i czas: {len({(item['verbId'], item['category']) for item in left})}.",
        f"Batche: {len(files)} w {out}.",
    ]
