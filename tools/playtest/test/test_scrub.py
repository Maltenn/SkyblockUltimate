"""Tests for tools/scrub_recording.py: python -m unittest discover tools/playtest/test"""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRUB = Path(__file__).resolve().parents[2] / "scrub_recording.py"
ALEX = "3f2b8c1e-7a4d-4e6f-9b0c-1d2e3f4a5b6c"
SAM = "9e8d7c6b-5a49-4838-a727-161514131211"


def text(plain):
    return {"plain": plain, "formatted": plain}


def tag(name):
    return {"id": 4, "kind": "name_tag", "name": name, "x": 0, "y": 0, "z": 0}


FACTS = [
    ("chat", {"text": text("[MVP+] Alexander_1: hi"), "actionBar": False, "hover": ["Click to message Alexander_1"]}),
    ("title", {"text": text("Alexander_1 was caught"), "subtitle": True}),
    ("party_info", {"inParty": True, "members": [{"uuid": ALEX, "role": "LEADER", "self": False},
                                                 {"uuid": SAM, "role": "MEMBER", "self": True}]}),
    ("party_info", {"inParty": True, "members": [{"uuid": ALEX, "role": "LEADER", "self": False}]}),
    ("entities", {"self": "Alexander_1", "x": 0, "y": 0, "z": 0, "entities": [tag("Spawned by: Alexander_1")]}),
]


