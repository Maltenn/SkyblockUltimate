"""Letter-spaced copies of a static TTF for the round 4 font variants (branch claude/font-variants).

Usage: python tools/fonts/spacing.py <in.ttf> <out.ttf> <gui px at the 9 gp body size>

Adds the same amount to every glyph's advance width (CSS-style letter spacing after each glyph),
so +0.25 means +0.25 GUI px between letters at the 9 gp body size and proportionally more at
larger sizes. Zero-width glyphs (combining marks) are left alone. The OFL allows modified
copies; the family name stays the same since the copies are only test variants.
"""
import sys

from fontTools.ttLib import TTFont

src, out, gp = sys.argv[1], sys.argv[2], float(sys.argv[3])
font = TTFont(src)
add = round(font["head"].unitsPerEm * gp / 9)
hmtx = font["hmtx"]
for name, (advance, lsb) in list(hmtx.metrics.items()):
    if advance > 0:
        hmtx.metrics[name] = (advance + add, lsb)
font["hhea"].advanceWidthMax += add
font.save(out)
print(out, "+%d units" % add)
