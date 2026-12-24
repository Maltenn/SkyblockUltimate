"""Rescue routes and Trevor zone anchors from a SkyHanni-REPO checkout (MIT), for combat.rescue and combat.trevor.

python tools/combat/build_places.py <SkyHanni-REPO folder> <its commit>
"""
import heapq
import json
import math
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/combat/src/main/resources/data/combat"
REPO = "https://github.com/SkyHanniStudios/SkyHanni-REPO"
ROUTES = "constants/RescueMissionWaypoints.json"
GRAPH = "constants/island_graphs/THE_FARMING_ISLANDS.json"
FACTIONS = {"mage": "mage", "barb": "barbarian"}  # both sides mean the player's own faction
ZONES = ("Oasis", "Mushroom Gorge", "Overgrown Mushroom Cave", "Desert Settlement",
         "Glowing Mushroom Cave", "Desert Mountain")
STRAIGHT = 12  # longest piece that leaving out stops may make


def point(text):
    return tuple(float(n) for n in text.split(":"))


def thin(stops):
    """Leaves out stops that lie exactly on the line between their neighbours."""
    kept = [stops[0]]
    for here, following in zip(stops[1:], stops[2:]):
        a = [h - k for h, k in zip(here, kept[-1])]
        b = [f - h for f, h in zip(following, here)]
        cross = (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        onward = sum(x * y for x, y in zip(a, b)) > 0
        if any(cross) or not onward or math.dist(kept[-1], following) > STRAIGHT:
            kept.append(here)
    return kept + [stops[-1]]


def routes(source):
    for side, faction in FACTIONS.items():
        for tier in sorted(source[side]):
            # The stops are the floor blocks; ours are the blocks the feet are in.
            stops = [(round(x), round(y) + 1, round(z)) for x, y, z in map(point, source[side][tier])]
            for number, stop in enumerate(thin(stops), 1):
                yield ",".join(map(str, (faction, tier, number, *stop, "SKYHANNI_REPO", "")))


def zones(graph):
    """Per zone the node with the least total distance to the zone's other nodes. The nearest area node along the paths names a node."""
    zone = {}
    queue = [(0, key, node["Name"]) for key, node in graph.items() if "area" in node.get("Tags", ())]
    heapq.heapify(queue)
    while queue:
        walked, key, name = heapq.heappop(queue)
        if key in zone:
            continue
        zone[key] = name
        for other, length in graph[key].get("Neighbours", {}).items():
            if other in graph and other not in zone:
                heapq.heappush(queue, (walked + length, other, name))
    for name in ZONES:
        inside = {key: point(graph[key]["Position"]) for key, found in zone.items() if found == name}
        middle = min(inside, key=lambda key: (sum(math.dist(inside[key], p) for p in inside.values()), int(key)))
        # A node is the block of the mapper's eyes. Ours are the blocks the feet are in, like the places a player teaches.
        x, y, z = (round(n) for n in inside[middle])
        yield ",".join(map(str, (name, x, y - 1, z, "SKYHANNI_REPO", f"node {middle}")))


def write(name, comment, header, rows):
    (OUT / name).write_text("\n".join([*(f"# {line}" for line in comment), header, *rows]) + "\n",
                            encoding="utf-8", newline="\n")


def main(folder, commit):
    def read(path):
        return json.loads((Path(folder) / path).read_text(encoding="utf-8"))

    def credit(path):
        return [f"SkyHanni-REPO, {REPO}, {path},",
                f"commit {commit}, MIT, Copyright (c) 2022 hannibal2",
                "(skyhanni-repo.LICENSE.txt). Built by tools/combat/build_places.py. Not checked live by us."]

    write("rescue_routes.csv", [
        "Rescue hostage routes. SKYHANNI_REPO rows:", *credit(ROUTES),
        "Changed: our own format, y + 1 (the block the feet are in, not the floor), stops on a straight line left out.",
        "S1 and S2 are the two known Barbarian S layouts. RECORDED rows are our own recordings (combat.rescue.record)."],
        "faction,tier,stop,x,y,z,source,note", routes(read(ROUTES)))
    write("trevor_zones.csv", [
        "Trevor hunt zone anchors. SKYHANNI_REPO rows:", *credit(GRAPH),
        "Changed: one path node per zone, the most central of those whose nearest area node has the zone's name.",
        "y - 1: the block the feet are in, not the mapper's eyes.",
        "RECORDED rows are our own recordings."],
        "zone,x,y,z,source,note", zones(read(GRAPH)))


if __name__ == "__main__":
    main(*sys.argv[1:3])
