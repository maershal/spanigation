"""Plans the next batch and saves drafts. Nothing here approves, publishes or imports content."""

import hashlib
import json
import os
import shutil
import tempfile
from pathlib import Path

from .check import problems
from .export import RELEASES, TOOL, Release, pack_bytes
from .lexicon import VERBS
from .ranking import ranks
from .sources import SOURCES

DRAFTS = TOOL / "out" / "drafts"
BATCH = 10  # verb families in one batch
START = 4  # starting categories, six persons each


def digest(data: bytes) -> str:
    """Git may check files out with other line ends, so they do not count."""
    return hashlib.sha256(data.replace(b"\r\n", b"\n")).hexdigest()


def released() -> set[str]:
    return {v.lemma for r in RELEASES.values() if r.folder != TOOL / "out" for v in r.verbs}


def plan(verbs: int, sentences: int = 0) -> list[str]:
    """Counts what an order would need. Writes nothing."""
    if verbs < 1 or sentences < 0:
        raise ValueError("Liczba czasowników musi być dodatnia, a zdań nieujemna")
    done, waiting = released(), sorted(set(VERBS) - released())
    ready = [lemma for lemma in waiting if VERBS[lemma].pl]
    lines = [
        f"Zlecenie: {verbs} nowych rodzin, do {verbs * START * 6} pozycji w czterech czasach i {verbs * sentences} zdań.",
        f"Partie: {-(-verbs // BATCH)} (najwyżej {BATCH} rodzin w jednej).",
        f"Rodziny w paczkach: {len(done)}. Do progu 100 brakuje {max(0, 100 - len(done))}.",
        f"Gotowe w słowniku, ale bez paczki: {len(ready)}.",
    ]
    if len(ready) < verbs:
        lines.append(f"BRAK: {verbs - len(ready)} rodzin trzeba najpierw opisać w lexicon.py i sprawdzić.")
    bases = {VERBS[lemma].base for lemma in done}
    following = [f"{family} ({place})" for family, place in ranks().items() if family not in bases][:verbs]
    lines.append("Następne w rankingu: " + ", ".join(following) + "." if following else "BRAK rankingu: uruchom corpus/rank.py.")
    return lines + ["Niczego nie zapisano."]


def manifest(release: Release, data: bytes) -> dict:
    pack = json.loads(data)
    rules = b"".join((TOOL / "factory" / f"{n}.py").read_bytes() for n in ("engine", "lexicon", "notes", "spelling"))
    source = SOURCES["kaikki"]
    return {
        "releaseId": f"{release.id}-{digest(data)[:12]}",
        "inputs": [{"id": "kaikki", "url": source.url, "version": source.version, "licence": source.licence, "use": "compare"}],
        "tools": ["tools/content-factory"], "model": "AI: szkice znaczeń i notek", "rulesVersion": digest(rules)[:12],
        "weights": None, "exclusions": pack.get("notApplicable", []), "review": None,
        "coverage": {"verbs": len(pack["verbs"]), "forms": len(pack["forms"]), "notApplicable": len(pack["notApplicable"]),
                     "builds": len(pack["builds"]), "notes": len(pack.get("notes", [])), "exercises": len(pack["exercises"])},
        "outputs": [{"packId": release.id, "sha256": digest(data), "dependsOn": []}],
    }


def save(release: Release, folder: Path = DRAFTS) -> Path:
    """The folder name holds the content hash: the same input lands in the same place, a change in a new one."""
    data = pack_bytes(release)
    if found := problems(data):
        raise ValueError(f"{release.id}: {len(found)} błędów, np. {found[0]}")
    info = manifest(release, data)
    target = folder / info["releaseId"]
    if target.exists():
        return target
    folder.mkdir(parents=True, exist_ok=True)
    unfinished = Path(tempfile.mkdtemp(prefix=".", dir=folder))
    try:
        (unfinished / f"{release.id}.json").write_bytes(data)
        (unfinished / "manifest.json").write_text(json.dumps(info, ensure_ascii=False, indent=1) + "\n", "utf-8", newline="\n")
        os.rename(unfinished, target)
    finally:
        shutil.rmtree(unfinished, ignore_errors=True)
    return target


def state(draft: Path) -> str:
    """Reads review.json, which only people write: {"sha256", "checker": "clean", "owner": "accepted" | "rejected"}."""
    output = json.loads((draft / "manifest.json").read_text("utf-8"))["outputs"][0]
    if digest((draft / f"{output['packId']}.json").read_bytes()) != output["sha256"]:
        return "plik zmieniony po zapisie, wymaga nowego szkicu"
    review = draft / "review.json"
    notes = json.loads(review.read_text("utf-8")) if review.exists() else {}
    if notes.get("sha256") != output["sha256"]:
        return "czeka na kontrolę językową"
    if notes.get("owner") == "rejected":
        return "odrzucony przez właściciela"
    if notes.get("checker") != "clean":
        return "czeka na kontrolę językową"
    return "przyjęty przez właściciela" if notes.get("owner") == "accepted" else "czeka na właściciela"
