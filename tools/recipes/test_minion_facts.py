import runpy
import unittest
from pathlib import Path

build = runpy.run_path(str(Path(__file__).with_name("build_minion_facts.py")))
MODULE = """
\tCow = {
\t\tcategory = 'Farming',
\t\titems = {
\t\t\t{ item = 'Raw Beef', avg = 1 },
\t\t\t{ item = 'Leather', avg = 0.5*2 },
\t\t\t{ item = 'Coal', avg = 1, condition = 'Auto Smelter' },
\t\t},
\t\tsc3000 = {
\t\t\t{ item = 'Enchanted Raw Beef', avg = 1, from = { item = 'Raw Beef', num = 160 } },
\t\t},
\t},
"""


class MinionFactsTest(unittest.TestCase):
    def test_what_needs_an_upgrade_is_no_drop(self):
        table = build["minions"](MODULE)["Cow"]
        self.assertEqual({"Raw Beef": 1, "Leather": 1}, build["items"](table))
        self.assertEqual([("Raw Beef", "Enchanted Raw Beef", 160)], build["compacted"](table))

    def test_boosts_from_their_lore(self):
        self.assertEqual((25, 1, 0), build["boost"]("Increases the speed of your minion by 25%! Unlimited Duration!"))
        self.assertEqual((0, 3, 3), build["boost"]("Increases the amount of resources created by 3x for 3 hours!"))
        with self.assertRaises(ValueError):
            build["boost"]("Smells good")


if __name__ == "__main__":
    unittest.main()
