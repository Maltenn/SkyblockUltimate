"""Builds features/fishing/src/main/resources/data/fishing/fishing_places.csv from a SkyHanni-REPO checkout (MIT).

    python tools/fishing/build_places.py <SkyHanni-REPO folder> <its commit>
"""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/fishing/src/main/resources/data/fishing/fishing_places.csv"
# Our island id (api Islands.id) and their graph.
ISLANDS = (("hub", "HUB"), ("spiders_den", "SPIDER_DEN"), ("backwater_bayou", "BACKWATER_BAYOU"),
           ("crimson_isle", "CRIMSON_ISLE"), ("the_park", "THE_PARK"), ("jerrys_workshop", "WINTER"),
           ("lotus_atoll", "LOTUS_ATOLL"), ("torrhus_canyon", "TORRHUS_CANYON"))
KINDS = (("hotspot", "fishing_hotspot"), ("wormhole", "fishing_wormhole"))


def main():
    graphs, commit = Path(sys.argv[1]) / "constants/island_graphs", sys.argv[2]
    lines = [
        "# Where fishing hotspots and wormholes open.",
        "# From tools/fishing/build_places.py: SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,",
        f"# constants/island_graphs/ ({', '.join(graph + '.json' for _, graph in ISLANDS)}),",
        f"# commit {commit}, MIT, Copyright (c) 2022 hannibal2, text in fishing_places.LICENSE.txt.",
        "# Changed: only the nodes with these two tags, one row each, y - 1 (the block of the feet, not of the eyes).",
        "# Lotus Atoll wormholes keep their y: those nodes are at the water's surface, a block below the shore's.",
        "# A node is where the mapper stood, not the middle of the spot: four live Hub hotspots were 6 to 8 blocks from theirs.",
        "# Not checked in the game by us yet, and there may be more.",
        "kind,island,x,y,z,note"]
    tagged = 0
    for island, graph in ISLANDS:
        nodes = json.loads((graphs / f"{graph}.json").read_text(encoding="utf-8"))
        for kind, tag in KINDS:
            down = 0 if (kind, island) == ("wormhole", "lotus_atoll") else 1
            rows = []
            for key in sorted(nodes, key=int):
                if tag in nodes[key].get("Tags", []):
                    x, y, z = (int(float(v)) for v in nodes[key]["Position"].split(":"))
                    rows.append(f"{kind},{island},{x},{y - down},{z},{graph} node {key}")
            if rows:
                print(kind, island, len(rows))
            tagged += len(rows)
            lines += rows
    everywhere = sum(tag in node.get("Tags", []) for file in graphs.glob("*.json")
                     for node in json.loads(file.read_text(encoding="utf-8")).values() for _, tag in KINDS)
    if everywhere != tagged:
        raise ValueError(f"{everywhere - tagged} tagged nodes are on an island that is not listed here")
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
