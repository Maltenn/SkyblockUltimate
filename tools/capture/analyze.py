"""What the server does when, from live captures (`/sbu capture`) or recordings (`/sbu record`).

    python tools/capture/analyze.py                      # every capture on this PC that was not read yet
    python tools/capture/analyze.py --all                # every capture on this PC
    python tools/capture/analyze.py file.jsonl.gz ...    # these files
    options: --out <folder>  --places  (default out: findings/ beside the captures)

Writes `<time>.md` (read this) and `<time>.json` (the same numbers). Answers, with counts:

  1. How often each source changes, and whether it follows a fixed beat (the tab list does).
  2. Which chat line, click or menu tells something seconds before the tab list or the sidebar shows it.
     Two tests: one is regularly followed by the other, and the same words stood somewhere else first.
  3. How long the server takes: menus, clicks, warps, ticks.
  4. How long the mod takes to show something after the game said it (captures only).
  5. Where things pop up: spawn places per island (`--places` adds them all to the json).

The captures hold other players' names and chat and never leave the PC. The report leaves out player chat and
replaces the names it can recognise, but read it before you copy a line into the public repository.
"""
from __future__ import annotations

import argparse
import bisect
import collections
import gzip
import json
import math
import os
import re
import statistics
import sys
import time
import zlib
from pathlib import Path

INSTANCES = (
    "io.github.maltenn.skyblockultimate.launcher/instances/skyblock/minecraft",
    "PrismLauncher/instances/SkyblockUltimate-Dev/minecraft",
)
TICK = 0.05
THERE = 14     # blocks; the guides end their line at 12, and the position is up to 0.2 s old
NEAR = 28      # blocks; the mod reads mobs up to 48 away
FOLLOW = 20.0  # seconds in which a change still counts as an answer to a line
MANY = 3       # times something must be seen before it is called a pattern

RANK = re.compile(r"\[(?:VIP\+?|MVP\+{0,2}|YOUTUBE|ADMIN|GM|MOD|HELPER|PIG\+{3}|INNIT|OWNER|STAFF)\] ([A-Za-z0-9_]{3,16})")
TAB_NAME = re.compile(r"^(?:\[\d+\] )?([A-Za-z0-9_]{3,16})(?: \W.*)?$")
# Words of players: never in a report. Channels first, then "[123] ☘ [MVP+] Name: hi" and "Name: hi" without a level.
TALK = re.compile(r"^(?:(?:Party|Guild|Officer|Co-op|Friend) ?>|(?:To|From) |(?:\[\d+\] )?(?:\W )?"
                  r"(?:\[[A-Z+]+\] )?[A-Za-z0-9_]{3,16}(?: \W+)?: )")
OWNER = re.compile(r"^(?:From|To|Spawned by|By): ([A-Za-z0-9_]{3,16})$|^([A-Za-z0-9_]{3,16})'s (?:SLAYER BOSS|Profile|Museum)")
NUMBER = re.compile(r"[+-]?\d[\d,.]*(?:[kKmMbB%]\b|%)?")
BAR = re.compile(r"[|■▬─]{3,}")
WORD = re.compile(r"(?<![A-Za-z0-9_])[A-Za-z0-9_]{3,16}(?![A-Za-z0-9_])")


# ---- Reading -----------------------------------------------------------------------------------

def read(path):
    """The lines of a capture. One that the game did not finish (a crash) is read as far as it goes."""
    path = Path(path)
    raw = path.read_bytes()
    if path.suffix == ".gz":
        out = []
        while raw:
            unzip = zlib.decompressobj(31)
            try:
                out.append(unzip.decompress(raw))
            except zlib.error:
                break
            raw = unzip.unused_data
        raw = b"".join(out)
    facts = []
    for line in raw.decode("utf-8", "replace").split("\n"):
        try:
            fact = json.loads(line)
        except ValueError:
            continue
        if isinstance(fact, dict) and "tick" in fact and "type" in fact and isinstance(fact.get("fact"), dict):
            facts.append(fact)
    return facts


