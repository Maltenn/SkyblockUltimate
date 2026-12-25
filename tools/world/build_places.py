"""Places for features/world from a SkyHanni-REPO checkout (MIT): Enigma Souls, Spider's Den relics, Mirrorverse routes,
Hoppity eggs, Blood Effigies, Wilted Berberis fields, the wooden buttons of the West Village, the way down the Deep Caverns, the Dungeon Hub races and the presents in the lobbies. With a Skyblocker checkout (LGPL-3.0-or-later) also the Treasure Hunter's places.

python tools/world/build_places.py <SkyHanni-REPO folder> <its commit> [<Skyblocker folder> <its commit>]

The pieces of Montezuma's soul come from a VolcAddons checkout (MIT):
python tools/world/build_places.py volcaddons <VolcAddons folder> <its commit>
"""
import heapq
import json
import math
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/world/src/main/resources/data/world"
REPO = "https://github.com/SkyHanniStudios/SkyHanni-REPO"
SOULS = "constants/EnigmaSouls.json"
DEN = "constants/island_graphs/SPIDER_DEN.json"

# Room, file, width of a platform, and how far the file's numbers are from the platform's lowest corner.
# SkyHanni takes one block off the Upside Down numbers and draws two by two from there; the others are the block itself.
MIRROR = (("lava_maze", "constants/RiftLavaMazeParkour.json", 1, 0),
          ("upside_down", "constants/RiftUpsideDownParkour.json", 2, -1),
          ("tubulator", "constants/RiftTubulator.json", 1, 0))

EGGS = "constants/HoppityEggLocations.json"
EFFIGIES = "constants/RiftEffigies.json"
BERBERIS = "constants/rift/WiltedBerberisLocations.json"
BUTTONS = "constants/rift/RiftWoodenButtons.json"
# SkyHanni's island: our id (api Islands.id) and what its position names start with.
EGG_ISLANDS = {
    "HUB": ("hub", "hub_"), "THE_FARMING_ISLANDS": ("farming_islands", "farming_"), "THE_PARK": ("the_park", "foraging_"),
    "GOLD_MINES": ("gold_mine", ""), "DEEP_CAVERNS": ("deep_caverns", ""), "DWARVEN_MINES": ("dwarven_mines", "dwarven_mines_"),
    "CRYSTAL_HOLLOWS": ("crystal_hollows", "crystal_hollows_"), "SPIDER_DEN": ("spiders_den", "spiders_den_"),
    "THE_END": ("the_end", "end_"), "CRIMSON_ISLE": ("crimson_isle", "crimson_isle_"),
    "DUNGEON_HUB": ("dungeon_hub", "dungeon_hub_"), "BACKWATER_BAYOU": ("backwater_bayou", "bayou_"),
    "GALATEA": ("galatea", "foraging_2_"), "TORRHUS_CANYON": ("torrhus_canyon", "foraging_3_"),
    "LOTUS_ATOLL": ("lotus_atoll", "lotus_"),
}

CAVERNS = "constants/island_graphs/DEEP_CAVERNS.json"
LAYERS = ("Lapis Quarry", "Redstone Caverns", "Slimehill", "Diamond Reserve")
# Way: the node it starts at. The others lead from a lift to where they meet the first, and on with it.
# The Lapis Quarry lift stands beside the first way, and the Diamond Reserve one beside Rhys.
WAYS = {"top": "/warp deep", "redstone_lift": "Lift Operator (Redstone Caverns)", "slimehill_lift": "Lift Operator (Slimehill)"}
STRAIGHT = 1.5  # A node this close to the line between two stops is no turn.
NEAR = 4

RACES = "constants/DungeonHubRaces.json"
CATEGORY = "nothing:no_return"  # The only one with stops in the file.

LOBBY = "constants/EventWaypoints.json"
# The winter the list is for, by the commit that changed it: "Add Present Gift Waypoints 2026 (#892)", 2026-12-07. No place of
# 2024 or 2025 was used again, so a list is worth nothing in another year. Set this whenever the list is taken over again.
WINTER = 2026

