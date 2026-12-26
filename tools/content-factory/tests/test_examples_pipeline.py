import json
import re
import subprocess
import sys
from collections import Counter
from pathlib import Path

import pytest

from factory.check import problems
from factory.drafts import digest
from factory.examples_build import build, build_files, read_accepted, split
from factory.examples_export import APPROVED, CONTENT, FIFTH_PACK, SILENT, InputError, LATER, LATER_PACKS, LATEST, Library, approved, cut, everything, export_batches, join, targets
from factory.examples_validate import RULE_OF, RULES, check_item, read_batch, sentence_key, validate, validate_files, voseo
from factory.export import TOOL

KOTLIN = TOOL.parents[1] / "android/app/src/main/java/io/github/maershal/spanigation/domain/library/BundledLibrary.kt"
ITEMS = {tier: targets(approved(), tier, f"ex-{tier}") for tier in "sml"}


def item(form_id: str) -> dict:
    """An item of a batch for any approved form."""
    library = approved(with_fifth=True)
    form = library.forms[form_id]
    verb = library.verbs[form["verbId"]]
    return {"id": f"ex-t.{form_id}.01", "verbId": verb["id"], "lemma": verb["lemma"], "pl": verb["pl"], "rank": verb.get("rank"),
            "pronominal": verb.get("pronominal", False), "category": form["category"], "person": form["person"], "formId": form_id,
            "answer": form["answers"][0], "allowedAnswers": form["answers"], "noCommands": verb["lemma"] in SILENT}


def reply(wanted: dict, es: str, pl: str = "To jest zwykłe polskie zdanie.", **changes) -> dict:
    return {"id": wanted["id"], "formId": wanted["formId"], "answer": wanted["answer"], "es": es, "pl": pl} | changes


def codes(form_id: str, es: str, pl: str = "To jest zwykłe polskie zdanie.", **changes) -> set[str]:
    wanted = item(form_id)
    record, errors = check_item(wanted, reply(wanted, es, pl, **changes), approved(with_fifth=True))
    assert (record is None) == bool(errors)
    return {error["code"] for error in errors}


def run(items: list[dict], answers, **options):
    data = answers if isinstance(answers, bytes) else json.dumps(answers, ensure_ascii=False).encode("utf-8")
    return validate({"batchId": "batch_001", "items": items}, data, approved(with_fifth=True), **options)


HABLAR, TENER, LEVANTARSE = "hablar.pres.1sg", "tener.pres.1sg", "levantarse.pres.1sg"
GOOD = {
    HABLAR: ("Hablo español todos los días.", "Codziennie mówię po hiszpańsku."),
    TENER: ("Hoy tengo mucho trabajo en casa.", "Mam dziś dużo pracy w domu."),
    LEVANTARSE: ("Los lunes me levanto muy temprano.", "W poniedziałki wstaję bardzo wcześnie."),
}


# Export


def test_library_has_the_same_packs_in_the_same_order_as_the_app():
    listed = re.findall(r'PackRelease\("([^"]+)"', KOTLIN.read_text("utf-8"))
    used = [*APPROVED, FIFTH_PACK, *LATER_PACKS]
    assert [name for name in ["talia-startowa-01", *listed] if name in used] == used
    # A pack left out here must not know any other verb, nor a form of a tense that has sentences.
    whole = join(json.loads((CONTENT / f"{name}.json").read_text("utf-8")) for name in ["talia-startowa-01", *listed])
    exported = everything()
    assert whole.verbs == exported.verbs and whole.forms == exported.forms
    assert len(APPROVED) == 21


@pytest.mark.parametrize("tier, count", [("s", 400), ("m", 2338), ("l", 4676)])
def test_every_tier_has_the_exact_number_of_sentences(tier, count):
    items = ITEMS[tier]
    assert len(items) == count == len({i["id"] for i in items})
    per_pair = Counter((i["verbId"], i["category"]) for i in items)
    assert set(per_pair.values()) == {2 if tier == "l" else 1}
    expected = approved().pairs()
    assert per_pair.keys() == ({pair for pair in expected if pair[1] == "ind.pres"} if tier == "s" else expected)


def test_verbs_401_430_only_add_sentences():
    more = targets(approved(with_fifth=True), "m", "ex-m")
    assert len(more) == 2514
    assert {i["id"] for i in ITEMS["m"]} < {i["id"] for i in more}


