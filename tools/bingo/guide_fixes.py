"""What patches changed about the Bingo tips of SkyHanni-REPO, which stay as they were written (build_guides.py).

python tools/bingo/guide_fixes.py    also corrects the built file on its own, without the history it was made from

Checked 2026-12-25 for patch 0.28 on the wiki pages of each item and in docs/game/guides: commissions.md and skills.md (the Dwarven
Mines open after the fourth Deep Caverns chapter, not at Mining 12), minions.md (one minion per catch instead of the Fishing Minion),
garden.md (Copper is Brass), bingo.md (the Dirt Bottle is the Bottle of Sand, a craft) and enchanting.md (no Sunder).
Every tip read again on 2026-12-27 against docs/game/guides/bingo.md: what counts for Lucky Looter since 0.27.3, the Rock Pet, the Combat
Merchant, one Personal Compactor per skill, Flint Skeletons, Sneaky Creepers, the Golemforge, the Gardening Axe and the rebuilt Deep Caverns.
Left as written, because no guide says otherwise: the Adventurer's daily bones and Rotten Flesh, and Walther in KABOOM!.
"""
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/everyday/src/main/resources/data/everyday/bingo_guides.tsv"
MINES = "The Dwarven Mines open after the fourth Deep Caverns chapter."
UNTIL = " and lootshare mobs until you unlock Fishing Minions. Place as many of them on your island, as you can and give them " \
        "the best fuel and storage you have access to and don't forget to collect in time."
SAND = "Craft a Bottle of Sand (Sand IX) and apply it to {} for 25,000 coins at Mining 10."
MINER = "This comes along with the Golemforge and Deep Caverns chapters: they pay 13,300 Mining XP. Sand gives only 1 XP a block since 0.28."
GARDEN_AXE = ("Gardening Hoe", "Gardening Axe")
# For one goal: the old words and the new ones. Where an earlier fix stands in the built file, its words are listed too.
GOAL = {
    "Clownfish Collector": [("Fishing Minions", "Tropical Fish Minions")],
    "Tropical Fish Collector": [("Fishing Minions", "Tropical Fish Minions")],
    "Pufferfish Collector": [("Fishing Minions", "Pufferfish Minions")],
    "Raw Salmon Collector": [
        # The shop only sells cod, which does not make a Salmon Minion.
        ("Buy the daily Raw Fish from the Fisherman in The Hub and craft Fishing Minions. ", ""), ("Fishing Minions", "Salmon Minions")],
    "Sponge Collector": [("Fishing Minions", "Sponge Minions")],
    "King Of The... Seas?": [("Fishing Minions", "Cod Minions")],
    # No minion gives these any more.
    "Prismarine Crystals Collector": [(UNTIL, " and lootshare mobs.")],
    "Prismarine Shard Collector": [(" You can also use fishing minions to help with this. Remember to give them the best fuel and "
                                    "storage you have access to and collect in time.", "")],
    "Commission Master": [("You will need Mining 12 for this.", MINES)],
    "Dwarves Defender": [("You need Mining Level 12 for this.", MINES)],
    "I've got Chills!": [("For this you'll need Mining 12 and a pickaxe.", MINES + " Bring a pickaxe.")],
    "Miner": [(start + " sand in the Desert with an Efficiency 5 Gold Shovel.", MINER) for start in (
        "This is a Side Product of unlocking the Dwarven Mines. You can also go for this by mining", "Go for this by mining")],
    "Lucky Looter": [("Carrots and potatoes from killing Zombies in graveyard do count. You can also kill Endermen in the End for this for more "
                      "Combat XP.", "Only drops with a base chance of 1% or less count. Goblins in the Dwarven Mines have five of them: four armor "
                      "pieces and the Goblin Egg. Ender Armor and the graveyard's carrots and potatoes no longer count.")],
    "Rock Solid": [("You will get the Rock Pet by mining 2.5k Ore Blocks. Keep in mind that Stone doesn't count for this. Don't forget to "
                    "equip the pet", "Buy the Common Rock Pet for 500 coins from Old Man Limestone in the Golemforge. Don't forget to equip it.")],
    "Bone Collector": [("Gravel Skeletons", "Flint Skeletons")],
    "Bedazzled": [("Buy all 6 Talismans from the Adventurer in The Hub (26k).", "Buy the Combat Merchant's four talismans (13,500 coins): Zombie, "
                   "Skeleton, Village Affinity and Intimidation."),
                  ("all the Compactor Talismans", "one Personal Compactor per skill")],
    "Sightseer": [("Gold Mine", "Golemforge")],
    # The Deep Caverns were rebuilt, so the place is gone.
    "Reinforced Reforger": [(" A safe spot to do this is between the Diamond Reserve and the Obsidian Sanctuary (-20 27 70). Mobs don't spawn "
                             "there.", "")],
    "Fashionable": [("Farm Suit", "Farmhand"), ("from the Foraging Questline.", "from the Foraging Questline. A set that has equipment "
                                                "counts only with all eight pieces."), (2 * " A set that has equipment counts only with all "
                                                "eight pieces.", " A set that has equipment counts only with all eight pieces.")],
    "Gunpowder Collector": [("Kill Sneaky Creepers in the Deep Caverns for", "Kill Sneaky Creepers in the Deep Caverns (secret caverns behind "
                             "a cracked wall, one on each layer) for")],
    "Carrot Collector": [GARDEN_AXE],
    "Potato Collector": [GARDEN_AXE],
    "Potatorific": [GARDEN_AXE],
    "Sugar Cane Collector": [GARDEN_AXE],
    "Melon Collector": [(" You might want to save some copper to enchant the axe with Sunder.", "")],
    "Dirty Reforger": [("Buy a Dirt Bottle (100k) from the Smithmonger in the Hub and reforge a weapon with it.", SAND.format("a weapon"))],
    # Lapis Armor is crafted since 0.28 and no longer drops: docs/game/guides/mining-chapters.md.
    "Lapis Warrior": [("Optimally you want to use a weapon with Luck 5+ and Looting 3+ and aim for good magic find. Grab the Century Cakes "
                       "for +1 Magic Find for 2 days.", "Lapis Armor no longer drops. Craft it at Mining 5: each Prospector Armor piece "
                       "plus 4 Enchanted Lapis Lazuli, 16 in all.")],
    "Ferocious": [("Buy a Dirt Bottle (100k) from the Smithmonger in the Hub and reforge an uncommon+ rarity weapon with it.",
                   SAND.format("an uncommon+ rarity weapon"))],
}
# How hard a goal is now. The Bottle of Sand takes about 76,800 sand at Sand IX: docs/game/guides/bingo.md, "Traps".
DIFFICULTY = {"Dirty Reforger": "hard", "Ferocious": "hard"}
# For every goal.
ALL = [("(25 copper)", "(25 Brass)"), ("Copper from Visitors", "Brass from Visitors"), ("grant more Copper", "grant more Brass")]


def fix(goal, text):
    """Nothing happens where the tip has been written anew."""
    for old, new in GOAL.get(goal, []) + ALL:
        text = text.replace(old, new)
    return text


def difficulty(goal, old):
    return DIFFICULTY.get(goal, old)


if __name__ == "__main__":
    lines = OUT.read_text(encoding="utf8").splitlines()
    for i, line in enumerate(lines):
        if not line.startswith("#"):
            cells = line.split("\t")
            lines[i] = "\t".join([*cells[:2], difficulty(cells[1], cells[2]), cells[3], *(fix(cells[1], c) for c in cells[4:])])
    OUT.write_text("\n".join(lines) + "\n", encoding="utf8", newline="\n")
