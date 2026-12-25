"""Ways for guide lines (core/world/MappedWays) from the island graphs of a SkyHanni-REPO checkout (MIT).

python tools/world/build_ways.py <SkyHanni-REPO folder> <its commit>

Same input, same bytes. Prints and writes (ways.csv) what every island holds and which steps were left out by rule.
"""
import collections
import json
import math
import sys
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "core/src/main/resources/skyblockultimate/ways"
REPO = "https://github.com/SkyHanniStudios/SkyHanni-REPO"
GRAPHS = "constants/island_graphs"
# Our id (api Islands.id) and their files. The Glacite Tunnels are a part of the Dwarven Mines with their own numbers there.
# The tunnels of the Crystal Hollows are the same in every lobby (docs/game/mining.md), only the structures move. Left out: MAIN_LOBBY (not SkyBlock).
ISLANDS = {
    "hub": ["HUB"], "farming_islands": ["THE_FARMING_ISLANDS"], "the_park": ["THE_PARK"], "galatea": ["GALATEA"],
    "torrhus_canyon": ["TORRHUS_CANYON"], "gold_mine": ["GOLD_MINES"], "deep_caverns": ["DEEP_CAVERNS"],
    "dwarven_mines": ["DWARVEN_MINES", "GLACITE_TUNNELS"], "spiders_den": ["SPIDER_DEN"], "the_end": ["THE_END"],
    "crimson_isle": ["CRIMSON_ISLE"], "backwater_bayou": ["BACKWATER_BAYOU"], "jerrys_workshop": ["WINTER"],
    "the_rift": ["THE_RIFT"], "dungeon_hub": ["DUNGEON_HUB"],
    "safari": ["SAFARI"], "lotus_atoll": ["LOTUS_ATOLL"], "crystal_hollows": ["CRYSTAL_HOLLOWS"],
}
RULES = {
    "far": "further than 48 blocks sideways: a portal, a warp or a flight",
    "item": "up to or from a ledge the source marks as reached with an item (aote, aotv, pearl)",
    "climb": "up more than 16 blocks and steeper than stairs, but too far sideways for a ladder or water column",
    "lookout": "up to a ledge that the source joins to all the ground seen from it",
}
ITEMS = ("aote", "aotv", "pearl")
FORTH, BACK, LEAP = 1, 2, 4


def rule(a, b, place, nodes, lookouts):
    """None for a step to keep, or why not. Only the direction asked for: what cannot be climbed can still be a way down."""
    (ax, ay, az), (bx, by, bz) = place[a], place[b]
    side, rise = math.hypot(bx - ax, bz - az), by - ay
    if side > 48:
        return "far"
    if rise > 3 and any("dev" in nodes[n].get("Tags", ()) and nodes[n].get("Name", "").lower() in ITEMS for n in (a, b)):
        return "item"
    if rise > 16 and side > 3 and rise > 1.2 * side:
        return "climb"
    if rise > 8 and b in lookouts:
        return "lookout"
    return None


def leaps(a, b, place, nodes):
    """From a teleport or launch pad to where it puts the player: no way back, and not walked."""
    return ("teleport_pad" in nodes[a].get("Tags", ()) and a not in nodes[b]["Neighbours"]
            and math.dist(place[a], place[b]) > 6)


def order(nodes):
    """Neighbours get numbers close to each other, which makes the file small."""
    found, seen = [], set()
    for first in sorted(nodes, key=int):
        stack = [first]
        while stack:
            key = stack.pop()
            if key in seen:
                continue
            seen.add(key)
            found.append(key)
            stack += sorted(nodes[key]["Neighbours"], key=int, reverse=True)
    return found


