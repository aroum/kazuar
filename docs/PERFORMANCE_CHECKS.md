# Performance measurements

Run **Performance measurements** in GitHub Actions and choose 1–30 iterations.
The workflow also runs on the development branch `fix/performance-profiling`.
The default is ten iterations on a disposable Android 16/API 36 x86_64 emulator
with 4 GiB RAM, disabled system animations and full AOT compilation.

The opt-in `-PperformanceBenchmarks=true` enables a non-debuggable, profileable
build and the separate Macrobenchmark module. The measured package is
`io.github.aroum.kazuar.inputmethod.latin.benchmark`. Its editor activity exists
only in that variant. The harness requires the disposable-emulator flag and
selects and checks the IME before measuring. The profiling variant disables the
system broadcast receiver because Macrobenchmark force-stops the IME between
measurements, causing Android to select a fallback keyboard. The workflow installs and selects
Kazuar in the disposable emulator, pins its declared en_US subtype and requires a
loaded main dictionary, enabled suggestions/personalization, and a responsive
InputConnection before measuring. A benchmark-only IME subclass and shell-only
status provider expose these checks. The editor runs in a separate process, as a
normal client application does.

## Scenarios

- `coldStartup` opens settings after a process-cold start and measures startup
  and frames. Filesystem caches remain warm.
- `keyboardShow` shows a previously prepared keyboard in the benchmark editor.
  Dictionary loading and initial input-view creation occur during setup.
- `keyboardTyping` taps the actual English keyboard to enter `test test test`
  and checks the resulting text and active `en_US` dictionary status.
- `keyboardTypingWithHistory` warms up personalized history by typing
  `test test test ` during setup, then measures typing `test test test` again
  with active `en_US` dictionary status.
- `keyboardTypingRussian` pins the Russian (`ru`) subtype, taps the Russian
  keyboard to enter `как дела`, and checks the resulting text and active `ru`
  dictionary status.
- `keyboardDeletion` deletes `testing` from `one testing` through the actual
  Delete key and checks that `one ` remains.

Input scenarios invoke ACTION_CLICK on the keyboard accessibility nodes.
Kazuar translates these actions into touch events in its keyboard view.
They require the default English keyboard on the fresh English emulator.
UI Automator operations and waits contribute to scenario durations.
This suite measures fixed workloads and does not replace correction regression
tests or cover all languages, gesture typing and clipboard workloads.

## Reports

The run summary contains measurements. The `performance-api36-<commit>`
artifact contains raw benchmark JSON, per-iteration Perfetto traces, reports,
logs and live memory/frame snapshots taken during scenario setup. On failure it also includes a screenshot
and window hierarchy. Retention is 30 days.

Open traces in https://ui.perfetto.dev/ or Android Studio.
`Kazuar.keyInput` covers synchronous event processing and keyboard-state updates.
Asynchronous suggestions can continue after this section.
`Kazuar.createInputView` measures view construction when it occurs. A cached
keyboard can be shown without another view construction.

Missing scenarios, invalid metrics, missing traces and failed workloads fail the
job. Emulator timings contain host noise. There are no absolute timing gates or
automatic historical comparisons. Compare repeated runs with the same workload,
API and compilation settings. Setup snapshots do not measure peak memory or establish the presence of leaks.
They are collected before each keyboard measurement while the IME is alive,
then pulled from shared emulator storage after the harness uninstalls its APKs.

Reference https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview

## Baseline measurements (`36b455b4`, API 36 x86_64, 5 iterations)

Captured in GitHub Actions run `53110776106` (non-debuggable benchmark build, full AOT, 25 Perfetto traces):

| Scenario | `Kazuar.keyInputSumMs` (median) | `frameDurationCpuMs` P50 / P95 / P99 (ms) | Live IME `TOTAL PSS` (KB) |
| --- | --- | --- | --- |
| `coldStartup` | — (`timeToInitialDisplayMs` median `1386.310`) | `21.339` / `504.945` / `531.991` | — |
| `keyboardShow` | — | `4.810` / `8.470` / `10.688` | — |
| `keyboardTyping` (`en_US`, 14 keys) | `4.930` (min `2.657`, max `17.587`) | `6.827` / `31.056` / `109.927` | `53004–56134` |
| `keyboardTypingRussian` (`ru`, 8 keys) | `13.906` (min `12.572`, max `28.383`) | `5.160` / `14.168` / `74.256` | `53766–56111` |
| `keyboardDeletion` (7 keys) | `13.880` (min `8.717`, max `17.893`) | `4.333` / `17.412` / `55.220` | — |

Bundled dictionary sizes: `main_ru.dict` 3.0 MiB, `main_en.dict` 2.8 MiB. Both `en_US` and `ru` status snapshots confirmed `main_dictionary=1, slow_connection=0, suggestions=1, learning=1`.

## Typing after history warmup

