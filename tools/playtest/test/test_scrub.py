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


if __name__ == "__main__":
    unittest.main()
