"""The logo of the title screen in every color set.

word.png is the indigo original; this writes word_<set>.png beside it, turned the same way as ColorSet.java turns the
menus: another hue at the same brightness (OKLCH). Run it again after changing word.png or a set in Themes.ACCENTS.

    python tools/ui/logo_colors.py        (needs Pillow)
"""
import math
from pathlib import Path

from PIL import Image

FOLDER = Path(__file__).resolve().parents[2] / "platform/src/main/resources/assets/skyblockultimate/textures/gui/title"


def to_linear(v):
    v /= 255
    return v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4


def to_byte(v):
    v = min(max(v, 0), 1)
    return round(255 * (12.92 * v if v <= 0.0031308 else 1.055 * v ** (1 / 2.4) - 0.055))


def lch(rgb):
    r, g, b = map(to_linear, rgb)
    l = (0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b) ** (1 / 3)
    m = (0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b) ** (1 / 3)
    s = (0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b) ** (1 / 3)
    a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
    b2 = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    return 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s, math.hypot(a, b2), math.degrees(math.atan2(b2, a))


def linear(light, chroma, hue):
    a, b = chroma * math.cos(math.radians(hue)), chroma * math.sin(math.radians(hue))
    l = (light + 0.3963377774 * a + 0.2158037573 * b) ** 3
    m = (light - 0.1055613458 * a - 0.0638541728 * b) ** 3
    s = (light - 0.0894841775 * a - 1.2914855480 * b) ** 3
    return (4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
            -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
            -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s)


def luminance(channels):
    r, g, b = (min(max(v, 0), 1) for v in channels)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def turned(rgb, hue, chroma):
    """rgb at this hue with its own brightness, and as much of its color as the screen can show."""
    want, c = luminance(map(to_linear, rgb)), lch(rgb)[1] * chroma
    while True:
        low, high = 0.0, 1.0
        for _ in range(26):
            mid = (low + high) / 2
            low, high = (mid, high) if luminance(linear(mid, c, hue)) < want else (low, mid)
        out = linear(low, c, hue)
        if c < 0.002 or all(-0.004 < v < 1.004 for v in out):
            return tuple(map(to_byte, out))
        c *= 0.94


INDIGO = lch((0x7C, 0x74, 0xFF))
BLUE = lch((0x6E, 0x8B, 0xFF))
VIOLET = lch((0x94, 0x72, 0xFF))
# Hue and chroma of the outline, hue and chroma of the letters: blue and violet change only the accent in the menus.
SETS = {
    "blue": (INDIGO[2], 1, BLUE[2], BLUE[1] / INDIGO[1]),
    "violet": (INDIGO[2], 1, VIOLET[2], VIOLET[1] / INDIGO[1]),
    "tide": (222, 0.85, 192, 0.62),
    "moss": (158, 0.42, 122, 0.78),
    "graphite": (262, 0.13, 252, 0.52),
}

if __name__ == "__main__":
    word = Image.open(FOLDER / "word.png").convert("RGBA")
    for name, (hue, chroma, accent_hue, accent_chroma) in SETS.items():
        known = {}

        def pixel(p):
            if p not in known:
                r, g, b, a = p
                if a == 0:
                    known[p] = (0, 0, 0, 0)
                else:
                    dark = luminance(map(to_linear, (r, g, b))) < 0.012
                    known[p] = turned((r, g, b), *((hue, chroma) if dark else (accent_hue, accent_chroma))) + (a,)
            return known[p]

        out = Image.new("RGBA", word.size)
        out.putdata([pixel(p) for p in word.getdata()])
        out.quantize(256, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(FOLDER / f"word_{name}.png", optimize=True)
        (FOLDER / f"word_{name}.png.mcmeta").write_text((FOLDER / "word.png.mcmeta").read_text())
