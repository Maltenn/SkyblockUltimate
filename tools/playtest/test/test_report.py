"""Tests for tools/playtest/report.py: python -m unittest discover tools/playtest/test"""
import json
import sys
import tempfile
import types
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import report  # noqa: E402

T0 = 1_766_000_000_000


def ev(kind, second, **fields):
    return {"type": kind, "wall": T0 + int(second * 1000), "tick": int(second * 20), **fields}


EVENTS = [
    ev("session", 0, recording="2026-12-17_20-00-00.jsonl", scope="garden", steps=3),
    {"type": "mic", "wall": T0 + 500, "state": "on", "file": "2026-12-17_20-00-00.wav", "rate": 16000},
    ev("step", 1, step="garden.arrive", title="Garden overview", area="garden", judge=["Clear?"],
       features=["farm-plot"]),
    ev("captured", 5, key="sidebar.copper", hint="Copper in the sidebar"),
    ev("left", 30, step="garden.arrive", how="done"),
    ev("step", 30, step="garden.farm", title="Farm a crop", area="garden", judge=[], features=[]),
    ev("mark", 40, note="bps jumps"),
    ev("left", 60, step="garden.farm", how="back"),
    ev("step", 60, step="garden.arrive", title="Garden overview", area="garden"),
    ev("left", 70, step="garden.arrive", how="done"),
    ev("end", 75, reason="player"),
]


class ReportTest(unittest.TestCase):
    def test_intervals_follow_steps_and_back(self):
        spans = report.intervals(EVENTS)
        self.assertEqual([s["step"] for s in spans], ["garden.arrive", "garden.farm", "garden.arrive"])
        self.assertEqual(spans[1]["how"], "back")
        self.assertEqual(report.step_at(spans, T0 + 45_000), "garden.farm")
        self.assertEqual(report.step_at(spans, T0 + 72_000), report.OUTSIDE)

    def test_speech_marks_and_captures_land_on_their_step(self):
        speech = [{"wall": T0 + 10_000, "text": "plot labels look good"},
                  {"wall": T0 + 45_000, "text": "the rate is too jumpy"},
                  {"wall": T0 + 65_000, "text": "back here, visitors fine"},
                  {"wall": T0 + 73_000, "text": "done for now"}]
        route = {"garden.pests": {"title": "Pests", "area": "garden", "optional": True, "judge": [], "features": []},
                 "hub.hud": {"title": "Everyday HUD", "area": "hub", "optional": False, "judge": [], "features": []}}
        r = report.build(EVENTS, speech, route)
        by = {s["step"]: s for s in r["steps"]}
        self.assertEqual([x["text"] for x in by["garden.arrive"]["speech"]],
                         ["plot labels look good", "back here, visitors fine"])
        self.assertEqual(by["garden.arrive"]["seconds"], 39)
        self.assertEqual(by["garden.arrive"]["captured"], ["sidebar.copper"])
        self.assertEqual(by["garden.farm"]["marks"][0]["note"], "bps jumps")
        self.assertEqual(by[report.OUTSIDE]["speech"][0]["text"], "done for now")
        # Only the run's area counts as not visited.
        self.assertEqual([n["step"] for n in r["not_visited"]], ["garden.pests"])
        md = report.markdown(r)
        self.assertIn("## Farm a crop", md)
        self.assertIn("`00:45` the rate is too jumpy", md)
        self.assertIn("**✦ marked**: bps jumps", md)

    def test_end_to_end_with_a_ready_transcript(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            log = folder / "2026-12-17_20-00-00.playtest.jsonl"
            log.write_text("\n".join(json.dumps(e) for e in EVENTS) + "\n", encoding="utf-8")
            (folder / "2026-12-17_20-00-00.wav").write_bytes(b"")
            transcript = folder / "t.json"
            # Times are seconds from the start of the microphone file (wall T0 + 0.5 s).
            transcript.write_text(json.dumps({"segments": [{"start": 39, "end": 41, "text": " too fast "}]}))
            self.assertEqual(report.main([str(log), "--transcript", str(transcript),
                                          "--audio", str(folder / "2026-12-17_20-00-00.wav")]), 0)
            data = json.loads((folder / "2026-12-17_20-00-00.report.json").read_text(encoding="utf-8"))
            farm = next(s for s in data["steps"] if s["step"] == "garden.farm")
            self.assertEqual(farm["speech"][0]["text"], "too fast")
            self.assertEqual(farm["speech"][0]["at"], 40.5)

    def test_route_in_the_repository_loads(self):
        route = report.load_route()
        self.assertIn("garden.farm", route)
        self.assertEqual(route["garden.farm"]["area_name"], "Garden")

    def test_audio_start_reads_local_time(self):
        self.assertAlmostEqual(report.parse_start("2026-12-17T20:15:03+00:00"),
                               1797538503000, delta=1)

    def test_another_model_makes_a_new_transcript(self):
        class Model:
            def __init__(self, name, **_):
                self.name = name

            def transcribe(self, *_, **__):
                return [types.SimpleNamespace(start=0, end=1, text=self.name)], None

        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.dict(sys.modules, faster_whisper=types.SimpleNamespace(WhisperModel=Model)):
            audio = Path(folder) / "a.wav"
            audio.write_bytes(b"")
            self.assertEqual("small", report.transcribe(audio, "small", None)[0]["text"])
            self.assertEqual("medium", report.transcribe(audio, "medium", None)[0]["text"])


if __name__ == "__main__":
    unittest.main()