def test_later_tenses_and_one_pack_can_be_exported_alone(tmp_path):
    later = targets(everything(), "m", "ex-m", LATER)
    assert {i["category"] for i in later} == set(LATER) and not {i["id"] for i in later} & {i["id"] for i in ITEMS["m"]}
    export_batches("m", tmp_path / "top", later=True, top=100)
    items = [i for path in (tmp_path / "top").glob("*.json") for i in read_batch(path)["items"]]
    assert len(items) == 384 and len({i["verbId"] for i in items}) == 100
    export_batches("m", tmp_path / "latest", latest=True, top=200)
    items = [i for path in (tmp_path / "latest").glob("*.json") for i in read_batch(path)["items"]]
    assert len(items) == 1153 and {i["category"] for i in items} == set(LATEST) and len({i["verbId"] for i in items}) == 200
    export_batches("m", tmp_path / "pack", pack="czasowniki-431-550")
    items = [i for path in (tmp_path / "pack").glob("*.json") for i in read_batch(path)["items"]]
    assert len(items) == 1181 and len({i["verbId"] for i in items}) == 120
    for wrong in ({"pack": "zdania-404"}, {"top": 0}, {"later": True, "tier": "s"}, {"latest": True, "tier": "s"}, {"later": True, "latest": True}):
        with pytest.raises(InputError):
            export_batches(**{"tier": "m", "out": tmp_path / "wrong"} | wrong)


def test_every_pair_of_the_library_that_got_sentences_has_exactly_one():
    """No natural sentence was found for "no noten". The six latest tenses have sentences only for the 200 most frequent
    verbs, without a few that nobody would say, such as "acabo de funcionar"."""
    packs = [json.loads(path.read_text("utf-8")) for path in sorted(CONTENT.glob("przyklady-*.json"))]
    forms = everything().forms
    pairs = Counter((forms[e["formId"]]["verbId"], forms[e["formId"]]["category"]) for pack in packs for e in pack["examples"])
    assert set(pairs.values()) == {1} and len(pairs) == 6507
    missing = everything().pairs() - pairs.keys()
    older = {(verb, category) for verb, category in missing if category not in LATEST}
    assert {(verb, category) for verb, category in older if category != "imp.aff" or verb not in SILENT} == {("notar", "imp.neg")}
    started = {verb for verb, category in pairs if category in LATEST}
    left_out = [category for verb, category in missing if category in LATEST and verb in started]
    assert len(started) == 200 and Counter(left_out) == {"peri.acabar_de": 11, "peri.ir_a": 1}


@pytest.mark.parametrize("gaps, sentences, count", [
    ("zdania-03", "przyklady-1-100-nowsze-czasy", 128), ("zdania-04", "przyklady-1-200-najnowsze-czasy", 125)])
def test_gaps_repeat_the_example_sentences_with_a_reason(gaps, sentences, count):
    whole = {e["formId"]: e for e in json.loads((CONTENT / f"{sentences}.json").read_text("utf-8"))["examples"]}
    exercises = json.loads((CONTENT / f"{gaps}.json").read_text("utf-8"))["exercises"]
    assert len(exercises) == count
    for exercise in exercises:
        example = whole[exercise["formIds"][0]]
        written = example["es"][example["targetStart"]:example["targetEnd"]]
        assert exercise["es"].replace("___", written) == example["es"] and exercise["pl"] == example["pl"]
        assert exercise["whyPl"].endswith(f": {example['answer']}.")


def test_prohibitions_keep_no_and_the_pronoun_together():
    wanted = {"id": "ex-t.levantarse.imp.neg.2sg.01", "verbId": "levantarse", "lemma": "levantarse", "pl": "wstawać", "rank": None,
              "pronominal": True, "category": "imp.neg", "person": "2sg", "formId": "levantarse.imp.neg.2sg", "answer": "no te levantes",
              "allowedAnswers": ["no te levantes"], "noCommands": False}
    record, errors = check_item(wanted, reply(wanted, "No te levantes todavía, que es temprano.", "Nie wstawaj jeszcze, jest wcześnie."), everything())
    assert not errors and record["targetStart"] == 0


@pytest.mark.parametrize("category, person, answer, sentence, codes", [
    ("peri.ir_a", "1sg", "me voy a levantar", "Mañana me voy a levantar a las seis.", []),
    ("peri.ir_a", "1sg", "voy a levantarme", "Mañana voy a levantarme a las seis.", []),
    ("peri.estar_ger", "1sg", "me estoy levantando", "Ahora mismo me estoy levantando de la cama.", []),
    ("peri.ir_a", "1sg", "voy a levantarme", "Mañana me voy a levantarme a las seis.", ["DOUBLE_PRONOUN"]),
    ("nf.ger", "none", "levantándose", "Mi padre sigue levantándose a las seis.", []),
    ("nf.part", "none", "levantado", "Hoy nos hemos levantado muy tarde.", []),
])
def test_the_pronoun_of_the_latest_tenses_has_its_places(category, person, answer, sentence, codes):
    form_id = f"levantarse.{category}.{person}"
    wanted = {"id": f"ex-t.{form_id}.01", "verbId": "levantarse", "lemma": "levantarse", "pl": "wstawać", "rank": None, "pronominal": True,
              "category": category, "person": person, "formId": form_id, "answer": answer,
              "allowedAnswers": everything().forms[form_id]["answers"], "noCommands": False}
    _, errors = check_item(wanted, reply(wanted, sentence, "To jest polskie zdanie o wstawaniu."), everything())
    assert [error["code"] for error in errors] == codes