CATS = "json/catSouls.json"
# Per place, in the file's order: the zone it names, and what to do there.
PIECES = (("Wyld Woods", "Under a tree"), ("Rift Gallery", "Press the button by the door"),
          ("Black Lagoon", "Behind the way into the leech lair"), ("West Village", "On the roof: climb the water"),
          ("Dreadfarm", "Break the cracked wall: Horsezooka"), ("Otherside", "Beside the alley"),
          ("Book In A Book", "Click the bookshelf"),
          ("Living Stillness", "Under the snow: Living Metal suit"),
          ("Photon Pathway", "Upstairs after the parkour"))

HUNTER = "src/main/java/de/hysky/skyblocker/skyblock/barn/TreasureHunter.java"
ENCHANTS = "constants/Enchants.json"
BLADE = {"looting": ["Looting"], "pet": ["Chimera"], "base": ["Sharpness", "Smite"], "crit": ["Critical"],
         "health": ["Giant Killer", "Titan Killer"], "first": ["First Strike", "Triple-Strike"],
         "last": ["Execute", "Prosecute"]}


def point(text):
    return tuple(round(float(n)) for n in text.split(":"))


def souls(source):
    for zone, places in source["areas"].items():
        for place in places:
            fields = (zone, place["name"], *map(str, point(place["position"])), "SKYHANNI_REPO", "")
            if any("," in field for field in fields):
                raise ValueError(f"A comma does not fit our format: {fields}")
            yield ",".join(fields)


def relics(graph):
    """Path nodes, so each is a place beside the relic, at eye height. 24 of the 28 relics are at that height too (#1300,
    docs/audits/2026-12-24/r26-heights.md), so these are not lowered to the feet."""
    nodes = sorted((int(key), node["Position"]) for key, node in graph.items() if "SPIDER_RELIC" in node.get("Tags", ()))
    for index, (key, position) in enumerate(nodes, 1):
        yield ",".join(map(str, (index, *point(position), "SKYHANNI_REPO", f"node {key}")))


def mirror(read):
    for room, path, size, offset in MIRROR:
        source = read(path)
        jumps = {jump["from"]: jump["to"] + 1 for jump in source["shortCuts"]}
        for index, text in enumerate(source["locations"]):
            x, y, z = (n + offset for n in point(text))
            yield ",".join(map(str, (room, index + 1, x, y, z, size, jumps.get(index, ""), "SKYHANNI_REPO", "")))


def eggs(source):
    for theirs, places in source["apiEggLocations"].items():
        island, prefix = EGG_ISLANDS[theirs]
        for name, position in places.items():
            plain = name.removeprefix("todo_").removeprefix(prefix).replace("_", " ").capitalize()
            yield ",".join(map(str, (island, plain, *point(position), "SKYHANNI_REPO", "")))


def effigies(source):
    for index, position in enumerate(source["locations"], 1):
        yield ",".join(map(str, (index, *point(position), "SKYHANNI_REPO", "")))


def berberis(source):
    for index, field in enumerate(source["field_centers"], 1):
        yield ",".join(map(str, (index, *point(field["position"]), field["count"], "SKYHANNI_REPO", "")))


def buttons(source):
    """The stands are nodes of the island's graph, so at eye height: the feet are one lower."""
    index = 0
    for house, spots in source["houses"].items():
        for spot in spots:
            x, y, z = point(spot["position"])
            for position in spot["buttons"]:
                index += 1
                yield ",".join(map(str, (index, f"{house} House", x, y - 1, z, *point(position), "SKYHANNI_REPO", "")))


def blade(source):
    """Our own choice of enchantments, by what they do. The file only gives the name and the top level."""
    for group, names in BLADE.items():
        for name in names:
            entry = {**source["NORMAL"], **source["ULTIMATE"]}[name.lower()]
            # The file spells some ids its own way (looting_new, PROSECUTE); the item has the name in small letters.
            own = entry["nbtName"] if name == "Chimera" else re.sub(r"[ -]", "_", name.lower())
            yield ",".join((own, entry["loreName"], str(entry["maxLevel"]), group, "SKYHANNI_REPO", ""))


