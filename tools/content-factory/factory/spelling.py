"""Spanish stress and accent marks, as far as verb forms with attached pronouns need them."""

import unicodedata

PLAIN = str.maketrans("áéíóú", "aeiou")
ACCENTED = str.maketrans("aeiou", "áéíóú")
STRONG = "aeoáéó"


def nfc(text: str) -> str:
    return unicodedata.normalize("NFC", text)


def nuclei(word: str) -> list[list[int]]:
    """Vowel positions grouped by syllable."""
    groups: list[list[int]] = []
    for i, ch in enumerate(word):
        vowel = ch in "aeiouáéíóúü" or (ch == "y" and i == len(word) - 1)
        silent_u = ch == "u" and i > 0 and word[i - 1] in "gq" and word[i + 1 : i + 2] in tuple("eiéí")
        if not vowel or silent_u:
            continue
        previous = groups[-1][-1] if groups else -2
        joined = previous == i - 1 and not (
            (ch in STRONG and word[previous] in STRONG) or ch in "íú" or word[previous] in "íú"
        )
        if joined:
            groups[-1].append(i)
        else:
            groups.append([i])
    return groups


def _head(word: str, group: list[int]) -> int:
    """The vowel of a syllable that carries the accent mark."""
    return next((i for i in group if word[i] in STRONG), group[-1])


def stressed_vowel(word: str) -> int:
    for i, ch in enumerate(word):
        if ch in "áéíóú":
            return i
    groups = nuclei(word)
    last = len(groups) == 1 or word[-1] not in "aeiouns"
    return _head(word, groups[-1 if last else -2])


def attach(form: str, pronoun: str) -> str:
    """Attach a pronoun and keep the stress of the verb on the same vowel."""
    at = stressed_vowel(form)
    keeps_hiatus = form[at] in "íú" and any(
        0 <= j < len(form) and form[j] in "aeo" for j in (at - 1, at + 1)
    )
    word = form.translate(PLAIN) + pronoun
    # vestid + os: the dropped -d leaves a stressed i next to o.
    keeps_hiatus = keeps_hiatus or (word[at] in "iu" and word[at + 1 : at + 2] in tuple("aeo"))
    marked = word[:at] + word[at].translate(ACCENTED) + word[at + 1 :]
    groups = nuclei(marked)
    index = next(n for n, group in enumerate(groups) if at in group)
    from_end = len(groups) - 1 - index
    ends_open = word[-1] in "aeiouns"
    needs_mark = from_end >= 2 or (from_end == 1 and not ends_open) or (
        from_end == 0 and ends_open and len(groups) > 1
    )
    return marked if needs_mark or keeps_hiatus else word
