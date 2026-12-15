"""Final side-by-side sheet for the round 4 font variants (branch claude/font-variants).

Usage: python tools/fonts/final.py <screenshots dir> <out.png> <scale> <title> <label>=<caption> ...

One column per variant, one row per sample (HUD card, chat, tooltip, settings rows), crops at 1:1
pixels from the game-test screenshots fv-<label>-s<scale>-*.png (1920 x 1080). Crops as in
variants.py.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
from variants import CROPS, ORDER, SHOT, BG, GAP, font, find  # noqa: E402


def main():
    shots, out, scale, title = Path(sys.argv[1]), Path(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
    variants = [a.split("=", 1) for a in sys.argv[5:]]
    crops = CROPS[scale]
    col_w = max(crops[k][2] - crops[k][0] for k in ORDER)
    heights = [crops[k][3] - crops[k][1] for k in ORDER]
    head, cap = 90, 64
    width = GAP + len(variants) * (col_w + GAP)
    height = head + cap + sum(h + GAP for h in heights) + GAP
    sheet = Image.new("RGB", (width, height), BG)
    draw = ImageDraw.Draw(sheet)
    draw.text((GAP, 18), title, fill="#E8E6FF", font=font(36, True))
    draw.text((GAP, 62), "GUI scale %d, 1920 x 1080, crops at 1:1 pixels" % scale, fill="#9A98B8", font=font(18))
    for i, (label, caption) in enumerate(variants):
        x = GAP + i * (col_w + GAP)
        name, _, detail = caption.partition("|")
        draw.text((x, head + 2), name, fill="#E8E6FF", font=font(26, True))
        draw.text((x, head + 36), detail, fill="#9A98B8", font=font(17))
        y = head + cap
        for key, h in zip(ORDER, heights):
            path = find(shots, "fv-%s-s%d-%s" % (label, scale, SHOT[key]))
            if path:
                sheet.paste(Image.open(path).convert("RGB").crop(crops[key]), (x, y))
            y += h + GAP
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out, optimize=True)
    print(out, sheet.size)


main()
