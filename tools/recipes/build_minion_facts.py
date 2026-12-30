"""python3 -I tools/recipes/build_minion_facts.py NEU_CHECKOUT CACHE_FOLDER

Writes data/items/minion_facts.tsv: what each minion makes in one harvest, what a Super Compactor 3000 turns that into,
fuels, minion upgrades and the collection or slayer level that opens each minion. Every row names its sources.

Only facts (numbers and names) are taken from the two wikis, no text. Pages missing in CACHE_FOLDER are downloaded:
- https://hypixelskyblock.minecraft.wiki (Module:Minion/Data and each minion's own page), the current one
- https://hypixel-skyblock.fandom.com (Module:Minion/Data), older
- Hypixel's public /v2/resources/skyblock/items and /collections
- NEU_CHECKOUT: https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, MIT: recipes and item lore

Rules: a drop needs the current wiki's data and its own minion page to agree, or the build stops. Where the other wiki says something
else and no dated patch explains it, the row is marked. A compacted form needs a recipe in NotEnoughUpdates-REPO made of
one material only, and that recipe's count wins; a form without one is left out and printed.
"""
import json
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "features/items/src/main/resources/data/items"
CURRENT, OLDER = "https://hypixelskyblock.minecraft.wiki", "https://hypixel-skyblock.fandom.com"
HYPIXEL = "https://api.hypixel.net/v2/resources/skyblock/"

# The older wiki is behind on these: the changes are dated in both wikis' page histories.
PATCHED = {
    ("Rabbit", "Rabbit's Foot"): "2025-07-08", ("Rabbit", "Rabbit Hide"): "2025-07-08",
    ("Cave Spider", "String"): "0.27.3", ("Spider", "Spider Eye"): "0.27.3",
}
# Away, which is most of a day, these make less than with somebody on the island (both numbers per two actions).
# Logs: both wikis, 3 in place of 4. Melon and pumpkin: harvested on every action at home (Minecraft wiki, last tested 2026-09-01).
AWAY = {name: 0.75 for name in ("Oak", "Spruce", "Birch", "Dark Oak", "Acacia", "Jungle")}
HOME = {"Melon": 2, "Pumpkin": 2}
# The wiki counts one on every action and does not say whether that holds away. The lower number stands here.
LOW = {"Sponge": 2}
# Not in the table: the Fishing Minion can no longer be crafted (0.28), the Inferno Minion has inferno_minion.tsv.
# What a compactor makes of the Sulphur from Corrupt Soil.
SOIL_FORMS = ["ENCHANTED_SULPHUR", "ENCHANTED_SULPHUR_CUBE"]
LEFT_OUT = {"Fishing", "Inferno"}
# An upgrade that turns the drop into something else before anything is compacted.
TOOLS = {"Iron": ("AUTO_SMELTER", "Iron Ore", "Iron Ingot"), "Gold": ("AUTO_SMELTER", "Gold Ore", "Gold Ingot"),
         "Gravel": ("FLINT_SHOVEL", "Gravel", "Flint")}
# Names the item list does not have, or has more than once.
IDS = {"Melon Slice": "MELON", "Cactus Green": "INK_SACK:2", "Red Sand": "SAND:1", "White Wool": "WOOL",
       "Snow Block": "SNOW_BLOCK",
       # Two items share the name; the one with a recipe and a Bazaar product of its own.
       "Enchanted Hay Bale": "ENCHANTED_HAY_BALE", "Enchanted Clay Block": "ENCHANTED_CLAY_BLOCK"}
FUELS = ["ENCHANTED_BREAD", "ENCHANTED_COAL", "ENCHANTED_CHARCOAL", "ENCHANTED_LAVA_BUCKET", "MAGMA_BUCKET", "PLASMA_BUCKET",
         "EVERBURNING_FLAME", "HAMSTER_WHEEL", "FOUL_FLESH", "CHEESE_FUEL", "CATALYST", "HYPER_CATALYST"]
# Speed in percent, from the item's own lore. Two of each fit except where the game allows one.
SPEED = ["MINION_EXPANDER", "FLYCATCHER_UPGRADE"]


