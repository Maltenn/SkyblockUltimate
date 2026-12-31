"""Areas, NPCs and other places for /sbu area (features/world AreaPlaces) from the island graphs of a SkyHanni-REPO checkout (MIT).

python tools/world/build_areas.py <SkyHanni-REPO folder> <its commit>

Same input, same bytes. The islands and their files are those of build_ways.py, so there is a known way to nearly every place.
"""
import heapq
import json
import math
import re
import sys
from pathlib import Path

from build_ways import GRAPHS, ISLANDS, REPO

OUT = Path(__file__).resolve().parents[2] / "features/world/src/main/resources/data/world/area_places.csv"
# Files whose area names no mod reads from the sidebar (SkyHanni takes the Safari's biomes from the graph, Skysoft's list of
# sidebar areas has none there). As insides they still end a line when the sidebar does say them, and a sidebar that does
# not is no reason to take an entrance for a wrong one.
UNPROVEN = ("SAFARI",)
# Two places of one name this close together count as one: borders are marked every few blocks, a counter twice.
SAME = {"area": 48, "inside": 24, "npc": 16, "place": 24}
# Several things of one kind, visited one after the other. Fairy Souls, relics, Enigma Souls,
# Hoppity's eggs, the wooden buttons and Montezuma's soul have guides of their own.
ROUNDS = {
    "safari_bell": "Safari Bells", "hideyho": "Hideyho Spots", "floor_drops": "Floor Drops", "fishing_hotspot": "Fishing Hotspots",
    "fishing_wormhole": "Wormholes", "hideonleaf": "Hideonleafs", "hideonsun": "Hideonsuns", "honeyhive": "Honeyhives",
    "tree_protection_order": "Protected Trees", "pangolin_area": "Pangolin Spots", "sanger_area": "Sanger Spots",
    "end_golem": "Golem Spawns", "crimson_miniboss": "Crimson Minibosses", "rift_effigy": "Blood Effigies",
    "rift_eye": "Rift Eyes", "mines_emissary": "Emissaries",
}
# Somebody who runs from place to place: the graphs number his places, and only that order works. AreaRound.IN_ORDER has the same names.
ROUTES = {"Spot": "Spot's Places"}
# Marked as an NPC, but no one to talk to. None: a note of the mapper, or a name that belongs to an area.
NOT_NPCS = {
    "Auction House (Mage)": "place", "Bank (Barbarian)": "place", "Bank (Mage)": "place", "Bazaar": "place",
    "Bazaar (Barbarian)": "place", "Bazaar (Mage)": "place", "Forest Essence Shop": "place",
    "Murkwater Loch": None, "Salvage Old Attributes": None, "Rail System": None, "Discord": None,
    # A shop hunter of the Safari. The wiki saw him at three other places there, so one mark would often be a wrong one.
    "Hunter Dennis": None,
    # His ten places are a round, and the first of them is this one.
    "Spot": None,
}
# Points of interest that a player would type, with the name to use. The others are landmarks, notes, seasonal or have a feature of their own.
PLACES = {
    "BACKWATER_BAYOU": {"Ship Navigation": None},
    "CRIMSON_ISLE": {"Ashfang": None, "Barbarian Duke": None, "Bladesoul": None, "Mage Outlaw": None, "Magma Boss": None,
                     "Crimson Essence Shop": None, "Fish Collection (Mage)": None, "Heavy Pearls": None,
                     "Kuudra Party Finder": None, "Quest Board (Barbarian)": None, "Quest Board (Mage)": None},
    "CRYSTAL_HOLLOWS": {"Amber Crystal": None, "Amethyst Crystal": None, "Diamond Essence Shop": None, "Drill Mechanic": None,
                        "Jade Crystal": None, "Sapphire Crystal": None, "Topaz Crystal": None, "Vault": None, "Worm Fishing Water": None},
    "DEEP_CAVERNS": {"Enchanting Table": None, "Experimentatino Table": "Experimentation Table"},
    "DWARVEN_MINES": {"Drill Mechanic": None, "Star Cult": None},
    "GALATEA": {"Forge": None, "Fusion Machine": None, "Moonglade Beacon": None, "Soul Campfire": None,
                "Starborn Temple": None, "Vault": None},
    "GLACITE_TUNNELS": {"Campfire": None, "Fossil Excavator": None},
    "GOLD_MINES": {"Gear Shop": None, "Vault": None},
    "HUB": {"Alchemy Den": None, "Bait Guide": None, "Carpenter Workshop": None, "Castle": None, "City Project": None,
            "Crypts": None, "Current Mayor": None, "Dark Auction": None, "Election Booth": None, "Fairy Pond": None,
            "Hoppity House": None, "Lighthouse": None, "Rift": "Rift Portal", "Runic Pedestal": None,
            "Sea Creature Guide": None, "Souvenir Shop": None, "The Hex": None, "Town Hall": None,
            "Traveling Zoo": None, "Vault": None, "Witches Stew": None},
    "LOTUS_ATOLL": {"Ship Navigation": None},
    # Not "Luigis Mansion 64" (a joke), "Ritual" and "Gem Podiums" (the mapper's words). The bells are a round.
    "SAFARI": {"Birdfeeder": None, "Safari Essence Shop": None},
    "THE_END": {"Arrow Shop": None, "Draconic Altar": None, "End Shop": None, "End Spire": None, "Ender Altar": None},
    "THE_FARMING_ISLANDS": {"Crop Analyzer": None, "Hidden Laboratory": None, "Jon's House": None},
    "THE_PARK": {"The Harp": None},
    "THE_RIFT": {"Bacte": None, "Beanstalk Sprout": None, "Cake House": None, "Dark Cauldron": None, "Ender Chest": None,
                 "Leech Supreme": None, "Photon Island": None, "The 7th Sin": None, "The Baba Yaga": None, "The Bankster": None,
                 "THe Gill-Man": "The Gill-Man", "The Gooey": None, "The Intruder": None, "The Prince": None, "Vermin Bin": None,
                 "Windmill": None},
    "TORRHUS_CANYON": {"Mega Tree": None, "Safari Essence Shop": None, "Starborn Temple": None, "Torrhus Beacon": None},
}
# Names the graphs spell wrong. Scott: Marc's recording of the Abiphone, his own wiki page and NotEnoughUpdates-REPO.
NAMES = {"Feast Baker Scolt": "Feast Baker Scott"}
# Not in the graphs: he is there for one hour a year. His place in the new Hub (patch 0.24.2) is one single fact from his Minecraft Wiki page, rev 894985;
# NotEnoughUpdates-REPO still has the old one. And two events under the name a player would type, at the NPC to talk to.
EXTRA = {"hub": [("npc", "Baker", (-37, 69, 16)), ("place", "New Year Celebration", "Baker"),
                 ("place", "Spooky Festival", "Fear Mongerer")]}