def test_missing_forms_are_left_out():
    for tier in "ml":
        pairs = {(i["lemma"], i["category"]) for i in ITEMS[tier]}
        assert not [lemma for lemma, category in pairs if category == "imp.aff" and lemma in SILENT]
        assert ("haber", "ind.perf") not in pairs and ("haber", "ind.pres") in pairs
        assert {category for lemma, category in pairs if lemma == "soler"} == {"ind.pres", "ind.impf"}


def test_persons():
    small = {i["lemma"]: i["person"] for i in ITEMS["s"]}
    assert {lemma for lemma, person in small.items() if person != "1sg"} == {"llover", "nevar", "doler", "ocurrir", "suceder"}
    assert {small[lemma] for lemma in ("llover", "nevar", "doler", "ocurrir", "suceder")} == {"3sg"}
    share = Counter(i["person"] for i in ITEMS["m"])
    assert len(share) == 6 and max(share.values()) < 2338 / 5 and share["2pl"] > 2338 / 7
    rain = [i["id"] for i in ITEMS["l"] if i["formId"] == "llover.pres.3sg"]
    assert rain == ["ex-l.llover.pres.3sg.01", "ex-l.llover.pres.3sg.02"]
    persons = {}
    for i in ITEMS["l"]:
        persons.setdefault((i["lemma"], i["category"]), set()).add(i["person"])
    assert {lemma for (lemma, _), chosen in persons.items() if len(chosen) == 1} == {"llover", "nevar"}


def test_items_repeat_the_approved_forms():
    library = approved()
    assert all(i["allowedAnswers"] == library.forms[i["formId"]]["answers"] for i in ITEMS["l"])
    assert all(i["answer"] == i["allowedAnswers"][0] for i in ITEMS["l"])
    assert all(i["pronominal"] == i["lemma"].endswith("se") for i in ITEMS["l"])
    assert item("freir.perf.1sg")["allowedAnswers"] == ["he frito", "he freído"]
    hints = {i["lemma"]: i["hintPl"] for i in ITEMS["m"] if "hintPl" in i}
    assert hints.keys() == {"haber", "gustar", "doler", "apetecer", "encantar"} and hints["haber"] == "czasownik posiłkowy"


def test_most_frequent_verbs_come_first():
    ranks = [i["rank"] for i in ITEMS["m"]]
    known = [rank for rank in ranks if rank is not None]
    assert known == sorted(known) and None not in ranks[:len(known)]


def test_batches_keep_a_verb_together():
    batches = cut(ITEMS["l"], 12, 72)
    assert [i for batch in batches for i in batch] == ITEMS["l"]
    assert all(len(batch) <= 72 and len({i["verbId"] for i in batch}) <= 12 for batch in batches)
    owners = Counter(verb for batch in batches for verb in {i["verbId"] for i in batch})
    assert set(owners.values()) == {1}
    assert all(len(batch) <= 5 for batch in cut(ITEMS["l"], 12, 5))  # a verb with 12 sentences has to be cut


def test_export_is_deterministic_and_does_not_mix_batches(tmp_path):
    export_batches("m", tmp_path / "a")
    export_batches("m", tmp_path / "b")
    first = {p.name: p.read_bytes() for p in (tmp_path / "a").iterdir()}
    assert first == {p.name: p.read_bytes() for p in (tmp_path / "b").iterdir()}
    assert b"\r" not in b"".join(first.values())
    export_batches("m", tmp_path / "a")  # the same again is fine
    with pytest.raises(InputError):
        export_batches("s", tmp_path / "a", batch_verbs=50)
    export_batches("s", tmp_path / "a", batch_verbs=50, force=True)
    assert len(list((tmp_path / "a").iterdir())) == 8
    assert read_batch(tmp_path / "a" / "batch_001.json")["tier"] == "s"


def test_resume_leaves_out_accepted_sentences_and_continues_the_numbers(tmp_path):
    wanted = ITEMS["s"][0]
    done = {"batchId": "batch_007", "items": [{"id": wanted["id"], "es": "x", "targetStart": 0}]}
    # A retry file in the same folder accepts nothing.
    retry = {"batchId": "batch_009", "items": [{"id": ITEMS["s"][1]["id"], "errors": []}]}
    (tmp_path / "accepted").mkdir()
    for name, data in (("done", done), ("retry", retry)):
        (tmp_path / "accepted" / f"{name}.json").write_text(json.dumps(data), "utf-8")
    export_batches("s", tmp_path / "out", resume=tmp_path / "accepted")
    names = sorted(p.name for p in (tmp_path / "out").iterdir())
    ids = [i["id"] for name in names for i in read_batch(tmp_path / "out" / name)["items"]]
    assert names[0] == "batch_008.json" and ids == [i["id"] for i in ITEMS["s"][1:]]


@pytest.mark.parametrize("options", [{"batch_verbs": 0}, {"max_items": 0}, {"prefix": "Ex m"}, {"prefix": "a" * 90}])
def test_export_refuses_wrong_options(tmp_path, options):
    with pytest.raises(InputError):
        export_batches("s", tmp_path, **options)


# Rules


@pytest.mark.parametrize("form_id", GOOD)
def test_good_sentences_pass(form_id):
    assert codes(form_id, *GOOD[form_id]) == set()


