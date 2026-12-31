"""Builds features/items/src/main/resources/data/items/minion_xp.tsv from a SkyHanni-REPO checkout (MIT).

    python -I tools/recipes/build_minion_xp.py <SkyHanni-REPO folder> <its commit>

Prints the compacted items whose XP is not their raw material's times the amount in our recipes.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/items/src/main/resources/data/items/minion_xp.tsv"
RECIPES = ROOT / "core/src/main/resources/skyblockultimate/recipes.json"
# The source writes these by their display name. The id the game sends, from Hypixel's item list (December 2026).
RENAMED = {
    "BLOCK_OF_REDSTONE": "REDSTONE_BLOCK",
    "BROWN_MUSHROOM_BLOCK": "HUGE_MUSHROOM_1",
    "CACTUS_GREEN": "INK_SACK:2",
    "CARROT": "CARROT_ITEM",
    "CLAY": "CLAY_BALL",
    "CLAY_BLOCK": "CLAY",
    "COCOA_BEANS": "INK_SACK:3",
    "ENCHANTED_BLOCK_OF_COAL": "ENCHANTED_COAL_BLOCK",
    "ENCHANTED_CLAY": "ENCHANTED_CLAY_BALL",
    "ENCHANTED_COCOA_BEAN": "ENCHANTED_COCOA",
    "ENCHANTED_END_STONE": "ENCHANTED_ENDSTONE",
    "ENCHANTED_NETHER_WART": "ENCHANTED_NETHER_STALK",
    "ENCHANTED_RAW_RABBIT": "ENCHANTED_RABBIT",
    "END_STONE": "ENDER_STONE",
    "FLAME_DYE": "DYE_FLAME",
    "LAPIS_LAZULI_BLOCK": "LAPIS_BLOCK",
    "MITHRIL": "MITHRIL_ORE",
    "MUTANT_NETHER_WART": "MUTANT_NETHER_STALK",
    "MYCELIUM": "MYCEL",
    "NETHER_WART": "NETHER_STALK",
    "OMEGA_ENCHANTED_EGG": "OMEGA_EGG",
    "POTATO": "POTATO_ITEM",
    "RAW_PORKCHOP": "PORK",
    "RAW_RABBIT": "RABBIT",
    "RED_MUSHROOM_BLOCK": "HUGE_MUSHROOM_2",
    "SNOWBALL": "SNOW_BALL",
}

# XP of a raw item the source lacks or has from before a change. LOG_2 is worth what the source gives every other log. The
# other five are single facts, one number each, first read on 2026-12-28 on the pages of these minions on the Minecraft
# Wiki; the source still has the Sunflower as Foraging 0.2. Nobody has checked them in the game.
RAW = {
    "LOG_2": ("Foraging", 0.1), "COPPER_INGOT": ("Mining", 0.3), "INK_SACK": ("Fishing", 0.5),
    "DOUBLE_PLANT": ("Farming", 0.3), "MOONFLOWER": ("Farming", 0.3), "WILD_ROSE": ("Farming", 0.3),
}
# A compacted item gives what its material gives, times the amount in our own recipes (NotEnoughUpdates-REPO, MIT). The
# source says the same of nearly all its rows. These follow the rule because the source lacks them or has the number of
# an older recipe: 576 Rabbit Hide until 0.23.1 (now 160), 40 Sponge until 0.28 (now 160), sugar as Alchemy.
COMPACTED = [
    "ENCHANTED_ENDER_PEARL", "ABSOLUTE_ENDER_PEARL", "ENCHANTED_NETHER_STALK", "MUTANT_NETHER_STALK", "ENCHANTED_SUGAR",
    "ENCHANTED_SUGAR_CANE", "HUGE_MUSHROOM_1", "HUGE_MUSHROOM_2", "ENCHANTED_RABBIT_HIDE", "ENCHANTED_SPONGE",
    "ENCHANTED_WET_SPONGE", "COPPER_BLOCK", "ENCHANTED_COPPER_INGOT", "ENCHANTED_COPPER_BLOCK", "ENCHANTED_INK_SACK",
    "ENCHANTED_INK_PUDDLE", "ENCHANTED_CLAY_BLOCK", "WHIPPED_MAGMA_CREAM", "ENCHANTED_WHEAT", "ENCHANTED_HAY_BALE",
    "ENCHANTED_GOLDEN_CARROT", "ENCHANTED_COOKIE", "ENCHANTED_COOKED_RABBIT", "ENCHANTED_HUGE_MUSHROOM_1",
    "ENCHANTED_HUGE_MUSHROOM_2", "ENCHANTED_SUNFLOWER", "COMPACTED_SUNFLOWER", "ENCHANTED_MOONFLOWER",
    "COMPACTED_MOONFLOWER", "ENCHANTED_WILD_ROSE", "COMPACTED_WILD_ROSE",
]


def compacted():
    """Item to (material, amount), for items crafted from one material alone."""
    found = {}
    for kind, made, inputs, *_ in json.loads(RECIPES.read_text(encoding="utf-8"))["recipes"]:
        amount = sum(i[1] for i in inputs)
        if kind == "crafting" and inputs and len({i[0] for i in inputs}) == 1 and amount > made[1]:
            found.setdefault(made[0], (inputs[0][0], amount / made[1]))
    return found


def main():
    repo, commit = Path(sys.argv[1]), sys.argv[2]
    licence = (repo / "LICENSE").read_text(encoding="utf-8")
    if not licence.startswith("MIT License\n\nCopyright (c) 2022 hannibal2"):
        raise ValueError("Review data license")
    table = json.loads((repo / "constants/MinionXP.json").read_text(encoding="utf-8"))["minion_xp"]
    rows = {}
    for skill, items in table.items():
        for name, xp in items.items():
            item = RENAMED.get(name, name).replace("-", ":")
            if item in rows:
                raise ValueError(f"Two entries for {item}")
            rows[item] = (skill, xp)
    unused = RENAMED.keys() - {name for items in table.values() for name in items}
    if unused:
        raise ValueError(f"Renamed but gone: {sorted(unused)}")
    rows.update(RAW)
    materials = compacted()

    def worth(item):
        if item not in COMPACTED:
            return rows[item]
        material, amount = materials[item]
        skill, xp = worth(material)
        return skill, round(xp * amount, 3)

    rows.update({item: worth(item) for item in COMPACTED})
    lines = [
        "# Skill XP one item gives when collected from a minion, before any boost. 0: gives none.",
        "# From tools/recipes/build_minion_xp.py: SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,",
        f"# constants/MinionXP.json, commit {commit},",
        "# MIT, Copyright (c) 2022 hannibal2, text in minion_xp.LICENSE.txt.",
        "# Changed: one row per item, sorted by id, and display names replaced by the ids the game sends.",
        f"# {len(COMPACTED)} compacted items are worked out from our recipes and {len(RAW)} raw ones are single facts of our own: RAW in the script says from where.",
        "# Not checked in the game by us, and items are missing.",
        "# id\tskill\txp"]
    lines += [f"{item}\t{skill}\t{xp:g}" if xp < 1e5 else f"{item}\t{skill}\t{xp:.0f}"
              for item, (skill, xp) in sorted(rows.items())]
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    OUT.with_name("minion_xp.LICENSE.txt").write_text(licence, encoding="utf-8", newline="\n")
    print(len(rows), "items")
    for item, (raw, amount) in sorted(compacted().items()):
        if item in rows and raw in rows:
            (skill, xp), (raw_skill, raw_xp) = rows[item], rows[raw]
            if skill != raw_skill or abs(xp - raw_xp * amount) > 0.001 * max(xp, 1):
                print(f"odd: {item} {xp} {skill}, but {amount:g} x {raw} is {raw_xp * amount:g} {raw_skill}")


if __name__ == "__main__":
    main()
