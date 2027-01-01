"""Read drill slots and fishing lines from NotEnoughUpdates-REPO item descriptions (MIT)."""
import json
import re
import subprocess
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/tool_parts.tsv"
SLOTS = {"Drill Engine": "Engine", "Fuel Tank": "Tank", "Upgrade Module": "Module"}
STATS = ("Mining Speed", "Mining Fortune", "Fishing Speed", "Double Hook Chance", "Trophy Chance")


def clean(text):
    return re.sub("§.", "", text)


def row(item):
    lore = clean(" ".join(item.get("lore", [])))
    name = clean(item["displayname"])
    inputs = []
    if lore.startswith("Drill Part "):
        slot = SLOTS[re.search(r"Put this item in the (.*?) slot of a Drill", lore)[1]]
        need = "HotM " + re.search(r"Heart of the Mountain Tier (\d+)", lore)[1]
        recipe, = [r for r in item["recipes"] if r["type"] == "forge"]
        if recipe["count"] != 1 or recipe["overrideOutputId"] != item["internalname"]:
            raise ValueError(name)
        for part in recipe["inputs"]:
            key, count = part.split(":")
            if not float(count).is_integer() or float(count) <= 0:
                raise ValueError(part)
            inputs.append(f"{key}:{int(float(count))}")
    elif "apply this Line to a Fishing Rod" in lore:
        slot = "Line"
        need = ", ".join(re.findall(r"Requires ([^.]+)\.", lore)).replace("Fishing Skill", "Fishing")
    else:
        return None
    stats = []
    for stat in STATS:
        if stat in lore:
            amount = re.search(r"\+(\d+)[^\d\s]? " + stat, lore)[1]
            stats.append(stat.lower().replace(" ", "_") + ":" + amount)
    if slot == "Line" and not stats:
        return None
    return "\t".join((item["internalname"], slot, name, need, ",".join(stats), ",".join(inputs) or "-"))


def build(repo):
    rows = []
    for path in sorted((repo / "items").glob("*.json")):
        text = path.read_text(encoding="utf-8")
        if "Drill Part" not in text and "apply this" not in text:
            continue
        item = json.loads(text)
        line = row(item)
        if line:
            if item["internalname"] != path.stem:
                raise ValueError(path)
            for part in line.split("\t")[-1].split(","):
                if part != "-" and not (path.parent / (part.split(":")[0] + ".json")).exists():
                    raise ValueError(part)
            rows.append(line)
    return rows


if __name__ == "__main__":
    checkout = Path(sys.argv[1]).resolve()
    rev = subprocess.check_output(["git", "-C", str(checkout), "rev-parse", "HEAD"], text=True).strip()
    header = [f"# NotEnoughUpdates-REPO items {rev} (MIT, see tool_parts.LICENSE.txt).",
              "# Rebuild: python3 -I tools/recipes/build_tool_parts.py <checkout>",
              "# id\tslot\tname\tneed\tstats\tForge inputs"]
    OUT.write_text("\n".join(header + build(checkout)) + "\n", encoding="utf-8", newline="\n")
