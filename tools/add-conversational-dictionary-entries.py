#!/usr/bin/env python3
"""Apply reviewed conversational words and continuation probabilities to a combined list."""
import argparse
import gzip
import json
from pathlib import Path
import re

WORD = re.compile(r"\s*word=(.*?),f=(\d+)(?:,.*)?\s*")
BIGRAM = re.compile(r"\s*bigram=(.*),f=(\d+)\s*")


def update(lines, additions):
    header = []
    groups = {}
    group = header
    for line in lines:
        match = WORD.fullmatch(line)
        if match:
            word, _ = match.groups()
            if word in groups:
                raise ValueError(f"Duplicate word: {word}")
            groups[word] = group = []
        group.append(line)

    for word, probability in additions["words"].items():
        if word not in groups:
            groups[word] = [f" word={word},f={probability}\n"]

    for source, targets in additions["bigrams"].items():
        if source not in groups:
            raise ValueError(f"Missing source word: {source}")
        group = groups[source]
        for target, probability in targets.items():
            if target not in groups:
                raise ValueError(f"Missing target word: {target}")
            if not 0 <= probability <= 255:
                raise ValueError(f"Invalid probability for {source} {target}: {probability}")
            existing = [(index, int(match[2])) for index, line in enumerate(group)
                        if (match := BIGRAM.fullmatch(line)) and match[1] == target]
            if not existing:
                group.append(f"  bigram={target},f={probability}\n")
                continue
            index, current = existing[0]
            probability = max(probability, current, *(value for _, value in existing))
            group[index] = f"  bigram={target},f={probability}\n"
            for duplicate, _ in reversed(existing[1:]):
                del group[duplicate]

    return header + [line for group in groups.values() for line in group]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("language", choices=("ru", "en"))
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    additions = json.loads((root / "dictionaries/conversational-additions.json").read_text(encoding="utf-8"))
    opener = gzip.open if args.source.suffix == ".gz" else open
    with opener(args.source, "rt", encoding="utf-8", newline="") as source:
        result = "".join(update(source, additions[args.language])).encode("utf-8")
    args.output.write_bytes(gzip.compress(result, mtime=0) if args.output.suffix == ".gz" else result)


if __name__ == "__main__":
    main()
