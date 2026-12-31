#!/usr/bin/env python3
"""Builds docs/unproven-text.md, the list of game texts nobody could prove yet, from one table.

The table is docs/audits/2026-12-24/text/unproven.tsv, tab separated:

    feature, key, text, who, default, breaks, check, step, stop

`key` holds one or more pattern keys or files, split by commas; `File.java#topic` names one part of a file.
`who` is everyone, most, some or few; `default` is yes or no; `step` is a playtest step such as hub.bazaar;
`stop` is a stop of the walk, or empty. The stops are the lines that begin with !stop: id, place, minutes, what to do.

    python tools/playtest/unproven.py                          build the page
    python tools/playtest/unproven.py --check                  fail when the table names a wrong step or stop, a key twice
    python tools/playtest/unproven.py --add audit/*.tsv        add rows of an audit (the first eight columns, no header)
    python tools/playtest/unproven.py --settled proven.txt     drop proven keys (one per line; # starts a comment)
    python tools/playtest/unproven.py --settle chat.npc.sold   the same for keys typed here

The page is built on main in every review round, never in a feature's pull request: a page that every branch builds
anew conflicts with every other branch. A pull request changes the table only.

--add leaves out keys the table already has. With --add and --settled together, the proven keys go first, so an added row
can name what is still open about a key (its Master Mode form, for example). Give each batch once, then set stop by hand.
"""

import argparse
import fnmatch
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TABLE = ROOT / "docs/audits/2026-12-24/text/unproven.tsv"
PAGE = ROOT / "docs/unproven-text.md"
ROUTE = ROOT / "domain/src/main/resources/skyblockultimate/playtest.json"
LANG = ROOT / "platform/src/main/resources/assets"
COLUMNS = ["feature", "key", "text", "who", "default", "breaks", "check", "step", "stop"]
WHO = {
    "everyone": "Every player, in the first hours",
    "most": "Most active players, every week",
    "some": "Regulars of one activity",
    "few": "Rare or end-game",
}


def split(value):
    return [part.strip() for part in value.split(",") if part.strip()]


def base(key):
    """The key without its topic: QuizData.java#vote is part of QuizData.java."""
    return key.split("#")[0]


def read_table(path):
    stops, rows = [], []
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        cells = line.split("\t")
        if not line.strip() or line.startswith("#") or cells == COLUMNS:
            continue
        if cells[0] == "!stop":
            stops.append(dict(zip(["id", "place", "minutes", "do"], cells[1:])))
            continue
        if len(cells) != len(COLUMNS):
            raise SystemExit(f"{path}:{number}: {len(cells)} columns instead of {len(COLUMNS)}")
        rows.append(dict(zip(COLUMNS, cells)))
    return stops, rows


def write_table(path, stops, rows):
    lines = ["# Game texts nobody could prove. Edit here, then run: python tools/playtest/unproven.py"]
    lines += ["\t".join(["!stop", s["id"], s["place"], s["minutes"], s["do"]]) for s in stops]
    lines.append("\t".join(COLUMNS))
    lines += ["\t".join(row[c] for c in COLUMNS) for row in rows]
    path.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")


def read_steps(path=ROUTE):
    """Every step as area.id, in route order; the quick run repeats others and is left out."""
    areas = json.loads(path.read_text(encoding="utf-8"))["areas"]
    return [f"{a['id']}.{s['id']}" for a in areas if not a.get("extra") for s in a["steps"]]


def read_names(folder=LANG):
    names = {}
    for file in sorted(folder.glob("*/lang/en_us.json")):
        for key, value in json.loads(file.read_text(encoding="utf-8")).items():
            match = re.fullmatch(r"skyblockultimate\.feature\.([a-z_]+\.[a-z0-9_]+)", key)
            if match:
                names[match.group(1)] = value
    return names


def full_step(step, steps):
    """Audits name a step without its area; two steps may share a name, then the area is needed."""
    found = [s for s in steps if s == step or s.split(".", 1)[1] == step]
    return found[0] if len(found) == 1 else "-"


def place(rows, row):
    """Behind the last row of the same feature, so two branches rarely add at the same line."""
    for wanted in (row["feature"], row["feature"].split(".")[0]):
        last = [i for i, r in enumerate(rows) if r["feature"] == wanted or r["feature"].startswith(wanted + ".")]
        if last:
            return last[-1] + 1
    return len(rows)


def add(rows, files, steps):
    """Adds the audit rows whose keys are new, and returns how many were added."""
    known = {key for row in rows for key in split(row["key"])}
    added = 0
    for file in files:
        for number, line in enumerate(Path(file).read_text(encoding="utf-8").splitlines(), 1):
            cells = [c.strip() for c in line.split("\t")]
            if not line.strip() or line.startswith("#"):
                continue
            if len(cells) != 8 or cells[3] not in WHO or cells[4] not in ("yes", "no"):
                raise SystemExit(f"{file}:{number}: not the eight columns of an audit row")
            fresh = [key for key in split(cells[1]) if not any(fnmatch.fnmatchcase(key, k) for k in known)]
            if not fresh:
                print(f"known already: {cells[1]}")
                continue
            row = dict(zip(COLUMNS, cells + [""]))
            row["key"] = ", ".join(fresh)
            row["check"] = re.sub(r",? (with (a )?recording on|while recording)$", "", cells[6].rstrip("."))
            row["step"] = full_step(cells[7], steps)
            known.update(fresh)
            rows.insert(place(rows, row), row)
            added += 1
    return added


