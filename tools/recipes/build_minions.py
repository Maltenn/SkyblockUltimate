"""python3 -I tools/recipes/build_minions.py NEU_CHECKOUT

Writes data/items/minions.tsv for the minion features: id, name, main product, per tier from I the
seconds between actions and the storage printed on the minion item, and what one harvest gives. The product is the material
of the tier I recipe (tier II where a minion cannot be crafted at I), the plain item it produces.
Source: https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT, Copyright (c) 2020 Moulberry.
"""
from collections import Counter, defaultdict
import json
from pathlib import Path
import re
import sys

# The recipe asks for another form or another drop than the minion stores.
PRODUCT = {
    "FLOWER_GENERATOR": "YELLOW_FLOWER",  # one of many flowers
    "SNOW_GENERATOR": "SNOW_BALL",  # the recipe takes blocks, digging snow gives balls
    # The recipe takes slayer drops, which these minions do not make.
    "REVENANT_GENERATOR": "ROTTEN_FLESH",
    "TARANTULA_GENERATOR": "STRING",
    "VOIDLING_GENERATOR": "OBSIDIAN",
}

# Main items in one harvest, 1 for the rest. Averages from the minion data of the Hypixel SkyBlock Wiki (2026-02-03);
# Slime and Magma Cube as in the income table of docs/game/guides/minions.md. That guide's cactus says 1, the wiki 3: 1.
# Logs give 4 and melons 5 with somebody home. Away, which is most of the day, a log minion collects 3 and a Melon
# Minion works at half speed (docs/game/guides/minions.md), so those stand here. 0: nobody tells what it makes.
HARVEST = {
    "CLAY": 4, "SNOW": 4, "GLOWSTONE": 3, "NETHER_WARTS": 2.5, "REDSTONE": 4.5, "LAPIS": 6, "MELON": 2.5,
    "CARROT": 3, "POTATO": 3, "COCOA": 3, "SUGAR_CANE": 3, "SUNFLOWER": 3, "MITHRIL": 2, "HARD_STONE": 2,
    "SLIME": 2, "MAGMA_CUBE": 2, "OAK": 3, "SPRUCE": 3, "BIRCH": 3, "DARK_OAK": 3, "ACACIA": 3, "JUNGLE": 3,
    "REVENANT": 3, "TARANTULA": 3.16, "VOIDLING": 2.42, "SVEN": 0,
}

# Seconds NEU has wrong: 30 on the wiki's Fishing Minion page and in the item data of Skysoft, 2026-12-25.
SECONDS = {("FISHING_GENERATOR", 12): "30"}


def main(root):
    if not (root / "LICENSE").read_text(encoding="utf8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    tiers = defaultdict(dict)
    names, products = {}, {}
    for file in sorted((root / "items").glob("*_GENERATOR_*.json")):
        found = re.fullmatch(r"(\w+_GENERATOR)_(\d+)", file.stem)
        if not found:
            continue
        base, tier = found[1], int(found[2])
        item = json.loads(file.read_text(encoding="utf8"))
        lore = "\n".join(re.sub("§.", "", line) for line in item["lore"])
        seconds = re.search(r"^Time Between Actions: ([\d,.]+)s$", lore, re.M)
        storage = re.search(r"^Max Storage: ([\d,]+)$", lore, re.M)
        tiers[base][tier] = (SECONDS.get((base, tier), seconds[1].replace(",", "")), storage[1].replace(",", ""))
        if tier > 2:
            continue
        names[base] = re.sub("§.", "", item["displayname"]).rsplit(" ", 1)[0]
        recipes = [item["recipe"]] if item.get("recipe") else []
        recipes += [r for r in item.get("recipes", []) if r["type"] == "crafting"]
        parts = Counter()
        for row in "ABC":
            for column in "123":
                name, _, count = (recipes[0].get(row + column, "") if recipes else "").partition(":")
                if name and "GENERATOR" not in name:
                    parts[name.replace("-", ":")] += int(count)
        if parts and base not in products:
            products[base] = parts.most_common(1)[0][0]
    products.update(PRODUCT)
    target = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/minions.tsv"
    unknown = HARVEST.keys() - {base.removesuffix("_GENERATOR") for base in tiers}
    if unknown:
        raise ValueError(f"No such minion: {unknown}")
    lines = ["# id\tname\tproduct\tseconds between actions by tier\tstorage by tier\titems in a harvest (tools/recipes/build_minions.py)"]
    for base, found in sorted(tiers.items()):
        if sorted(found) != list(range(1, len(found) + 1)):
            raise ValueError(f"Missing tier of {base}")
        fastest = float("inf")
        for tier in sorted(found):  # no tier is slower than the one before (NEU has a typo in Fishing X)
            fastest = min(fastest, float(found[tier][0]))
            found[tier] = (f"{fastest:g}", found[tier][1])
        lines.append("\t".join([base, names[base], products[base],
                                ",".join(found[t][0] for t in sorted(found)),
                                ",".join(found[t][1] for t in sorted(found)),
                                f"{HARVEST.get(base.removesuffix('_GENERATOR'), 1):g}"]))
    target.write_text("\n".join(lines) + "\n", encoding="utf8", newline="\n")
    print(len(tiers), "minions")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
