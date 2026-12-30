"""python3 -I tools/recipes/build_recipes.py NEU_CHECKOUT

Preserve books (ENCHANTMENT_NAME_LEVEL), shards (SHARD_NAME), TYPE;tier pets and pseudo-items like
SKYBLOCK_PELT. Restore NEU's '-' escape for ':', extract SKYBLOCK_COIN as
currency. Rows are kind, output pair, input triples (zero-based grid slot),
coins, seconds, location, requirement. Missing optional fields are null.
"""
from collections import Counter
from decimal import Decimal
import json
from pathlib import Path
import re
import sys

GRID = [row + col for row in "ABC" for col in "123"]


def stack(value):
    name, _, amount = value.partition(":")
    number = Decimal(amount or "1")
    if not name or number != int(number) or number <= 0:
        raise ValueError(value)
    return [name.replace("-", ":"), int(number)]


def convert(item, recipe, kind):
    coins = recipe.get("coins", 0)
    where = None
    if kind == "npc_shop":
        inputs = recipe["cost"]
        output = stack(recipe["result"])
        where = re.sub("§.", "", item["displayname"]).strip()
    elif kind == "katgrade":
        inputs = [recipe["input"], *recipe["items"]]
        output = stack(recipe["output"])
    else:
        inputs = ([recipe.get(k) for k in GRID] if kind == "crafting" else recipe["inputs"])
        output = stack(recipe.get("overrideOutputId") or item["internalname"])
        output[1] = recipe.get("count", 1)
    parts = []
    for slot, value in enumerate(inputs):
        if not value:
            continue
        if value.startswith("SKYBLOCK_COIN:"):
            # Express fractional shop prices as the smallest exact whole-coin bundle.
            amount = Decimal(value.split(":")[1])
            numerator, denominator = amount.as_integer_ratio()
            if denominator > 1:
                assert len(inputs) == 1 and not coins
                output[1] *= denominator
            coins += numerator
            continue
        name, count = stack(value)
        parts.append([name, count, slot])
    if output[0] == "SKYBLOCK_COIN" or not (parts or coins or kind == "npc_shop"):
        raise ValueError(output)
    return [kind, output, parts, coins, recipe.get("duration", recipe.get("time")),
            where, hotm(item, output[0]) if kind == "forge" else recipe.get("requirement")]


# Shop prices NEU still has from before a patch: (item, NEU's coins) to the coins of now.
# Beginner Fishing Sack: 100 since the Fishing Outpost, wiki revision 896181 (docs/game/guides/fishing-outpost-chapters.md).
# Abiphone Basic at Alda: 100,000 on her wiki page and the phone's, checked 2026-12-25.
SHOP_FIXES = {("BEGINNER_FISHING_SACK", 250): 100, ("ABIPHONE_BASIC", 5000): 100_000}

# What a shop asks for under a wrong name in NEU: (item, NEU's part) to the part of the wiki's shop table.
# Golemsmith Gertrude's pets take a Golemheart, which is nine of the chambers NEU names (docs/game/guides/mining-chapters.md).
SHOP_PARTS = {(pet + "GOLEM;0", "GOLEMHEART_CHAMBER"): "GOLEMHEART" for pet in ("", "COPPER_")}

# Recipes the game took away and NEU still has, as (kind, start of the output). Fishing Minions gave way to one minion
# per catch in 0.28 (wiki, Fishing Minion); the Crystal Hollows scroll left the Forge in 0.17.3 (docs/game/guides/forge.md).
GONE = (("crafting", "FISHING_GENERATOR_"), ("forge", "CRYSTAL_HOLLOWS_TRAVEL_SCROLL"))

# Kat's prices NEU still has from before 0.23.1: (pet, NEU's coins) to the coins of now. The wiki pages Zombie Pet and
# Silverfish Pet, read 2026-12-28, ask what every pet of their group costs: 500, 2,500, 5,000 and 10,000.
KAT_FIXES = {("SILVERFISH;2", 1000): 2500, ("ZOMBIE;2", 1000): 2500, ("ZOMBIE;3", 2500): 5000, ("ZOMBIE;4", 5000): 10000}

# Pieces a forge recipe needs since a patch and NEU's does not have yet: item to [part, amount].
# Mithril equipment: the matching Speckled piece since 0.28, wiki revision 904510 (docs/game/guides/forge.md).
FORGE_FIXES = {"MITHRIL_" + piece: ["SPECKLED_" + piece, 1] for piece in ("NECKLACE", "CLOAK", "BELT", "GAUNTLET")}

