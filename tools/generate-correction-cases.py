#!/usr/bin/env python3
"""Generate reproducible Russian and English correction cases from bundled wordlists."""
import argparse
import gzip
import hashlib
from pathlib import Path
import re

ROWS = {
    "en": ("qwertyuiop", "asdfghjkl", "zxcvbnm"),
    "ru": ("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю"),
}
WORD = re.compile(r"\s*word=([^,]+),f=(\d+)(?:,.*)?\s*")


def variants(word, rows):
    for i, letter in enumerate(word):
        yield word[:i] + word[i + 1:]
        if i + 1 < len(word) and letter != word[i + 1]:
            yield word[:i] + word[i + 1] + letter + word[i + 2:]
        for row in rows:
            index = row.find(letter)
            if index != -1:
                for neighbor in row[max(index - 1, 0):index] + row[index + 1:index + 2]:
                    yield word[:i] + neighbor + word[i + 1:]


def cases(words, language, count):
    known = {word.casefold() for word in words}
    eligible = (word for word, frequency in words.items() if frequency >= 55
                and 5 <= len(word) <= 12 and all(c in "".join(ROWS[language]) for c in word))
    ordered = sorted(eligible, key=lambda word: hashlib.sha256(word.encode()).digest())
    used = set()
    for word in ordered:
        candidates = {candidate for candidate in variants(word, ROWS[language])
                      if candidate not in known and candidate not in used}
        typo = min(candidates, key=lambda candidate: hashlib.sha256(
            (word + ":" + candidate).encode()).digest(), default=None)
        if typo is None:
            continue
        used.add(typo)
        # Keep a word and its typo together in one split.
        split = "holdout" if hashlib.sha256(("split:" + word).encode()).digest()[0] < 64 else "tune"
        yield split, language, word, word
        yield split, language, typo, word
        if len(used) == count:
            return
    raise ValueError(f"Only {len(used)} unique dictionary-negative variants for {language}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--words-per-language", type=int, default=1250)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    if args.words_per_language < 1:
        parser.error("--words-per-language must be positive")
    root = Path(__file__).resolve().parents[1]
    lines = ["split\tlanguage\tinput\texpected"]
    for language in ROWS:
        with gzip.open(root / "dictionaries" / f"{language}_wordlist.combined.gz",
                       "rt", encoding="utf-8") as source:
            words = {}
            for line in source:
                if match := WORD.fullmatch(line):
                    word, frequency = match.groups()
                    words[word] = 0 if "possibly_offensive=true" in line or "not_a_word=true" in line else int(frequency)
        for row in cases(words, language, args.words_per_language):
            lines.append("\t".join(row))
    report = "\n".join(lines) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(report, encoding="utf-8")
    else:
        print(report, end="")


if __name__ == "__main__":
    main()
