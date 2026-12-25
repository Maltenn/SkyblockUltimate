"""What each Greenhouse mutation grows from, for features/garden, from a SkyShards-Greenhouse checkout (MIT).

python tools/garden/build_mutations.py <SkyShards-Greenhouse folder> <its commit>
"""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/garden/src/main/resources/data/garden/mutations.csv"
SOURCE = "public/greenhouse/data.json"
# Crops whose SkyBlock item id is not the file's key in capitals.
IDS = {"cocoa_beans": "INK_SACK:3", "carrot": "CARROT_ITEM", "potato": "POTATO_ITEM", "nether_wart": "NETHER_STALK",
       "sunflower": "DOUBLE_PLANT", "fire": "FIRE"}
# As the game writes it (Bazaar, our recording of 2026-12-14).
NAMES = {"do_not_eat_shroom": "Do-not-eat-shroom", "sugar_cane": "Cane", "cocoa_beans": "Cocoa", "dead_plant": "Dead Plant",
         "fire": "Fire"}
# What the file says with a code word instead of plants.
SPECIAL = {"requires_zero_adjacent": "Grows with nothing in the 8 slots around it",
           "explode_turtlellini_with_blastberry": "Blow up a Turtlellini twice with Blastberries",
           "all_positive_crop_effects": "Grows under every good crop effect at its top tier",
           "grow_the_jerryseed": "Plant a Fertilized Jerryseed"}
# Where our own checked guide knows better (docs/game/guides/greenhouse.md).
CHANCE = {"ashwreath": 15, "lonelily": 6}


def rows(data):
    plants = {**data["crops"], **data["mutations"]}

    def item(key):
        return IDS.get(key, key.upper())

    def name(key):
        return NAMES.get(key) or plants[key]["name"]

    for key, plant in data["mutations"].items():
        needs = [f'{need["count"]}*{item(need["crop"])}*{name(need["crop"])}*{plants.get(need["crop"], {}).get("size", 1)}'
                 for need in plant["requirements"]]
        way = SPECIAL[plant["special"]] if "special" in plant else ""
        if bool(needs) == bool(way):
            raise ValueError(f"{key} needs either plants or a special way")
        # A weight of 0 is no chance per cycle: these do not grow by themselves.
        fields = (item(key), name(key), plant["rarity"], plant["size"], plant["ground"].replace("_", " "),
                  plant["growth_stages"], f'{CHANCE.get(key, plant["spawn_weight"]):g}', ";".join(needs), way)
        if any("," in str(field) for field in fields):
            raise ValueError(f"A comma does not fit our format: {fields}")
        yield ",".join(map(str, fields))


def main(folder, commit):
    data = json.loads((Path(folder) / SOURCE).read_text(encoding="utf-8"))
    comment = f"""# What each Greenhouse mutation grows from. Source: SkyShards-Greenhouse, https://github.com/Campionnn/SkyShards-Greenhouse,
# {SOURCE}, commit {commit}, MIT, Copyright (c) 2026 Campion (mutations.LICENSE.txt).
# Built by tools/garden/build_mutations.py. Not checked live by us.
# Changed: only these columns, with SkyBlock item ids and our own words for the four special ways, and
# the chance of Ashwreath (30 there) and Lonelily (0.6), as docs/game/guides/greenhouse.md has it from the wiki.
# needs: count*item id*name*width in slots. chance: percent a growth cycle, 0 when it does not come by itself."""
    lines = [comment, "id,name,rarity,size,ground,stages,chance,needs,way", *rows(data)]
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main(*sys.argv[1:3])
