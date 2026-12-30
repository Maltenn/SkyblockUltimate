"""Where the fish and items of the faction quests are found, for combat.crimson_quests, from data that is already in the mod:
the known ways of the Crimson Isle, its named areas (features/world) and its fishing places (features/fishing). A fishing
place belongs to the named area that is nearest on foot.

python tools/combat/build_quest_spots.py
"""
import csv
import heapq
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = "features/{0}/src/main/resources/data/{0}/{1}"
OUT = ROOT / RES.format("combat", "quest_spots.csv")

# name, spots, where, chance in percent (0: unknown). Facts of the community wikis, checked 2026-12-30.
QUESTS = """
Blobfish,lava,Any lava,25
Lavahorse,lava,Any lava,4
Golden Fish,lava,Any lava,0
Sulphur Skitter,lava,Lava beside Sulphur Ore,30
Obfuscated-1,lava,Any lava,25
Obfuscated-2,lava,Any lava,20
Obfuscated-3,lava,Any lava,10
Slugfish,lava,Any lava,15
Vanille,lava,Any lava,8
Mana Ray,lava,Any lava,0
Gusher,volcano_lava,Blazing Volcano,20
Steaming-Hot Flounder,,Blazing Volcano,20
Flyfish,,Blazing Volcano,8
Volcanic Stonefish,,Blazing Volcano,4
Karate Fish,dojo_lava,Lava beside the Dojo,2
Moldfin,,Mystic Marsh,2
Skeleton Fish,desert_lava,Burning Desert or Dragontail,2
Soul Fish,stronghold_lava,Stronghold,2
Digested Mushrooms,marsh,Mushroom Bulls · Mystic Marsh,10
Magmag,magma,Pack Magma Cubes · caves by the Magma Chamber,10
Kada Lead,magma,Kada Knights · caves by the Magma Chamber,20
Spectre Dust,stronghold,Wither Spectres · left side of the Stronghold,20
Wither Soul,stronghold,Wither Skeletons · Stronghold,0
Blaze Ashes,stronghold,Blazes · Stronghold,20
Mutated Blaze Ashes,stronghold,Mutated Blazes · Stronghold,0
Burning Eye,desert,Flaming Spiders · Burning Desert,20
Magma Chunk,fields,Magma Cubes · Crimson Fields,20
Sulphur,,Sulphur Ore after an eruption,0
""".strip().splitlines()
AREAS = {"marsh": "Mystic Marsh", "magma": "Magma Chamber", "stronghold": "Stronghold", "desert": "Burning Desert",
         "fields": "Crimson Fields"}
LAVA = {"stronghold_lava": ("Stronghold",), "volcano_lava": ("Blazing Volcano",), "desert_lava": ("Burning Desert", "Dragontail")}
MAGE_BOARD, BARBARIAN_BOARD = (-122, 92, -755), (-582, 100, -688)
DEEP = 60  # below are caves nobody passes on the way


def rows(module, name):
    with open(ROOT / RES.format(module, name), encoding="utf-8", newline="") as file:
        return [r for r in csv.reader(file) if r and not r[0].startswith("#")]


class Reader:
    def __init__(self, data):
        self.data, self.at = data, 0

    def number(self):
        shift = value = 0
        while True:
            byte = self.data[self.at]
            self.at += 1
            value |= (byte & 127) << shift
            shift += 7
            if byte < 128:
                return value

    def signed(self):
        value = self.number()
        return value >> 1 if value % 2 == 0 else -(value >> 1) - 1


def ways():
    """The nodes of the bundled ways and their neighbours, as tools/world/build_ways.py wrote them."""
    data = (ROOT / "core/src/main/resources/skyblockultimate/ways/crimson_isle.bin").read_bytes()
    read = Reader(data[data.index(b"\n") + 1:-4])
    count, axes = read.number(), []
    for _ in range(3):
        last, axis = 0, []
        for _ in range(count):
            last += read.signed()
            axis.append(last)
        axes.append(axis)
    points = list(zip(*axes))
    edges, last, first = read.number(), 0, []
    for _ in range(edges):
        last += read.number()
        first.append(last)
    beside, steps = [[] for _ in points], [[] for _ in points]
    second = [a + read.number() for a in first]
    for at, (a, b) in enumerate(zip(first, second)):
        flags = read.data[read.at + at]  # 1: there, 2: back, 4: a leap
        length = math.dist(points[a], points[b])
        beside[a].append((b, length))
        beside[b].append((a, length))
        if flags & 1:
            steps[a].append(b)
        if flags & 2:
            steps[b].append(a)
    return points, beside, steps


def reached(steps, start):
    seen, queue = {start}, [start]
    while queue:
        for other in steps[queue.pop()]:
            if other not in seen:
                seen.add(other)
                queue.append(other)
    return seen


def triples(text):
    return [tuple(map(int, p.split())) for p in text.split(";")]


def main():
    points, beside, steps = ways()
    index = {p: i for i, p in enumerate(points)}
    areas = {r[2]: triples(r[3]) for r in rows("world", "area_places.csv") if r[0] == "crimson_isle" and r[1] in ("area", "inside")}
    queue = [(0, index[p], name) for name, middles in areas.items() for p in middles if p in index]
    heapq.heapify(queue)
    zone = {}
    while queue:
        walked, node, name = heapq.heappop(queue)
        if node in zone:
            continue
        zone[node] = name
        for other, length in beside[node]:
            if other not in zone:
                heapq.heappush(queue, (walked + length, other, name))
    places = [r for r in rows("fishing", "fishing_places.csv") if "crimson_isle" in r[:2]]
    lava = {p: zone[index[p]] for p in (tuple(map(int, r[2:5])) for r in places) if p in index and p[1] >= DEEP}
    spots = {name: areas[area] for name, area in AREAS.items()}
    spots["lava"] = [p for p, area in lava.items() if area != "Blazing Volcano"]
    for name, named in LAVA.items():
        spots[name] = [p for p, area in lava.items() if area in named]
    dojo = areas["Dojo"][0]
    spots["dojo_lava"] = [p for p, area in lava.items() if area == "Dojo" and math.dist(p, dojo) < 45]
    # Some lie on ground the known ways do not lead to.
    known = reached(steps, index[MAGE_BOARD]) & reached(steps, index[BARBARIAN_BOARD])
    spots = {name: [p for p in middles if index.get(p) in known] for name, middles in spots.items()}
    with open(OUT, "w", encoding="utf-8", newline="\n") as out:
        out.write("# Where the fish and items of the faction quests are found, at foot height. The points are nodes of\n"
                  "# constants/island_graphs/CRIMSON_ISLE.json in SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,\n"
                  "# commit cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9, MIT, Copyright (c) 2022 hannibal2 (skyhanni-repo.LICENSE.txt),\n"
                  "# as bundled in features/world and features/fishing. Built by tools/combat/build_quest_spots.py. Not checked live by us.\n"
                  "# quest rows: a fish without spots has its place in quest_places.csv. Chance in percent, 0 where nobody states it.\n"
                  "kind,name,spots,where,chance\n")
        for name, middles in spots.items():
            out.write(f"spots,{name},{';'.join(' '.join(map(str, p)) for p in sorted(middles))},,\n")
        for quest in QUESTS:
            out.write(f"quest,{quest}\n")


if __name__ == "__main__":
    main()
