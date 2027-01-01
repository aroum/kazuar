#!/usr/bin/env python3
"""Keep one entry per source/target pair in a combined dictionary wordlist."""
import argparse
import gzip
from pathlib import Path
import re

BIGRAM = re.compile(r"\s*bigram=(.*),f=(\d+)\s*")


def deduplicate(lines):
    """Preserve the first position of each pair and keep its highest encoded frequency."""
    pending = []
    positions = {}
    removed = 0
    for line in lines:
        if line.lstrip().startswith("word="):
            positions.clear()
        match = BIGRAM.fullmatch(line)
        if match is None:
            pending.append(line)
            continue
        target, raw_frequency = match.groups()
        frequency = int(raw_frequency)
        if target not in positions:
            positions[target] = (len(pending), frequency)
            pending.append(line)
            continue
        removed += 1
        index, previous = positions[target]
        if frequency > previous:
            positions[target] = (index, frequency)
            pending[index] = line
    return pending, removed


def read_lines(path):
    opener = gzip.open if path.suffix == ".gz" else open
    with opener(path, "rt", encoding="utf-8", newline="") as source:
        return deduplicate(source)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("--output", type=Path, help="Write a normalized .combined or .combined.gz")
    args = parser.parse_args()
    lines, removed = read_lines(args.source)
    if args.output:
        content = "".join(lines).encode("utf-8")
        if args.output.suffix == ".gz":
            content = gzip.compress(content, mtime=0)
        args.output.write_bytes(content)
    print(f"Duplicate bigram entries: {removed}")


if __name__ == "__main__":
    main()