def shortest(nodes, start, end):
    """Edges count in the direction the file gives them: a drop leads down only."""
    cost, before, queue = {start: 0}, {}, [(0, start)]
    while queue:
        so_far, key = heapq.heappop(queue)
        if key == end:
            break
        if so_far > cost[key]:
            continue
        for other, length in nodes[key]["Neighbours"].items():
            if so_far + length < cost.get(other, math.inf):
                cost[other], before[other] = so_far + length, key
                heapq.heappush(queue, (so_far + length, other))
    path = [end]
    while path[-1] != start:
        path.append(before[path[-1]])
    return path[::-1]


def off_line(p, a, b):
    along = [n - m for m, n in zip(a, b)]
    t = sum((n - m) * d for m, n, d in zip(a, p, along)) / sum(d * d for d in along)
    return math.dist(p, [m + max(0, min(1, t)) * d for m, d in zip(a, along)])


def descent(nodes):
    """The shortest way to Rhys, thinned to its turns and height changes. No leg is longer than the longest edge of its path."""
    def named(name):
        return next(key for key, node in nodes.items() if node.get("Name") == name)

    end = named("Rhys")
    for way, start in WAYS.items():
        path = shortest(nodes, named(start), end)
        # A node is the block of the mapper's eyes: the block underfoot is two lower.
        places = [(x, y - 2, z) for x, y, z in (point(nodes[key]["Position"]) for key in path)]
        layers, seen = [], None
        for key in path:
            node = nodes[key]
            if "area" in node.get("Tags", ()) and node["Name"] in LAYERS:
                seen = LAYERS.index(node["Name"]) + 1
            layers.append(seen)
        first = next(layer for layer in layers if layer)
        layers = [layer or first for layer in layers]
        if layers != sorted(layers) or set(layers) != set(range(first, 5)):
            raise ValueError(f"{way} does not pass the layers in order: {layers}")
        longest = max(math.dist(a, b) for a, b in zip(places, places[1:]))
        kept = [0]
        while kept[-1] < len(path) - 1:
            here = kept[-1]
            step = here + 1
            while (step < len(path) - 1 and layers[step] == layers[step - 1]
                   and math.dist(places[here], places[step + 1]) <= longest
                   and all(off_line(places[i], places[here], places[step + 1]) <= STRAIGHT for i in range(here + 1, step + 1))):
                step += 1
            kept.append(step)
        # Two stops within one reach (our radius is 3) would answer in turns to a player who stands between them.
        kept = [i for n, i in enumerate(kept) if n in (0, len(kept) - 1) or layers[i] != layers[kept[n - 1]]
                or math.dist(places[i], places[kept[n + 1]]) >= NEAR]
        for number, index in enumerate(kept, 1):
            yield ",".join(map(str, (way, number, layers[index], *places[index], "SKYHANNI_REPO", "")))


def races(source):
    """The block underfoot, unlike graph nodes: a race's plates are two below theirs. The fractions are thin plates on it."""
    for race, categories in source["data"].items():
        for number, text in enumerate(categories[CATEGORY]["locations"], 1):
            yield ",".join(map(str, (race, number, *point(text), "SKYHANNI_REPO", "")))


def lobby(source):
    """Presents by lobby, with the ways in that the file knows, outermost first."""
    for where, places in source["presents"].items():
        ways = {}
        for way in source["presents_entrances"].get(where, ()):
            for number in re.match(r"Present ([\d &]+) Entrance", way["name"])[1].split("&"):
                ways.setdefault(int(number), []).append(" ".join(map(str, point(way["position"]))))
        for index, place in enumerate(places, 1):
            if place["name"] != f"Present {index}":
                raise ValueError(f"Out of order: {where} {place}")
            yield ",".join(map(str, (WINTER, where, index, *point(place["position"]),
                                     ";".join(ways.pop(index, ())), "SKYHANNI_REPO", "")))
        if ways:
            raise ValueError(f"Ways to no present: {where} {ways}")


