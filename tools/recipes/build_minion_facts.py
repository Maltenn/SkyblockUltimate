"""python3 -I tools/recipes/build_minion_facts.py NEU_CHECKOUT CACHE_FOLDER

Writes data/items/minion_facts.tsv: what each minion makes in one harvest, what a Super Compactor 3000 turns that into,
fuels, minion upgrades and the collection or slayer level that opens each minion. Every row names its source:
- NEU_CHECKOUT, https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT: recipes, item lore, what a mob drops
- Hypixel's public /v2/resources/skyblock/collections (downloaded into CACHE_FOLDER when missing) and its patch notes
- "Minecraft": what the block or plant drops in Minecraft itself, by the rule written beside it
- "Fandom <page>": a single fact stated on that page of https://hypixel-skyblock.fandom.com (CC BY-SA), checked by hand;
  the number is the revision that was read
Other wikis are no source: do not add a row from one. What has no source here is no drop but a row "unknown", and the page
says so.
"""
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/items/src/main/resources/data/items"
HYPIXEL = "https://api.hypixel.net/v2/resources/skyblock/"

# --- what a harvest brings while nobody is on the island, the main item first ---

# Minecraft's rule: what one block or plant drops, on average.
ITSELF, CROP = "Minecraft: the block drops itself", "Minecraft: a ripe one drops"
RULES = {
    "COBBLESTONE_GENERATOR": ("COBBLESTONE", 1, ITSELF),
    "OBSIDIAN_GENERATOR": ("OBSIDIAN", 1, ITSELF),
    "SAND_GENERATOR": ("SAND", 1, ITSELF),
    "RED_SAND_GENERATOR": ("SAND:1", 1, ITSELF),
    "GRAVEL_GENERATOR": ("GRAVEL", 1, ITSELF + "; no flint while away, Fandom Gravel Minion 606945"),
    "MYCELIUM_GENERATOR": ("MYCEL", 1, ITSELF),
    "ICE_GENERATOR": ("ICE", 1, ITSELF),
    "ENDER_STONE_GENERATOR": ("ENDER_STONE", 1, ITSELF),
    "IRON_GENERATOR": ("IRON_ORE", 1, ITSELF),
    "GOLD_GENERATOR": ("GOLD_ORE", 1, ITSELF),
    "PUMPKIN_GENERATOR": ("PUMPKIN", 1, ITSELF),
    "LILY_PAD_GENERATOR": ("WATER_LILY", 1, ITSELF),
    "COAL_GENERATOR": ("COAL", 1, "Minecraft: the ore drops 1"),
    "DIAMOND_GENERATOR": ("DIAMOND", 1, "Minecraft: the ore drops 1"),
    "EMERALD_GENERATOR": ("EMERALD", 1, "Minecraft: the ore drops 1"),
    "QUARTZ_GENERATOR": ("QUARTZ", 1, "Minecraft: the ore drops 1"),
    "REDSTONE_GENERATOR": ("REDSTONE", 4.5, "Minecraft: the ore drops 4 to 5"),
    "LAPIS_GENERATOR": ("INK_SACK:4", 6, "Minecraft: the ore drops 4 to 8 (since 1.14 it is 4 to 9); Fandom Lapis Minion 410079"),
    "GLOWSTONE_GENERATOR": ("GLOWSTONE_DUST", 3, "Minecraft: the block drops 2 to 4"),
    "CLAY_GENERATOR": ("CLAY_BALL", 4, "Minecraft: the block drops 4"),
    "SNOW_GENERATOR": ("SNOW_BALL", 4, "Minecraft: the block drops 4"),
    "MELON_GENERATOR": ("MELON", 5, "Minecraft: the block drops 3 to 7"),
    "COCOA_GENERATOR": ("INK_SACK:3", 3, CROP + " 3"),
    "WHEAT_GENERATOR": ("WHEAT", 1, CROP + " 1"),
}
# What the mob's page in NotEnoughUpdates-REPO says it drops, read from there: file, and the level where it has several.
# Things a mob drops that do not come from a minion are not listed.
MOBS = {
    "BLAZE_GENERATOR": ("BLAZE_MONSTER", 140, ["BLAZE_ROD"]),
    "CAVESPIDER_GENERATOR": ("CAVE_SPIDER_MONSTER", 3, ["SPIDER_EYE"]),
    "CHICKEN_GENERATOR": ("CHICKEN_CREATURE", 1, ["RAW_CHICKEN", "FEATHER"]),
    "COW_GENERATOR": ("COW_CREATURE", 1, ["RAW_BEEF", "LEATHER"]),
    "CREEPER_GENERATOR": ("CREEPER_MONSTER", 1, ["SULPHUR"]),
    "ENDERMAN_GENERATOR": ("ENDERMAN_PRIVATE_ISLAND_MONSTER", None, ["ENDER_PEARL"]),
    "GHAST_GENERATOR": ("GHAST_MONSTER", 140, ["GHAST_TEAR"]),
    "PIG_GENERATOR": ("PIG_CREATURE", 1, ["PORK"]),
    "RABBIT_GENERATOR": ("RABBIT_CREATURE", 1, ["RABBIT"]),
    "SHEEP_GENERATOR": ("SHEEP_CREATURE", 1, ["MUTTON", "WOOL"]),
    "SKELETON_GENERATOR": ("SKELETON_MONSTER", None, ["BONE"]),
    "SPIDER_GENERATOR": ("SPIDER_MONSTER", None, ["STRING", "SPIDER_EYE"]),
    "SQUID_GENERATOR": ("SQUID_SC", 1, ["INK_SACK"]),
    "ZOMBIE_GENERATOR": ("ZOMBIE_MONSTER", None, ["ROTTEN_FLESH", "POISONOUS_POTATO", "POTATO_ITEM", "CARROT_ITEM"]),
}
# A squid can bring more than one, and nobody says how many a minion gets.
LOW = {"SQUID_GENERATOR"}
# Single facts: minion, item, amount, mark, source.
LOG, FISH = "3 a tree while away, Fandom ", "one item a catch, Fandom Fishing Minion 601890 (before patch 0.28 split it up)"
FACTS = [
    ("CAVESPIDER_GENERATOR", "STRING", 1, "", "Hypixel, patch notes 0.27.3 (the repository still says half)"),
    ("CACTUS_GENERATOR", "CACTUS", 3, "single", "Fandom Cactus Minion 408554"),
    ("SUGAR_CANE_GENERATOR", "SUGAR_CANE", 3, "single", "Fandom Sugar Cane Minion 374685"),
    ("CARROT_GENERATOR", "CARROT_ITEM", 3, "single", "2 to 4, Fandom Carrot Minion 615498"),
    ("POTATO_GENERATOR", "POTATO_ITEM", 3, "single", "2 to 4, Fandom Potato Minion 615496"),
    ("NETHER_WARTS_GENERATOR", "NETHER_STALK", 2.5, "single", "2 to 3, Fandom Nether Wart Minion 606943"),
    ("WHEAT_GENERATOR", "SEEDS", 1.5, "single", "1 to 2, Fandom Wheat Minion 575519"),
    ("MUSHROOM_GENERATOR", "RED_MUSHROOM", 0.5, "single", "one or the other, Fandom Mushroom Minion 504559"),
    ("MUSHROOM_GENERATOR", "BROWN_MUSHROOM", 0.5, "single", "one or the other, Fandom Mushroom Minion 504559"),
    ("OAK_GENERATOR", "LOG", 3, "single", LOG + "Oak Minion 599580"),
    ("SPRUCE_GENERATOR", "LOG:1", 3, "single", LOG + "Spruce Minion 599582"),
    ("BIRCH_GENERATOR", "LOG:2", 3, "single", LOG + "Birch Minion 599581"),
    ("JUNGLE_GENERATOR", "LOG:3", 3, "single", LOG + "Jungle Minion 599586"),
    ("ACACIA_GENERATOR", "LOG_2", 3, "single", LOG + "Acacia Minion 599584"),
    ("DARK_OAK_GENERATOR", "LOG_2:1", 3, "single", LOG + "Dark Oak Minion 599583"),
    ("MITHRIL_GENERATOR", "MITHRIL_ORE", 2, "single", "Fandom Mithril Minion 566240"),
    ("HARD_STONE_GENERATOR", "HARD_STONE", 2, "differ", "Fandom Minion Data 615355; its Hard Stone Minion 602038 says 1"),
    ("SLIME_GENERATOR", "SLIME_BALL", 1.8, "single", "Fandom Slime Minion 439078"),
    ("MAGMA_CUBE_GENERATOR", "MAGMA_CREAM", 1.8, "single", "Fandom Magma Cube Minion 368032"),
    ("RABBIT_GENERATOR", "RABBIT_FOOT", 0.7, "single", "35%, doubled on 2025-07-08, Fandom Rabbit Minion 589254"),
    ("RABBIT_GENERATOR", "RABBIT_HIDE", 0.7, "single", "35%, doubled on 2025-07-08, Fandom Rabbit Minion 589254"),
    ("REVENANT_GENERATOR", "ROTTEN_FLESH", 3, "single", "1 to 5, Fandom Revenant Minion 570012"),
    ("REVENANT_GENERATOR", "DIAMOND", 0.2, "single", "Fandom Revenant Minion 570012"),
    ("TARANTULA_GENERATOR", "STRING", 3.16, "single", "Fandom Tarantula Minion 401867"),
    ("TARANTULA_GENERATOR", "SPIDER_EYE", 1, "single", "Fandom Tarantula Minion 401867"),
    ("TARANTULA_GENERATOR", "IRON_INGOT", 0.2, "single", "Fandom Tarantula Minion 401867"),
    ("VOIDLING_GENERATOR", "OBSIDIAN", 2.42, "single", "Fandom Voidling Minion 609523"),
    ("VOIDLING_GENERATOR", "QUARTZ", 0.4, "single", "Fandom Voidling Minion 609523"),
    ("VOIDLING_GENERATOR", "ENCHANTED_ENDER_PEARL", 0.000625, "single", "Fandom Voidling Minion 609523"),
    ("VAMPIRE_GENERATOR", "HEMOVIBE", 1, "single", "Fandom Minion Data 615355"),
    ("COD_GENERATOR", "RAW_FISH", 1, "single", FISH),
    ("SALMON_GENERATOR", "RAW_FISH:1", 1, "single", FISH),
    ("TROPICAL_FISH_GENERATOR", "RAW_FISH:2", 1, "single", FISH),
    ("PUFFERFISH_GENERATOR", "RAW_FISH:3", 1, "single", FISH),
    ("SPONGE_GENERATOR", "SPONGE", 1, "low", FISH),
    ("SUNFLOWER_GENERATOR", "DOUBLE_PLANT", 0.5, "differ", "by day, its lore, one a plant as in Minecraft; Fandom Minion Data 615355 says 3"),
    ("SUNFLOWER_GENERATOR", "MOONFLOWER", 0.5, "differ", "at night, its lore, one a plant as in Minecraft; Fandom Minion Data 615355 says 3"),
    ("FLOWER_GENERATOR", "YELLOW_FLOWER", 0.35, "single", "Fandom Flower Minion 614530"),
    ("FLOWER_GENERATOR", "RED_ROSE", 0.15, "single", "Fandom Flower Minion 614530"),
]
# The other half is shared evenly by eleven flowers: no more sunflowers since 2025-11-29.
FACTS += [("FLOWER_GENERATOR", item, 0.04545, "single", "half of all over the 11 others, Fandom Flower Minion 614530") for item in (
    "RED_ROSE:1", "RED_ROSE:2", "RED_ROSE:3", "RED_ROSE:4", "RED_ROSE:5", "RED_ROSE:6", "RED_ROSE:7", "RED_ROSE:8",
    "DOUBLE_PLANT:1", "DOUBLE_PLANT:4", "DOUBLE_PLANT:5")]
