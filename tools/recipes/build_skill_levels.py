"""python3 -I tools/recipes/build_skill_levels.py NEU_CHECKOUT CACHE_FOLDER

Writes data/items/skill_levels.tsv, what buying Alchemy and Carpentry levels rests on. Every row names its source:
- "Hypixel": https://api.hypixel.net/v2/resources/skyblock/skills, XP and coins of each level (downloaded into CACHE_FOLDER when missing)
- "NEU": NEU_CHECKOUT, https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT: item lore
- "Fandom <page>": a single fact stated on that page of https://hypixel-skyblock.fandom.com (CC BY-SA), checked by hand;
  the number is the revision that was read
Other wikis are no source: do not add a row from one. A brew whose XP or price has no source here is left out.
"""
import json
from pathlib import Path
import re
import subprocess
import sys
import urllib.request

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/items/src/main/resources/data/items/skill_levels.tsv"
HYPIXEL = "https://api.hypixel.net/v2/resources/skyblock/skills"
LAST = 50
TABLE = "Fandom Potions/Alchemy Experience 458749"
# The guide's own reading of a second page, which gives the price of one potion.
SECOND = "; price also SkyKings alchemy guide 2026-12-20, by docs/game/guides/cookies-bits-potions.md"

HEADER = """\
# What buying Alchemy and Carpentry levels rests on. Built by tools/recipes/build_skill_levels.py: edit that, not this.
# xp	level	XP for that level	coins it pays	source
# brew	potion	ingredient	added to	XP a bottle	first level	an NPC pays for three of that level and the next, - unknown	levels whose price two sources give	source
#   One ingredient serves three bottles. Glowstone raises the level and adds no XP.
# glow	levels it adds	item	source
# rule	name	value	source
"""

# Only what the page can put first: the quick ones, and two cheap ones for the low levels.
BREWS = [
    ("Speed", "ENCHANTED_SUGAR_CANE", "Awkward Potion", 15000, 5, "-,17499", "6", TABLE + SECOND),
    ("Weakness", "ENCHANTED_FERMENTED_SPIDER_EYE", "Water Bottle", 15000, 5, "-,38700", "6", TABLE + SECOND),
    ("Absorption", "ENCHANTED_GOLD_BLOCK", "Awkward Potion", 15000, 5, "-,26001", "-", TABLE),
    ("Rabbit", "ENCHANTED_RABBIT_FOOT", "Awkward Potion", 600, 3, "279", "-", TABLE),
    ("Healing", "ENCHANTED_MELON", "Awkward Potion", 250, 3, "66", "-", TABLE),
]


def levels(skills):
    """(XP, coins) of each level. Both skills must agree, because the file has one table for both."""
    tables = []
    for skill in ("ALCHEMY", "CARPENTRY"):
        rows, before = [], 0
        for number, level in enumerate(skills[skill]["levels"][:LAST], 1):
            coins = [int(m[1].replace(",", "")) for m in (re.fullmatch(r"\+([\d,]+) Coins", u) for u in level["unlocks"]) if m]
            if level["level"] != number or len(coins) != 1:
                raise ValueError(f"{skill} {number}: {level}")
            total = int(level["totalExpRequired"])
            rows.append((total - before, coins[0]))
            before = total
        if len(rows) != LAST:
            raise ValueError(f"{skill} has {len(rows)} levels")
        tables.append(rows)
    if tables[0] != tables[1]:
        raise ValueError("Alchemy and Carpentry differ")
    return tables[0]


def wisdom(lore):
    """What a Booster Cookie adds to every Wisdom."""
    for line in lore:
        match = re.search(r"\+(\d+)☯ on all ☯? ?Wisdom", re.sub("§.", "", line))
        if match:
            return int(match[1])
    raise ValueError("No Wisdom in the lore of the Booster Cookie")


def build(resource, neu, commit):
    source = f"Hypixel skills {resource['version']}"
    rows = [("xp", n, xp, coins, source) for n, (xp, coins) in enumerate(levels(resource["skills"]), 1)]
    for brew in BREWS:
        if not (neu / "items" / f"{brew[1]}.json").is_file():
            raise ValueError(f"No item {brew[1]}")
        rows.append(("brew", *brew))
    cookie = json.loads((neu / "items/BOOSTER_COOKIE.json").read_text("utf-8"))
    rows += [
        ("glow", 1, "GLOWSTONE_DUST", "Fandom Speed Potion 438699"),
        ("rule", "step_seconds", 20, "Fandom Brewing Stand 618680: one step of three bottles"),
        ("rule", "carpentry_percent", 3, "Fandom Carpentry 562697: of what an NPC pays for the ingredients"),
        ("rule", "cookie_wisdom", wisdom(cookie["lore"]), f"NEU BOOSTER_COOKIE {commit}"),
    ]
    return HEADER + "".join("\t".join(map(str, row)) + "\n" for row in rows)


def main():
    neu, cache = Path(sys.argv[1]), Path(sys.argv[2])
    file = cache / "skills.json"
    if not file.is_file():
        cache.mkdir(parents=True, exist_ok=True)
        with urllib.request.urlopen(HYPIXEL) as answer:
            file.write_bytes(answer.read())
    commit = subprocess.check_output(["git", "-C", neu, "rev-parse", "--short=8", "HEAD"], text=True).strip()
    OUT.write_text(build(json.loads(file.read_text("utf-8")), neu, commit), "utf-8", newline="\n")


if __name__ == "__main__":
    main()
