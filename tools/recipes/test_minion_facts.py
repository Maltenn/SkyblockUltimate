import runpy
import unittest
from pathlib import Path

build = runpy.run_path(str(Path(__file__).with_name("build_minion_facts.py")))


class MinionFactsTest(unittest.TestCase):
    def test_a_mobs_chance_is_an_average(self):
        mob = {"internalname": "ZOMBIE", "recipes": [
            {"type": "drops", "level": 1, "drops": [{"id": "ROTTEN_FLESH", "chance": "100%"}, {"id": "CARROT_ITEM", "chance": "2.5%"}]},
            {"type": "drops", "level": 9, "drops": [{"id": "ROTTEN_FLESH:2", "chance": "100%"}, {"id": "HELMET"}]}]}
        self.assertEqual(0.025, build["chance"](mob, None, "CARROT_ITEM"))
        self.assertEqual(2, build["chance"](mob, 9, "ROTTEN_FLESH"))
        with self.assertRaises(ValueError):  # listed without a number
            build["chance"](mob, 9, "HELMET")

    def test_a_compactor_goes_on_to_the_last_form(self):
        made_of = {"COAL": [("ENCHANTED_COAL", 160)], "ENCHANTED_COAL": [("ENCHANTED_COAL_BLOCK", 160)],
                   "WHEAT": [("ENCHANTED_BREAD", 60), ("ENCHANTED_WHEAT", 160)]}
        self.assertEqual({"ENCHANTED_COAL": ("COAL", 160), "ENCHANTED_COAL_BLOCK": ("ENCHANTED_COAL", 160),
                          "ENCHANTED_WHEAT": ("WHEAT", 160)}, build["forms_of"](made_of, ["COAL", "WHEAT"]))
        with self.assertRaises(ValueError):
            build["forms_of"]({"COAL": [("A", 1), ("B", 2)]}, ["COAL"])

    def test_no_minion_twice(self):
        facts = [(minion, item) for minion, item, *_ in build["FACTS"]]
        self.assertEqual(len(facts), len(set(facts)))
        self.assertFalse(set(build["UNKNOWN"]) & {*build["RULES"], *build["MOBS"], *dict(facts)})

    def test_boosts_from_their_lore(self):
        self.assertEqual((25, 1, 0), build["boost"]("Increases the speed of your minion by 25%! Unlimited Duration!"))
        self.assertEqual((0, 3, 3), build["boost"]("Increases the amount of resources created by 3x for 3 hours!"))
        with self.assertRaises(ValueError):
            build["boost"]("Smells good")


if __name__ == "__main__":
    unittest.main()