def test_accepted_record_points_at_the_form():
    wanted = item("levantarse.imp.aff.2sg")
    record, _ = check_item(wanted, reply(wanted, "¡Levántate ya, que llegamos tarde!", "Wstawaj już, bo się spóźnimy!", register="colloquial"),
                           approved())
    assert record["es"][record["targetStart"]:record["targetEnd"]] == "Levántate" and record["targetStart"] == 1
    assert record["answer"] == "levántate" and record["register"] == "colloquial"


def test_text_is_stored_in_nfc():
    wanted = item("levantarse.imp.aff.2sg")
    record, _ = check_item(wanted, reply(wanted, "¡Leva\u0301ntate ya, que llegamos tarde!", answer="leva\u0301ntate"), approved())
    assert record["es"] == "¡Levántate ya, que llegamos tarde!" and record["targetEnd"] == 10


@pytest.mark.parametrize("data, code", [
    (b"{", "INVALID_JSON"),
    (b'{"batchId":"batch_001","batchId":"b","items":[]}', "INVALID_JSON"),
    (b'{"batchId":"\xff","items":[]}', "INVALID_JSON"),
    (b"[" * 100_000, "INVALID_JSON"),
    (b'```json\n{"batchId":"batch_001","items":[]}\n```', "RAW_MARKDOWN_FENCE"),
    (b'Sure!\n```json\n[]\n```', "RAW_MARKDOWN_FENCE"),
    (b'{"batchId":"batch_001"}', "INVALID_STRUCTURE"),
    (b'"text"', "INVALID_STRUCTURE"),
])
def test_unreadable_response_sends_everything_back(data, code):
    result = run([item(HABLAR), item(TENER)], data)
    assert not result.accepted and [[e["code"] for e in i["errors"]] for i in result.retry] == [[code], [code]]


def test_fence_is_removed_only_on_request():
    wanted = item(HABLAR)
    data = b"```json\n" + json.dumps([reply(wanted, *GOOD[HABLAR])]).encode() + b"\n```\n"
    assert not run([wanted], data).accepted
    assert len(run([wanted], data, strip_fences=True).accepted) == 1


def test_schema_of_an_item():
    wanted = item(HABLAR)
    good = reply(wanted, *GOOD[HABLAR])
    library = approved()
    for changed, code in (({k: v for k, v in good.items() if k != "pl"}, "MISSING_FIELD"), (good | {"note": "x"}, "UNKNOWN_FIELD"),
                          (good | {"es": None}, "INVALID_FIELD"), (good | {"register": "slang"}, "INVALID_FIELD"),
                          (good | {"register": []}, "INVALID_FIELD")):
        record, errors = check_item(wanted, changed, library)
        assert record is None and [e["code"] for e in errors] == [code]


def test_every_id_is_accounted_for():
    items = [item(HABLAR), item(TENER), item(LEVANTARSE)]
    twice = reply(items[1], *GOOD[TENER])
    result = run(items, {"batchId": "batch_002", "items": [reply(items[0], *GOOD[HABLAR]), twice, twice, twice | {"id": "ex-t.x.01"}, 5]})
    assert [i["id"] for i in result.accepted] == [items[0]["id"]]
    assert {i["id"]: i["errors"][0]["code"] for i in result.retry} == {items[1]["id"]: "DUPLICATE_ID", items[2]["id"]: "MISSING_ITEM"}
    assert result.retry[1]["previousResponse"] is None
    assert {n["code"] for n in result.notes} == {"BATCH_ID_MISMATCH", "UNKNOWN_ID", "INVALID_STRUCTURE"}
    report = result.report("batch_001")
    assert (report["total"], report["accepted"], report["rejected"], report["missing"], report["passRate"]) == (3, 1, 1, 1, 33.3)
    assert report["codes"]["MISSING_ITEM"] == 1 and report["rules"]["R03_ID_COMPLETENESS"] == 3


def test_form_and_answer_must_match():
    assert codes(HABLAR, *GOOD[HABLAR], formId="hablar.pres.2sg") == {"FORM_ID_MISMATCH"}
    assert codes(HABLAR, *GOOD[HABLAR], answer="hablas") == {"ANSWER_NOT_ALLOWED"}
    assert codes("freir.perf.1sg", "Hoy he freído dos huevos para cenar.", answer="he freído") == set()
    # The answer names the variant that has to be in the sentence.
    assert codes("freir.perf.1sg", "Hoy he freído dos huevos para cenar.") == {"FORM_NOT_FOUND"}