def treasures(java, ours):
    """Our riddles and place names with Skyblocker's positions, joined by the riddle. A row with a position of our own stays."""
    theirs = {hint: ",".join(place.split()) for hint, place in re.findall(r'locations\.put\("([^"]+)", "([-\d ]+)"\);', java)}
    rows = [line for line in ours.splitlines() if line.startswith('"')]
    if {row[1:row.index('"', 1)] for row in rows} != set(theirs):
        raise ValueError("The riddles are not the same as ours")
    for row in rows:
        end = row.index('"', 1)
        place, _, _, _, source, note = row[end + 2:].split(",", 5)
        if source in ("WIKI", "RECORDED"):
            yield row
        else:
            yield f'{row[:end + 1]},{place},{theirs[row[1:end]]},SKYBLOCKER,{note}'


def hunter(folder, commit):
    file = OUT / "treasure_hunter.csv"
    comment = f"""# Treasure Hunter riddles and short place names (ours) for the Mushroom Desert.
# SKYBLOCKER rows: positions from Skyblocker, https://github.com/SkyblockerMod/Skyblocker, {HUNTER},
# commit {commit}, Copyright the Skyblocker contributors, LGPL-3.0-or-later (treasure_hunter.LICENSE.txt).
# Changed: only the positions, joined to our rows by the riddle. Built by tools/world/build_places.py. Not checked live by us.
# Other sources, which that script keeps: WIKI (by hand, https://hypixel-skyblock.fandom.com/wiki/Treasure_Hunter, CC BY-SA)
# and RECORDED (our own)."""
    java = (Path(folder) / HUNTER).read_text(encoding="utf-8")
    rows = list(treasures(java, file.read_text(encoding="utf-8")))
    file.write_text("\n".join([comment, "hint,place,x,y,z,source,note", *rows]) + "\n", encoding="utf-8", newline="\n")


def pieces(source):
    """Our own short hints: the file's sentences stay out. A profile saves the numbers."""
    if len(source) != len(PIECES):
        raise ValueError("The hints no longer fit the places")
    for index, ((_, zone, _, x, y, z), (theirs, hint)) in enumerate(zip(source, PIECES), 1):
        if zone != theirs:
            raise ValueError(f"Place {index} is in {zone} now, its hint is for {theirs}")
        if "," in zone + hint:
            raise ValueError(f"A comma does not fit our format: {zone}, {hint}")
        yield ",".join(map(str, (index, zone, x, y, z, hint, "VOLCADDONS", "")))


def montezuma(folder, commit):
    comment = f"""# VOLCADDONS rows: VolcAddons, https://github.com/volcmc/VolcAddons, {CATS},
# commit {commit}, MIT, Copyright (c) 2023 Allen Zheng (montezuma.LICENSE.txt).
# Built by tools/world/build_places.py volcaddons. Not checked live by us.
# Changed: our own format and hints. Number 7 is the bookshelf that opens the room, not the piece itself.
# A profile saves these numbers: never change them. Other source: RECORDED (our own)."""
    rows = pieces(json.loads((Path(folder) / CATS).read_text(encoding="utf-8")))
    (OUT / "montezuma.csv").write_text("\n".join([comment, "index,zone,x,y,z,hint,source,note", *rows]) + "\n",
                                       encoding="utf-8", newline="\n")


def write(name, path, commit, comment, header, rows):
    lines = [f"SKYHANNI_REPO rows: SkyHanni-REPO, {REPO}, {path},",
             f"commit {commit}, MIT, Copyright (c) 2022 hannibal2 ({name}.LICENSE.txt).",
             "Built by tools/world/build_places.py. Not checked live by us.", *comment]
    (OUT / f"{name}.csv").write_text("\n".join([*(f"# {line}" for line in lines), header, *rows]) + "\n",
                                     encoding="utf-8", newline="\n")


