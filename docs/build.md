# Build inputs

Initialize Git submodules before building with `git submodule update --init --recursive`.

Android APKs and tests run in independent GitHub Actions workflows:

- **Build Release** (`verify.yml`) runs on pushes to any branch and manual runs. It signs `Kazuar.apk` with the release key, checks its minimum SDK and 16 KiB alignment, and uploads the `Kazuar` artifact. **Build Debug** is manual and uploads `Kazuar-debug.apk` under the same artifact name in its own run.
- **Tests** (`tests.yml`) runs native regressions, generator checks, Android 13/16 unit tests, lint, and packaged resource/layout/font tests on a 16 KiB emulator. It builds its own x86_64 test fixtures with a disposable key.
- **Profile** (`performance.yml`) runs manually and retains benchmark traces and reports from the disposable emulator.
- **Release** (`testing.yml`) runs on version tags. After Tests succeeds it calls Build Release and publishes its signed APK with the SHA-256 checksum.

`app/src/main/jni/CMakeLists.txt` is the authoritative native source list. It retains
all 87 translation units from the former ndk-build build, including the v402
compatibility readers. Gradle selects the existing NDK r21 and CMake 3.22.1 with
`c++_static`; changing NDK or page-size support is a separate task. Native test
sources remain in `jni/tests`; the removed AOSP `mmm` launchers were not usable
from this standalone Gradle project. `jni/tests/CMakeLists.txt` now runs format,
geometry, trie-map, bounded dictionary reading and GC regression tests on the GitHub Linux runner
with GoogleTest, AddressSanitizer and UndefinedBehaviorSanitizer. The workflow
uploads their JUnit report alongside the Android 13 reports. Host tests compile
the production dictionary core using the same authoritative CMake source list.

`app/proguard-rules.pro` contains both project and inherited LatinIME keep rules.
Release and CI use that file together with the standard Android rules. Resource
shrinking and legacy theme assets have not been changed.

The app's `preBuild` depends on both resource generators:

- `:tools:make-keyboard-text:makeText` writes Java into that module's
  `build/generated/java`. Only default, English and Russian tables are included.
- `:tools:make-emoji-keys:makeEmoji` writes XML into that module's
  `build/generated/res`.

Gradle registers these output directories as application sources. The generator
JARs are declared inputs and the generated directories are declared outputs, so
resource/template changes invalidate generation. Generated files are not checked
into `app/src/main`, and generation does not modify the working tree.
