"""Tests for tools/playtest/frames.py: python -m unittest discover tools/playtest/test"""
import datetime as dt
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import frames  # noqa: E402
import report  # noqa: E402


def local_ms(*parts):
    return dt.datetime(*parts).astimezone().timestamp() * 1000


class StartFromName(unittest.TestCase):
    def test_obs_game_bar_and_snipping_tool_names(self):
        want = local_ms(2026, 12, 17, 15, 8, 49)
        for name in ("2026-12-17 15-08-49.mp4", "Minecraft 2026-12-17 15-08-49.mp4",
                     "Screen Recording 2026-12-17 150849.mp4", "2026-12-17_15.08.49.mkv"):
            self.assertEqual(want, frames.start_from_name(name), name)

    def test_no_time_in_name(self):
        self.assertIsNone(frames.start_from_name("playtest.mp4"))
        self.assertIsNone(frames.start_from_name("2026-13-45 99-99-99.mp4"))


class Plan(unittest.TestCase):
    T0 = 1_766_000_000_000

    def ev(self, kind, second, **fields):
        return {"type": kind, "wall": self.T0 + int(second * 1000), **fields}

    def test_frames_follow_steps_and_flags(self):
        events = [
            self.ev("session", 0),
            self.ev("step", 10, step="hub.a", title="A", judge=["Number matches"]),
            self.ev("mark", 14, note="wrong"),
            self.ev("left", 20, step="hub.a", how="done"),
            self.ev("step", 20, step="hub.b", title="B"),
            self.ev("left", 200, step="hub.b", how="done"),
            self.ev("step", 200, step="hub.c", title="C"),
            self.ev("end", 210),
        ]
        spans = report.intervals(events)
        marks = [e for e in events if e["type"] == "mark"]
        # Video started 5 s after the session and is 100 s long.
        steps = frames.plan(spans, marks, self.T0 + 5000, 100.0, 2.0)
        a, b, c = steps
        self.assertTrue(a["in_video"])
        self.assertEqual((5.0, 15.0), (a["begin"], a["finish"]))
        self.assertEqual([6.0, 8.0, 10.0, 12.0, 14.0], a["times"])
        self.assertEqual(1, len(a["marks"]))
        self.assertEqual([8.0, 9.0, 10.0], a["marks"][0]["times"])
        self.assertEqual("wrong", a["marks"][0]["note"])
        self.assertEqual(100.0, b["finish"])  # cut at the end of the video
        self.assertFalse(c["in_video"])

    def test_short_step_still_gets_one_frame(self):
        spans = [{"step": "x", "start": self.T0, "end": self.T0 + 400}]
        steps = frames.plan(spans, [], self.T0, 10.0, 2.0)
        self.assertEqual(1, len(steps[0]["times"]))

    def test_frame_names_sort_by_step(self):
        self.assertEqual("03_hub.tooltips_01-05.jpg", frames.frame_name(3, "hub.tooltips", 65.2))


if __name__ == "__main__":
    unittest.main()
