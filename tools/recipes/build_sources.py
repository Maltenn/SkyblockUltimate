"""python3 -I tools/recipes/build_sources.py NEU_CHECKOUT

Writes data/items/sources.tsv for the recipe book: where an item drops, what it is traded for and
where an NPC stands. Lines, tab-separated:
  M  mob  level  place  needs (joined by " | ")  drops (KEY:count@chance joined by ",")
  T  result:count  cost:count
  N  npc  island mode  x  y  z
Item keys match core's recipes.json (build_recipes.py). A chance is the text NEU gives, "" if none.
Source: https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT, Copyright (c) 2020 Moulberry.
"""
from collections import Counter
import json
from pathlib import Path
import re
import sys

from_here = str(Path(__file__).resolve().parent)
if from_here not in sys.path:
    sys.path.insert(0, from_here)  # python3 -I leaves the script's own folder out
from build_recipes import price_key, shard_keys, stack  # noqa: E402

# The island behind NEU's background picture of a mob. Sea creatures are fished in many places.
PLACES = {
    "hub": "Hub", "dungeon": "The Catacombs", "crimson_isle": "Crimson Isle", "combat_1": "Spider's Den",
    "combat_3": "The End", "foraging_1": "The Park", "foraging_2": "Galatea", "foraging_3": "Torrhus Canyon",
    "crystal_hollows": "Crystal Hollows", "rift": "The Rift", "dynamic": "Private Island",
    "mining_2": "Deep Caverns", "mining_3": "Dwarven Mines", "garden": "Garden", "fishing_1": "Backwater Bayou",
    "lotus_atoll": "Lotus Atoll", "mineshaft": "Glacite Mineshafts", "farming_1": "The Farming Islands",
    "winter": "Jerry's Workshop",
}

# NPCs that NEU still has where they stood before the new Hub (0.24.2, 2026-02-24) or an older island.
# One position each, for want of open data: Baker, Damia, Shen's Agent, the Hungry Hiker and Molbert: their Minecraft Wiki pages (Baker rev 894985) or docs/game/guides.
# The Carnival (Chantelle and Doug belong to it) and Hootie: SkyHanni-REPO (MIT) cf1cf3a7, island_graphs/HUB.json;
# docs/game/guides/events-calendar.md has the same Carnival. Drop a line once NEU has the new place.
MOVED = {
    ("hub", "Baker (NPC)"): (-37, 69, 16),
    ("hub", "Carnival Cowboy (NPC)"): (-104, 71, 38),
    ("hub", "Carnival Fisherman (NPC)"): (-81, 73, 29),
    ("hub", "Carnival Leader (NPC)"): (-89, 72, 10),
    ("hub", "Carnival Pirateman (NPC)"): (-107, 74, 28),
    ("hub", "Chantelle (NPC)"): (-84, 72, 11),
    ("hub", "Damia (NPC)"): (-16, 55, -10),
    ("hub", "Doug (NPC)"): (-78, 70, 22),
    ("hub", "Hootie (NPC)"): (11, 74, -65),
    ("hub", "Shen's Agent (NPC)"): (6, 53, -15),
    ("farming_1", "Hungry Hiker (NPC)"): (269, 48, -480),
    ("foraging_1", "Molbert (NPC)"): (-465, 120, -42),
}


def plain(text):
    text = re.sub("§.", "", text).replace("\t", " ").replace("|", "/")
    return re.sub(r"\s+", " ", text).strip()


def main(root):
    if not (root / "LICENSE").read_text(encoding="utf8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    items = {f.stem: json.loads(f.read_text(encoding="utf8")) for f in sorted((root / "items").glob("*.json"))}
    books = {k for k, v in items.items() if v.get("itemid") == "minecraft:enchanted_book" and ";" in k}
    shards = shard_keys(root)
    mobs, trades, npcs, unknown = {}, set(), set(), Counter()

    def key(value):
        name, count = stack(value)
        return f"{price_key(name, books, shards)}:{count}"

    for stem, item in items.items():
        if "island" in item and "x" in item and "(NPC)" in item.get("displayname", "") or stem.endswith("_NPC") and "x" in item:
            name = plain(item["displayname"])
            place = MOVED.get((item["island"], name)) or tuple(int(item[a]) for a in "xyz")
            npcs.add(("N", name, item["island"], *map(str, place)))
        for recipe in item.get("recipes", []):
            if recipe["type"] == "trade":
                trades.add(("T", key(recipe["result"]), key(recipe["cost"])))
            if recipe["type"] != "drops":
                continue
            fished = stem.endswith("_SC")
            panorama = recipe.get("panorama")
            if panorama and panorama not in PLACES:
                unknown[panorama] += 1
            needs = [plain(line).lstrip("- ") for line in recipe.get("extra") or []]
            needs = [n for n in needs if n and n.rstrip(":") != "Requirements"]
            drops = []
            for drop in recipe["drops"]:
                drop = {"id": drop} if isinstance(drop, str) else drop
                try:
                    chance = plain(str(drop.get("chance") or "")).replace(",", "").replace("@", "")
                    drops.append(f"{key(drop['id'])}@{chance}")
                except ValueError as error:
                    print("skipped", stem, error)
            name = plain(recipe["name"])
            row = ("M", name, str(recipe.get("level") or 0),
                   "Fishing" if fished and panorama == "hub" else PLACES.get(panorama, ""), " | ".join(needs))
            mobs.setdefault(row, [])
            mobs[row] += [d for d in drops if d not in mobs[row]]
    folder = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items"
    lines = ["# tools/recipes/build_sources.py. Source: NotEnoughUpdates-REPO (MIT), see sources.LICENSE.txt"]
    lines += ["\t".join((*row, ",".join(drops))) for row, drops in sorted(mobs.items())]
    lines += ["\t".join(row) for row in sorted(trades)]
    lines += ["\t".join(row) for row in sorted(npcs)]
    (folder / "sources.tsv").write_text("\n".join(lines) + "\n", encoding="utf8")
    notice = (folder / "minions.LICENSE.txt").read_text(encoding="utf8").split("\n\n", 1)[1]
    (folder / "sources.LICENSE.txt").write_text(
        "The mob drops, trades and NPC places in sources.tsv come from the NotEnoughUpdates item data repository\n"
        "(https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO), under this licence:\n\n" + notice, encoding="utf8")
    print(len(mobs), "mobs", len(trades), "trades", len(npcs), "npcs", dict(unknown))


if __name__ == "__main__":
    main(Path(sys.argv[1]))
