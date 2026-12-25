"""Builds features/fishing/src/main/resources/data/fishing/fishing_loot.csv from a Feesh checkout (Apache-2.0).

    python tools/fishing/build_loot.py <Feesh folder> <its commit>
"""
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/fishing/src/main/resources/data/fishing/fishing_loot.csv"
CONSTANTS = "src/main/kotlin/com/github/sleepypanda/feesh/constants"


def field(block, name):
    found = re.search(rf"^\s*{name} = (.*?),?\s*(?://.*)?$", block, re.M)
    return found[1].strip('"') if found else ""


def main():
    folder, commit = Path(sys.argv[1]) / CONSTANTS, sys.argv[2]
    rows = {}
    drops = (folder / "FishingProfitDrops.kt").read_text(encoding="utf-8")
    for block in re.split(r"\n\s+FishingProfitDropInfo\(\n", drops)[1:]:
        item, name = field(block, "itemId"), field(block, "itemName")
        # Trophies have their own catalogue, baits come back by refund, and the ignored ones are not pickups.
        if not re.fullmatch(r"[A-Z0-9_:;]+", item) or "BAIT_CATEGORY" in block:
            continue
        # Its rare drop line is one we read too.
        if field(block, "ignoreItemPickup") and not field(block, "pickupFromRareDropMessage"):
            continue
        price = "npc" if "TRASH_GEAR_CATEGORY" in block else ""
        rows[item] = (re.sub(r"^\[Lvl 1] | \(COMMON\)$", "", name), field(block, "compactedItemName"), "", "", price)
    frogs = (folder / "TrophyFrogs.kt").read_text(encoding="utf-8")
    for block in re.split(r"= TrophyFrogInfo\(\n", frogs)[1:]:
        rows[field(block, "itemId")] = (field(block, "itemName"), "", "LOTUS", field(block, "amountOfLotus"), "")
    lines = [
        "# What fishing brings, by price key. compacts_to is the item a compactor turns it into; worth_id and",
        "# worth_count say what it is traded in for; price npc is gear whose lone listings mean nothing.",
        "# From tools/fishing/build_loot.py: Feesh, https://github.com/Sleepy-Panda/Feesh,",
        f"# constants/FishingProfitDrops.kt and TrophyFrogs.kt, commit {commit}, Apache-2.0, text in",
        "# fishing_loot.LICENSE.txt. Changed: only these six columns, without baits, Trophy Fish and what Feesh",
        "# counts from chat alone.",
        "# Not checked in the game by us yet, and there may be more.",
        "id,name,compacts_to,worth_id,worth_count,price"]
    for item, row in rows.items():
        if any("," in value for value in row) or not row[0]:
            raise SystemExit(f"Bad row {item} {row}")
        lines.append(",".join((item, *row)))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(rows), "items")


if __name__ == "__main__":
    main()
