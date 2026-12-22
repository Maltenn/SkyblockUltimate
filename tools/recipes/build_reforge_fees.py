"""Extract reforge stones, item modifiers and application fees from a NotEnoughUpdates-REPO checkout (MIT)."""
import json
import re
import subprocess
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/reforge_fees.tsv"
RARITIES = ("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE")


def modifiers(stone):
    """The names item data may use: the listed one, else the reforge's name in lower case."""
    if stone.get("nbtModifier"):
        return [stone["nbtModifier"]]
    plain = stone["reforgeName"].lower()
    return sorted({plain, re.sub(r"[ -]", "_", plain)})


def fee(costs):
    unknown = set(costs) - set(RARITIES)
    if unknown or not costs or any(type(c) is not int or c < 0 for c in costs.values()):
        raise ValueError(f"unreadable costs {costs}")
    if len(set(costs.values())) == 1:
        return str(next(iter(costs.values())))
    return ",".join(f"{r}={costs[r]}" for r in RARITIES if r in costs)


def build(stones, display):
    rows = {}
    owners = {}
    for item, stone in stones.items():
        names = modifiers(stone)
        for name in names:
            if owners.setdefault(name, item) != item:
                raise ValueError(f"{name} belongs to {owners[name]} and {item}")
        rows[stone["reforgeName"]] = "\t".join(
            ("|".join(names), stone["reforgeName"], item, display(item), fee(stone["reforgeCosts"])))
    return [rows[name] for name in sorted(rows)]


if __name__ == "__main__":
    repo = Path(sys.argv[1]).resolve()
    rev = subprocess.check_output(["git", "-C", str(repo), "rev-parse", "HEAD"], text=True).strip()

    def name_of(item):
        name = json.loads((repo / "items" / f"{item}.json").read_text(encoding="utf-8"))["displayname"]
        return re.sub("\u00a7.", "", name)

    lines = build(json.loads((repo / "constants/reforgestones.json").read_text(encoding="utf-8")), name_of)
    header = [f"# NotEnoughUpdates-REPO constants/reforgestones.json {rev} (MIT, see reforge_fees.LICENSE.txt).",
              "# Rebuild: python3 -I tools/recipes/build_reforge_fees.py <checkout>. One fee stands for every rarity.",
              "# item modifiers\treforge\tstone id\tstone\tfee, or RARITY=coins,..."]
    OUT.write_text("\n".join(header + lines) + "\n", encoding="utf-8", newline="\n")
    print(rev, len(lines))
