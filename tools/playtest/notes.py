"""Collect the in-game notes (`/sbu note`) of this PC, so each one can be turned into a fix.

    python tools/playtest/notes.py                     # every open note, newest last
    python tools/playtest/notes.py --out notes.md      # the same into a file (keep it off the repo)
    python tools/playtest/notes.py done 2026-12-21_19-04-30 [more ids] --why "PR 800"
    python tools/playtest/notes.py --notes <folder>    # another folder; may be given more than once

Looks in our launcher's instance and the Prism dev instance. A note is `<id>.json` with `<id>.png`
(the screen) and `<id>.jsonl` (the last minute of facts, replayable like any recording). `done` moves
the three files to `done/` inside the folder, so an open note is always one still to handle.

Notes show other players' names (picture, chat, scoreboard): never commit them or paste them into an
issue. Nothing is uploaded. docs/guides/notes.md has the whole flow.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path

FEATURE = re.compile(r'@RegisterFeature\(\s*id\s*=\s*"([^"]+)"')
REPO = Path(__file__).resolve().parents[2]
CHAT_LINES = 12
INSTANCES = (
    "io.github.maltenn.skyblockultimate.launcher/instances/skyblock/minecraft",
    "PrismLauncher/instances/SkyblockUltimate-Dev/minecraft",
)


def default_folders() -> list[Path]:
    appdata = os.environ.get("APPDATA")
    if not appdata:
        return []
    folders = (Path(appdata) / instance / "skyblockultimate/notes" for instance in INSTANCES)
    return [folder for folder in folders if folder.is_dir()]


def read_notes(folders: list[Path]) -> list[dict]:
    notes = []
    for folder in folders:
        for file in folder.glob("*.json"):
            try:
                note = json.loads(file.read_text(encoding="utf-8"))
            except (json.JSONDecodeError, UnicodeDecodeError):
                print(f"warning: {file} is not readable, skipped", file=sys.stderr)
                continue
            notes.append({**note, "id": file.stem, "file": file})
    notes.sort(key=lambda n: n.get("wall", 0))
    return notes


def recent_chat(note: dict) -> list[str]:
    """The last chat lines before the note, from its fact window."""
    window = note["file"].with_suffix(".jsonl")
    if not window.is_file():
        return []
    lines = []
    for raw in window.read_text(encoding="utf-8").splitlines():
        try:
            event = json.loads(raw)
        except json.JSONDecodeError:
            continue
        fact = event.get("fact", {})
        if event.get("type") == "chat" and not fact.get("actionBar"):
            text = fact.get("text", {}).get("plain", "").strip()
            if text:
                lines.append(text)
    return lines[-CHAT_LINES:]


def feature_files(root: Path = REPO) -> dict[str, str]:
    """Feature id -> its source file, so a note about a card leads straight to the code."""
    found = {}
    for folder in ("features", "platform/src/main", "core/src/main"):
        for file in (root / folder).rglob("*.java"):
            for feature in FEATURE.findall(file.read_text(encoding="utf-8")):
                found[feature] = file.relative_to(root).as_posix()
    return found


def source_of(thing: str, files: dict[str, str]) -> str | None:
    """A card's id is its feature's id, sometimes with one more part."""
    while thing:
        if thing in files:
            return files[thing]
        thing = thing.rpartition(".")[0]
    return None


def describe(thing: str, files: dict[str, str]) -> str:
    source = source_of(thing, files)
    return f"`{thing}`" + (f" ({source})" if source else "")


def markdown(notes: list[dict], files: dict[str, str]) -> str:
    out = [f"# {len(notes)} open note{'' if len(notes) == 1 else 's'}", "",
           "Private: names of other players. Look at each picture before deciding what is meant.", ""]
    for note in notes:
        out.append(f"## {note['id']}: {note.get('text') or '(no words, see what it points at)'}")
        where = note.get("where", {})
        out.append("")
        out.append("- where: " + ", ".join(f"{k} {v}" for k, v in where.items()))
        if note.get("screen"):
            out.append("- menu: " + ", ".join(f"{k} {v}" for k, v in note["screen"].items()))
        if note.get("about"):
            out.append("- **points at:** " + ", ".join(describe(a, files) for a in note["about"]))
        for alert in note.get("alerts", []):
            by = describe(alert["feature"], files) if alert["feature"] else "the mod"
            out.append(f"- alert {alert['seconds_ago']} s before: {alert['kind']} \"{alert['text']}\" from {by}")
        for card in note.get("cards", []):
            state = (f"gone for {card['hidden_seconds_ago']} s" if "hidden_seconds_ago" in card
                     else f"up for {card['shown_seconds_ago']} s")
            out.append(f"- card {describe(card['card'], files)}, {state}: {card['text']}")
        session = note.get("session", {})
        out.append("- session: " + ", ".join(f"{k} {v}" for k, v in session.items()))
        chat = recent_chat(note)
        if chat:
            out += ["- chat before it:", *(f"  - {line}" for line in chat)]
        for kind, suffix in (("picture", ".png"), ("replay", ".jsonl"), ("all of it", ".json")):
            path = note["file"].with_suffix(suffix)
            if path.is_file():
                out.append(f"- {kind}: {path}")
        out.append("")
    return "\n".join(out)


def finish(notes: list[dict], ids: list[str], why: str) -> int:
    known = {note["id"]: note for note in notes}
    missing = [i for i in ids if i not in known]
    if missing:
        raise SystemExit("No open note called " + ", ".join(missing))
    for i in ids:
        file: Path = known[i]["file"]
        target = file.parent / "done"
        target.mkdir(exist_ok=True)
        if why:
            (target / f"{i}.done.txt").write_text(why + "\n", encoding="utf-8")
        for suffix in (".png", ".jsonl", ".json"):
            part = file.with_suffix(suffix)
            if part.is_file():
                part.replace(target / part.name)
    return len(ids)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("action", nargs="?", choices=["list", "done"], default="list")
    parser.add_argument("ids", nargs="*", help="note ids, for done")
    parser.add_argument("--notes", type=Path, action="append", help="a notes folder (default: both instances)")
    parser.add_argument("--out", type=Path, help="write the list here instead of printing it")
    parser.add_argument("--why", default="", help="for done: what settled it, such as the PR")
    args = parser.parse_args(argv)
    folders = args.notes or default_folders()
    if not folders:
        raise SystemExit("No notes folder found on this PC. Pass --notes <folder>.")
    notes = read_notes(folders)
    if args.action == "done":
        if not args.ids:
            parser.error("done needs at least one note id")
        print(f"{finish(notes, args.ids, args.why)} done, {len(notes) - len(args.ids)} still open")
        return 0
    text = markdown(notes, feature_files())
    if args.out:
        args.out.write_text(text, encoding="utf-8")
        print(f"{len(notes)} open notes in {args.out}")
    else:
        if hasattr(sys.stdout, "reconfigure"):
            sys.stdout.reconfigure(encoding="utf-8")  # a Windows console may not be UTF-8
        print(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
