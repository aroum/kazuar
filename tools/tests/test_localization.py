"""Keep settings labels and emoji accessibility descriptions available in Russian."""
from pathlib import Path
import re
import unittest
import xml.etree.ElementTree as ET

RES = Path(__file__).resolve().parents[2] / 'app/src/main/res'


def resources(directory):
    return {item.get('name'): item
            for path in (RES / directory).glob('*.xml')
            for item in ET.parse(path).getroot()
            if item.tag in ('string', 'string-array', 'plurals')}


class LocalizationTests(unittest.TestCase):
    def test_all_emoji_descriptions_have_russian_text(self):
        default, russian = resources('values'), resources('values-ru')
        for name in default:
            if name.startswith('spoken_emoji_'):
                with self.subTest(name=name):
                    self.assertIn(name, russian)
                    self.assertRegex(''.join(russian[name].itertext()), '[А-Яа-яЁё]')

    def test_translated_strings_are_not_in_donottranslate_files(self):
        russian = resources('values-ru')
        for path in (RES / 'values').glob('donottranslate*.xml'):
            for item in ET.parse(path).getroot():
                name = item.get('name')
                if item.tag == 'string' and name in russian:
                    with self.subTest(name=name, file=path.name):
                        self.assertEqual(''.join(item.itertext()),
                                         ''.join(russian[name].itertext()),
                                         'Move translated strings to a regular resource file')

    def test_settings_strings_have_russian_resources(self):
        default, russian = resources('values'), resources('values-ru')
        names = set()
        for path in (RES / 'xml').glob('prefs*.xml'):
            names.update(re.findall(r'@string/(\w+)', path.read_text()))
        names.update(('debug_dump_history', 'debug_dump_user', 'debug_dump_contacts'))
        for name in names:
            if default[name].get('translatable') != 'false':
                with self.subTest(name=name):
                    self.assertIn(name, russian)


if __name__ == '__main__':
    unittest.main()
