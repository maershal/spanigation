import csv
import json
from functools import cache
from pathlib import Path

import pytest
from jsonschema import Draft202012Validator

from factory.check import problems
from factory.export import COMMANDS_IN_USE, LEARNT, PUBLISHED_WAVES, RELEASES, WAVES, build_pack, pack_bytes, write_pack
from factory.engine import COMPOUND, PERIPHRASES, conjugate
from factory.lexicon import FIFTH, NO_JUST_DONE_LATER, NO_PROGRESSIVE_LATER, SIXTH, NO_COMMANDS, NO_COMMANDS_FIFTH, NO_COMMANDS_SIXTH, NO_PROHIBITIONS, PROHIBITIONS_IN_USE
from factory.ranking import TABLE

ROOT = Path(__file__).resolve().parents[3]
SCHEMA = ROOT / "docs" / "paczka-v1.schema.json"
WHOLE_TABLES = [r for r in RELEASES.values() if not (r.only_gaps or r.only_unexplained)]
BATCH = [r for r in RELEASES.values() if r.folder.name == "content"]


@pytest.mark.parametrize("release", WHOLE_TABLES, ids=lambda r: r.id)
def test_pack_matches_schema_v1_and_covers_every_cell(release):
    persons = sum(5 if c.startswith("imp.") else 1 if c.startswith("nf.") else 6 for c in release.categories)
    cells = len(release.verbs) * persons - (0 if release.says_no_commands else len(release.no_commands) * 5) - len(release.no_prohibitions) * 5 - len(release.left_out) * 6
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


@cache
def approved() -> tuple[dict, ...]:
    """The six tenses that came first, without the packs that fill their gaps."""
    # The sentences for the grammar guides borrow five forms of the drafts, see test_grammar_quiz.
    left_out = {"walencja-01", "talia-12", "grammar-quiz-01", "objasnienia-form-nieregularnych", "rozkazy-nie-dotyczy"}
    left_out |= {f"czasowniki-1-400-{name}" for _, name, _, _ in WAVES} | {"czasowniki-401-430-kolejne-czasy", "czasowniki-431-550"}
    left_out.add("czasowniki-401-550-kolejne-czasy")
    packs = [json.loads(path.read_text("utf-8")) for path in sorted((ROOT / "content").glob("*.json"))]
    return tuple(pack for pack in packs if pack["packId"] not in left_out)


def test_explanations_fill_every_gap_of_the_approved_library_and_nothing_else():
    packs = approved()
    forms = {f["id"]: f for p in packs for f in p["forms"]}
    explained = {(b["formId"], b["answer"]) for p in packs for b in p.get("builds", [])}
    missing = {(f["id"], a) for f in forms.values() for a in f["answers"]} - explained
    draft = build_pack(RELEASES["objasnienia-form-nieregularnych"])
    assert {(b["formId"], b["answer"]) for b in draft["builds"]} == missing and len(missing) == 88
    # Repeated records are the same, so importing the pack can only add explanations.
    assert all(forms[f["id"]] == f for f in draft["forms"])
    places = {v["id"]: v for p in packs for v in p["verbs"] if "rank" in v}
    assert all(places[v["id"]] == v for v in draft["verbs"])


def test_newer_verbs_have_every_tense_in_use():
    """The same ten tenses as the first 400 verbs, and an explanation for every form."""
    names = ("czasowniki-401-430", "czasowniki-401-430-kolejne-czasy", "czasowniki-431-550")
    fifth, later, sixth = (build_pack(RELEASES[name]) for name in names)
    tenses = {pack["packId"]: {f["category"] for f in pack["forms"]} for pack in (fifth, later, sixth)}
    assert not tenses[names[0]] & tenses[names[1]] and tenses[names[0]] | tenses[names[1]] == tenses[names[2]]
    assert len(tenses[names[2]]) == 10 and fifth["verbs"] == later["verbs"] and len(sixth["verbs"]) == 120
    for pack in (later, sixth):
        assert {(f["id"], a) for f in pack["forms"] for a in f["answers"]} == {(b["formId"], b["answer"]) for b in pack["builds"]}
    assert {g["verbId"] for g in sixth["notApplicable"]} == NO_COMMANDS_SIXTH
    assert problems(pack_bytes(RELEASES[names[2]])) == []


def test_commands_that_are_not_taught_do_not_overlap_with_any_form():
    draft = build_pack(RELEASES["rozkazy-nie-dotyczy"])
    assert {g["verbId"] for g in draft["notApplicable"]} == (NO_COMMANDS | NO_COMMANDS_FIFTH) - COMMANDS_IN_USE
    assert len(draft["notApplicable"]) == 58 * 5 and not draft["forms"]
    taken = {f["verbId"] for p in approved() for f in p["forms"] if f["category"] == "imp.aff"}
    assert not taken & {g["verbId"] for g in draft["notApplicable"]}


@pytest.mark.parametrize("name", ["objasnienia-form-nieregularnych", "rozkazy-nie-dotyczy"])
def test_packs_about_gaps_pass_the_check_alone_and_with_the_library(name):
    data = pack_bytes(RELEASES[name])
    assert problems(data) == [] == problems(data, approved())


def test_a_replacement_covers_the_whole_infinitive():
    """Only a stem that the infinitive really has may be split off: soy is not s + oy, but estoy is est + oy."""
    builds = {(b["formId"], b["answer"]): b["blocks"] for b in build_pack(RELEASES["objasnienia-form-nieregularnych"])["builds"]}
    assert builds["ser.pres.1sg", "soy"] == [{"op": "replace", "from": "ser", "to": "soy"}]
    assert [b.get("text") for b in builds["estar.pres.1sg", "estoy"]] == ["est", "ar", "oy"]
    for (form, answer), blocks in builds.items():
        swaps = [b for b in blocks if b["op"] == "replace"]
        if answer == "iros":
            assert swaps == [{"op": "replace", "from": "se", "to": "os"}]
        elif swaps:
            assert [b["from"] for b in swaps] == [form.split(".")[0].removesuffix("se")]
            assert not any(b["op"] == "keep" for b in blocks)
        else:
            assert blocks[0]["op"] == "keep"
    assert sum(any(b["op"] == "replace" for b in blocks) for blocks in builds.values()) == 77


