import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location(
    "summarize_performance",
    Path(__file__).resolve().parents[1] / "summarize-performance.py",
)
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class SummarizePerformanceTests(unittest.TestCase):
    def _write_report(self, root: Path, names: list[str], trace_count: int, suggestion_count: int = 14) -> None:
        benchmarks = [
            {
                "className": "PerformanceBenchmark",
                "name": name,
                "repeatIterations": 1,
                "metrics": {
                    "frameDurationCpuMs": {"P50": 4.2, "P95": 8.5, "P99": 12.1},
                    **({
                        "Kazuar.suggestionsCount": {"minimum": suggestion_count},
                        "Kazuar.suggestionsSumMs": {"minimum": 2.5},
                    } if name in MODULE.TYPING_SCENARIOS else {}),
                },
            }
            for name in names
        ]
        (root / "sample-benchmarkData.json").write_text(json.dumps({"benchmarks": benchmarks}))
        for index in range(trace_count):
            (root / f"trace-{index}.perfetto-trace").write_bytes(b"trace")

    def test_accepts_complete_english_and_russian_scenarios(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            names = sorted(MODULE.SCENARIOS)
            self._write_report(root, names, len(names))
            self.assertTrue(MODULE.summarize(root, root / "out"))

    def test_fails_when_russian_scenario_is_missing(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            names = sorted(MODULE.SCENARIOS - {"keyboardTypingRussian"})
            self._write_report(root, names, len(names))
            self.assertFalse(MODULE.summarize(root, root / "out"))

    def test_fails_when_suggestion_trace_is_empty(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            names = sorted(MODULE.SCENARIOS)
            self._write_report(root, names, len(names), suggestion_count=0)
            self.assertFalse(MODULE.summarize(root, root / "out"))
            self.assertIn("Missing or empty suggestion trace", (root / "out/summary.md").read_text())


if __name__ == "__main__":
    unittest.main()