UNKNOWN = {
    "SVEN_GENERATOR": "Hypixel, patch notes 0.28, names leather, mutton and gold ingots but no amounts",
    "COPPER_GENERATOR": "its lore names Copper Golems but no drops",
}
# The Fishing Minion can no longer be crafted (0.28), the Inferno Minion has inferno_minion.tsv.
LEFT_OUT = {"FISHING_GENERATOR", "INFERNO_GENERATOR"}

# --- what a compactor makes of them ---

# Everything made of one drop alone that is a "Collection Item" by its lore, and these, which are but do not say so.
QUIET = {"ENCHANTED_POISONOUS_POTATO", "ENCHANTED_RABBIT_FOOT", "ENCHANTED_RABBIT_HIDE"}
NO_FORM = {
    "ENCHANTED_BREAD": "a fuel", "ENCHANTED_PAPER": "sugar cane becomes Enchanted Sugar", "ENCHANTED_GLASS": "not sand any more",
    "HEMOBOMB": "a weapon", "LEATHER": "the item of the cow", "PACKED_ICE": "not enchanted",
    "ENCHANTED_BONE_BLOCK": "new in 0.27.3, and nobody says that a minion makes it",
}
# 4 snowballs a block, 160 blocks: the only one made in two steps.
SNOW = ("ENCHANTED_SNOW_BLOCK", "SNOW_BLOCK", "SNOW_BALL")

