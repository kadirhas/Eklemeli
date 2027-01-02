"""Tests of the helper's own reading and counting; nothing here needs an emulator."""
import io
import os
import tempfile
import unittest

import type_list


class TypeListTest(unittest.TestCase):
    def test_plain_letters(self):
        self.assertEqual("yapacagim", type_list.plain("yapacağım"))
        self.assertEqual("cagri", type_list.plain("Çağrı"))
        self.assertEqual("isil", type_list.plain("Işıl"))
        self.assertEqual("istanbul", type_list.plain("İstanbul"))
        self.assertEqual("bugun meeting var", type_list.plain("bugün meeting var"))
        self.assertTrue(all(c in type_list.KEYS for c in type_list.plain("şimdi çok güzel öğle")))

    def test_same_but_for_capitals(self):
        self.assertTrue(type_list.same("şimdi", "Şimdi"))
        self.assertTrue(type_list.same("ışık", "Işık"))
        self.assertTrue(type_list.same("iyi", "İyi"))
        self.assertTrue(type_list.same("iyi", "Iyi"))  # the keyboard's choice of capital
        self.assertTrue(type_list.same("Çağrı", "çağrı"))
        self.assertFalse(type_list.same("şimdi", "simdi"))
        self.assertFalse(type_list.same("ışık", "isik"))
        self.assertFalse(type_list.same("gün", "güne"))

    def test_the_list_is_read_by_part_and_group(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "list.txt")
            with open(path, "w", encoding="utf-8") as out:
                out.write("# a comment\n## part: one\n## group: words\nşimdi\ngün\n## group: sentences\nbugün hava güzel\n"
                          "## part: two\n## group: words\nsure\n")
            parts = type_list.read_list(path)
        self.assertEqual(["one", "two"], list(parts))
        self.assertEqual([("words", "şimdi"), ("words", "gün"), ("sentences", "bugün hava güzel")], parts["one"])
        self.assertEqual([("words", "sure")], parts["two"])

    def test_the_real_list_can_be_typed(self):
        parts = type_list.read_list(os.path.join(os.path.dirname(__file__), "plain-list.txt"))
        self.assertEqual(["turkish first", "english first"], list(parts))
        for entries in parts.values():
            for _, line in entries:
                self.assertTrue(all(c in type_list.KEYS for c in type_list.plain(line)), line)
        groups = [group for group, _ in parts["turkish first"]]
        self.assertEqual(120, groups.count("needs letters"))
        self.assertEqual(30, groups.count("needs letters, 11 or more"))
        self.assertTrue(all(len(line) >= 11 for group, line in parts["turkish first"] if group == "needs letters, 11 or more"))
        self.assertEqual(40, sum(1 for group in groups if group.startswith("sentences")))
        self.assertEqual(80, len(parts["english first"]))

    def test_words_share_a_field_and_a_sentence_has_its_own(self):
        entries = [("words", str(n)) for n in range(8)] + [("names", "a"), ("sentences", "b c"), ("sentences", "d e")]
        self.assertEqual(
            [("words", ["0", "1", "2", "3", "4", "5"]), ("words", ["6", "7"]), ("names", ["a"]), ("sentences", ["b c"]), ("sentences", ["d e"])],
            type_list.batches(entries),
        )

    def test_a_word_of_a_group_named_each_alone_has_its_own_field(self):
        # A word of English counts as one only at the start of a sentence: after a Turkish word it is read as Turkish.
        entries = [("words", "a"), ("words", "b"), ("words of English, each alone", "sure"), ("words of English, each alone", "once")]
        self.assertEqual(
            [("words", ["a", "b"]), ("words of English, each alone", ["sure"]), ("words of English, each alone", ["once"])],
            type_list.batches(entries),
        )
        parts = type_list.read_list(os.path.join(os.path.dirname(__file__), "plain-list.txt"))
        self.assertEqual(20, [group for group, _ in parts["english first"]].count("words of English, each alone"))

    def test_a_field_is_split_only_if_its_words_can_be_told_apart(self):
        self.assertEqual(["Şimdi", "gün"], type_list.split_field("Şimdi gün ", ["şimdi", "gün"]))
        self.assertIsNone(type_list.split_field("Şimdi g ün ", ["şimdi", "gün"]))
        self.assertIsNone(type_list.split_field(None, ["şimdi"]))
        self.assertEqual(["Bugün hava güzel"], type_list.split_field("Bugün hava güzel ", ["bugün hava güzel"]))

    def test_outcome_counts_words(self):
        self.assertEqual({"right": 1, "left": 0, "another": 0}, type_list.outcome("şimdi", "simdi", "Şimdi"))
        self.assertEqual({"right": 0, "left": 1, "another": 0}, type_list.outcome("şimdi", "simdi", "Simdi"))
        self.assertEqual({"right": 0, "left": 0, "another": 1}, type_list.outcome("şimdi", "simdi", "Simdiki"))
        self.assertEqual({"right": 2, "left": 1, "another": 0}, type_list.outcome("bugün meeting var", "bugun meeting var", "Bugun meeting var"))
        # a word split in two: the words cannot be matched any more
        self.assertEqual({"right": 0, "left": 0, "another": 2}, type_list.outcome("çok güzel", "cok guzel", "Çok gü zel"))

    def test_compare_two_runs(self):
        a = "words\tşimdi\tsimdi\tSimdi\nwords\tsure\tsure\tsure\nsentences\tgün bitti\tgun bitti\tGun bitti\n"
        b = "words\tşimdi\tsimdi\tŞimdi\nwords\tsure\tsure\tsüre\nsentences\tgün bitti\tgun bitti\tGün bitti\n"
        with tempfile.TemporaryDirectory() as folder:
            paths = []
            for name, text in (("old.tsv", a), ("new.tsv", b)):
                paths.append(os.path.join(folder, name))
                with open(paths[-1], "w", encoding="utf-8") as out:
                    out.write(text)
            report = io.StringIO()
            worse = type_list.compare(paths[0], paths[1], report)
        self.assertEqual([("words", "sure", "sure", "süre")], worse)
        text = report.getvalue()
        self.assertIn("old.tsv: 3 lines", text)
        self.assertRegex(text, r"in all\s+4\s+2\s+0\s+2")  # old: "sure" and "bitti" right, two left
        self.assertRegex(text, r"in all\s+4\s+3\s+1\s+0")  # new: "süre" is another word
        self.assertIn("right in old.tsv and not in new.tsv: 1 lines", text)
        self.assertIn("[words] sure: sure -> süre", text)

    def test_the_wait_behind_a_touch_is_what_the_next_touch_asks_for(self):
        pace = type_list.Pace(0.05, 0.45, 0.9, 0.2, 0.15)
        kinds = [type_list.LETTER, type_list.LETTER, type_list.WRITES, type_list.BAR_TAP]
        self.assertEqual(
            "input tap 1 2; sleep 0.05; input tap 3 4; sleep 0.45; input tap 5 6; sleep 0.9; input tap 7 8; sleep 0.45",
            type_list.tap_line([(1, 2), (3, 4), (5, 6), (7, 8)], kinds, pace))

    def test_a_steady_pace_waits_the_same_everywhere(self):
        pace = type_list.Pace.steady(0.45)
        self.assertEqual((0.45, 0.45, 0.45, 0.6, 0.4), (pace.short, pace.full, pace.bar, pace.end, pace.empty))
        self.assertEqual("input tap 1 2; sleep 0.45; input tap 3 4; sleep 0.45",
                         type_list.tap_line([(1, 2), (3, 4)], [type_list.LETTER, type_list.LETTER], pace))

    def test_a_number_for_a_pace_is_the_steady_one(self):
        # the two scripts' own run commands still hand a number over
        self.assertEqual(0.5, type_list.pace_of(0.5).short)
        self.assertEqual(0.6, type_list.pace_of(0.5).end)
        fast = type_list.Pace(0.05, 0.45, 0.9, 0.2, 0.15)
        self.assertIs(fast, type_list.pace_of(fast))

    def test_in_plain_text_only_the_space_writes(self):
        self.assertEqual([type_list.LETTER, type_list.LETTER, type_list.WRITES], type_list.kinds_of("ab "))

    def test_touches_and_kinds_must_be_as_many(self):
        with self.assertRaises(ValueError):
            type_list.tap_line([(1, 2), (3, 4)], [type_list.LETTER], type_list.Pace.steady(0.4))


if __name__ == "__main__":
    unittest.main()
