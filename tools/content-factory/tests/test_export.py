import csv
import json
from pathlib import Path

import pytest
from jsonschema import Draft202012Validator

from factory.export import RELEASES, build_pack, write_pack
from factory.lexicon import NO_COMMANDS
from factory.ranking import TABLE

ROOT = Path(__file__).resolve().parents[3]
SCHEMA = ROOT / "docs" / "paczka-v1.schema.json"
BATCH = [r for r in RELEASES.values() if r.folder.name == "content"]


@pytest.mark.parametrize("release", RELEASES.values(), ids=lambda r: r.id)
def test_pack_matches_schema_v1_and_covers_every_cell(release):
    persons = sum(5 if c.startswith("imp.") else 1 if c.startswith("nf.") else 6 for c in release.categories)
    cells = len(release.verbs) * persons - len(release.no_commands) * 5
    pack = build_pack(release)
    errors = list(Draft202012Validator(json.loads(SCHEMA.read_text("utf-8"))).iter_errors(pack))
    assert not errors, errors[:3]
    assert len(pack["forms"]) + len(pack["notApplicable"]) == cells
    ids = [f["id"] for f in pack["forms"]]
    assert len(ids) == len(set(ids))
    answers = {(f["id"], a) for f in pack["forms"] for a in f["answers"]}
    builds = [(b["formId"], b["answer"]) for b in pack["builds"]]
    assert len(builds) == len(set(builds)) and set(builds) <= answers


def test_export_is_byte_identical(tmp_path):
    first, _ = write_pack(BATCH[0], tmp_path / "a")
    second, _ = write_pack(BATCH[0], tmp_path / "b")
    assert first.read_bytes() == second.read_bytes()
    assert b"\r" not in first.read_bytes()


@pytest.mark.parametrize("release", BATCH, ids=lambda r: r.id)
def test_published_pack_comes_from_the_tool(release, tmp_path):
    fresh, _ = write_pack(release, tmp_path)
    published = ROOT / "content" / f"{release.id}.json"
    # Git may check the file out with other line ends.
    assert published.read_text("utf-8") == fresh.read_text("utf-8")


def test_indefinido_repeats_the_starter_deck_word_for_word():
    deck = json.loads((ROOT / "content" / "talia-startowa-01.json").read_text("utf-8"))
    batch = build_pack(RELEASES["czasowniki-25-indefinido"])
    for name in ("verbs", "forms", "builds"):
        assert all(record in batch[name] for record in deck[name]), name


def test_the_first_hundred_families_are_all_in_packs_with_their_places():
    """Only a word that is outside the first 200 in conversations may be left out."""
    with open(TABLE, encoding="utf-8") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    first = [r for r in rows if int(r["rankCor92"] or 10**6) <= 200][:100]
    left_out = [r["familyId"] for r in rows if int(r["rank"]) < int(first[-1]["rank"]) and r not in first]
    packs = [json.loads((ROOT / "content" / f"{n}.json").read_text("utf-8"))
             for n in ("miejsca-w-rankingu-1-35", "czasowniki-36-105-presente")]
    places = {v["lemma"].removesuffix("se"): v["rank"] for pack in packs for v in pack["verbs"]}
    assert left_out == ["aprobar"] and len(places) == 105
    assert {r["familyId"]: int(r["rank"]) for r in first}.items() <= places.items()


# In the first 400 places and heard in conversations, but formal or rare for a learner at A2 and early B1.
FORMAL = {"acudir", "aportar", "citar", "cometer", "convenir", "imponer", "intervenir", "padecer", "reclamar", "transmitir"}


def test_four_hundred_verbs_follow_the_ranking_and_the_rest_is_a_choice():
    with open(TABLE, encoding="utf-8") as file:
        rows = list(csv.DictReader(file, delimiter="\t"))
    ranked = {r["familyId"] for r in rows if int(r["rank"]) <= 400 and int(r["rankCor92"] or 10**6) <= 300}
    pack = json.loads((ROOT / "content" / "czasowniki-1-400-futuro.json").read_text("utf-8"))
    places = {v["lemma"]: v.get("rank") for v in pack["verbs"]}
    assert len(places) == 400
    assert ranked - {lemma.removesuffix("se") for lemma in places} == FORMAL
    # A verb without a place is one that neither source has in its first thousand.
    known = {r["familyId"]: int(r["rank"]) for r in rows}
    assert all(rank == known.get(lemma.removesuffix("se")) for lemma, rank in places.items())
    assert places["irse"] == places["ir"] and places["desayunar"] is None


def test_commands_leave_out_only_the_listed_verbs():
    commands = {v["lemma"] for v in build_pack(RELEASES["czasowniki-1-400-rozkazy"])["verbs"]}
    everything = {v["lemma"] for v in build_pack(RELEASES["czasowniki-1-400-futuro"])["verbs"]}
    assert everything - commands == NO_COMMANDS
