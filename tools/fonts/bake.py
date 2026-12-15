"""Prepares Inter for the game's TrueType font loader (design-language.md section 3.1).

The loader ignores OpenType features and kerning, so everything we want from them has to be in
the default glyphs. For each input TTF this script:

- freezes the single substitutions of `tnum` (tabular figures), `cv05` (tailed l) and `cv08`
  (serifed I) into the character map, so numbers do not jitter and `Il1` cannot be misread;
- adds +0.016 em to every advance (Inter's own tracking for 9 px text);
- subsets to Latin plus the symbols we draw, keeps the hinting, and drops the layout tables the
  game never reads.

Usage (needs Python 3 and fontTools: `python -m pip install fonttools`):

    python tools/fonts/bake.py <folder with inter-regular.ttf, inter-medium.ttf, inter-semibold.ttf> \
        platform/src/main/resources/assets/skyblockultimate/font/inter

Inputs are the static TTFs of the official Inter release (github.com/rsms/inter, v4.1), renamed
to lower case. Commit the outputs and OFL.txt (as ofl.txt), not the inputs.
"""

import os
import sys

from fontTools import subset
from fontTools.ttLib import TTFont

WEIGHTS = ("regular", "medium", "semibold")
FEATURES = ("tnum", "cv05", "cv08")
TRACKING_EM = 0.016

# Latin, Latin-1, Latin Extended-A, general punctuation, currency, arrows, a few math and
# geometric symbols, check and cross marks. Anything else falls back to the game font.
UNICODES = (
    list(range(0x0020, 0x007F))
    + list(range(0x00A0, 0x0180))
    + list(range(0x2000, 0x2070))
    + list(range(0x20A0, 0x20C0))
    + list(range(0x2190, 0x21FF))
    + [0x2116, 0x2122, 0x2202, 0x2206, 0x2211, 0x2212, 0x2215, 0x2219, 0x221E, 0x2248, 0x2260,
       0x2264, 0x2265, 0x25A0, 0x25A1, 0x25B2, 0x25B6, 0x25BC, 0x25C0, 0x25CF, 0x25CB, 0x2713,
       0x2715, 0x2717, 0x2318, 0x2325, 0x21E7, 0x232B]
)


def single_substitutions(font, tag):
    """The glyph-to-glyph map of every single substitution lookup behind one GSUB feature."""
    gsub = font["GSUB"].table
    lookups = set()
    for record in gsub.FeatureList.FeatureRecord:
        if record.FeatureTag == tag:
            lookups.update(record.Feature.LookupListIndex)
    mapping = {}
    for index in sorted(lookups):
        lookup = gsub.LookupList.Lookup[index]
        for sub in lookup.SubTable:
            if lookup.LookupType == 7:
                sub = sub.ExtSubTable
            if getattr(sub, "LookupType", lookup.LookupType) == 1 and hasattr(sub, "mapping"):
                mapping.update(sub.mapping)
    return mapping


def freeze(font):
    for tag in FEATURES:
        mapping = single_substitutions(font, tag)
        if not mapping:
            raise SystemExit(f"feature {tag} has no single substitutions; is this Inter 4?")
        for table in font["cmap"].tables:
            for code, glyph in list(table.cmap.items()):
                if glyph in mapping:
                    table.cmap[code] = mapping[glyph]


def track(font):
    extra = round(TRACKING_EM * font["head"].unitsPerEm)
    hmtx = font["hmtx"]
    for name, (advance, lsb) in list(hmtx.metrics.items()):
        if advance > 0:
            hmtx.metrics[name] = (advance + extra, lsb)


def bake(source, target):
    font = TTFont(source)
    freeze(font)
    track(font)
    options = subset.Options()
    options.layout_features = []
    options.hinting = True
    options.name_IDs = ["*"]
    options.name_languages = ["*"]
    options.notdef_outline = True
    options.drop_tables += ["GSUB", "GPOS", "GDEF"]
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=UNICODES)
    subsetter.subset(font)
    font.save(target)
    print(f"{os.path.basename(target)}: {os.path.getsize(source)} -> {os.path.getsize(target)} bytes")


def main():
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    source_dir, target_dir = sys.argv[1], sys.argv[2]
    os.makedirs(target_dir, exist_ok=True)
    for weight in WEIGHTS:
        bake(os.path.join(source_dir, f"inter-{weight}.ttf"), os.path.join(target_dir, f"inter-{weight}.ttf"))


if __name__ == "__main__":
    main()
