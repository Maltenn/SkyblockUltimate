import unittest
from build_tool_parts import row


class ToolPartsTest(unittest.TestCase):
    def test_motor_is_not_an_engine(self):
        self.assertIsNone(row(dict(displayname="Drill Motor", internalname="DRILL_ENGINE", lore=["RARE"])))

    def test_stats_and_single_forge_step(self):
        item = dict(displayname="\u00a79Mithril-Plated Drill Engine", internalname="MITHRIL_DRILL_ENGINE",
                    lore=["\u00a78Drill Part", "+75\ue015 Mining Speed", "+5\ue053 Mining Fortune",
                          "Put this item in the Drill Engine", "slot of a Drill at a Drill Mechanic!",
                          "Requires Heart of the Mountain Tier 3."],
                    recipes=[dict(type="forge", count=1, overrideOutputId="MITHRIL_DRILL_ENGINE",
                                  inputs=["DRILL_ENGINE:2.0", "MITHRIL_PLATE:1"])])
        self.assertEqual(row(item).split("\t")[3:], ["HotM 3", "mining_speed:75,mining_fortune:5",
                                                     "DRILL_ENGINE:2,MITHRIL_PLATE:1"])
        item["recipes"][0]["inputs"] = ["DRILL_ENGINE:0.5"]
        with self.assertRaises(ValueError):
            row(item)

    def test_line(self):
        lore = ["Grants +10\ue00c Fishing Speed.", "apply this Line to a Fishing Rod.", "Requires Fishing Skill 5."]
        self.assertEqual(row(dict(displayname="Speedy Line", internalname="SPEEDY_LINE", lore=lore)),
                         "SPEEDY_LINE\tLine\tSpeedy Line\tFishing 5\tfishing_speed:10\t-")
