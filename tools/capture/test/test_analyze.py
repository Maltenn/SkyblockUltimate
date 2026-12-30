"""Run: python -m unittest discover tools/capture/test"""
import contextlib
import gzip
import io
import json
import random
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import analyze  # noqa: E402


def text(plain):
    return {"plain": plain, "formatted": plain}


class Tape:
    def __init__(self):
        self.lines = []

    def add(self, seconds, kind, /, **fact):
        self.lines.append({"tick": round(seconds * 20), "at": 1_000_000 + round(seconds * 1000), "type": kind, "fact": fact})

    def chat(self, seconds, words):
        self.add(seconds, "chat", text=text(words), actionBar=False, hover=[])

    def tab(self, seconds, *entries):
        self.add(seconds, "tab_list", header=text(""), footer=text(""), entries=[text(e) for e in entries])

    def session(self):
        return analyze.Session(sorted(self.lines, key=lambda f: f["at"]))


def commissions(seed=1, count=12):
    """A commission is claimed at any moment; the menu shows the next one at once, the tab list on its 3 s beat."""
    tape, roll, names = Tape(), random.Random(seed), ["Goblin Slayer", "Titanium Miner", "Lava Springs Mithril"]
    tape.tab(0, "Area: Dwarven Mines", "Commissions:", " Glacite Walker Slayer: 0%")
    for n in range(count):
        at = 20 + n * 60 + roll.random() * 20
        next_ = names[n % 3]
        tape.add(at - 1, "menu_opened", containerId=n, title=text("Commissions"), containerSlots=27)
        tape.chat(at, "Commission Complete! Visit the King to claim your rewards!")
        tape.add(at, "menu_contents", containerId=n, items=[{"slot": 11, "name": text("Commission #1"), "lore": [text(next_)]}])
        tape.add(at + 0.5, "menu_closed", containerId=n)
        beat = (int(at / 3) + 1) * 3
        tape.tab(beat, "Area: Dwarven Mines", "Commissions:", f" {next_}: 0%")
        tape.add(beat, "shown", kind="card", id="mining.commissions", text=next_)
    return tape