def test_forms_that_nobody_learns_are_refused():
    library = approved()
    gone = item(HABLAR) | {"formId": "hablar.cond.1sg", "category": "ind.cond", "answer": "hablaría", "allowedAnswers": ["hablaría"]}
    _, errors = check_item(gone, reply(gone, "Yo hablaría con ella mañana mismo."), library)
    assert [e["code"] for e in errors] == ["FORM_NOT_ACTIVE"]
    never = item("soler.pres.1sg") | {"formId": "soler.fut.1sg", "category": "ind.fut", "answer": "soleré", "allowedAnswers": ["soleré"]}
    _, errors = check_item(never, reply(never, "Yo soleré comer en casa siempre."), library)
    assert [e["code"] for e in errors] == ["FORM_NOT_APPLICABLE"]
    form = {"id": "caer.imp.aff.2sg", "verbId": "caer", "category": "imp.aff", "person": "2sg", "answers": ["cae"]}
    more = Library(library.packs, library.verbs, library.forms | {form["id"]: form}, library.gaps)
    command = item("caer.pres.2sg") | {"formId": form["id"], "category": "imp.aff", "answer": "cae", "allowedAnswers": ["cae"]}
    _, errors = check_item(command, reply(command, "Ahora cae despacio en la cama."), more)
    assert [e["code"] for e in errors] == ["NO_COMMANDS_VERB"]


def test_the_library_decides_when_a_batch_is_old():
    old = item(HABLAR) | {"answer": "habló", "allowedAnswers": ["habló"]}
    _, errors = check_item(old, reply(old, "Ayer habló con toda la familia."), approved())
    assert [e["code"] for e in errors] == ["ANSWER_NOT_ALLOWED"]


@pytest.mark.parametrize("es, code", [
    ("Hablo español todos los días 😀.", "NON_BMP_CHARACTER"),
    ("Hablo español todos los \ud83d días.", "NON_BMP_CHARACTER"),
    ("Hablo español\u200b todos los días.", "HIDDEN_CHARACTER"),
    ("\ufeffHablo español todos los días.", "HIDDEN_CHARACTER"),
    ("Hablo español\ntodos los días.", "HIDDEN_CHARACTER"),
    ("Hablo\u00a0español todos los días.", "HIDDEN_CHARACTER"),
])
def test_characters(es, code):
    assert code in codes(HABLAR, es)


@pytest.mark.parametrize("form_id, es, expected", [
    ("tener.imp.aff.2sg", "Tengo un hermano muy contento hoy.", {"FORM_NOT_FOUND"}),  # ten
    ("ser.pres.3sg", "Hablamos español en clase con Marta.", {"FORM_NOT_FOUND"}),  # es
    ("decir.imp.aff.2sg", "Todo el día estuvimos en Madrid.", {"FORM_NOT_FOUND"}),  # di
    ("hablar.pret.3sg", "Yo hablo con ella todos los días.", {"FORM_NOT_FOUND"}),  # habló
    ("sonnar.pres.1sg", "Yo sueno con viajar a Granada.", {"FORM_NOT_FOUND"}),  # sueño
    ("tener.imp.aff.2sg", "Ten cuidado, que el suelo resbala.", set()),
    ("levantarse.perf.3sg", "Mi hermana se ha levantado muy tarde.", set()),
    ("levantarse.perf.3sg", "Mi hermana se ha ya levantado tarde.", {"FORM_NOT_FOUND"}),
    ("ser.pres.3sg", "Es verdad que Marta es muy simpática.", {"AMBIGUOUS_MULTIPLE_MATCHES"}),
])
def test_form_is_in_the_sentence_exactly_once(form_id, es, expected):
    assert codes(form_id, es) == expected


def test_number_of_words():
    pl = "To jest zwykłe polskie zdanie."
    assert codes(HABLAR, "¡Hablo español muy bien!", pl) == {"ES_WORD_COUNT"}
    assert codes(HABLAR, "Hablo " + "muy " * 16 + "bien.", pl) == set()
    assert codes(HABLAR, "Hablo " + "muy " * 17 + "bien.", pl) == {"ES_WORD_COUNT"}
    assert codes(HABLAR, GOOD[HABLAR][0], "Mówię dziś.") == {"PL_WORD_COUNT"}
    assert codes(HABLAR, GOOD[HABLAR][0], "Mówię po hiszpańsku.") == set()
    assert codes(HABLAR, GOOD[HABLAR][0], "już " * 22 + "śpię") == {"PL_WORD_COUNT"}


@pytest.mark.parametrize("es, pl, code", [
    ("Hablo ___ todos los días aquí.", None, "PLACEHOLDER_OR_MARKUP"),
    ("Hablo **español** todos los días.", None, "PLACEHOLDER_OR_MARKUP"),
    ("Hablo `español` todos los días.", None, "PLACEHOLDER_OR_MARKUP"),
    ("Hablo con [nombre] todos los días.", None, "PLACEHOLDER_OR_MARKUP"),
    ("Hablo con {nombre} todos los días.", None, "PLACEHOLDER_OR_MARKUP"),
    ("Hablo con <nombre> todos los días.", None, "PLACEHOLDER_OR_MARKUP"),
    ("Hablo español todos los días...", None, "PLACEHOLDER_OR_MARKUP"),
    (None, "TODO: mówię po hiszpańsku.", "PLACEHOLDER_OR_MARKUP"),
    ("Example: Hablo español todos los días.", None, "META_PREFIX"),
    ("Here is Hablo español todos los días.", None, "META_PREFIX"),
    (None, "Sure, mówię po hiszpańsku.", "META_PREFIX"),
    (None, "Zdanie: Mówię po hiszpańsku.", "META_PREFIX"),
    (None, "PL: Mówię po hiszpańsku.", "META_PREFIX"),
])
def test_placeholders_and_talk_about_the_task(es, pl, code):
    assert codes(HABLAR, es or GOOD[HABLAR][0], pl or GOOD[HABLAR][1]) == {code}


