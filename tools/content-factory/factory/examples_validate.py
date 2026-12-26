"""Checks sentences from a language model with fifteen fixed rules. It never repairs a sentence: a rejected one goes to
a retry file with the reasons. The rules see the form, not the sense, so spanish-checker still has to read the result."""

import json
import re
import unicodedata
from collections import Counter
from dataclasses import dataclass, field
from functools import cache
from pathlib import Path

from .engine import PRONOUN
from .examples_export import SILENT, InputError, Library, encoded, everything, listing, parse_json, read_json, saved_items
from .spelling import nfc

RULES = {
    "R01_JSON_SYNTAX": ("INVALID_JSON", "RAW_MARKDOWN_FENCE"),
    "R02_SCHEMA": ("INVALID_STRUCTURE", "MISSING_FIELD", "UNKNOWN_FIELD", "INVALID_FIELD", "BATCH_ID_MISMATCH"),
    "R03_ID_COMPLETENESS": ("UNKNOWN_ID", "DUPLICATE_ID", "MISSING_ITEM"),
    "R04_FORM_AND_ANSWER_MATCH": ("FORM_ID_MISMATCH", "ANSWER_NOT_ALLOWED"),
    "R05_NO_COMMANDS_AND_NA_GUARD": ("FORM_NOT_ACTIVE", "FORM_NOT_APPLICABLE", "NO_COMMANDS_VERB"),
    "R06_BMP_AND_NFC": ("NON_BMP_CHARACTER", "HIDDEN_CHARACTER"),
    "R07_EXACT_FORM_OCCURRENCE": ("FORM_NOT_FOUND",),
    "R08_UNIQUE_SPAN": ("AMBIGUOUS_MULTIPLE_MATCHES",),
    "R09_WORD_COUNT": ("ES_WORD_COUNT", "PL_WORD_COUNT"),
    "R10_NO_PLACEHOLDERS_OR_META": ("PLACEHOLDER_OR_MARKUP", "META_PREFIX"),
    "R11_PUNCTUATION_ES": ("BAD_START", "BAD_END", "UNBALANCED_MARKS", "BAD_SPACING"),
    "R12_PRONOMINAL_CHECK": ("PRONOUN_MISSING", "DOUBLE_PRONOUN"),
    "R13_ES_ES_SANITY": ("VOSEO", "USTEDES_WITH_2PL", "NON_ES_ES_LEXEME"),
    "R14_PL_SANITY": ("PL_EMPTY", "PL_SAME_AS_ES", "PL_LOOKS_ENGLISH", "PL_NOT_POLISH"),
    "R15_DEDUP": ("DUPLICATE_SENTENCE",),
}
RULE_OF = {code: rule for rule, codes in RULES.items() for code in codes}
REQUIRED = ("id", "formId", "answer", "es", "pl")
REGISTERS = ("neutral", "colloquial", "formal")
ES_WORDS, PL_WORDS = range(5, 19), range(3, 23)
KEPT = ("id", "verbId", "lemma", "pl", "rank", "pronominal", "category", "person", "formId", "answer", "allowedAnswers", "noCommands")

FENCE = re.compile(r"\s*```[a-zA-Z]*[ \t]*\r?\n(.*?)\r?\n?[ \t]*```\s*", re.DOTALL)
# Capital letters matter here: "todo" is an everyday Spanish word.
PLACEHOLDER = re.compile(r"[_*`\[\]{}<>…]|\.\.\.|\b(?:TODO|TBD)\b")
META = re.compile(
    r"\W*(?:(?:here\s+(?:is|are)|here['’]s|sure)\b"
    r"|(?:example|sentence|translation|spanish|polish|ejemplo|frase|oración|traducción|przykład|zdanie|tłumaczenie|es|pl)\s*\d*\s*:)",
    re.IGNORECASE)
# Everyday words that only look like forms with vos: a baby, a cheer.
NOT_VOSEO = frozenset("bebé bebés olé olés vé dá í".split())
# Words that a reader in Spain would not use, or would use for something else (carro, manejar).
LATIN_AMERICAN = re.compile(
    r"computador(?:a|as|es)?|celular(?:es)?|carros?|jugos?|acá|ahoritas?|chéveres?|plomeros?|meser[oa]s?|duraznos?"
    r"|manej(?!able)\w+|plati(?:c|qu)\w+")
