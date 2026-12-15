import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

shots, out = map(Path, sys.argv[1:])
out.mkdir(exist_ok=True, parents=True)
families = [
    ("inter", "Inter (baseline)", "rsms/inter, OFL-1.1"),
    ("geist", "Geist", "Vercel, OFL-1.1"),
    ("manrope", "Manrope", "Mikhail Sharanda, OFL-1.1"),
    ("sora", "Sora", "Sora Project, OFL-1.1"),
    ("spacegrotesk", "Space Grotesk", "Florian Karsten, OFL-1.1"),
    ("exo2", "Exo 2", "Natanael Gama, OFL-1.1"),
]
grey = "#9A98B8"


def font(size, bold=False):
    try:
        return ImageFont.truetype("C:/Windows/Fonts/segoeui" + ("b" if bold else "") + ".ttf", size)
    except OSError:
        return ImageFont.load_default()


title, label, small = font(28, True), font(21, True), font(15)


def sheet(width, height):
    image = Image.new("RGB", (width, height), "#0E0D1A")
    return image, ImageDraw.Draw(image)


def load(family, kind):
    path, = shots.glob(f"[0-9][0-9][0-9][0-9]_font-{family}-{kind}.png")
    with Image.open(path) as image:
        return image.convert("RGB")


def comparison(heading, width, height):
    image, draw = sheet(width + 48, 56 + len(families) * (height + 12) + 12)
    draw.text((24, 28), heading, "white", title, anchor="lm")
    return image


def row(image, index, name, note, crops):
    draw = ImageDraw.Draw(image)
    y = 56 + index * (max(c.height for c in crops) + 12)
    if index:
        draw.line((24, y - 6, image.width - 25, y - 6), "#2A2840")
    draw.text((24, y), name, "white", label)
    draw.text((24, y + 32), note, grey, small)
    x = 24 + 200 + 12
    for crop in crops:
        image.paste(crop, (x, y))
        x += crop.width + 12


overview = comparison("Font candidates, round 3: same sample, in game at GUI scale 2",
                      200 + 244 + 350 + 612 + 36, 365)
closeups = comparison("Font candidates, round 3: tooltip close-ups at 3x", 200 + 12 + 978, 186)
for i, (family, name, note) in enumerate(families):
    hud = load(family, "hud")
    left = hud.crop((12, 12, 256, 216))
    right = hud.crop((640, 312, 840, 424))
    settings = load(family, "settings").crop((210, 40, 822, 405))
    tip = load(family, "tooltip")
    tooltip = tip.crop((322, 118, 672, 474))
    zoom = tip.crop((334, 160, 660, 222)).resize((978, 186), Image.Resampling.NEAREST)

    page, draw = sheet(24 + 612 + 16 + 978 + 24, 56 + 26 + 356 + 16 + 26 + 365 + 24)
    draw.text((24, 28), name, "white", title, anchor="lm")
    draw.text((40 + draw.textlength(name, title), 28), note, grey, small, anchor="lm")
    draw.text((page.width - 24, 28), "in game, GUI scale 2, TrueType provider, oversample 2",
              grey, small, anchor="rm")
    for y, items in [
        (56, [("HUD cards", left), ("HUD card", right), ("Tooltip", tooltip)]),
        (454, [("Settings rows", settings), ("Close-up 3x", zoom)]),
    ]:
        x = 24
        for caption, crop in items:
            draw.text((x, y), caption, grey, small)
            page.paste(crop, (x, y + 26))
            x += crop.width + 16
    page.save(out / f"font-{family}.png")
    row(overview, i, name, note, [left, tooltip, settings])
    row(closeups, i, name, note, [zoom])

overview.save(out / "font-overview.png")
closeups.save(out / "font-closeups.png")