# --- upgrades ---

# An upgrade that turns the drop into something else before anything is compacted, by its lore.
TOOLS = [("IRON_GENERATOR", "AUTO_SMELTER", "IRON_ORE", "IRON_INGOT"), ("GOLD_GENERATOR", "AUTO_SMELTER", "GOLD_ORE", "GOLD_INGOT"),
         ("GRAVEL_GENERATOR", "FLINT_SHOVEL", "GRAVEL", "FLINT")]
FUELS = ["ENCHANTED_BREAD", "ENCHANTED_COAL", "ENCHANTED_CHARCOAL", "ENCHANTED_LAVA_BUCKET", "MAGMA_BUCKET", "PLASMA_BUCKET",
         "EVERBURNING_FLAME", "HAMSTER_WHEEL", "FOUL_FLESH", "CHEESE_FUEL", "CATALYST", "HYPER_CATALYST"]
# Speed in percent, from the item's own lore. Two of each fit except where the game allows one.
SPEED = ["MINION_EXPANDER", "FLYCATCHER_UPGRADE"]
# Corrupt Soil works in "any mob spawning minion", its lore: those that say this about what they do.
FIGHTS = re.compile(r"generating and (slaying|squashing|struggling with) ")


def download(cache, name, url):
    file = cache / name
    if not file.exists():
        subprocess.run(["curl", "-sS", "-f", "-L", "-m", "90", "-A", "minion-table", "-o", str(file), url], check=True)
    return json.loads(file.read_text(encoding="utf8"))


