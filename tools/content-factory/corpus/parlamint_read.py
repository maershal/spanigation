"""Streams ParlaMint-ES.ana.tgz and keeps only CoNLL-U verbs, plus a random sample of the other words. Nothing is unpacked."""

import collections
import gzip
import json
import random
import tarfile
import unicodedata
from pathlib import Path

HERE = Path(__file__).resolve().parents[3] / "private-data" / "ranking" / "parlamint"
random.seed(20261223)
stats, pos, rejected, seen, names = collections.Counter(), collections.Counter(), [], 0, collections.Counter()
last = set()
with tarfile.open(HERE / "ParlaMint-ES.ana.tgz", "r|gz") as tar, gzip.open(HERE / "verbs.tsv.gz", "wt", encoding="utf8", newline="\n", compresslevel=3) as out:
    for member in tar:
        names[Path(member.name).suffix] += 1
        if not member.isfile() or not member.name.endswith(".conllu"):
            continue
        doc = Path(member.name).stem
        if doc in last:
            raise SystemExit(f"document twice: {doc}")
        last.add(doc)
        stats["documents"] += 1
        sent, words, ids = "", [], set()
        for raw in tar.extractfile(member):
            line = raw.decode("utf8").rstrip("\n")
            if line.startswith("# sent_id"):
                sent = line.split("=", 1)[1].strip()
            elif not line:
                if words:
                    if not sent or sent in ids:
                        raise SystemExit(f"bad sentence key {doc} {sent}")
                    ids.add(sent)
                    stats["sentences"] += 1
                    text = " ".join(w[1] for w in words)
                    for w in words:
                        if w[3] in ("VERB", "AUX"):
                            out.write("\t".join(unicodedata.normalize("NFC", x) for x in ("parlamint-es", doc, sent, w[0], w[1], w[2], w[3], w[5])) + "\n")
                            stats["verbs"] += 1
                        elif w[3] not in ("PUNCT", "SYM"):
                            seen += 1
                            sample = (w[1], w[2], w[3], text[:300])
                            if len(rejected) < 400:
                                rejected.append(sample)
                            elif (k := random.randrange(seen)) < 400:
                                rejected[k] = sample
                words, sent = [], ""
            elif not line.startswith("#"):
                c = line.split("\t")
                if c[0].isdigit():
                    words.append(c)
                    pos[c[3]] += 1
                    stats["words"] += 1
        if words:
            raise SystemExit(f"unfinished sentence in {doc}")
(HERE / "stats.json").write_text(json.dumps({"stats": stats, "pos": pos, "files": names}, indent=1), "utf8")
(HERE / "rejected.json").write_text(json.dumps(rejected, ensure_ascii=False), "utf8")
print(dict(stats), dict(pos), dict(names))
