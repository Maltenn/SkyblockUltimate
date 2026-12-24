"""Builds the positions in features/mining/src/main/resources/data/mining from two licensed sources.

    python tools/mining/build_places.py <sources folder>

The folder holds skyhanni-repo (SkyHanniStudios/SkyHanni-REPO, MIT) and Skyblocker-main (LGPL-3.0-or-later).
When either is updated, change the commits below. Writes commission_places.csv, monolith_spots.csv and
metal_chests.csv; their Crystal Hollows commission rows are ours and stay as they are.
"""
import heapq
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/mining/src/main/resources/data/mining"
SKYHANNI = "cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9"
SKYBLOCKER = "81d1d9e5020e764a5ace1268fc0979fb117786d7"
HEADER = "island,place,x,y,z,source,note"
MIT = f"""# https://github.com/SkyHanniStudios/SkyHanni-REPO, commit {SKYHANNI},
#   {{path}}
#   MIT, Copyright (c) 2022 hannibal2, text in {{name}}.LICENSE.txt"""
LGPL = f"""# https://github.com/SkyblockerMod/Skyblocker, commit {SKYBLOCKER},
#   {{path}}
#   Copyright the Skyblocker contributors, LGPL-3.0-or-later, notice in {{name}}.LICENSE.txt"""

# What the jobs at a place need: ore for "<Area> Mithril" and "<Area> Titanium", the mob for the slayer jobs.
AREAS = {"Cliffside Veins": "Mithril", "Lava Springs": "Mithril", "Rampart's Quarry": "Mithril",
         "Royal Mines": "Mithril", "Upper Mines": "Mithril", "Great Ice Wall": "Glacite Walker",
         "Goblin Burrows": "Goblin"}
NPCS = {"King": "King", "Lissandra": "Emissary Lissandra",
        **{n: n for n in ("Emissary " + e for e in ("Carlton", "Ceanna", "Wilson", "Lilith", "Fraiser", "Eliza"))}}
# Commissions ask for the first four gems and the metals. Gem veins (TunnelSpots.java) uses all ten gems.
GEMS = {**{g: g + " Gemstone" for g in ("Aquamarine", "Citrine", "Onyx", "Peridot", "Amber", "Amethyst", "Jade", "Ruby",
                                        "Sapphire", "Topaz")}, "Tungsten": "Tungsten", "Umber": "Umber"}
EMPTY = {"Royal Palace": "no job leads here", "Dwarven Base Camp": "no job leads here",
         "Glacite Glacite": "not in the source"}


class Graph:
    def __init__(self, path):
        self.file = path.name
        self.nodes = json.loads(path.read_text(encoding="utf-8"))
        self.links = defaultdict(dict)
        for key, node in self.nodes.items():
            for other, cost in node.get("Neighbours", {}).items():
                self.links[key][other] = cost
                self.links[other].setdefault(key, cost)

    def name(self, key):
        return re.sub("§.", "", self.nodes[key].get("Name", ""))

    def tagged(self, *tags):
        return [k for k, n in self.nodes.items() if set(tags) & set(n.get("Tags", []))]

    def cell(self, key):
        return tuple(int(float(v)) for v in self.nodes[key]["Position"].split(":"))

    def walk(self, starts):
        """Shortest way from the nearest start to every node: {node: (cost, start)}."""
        done, queue = {}, [(0, s, s) for s in starts]
        heapq.heapify(queue)
        while queue:
            cost, key, start = heapq.heappop(queue)
            if key in done:
                continue
            done[key] = cost, start
            for other, step in self.links[key].items():
                if other not in done:
                    heapq.heappush(queue, (cost + step, other, start))
        return done

    def areas(self, *tags):
        """The source marks both sides of every border, so a node belongs to the area node it is closest to."""
        return {k: self.name(start) for k, (_, start) in self.walk(self.tagged(*tags)).items()}


def write(name, comments, header, rows):
    text = "\n".join([*comments, header, *(",".join(map(str, r)) for r in rows)]) + "\n"
    (OUT / f"{name}.csv").write_text(text, encoding="utf-8", newline="\n")
    print(name, len(rows))


