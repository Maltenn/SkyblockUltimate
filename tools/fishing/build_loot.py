"""Builds features/fishing/src/main/resources/data/fishing/fishing_loot.csv from a Feesh checkout (Apache-2.0) and a
SkyHanni-REPO checkout (MIT).

    python tools/fishing/build_loot.py <Feesh folder> <its commit> <SkyHanni-REPO folder> <its commit>
"""
import json
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/fishing/src/main/resources/data/fishing/fishing_loot.csv"
CONSTANTS = "src/main/kotlin/com/github/sleepypanda/feesh/constants"

# Bait comes back by refund and shows beside the rod, so it only counts when a catch line names it. Coins have no id,
# shards and Trophy Frogs come from Feesh, trophy fish from trophy_fish.csv, and a bottle that fills up was in the
# inventory before. Contest coupons count from the bracket line, not when they are claimed.
SKIP = re.compile(r"SKYBLOCK_COIN|ATTRIBUTE_SHARD_.*|\w+_IN_A_BOTTLE|\w+_BAIT|(AGATHA|MIRIA)_COUPON")
SKIP_CATEGORIES = ("Trophy Fish", "Trophy Frog")

# Ours, in neither list.
EXTRA = """LILY_PAD INK_SACK:0 WET_SPONGE MAGMA_FISH_GOLD MAGMA_FISH_DIAMOND EMPEROR_SKULL HYDRA_HEAD SHREDDER FEATHER
ENCHANTED_WOOL""".split()

# What the rod itself brings up all the time, and what is only told in the moment it is caught.
FISH = re.compile(r"(ENCHANTED_)?(RAW_FISH(:\d)?|RAW_SALMON|COOKED_FISH|COOKED_SALMON|(COOKED_)?PUFFERFISH|CLOWNFISH|PRISMARINE_\w+"
                  r"|(WET_)?SPONGE|INK_SACK(:0)?|WATER_LILY)|LILY_PAD|MAGMA_FISH(_\w+)?|LOTUS(_\w+)?|CHUM|SHARD_\w+")

# Drops that are used up or salvaged. Their Auction House listings ask many times what anybody pays.
GEAR = set("""SLUG_BOOTS MOOGMA_LEGGINGS FLAMING_CHESTPLATE TAURUS_HELMET BLADE_OF_THE_VOLCANO STAFF_OF_THE_VOLCANO
FAIRY_HELMET FAIRY_CHESTPLATE FAIRY_LEGGINGS FAIRY_BOOTS SQUID_BOOTS RABBIT_HAT""".split())

# Other mobs, mining, farming or foraging give these too.
COMMON = set("""GRAND_EXP_BOTTLE TITANIC_EXP_BOTTLE SULPHUR_ORE CORRUPTED_FRAGMENT CLAY_BALL SEA_LANTERN GOLDEN_APPLE
GOLDEN_APPLE:1 ENCHANTED_DIAMOND ENCHANTED_GOLD ENCHANTED_IRON ENCHANTED_CLAY_BALL RED_MUSHROOM ROTTEN_FLESH
PET_ITEM_FISHING_SKILL_BOOST_UNCOMMON PET_ITEM_FISHING_SKILL_BOOST_RARE PET_ITEM_FISHING_SKILL_BOOST_EPIC BONE
ENCHANTED_BONE RABBIT RABBIT_HIDE RABBIT_FOOT ENCHANTED_RABBIT MUTTON WOOL ENCHANTED_MUTTON ENCHANTED_COOKED_MUTTON
FEATHER ENCHANTED_FEATHER ENCHANTED_WOOL ENCHANTED_ROTTEN_FLESH ENCHANTED_CARROT ENCHANTED_RABBIT_FOOT SEA_LUMIES ENCHANTED_SEA_LUMIES
MOUND_OF_SEAGRASS VIBRANT_CORAL MANGROVE_LOG ENCHANTED_MANGROVE_LOG FIG_LOG ENCHANTED_FIG_LOG
PET_ITEM_FORAGING_SKILL_BOOST_EPIC PLASMA MAGMA_CREAM NETHERRACK BLAZE_POWDER COAL ENCHANTED_MAGMA_CREAM
ENCHANTED_BLAZE_POWDER ENCHANTED_NETHER_STALK ENCHANTED_COAL ENCHANTED_GLOWSTONE_DUST ENCHANTED_GLOWSTONE SINGED_POWDER
SAND:1 ENCHANTED_RED_SAND MYCEL ENCHANTED_MYCELIUM QUARTZ ENCHANTED_QUARTZ ENCHANTED_SULPHUR ENCHANTED_BLAZE_ROD
WHIPPED_MAGMA_CREAM BURNING_EYE WITHER_SOUL SPECTRE_DUST BLAZE_ASHES MUTATED_BLAZE_ASHES MAGMA_CHUNK BEZOS
DIGESTED_MUSHROOMS KADA_LEAD MAGMAG GAZING_PEARL TENTACLE_MEAT LUMINO_FIBER LEATHER_CLOTH SPELL_POWDER HALLOWED_SKULL
REKINDLED_EMBER_FRAGMENT FLAMES CORRUPTED_NETHER_STAR HEAVY_PEARL ICE SNOW_BALL PACKED_ICE ENCHANTED_ICE
ENCHANTED_PACKED_ICE WHITE_GIFT SNOW_BLOCK CARROT_ITEM RED_GIFT GREEN_GIFT PARTY_GIFT ESSENCE_ICE GREEN_CANDY HAY_BLOCK
PURPLE_CANDY SOUL_FRAGMENT ROUGH_AMBER_GEM HARD_STONE ROUGH_SAPPHIRE_GEM ROUGH_TOPAZ_GEM BLAZE_ROD ROUGH_AMETHYST_GEM
FLAWED_AMETHYST_GEM FLAWED_SAPPHIRE_GEM ROUGH_JADE_GEM FLAWED_JADE_GEM ENCHANTED_MITHRIL MITHRIL_ORE
ENCHANTED_RAW_CHICKEN RAW_CHICKEN SLIME_BALL ENCHANTED_SLIME_BALL ENCHANTED_SLIME_BLOCK ENCHANTED_JUNGLE_LOG
ENCHANTED_CLAY_BLOCK GOLD_INGOT ENCHANTED_GOLD_BLOCK FROGCOIN HELIX_LOG ENCHANTED_HELIX_LOG RUBY_VEILSHROOM
ENCHANTED_RUBY_VEILSHROOM WATER_HYACINTH SUBLIME_SILK DISTANT_ECHO VEILSHROOM_BUNCH
SULPHUR REDSTONE ENCHANTED_REDSTONE ENCHANTED_GUNPOWDER GLOWSTONE_DUST ENCHANTED_BONE_BLOCK ENCHANTED_COAL_BLOCK
ENCHANTED_IRON_BLOCK PUMPKIN ENCHANTED_PUMPKIN POLISHED_PUMPKIN PUMPKIN_GUTS ENCHANTED_RABBIT_HIDE ENCHANTED_SNOW_BLOCK
FLAWED_AMBER_GEM FINE_AMBER_GEM FINE_AMETHYST_GEM FINE_JADE_GEM FINE_SAPPHIRE_GEM CARNIVAL_TICKET KUUDRA_TIER_KEY
KUUDRA_HOT_TIER_KEY KUUDRA_BURNING_TIER_KEY KUUDRA_FIERY_TIER_KEY KUUDRA_INFERNAL_TIER_KEY
PET_ITEM_COMBAT_SKILL_BOOST_EPIC PET_ITEM_FORAGING_SKILL_BOOST_UNCOMMON""".split())

