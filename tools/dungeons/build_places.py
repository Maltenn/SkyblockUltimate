"""Builds features/dungeons/src/main/resources/data/dungeons/goldor_tasks.csv.

    python tools/dungeons/build_places.py <Skyblocker folder> <its commit>

The source is Skyblocker's own list (LGPL-3.0-or-later), beside its room files and not one of them: those under
dungeons/catacombs come from a GPL project and are never read here.
"""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/dungeons/src/main/resources/data/dungeons/goldor_tasks.csv"
SOURCE = "src/main/resources/assets/skyblocker/dungeons/goldorwaypoints.json"


def main():
    folder, commit = Path(sys.argv[1]), sys.argv[2]
    lines = ["# Terminals, levers and devices of the Goldor phase (F7 and M7), from tools/dungeons/build_places.py:",
             f"# https://github.com/SkyblockerMod/Skyblocker, commit {commit},",
             f"#   {SOURCE}",
             "#   Copyright the Skyblocker contributors, LGPL-3.0-or-later, notice in goldor_tasks.LICENSE.txt",
             "# Changed: one row each, sections count from 1. Not checked in the game by us yet.",
             "section,kind,number,x,y,z"]
    for task in json.loads((folder / SOURCE).read_text(encoding="utf-8")):
        number = task["name"].partition("#")[2]
        lines.append(",".join(map(str, (task["phase"] + 1, task["kind"], number, *task["pos"]))))
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    print(len(lines) - 6)


if __name__ == "__main__":
    main()
