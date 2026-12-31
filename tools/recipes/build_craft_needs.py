"""python3 -I tools/recipes/build_craft_needs.py NEU_CHECKOUT ITEMS COLLECTIONS

Writes data/items/craft_needs.tsv: the collection tier or Slayer level that opens each recipe of recipes.json (run
build_recipes.py first). ITEMS and COLLECTIONS are Hypixel's public /v2/resources/skyblock/items and /collections.
Hypixel's own list of what a tier unlocks wins; NotEnoughUpdates-REPO (MIT) adds what it calls by another name (gems, the
Forge) and the Slayer levels. The Forge's Heart of the Mountain tier stands in recipes.json. An item that is in neither
list needs nothing, or nobody wrote it down: the game's own recipe page is always right.
"""
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/items/src/main/resources/data/items/craft_needs.tsv"
ROMAN = {"I": 1, "V": 5, "X": 10}


def roman(text):
    total = 0
    for this, after in zip(text, text[1:] + " "):
        total += -ROMAN[this] if ROMAN.get(after, 0) > ROMAN[this] else ROMAN[this]
    return total


def named(root, items):
    """What Hypixel's rewards call an item, to its ids. A name can belong to several."""
    found = {}
    for item in items:
        found.setdefault(re.sub("§.", "", item["name"]), []).append(item["id"])
    for shard in json.loads((root / "constants/attribute_shards.json").read_text(encoding="utf8"))["attributes"]:
        found.setdefault(shard["displayName"] + " Shard", []).append(shard["bazaarName"])
    return found


def book(name):
    match = re.fullmatch(r"Enchanted Book \((.+) ([IVX]+)\)", name)
    if not match:
        return []
    key = match[1].upper().replace(" ", "_") + "_" + str(roman(match[2]))
    return ["ENCHANTMENT_" + key, "ENCHANTMENT_ULTIMATE_" + key]


def hypixel(collections, names):
    """Item to the lowest tier that unlocks it."""
    found = {}
    for section in collections.values():
        for collection in section["items"].values():
            for tier in collection["tiers"]:
                for reward in tier["unlocks"]:
                    name = reward.removesuffix(" Recipe")
                    if name == reward:
                        continue
                    for key in names.get(name, []) + book(name):
                        found.setdefault(key, (collection["name"], tier["tier"]))
    return found


def build(root, items, collections):
    recipes = json.loads((ROOT / "core/src/main/resources/skyblockultimate/recipes.json").read_text(encoding="utf8"))["recipes"]
    amounts = {c["name"]: (section["name"], {t["tier"]: t["amountRequired"] for t in c["tiers"]})
               for section in collections.values() for c in section["items"].values()}
    lists = hypixel(collections, named(root, items))
    rows = []
    for key in sorted({row[1][0] for row in recipes if row[0] in ("crafting", "forge")}):
        file = root / "items" / (key.replace(":", "-") + ".json")
        said = json.loads(file.read_text(encoding="utf8")).get("crafttext", "") if file.exists() else ""
        text = re.match(r"Requires:? (.+?) ([IVX]+)(?: &.*)?$", said)
        need = lists.get(key) or text and (text[1], roman(text[2]))
        if text and need != (text[1], roman(text[2])):
            print(key, "Hypixel says", need, "NEU", said)
        if need and need[1] not in amounts.get(need[0], ("", {}))[1]:
            print("left out", key, said)  # A collection without that tier: one of the two is out of date.
        elif need:
            category, tiers = amounts[need[0]]
            rows.append(["collection", key, need[0], category, need[1], tiers[need[1]]])
        slayer = re.match(r"Requires:? (Zombie|Spider|Wolf|Enderman|Blaze|Vampire) Slayer (\d+)$", said)
        if slayer:
            rows.append(["slayer", key, slayer[1], slayer[2]])
    head = ("# collection <tab> item <tab> collection <tab> category <tab> tier <tab> amount; slayer <tab> item <tab> boss <tab> level\n"
            "# Built by tools/recipes/build_craft_needs.py from Hypixel's public collection list and NotEnoughUpdates-REPO (MIT).\n")
    OUT.write_text(head + "".join("\t".join(map(str, row)) + "\n" for row in rows), encoding="utf8", newline="\n")
    print(len(rows), "rows", OUT.stat().st_size, "bytes")


if __name__ == "__main__":
    def load(path):
        return json.loads(Path(path).read_text(encoding="utf8"))
    build(Path(sys.argv[1]), load(sys.argv[2])["items"], load(sys.argv[3])["collections"])
