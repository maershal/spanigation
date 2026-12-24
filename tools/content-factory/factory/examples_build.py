"""Joins accepted sentences into packs that only add examples to the approved library. It approves nothing."""

import json
import re
from collections.abc import Callable
from pathlib import Path

from .check import problems
from .drafts import digest
from .examples_export import InputError, Library, approved, read_json, saved_items
from .examples_validate import sentence_key
from .export import LIMIT

FIELDS = ("id", "verbId", "formId", "answer", "es", "pl", "targetStart", "targetEnd")
BUCKETS = (("1-100", 100), ("101-200", 200), ("201-400", 400))
PACK_ID = re.compile(r"[a-z0-9][a-z0-9_-]{0,63}")
SHOWN = 10


def read_accepted(folder: Path) -> list[dict]:
    """In the order (verbId, formId, id). The same record may be in two files, another one with its ID may not."""
    if not folder.is_dir():
        raise InputError(f"Nie ma folderu {folder}")
    for path in sorted(folder.rglob("*.json")):
        saved = read_json(path)
        items = saved.get("items") if isinstance(saved, dict) else None
        if not isinstance(items, list) or not all(
                isinstance(item, dict) and all(isinstance(item.get(key), str) for key in FIELDS[:6]) and all(key in item for key in FIELDS)
                for item in items):
            raise InputError(f"{path} nie jest plikiem z przyjętymi zdaniami")
    found: dict[str, tuple[Path, dict]] = {}
    for path, _, item in saved_items(folder):
        first, stored = found.setdefault(item["id"], (path, item))
        if stored != item:
            raise InputError(f"{item['id']} ma dwie różne treści: {first} i {path}")
    if not found:
        raise InputError(f"W {folder} nie ma przyjętych zdań")
    items = sorted((item for _, item in found.values()), key=lambda i: (i["verbId"], i["formId"], i["id"]))
    sentences: dict[str, str] = {}
    for item in items:
        if (copy := sentences.setdefault(sentence_key(item["es"]), item["id"])) != item["id"]:
            raise InputError(f"{copy} i {item['id']} mają to samo zdanie. Usuń jedno z pliku i wyeksportuj brakujące z --resume-dir.")
    return items


def pack_data(pack_id: str, title: str, source: str, examples: list[dict]) -> bytes:
    pack = {"schemaVersion": 1, "packId": pack_id, "titlePl": title, "locale": "es-ES", "source": source,
            "verbs": [], "forms": [], "exercises": [], "examples": examples}
    return (json.dumps(pack, ensure_ascii=False, indent=1) + "\n").encode("utf-8")


def split(examples: list[dict], render: Callable[[str, str, list[dict]], bytes], limit: int) -> dict[str, bytes]:
    """The fewest even parts that fit in [limit] bytes, without tearing a verb apart. [render] gets the ending of the
    pack ID and of the title; the keys are the endings of the pack ID."""
    whole = render("", "", examples)
    if len(whole) <= limit:
        return {"": whole}
    groups: dict[str, list[dict]] = {}
    for item in examples:
        groups.setdefault(item["verbId"], []).append(item)
    verbs = list(groups.values())
    for count in range(max(2, -(-len(whole) // limit)), len(verbs) + 1):
        edges = [len(verbs) * n // count for n in range(count + 1)]
        parts = {}
        for number, (start, end) in enumerate(zip(edges, edges[1:]), 1):
            data = render(f"-{number:02d}", f" – część {number}", [item for group in verbs[start:end] for item in group])
            if len(data) > limit:
                break
            parts[f"-{number:02d}"] = data
        else:
            return parts
    raise InputError(f"--max-bytes {limit} to za mało nawet na jeden czasownik")


def build(items: list[dict], library: Library, pack_id: str, title: str, source: str, by_rank: bool = False,
          max_bytes: int = 1024 * 1024) -> dict[str, bytes]:
    """Checked packs by their ID."""
    if not 0 < max_bytes <= LIMIT:
        raise InputError(f"--max-bytes musi być od 1 do {LIMIT}")
    buckets: dict[str, list[dict]] = {}
    if by_rank:
        def bucket(item: dict) -> str:
            rank = library.verbs.get(item["verbId"], {}).get("rank")
            return "unranked" if rank is None else next((name for name, last in BUCKETS if rank <= last), "401-plus")
        names = {"unranked": "bez miejsca w rankingu", "401-plus": "miejsca od 401"}
        for name in (*(n for n, _ in BUCKETS), "401-plus", "unranked"):
            if chosen := [item for item in items if bucket(item) == name]:
                buckets[name] = chosen
    else:
        names, buckets[""] = {}, items
    packs = {}
    for name, chosen in buckets.items():
        base = f"{pack_id}-{name}" if name else pack_id
        label = f"{title} – {names.get(name, f'miejsca {name.replace('-', '–')}')}" if name else title
        parts = split(chosen, lambda end, part, some: pack_data(base + end, label + part, source, some), max_bytes)
        packs |= {base + end: data for end, data in parts.items()}
    for name, data in packs.items():
        if not PACK_ID.fullmatch(name):
            raise InputError(f"Niepoprawne ID paczki {name}: do 64 małych liter a–z, cyfr, - i _")
        if found := problems(data, library.packs):
            more = [f"… i {len(found) - SHOWN} więcej"] if len(found) > SHOWN else []
            raise InputError("\n".join([f"{name}: błędy, niczego nie zapisano", *found[:SHOWN], *more]))
    return packs


def build_files(accepted: Path, pack_id: str, title: str, source: str, out: Path, by_rank: bool = False,
                max_bytes: int = 1024 * 1024) -> list[str]:
    """Writes the packs and returns a summary."""
    items = read_accepted(accepted)
    library = approved()
    if any(item["verbId"] not in library.verbs for item in items):
        library = approved(with_fifth=True)
    packs = build(items, library, pack_id, title, source, by_rank, max_bytes)
    out.mkdir(parents=True, exist_ok=True)
    for name, data in packs.items():
        (out / f"{name}.json").write_bytes(data)
    covered = {(library.forms[item["formId"]]["verbId"], library.forms[item["formId"]]["category"]) for item in items}
    missing = sorted(library.pairs() - covered)
    lines = [
        f"Zdania: {len(items)}, czasowniki: {len({verb for verb, _ in covered})} z {len(library.verbs)}, "
        f"pary czasownik i czas: {len(covered)} z {len(library.pairs())}.",
        f"Bez zdania: {len(missing)}" + (" par, np. " + ", ".join(f"{v} {c}" for v, c in missing[:SHOWN]) if missing else "") + ".",
    ]
    lines += [f"{out / name}.json: {len(json.loads(data)['examples'])} zdań, {len(data)} bajtów, SHA-256 {digest(data)}"
              for name, data in packs.items()]
    other = sorted(p.name for p in out.glob(f"{pack_id}*.json") if p.stem not in packs)
    if other:
        lines.append(f"Uwaga: w folderze są też pliki spoza tego wydania: {', '.join(other)}.")
    return lines + ["Paczka to szkic. Kontrola budowy nie zastępuje spanish-checker ani zgody właściciela."]
