import json
from pathlib import Path

from jsonschema import Draft202012Validator

from factory.export import build_pack, write_pack
from factory.lexicon import CORE

SCHEMA = Path(__file__).resolve().parents[3] / "docs" / "paczka-v1.schema.json"


def test_pack_matches_schema_v1_and_covers_every_cell():
    pack = build_pack(CORE)
    errors = list(Draft202012Validator(json.loads(SCHEMA.read_text("utf-8"))).iter_errors(pack))
    assert not errors, errors[:3]
    assert len(pack["forms"]) + len(pack["notApplicable"]) == 25 * 108
    ids = [f["id"] for f in pack["forms"]]
    assert len(ids) == len(set(ids))
    answers = {(f["id"], a) for f in pack["forms"] for a in f["answers"]}
    builds = [(b["formId"], b["answer"]) for b in pack["builds"]]
    assert len(builds) == len(set(builds)) and set(builds) <= answers


def test_export_is_byte_identical(tmp_path):
    first, _ = write_pack(CORE, tmp_path / "a")
    second, _ = write_pack(CORE, tmp_path / "b")
    assert first.read_bytes() == second.read_bytes()
    assert b"\r" not in first.read_bytes()
