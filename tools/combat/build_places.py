"""Rescue routes, Trevor zone anchors and faction quest places from a SkyHanni-REPO checkout (MIT), for combat.rescue,
combat.trevor and combat.crimson_quests.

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
QUESTS = "constants/CrimsonIsleReputation.json"
ISLE = "constants/island_graphs/CRIMSON_ISLE.json"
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


def quests(source, graph):
    """The path node of every quest place the source knows, and both boards. The nodes decide the height: the quest file's
    y is a node's y for some places and one below it for others. Its x and z are one more than the node's everywhere."""
    def named(name, tag):
        return [key for key, node in graph.items() if node.get("Name") == name and tag in node.get("Tags", ())]

    def beside(place):
        """The nearest plain path node: a named one can be an egg, a hotspot or a mob up on a ledge."""
        x, y, z = place
        spot = (x - 1, y, z - 1)
        return min((key for key, node in graph.items() if not node.get("Name") and node.get("Neighbours")),
                   key=lambda key: (math.dist(point(graph[key]["Position"]), spot), int(key)))

    def row(kind, name, key):
        x, y, z = (round(n) for n in point(graph[key]["Position"]))
        return ",".join(map(str, (kind, name, x, y - 1, z, "SKYHANNI_REPO", f"node {key}")))

    for side in ("Barbarian", "Mage"):
        board, = named(f"Quest Board ({side})", "poi")
        yield row("Board", side, board)
    dojo, = named("Dojo", "area")
    yield row("Dojo", "", dojo)
    kuudra, = named("Kuudra Party Finder", "poi")
    yield row("Kuudra", "", kuudra)
    for boss, quest in source["MINIBOSS"].items():
        marks = named(boss.removesuffix(" X"), "crimson_miniboss")
        # The Magma Boss has nine marks around its chamber.
        yield row("Miniboss", boss, marks[0] if len(marks) == 1 else beside(quest["location"]))
    for fish, quest in source["FISHING"].items():
        if quest["location"]:
            yield row("Fishing", fish, beside(quest["location"]))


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
    write("quest_places.csv", [
        "Where faction quests are done and claimed. SKYHANNI_REPO rows:", *credit(f"{QUESTS} and {ISLE}"),
        "Changed: our own format, the path node at or beside each place, y - 1 (the block the feet are in, not the eyes).",
        "Quests without a row have no known place."],
        "kind,name,x,y,z,source,note", quests(read(QUESTS), read(ISLE)))


if __name__ == "__main__":
    main(*sys.argv[1:3])
