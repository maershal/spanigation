"""COR92 XML -> documents of sentences of words. Transcription marks are dropped and elided letters put back."""

import bz2
import collections
import json
import math
import re
import unicodedata
import xml.etree.ElementTree as ET
from pathlib import Path

HERE = Path(__file__).resolve().parents[3] / "private-data" / "ranking" / "cor92"
END = {".", "?", "!", "...", ";"}
PARTICIPLE = re.compile(r"[ai]d[oa]s?$")
LIMIT = 80  # words in a sentence; long turns have no full stop


def elements(doc):
    """Words and marks: ('w', text, pos, lemma), ('m', content)."""
    tokens = [(x.text or "", x.get("pos"), x.get("baseform") or "") for x in doc]
    i = 0
    while i < len(tokens):
        if tokens[i][0] == "<":
            close = next((j for j in range(i + 1, min(i + 14, len(tokens))) if tokens[j][0] == ">"), None)
            if close:
                yield ("m", " ".join(t[0] for t in tokens[i + 1:close]).lower())
                i = close + 1
                continue
        if tokens[i][0] not in ("<", ">", "<<", ">>"):
            yield ("w", *tokens[i])
        i += 1


def elided(mark):
    p = mark.split()
    return p[1] if len(p) == 3 and p[0] == "(" and p[2] == ")" and p[1].isalpha() else None


def join(before: str, middle: str, after: str, cost) -> tuple[str, ...]:
    """da + d + o -> dado, but uste + d + que -> usted que: the likelier reading wins."""
    whole = before + middle + after
    cuts = range(max(1, len(before)), len(before + middle) + 1)
    return min([(whole,), *((whole[:k], whole[k:]) for k in cuts if whole[k:])], key=lambda words: sum(map(cost, words)))


def costs(vocabulary: collections.Counter):
    size = vocabulary.total()

    def cost(word: str) -> float:
        seen = vocabulary[word.lower()]
        return -math.log(seen / size) if seen > 1 else (17 if PARTICIPLE.search(word) else 21) + len(word) / 10

    return cost


def main():
    docs = ET.fromstring(bz2.open(HERE / "cor92.xml.bz2").read()).findall("text")
    vocabulary = collections.Counter(x.text.lower() for d in docs for x in d if x.text and x.text.isalpha())
    cost = costs(vocabulary)
    stats = collections.Counter()
    with open(HERE / "sentences.jsonl", "w", encoding="utf8", newline="\n") as out:
        for number, doc in enumerate(docs, 1):
            items, words = list(elements(doc)), []
            i = 0
            while i < len(items):
                item = items[i]
                if item[0] == "m":
                    letter = elided(item[1])
                    if letter:
                        run = [letter]
                        while i + 1 < len(items) and items[i + 1][0] == "m" and elided(items[i + 1][1]):
                            i += 1
                            run.append(elided(items[i][1]))
                        middle = "".join(run)
                        before = words[-1] if words and words[-1] and words[-1][0].isalpha() else None
                        after = items[i + 1] if i + 1 < len(items) and items[i + 1][0] == "w" and items[i + 1][1].isalpha() else None
                        a, b = before[0] if before else "", after[1] if after else ""
                        best = join(a, middle, b, cost)
                        if before:
                            words.pop()
                        words += [(w, None, None) for w in best if w]
                        i += bool(after)
                        stats["elisions"] += 1
                    elif item[1] == "palabra cortada":
                        if words and words[-1] and words[-1][0].isalpha():
                            words.pop()
                            stats["cut words"] += 1
                    elif item[1] == "extranjero":
                        close = next((j for j in range(i + 1, min(i + 40, len(items))) if items[j] == ("m", "/ extranjero")), None)
                        if close:
                            stats["foreign words"] += sum(x[0] == "w" for x in items[i:close])
                            i = close
                    elif item[1].startswith("h") and item[1][1:].isdigit():
                        words.append(None)
                    i += 1
                    continue
                words.append((item[1], item[2], item[3]))
                follows = next((x[1] for x in items[i + 1:i + 6] if x[0] == "w"), "")
                if item[1] in END and (item[1] != "..." or not follows[:1].islower()):
                    words.append(None)
                i += 1
            sentence, n = [], 0
            for word in [*words, None]:
                if word is not None:
                    for part in word[0].split("_"):
                        if part:
                            sentence.append((part, *(word[1:] if "_" not in word[0] else (None, None))))
                if sentence and (word is None or len(sentence) >= LIMIT):
                    n += 1
                    stats["sentences"] += 1
                    stats["words"] += len(sentence)
                    row = {"doc": f"cor92-{number:03}", "sent": n, "words": [unicodedata.normalize("NFC", w[0]) for w in sentence],
                           "old": [[w[1], w[2]] for w in sentence]}
                    out.write(json.dumps(row, ensure_ascii=False) + "\n")
                    sentence = []
    print(dict(stats))


if __name__ == "__main__":
    main()
