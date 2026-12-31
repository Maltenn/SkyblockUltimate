"""The list of unproven game texts: python -m unittest discover tools/playtest/test"""

import io
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import unproven  # noqa: E402


def row(**values):
    return dict(dict.fromkeys(unproven.COLUMNS, ""), feature="a.b", text="Text", who="some", default="yes", step="hub.bazaar", **values)


class UnprovenTest(unittest.TestCase):
    def test_table_is_sound(self):
        """Fails when a row names a playtest step or stop that is gone, or a key stands in two rows."""
        self.assertEqual(0, unproven.main(["--check"]))

    def test_settled_keys_leave_and_the_last_one_takes_the_row(self):
        rows = [row(key="chat.a, chat.b"), row(key="Quiz.java#vote"), row(key="menu.x.one, menu.x.two")]
        left, unknown = unproven.settle(rows, ["chat.a", "Quiz.java", "menu.x.*", "chat.gone"])
        self.assertEqual(["chat.b"], [r["key"] for r in left])
        self.assertEqual(["chat.gone"], unknown)

    def test_adding_twice_changes_nothing(self):
        rows = [row(key="chat.a, chat.tia.relay_*")]
        with tempfile.TemporaryDirectory() as folder, redirect_stdout(io.StringIO()):
            file = Path(folder, "new.tsv")
            file.write_text("a.b\tchat.a, chat.c\tC\tmost\tyes\tNothing\tDo it\tbazaar\n"
                            "a.b\tchat.tia.relay_3\tD\tmost\tyes\tNothing\tDo it\t-\n", encoding="utf-8")
            self.assertEqual(1, unproven.add(rows, [file], ["hub.bazaar", "rift.time"]))
            self.assertEqual(0, unproven.add(rows, [file], ["hub.bazaar", "rift.time"]))
        self.assertEqual("chat.c", rows[1]["key"])
        self.assertEqual("hub.bazaar", rows[1]["step"])

    def test_a_new_row_stands_beside_its_feature(self):
        rows = [row(key="k1") | {"feature": "a.b"}, row(key="k2") | {"feature": "a.c"}, row(key="k3") | {"feature": "d.e"}]
        self.assertEqual(1, unproven.place(rows, {"feature": "a.b"}))
        self.assertEqual(2, unproven.place(rows, {"feature": "a.z"}))
        self.assertEqual(3, unproven.place(rows, {"feature": "x.y"}))

    def test_common_and_on_by_default_come_first(self):
        rows = [row(key="k1") | {"text": "Rare", "who": "few"}, row(key="k2") | {"text": "Off", "default": "no"}, row(key="k3") | {"text": "On"}]
        page = unproven.page([], rows, ["hub.bazaar"], {"a.b": "Name"})
        self.assertLess(page.index("| On |"), page.index("| Off |"))
        self.assertLess(page.index("| Off |"), page.index("| Rare |"))


if __name__ == "__main__":
    unittest.main()