# One more place of somebody the graphs have once. The second Bartender came to the Combat Settlement in 0.26.1 (wiki, Bartender,
# read 2026-12-25); the graphs have the one in the Tavern.
MORE = {"hub": [("npc", "Bartender", (-41, 69, -73))]}
# What such a place is tagged with: one mob has a place of its own only where it is listed above.
PLACE_TAGS = {"poi", "rift_eye", "grind_mobs", "crimson_miniboss"}
# The lift operators are people, whichever tag they got.
LIFT = "Lift Operator ("
KINDS = ("area", "inside", "npc", "place", "round")


def name(node):
    text = re.sub("§.", "", node.get("Name", "")).strip()
    return NAMES.get(text, text)


def feet(node):
    # A node is the block of the mapper's eyes.
    x, y, z = (int(float(n)) for n in node["Position"].split(":"))
    return x, y - 1, z


def door(nodes, links, key):
    """Whether the next area sign on some way from here has another name: the source marks both sides of a border."""
    own, seen, queue = name(nodes[key]), {key}, [(0, key)]
    while queue:
        cost, at = heapq.heappop(queue)
        if at != key and {"area", "small_area"} & set(nodes[at].get("Tags", ())):
            if name(nodes[at]) != own:
                return True
            continue
        if cost > 64:
            continue
        for other, step in links[at].items():
            if other not in seen:
                seen.add(other)
                heapq.heappush(queue, (cost + step, other))
    return False


def merge(points, reach):
    """Groups no wider than the reach, closest first; each is stood for by its most central point."""
    groups = [[p] for p in sorted(set(points))]
    while True:
        pairs = [(max(math.dist(a, b) for a in groups[i] for b in groups[j]), j, i)
                 for i in range(len(groups)) for j in range(i)]
        width, j, i = min(pairs, default=(math.inf, 0, 0))
        if width > reach:
            return sorted(min(g, key=lambda p: (sum(math.dist(p, q) for q in g), p)) for g in groups)
        groups[j] += groups.pop(i)