ENGLISH = frozenset("the is are was were with from yesterday tomorrow please and you they this that have has she".split())
# None of them is also a Spanish or an English word.
POLISH = frozenset("""
    ale bardzo był była było były być ci czy dla dziś dzisiaj gdy gdzie ich jak jest jestem jeszcze jutro już kiedy
    kto który która które lub mam mamy mnie moja moje może mój nad nam nami nas nie nim niż od ona oni po pod przed przez przy
    rano są tak tam tego teraz też tutaj twoja twoje tylko tym w wam wszystko za ze zawsze
""".split())
POLISH_SPELLING = re.compile(r"[ąćęłńśźż]|sz|cz|rz|dz")


@dataclass
class Result:
    accepted: list[dict] = field(default_factory=list)
    retry: list[dict] = field(default_factory=list)  # items of the batch with attempt, previousResponse and errors
    notes: list[dict] = field(default_factory=list)  # problems of the file that belong to no item of the batch
    total: int = 0

    def report(self, batch: str) -> dict:
        codes = Counter(error["code"] for item in self.retry for error in item["errors"])
        codes.update(note["code"] for note in self.notes)
        missing = sum(item["errors"][0]["code"] == "MISSING_ITEM" for item in self.retry)
        return {
            "batchId": batch, "total": self.total, "accepted": len(self.accepted),
            "rejected": len(self.retry) - missing, "missing": missing,
            "passRate": round(100 * len(self.accepted) / self.total, 1),
            "codes": dict(sorted(codes.items())),
            "rules": {rule: n for rule, names in RULES.items() if (n := sum(codes[name] for name in names))},
            "notes": self.notes,
        }


def _error(code: str, message: str) -> dict[str, str]:
    assert code in RULE_OF, code
    return {"code": code, "message": message}


def words(text: str) -> list[str]:
    return re.findall(r"[^\W\d_]+", text)


def sentence_key(text: str) -> str:
    """Two sentences are the same when only spaces, punctuation or capital letters differ."""
    return " ".join(re.findall(r"\w+", nfc(text).lower()))


def spans(answer: str, sentence: str) -> list[tuple[int, int]]:
    """Whole words only. Accents, ñ and ü count, capital letters do not."""
    found = re.finditer(rf"(?<!\w){re.escape(answer)}(?!\w)", sentence, re.IGNORECASE)
    return [m.span() for m in found if m[0].lower() == answer.lower()]


@cache
def _voseo(forms: tuple[tuple[str, str], ...], known: frozenset[str]) -> frozenset[str]:
    accent = str.maketrans("aei", "áéí")
    found = {"vos", "sos"}
    for category, answer in forms:
        word = answer.split()[-1]
        if category == "ind.pres" and word.endswith(("áis", "éis")):
            found.add(word[:-2] + "s")  # habláis: hablás
        elif category == "imp.aff" and word.endswith(("ad", "ed", "id")):
            found.add(word[:-2] + word[-2].translate(accent))  # hablad: hablá
        elif category == "imp.aff" and word.endswith(("aos", "eos", "íos")):
            found.add(word[:-2].replace("í", "i") + "te")  # levantaos: levantate
    return frozenset(found - known - NOT_VOSEO)


def voseo(library: Library) -> frozenset[str]:
    """Forms used with vos, unless the same word is also a form from Spain, e.g. estás or salí."""
    forms = tuple((f["category"], a) for f in library.forms.values() if f["person"] == "2pl" for a in f["answers"])
    known = frozenset(word for f in library.forms.values() for a in f["answers"] for word in a.split())
    return _voseo(forms, known)