def download(cache, name, url, *data):
    file = cache / name
    if not file.exists():
        args = ["curl", "-sS", "-f", "-L", "-m", "90", "-A", "minion-table", "-o", str(file), url]
        for part in data:
            args += ["--data-urlencode", part]
        subprocess.run(args, check=True)
    return json.loads(file.read_text(encoding="utf8"))


def pages(cache, name, wiki, titles):
    """Title to (revision, wikitext)."""
    found = {}
    for start in range(0, len(titles), 25):
        answer = download(cache, f"{name}{start}.json", wiki + "/api.php", "action=query", "prop=revisions",
                          "rvprop=content|ids", "rvslots=main", "format=json", "formatversion=2",
                          "titles=" + "|".join(titles[start:start + 25]))
        for page in answer["query"]["pages"]:
            if "revisions" in page:
                revision = page["revisions"][0]
                found[page["title"]] = (revision["revid"], revision["slots"]["main"]["content"])
    return found


def minions(module):
    """Name to the text of its table in Module:Minion/Data."""
    parts = re.split(r"\n\t\[?['\"]?([A-Z][\w' ]+?)['\"]?\]?\s*=\s*\{\n", module)
    return dict(zip(parts[1::2], parts[2::2]))


def number(text):
    """Also a product, 0.5*2."""
    total = 1.0
    for part in text.split("*"):
        total *= float(part)
    return total


def items(table):
    """Item to its average in one harvest, without what needs an upgrade."""
    block = re.search(r"\n\t+items\s*=\s*\{(.*?)\n\t+\},", table, re.S)
    found = {}
    for line in (block[1] if block else "").split("\n"):
        line = re.sub(r"--.*", "", line)
        entry = re.search(r"item = '((?:[^'\\]|\\.)*)', avg = ([\d.*]+)", line)
        if entry and "condition" not in line:
            found[entry[1].replace("\\", "")] = number(entry[2])
    return found


def compacted(table):
    """(from, to, count) of what a Super Compactor 3000 makes, after an Auto Smelter or Flint Shovel too."""
    found = []
    for block in re.findall(r"\n\t+(?:smelter_|flintshovel_|enchantedegg_)?sc3000 = \{\n(.*?)\n\t+\},(?=\n\t+[\w}])", table, re.S):
        for entry in re.finditer(r"item = '((?:[^'\\]|\\.)*)'[^\n]*from = \{ item = '((?:[^'\\]|\\.)*)', num = (\d+)", block):
            found.append((entry[2].replace("\\", ""), entry[1].replace("\\", ""), int(entry[3])))
    return found


def lore(neu, item):
    data = json.loads((neu / "items" / (item + ".json")).read_text(encoding="utf8"))
    return re.sub("§.", "", " ".join(data["lore"]))


def recipe(neu, item):
    """The one material of a crafting recipe and how many make one, or None."""
    file = neu / "items" / (item.replace(":", "-") + ".json")
    if not file.exists():
        return None
    data = json.loads(file.read_text(encoding="utf8"))
    for made in ([data["recipe"]] if data.get("recipe") else []) + data.get("recipes", []):
        if made.get("type", "crafting") != "crafting" or made.get("overrideOutputId", item.replace(":", "-")) != item.replace(":", "-"):
            continue
        parts = {}
        for slot in (row + column for row in "ABC" for column in "123"):
            name, _, count = made.get(slot, "").partition(":")
            if name:
                parts[name.replace("-", ":")] = parts.get(name.replace("-", ":"), 0) + int(count)
        if len(parts) == 1:
            (name, count), = parts.items()
            each = int(made.get("count", 1))
            if count % each == 0 and count > each:
                return name, count // each
    return None


def raw(neu, item, material):
    """How many of the material make one item, through blocks if need be."""
    total, seen = 1, set()
    while item not in seen:
        seen.add(item)
        step = recipe(neu, item)
        if step is None:
            return None
        item, total = step[0], total * step[1]
        if item == material:
            return total
    return None


