#!/usr/bin/env python3
"""Checks overlaps.tsv against the public sources of the mods it names (docs/other-mods.md).

    python -I tools/overlap/check.py --skyhanni <clone> --skyblocker <clone> --sbo <clone> [--missing]

Says which of their switches are gone or renamed, and which of our features do not exist. --missing also lists
their switches no row names yet, to look through after a release. Reads their settings classes for the names
only; nothing of theirs is copied. A mod without a clone is skipped.
"""
import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TABLE = ROOT / "core/src/main/resources/skyblockultimate/overlaps.tsv"


def text(path):
    source = re.sub(r"/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)
    return [line.strip() for line in source.splitlines() if not line.strip().startswith("//")]


def classes(files, opening, member):
    """Class name to its members, each (key, type); follows braces to know the class a line stands in."""
    found, waiting = {}, ""
    for path in files:
        stack, depth = [], 0
        for line in text(path):
            start = re.match(opening, line)
            if start:
                stack.append((start[1], depth))
                found.setdefault(start[1], [])
            if stack:
                entry = member(line, waiting)
                if entry:
                    found[stack[-1][0]].append(entry)
                    waiting = ""
                elif line.startswith("@") or waiting:
                    waiting += " " + line
            if not line:
                waiting = ""
            bare = re.sub(r'"(\\.|[^"\\])*"', "", line)
            depth += bare.count("{") - bare.count("}")
            while stack and depth <= stack[-1][1] and "}" in bare:
                stack.pop()
    return found


def walk(found, name, path=(), seen=()):
    for key, kind in found.get(name, []):
        if kind in found and kind not in seen:
            yield from walk(found, kind, path + (key,), seen + (kind,))
        else:
            yield ".".join(path + (key,))


def skyhanni(clone):
    def member(line, notes):
        var = re.match(r"(?:lateinit\s+)?(?:var|val)\s+(\w+)\s*(?::\s*([\w.<>, ?]+?))?\s*=\s*(.*)", line)
        if not var:
            return None
        saved = re.search(r'SerializedName\("([^"]+)"', notes + line)
        made = re.match(r"(?:\w+\.)*(\w+)\(", var[3])
        kind = (var[2] or (made[1] if made else "")).split("<")[0].split(".")[-1].strip()
        return saved[1] if saved else var[1], kind

    files = sorted((clone / "src/main/java/at/hannibal2/skyhanni/config").rglob("*.kt"))
    found = classes(files, r"(?:(?:open|abstract|data|private|internal)\s+)*(?:class|object)\s+(\w+)", member)
    return set(walk(found, "Features" if "Features" in found else "SkyHanniConfig"))


def skyblocker(clone):
    def member(line, notes):
        field = re.match(r"public\s+(?:final\s+)?([\w.<>, ]+?)\s+(\w+)\s*(?:=.*)?;", line)
        return (field[2], field[1].split(".")[-1]) if field and "static" not in field[1] else None

    files = sorted((clone / "src/main/java/de/hysky/skyblocker/config").rglob("*.java"))
    return set(walk(classes(files, r"(?:(?:public|static|final|private)\s+)*class\s+(\w+)", member), "SkyblockerConfig"))


def sbo(clone):
    keys = set()
    for path in sorted((clone / "src/main/kotlin/net/sbo/mod/settings/categories").glob("*.kt")):
        category, group = None, None
        for line in text(path):
            title = re.search(r'object \w+\s*:\s*Category\("([^"]+)"', line)
            category = title[1] if title else category
            title = re.match(r'this\.title\s*=\s*"([^"]+)"', line)
            group = title[1] if title else group
            switch = re.match(r"var (\w+) by \w+", line)
            if switch and category:
                keys.add(f"{category}[{group}].{switch[1]}" if group else f"{category}.{switch[1]}")
    return keys


def our_features():
    ids = set()
    for source in (ROOT / "features").glob("*/src/main/java/**/*.java"):
        ids.update(re.findall(r'@RegisterFeature\(\s*id\s*=\s*"([^"]+)"', source.read_text(encoding="utf-8")))
    return ids


def main():
    options = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    readers = {"skyhanni": skyhanni, "skyblocker": skyblocker, "sbo": sbo}
    for mod in readers:
        options.add_argument("--" + mod, type=Path)
    options.add_argument("--missing", action="store_true")
    given = options.parse_args()
    rows = [line.split("\t") for line in TABLE.read_text(encoding="utf-8").splitlines() if line and line[0] != "#"]
    problems, ours = [], our_features()
    problems += [f"{mod} {feature}: we have no such feature" for mod, feature, *_ in rows if feature.split("#")[0] not in ours]
    for mod, read in readers.items():
        clone = getattr(given, mod)
        if clone is None:
            continue
        theirs, named = read(clone), set()
        if not theirs:
            problems.append(f"{mod}: no settings found in {clone}")
        for _, feature, switches, _ in (row for row in rows if row[0] == mod):
            for switch in re.split(r"[|+]", switches):
                named.add(switch)
                if switch not in theirs:
                    problems.append(f"{mod} {feature}: {switch} is gone")
        print(f"{mod}: {len(theirs)} settings, {len(named)} named in the table")
        if given.missing:
            print("\n".join("  " + key for key in sorted(theirs - named)))
    print("\n".join(problems) or "Every row holds")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
