#!/usr/bin/env python3
"""Builds the two tables behind /sbu dyes and checks them against NotEnoughUpdates-REPO.

    python3 -I tools/dyes/build_dyes.py <path to NotEnoughUpdates-REPO>          write the tables
    python3 -I tools/dyes/build_dyes.py <path to NotEnoughUpdates-REPO> --check  fail when they are out of date

Written: features/everyday/src/main/resources/data/everyday/dyes.tsv and dye_sources.tsv. Edit the tables below, not
the files. docs/dyes.md says where the numbers come from and what the columns mean; dyes.LICENSE.txt holds the notice
for NotEnoughUpdates-REPO (MIT), from which only the list of sea creatures that drop a dye is taken.

Every id, name and color is compared with NotEnoughUpdates-REPO, and a dye that is new there stops the build.
"""
import csv
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/everyday/src/main/resources/data/everyday"
CREATURES = ROOT / "features/fishing/src/main/resources/data/fishing/sea_creatures.csv"

# id | name | color | way | unit | roll | per hour | factor | extra chance | meter | from | lead | note
#   way: play, coins (an item or a roll that costs coins), buy (a currency), raffle, sale (Fire Sale), bundle (Taylor, for a season)
#   roll: pick (the player chooses one source), mix (they come together)
#   per hour: how many units a player usually does in an hour of it. OUR OWN ROUGH GUESS, only for the order and "about"
#   factor: mf (Magic Find), bloom (Overbloom) or -
#   extra: yes when Bucket of Dye, Four-leaf Clover and Miracle Chance count for it
#   meter: tracker, label or -, goal in XP
#   lead: an NPC for /sbu area, or a warp
DYES = """
DYE_AQUAMARINE|Aquamarine|7FFFD4|play|sea creatures|mix|200|mf|yes|-|Water sea creatures||
DYE_ARCHFIEND|Archfiend|B80036|coins|rolls|pick|0|-|yes|-|Archfiend Dice||A roll costs 666,666 coins, a High Class roll 6,666,666. The dice pay part of it back.
DYE_BONE|Bone|E3DAC9|play|kills|pick|3000|mf|yes|-|Skeletons|/warp deep|
DYE_COPPER|Brass|B87333|play|visitors|mix|12|-|yes|-|Garden visitors|/warp garden|Three times as likely from a charmed visitor.
DYE_BRICK_RED|Brick Red|CB4154|play|bosses|pick|0|mf|yes|rng.slayer.spider,-,25000000|Tarantula Broodfather|Maddox|
DYE_BYZANTIUM|Byzantium|702963|play|bosses|pick|0|mf|yes|rng.slayer.enderman,-,25000000|Voidgloom Seraph|Maddox|
DYE_CARMINE|Carmine|960018|play|sea creatures|mix|150|mf|yes|-|Lava sea creatures|/warp isle|
DYE_CELADON|Celadon|ACE1AF|play|kills|pick|0|mf|no|-|Bacte and leeches in the Rift|/warp rift|
DYE_CELESTE|Celeste|B2FFFF|play|bosses|pick|0|mf|yes|rng.slayer.wolf,-,25000000|Sven Packmaster|Maddox|
DYE_CYCLAMEN|Cyclamen|F56FA1|play|kills|pick|0|mf|yes|-|Crimson Isle mobs|/warp isle|
DYE_DARK_PURPLE|Dark Purple|301934|coins|rounds|pick|0|-|no|-|Dark Auction|/warp da|Three rounds of every auction can bring it. Then you still have to win it.
DYE_DUNG|Dung|4F2A2A|play|pests|mix|200|bloom|yes|-|Garden pests|/warp garden|
DYE_EMERALD|Emerald|50C878|play|critters|mix|60|-|yes|-|Critter Safari||A sparkling critter is 100 times as likely.
DYE_FLAME|Flame|E25822|play|bosses|pick|0|mf|yes|rng.slayer.blaze,-,25000000|Inferno Demonlord|Maddox|
DYE_FOSSIL|Fossil|866F12|play|excavations|pick|60|-|yes|-|Fossil Excavator|/warp basecamp|Up to 10% more with the perk Prehistorian.
DYE_FROSTBITTEN|Frostbitten|09D8EB|play|corpses|mix|20|-|yes|-|Frozen Corpses|/warp basecamp|
DYE_HOLLY|Holly|3C6746|coins|gifts|pick|0|-|yes|-|Red Gifts||You and the other player both get it.
DYE_ICEBERG|Iceberg|71A6D2|play|sea creatures|mix|200|mf|yes|-|Winter sea creatures|/warp jerry|Jerry's Workshop, open in Late Winter.
DYE_JADE|Jade|00A86B|play|runs|pick|5|-|yes|-|Crystal Nucleus|/warp nucleus|
DYE_LIVID|Livid|CEB7AA|play|runs|pick|10|-|yes|dungeons.rng_meter,M5,1000000|Master Mode Floor V|/warp dungeon_hub|In the Bedrock Chest, which costs coins to open.
DYE_MANGO|Mango|FDBE02|play|tree gifts|pick|0|-|yes|-|Tree Gifts|/warp moonglade|
DYE_MATCHA|Matcha|74A12E|play|bosses|pick|0|mf|yes|rng.slayer.zombie,-,25000000|Revenant Horror|Maddox|
DYE_MIDNIGHT|Midnight|50216C|play|kills|pick|0|mf|yes|-|Spooky mobs and sea creatures||Only around the Spooky Festival.
DYE_MOCHA|Mocha|967969|play|potions|pick|600|-|yes|-|Brewing potions|/warp home|
DYE_MYTHOLOGICAL|Mythological|6F6F0C|play|creatures|mix|150|mf|yes|-|Mythological creatures|/warp hub|While Diana is mayor.
DYE_NADESHIKO|Nadeshiko|F6ADC6|play|experiments|pick|0|-|yes|-|Superpairs|/warp home|Superpairs are limited per day, so this takes very long.
DYE_NECRON|Necron|E7413C|play|runs|pick|8|-|yes|dungeons.rng_meter,M7,1000000|Master Mode Floor VII|/warp dungeon_hub|In the Bedrock Chest, which costs coins to open.
DYE_NYANZA|Nyanza|E9FFDB|play|commissions|pick|30|-|yes|-|Mining commissions|/warp dwarves|It shows in the rewards of the commission.
DYE_PEARLESCENT|Pearlescent|115555|play|kills|pick|0|mf|yes|-|Mobs in The End|/warp end|
DYE_PELT|Pelt|50414C|play|animals|mix|50|mf|yes|-|Trapper animals|Trevor|
DYE_PERIWINKLE|Periwinkle|CCCCFF|play|runic mobs|pick|0|mf|yes|-|Runic mobs||
DYE_SANGRIA|Sangria|D40808|play|bosses|pick|0|mf|no|rng.slayer.vampire,-,500000|Riftstalker Bloodfiend|/warp rift|
DYE_SECRET|Secret|7D7D7D|play|secrets|pick|120|-|yes|-|Dungeon secrets|/warp dungeon_hub|
TENTACLE_DYE|Tentacle|324D6C|play|chests|pick|0|-|yes|-|Kuudra, paid chest|/warp kuudra|
DYE_TREASURE|Treasure|FCD12A|play|treasures|mix|40|-|yes|-|Fishing treasure||
DYE_WILD_STRAWBERRY|Wild Strawberry|FF43A4|play|crops|pick|72000|bloom|yes|-|Any crop|/warp garden|Vincent as a Garden visitor can bring it too, 1 in 2,500.
DYE_BINGO_BLUE|Bingo Blue|002FA7|buy||||||-|Bingo Shop|Bingo|Needs Bingo Rank III.
DYE_CHOCOLATE|Chocolate|7B3F00|buy||||||-|Chocolate Shop|/chocolatefactory|Needs Chocolate Factory V.
DYE_PURE_BLACK|Pure Black|000000|buy||||||-|Bits Shop|Elizabeth|
DYE_PURE_WHITE|Pure White|FFFFFF|buy||||||-|Bits Shop|Elizabeth|
DYE_PURE_BLUE|Pure Blue|0013FF|raffle||||||-|Raffle of the Century||
DYE_PURE_YELLOW|Pure Yellow|FFF700|raffle||||||-|Raffle of the Century||
DYE_AURORA|Aurora|048F95|sale||||||-|Fire Sale||
DYE_BLACK_OPAL|Black Opal|0B1C5D|sale||||||-|Fire Sale||
DYE_FROG|Frog|64D400|sale||||||-|Fire Sale||
DYE_JERRY|Jerry|6F5753|sale||||||-|Fire Sale||
DYE_LAVA|Lava|CA3B00|sale||||||-|Fire Sale||
DYE_LUCKY|Lucky|87FF37|sale||||||-|Fire Sale||
DYE_OCEAN|Ocean|064DC3|sale||||||-|Fire Sale||
DYE_PASTEL_SKY|Pastel Sky|FB87FF|sale||||||-|Fire Sale||
DYE_PORTAL|Portal|5909C1|sale||||||-|Fire Sale||
DYE_ROSE|Rose|F06766|sale||||||-|Fire Sale||
DYE_WARDEN|Warden|034150|sale||||||-|Fire Sale||
DYE_BEACH|Beach|43ECC6|bundle||||||-|Taylor, Summer 2026|Taylor|
DYE_CHARCOAL|Charcoal|21262A|bundle||||||-|Taylor, Summer 2026|Taylor|
DYE_BLACK_ICE|Black Ice|0B2031|bundle||||||-|Taylor, Winter 2024|Taylor|
DYE_SNOWFLAKE|Snowflake|ACE5FF|bundle||||||-|Taylor, Winter 2024|Taylor|
DYE_DUSK|Dusk|4F238A|bundle||||||-|Taylor, Spring 2026|Taylor|
DYE_FOREST|Forest|1D3451|bundle||||||-|Taylor, Spring 2026|Taylor|
DYE_HELLEBORE|Hellebore|E20F99|bundle||||||-|Taylor, Winter 2025|Taylor|
DYE_KINGFISHER|Kingfisher|004C57|bundle||||||-|Taylor, Winter 2025|Taylor|
DYE_MARINE|Marine|162875|bundle||||||-|Taylor, Fall 2025|Taylor|
DYE_SPOOKY|Spooky|5118A5|bundle||||||-|Taylor, Fall 2025|Taylor|
DYE_OASIS|Oasis|BAFF81|bundle||||||-|Taylor, Spring 2025|Taylor|
DYE_SUNSET|Sunset|FFCC00|bundle||||||-|Taylor, Spring 2025|Taylor|
DYE_RED_TULIP|Red Tulip|8C0014|bundle||||||-|Taylor, Summer 2025|Taylor|
DYE_SUNFLOWER|Sunflower|FFE507|bundle||||||-|Taylor, Summer 2025|Taylor|
DYE_SLUDGE|Sludge|72D159|bundle||||||-|Taylor, Fall 2026|Taylor|
DYE_SPIRIT|Spirit|00AFB9|bundle||||||-|Taylor, Fall 2026|Taylor|
DYE_TWILIGHT|Twilight|1B1F6C|bundle||||||-|Taylor, Winter 2026|Taylor|
"""