def test_only_the_command_says_that_it_sounds_like_the_present():
    rules = {(b["formId"], b["answer"]): b["rulePl"] for b in build_pack(RELEASES["objasnienia-form-nieregularnych"])["builds"]}
    assert "Rozkaz" not in rules["ir.pres.1pl", "vamos"] and "presente" in rules["ir.imp.aff.1pl", "vamos"]
    assert "Częściej mówi się vámonos." in rules["irse.imp.aff.1pl", "vayámonos"]


# The fourteen drafts, one for each category that content/ does not have yet

NEW = {category: build_pack(RELEASES[f"czasowniki-1-400-{name}"]) for _, name, category, _ in WAVES}


def answers(category: str) -> dict[tuple[str, str], list[str]]:
    return {(f["verbId"], f["person"]): f["answers"] for f in NEW[category]["forms"]}


def test_waves_cover_every_missing_category_once_with_its_note():
    learnt = {f["category"] for p in approved() for f in p["forms"]}
    assert len(NEW) == len(WAVES) == 14 and len(learnt) == 6 and not learnt & NEW.keys()
    for category, pack in NEW.items():
        assert {f["category"] for f in pack["forms"]} == {category}
        assert [n["category"] for n in pack["notes"]] == [category] and len(pack["notes"][0]["examples"]) >= 3


def test_only_accepted_waves_are_published():
    folders = {wave: {RELEASES[f"czasowniki-1-400-{name}"].folder.name for w, name, _, _ in WAVES if w == wave} for wave in "ABC"}
    assert set(PUBLISHED_WAVES) == {"A", "B"} and folders == {"A": {"content"}, "B": {"content"}, "C": {"out"}}


@pytest.mark.parametrize("name", [name for _, name, _, _ in WAVES])
def test_draft_passes_the_check_with_the_library(name):
    data = pack_bytes(RELEASES[f"czasowniki-1-400-{name}"])
    assert problems(data, approved()) == []
    assert len(data) < 3.5 * 1024 * 1024  # otherwise it has to be divided


def test_haber_is_only_an_auxiliary():
    """No he habido, estoy habiendo, acabo de haber or commands."""
    kept = {category for category in NEW if any(verb == "haber" for verb, _ in answers(category))}
    assert kept == {"ind.cond", "subj.pres", "subj.impf", "nf.ger"}
    everything = {a for category in NEW for cell in answers(category).values() for a in cell}
    assert not [a for a in everything if "habido" in a or a.endswith((" habiendo", " haber"))]


def test_composed_forms_are_put_together_from_checked_parts():
    """Whoever reads the simple forms and the participles has read these as well."""
    parts = answers("nf.part")
    pronouns = dict(zip(("1sg", "2sg", "3sg", "1pl", "2pl", "3pl"), ("me ", "te ", "se ", "nos ", "os ", "se ")))
    haber = {(f.category, f.person): [a.text for a in f.answers] for f in conjugate("haber")[0]}
    pronominal = {v.id for v in LEARNT if v.pronominal}
    for category in COMPOUND.keys() & NEW.keys():
        for (verb, person), cell in answers(category).items():
            front = pronouns[person] if verb in pronominal else ""
            assert cell == [f"{front}{aux} {part}" for part in parts[verb, "none"] for aux in haber[COMPOUND[category], person]]
    subjunctive = answers("subj.pres")
    for (verb, person), cell in answers("imp.neg").items():
        assert cell == [f"no {a}" for a in subjunctive[verb, person]]


def test_both_past_subjunctives_are_answers_of_one_form():
    assert answers("subj.impf")["hablar", "1pl"] == ["habláramos", "hablásemos"]
    assert answers("subj.plup")["hablar", "1sg"] == ["hubiera hablado", "hubiese hablado"]
    assert all(len(cell) == 2 for cell in answers("subj.impf").values())


def test_unnatural_cards_are_left_out():
    verbs = {category: {verb for verb, _ in answers(category)} for category in NEW}
    assert PROHIBITIONS_IN_USE <= NO_COMMANDS and PROHIBITIONS_IN_USE <= verbs["imp.neg"]
    assert not verbs["imp.neg"] & NO_PROHIBITIONS and len(verbs["imp.neg"]) == 358
    assert "saber" not in verbs["peri.estar_ger"] | verbs["peri.acabar_de"] and "saber" in verbs["peri.ir_a"]
    assert {c for c in NEW if "soler" in verbs[c]} == {"subj.pres"}
    assert set(PERIPHRASES) <= NEW.keys()


def test_later_verbs_have_the_second_wave_without_unnatural_cards():
    pack = build_pack(RELEASES["czasowniki-401-550-kolejne-czasy"])
    verbs = {c: {f["verbId"] for f in pack["forms"] if f["category"] == c} for c in {f["category"] for f in pack["forms"]}}
    everyone = {v.id for v in FIFTH + SIXTH}
    assert verbs.keys() == {c for wave, _, c, _ in WAVES if wave == "B"} and len(everyone) == 150
    assert everyone - verbs.pop("peri.estar_ger") == NO_PROGRESSIVE_LATER and everyone - verbs.pop("peri.acabar_de") == NO_JUST_DONE_LATER
    assert all(found == everyone for found in verbs.values())
