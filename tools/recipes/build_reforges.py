"""Extract what every reforge gives, and what it fits, from a NotEnoughUpdates-REPO checkout (MIT)."""
import json
import re
import subprocess
import sys
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items"
RARITIES = ("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE")
CLASSES = {"FARMING_TOOL": "hoe"}
# Ids the project writes differently from Hypixel's item list (resources/skyblock/items, read 2026-12-21), which is
# what an item in the game carries. A rebuild keeps them.
IDS = {"DIAMOND_FROGGLES": "FROGGLES_DIAMOND", "GOLDEN_FROGGLES": "FROGGLES_GOLD", "SILVER_FROGGLES": "FROGGLES_SILVER"}


def fits(types):
    if isinstance(types, dict):
        if set(types) != {"internalName"}:
            raise ValueError(f"unreadable types {types}")
        return "ids:" + "|".join(sorted(IDS.get(name, name) for name in types["internalName"]))
    return "|".join(CLASSES.get(t, t.lower()) for t in types.split("/"))


def mining(lore):
    """The Mining level the stone's own lore asks for. All others need the 5 every reforge needs since 0.28."""
    for line in lore:
        found = re.search(r"Requires Mining Skill (\d+)", re.sub("\u00a7.", "", line))
        if found:
            return found[1]
    return ""


def row(reforge, stone="", level=""):
    name = reforge["reforgeName"]
    cells = [re.sub(r"[ -]", "_", name.lower()), name, fits(reforge["itemTypes"]), stone, level]
    unknown = set(reforge["reforgeStats"]) - set(RARITIES)
    if unknown:
        raise ValueError(f"{name}: unknown rarities {unknown}")
    for rarity in RARITIES:
        stats = reforge["reforgeStats"].get(rarity, {})
        cells.append(",".join(f"{key}={value:g}" for key, value in stats.items() if value))
    return "\t".join(cells)


def build(basics, stones, items):
    rows = [row(basics[key]) for key in basics]
    for key, stone in stones.items():
        name = re.sub("\u00a7.", "", items[key]["displayname"])
        rows.append(row(stone, name, mining(items[key]["lore"])))
    modifiers = [r.split("\t")[0] for r in rows]
    if len(set(modifiers)) != len(modifiers):
        raise ValueError("two reforges share a name")
    return sorted(rows)


if __name__ == "__main__":
    repo = Path(sys.argv[1]).resolve()
    if not (repo / "LICENSE").read_text(encoding="utf-8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("the licence changed: review it before using the data")
    rev = subprocess.check_output(["git", "-C", str(repo), "rev-parse", "HEAD"], text=True).strip()

    def read(path):
        return json.loads((repo / path).read_text(encoding="utf-8"))

    stones = read("constants/reforgestones.json")
    lines = build(read("constants/reforges.json"), stones, {key: read(f"items/{key}.json") for key in stones})
    header = [f"# NotEnoughUpdates-REPO constants/reforges.json and reforgestones.json {rev} (MIT, see reforge_fees.LICENSE.txt).",
              "# Rebuild: python3 -I tools/recipes/build_reforges.py <checkout>. Flat stats only. Fees: reforge_fees.tsv.",
              "# modifier\tname\tclass\tstone\tmining\t" + "\t".join(RARITIES)]
    (DATA / "reforges.tsv").write_text("\n".join(header + lines) + "\n", encoding="utf-8", newline="\n")
    print(rev, len(lines))
