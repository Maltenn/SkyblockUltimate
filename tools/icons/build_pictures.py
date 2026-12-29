"""Builds core/src/main/resources/skyblockultimate/icons/pictures.tsv: pictures of things Hypixel's item list leaves out.

Sources, both MIT (notices in pictures.LICENSE.txt):
  https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO  items/, constants/attribute_shards.json
  https://github.com/SkyHanniStudios/SkyHanni-REPO           constants/Skulls.json (the bags of the SkyBlock Menu)

  python3 -I tools/icons/build_pictures.py <NEU folder> <SkyHanni folder> <Hypixel items.json>

items.json is https://api.hypixel.net/v2/resources/skyblock/items. Columns: id, vanilla item, skin hash, g = glint, model of
Hypixel's resource pack.
"""
import base64, json, pathlib, re, sys

neu, hannibal, hypixel = map(pathlib.Path, sys.argv[1:4])
listed = {i["id"] for i in json.loads(hypixel.read_text())["items"]}
out = {}
MENU = {"SB_MENU_ACCESSORY": "MENU_ACCESSORY_BAG", "SB_MENU_POTION": "MENU_POTION_BAG", "SB_MENU_QUIVER": "MENU_QUIVER",
        "SB_MENU_FISHING": "MENU_FISHING_BAG", "SB_MENU_SACK_OF_SACKS": "MENU_SACKS", "DUNGEONS_BLESSING": "DUNGEON_BLESSING",
        "EXPERIMENTATION_TABLE": "MENU_EXPERIMENTS", "TREVOR": "TREVOR", "MAGIC_JELLYBEAN": "MAGIC_JELLYBEAN"}
KEEP = re.compile(r"^(ESSENCE_|SKYBLOCK_(?!TABLE|CHAIR|BENCH|MENU|RANDOM)|DYE_|KUUDRA_.*KEY$|BLESSING;)|_RUNE;\d$|_(SC|MONSTER|BOSS|MINIBOSS|ANIMAL|CREATURE)$")
TROPHY = re.compile(r"^(.+)_(BRONZE|SILVER|GOLD|DIAMOND)$")


def skin(value):
    text = base64.b64decode(value + "=" * (-len(value) % 4)).decode("utf8", "ignore")
    found = re.search(r"texture/([0-9a-f]+)", text)
    return found[1] if found else ""


def picture(item):
    tag = item["nbttag"]
    value = re.search(r'Value:\\?"([A-Za-z0-9+/=]+)', tag)
    head = skin(value[1]) if value else ""
    model = re.search(r'ItemModel:\\?"([a-z0-9_:/.]+)', tag)
    model = model[1] if model else ""
    if head:
        return ["minecraft:player_head", head, "", ""]
    if model.startswith("minecraft:"):
        return [model, "", "g" if "ench:[" in tag else "", ""]
    if model.startswith("hypixel_skyblock:"):
        return ["minecraft:paper", "", "", model]
    return None


pets = {}
items = {}
for file in sorted((neu / "items").glob("*.json")):
    item = json.loads(file.read_text(encoding="utf8"))
    items[item["internalname"]] = item
for key, item in items.items():
    look = picture(item)
    if look is None or key in listed:
        continue
    pet = re.fullmatch(r"([A-Z_]+);(\d)", key)
    if pet and not key.endswith("_RUNE;" + pet[2]) and look[1] and not key.startswith(("BLESSING", "ATTRIBUTE_SHARD", "INFINITE")):
        if int(pet[2]) >= pets.get(pet[1], (-1, None))[0]:
            pets[pet[1]] = (int(pet[2]), look)
        continue
    trophy = TROPHY.match(key)
    if trophy and "item/fishing/trophy" in look[3]:
        look[0] = "minecraft:slime_ball" if "/frog/" in look[3] else "minecraft:tropical_fish"
        out[key] = look
    elif KEEP.search(key) and (look[1] or key.startswith("SKYBLOCK_")):
        out[re.sub(r"_RUNE;\d$", "_RUNE", key)] = look
for kind, (_, look) in pets.items():
    out["PET:" + kind] = look
for shard in json.loads((neu / "constants/attribute_shards.json").read_text())["attributes"]:
    item = items.get(shard["internalName"])
    look = picture(item) if item else None
    if look and shard["bazaarName"] not in listed:
        if look[0] == "minecraft:paper":
            look[0] = "minecraft:prismarine_shard"
        out[shard["bazaarName"]] = look
skulls = json.loads((hannibal / "constants/Skulls.json").read_text())
for key, ours in MENU.items():
    out[ours] = ["minecraft:player_head", skin(skulls[key]), "", ""]

target = pathlib.Path(__file__).resolve().parents[2] / "core/src/main/resources/skyblockultimate/icons/pictures.tsv"
lines = ["# Built by tools/icons/build_pictures.py; notices in pictures.LICENSE.txt"]
lines += ["\t".join([key, look[0].removeprefix("minecraft:"), *look[1:]]).rstrip() for key, look in sorted(out.items()) if key]
target.write_text("\n".join(lines) + "\n", encoding="utf8", newline="\n")
print(len(out), "pictures")