PETS = ("GUARDIAN", "FLYING_FISH", "SQUID", "MEGALODON", "BABY_YETI")
RUNES = ("MUSIC_RUNE", "TIDAL_RUNE")


def field(block, name):
    found = re.search(rf"^\s*{name} = (.*?),?\s*(?://.*)?$", block, re.M)
    return found[1].strip('"') if found else ""


def feesh(folder):
    """Name, trade-in item and its count by price key, and the frogs' keys."""
    rows = {}
    drops = (folder / "FishingProfitDrops.kt").read_text(encoding="utf-8")
    for block in re.split(r"\n\s+FishingProfitDropInfo\(\n", drops)[1:]:
        item, name = field(block, "itemId"), field(block, "itemName")
        # Trophies have their own catalogue, and the ignored ones are not pickups.
        if not re.fullmatch(r"[A-Z0-9_:;]+", item) or "BAIT_CATEGORY" in block or field(block, "ignoreItemPickup"):
            continue
        rows[item] = (re.sub(r"^\[Lvl 1] | \(COMMON\)$", "", name), "", "")
    frogs = {}
    source = (folder / "TrophyFrogs.kt").read_text(encoding="utf-8")
    for block in re.split(r"= TrophyFrogInfo\(\n", source)[1:]:
        frogs[field(block, "itemId")] = (field(block, "itemName"), "LOTUS", field(block, "amountOfLotus"))
    return rows | frogs, set(frogs)


def key(neu):
    """SkyHanni's id in the form of our price keys."""
    name, sep, level = neu.partition(";")
    if sep and name not in PETS + RUNES:
        return f"ENCHANTMENT_{name}_{level}"
    return re.sub(r"-(\d+)$", r":\1", neu)


def skyhanni(folder):
    source = json.loads((folder / "constants/FishingProfitItems.json").read_text(encoding="utf-8"))
    return {key(item) for category, ids in source["categories"].items() if category not in SKIP_CATEGORIES
            for item in ids if not SKIP.fullmatch(item)}


def kind(item, frogs):
    if item in frogs or FISH.fullmatch(item):
        return "fish"
    if item in GEAR:
        return "gear"
    return "common" if item in COMMON else "drop"


def main():
    rows, frogs = feesh(Path(sys.argv[1]) / CONSTANTS)
    for item in skyhanni(Path(sys.argv[3])) | set(EXTRA):
        rows.setdefault(item, ("", "", ""))
    unknown = (GEAR | COMMON) - set(rows)
    if unknown:
        raise SystemExit(f"No longer in their lists: {sorted(unknown)}")
    lines = [
        "# What fishing brings in, by price key. worth_id and worth_count say what it is traded in for.",
        "# From tools/fishing/build_loot.py, two lists joined:",
        "# Feesh, https://github.com/Sleepy-Panda/Feesh, constants/FishingProfitDrops.kt and TrophyFrogs.kt,",
        f"# commit {sys.argv[2]}, Apache-2.0, text in fishing_loot.LICENSE.txt;",
        "# SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO, constants/FishingProfitItems.json,",
        f"# commit {sys.argv[4]}, MIT, Copyright (c) 2022 hannibal2, text in fishing_places.LICENSE.txt.",
        "# Changed: only these columns, our price keys, the kinds, a few items added; without baits, coins, trophy fish,",
        "# contest coupons, bottles and what Feesh counts from chat alone. A row without a name is not in Feesh.",
        "# Not checked in the game by us yet, and there may be more.",
        "id,name,kind,worth_id,worth_count"]
    for item, (name, worth, count) in sorted(rows.items()):
        row = (item, name, kind(item, frogs), worth, count)
        if any("," in value for value in row) or bool(worth) != bool(count):
            raise SystemExit(f"Bad row {row}")
        lines.append(",".join(row))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(rows), "items")


if __name__ == "__main__":
    main()