class AnalyzeTest(unittest.TestCase):
    def test_finds_what_the_menu_and_chat_say_before_the_tab_list(self):
        tape, roll, at = commissions(), random.Random(3), 900
        for n in range(30):     # other widgets keep the same beat, a client tick or two off
            at += 3 * roll.randint(1, 3)
            tape.tab(at + roll.random() * 0.1, "Area: Dwarven Mines", "Stats:", f" Speed: {n}")
        found = analyze.findings([tape.session()])
        told = {(r["name"], r["first"]): r for r in found["told_before"]}
        self.assertIn(("Goblin Slayer", "menu Commissions"), told)
        self.assertLess(told[("Goblin Slayer", "menu Commissions")]["median_s"], 3.1)
        beat = next(r for r in found["rhythm"] if r["source"] == "tab list")
        self.assertEqual(3.0, beat["beat_s"])
        shown = next(r for r in found["reactions"] if r["what"] == "card mining.commissions")
        self.assertEqual(("tab_list", 0.0), (shown["after"], shown["median_s"]))

    def test_things_that_just_happen_at_the_same_time_are_no_lead(self):
        tape, roll = Tape(), random.Random(5)
        for n in range(40):
            tape.tab(n * 10, "Minions:", f" 1x Lily Pad XI: {n}")
            tape.chat(roll.random() * 400, "You sold a Rotten Flesh!")
        self.assertEqual([], analyze.findings([tape.session()])["leads"])

    def test_a_regular_answer_is_a_lead(self):
        tape, roll = Tape(), random.Random(6)
        for n in range(12):
            at = n * 60 + roll.random() * 20
            tape.tab(max(0, at - 5), "Forge:", " 1) EMPTY")
            tape.chat(at, "You started forging a Refined Mithril!")
            tape.tab(at + 2, "Forge:", " 1) Refined Mithril: 6h")
        leads = analyze.findings([tape.session()])["leads"]
        self.assertTrue(any(r["first"].startswith("chat You started forging") and "Refined Mithril" in r["then"]
                            and r["median_s"] == 2 for r in leads), leads)

    def test_names_and_player_chat_stay_out(self):
        tape = commissions()
        tape.tab(1, "Players (2)", "[123] Somebody_1 ⚚", "Info", "Area: Dwarven Mines")
        for n in range(5):
            tape.chat(30 + n * 50, "[MVP+] Somebody_1 found a Rare Thing!")
            tape.chat(31 + n * 50, "Party > [MVP+] Somebody_1: my secret words")
            tape.chat(32 + n * 50, "[200] ☘ [VIP] Another_One: my secret words")
        page = analyze.report(analyze.findings([tape.session()]))
        for word in ("Somebody_1", "Another_One", "secret"):
            self.assertNotIn(word, page)

    def test_names_the_tool_can_only_tell_by_their_place_stay_out_too(self):
        tape = commissions()
        for n in range(4):
            tape.tab(100 + n * 9, "Area: Hub", "Stats:", f" Speed: {n}", "Somebody_2 ⚚ 12")
            tape.add(100 + n * 9, "entities", **{"self": "Me"}, x=0, y=64, z=0, entities=[
                {"id": 50 + n * 3, "kind": "name_tag", "name": "Somebody_3's SLAYER BOSS", "x": 1, "y": 64, "z": 1},
                {"id": 51 + n * 3, "kind": "name_tag", "name": "From: Somebody_4", "x": 1, "y": 64, "z": 1},
                {"id": 52 + n * 3, "kind": "name_tag", "name": "✧1,234✧", "x": 1, "y": 64, "z": 1}])
        found = analyze.findings([tape.session()])
        self.assertNotIn("Somebody", json.dumps(found))
        self.assertEqual({"name_tag <player>'s SLAYER BOSS", "name_tag From: <player>"}, {s["what"] for s in found["spawns"]})

    def test_spawns_are_told_from_things_that_come_into_view(self):
        tape = Tape()
        tape.add(0, "location", serverName="mini1", serverType="SKYBLOCK", mode="mining_3")

        def mob(at, id_, name, x):
            tape.add(at, "entities", **{"self": "Me"}, x=0, y=64, z=0,
                     entities=[{"id": id_, "kind": "name_tag", "name": name, "x": x, "y": 64.0, "z": 0.0}])
        mob(1, 1, "[Lv5] Early Goblin 5/5❤", 5)      # was there when the player came
        mob(10, 2, "[Lv5] Goblin 5/5❤", 5)
        mob(20, 3, "[Lv5] Goblin 5/5❤", 5.5)
        mob(30, 4, "[Lv5] Goblin 5/5❤", 45)          # walked into view
        spawns = analyze.findings([tape.session()])["spawns"]
        self.assertEqual([("mining_3", 2, [[5, 64, 0, 2]])], [(s["island"], s["seen"], s["places"]) for s in spawns])

    def test_a_guide_without_a_way_is_a_wait(self):
        tape = Tape()
        for n in range(4):
            tape.add(n * 40, "guide", owner="mining.commission_route", steps=0, x=0, y=0, z=0)
            tape.add(n * 40 + 1.5, "guide", owner="mining.commission_route", steps=9, x=1, y=2, z=3)
            tape.add(n * 40 + 20, "guide", owner="", steps=0, x=0, y=0, z=0)
        waits = analyze.findings([tape.session()])["waits"]
        self.assertEqual(1.5, waits["guide line mining.commission_route: no way drawn"]["median_s"])

    def test_a_line_that_ends_because_the_player_is_there_is_no_wait(self):
        tape = Tape()
        for n in range(4):
            tape.add(n * 40, "guide", owner="mining.commission_route", steps=9, x=1, y=2, z=3)
            tape.add(n * 40 + 4, "pose", x=8, y=2, z=9)
            tape.add(n * 40 + 5, "guide", owner="mining.commission_route", steps=0, x=0, y=0, z=0)
        waits = analyze.findings([tape.session()])["waits"]
        self.assertNotIn("guide line mining.commission_route: no way drawn", waits)

    def test_reads_a_capture_that_a_crash_cut_off(self):
        with tempfile.TemporaryDirectory() as folder:
            whole = b"".join(json.dumps(f).encode() + b"\n" for f in commissions(count=40).lines)
            packed = gzip.compress(whole)
            file = Path(folder) / "2026-12-29_16-00-00.jsonl.gz"
            file.write_bytes(packed[:len(packed) * 2 // 3])
            self.assertGreater(len(analyze.read(file)), 40)
            with contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(0, analyze.main([str(file)]))
            self.assertEqual(2, len(list((Path(folder) / "findings").iterdir())))


if __name__ == "__main__":
    unittest.main()
