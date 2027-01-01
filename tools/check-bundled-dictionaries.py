#!/usr/bin/env python3
"""Check that packaged dictionaries exist and use a supported binary format."""
from pathlib import Path
import struct
import sys

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / "app/src/main/res/raw"
MAGIC = bytes.fromhex("9bc13afe")
SUPPORTED_STATIC_VERSIONS = {202, 86736212}


def check(path: Path) -> list[str]:
    problems: list[str] = []
    if not path.is_file():
        return [f"missing bundled dictionary: {path.relative_to(ROOT)}"]
    data = path.read_bytes()
    if path.name in {"main.dict", "empty.dict"}:
        # These tiny legacy resources are special placeholders, not static dictionaries.
        return []
    if len(data) < 6 or data[:4] != MAGIC:
        return [f"{path.name}: invalid or truncated dictionary header"]
    version = struct.unpack_from(">H", data, 4)[0]
    if version not in SUPPORTED_STATIC_VERSIONS:
        problems.append(f"{path.name}: unsupported static format version {version}")
    return problems


def main() -> int:
    names = ("empty.dict", "main_en.dict", "main_ru.dict", "main.dict")
    problems = [problem for name in names for problem in check(RAW / name)]
    if problems:
        print("\n".join(problems), file=sys.stderr)
        return 1
    print(f"Checked {len(names)} bundled dictionary resources.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
