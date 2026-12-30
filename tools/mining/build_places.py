"""Builds the positions in features/mining/src/main/resources/data/mining from three licensed sources.

    python tools/mining/build_places.py <sources folder>

The folder holds skyhanni-repo (SkyHanniStudios/SkyHanni-REPO, MIT), Skyblocker-main (LGPL-3.0-or-later) and
coleweight-main (Ninjune/coleweight, MIT). When one is updated, change the commits below. Writes commission_places.csv, monolith_spots.csv,
metal_chests.csv and natural_veins.csv; their Crystal Hollows commission rows are ours and stay as they are.
"""
import heapq
import json
import math
import re
import sys
from collections import defaultdict
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/mining/src/main/resources/data/mining"
SKYHANNI = "cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9"
SKYBLOCKER = "a82a6ab47ce2d773e2fc79404b54d01f7ffc2804"
COLEWEIGHT = "c5ed23d0bb555ba87d0ea367cc7caaa85739e0f6"
HEADER = "island,place,x,y,z,source,note"
MIT = f"""# https://github.com/SkyHanniStudios/SkyHanni-REPO, commit {SKYHANNI},
#   {{path}}
#   MIT, Copyright (c) 2022 hannibal2, text in {{name}}.LICENSE.txt"""
LGPL = f"""# https://github.com/SkyblockerMod/Skyblocker, commit {SKYBLOCKER},
#   {{path}}
#   Copyright the Skyblocker contributors, LGPL-3.0-or-later, notice in {{name}}.LICENSE.txt"""
MIT_CW = f"""# https://github.com/Ninjune/coleweight, commit {COLEWEIGHT},
#   {{path}}
#   MIT, Copyright (c) 2022 Ninjune, text in {{name}}.LICENSE.txt"""
# Places of one gem this close are one vein (twice TunnelSpots.NEAR, so that a vein never stands for two).
SAME_VEIN = 16

# What the jobs at a place need: ore for "<Area> Mithril" and "<Area> Titanium", the mob for the slayer jobs.
AREAS = {"Cliffside Veins": "Mithril", "Lava Springs": "Mithril", "Rampart's Quarry": "Mithril",
         "Royal Mines": "Mithril", "Upper Mines": "Mithril", "Great Ice Wall": "Glacite Walker",
         "Goblin Burrows": "Goblin"}
NPCS = {"King": "King", "Lissandra": "Emissary Lissandra",
        **{n: n for n in ("Emissary " + e for e in ("Carlton", "Ceanna", "Wilson", "Lilith", "Fraiser", "Eliza"))}}
# Commissions ask for the first four gems and the metals. Gem veins (TunnelSpots.java) uses all ten gems.
GEMS = {**{g: g + " Gemstone" for g in ("Aquamarine", "Citrine", "Onyx", "Peridot", "Amber", "Amethyst", "Jade", "Ruby",
                                        "Sapphire", "Topaz")}, "Tungsten": "Tungsten", "Umber": "Umber"}
LABELS = "src/main/java/de/hysky/skyblocker/skyblock/dwarven/MiningLocationLabel.java"
TUNNELS_CW = "data/glaciteTunnels.json"
EMPTY = {"Royal Palace": "no job leads here", "Dwarven Base Camp": "no job leads here"}
# In none of the sources. One place, not all there are.
OURS = [("mining_3", "Glacite Glacite", 51, 115, 277, "DERIVED", "where Marc mined it in his recordings of 2026-12-30")]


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


def more_veins(skyblocker, coleweight, known):
    """Gem veins of Skyblocker's list that the graph lacks. Coleweight only confirms: where its gem differs from
    Skyblocker's, the graph sides with Skyblocker (Aquamarine 6 137 411, Onyx -3 139 434), so none is taken from it alone."""
    lines = (skyblocker / LABELS).read_text(encoding="utf-8").splitlines()
    other = [(e["type"].capitalize(), tuple(e["coords"]))
             for e in json.loads((coleweight / TUNNELS_CW).read_text(encoding="utf-8"))]
    for i, line in enumerate(lines, 1):
        found = re.match(r'\s*[A-Z]+\("(\w+)", 0x\w+, new BlockPos\[\]', line)
        if not found or found.group(1) not in GEMS:
            continue
        gem = found.group(1)
        for text in re.findall(r"BlockPos\((-?\d+), (-?\d+), (-?\d+)\)", line):
            cell = tuple(map(int, text))
            if any(math.dist(cell, k) <= SAME_VEIN for k in known[gem]):
                continue
            known[gem].append(cell)
            both = any(g == gem and math.dist(cell, c) <= SAME_VEIN for g, c in other)
            yield gem, cell, f"MiningLocationLabel.java line {i}" + (" and Coleweight" if both else "")


def commissions(mines, tunnels, skyblocker, coleweight):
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
    known = {gem: [r[2:5] for r in rows if r[1] == "Glacite " + gem] for gem in GEMS}
    for gem, cell, note in more_veins(skyblocker, coleweight, known):
        rows.append(("mining_3", "Glacite " + gem, *cell, "OPEN_DATA", note))
    for place, why in EMPTY.items():
        rows.append(("mining_3", place, "", "", "", "SEED", why))
    rows += OURS
    old = (OUT / "commission_places.csv").read_text(encoding="utf-8").splitlines()
    rows += [r.split(",", 6) for r in old if r.startswith("crystal_hollows,")]
    write("commission_places", [
        "# Dwarven Mines and Glacite Tunnels positions from tools/mining/build_places.py:",
        MIT.format(path="constants/island_graphs/DWARVEN_MINES.json and GLACITE_TUNNELS.json", name="commission_places"),
        "# More gem veins, the rows that name MiningLocationLabel.java:",
        LGPL.format(path=LABELS, name="commission_places"),
        "# Compared with (rows marked Coleweight are in both):",
        MIT_CW.format(path=TUNNELS_CW, name="commission_places"),
        "# Changed: only the nodes used and the veins they lack, one row each. An area has the ore or mob node inside it with the shortest",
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


def natural_veins(coleweight):
    """Single blocks. Those in the Nucleus are left out: nothing is marked there."""
    path = "data/naturalCoords.json"
    all_of_them = {(e["x"], e["y"], e["z"]) for e in json.loads((coleweight / path).read_text(encoding="utf-8"))}
    rows = sorted(c for c in all_of_them if not (473 <= c[0] <= 553 and 473 <= c[2] <= 553))
    write("natural_veins", [
        "# Blocks of the Crystal Hollows where a natural gemstone vein can be, from tools/mining/build_places.py:",
        MIT_CW.format(path=path, name="natural_veins"),
        "# Changed: one row each, sorted, without doubles and without the Crystal Nucleus. No gem is known, and a lobby has",
        "# a vein at only some. Nearly all are in the Precursor Remnants. Not checked in the game by us yet."], "x,y,z", rows)


def main():
    sources = Path(sys.argv[1])
    repo, skyblocker = sources / "skyhanni-repo", sources / "Skyblocker-main"
    mines, tunnels = (Graph(repo / f"constants/island_graphs/{n}.json") for n in ("DWARVEN_MINES", "GLACITE_TUNNELS"))
    commissions(mines, tunnels, skyblocker, sources / "coleweight-main")
    monoliths(mines, skyblocker)
    chests(repo, skyblocker)
    natural_veins(sources / "coleweight-main")


if __name__ == "__main__":
    main()
