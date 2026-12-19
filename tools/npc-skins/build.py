#!/usr/bin/env python3
"""Builds the NPC skin table: NPC name -> the id of its skin on textures.minecraft.net.

Facts only, no images. Two sources, both read from local, git-ignored copies in sources/:

- The list of NPC names: the Hypixel SkyBlock Wiki's "List of NPCs" pages
  (https://hypixelskyblock.minecraft.wiki/w/NPCs, CC BY-NC-SA), saved as HTML in
  sources/npc-skins/pages/<Area>.html. Only the names, areas and which NPCs share a picture are
  read. Please do not crawl the wiki: save the ~22 list pages by hand or a few seconds apart. Its
  File: pages and api.php are closed to automated clients (robots.txt), so they are not used.
- The skin ids: the NotEnoughUpdates item data repository (MIT, copyright 2020 Moulberry),
  https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, cloned to sources/neu-repo.

Every skin is requested once from Mojang's host (and cached in sources/npc-skins/skins): an id
that does not resolve, or whose picture has no body, is left out. The picture also tells slim arms
from wide ones, since most source entries no longer carry the model.

    python tools/npc-skins/build.py [--sources G:/SkyblockUltimate/sources]

Needs Pillow. Writes core/src/main/resources/skyblockultimate/npc-skins.json.
"""
import argparse
import base64
import collections
import html
import json
import pathlib
import re
import time
import urllib.parse
import urllib.request

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "core/src/main/resources/skyblockultimate/npc-skins.json"
AGENT = "npc-skin-index/1.0"
# Things the source lists as NPCs that are not a person to draw a bust of.
NOT_PEOPLE = {"Golden Dragon Egg", "Fossil Excavator", "Pig Shop", "Sun Gecko Essence Shop", "Forge Foreman Shop"}
# Checked by eye against the wiki's pictures on 2026-12-19: Hypixel has given these NPCs a new look
# since the data repository recorded theirs. No skin is better than the wrong one; the mod learns
# the right one when it meets them.
OUTDATED = {"Aranya", "Banker Pockets", "Byegone Elder", "Crafter Carrie", "Cultist Steeyul", "Diamond Miner",
            "Einary", "Elder Paige", "Emerald Miner", "Golemsmith Gertrude", "Karl", "Lapis Miner", "Redstone Miner",
            "Salesman", "Shifted", "Voidfisher Victor"}
# NPCs that are vanilla villagers and witches wear no player skin. Hypixel's own villager and
# witch skins (Jerry's and the Alchemist's entries) stand in for them.
MOB_LOOKS = {"Villager": "Jerry", "Witch": "Alchemist"}
# A few names in our sources that differ from the name Hypixel uses in chat.
ALSO = {"Captain Baha": "Baha"}


def wiki_names(pages):
    """Every NPC on the list pages: name -> (areas, picture file)."""
    names = {}
    for page in sorted(pages.glob("*.html")):
        text = page.read_text(encoding="utf8")
        total = re.search(r"There are <span[^>]*>(\d+)", text)
        if not total:
            continue
        area = urllib.parse.unquote(page.stem).replace("_", " ")
        rows = re.findall(r'<tr>\s*<td class="ct"[^>]*>(.*?)</td>\s*<td class="ct"[^>]*>(.*?)</td>',
                          text[text.index('<table class="wikitable sortable"'):], re.S)
        if len(rows) != int(total[1]):
            raise SystemExit(f"{area}: read {len(rows)} rows, the page says {total[1]}")
        for picture, cell in rows:
            name = " ".join(html.unescape(re.sub(r"<[^>]+>", "", cell)).split())
            src = re.search(r'src="([^"?]+)', picture)
            file = urllib.parse.unquote(src[1].rsplit("/", 1)[1]) if src else ""
            areas, _ = names.setdefault(name, ([], re.sub(r"^\d+px-", "", file)))
            if area not in areas:
                areas.append(area)
    return names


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
        if texture and name not in NOT_PEOPLE | OUTDATED:
            skins.setdefault((name, file.stem.endswith("_RIFT_NPC")), texture)
    return skins


class Skins:
    """The skin pictures, cached: only to check them, never committed."""

    def __init__(self, folder):
        self.folder = folder
        folder.mkdir(parents=True, exist_ok=True)

    def model(self, texture):
        """"slim" or "wide", or None when there is no such skin or it has no body."""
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
        picture = Image.open(file).convert("RGBA")
        if picture.width != 64 or picture.height not in (32, 64):
            return None
        alpha = picture.getchannel("A")
        if len(set(picture.crop((20, 20, 28, 32)).getdata())) < 2:
            return None  # a head only: the body is blank
        slim = picture.height == 64 and alpha.crop((54, 20, 56, 32)).getextrema()[1] == 0
        return "slim" if slim else "wide"


