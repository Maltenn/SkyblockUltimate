"""Builds features/foraging/src/main/resources/data/foraging/fusions.tsv: which shards fuse into what.

    python -X utf8 tools/foraging/build_fusions.py <NotEnoughUpdates-REPO clone with its history>

Everything comes from constants/attribute_shards.json of NotEnoughUpdates-REPO (MIT): kinds and families from NOW, the
recipes from BEFORE, the last commit that had them (#2181 took them out because nobody kept them up to date).
Since then the game changed some. CHANGED holds the new wording of those our own guide names
(docs/game/guides/hunting.md, with its sources), GONE the ones that are no longer true or that we cannot prove: they are
left out. Nothing comes from SkyShards or a wiki table: docs/research/fusion-list.md says why.
"""
import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "features/foraging/src/main/resources/data/foraging"
NOW = "5618efd7c43ba1bec4988001fbff7ecbcf25525e"
BEFORE = "d469b80517f7f22652fb9df4370dc7d08f2341fb"
RARITIES = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY"]
# Reptiles, amphibians and elementals cost 2 (hunting.md, Fusion). The other names are kinds of them.
TWO = {"Elemental", "Reptile", "Croco", "Lizard", "Scaled", "Serpent", "Turtle", "Amphibian", "Axolotl", "Eel"}
# No family in the data, but a snake: the price of one fusion is not known until the player's own menu tells it.
UNSURE = {"Water Snake", "Queen Snake"}
CHANGED = {
    "Leatherback": ("s:Shellwise", "c:Water&r:Rare+"), "Tortoise": ("s:Leatherback", "c:Water&r:Epic+"),
    "Megalith": ("s:Tortoise", "c:Water&r:Epic+"),
    "Lizard King": ("f:Lizard", "c:Water&r:Uncommon+"), "Leviathan": ("f:Lizard", "c:Water&r:Rare+"),
    "Python": ("s:Viper", "c:Combat&r:Uncommon+"), "King Cobra": ("s:Python", "c:Combat&r:Uncommon+"),
    "Basilisk": ("s:King Cobra", "c:Combat&r:Rare+"),
    "Alligator": ("s:Crocodile", "c:Combat&r:Rare+"), "Caiman": ("s:Alligator", "c:Combat&r:Rare+"),
    "Tiamat": ("s:Caiman", "c:Combat&r:Epic+"),
    "Iguana": ("s:Gecko", "c:Forest&r:Rare+"), "Komodo Dragon": ("s:Iguana", "c:Forest&r:Rare+"),
    "Wyvern": ("s:Komodo Dragon", "c:Forest&r:Epic+"),
    "Moray Eel": ("s:Eel", "c:Water&r:Rare+"), "Sea Serpent": ("s:Moray Eel", "c:Water&r:Rare+"),
    "Naga": ("s:Sea Serpent", "c:Water&r:Epic+"),
    "Hideonsack": ("f:Shulker&r:Rare+", "r:Epic+"),
    "Cavernshade": ("f:Cave Dweller&r:Rare+", "f:Cave Dweller&r:Epic+"),
}
GONE = {"Cropeetle", "Termite", "Fenlord", "Toad", "Fungloom", "Dragonfly", "Praying Mantis", "Lunar Moth", "Ladybug",
        "Firefly", "Sun Fish", "Tempest", "Etherdrake", "Wartybug"}


def shards(repo, commit):
    text = subprocess.run(["git", "-C", repo, "show", commit + ":constants/attribute_shards.json"],
                          check=True, capture_output=True).stdout
    return json.loads(text)["attributes"]


def rarity(values):
    lowest = min(RARITIES.index(value) for value in values)
    if len(values) > 1 and len(values) != len(RARITIES) - lowest:
        raise SystemExit(f"rarities with a gap: {values}")
    return "r:" + RARITIES[lowest].title() + ("+" if len(values) > 1 or lowest == 4 else "")


def term(part, names):
    kind, value = part["type"], part["value"]
    words = []
    if kind == "rarity":
        words.append(rarity(value))
    elif kind == "bazaarName":
        words.append("s:" + "/".join(names[one] for one in ([value] if isinstance(value, str) else value)))
    else:
        prefix = {"family": "f:", "alignment": "c:"}[kind]
        words += [prefix + one for one in ([value] if isinstance(value, str) else value)]
    if "rarity" in part:
        words.append(rarity(part["rarity"]))
    if set(part) - {"type", "value", "amount", "rarity"}:
        raise SystemExit(f"unknown condition: {part}")
    return "&".join(words)


def main():
    repo = sys.argv[1]
    now, before = shards(repo, NOW), shards(repo, BEFORE)
    old = {shard["displayName"]: shard for shard in before}
    names = {shard["bazaarName"]: shard["displayName"] for shard in before + now}
    ours = {}
    for line in (DATA / "shards.tsv").read_text(encoding="utf-8").splitlines():
        if line.startswith("S\t"):
            ours[line.split("\t")[1]] = line.split("\t")[2]
    lines = [
        "# tools/foraging/build_fusions.py, from NotEnoughUpdates-REPO (MIT), see fusions.LICENSE.txt.",
        "# K: shard, kind, families, how many one fusion takes (empty: not known).",
        "# F: result and its two inputs. s: a shard, / or, f: a family, c: a kind, r: a rarity, + or better, & and. Makes 2.",
    ]
    for shard in now:
        name = shard["displayName"]
        if ours.get(name) != shard["shardId"]:
            raise SystemExit(f"{name} is not {shard['shardId']} in shards.tsv")
        families = shard.get("family") or old.get(name, {}).get("family") or []
        need = "" if name in UNSURE else 1 if name == "Chameleon" else 2 if TWO & set(families) else 5
        lines.append("\t".join(("K", name, shard["alignment"], ",".join(sorted(families)), str(need))))
    recipes = {shard["displayName"]: [term(part, names) for part in shard["fusion"]["components"]]
               for shard in before if shard.get("fusion") and shard["displayName"] not in GONE} | CHANGED
    for name in sorted(recipes):
        if name not in ours or len(recipes[name]) != 2:
            raise SystemExit(f"cannot use {name}: {recipes[name]}")
        lines.append("\t".join(("F", name, *recipes[name])))
    (DATA / "fusions.tsv").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    notice = (DATA / "shards.LICENSE.txt").read_text(encoding="utf-8").split("MIT License", 1)[1]
    (DATA / "fusions.LICENSE.txt").write_text(
        "fusions.tsv comes from constants/attribute_shards.json of the NotEnoughUpdates item data repository\n"
        "(https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO),\n"
        f"commits {NOW} and\n{BEFORE}, under this licence:\n\nMIT License" + notice, encoding="utf-8", newline="\n")
    print(len(now), "shards,", len(recipes), "recipes")


if __name__ == "__main__":
    main()
