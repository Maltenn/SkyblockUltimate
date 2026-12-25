"""Builds features/fishing/src/main/resources/data/fishing/fishing_loot.csv from a SkyHanni-REPO checkout (MIT).

    python tools/fishing/build_loot.py <SkyHanni-REPO folder> <its commit>
"""
import json
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/fishing/src/main/resources/data/fishing/fishing_loot.csv"

# Read elsewhere: coins and shards from their catch line, trophy fish from trophy_fish.csv. Frogs are given to the
# Trophy Frogs menu, Kuudra keys have no price, and a bottle that fills up was in the inventory before.
SKIP = re.compile(r"SKYBLOCK_COIN|ATTRIBUTE_SHARD_.*|KUUDRA_.*TIER_KEY|\w+_IN_A_BOTTLE")
SKIP_CATEGORIES = ("Trophy Fish", "Trophy Frog")

# Ours, not in their list.
EXTRA = """LILY_PAD INK_SACK:0 WET_SPONGE MAGMA_FISH_GOLD MAGMA_FISH_DIAMOND
FISH_BAIT LIGHT_BAIT DARK_BAIT SPIKED_BAIT SPOOKY_BAIT BABY_YETI;1 BABY_YETI;2 FLYING_FISH;0 FLYING_FISH;1
MEGALODON;0 MEGALODON;1 MEGALODON;2""".split()

# Not in their list either: ids Feesh counts live (constants/FishingProfitDrops.kt).
EXTRA += """DYE_MIDNIGHT DYE_PERIWINKLE MOB_THE_FISH WORM_THE_FISH BOX_OF_JUNK SEA_BRINE SPECKLED_TEACUP WINTER_WATER_ORB
TIDAL_RUNE;1 GENERATOR_UPGRADE_STONE_LILY_PAD_12 ENCHANTED_SHARK_FIN ENCHANTED_COOKED_SALMON""".split()
EXTRA_COMMON = """SULPHUR ENCHANTED_GUNPOWDER GLOWSTONE_DUST REDSTONE ENCHANTED_REDSTONE ENCHANTED_COAL_BLOCK
ENCHANTED_BONE_BLOCK ENCHANTED_IRON_BLOCK ENCHANTED_RABBIT_HIDE ENCHANTED_SNOW_BLOCK PUMPKIN ENCHANTED_PUMPKIN
POLISHED_PUMPKIN PUMPKIN_GUTS PET_ITEM_COMBAT_SKILL_BOOST_EPIC PET_ITEM_FORAGING_SKILL_BOOST_UNCOMMON FLAWED_AMBER_GEM
FINE_AMBER_GEM FINE_JADE_GEM FINE_AMETHYST_GEM FINE_SAPPHIRE_GEM""".split()

# What the rod itself brings up all the time.
FISH = re.compile(r"(ENCHANTED_)?(RAW_FISH(:\d)?|RAW_SALMON|COOKED_(FISH|SALMON)|PUFFERFISH|CLOWNFISH|PRISMARINE_\w+|(WET_)?SPONGE"
                  r"|INK_SACK(:0)?|WATER_LILY)|LILY_PAD|MAGMA_FISH(_\w+)?|LOTUS(_\w+)?|CHUM|\w+_BAIT")

# Drops that are used up or salvaged. Their Auction House listings ask many times what anybody pays.
GEAR = set("""SLUG_BOOTS MOOGMA_LEGGINGS FLAMING_CHESTPLATE TAURUS_HELMET BLADE_OF_THE_VOLCANO STAFF_OF_THE_VOLCANO
FAIRY_HELMET FAIRY_CHESTPLATE FAIRY_LEGGINGS FAIRY_BOOTS SQUID_BOOTS RABBIT_HAT""".split())

# Other mobs, mining, farming or foraging give these too.
COMMON = set("""GRAND_EXP_BOTTLE TITANIC_EXP_BOTTLE SULPHUR_ORE CORRUPTED_FRAGMENT CLAY_BALL SEA_LANTERN GOLDEN_APPLE
GOLDEN_APPLE:1 ENCHANTED_DIAMOND ENCHANTED_GOLD ENCHANTED_IRON ENCHANTED_CLAY_BALL RED_MUSHROOM ROTTEN_FLESH
PET_ITEM_FISHING_SKILL_BOOST_UNCOMMON PET_ITEM_FISHING_SKILL_BOOST_RARE PET_ITEM_FISHING_SKILL_BOOST_EPIC BONE
ENCHANTED_BONE RABBIT RABBIT_HIDE RABBIT_FOOT ENCHANTED_RABBIT MUTTON WOOL ENCHANTED_MUTTON ENCHANTED_COOKED_MUTTON
ENCHANTED_FEATHER ENCHANTED_ROTTEN_FLESH ENCHANTED_CARROT ENCHANTED_RABBIT_FOOT SEA_LUMIES ENCHANTED_SEA_LUMIES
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
ENCHANTED_RUBY_VEILSHROOM WATER_HYACINTH SUBLIME_SILK DISTANT_ECHO VEILSHROOM_BUNCH MIRIA_COUPON""".split())

PETS = ("GUARDIAN", "FLYING_FISH", "SQUID", "MEGALODON", "BABY_YETI")
RUNES = ("MUSIC_RUNE",)


def key(neu):
    """Their id in the form of our price keys."""
    name, sep, level = neu.partition(";")
    if sep and name not in PETS + RUNES:
        return f"ENCHANTMENT_{name}_{level}"
    return re.sub(r"-(\d+)$", r":\1", neu)


def kind(item):
    if FISH.fullmatch(item):
        return "fish"
    if item in GEAR:
        return "gear"
    return "common" if item in COMMON or item in EXTRA_COMMON else "drop"


def main():
    source = json.loads((Path(sys.argv[1]) / "constants/FishingProfitItems.json").read_text(encoding="utf-8"))
    items = {key(item) for category, ids in source["categories"].items() if category not in SKIP_CATEGORIES
             for item in ids if not SKIP.fullmatch(item)}
    unknown = (GEAR | COMMON) - items
    if unknown:
        raise ValueError(f"no longer in their list: {sorted(unknown)}")
    lines = [
        "# What fishing brings in, by price key.",
        "# From tools/fishing/build_loot.py: SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,",
        f"# constants/FishingProfitItems.json, commit {sys.argv[2]}, MIT, Copyright (c) 2022 hannibal2,",
        "# text in fishing_places.LICENSE.txt.",
        "# Changed: our price keys, the kinds, items added; without coins, shards, trophy fish, frogs, bottles and Kuudra keys.",
        "# Not checked in the game by us yet, and there may be more.",
        "key,kind"]
    lines += [f"{item},{kind(item)}" for item in sorted(items | set(EXTRA + EXTRA_COMMON))]
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(lines) - 7, "items")


if __name__ == "__main__":
    main()
