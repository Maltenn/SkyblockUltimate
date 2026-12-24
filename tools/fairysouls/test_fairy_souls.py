import json
from pathlib import Path
import tempfile
import unittest

from build_fairy_souls import build, write


class BundleTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.notice = "MIT License\n\nCopyright (c) 2020 Moulberry\nFixture terms"
        (self.root / "LICENSE").write_text(self.notice)
        (self.root / "constants").mkdir()

    def bundle(self, **modes):
        (self.root / "constants/fairy_souls.json").write_text(json.dumps({"Max Souls": 5, **modes}))
        return build(self.root, "fixture")

    def test_sorted(self):
        data = self.bundle(winter=[], hub=["2,3,4", "-1,2,3"])
        self.assertEqual(list(data["islands"]), ["hub", "winter"])
        credit = data["notice"]
        for part in ["NotEnoughUpdates-REPO", "commit fixture", "MIT License", "Copyright (c) 2020 Moulberry"]:
            self.assertIn(part, credit)
        self.assertEqual(data, dict(notice=credit, revision="fixture", max=5,
                                    islands=dict(hub=[[-1, 2, 3], [2, 3, 4]], winter=[])))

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