def _structure(item: dict) -> list[dict]:
    found = [_error("MISSING_FIELD", f"Brakuje pola {key}.") for key in REQUIRED if key not in item]
    found += [_error("UNKNOWN_FIELD", f"Nieznane pole {key!r}.") for key in item if key not in (*REQUIRED, "register")]
    found += [_error("INVALID_FIELD", f"Pole {key} musi być tekstem.") for key in REQUIRED
              if key in item and not isinstance(item[key], str)]
    if "register" in item and item["register"] not in REGISTERS:
        found.append(_error("INVALID_FIELD", f"Pole register może mieć tylko wartości: {', '.join(REGISTERS)}."))
    return found


def _form(wanted: dict, form_id: str, answer: str, library: Library) -> list[dict]:
    found = []
    if form_id != wanted["formId"]:
        found.append(_error("FORM_ID_MISMATCH", f"formId musi być {wanted['formId']}."))
    form = library.forms.get(wanted["formId"])
    # The library decides, because the batch may be older than the packs.
    allowed = [nfc(a) for a in wanted["allowedAnswers"] if form is None or a in form["answers"]]
    if answer not in allowed:
        found.append(_error("ANSWER_NOT_ALLOWED", f"answer musi być jednym z: {' / '.join(allowed)}."))
    cell = (wanted["verbId"], wanted["category"], wanted["person"])
    if cell in library.gaps:
        found.append(_error("FORM_NOT_APPLICABLE", f"Formy {wanted['formId']} nie uczymy: jest oznaczona „nie dotyczy”."))
    elif form is None or (form["verbId"], form["category"], form["person"]) != cell:
        found.append(_error("FORM_NOT_ACTIVE", f"Formy {wanted['formId']} nie ma w zatwierdzonych paczkach."))
    if wanted["category"] == "imp.aff" and library.verbs.get(wanted["verbId"], wanted)["lemma"] in SILENT:
        found.append(_error("NO_COMMANDS_VERB", f"Czasownik {wanted['lemma']} nie ma kart z rozkazem."))
    return found


def _characters(name: str, text: str) -> list[dict]:
    found = []
    if any(ord(c) > 0xFFFF or 0xD800 <= ord(c) <= 0xDFFF for c in text):
        found.append(_error("NON_BMP_CHARACTER", f"{name}: usuń emoji i inne znaki spoza podstawowego zakresu Unicode."))
    hidden = sorted({c for c in text if c != " " and unicodedata.category(c) in ("Cc", "Cf", "Zl", "Zp", "Zs", "Cn", "Co", "Mn")
                     and ord(c) <= 0xFFFF})
    if hidden:
        found.append(_error("HIDDEN_CHARACTER", f"{name}: niedozwolone znaki {', '.join(f'U+{ord(c):04X}' for c in hidden)}."))
    return found


def _balanced(text: str, opening: str, closing: str) -> bool:
    opened = 0
    for c in text:
        opened += (c == opening) - (c == closing)
        if opened not in (0, 1):
            return False
    return opened == 0


def _spelling(es: str, pl: str) -> list[dict]:
    found = []
    for code, name, text, size in (("ES_WORD_COUNT", "es", es, ES_WORDS), ("PL_WORD_COUNT", "pl", pl, PL_WORDS)):
        if (n := len(words(text))) not in size and text.strip():
            found.append(_error(code, f"{name} ma słów: {n}. Dozwolone: od {size[0]} do {size[-1]}."))
    for name, text in (("es", es), ("pl", pl)):
        if match := PLACEHOLDER.search(text):
            found.append(_error("PLACEHOLDER_OR_MARKUP", f"{name}: niedozwolone „{match[0]}”. Podaj pełne zdanie, bez znaczników i wielokropka."))
        if META.match(text):
            found.append(_error("META_PREFIX", f"{name}: podaj samo zdanie, bez zapowiedzi na początku."))
        if text.strip() and (text != text.strip() or "  " in text):
            found.append(_error("BAD_SPACING", f"{name}: zbędne spacje."))
    if not es.lstrip("¡¿«\"")[:1].isupper():
        found.append(_error("BAD_START", "es musi zaczynać się wielką literą, najwyżej po ¡, ¿, « lub \"."))
    if not es.endswith((".", "!", "?")):
        found.append(_error("BAD_END", "es musi kończyć się znakiem ., ! lub ?."))
    if not (_balanced(es, "¿", "?") and _balanced(es, "¡", "!")):
        found.append(_error("UNBALANCED_MARKS", "es: każde ¿ musi mieć swoje ?, a każde ¡ swoje !."))
    return found


