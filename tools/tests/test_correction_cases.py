import importlib.util
from pathlib import Path
import subprocess
import sys
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "generate-correction-cases.py"
SPEC = importlib.util.spec_from_file_location("correction_cases", SCRIPT)
CASES = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(CASES)


class CorrectionCasesTest(unittest.TestCase):
    def test_default_cases_are_reproducible_and_split_by_target_word(self):
        cmd = [sys.executable, str(SCRIPT)]
        output = subprocess.check_output(cmd, text=True)
        self.assertEqual(output, subprocess.check_output(cmd, text=True))
        rows = [line.split("\t") for line in output.splitlines()[1:]]
        self.assertEqual(5000, len(rows))
        for first, second in zip(rows[::2], rows[1::2]):
            self.assertEqual(first[:2], second[:2])
            self.assertEqual(first[2], first[3])
            self.assertNotEqual(second[2], second[3])
            self.assertEqual(first[3], second[3])
        self.assertEqual(2500, len({(row[1], row[2]) for row in rows[1::2]}))
