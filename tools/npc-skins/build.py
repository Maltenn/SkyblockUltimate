#!/usr/bin/env python3
"""Builds the NPC skin table: NPC name -> the id of its skin on textures.minecraft.net.

Facts only, no images. Names and skin ids: the NPC entries of NotEnoughUpdates-REPO (MIT, copyright 2020 Moulberry),
https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO. LOOKS below adds names it lacks.

Until 2026-12-31 the names came from the NPC lists of the Minecraft Wiki (CC BY-NC-SA). They no longer do: of 579 rows 528
are NEU's own, and what is left of the lists are the 18 single facts in LOOKS that say so.

Every skin is requested once from Mojang's host (and cached): an id that does not resolve, or whose picture has no body, is
left out. The picture also tells slim arms from wide ones, since most source entries no longer carry the model. A skin the
table already has was checked before, so without that host only new skins are left out, and named.

    python tools/npc-skins/build.py <NotEnoughUpdates-REPO folder> <its commit> [--skins sources/npc-skins/skins]

Needs Pillow for new skins. Writes core/src/main/resources/skyblockultimate/npc-skins.json.
"""
import argparse
import base64
import json
import pathlib
import re
import time
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "core/src/main/resources/skyblockultimate/npc-skins.json"
AGENT = "npc-skin-index/1.0"
# Things the source lists as NPCs that are not a person to draw a bust of.
NOT_PEOPLE = {"Golden Dragon Egg", "Fossil Excavator", "Pig Shop", "Sun Gecko Essence Shop", "Forge Foreman Shop"}
# Compared by eye with the Minecraft Wiki's pictures on 2026-12-19: Hypixel has given these NPCs a new look
# since the data repository recorded theirs. No skin is better than the wrong one; the mod learns
# the right one when it meets them.
OUTDATED = {"Aranya", "Banker Pockets", "Byegone Elder", "Crafter Carrie", "Cultist Steeyul", "Diamond Miner",
            "Einary", "Elder Paige", "Emerald Miner", "Golemsmith Gertrude", "Karl", "Lapis Miner", "Redstone Miner",
            "Salesman", "Shifted", "Voidfisher Victor"}
# Names the source lacks, with the entry whose skin they wear.
LOOKS = {
    # The same person: the source leaves out the title, or has them once for each job.
    **{f"{title} {name}": name for title, name in [
        ("Blacksmith", "Andrew"), ("Butcher", "Leo"), ("Captain", "Baha"), ("Cartographer", "Jamie"), ("Cleric", "Vex"),
        ("Farmer", "Jack"), ("Fisherman", "Felix"), ("Fletcher", "Ryu"), ("Leatherworker", "Liam"), ("Librarian", "Lynn"),
        ("Old Man", "Duke"), ("Shepherd", "Stella"), ("Toolsmith", "Tom")]},
    **{name: f"Election Worker {name}" for name in
       ("Creed", "Dust", "Frankie", "Harriette", "Soma", "Stain", "Violetta")},
    # Vanilla villagers and witches wear no player skin: Hypixel's own villager (Jerry) and witch (Alchemist) stand in.
    **dict.fromkeys(("Apprentice", "Campfire Adept", "Campfire Initiate", "Candidate Jerry", "Noway", "Rusty", "Smithmonger",
                     "Soul Campfire Adept", "Soul Campfire Initiate", "Windmill Operator"), "Jerry"),
    **dict.fromkeys(("Agnes", "Alcina", "Coral"), "Alchemist"),
    # Look alike: single facts, seen on pictures of the Minecraft Wiki on 2026-12-19. Drop a line once the source has the name.
    **dict.fromkeys(("Daan", "Dirk", "Helena", "Mees"), "Maaike"),
    **dict.fromkeys(("Lost Wizard", "Scholar Alluin"), "Drakuu"),
    "Azax": "Alchemage", "Counsellor": "Krevius", "Deng": "Pomtair", "Eludore": "Mage Emissary", "Forast": "Porc",
    "Keith": "Fragilis", "Nuvian": "Odexar", "Rescue Recruiter": "Marthos", "Roosterzilla": "Gulliver",
    "Station Master": "Bednom", "Ticket Master": "Bulvar", "Uvia": "Lys",
}
SPELLED = {"HYPIXEL DISCORD": "Hypixel Discord"}


