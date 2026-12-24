"""Checks one pack file together with the packs it depends on. It never repairs anything."""

import json
import re
from pathlib import Path

from .engine import result_of, source_of
from .spelling import nfc

SCHEMA = Path(__file__).resolve().parents[3] / "docs" / "paczka-v1.schema.json"
LIMIT = 5 * 1024 * 1024


def _unique(pairs) -> dict:
    keys = [key for key, _ in pairs]
    if len(keys) != len(set(keys)):
        raise ValueError(f"powtórzony klucz JSON: {next(k for k in keys if keys.count(k) > 1)}")
    return dict(pairs)


def problems(data: bytes, library: tuple[dict, ...] = ()) -> list[str]:
    if len(data) > LIMIT:
        return ["plik przekracza 5 MiB"]
    try:
        pack = json.loads(data.decode("utf-8"), object_pairs_hook=_unique)
    except ValueError as error:  # also wrong UTF-8
        return [f"nie da się odczytać: {error}"]
    try:
        from jsonschema import Draft202012Validator
    except ImportError:
        return ["niewykonana kontrola schematu: brak biblioteki jsonschema"]
    schema = json.loads(SCHEMA.read_text("utf-8"))
    found = [f"schemat: {e.json_path}: {e.message[:200]}" for e in Draft202012Validator(schema).iter_errors(pack)]
    return found or _links(pack, library)


def _words(sentence: str) -> str:
    """Only the words and the gap, so that punctuation and capital letters hide nothing."""
    return f" {' '.join(re.findall(r'\w+', nfc(sentence).lower()))} "


def _key(text: str) -> str:
    """The app compares answers the same way: accents matter, case and spaces do not."""
    return " ".join(nfc(text).lower().split())


def _example(example: dict, verbs: dict, forms: dict) -> list[str]:
    form = forms.get(example["formId"])
    if form is None:
        return [f"nieznana forma {example['formId']}"]
    found = []
    if example["verbId"] != form["verbId"]:
        found.append(f"{example['formId']} nie jest formą hasła {example['verbId']}")
    elif example["verbId"] not in verbs:
        found.append(f"nieznane hasło {example['verbId']}")
    if nfc(example["answer"]) not in map(nfc, form["answers"]):
        found.append(f"{example['answer']} nie należy do odpowiedzi {example['formId']}")
    # Places are counted in code points, exactly as Python indexes text.
    sentence, start, end = nfc(example["es"]), example["targetStart"], example["targetEnd"]
    if not start < end <= len(sentence) or _key(sentence[start:end]) != _key(example["answer"]):
        found.append(f"znaki od {start} do {end} to nie {example['answer']}")
    return found


def _links(pack: dict, library: tuple[dict, ...]) -> list[str]:
    found = []
    everything = (*library, pack)
    verbs = {v["id"]: v for p in everything for v in p["verbs"]}
    forms = {f["id"]: f for p in everything for f in p["forms"]}

    def once(name: str, keys: list) -> None:
        found.extend(f"{name}: powtórzone {key}" for key in sorted({k for k in keys if keys.count(k) > 1}))

    once("hasła", [v["id"] for v in pack["verbs"]])
    once("formy", [f["id"] for f in pack["forms"]])
    once("zdania", [e["id"] for e in pack["exercises"]])
    once("treść zdań", [e["es"] for e in pack["exercises"]])
    once("przykłady", [e["id"] for e in pack.get("examples", [])])
    once("notki", [n["category"] for n in pack.get("notes", [])])
    once("objaśnienia", [(b["formId"], nfc(b["answer"])) for b in pack.get("builds", [])])
    for form in pack["forms"]:
        expected = f"{form['verbId']}.{form['category'].removeprefix('ind.')}.{form['person']}"
        if form["id"] != expected:
            found.append(f"{form['id']}: ID nie zgadza się z polami ({expected})")
        if form["verbId"] not in verbs:
            found.append(f"{form['id']}: nieznane hasło")
        once(form["id"], [nfc(a).lower() for a in form["answers"]])
    cells = {(f["verbId"], f["category"], f["person"]) for f in forms.values()}
    for gap in pack.get("notApplicable", []):
        if gap["verbId"] not in verbs or (gap["verbId"], gap["category"], gap["person"]) in cells:
            found.append(f"wyłączenie {gap['verbId']}.{gap['category']}.{gap['person']}: nieznane hasło albo istniejąca forma")
    for build in pack.get("builds", []):
        form = forms.get(build["formId"])
        if form is None or build["answer"] not in form["answers"]:
            found.append(f"{build['formId']}: objaśnienie nieznanej odpowiedzi {build['answer']}")
            continue
        if form["verbId"] not in verbs:
            continue  # reported above
        blocks = [("replace", b["from"], b["to"]) if b["op"] == "replace" else (b["op"], b["text"]) for b in build["blocks"]]
        if (nfc(source_of(blocks)), nfc(result_of(blocks))) != (nfc(verbs[form["verbId"]]["lemma"]), nfc(build["answer"])):
            found.append(f"{build['formId']}: bloki nie odtwarzają {build['answer']}")
    for exercise in pack["exercises"]:
        targets = [forms.get(i) for i in exercise["formIds"]]
        if None in targets:
            found.append(f"{exercise['id']}: nieznana forma")
        elif len({(t["verbId"], t["person"]) for t in targets}) > 1:
            found.append(f"{exercise['id']}: formy różnych haseł lub osób")
        else:
            words = _words(exercise["es"])
            for answer in {nfc(a) for t in targets for a in t["answers"]}:
                if f" {' '.join(answer.lower().split())} " in words:
                    found.append(f"{exercise['id']}: odpowiedź {answer} widać poza luką")
    for example in pack.get("examples", []):
        found.extend(f"{example['id']}: {problem}" for problem in _example(example, verbs, forms))
    earlier = {_words(e["es"]): e["id"] for p in library for e in p["exercises"]}
    for exercise in pack["exercises"]:
        copy = earlier.get(_words(exercise["es"]))
        if copy not in (None, exercise["id"]):
            found.append(f"{exercise['id']}: to samo zdanie co {copy}")
    return found