# What a buy costs: amount and the value it is paid with
COSTS = {
    "DYE_BINGO_BLUE": (500, "Bingo Points"),
    "DYE_CHOCOLATE": (40_000_000_000, "Chocolate"),
    "DYE_PURE_BLACK": (250_000, "Bits"),
    "DYE_PURE_WHITE": (250_000, "Bits"),
}

SLAYER_XP = [5, 25, 100, 500, 1500]
VAMPIRE_XP = [10, 25, 60, 120, 150]


def slayer(name, kind, odds, xps, paces):
    roman = ["I", "II", "III", "IV", "V"]
    return [(f"{name} {roman[i]}", one, f"total slayer bosses_{kind}_{i + 1}", paces[i], xps[i], "")
            for i, one in enumerate(odds)]


FIVE = [2_500_000, 1_000_000, 500_000, 250_000, 100_000]
CHEAP = [90, 80, 70, 50]

T1_ISLE = ("Blaze;Flaming Spider;Flare;Kada Knight;Magma Cube;Magma Cube Rider;Mushroom Bull;Wither Skeleton;"
           "Wither Spectre")
T2_ISLE = ("Ashfang Acolyte;Ashfang Follower;Ashfang Underling;Ghast;Magma Glare;Millennia-Aged Blaze;Smoldering Blaze;"
           "Unstable Magma;Wither Guard")
