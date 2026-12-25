"""Extract what every reforge gives, and what it fits, from a NotEnoughUpdates-REPO checkout (MIT)."""
import json
import re
import subprocess
import sys
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items"
RARITIES = ("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE")
CLASSES = {"FARMING_TOOL": "hoe"}
# Both wikis (Minecraft Wiki Reforging/Sword, read 2026-12-23) agree against NEU here: the older numbers stay.
DISPUTED = {("Odd", "COMMON"): {"crit_chance": 12, "crit_damage": 10, "intelligence": -5},
            ("Odd", "UNCOMMON"): {"crit_chance": 15, "crit_damage": 15, "intelligence": -10}}


def fits(types):
    if isinstance(types, dict):
        if set(types) != {"internalName"}:
            raise ValueError(f"unreadable types {types}")
        return "ids:" + "|".join(sorted(types["internalName"]))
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
        stats = DISPUTED.get((name, rarity)) or reforge["reforgeStats"].get(rarity, {})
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