def boost(text):
    """Speed in percent, multiplier and hours, 0 hours for ever."""
    speed = re.search(r"speed of your minion by (\d+)%", text)
    times = re.search(r"resources created by (\d+)x", text)
    hours = re.search(r"for (\d+) hours?!", text)
    if not (speed or times) or not (hours or "Unlimited Duration" in text or "Minion Upgrade" in text):
        raise ValueError("Unknown boost: " + text)
    return int(speed[1]) if speed else 0, int(times[1]) if times else 1, int(hours[1]) if hours else 0


def main(neu, cache):
    if not (neu / "LICENSE").read_text(encoding="utf8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    cache.mkdir(parents=True, exist_ok=True)
    commit = subprocess.run(["git", "-C", str(neu), "rev-parse", "--short=8", "HEAD"], check=True, capture_output=True,
                            text=True).stdout.strip()
    table = [line.split("\t") for line in (OUT / "minions.tsv").read_text(encoding="utf8").splitlines() if line[0] != "#"]
    names = {row[1].removesuffix(" Minion"): row[0] for row in table}
    own = pages(cache, "mc_minions_", CURRENT, [name + " Minion" for name in names])
    module = "Module:Minion/Data"
    current_revision, text = pages(cache, "mc_data_", CURRENT, [module, module + "/doc"])[module]
    older_revision, older_text = pages(cache, "fandom_data_", OLDER, [module])[module]
    current, older = minions(text), minions(older_text)
    ids = {}
    for item in download(cache, "hypixel_items.json", HYPIXEL + "items")["items"]:
        if not item["id"].startswith("BUILDER_"):  # decoration of the same name
            ids.setdefault(item["name"], []).append(item["id"])

    unknown = {}

    def find(name):
        if name in IDS:
            return IDS[name]
        found = ids.get(name, [])
        if len(found) != 1:
            unknown[name] = found
            return name
        return found[0]

    drops, forms, done = [], [], set()
    for name, minion in sorted(names.items(), key=lambda entry: entry[1]):
        if name in LEFT_OUT:
            continue
        page_revision, page = own[name + " Minion"]
        found, before = items(current[name]), items(older[name]) if name in older else None
        tool = TOOLS.get(name)
        stated = {item: float(amount) for item, amount in re.findall(r"Minion Average Harvest\|([^|}]+)\|([\d.]+)\}", page)}
        if tool:  # the page's average is of the smelted item
            stated = {tool[1]: found[tool[1]]}
        if stated.keys() != found.keys() or any(abs(stated[item] - found[item]) > 0.001 for item in found):
            raise ValueError(f"The wiki disagrees with itself on {name}: {found} and {stated}")
        for item, amount in found.items():
            source = f"MC {page_revision}, data {current_revision}"
            mark = ""
            if before is None:
                mark = "single"
            else:
                source += f"; Fandom data {older_revision}"
                if abs(before.get(item, 0) - amount) > 0.02 * amount:
                    source += f" says {before.get(item, 0):g}"
                    if (name, item) in PATCHED:
                        source += f", changed {PATCHED[name, item]}"
                    else:
                        mark = "differ"
            home = amount * HOME.get(name, 1)
            if name in LOW:
                mark, home = "low", amount * LOW[name]
            away = amount * AWAY.get(name, 1)
            drops.append(("drop", minion, find(item), f"{away:.5g}", f"{home:.5g}", mark, source))
        for start, end, count in compacted(current[name]):
            # Coal from smelted logs and the like: only what comes from this minion's own drops.
            if (start, end) in done:
                continue
            done.add((start, end))
            made, material = find(end), find(start)
            real = raw(neu, made, material)
            if real is None:  # The wiki names a smelted form in between; our minions make the raw one.
                step = recipe(neu, made)
                if step and step[0] in {find(item) for item in found}:
                    material, real = step
            if real is None:
                print(f"No recipe of one material: {end} from {start} ({name}), left out")
                continue
            source = f"NEU {commit}; MC data {current_revision}" + ("" if real == count else f" says {count}")
            forms.append(("form", made, material, real, source))
    if unknown:
        raise ValueError(f"No single id: {unknown}")
    for made in SOIL_FORMS:
        material, count = recipe(neu, made)
        forms.append(("form", made, material, count, f"NEU {commit}"))
    if len({row[1] for row in forms}) != len(forms) or len({row[2] for row in forms}) != len(forms):
        raise ValueError("A chain that splits")

    unlocks = []
    for section in download(cache, "hypixel_collections.json", HYPIXEL + "collections")["collections"].values():
        for collection in section["items"].values():
            for tier in collection["tiers"]:
                for reward in tier["unlocks"]:
                    name = reward.removesuffix(" Minion Recipes")
                    if name != reward and name in names:
                        unlocks.append(("collection", names[name], collection["name"], section["name"], tier["tier"],
                                        tier["amountRequired"], "Hypixel collections"))
    for minion in names.values():
        need = json.loads((neu / "items" / (minion + "_1.json")).read_text(encoding="utf8")).get("slayer_req")
        if need:
            boss, _, level = need.rpartition("_")
            boss = {"EMAN": "ENDERMAN"}.get(boss, boss)
            unlocks.append(("slayer", minion, boss.capitalize(), level, f"NEU {commit}"))
    known = {row[1] for row in unlocks}
    print("No unlock known:", sorted(minion for minion in names.values() if minion not in known))

    boosts = []
    for item in FUELS:
        speed, times, hours = boost(lore(neu, item))
        fighting = re.search(r"(\d+)% extra speed on Combat minions", lore(neu, item))
        boosts.append(("fuel", item, speed, speed + int(fighting[1]) if fighting else speed, times, hours, f"lore, NEU {commit}"))
    for item in SPEED:
        boosts.append(("speed", item, boost(lore(neu, item))[0], f"lore, NEU {commit}"))
    for minion, (tool, start, end) in TOOLS.items():
        boosts.append(("tool", names[minion], tool, find(start), find(end), f"MC data {current_revision}; lore, NEU {commit}"))
    egg = re.search(r"item = 'Egg', avg = ([\d.]+)[^\n]*condition = 'Enchanted Egg'", current["Chicken"])[1]
    boosts.append(("adds", names["Chicken"], "ENCHANTED_EGG", find("Egg"), egg, f"MC data {current_revision}; lore, NEU {commit}"))
    upgrades = pages(cache, "mc_upgrades_", CURRENT, ["Minion Upgrades/Table"])["Minion Upgrades/Table"]
    soil = re.search(r"\{\{Abbr\|Mob Minions\|([^}]*)\}\}", upgrades[1])[1].split(", ")
    for name in soil:
        if name not in LEFT_OUT:
            boosts.append(("soil", names[name], f"MC {upgrades[0]}"))

    lines = ["# From tools/recipes/build_minion_facts.py. Facts only from two wikis; recipes and lore from NotEnoughUpdates-REPO, MIT,",
             "# text in minions.LICENSE.txt. MC is the Minecraft Wiki, Fandom the older one, NEU the repository, numbers are revisions.",
             "# drop\tminion\titem\tin one harvest while away\twith somebody home\tmark\tsource",
             "#   differ: the wikis disagree and no dated patch explains it. single: one source. low: may be more",
             "# form\titem\tmade from\tthis many\tsource",
             "# collection\tminion\tname\tcategory\ttier\tamount\tsource",
             "# slayer\tminion\tboss\tlevel\tsource",
             "# fuel\titem\tspeed %\tspeed % of combat minions\tdrops times\thours, 0 for ever\tsource",
             "# speed\tupgrade\tspeed %\tsource",
             "# tool\tminion\tupgrade\tturns\tinto\tsource",
             "# adds\tminion\tupgrade\tbrings\tin a harvest while away\tsource",
             "# soil\tminion Corrupt Soil works in: +1 Sulphur and +1 Corrupted Fragment a harvest\tsource"]
    for rows in (drops, sorted(forms), sorted(unlocks), boosts):
        lines += ["\t".join(map(str, row)) for row in rows]
    (OUT / "minion_facts.tsv").write_text("\n".join(lines) + "\n", encoding="utf8", newline="\n")
    print(len(drops), "drops,", len(forms), "forms,", len(unlocks), "unlocks,", len(boosts), "boosts")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
