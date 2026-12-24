"""Sources, counting, file checks, comparison and drafts. All data here is made up or typed by hand."""

import json
import unicodedata
from collections import Counter
from pathlib import Path

import pytest

from factory import compare as comparison
from factory import drafts, sources
from factory.check import problems
from factory.export import RELEASES, pack_bytes
from factory.lexicon import VERBS
from factory.ranking import COLUMNS, Counts, count, rank, read_words

ROOT = Path(__file__).resolve().parents[3]
CONTENT = ROOT / "content"
PACK = RELEASES["czasowniki-26-35-presente"]


def load(name):
    return json.loads((CONTENT / name).read_text("utf-8"))


# Sources

def test_a_source_is_used_only_as_recorded():
    assert sources.use("kaikki", "compare").licence == "CC BY-SA, GFDL"
    for source, operation, reason in (("kaikki", "publish", "brak zgody"), ("spanishdict", "compare", "brak zgody"),
                                      ("wikidata", "compare", "nieznana wersja"), ("cor92", "publish", "brak zgody"),
                                      ("nowe", "compare", "nieznane źródło")):
        with pytest.raises(sources.SourceError, match=reason):
            sources.use(source, operation)


def test_one_database_under_two_names_is_not_two_sources():
    assert not sources.independent("kaikki", "en.wiktionary")
    assert sources.independent("kaikki", "wikidata")


# Counting: He ido a casa. Fui a casa. Fui camarero. Me he ido.

WORDS = """
1 1 He haber AUX
1 2 ido ir VERB
1 3 a a ADP
1 4 casa casa NOUN
2 1 Fui ser VERB
2 2 a a ADP
2 3 casa casa NOUN
3 1 Fui ser AUX
3 2 camarero camarero NOUN
4 1 Me yo PRON
4 2 he haber AUX
4 3 ido irse VERB
""".strip().splitlines()


def words(rows=WORDS):
    lines = ["\t".join(COLUMNS)]
    for row in rows:
        sentence, word, surface, lemma, upos = row.split()
        lines.append("\t".join(("mini", "d1", sentence, word, surface, lemma, upos, "_")))
    return "\n".join(lines) + "\n"


def test_miniature_counts_each_verb_word_once():
    key = ("mini", "d1", "2", "1")
    counts = count(read_words(words()), {"irse": "ir"}, {key: "ir"})
    assert counts.families == {"ir": 3, "haber": 2, "ser": 1} and counts.total == 6
    assert counts.aux == {"haber": 2, "ser": 1}
    assert count(iter(read_words(words())), {"irse": "ir"}, {key: "ir"}).families == counts.families
    undecided = count(read_words(words()), {"irse": "ir"}, {key: None})
    assert undecided.families == {"ir": 2, "haber": 2, "ser": 1} and undecided.unresolved == 1


def test_wrong_word_tables_are_refused():
    with pytest.raises(ValueError, match="twice"):
        read_words(words([*WORDS, WORDS[0]]))
    with pytest.raises(ValueError, match="columns"):
        read_words("a\tb\n1\t2\n")
    with pytest.raises(ValueError, match="missing words"):
        count(read_words(words()), {}, {("mini", "d9", "1", "1"): "ir"})


def counts_of(documents=(), **families):
    counts = Counts()
    counts.verb.update(families)
    for family, number in documents:
        counts.documents[family] = {f"d{i}" for i in range(number)}
    return counts


def test_ranking_matches_the_example_in_the_specification():
    spoken = counts_of(ir=10, tener=8, votar=1, inne=981)
    parliament = counts_of(ir=10, tener=20, votar=60, inne=9910)
    scores = dict(rank(spoken, parliament))
    assert [round(scores[f], 6) for f in ("ir", "tener", "votar")] == [73, 62, 25]
    assert [f for f, _ in rank(spoken, parliament)] == ["inne", "ir", "tener", "votar"]


def test_ties_are_stable_and_a_missing_source_blocks_the_ranking():
    spoken = counts_of([("beber", 1), ("comer", 1), ("vivir", 2)], vivir=5, comer=5, beber=5)
    assert [f for f, _ in rank(spoken, spoken)] == ["vivir", "beber", "comer"]
    with pytest.raises(ValueError, match="no ranking"):
        rank(spoken, Counts())


# File checks

def test_published_packs_have_no_problems():
    deck, madrid = load("talia-startowa-01.json"), json.loads((ROOT / "docs" / "madryt-demo.json").read_text("utf-8"))
    assert [len(deck[k]) for k in ("verbs", "forms", "builds", "notes", "exercises")] == [12, 72, 72, 1, 0]
    batch = tuple(load(f"{r.id}.json") for r in RELEASES.values() if r.folder.name == "content" and r.id.startswith("czasowniki-"))
    for path in CONTENT.glob("*.json"):
        if path.name != "talia-12.json":
            assert problems(path.read_bytes(), (deck, madrid, *batch)) == [], path.name


def test_sentences_have_two_contexts_for_each_target():
    exercises = load("granada-01.json")["exercises"]
    targets = [e["formIds"][0] for e in exercises]
    assert len(exercises) == 8 and all(targets.count(t) == 2 for t in targets)


