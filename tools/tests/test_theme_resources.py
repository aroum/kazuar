# SPDX-License-Identifier: GPL-3.0-only
import importlib.util
import json
from pathlib import Path
import re
import tempfile
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('theme_resources', ROOT / 'tools/generate-theme-resources.py')
themes = importlib.util.module_from_spec(spec)
spec.loader.exec_module(themes)


class ThemeResourceTests(unittest.TestCase):
    def test_existing_gruvbox_colors_are_preserved_exactly(self):
        palette, roles = themes.load()
        actual = themes.color_values(palette, roles)
        expected = json.loads((ROOT / 'tools/tests/fixtures/gruvbox-colors.json').read_text())
        for name, value in expected.items():
            self.assertEqual(value, actual['theme_value_' + name], name)

    def test_generated_resources_and_runtime_recipes_are_deterministic(self):
        with tempfile.TemporaryDirectory() as folder:
            output = Path(folder)
            themes.generate(output)
            first = {p.relative_to(output): p.read_bytes() for p in output.rglob('*') if p.is_file()}
            themes.generate(output)
            self.assertEqual(first, {p.relative_to(output): p.read_bytes() for p in output.rglob('*') if p.is_file()})
            generated = ET.parse(output / 'res/values/theme-generated.xml').getroot()
            names = {item.attrib['name'] for item in generated}
            self.assertEqual(len(names), len(generated))
            for source in (ROOT / 'app/src/main/res').rglob('*.xml'):
                for name in re.findall(r'@color/(theme_value_\w+)', source.read_text()):
                    self.assertIn(name, names, str(source))

    def test_ui_xml_has_no_independent_literal_colors(self):
        for path in (ROOT / 'app/src/main/res').rglob('*.xml'):
            # Launcher artwork is branding, not a themeable UI control.
            if path.name.startswith('ic_launcher'):
                continue
            self.assertIsNone(re.search(r'#[0-9a-fA-F]{6,8}\b', path.read_text()), str(path))

    def test_java_ui_does_not_use_fixed_named_colors(self):
        fixed = re.compile(r'\bColor\.(BLACK|WHITE|GRAY|RED|GREEN|BLUE|CYAN|MAGENTA|YELLOW|DKGRAY|LTGRAY)\b')
        literal = re.compile(r'\.(?:setColor|setTextColor|setBackgroundColor|setTint)\(\s*0x[0-9a-fA-F]{6,8}\b')
        for path in (ROOT / 'app/src/main/java').rglob('*.java'):
            source = path.read_text()
            self.assertIsNone(fixed.search(source), str(path))
            self.assertIsNone(literal.search(source), str(path))

    def test_color_sources_have_exactly_the_sixteen_ansi_slots(self):
        palette, roles = themes.load()
        for mode in ('dark', 'light'):
            self.assertEqual(set(themes.SLOTS), set(palette[mode]))
            for recipe in roles[mode].values():
                self.assertIn(recipe[0], themes.SLOTS)


if __name__ == '__main__':
    unittest.main()
