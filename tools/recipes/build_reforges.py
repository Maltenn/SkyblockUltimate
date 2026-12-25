"""python3 -I tools/recipes/build_reforges.py NEU_CHECKOUT

Writes features/items/src/main/resources/data/items/reforges.tsv from NotEnoughUpdates-REPO
constants/reforges.json, constants/reforgestones.json and the reforge stones' lore (MIT, reforge_fees.LICENSE.txt).
Run build_reforge_fees.py first: the stones' names come from its table.
"""
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items"
RARITIES = ("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE")
CLASSES = {"SWORD/ROD": "sword|rod", "FARMING_TOOL": "hoe"}
# Farming axes take it too.
CLASS_OF = {"Blessed": "hoe|axe"}


def number(value):
    return str(int(value)) if value == int(value) else str(value)


def main(root):
    if not (root / "LICENSE").read_text(encoding="utf8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    fees = [line.split("\t") for line in (ROOT / "reforge_fees.tsv").read_text(encoding="utf8").splitlines()
            if line and line[0] != "#"]
    names = {fee[2]: fee[3] for fee in fees}
    rows = []
    for file, stones in (("reforges.json", False), ("reforgestones.json", True)):
        for key, entry in sorted(json.loads((root / "constants" / file).read_text(encoding="utf8")).items()):
            name, kind = entry["reforgeName"], entry["itemTypes"]
            kind = "ids:" + "|".join(kind["internalName"]) if isinstance(kind, dict) else CLASSES.get(kind, kind.lower())
            stone = mining = ""
            # The name as an id. What items really carry can be another reforge's name: reforge_fees.tsv translates it.
            modifier = name.lower().replace(" ", "_").replace("-", "_")
            if stones:
                stone = names[key]
                lore = " ".join(json.loads((root / "items" / f"{key}.json").read_text(encoding="utf8"))["lore"])
                level = re.search(r"Requires .*?Mining Skill (\d+)", re.sub("§.", "", lore))
                mining = level[1] if level else ""
            stats = entry["reforgeStats"]
            cells = [",".join(f"{k}={number(v)}" for k, v in stats.get(rarity, {}).items() if v) for rarity in RARITIES]
            rows.append("\t".join((modifier, name, CLASS_OF.get(name, kind), stone, mining, *cells)))
    text = ["# NotEnoughUpdates-REPO constants/reforges.json and reforgestones.json (MIT, see reforge_fees.LICENSE.txt).",
            "# Rebuild: python3 -I tools/recipes/build_reforges.py <checkout>. Fees: reforge_fees.tsv.",
            "# modifier\tname\tclass\tstone\tmining\t" + "\t".join(RARITIES)]
    (ROOT / "reforges.tsv").write_text("\n".join(text + rows) + "\n", encoding="utf8")
    print(len(rows), "reforges")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
