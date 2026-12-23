"""Repairs infinitives invented by the taggers (permítanme -> permítar) with the project's own conjugation."""

import re
from collections import Counter, defaultdict

from .engine import _participles, _gerund, _imperative, _simple
from .lexicon import VERBS, Verb
from .spelling import PLAIN

INFINITIVE = re.compile(r"[a-zñü]*(ar|er|ir|ír)$")
ENCLITIC = re.compile(r"(me|te|se|nos|os|l[aeo]s?)$")


def table(verb: Verb) -> set[str]:
    """Every one-word form, without pronouns."""
    base = VERBS.get(verb.base) or Verb(verb.base, **{k: getattr(verb, k) for k in (
        "change", "yo", "subj", "impf", "glide", "pret", "er_pret", "fut", "part", "imp_tu", "full")})
    simple = _simple(base)
    cells = [*simple.values(), _imperative(base, simple["ind.pres"], simple["subj.pres"]),
             {"g": (_gerund(base),), "p": _participles(base)}]
    forms = {a.text for cell in cells for answers in cell.values() for a in answers} | {base.base}
    for part in [a.text for a in _participles(base)]:
        forms |= {part[:-1] + end for end in ("a", "os", "as")}
    return forms


def bare(surface: str) -> list[str]:
    """The word without one, two or three pronouns; nosotros loses -s and vosotros -d before some of them."""
    out, rest = [], surface.translate(PLAIN)
    for _ in range(3):
        found = ENCLITIC.search(rest)
        if not found or found.start() < 2:
            break
        pronoun, rest = found.group(), rest[: found.start()]
        out.append(rest)
        if pronoun in ("nos", "se") and rest.endswith("mo"):
            out.append(rest + "s")
        if pronoun == "os" and rest[-1] in "aei":
            out.append(rest + "d")
    return out


class Lemmas:
    """infinitives: words seen in the texts as infinitives. votes: surface -> how often each lemma was given."""

    def __init__(self, infinitives: set[str], votes: dict[str, Counter]):
        known = {v.base: v for v in VERBS.values()}
        self.real = set(infinitives) | set(known)
        self.votes = votes
        self.exact, self.plain = defaultdict(set), defaultdict(set)
        self.guess, self.guess_plain = defaultdict(set), defaultdict(set)
        for lemma in self.real:
            exact, plain = (self.exact, self.plain) if lemma in known else (self.guess, self.guess_plain)
            for form in table(known.get(lemma) or Verb(lemma)):
                exact[form].add(lemma)
                plain[form.translate(PLAIN)].add(lemma)

    def _one(self, surface: str, owners: set[str]) -> str | None:
        if len(owners) < 2:
            return next(iter(owners), None)
        votes = Counter({o: self.votes.get(surface, Counter())[o] for o in owners}).most_common(2)
        return votes[0][0] if votes[0][1] > votes[1][1] else None

    def resolve(self, surface: str, lemma: str) -> str | None:
        """The given lemma when it exists, otherwise the owner of the form, or None when that is not settled."""
        surface = surface.lower()
        lemma = lemma.lower().removesuffix("se") if lemma.endswith("rse") else lemma.lower()
        if lemma in self.real:
            return lemma
        for exact, plain in ((self.exact, self.plain), (self.guess, self.guess_plain)):
            if owners := exact.get(surface):
                return self._one(surface, owners)
            for word in bare(surface):
                if owners := plain.get(word):
                    return self._one(surface, owners)
        return None
