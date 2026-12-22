"""Extract the cost of every essence shop perk tier from a NotEnoughUpdates-REPO checkout (MIT)."""
import json
import subprocess
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/essence_perks.tsv"
PREFIX = "ESSENCE_"


def build(shops):
    rows = []
    for shop, perks in sorted(shops.items()):
        if not shop.startswith(PREFIX):
            raise ValueError(f"unexpected shop {shop}")
        names = set()
        for perk in perks.values():
            name, costs = perk["name"].strip(), perk["costs"]
            if not name or "\t" in name or name.lower() in names:
                raise ValueError(f"unreadable or repeated perk {name!r} in {shop}")
            if not costs or any(type(c) is not int or c <= 0 for c in costs):
                raise ValueError(f"unreadable costs {costs} for {name}")
            names.add(name.lower())
            rows.append("\t".join((shop[len(PREFIX):], name, ",".join(map(str, costs)))))
    return sorted(rows)


if __name__ == "__main__":
    repo = Path(sys.argv[1]).resolve()
    rev = subprocess.check_output(["git", "-C", str(repo), "rev-parse", "HEAD"], text=True).strip()
    lines = build(json.loads((repo / "constants/essenceshops.json").read_text(encoding="utf-8")))
    header = [f"# NotEnoughUpdates-REPO constants/essenceshops.json {rev} (MIT, see essence_perks.LICENSE.txt).",
              "# Rebuild: python3 -I tools/recipes/build_essence_perks.py <checkout>.",
              "# essence\tperk\tcost of each tier"]
    OUT.write_text("\n".join(header + lines) + "\n", encoding="utf-8", newline="\n")
    print(rev, len(lines))
