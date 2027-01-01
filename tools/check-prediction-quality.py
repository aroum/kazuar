#!/usr/bin/env python3
"""Measure top-one and top-three hits and potential taps saved on static predictions."""
import argparse
from collections import defaultdict
from pathlib import Path
import subprocess


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("probe", type=Path)
    parser.add_argument("dictionary_dir", type=Path, help="Directory with main_ru.dict and main_en.dict")
    args = parser.parse_args()
    fixture = Path(__file__).resolve().parents[1] / "dictionaries/prediction-smoke.tsv"
    totals = defaultdict(lambda: [0, 0, 0, 0])
    for row in fixture.read_text(encoding="utf-8").splitlines():
        locale, previous, expected = row.split("\t")
        path = args.dictionary_dir / f"main_{locale}.dict"
        result = subprocess.run([args.probe.resolve(), path, previous, "--predictions"],
                                encoding="utf-8", capture_output=True, check=True)
        candidates = result.stdout.splitlines()
        total = totals[locale]
        total[0] += 1
        total[1] += candidates[:1] == [expected]
        in_top_three = expected in candidates[:3]
        total[2] += in_top_three
        # One suggestion tap replaces typing the continuation. Exclude spaces and punctuation.
        if in_top_three:
            total[3] += max(0, sum(map(str.isalpha, expected)) - 1)
        print(f"{locale}\t{previous}\t{expected}\t{', '.join(candidates)}")
    for locale, (count, first, top_three, taps_saved) in sorted(totals.items()):
        print(f"{locale}: top 1 = {first}/{count}, top 3 = {top_three}/{count}, "
              f"potential taps saved = {taps_saved}")


if __name__ == "__main__":
    main()
