import gzip
import importlib.util
from pathlib import Path
import tempfile
import unittest

REPO_ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location(
    "deduplicate_bigrams",
    REPO_ROOT / "tools" / "deduplicate-dictionary-bigrams.py",
)
DEDUP = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(DEDUP)


class DictionaryPipelineTests(unittest.TestCase):
    def test_sample_combined_contains_word_bigram_shortcut_and_whitelist(self) -> None:
        text = (REPO_ROOT / "dictionaries" / "sample.combined").read_text(encoding="utf-8")
        self.assertIn("word=sample,f=200", text)
        self.assertIn("bigram=wordlist,f=243", text)
        self.assertIn("shortcut=target,f=10", text)
        self.assertIn("shortcut=whitelisted,f=whitelist", text)

    def test_miniature_dictionary_deduplicates_bigram_and_keeps_shortcut_and_trigram(self) -> None:
        sample = "\n".join([
            "dictionary=main:en,locale=en,description=mini,date=1,version=1",
            " word=how,f=200",
            "  bigram=are,f=120",
            "  bigram=are,f=180",
            "  trigram=are you,f=150",
            " word=shortcut,f=176",
            "  shortcut=target,f=10",
            "",
        ])
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "mini.combined.gz"
            with gzip.open(src, "wt", encoding="utf-8") as stream:
                stream.write(sample)
            lines, removed = DEDUP.read_lines(src)
            self.assertEqual(removed, 1)
            output = "".join(lines)
            self.assertEqual(output.count("bigram=are,"), 1)
            self.assertIn("bigram=are,f=180", output)
            self.assertIn("trigram=are you,f=150", output)
            self.assertIn("shortcut=target,f=10", output)


if __name__ == "__main__":
    unittest.main()
