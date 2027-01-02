"""Tests of the talk with the program that reads the text box; a small program of the test's own
stands in for it, and nothing here needs an emulator."""
import os
import sys
import tempfile
import textwrap
import time
import unittest

import box


class BoxTest(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.TemporaryDirectory()
        self.addCleanup(self.folder.cleanup)
        self.readers = []
        self.addCleanup(lambda: [reader.stop() for reader in self.readers])

    def stand_in(self, body, limit=8.0):
        """A started Box whose program answers each line it is sent with `answer(line, count)`, where
        `count` says how often this program was started; `body` is that function's body."""
        path = os.path.join(self.folder.name, "stand_in_%d.py" % len(self.readers))
        count = path + ".count"
        with open(path, "w", encoding="utf-8") as out:
            out.write(textwrap.dedent('''
                import os, sys, time
                count = len(open(%r).read()) if os.path.exists(%r) else 0
                open(%r, "a").write("x")
                def answer(line, count):
                %s
                sys.stdout.write("ready\\n"); sys.stdout.flush()
                for line in sys.stdin:
                    reply = answer(line.strip(), count)
                    if reply is None:
                        break
                    sys.stdout.buffer.write((reply + "\\n").encode("utf-8")); sys.stdout.flush()
                ''') % (count, count, count, textwrap.indent(textwrap.dedent(body), "    ")))
        reader = box.Box([sys.executable, "-B", path], limit=limit)
        self.readers.append(reader)
        reader.start()
        return reader

    def test_a_reply_is_read_with_its_new_lines(self):
        self.assertEqual(("text", 'a\nb\t"c" \\ ğ'), box.parse('text a\\nb\\t"c" \\\\ ğ'))
        self.assertEqual(("hint", "İleti gönder"), box.parse("hint İleti gönder"))
        self.assertEqual(("nobox", ""), box.parse("nobox"))
        self.assertEqual(("text", ""), box.parse("text "))
        self.assertEqual(("text", ""), box.parse("text"))
        for text in ["", "a\\nb", "x\ny\r\tz\\", "ş ç 'q' \"w\"", " two  spaces "]:
            self.assertEqual(("text", text), box.parse("text " + box.escape(text)))

    def test_the_text_the_hint_and_no_box(self):
        reader = self.stand_in('''
            replies = {"text": ["text Gel \\\\nGit ", "hint İleti gönder", "nobox"]}
            answer.n = getattr(answer, "n", -1) + 1
            return replies["text"][answer.n]
            ''')
        self.assertEqual(["Gel \nGit ", "İleti gönder", None], [reader.text(), reader.text(), reader.text()])

    def test_empty_and_release(self):
        reader = self.stand_in('''
            answer.asked = getattr(answer, "asked", []) + [line]
            if line == "empty":
                return "yes" if answer.asked.count("empty") == 1 else "no"
            if line == "release":
                return "ok"
            return "text " + ",".join(answer.asked)
            ''')
        self.assertEqual([True, False], [reader.empty(), reader.empty()])
        reader.release()
        self.assertEqual("empty,empty,release,text", reader.text())

    def test_a_program_that_died_is_started_once_more(self):
        # `adb root` restarts adbd, and the program with it
        reader = self.stand_in('''
            if getattr(answer, "done", False):
                return None
            answer.done = True
            return "text a%d" % count
            ''')
        self.assertEqual(["a0", "a1", "a2"], [reader.text(), reader.text(), reader.text()])

    def test_a_program_that_never_answers_is_given_up(self):
        reader = self.stand_in('''
            time.sleep(30)
            return "text late"
            ''', limit=0.4)
        started = time.time()
        with self.assertRaises(box.Gone):
            reader.text()
        self.assertLess(time.time() - started, 3)  # a program that does not answer is not asked to end, it is ended

    def test_a_program_that_does_not_start_is_gone(self):
        reader = box.Box([sys.executable, "-B", "-c", "import sys; sys.exit(3)"], limit=2)
        self.readers.append(reader)
        with self.assertRaises(box.Gone):
            reader.start()

    def test_an_answer_that_is_none_of_the_programs_is_not_taken_for_text(self):
        reader = self.stand_in('''
            return "Killed"
            ''', limit=1)
        with self.assertRaises(box.Gone):
            reader.text()

    def tree(self, *paths):
        for path in paths:
            full = os.path.join(self.folder.name, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            open(full, "w").close()
        return self.folder.name

    def adb(self):
        """(a stand-in for adb that notes what it was asked, the file of its notes)"""
        path, notes = os.path.join(self.folder.name, "adb"), os.path.join(self.folder.name, "adb.asked")
        with open(path, "w", encoding="utf-8") as out:
            out.write("#!%s\nimport sys\nopen(%r, 'a').write(repr(sys.argv[1:]) + '\\n')\n" % (sys.executable, notes))
        os.chmod(path, 0o755)
        return path, notes

    def test_a_program_left_on_the_emulator_is_ended(self):
        adb, notes = self.adb()
        box.end_on_device(adb)
        self.assertEqual([repr(["shell", "pkill -f 'app_proces[s] / Box'"])], open(notes).read().splitlines())

    def test_a_start_ends_what_an_earlier_run_left_even_when_it_cannot_build(self):
        adb, notes = self.adb()
        build, box.build = box.build, lambda adb: (_ for _ in ()).throw(box.Missing("no javac"))
        self.addCleanup(setattr, box, "build", build)
        self.assertIsNone(box.start(adb))
        self.assertEqual([repr(["shell", box.END_ON_DEVICE])], open(notes).read().splitlines())

    def test_what_is_missing_is_named(self):
        empty = self.tree()
        with self.assertRaises(box.Missing) as missing:
            box.tools("/nowhere/platform-tools/adb", {"JAVA_HOME_21": empty, "ANDROID_HOME": empty})
        self.assertIn("javac", str(missing.exception))
        root = self.tree("jdk/bin/javac")
        with self.assertRaises(box.Missing) as missing:
            box.tools("/nowhere/platform-tools/adb", {"JAVA_HOME_21": os.path.join(root, "jdk"), "ANDROID_HOME": root})
        self.assertIn("d8", str(missing.exception))

    def test_the_newest_tools_of_the_kit_are_taken(self):
        root = self.tree("jdk/bin/javac", "sdk/build-tools/36.0.0/d8", "sdk/build-tools/37.0.0/d8", "sdk/build-tools/9.0.0/d8",
                         "sdk/platforms/android-35/android.jar", "sdk/platforms/android-37.0/android.jar", "sdk/platform-tools/adb")
        join = lambda *parts: os.path.join(root, *parts)
        expected = (join("jdk/bin/javac"), join("sdk/build-tools/37.0.0/d8"), join("sdk/platforms/android-37.0/android.jar"))
        self.assertEqual(expected, box.tools("adb", {"JAVA_HOME": join("jdk"), "ANDROID_HOME": join("sdk")}))
        # without ANDROID_HOME the kit is the folder adb lies in
        self.assertEqual(expected, box.tools(join("sdk/platform-tools/adb"), {"JAVA_HOME_21": join("jdk")}))

    def test_the_program_is_built_again_only_when_its_source_is_newer(self):
        root = self.tree("Box.java", "box.jar")
        source, jar = os.path.join(root, "Box.java"), os.path.join(root, "box.jar")
        os.utime(source, (1000, 1000))
        os.utime(jar, (2000, 2000))
        self.assertFalse(box.stale(source, jar))
        os.utime(source, (3000, 3000))
        self.assertTrue(box.stale(source, jar))
        self.assertTrue(box.stale(source, os.path.join(root, "none.jar")))


if __name__ == "__main__":
    unittest.main()
