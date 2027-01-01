# Bundled dictionary resources

Run `python3 tools/check-bundled-dictionaries.py` to verify that the four resources
referenced from `app/src/main/res/raw/` are present and that the packaged static
dictionaries have a recognized header and format version. The check deliberately
ignores `main.dict` and `empty.dict`: they are 34-byte and 4-byte legacy
placeholders, respectively.

The repository includes source wordlists under `dictionaries/` (including
compressed `.combined.gz` inputs), but it does not include the `makedict`
encoder sources or a dictionary compiler executable. The Java package named
`makedict` here contains format data classes only; it cannot regenerate the
bundled binaries. Consequently, regeneration is not currently reproducible from
this checkout. Do not replace the packaged files by decompressing the source
wordlists: they are inputs, not compiled `.dict` files.
