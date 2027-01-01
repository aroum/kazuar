import gzip
import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SCRIPT = ROOT / "tools/add-conversational-dictionary-entries.py"
SPEC = importlib.util.spec_from_file_location("conversational_dictionary", SCRIPT)
COMPILER = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(COMPILER)


class ConversationalDictionaryTest(unittest.TestCase):
    def test_adds_missing_words_and_preserves_higher_existing_frequency(self):
        source = [
            "dictionary=main:en,locale=en\n",
            " word=thank,f=90\n",
            "  bigram=you,f=230\n",
            "  shortcut=thanks,f=8\n",
            " word=you,f=150\n",
        ]
        additions = {"words": {"you": 5, "chatbot": 60},
                     "bigrams": {"thank": {"you": 220}, "you": {"chatbot": 120}}}
        result = COMPILER.update(source, additions)
        self.assertEqual(source + ["  bigram=chatbot,f=120\n", " word=chatbot,f=60\n"], result)
        self.assertEqual(result, COMPILER.update(result, additions))

    def test_merges_multiple_existing_frequencies_for_the_updated_pair(self):
        source = [" word=как,f=180\n", "  bigram=дела,f=1\n",
                  "  bigram=дела,f=3\n", " word=дела,f=140\n"]
        additions = {"words": {}, "bigrams": {"как": {"дела": 205}}}
        self.assertEqual([" word=как,f=180\n", "  bigram=дела,f=205\n", " word=дела,f=140\n"],
                         COMPILER.update(source, additions))

    def test_reviewed_additions_apply_to_both_repository_wordlists(self):
        additions = json.loads((ROOT / "dictionaries/conversational-additions.json").read_text())
        for language in ("ru", "en"):
            with self.subTest(language=language), gzip.open(
                    ROOT / f"dictionaries/{language}_wordlist.combined.gz", "rt", encoding="utf-8") as source:
                result = COMPILER.update(source, additions[language])
                self.assertEqual(result, COMPILER.update(result, additions[language]))
