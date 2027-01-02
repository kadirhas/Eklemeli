"""Tests of the sweep's own reading, comparing and settings; nothing here needs an emulator."""
import io
import os
import tempfile
import unittest

import sweep
import type_list
import type_marks

HERE = os.path.dirname(os.path.abspath(__file__))


class SweepTest(unittest.TestCase):
    def test_every_run_names_a_list_that_reads(self):
        names = [run.name for run in sweep.RUNS]
        self.assertEqual(len(names), len(set(names)), "two runs with one name")
        for run in sweep.RUNS:
            path = os.path.join(HERE, run.list)
            self.assertTrue(os.path.exists(path), run.list)
            if run.kind == "marks":
                self.assertTrue(type_marks.read_list(path, run.layout), run.name)
            else:
                self.assertIn(run.part, type_list.read_list(path), run.name)

    def test_every_baseline_belongs_to_a_run_and_every_run_has_one(self):
        folder = os.path.join(HERE, "baseline")
        kept = sorted(name[:-4] for name in os.listdir(folder) if name.endswith(".tsv"))
        self.assertEqual(sorted(run.name for run in sweep.RUNS), kept)

    def test_a_baseline_holds_the_lines_of_its_list_in_order(self):
        for run in sweep.RUNS:
            rows = sweep.read_rows(os.path.join(HERE, "baseline", run.name + ".tsv"))
            self.assertEqual(sweep.lines_of(run), [row[0] for row in rows], run.name)

    def test_the_settings_say_the_layout_and_the_languages(self):
        turkish = sweep.settings(sweep.Run("x", "mark-list.txt", "marks", "tr"))
        self.assertIn("tr§KeyboardLayoutSet=MAIN:turkish,SecondaryLocales=en-US:sv", turkish)
        self.assertIn('<boolean name="show_number_row" value="true" />', turkish)
        plain = sweep.settings(sweep.Run("x", "plain-list.txt", "list", "us", part="turkish first"))
        self.assertIn("tr§KeyboardLayoutSet=MAIN:qwerty,SecondaryLocales=en-US", plain)
        self.assertNotIn("MAIN:turkish", plain)
        self.assertTrue(turkish.startswith("<?xml") and turkish.rstrip().endswith("</map>"))
        swedish = sweep.settings(sweep.Run("x", "twin-list.txt", "marks", "sv", first="sv"))
        self.assertIn("sv§KeyboardLayoutSet=MAIN:qwerty+,SecondaryLocales=tr:en-US", swedish)
        self.assertNotIn("MAIN:turkish", swedish)

    def test_the_choice_among_twins_is_typed_without_the_swedish_keys_in_the_quick_part(self):
        runs = [run for run in sweep.RUNS if run.list == "twin-choice-list.txt"]
        self.assertEqual(["twin-choices"], [run.name for run in runs])
        self.assertEqual(("marks", "tr", "tr", True), (runs[0].kind, runs[0].layout, runs[0].first, runs[0].quick))
        lines = sweep.lines_of(runs[0])
        self.assertEqual(62, len(lines))
        self.assertEqual(len(lines), len(set(lines)))  # a line typed twice has a name of its own
        for keys in ("ater_", "vi_tycker_om_de_ater_<_de_ater_", "vi_tycker_om_de_aterR", "jasa_ (again 2)"):
            self.assertIn(keys, lines)
        self.assertTrue(all("å" not in line and "ä" not in line for line in lines))  # no key for them on this layout

    def test_the_twins_are_typed_without_the_swedish_keys_and_with_them(self):
        runs = {run.name: run for run in sweep.RUNS if run.list == "twin-list.txt"}
        self.assertEqual(["twins", "twins-swedish-keys"], sorted(runs))
        self.assertEqual(("tr", "tr", True), (runs["twins"].layout, runs["twins"].first, runs["twins"].quick))
        self.assertEqual(("sv", "sv", False), tuple(getattr(runs["twins-swedish-keys"], name) for name in ("layout", "first", "quick")))
        without, with_keys = sweep.lines_of(runs["twins"]), sweep.lines_of(runs["twins-swedish-keys"])
        self.assertTrue(len(without) > 80 and 3 <= len(with_keys) < 20)
        # the plain a is typed in both; a marked letter only where the keys have it
        self.assertTrue(any("_ar_" in line for line in without) and any("_ar_" in line for line in with_keys))
        self.assertFalse(any("å" in line or "ä" in line for line in without))
        self.assertTrue(any("ä" in line for line in with_keys))

    def test_lines_that_differ_from_the_baseline_are_found(self):
        before = [("gel_", "Gel "), ("git_", "Git "), ("al_", "Al ")]
        now = [("gel_", "Gel "), ("git_", "Gıt "), ("al_", "Al ")]
        self.assertEqual([("git_", "Git ", "Gıt ")], sweep.differing(before, now))
        self.assertEqual([], sweep.differing(before, before))

    def test_a_line_the_baseline_lacks_or_the_run_lacks_differs(self):
        before = [("gel_", "Gel "), ("git_", "Git ")]
        now = [("gel_", "Gel "), ("ver_", "Ver ")]
        self.assertEqual([("git_", "Git ", None), ("ver_", None, "Ver ")], sweep.differing(before, now))

    def test_rows_are_written_and_read_with_their_new_lines(self):
        with tempfile.TemporaryDirectory() as folder:
            path = os.path.join(folder, "a.tsv")
            sweep.write_rows(path, [("gel^git_", "Gel\nGit "), ("x", "")])
            self.assertEqual([("gel^git_", "Gel\nGit "), ("x", "")], sweep.read_rows(path))

    def test_the_report_counts_and_names_the_lines(self):
        out = io.StringIO()
        clean = sweep.report({"marks": []}, {"marks": 3}, out)
        self.assertTrue(clean)
        self.assertIn("marks", out.getvalue())
        self.assertIn("3 lines, all as the baseline", out.getvalue())
        out = io.StringIO()
        clean = sweep.report({"marks": [("git_", "Git ", "Gıt ")]}, {"marks": 3}, out)
        self.assertFalse(clean)
        self.assertIn("git_", out.getvalue())
        self.assertIn("[Git ] -> [Gıt ]", out.getvalue())

    def test_a_line_typed_twice_has_two_names(self):
        # a line is typed again after a fix was taken back: the two results must not fall together
        self.assertEqual(["a_", "b_", "a_ (again)", "a_ (again 2)"], sweep.named(["a_", "b_", "a_", "a_"]))
        for run in sweep.RUNS:
            names = sweep.lines_of(run)
            self.assertEqual(len(names), len(set(names)), run.name)

    def test_without_a_baseline_a_line_is_measured_against_its_list(self):
        # the first run of a list: what the list expects stands in for the baseline, so that a dropped touch is typed again
        run = sweep.Run("x", "mark-list.txt", "marks", "tr")
        expected = sweep.expected_of(run)
        self.assertEqual(sweep.lines_of(run), list(expected))
        self.assertEqual("Gelirken, alırsın", expected["gelirken,alırsın"])

    def test_a_run_starts_only_with_one_emulator_that_answers(self):
        # with a second emulator up, adb answers nothing and every touch would be lost
        self.assertIsNone(sweep.not_ready("device\n"))
        self.assertIn("ANDROID_SERIAL", sweep.not_ready(""))
        self.assertIn("ANDROID_SERIAL", sweep.not_ready("offline\n"))

    def test_a_line_that_teaches_is_typed_once(self):
        # a word taken back is remembered, and a word tapped on the bar moves up in it: a second
        # typing would change what the lines after it show
        self.assertTrue(sweep.teaches("bugün_gelıyorum_<"))
        self.assertTrue(sweep.teaches("gelL_"))
        self.assertTrue(sweep.teaches("teşekkür_C"))
        self.assertTrue(sweep.teaches("yapR"))
        self.assertFalse(sweep.teaches("bugün_Syapacak_ve_yaoacak_"))
        self.assertFalse(sweep.teaches("we_are_ib→_"))

    def test_a_word_list_is_compared_without_its_first_capital(self):
        # a word typed alone starts the box and gets the keyboard's capital, the same word typed in
        # a group does not: which of the two happened is the run's doing, not the keyboard's
        run = [run for run in sweep.RUNS if run.kind == "list"][0]
        before = [("words | gelmiş", "gelmiş"), ("words | ılık", "Ilık"), ("words | köy", "Koy"), ("sentences | süre doldu", "Süre doldu")]
        now = [("words | gelmiş", "Gelmiş"), ("words | ılık", "ılık"), ("words | köy", "köy"), ("sentences | süre doldu", "süre Doldu")]
        self.assertEqual([("words | köy", "Koy", "köy"), ("sentences | süre doldu", "Süre doldu", "süre Doldu")],
                         sweep.differing(before, now, sweep.same_for(run)))
        marks = [run for run in sweep.RUNS if run.kind == "marks"][0]
        self.assertEqual([("git_", "git ", "Git ")], sweep.differing([("git_", "git ")], [("git_", "Git ")], sweep.same_for(marks)))

    def test_the_quick_sweep_is_a_part_of_the_whole(self):
        quick = [run for run in sweep.RUNS if run.quick]
        self.assertTrue(quick)
        self.assertTrue(len(quick) < len(sweep.RUNS))

    def test_the_kinds_of_every_line_of_every_list_match_its_touches(self):
        for run in sweep.RUNS:
            if run.kind != "marks":
                continue
            for keys, _ in type_marks.read_list(os.path.join(HERE, run.list), run.layout):
                self.assertEqual(len(type_marks.taps(keys, run.layout)), len(type_marks.kinds(keys, run.layout)), keys)

    def test_the_pace_of_a_run(self):
        fast = sweep.pace_of(sweep.arguments(["run", "-"]))
        self.assertEqual((0.05, 0.45, 0.45), (fast.short, fast.full, fast.bar))
        self.assertEqual((0.2, 0.15), (fast.end, fast.empty))  # the program reads; before a screen dump the old waits stand
        steady = sweep.pace_of(sweep.arguments(["run", "-", "--steady", "--pause", "0.5"]))
        self.assertEqual((0.5, 0.5, 0.5, 0.6, 0.4), (steady.short, steady.full, steady.bar, steady.end, steady.empty))
        self.assertEqual(0.9, sweep.pace_of(sweep.arguments(["run", "-", "--bar", "0.9"])).bar)
        self.assertEqual(0.5, sweep.pace_of(sweep.arguments(["run", "-", "--pause", "0.5"])).bar)

    def test_a_wait_ends_when_its_condition_is_met_or_its_time_is_up(self):
        now, slept = [0.0], []

        def sleep(seconds):
            slept.append(seconds)
            now[0] += seconds
        answers = iter([False, False, True])
        self.assertTrue(sweep.wait_until(lambda: next(answers), 6, 0.5, sleep=sleep, clock=lambda: now[0]))
        self.assertEqual([0.5, 0.5], slept)
        del slept[:]
        self.assertFalse(sweep.wait_until(lambda: False, 2, 0.5, sleep=sleep, clock=lambda: now[0]))
        self.assertEqual([0.5] * 4, slept)
        # a condition that is met at once costs no wait
        del slept[:]
        self.assertTrue(sweep.wait_until(lambda: True, 6, 0.5, sleep=sleep, clock=lambda: now[0]))
        self.assertEqual([], slept)

    def test_the_word_lists_are_settled_when_two_looks_agree(self):
        self.assertFalse(sweep.settled([]))
        self.assertFalse(sweep.settled(["a 10"]))
        self.assertFalse(sweep.settled(["", ""]))
        self.assertFalse(sweep.settled(["a 10", "a 20"]))
        self.assertTrue(sweep.settled(["a 10", "a 20", "a 20"]))
        self.assertFalse(sweep.settled(["ls: No such file or directory", "ls: No such file or directory"]))

    def test_the_word_lists_are_listed_as_the_package_allows(self):
        # the signed package as root (the clean start has asked for it), the debug one as itself
        self.assertEqual("ls -l /data/user/0/io.github.kadirhas.eklemeli/files/dicts/*/ 2>&1",
                         sweep.lists_command("io.github.kadirhas.eklemeli"))
        debug = "io.github.kadirhas.eklemeli.debug"
        self.assertEqual("run-as %s sh -c 'ls -l /data/user/0/%s/files/dicts/*/' 2>&1" % (debug, debug), sweep.lists_command(debug))

    def test_the_sizes_of_the_word_lists_are_read_from_the_listing(self):
        # as the emulator's `ls -l <folder>/*/` prints it
        listing = ("/data/user/0/p/files/dicts/en-US:\ntotal 2892\n-rw------- 1 u0_a150 u0_a150 2956881 2027-01-02 01:17 main.dict\n\n"
                   "/data/user/0/p/files/dicts/sv:\ntotal 1360\n-rw------- 1 u0_a150 u0_a150 1385043 2027-01-02 01:17 main.dict\n")
        self.assertEqual("en-US 2956881, sv 1385043", sweep.sizes(listing))
        self.assertEqual("none", sweep.sizes("ls: /data/user/0/p/files/dicts/*/: No such file or directory"))
    def test_the_list_of_taps_on_one_word_keeps_the_old_pace(self):
        # its last lines tap the same word four times; which word the bar then offers follows what the
        # keyboard learned and took back within its one minute, and so how fast the list was typed
        steady = [run.name for run in sweep.RUNS if run.steady]
        self.assertEqual(["space"], steady)
        fast = type_list.Pace(0.05, 0.45, 0.45, 0.2, 0.15)
        space = [run for run in sweep.RUNS if run.name == "space"][0]
        pace, program = sweep.way_of(space, fast, True)
        self.assertEqual((0.45, 0.45, 0.45, 0.6, 0.4, False), (pace.short, pace.full, pace.bar, pace.end, pace.empty, program))
        marks = [run for run in sweep.RUNS if run.name == "marks"][0]
        self.assertEqual((fast, True), sweep.way_of(marks, fast, True))
        self.assertEqual((fast, False), sweep.way_of(marks, fast, False))


if __name__ == "__main__":
    unittest.main()
