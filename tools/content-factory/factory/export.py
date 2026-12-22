"""Writes pack format v1. The same input always gives the same bytes."""

import json
from pathlib import Path

from .engine import conjugate, is_regular

PACK_ID = "zestaw-wzorcowy-25"
LIMIT = 5 * 1024 * 1024


def _block(block) -> dict[str, str]:
    if block[0] == "replace":
        return {"op": "replace", "from": block[1], "to": block[2]}
    return {"op": block[0], "text": block[1]}


def build_pack(verbs) -> dict:
    pack = {
        "schemaVersion": 1, "packId": PACK_ID, "titlePl": "Zestaw wzorcowy – 25 czasowników", "locale": "es-ES",
        "source": "Własny silnik odmiany, tools/content-factory. Szkic do testów, niezatwierdzony do nauki.",
        "verbs": [], "forms": [], "exercises": [], "builds": [], "notApplicable": [],
    }
    for verb in verbs:
        if not verb.pl:
            raise ValueError(f"{verb.lemma} has no Polish meaning")
        entry = {"id": verb.id, "lemma": verb.lemma, "pl": verb.pl,
                 "regularity": "regular" if is_regular(verb.lemma) else "irregular"}
        pack["verbs"].append(entry | ({"pronominal": True} if verb.pronominal else {}))
        forms, gaps = conjugate(verb.lemma)
        for form in forms:
            pack["forms"].append({"id": form.id, "verbId": verb.id, "category": form.category,
                                  "person": form.person, "answers": [a.text for a in form.answers]})
            pack["builds"] += [
                {"formId": form.id, "answer": a.text, "rulePl": a.rule, "blocks": [_block(b) for b in a.blocks]}
                for a in form.answers if a.blocks]
        pack["notApplicable"] += [
            {"verbId": verb.id, "category": c, "person": p, "reasonPl": reason} for (c, p), reason in gaps.items()]
    return pack


def write_pack(verbs, folder: Path) -> tuple[Path, dict[str, int]]:
    pack = build_pack(verbs)
    data = (json.dumps(pack, ensure_ascii=False, indent=1) + "\n").encode("utf-8")
    if len(data) > LIMIT:
        raise ValueError(f"{PACK_ID} is over 5 MiB")
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / f"{PACK_ID}.json"
    path.write_bytes(data)
    return path, {k: len(v) for k, v in pack.items() if isinstance(v, list)} | {"bytes": len(data)}