def test_everyday_words_are_not_placeholders():
    assert codes(HABLAR, "Todo el día hablo con clientes.") == set()
    assert codes("ser.pres.3sg", "Es verdad, hoy hace mucho calor.") == set()


@pytest.mark.parametrize("es, code", [
    ("hablo español todos los días.", "BAD_START"),
    ("¿hablo español todos los días?", "BAD_START"),
    ("Hablo español todos los días", "BAD_END"),
    ("Hablo español todos los días?", "UNBALANCED_MARKS"),
    ("¡Hablo español todos los días.", "UNBALANCED_MARKS"),
    ("Hablo ?español¿ todos los días.", "UNBALANCED_MARKS"),
    ("Hablo  español todos los días.", "BAD_SPACING"),
])
def test_spanish_punctuation(es, code):
    assert codes(HABLAR, es) == {code}


@pytest.mark.parametrize("es", ["¿Hablo español todos los días?", "¿¡Hablo español todos los días!?", "Marta, ¿hablo español muy bien?",
                                "«Hablo español todos los días», dice.", "\"Hablo español todos los días\", dice."])
def test_correct_punctuation_passes(es):
    assert codes(HABLAR, es) == set()


@pytest.mark.parametrize("form_id, es, expected", [
    (LEVANTARSE, "Los lunes me me levanto temprano.", {"DOUBLE_PRONOUN"}),
    ("levantarse.imp.aff.2sg", "Ana, te levántate ahora mismo, venga.", {"DOUBLE_PRONOUN"}),
    ("levantarse.imp.aff.2sg", "Ana, levántate te ahora mismo, venga.", {"DOUBLE_PRONOUN"}),
    ("levantarse.imp.aff.2sg", "Si te aburres, levántate del sofá.", set()),
    ("levantarse.pres.2sg", "Cuando te levantas te duchas primero.", set()),
])
def test_reflexive_pronoun(form_id, es, expected):
    assert codes(form_id, es) == expected


def test_reflexive_form_without_its_pronoun():
    bare = item(LEVANTARSE) | {"answer": "levanto", "allowedAnswers": ["levanto"]}
    _, errors = check_item(bare, reply(bare, "Los lunes levanto pesas muy temprano."), approved())
    assert "PRONOUN_MISSING" in {e["code"] for e in errors}


def test_every_approved_reflexive_form_has_its_pronoun():
    library = approved(with_fifth=True)
    for form in library.forms.values():
        if library.verbs[form["verbId"]].get("pronominal"):
            for answer in form["answers"]:
                assert "PRONOUN_MISSING" not in codes(form["id"], "Una frase cualquiera.", answer=answer), answer


@pytest.mark.parametrize("form_id, es, expected", [
    (HABLAR, "Hablo con vos todos los días.", {"VOSEO"}),
    (HABLAR, "Hablo mucho y vos hablás poco.", {"VOSEO"}),
    (HABLAR, "Hablo contigo si tenés tiempo hoy.", {"VOSEO"}),
    (HABLAR, "Vení, que hablo con ella ahora.", {"VOSEO"}),
    (HABLAR, "Hablo mucho con el bebé, ¡olé!", set()),
    (HABLAR, "Hablo mucho y tú estás callado.", set()),
    ("hablar.pres.2pl", "Ustedes habláis español todos los días.", {"USTEDES_WITH_2PL"}),
    ("hablar.pres.3pl", "Ustedes hablan español todos los días.", set()),
    (HABLAR, "Hablo mientras uso la computadora nueva.", {"NON_ES_ES_LEXEME"}),
    (HABLAR, "Hablo por el celular mientras espero.", {"NON_ES_ES_LEXEME"}),
    (HABLAR, "Hablo mucho y nunca aprendí a manejar.", {"NON_ES_ES_LEXEME"}),
    (HABLAR, "Hablo de una aplicación muy manejable.", set()),
])
def test_spanish_from_spain(form_id, es, expected):
    assert codes(form_id, es) == expected


def test_voseo_never_covers_a_form_from_spain():
    library = approved(with_fifth=True)
    assert {"vos", "sos", "tenés", "hablás", "vení", "levantate"} <= voseo(library)
    assert not voseo(library) & {w for f in library.forms.values() for a in f["answers"] for w in a.split()}


@pytest.mark.parametrize("pl, code", [
    ("  ", "PL_EMPTY"),
    ("Hablo español todos los días!", "PL_SAME_AS_ES"),
    ("I speak Spanish with the neighbours.", "PL_LOOKS_ENGLISH"),
    ("Yo hablo castellano cada día.", "PL_NOT_POLISH"),
])
def test_polish_translation(pl, code):
    assert codes(HABLAR, GOOD[HABLAR][0], pl) == {code}