T3_ISLE = "Ashfang;Barbarian Duke X;Bladesoul;Hellwisp;Mage Outlaw;Magma Boss;Matcho;Vanquisher"

# label, 1 in, what counts it, units an hour (pick) or usual share in percent (mix), meter XP of one, own factor
#   what counts it: "total <tracker> <counter>[+...]", "on <trigger> [field=value[,value]]", "kill <name;name>" or -
#   own factor: "none" when Magic Find does nothing for this source alone, else empty; "coins:<n>" or
#   "item:<id>" is the cost of each, "once:<n>" the least it costs in the end
SOURCES = {
    "DYE_ARCHFIEND": [("Archfiend Dice", 6_666, "total everyday.dice_ledger normal.rolls", 0, 0, "coins:666666"),
                      ("High Class Dice", 666, "total everyday.dice_ledger high.rolls", 0, 0, "coins:6666666")],
    "DYE_BONE": [("Skeletons", 3_000_000, "kill Skeleton;Miner Skeleton;Undead Skeleton;Flint Skeleton;Obsidian Defender;"
                  "Wither Skeleton;Wither Spectre;Wither Guard;Bladesoul;Sea Archer;Wither Gourd;Skeleton Grunt;"
                  "Skeleton Master;Skeleton Soldier;Skeleton Lord;Super Archer;Sniper;Withermancer;Wither Miner;"
                  "Wither Husk;Skeletor;Scared Skeleton", 3000, 0, "")],
    "DYE_COPPER": [("Uncommon", 100_000, "total garden_visitors rarity.uncommon", 58, 0, ""),
                   ("Rare", 50_000, "total garden_visitors rarity.rare", 31, 0, ""),
                   ("Legendary", 25_000, "total garden_visitors rarity.legendary", 9.7, 0, ""),
                   ("Mythic", 5_000, "total garden_visitors rarity.mythic", 1, 0, ""),
                   ("Special", 500, "total garden_visitors rarity.special", 0.3, 0, "")],
    "DYE_MATCHA": slayer("Revenant Horror", "zombie", FIVE, SLAYER_XP, CHEAP + [35]),
    "DYE_BRICK_RED": slayer("Tarantula Broodfather", "spider", FIVE, SLAYER_XP, CHEAP + [25]),
    "DYE_CELESTE": slayer("Sven Packmaster", "wolf", FIVE, SLAYER_XP, CHEAP + [25]),
    "DYE_BYZANTIUM": slayer("Voidgloom Seraph", "enderman", FIVE[:4], SLAYER_XP, [60, 45, 35, 22]),
    "DYE_FLAME": slayer("Inferno Demonlord", "blaze", FIVE[:4], SLAYER_XP, [45, 35, 25, 16]),
    "DYE_SANGRIA": slayer("Riftstalker Bloodfiend", "vampire", [25_000, 20_000, 15_000, 10_000, 5_000], VAMPIRE_XP,
                          [35, 30, 28, 25, 22]),
    "DYE_CELADON": [("Bacte", 1_000, "total world_rift_bacte kills", 5, 0, ""),
                    ("Leech Supreme", 2_500, "kill Leech Supreme", 6, 0, ""),
                    ("Leech Alpha", 5_000, "kill Leech Alpha", 6, 0, ""),
                    ("Blobbercyst", 10_000, "kill Blobbercyst", 60, 0, ""),
                    ("Leech Swarm", 25_000, "kill Leech Swarm", 60, 0, "")],
    "DYE_CYCLAMEN": [("Miniboss or Vanquisher", 125_000, "kill " + T3_ISLE, 40, 0, "none"),
                     ("Stronger mobs", 1_250_000, "kill " + T2_ISLE, 1000, 0, ""),
                     ("Common mobs", 5_000_000, "kill " + T1_ISLE, 3000, 0, "")],
    "DYE_PEARLESCENT": [("Superior Dragon", 12_500, "total dragons kind.superior", 0.5, 0, "none"),
                        ("Dragons, Protector, Special Zealot", 50_000,
                         "total dragons kind.protector+kind.old+kind.wise+kind.unstable+kind.young+kind.strong"
                         " | kill End Stone Protector;Special Zealot", 12, 0, "none"),
                        ("Voidlings and Nest Endermites", 2_500_000, "kill Nest Endermite;Voidling Extremist;"
                         "Voidling Fanatic", 2500, 0, ""),
                        ("Zealots and Endermen", 5_000_000, "kill Enderman;Endermite;Obsidian Defender;Seer;Zealot;"
                         "Zealot Bruiser", 2500, 0, "")],
    "DYE_DARK_PURPLE": [("Round 1, 3 or 4", 400, "-", 3, 0, "once:20000000")],
    "DYE_DUNG": [("Pests", 250_000, "total garden_pest_profit kills_beetle+kills_cricket+kills_dragonfly+kills_earthworm+"
                  "kills_firefly+kills_fly+kills_locust+kills_mite+kills_mosquito+kills_moth+kills_praying_mantis+"
                  "kills_rat+kills_slug", 98, 0, ""),
                 ("Field Mouse, Lunar Moth", 50_000, "total garden_pest_profit kills_field_mouse+kills_lunar_moth", 2, 0, "")],
    "DYE_EMERALD": [("Common", 500_000, "-", 45, 0, ""), ("Uncommon", 250_000, "-", 30, 0, ""),
                    ("Rare", 100_000, "-", 16, 0, ""), ("Epic", 50_000, "-", 7, 0, ""),
                    ("Legendary", 25_000, "-", 2, 0, "")],
    "DYE_FOSSIL": [("Excavation", 250_000, "total mining_fossil_profit excavations", 60, 0, "")],
    "DYE_FROSTBITTEN": [("Lapis", 250_000, "total mining_corpse corpses.lapis", 50, 0, ""),
                        ("Umber, Tungsten", 25_000, "total mining_corpse corpses.umber+corpses.tungsten", 48, 0, ""),
                        ("Vanguard", 10_000, "total mining_corpse corpses.vanguard", 2, 0, "")],
    "DYE_HOLLY": [("Red Gift", 8_000, "on gifts.used type=red", 0, 0, "item:RED_GIFT")],
    "DYE_JADE": [("Crystal Nucleus", 100_000, "total mining_nucleus_profit runs", 5, 0, "")],
    "DYE_LIVID": [("Master Mode Floor V", 5_000, "total dungeons runs_M5", 10, 300, "")],
    "DYE_NECRON": [("Master Mode Floor VII", 2_500, "total dungeons runs_M7", 8, 300, "")],
    "DYE_MANGO": [("Fig", 1_000_000, "total foraging.tree_gifts gifts:fig", 40, 0, ""),
                  ("Mangrove", 500_000, "total foraging.tree_gifts gifts:mangrove", 30, 0, ""),
                  ("Helix", 100_000, "total foraging.tree_gifts gifts:helix", 15, 0, "")],
    "DYE_MOCHA": [("Potion VIII", 100_000, "-", 600, 0, ""), ("Potion VII", 250_000, "-", 600, 0, ""),
                  ("Potion VI", 500_000, "-", 600, 0, ""), ("Potion V", 750_000, "-", 600, 0, ""),
                  ("Potion IV", 1_000_000, "-", 600, 0, ""), ("Potion III", 2_500_000, "-", 600, 0, ""),
                  ("Potion II", 5_000_000, "-", 600, 0, ""), ("Potion I", 100_000_000, "-", 600, 0, "")],
    "DYE_MYTHOLOGICAL": [
        ("Hunter, Lynxes, Nymph, Bull", 1_000_000, "total diana_mobs creature.minos_hunter+creature.siamese_lynxes+"
         "creature.stranded_nymph+creature.cretan_bull", 60, 0, ""),
        ("Harpy, Gaia Construct", 500_000, "total diana_mobs creature.harpy+creature.gaia_construct", 23, 0, ""),
        ("Minotaur, Champion", 250_000, "total diana_mobs creature.minotaur+creature.minos_champion", 14.5, 0, ""),
        ("Inquisitor, Sphinx", 50_000, "total diana_mobs creature.minos_inquisitor+creature.sphinx", 2, 0, ""),
        ("Manticore, King Minos", 10_000, "total diana_mobs creature.manticore+creature.king_minos", 0.5, 0, "")],
    "DYE_NADESHIKO": [("Metaphysical", 10_000, "total experiments attempts.metaphysical", 0, 0, ""),
                      ("Transcendent", 20_000, "total experiments attempts.transcendent", 0, 0, ""),
                      ("Supreme", 30_000, "total experiments attempts.supreme", 0, 0, "")],
    "DYE_NYANZA": [("Commission", 100_000, "total commissions done", 30, 0, "")],
    "DYE_PELT": [("Trackable", 50_000, "total combat.trevor trackable", 40, 0, ""),
                 ("Untrackable", 25_000, "total combat.trevor untrackable", 28, 0, ""),
                 ("Undetected", 10_000, "total combat.trevor undetected", 19, 0, ""),
                 ("Endangered", 5_000, "total combat.trevor endangered", 10, 0, ""),
                 ("Elusive", 2_500, "total combat.trevor elusive", 3, 0, "")],
    "DYE_PERIWINKLE": [("Level 200 and up", 25_000, "on combat.special_killed runic=200", 4, 0, ""),
                       ("Level 150 to 199", 50_000, "on combat.special_killed runic=150", 5, 0, ""),
                       ("Level 100 to 149", 100_000, "on combat.special_killed runic=100", 6, 0, ""),
                       ("Level 50 to 99", 200_000, "on combat.special_killed runic=50", 15, 0, ""),
                       ("Level 1 to 49", 400_000, "on combat.special_killed runic=1", 15, 0, "")],
    "DYE_SECRET": [("Secret", 250_000, "total dungeons.secrets secrets", 120, 0, "")],
    "TENTACLE_DYE": [("Infernal", 10_000, "on kuudra.run_done tier=5", 12, 0, ""),
                     ("Fiery", 20_000, "on kuudra.run_done tier=4", 14, 0, ""),
                     ("Burning", 30_000, "on kuudra.run_done tier=3", 16, 0, ""),
                     ("Hot", 40_000, "on kuudra.run_done tier=2", 17, 0, ""),
                     ("Basic", 50_000, "on kuudra.run_done tier=1", 18, 0, "")],
    "DYE_TREASURE": [("Good Catch", 1_000_000, "total fishing_treasure good", 88, 0, ""),
                     ("Great Catch", 100_000, "total fishing_treasure great", 11, 0, ""),
                     ("Outstanding Catch", 10_000, "total fishing_treasure outstanding", 1, 0, "")],
    "DYE_WILD_STRAWBERRY": [("Crop", 150_000_000, "-", 72_000, 0, "")],
    "DYE_MIDNIGHT": [("Horseman, Bat Piñata", 10_000, "kill Headless Horseman;Bat Piñata", 3, 0, ""),
                     ("Grim Reaper", 10_000, "@grim_reaper", 1, 0, ""),
                     ("Phantom Fisher", 50_000, "@phantom_fisher", 3, 0, ""),
                     ("Spooky mobs", 100_000, "kill Crazy Witch;Phantom Spirit;Scary Jerry;Trick or Treater;"
                      "Wither Gourd;Wraith", 400, 0, ""),
                     ("Werewolf", 100_000, "@werewolf", 15, 0, ""),
                     ("Other spooky sea creatures", 1_000_000, "@nightmare+scarecrow+jumpin_jack", 150, 0, "")],
}

