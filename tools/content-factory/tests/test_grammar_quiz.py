"""The sentences for the guides in content/grammar/."""

import json
from pathlib import Path

from factory.check import problems
from factory.export import RELEASES, build_pack
from factory.grammar_quiz import BORROWED, ID, build

CONTENT = Path(__file__).resolve().parents[3] / "content"


def library():
    left_out = {"walencja-01.json", "talia-12.json", f"{ID}.json"}
    return tuple(json.loads(p.read_text("utf-8")) for p in sorted(CONTENT.glob("*.json")) if p.name not in left_out)


def test_the_stored_pack_is_the_generated_one():
    assert json.loads((CONTENT / f"{ID}.json").read_text("utf-8")) == build()


def test_the_pack_fits_the_approved_packs():
    assert problems(json.dumps(build(), ensure_ascii=False).encode(), library()) == []


WITH_QUIZ = {"ser-vs-estar", "por-vs-para", "subjuntivo", "indefinido-vs-imperfecto", "imperativo-zaimki"}


def test_every_guide_with_a_quiz_has_five_sentences_of_its_own_topic():
    topics = {e["id"]: e["topic"] for e in build()["exercises"]}
    used, with_quiz = [], set()
    for path in sorted((CONTENT / "grammar").glob("*.json")):
        guide = json.loads(path.read_text("utf-8"))
        quizzes = [b for s in guide["sections"] for b in s["blocks"] if b["type"] == "quiz"]
        assert len(quizzes) <= 1, path.name
        if not quizzes:
            continue
        [quiz] = quizzes
        with_quiz.add(guide["id"])
        assert [topics[i] for i in quiz["exerciseIds"]] == [quiz["topic"]] * 5, path.name
        used += quiz["exerciseIds"]
    assert with_quiz == WITH_QUIZ
    assert sorted(used) == sorted(topics)


def test_borrowed_forms_are_the_same_as_in_the_waiting_packs():
    pack = build()
    waiting = [build_pack(RELEASES[f"czasowniki-1-400-{name}"]) for name in ("subjuntivo-presente", "zakazy")]
    forms = [f for p in waiting for f in p["forms"]]
    builds = [b for p in waiting for b in p["builds"]]
    assert {f["category"] for f in pack["forms"]} == set(BORROWED)
    assert all(f in forms for f in pack["forms"])
    assert all(b in builds for b in pack["builds"])
