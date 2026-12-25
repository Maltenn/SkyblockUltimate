"""Draws the signs Oxanium does not have (ticks, crosses, arrows, stars and a few shapes) and writes them as a small font.

The drawings are our own: plain strokes and corners in Oxanium's proportions (1,000 units, capitals 690 high,
strokes about 90 wide). The game loads the font beside Oxanium (`generateFontDefinitions` in platform/build.gradle)
and `UiFonts` reads from it which characters it has.

    python tools/fonts/symbols.py            writes platform/src/main/resources/assets/skyblockultimate/font/sbu/symbols.ttf

Needs fontTools.
"""
import math
from pathlib import Path

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen

OUT = Path(__file__).resolve().parents[2] / "platform/src/main/resources/assets/skyblockultimate/font/sbu/symbols.ttf"
MIDDLE = 335  # where Oxanium's plus and hyphen sit
LINE = 92
HEAVY = 128


def area(points):
    return sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(points, points[1:] + points[:1])) / 2


def solid(points):
    """A filled outline: clockwise, as TrueType wants, so overlapping parts add up."""
    return points if area(points) < 0 else points[::-1]


def hole(points):
    return solid(points)[::-1]


def stroke(points, width, closed=False):
    """A line of even width with sharp corners and square ends."""
    half = width / 2
    count = len(points)
    left, right = [], []
    for i, (x, y) in enumerate(points):
        before = points[i - 1] if i > 0 or closed else None
        after = points[(i + 1) % count] if i < count - 1 or closed else None
        normals = []
        for a, b in ((before, (x, y)), ((x, y), after)):
            if a is not None and b is not None:
                length = math.dist(a, b)
                normals.append((-(b[1] - a[1]) / length, (b[0] - a[0]) / length))
        nx = sum(n[0] for n in normals) / len(normals)
        ny = sum(n[1] for n in normals) / len(normals)
        reach = half / (nx * nx + ny * ny)
        left.append((x + nx * reach, y + ny * reach))
        right.append((x - nx * reach, y - ny * reach))
    if closed:
        inner, outer = sorted((left, right), key=lambda p: abs(area(p)))
        return [solid(outer), hole(inner)]
    return [solid(left + right[::-1])]


def turned(contours, degrees, cx, cy=MIDDLE):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return [[(cx + (x - cx) * c - (y - cy) * s, cy + (x - cx) * s + (y - cy) * c) for x, y in line] for line in contours]


def ring_points(cx, cy, r, count, start=90.0):
    return [(cx + r * math.cos(math.radians(start + 360 * i / count)), cy + r * math.sin(math.radians(start + 360 * i / count)))
            for i in range(count)]


def tick(width):
    return stroke([(70, 345), (230, 175), (540, 520)], width)


def cross(width):
    return stroke([(90, 125), (510, 545)], width) + stroke([(90, 545), (510, 125)], width)


def arrow():
    return stroke([(70, MIDDLE), (560, MIDDLE)], LINE) + stroke([(370, 125), (580, MIDDLE), (370, 545)], LINE)


def heavy_arrow():
    return [solid([(60, MIDDLE - 65), (340, MIDDLE - 65), (340, MIDDLE + 65), (60, MIDDLE + 65)]),
            solid([(320, 95), (600, MIDDLE), (320, 575)])]


def star():
    outer = ring_points(340, 320, 330, 5)
    inner = ring_points(340, 320, 150, 5, 126)
    return [solid([p for pair in zip(outer, inner) for p in pair])]


def triangle(size=1.0):
    return [solid([(320 - 200 * size, MIDDLE - 250 * size), (320 + 230 * size, MIDDLE), (320 - 200 * size, MIDDLE + 250 * size)])]


def block(r):
    """Oxanium's round letters are squares with cut corners; so are our dots."""
    return ring_points(320, MIDDLE, r, 8, 22.5)


