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
