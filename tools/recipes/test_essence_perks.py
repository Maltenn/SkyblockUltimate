import runpy
import unittest
from pathlib import Path

build = runpy.run_path(str(Path(__file__).with_name("build_essence_perks.py")))["build"]


class EssencePerksTest(unittest.TestCase):
    def test_one_sorted_row_for_each_perk(self):
        rows = build({"ESSENCE_ICE": {"b": {"name": "Drake Piper", "costs": [2000]},
                                      "a": {"name": "Cold Efficiency", "costs": [1000, 1500]}}})
        self.assertEqual(rows, ["ICE\tCold Efficiency\t1000,1500", "ICE\tDrake Piper\t2000"])

    def test_unreadable_data_stops_the_build(self):
        for perk in ({"name": "", "costs": [1]}, {"name": "A", "costs": []}, {"name": "A", "costs": [0]},
                     {"name": "A", "costs": ["1"]}):
            with self.assertRaises(ValueError):
                build({"ESSENCE_ICE": {"a": perk}})
        with self.assertRaises(ValueError):
            build({"ICE": {}})
        with self.assertRaises(ValueError):
            build({"ESSENCE_ICE": {"a": {"name": "A", "costs": [1]}, "b": {"name": "a", "costs": [1]}}})


if __name__ == "__main__":
    unittest.main()