def settle(rows, keys):
    """Drops proven keys; a row leaves with its last key. Returns the rows left and the keys not found."""
    unknown = []
    for proven in keys:
        hit = False
        for row in rows:
            left = [k for k in split(row["key"]) if not (fnmatch.fnmatchcase(k, proven) or base(k) == proven)]
            hit |= len(left) < len(split(row["key"]))
            row["key"] = ", ".join(left)
        if not hit:
            unknown.append(proven)
    return [row for row in rows if row["key"]], unknown


def read_keys(path):
    keys = []
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        line = line.split("\t")[0].strip()
        if line and not line.startswith("#"):
            keys += split(line)
    return keys


def problems(stops, rows, steps):
    ids = {s["id"] for s in stops}
    found = []
    seen = {}
    for row in rows:
        name = row["key"]
        if row["who"] not in WHO:
            found.append(f"{name}: who is {row['who']}")
        if row["default"] not in ("yes", "no"):
            found.append(f"{name}: default is {row['default']}")
        if row["step"] not in steps:
            found.append(f"{name}: no playtest step {row['step']}")
        if row["stop"] and row["stop"] not in ids:
            found.append(f"{name}: no stop {row['stop']}")
        for key in split(name):
            if key in seen:
                found.append(f"{key}: in two rows")
            seen[key] = True
    return found


def cell(text):
    return text.replace("|", "\\|")


def page(stops, rows, steps, names):
    place = {step: i for i, step in enumerate(steps)}
    rank = {who: i for i, who in enumerate(WHO)}
    rows = sorted(rows, key=lambda r: (rank[r["who"]], r["default"] != "yes", place.get(r["step"], len(place)), r["key"]))
    walk = [(s, [r for r in rows if r["stop"] == s["id"]]) for s in stops]
    walk = [(s, mine) for s, mine in walk if mine]
    settled = sum(len(mine) for _, mine in walk)
    common = [r for r in rows if r["who"] in ("everyone", "most")]
    common_settled = sum(1 for r in common if r["stop"])
    minutes = sum(int(s["minutes"]) for s, _ in walk)
    out = [
        "# Game texts nobody could prove",
        "",
        f"The mod waits for {len(rows)} texts that no recording and no other mod has shown us. Where our guess is wrong, a feature",
        "stays silent or shows something wrong. One walk with the recorder on settles the most important ones.",
        "",
        "<!-- Built by tools/playtest/unproven.py from docs/audits/2026-12-24/text/unproven.tsv. Do not edit by hand. -->",
        "",
        "## The walk",
        "",
        f"{len(walk)} stops, about {minutes} minutes. It can settle {settled} texts, {common_settled} of them among the {len(common)} that most players meet.",
        "",
        "1. Type `/sbu record start`.",
        "2. Do the stops, in any order. Leave out what you cannot do, and stop whenever you like.",
        "3. Leave each menu open for a second. Write nothing down: the recorder sees it all.",
        "4. Type `/sbu record stop` and [send the file](guides/recording.md#3-send-it-back).",
        "",
    ]
    last = None
    for number, (stop, mine) in enumerate(walk, 1):
        if stop["place"] != last:
            out += [f"### {stop['place']}", ""]
            last = stop["place"]
        out += [f"**Stop {number}** ({stop['minutes']} min)", ""]
        out += [f"- {part.rstrip('.')}" for part in re.split(r"(?<=[^.]\.) (?=[A-Z/])", stop["do"])]
        out.append("")
    out += [
        "## Everything",
        "",
        "For looking things up; the walk needs none of it. Most players first, then what is on by default. The name in",
        "brackets is the playtest step for it: `/sbu playtest start <area> full` leads through all steps of an area.",
        "",
    ]
    for who, title in WHO.items():
        group = [r for r in rows if r["who"] == who]
        if not group:
            continue
        off = sum(1 for r in group if r["default"] == "no")
        out += [f"### {title} ({len(group)}{f', {off} off by default' if off else ''})", ""]
        out += ["| Feature | Text we expect | How to check | If it is wrong |", "| --- | --- | --- | --- |"]
        for r in group:
            feature = ", ".join(names.get(f, f) for f in split(r["feature"])) + (" (off)" if r["default"] == "no" else "")
            step = "no step yet" if r["step"] == "-" else f"`{r['step']}`"
            out.append(f"| {cell(feature)} | {cell(r['text'])} | {cell(r['check'])} ({step}) | {cell(r['breaks'])} |")
        out.append("")
    out += [
        "## When something is settled",
        "",
        "Fix or relabel the pattern, then drop its key: `python tools/playtest/unproven.py --settle <key>`. The keys are in",
        "[unproven.tsv](audits/2026-12-24/text/unproven.tsv). A later audit adds its rows with `--add` and drops proven ones with `--settled`.",
    ]
    return "\n".join(out) + "\n"


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--add", nargs="+", default=[], metavar="TSV")
    parser.add_argument("--settled", metavar="FILE")
    parser.add_argument("--settle", nargs="+", default=[], metavar="KEY")
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args(argv)
    stops, rows = read_table(TABLE)
    steps = read_steps()
    if args.add or args.settled or args.settle:
        before = len(rows)
        rows, unknown = settle(rows, args.settle + (read_keys(args.settled) if args.settled else []))
        settled = before - len(rows)
        added = add(rows, args.add, steps)
        print(f"{added} rows added, {settled} settled, {len(unknown)} settled keys were not in the table")
        write_table(TABLE, stops, rows)
    found = problems(stops, rows, steps)
    for line in found:
        print(line, file=sys.stderr)
    text = page(stops, rows, steps, read_names())
    if args.check:
        if not PAGE.exists() or PAGE.read_text(encoding="utf-8") != text:
            print(f"{PAGE.name} is behind its table; the next review round builds it")
    else:
        PAGE.write_text(text, encoding="utf-8", newline="\n")
        print(f"{PAGE.relative_to(ROOT)}: {len(rows)} rows")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
