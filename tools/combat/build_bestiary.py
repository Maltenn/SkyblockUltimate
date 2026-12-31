"""The Bestiary's families with their kill goals from a NotEnoughUpdates-REPO checkout (MIT), for combat.bestiary.

python tools/combat/build_bestiary.py <NotEnoughUpdates-REPO folder> <its commit>
"""
import json
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/combat/src/main/resources/data/combat/bestiary.csv"
REPO = "https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO"
SOURCE = "constants/bestiary.json"
# Places as Hypixel's own menu writes them (live recording of 2026-12-14).
PLACES = {
    "dynamic": "Your Island", "hub": "Hub", "farming_1": "The Farming Islands", "garden": "The Garden",
    "combat_1": "Spider's Den", "combat_3": "The End", "crimson_isle": "Crimson Isle", "mining_2": "Deep Caverns",
    "mining_3": "Dwarven Mines", "crystal_hollows": "Crystal Hollows", "foraging_1": "The Park",
    "foraging_2": "Moonglade Marsh", "foraging_3": "Torrhus Canyon", "safari": "Critter Safari",
    "spooky_festival": "Spooky Festival", "catacombs": "The Catacombs", "fishing": "Fishing",
    "mythological_creatures": "Mythological Creatures", "jerry": "Jerry", "kuudra": "Kuudra", "lotus_atoll": "Lotus Atoll",
}
# Where the file is behind the game: name, bracket, last goal. Four single facts (docs/game/guides/bestiary.md, "Where every
# family ends"). The two new names are also in SkyHanni-REPO's SeaCreatures.json; the goals were read on the mobs' pages of
# the Minecraft Wiki, which no open data has yet. Drop a line once the file has it.
FIXES = {
    "Guardian Defender": ("Hub Guardian", "6", 250), "Deep Sea Protector": ("Outpost Protector", "7", 500),
    "Water Hydra": ("Water Hydra", "8", 50), "Honeyhog": ("Honeyhog", "c1", 125),
}
# Only there during an event, a mayor or a year.
EVENTS = {"spooky_festival", "mythological_creatures", "jerry", "fishing_festival", "winter"}
EVENT_MOBS = {"Shiny Pig"}
# Few kills, but each is a rare find: bracket 8 (Mythic catches and rare finds), Legendary critters and these.
RARE = {"8", "c5"}
RARE_MOBS = {"Plhlegblast", "Littlefoot", "Queen Ant", "Tewtil"}


def main(folder, commit):
    data = json.loads((Path(folder) / SOURCE).read_text(encoding="utf-8"))
    brackets = dict(data["brackets"])
    brackets.update({f"c{key}": goals for key, goals in data["bracketSets"]["CRITTERS"].items()})
    rows, used, fixed = [], set(), set()
    for area, place in PLACES.items():
        groups = {area: data[area]} if "mobs" in data[area] else {
            key: group for key, group in data[area].items() if isinstance(group, dict) and "mobs" in group}
        for key, group in groups.items():
            for mob in group["mobs"]:
                name, last = re.sub("§.", "", mob["name"]), mob["cap"]
                bracket = ("c" if mob.get("bracketType") == "CRITTERS" else "") + str(mob["bracket"])
                if name in FIXES:
                    fixed.add(name)
                    name, bracket, last = FIXES[name]
                if last not in brackets[bracket]:
                    raise SystemExit(f"{name}: {last} is no goal of bracket {bracket}")
                used.add(bracket)
                when = "event" if key in EVENTS or name in EVENT_MOBS else \
                    "rare" if bracket in RARE or name in RARE_MOBS else ""
                rows.append(f"{place},{name},{bracket},{brackets[bracket].index(last) + 1},{when}")
    left = {key for key, value in data.items() if isinstance(value, dict)} - {*PLACES, "brackets", "bracketSets"}
    if left or fixed != set(FIXES):
        raise SystemExit(f"New places {left} or gone names {set(FIXES) - fixed}: look before you build")
    head = [
        "Bestiary families, the bracket of kill goals each uses and its last tier.",
        f"NotEnoughUpdates-REPO, {REPO}, {SOURCE},",
        f"commit {commit}, MIT, Copyright (c) 2020 Moulberry",
        "(bestiary.LICENSE.txt). Built by tools/combat/build_bestiary.py. Not checked live by us, and not all of them:",
        "the game counts 20 tiers more. Changed: our own format, places as the menu names them, and four families",
        "brought up to date by hand: single facts, named with their source at FIXES in the tool.",
        "event: only there at times. rare: few kills, but each is a rare find.",
        "Lines with = are brackets, total kills for each tier. c: critters.",
    ]
    goals = [f"={key}," + ",".join(map(str, brackets[key])) for key in sorted(used)]
    OUT.write_text("\n".join([*(f"# {line}" for line in head), *goals, "place,name,bracket,tiers,when", *rows]) + "\n",
                   encoding="utf-8", newline="\n")
    print(len(rows), "families,", sum(int(row.split(",")[3]) for row in rows), "tiers")


if __name__ == "__main__":
    main(*sys.argv[1:3])
