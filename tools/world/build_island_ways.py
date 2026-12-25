"""The way on foot to each island, for players without its warp (features/world IslandWays).

python tools/world/build_island_ways.py <SkyHanni-REPO folder> <its commit>

Places are from the island graphs of a SkyHanni-REPO checkout (MIT), what opens an island from
docs/game/guides/islands-and-travel-scrolls.md. Same input, same bytes.
"""
import json
import sys
from pathlib import Path

from build_areas import feet, name
from build_ways import GRAPHS, ISLANDS, REPO

OUT = Path(__file__).resolve().parents[2] / "features/world/src/main/resources/data/world/island_ways.csv"
# island, island before it, node there (a launch pad has the name of its destination), our label, skill, level, what else it asks for
WAYS = [
    ("farming_islands", "hub", "THE_FARMING_ISLANDS", "Pad to The Barn", "Farming", 1, ""),
    ("the_park", "hub", "THE_PARK", "Pad to The Park", "Foraging", 1, "the Lumber Jack's quest"),
    ("galatea", "the_park", "Jungle Island", "Jungle Island", "Foraging", 12, ""),
    ("torrhus_canyon", "galatea", "TORRHUS_CANYON", "Pad to Torrhus Canyon", "", 0, "Heart of the Forest 4"),
    ("safari", "torrhus_canyon", "SAFARI", "Pad to Critter Safari", "Hunting", 15, "a Safari Ticket"),
    ("gold_mine", "hub", "GOLD_MINES", "Pad to Golemforge", "", 0, "a Smelting Talisman for Smelter Sienna"),
    ("deep_caverns", "gold_mine", "DEEP_CAVERNS", "Pad to Deep Caverns", "", 0, "Golemforge Chapter 3"),
    ("dwarven_mines", "deep_caverns", "Rhys", "Rhys", "", 0, "Deep Caverns Chapter 4"),
    ("crystal_hollows", "dwarven_mines", "CRYSTAL_HOLLOWS", "Pad to Crystal Hollows", "", 0, "Heart of the Mountain 4 and a pass from Gwendolyn"),
    ("spiders_den", "hub", "SPIDER_DEN", "Pad to Spider's Den", "Combat", 1, ""),
    ("the_end", "spiders_den", "THE_END", "Pad to The End", "Combat", 12, ""),
    ("crimson_isle", "spiders_den", "CRIMSON_ISLE", "Pad to Crimson Isle", "Combat", 22, ""),
    ("dungeon_hub", "hub", "DUNGEON_HUB", "Portal to Dungeon Hub", "", 0, ""),
    ("backwater_bayou", "hub", "BACKWATER_BAYOU", "Ship to Backwater Bayou", "", 0, "the Rusty Ship Engine from the Fishing Outpost"),
    ("lotus_atoll", "hub", "LOTUS_ATOLL", "Ship to Lotus Atoll", "Fishing", 10, "a Busted Belt Buckle"),
    ("the_rift", "hub", "Rift", "Rift Portal", "", 0, "SkyBlock Level 12 and an infusion"),
]
# The graph has two signs for Jungle Island. This one is where the pads of the Park arrive.
CHOSEN = {"Jungle Island": "teleport_pad"}


def main(folder, commit):
    rows = []
    for island, before, node, label, skill, level, other in WAYS:
        found = []
        for file in ISLANDS[before]:
            nodes = json.loads((Path(folder) / GRAPHS / f"{file}.json").read_text(encoding="utf-8"))
            found += [feet(n) for n in nodes.values() if name(n) == node and (node != node.upper() or "jump_pad" in n["Tags"])
                      and CHOSEN.get(node, "") in " ".join(n.get("Tags", ()))]
        if len(found) != 1:
            raise ValueError(f"{node} on {before}: {found}")
        if len(label) > 24:
            raise ValueError(f"The guide line cuts {label}")
        rows.append(",".join([island, before, label, " ".join(map(str, found[0])), skill, str(level or ""), other]))
    head = [f"SkyHanni-REPO, {REPO}, {GRAPHS}/*.json,",
            f"commit {commit}, MIT, Copyright (c) 2022 hannibal2 (area_places.LICENSE.txt).",
            "Built by tools/world/build_island_ways.py. Only the positions are theirs, at foot height. Not checked live by us.",
            "before: the island the way starts on. skill, level and other: what opens the island, from our travel guide."]
    OUT.write_text("\n".join([*(f"# {line}" for line in head), "island,before,label,at,skill,level,other", *rows]) + "\n",
                   encoding="utf-8", newline="\n")
    print(len(rows))


if __name__ == "__main__":
    main(*sys.argv[1:3])
