"""Extract accessory steps from the bundled MIT recipe snapshot."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/skyblockultimate"
REV = "NEU f03698a9757d2979880b0b93c5279be19dda1b64"


def build(recipes, catalog):
    ids = {i["id"] for i in catalog["items"] if i.get("category") in ("ACCESSORY", "HATCESSORY")}
    edges = []
    extra_copies = {}
    for kind, (target, _), inputs, coins, *_ in recipes["recipes"]:
        if target not in ids or kind not in ("crafting", "npc_shop", "forge"):
            continue
        for source in {i[0] for i in inputs} & ids:
            # The owned copy covers one unit. Several recipes consume an entire grid of them.
            copies = sum(n for item, n, *_ in inputs if item == source)
            if copies > 1:
                extra_copies[source + ">" + target] = copies - 1
            rest = sorted([item, n] for item, n, *_ in inputs if item != source)
            edges.append([source, target, kind, coins, rest])
    return {"notice": recipes["notice"],
            "source": f"{REV} + Hypixel public item list lastUpdated={catalog['lastUpdated']}",
            "edges": sorted(edges), "extraCopies": dict(sorted(extra_copies.items()))}


if __name__ == "__main__":
    data = build(json.loads((Path(__file__).resolve().parents[2] / "core/src/main/resources/skyblockultimate/recipes.json").read_bytes()), json.loads(Path(sys.argv[1]).read_bytes()))
    if not data["edges"]:
        sys.exit("No accessory upgrades found")
    (ROOT / "accessory-upgrades.json").write_text(json.dumps(data, separators=(",", ":")) + "\n",
                                                  encoding="utf-8", newline="\n")
    print(data["source"], len(data["edges"]))
