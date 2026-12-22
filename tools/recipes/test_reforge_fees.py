import runpy
import unittest
from pathlib import Path

module = runpy.run_path(str(Path(__file__).with_name("build_reforge_fees.py")))
build = module["build"]


def stone(name, costs, modifier=None):
    return {"reforgeName": name, "reforgeCosts": costs, **({"nbtModifier": modifier} if modifier else {})}


class ReforgeFeesTest(unittest.TestCase):
    def test_listed_modifier_wins_and_flat_fees_shrink(self):
        rows = build({"GEODE": stone("Hyper", {"RARE": 5, "EPIC": 5}, "warped"),
                      "PAN": stone("Deep Fried", {"EPIC": 9, "RARE": 7})}, str.title)
        self.assertEqual(rows, ["deep fried|deep_fried\tDeep Fried\tPAN\tPan\tRARE=7,EPIC=9",
                                "warped\tHyper\tGEODE\tGeode\t5"])

    def test_two_stones_never_share_a_modifier(self):
        with self.assertRaises(ValueError):
            build({"A": stone("Warped", {"RARE": 1}), "B": stone("Hyper", {"RARE": 1}, "warped")}, str)

    def test_unknown_costs_stop_the_build(self):
        for costs in ({}, {"RARE": -1}, {"SHINY": 1}, {"RARE": "1"}):
            with self.assertRaises(ValueError):
                build({"A": stone("X", costs)}, str)


if __name__ == "__main__":
    unittest.main()