class ScrubTest(unittest.TestCase):
    def test_no_fact_keeps_a_name_or_an_account_id(self):
        with tempfile.TemporaryDirectory() as folder:
            source, target = Path(folder) / "raw.jsonl", Path(folder) / "out.jsonl"
            source.write_text("".join(json.dumps({"tick": 1, "type": t, "fact": f}) + "\n" for t, f in FACTS), encoding="utf-8")
            subprocess.run([sys.executable, str(SCRUB), str(source), str(target)], check=True, capture_output=True)
            out = target.read_text(encoding="utf-8")
        for secret in ("Alexander_1", ALEX, SAM):
            self.assertNotIn(secret, out)
        facts = [json.loads(line)["fact"] for line in out.splitlines()]
        first, second = facts[2]["members"]
        self.assertNotEqual(first["uuid"], second["uuid"])
        self.assertEqual(first["uuid"], facts[3]["members"][0]["uuid"])
        self.assertEqual("Player1", facts[4]["self"])

    def test_menu_lines_that_name_a_player_without_a_rank(self):
        lore = [["Cactus IX", "Co-op Contributions:", "[MVP+] Player15: 1.4M", "Contrib_1: 0", "", "Total: 5"],
                ["Profile: Mango", "Co-op with 2 players:", " - Member_1", " - Member_2", "+ 1 ex-member"],
                ["Bank", "- 5,000, 3 days ago by Banker_1"], ["Pet", "Seller: Seller_1"], ["Owner_1's Museum"]]
        items = [{"slot": i, "name": text(page[0]), "lore": [text(line) for line in page[1:]]} for i, page in enumerate(lore)]
        with tempfile.TemporaryDirectory() as folder:
            source, target = Path(folder) / "raw.jsonl", Path(folder) / "out.jsonl"
            source.write_text(json.dumps({"tick": 1, "type": "menu_contents", "fact": {"items": items}}) + "\n", encoding="utf-8")
            subprocess.run([sys.executable, str(SCRUB), str(source), str(target)], check=True, capture_output=True)
            out = target.read_text(encoding="utf-8")
        self.assertNotRegex(out, r"(Contrib|Member|Banker|Seller|Owner)_\d")
        for kept in ("Player15: 1.4M", "Total: 5", "Profile: Mango", "+ 1 ex-member"):
            self.assertIn(kept, out)

    def scrub(self, facts):
        with tempfile.TemporaryDirectory() as folder:
            source, target = Path(folder) / "raw.jsonl", Path(folder) / "out.jsonl"
            source.write_text("".join(json.dumps({"tick": 1, "type": t, "fact": f}) + "\n" for t, f in facts), encoding="utf-8")
            subprocess.run([sys.executable, str(SCRUB), str(source), str(target)], check=True, capture_output=True)
            return target.read_text(encoding="utf-8")

    def test_co_op_partners_under_the_mouse(self):
        out = self.scrub([("chat", {"text": text("You are playing on profile: Mango (Co-op)"), "actionBar": False,
                                    "hover": ["Co-op partners:\n- [MVP+] Ranked_1\n- Plain_1"]})])
        self.assertNotRegex(out, r"(Ranked|Plain)_1")
        self.assertIn("profile: Mango (Co-op)", out)

    def test_lines_that_name_a_player_without_a_rank(self):
        chat = [" ☠ Fallen_1 was killed by Zombie.", "[Auction] Winner_1 bought Aspect of the End for 5 coins!",
                "Friend > Friend_1 joined.", "Guild > Guild_1 left.", "You need the [VIP] rank to do this, not a low rank"]
        facts = [("chat", {"text": text(line), "actionBar": False}) for line in chat]
        lore = [text("Purchased by: Buyer_1"), text("Item sold to Trader_1")]
        facts.append(("menu_contents", {"items": [{"slot": 1, "name": text("Bow"), "lore": lore}]}))
        facts.append(("entities", {"self": "Me_1", "x": 0, "y": 0, "z": 0,
                                   "entities": [tag("Spawned by: Spawner_1"), tag("§cSlayer_1's SLAYER BOSS")]}))
        out = self.scrub(facts)
        self.assertNotRegex(out, r"(Fallen|Winner|Friend|Guild|Buyer|Trader|Spawner|Slayer)_1")
        self.assertIn("[VIP] rank to do this, not a low rank", out)

    def test_players_and_map_heads_of_a_silent_recording(self):
        person = {"name": "Nearby_1", "x": 1, "y": 2, "z": 3, "yaw": 0, "held": "STICK"}
        mark = {"type": "player", "x": 1, "y": 2, "rotation": 0, "name": "Mapped_1"}
        out = self.scrub([("people", {"players": [person]}), ("dungeon_map", {"id": 1, "colors": "eJ/m12A/zz==", "marks": [mark]})])
        self.assertNotRegex(out, r"(Nearby|Mapped)_1")
        self.assertIn("eJ/m12A/zz==", out)

    def test_server_ids_become_made_up_ones(self):
        line = {"plain": "01/02/26 m987ZX 10,-20", "formatted": "§701/02/26 §8m98§87ZX §810,-20"}
        facts = [("location", {"serverName": "mini987ZX", "serverType": "SKYBLOCK", "mode": "dungeon", "map": "Dungeon"}),
                 ("scoreboard", {"title": text("SKYBLOCK"), "lines": [line, {"plain": "3 left", "formatted": "§m3AB§r left"}]}),
                 ("chat", {"text": text("Sending to server mini654YW..."), "actionBar": False}),
                 ("chat", {"text": text("Floor M7 took 11m 28s"), "actionBar": False})]
        out = self.scrub(facts)
        self.assertNotRegex(out.replace("§8", ""), "987ZX|654YW")
        read = [json.loads(row)["fact"] for row in out.splitlines()]
        self.assertEqual("mini", read[0]["serverName"][:4])
        # The same server in every place, another one stays another one.
        ids = read[0]["serverName"][4:]
        self.assertIn(f" m{ids} 10,-20", read[1]["lines"][0]["plain"])
        self.assertNotIn(f"mini{ids}.", read[2]["text"]["plain"])
        self.assertEqual("§m3AB§r left", read[1]["lines"][1]["formatted"])
        self.assertEqual("Floor M7 took 11m 28s", read[3]["text"]["plain"])
        # A scrubbed recording can go through again.
        self.assertEqual(read, [json.loads(row)["fact"] for row in self.scrub([(t, f) for (t, _), f in zip(facts, read)]).splitlines()])


if __name__ == "__main__":
    unittest.main()
