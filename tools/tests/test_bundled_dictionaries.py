import importlib.util
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "check-bundled-dictionaries.py"
SPEC = importlib.util.spec_from_file_location("check_bundled_dictionaries", SCRIPT)
CHECKER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CHECKER)


class BundledDictionaryChecks(unittest.TestCase):
    def test_repository_dictionaries_pass(self):
        self.assertEqual([], [p for name in ("empty.dict", "main_en.dict", "main_ru.dict", "main.dict")
                             for p in CHECKER.check(CHECKER.RAW / name)])

    def test_rejects_bad_magic(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "bad.dict"
            path.write_bytes(b"nope\x00\xca")
            self.assertIn("invalid or truncated", CHECKER.check(path)[0])

    def test_rejects_unrepresentable_delight3_constant(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "delight3.dict"
            # The on-disk header stores the format version in an unsigned 16-bit field.
            path.write_bytes(CHECKER.MAGIC + b"\xff\xff")
            self.assertIn("unsupported static format version", CHECKER.check(path)[0])

    def test_rejects_unknown_version(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "unknown.dict"
            path.write_bytes(CHECKER.MAGIC + b"\x00\x01")
            self.assertIn("unsupported static format version", CHECKER.check(path)[0])


if __name__ == "__main__":
    unittest.main()
