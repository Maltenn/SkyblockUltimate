"""Builds features/foraging/src/main/resources/data/foraging/trees.csv: where Fig and Mangrove Trees stand on Galatea.

    python tools/foraging/build_trees.py <Skyblock21 folder> <its commit> <SkyHanni-REPO folder> <its commit>
"""
import json
import math
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/foraging/src/main/resources/data/foraging/trees.csv"
# A Tree Protection Order this close stands at the tree.
ORDER = 8.5
# How much worse a block higher or lower is than one aside, to choose where to stand.
HEIGHT = 1.5


def main():
    source, commit, repo, repo_commit = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3]), sys.argv[4]
    trees = json.loads((source / "src/main/resources/assets/skyblock21/tree_locations.json").read_text(encoding="utf-8"))
    nodes = json.loads((repo / "constants/island_graphs/GALATEA.json").read_text(encoding="utf-8"))
    # The mapper's eyes; the feet are one lower, as in tools/world/build_ways.py.
    ground = [(int(float(x)), int(float(y)) - 1, int(float(z))) for x, y, z in (n["Position"].split(":") for n in nodes.values())]
    guarded = set()
    for node in nodes.values():
        if "tree_protection_order" in node.get("Tags", []):
            x, _, z = (float(v) for v in node["Position"].split(":"))
            away, index = min((math.hypot(t["x"] - x, t["z"] - z), i) for i, t in enumerate(trees))
            if away <= ORDER:
                guarded.add(index)
    lines = [
        "# Fig and Mangrove Trees on Galatea, by the lowest log of the trunk.",
        "# From tools/foraging/build_trees.py: Skyblock21 by sme6en, https://github.com/sme6en/Skyblock21,",
        f"# src/main/resources/assets/skyblock21/tree_locations.json, commit {commit}, LGPL-3.0.",
        "# Changed: one row each, without the top. sx, sy, sz: the known ground nearest to the tree, where a way there ends.",
        "# guarded: a Tree Protection Order stands there. Both from SkyHanni-REPO,",
        f"# https://github.com/SkyHanniStudios/SkyHanni-REPO, constants/island_graphs/GALATEA.json, commit {repo_commit},",
        "# MIT, Copyright (c) 2022 hannibal2. Licences: trees.LICENSE.txt. Not checked in the game by us, and there may be more.",
        "kind,size,x,y,z,sx,sy,sz,guarded"]
    for index, tree in enumerate(trees):
        stand = min(ground, key=lambda at: math.hypot(at[0] - tree["x"], at[2] - tree["z"], HEIGHT * (at[1] - tree["y"])))
        lines.append(",".join(map(str, ("mangrove" if tree["isMangrove"] else "fig", "big" if tree["isBigTree"] else "small",
                                       tree["x"], tree["y"], tree["z"], *stand, "yes" if index in guarded else "no"))))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(trees), "trees,", len(guarded), "guarded")


if __name__ == "__main__":
    main()
