"""Run with python3 -I tools/recipes/test_recipes.py."""
from pathlib import Path
import runpy
import unittest

script = runpy.run_path(str(Path(__file__).with_name("build_recipes.py")))


class MappingTest(unittest.TestCase):
    def test_keys(self):
        shards = {"ATTRIBUTE_SHARD_HUNTER;1": "SHARD_SEA_ARCHER"}
        for raw, key in [("ENCHANTMENT_SHARPNESS_5", "ENCHANTMENT_SHARPNESS_5"),
                         ("GROWTH;7", "ENCHANTMENT_GROWTH_7"),
                         ("ATTRIBUTE_SHARD_HUNTER;1", "SHARD_SEA_ARCHER"), ("FROG;1", "FROG;1"),
                         ("INK_SACK-3", "INK_SACK:3"), ("SKYBLOCK_PELT", "SKYBLOCK_PELT")]:
            name, count = script["stack"](raw + ":2.0")
            self.assertEqual((script["price_key"](name, {"GROWTH;7"}, shards), count), (key, 2))

    def test_shop(self):
        row = script["convert"]({"displayname": "§aMerchant"},
                                {"result": "INK_SACK-3:1", "cost": ["SKYBLOCK_COIN:4.5"]}, "npc_shop")
        self.assertEqual(row[1:6], [["INK_SACK:3", 2], [], 9, None, "Merchant"])

    def test_fixes(self):
        fix = script["fix"]
        belt = ["forge", ["MITHRIL_BELT", 1], [["ENCHANTED_MITHRIL", 3, 0]], 0, 3600, None, None]
        now = [["ENCHANTED_MITHRIL", 3, 0], ["SPECKLED_BELT", 1, 1]]
        self.assertEqual(fix(belt)[2], now)
        self.assertEqual(fix(belt)[2], now)  # NEU may add the piece itself one day
        sack = ["npc_shop", ["BEGINNER_FISHING_SACK", 1], [], 250, None, None, None]
        self.assertEqual(fix(sack)[3], 100)


if __name__ == "__main__":
    unittest.main()
