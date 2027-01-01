# Licensing

kazuar as a combined application is distributed under the GNU General Public License, version 3. The complete terms are in [LICENSE](LICENSE).

The application includes code inherited from OpenBoard and the Android Open Source Project. Individual source files retain their original copyright notices and license headers, including Apache License 2.0 notices. Those headers describe the terms for the respective source files; they do not change the license of the combined application to Apache-2.0. Existing third-party attribution files and notices remain applicable.

Changes to inherited files retain the original notices. New kazuar source files are provided under GPL-3.0-only unless an explicit file-level notice states otherwise.

## Bundled dictionaries

The bundled binary dictionaries and their combined source wordlists originate from the Android Open Source Project (AOSP) LatinIME dictionaries (Apache License 2.0):

- `dictionaries/ru_wordlist.combined.gz` → `app/src/main/res/raw/main_ru.dict` (deduplicated bigrams + reviewed conversational additions from `dictionaries/conversational-additions.json`)
- `dictionaries/en_wordlist.combined.gz` → `app/src/main/res/raw/main_en.dict` (`en_US` base from the shared `en_wordlist` source + reviewed conversational additions from `dictionaries/conversational-additions.json`)
- `dictionaries/en_AU_wordlist.combined.gz`, `en_GB_wordlist.combined.gz`, `en_US_wordlist.combined.gz`, `en_emoji.combined.gz` (retained as regional/reference sources)

The static V202 dictionaries are compiled reproducibly via `tools/compile-bundled-dictionary.py`, adapting AOSP LatinIME `android-5.0.0_r1` (`ddc1ce174c934da578446a120df613f7a0f7f2d8`). See [tools/BUNDLED_DICTIONARIES.md](tools/BUNDLED_DICTIONARIES.md) for build steps and SHA-256 checksums.
