"""Builds features/foraging/src/main/resources/data/foraging/shards.tsv from files of this repository.

    python -X utf8 tools/foraging/build_shards.py

The shards and their attributes come from our own recording of the Attribute Menu, who drops them from
features/items/src/main/resources/data/items/sources.tsv (NotEnoughUpdates-REPO, MIT).
"""
import gzip
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RECORDING = ROOT / "testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"
SOURCES = ROOT / "features/items/src/main/resources/data/items/sources.tsv"
OUT = ROOT / "features/foraging/src/main/resources/data/foraging/shards.tsv"
# What sources.tsv was built from: tools/recipes/build_sources.py writes the same file from this commit.
COMMIT = "f03698a9757d2979880b0b93c5279be19dda1b64"
LETTERS = "CUREL"
TIER = re.compile(r" (?:I{1,3}|IV|V)$")
RANK = re.compile(r"^(?:Blessed|Empyrean|Exalted|Stalwart|Venerable) ")
# Old names of attributes no creature of that name leads to.
OTHER_NAMES = {"BIG_GAME_HUNTER": "Sphinx", "UNDEAD_ESSENCE": "Revenant", "HUMANOID_RULER_NEW": "Wetwing"}
# Two ids for one attribute: only the newer one is the shard of today.
RETIRED = {"HUMANOID_RULER"}
WATER = re.compile(r"Water|Fished from water|.* Lava")


def key(name):
    return re.sub(r"[^A-Z0-9_]", "", name.upper().replace(" ", "_").replace("-", "_"))


def shards():
    """Shard name to its code, such as L42, and its attribute."""
    found = {}
    with gzip.open(RECORDING, "rt", encoding="utf-8") as lines:
        for line in lines:
            for item in json.loads(line)["fact"].get("items") or []:
                for lore in item.get("lore", []):
                    source = re.fullmatch(r"Source: (.+) Shard \(([CUREL])(\d+)\)", lore["plain"])
                    if source:
                        attribute = re.sub(r" (?:VIII|VII|VI|IV|IX|III|II|I|V|X)$", "", item["name"]["plain"])
                        found[source[1]] = (source[2] + source[3], attribute)
    return found


def needs(text, place):
    if text.startswith("Tree Gifts are"):
        return ""
    words = [word.replace("Fishing Skill ", "Fishing ") for word in text.split(" | ") if word and word != place]
    words = [word for word in words if not WATER.fullmatch(word)]
    # A list of spots is too long for a line, and the first word is the skill.
    return ", ".join(words if len(words) < 3 else words[:1])


def drops():
    """One row for each creature and attribute: who, whether of a tier, place, needs, old attribute name, chance."""
    rows = []
    for line in SOURCES.read_text(encoding="utf-8").splitlines():
        fields = line.split("\t")
        if fields[0] != "M":
            continue
        for drop in re.finditer(r"ATTRIBUTE_SHARD_([A-Z_]+);1:1@([^,]*)", fields[5]):
            if drop[1] in RETIRED:
                continue
            who = re.sub(r" \(.*\)$", "", RANK.sub("", re.sub("^The ", "", fields[1])))
            place = "Any water" if fields[3] == "Fishing" else fields[3]
            rows.append((who, place, needs(fields[4], place), drop[1], "" if drop[2] == "100%" else drop[2]))
    return rows


def main():
    known = shards()
    by_attribute = {key(attribute): shard for shard, (_, attribute) in known.items()}
    names = {key(shard).replace("_", ""): shard for shard in known}
    rows = drops()
    owner = dict(OTHER_NAMES)
    for who, _, _, attribute, _ in rows:
        same = names.get(key(who).replace("_", ""))
        # A creature that is a shard drops its own: that settles attributes that were renamed.
        if same and attribute not in by_attribute:
            owner.setdefault(attribute, same)
    from_shard = {shard: {} for shard in known}
    for who, place, need, attribute, chance in rows:
        shard = names.get(key(who).replace("_", "")) or owner.get(attribute) or by_attribute.get(attribute)
        if not shard:
            print("no shard for", who, attribute)
            continue
        base = TIER.sub("", who)
        # The lowest tier stands for the higher ones.
        from_shard[shard].setdefault((base, place, need), (who + ("+" if base != who else ""), chance))
    lines = ["# tools/foraging/build_shards.py. S: shard, code, attribute, from our recording of 2026-12-14.",
             "# D: who drops the shard above, place, needs, chance: NotEnoughUpdates-REPO " + COMMIT
             + " (MIT), see shards.LICENSE.txt"]
    for shard in sorted(known, key=lambda name: (LETTERS.index(known[name][0][0]), int(known[name][0][1:]))):
        lines.append("\t".join(("S", shard, *known[shard])))
        for (_, place, need), (who, chance) in from_shard[shard].items():
            lines.append("\t".join(("D", who, place, need, chance)))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(known), "shards,", sum(bool(found) for found in from_shard.values()), "with a creature")
    OUT.with_name("shards.LICENSE.txt").write_text(
        (SOURCES.with_name("sources.LICENSE.txt")).read_text(encoding="utf-8")
        .replace("The mob drops, trades and NPC places in sources.tsv come", "The drops (lines D) in shards.tsv come")
        .replace("NotEnoughUpdates-REPO), under", "NotEnoughUpdates-REPO),\ncommit " + COMMIT + ", under"),
        encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
