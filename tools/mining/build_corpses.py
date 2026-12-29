"""Builds corpse_places.csv, the places where a Frozen Corpse can lie in each mineshaft layout.

    python tools/mining/build_corpses.py <SkyHanni-REPO fork> <meowdding-repo>

The first is github.com/GrowlingGrizzly/SkyHanni-REPO (the open pull request 759 of SkyHanni-REPO, MIT), the second
github.com/meowdding/meowdding-repo (MIT). When one is updated, change its commit below. A row is the block the corpse
is seen in, one above the block its armor stand stands in. The second list names the lower block, so it moves up by one.
"""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/mining/src/main/resources/data/mining"
SKYHANNI = ("https://github.com/GrowlingGrizzly/SkyHanni-REPO", "e2c8edb93240b0852d9b42e614f3c80a5476916c",
            "constants/FrozenCorpses.json", "2022 hannibal2")
MEOWDDING = ("https://github.com/meowdding/meowdding-repo", "8ad1621423533d357281ca023bde036f803f12c6",
             "repo/mining/mineshaft_corpses/mineshaft_corpses.json", "2026 meowdding")
VARIANTS = {"ONE": "1", "TWO": "2", "CRYSTAL": "C"}
SAME = 2


def main():
    skyhanni, meowdding = Path(sys.argv[1]), Path(sys.argv[2])
    rows = {code: [tuple(map(int, spot.split(":"))) for spot in spots] for code, spots in
            json.loads((skyhanni / SKYHANNI[2]).read_text(encoding="utf-8"))["locations"].items()}
    added = 0
    for kind, variants in json.loads((meowdding / MEOWDDING[2]).read_text(encoding="utf-8")).items():
        for variant, spots in variants.items():
            known = rows.setdefault(f"{kind}_{VARIANTS[variant]}", [])
            for spot in spots:
                if spot.startswith("@"):  # one shared list for every crystal layout, which the first source has too
                    continue
                x, y, z = map(int, spot.split(","))
                if all(max(abs(x - a), abs(y + 1 - b), abs(z - c)) > SAME for a, b, c in known):
                    known.append((x, y + 1, z))
                    added += 1
    lines = ["# Blocks a Frozen Corpse can be seen in, per mineshaft layout, from tools/mining/build_corpses.py. Sources:"]
    for url, commit, path, owner in (SKYHANNI, MEOWDDING):
        lines += [f"# {url}, commit {commit},", f"#   {path}, MIT, Copyright (c) {owner}, text in corpse_places.LICENSE.txt"]
    lines.append("layout,x,y,z")
    for code in sorted(rows):
        lines += [f"{code},{x},{y},{z}" for x, y, z in rows[code]]
    (OUT / "corpse_places.csv").write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    mit = (skyhanni / "LICENSE").read_text(encoding="utf-8")
    mit = mit[mit.index("Permission is hereby"):].strip()
    text = "The places in corpse_places.csv come from these two projects, both under the MIT licence:\n"
    for url, commit, path, owner in (SKYHANNI, MEOWDDING):
        text += f"\n{url}, commit {commit}\nCopyright (c) {owner}\n"
    (OUT / "corpse_places.LICENSE.txt").write_text(text + "\nMIT License\n\n" + mit + "\n", encoding="utf-8", newline="\n")
    print(sum(map(len, rows.values())), "places in", len([c for c in rows if rows[c]]), "layouts,", added, "from the second list only")


if __name__ == "__main__":
    main()
