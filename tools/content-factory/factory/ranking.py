"""Counts verb families in tagged words and ranks them, as described in chapter F of the specification."""

import csv
import io
from collections import Counter, defaultdict
from dataclasses import dataclass, field
from pathlib import Path

from .spelling import nfc

TABLE = Path(__file__).resolve().parents[1] / "ranking" / "ranking.tsv"  # written by corpus/rank.py
COLUMNS = ("sourceId", "documentId", "sentenceId", "wordId", "surface", "lemma", "upos", "features")


@dataclass
class Counts:
    verb: Counter = field(default_factory=Counter)
    aux: Counter = field(default_factory=Counter)
    documents: dict[str, set[str]] = field(default_factory=lambda: defaultdict(set))
    unresolved: int = 0

    @property
    def families(self) -> Counter:
        return self.verb + self.aux

    @property
    def total(self) -> int:
        return self.families.total()


def read_words(text: str) -> list[dict[str, str]]:
    rows = list(csv.DictReader(io.StringIO(nfc(text)), delimiter="\t", quoting=csv.QUOTE_NONE))
    if not rows or tuple(rows[0]) != COLUMNS:
        raise ValueError("Expected columns: " + ", ".join(COLUMNS))
    keys = [_key(row) for row in rows]
    if len(keys) != len(set(keys)):
        raise ValueError("The same word appears twice")
    return rows


def _key(row) -> tuple[str, ...]:
    return tuple(row[c] for c in COLUMNS[:4])


def count(rows, families: dict[str, str], corrections: dict[tuple[str, ...], str | None] | None = None) -> Counts:
    """corrections: word key -> right lemma, or None when the context does not settle it."""
    corrections = corrections or {}
    unknown = set(corrections)
    counts = Counts()
    for row in rows:  # read once, so a stream of millions of words works too
        unknown.discard(_key(row))
        if row["upos"] not in ("VERB", "AUX"):
            continue
        lemma = corrections.get(_key(row), row["lemma"].lower())
        if not lemma:
            counts.unresolved += 1
            continue
        family = families.get(lemma, lemma)
        (counts.verb if row["upos"] == "VERB" else counts.aux)[family] += 1
        counts.documents[family].add(row["documentId"])
    if unknown:
        raise ValueError(f"Corrections for missing words: {sorted(unknown)}")
    return counts


def rank(spoken: Counts, parliament: Counts, weights: tuple[int, int] = (7, 3)) -> list[tuple[str, float]]:
    """Families with their score for 10,000 verb words. Sorting uses whole numbers, never the rounded score."""
    if not spoken.total or not parliament.total:
        raise ValueError("A source is missing or has no verbs, so there is no ranking")
    a, b = weights
    c, p = spoken.families, parliament.families

    def exact(family: str) -> int:
        return a * c[family] * parliament.total + b * p[family] * spoken.total

    order = sorted(c.keys() | p.keys(), key=lambda f: (-exact(f), -len(spoken.documents.get(f, ())), f))
    scale = (a + b) * spoken.total * parliament.total
    return [(f, 10_000 * exact(f) / scale) for f in order]


def ranks(path: Path = TABLE) -> dict[str, int]:
    """Published places: family -> rank. Families outside the table have none."""
    if not path.exists():
        return {}
    with open(path, encoding="utf-8") as file:
        return {row["familyId"]: int(row["rank"]) for row in csv.DictReader(file, delimiter="\t")}
