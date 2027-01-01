# Bundled dictionary resources

The Russian and English combined wordlists in `dictionaries/` build to
`app/src/main/res/raw/main_ru.dict` and `main_en.dict`. The other English
wordlists remain available as regional source references.

## Build the static dictionaries

Use JDK 21, JUnit 4.13.2 and JSR-305 3.0.2. Clone
[AOSP LatinIME](https://android.googlesource.com/platform/packages/inputmethods/LatinIME/)
and check out commit `ddc1ce174c934da578446a120df613f7a0f7f2d8`
(`android-5.0.0_r1`). Set `AOSP_LATINIME`, `JUNIT_JAR` and `JSR305_JAR`
to the local checkout and JAR paths.

```sh
python3 tools/compile-bundled-dictionary.py \
  --aosp "$AOSP_LATINIME" --junit "$JUNIT_JAR" --jsr305 "$JSR305_JAR" \
  dictionaries/ru_wordlist.combined.gz > /tmp/main_ru.dict
python3 tools/compile-bundled-dictionary.py \
  --aosp "$AOSP_LATINIME" --junit "$JUNIT_JAR" --jsr305 "$JSR305_JAR" \
  dictionaries/en_wordlist.combined.gz > /tmp/main_en.dict
```

The compiler adapts the historical static writer to emit V202 without a code
point table. It maps `possibly_offensive` to the V202 flag and retains shortcuts
and whitelist targets. The AOSP checkout stays clean. The recent upstream
compiler can emit V202 but drops shortcuts when reading combined input.

The reviewed conversation additions are tracked in
`dictionaries/conversational-additions.json`. The two distributed combined
wordlists already include those additions. Use
`tools/add-conversational-dictionary-entries.py` to reapply them to a replacement
source. Use `tools/deduplicate-dictionary-bigrams.py` to keep one record per
source/target pair while preserving the highest supplied frequency.

## Checksums

Current reproducible build inputs and compiled V202 resources (SHA-256):

- `dictionaries/ru_wordlist.combined.gz`: `25c21a9a0223fe14d91751717727554e1eb04f79559f930f9aefde9bdf11be6f`
- `dictionaries/en_wordlist.combined.gz`: `53025bd79089eb75ace355ee8e51c3a52f493ca16c82bb32c06f87311f78093f`
- `dictionaries/conversational-additions.json`: `39dfcefb7e5d824ee6e7fd67573116c9dfca3ac46c359238101766597ab8a10b`
- `app/src/main/res/raw/main_ru.dict` (3.0 MiB): `9c01d7c48f3a73375acf7fcd25c6d8d2152c1fc1f3af704e400bb313ec03d184`
- `app/src/main/res/raw/main_en.dict` (2.8 MiB): `30a3d249aefc38b84eeb681cf619b43a667eff1017d11f9bc0c44af97a503c2d`

## Verify output

```sh
python3 tools/check-bundled-dictionaries.py
cmake -S tools/dictionary-probe -B /tmp/kazuar-dictionary-probe
cmake --build /tmp/kazuar-dictionary-probe
ctest --test-dir /tmp/kazuar-dictionary-probe --output-on-failure
/tmp/kazuar-dictionary-probe/dictionary-probe /tmp/main_ru.dict как дела
/tmp/kazuar-dictionary-probe/dictionary-probe /tmp/main_en.dict chatbot
cmp /tmp/main_ru.dict app/src/main/res/raw/main_ru.dict
cmp /tmp/main_en.dict app/src/main/res/raw/main_en.dict
```

For an end-to-end compiler check, compile `dictionaries/sample.combined` and
probe `sample wordlist`, `shortcut --shortcut target` and
`witelisted --shortcut whitelisted`. The last probe must print `whitelist`.

## Compare conversational predictions

Run the static prediction smoke sample against each candidate build.

```sh
python3 tools/check-prediction-quality.py /tmp/kazuar-dictionary-probe/dictionary-probe app/src/main/res/raw
```

Using `a80ef4de` as the baseline, Russian top-one hits changed from 0/8 to
7/8 and top-three hits from 5/8 to 8/8. English top-one hits changed from
2/8 to 4/8 and top-three hits from 4/8 to 7/8. The sample covers phrases
targeted by the vocabulary changes. This check exercises static native
dictionary lookups and excludes ranking from personal history, two-word
context and the Java suggestion pipeline.

On the same sample, potential taps saved increased from 12 to 25 for Russian
and from 8 to 19 for English. Each top-three hit replaces the letter taps
needed for that continuation with one suggestion tap. The estimate excludes
spaces and punctuation and assumes the user accepts every matching suggestion.
