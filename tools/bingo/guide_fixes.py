"""What patches changed about the Bingo tips of SkyHanni-REPO, which stay as they were written (build_guides.py).

python tools/bingo/guide_fixes.py    also corrects the built file on its own, without the history it was made from

Checked 2026-12-25 for patch 0.28 on the wiki pages of each item and in docs/game/guides: commissions.md and skills.md (the Dwarven
Mines open after the fourth Deep Caverns chapter, not at Mining 12), minions.md (one minion per catch instead of the Fishing Minion),
garden.md (Copper is Brass), bingo.md (the Dirt Bottle is the Bottle of Sand, a craft) and enchanting.md (no Sunder).
"""
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/everyday/src/main/resources/data/everyday/bingo_guides.tsv"
MINES = "The Dwarven Mines open after the fourth Deep Caverns chapter."
UNTIL = " and lootshare mobs until you unlock Fishing Minions. Place as many of them on your island, as you can and give them " \
        "the best fuel and storage you have access to and don't forget to collect in time."
SAND = "Craft a Bottle of Sand (Sand IX) and apply it to {} for 25,000 coins at Mining 10."
# For one goal: the old words and the new ones.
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
    "Miner": [("This is a Side Product of unlocking the Dwarven Mines. You can also go for this by mining", "Go for this by mining")],
    "Melon Collector": [(" You might want to save some copper to enchant the axe with Sunder.", "")],
    "Dirty Reforger": [("Buy a Dirt Bottle (100k) from the Smithmonger in the Hub and reforge a weapon with it.", SAND.format("a weapon"))],
    "Ferocious": [("Buy a Dirt Bottle (100k) from the Smithmonger in the Hub and reforge an uncommon+ rarity weapon with it.",
                   SAND.format("an uncommon+ rarity weapon"))],
}
# For every goal.
ALL = [("(25 copper)", "(25 Brass)"), ("Copper from Visitors", "Brass from Visitors"), ("grant more Copper", "grant more Brass")]


def fix(goal, text):
    """Nothing happens where the tip has been written anew."""
    for old, new in GOAL.get(goal, []) + ALL:
        text = text.replace(old, new)
    return text


if __name__ == "__main__":
    lines = OUT.read_text(encoding="utf8").splitlines()
    for i, line in enumerate(lines):
        if not line.startswith("#"):
            cells = line.split("\t")
            lines[i] = "\t".join([*cells[:4], *(fix(cells[1], c) for c in cells[4:])])
    OUT.write_text("\n".join(lines) + "\n", encoding="utf8", newline="\n")