def commissions(mines, tunnels):
    inside = mines.areas("area")
    rows = []

    def add(place, graph, key):
        # A node is the block of the mapper's eyes. Ours are the blocks the feet are in, like the places a player teaches.
        x, y, z = graph.cell(key)
        rows.append(("mining_3", place, x, y - 1, z, "OPEN_DATA", f"{graph.file} node {key}"))

    for area, wanted in AREAS.items():
        nodes = [k for k, a in inside.items() if a == area]
        spots = [k for k in mines.tagged("grind_ores", "grind_mobs") if mines.name(k) == wanted and inside.get(k) == area]

        def far(key):
            ways = mines.walk([key])
            return sum(ways[k][0] for k in nodes), int(key)

        add(area, mines, min(spots, key=far))
    for place, name in NPCS.items():
        found = [(g, k) for g in (mines, tunnels) for k in g.tagged("mines_emissary") if g.name(k) == name]
        assert len(found) == 1, place
        add(place, *found[0])
    for gem, name in GEMS.items():
        for key in sorted(tunnels.tagged("grind_ores"), key=int):
            if tunnels.name(key) == name:
                add("Glacite " + gem, tunnels, key)
    for place, why in EMPTY.items():
        rows.append(("mining_3", place, "", "", "", "SEED", why))
    old = (OUT / "commission_places.csv").read_text(encoding="utf-8").splitlines()
    rows += [r.split(",", 6) for r in old if r.startswith("crystal_hollows,")]
    write("commission_places", [
        "# Dwarven Mines and Glacite Tunnels positions from tools/mining/build_places.py:",
        MIT.format(path="constants/island_graphs/DWARVEN_MINES.json and GLACITE_TUNNELS.json", name="commission_places"),
        "# Changed: only the nodes used, one row each. An area has the ore or mob node inside it with the shortest",
        "# average walk to the rest of the area. y - 1: the feet, not the mapper's eyes. No position was checked in the game by us yet."], HEADER, rows)


def monoliths(mines, skyblocker):
    path = "src/test/java/de/hysky/skyblocker/utils/waypoint/WaypointsTest.java"
    lines = (skyblocker / path).read_text(encoding="utf-8").splitlines()
    start = next(i for i, line in enumerate(lines) if "DARK_MONOLITHS_WAYPOINTS = " in line)
    names = mines.areas("area", "small_area")
    rows, used = [], defaultdict(int)
    for i in range(start + 1, len(lines)):
        spot = re.search(r"new BlockPos\((-?\d+), (-?\d+), (-?\d+)\)", lines[i])
        if not spot:
            break
        cell = tuple(map(int, spot.groups()))
        near = min(names, key=lambda k: sum((a - b) ** 2 for a, b in zip(mines.cell(k), cell)))
        place = names[near].replace("no_area", "Dwarven Mines")
        used[place] += 1
        rows.append(("mining_3", place + (f" {used[place]}" if used[place] > 1 else ""), *cell, "OPEN_DATA",
                     f"WaypointsTest.java line {i + 1}"))
    write("monolith_spots", [
        "# Places where a Dark Monolith can appear, from tools/mining/build_places.py. Positions:",
        LGPL.format(path=path + " (DARK_MONOLITHS_WAYPOINTS)", name="monolith_spots"),
        "# Area names, from the nearest node:",
        MIT.format(path="constants/island_graphs/DWARVEN_MINES.json", name="monolith_spots"),
        "# Changed: one row each, with a name. Not checked in the game by us yet, and there may be more places."],
        HEADER, rows)


def chests(repo, skyblocker):
    path = "src/main/java/de/hysky/skyblocker/skyblock/dwarven/MetalDetector.java"
    lines = (skyblocker / path).read_text(encoding="utf-8").splitlines()
    vector = re.compile(r"new Vec3i\((-?\d+), (-?\d+), (-?\d+)\)")
    # SkyHanni counts back from a corner that lies 5, 17, 5 from Skyblocker's centre.
    other = json.loads((repo / "constants/MetalDetectorChests.json").read_text(encoding="utf-8"))["locations"]
    both = {tuple(o - int(v) for o, v in zip((5, 17, 5), row.split(":"))) for row in other}
    keepers, spots = [], []
    for i, line in enumerate(lines, 1):
        found = vector.search(line)
        if not found:
            continue
        cell = tuple(map(int, found.groups()))
        keeper = re.search(r'"(\w+)", new Vec3i', line)
        note = f"MetalDetector.java line {i}"
        if keeper:
            keepers.append((keeper.group(1), *cell, note))
        elif re.match(r"\s*new Vec3i", line):
            spots.append(("chest", *cell, note + (" and SkyHanni" if cell in both else "")))
    assert len(keepers) == 4 and both <= {s[1:4] for s in spots}
    write("metal_chests", [
        "# Mines of Divan, from tools/mining/build_places.py. A keeper row leads from that Keeper to the centre,",
        "# a chest row from the centre to a place where a treasure chest can be.",
        LGPL.format(path=path, name="metal_chests"),
        "# Compared with (rows marked SkyHanni are in both):",
        MIT.format(path="constants/MetalDetectorChests.json", name="metal_chests"),
        "# Changed: one row each. Not checked in the game by us yet, and there may be more places."],
        "what,x,y,z,note", keepers + spots)


def main():
    sources = Path(sys.argv[1])
    repo, skyblocker = sources / "skyhanni-repo", sources / "Skyblocker-main"
    mines, tunnels = (Graph(repo / f"constants/island_graphs/{n}.json") for n in ("DWARVEN_MINES", "GLACITE_TUNNELS"))
    commissions(mines, tunnels)
    monoliths(mines, skyblocker)
    chests(repo, skyblocker)


if __name__ == "__main__":
    main()
