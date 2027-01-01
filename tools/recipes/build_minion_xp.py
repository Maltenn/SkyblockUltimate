"""Builds features/items/src/main/resources/data/items/minion_xp.tsv from Hypixel's own item list.

    curl -o items.json https://api.hypixel.net/v2/resources/skyblock/items
    python3 -I tools/recipes/build_minion_xp.py items.json

Prints the compacted items whose XP is not their raw material's times the amount in our recipes.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/items/src/main/resources/data/items/minion_xp.tsv"
RECIPES = ROOT / "core/src/main/resources/skyblockultimate/recipes.json"
# What lies in minions too and has no XP in the list. Written down so that it does not count as missing.
NONE = {
    "CHILI_PEPPER": "Combat", "CORRUPTED_FRAGMENT": "Combat", "CRUDE_GABAGOOL": "Combat", "DYE_FLAME": "Combat",
    "ENCHANTED_SULPHUR": "Combat", "ENCHANTED_SULPHUR_CUBE": "Combat", "GABAGOOL_THE_FISH": "Combat", "GLASS": "Mining",
    "INFERNO_APEX": "Combat", "INFERNO_VERTEX": "Combat", "REAPER_PEPPER": "Combat", "SULPHUR_ORE": "Combat",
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
    rows = {item: (skill, 0) for item, skill in NONE.items()}
    for item in json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))["items"]:
        for skill, ways in item.get("experience", {}).items():
            if "MINION_STORAGE" not in ways:
                continue
            if item["id"] in rows:
                raise ValueError(f"{item['id']} gives XP after all, or in two skills")
            rows[item["id"]] = (skill.capitalize(), ways["MINION_STORAGE"])
    lines = [
        "# Skill XP one item gives when collected from a minion, before any boost. 0: gives none.",
        "# From tools/recipes/build_minion_xp.py: Hypixel's own item list, https://api.hypixel.net/v2/resources/skyblock/items,",
        "# experience, MINION_STORAGE. The rows with 0 are ours: items from minions that have no XP there.",
        "# id\tskill\txp"]
    lines += [f"{item}\t{skill}\t{round(xp, 3):.10g}" for item, (skill, xp) in sorted(rows.items())]
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(rows), "items")
    for item, (raw, amount) in sorted(compacted().items()):
        if item in rows and raw in rows:
            (skill, xp), (raw_skill, raw_xp) = rows[item], rows[raw]
            if skill != raw_skill or abs(xp - raw_xp * amount) > 0.001 * max(xp, 1):
                print(f"odd: {item} {xp} {skill}, but {amount:g} x {raw} is {raw_xp * amount:g} {raw_skill}")


if __name__ == "__main__":
    main()
