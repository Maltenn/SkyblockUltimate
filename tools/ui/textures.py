"""Generates the three surface textures of the round 2 look (design-language.md section 4.5).

- grain.png (128 x 128, tileable): two-sided high-passed noise. Each texel is white or black with
  alpha |n|, so the mean is zero and the grain neither brightens nor darkens a surface. Drawn at
  one texel per screen pixel with the surface's peak alpha as its tint.
- shadow.png (48 x 48): a Gaussian-blurred box for the drop shadow nine-slice (border 23). The
  falloff runs over the 23 outer texels, centred on the box edge, so it spreads past the edge as
  far as it reaches inside it. The middle is stretched, not tiled: its texels are all alike, and
  tiling two of them made the game build tens of thousands of quads for one card.
- light.png (64 x 64): a soft white radial light for the key light (section 4.5.6), full at the
  centre and exactly 0 at the inscribed circle's edge (a Gaussian bent down to meet zero). Drawn
  stretched to the light's ellipse with the light colour as its tint.

Pure Python 3, no packages. Deterministic (fixed seed), so the output only changes with this file:

    python tools/ui/textures.py platform/src/main/resources/assets/skyblockultimate/textures/gui/sprites
"""

import math
import os
import random
import struct
import sys
import zlib

GRAIN = 128
SHADOW = 48
SHADOW_BORDER = 23
LIGHT = 64


def write_png(path, width, height, rgba):
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        raw.extend(rgba[y * width * 4:(y + 1) * width * 4])

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def blur(values, size, radius):
    """Separable box blur, three passes (close to Gaussian), wrapping at the edges (tileable)."""
    out = values[:]
    for _ in range(3):
        tmp = [0.0] * (size * size)
        for y in range(size):
            for x in range(size):
                s = 0.0
                for d in range(-radius, radius + 1):
                    s += out[y * size + (x + d) % size]
                tmp[y * size + x] = s / (2 * radius + 1)
        out2 = [0.0] * (size * size)
        for y in range(size):
            for x in range(size):
                s = 0.0
                for d in range(-radius, radius + 1):
                    s += tmp[((y + d) % size) * size + x]
                out2[y * size + x] = s / (2 * radius + 1)
        out = out2
    return out


def grain():
    rng = random.Random(0x5B8CFF)
    n = GRAIN * GRAIN
    white = [rng.gauss(0, 1) for _ in range(n)]
    low = blur(white, GRAIN, 1)
    high = [w - l for w, l in zip(white, low)]
    mean = sum(high) / n
    high = [h - mean for h in high]
    sigma = math.sqrt(sum(h * h for h in high) / n)
    rgba = bytearray()
    for h in high:
        v = max(-1.0, min(1.0, h / (2.5 * sigma)))
        a = round(abs(v) * 255)
        c = 255 if v > 0 else 0
        rgba.extend((c, c, c, a))
    return rgba


def shadow():
    sigma = SHADOW_BORDER / 5.0
    centre = SHADOW_BORDER / 2.0

    def falloff(d):
        # d: texel centre distance from the outer edge; 0 outside, 1 well inside.
        return 0.5 * (1 + math.erf((d - centre) / (sigma * math.sqrt(2))))

    def axis(i):
        d = min(i + 0.5, SHADOW - i - 0.5)
        return falloff(d) if d < SHADOW_BORDER else 1.0

    rgba = bytearray()
    for y in range(SHADOW):
        for x in range(SHADOW):
            a = round(axis(x) * axis(y) * 255)
            rgba.extend((0, 0, 0, a))
    return rgba


def light():
    rgba = bytearray()
    c = LIGHT / 2.0
    for y in range(LIGHT):
        for x in range(LIGHT):
            d = math.hypot(x + 0.5 - c, y + 0.5 - c) / c
            if d >= 1:
                a = 0.0
            else:
                edge = 1 - d * d
                a = math.exp(-2.2 * d * d) * edge * edge
            rgba.extend((255, 255, 255, round(a * 255)))
    return rgba


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    write_png(os.path.join(out, "grain.png"), GRAIN, GRAIN, grain())
    write_png(os.path.join(out, "shadow.png"), SHADOW, SHADOW, shadow())
    write_png(os.path.join(out, "light.png"), LIGHT, LIGHT, light())
    with open(os.path.join(out, "grain.png.mcmeta"), "w", newline="\n") as f:
        f.write('{"gui": {"scaling": {"type": "tile", "width": %d, "height": %d}}}\n' % (GRAIN, GRAIN))
    with open(os.path.join(out, "shadow.png.mcmeta"), "w", newline="\n") as f:
        f.write('{"gui": {"scaling": {"type": "nine_slice", "width": %d, "height": %d, "border": %d, "stretch_inner": true}}}\n'
                % (SHADOW, SHADOW, SHADOW_BORDER))


if __name__ == "__main__":
    main()
