import runpy
import unittest
from pathlib import Path

build = runpy.run_path(str(Path(__file__).with_name("build_accessories.py")))["build"]


class AccessoriesTest(unittest.TestCase):
    def test_repeated_base(self):
        catalog = dict(items=[dict(id=i, category="HATCESSORY") for i in "AB"], lastUpdated=1)
        rows = [["crafting", ["B", 1], [["A", 2, 0], ["A", 2, 1]], 0]]
        result = build(dict(notice="MIT", recipes=rows), catalog)
        self.assertEqual(result["edges"][0][-1], [])
        self.assertEqual(result["extraCopies"], {"A>B": 3})

    def test_filter_and_sort(self):
        catalog = dict(items=[dict(id=i, category="ACCESSORY") for i in "ABC"], lastUpdated=1)
        rows = [["forge", [b, 1], [[a, 1], ["X", 3]], 10] for a, b in ("BC", "AX", "XA", "AB")]
        for order in (rows, rows[::-1]):
            result = build(dict(notice="MIT", recipes=order), catalog)
            self.assertEqual(result["edges"], [[a, b, "forge", 10, [["X", 3]]] for a, b in ("AB", "BC")])

    def test_earned_steps_and_unlocks(self):
        catalog = dict(items=[dict(id=i, name="\u00a7a" + i, category="ACCESSORY") for i in "ABCXY"], lastUpdated=1)
        rows = [["crafting", ["B", 1], [["A", 1]], 0]]
        upgrades = dict(A=["B", "C"], B=["C"], X=["Y"], Y=["X"], GONE=["A"])
        sections = dict(collections=dict(MINING=dict(name="Mining", items=dict(COAL=dict(name="Coal", tiers=[
            dict(tier=3, amountRequired=250, unlocks=["B Recipe", "+4 SkyBlock XP"])])))))
        result = build(dict(notice="MIT", recipes=rows), catalog, sections, upgrades)
        self.assertEqual(result["edges"], [["A", "B", "crafting", 0, []], ["B", "C", "other", 0, []], ["Y", "X", "other", 0, []]])
        self.assertEqual(result["unlocks"], dict(B=["Coal", "Mining", 3, 250]))


if __name__ == "__main__":
    unittest.main()
