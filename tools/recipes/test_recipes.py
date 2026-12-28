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
        self.assertEqual(fix(["npc_shop", ["ABIPHONE_BASIC", 1], [], 5000, None, None, None])[3], 100_000)
        for pet in ("GOLEM;0", "COPPER_GOLEM;0"):
            for part in ("GOLEMHEART_CHAMBER", "GOLEMHEART"):  # NEU's name, and once NEU has it right
                row = fix(["npc_shop", [pet, 1], [["REFINED_MITHRIL", 1, 0], [part, 1, 1]], 0, None, None, None])
                self.assertEqual(row[2], [["REFINED_MITHRIL", 1, 0], ["GOLEMHEART", 1, 1]])

    def test_kat(self):
        for pet, old, now in (("SILVERFISH;2", 1000, 2500), ("ZOMBIE;2", 1000, 2500), ("ZOMBIE;3", 2500, 5000),
                              ("ZOMBIE;4", 5000, 10000), ("CHICKEN;2", 2500, 2500)):
            self.assertEqual(script["fix"](["katgrade", [pet, 1], [], old, 20, None, None])[3], now)

    def test_gone(self):
        gone = script["gone"]
        self.assertTrue(gone(["crafting", ["FISHING_GENERATOR_4", 1]]))
        self.assertTrue(gone(["forge", ["CRYSTAL_HOLLOWS_TRAVEL_SCROLL", 1]]))
        self.assertFalse(gone(["crafting", ["COD_GENERATOR_4", 1]]))

    def test_hotm(self):
        hotm = script["hotm"]
        self.assertEqual(hotm({"crafttext": "Requires: Umber VI & HotM 7"}, "UMBER_KEY"), "Needs HotM 7")
        self.assertEqual(hotm({"crafttext": "Requires: HotM 2"}, "GOLDEN_PLATE"), "Needs HotM 3")
        self.assertEqual(hotm({}, "PRECURSOR_DRONE;4"), "Needs HotM 4")
        self.assertIsNone(hotm({"crafttext": ""}, "SOMETHING_NEW"))


if __name__ == "__main__":
    unittest.main()