def main(folder, commit):
    def read(path):
        return json.loads((Path(folder) / path).read_text(encoding="utf-8"))

    write("enigma_souls", SOULS, commit, [
        "Changed: our own format. Zones and names are kept as the Rift Guide has them: they join the two.",
        "Other sources: WIKI (written by hand) and RECORDED (our own). No coordinates: a name only."],
        "zone,name,x,y,z,source,note", souls(read(SOULS)))
    write("spider_relics", DEN, commit, [
        "Changed: only the nodes tagged SPIDER_RELIC, numbered. A profile saves these numbers: never change them."],
        "index,x,y,z,source,note", relics(read(DEN)))
    write("mirrorverse_routes", ", ".join(path for _, path, _, _ in MIRROR), commit, [
        "Changed: one list, the lowest corner of each platform (the block you stand on) and its width; shortcuts as stop numbers.",
        "Other source: RECORDED (world.mirror_routes.record, or a /sbu record capture)."],
        "room,stop,x,y,z,size,shortcut,source,note", mirror(read))
    write("hoppity_eggs", EGGS, commit, [
        "Changed: only apiEggLocations, with our island ids. Names are Hypixel's internal ones made readable.",
        "Places where an egg may be, never where one is now. Other sources: WIKI (by hand) and RECORDED (our own)."],
        "island,name,x,y,z,source,note", eggs(read(EGGS)))
    write("blood_effigies", EFFIGIES, commit, [
        "Changed: numbered in the file's order, which is the order of the sidebar's symbols.",
        "Other sources: WIKI (by hand) and RECORDED (our own)."],
        "index,x,y,z,source,note", effigies(read(EFFIGIES)))
    write("berberis_fields", BERBERIS, commit, [
        "Changed: numbered in the file's order. The middle of each field and how many bushes it has; the order is not in the file.",
        "What the player sees in the field replaces it."],
        "index,x,y,z,bushes,source,note", berberis(read(BERBERIS)))
    write("wooden_buttons", BUTTONS, commit, [
        "Changed: one row per button, numbered in the file's order, with the place to stand for it, lowered from the eyes to the feet.",
        "A profile saves these numbers: never change them. Other source: RECORDED (our own)."],
        "index,house,stand_x,stand_y,stand_z,x,y,z,source,note", buttons(read(BUTTONS)))
    write("diana_blade_enchants", ENCHANTS, commit, [
        "Changed: only enchantments we chose by effect: Looting, more damage, and Chimera, which copies the pet's stats.",
        "A group holds alternatives: with one of them on the blade the others are not missing."],
        "id,name,top,group,source,note", blade(read(ENCHANTS)))
    write("deep_caverns_route", CAVERNS, commit, [
        "Changed: computed. The shortest way through the file's graph, one-way drops respected, from the /warp deep arrival and",
        "from two lifts to Rhys, thinned to turns and height changes. The block you stand on, two below the file's numbers.",
        f"Layers: {', '.join(f'{n} {name}' for n, name in enumerate(LAYERS, 1))}. For the island since patch 0.28."],
        "way,stop,layer,x,y,z,source,note", descent(read(CAVERNS)))
    write("dungeon_hub_races", RACES, commit, [
        "Changed: only the category with stops (no abilities or pearls, one way), numbered, heights without their fraction.",
        "The block you stand on. Other source: RECORDED (world.races.record, or a /sbu record capture)."],
        "race,stop,x,y,z,source,note", races(read(RACES)))
    write("lobby_presents", LOBBY, commit, [
        f"Changed: one list. The presents of winter {WINTER}, numbered by lobby. ways: how to get in, outermost first.",
        "Finds are saved by number: never change the numbers of a year."],
        "year,lobby,index,x,y,z,ways,source,note", lobby(read(LOBBY)))


if __name__ == "__main__":
    if sys.argv[1] == "volcaddons":
        montezuma(*sys.argv[2:4])
    else:
        main(*sys.argv[1:3])
        if len(sys.argv) > 3:
            hunter(*sys.argv[3:5])
