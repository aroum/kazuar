# Build inputs

Initialize Git submodules before building with `git submodule update --init --recursive`.

Android APKs and tests run in independent GitHub Actions workflows:

- **Build and verify APKs** (`verify.yml`) builds the configured production ABI (ARM64) and
  checks signing, minimum Android version and 16 KiB alignment.
- **Tests** (`tests.yml`) runs native regressions, generator checks, Android 13/16
  unit tests, lint, and packaged resource/layout/font tests on a 16 KiB emulator.
  It compiles its own minified test host and instrumentation APKs with a disposable
  signing key and `-PruntimeTestAbi=x86_64`; it does not need release secrets or
  artifacts from the build workflow. The test override does not change the default
  ARM64 ABI of distributable APKs.
- **Build & Release App** (`testing.yml`) publishes signed release/nightly APKs.

The build verification and test workflows can be dispatched separately. Tests also
run on main branches, feature/fix branches and pull requests. Local Rosetta
installation is not needed.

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
