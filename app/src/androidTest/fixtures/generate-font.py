#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Regenerate the synthetic TTF fixture with FontTools (no third-party glyph artwork)."""
from pathlib import Path
from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

builder = FontBuilder(1000, isTTF=True)
builder.setupGlyphOrder(['.notdef', 'narrow'])
builder.setupCharacterMap({ord('A'): 'narrow', ord('M'): 'narrow', 0xF013: 'narrow', 0xF0001: 'narrow'})
glyphs = {}
for name in ('.notdef', 'narrow'):
    pen = TTGlyphPen(None)
    pen.moveTo((20, 0))
    pen.lineTo((120, 0))
    pen.lineTo((120, 500))
    pen.lineTo((20, 500))
    pen.closePath()
    glyphs[name] = pen.glyph()
builder.setupGlyf(glyphs)
builder.setupHorizontalMetrics({name: (200, 20) for name in glyphs})
builder.setupHorizontalHeader(ascent=800, descent=-200)
builder.setupNameTable({'familyName': 'Kazuar PUA Test', 'styleName': 'Regular',
                       'uniqueFontIdentifier': 'KazuarPUATest-Regular',
                       'fullName': 'Kazuar PUA Test Regular', 'psName': 'KazuarPUATest-Regular'})
builder.setupOS2(sTypoAscender=800, sTypoDescender=-200, usWinAscent=800, usWinDescent=200)
builder.setupPost()
builder.setupMaxp()
builder.font['head'].created = builder.font['head'].modified = 2082844800
builder.save(Path(__file__).resolve().parents[1] / 'assets' / 'pua-test.ttf')
