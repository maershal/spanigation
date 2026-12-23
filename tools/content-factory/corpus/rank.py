"""Counts verb families in both tagged corpora and writes tools/content-factory/ranking/.

Run after cor92_tag.py and parlamint_read.py: python -X utf8 corpus/rank.py
"""

import csv
import gzip
import json
import sys
from collections import Counter, defaultdict
from pathlib import Path

TOOL = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOL))

from factory.lemmas import INFINITIVE, Lemmas  # noqa: E402
from factory.ranking import COLUMNS, count, rank  # noqa: E402
from factory.sources import use  # noqa: E402

DATA = TOOL.parents[1] / "private-data" / "ranking"
OUT = TOOL / "ranking"
KEPT = 1000  # rows of the published table


def rows(source: str):
    if source == "cor92":
        files = [open(p, encoding="utf8") for p in sorted((DATA / "cor92").glob("tags-[ab].tsv"))]
        if len(files) != 2:
            raise SystemExit("COR92 is not fully tagged")
    else:
        files = [gzip.open(DATA / "parlamint" / "verbs.tsv.gz", "rt", encoding="utf8")]
    for file in files:
        with file:
            for line in file:
                row = dict(zip(COLUMNS, line.rstrip("\n").split("\t")))
                if row["upos"] in ("VERB", "AUX"):
                    yield row


def decisions() -> dict[tuple[str, str], str]:
    with open(OUT / "decisions.tsv", encoding="utf8") as file:
        return {(r["surface"], r["lemma"]): r["family"] for r in csv.DictReader(file, delimiter="\t")}


def build() -> tuple[dict, list[dict]]:
    votes, infinitives = defaultdict(Counter), Counter()
    for source in ("cor92", "parlamint-es"):
        use(source, "rank")
        for row in rows(source):
            surface, lemma = row["surface"].lower(), row["lemma"].lower()
            votes[surface][lemma] += 1
            if surface == lemma and "VerbForm=Inf" in row["features"] and INFINITIVE.fullmatch(surface):
                infinitives[surface] += 1
    # Seen twice or more, so that one slip of the tagger does not create a verb.
    manual, known = decisions(), {}
    real = {w for w, n in infinitives.items() if n > 1} | {lemma for surface, lemma in manual if not surface}
    lemmas = Lemmas(real, votes)
    counts, info = {}, {}
    for source in ("cor92", "parlamint-es"):
        repaired, excluded = Counter(), Counter()

        def accepted():
            for row in rows(source):
                key = surface, lemma = row["surface"].lower(), row["lemma"].lower()
                if key not in known:
                    known[key] = manual.get((surface, "*")) or lemmas.resolve(surface, lemma)
                    known[key] = manual.get(("", known[key]), known[key])
                family = known[key]
                if family is None:
                    excluded[key] += 1
                    continue
                repaired[key] += family != lemma
                yield row | {"lemma": family}

        counts[source] = count(accepted(), {})
        info[source] = {"verbWords": counts[source].total, "repaired": repaired.total(), "excluded": excluded.total(),
                        "excludedMostOften": [f"{s} ({l}) {n}" for (s, l), n in excluded.most_common(15)]}
    spoken, parliament = counts["cor92"], counts["parlamint-es"]
    for part in counts.values():
        assert sum(part.families.values()) == part.total
    even = {f: i for i, (f, _) in enumerate(rank(spoken, parliament, (5, 5)), 1)}
    alone = {f: i for i, (f, _) in enumerate(spoken.families.most_common(), 1)}
    table = [{
        "rank": i, "familyId": family, "score": f"{score:.3f}",
        "nC": spoken.families[family], "docsC": len(spoken.documents.get(family, ())),
        "nP": parliament.families[family], "docsP": len(parliament.documents.get(family, ())),
        "rankCor92": alone.get(family, ""), "rank5050": even[family],
    } for i, (family, score) in enumerate(rank(spoken, parliament), 1)]
    return info, table


if __name__ == "__main__":
    summary, ranking = build()
    with open(OUT / "ranking.tsv", "w", encoding="utf8", newline="") as target:
        writer = csv.DictWriter(target, ranking[0], delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(ranking[:KEPT])
    print(json.dumps(summary | {"families": len(ranking)}, ensure_ascii=False, indent=1))