def seconds(fact):
    """Captures carry the PC's clock; older recordings only count client ticks."""
    at = fact.get("at")
    return at / 1000 if at is not None else fact["tick"] * TICK


def plain(text):
    return (text or {}).get("plain", "")


# ---- Names out, numbers out --------------------------------------------------------------------

class Names:
    def __init__(self, facts):
        self.names = set()
        for f in facts:
            body, kind = f["fact"], f["type"]
            if kind == "chat":
                self.names.update(RANK.findall(plain(body.get("text"))))
            elif kind == "tab_list":
                section = False
                for entry in body["entries"]:
                    text = plain(entry).strip()
                    self.names.update(RANK.findall(text))
                    if re.match(r"^(?:Players|Coop|Guests|Party|Island|Friends)\b.*\(\d+\)", text):
                        section = True
                    elif text == "Info":
                        section = False
                    match = TAB_NAME.match(text)
                    if match and (text.startswith("[") or "(Offline" in text or section and text != "Info"):
                        self.names.add(match.group(1))
            elif kind == "entities":
                self.names.add(body.get("self") or "")
                self.names.update(e.get("name") or "" for e in body["entities"] if e["kind"] in ("player", "player_profile"))
        self.names.discard("")

    def out(self, text):
        text = OWNER.sub(lambda m: m[0].replace(m[1] or m[2], "<player>"), text)
        return WORD.sub(lambda m: "<player>" if m[0] in self.names else m[0], RANK.sub("<player>", text))


def shape(text, names):
    """The same line whatever the numbers and names in it."""
    text = BAR.sub("<bar>", names.out(text))
    return re.sub(r"\s+", " ", NUMBER.sub("#", text)).strip()


# ---- From facts to events ----------------------------------------------------------------------

