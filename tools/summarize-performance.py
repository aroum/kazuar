#!/usr/bin/env python3
"""Validate Macrobenchmark output and publish a compact GitHub Actions summary."""

import json
import math
import os
from pathlib import Path
import sys

SCENARIOS = {"coldStartup", "keyboardShow", "keyboardTyping", "keyboardTypingWithHistory",
             "keyboardTypingRussian", "keyboardDeletion"}

TYPING_SCENARIOS = {"keyboardTyping", "keyboardTypingRussian", "keyboardTypingWithHistory"}


def has_suggestion_measurements(item: dict) -> bool:
    metrics = item.get("metrics", {})
    for metric in ("Kazuar.suggestionsCount", "Kazuar.suggestionsSumMs"):
        minimum = metrics.get(metric, {}).get("minimum")
        if type(minimum) not in (int, float) or not math.isfinite(minimum) or minimum <= 0:
            return False
    return True


def summarize(source: Path, destination: Path) -> bool:
    destination.mkdir(parents=True, exist_ok=True)
    lines = [
        "# Kazuar performance measurements", "",
        f"Commit: `{os.environ.get('GITHUB_SHA', 'local')}`", "",
        "API 36 emulator · x86_64 · non-debuggable benchmark build · full AOT compilation.",
        "Emulator timings include host noise and are not phone performance guarantees.",
        "No millisecond thresholds are enforced. Missing scenarios/metrics/traces and failed workloads fail the run.",
        "",
    ]
    scenarios = set()
    seen = set()
    valid = True
    expected_traces = 0
    for path in sorted(source.rglob("*-benchmarkData.json")):
        report = json.loads(path.read_text())
        for item in report.get("benchmarks", []):
            key = (item.get("className"), item.get("name"))
            if key in seen:
                continue
            seen.add(key)
            name = item["name"]
            scenario = next((s for s in SCENARIOS if name == s or name.endswith("_" + s)), None)
            if scenario:
                scenarios.add(scenario)
            repeats = item.get("repeatIterations", 0)
            valid &= isinstance(repeats, int) and 1 <= repeats <= 30
            if isinstance(repeats, int):
                expected_traces += repeats
            lines += [f"## {name}", "", f"Iterations: {item.get('repeatIterations', '?')}", ""]
            measurements = 0
            for group in ("metrics", "sampledMetrics"):
                for metric, values in sorted(item.get(group, {}).items()):
                    stats = []
                    for field in ("minimum", "median", "maximum", "P50", "P90", "P95", "P99"):
                        value = values.get(field)
                        if isinstance(value, (int, float)):
                            valid &= math.isfinite(value)
                            stats.append(f"{field}: {value:.3f}")
                    if stats:
                        measurements += 1
                        lines.append(f"- **{metric}** — " + "; ".join(stats))
            if scenario in TYPING_SCENARIOS and not has_suggestion_measurements(item):
                lines.append("Missing or empty suggestion trace measurements.")
                valid = False
            valid &= measurements > 0
            lines.append("")
    missing = SCENARIOS - scenarios
    traces = list(source.rglob("*.perfetto-trace"))
    if missing:
        lines += ["Missing scenarios: " + ", ".join(sorted(missing)), ""]
    lines += [f"Perfetto traces: {len(traces)} (expected at least {expected_traces})", "",
              "Download the performance artifact and open a `.perfetto-trace` at https://ui.perfetto.dev/ or in Android Studio.",
              "`Kazuar.keyInput` measures synchronous key dispatch and state updates. Suggestions may continue asynchronously.",
              "`Kazuar.suggestions` measures suggestion processing duration and excludes scheduling delay.",
              "`Kazuar.createInputView` measures input-view creation when it occurs. Showing a cached keyboard need not create a new view.",
              "Frame metrics measure rendered frames. UI automation and waits are included in scenario durations.",
              "Memory/gfxinfo snapshots describe prepared live IME processes before measurements, not peak memory or leaks."]
    text = "\n".join(lines) + "\n"
    (destination / "summary.md").write_text(text)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a") as stream:
            stream.write(text)
    print(text)
    return valid and not missing and len(traces) >= expected_traces


if __name__ == "__main__":
    sys.exit(0 if summarize(Path(sys.argv[1]), Path(sys.argv[2])) else 1)