def test_translations_in_approved_packs_look_polish():
    """Real sentences, so that the guess about the language is not tuned to the tests."""
    wanted = item(HABLAR)
    for path in sorted(CONTENT.glob("zdania-0*.json")):
        for sentence in json.loads(path.read_text("utf-8"))["exercises"]:
            _, errors = check_item(wanted, reply(wanted, GOOD[HABLAR][0], sentence["pl"]), approved())
            assert not errors, sentence["pl"]


def test_repeated_sentences():
    first, second = item("hablar.pres.1sg"), item("hablar.pres.1sg") | {"id": "ex-t.hablar.pres.1sg.02"}
    es, pl = GOOD[HABLAR]
    copy = "¡Hablo español, todos los días!"
    result = run([first, second], [reply(first, es, pl), reply(second, copy, pl)])
    assert len(result.accepted) == 1 and result.retry[0]["errors"][0]["code"] == "DUPLICATE_SENTENCE"
    seen = {sentence_key(es): "ex-t.other.01"}
    assert [e["code"] for e in run([first], [reply(first, es, pl)], seen=seen).retry[0]["errors"]] == ["DUPLICATE_SENTENCE"]
    assert run([first], [reply(first, es, pl)], seen={sentence_key(es): first["id"]}).accepted  # its own older copy


def test_every_rule_has_a_code():
    assert [rule[:3] for rule in RULES] == [f"R{n:02d}" for n in range(1, 16)]
    assert len(RULE_OF) == sum(map(len, RULES.values()))
    tests = Path(__file__).read_text("utf-8")
    assert not [code for code in RULE_OF if f'"{code}"' not in tests]


# Files


def write(path: Path, data) -> Path:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False), "utf-8")
    return path


def test_only_rejected_items_go_to_the_next_attempt(tmp_path):
    items = [item(form_id) for form_id in GOOD]
    batch = write(tmp_path / "batch.json", {"batchId": "batch_001", "tier": "m", "packPrefix": "ex-t", "locale": "es-ES", "items": items})
    bad = reply(items[1], "Hoy \ud83d trabajo.")
    first = tmp_path / "r1.json"
    first.write_text(json.dumps({"batchId": "batch_001", "items": [reply(items[0], *GOOD[HABLAR]), bad]}), "utf-8")
    accepted, retry, report = tmp_path / "ok/1.json", tmp_path / "retry.json", tmp_path / "report.json"
    validate_files(batch, first, accepted, retry, tmp_path / "ok", report)
    waiting = read_batch(retry)
    assert [(i["id"], i["attempt"]) for i in waiting["items"]] == [(items[1]["id"], 2), (items[2]["id"], 2)]
    assert waiting["items"][0]["previousResponse"] == bad and waiting["items"][0]["allowedAnswers"] == ["tengo"]
    assert json.loads(report.read_text("utf-8"))["accepted"] == 1
    # The retry file is the next batch.
    second = write(tmp_path / "r2.json", [reply(i, *GOOD[i["formId"]]) for i in items[1:]])
    lines = validate_files(retry, second, tmp_path / "ok/2.json", tmp_path / "retry2.json", tmp_path / "ok")
    assert not (tmp_path / "retry2.json").exists() and "100.0%" in lines[0]
    assert len(read_accepted(tmp_path / "ok")) == 3


def test_accepted_file_is_not_replaced_without_force(tmp_path):
    wanted = item(HABLAR)
    batch = write(tmp_path / "b.json", {"batchId": "batch_001", "items": [wanted]})
    response = write(tmp_path / "r.json", [reply(wanted, *GOOD[HABLAR])])
    accepted, retry = tmp_path / "ok.json", tmp_path / "retry.json"
    accepted.write_text("mine", "utf-8")
    with pytest.raises(InputError):
        validate_files(batch, response, accepted, retry)
    assert accepted.read_text("utf-8") == "mine"
    validate_files(batch, response, accepted, retry, force=True)
    assert json.loads(accepted.read_text("utf-8"))["items"][0]["targetEnd"] == 5
    with pytest.raises(InputError):
        validate_files(batch, response, tmp_path / "new.json", batch)


@pytest.mark.parametrize("items", [[], [{"id": "x"}], [5], [item(HABLAR)] * 2, [item(HABLAR) | {"person": "none"}],
                                   [item(HABLAR) | {"allowedAnswers": [5]}]])
def test_damaged_batch_is_refused(tmp_path, items):
    with pytest.raises(InputError):
        read_batch(write(tmp_path / "b.json", {"batchId": "batch_001", "items": items}))