# Heart of the Mountain tier of a forge recipe where NEU's "Requires: HotM n" is missing or wrong, checked 2026-12-25:
# the item's own wiki page and docs/game/guides/forge.md. NEU's lore of the Mithril pieces says 2 as well.
# Sources disagree about the Drill Motor (NEU and Fandom 3, the wiki 2), and only the guide has the four Perfect gems at 7.
HOTM = {
    **{"MITHRIL_" + piece: 2 for piece in ("NECKLACE", "CLOAK", "BELT", "GAUNTLET")},
    **{"PERFECT_" + gem + "_GEM": 7 for gem in ("ONYX", "CITRINE", "AQUAMARINE", "PERIDOT")},
    "GOLDEN_PLATE": 3, "DRILL_ENGINE": 2, "PERFECT_JASPER_GEM": 5, "PRECURSOR_DRONE;4": 4, "BASE_CAMP_TRAVEL_SCROLL": 7}


def hotm(item, key):
    """What the Forge asks of the player. Collections some recipes also need are not in here."""
    said = re.search(r"HotM (\d+)", item.get("crafttext", ""))
    tier = HOTM.get(key) or (int(said[1]) if said else None)
    if tier is None:
        print("no HotM tier for", key)
    return tier and f"Needs HotM {tier}"


# Since 0.28 these take Enchanted Sponge: the wiki counts 14,080 Sponge for the whole line, with the 64 the Artifact takes
# (docs/game/guides/accessories.md). item: (old plain part, what lies in each of the eight outer slots)
AROUND = [0, 1, 2, 3, 5, 6, 7, 8]
CRAFT_FIXES = {"SEA_CREATURE_TALISMAN": ("SPONGE", ["ENCHANTED_SPONGE", 1], None),
               "SEA_CREATURE_RING": ("SPONGE", ["ENCHANTED_SPONGE", 2], "SEA_CREATURE_TALISMAN")}


def gone(row):
    return any(row[0] == kind and row[1][0].startswith(start) for kind, start in GONE)


def fix(row):
    """Correct what NEU still has from before a patch. Does nothing once NEU has it too."""
    kind, output, parts = row[:3]
    if kind == "npc_shop":
        row[3] = SHOP_FIXES.get((output[0], row[3]), row[3])
        for part in parts:
            part[0] = SHOP_PARTS.get((output[0], part[0]), part[0])
    if kind == "katgrade":
        row[3] = KAT_FIXES.get((output[0], row[3]), row[3])
    old = CRAFT_FIXES.get(output[0]) if kind == "crafting" else None
    if old and old[0] in (part[0] for part in parts):
        middle = [[old[2], 1, 4]] if old[2] else []
        row[2] = parts = sorted([[*old[1], slot] for slot in AROUND] + middle, key=lambda part: part[2])
    missing = FORGE_FIXES.get(output[0]) if kind == "forge" else None
    if missing and missing[0] not in (part[0] for part in parts):
        parts.append([*missing, len(parts)])
    return row


def shard_keys(root):
    """NEU names a shard by its attribute, the Bazaar by an id of its own."""
    rows = json.loads((root / "constants/attribute_shards.json").read_text(encoding="utf8"))["attributes"]
    return {row["internalName"]: row["bazaarName"] for row in rows if row["bazaarName"].strip()}


def price_key(key, books, shards):
    if key in shards:
        return shards[key]
    # Older NEU books share the semicolon syntax with pets and potions.
    return "ENCHANTMENT_" + key.replace(";", "_") if key in books else key


def build(root):
    notice = (root / "LICENSE").read_text(encoding="utf8")
    if not notice.startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    skipped = Counter()
    rows = []
    books = set()
    shards = shard_keys(root)
    for file in sorted((root / "items").glob("*.json"), key=lambda f: f.name):
        raw = file.read_text(encoding="utf8")
        if re.search(r'(?i)copyright|licen[sc]e|"notice"', raw):
            raise ValueError(f"Review notice in {file}")
        item = json.loads(raw)
        if item.get("itemid") == "minecraft:enchanted_book" and ";" in file.stem:
            books.add(file.stem)
        recipes = list(item.get("recipes", []))
        if item.get("recipe"):
            recipes.insert(0, dict(item["recipe"], type="crafting"))
        for recipe in recipes:
            kind = recipe["type"]
            if kind not in ("crafting", "forge", "npc_shop", "katgrade"):
                skipped[kind] += 1
                continue
            try:
                row = fix(convert(item, recipe, kind))
                if gone(row):
                    skipped["gone"] += 1
                else:
                    rows.append(row)
            except (KeyError, ValueError) as error:
                skipped["invalid " + kind] += 1
                print(file.name, error)
    target = Path(__file__).resolve().parents[2] / "core/src/main/resources/skyblockultimate/recipes.json"
    for row in rows:
        for part in [row[1], *row[2]]:
            part[0] = price_key(part[0], books, shards)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(json.dumps(dict(notice=notice, recipes=rows), separators=(",", ":")).encode())
    print(len(rows), Counter(r[0] for r in rows), "skipped", skipped, target.stat().st_size, "bytes")


if __name__ == "__main__":
    build(Path(sys.argv[1]))
