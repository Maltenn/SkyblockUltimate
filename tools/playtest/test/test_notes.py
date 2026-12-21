"""Tests for tools/playtest/notes.py: python -m unittest discover tools/playtest/test"""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import notes  # noqa: E402


class Notes(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.folder = Path(self.temp.name)

    def note(self, name, wall, **fields):
        note = {"format": 1, "text": "too loud", "about": [], "wall": wall, "where": {"island": "hub"},
                "cards": [], "alerts": [], "session": {"tick": "5"}, **fields}
        (self.folder / f"{name}.json").write_text(json.dumps(note), encoding="utf-8")
        (self.folder / f"{name}.png").write_bytes(b"png")
        chat = {"tick": 1, "type": "chat", "fact": {"text": {"plain": "You caught a fish"}, "actionBar": False}}
        bar = {"tick": 2, "type": "chat", "fact": {"text": {"plain": "100 HP"}, "actionBar": True}}
        (self.folder / f"{name}.jsonl").write_text(json.dumps(chat) + "\n" + json.dumps(bar) + "\n", encoding="utf-8")

    def test_lists_notes_in_order_with_the_code_behind_them(self):
        self.note("b", 2, text="second")
        self.note("a", 1, about=["garden.pests"],
                  alerts=[{"feature": "garden.pests", "kind": "banner", "text": "Pest!", "seconds_ago": 3}],
                  cards=[{"card": "garden.pests.panel", "text": "Pests", "shown_seconds_ago": 40, "hidden_seconds_ago": 2}])
        text = notes.markdown(notes.read_notes([self.folder]), {"garden.pests": "features/garden/Pests.java"})
        self.assertLess(text.index("## a: too loud"), text.index("## b: second"))
        self.assertIn("**points at:** `garden.pests` (features/garden/Pests.java)", text)
        self.assertIn('alert 3 s before: banner "Pest!" from `garden.pests`', text)
        self.assertIn("card `garden.pests.panel` (features/garden/Pests.java), gone for 2 s: Pests", text)
        self.assertIn("  - You caught a fish", text)
        self.assertNotIn("100 HP", text)

    def test_done_moves_the_whole_note_away(self):
        self.note("a", 1)
        self.note("b", 2)
        self.assertEqual(0, notes.main(["done", "a", "--why", "PR 1", "--notes", str(self.folder)]))
        self.assertEqual(["b"], [n["id"] for n in notes.read_notes([self.folder])])
        self.assertEqual({"a.done.txt", "a.json", "a.jsonl", "a.png"},
                         {f.name for f in (self.folder / "done").iterdir()})

    def test_done_with_an_unknown_id_moves_nothing(self):
        self.note("a", 1)
        with self.assertRaises(SystemExit):
            notes.main(["done", "a", "nope", "--notes", str(self.folder)])
        self.assertTrue((self.folder / "a.json").is_file())

    def test_finds_the_features_in_this_repository(self):
        files = notes.feature_files()
        self.assertGreater(len(files), 100)
        self.assertTrue(notes.source_of("dungeons.croesus.panel", files).endswith("Croesus.java"))


if __name__ == "__main__":
    unittest.main()
