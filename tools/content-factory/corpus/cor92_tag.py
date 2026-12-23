"""Tags the extracted sentences with Stanza (its own environment). Words are already split, so tokenisation is skipped.

Arguments: first document, last document + 1, part name, threads.
"""

import json
import sys
import time
from pathlib import Path

import stanza
import torch

HERE = Path(__file__).resolve().parents[3] / "private-data" / "ranking" / "cor92"
start, stop, name = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
torch.set_num_threads(int(sys.argv[4]) if len(sys.argv) > 4 else 4)
M = HERE.parent / "stanza" / "es"
nlp = stanza.Pipeline("es", processors="tokenize,pos,lemma", dir=str(HERE.parent / "stanza"), allow_unknown_language=True,
                      tokenize_pretokenized=True, pos_model_path=str(M / "pos/combined_charlm.pt"),
                      pos_pretrain_path=str(M / "pretrain/conll17.pt"), pos_forward_charlm_path=str(M / "forward_charlm/newswiki.pt"),
                      pos_backward_charlm_path=str(M / "backward_charlm/newswiki.pt"), lemma_model_path=str(M / "lemma/combined_nocharlm.pt"),
                      pos_batch_size=6000, download_method=None, verbose=False)
rows = [json.loads(l) for l in open(HERE / "sentences.jsonl", encoding="utf8")]
rows = [r for r in rows if start <= int(r["doc"][6:]) < stop]
t, done = time.time(), 0
with open(HERE / f"tags-{name}.part", "w", encoding="utf8", newline="\n") as out:
    for i in range(0, len(rows), 1500):
        batch = rows[i:i + 1500]
        doc = nlp([r["words"] for r in batch])
        assert len(doc.sentences) == len(batch)
        for r, s in zip(batch, doc.sentences):
            assert len(s.words) == len(r["words"])
            for w, old in zip(s.words, r["old"]):
                out.write("\t".join(("cor92", r["doc"], str(r["sent"]), str(w.id), w.text, w.lemma or "", w.upos or "", w.feats or "_",
                                     old[0] or "", old[1] or "")) + "\n")
            done += len(r["words"])
        print(done, round(done / (time.time() - t)), "words/s", flush=True)
(HERE / f"tags-{name}.part").replace(HERE / f"tags-{name}.tsv")