def _pronouns(wanted: dict, answer: str, es: str, span: tuple[int, int] | None) -> list[dict]:
    category = wanted["category"]
    if category == "nf.part":
        return []  # levantado has no pronoun of its own
    # Levantándose stands without a person. In a periphrasis the pronoun has two right places: me voy a levantar, voy a levantarme.
    pronoun = "se" if category == "nf.ger" else PRONOUN[wanted["person"]]
    command = category in ("imp.aff", "nf.ger") or category.startswith("peri.") and not answer.startswith(f"{pronoun} ")
    start = f"no {pronoun} " if category == "imp.neg" else f"{pronoun} "
    if not (answer.endswith(pronoun) if command else answer.startswith(start)):
        return [_error("PRONOUN_MISSING", f"Forma czasownika zwrotnego musi mieć zaimek {pronoun}.")]
    if span is None:
        return []
    before = re.search(r"(?<!\w)(?:me|te|se|nos|os) +$", es[:span[0]], re.IGNORECASE)
    # After other forms the pronoun may belong to the next verb: cuando te levantas te duchas.
    after = command and re.match(rf" +{pronoun}(?!\w)", es[span[1]:], re.IGNORECASE)
    return [_error("DOUBLE_PRONOUN", f"Zaimek jest już w formie „{answer}”. Usuń drugi zaimek obok niej.")] if before or after else []


def _spain(wanted: dict, es: str, span: tuple[int, int] | None, library: Library) -> list[dict]:
    # The form itself comes from the library, so it is never foreign.
    rest = es if span is None else f"{es[:span[0]]} {es[span[1]:]}"
    tokens = [word.lower() for word in words(rest)]
    found = []
    if forms := sorted(set(tokens) & voseo(library)):
        found.append(_error("VOSEO", f"es: {', '.join(forms)} to voseo. Użyj tú albo vosotros."))
    if wanted["person"] == "2pl" and "ustedes" in tokens:
        found.append(_error("USTEDES_WITH_2PL", "Ta forma łączy się z vosotros, nie z ustedes."))
    if foreign := sorted({word for word in tokens if LATIN_AMERICAN.fullmatch(word)}):
        found.append(_error("NON_ES_ES_LEXEME", f"es: {', '.join(foreign)} to słownictwo spoza Hiszpanii."))
    return found


def _polish(es: str, pl: str) -> list[dict]:
    if not pl.strip():
        return [_error("PL_EMPTY", "pl jest puste.")]
    if sentence_key(es) == sentence_key(pl):
        return [_error("PL_SAME_AS_ES", "pl powtarza zdanie hiszpańskie. Podaj polski przekład.")]
    tokens = {word.lower() for word in words(pl)}
    if len(english := sorted(tokens & ENGLISH)) > 1:
        return [_error("PL_LOOKS_ENGLISH", f"pl wygląda na angielski ({', '.join(english)}). Podaj polski przekład.")]
    if len(words(es)) > 4 and not tokens & POLISH and not POLISH_SPELLING.search(pl.lower()):
        return [_error("PL_NOT_POLISH", "pl nie wygląda na polskie zdanie.")]
    return []


def check_item(wanted: dict, given: dict, library: Library) -> tuple[dict | None, list[dict]]:
    """The accepted record, or None and every reason to reject it. Repeated sentences are not its business."""
    if found := _structure(given):
        return None, found
    answer, es, pl = (nfc(given[key]) for key in ("answer", "es", "pl"))
    found = _form(wanted, given["formId"], answer, library)
    found += _characters("es", es) + _characters("pl", pl)
    # Looks for the form from the batch even when the model wrote another answer, so that one attempt shows all errors.
    target = answer if answer in map(nfc, wanted["allowedAnswers"]) else nfc(wanted["answer"])
    places = spans(target, es)
    if not places:
        found.append(_error("FORM_NOT_FOUND", f"es musi zawierać dokładnie „{target}” jako osobne słowa, z tymi samymi akcentami."))
    elif len(places) > 1:
        found.append(_error("AMBIGUOUS_MULTIPLE_MATCHES", f"„{target}” występuje w es {len(places)} razy. Napisz zdanie, w którym jest raz."))
    span = places[0] if len(places) == 1 else None
    found += _spelling(es, pl)
    if wanted["pronominal"]:
        found += _pronouns(wanted, target, es, span)
    found += _spain(wanted, es, span, library) + _polish(es, pl)
    if found:
        return None, found
    record = {"id": wanted["id"], "verbId": wanted["verbId"], "formId": wanted["formId"], "answer": answer, "es": es, "pl": pl,
              "targetStart": span[0], "targetEnd": span[1]}
    return record | ({"register": given["register"]} if "register" in given else {}), []


