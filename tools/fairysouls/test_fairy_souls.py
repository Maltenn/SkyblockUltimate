import json
from pathlib import Path
import tempfile
import unittest

from build_fairy_souls import OURS, build, write


class BundleTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.notice = "MIT License\n\nCopyright (c) 2020 Moulberry\nFixture terms"
        (self.root / "LICENSE").write_text(self.notice)
        (self.root / "constants").mkdir()

    def bundle(self, ours=None, **modes):
        (self.root / "constants/fairy_souls.json").write_text(json.dumps({"Max Souls": 5, **modes}))
        return build(self.root, "fixture", ours or {})

    def test_sorted(self):
        data = self.bundle(winter=[], hub=["2,3,4", "-1,2,3"])
        self.assertEqual(list(data["islands"]), ["hub", "winter"])
        credit = data["notice"]
        for part in ["NotEnoughUpdates-REPO", "commit fixture", "MIT License", "Copyright (c) 2020 Moulberry"]:
            self.assertIn(part, credit)
        self.assertEqual(data, dict(notice=credit, revision="fixture", max=5,
                                    islands=dict(hub=[[-1, 2, 3], [2, 3, 4]], winter=[])))

    def test_our_places(self):
        ours = {"foraging_1": [((1, 2, 3), (9, 9, 9))], "rift": [(None, (4, 5, 6))]}
        data = self.bundle(ours, foraging_1=["1,2,3", "50,60,70"])
        self.assertEqual(data["islands"], dict(foraging_1=[[9, 9, 9], [50, 60, 70]], rift=[[4, 5, 6]]))
        self.assertIn("our own guide", data["notice"])
        # The source corrected its place, or added the missing one: a person looks at it again.
        for modes in [dict(foraging_1=["10,9,8"]), dict(foraging_1=["1,2,3"], rift=["4,5,7"])]:
            with self.assertRaises(ValueError):
                self.bundle(ours, **modes)

    def test_the_real_places(self):
        self.assertEqual({mode: [new for _, new in rows] for mode, rows in OURS.items()},
                         {"foraging_1": [(-475, 100, -65)], "rift": [(253, 123, 90)]})

    def test_written_file(self):
        data = self.bundle(winter=[], hub=["2,3,4", "-1,2,3"])
        output = self.root / "out/fairy_souls.json"
        write(data, self.notice, output)
        self.assertEqual(json.loads(output.read_text(encoding="utf8")), data)
        self.assertEqual((self.root / "out/fairy_souls.LICENSE.txt").read_text(encoding="utf8"), self.notice)

    def test_license(self):
        (self.root / "LICENSE").write_text("other")
        with self.assertRaises(ValueError):
            self.bundle(hub=[])

    def test_coordinate(self):
        for invalid in ["2,3", "1,2,3.4", "1,500,1", None]:
            with self.assertRaises(ValueError):
                self.bundle(hub=[invalid])

    def test_unknown(self):
        with self.assertRaises(ValueError):
            self.bundle(unknown=[])

    def test_comment(self):
        plain = self.bundle(hub=["1,2,3"])
        self.assertEqual(self.bundle(hub=["1,2,3"], **{"//": "made-up remark"}), plain)
        for refused in [{"//": ["1,2,3"]}, {"///": "remark"}, {"_comment": "remark"}]:
            with self.assertRaises(ValueError):
                self.bundle(hub=[], **refused)


if __name__ == "__main__":
    unittest.main()
