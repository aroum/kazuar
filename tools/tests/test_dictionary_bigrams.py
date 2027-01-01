import importlib.util
from pathlib import Path
import unittest

SCRIPT = Path(__file__).resolve().parents[1] / "deduplicate-dictionary-bigrams.py"
SPEC = importlib.util.spec_from_file_location("dictionary_bigrams", SCRIPT)
BIGRAMS = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(BIGRAMS)


class DictionaryBigramTest(unittest.TestCase):
    def test_merges_duplicates_within_each_source_and_keeps_distinct_spellings(self):
        original = [
            "dictionary=main:ru,locale=ru\n",
            " word=большое,f=80\n",
            "  bigram=спасибо,f=1\n",
            "  bigram=спасибо,f=3\n",
            "  shortcut=спс,f=1\n",
            "  bigram=все,f=2\n",
            "  bigram=всё,f=3\n",
            " word=огромное,f=80\n",
            "  bigram=спасибо,f=2\n",
        ]
        expected = original[:2] + original[3:]
        self.assertEqual((expected, 1), BIGRAMS.deduplicate(original))
        self.assertEqual((expected, 0), BIGRAMS.deduplicate(expected))

    def test_keeps_the_higher_value_when_lower_duplicate_follows(self):
        original = [" word=спасибо,f=90\n", "  bigram=за,f=3\n", "  bigram=за,f=2\n"]
        self.assertEqual((original[:2], 1), BIGRAMS.deduplicate(original))