def _parse(data: bytes, strip_fences: bool) -> tuple[object, dict | None]:
    text = data.decode("utf-8", "replace")
    if fenced := FENCE.fullmatch(text):
        if not strip_fences:
            return None, _error("RAW_MARKDOWN_FENCE", "Odpowiedź jest w bloku ```. Podaj sam JSON albo użyj --strip-fences.")
    try:
        return parse_json(FENCE.fullmatch(data.decode("utf-8"))[1].encode("utf-8") if fenced else data), None
    except ValueError as error:
        if "```" in text and not fenced:
            return None, _error("RAW_MARKDOWN_FENCE", "Odpowiedź ma znaczniki ``` i tekst poza nimi. Podaj sam JSON.")
        return None, _error("INVALID_JSON", f"Odpowiedź nie jest poprawnym JSON-em w UTF-8: {error}")


def validate(batch: dict, response: bytes, library: Library, seen: dict[str, str] | None = None,
             strip_fences: bool = False) -> Result:
    """[seen] maps the key of an accepted sentence to its ID."""
    wanted = {item["id"]: item for item in batch["items"]}
    result = Result(total=len(wanted))
    earlier = dict(seen or {})

    def again(item: dict, errors: list[dict], previous=None) -> None:
        plain = {k: v for k, v in item.items() if k not in ("attempt", "previousResponse", "errors")}
        result.retry.append(plain | {"attempt": item.get("attempt", 1) + 1, "previousResponse": previous, "errors": errors})

    answered, broken = _parse(response, strip_fences)
    if broken is None:
        items = answered.get("items") if isinstance(answered, dict) else answered
        if not isinstance(items, list):
            broken = _error("INVALID_STRUCTURE", 'Odpowiedź musi być obiektem {"batchId": ..., "items": [...]} albo samą listą.')
    if broken is not None:
        for item in wanted.values():
            again(item, [broken])
        return result
    if isinstance(answered, dict):
        # Every item has its own ID, so a slip here spoils no sentence.
        if answered.get("batchId") != batch["batchId"]:
            result.notes.append(_error("BATCH_ID_MISMATCH", f"Odpowiedź ma batchId {answered.get('batchId')!r}, a nie {batch['batchId']}."))
        for key in answered.keys() - {"batchId", "items"}:
            result.notes.append(_error("UNKNOWN_FIELD", f"Nieznane pole odpowiedzi {key!r}."))
        result.notes.sort(key=lambda note: (note["code"], note["message"]))
    given: dict[str, list[dict]] = {}
    for place, item in enumerate(items, 1):
        name = item.get("id") if isinstance(item, dict) else None
        if not isinstance(name, str):
            result.notes.append(_error("INVALID_STRUCTURE", f"Element {place} nie jest obiektem z polem id."))
        elif name not in wanted:
            result.notes.append(_error("UNKNOWN_ID", f"Element {place}: ID {name!r} nie należy do tego batcha."))
        else:
            given.setdefault(name, []).append(item)
    for name, item in wanted.items():
        answers = given.get(name, [])
        if not answers:
            again(item, [_error("MISSING_ITEM", "Brakuje tego elementu w odpowiedzi.")])
            continue
        if len(answers) > 1:
            again(item, [_error("DUPLICATE_ID", f"ID występuje w odpowiedzi {len(answers)} razy. Podaj je raz.")], answers[0])
            continue
        record, errors = check_item(item, answers[0], library)
        if isinstance(sentence := answers[0].get("es"), str) and (key := sentence_key(sentence)):
            if (copy := earlier.get(key)) not in (None, name):
                record = None
                errors = errors + [_error("DUPLICATE_SENTENCE", f"To samo zdanie ma już {copy}. Napisz inne.")]
            elif record is not None:
                earlier[key] = name
        if record is None:
            again(item, errors, answers[0])
        else:
            result.accepted.append(record)
    return result


