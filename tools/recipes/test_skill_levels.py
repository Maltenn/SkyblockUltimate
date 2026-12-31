import runpy
import unittest
from pathlib import Path

module = runpy.run_path(str(Path(__file__).with_name("build_skill_levels.py")))
levels, wisdom = module["levels"], module["wisdom"]


def skill(coins="+1,000 Coins", first=50):
    return {"levels": [{"level": n, "totalExpRequired": float(first * n), "unlocks": ["+1 Health", coins]} for n in range(1, 61)]}


class SkillLevelsTest(unittest.TestCase):
    def test_totals_become_steps(self):
        self.assertEqual(levels({"ALCHEMY": skill(), "CARPENTRY": skill()}), [(50, 1000)] * 50)

    def test_what_does_not_fit_stops_the_build(self):
        for other in (skill(first=60), skill(coins="+1 Coin")):
            with self.assertRaises(ValueError):
                levels({"ALCHEMY": skill(), "CARPENTRY": other})

    def test_cookie_lore(self):
        self.assertEqual(wisdom(["§7Consume", "§8‣ §3+25☯ §7on all §3Wisdom §7stats"]), 25)
        with self.assertRaises(ValueError):
            wisdom(["§7Consume"])


if __name__ == "__main__":
    unittest.main()
