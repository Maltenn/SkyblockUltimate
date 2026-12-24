"""Places for features/world from a SkyHanni-REPO checkout (MIT): Enigma Souls, Spider's Den relics, Mirrorverse routes,
Hoppity eggs and Blood Effigies.

python tools/world/build_places.py <SkyHanni-REPO folder> <its commit>
"""
import json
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
    """Path nodes, so each is a block to stand on beside the relic."""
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


if __name__ == "__main__":
    main(*sys.argv[1:3])
