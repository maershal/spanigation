"""The round "W zdaniu": approved example sentences as quiz questions whose tense the learner has to work out.

in-sentence-01.tsv names the form of every chosen sentence and the reason for its tense. The sentence and its meaning
always come from the approved packs. The app hides the tense of every sentence in the pack, so choose only sentences
that decide it. Statistics point at the IDs, so never renumber them: add new lines at the end of the file.
"""

import json

from .examples_export import CONTENT, InputError, read_json
from .export import TOOL

ID = "w-zdaniu-01"
SOURCE = "Zdania z paczek „Przykłady zdań”, objaśnienia napisane przez AI. Sprawdzone przez AI (spanish-checker) 2026-12-25."
CHOICE = TOOL / "in-sentence-01.tsv"
LEVELS = {"pres": "A1", "perf": "A2", "pret": "A2", "impf": "A2", "fut": "A2", "imp.aff": "A2"}


def choice() -> list[tuple[str, str]]:
    return [tuple(line.split("\t")) for line in CHOICE.read_text("utf-8").splitlines()]


def gap(example: dict) -> str:
    text = example["es"]
    if text[example["targetStart"]:example["targetEnd"]].lower() != example["answer"].lower():
        raise InputError(f"{example['id']}: zaznaczony fragment to nie odpowiedź")
    return text[:example["targetStart"]] + "___" + text[example["targetEnd"]:]


def in_sentence() -> dict:
    examples: dict[str, list[dict]] = {}
    for path in sorted(CONTENT.glob("przyklady-*.json")):
        for example in read_json(path)["examples"]:
            examples.setdefault(example["formId"], []).append(example)
    exercises = []
    for number, (form, why) in enumerate(choice(), 1):
        found = examples.get(form, [])
        if len(found) != 1:
            raise InputError(f"{form}: {len(found)} zdań zamiast jednego")
        exercises.append({
            "id": f"{ID}.{number:03}", "level": LEVELS[form.split(".", 1)[1].rsplit(".", 1)[0]], "topic": "W zdaniu",
            "formIds": [form], "es": gap(found[0]), "pl": found[0]["pl"], "whyPl": why,
        })
    return {"schemaVersion": 1, "packId": ID, "titlePl": "W zdaniu: jaki to czas?", "locale": "es-ES", "source": SOURCE,
            "verbs": [], "forms": [], "exercises": exercises}


if __name__ == "__main__":
    text = json.dumps(in_sentence(), ensure_ascii=False, indent=1) + "\n"
    (CONTENT / f"{ID}.json").write_text(text, "utf-8", newline="\n")
