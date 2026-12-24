"""Builds features/foraging/src/main/resources/data/foraging/hunt_places.csv from a SkyHanni-REPO checkout (MIT).

    python tools/foraging/build_places.py <SkyHanni-REPO folder> <its commit>
"""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/foraging/src/main/resources/data/foraging/hunt_places.csv"
# The tag of a node, which is our name for it too, and the graph it is in.
KINDS = (("hideonleaf", "GALATEA"), ("hideonsun", "TORRHUS_CANYON"), ("honeyhive", "TORRHUS_CANYON"), ("hideyho", "SAFARI"),
         ("floor_drops", "SAFARI"))


def main():
    graphs, commit = Path(sys.argv[1]) / "constants/island_graphs", sys.argv[2]
    lines = [
        "# Where to look for Hideonleaf (Galatea), Hideonsun and Honeyhives (Torrhus Canyon), Hideyho and Floor Drops (Safari).",
        "# From tools/foraging/build_places.py: SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,",
        f"# constants/island_graphs/GALATEA.json, TORRHUS_CANYON.json and SAFARI.json, commit {commit},",
        "# MIT, Copyright (c) 2022 hannibal2, text in hunt_places.LICENSE.txt.",
        "# Changed: only the nodes with these five tags, one row each, y - 1 (the block of the feet, not of the eyes).",
        "# A node is where the mapper stood, beside the thing itself. Not checked in the game by us yet, and there may be more.",
        "# floor_drops: places the mapper marked for them. Not that a drop lies there now.",
        "what,x,y,z,note"]
    for what, graph in KINDS:
        nodes = json.loads((graphs / f"{graph}.json").read_text(encoding="utf-8"))
        rows = []
        for key in sorted(nodes, key=int):
            if what in nodes[key].get("Tags", []):
                x, y, z = (int(float(v)) for v in nodes[key]["Position"].split(":"))
                rows.append(f"{what},{x},{y - 1},{z},{graph} node {key}")
        print(what, len(rows))
        lines += rows
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
