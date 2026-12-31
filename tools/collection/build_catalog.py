#!/usr/bin/env python3
"""Builds the collection log catalogue from the NotEnoughUpdates-REPO drop tables.

Usage: python3 -I tools/collection/build_catalog.py <path to NotEnoughUpdates-REPO> [out.json]

The drop tables (which mob drops which item, and how often) come from
https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT License, Copyright (c) 2020 Moulberry.
Which sources exist, how they are grouped into tabs, their kill counts and their places are ours
(GROUPS below). Items that drop at 5 % or more are left out: the log is for rare drops, and the
"Discovered" tab in the game still records everything else. docs/collection-log.md explains the format.
"""
import csv
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "recipes"))  # python3 -I leaves our own folders out
from build_sources import PLACES, plain  # noqa: E402

SPECIES = Path(__file__).parents[2] / "features/fishing/src/main/resources/data/fishing/sea_creatures.csv"
MAX_CHANCE = 5.0  # percent; commoner drops are left out of the catalogue

ROMAN = ["", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"]
PET_TIERS = ["Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic"]


def kc(trigger, field=None, match=None, label="Kills"):
    spec = {"label": label, "trigger": trigger}
    if field:
        spec["field"] = field
    if match:
        spec["match"] = match
    return spec


SLAYER = "slayer.boss_slain"
FLOOR = "dungeon.boss_defeated"
SC = "fishing.species_caught"
CORPSE = "mining.corpse_looted"
PEST = "garden.pest_kill"
DIANA = "diana.creature_dug"
AREA_BOSS = "area_boss.killed"



def slayer(names):
    """Kill count and place of a slayer. The quest is named with its tier: "Revenant Horror V"."""
    match = f"(?:{names})(?: [IVX]+)?"
    return kc(SLAYER, "boss", match), {"slayer": match}


# (tab, source id, source name, NEU id regex, kill count, where). Order is the order in the log.
GROUPS = [
    ("Slayers", "revenant", "Revenant Horror", r"REVENANT_HORROR_\d_BOSS",
     *slayer("Revenant Horror|Atoned Horror")),
    ("Slayers", "tarantula", "Tarantula Broodfather", r"TARANTULA_BROODFATHER_\d_BOSS",
     *slayer("Tarantula Broodfather|Conjoined Brood")),
    ("Slayers", "sven", "Sven Packmaster", r"SVEN_PACKMASTER_\d_BOSS",
     *slayer("Sven Packmaster|Packmaster Soul")),
    ("Slayers", "voidgloom", "Voidgloom Seraph", r"VOIDGLOOM_SERAPH_\d_BOSS",
     *slayer("Voidgloom Seraph")),
    ("Slayers", "inferno", "Inferno Demonlord", r"INFERNO_DEMONLORD_\d_BOSS",
     *slayer("Inferno Demonlord")),
    ("Slayers", "bloodfiend", "Riftstalker Bloodfiend", r"RIFTSTALKER_BLOODFIEND_\d_BOSS",
     *slayer("Riftstalker Bloodfiend|Bloodfiend")),
    ("Slayers", "slayer_minibosses", "Slayer minibosses",
     r"(REVENANT_SYCOPHANT|REVENANT_CHAMPION|DEFORMED_REVENANT|ATONED_CHAMPION|ATONED_REVENANT|TARANTULA_VERMIN|"
     r"TARANTULA_BEAST|MUTANT_TARANTULA|PACK_ENFORCER|SVEN_FOLLOWER|SVEN_ALPHA|VOIDLING_DEVOTEE|VOIDLING_RADICAL|"
     r"VOIDCRAZED_MANIAC|FLARE_DEMON|KINDLEHEART_DEMON|BURNINGSOUL_DEMON)_MINIBOSS", None, {}),

    ("Dungeons", "f1", "Floor 1 · Bonzo", r"BONZO_BOSS", kc(FLOOR, "floor", "F1|M1", "Runs"), {"floor": "F1|M1"}),
    ("Dungeons", "f2", "Floor 2 · Scarf", r"SCARF_BOSS", kc(FLOOR, "floor", "F2|M2", "Runs"), {"floor": "F2|M2"}),
    ("Dungeons", "f3", "Floor 3 · The Professor", r"PROFESSOR_BOSS", kc(FLOOR, "floor", "F3|M3", "Runs"), {"floor": "F3|M3"}),
    ("Dungeons", "f4", "Floor 4 · Thorn", r"THORN_BOSS", kc(FLOOR, "floor", "F4|M4", "Runs"), {"floor": "F4|M4"}),
    ("Dungeons", "f5", "Floor 5 · Livid", r"LIVID_BOSS", kc(FLOOR, "floor", "F5|M5", "Runs"), {"floor": "F5|M5"}),
    ("Dungeons", "f6", "Floor 6 · Sadan", r"SADAN_BOSS", kc(FLOOR, "floor", "F6|M6", "Runs"), {"floor": "F6|M6"}),
    ("Dungeons", "f7", "Floor 7 · Necron", r"NECRON_BOSS", kc(FLOOR, "floor", "F7|M7", "Runs"), {"floor": "F7|M7"}),
    ("Dungeons", "dungeon_mobs", "Dungeon mobs",
     r"(SHADOW_ASSASSIN|KING_MIDAS|ANGRY_ARCHEOLOGIST|\w+_LOST_ADVENTURER|FROZEN_ADVENTURER)_MINIBOSS|"
     r"(MIMIC|UNDEAD|WITHER_SKELETON|CRYPT_\w+|SKELETON_MASTER|SKELETON_LORD|ZOMBIE_LORD|ZOMBIE_COMMANDER|"
     r"SUPER_ARCHER|SUPER_TANK_ZOMBIE|SKELETOR|SKELETOR_PRIME|WITHERMANCER|WITHER_GUARD|WITHER_MINER|"
     r"SNIPER|SHADOW|FELS|SCARED_SKELETON|LONELY_SPIDER|CELLAR_SPIDER)_MONSTER|BAT_CATACOMBS_CREATURE",
     None, {"island": "dungeon"}),

    ("Fishing", "water", "Water",
     r"(SQUID|SEA_WALKER|NIGHT_SQUID|SEA_GUARDIAN|SEA_WITCH|SEA_ARCHER|RIDER_OF_THE_DEEP|CATFISH|CARROT_KING|"
     r"AGARIMOO|SEA_LEECH|GUARDIAN_DEFENDER|DEEP_SEA_PROTECTOR|WATER_HYDRA|THE_SEA_EMPEROR|OASIS_RABBIT|OASIS_SHEEP|"
     r"POISONED_WATER_WORM|WATER_WORM|MITHRIL_GRUBBER|ABYSSAL_MINER|FROG_MAN|SNAPPING_TURTLE|BLUE_RINGED_OCTOPUS|"
     r"WIKI_TIKI|MANTA_RAY|HUB_GUARDIAN|OUTPOST_PROTECTOR|GIANT_ISOPOD|DROWNED_CAPTAIN|PUDDLE_JUMPER|SQUID)_SC",
     kc(SC, label="Catches"), {}),
    ("Fishing", "lava", "Lava",
     r"(MAGMA_SLUG|MOOGMA|LAVA_LEECH|PYROCLASTIC_WORM|LAVA_FLAME|FIRE_EEL|TAURUS|THUNDER|LORD_JAWBUS|PLHLEGBLAST|"
     r"FLAMING_WORM|LAVA_BLAZE|LAVA_PIGMAN|FIERY_SCUTTLER|RAGNAROK|FRIED_CHICKEN|FIREPROOF_WITCH|MAGMA_PILLAR|"
     r"BRINELING|VOLCANIC_SNAIL)_SC", kc(SC, label="Catches"), {}),
    ("Fishing", "spooky", "Spooky Festival",
     r"(SCARECROW|NIGHTMARE|WEREWOLF|PHANTOM_FISHER|GRIM_REAPER)_SC", kc(SC, label="Catches"), {}),
    ("Fishing", "winter", "Jerry's Workshop",
     r"(FROZEN_STEVE|FROSTY|GRINCH|NUTCRACKER|YETI|REINDRAKE)_SC", kc(SC, label="Catches"), {}),
    ("Fishing", "sharks", "Fishing Festival",
     r"(NURSE_SHARK|BLUE_SHARK|TIGER_SHARK|GREAT_WHITE_SHARK)_SC", kc(SC, label="Catches"), {}),
    ("Fishing", "bayou", "Backwater Bayou",
     r"(BAYOU_SLUDGE|ALLIGATOR|TITANOBOA|BANSHEE|BOGGED|WETWING|DUMPSTER_DIVER|TRASH_GOBBLER)_SC",
     kc(SC, label="Catches"), {}),
    ("Fishing", "galatea", "Galatea waters",
     r"(ENT|TADGANG|THE_LOCH_EMPEROR|ATOLL_CROAKER|LOTUS_GUARDIAN|STRIDERSURFER|GORF|FROG_PRINCE|NESSIE|INKLING|"
     r"HAGGARD|SILKBREEZE|SPRAWL|TORRID|JUMPIN_JACK)_SC", kc(SC, label="Catches"), {}),
    ("Fishing", "fishing_other", "Other sea creatures", r"\w+_SC", kc(SC, label="Catches"), {}),

    ("Mining", "corpses", "Glacite corpses", r"SKYBLOCK_CORPSE_\w+", kc(CORPSE, label="Looted"),
     {"island": "glacite_mineshafts"}),
    ("Mining", "crystal_hollows", "Crystal Hollows",
     r"(AUTOMATON|YOG|THYST|KEY_GUARDIAN|STAR_SENTRY|SCATHA|EXECUTIVE_\w+|GRUNT|TEAM_TREASURITE\w*|"
     r"BUTTERFLY|SLUDGE|GOLDEN_GOBLIN|DIAMOND_GOBLIN|WORM|BAL)_(MONSTER|CREATURE|BOSS)|BOSS_CORLEONE_BOSS",
     None, {"island": "crystal_hollows"}),
    ("Mining", "dwarven", "Dwarven Mines",
     r"(GOBLIN\w*|GHOST|POWDER_GHAST|TREASURE_HOARDER|ICE_WALKER|GLACITE_WALKER|STAR_SENTRY)_(MONSTER|CREATURE)",
     None, {"island": "dwarven_mines"}),
    ("Mining", "mineshafts", "Glacite Mineshafts", r"GLACITE_(BOWMAN|CAVER|MAGE|MUTT)_MONSTER", None,
     {"island": "glacite_mineshafts"}),
    ("Mining", "deep_caverns", "Deep Caverns",
     r"(LAPIS_ZOMBIE|REDSTONE_PIGLIN|EMERALD_SLIME|MINER_ZOMBIE|MINER_SKELETON|SNEAKY_CREEPER)_MONSTER", None,
     {"island": "deep_caverns"}),

    ("Farming", "pests", "Pests",
     r"(BEETLE|CRICKET|EARTHWORM|FIELD_MOUSE|FLY|LOCUST|MITE|MOSQUITO|MOTH|RAT|SLUG|DRAGONFLY|FIREFLY|"
     r"PRAYING_MANTIS)_CREATURE", kc(PEST), {"island": "garden"}),

    ("Combat", "dragons", "Ender Dragons", r"\w+_ENDER_DRAGON_BOSS", kc("dragon.down"), {"island": "the_end"}),
    ("Combat", "the_end", "The End",
     r"(ZEALOT|ZEALOT_BRUISER|ZEALOT_SPECIAL|ENDERMAN|ENDERMITE|NEST_ENDERMITE|OBSIDIAN_DEFENDER|WATCHER|"
     r"VOIDLING_EXTREMIST|VOIDLING_FANATIC|SEER)_MONSTER|END_STONE_PROTECTOR_BOSS", None, {"island": "the_end"}),
    ("Combat", "spiders_den", "Spider's Den",
     r"ARACHNE_BOSS|ARACHNES_\w+|BROOD_MOTHER_MINIBOSS|(\w+_SPIDER|SPIDER_JOCKEY|RAIN_SLIME|TOXIC_RAIN_SLIME|"
     r"GRAVEYARD_ZOMBIE)_MONSTER", kc(AREA_BOSS, "boss", "Arachne|Broodmother"), {"island": "spiders_den"}),
    ("Combat", "crimson", "Crimson Isle",
     r"(ASHFANG|BLADESOUL|BARBARIAN_DUKE_X|MAGE_OUTLAW)_MINIBOSS|MAGMA_CUBE_BOSS|"
     r"(VANQUISHER|MILLENIA_AGED_BLAZE|FLARE|BEZAL|KADA_KNIGHT|HELLWISP|WITHER_SPECTRE|SMOLDERING_BLAZE|"
     r"MUSHROOM_BULL|MAGMA_CUBE_RIDER|DIVE_GHAST|FLAMING_SPIDER|MATCHO|WITHER_GOURD|MUTATED_BLAZE|"
     r"BLAZE|GHAST|MAGMA_CUBE|WRAITH|PHANTOM_SPIRIT)_MONSTER|CINDERBAT_CREATURE",
     None, {"island": "crimson_isle"}),
    ("Combat", "diana", "Mythological Ritual",
     r"(MINOS_INQUISITOR|MINOS_CHAMPION|MINOS_HUNTER|MINOTAUR|GAIA_CONSTRUCT|SIAMESE_LYNXES|KING_MINOS|SPHINX|"
     r"MANTICORE|HARPY|CRETAN_BULL|STRANDED_NYMPH)_MONSTER", kc(DIANA, label="Dug"), {"island": "hub"}),
    ("Combat", "spooky_mobs", "Spooky Festival",
     r"HEADLESS_HORSEMAN_BOSS|(CRAZY_WITCH|SCARY_JERRY|TRICK_OR_TREATER|WITHER_GOURD|PHANTOM_SPIRIT|"
     r"WRAITH)_MONSTER", None, {}),
    ("Combat", "rift", "The Rift",
     r"(BACTE|LEECH_SUPREME|SUN_GECKO)_BOSS|(VOLT|TIMESTALK_CLONE|SHY|SPLATTER|CRUX\w*)_MONSTER", None,
     {"island": "the_rift"}),

    ("Misc", "gifts", "Gifts", r"(RED|GREEN|WHITE|PARTY)_GIFT|SEAL_TREAT_BAG", None, {}),
    ("Misc", "tree_gifts", "Tree gifts", r"SKYBLOCK_\w+_TREE_GIFTS", None, {}),
    ("Misc", "shiny_pigs", "Shiny pigs", r"SHINY_PIG_CREATURE", None, {}),
    ("Misc", "other_mobs", "Other mobs", r".+", None, {}),
]

# Hand-written: Kuudra's chest loot is not in the NEU drop tables. Names checked against NEU item names.
KUUDRA = ("Kuudra", "kuudra", "Kuudra", kc("kuudra.run_done", label="Runs"), {"island": "kuudras_hollow"},
          ["BURNING_KUUDRA_CORE", "FIERY_KUUDRA_CORE", "INFERNAL_KUUDRA_CORE", "ENRAGER", "TENTACLE_DYE",
           "WHEEL_OF_FATE", "KUUDRA_MANDIBLE", "HELLSTORM_STAFF", "RUNIC_STAFF", "HOLLOW_WAND",
           "ULTIMATE_FATAL_TEMPO;1", "ULTIMATE_INFERNO;1"])


def species_of(path):
    """Our sea creature keys by the first fishing group that names them, so that a catch counts only where it belongs."""
    with open(path, encoding="utf-8") as rows:
        keys = [row["key"] for row in csv.DictReader(rows)]
    groups = [(sid, re.compile(pattern)) for tab, sid, _, pattern, _, _ in GROUPS if tab == "Fishing"]
    found = {}
    for key in keys:
        names = [key.upper() + "_SC", "THE_" + key.upper() + "_SC"]
        if key.endswith("_mithril_grubber"):
            names = ["MITHRIL_GRUBBER_SC"]
        sid = next(sid for sid, rx in groups if any(rx.fullmatch(name) for name in names))
        found.setdefault(sid, []).append(key)
    return found


def shard_ids(repo):
    """NEU names a shard by its attribute, the game's item list and the Bazaar by an id of its own."""
    rows = json.loads((repo / "constants/attribute_shards.json").read_text(encoding="utf-8"))["attributes"]
    return {row["internalName"]: row["bazaarName"] for row in rows if row["bazaarName"].strip()}


def strip(text):
    return re.sub("§.", "", text).strip()


# Enchantments the game renamed; the id kept the old name (SkyHanni-REPO constants/Enchants.json).
RENAMED = {"LOOTING_NEW": "Looting", "ARCANE": "Woodsplitter", "MAGMARIZER": "Pyroclasm",
           "ULTIMATE_REITERATE": "Duplex", "COUNTER_STRIKE": "Counter-Strike"}


def title_from_id(base):
    if base in RENAMED:
        return RENAMED[base]
    words = base.removeprefix("ULTIMATE_").split("_")
    small = {"of", "the", "and"}
    return " ".join(w.lower() if i and w.lower() in small else w.capitalize() for i, w in enumerate(words))


def display(items, item_id):
    """The name the game shows, or None for an item the repo does not know."""
    data = items.get(item_id)
    if data is None:
        return None
    name = re.sub(r"^[^\w◆\[(]+", "", strip(data.get("displayname", "")))
    if ";" in item_id and data.get("itemid") == "minecraft:enchanted_book":
        base, level = item_id.split(";", 1)
        return f"{title_from_id(base)} {ROMAN[int(level)] if int(level) < len(ROMAN) else level}"
    if name.startswith("[Lvl"):
        base = re.sub(r"^\[Lvl [^\]]*\]\s*", "", name)
        tier = int(item_id.split(";", 1)[1]) if ";" in item_id else 0
        return f"{PET_TIERS[tier] if tier < len(PET_TIERS) else ''} {base} Pet".strip()
    return name or None


def chance(text):
    """Percent as a number, or None when the table gives none or a per-hit rate."""
    if text is None:
        return None
    m = re.fullmatch(r"\s*([\d.,]+)%\s*", str(text))
    return float(m.group(1).replace(",", "")) if m else None


def main():
    repo = Path(sys.argv[1])
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(
        "features/everyday/src/main/resources/skyblockultimate/collection_log.json")
    items = {}
    for path in sorted((repo / "items").glob("*.json")):
        data = json.loads(path.read_text(encoding="utf-8"))
        items[data["internalname"]] = data
    tables = []  # (internal name, drops, name in the game, place)
    for name, data in sorted(items.items()):
        for recipe in data.get("recipes", []):
            if recipe.get("type") == "drops":
                place = "Fishing" if name.endswith("_SC") and recipe.get("panorama") == "hub" else PLACES.get(recipe.get("panorama"), "")
                tables.append((name, recipe.get("drops", []), plain(recipe["name"]).split(" (Sea Creature)")[0], place))
    shards = shard_ids(repo)
    species = species_of(SPECIES)
    taken = set()
    sources = []
    for tab, sid, sname, pattern, count, where in GROUPS:
        rx = re.compile(pattern)
        best, mobs = {}, {}
        for index, (mob, drops, called, place) in enumerate(tables):
            if index in taken or not rx.fullmatch(mob):
                continue
            taken.add(index)
            for drop in drops:
                item_id = str(drop.get("id", "")).split(":")[0]
                if not item_id or item_id.startswith("SKYBLOCK_COIN"):
                    continue
                pct = chance(drop.get("chance"))
                mobs.setdefault(shards.get(item_id, item_id), []).append(None if pct is None else f"{called}|{place}|{pct:g}")
                if pct is not None and pct >= MAX_CHANCE:
                    continue
                if pct is None and not re.search(r"(?<!MINI)BOSS$|GIFTS?$|TREAT_BAG$", mob):
                    continue  # no rate for a mob or miniboss: a guaranteed common drop or a token
                if items.get(item_id, {}).get("vanilla") or item_id.endswith("_ITEM"):
                    continue  # plain Minecraft items (a carrot from a zombie) are no collection slot
                if item_id.startswith(("ENCHANTED_", "COMPACTED_")) and item_id != "ENCHANTED_BOOK_BUNDLE":
                    continue  # compacted materials are loot, not collection slots
                shown = display(items, item_id)
                if shown is None:
                    continue
                if item_id.startswith("ATTRIBUTE_SHARD"):
                    if item_id not in shards or pct is None:
                        continue  # without a rate it is caught in a hunt, not dropped
                    item_id = shards[item_id]
                old = best.get(item_id)
                if old is None or (pct is not None and (old["chance"] is None or pct < old["chance"])):
                    best[item_id] = {"id": item_id, "name": shown, "chance": pct}
        for item_id, entry in best.items():
            # Only when the table says it for every mob of this source; what they are together is in docs/drop-chances.md.
            if None not in mobs[item_id]:
                entry["mobs"] = ";".join(dict.fromkeys(mobs[item_id]))
        ordered = sorted(best.values(), key=lambda e: -(e["chance"] if e["chance"] is not None else 100))
        sources.append((tab, sid, sname, count, where, ordered))
    tab, sid, sname, count, where, ids = KUUDRA
    sources.insert(next(i for i, s in enumerate(sources) if s[0] == "Fishing"),
                   (tab, sid, sname, count, where,
                    [{"id": i, "name": display(items, i), "chance": None} for i in ids if display(items, i)]))
    tabs = []
    for tab, sid, sname, count, where, entries in sources:
        if not entries:
            continue
        if not tabs or tabs[-1]["name"] != tab:
            tabs.append({"name": tab, "sources": []})
        source = {"id": sid, "name": sname}
        if tab == "Fishing":
            count = kc(SC, "species", "|".join(species[sid]), "Catches")
        if count:
            source["kc"] = count
        if where:
            source["where"] = where
        source["items"] = [{k: v for k, v in e.items() if v is not None} for e in entries]
        tabs[-1]["sources"].append(source)
    catalog = {
        "version": 1,
        "notice": "Drop tables from NotEnoughUpdates-REPO (https://github.com/NotEnoughUpdates/"
                  "NotEnoughUpdates-REPO), MIT License, Copyright (c) 2020 Moulberry. Grouping, kill counts "
                  "and places by Skyblock Ultimate. Built by tools/collection/build_catalog.py.",
        "tabs": tabs,
    }
    out.write_text(json.dumps(catalog, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    total = sum(len(s["items"]) for t in tabs for s in t["sources"])
    print(f"{out}: {len(tabs)} tabs, {sum(len(t['sources']) for t in tabs)} sources, {total} items")


if __name__ == "__main__":
    main()