def test_every_sentence_teaches_another_form():
    packs = [load(f"zdania-{n:02}.json")["exercises"] for n in (1, 2)]
    earlier = [load(name)["exercises"] for name in ("granada-01.json", "walencja-01.json")]
    targets = [e["formIds"][0] for pack in packs for e in pack]
    assert [len(pack) for pack in packs] == [20, 55] and len(set(targets)) == 75
    assert not set(targets) & {e["formIds"][0] for pack in earlier for e in pack}
    assert set(Counter(t.split(".")[0] for t in targets).values()) == {3}


def test_no_sentence_is_repeated_between_packs():
    packs = tuple(load(p.name) for p in sorted(CONTENT.glob("*.json")) if p.name != "talia-12.json")
    for n in (1, 2):
        path = CONTENT / f"zdania-{n:02}.json"
        assert problems(path.read_bytes(), packs) == []


def test_a_sentence_from_an_earlier_pack_is_found():
    earlier = load("granada-01.json")
    copy = json.loads(json.dumps(earlier))
    copy["exercises"][0].update(id="x.1", es=copy["exercises"][0]["es"].replace("¿", "").upper())
    library = (*(load(f"{r}.json") for r in RELEASES if r.startswith("czasowniki-25-")), earlier)
    found = problems(json.dumps(copy, ensure_ascii=False).encode(), library)
    assert found == ["x.1: to samo zdanie co granada-01.01"]


def broken(change):
    pack = json.loads(pack_bytes(PACK))
    pack["exercises"] = [{"id": "x.1", "level": "A2", "topic": "t", "formIds": ["poder.pres.2pl"],
                          "es": "¿Vosotros ___ venir?", "pl": "Możecie przyjść?", "whyPl": "Vosotros."}]
    change(pack)
    return problems(json.dumps(pack, ensure_ascii=False).encode())


@pytest.mark.parametrize("change, expected", [
    (lambda p: None, None),
    (lambda p: p["exercises"][0].update(es="¿Vosotros ___ venir ___?"), "schemat"),
    (lambda p: p["exercises"][0].update(es="¿Vosotros ___ ve_nir?"), "schemat"),
    (lambda p: p["exercises"][0].update(formIds=["poder.pret.9pl"]), "schemat"),
    (lambda p: p["exercises"][0].update(formIds=["poder.pret.2pl"]), "nieznana forma"),
    (lambda p: p["exercises"][0].update(formIds=["poder.pres.2pl", "poder.pres.3pl"]), "różnych haseł lub osób"),
    (lambda p: p["exercises"].append(p["exercises"][0] | {"id": "x.2"}), "treść zdań: powtórzone"),
    (lambda p: p["exercises"][0].update(es="Podéis pasar. ¿Vosotros ___ venir?"), "widać poza luką"),
    (lambda p: p.update(status="ok"), "schemat"),
    (lambda p: p["forms"][0].update(person="2sg"), "ID nie zgadza się"),
    (lambda p: p["forms"][0].update(answers=["pueda"]), "objaśnienie nieznanej odpowiedzi"),
    (lambda p: p["builds"][0]["blocks"].pop(), "bloki nie odtwarzają"),
    (lambda p: p["verbs"].pop(0), "nieznane hasło"),
])
def test_each_mistake_is_found(change, expected):
    found = broken(change)
    assert found == [] if expected is None else any(expected in f for f in found), found


def with_example(**fields):
    example = {"id": "x.ex1", "verbId": "poder", "formId": "poder.pres.2pl", "answer": "podéis",
               "es": "😀 ¿Podéis venir?", "pl": "Możecie przyjść?", "targetStart": 3, "targetEnd": 9}
    return broken(lambda p: p.update(examples=[example | fields]))


@pytest.mark.parametrize("fields, expected", [
    ({}, None),
    ({"register": "colloquial", "whyPl": "Vosotros."}, None),
    ({"es": unicodedata.normalize("NFD", "😀 ¿Podéis venir?")}, None),
    ({"es": "¿___ venir?"}, "schemat"),
    ({"register": "slang"}, "schemat"),
    ({"targetStart": -1}, "schemat"),
    ({"formId": "poder.pret.2pl"}, "nieznana forma"),
    ({"verbId": "ir"}, "nie jest formą hasła ir"),
    ({"answer": "podemos"}, "nie należy do odpowiedzi"),
    ({"es": "😀 ¿Podeis venir?"}, "to nie podéis"),
    ({"targetStart": 4, "targetEnd": 10}, "to nie podéis"),
    ({"targetStart": 9, "targetEnd": 3}, "to nie podéis"),
    ({"targetEnd": 99}, "to nie podéis"),
])
def test_examples_show_their_form(fields, expected):
    found = with_example(**fields)
    assert found == [] if expected is None else any(expected in f for f in found), found


