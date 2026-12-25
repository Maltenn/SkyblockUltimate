"""Builds features/items/src/main/resources/data/items/enchants.tsv from a checkout of NotEnoughUpdates-REPO (MIT).

    python -I tools/recipes/build_enchants.py <NotEnoughUpdates-REPO folder> [commit, when the folder has no .git]

Every line comes from the text of the game's own enchanted books as that project recorded it: the highest
level, the enchantment table's range, the first level the Bazaar sells, what the book is applied to and what
it conflicts with. A book that does not say what it is applied to is left out.
"""
import collections
import json
import pathlib
import re
import subprocess
import sys

GROUPS = {
    "Armor": ["HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"],
    # Silk Touch and Efficiency only say "Tools"; the project's constants/enchants.json names these five.
    "Tools": ["PICKAXE", "DRILL", "GAUNTLET", "AXE", "SHOVEL"],
}
TYPES = {"Sword", "Longsword", "Gauntlet", "Bow", "Fishing Rod", "Farming Tool", "Axe", "Pickaxe", "Drill", "Helmet",
         "Chestplate", "Leggings", "Boots", "Necklace", "Cloak", "Belt", "Gloves", "Bracelet", "Shears", "Vacuum",
         "Wand", "Shovel"}
ROMAN = {"I": 1, "II": 2, "III": 3, "IV": 4, "V": 5, "VI": 6, "VII": 7, "VIII": 8, "IX": 9, "X": 10}
# Part of Looting since 0.27.3 (wiki, Looting). An old item may still carry one, so its top level stays,
# but no table and no shop has it, and so nobody is told to add it.
MERGED = {"luck", "chance"}
OUT = pathlib.Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/enchants.tsv"


def sections(lore):
    out, now = collections.defaultdict(list), None
    for line in lore:
        if line in ("Source:", "Sources:", "Applied To:", "Conflicts:"):
            now = "Sources:" if line == "Source:" else line
        elif not line:
            now = None
        elif now and line.startswith(" - "):
            out[now].append(line[3:])
    return out


def span(sources, where):
    """The first and last level a source gives, (0, 0) when it is not one."""
    for line in sources:
        match = re.fullmatch(re.escape(where) + r" \(([IVX]+)(?:-([IVX]+))?\)", line)
        if match:
            return ROMAN[match[1]], ROMAN[match[2] or match[1]]
    return 0, 0


def main():
    repo = pathlib.Path(sys.argv[1])
    commit = sys.argv[2] if len(sys.argv) > 2 else subprocess.run(
        ["git", "-C", str(repo), "log", "-1", "--format=%H"], check=True, capture_output=True, text=True).stdout.strip()
    books = collections.defaultdict(dict)
    for file in sorted((repo / "items").glob("*;*.json")):
        name = re.fullmatch(r"([A-Z_]+);(\d+)", file.stem)
        if not name or name[1].startswith("ATTRIBUTE_SHARD"):
            continue
        item = json.loads(file.read_text(encoding="utf-8"))
        if item.get("itemid") == "minecraft:enchanted_book":
            books[name[1].lower()][int(name[2])] = [re.sub("\u00a7.", "", line) for line in item["lore"]]
    read = {}
    for enchant, levels in sorted(books.items()):
        top = max(levels)
        found = sections(levels[top])
        types = []
        for word in found["Applied To:"]:
            for one in GROUPS.get(word, [word.upper()] if word in TYPES else []):
                if one not in types:
                    types.append(one)
        if not types:
            print("left out, no known item type:", enchant, found["Applied To:"])
            continue
        title = next(line for line in levels[top] if re.fullmatch(r"\S.* (?:[IVX]+|\d+)", line))
        sources = [] if enchant in MERGED else found["Sources:"]
        read[enchant] = (title.rsplit(" ", 1)[0], top, span(sources, "Enchantment Table")[1],
                         span(sources, "Bazaar")[0], types, found["Conflicts:"])
    ids = {row[0]: enchant for enchant, row in read.items()}
    lines = ["# From NotEnoughUpdates-REPO (MIT, enchants.LICENSE.txt), commit " + commit
             + ". Rebuild with tools/recipes/build_enchants.py.",
             "# id\tname\ttop level\ttable up to\tBazaar from\ttypes\tconflicts"]
    for enchant, (name, top, table, bazaar, types, conflicts) in read.items():
        lines.append("\t".join([enchant, name, str(top), str(table), str(bazaar), "|".join(types),
                                "|".join(ids[c] for c in conflicts if c in ids)]))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(read), "enchantments")


if __name__ == "__main__":
    main()
