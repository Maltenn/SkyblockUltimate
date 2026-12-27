import runpy
import unittest
from pathlib import Path

module = runpy.run_path(str(Path(__file__).with_name("build_reforges.py")))
build = module["build"]


class ReforgesTest(unittest.TestCase):
    def test_rows(self):
        basics = {"Odd": {"reforgeName": "Odd", "itemTypes": "SWORD/ROD",
                          "reforgeStats": {"COMMON": {"crit_chance": 10.0}, "RARE": {"crit_chance": 15.0, "speed": 0.0}}}}
        stones = {"HASHBROWN": {"reforgeName": "Deep Fried", "itemTypes": "FARMING_TOOL", "reforgeStats": {"DIVINE": {"speed": 0.5}}},
                  "WARP": {"reforgeName": "Warped", "itemTypes": {"internalName": ["B", "A"]}, "reforgeStats": {"RARE": {"speed": 1}}}}
        items = {"HASHBROWN": {"displayname": "\u00a75Hashbrown", "lore": []},
                 "WARP": {"displayname": "Warped Stone", "lore": ["\u00a74\u2763 \u00a7cRequires \u00a7aMining Skill 26\u00a7c."]}}
        self.assertEqual(build(basics, stones, items), [
            "deep_fried\tDeep Fried\thoe\tHashbrown\t\t\t\t\t\t\t\tspeed=0.5",
            "odd\tOdd\tsword|rod\t\t\tcrit_chance=10\t\tcrit_chance=15\t\t\t\t",
            "warped\tWarped\tids:A|B\tWarped Stone\t26\t\t\tspeed=1\t\t\t\t"])

    def test_ids_as_the_game_writes_them(self):
        stones = {"ODDITY": {"reforgeName": "Geometric", "reforgeStats": {"RARE": {"speed": 1}},
                             "itemTypes": {"internalName": ["FROGGLES", "DIAMOND_FROGGLES", "GOLDEN_FROGGLES", "SILVER_FROGGLES"]}}}
        items = {"ODDITY": {"displayname": "Geometric Oddity", "lore": []}}
        self.assertEqual(build({}, stones, items)[0].split("\t")[2],
                         "ids:FROGGLES|FROGGLES_DIAMOND|FROGGLES_GOLD|FROGGLES_SILVER")

    def test_unknown_rarities_stop_the_build(self):
        with self.assertRaises(ValueError):
            build({"X": {"reforgeName": "X", "itemTypes": "BOW", "reforgeStats": {"SHINY": {"speed": 1}}}}, {}, {})


if __name__ == "__main__":
    unittest.main()