def test_example_needs_its_own_id():
    library = json.loads(pack_bytes(PACK))
    example = {"id": "x.ex1", "verbId": "poder", "formId": "poder.pres.2pl", "answer": "podéis", "es": "Podéis.",
               "pl": "Możecie.", "targetStart": 0, "targetEnd": 6}
    pack = library | {"packId": "x", "verbs": [], "forms": [], "builds": [], "exercises": [], "examples": [example]}
    assert problems(json.dumps(pack).encode(), (library,)) == []
    pack["examples"] *= 2
    assert problems(json.dumps(pack).encode(), (library,)) != []
    pack["examples"] = [example, example | {"pl": "Możecie!"}]
    assert problems(json.dumps(pack).encode(), (library,)) == ["przykłady: powtórzone x.ex1"]


def test_damaged_files_are_refused():
    data = pack_bytes(PACK)
    assert "powtórzony klucz" in problems(data.replace(b'{\n', b'{\n "packId": "x",\n', 1))[0]
    assert "nie da się odczytać" in problems(data[:-20])[0]
    assert "nie da się odczytać" in problems("ñ".encode("latin-1"))[0]
    assert problems(data + b" " * (5 * 1024 * 1024)) == ["plik przekracza 5 MiB"]


# Comparison

def test_comparison_reports_a_different_form(tmp_path):
    persons = [["first-person", "singular"], ["second-person", "singular"], ["third-person", "singular"],
               ["first-person", "plural"], ["second-person", "plural"], ["third-person", "plural"]]
    forms = [{"form": f, "source": "conjugation", "tags": [*p, "present", "indicative"]}
             for f, p in zip("llego llegas llega llegamos llegais llegan".split(), persons)]
    forms.append({"form": "llegás", "source": "conjugation", "tags": [*persons[1], "present", "indicative", "vos-form"]})
    (tmp_path / "en-llegar.jsonl").write_text(json.dumps({"pos": "verb", "forms": forms}) + "\n", "utf-8")
    present = [d for d in comparison.compare(VERBS["llegar"], tmp_path)[1] if d.startswith("llegar.pres.")]
    assert present == ["llegar.pres.2pl: silnik ['llegáis'], źródło ['llegais']"]


# Plans and drafts

def test_plan_counts_and_names_what_is_missing():
    lines = "\n".join(drafts.plan(50, 10))
    assert "1200 pozycji" in lines and "500 zdań" in lines and "Partie: 5" in lines
    assert "BRAK: 50 rodzin" in lines and "Następne w rankingu: efectuar (153)" in lines
    assert "brakuje 0" in lines and lines.endswith("Niczego nie zapisano.")
    with pytest.raises(ValueError):
        drafts.plan(0)


def test_plan_without_a_ranking_says_so(monkeypatch):
    monkeypatch.setattr(drafts, "ranks", dict)
    assert any(line.startswith("BRAK rankingu") for line in drafts.plan(1))


def test_repeated_draft_changes_nothing_and_new_content_gets_a_new_folder(tmp_path, monkeypatch):
    first = drafts.save(PACK, tmp_path)
    before = {p.name: p.read_bytes() for p in first.iterdir()}
    assert drafts.save(PACK, tmp_path) == first
    assert {p.name: p.read_bytes() for p in first.iterdir()} == before
    monkeypatch.setattr(drafts, "pack_bytes", lambda r: pack_bytes(r).replace("móc".encode(), "potrafić".encode()))
    assert drafts.save(PACK, tmp_path) != first and len(list(tmp_path.iterdir())) == 2


def test_failed_draft_leaves_nothing(tmp_path, monkeypatch):
    with monkeypatch.context() as patch:
        patch.setattr(drafts, "pack_bytes", lambda r: pack_bytes(r).replace(b'"es-ES"', b'"es-MX"'))
        with pytest.raises(ValueError, match="schemat"):
            drafts.save(PACK, tmp_path)
    with monkeypatch.context() as patch:
        patch.setattr(drafts.os, "rename", lambda *a: (_ for _ in ()).throw(OSError("przerwane")))
        with pytest.raises(OSError):
            drafts.save(PACK, tmp_path)
    assert list(tmp_path.iterdir()) == []
    assert drafts.save(PACK, tmp_path).exists()


def test_only_a_person_can_accept_and_a_change_cancels_the_review(tmp_path):
    draft = drafts.save(PACK, tmp_path)
    sha = json.loads((draft / "manifest.json").read_text("utf-8"))["outputs"][0]["sha256"]

    def review(**fields):
        (draft / "review.json").write_text(json.dumps({"sha256": sha} | fields), "utf-8")
        return drafts.state(draft)

    assert drafts.state(draft) == "czeka na kontrolę językową"
    assert review(owner="accepted") == "czeka na kontrolę językową"
    assert review(checker="clean") == "czeka na właściciela"
    assert review(checker="clean", owner="rejected") == "odrzucony przez właściciela"
    assert review(checker="clean", owner="accepted") == "przyjęty przez właściciela"
    pack = draft / f"{PACK.id}.json"
    pack.write_bytes(pack.read_bytes().replace("móc".encode(), "umieć".encode()))
    assert drafts.state(draft).startswith("plik zmieniony")
