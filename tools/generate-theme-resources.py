#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Compile default Android colors and runtime tone recipes from the same ANSI theme."""
import argparse
import json
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PALETTE = ROOT / 'app/src/main/res/raw/gruvbox_ansi.json'
ROLES = ROOT / 'app/src/main/res/raw/theme_roles.json'
SLOTS = ('black red green yellow blue magenta cyan white bright_black bright_red bright_green '
         'bright_yellow bright_blue bright_magenta bright_cyan bright_white').split()


def load():
    palette = json.loads(PALETTE.read_text())
    roles = json.loads(ROLES.read_text())
    for mode in ('dark', 'light'):
        assert set(palette[mode]) == set(SLOTS)
        for recipe in roles[mode].values():
            assert len(recipe) in (1, 4) and recipe[0] in SLOTS
            assert all(type(offset) is int for offset in recipe[1:])
        assert all(span != 0 for span in reference_span(palette, mode))
    for mode, name, alpha in roles['resources'].values():
        assert mode in ('dark', 'light') and name in roles[mode] and 0 <= alpha <= 255
    return palette, roles


def rgb(value):
    return tuple(bytes.fromhex(value.removeprefix('#')))


def reference_span(palette, mode):
    return tuple(fg - bg for bg, fg in zip(rgb(palette[mode]['black']), rgb(palette[mode]['bright_white'])))


def resolve(palette, roles, mode, name, alpha=255):
    recipe = roles[mode][name]
    base = rgb(palette[mode][recipe[0]])
    offsets = recipe[1:] if len(recipe) == 4 else (0, 0, 0)
    # The default palette's contrast is also the reference contrast. Runtime palettes
    # scale offsets by their own channel contrast, preserving these values exactly.
    channels = [max(0, min(255, value + offset)) for value, offset in zip(base, offsets)]
    return (alpha << 24) | (channels[0] << 16) | (channels[1] << 8) | channels[2]


def color_values(palette, roles):
    result = {'theme_value_' + name: resolve(palette, roles, *spec)
              for name, spec in roles['resources'].items()}
    for mode in ('dark', 'light'):
        result.update({'theme_value_ansi_' + mode + '_' + slot: int(value[1:], 16) | 0xff000000
                       for slot, value in palette[mode].items()})
    return result


def generate(output):
    palette, roles = load()
    resources = ET.Element('resources')
    for name, value in sorted(color_values(palette, roles).items()):
        ET.SubElement(resources, 'color', name=name).text = f'#{value:08x}'
    ET.indent(resources, space='    ')
    target = output / 'res/values/theme-generated.xml'
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text('<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated from ANSI palette and role recipes. -->\n'
                      + ET.tostring(resources, encoding='unicode') + '\n')
    java = output / 'java/io/github/aroum/kazuar/inputmethod/keyboard/internal/GeneratedThemeRoles.java'
    java.parent.mkdir(parents=True, exist_ok=True)
    data = json.dumps({mode: roles[mode] for mode in ('dark', 'light')}, separators=(',', ':'))
    java.write_text('''// Generated; edit res/raw/theme_roles.json instead.
package io.github.aroum.kazuar.inputmethod.keyboard.internal;
public final class GeneratedThemeRoles {
    public static final org.json.JSONObject DATA;
    static {
        try { DATA = new org.json.JSONObject(''' + json.dumps(data) + '''); }
        catch (org.json.JSONException error) { throw new ExceptionInInitializerError(error); }
    }
    public static final int[] DARK_SPAN = new int[]{''' + ','.join(map(str, reference_span(palette, 'dark'))) + '''};
    public static final int[] LIGHT_SPAN = new int[]{''' + ','.join(map(str, reference_span(palette, 'light'))) + '''};
    private GeneratedThemeRoles() {}
}
''')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    generate(parser.parse_args().output)
