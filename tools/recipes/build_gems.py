"""Extract what a gemstone gives by quality and rarity from a NotEnoughUpdates-REPO checkout (MIT).

    python3 -I tools/recipes/build_gems.py <NotEnoughUpdates-REPO folder> <commit>
"""
import json
import pathlib
import sys

OUT = pathlib.Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/gems.tsv"
RARITIES = ("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE")

types = json.loads((pathlib.Path(sys.argv[1]) / "constants/gemstones.json").read_text())["gemstoneTypes"]
rows = ["# NotEnoughUpdates-REPO constants/gemstones.json " + sys.argv[2] + " (MIT, see enchants.LICENSE.txt).",
        "# Rebuild: python3 -I tools/recipes/build_gems.py <checkout> <commit>",
        "# gem	stat	quality	" + "	".join(RARITIES)]
for gem, facts in sorted(types.items()):
    stat = facts["statName"].lower().replace(" ", "_")
    for quality, amounts in facts["stats"].items():
        rows.append("	".join([gem, stat, quality] + [str(amounts.get(rarity, "")) for rarity in RARITIES]))
OUT.write_text("\n".join(rows) + "\n")
