"""Builds features/items/src/main/resources/data/items/menu_focus.tsv from a SkyHanni-REPO checkout (MIT).

    python -I tools/recipes/build_menu_focus.py <SkyHanni-REPO folder> <its commit>
"""
import json
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/items/src/main/resources/data/items/menu_focus.tsv"
# Names whose id is not the name in capitals, from Hypixel's item list (December 2026).
IDS = {
    "Conjuring": ["CONJURING_SWORD"],
    "Dreadlord Sword": ["CRYPT_DREADLORD_SWORD"],
    "Machine Gun Shortbow": ["MACHINE_GUN_BOW"],
    "Personal Deletor ": [f"PERSONAL_DELETOR_{size}" for size in (4000, 5000, 6000, 7000)],
    "Pickonimbus 2000": ["PICKONIMBUS"],
    "Soulstealer Bow": ["CRYPT_BOW"],
}
# Listed by the source, but on sale in the auction house: 25 of them on 2026-12-24 (api.hypixel.net/v2/skyblock/auctions).
AUCTIONED = {f"PERSONAL_DELETOR_{size}" for size in (4000, 5000, 6000, 7000)}
LISTS = (("storage", "hide_in_storage"), ("trade", "hide_player_trade"), ("auction", "not_auctionable"))
PIECES = ("Helmet", "Chestplate", "Leggings", "Boots")


def ids(name):
    if name in IDS:
        return IDS[name]
    text = name.replace("Arachne's", "Arachne")
    # Drops apostrophes and the trademark sign, also where the source has it in a broken encoding.
    text = re.sub(r"[^A-Za-z0-9 ]", "", text)
    return [text.strip().upper().replace(" ", "_")]


def main():
    repo, commit = Path(sys.argv[1]), sys.argv[2]
    licence = (repo / "LICENSE").read_text(encoding="utf-8")
    if not licence.startswith("MIT License\n\nCopyright (c) 2022 hannibal2"):
        raise ValueError("Review data license")
    source = json.loads((repo / "constants/HideNotClickableItems.json").read_text(encoding="utf-8"))
    lines = [
        "# Items a menu refuses (storage, trade, auction), and items the salvage menu takes (salvage).",
        "# From tools/recipes/build_menu_focus.py: SkyHanni-REPO, https://github.com/SkyHanniStudios/SkyHanni-REPO,",
        f"# constants/HideNotClickableItems.json, commit {commit},",
        "# MIT, Copyright (c) 2022 hannibal2, text in menu_focus.LICENSE.txt.",
        "# Changed: SkyBlock ids in place of display names, four pieces for each armor name, hide_npc_sell left out,",
        "# and no Personal Deletors for auctions, where they are on sale (2026-12-24).",
        "# Not checked in the game by us, and items are missing.",
        "# menu\tid"]
    for menu, key in LISTS:
        names = [name for match in source[key].values() for name in match]
        lines += [f"{menu}\t{item}" for item in sorted({i for name in names for i in ids(name)})
                  if menu != "auction" or item not in AUCTIONED]
    salvage = source["salvage"]
    names = salvage["items"] + [f"{armor} {piece}" for armor in salvage["armor"] for piece in PIECES]
    lines += [f"salvage\t{item}" for item in sorted({i for name in names for i in ids(name)})]
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    OUT.with_name("menu_focus.LICENSE.txt").write_text(licence, encoding="utf-8", newline="\n")
    print(len(lines) - 8, "rows")


if __name__ == "__main__":
    main()
