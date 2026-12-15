"""Comparison sheets for the round 4 font variants (branch claude/font-variants).

Usage: python tools/fonts/variants.py <screenshots dir> <out.png> <scale> <title> <label>[=caption] ...

Crops the HUD card, chat, tooltip and settings rows of each variant's game-test screenshots
(fv-<label>-s<scale>-hud|settings|tooltip, 1920 x 1080) at 1:1 pixels, one row per variant.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

CROPS = {
    2: {"hud": (14, 14, 258, 214), "chat": (0, 858, 474, 1006),
        "tooltip": (854, 650, 1206, 1008), "settings": (592, 268, 1186, 766)},
    3: {"hud": (24, 24, 376, 316), "chat": (0, 752, 692, 964),
        "tooltip": (806, 540, 1312, 1064), "settings": (420, 130, 1280, 880)},
}
ORDER = ("hud", "chat", "tooltip", "settings")
# The chat lines are in the HUD screenshot.
SHOT = {"hud": "hud", "chat": "hud", "tooltip": "tooltip", "settings": "settings"}
GAP = 16
LABEL_W = 300
BG = "#0E0D1A"


def font(size, bold=False):
    try:
        return ImageFont.truetype("C:/Windows/Fonts/segoeui" + ("b" if bold else "") + ".ttf", size)
    except OSError:
        return ImageFont.load_default()


def find(shots, name):
    hits = sorted(shots.glob("*_" + name + ".png"))
    return hits[-1] if hits else None


def main():
    shots, out, scale, title = Path(sys.argv[1]), Path(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
    variants = [(a.split("=", 1) + [a.split("=", 1)[0]])[:2] for a in sys.argv[5:]]
    crops = CROPS[scale]
    widths = [crops[k][2] - crops[k][0] for k in ORDER]
    row_h = max(crops[k][3] - crops[k][1] for k in ORDER)
    head = 90
    width = LABEL_W + sum(widths) + GAP * (len(ORDER) + 1)
    height = head + len(variants) * (row_h + GAP) + GAP
    sheet = Image.new("RGB", (width, height), BG)
    draw = ImageDraw.Draw(sheet)
    draw.text((GAP, 18), title, fill="#E8E6FF", font=font(36, True))
    draw.text((GAP, 62), "GUI scale %d, 1920 x 1080, crops at 1:1 pixels" % scale, fill="#9A98B8", font=font(18))
    y = head
    for label, caption in variants:
        draw.text((GAP, y + 10), caption, fill="#E8E6FF", font=font(24, True))
        draw.text((GAP, y + 44), label, fill="#7C7AA0", font=font(16))
        x = LABEL_W + GAP
        for key, w in zip(ORDER, widths):
            path = find(shots, "fv-%s-s%d-%s" % (label, scale, SHOT[key]))
            if path:
                sheet.paste(Image.open(path).convert("RGB").crop(crops[key]), (x, y))
            x += w + GAP
        y += row_h + GAP
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out, optimize=True)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