def around(back):
    points = [(320 + 215 * math.cos(math.radians(a)), MIDDLE + 215 * math.sin(math.radians(a))) for a in range(20, -271, -45)]
    # The arrow head at the open end, pointing on around the circle.
    drawn = stroke(points, LINE)
    end = points[-1]
    drawn.append(solid([(end[0] + 10, end[1] + 150), (end[0] + 190, end[1]), (end[0] + 10, end[1] - 150)]))
    return [[(640 - x, y) for x, y in line[::-1]] for line in drawn] if back else drawn


def warning():
    out = stroke([(360, 610), (650, 75), (70, 75)], LINE, closed=True)
    out.append(solid([(318, 430), (402, 430), (388, 250), (332, 250)]))
    out.append(solid([(320, 150), (400, 150), (400, 215), (320, 215)]))
    return out


def wave(y):
    return stroke([(60, y - 45), (190, y + 45), (330, y - 45), (460, y + 45)], 76)


def chevron():
    return stroke([(90, 130), (240, MIDDLE - 60), (90, 420)], 80)


GLYPHS = {
    "✓": (tick(LINE), 610), "✔": (tick(HEAVY), 610),
    "✗": (cross(LINE), 600), "✘": (cross(HEAVY), 600), "✖": (cross(HEAVY), 600), "❌": (cross(HEAVY), 600),
    "→": (arrow(), 680), "←": (turned(arrow(), 180, 340), 680),
    "↑": (turned(arrow(), 90, 340), 680), "↓": (turned(arrow(), -90, 340), 680),
    "↗": (turned(arrow(), 45, 340), 680), "↖": (turned(arrow(), 135, 340), 680),
    "↙": (turned(arrow(), -135, 340), 680), "↘": (turned(arrow(), -45, 340), 680),
    "➜": (heavy_arrow(), 660), "➡": (heavy_arrow(), 660),
    "★": (star(), 680), "⭐": (star(), 680),
    "▶": (triangle(), 620), "◀": (turned(triangle(), 180, 310), 620),
    "▲": (turned(triangle(), 90, 320), 640), "▼": (turned(triangle(), -90, 320), 640),
    "▸": ([[(x - 80, y) for x, y in line] for line in triangle(0.68)], 460),
    "●": ([solid(block(235))], 640), "○": (stroke(block(200), 80, closed=True), 640),
    "◆": ([solid([(320, 620), (605, MIDDLE), (320, 50), (35, MIDDLE)])], 640),
    "›": (chevron(), 340), "‹": ([[(340 - x, y) for x, y in line[::-1]] for line in chevron()], 340),
    "↻": (around(False), 640), "↺": (around(True), 640),
    "⚠": (warning(), 720), "≈": (wave(245) + wave(425), 520),
}


def main():
    names = {".notdef": ([], 600)}
    names.update({f"u{ord(c):04X}": drawn for c, drawn in GLYPHS.items()})
    glyphs, metrics = {}, {}
    for name, (contours, advance) in names.items():
        pen = TTGlyphPen(None)
        for line in contours:
            points = [(round(x), round(y)) for x, y in line]
            pen.moveTo(points[0])
            for point in points[1:]:
                pen.lineTo(point)
            pen.closePath()
        glyphs[name] = pen.glyph()
        metrics[name] = (advance, min((round(x) for line in contours for x, _ in line), default=0))
    font = FontBuilder(1000, isTTF=True)
    font.setupGlyphOrder(list(names))
    font.setupCharacterMap({ord(c): f"u{ord(c):04X}" for c in GLYPHS})
    font.setupGlyf(glyphs)
    font.setupHorizontalMetrics(metrics)
    font.setupHorizontalHeader(ascent=790, descent=-210)
    font.setupNameTable({"familyName": "Skyblock Ultimate Symbols", "styleName": "Regular"})
    font.setupOS2(sTypoAscender=790, sTypoDescender=-210, usWinAscent=790, usWinDescent=210)
    font.setupPost()
    font.updateHead(created=0, modified=0)
    font.font.recalcTimestamp = False
    OUT.parent.mkdir(parents=True, exist_ok=True)
    font.save(OUT)


if __name__ == "__main__":
    main()
