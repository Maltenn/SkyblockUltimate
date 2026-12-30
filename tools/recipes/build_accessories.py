"""python3 -I tools/recipes/build_accessories.py ITEMS.json COLLECTIONS.json NEU_CHECKOUT

Accessory steps from the bundled MIT recipe snapshot, the steps nobody crafts from NotEnoughUpdates-REPO's
constants/misc.json (MIT), and the collection tier each recipe needs. ITEMS and COLLECTIONS are Hypixel's public
/v2/resources/skyblock/items and /v2/resources/skyblock/collections.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/skyblockultimate"
REV = "NEU f03698a9757d2979880b0b93c5279be19dda1b64, families from ac01500ee3e51691b5de136768edfd2aa11437b4"


def grown(upgrades, ids, crafted):
    """Direct steps of a line that no recipe makes: earned, dropped or bought. NEU lists every higher tier of an item."""
    steps = set()
    for source, higher in upgrades.items():
        later = {last for tier in higher if source not in upgrades.get(tier, []) for last in upgrades.get(tier, [])}
        for target in set(higher) - later:
            # Dante's two each replace the other: one line, in the order of their names backwards.
            if source in upgrades.get(target, []) and source < target:
                continue
            if source in ids and target in ids and (source, target) not in crafted:
                steps.add((source, target))
    return sorted(steps)


def unlocks(collections, catalog):
    """Collection, its category, tier and amount of every accessory recipe a collection unlocks."""
    names = {}
    for item in catalog["items"]:
        if item.get("category") in ("ACCESSORY", "HATCESSORY"):
            names[re.sub("\u00a7.", "", item["name"]) + " Recipe"] = item["id"]
    found = {}
    for section in collections["collections"].values():
        for collection in section["items"].values():
            for tier in collection["tiers"]:
                for reward in tier["unlocks"]:
                    if reward in names:
                        found[names[reward]] = [collection["name"], section["name"], tier["tier"], tier["amountRequired"]]
    return dict(sorted(found.items()))


def build(recipes, catalog, collections=None, upgrades=None):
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
    crafted = {(edge[0], edge[1]) for edge in edges}
    edges += [[source, target, "other", 0, []] for source, target in grown(upgrades or {}, ids, crafted)]
    return {"notice": recipes["notice"],
            "source": f"{REV} + Hypixel public item list lastUpdated={catalog['lastUpdated']}",
            "edges": sorted(edges), "extraCopies": dict(sorted(extra_copies.items())),
            "unlocks": unlocks(collections, catalog) if collections else {}}


if __name__ == "__main__":
    data = build(json.loads((Path(__file__).resolve().parents[2] / "core/src/main/resources/skyblockultimate/recipes.json").read_bytes()), json.loads(Path(sys.argv[1]).read_bytes()),
                 json.loads(Path(sys.argv[2]).read_bytes()),
                 json.loads((Path(sys.argv[3]) / "constants/misc.json").read_bytes())["talisman_upgrades"])
    if not data["edges"]:
        sys.exit("No accessory upgrades found")
    (ROOT / "accessory-upgrades.json").write_text(json.dumps(data, separators=(",", ":")) + "\n",
                                                  encoding="utf-8", newline="\n")
    print(data["source"], len(data["edges"]))