def read_batch(path: Path) -> dict:
    """A batch or a retry file."""
    batch = read_json(path)
    items = batch.get("items") if isinstance(batch, dict) else None
    if not isinstance(items, list) or not items or not isinstance(batch.get("batchId"), str):
        raise InputError(f"{path} nie jest plikiem batcha")
    for item in items:
        if not (isinstance(item, dict) and all(key in item for key in KEPT)
                and (item["person"] in PRONOUN or item["person"] == "none" and item["category"] in ("nf.ger", "nf.part"))
                and all(isinstance(item[key], str) for key in ("id", "verbId", "lemma", "category", "formId", "answer"))
                and isinstance(item["allowedAnswers"], list) and item["answer"] in item["allowedAnswers"]
                and all(isinstance(a, str) for a in item["allowedAnswers"]) and type(item.get("attempt", 1)) is int):
            raise InputError(f"{path}: uszkodzony element {item.get('id') if isinstance(item, dict) else item!r}")
    if len({item["id"] for item in items}) != len(items):
        raise InputError(f"{path}: powtórzone ID")
    return batch


def validate_files(batch_path: Path, response_path: Path, accepted_out: Path, retry_out: Path, seen_folder: Path | None = None,
                   report_out: Path | None = None, strip_fences: bool = False, force: bool = False) -> list[str]:
    """Writes accepted sentences and the retry file, and returns a summary."""
    paths = [p.resolve() for p in (batch_path, response_path, accepted_out, retry_out, report_out) if p is not None]
    if len(set(paths)) != len(paths):
        raise InputError("Pliki wejściowe i wyjściowe muszą być różne")
    batch = read_batch(batch_path)
    try:
        response = response_path.read_bytes()
    except OSError as error:
        raise InputError(f"Nie da się otworzyć pliku {response_path}: {error.strerror}") from None
    if accepted_out.exists() and not force:
        raise InputError(f"{accepted_out} już istnieje. Podaj inną nazwę albo --force, żeby go zastąpić.")
    lines, seen = [], {}
    if seen_folder is not None:
        if not seen_folder.is_dir():
            lines.append(f"Nie ma jeszcze folderu {seen_folder}, więc powtórki sprawdzono tylko w tym batchu.")
        seen = {sentence_key(item["es"]): item["id"] for _, _, item in saved_items(seen_folder, skip=accepted_out)}
    result = validate(batch, response, everything(), seen, strip_fences)
    head = {key: value for key, value in batch.items() if key != "items"}
    for path, items in ((accepted_out, result.accepted), (retry_out, result.retry)):
        if items:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(listing(head, items))
        else:
            path.unlink(missing_ok=True)  # an older result of the same batch would mislead
    report = result.report(batch["batchId"])
    if report_out is not None:
        report_out.parent.mkdir(parents=True, exist_ok=True)
        report_out.write_bytes(encoded(json.dumps(report, ensure_ascii=False, indent=1) + "\n"))
    lines.append(f"{batch['batchId']}: przyjęte {report['accepted']} z {report['total']} ({report['passRate']}%), "
                 f"odrzucone {report['rejected']}, brakujące {report['missing']}.")
    lines += [f"  {code} ({RULE_OF[code]}): {n}" for code, n in report["codes"].items()]
    lines += [f"  Uwaga: {note['message']}" for note in result.notes]
    lines.append(f"Przyjęte: {accepted_out}" if result.accepted else "Nie ma przyjętych zdań, więc pliku z nimi nie zapisano.")
    lines.append(f"Do poprawy: {retry_out}" if result.retry else "Wszystko przyjęte, kolejki poprawek nie ma.")
    return lines