def test_exit_codes(tmp_path):
    def factory(*args) -> subprocess.CompletedProcess:
        return subprocess.run([sys.executable, "-X", "utf8", "-m", "factory", *map(str, args)], cwd=TOOL, capture_output=True)
    wanted = item(HABLAR)
    batch = write(tmp_path / "b.json", {"batchId": "batch_001", "items": [wanted]})
    outputs = ("--accepted-out", tmp_path / "ok.json", "--retry-out", tmp_path / "retry.json")
    broken = tmp_path / "r.json"
    broken.write_text("oops", "utf-8")
    assert factory("validate-example-batch", "--batch", batch, "--response", broken, *outputs).returncode == 0
    assert (tmp_path / "retry.json").exists() and not (tmp_path / "ok.json").exists()
    assert factory("validate-example-batch", "--batch", batch, "--response", tmp_path / "none.json", *outputs).returncode == 2
    lost = factory("validate-example-batch", "--batch", broken, "--response", broken, *outputs)
    assert lost.returncode == 2 and b"Traceback" not in lost.stderr


# Packs


def accepted_items(count: int = 120) -> list[dict]:
    """Records for the first forms of the middle tier. The sentences are only filling."""
    found = []
    for number, wanted in enumerate(ITEMS["m"][:count]):
        es = f"Frase {number} con {wanted['answer']} dentro."
        start = es.index(wanted["answer"], 6)
        found.append({key: wanted[key] for key in ("id", "verbId", "formId", "answer")}
                     | {"es": es, "pl": f"Zdanie {number}.", "targetStart": start, "targetEnd": start + len(wanted["answer"])})
    return found


def test_pack_is_deterministic_and_passes_the_check(tmp_path):
    items = accepted_items()
    write(tmp_path / "a/1.json", {"batchId": "batch_001", "items": items[:50]})
    write(tmp_path / "a/2.json", {"batchId": "batch_002", "items": items[49:]})  # one record twice
    write(tmp_path / "b/1.json", {"batchId": "batch_001", "items": items[::-1]})
    for name in "ab":
        build_files(tmp_path / name, "przyklady-m", "Przykłady", "AI", tmp_path / f"out-{name}")
    first, second = ((tmp_path / f"out-{name}/przyklady-m.json").read_bytes() for name in "ab")
    assert digest(first) == digest(second) and first == second
    pack = json.loads(first)
    assert (pack["schemaVersion"], pack["locale"], pack["verbs"], pack["forms"], pack["exercises"]) == (1, "es-ES", [], [], [])
    assert len(pack["examples"]) == 120
    assert not problems(first, approved().packs)
    keys = [(e["verbId"], e["formId"], e["id"]) for e in pack["examples"]]
    assert keys == sorted(keys)


def test_pack_is_split_by_size():
    items = sorted(accepted_items(), key=lambda i: (i["verbId"], i["formId"], i["id"]))
    packs = build(items, approved(), "przyklady-m", "Przykłady", "AI", max_bytes=8000)
    assert len(packs) > 1 and list(packs)[0] == "przyklady-m-01"
    assert all(len(data) <= 8000 and json.loads(data)["packId"] == name for name, data in packs.items())
    parts = [json.loads(data)["examples"] for data in packs.values()]
    assert [e for part in parts for e in part] == items
    assert max(Counter(verb for part in parts for verb in {e["verbId"] for e in part}).values()) == 1
    with pytest.raises(InputError):
        build(items, approved(), "przyklady-m", "Przykłady", "AI", max_bytes=300)
    with pytest.raises(InputError):
        build(items, approved(), "przyklady-m", "Przykłady", "AI", max_bytes=5 * 1024 * 1024 + 1)


def test_pack_is_split_by_rank():
    library = approved()
    records = {i["id"]: i for i in accepted_items(2338)}
    packs = build(list(records.values()), library, "przyklady-m", "Przykłady", "AI", by_rank=True)
    names = [name.removeprefix("przyklady-m-") for name in packs]
    assert names == ["1-100", "101-200", "201-400", "401-plus", "unranked"]
    for name, data in zip(names, packs.values()):
        ranks = {library.verbs[e["verbId"]].get("rank") for e in json.loads(data)["examples"]}
        if name == "unranked":
            assert ranks == {None}
        else:
            low, _, high = name.partition("-")
            assert min(ranks) >= int(low) and (high == "plus" or max(ranks) <= int(high))
    assert sum(len(json.loads(data)["examples"]) for data in packs.values()) == 2338


def test_split_without_need_keeps_one_pack():
    assert list(split([{"verbId": "a"}], lambda end, part, some: b"x", 1)) == [""]


def test_contradicting_and_repeated_records_are_refused(tmp_path):
    one, two = accepted_items(2)
    write(tmp_path / "a/1.json", {"items": [one]})
    write(tmp_path / "a/2.json", {"items": [one | {"pl": "Inne zdanie."}]})
    write(tmp_path / "b/1.json", {"items": [one, two | {"es": one["es"].upper()}]})
    write(tmp_path / "c/1.json", {"items": [item(HABLAR)]})
    write(tmp_path / "d/1.json", {"items": [one | {"targetStart": 0}]})
    write(tmp_path / "e/1.json", {"items": [one, two | {"es": 5}]})
    (tmp_path / "f").mkdir()
    for name in "abcdef":
        with pytest.raises(InputError):
            build_files(tmp_path / name, "p", "P", "AI", tmp_path / "out")
    assert not (tmp_path / "out").exists()