def convert(nodes):
    # The mapper's eyes; the feet are one lower.
    place = {key: tuple(int(float(n)) for n in node["Position"].split(":")) for key, node in nodes.items()}
    place = {key: (x, y - 1, z) for key, (x, y, z) in place.items()}
    lookouts = {a for a, node in nodes.items()
                if sum(place[a][1] - place[b][1] > 8 and math.dist(place[a], place[b]) > 20 for b in node["Neighbours"]) >= 5}
    keys = order(nodes)
    index = {key: n for n, key in enumerate(keys)}
    pairs, left, given = {}, collections.Counter(), 0
    for a in keys:
        for b, stated in nodes[a]["Neighbours"].items():
            given += 1
            leap = leaps(a, b, place, nodes)
            why = None if leap else rule(a, b, place, nodes, lookouts)
            if why:
                left[why] += 1
                continue
            forth = index[a] < index[b]
            pair = pairs.setdefault((min(index[a], index[b]), max(index[a], index[b])), [0, 0])
            pair[0] |= (FORTH if forth else BACK) | (LEAP if leap else 0)
            # Longer than it is: the source's way to say that another way is nicer.
            pair[1] = max(pair[1], round(stated - math.dist(place[a], place[b])))
    counts = {"nodes": len(keys), "given": given, "steps": sum((p[0] & 1) + (p[0] >> 1 & 1) for p in pairs.values()),
              "one_way": sum(p[0] & 3 != 3 for p in pairs.values()), "leaps": sum(p[0] >> 2 for p in pairs.values()),
              **{why: left[why] for why in RULES}}
    if counts["steps"] + sum(left.values()) != given:
        raise ValueError(f"Steps got lost: {counts}")
    return [place[key] for key in keys], sorted(pairs.items()), counts


def encode(places, pairs):
    out = bytearray()

    def number(n):
        while n > 127:
            out.append(n & 127 | 128)
            n >>= 7
        out.append(n)

    def rare(rows):
        number(len(rows))
        last = 0
        for at, value in rows:
            number(at - last)
            number(value)
            last = at

    number(len(places))
    for axis in range(3):
        last = 0
        for place in places:
            step = place[axis] - last
            number(step * 2 if step >= 0 else -step * 2 - 1)
            last = place[axis]
    number(len(pairs))
    last = 0
    for (a, _), _ in pairs:
        number(a - last)
        last = a
    for (a, b), _ in pairs:
        number(b - a)
    out.extend(flags for _, (flags, _) in pairs)
    rare([(at, extra) for at, (_, (_, extra)) in enumerate(pairs) if extra > 0])
    return bytes(out)


def main(folder, commit):
    OUT.mkdir(parents=True, exist_ok=True)
    head = f"SBU ways 1. {REPO}, {GRAPHS}, commit {commit}, MIT, Copyright (c) 2022 hannibal2, see ways.LICENSE.txt\n"
    rows = []
    for island, files in ISLANDS.items():
        places, pairs, total = [], [], collections.Counter()
        for file in files:
            nodes = json.loads((Path(folder) / GRAPHS / f"{file}.json").read_text(encoding="utf-8"))
            more, steps, counts = convert(nodes)
            pairs += [((a + len(places), b + len(places)), step) for (a, b), step in steps]
            places += more
            total.update(counts)
        body = head.encode("ascii") + encode(places, pairs)
        (OUT / f"{island}.bin").write_bytes(body + zlib.crc32(body).to_bytes(4, "big"))
        rows.append([island, *(total[name] for name in ("nodes", "given", "steps", "one_way", "leaps", *RULES))])
    lines = [f"# Ways between places on the public islands: SkyHanni-REPO, {REPO}, {GRAPHS}/*.json,",
             f"# commit {commit}, MIT, Copyright (c) 2022 hannibal2 (ways.LICENSE.txt).",
             "# Changed: only positions, neighbours and lengths, at foot height, in our own binary form (<island>.bin).",
             "# Built by tools/world/build_ways.py. Not checked live by us. This table is for the tests and for people; the game does not read it.",
             "# given: steps in the source, each direction counted. steps: kept. one_way: kept steps without a way back.",
             "# leaps: from a pad to where it puts the player. The other columns are steps left out by rule:",
             *(f"# {name}: {why}." for name, why in RULES.items())]
    table = [",".join(["island", "nodes", "given", "steps", "one_way", "leaps", *RULES]), *(",".join(map(str, row)) for row in rows)]
    (OUT / "ways.csv").write_text("\n".join([*lines, *table]) + "\n", encoding="utf-8", newline="\n")
    print("\n".join(table))


if __name__ == "__main__":
    main(*sys.argv[1:3])