[Run 53112929190](https://github.com/aroum/kazuar/actions/runs/53112929190)
measured commit `b58e632f` on API 36 x86_64 with five iterations per scenario.
The run completed all six scenarios and published 30 Perfetto traces.

| English typing scenario | Frame CPU P50 / P95 / P99, ms | Median synchronous key dispatch sum, ms |
| --- | ---: | ---: |
| Standard setup | 5.513 / 17.975 / 60.685 | 3.469 |
| After three warmup word commits | 4.093 / 11.847 / 13.650 | 3.060 |

Both scenarios dispatch 14 measured keys. The warmup also primes process state,
and the standard setup does not explicitly clear the history. This run therefore
cannot isolate the performance effect of history or measure asynchronous suggestion latency.

Subsequent typing runs also collect `Kazuar.suggestions` for both languages.
This trace starts when suggestion processing begins. It includes dictionary lookup,
ranking and delivery to the callback. It excludes time waiting for the suggestion
worker and time until the suggestion strip is drawn.

## Correction quality

The Android test `CorrectionQualityTest` feeds 5,000 generated cases through
the packaged keyboard layout, dictionary and suggestion engine. Each language
and correction level reports separate counts for correct inputs and synthetic
typos in the tuning and holdout splits. The `correction-quality.txt` artifact
records top-three hits and correct and false replacements. The test uses
key-center coordinates and disables personalized history. It does not model
a particular user's touch patterns.

### Local correction calibration

Both revisions were tested on the same disposable ARM64 API 36 emulator and
the same generated fixture. The baseline is `f7fccab2`, using level 1 of its
existing configuration. The current balanced threshold is 0.040. The holdout
subset exercises substitutions near a key, omissions and transpositions.

| Language | Holdout typos | Top-three hits, baseline / calibrated | Correct replacements, baseline / calibrated | Wrong replacements, baseline / calibrated |
| --- | ---: | ---: | ---: | ---: |
| English | 320 | 306 / 306 | 281 / 283 | 39 / 28 |
| Russian | 308 | 291 / 291 | 265 / 269 | 35 / 20 |

Neither revision replaced any of the 628 correctly typed holdout words.
On this sample, the calibrated setting improves recall and reduces wrong
replacements. Candidate ranking for these isolated typos is unchanged at
top three. The targeted static next-word sample is documented separately
in [Bundled dictionary resources](../tools/BUNDLED_DICTIONARIES.md).

## Calibrated build on API 36 ARM64

Commit `28a7190c` completed six local Macrobenchmark scenarios with full AOT
compilation, five iterations each, and 30 validated Perfetto traces. Each
suggestion measurement is the sum per iteration. The memory range covers
five live IME snapshots taken before measurement.

| Scenario | Key dispatch median, ms | Suggestion runs / median sum, ms | Frame CPU P50 / P95 / P99, ms | Live IME PSS, KiB |
| --- | ---: | ---: | ---: | ---: |
| Cold startup | — | — | 60.204 / 126.642 / 187.575 | — |
| Keyboard show | — | — | 8.373 / 12.573 / 18.962 | — |
| English typing | 5.702 | 8 / 16.910 | 3.098 / 29.828 / 40.111 | 36,946–43,949 |
| English typing after history warmup | 6.642 | 8 / 15.243 | 3.066 / 29.453 / 34.826 | 41,623–53,947 |
| Russian typing | 5.504 | 5 / 10.371 | 2.932 / 22.550 / 34.199 | 39,610–47,987 |
| Keyboard deletion | 16.831 | — | 5.261 / 49.754 / 69.584 | — |

Median time to initial display was 243.390 ms. Compare this run with future
runs on the same ARM64 setup. Earlier x86_64 measurements used a different host.

## Repeat after the Android history write fix

Commit `6b6fb12f` completed the same six scenarios and produced 30 validated
Perfetto traces on the same emulator. The fixture, workload and iteration
count were unchanged.

| Scenario | Key dispatch median, ms | Suggestion runs / median sum, ms | Frame CPU P50 / P95 / P99, ms | Live IME PSS, KiB |
| --- | ---: | ---: | ---: | ---: |
| Cold startup | — | — | 65.038 / 138.664 / 146.363 | — |
| Keyboard show | — | — | 9.063 / 32.701 / 37.648 | — |
| English typing | 5.906 | 8 / 16.298 | 3.016 / 33.567 / 37.732 | 37,656–44,176 |
| English typing after history warmup | 6.511 | 8 / 16.392 | 3.158 / 24.416 / 40.340 | 40,581–48,924 |
| Russian typing | 3.495 | 5 / 12.102 | 3.209 / 18.734 / 36.228 | 39,518–48,297 |
| Keyboard deletion | 19.732 | — | 3.369 / 32.850 / 51.316 | — |

Median time to initial display was 189.709 ms.
