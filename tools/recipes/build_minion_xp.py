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

# Where the source is wrong or old: id to skill and XP. Read on 2026-12-28 on the wiki pages Enderman Minion, Nether Wart
# Minion, Sunflower Minion and Sugar Cane Minion (patch 0.28 of 2026-12-08 moved Enchanted Sugar from Alchemy to Farming): a compacted item here gives what its material gives. The wiki's overview page Minions has 9
# for the Enchanted Ender Pearl, its own page and the Enderman Minion 6. Nobody has checked these in the game.
FIXES = {
    "ENCHANTED_ENDER_PEARL": ("Combat", 6), "ABSOLUTE_ENDER_PEARL": ("Combat", 480),
    "ENCHANTED_NETHER_STALK": ("Farming", 32), "MUTANT_NETHER_STALK": ("Farming", 5120),
    "DOUBLE_PLANT": ("Farming", 0.3),
    "ENCHANTED_SUGAR": ("Farming", 16), "ENCHANTED_SUGAR_CANE": ("Farming", 2560),
}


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
    if FIXES.keys() - rows.keys():
        raise ValueError(f"Fixed but gone: {sorted(FIXES.keys() - rows.keys())}")
    rows.update(FIXES)
    lines = [
        "# Skill XP one item gives when collected from a minion, before any boost. 0: gives none.",
        "# From tools/recipes/build_minion_xp.py: SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,",
        f"# constants/MinionXP.json, commit {commit},",
        "# MIT, Copyright (c) 2022 hannibal2, text in minion_xp.LICENSE.txt.",
        "# Changed: one row per item, sorted by id, and display names replaced by the ids the game sends.",
        "# Seven rows (pearls, Nether Wart, Sunflower, sugar) corrected from the wiki, see FIXES in the script.",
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
