import json

from factory.examples_export import CONTENT
from factory.in_sentence import ID, choice, gap, in_sentence


def test_the_stored_pack_is_the_generated_one():
    assert json.loads((CONTENT / f"{ID}.json").read_text("utf-8")) == in_sentence()


def test_every_form_is_chosen_once_and_named_in_its_reason():
    forms = [form for form, _ in choice()]
    assert len(forms) == len(set(forms))
    answers = {e["formId"]: e["answer"] for p in CONTENT.glob("przyklady-*.json") for e in json.loads(p.read_text("utf-8"))["examples"]}
    for form, why in choice():
        assert answers[form].lower() in why.lower(), form


def test_ya_alone_never_has_to_decide_the_tense():
    perfect = [e for e in in_sentence()["exercises"] if ".perf." in e["formIds"][0]]
    assert perfect and not [e["id"] for e in perfect if "ya" in e["es"].lower().replace("¿", "").split()]


def test_the_gap_replaces_only_the_marked_form():
    assert gap({"id": "x", "es": "Hoy hablo.", "answer": "hablo", "targetStart": 4, "targetEnd": 9}) == "Hoy ___."
