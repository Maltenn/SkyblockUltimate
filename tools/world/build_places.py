"""Places for features/world from a SkyHanni-REPO checkout (MIT): Enigma Souls.

python tools/world/build_places.py <SkyHanni-REPO folder> <its commit>
"""
import json
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "features/world/src/main/resources/data/world"
REPO = "https://github.com/SkyHanniStudios/SkyHanni-REPO"
SOULS = "constants/EnigmaSouls.json"


def point(text):
    return tuple(round(float(n)) for n in text.split(":"))


def souls(source):
    for zone, places in source["areas"].items():
        for place in places:
            fields = (zone, place["name"], *map(str, point(place["position"])), "SKYHANNI_REPO", "")
            if any("," in field for field in fields):
                raise ValueError(f"A comma does not fit our format: {fields}")
            yield ",".join(fields)


def write(name, path, commit, comment, header, rows):
    lines = [f"SKYHANNI_REPO rows: SkyHanni-REPO, {REPO}, {path},",
             f"commit {commit}, MIT, Copyright (c) 2022 hannibal2 ({name}.LICENSE.txt).",
             "Built by tools/world/build_places.py. Not checked live by us.", *comment]
    (OUT / f"{name}.csv").write_text("\n".join([*(f"# {line}" for line in lines), header, *rows]) + "\n",
                                     encoding="utf-8", newline="\n")


def main(folder, commit):
    def read(path):
        return json.loads((Path(folder) / path).read_text(encoding="utf-8"))

    write("enigma_souls", SOULS, commit, [
        "Changed: our own format. Zones and names are kept as the Rift Guide has them: they join the two.",
        "Other sources: WIKI (written by hand) and RECORDED (our own). No coordinates: a name only."],
        "zone,name,x,y,z,source,note", souls(read(SOULS)))


if __name__ == "__main__":
    main(*sys.argv[1:3])