def plain(name):
    """The name as the chat says it: without the wiki's "(Rift)" or "(NPC)"."""
    return re.sub(r"\s*\([^)]*\)$", "", name).strip()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--sources", type=pathlib.Path, default=ROOT / "sources")
    sources = parser.parse_args().sources
    wiki = wiki_names(sources / "npc-skins/pages")
    neu = neu_skins(sources / "neu-repo/items")
    skins = Skins(sources / "npc-skins/skins")
    folded = {(name.casefold(), rift): texture for (name, rift), texture in neu.items()}

    def known(name, rift):
        first = folded.get((name.casefold(), rift))
        return first or folded.get((name.casefold(), not rift))

    covered, missing = {}, {}
    for name, (areas, picture) in wiki.items():
        rift = areas == ["Rift"]
        # "X (Rift)" must not borrow the Hub NPC's look; every other name may match either way.
        short = plain(name)
        texture = folded.get((short.casefold(), True)) if "(Rift)" in name else \
            known(name, rift) or known(short, rift) or known(ALSO.get(name, name), rift)
        (covered if texture else missing)[name] = texture
    # NPCs the wiki shows with the same picture wear the same skin ("Deng" is drawn as "Pomtair").
    looks = collections.defaultdict(set)
    for name, texture in covered.items():
        looks[wiki[name][1]].add(texture)
    shared = {}
    for name in list(missing):
        textures = looks.get(wiki[name][1], set())
        if len(textures) == 1:
            shared[name] = covered[name] = next(iter(textures))
            del missing[name]

    mobs = []
    for name, (_, picture) in wiki.items():
        mob = re.match(r"[A-Za-z]+", picture)
        if mob and mob[0] in MOB_LOOKS and re.fullmatch(r"[A-Za-z]+([ _(].*)?\.png", picture):
            mobs.append(name)
            shared.pop(name, None)
            missing.pop(name, None)
            covered[name] = folded[(MOB_LOOKS[mob[0]].casefold(), False)]

    table = {}

    def put(name, rift, texture):
        model = skins.model(texture)
        if model is None:
            return False
        table.setdefault(name + ("@rift" if rift else ""), texture + (":slim" if model == "slim" else ""))
        return True

    plains = collections.Counter(plain(name) for name in wiki)
    for name, texture in list(covered.items()):
        # The Rift's own version of somebody who also lives elsewhere is kept apart.
        rift = wiki[name][0] == ["Rift"] and ((plain(name), False) in neu or plains[plain(name)] > 1)
        if "(" in name and plains[plain(name)] > 1 and not rift:
            # "Wizard (Catacombs)": the chat only says "Wizard", which is the Hub's.
            del covered[name]
            missing[name] = None
        elif not put(plain(name), rift, texture):
            del covered[name]
            missing[name] = None
    extra = 0
    for (name, rift), texture in neu.items():
        if name.casefold() not in {key.removesuffix("@rift").casefold() for key in table}:
            extra += put(name, False, texture)

    lines = ",\n".join(f"    {json.dumps(k, ensure_ascii=False)}: {json.dumps(v)}"
                       for k, v in sorted(table.items(), key=lambda e: e[0].casefold()))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text('{\n  "version": 1,\n  "source": "Skin ids: NotEnoughUpdates-REPO (MIT, see '
                   'npc-skins.LICENSE.txt). Names: Hypixel SkyBlock Wiki. Built by tools/npc-skins/build.py.",\n'
                   '  "npcs": {\n' + lines + "\n  }\n}\n", encoding="utf8", newline="\n")
    print(f"wiki names {len(wiki)}, covered {len(covered)} (of them {len(shared)} by a shared picture, "
          f"{len(mobs)} villagers and witches), "
          f"missing {len(missing)}; {extra} more from the data repository; {len(table)} rows, "
          f"{sum(v.endswith(':slim') for v in table.values())} slim, {len(set(table.values()))} skins")
    by_picture = collections.defaultdict(list)
    for name in missing:
        by_picture[wiki[name][1]].append(name)
    (sources / "npc-skins/missing.json").write_text(json.dumps(by_picture, indent=1, ensure_ascii=False), "utf8")
    (sources / "npc-skins/shared.json").write_text(json.dumps(shared, indent=1, ensure_ascii=False), "utf8")


if __name__ == "__main__":
    main()