# Sea creatures: which drop the dye comes from NotEnoughUpdates-REPO, the chance from their rarity.
FISHED = {
    "DYE_AQUAMARINE": ([10_000_000, 5_000_000, 2_500_000, 500_000, 50_000, 25_000], [35, 32, 21, 9.4, 2.2, 0.4]),
    "DYE_CARMINE": ([10_000_000, 5_000_000, 2_500_000, 500_000, 50_000, 25_000], [10, 40, 38, 10, 1.6, 0.4]),
    "DYE_ICEBERG": ([2_500_000, 1_000_000, 500_000, 100_000, 25_000, 10_000], [45, 33, 13, 6, 2.6, 0.4]),
}
RARITIES = ["common", "uncommon", "rare", "epic", "legendary", "mythic"]


def fail(text):
    sys.exit(f"build_dyes: {text}")


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    neu = Path(sys.argv[1])
    static = json.loads((neu / "constants/dyes.json").read_text(encoding="utf-8"))
    known = {}
    for path in list((neu / "items").glob("DYE_*.json")) + [neu / "items/TENTACLE_DYE.json"]:
        item = json.loads(path.read_text(encoding="utf-8"))
        known[item["internalname"]] = re.sub("§.", "", item["displayname"])
    drops = {}
    for path in (neu / "items").glob("*_SC.json"):
        item = json.loads(path.read_text(encoding="utf-8"))
        name = re.sub(r"§.", "", item["displayname"]).split(" (")[0]
        for recipe in item.get("recipes", []):
            for drop in recipe.get("drops", []):
                if drop["id"].startswith("DYE_"):
                    drops.setdefault(drop["id"].split(":")[0], set()).add(name)
    creatures = {}
    with CREATURES.open(encoding="utf-8") as file:
        for row in csv.DictReader(file):
            creatures[row["name"]] = (row["key"], row["rarity"])

    dyes, sources, seen = [], [], set()
    for line in DYES.strip().splitlines():
        cells = [cell.strip() for cell in line.split("|")]
        id = cells[0]
        seen.add(id)
        if known.get(id) != cells[1] + " Dye":
            fail(f"{id} is {known.get(id)} in NotEnoughUpdates-REPO")
        colors = [static["static"][id]] if id in static["static"] else static["animated"].get(id, ["#" + cells[2]])
        if "#" + cells[2] not in [color.upper() for color in colors]:
            fail(f"{id} is {colors} in NotEnoughUpdates-REPO")
        if cells[3] in ("play", "coins"):
            if len(cells) != 13:
                fail(f"{id} has {len(cells)} cells")
            way, unit, roll, pace, factor, extra, meter, source, lead, note = cells[3:]
            cost = ""
        else:
            way, source, lead, note = cells[3], cells[-3], cells[-2], cells[-1]
            unit = roll = ""
            pace, factor, extra, meter = "0", "-", "no", "-"
            amount = COSTS.get(id)
            cost = f"{amount[0]} {amount[1]}" if amount else ""
        dyes.append([id, cells[1], cells[2], way, unit, roll, pace, factor, extra, meter, source, lead, cost, note])
        rows = SOURCES.get(id, [])
        if id in FISHED:
            chances, shares = FISHED[id]
            rows = []
            for i, rarity in enumerate(RARITIES):
                keys = sorted(key for name, (key, of) in creatures.items() if of == rarity
                              and re.sub("^(Small|Medium|Large|Bloated) (?=Mithril)", "", name) in drops[id])
                rows.append((rarity.capitalize(), chances[i],
                             "total sea_creature_species " + "+".join(keys) if keys else "-", shares[i], 0, ""))
        if way in ("play", "coins") and not rows:
            fail(f"{id} has no source")
        if roll == "mix" and abs(sum(row[3] for row in rows) - 100) > .01:
            fail(f"{id}: the shares make {sum(row[3] for row in rows)}")
        for label, one, count, per, xp, own in rows:
            if count.startswith("@"):
                count = "total sea_creature_species " + count[1:]
            sources.append([id, label, str(one), f"{per:g}", str(xp), own, count])
    missing = set(known) - seen
    if missing:
        fail(f"not in the table: {sorted(missing)}")
    write("dyes.tsv", "id name color way unit roll per_hour factor extra meter from lead cost note", dyes)
    write("dye_sources.tsv", "dye label one_in per_hour_or_share meter_xp own count", sources)
    print(f"{len(dyes)} dyes, {len(sources)} sources")


def write(name, header, rows):
    text = (f"# Written by tools/dyes/build_dyes.py. Edit there. Sources: docs/dyes.md\n# {header.replace(' ', chr(9))}\n"
            + "".join("\t".join(row) + "\n" for row in rows))
    path = OUT / name
    if "--check" in sys.argv:
        if path.read_text(encoding="utf-8") != text:
            fail(f"{name} is out of date")
        return
    path.write_text(text, encoding="utf-8", newline="\n")


main()