class Session:
    """One capture as a list of (time, source, shape) events and the raw times the other sections need."""

    def __init__(self, facts):
        self.facts = facts
        self.names = Names(facts)
        self.events = []                                    # (t, source, shape)
        self.changes = collections.defaultdict(list)        # source -> times
        self.rows = collections.defaultdict(list)           # tab widget -> times
        self.waits = collections.defaultdict(list)          # name -> seconds
        self.network = collections.defaultdict(list)        # island -> (window s, ticks, longest gap ms, pings)
        self.guides = []                                    # the line along the ground: (t, owner, steps, end)
        self.reached = set()                                # when a line ended because the player was there
        self.shown = []                                     # what the mod showed: (t, kind, id, text)
        self.spawns = collections.defaultdict(collections.Counter)   # (island, what) -> place -> times
        self.length = seconds(facts[-1]) - seconds(facts[0]) if facts else 0
        self._walk()

    def _event(self, t, source, text):
        line = shape(text, self.names)
        if line:
            self.events.append((t, source, line))

    def _new_lines(self, before, now):
        left = collections.Counter(before)
        for line in now:
            if left[line]:
                left[line] -= 1
            else:
                yield line

    def _walk(self):
        tab, side, menu, title = None, None, None, ""
        island, opened, clicked, command, joined, joined_tab = "", None, None, None, None, False
        known, settled, stood, feet, goal = set(), 0, None, None, None
        for f in self.facts:
            t, kind, body = seconds(f), f["type"], f["fact"]
            if kind == "chat":
                text = plain(body["text"]).strip()
                if body.get("actionBar"):
                    self.changes["action bar"].append(t)
                elif not text.startswith("[SBU]") and not TALK.match(text):
                    for line in text.split("\n"):
                        self._event(t, "chat", line)
            elif kind == "tab_list":
                self.changes["tab list"].append(t)
                lines = [plain(e).rstrip() for e in body["entries"]]
                if joined is not None and not joined_tab and any(x.startswith("Area:") for x in lines):
                    self.waits["warp: joined, then the tab list knows the area"].append(t - joined)
                    joined_tab = True
                    tab = None
                if tab is not None:
                    widget, owner = "", {}
                    for line in lines:
                        if line and not line.startswith(" "):
                            widget = shape(line.split(":")[0], self.names)
                        owner.setdefault(line, widget)
                    touched = set()
                    for line in self._new_lines(tab, lines):
                        # A row of a widget is indented and its title has a colon. Anything else is a player.
                        if not line.strip() or not line.startswith(" ") and ":" not in line or TAB_NAME.match(line):
                            continue
                        touched.add(owner[line])
                        self._event(t, "tab", owner[line] + " | " + line.strip())
                    for w in touched:
                        self.rows[w].append(t)
                tab = lines
            elif kind == "scoreboard":
                self.changes["sidebar"].append(t)
                lines = [plain(e).strip() for e in body["lines"]]
                if side is not None and joined is None:
                    for line in self._new_lines(side, lines):
                        self._event(t, "sidebar", line)
                side = lines
            elif kind == "menu_opened":
                title, opened, menu = plain(body["title"]), t, None
                self._event(t, "menu", "opened " + title)
                if clicked is not None and t - clicked < 5:
                    self.waits["menu: click, then the next menu opens"].append(t - clicked)
                    clicked = None
                if command is not None and t - command < 5:
                    self.waits["command, then its menu opens"].append(t - command)
                    command = None
            elif kind == "menu_contents":
                now = {i["slot"]: [plain(i["name"]), *map(plain, i["lore"])] for i in body["items"]}
                if menu is None:
                    if opened is not None:
                        self.waits["menu: opened, then its items are there"].append(t - opened)
                else:
                    if clicked is not None and t - clicked < 5:
                        self.waits["menu: click, then its items change"].append(t - clicked)
                        clicked = None
                    for slot, lines in now.items():
                        was = menu.get(slot)
                        if was is None or was == lines:
                            continue
                        for line in self._new_lines(was, lines):
                            self._event(t, "menu", title + " | " + line)
                menu = now
            elif kind == "menu_closed":
                opened, menu = None, None
            elif kind == "menu_click":
                clicked = t
                self._event(t, "click", title + " | " + (menu or {}).get(body["slot"], ["?"])[0])
            elif kind == "command":
                command = t
                self._event(t, "command", "/" + body["text"].split(" ")[0])
            elif kind == "connection":
                tab = side = menu = None
                known, settled = set(), t + 3
                clicked = None
                if body["connected"]:
                    if command is not None and t - command < 20:
                        self.waits["warp: command, then joined"].append(t - command)
                        command = None
                    joined, joined_tab = t, False
            elif kind == "location":
                if joined is not None:
                    self.waits["warp: joined, then the island is known"].append(t - joined)
                    joined = joined if not joined_tab else None
                if (body.get("mode") or "") != island:
                    known, settled = set(), t + 3
                island = body.get("mode") or ""
            elif kind == "network":
                self.network[island].append((body["windowMillis"] / 1000, body.get("serverTicks"),
                                             body.get("tickGapMillis"), body.get("pings") or []))
            elif kind == "shown":
                self.shown.append((t, body["kind"], body["id"], shape(body.get("text") or "", self.names)))
            elif kind == "pose":
                here = (body["x"], body["z"])
                if stood and (here[0] - stood[0]) ** 2 + (here[1] - stood[1]) ** 2 > 64:
                    settled = max(settled, t + 2)      # a teleport brings its surroundings into view
                stood = here
                feet = (body["x"], body["y"], body["z"])
            elif kind == "guide":
                end = (body["x"], body["y"], body["z"])
                self.guides.append((t, body["owner"], body["steps"], end))
                if body["steps"]:
                    goal = end
                elif goal and feet and math.dist(goal, feet) < THERE:
                    self.reached.add(t)
            elif kind == "entities":
                for e in body["entities"]:
                    self._spawn(e, body, island, known, t < settled)
            if joined is not None and t - joined > 15:
                joined = None

    def _spawn(self, e, body, island, known, early):
        if e["kind"] not in ("name_tag", "body", "head") or e["id"] in known:
            return
        known.add(e["id"])
        # Close: it came into being there. One that is far off when it is first seen only came into view.
        near = (e["x"] - body["x"]) ** 2 + (e["z"] - body["z"]) ** 2 < NEAR ** 2
        age = e.get("age")
        if early or not near or age is not None and age > 10 or (e.get("texture") or "") in ("real", "npc", "own"):
            return
        name = shape(e.get("name") or "", self.names)
        if e["kind"] == "name_tag" and not re.search(r"[A-Za-z]{3}", name):
            return      # a damage number
        if name and name not in ("minecraft:item", "minecraft:arrow", "minecraft:experience_orb"):
            place = tuple(int(e[c] // 1) for c in "xyz")
            self.spawns[(island, e["kind"] + " " + name)][place] += 1


# ---- Questions ---------------------------------------------------------------------------------

def beat(times):
    """The fixed step the changes fall on, as (seconds, share of gaps that fit), or None."""
    gaps = [b - a for a, b in zip(times, times[1:]) if 0.2 < b - a < 15]
    if len(gaps) < 8:
        return None
    best = None
    # Whole and half seconds first: 2.9 has to fit clearly better than 3 to be believed.
    for tenth in sorted(range(5, 101), key=lambda n: (n % 10 != 0, n % 5 != 0, n)):
        step = tenth / 10
        fit, chance = 0, 0.0
        for g in gaps:
            # Server and client clocks drift apart, so a long gap may miss by more, and then says little.
            slack = min(0.1 + 0.02 * g, step / 2)
            fit += round(g / step) > 0 and abs(g - round(g / step) * step) <= slack
            chance += 2 * slack / step
        fit, chance = fit / len(gaps), chance / len(gaps)
        if fit >= 0.7 and fit - chance >= 0.35 and (best is None or fit - chance > best[2] + 0.03):
            best = (step, fit, fit - chance)
    return best and (best[0], round(best[1], 2))


def covered(times, window, start, length):
    """Share of the session in which something of `times` is at most `window` away in the future."""
    total, end = 0.0, start
    for t in times:
        total += max(0.0, t - max(end, t - window))
        end = max(end, t)
    return min(1.0, total / max(length, 1))


CLOCK = re.compile(r"^#:#\s?[ap]m\b|^#/#/#")


def leads(sessions):
    """Which shape is regularly followed by which other one, and by how much sooner it comes."""
    where = [collections.defaultdict(list) for _ in sessions]
    first = collections.defaultdict(list)
    for n, s in enumerate(sessions):
        for t, source, line in s.events:
            where[n][(source, line)].append(t)
        for key, times in where[n].items():
            first[key].extend((n, t) for t in times)
    late = [k for k, v in first.items() if k[0] in ("tab", "sidebar") and len(v) >= MANY and not CLOCK.match(k[1])]
    groups = {}
    for key, times in first.items():
        if key[0] in ("tab", "sidebar", "command") or len(times) < MANY:
            continue
        # One answer per wait: lines that come in a burst count once.
        starts = [(n, t) for i, (n, t) in enumerate(times) if i == 0 or times[i - 1][0] != n or t - times[i - 1][1] > 1]
        if len(starts) < MANY:
            continue
        for other in late:
            waits, answers = [], set()
            for n, t in starts:
                them = where[n].get(other, [])
                at = bisect.bisect_left(them, t - 0.001)
                if at < len(them) and them[at] - t <= FOLLOW:
                    waits.append(them[at] - t)
                    answers.add((n, them[at]))
            share = len(waits) / len(starts)
            # Ten menus opened before one change are one observation, not ten.
            if len(answers) < MANY or len(answers) < 0.6 * len(waits) or share < 0.6:
                continue
            middle = statistics.median(waits)
            if middle < 0.1:
                continue
            # What a line that changes all the time gives by accident, in the same time.
            window, length = middle * 2, 0
            chance = 0.0
            for n in {n for n, _ in starts}:
                s = sessions[n]
                chance += covered(where[n].get(other, []), window, seconds(s.facts[0]), s.length) * s.length
                length += s.length
            chance /= max(length, 1)
            soon = sum(w <= window for w in waits) / len(starts)
            if soon - chance < 0.45:
                continue
            row = {"first": " ".join(key), "also": 0, "then": " ".join(other), "seen": len(starts), "share": round(share, 2),
                   "median_s": round(middle, 2), "worst_s": round(max(waits), 2), "chance": round(chance, 2)}
            # Lines that always come together tell one thing: the first of them stands for all.
            same = (row["then"], tuple((n, round(t)) for n, t in starts))
            if same in groups:
                groups[same]["also"] += 1
            else:
                groups[same] = row
    return sorted(groups.values(), key=lambda r: -r["seen"] * r["share"] * min(r["median_s"], 5))


def label(line):
    """The words of a tab or sidebar line that name a thing, without its value: "Goblin Slayer: 45%" gives the first two."""
    words = re.sub(r"[^A-Za-z' ]+", " ", line.split(" | ")[-1].split(":")[0]).split()
    text = " ".join(words)
    return text if len(text) >= 6 and any(len(w) >= 4 for w in words) else None


def told_before(sessions):
    """A name that is new in the tab list or the sidebar, and was already in a menu or in chat a moment before."""
    found = collections.defaultdict(list)
    for s in sessions:
        title = ""
        late = iter([e for e in s.events if e[1] in ("tab", "sidebar")])
        early = []
        for f in s.facts:
            t, body = seconds(f), f["fact"]
            if f["type"] == "chat" and not body.get("actionBar"):
                text = plain(body["text"])
                if not text.startswith("[SBU]") and not TALK.match(text.strip()):
                    early.append((t, "chat", s.names.out(text)))
            elif f["type"] == "menu_opened":
                title = shape(plain(body["title"]), s.names)
            elif f["type"] == "menu_contents":
                early.append((t, "menu " + title, "\n".join(plain(x) for i in body["items"] for x in [i["name"], *i["lore"]])))
        at = 0
        last = {}
        for t, source, line in late:
            name = label(line)
            if name is None:
                continue
            fresh = t - last.get(name, -1e9) > FOLLOW   # a counter that goes on is no news
            last[name] = t
            if not fresh:
                continue
            while at < len(early) and early[at][0] < t - FOLLOW:
                at += 1
            for when, where, text in early[at:]:
                if when > t - 0.1:
                    break
                if name in text:
                    found[(source, name, where)].append(t - when)
                    break
    return sorted(({"name": name, "late": source, "first": where, "seen": len(waits),
                    "median_s": round(statistics.median(waits), 2), "worst_s": round(max(waits), 2)}
                   for (source, name, where), waits in found.items()), key=lambda r: (-r["seen"], -r["median_s"]))


def reactions(sessions):
    """How long after the last thing the game said each card or alert of the mod came up."""
    said = ("chat", "tab_list", "scoreboard", "menu_contents", "menu_opened", "location", "entities", "menu_click")
    found = collections.defaultdict(list)
    for s in sessions:
        facts = [(seconds(f), f["type"]) for f in s.facts if f["type"] in said and not f["fact"].get("actionBar")]
        by = {k: [t for t, kind in facts if kind == k] for k in said}
        lines = [(t, "guide line", owner, "") for t, owner, steps, _ in s.guides if steps]
        for t, kind, id_, _ in s.shown + lines:
            for source, times in by.items():
                at = bisect.bisect_right(times, t) - 1
                if source != "entities" and at >= 0 and t - times[at] < 5:
                    found[(kind, id_, source)].append(t - times[at])
    best = {}
    for (kind, id_, source), waits in found.items():
        row = {"what": f"{kind} {id_}", "after": source, "seen": len(waits), "median_s": round(statistics.median(waits), 2),
               "worst_s": round(max(waits), 2)}
        key = (kind, id_)
        if len(waits) >= MANY and (key not in best or (row["seen"], -row["median_s"]) > (best[key]["seen"], -best[key]["median_s"])):
            best[key] = row
    return sorted(best.values(), key=lambda r: -r["median_s"])


def trail_waits(sessions):
    """How long a guide has the lead and shows no way: the time a new trail takes to appear. At its goal it needs none."""
    waits = collections.defaultdict(list)
    for s in sessions:
        since = None
        for t, owner, steps, _ in s.guides:
            if steps or not owner:
                if since and steps and since[1] == owner and t - since[0] < 30:
                    waits[f"guide line {owner}: no way drawn"].append(t - since[0])
                since = None
            elif t not in s.reached and (since is None or since[1] != owner):
                since = (t, owner)
    return waits


def summary(values):
    values = sorted(values)
    return {"seen": len(values), "median_s": round(statistics.median(values), 2),
            "slow_s": round(values[int(len(values) * 0.9)] if len(values) > 1 else values[0], 2)}


def findings(sessions):
    beats = collections.defaultdict(list)
    for s in sessions:
        for source, times in s.changes.items():
            beats[source].append(times)
        for widget, times in s.rows.items():
            beats["tab: " + widget].append(times)
    rhythm = []
    for source, runs in beats.items():
        gaps = [b - a for run in runs for a, b in zip(run, run[1:])]
        if len(gaps) < MANY:
            continue
        # Joined with a gap no beat covers, so that two sessions do not make a false step.
        joined, shift = [], 0.0
        for run in runs:
            joined += [t - run[0] + shift for t in run]
            shift = joined[-1] + 1000
        found = beat(joined)
        rhythm.append({"source": source, "changes": sum(map(len, runs)), "median_gap_s": round(statistics.median(gaps), 2),
                       "beat_s": found and found[0], "fits": found and found[1]})
    waits = trail_waits(sessions)
    network = collections.defaultdict(list)
    spawns = collections.defaultdict(collections.Counter)
    for s in sessions:
        for name, values in s.waits.items():
            waits[name] += values
        for island, windows in s.network.items():
            network[island] += windows
        for what, places in s.spawns.items():
            spawns[what].update(places)
    lag = []
    for island, windows in network.items():
        counted = [w for w in windows if w[1] is not None]
        pings = [p for w in windows for p in w[3]]
        if counted:
            time_ = sum(w[0] for w in counted)
            lag.append({"island": island or "?", "minutes": round(time_ / 60, 1),
                        "tps": round(sum(w[1] for w in counted) / max(time_, 0.001), 1),
                        "worst_gap_ms": max((w[2] or 0) for w in counted),
                        "stalls": sum((w[2] or 0) > 500 for w in counted),
                        "ping_ms": round(statistics.median(pings)) if pings else None})
    return {
        "captures": len(sessions), "minutes": round(sum(s.length for s in sessions) / 60, 1),
        "rhythm": sorted(rhythm, key=lambda r: (r["source"].startswith("tab: "), -r["changes"])),
        "leads": leads(sessions),
        "told_before": told_before(sessions),
        "waits": {k: summary(v) for k, v in sorted(waits.items())},
        "server": sorted(lag, key=lambda r: -r["minutes"]),
        "reactions": reactions(sessions),
        "spawns": [{"island": island, "what": what, "seen": sum(places.values()),
                    "places": [[*p, n] for p, n in places.most_common()]}
                   for (island, what), places in sorted(spawns.items(), key=lambda kv: -sum(kv[1].values()))],
    }


# ---- Writing -----------------------------------------------------------------------------------

def table(head, rows):
    cell = lambda v: "" if v is None else str(v).replace("|", "\\|")
    return ["| " + " | ".join(head) + " |", "|" + " --- |" * len(head),
            *("| " + " | ".join(map(cell, row)) + " |" for row in rows), ""]


def report(found, limit=60):
    out = [f"# Capture findings: {found['captures']} captures, {found['minutes']} minutes", "",
           "Read it before you copy a line into the public repository: a name the tool did not know may still be in it.", "",
           "## 1. How often each source changes", "",
           "A beat means that changes only ever arrive on that step, so on average the news is half a beat old.", ""]
    out += table(["Source", "Changes", "Median gap, s", "Beat, s", "Fits"],
                 [[r["source"], r["changes"], r["median_gap_s"], r["beat_s"], r["fits"]] for r in found["rhythm"][:limit]])
    out += ["## 2. What tells it sooner than the tab list or the sidebar", "",
            "\"First\" came, and \"then\" followed in that share of the cases. A feature that waits for \"then\" could act that much earlier.", ""]
    out += table(["First", "Then", "Seen", "Share", "Median, s", "Worst, s"],
                 [[r["first"] + (f" (and {r['also']} more lines)" if r["also"] else ""), r["then"], r["seen"], r["share"], r["median_s"], r["worst_s"]] for r in found["leads"][:limit]])
    out += ["The same words, read somewhere else first:", ""]
    out += table(["Words", "New in", "Seen before in", "Times", "Median, s", "Worst, s"],
                 [[r["name"], r["late"], r["first"], r["seen"], r["median_s"], r["worst_s"]] for r in found["told_before"][:limit]])
    out += ["## 3. How long the server takes", ""]
    out += table(["What", "Seen", "Median, s", "Slowest tenth, s"],
                 [[k, v["seen"], v["median_s"], v["slow_s"]] for k, v in found["waits"].items()])
    out += table(["Island", "Minutes", "TPS", "Longest stall, ms", "Seconds with a stall over 500 ms", "Ping, ms"],
                 [[r[k] for k in ("island", "minutes", "tps", "worst_gap_ms", "stalls", "ping_ms")] for r in found["server"]])
    out += ["## 4. How long the mod takes", "",
            "From the newest matching thing the game said to the card or alert. Near 0 is good, a steady second or more is a wait of ours.", ""]
    out += table(["Shown", "After", "Seen", "Median, s", "Worst, s"],
                 [[r["what"], r["after"], r["seen"], r["median_s"], r["worst_s"]] for r in found["reactions"][:limit]])
    out += ["## 5. Where things pop up", "", "Seen coming into being within 28 blocks. The json has every place with `--places`.", ""]
    out += table(["Island", "What", "Seen", "Places", "Busiest place"],
                 [[r["island"], r["what"], r["seen"], r.get("different", len(r["places"])),
                   "{} {} {} ({}x)".format(*r["places"][0])] for r in found["spawns"][:limit]])
    return "\n".join(out)


def folders():
    for base in filter(None, (os.environ.get("APPDATA"), os.environ.get("LOCALAPPDATA"))):
        for instance in INSTANCES:
            folder = Path(base) / instance / "skyblockultimate" / "captures"
            if folder.is_dir():
                yield folder


def main(argv=None):
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    ask = argparse.ArgumentParser(description="Findings from live captures", epilog="See the top of this file.")
    ask.add_argument("files", nargs="*", type=Path)
    ask.add_argument("--all", action="store_true", help="also captures an earlier run has read")
    ask.add_argument("--out", type=Path, help="folder for the report")
    ask.add_argument("--places", action="store_true", help="every spawn place in the json")
    args = ask.parse_args(argv)
    done_file, done = None, set()
    files = list(args.files)
    if not files:
        homes = list(folders())
        if not homes:
            print("No captures on this PC yet. In the game: /sbu capture on")
            return 0
        args.out = args.out or homes[0] / "findings"
        done_file = args.out / "read.json"
        if done_file.is_file() and not args.all:
            done = set(json.loads(done_file.read_text("utf-8")))
        # The game writes to the newest one: a file that changed in the last minute is still going.
        files = sorted(f for home in homes for f in home.glob("*.jsonl*")
                       if str(f) not in done and time.time() - f.stat().st_mtime > 60)
        if not files:
            print("Nothing new since the last run.")
            return 0
    sessions = []
    for file in files:
        facts = read(file)
        if len(facts) > 1:
            sessions.append(Session(facts))
        print(f"{file.name}: {len(facts)} facts")
    if not sessions:
        print("Nothing to read in there.")
        return 1
    found = findings(sessions)
    for row in found["spawns"]:
        row["different"] = len(row["places"])
        if not args.places:
            row["places"] = row["places"][:20]
    out = args.out or files[0].resolve().parent / "findings"
    out.mkdir(parents=True, exist_ok=True)
    name = time.strftime("%Y-%m-%d_%H-%M-%S")
    (out / (name + ".md")).write_text(report(found), "utf-8")
    (out / (name + ".json")).write_text(json.dumps(found, ensure_ascii=False, indent=1), "utf-8")
    if done_file:
        done_file.write_text(json.dumps(sorted(done | set(map(str, files))), indent=1), "utf-8")
    print("Report:", out / (name + ".md"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
