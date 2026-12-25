"""Bundle locations from a pinned local NotEnoughUpdates-REPO checkout."""
import json
from pathlib import Path
import re
import subprocess
import sys

PATH = "constants/fairy_souls.json"
OUTPUT = Path(__file__).resolve().parents[2] / "features/world/src/main/resources/data/world/fairy_souls.json"
MODES = set("""hub farming_1 foraging_1 foraging_2 foraging_3 mining_1 mining_2 mining_3
combat_1 combat_3 crimson_isle winter dungeon_hub rift crystal_hollows fishing_1
safari lotus_atoll""".split())


# Where our guide (docs/game/guides/fairy-souls.md) is newer than the source: a place to move, or None to add one.
# When the source takes one over, the build stops: check the place and drop the row here.
OURS = {
    # The wiki moved it on 2026-12-18; SkyHanni-REPO's graph has a fairy_soul node one block from there too.
    "foraging_1": [((-479, 107, -60), (-475, 100, -65))],
    # Fairylosophy Tower, there after [YEET FAIRY]. Wiki list of the Rift Dimension, revision 685895.
    "rift": [(None, (253, 123, 90))],
}


def corrected(mode, points, ours):
    points = list(points)
    for old, new in ours.get(mode, []):
        near = [p for p in points if p != old and max(abs(a - b) for a, b in zip(p, new)) <= 8]
        if near or (old is not None and old not in points):
            raise ValueError(f"Review our {new} in {mode}, the source changed: {near}")
        if old is not None:
            points.remove(old)
        points.append(new)
    return sorted(points)


def coordinate(value):
    if not isinstance(value, str) or not re.fullmatch(r"-?[0-9]+(?:,-?[0-9]+){2}", value):
        raise ValueError(f"Bad coordinate: {value!r}")
    x, y, z = map(int, value.split(","))
    if max(abs(x), abs(z)) > 10000 or not -64 <= y <= 319:
        raise ValueError(f"Out of bounds: {value}")
    return x, y, z


def build(root, revision, ours=OURS):
    notice = (root / "LICENSE").read_text(encoding="utf8")
    if not notice.startswith("MIT License\n\nCopyright (c) 2020 Moulberry"):
        raise ValueError("Review data license")
    raw = json.loads((root / PATH).read_text(encoding="utf8"))
    if not isinstance(raw, dict) or type(raw.get("Max Souls")) is not int:
        raise ValueError("Expected Max Souls")
    maximum = raw.pop("Max Souls")
    if isinstance(raw.get("//"), str):
        del raw["//"]  # A comment, not an island.
    if not raw or maximum <= 0 or raw.keys() - MODES:
        raise ValueError(f"Review island keys and maximum: {raw.keys() - MODES}")
    islands = {}
    for mode, rows in sorted(raw.items()):
        if not isinstance(rows, list):
            raise ValueError(f"Expected a list for {mode}")
        points = sorted(map(coordinate, rows))
        if len(set(points)) != len(points):
            raise ValueError(f"Duplicate position in {mode}")
        islands[mode] = points
    islands = {mode: [list(point) for point in corrected(mode, islands.get(mode, []), ours)]
               for mode in sorted(islands.keys() | ours.keys())}
    credit = (f"Source: NotEnoughUpdates-REPO, https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO, {PATH}, "
              f"commit {revision}, MIT License, {notice.splitlines()[2]} (fairy_souls.LICENSE.txt). "
              "Changed: positions sorted and written as numbers, the remark left out"
              + ("; the last soul of The Park and the one in the Rift placed by our own guide." if ours else "."))
    return dict(notice=credit, revision=revision, max=maximum, islands=islands)


def write(data, notice, output):
    """One line per island, so a later revision shows what moved. The licence text lies beside it."""
    head = [f'  "{key}": {json.dumps(data[key])}' for key in ("notice", "revision", "max")]
    rows = [f'    "{mode}": {json.dumps(points, separators=(",", ":"))}' for mode, points in data["islands"].items()]
    text = "{\n" + ",\n".join(head) + ',\n  "islands": {\n' + ",\n".join(rows) + "\n  }\n}\n"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(text, encoding="utf8", newline="\n")
    output.with_suffix(".LICENSE.txt").write_text(notice, encoding="utf8", newline="\n")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: build_fairy_souls.py NEU_CHECKOUT")
    checkout = Path(sys.argv[1]).resolve()
    commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=checkout, text=True).strip()
    if subprocess.check_output(["git", "status", "--porcelain", "--", PATH, "LICENSE"], cwd=checkout, text=True):
        sys.exit(f"{PATH} or LICENSE differs from commit {commit}")
    data = build(checkout, commit)
    write(data, (checkout / "LICENSE").read_text(encoding="utf8"), OUTPUT)
    print(commit, sum(map(len, data["islands"].values())), "locations, max", data["max"],
          "(check against the patch 0.28 total of 295)")