def convert(file, nodes):
    links = {key: {} for key in nodes}
    for key, node in nodes.items():
        for other, cost in node["Neighbours"].items():
            links[key][other] = cost
            links[other].setdefault(key, cost)
    found = {}
    routes = {}
    for node in nodes.values():
        if "Route" in node:
            routes.setdefault(re.sub("§.", "", node["Route"]).strip(), []).append((node["RouteIndex"], feet(node)))
    for route, stops in routes.items():
        if route in ROUTES:
            yield "round", ROUTES[route], [point for _, point in sorted(stops)]
    wanted = dict(PLACES.get(file, {}))
    for key, node in nodes.items():
        tags, text = set(node.get("Tags", ())), name(node)
        for tag in sorted(tags & set(ROUNDS)):
            # A boss that walks about is one stop, not one at each corner of its ground.
            found.setdefault(("round", ROUNDS[tag]), []).append(key)
        if not text or text == "no_area":
            continue
        kind = None
        if "area" in tags or "small_area" in tags:
            kind = "area" if "area" in tags else "inside"
        elif "npc" in tags or text.startswith(LIFT):
            kind = NOT_NPCS.get(text, "npc")
        elif PLACE_TAGS & tags and text in PLACES.get(file, {}):
            kind = "place"
            wanted.pop(text, None)
            text = PLACES[file][text] or text
        if kind:
            text = text[0].upper() + text[1:]
            found.setdefault((kind, text), []).append(key)
    if wanted:
        raise ValueError(f"{file} no longer has {sorted(wanted)}")
    for (kind, text), keys in found.items():
        if kind == "round":
            stops = {}
            for k in keys:
                stops.setdefault(name(nodes[k]), []).append(feet(nodes[k]))
            points = [p for group in stops.values() for p in merge(group, 96)] if text == "Crimson Minibosses" \
                else {feet(nodes[k]) for k in keys}
            if len(points) > 1:
                yield kind, text, sorted(points)
            continue
        # An area that also has signs for its inside is one area. A place that has the name of an area is that area.
        if kind == "inside" and ("area", text) in found or kind == "place" and {("area", text), ("inside", text)} & set(found):
            continue
        if kind in ("area", "inside"):
            keys = [k for k in keys if door(nodes, links, k)] or keys
        if file in UNPROVEN and kind == "area":
            kind = "inside"
        yield kind, text, merge([feet(nodes[k]) for k in keys], SAME[kind])


def main(folder, commit):
    rows = []
    for island, files in ISLANDS.items():
        here = {}
        for file in files:
            nodes = json.loads((Path(folder) / GRAPHS / f"{file}.json").read_text(encoding="utf-8"))
            for kind, text, points in convert(file, nodes):
                here.setdefault((KINDS.index(kind), text), []).extend(points)
        for kind, text, at in EXTRA.get(island, ()):
            if (KINDS.index(kind), text) in here:
                raise ValueError(f"The graphs have {text} now")
            here[KINDS.index(kind), text] = here[KINDS.index("npc"), at] if isinstance(at, str) else [at]
        for kind, text, at in MORE.get(island, ()):
            known = here[KINDS.index(kind), text]
            if min(math.dist(at, p) for p in known) > SAME[kind]:
                here[KINDS.index(kind), text] = sorted([*known, at])
        for (kind, text), points in sorted(here.items()):
            if re.search("[,|;]", text):
                raise ValueError(f"Does not fit our format: {text}")
            rows.append(",".join([island, KINDS[kind], text, ";".join(" ".join(map(str, p)) for p in points)]))
        print(island, *(sum(k == n for k, _ in here) for n in range(len(KINDS))), sum(map(len, here.values())))
    head = [f"SkyHanni-REPO, {REPO}, {GRAPHS}/*.json,",
            f"commit {commit}, MIT, Copyright (c) 2022 hannibal2 (area_places.LICENSE.txt).",
            "Built by tools/world/build_areas.py. Not checked live by us, and there are more places than these.",
            "Changed: only names and positions of areas, insides (houses, caves), NPCs, chosen places and rounds (things visited in turn),",
            "one row for each name.",
            "Signs of one border are one entrance; notes, colour codes and typing errors are gone. Where the mapper stood, at",
            "foot height: beside an NPC, just inside an area.",
            "Baker is our own row: one position, read on the Minecraft Wiki. New Year Celebration and Spooky Festival are our names for the places",
            "of Baker and Fear Mongerer.",
            "The Bartender at the Combat Settlement is one more position read there.",
            "The Safari's biomes are insides: whether the sidebar names them is not known. Crystal Hollows: what is",
            "the same in every lobby, not the structures."]
    OUT.write_text("\n".join([*(f"# {line}" for line in head), "island,kind,name,places", *rows]) + "\n",
                   encoding="utf-8", newline="\n")
    print(len(rows), OUT.stat().st_size)


if __name__ == "__main__":
    main(*sys.argv[1:3])
