"""Prepares a UI font for the game's TrueType font loader (design-language.md section 3.1).

The loader ignores OpenType features and kerning, so everything we want from them has to be in
the default glyphs. For each input TTF this script:

- freezes the single substitutions of the family's features (always `tnum`, tabular figures, so
  numbers do not jitter) into the character map;
- adds the family's tracking to every advance;
- subsets to Latin plus the symbols we draw, keeps the hinting, and drops the layout tables the
  game never reads.

Families:

- `oxanium` (the UI font since round 9, feedback-round9.md): wght 500 and 650 cut from the variable
  font of the Google Fonts repository (`ofl/oxanium`; a copy is in docs/design/overhaul/mocks/fonts/r8)
  with fontTools' instancer; its figures are already equally wide.
- `spacegrotesk` (rounds 5 to 8, feedback-round5.md): Medium and SemiBold, cut at
  wght 500 and 600 from the variable font of the Google Fonts repository (`ofl/spacegrotesk`,
  `tools/fonts` on branch claude/font-variants has the instancer); `tnum` frozen, no tracking
  (option A of font-candidates.md).
- `inter` (rounds 2 to 4): Regular, Medium, SemiBold from the official Inter 4.1 release, with
  `cv05` (tailed l) and `cv08` (serifed I) frozen too and +0.016 em tracking.

Usage (needs Python 3 and fontTools: `python -m pip install fonttools`):

    python tools/fonts/bake.py <family> <folder with <family>-<weight>.ttf> \
        platform/src/main/resources/assets/skyblockultimate/font/<family>

Commit the outputs and OFL.txt (as ofl.txt), not the inputs.
"""

import os
import sys

from fontTools import subset
from fontTools.ttLib import TTFont

FAMILIES = {
    "oxanium": {"weights": ("medium", "semibold"), "features": (), "tracking": 0.0},
    "spacegrotesk": {"weights": ("medium", "semibold"), "features": ("tnum",), "tracking": 0.0},
    "inter": {"weights": ("regular", "medium", "semibold"), "features": ("tnum", "cv05", "cv08"), "tracking": 0.016},
}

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


def freeze(font, features):
    for tag in features:
        mapping = single_substitutions(font, tag)
        if not mapping:
            raise SystemExit(f"feature {tag} has no single substitutions")
        for table in font["cmap"].tables:
            for code, glyph in list(table.cmap.items()):
                if glyph in mapping:
                    table.cmap[code] = mapping[glyph]


def track(font, tracking):
    extra = round(tracking * font["head"].unitsPerEm)
    if extra == 0:
        return
    hmtx = font["hmtx"]
    for name, (advance, lsb) in list(hmtx.metrics.items()):
        if advance > 0:
            hmtx.metrics[name] = (advance + extra, lsb)


def bake(source, target, family):
    font = TTFont(source)
    freeze(font, family["features"])
    track(font, family["tracking"])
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
    if len(sys.argv) != 4 or sys.argv[1] not in FAMILIES:
        raise SystemExit(__doc__)
    name, source_dir, target_dir = sys.argv[1], sys.argv[2], sys.argv[3]
    family = FAMILIES[name]
    os.makedirs(target_dir, exist_ok=True)
    for weight in family["weights"]:
        bake(os.path.join(source_dir, f"{name}-{weight}.ttf"), os.path.join(target_dir, f"{name}-{weight}.ttf"), family)


if __name__ == "__main__":
    main()
