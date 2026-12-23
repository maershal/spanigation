"""Cleaning of transcriptions and repair of infinitives, on short made-up samples."""

import collections
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

import pytest

from factory.lemmas import Lemmas, bare
from factory.ranking import ranks

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "corpus"))
import cor92_extract as cor92  # noqa: E402


def test_marks_are_not_words():
    words = "Bueno < palabra cortada > tengo < risas > que << hablar".split()
    doc = ET.fromstring("<text>" + "".join(f"<w>{w.replace('<', '&lt;').replace('>', '&gt;')}</w>" for w in words) + "</text>")
    found = list(cor92.elements(doc))
    assert [e[1] for e in found if e[0] == "w"] == ["Bueno", "tengo", "que", "hablar"]
    assert [e[1] for e in found if e[0] == "m"] == ["palabra cortada", "risas"]


@pytest.mark.parametrize("before, middle, after, words", [
    ("da", "d", "o", ("dado",)),
    ("espabila", "d", "os", ("espabilados",)),
    ("uste", "d", "que", ("usted", "que")),
    ("e", "sde", "cir", ("es", "decir")),
])
def test_elided_letters_join_the_likelier_words(before, middle, after, words):
    seen = collections.Counter({w: 50 for w in "dado usted que es decir da os o".split()})
    assert cor92.join(before, middle, after, cor92.costs(seen)) == words


@pytest.fixture(scope="module")
def lemmas():
    votes = {"siento": collections.Counter(sentir=9, sentar=1)}
    return Lemmas({"debatir", "sentar", "vengar"}, votes)


@pytest.mark.parametrize("surface, given, expected", [
    ("tengo", "tener", "tener"),
    ("permítanme", "permítar", "permitir"),
    ("sigamos", "sigamo", "seguir"),
    ("Haré", "har", "hacer"),
    ("dígamelo", "dígamar", "decir"),
    ("vámonos", "vámor", "ir"),
    ("debatiendo", "debater", "debatir"),
    ("siento", "sientar", "sentir"),
    ("levantarse", "levantarse", "levantar"),
    ("vengan", "vengar", "vengar"),  # a real verb is left to decisions.tsv
    ("fuéramos", "fuar", None),  # ser or ir
    ("xyzando", "xyzer", None),
])
def test_infinitives_are_repaired_only_when_one_verb_fits(lemmas, surface, given, expected):
    assert lemmas.resolve(surface, given) == expected


def test_pronouns_are_cut_from_the_end():
    assert "digame" in bare("dígamelo") and "vamos" in bare("vámonos") and "sentad" in bare("sentaos")
    assert bare("tiene") == []


def test_published_ranking_is_read_and_a_missing_one_gives_no_places(tmp_path):
    assert ranks(tmp_path / "none.tsv") == {}
    places = ranks()
    assert places["ser"] == 1 and sorted(places.values()) == list(range(1, len(places) + 1))
