#!/usr/bin/env bash
set -euo pipefail
iterations="${PERFORMANCE_ITERATIONS:-3}"
[[ "$iterations" =~ ^([1-9]|[12][0-9]|30)$ ]] || { echo 'Iterations must be 1–30' >&2; exit 1; }
[[ "${EPHEMERAL_DEVICE:-}" == true ]] || { echo 'Disposable emulator required' >&2; exit 1; }
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || { echo 'Emulator required' >&2; exit 1; }
abi=$(adb shell getprop ro.product.cpu.abi | tr -d '\r')
case "$abi" in
  arm64-v8a) abi_args=() ;;
  x86_64) abi_args=(-PruntimeTestAbi=x86_64) ;;
  *) echo "Unsupported emulator ABI: $abi" >&2; exit 1 ;;
esac
mkdir -p performance-artifacts
collect() {
  local result=$?
  trap - EXIT
  adb logcat -d > performance-artifacts/logcat.txt 2>&1 || true
  adb shell ime list -a > performance-artifacts/input-methods.txt 2>&1 || true
  adb pull /sdcard/Download/kazuar-performance performance-artifacts/live-snapshots >/dev/null 2>&1 || true
  if [[ "$result" != 0 ]]; then
    adb exec-out screencap -p > performance-artifacts/failure.png 2>/dev/null || true
    adb shell uiautomator dump /sdcard/performance-window.xml >/dev/null 2>&1 || true
    adb pull /sdcard/performance-window.xml performance-artifacts/window.xml >/dev/null 2>&1 || true
  fi
  exit "$result"
}
trap collect EXIT
./gradlew :macrobenchmark:connectedBenchmarkAndroidTest -PperformanceBenchmarks=true "${abi_args[@]}"   -Pandroid.testInstrumentationRunnerArguments.ephemeralDevice=true   -Pandroid.testInstrumentationRunnerArguments.performanceIterations="$iterations"   -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR   --max-workers=2 --stacktrace 2>&1 | tee performance-artifacts/gradle.log
