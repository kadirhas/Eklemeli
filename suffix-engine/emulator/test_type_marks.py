"""Tests of the helper's own reading and counting; nothing here needs an emulator."""
import io
import os
import tempfile
import unittest

import type_list
import type_marks


class TypeMarksTest(unittest.TestCase):
    def test_a_letter_is_its_key_on_the_turkish_layout(self):
        self.assertEqual([type_marks.LETTERS["g"], type_marks.LETTERS["e"], type_marks.LETTERS["l"]], type_marks.taps("gel"))
        self.assertTrue(all(c in type_marks.LETTERS for c in "alırsın öğle şimdi çok güzel".replace(" ", "")))

    def test_space_backspace_enter_and_the_bar(self):
        self.assertEqual(
            [type_marks.LETTERS[" "], type_marks.LETTERS["\b"], type_marks.LETTERS["\n"]], type_marks.taps("_<^"))
        self.assertEqual([type_marks.BAR["L"], type_marks.BAR["C"], type_marks.BAR["R"]], type_marks.taps("LCR"))

    def test_comma_dot_and_digits_are_on_the_letters(self):
        self.assertEqual(
            [type_marks.LETTERS[","], type_marks.LETTERS["."], type_marks.LETTERS["3"]], type_marks.taps(",.3"))

    def test_a_mark_of_the_symbols_page_changes_the_page_and_comes_back(self):
        page = type_marks.PAGE_KEY
        self.assertEqual([page, type_marks.SYMBOLS["?"], page], type_marks.taps("?"))
        self.assertEqual(
            [type_marks.LETTERS["n"], type_marks.LETTERS["e"], page, type_marks.SYMBOLS["?"], page, page, type_marks.SYMBOLS["!"], page],
            type_marks.taps("ne?!"))

    def test_a_digit_is_touched_below_its_key(self):
        x, y = type_marks.LETTERS["4"]
        self.assertEqual([(x, type_marks.DIGIT_LOW_Y)], type_marks.taps("4↓"))
        self.assertEqual([(x - 27, type_marks.DIGIT_LOW_Y)], type_marks.taps("4↙"))
        self.assertEqual([(x + 27, type_marks.DIGIT_LOW_Y)], type_marks.taps("4↘"))
        # the right half of the 4 lies straight above the t; the spot is in the gap between the two rows, where a
        # digit is still written: under the digit's key (it ends at 1686) and above the letter's (it starts at 1712)
        self.assertEqual(type_marks.LETTERS["t"][0], type_marks.taps("4↘")[0][0])
        self.assertTrue(1686 < type_marks.DIGIT_LOW_Y < type_marks.DIGIT_LOWEST_Y < 1712)
        # between the two letters under it, just above their keys
        self.assertEqual([(360, type_marks.DIGIT_LOWEST_Y)], type_marks.taps("4↡"))
        self.assertEqual([(270, type_marks.DIGIT_LOWEST_Y)], type_marks.taps("3↡"))
        with self.assertRaises(ValueError):
            type_marks.taps("4↡", "us")
        # the keys around it are where they were, and the US layout has the digits at the same place
        self.assertEqual(
            [type_marks.LETTERS["c"], type_marks.LETTERS["a"], (x, type_marks.DIGIT_LOW_Y), type_marks.LETTERS[" "]], type_marks.taps("ca4↓_"))
        self.assertEqual([(x, type_marks.DIGIT_LOW_Y)], type_marks.taps("4↓", "us"))

    def test_a_letter_is_touched_near_its_neighbour(self):
        x, y = type_marks.LETTERS["n"]
        self.assertEqual([(x + 41, y)], type_marks.taps("n→"))
        self.assertEqual([(x - 41, y)], type_marks.taps("n←"))

    def test_a_letter_is_touched_a_little_towards_its_neighbour(self):
        x, y = type_marks.LETTERS["g"]
        self.assertEqual([(x + 20, y)], type_marks.taps("g›"))
        self.assertEqual([(x - 20, y)], type_marks.taps("g‹"))
        self.assertEqual([type_marks.LETTERS["t"], (x + 20, y), type_marks.LETTERS[" "]], type_marks.taps("tg›_"))

    def test_a_mark_for_a_place_needs_its_key(self):
        for keys in ("↓", "a↓", "4↓↓", "_↘", "→", "4→", "_←", "L→", "↡", "a↡", "›", "4›", "_‹"):
            with self.assertRaises(ValueError, msg=keys):
                type_marks.taps(keys)

    def test_shift_is_a_key(self):
        self.assertEqual([(66, 2046), type_marks.LETTERS["a"], type_marks.LETTERS["n"]], type_marks.taps("San"))

    def test_the_us_layout_has_its_own_letter_keys(self):
        page = type_marks.PAGE_KEY
        self.assertEqual(
            [type_list.KEYS["g"], type_list.KEYS["e"], type_list.KEYS["l"], type_list.KEYS[" "], (66, 2046), page, type_marks.SYMBOLS["'"], page],
            type_marks.taps("gel_S'", layout="us"))
        self.assertNotEqual(type_marks.taps("g"), type_marks.taps("g", layout="us"))
        self.assertEqual(type_marks.taps("5,.<^LCR"), type_marks.taps("5,.<^LCR", layout="us"))
        # the letters that layout has no key for are refused, in a list too
        with self.assertRaises(ValueError):
            type_marks.taps("gökhan", layout="us")
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "list.txt")
            with open(path, "w", encoding="utf-8") as out:
                out.write("gökhan_\tGökhan\\s\n")
            self.assertEqual([("gökhan_", "Gökhan ")], type_marks.read_list(path))
            with open(path, "a", encoding="utf-8") as out:
                out.write("#layout us\ngökhan_\tGökhan\\s\n")
            with self.assertRaises(ValueError):
                type_marks.read_list(path, layout="us")

    def test_the_swedish_layout_has_keys_for_its_own_letters(self):
        # eleven keys in each of the first two rows: q to å, a to ä
        self.assertEqual([(49, 1770), (1031, 1770)], type_marks.taps("qå", layout="sv"))
        self.assertEqual([(49, 1906), (933, 1906), (1031, 1906)], type_marks.taps("aöä", layout="sv"))
        self.assertEqual([(245, 2046), (834, 2046)], type_marks.taps("zm", layout="sv"))
        self.assertEqual(type_marks.taps("5,.<^LCR_S"), type_marks.taps("5,.<^LCR_S", layout="sv"))
        # it has no key for the Turkish letters, and the Turkish layout none for å and ä
        for keys, layout in (("ılık", "sv"), ("şu", "sv"), ("är", "tr"), ("på", "us")):
            with self.assertRaises(ValueError):
                type_marks.taps(keys, layout=layout)
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "list.txt")
            with open(path, "w", encoding="utf-8") as out:
                out.write("jag_ar_\tJag är\\s\n#layout sv\njag_är_\tJag är\\s\n")
            self.assertEqual([("jag_ar_", "Jag är ")], type_marks.read_list(path))
            self.assertEqual([("jag_är_", "Jag är ")], type_marks.read_list(path, layout="sv"))

    def test_a_list_has_a_part_for_each_layout(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "list.txt")
            with open(path, "w", encoding="utf-8") as out:
                out.write("gökhanın_\tGökhan'ın\\s\n#layout us\n# typed without the Turkish keys\ngokhanin_\tGökhan'ın\\s\n#layout tr\nankara_\tAnkara\\s\n")
            self.assertEqual([("gökhanın_", "Gökhan'ın "), ("ankara_", "Ankara ")], type_marks.read_list(path))
            self.assertEqual([("gokhanin_", "Gökhan'ın ")], type_marks.read_list(path, layout="us"))
            with open(path, "a", encoding="utf-8") as out:
                out.write("#layout dvorak\n")
            with self.assertRaises(ValueError):
                type_marks.read_list(path)

    def test_a_layout_that_is_not_known_is_refused(self):
        with self.assertRaises(ValueError):
            type_marks.taps("gel", layout="dvorak")

    def test_a_key_the_tables_lack_is_refused(self):
        with self.assertRaises(ValueError):
            type_marks.taps("gel€")

    def test_the_list_is_read(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "list.txt")
            with open(path, "w", encoding="utf-8") as out:
                out.write("# a comment\n\ntamam,\tTamam,\\s\ntamam.^sonra\tTamam.\\nSonra\nne_?\tNe?\\s\n")
            self.assertEqual(
                [("tamam,", "Tamam, "), ("tamam.^sonra", "Tamam.\nSonra"), ("ne_?", "Ne? ")], type_marks.read_list(path))

    def test_a_line_of_the_list_without_what_it_should_hold_is_refused(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "list.txt")
            with open(path, "w", encoding="utf-8") as out:
                out.write("tamam,\n")
            with self.assertRaises(ValueError):
                type_marks.read_list(path)

    def test_the_field_is_read_also_when_it_holds_a_quote(self):
        node = '<node index="1" text=%s resource-id="x" class="android.widget.EditText" package="p" />'
        self.assertEqual("Tamam, ", type_marks.field_text(node % '"Tamam, "'))
        self.assertEqual('"Geldim." sonra', type_marks.field_text(node % "'\"Geldim.\" sonra'"))
        self.assertEqual("a & b", type_marks.field_text(node % '"a &amp; b"'))
        self.assertEqual("", type_marks.field_text('<node text="x" class="android.widget.TextView" />'))

    def test_a_search_field_is_read_too(self):
        node = '<node index="0" text="gelirken, " resource-id="android:id/search_src_text" class="android.widget.AutoCompleteTextView" package="p" />'
        self.assertEqual("gelirken, ", type_marks.field_text(node))

    def test_a_run_is_written_and_read_back(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "run.tsv")
            rows = [("tamam,", "Tamam, ", "Tamam, "), ("tamam.^sonra", "Tamam.\nSonra", "Tamam. \nSonra")]
            type_marks.write_tsv(path, rows)
            self.assertEqual(rows, type_marks.read_tsv(path))

    def test_compare_counts_and_lists_what_differs(self):
        with tempfile.TemporaryDirectory() as folder:
            a, b = os.path.join(folder, "old.tsv"), os.path.join(folder, "new.tsv")
            type_marks.write_tsv(a, [("tamam,", "Tamam, ", "Tamam,"), ("3,5", "3,5", "3,5"), ("ne?", "Ne? ", "Ne?")])
            type_marks.write_tsv(b, [("tamam,", "Tamam, ", "Tamam, "), ("3,5", "3,5", "3,5"), ("ne?", "Ne? ", "Ne?")])
            out = io.StringIO()
            differing = type_marks.compare(a, b, out)
            self.assertEqual([("tamam,", "Tamam, ", "Tamam,", "Tamam, ")], differing)
            text = out.getvalue()
            self.assertIn("old.tsv: 1 of 3 lines as expected", text)
            self.assertIn("new.tsv: 2 of 3 lines as expected", text)
            self.assertIn("1 lines differ", text)
            self.assertIn("[Tamam,] -> [Tamam, ]", text)

    def test_every_touch_has_a_kind(self):
        L, W, B = type_list.LETTER, type_list.WRITES, type_list.BAR_TAP
        self.assertEqual([L, L, L, W, W], type_marks.kinds("gel_<"))
        self.assertEqual([L, L, W, W, W, W], type_marks.kinds("ne?_"))  # the page key, the mark, the page key, the space
        self.assertEqual([L, L, B, W], type_marks.kinds("yaLp"))  # the touch behind a tap on the bar waits too
        self.assertEqual([L, B, B, W], type_marks.kinds("aLL,"))
        self.assertEqual([W, L, L, L], type_marks.kinds("Sa4↓b"))  # shift; a mark behind a key is no touch of its own
        self.assertEqual([L, L], type_marks.kinds("a→ä", "sv"))
        self.assertEqual([L, W, W, L], type_marks.kinds("a.^b"))

    def test_a_dump_that_fails_is_an_empty_box_and_not_the_dump_before(self):
        sent, sh = [], type_list.sh
        self.addCleanup(setattr, type_list, "sh", sh)
        type_list.sh = lambda command: sent.append(command) or ""
        self.assertEqual("", type_marks.dumped())
        self.assertEqual([type_list.DUMP, "cat /sdcard/ui.xml"], sent)
        self.assertTrue(type_list.DUMP.startswith("rm -f /sdcard/ui.xml; "))


if __name__ == "__main__":
    unittest.main()