def chance(mob, level, item):
    """How many of an item one mob drops on average, by its file in the repository."""
    for made in mob.get("recipes", []):
        if made.get("type") != "drops" or level is not None and made.get("level") != level:
            continue
        for drop in made["drops"]:
            name, _, count = drop["id"].partition(":")
            if name.replace("-", ":") == item and re.fullmatch(r"[\d.]+%", drop.get("chance") or ""):
                return float(drop["chance"][:-1]) / 100 * int(count or 1)
    raise ValueError(f"No chance of {item} at {mob['internalname']}")


def lore(neu, item):
    data = json.loads((neu / "items" / (item + ".json")).read_text(encoding="utf8"))
    return re.sub("§.", "", " ".join(data["lore"]))


def recipe(neu, item):
    """The one material of a crafting recipe and how many make one, or None."""
    file = neu / "items" / (item.replace(":", "-") + ".json")
    if not file.exists():
        return None
    data = json.loads(file.read_text(encoding="utf8"))
    for made in ([data["recipe"]] if data.get("recipe") else []) + data.get("recipes", []):
        if made.get("type", "crafting") != "crafting" or made.get("overrideOutputId", item.replace(":", "-")) != item.replace(":", "-"):
            continue
        parts = {}
        for slot in (row + column for row in "ABC" for column in "123"):
            name, _, count = made.get(slot, "").partition(":")
            if name:
                parts[name.replace("-", ":")] = parts.get(name.replace("-", ":"), 0) + int(count)
        if len(parts) == 1:
            (name, count), = parts.items()
            each = int(made.get("count", 1))
            if count % each == 0 and count > each:
                return name, count // each
    return None