def texture_of(nbt):
    value = re.search(r'Value:"([A-Za-z0-9+/=]{60,})"', nbt)
    if not value:
        return None
    text = base64.b64decode(value[1] + "==").decode("utf8", "ignore")
    found = re.search(r"/texture/([0-9a-f]{50,64})", text)
    return found[1] if found else None


def neu_skins(items):
    """(name, in the Rift) -> texture id, from the NPC and mayor entries."""
    skins = {}
    for file in sorted(items.glob("*.json")):
        if not file.stem.endswith(("_NPC", "_MAYOR_MONSTER")):
            continue
        entry = json.loads(file.read_text(encoding="utf8"))
        texture = texture_of(entry.get("nbttag", ""))
        raw = re.sub("\u00a7.", "", entry["displayname"]).strip()
        name = re.sub(r"\s*\((Rift )?NPC\)$|\s*\([^)]*Mayor\)$", "", raw).strip()
        name = SPELLED.get(name, name)
        if texture and name not in NOT_PEOPLE | OUTDATED:
            skins.setdefault((name, file.stem.endswith("_RIFT_NPC")), texture)
    return skins


class Skins:
    """The skin pictures, cached: only to check them, never committed."""

    def __init__(self, folder, table):
        self.folder = folder
        self.known = {row.split(":")[0]: "slim" if row.endswith(":slim") else "wide" for row in table.values()}
        folder.mkdir(parents=True, exist_ok=True)

    def model(self, texture):
        """"slim" or "wide", or None when there is no such skin or it has no body."""
        if texture in self.known:
            return self.known[texture]
        file = self.folder / f"{texture}.png"
        if not file.exists():
            request = urllib.request.Request(f"https://textures.minecraft.net/texture/{texture}",
                                             headers={"User-Agent": AGENT})
            try:
                with urllib.request.urlopen(request, timeout=20) as answer:
                    file.write_bytes(answer.read())
            except OSError as error:
                print(f"left out {texture}: {error}")
                return None
            time.sleep(0.15)
        from PIL import Image
        picture = Image.open(file).convert("RGBA")
        if picture.width != 64 or picture.height not in (32, 64):
            return None
        alpha = picture.getchannel("A")
        if len(set(picture.crop((20, 20, 28, 32)).getdata())) < 2:
            return None  # a head only: the body is blank
        slim = picture.height == 64 and alpha.crop((54, 20, 56, 32)).getextrema()[1] == 0
        return "slim" if slim else "wide"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("repo", type=pathlib.Path)
    parser.add_argument("commit")
    parser.add_argument("--skins", type=pathlib.Path, default=ROOT / "sources/npc-skins/skins")
    args = parser.parse_args()
    if not (args.repo / "LICENSE").read_text(encoding="utf8").startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise SystemExit("Review data license")
    neu = neu_skins(args.repo / "items")
    skins = Skins(args.skins, json.loads(OUT.read_text(encoding="utf8"))["npcs"])
    rows = {name + ("@rift" if rift and (name, False) in neu else ""): texture
            for (name, rift), texture in neu.items()}
    for name, like in LOOKS.items():
        if name in rows:
            raise SystemExit(f"The source has {name} by now")
        rows[name] = neu.get((like, False)) or neu[like, True]
    table = {}
    for name, texture in rows.items():
        model = skins.model(texture)
        if model is None:
            print("no usable skin:", name)
        else:
            table[name] = texture + (":slim" if model == "slim" else "")

    lines = ",\n".join(f"    {json.dumps(k, ensure_ascii=False)}: {json.dumps(v)}"
                       for k, v in sorted(table.items(), key=lambda e: e[0].casefold()))
    OUT.write_text('{\n  "version": 1,\n  "source": "Names and skin ids: NotEnoughUpdates-REPO (MIT, see '
                   f'npc-skins.LICENSE.txt), commit {args.commit}. Built by tools/npc-skins/build.py, with {len(LOOKS)} names of our own.",\n'
                   '  "npcs": {\n' + lines + "\n  }\n}\n", encoding="utf8", newline="\n")
    print(f"{len(table)} rows, {sum(v.endswith(':slim') for v in table.values())} slim, {len(set(table.values()))} skins")


if __name__ == "__main__":
    main()