def boost(text):
    """Speed in percent, multiplier and hours, 0 hours for ever."""
    speed = re.search(r"speed of your minion by (\d+)%", text)
    times = re.search(r"resources created by (\d+)x", text)
    hours = re.search(r"for (\d+) hours?!", text)
    if not (speed or times) or not (hours or "Unlimited Duration" in text or "Minion Upgrade" in text):
        raise ValueError("Unknown boost: " + text)
    return int(speed[1]) if speed else 0, int(times[1]) if times else 1, int(hours[1]) if hours else 0


def forms_of(made_of, items):
    """What a compactor makes of these items and of what it made: item to (material, count). One way up from each."""
    found, todo = {}, list(items)
    while todo:
        material = todo.pop()
        ways = [(item, count) for item, count in made_of.get(material, []) if item not in NO_FORM]
        if len(ways) > 1:
            raise ValueError(f"A chain that splits: {material} into {ways}")
        for item, count in ways:
            if item not in found:
                found[item] = (material, count)
                todo.append(item)
    return found


def main(neu, cache):
    if not (neu / "LICENSE").read_text(encoding="utf8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    cache.mkdir(parents=True, exist_ok=True)
    commit = "NEU " + subprocess.run(["git", "-C", str(neu), "rev-parse", "--short=8", "HEAD"], check=True, capture_output=True,
                                     text=True).stdout.strip()
    table = [line.split("\t") for line in (OUT / "minions.tsv").read_text(encoding="utf8").splitlines() if line[0] != "#"]
    names = {row[1].removesuffix(" Minion"): row[0] for row in table}
    minions = sorted(names.values())

    drops = {}
    for minion, (item, amount, source) in RULES.items():
        drops.setdefault(minion, []).append((item, amount, "", source))
    for minion, (file, level, items) in MOBS.items():
        mob = json.loads((neu / "items" / (file + ".json")).read_text(encoding="utf8"))
        for item in items:
            drops.setdefault(minion, []).append((item, chance(mob, level, item), "low" if minion in LOW else "", f"{file}, {commit}"))
    for minion, item, amount, mark, source in FACTS:
        drops.setdefault(minion, []).append((item, amount, mark, source))
    if sorted([*drops, *UNKNOWN, *LEFT_OUT]) != minions:
        raise ValueError(f"Not once each: {set(minions) ^ {*drops, *UNKNOWN, *LEFT_OUT}}")
    rows = [("drop", minion, item, f"{amount:.5g}", mark, source) for minion in sorted(drops) for item, amount, mark, source in drops[minion]]
    rows += [("unknown", minion, why) for minion, why in sorted(UNKNOWN.items())]

    made_of = {}
    for file in sorted((neu / "items").glob("*.json")):
        item = file.stem.replace("-", ":")
        if item not in QUIET and not re.search(r'"§8Collection Item', file.read_text(encoding="utf8")):
            continue
        step = recipe(neu, item)
        if step:
            made_of.setdefault(step[0], []).append((item, step[1]))
    block, balls = recipe(neu, SNOW[0]), recipe(neu, SNOW[1])
    if (block[0], balls[0]) != SNOW[1:]:
        raise ValueError("Snow is made in another way")
    made_of.setdefault(SNOW[2], []).append((SNOW[0], block[1] * balls[1]))
    raw = {row[2] for row in rows if row[0] == "drop"} | {tool[3] for tool in TOOLS} | {"EGG", "SULPHUR_ORE"}
    forms = forms_of(made_of, raw)
    rows += [("form", item, *forms[item], commit) for item in sorted(forms)]

    unlocks = []
    for section in download(cache, "hypixel_collections.json", HYPIXEL + "collections")["collections"].values():
        for collection in section["items"].values():
            for tier in collection["tiers"]:
                for reward in tier["unlocks"]:
                    name = reward.removesuffix(" Minion Recipes")
                    if name != reward and name in names:
                        unlocks.append(("collection", names[name], collection["name"], section["name"], tier["tier"],
                                        tier["amountRequired"], "Hypixel collections"))
    first = {minion: json.loads((neu / "items" / (minion + "_1.json")).read_text(encoding="utf8")) for minion in minions}
    for minion in minions:
        need = first[minion].get("slayer_req")
        if need:
            boss, _, level = need.rpartition("_")
            boss = {"EMAN": "ENDERMAN"}.get(boss, boss)
            unlocks.append(("slayer", minion, boss.capitalize(), level, commit))
    known = {row[1] for row in unlocks}
    print("No unlock known:", [minion for minion in minions if minion not in known])
    rows += sorted(unlocks)

    for item in FUELS:
        text = lore(neu, item)
        speed, times, hours = boost(text)
        fighting = re.search(r"(\d+)% extra speed on Combat minions", text)
        rows.append(("fuel", item, speed, speed + int(fighting[1]) if fighting else speed, times, hours, f"lore, {commit}"))
    for item in SPEED:
        rows.append(("speed", item, boost(lore(neu, item))[0], f"lore, {commit}"))
    for text, upgrade in (("automatically smelt materials", "AUTO_SMELTER"), ("always receive flint", "FLINT_SHOVEL"),
                          ("each chicken will drop an egg", "ENCHANTED_EGG"), ("any mob spawning minion", "CORRUPT_SOIL")):
        if text not in lore(neu, upgrade):
            raise ValueError("Its lore has changed: " + upgrade)
    rows += [("tool", *tool, f"lore, {commit}") for tool in TOOLS]
    rows.append(("adds", "CHICKEN_GENERATOR", "ENCHANTED_EGG", "EGG", 1, f"lore, {commit}"))
    for minion in minions:
        if minion not in LEFT_OUT and FIGHTS.search(re.sub("§.", "", " ".join(first[minion]["lore"]))):
            rows.append(("soil", minion, f"lore, {commit}"))

    lines = ["# From tools/recipes/build_minion_facts.py, which says what the sources are. NEU is NotEnoughUpdates-REPO, MIT, text in",
             "# minions.LICENSE.txt. Fandom is one fact stated on that page of hypixel-skyblock.fandom.com, with the revision read.",
             "# drop\tminion\titem\tin one harvest while away\tmark\tsource",
             "#   differ: sources disagree. single: only one source, no rule behind it. low: may be more",
             "# unknown\tminion without usable numbers\twhy",
             "# form\titem\tmade from\tthis many\tsource",
             "# collection\tminion\tname\tcategory\ttier\tamount\tsource",
             "# slayer\tminion\tboss\tlevel\tsource",
             "# fuel\titem\tspeed %\tspeed % of combat minions\tdrops times\thours, 0 for ever\tsource",
             "# speed\tupgrade\tspeed %\tsource",
             "# tool\tminion\tupgrade\tturns\tinto\tsource",
             "# adds\tminion\tupgrade\tbrings\tin a harvest while away\tsource",
             "# soil\tminion Corrupt Soil works in: +1 Sulphur and +1 Corrupted Fragment a harvest (MinionYield)\tsource"]
    lines += ["\t".join(map(str, row)) for row in rows]
    (OUT / "minion_facts.tsv").write_text("\n".join(lines) + "\n", encoding="utf8", newline="\n")
    kinds = [row[0] for row in rows]
    print(", ".join(f"{kinds.count(kind)} {kind}" for kind in dict.fromkeys(kinds)))


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
