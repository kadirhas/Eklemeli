# Package 41: the sweep in half the time. Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `sweep.py run` types the same 919 lines against the same baselines in about half the time.

**Architecture:** The wait behind a touch is chosen by the touch that follows (`Pace`, a kind per touch). A small Java program run by the emulator's `app_process` reads the text box through the accessibility service, connected only between the last touch of a line and the first touch of the next; `box.py` builds, starts and talks to it and the scripts fall back to the screen dump without it. The clean start's waits end on a condition.

**Tech Stack:** Python 3 standard library only (`unittest`, run with `python3 -B -m unittest` in `suffix-engine/emulator`); one Java file compiled with the JDK of `suffix-engine/env.sh` and `d8` of the Android kit; `adb`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.35 (with 7.28 for the sweep itself).

## Global Constraints

- No list, no baseline and no file under `app/` or `suffix-engine/engine` changes. No version, no changelog section, no news file.
- While the keyboard is typed on, no accessibility service is connected.
- The text read is what the screen dump reads: the text of the first visible `android.widget.EditText` or `android.widget.AutoCompleteTextView` in the active window, in the order of the tree; an empty box reads as its hint.
- A line with a backspace or a tap on the bar is typed once, as before (`sweep.teaches`).
- `--steady` types as before this package: every touch followed by `--pause`, 0.6 s before the read, 0.4 s in each step of emptying.
- Proof: with the signed 0.25.0 (`/home/kadirhas/.local/share/eklemeli-wp39-emulator/apk-0.25.0/Eklemeli_0.25.0-release.apk`) the whole sweep at the new pace ends with 0 (every line as its baseline) two times in a row; nothing is taken over with `accept`. Old pace for comparison: 185 minutes (`sweep-0.25.0.log` of package 39).
- No compiled file is committed (`suffix-engine/emulator/build/` is ignored by `suffix-engine/.gitignore`).
- Nothing about a person, an employer or an app of the owner goes into the repository.
- One emulator at a time: `pgrep -a qemu-system` first, `ANDROID_SERIAL=emulator-5554` pinned, shut down with `adb -s emulator-5554 emu kill` at the end. No build beside a typing run.
- Merge into `main` and push: the owner's word of 2027-01-02 covers both once the proof is met; outgoing commits are searched for work mentions first. No tag.

## Review Focus

1. The helper dies or stops answering in the middle of a list (`adb root` restarts adbd; the emulator stalls): a read must end within its limit, the helper is started once more, and if that fails the run goes on with the screen dump and says so. Test in Task 2 (a stand-in that dies, one that never answers).
2. No JDK, no `d8`, no `android.jar`: the sweep says which is missing and reads with the dump. Test in Task 2 (`tools` on an empty folder).
3. Text with a new line, a tab, a backslash, quotes or letters outside ASCII comes back as typed. Test in Task 2 (`parse`, and the stand-in's round trip).
4. Keys that end in a tap on the bar, two taps in a row, a mark of the symbols page right behind a letter: one kind per touch, in step with `taps`. Test in Task 1 (every line of every list, plus named cases).
5. The box still holds text after it was emptied twice: the run goes on and prints the line. Test in Task 3 (stand-in that never reports an empty box).

---

### Task 1: The wait behind a touch depends on the touch that follows

**Files:**
- Modify: `suffix-engine/emulator/type_list.py`, `suffix-engine/emulator/type_marks.py`, `suffix-engine/emulator/sweep.py`
- Test: `suffix-engine/emulator/test_type_list.py`, `test_type_marks.py`, `test_sweep.py`

**Interfaces (produces):**
- `type_list.Pace(short, full, bar, end, empty)` with those attributes (seconds); `type_list.Pace.steady(pause)` = `Pace(pause, pause, pause, 0.6, 0.4)`.
- `type_list.LETTER, WRITES, BAR_TAP = "letter", "writes", "bar"`: the kind of a touch.
- `type_list.tap_line(points, kinds, pace) -> str`: the shell line `input tap x y; sleep s; ...`; behind touch *i* the wait the kind of touch *i+1* asks for (`LETTER` → `pace.short`, `WRITES` → `pace.full`, `BAR_TAP` → `pace.bar`), behind the last touch `pace.full`.
- `type_list.kinds_of(text) -> list`: for plain text, `WRITES` for a space, `LETTER` otherwise.
- `type_marks.kinds(keys, layout="tr") -> list`: one kind per touch of `taps(keys, layout)`: a letter or a digit `LETTER`; space, comma, full stop, enter, backspace, shift and the three touches of a symbols-page mark `WRITES`; `L C R` `BAR_TAP`; and the touch right behind a bar tap at least `WRITES`.
- `type_marks.type_line(keys, pace, layout="tr")`, `type_list.tap_text(text, pace)`, `type_list.type_field(lines, pace)`, `type_list.clear(pace=None)` take a `Pace` (a number is still taken and means `Pace.steady(number)`, so the two scripts' own `run` commands stay as they are).
- `sweep.py run`: `--pause` (full, default 0.45), `--short` (default 0.05), `--bar` (default: the full pause), `--steady`; `sweep.pace_of(args) -> Pace`; fast pace `end` 0.6 and `empty` 0.4 for now (Task 3 lowers them).
- `type_marks_run` and `type_list_run` return `(rows, twice)`, `twice` = lines typed a second time; the run's line becomes `"%s: %d lines in %d minutes, %d typed twice"`, and after the last run `"everything: %d lines in %d minutes"`.

- [ ] **Step 1: failing tests**

```python
# test_type_list.py
def test_the_wait_behind_a_touch_is_what_the_next_touch_asks_for(self):
    pace = type_list.Pace(0.05, 0.45, 0.9, 0.2, 0.15)
    kinds = [type_list.LETTER, type_list.LETTER, type_list.WRITES, type_list.BAR_TAP]
    self.assertEqual("input tap 1 2; sleep 0.05; input tap 3 4; sleep 0.45; input tap 5 6; sleep 0.9; input tap 7 8; sleep 0.45",
                     type_list.tap_line([(1, 2), (3, 4), (5, 6), (7, 8)], kinds, pace))
def test_a_steady_pace_waits_the_same_everywhere(self):
    pace = type_list.Pace.steady(0.45)
    self.assertEqual((0.45, 0.45, 0.45, 0.6, 0.4), (pace.short, pace.full, pace.bar, pace.end, pace.empty))
    self.assertEqual("input tap 1 2; sleep 0.45; input tap 3 4; sleep 0.45",
                     type_list.tap_line([(1, 2), (3, 4)], [type_list.LETTER, type_list.LETTER], pace))
def test_in_plain_text_only_the_space_writes(self):
    self.assertEqual([type_list.LETTER, type_list.LETTER, type_list.WRITES], type_list.kinds_of("ab "))
# test_type_marks.py
def test_every_touch_has_a_kind(self):
    L, W, B = type_list.LETTER, type_list.WRITES, type_list.BAR_TAP
    self.assertEqual([L, L, L, W, W], type_marks.kinds("gel_<"))
    self.assertEqual([L, L, W, W, W, W], type_marks.kinds("ne?_"))       # page key, mark, page key, space
    self.assertEqual([L, L, B, W], type_marks.kinds("yaLp"))              # the touch behind a bar tap waits too
    self.assertEqual([L, B, B, W], type_marks.kinds("aLL,"))
    self.assertEqual([W, L, L, L], type_marks.kinds("Sa4↓b"))             # shift; a mark behind a key is no touch
    self.assertEqual([L, L], type_marks.kinds("a→ä", "sv"))
def test_the_kinds_of_every_line_of_every_list_match_its_touches(self):
    # in test_sweep.py, over sweep.RUNS of kind "marks": len(kinds(keys, layout)) == len(taps(keys, layout))
# test_sweep.py
def test_the_pace_of_a_run(self):
    fast = sweep.pace_of(sweep.arguments(["run", "-"]))
    self.assertEqual((0.05, 0.45, 0.45), (fast.short, fast.full, fast.bar))
    steady = sweep.pace_of(sweep.arguments(["run", "-", "--steady", "--pause", "0.5"]))
    self.assertEqual((0.5, 0.5, 0.5, 0.6, 0.4), (steady.short, steady.full, steady.bar, steady.end, steady.empty))
    self.assertEqual(0.9, sweep.pace_of(sweep.arguments(["run", "-", "--bar", "0.9"])).bar)
```

`sweep.arguments(argv) -> Namespace` is the parser of `main` pulled out.

- [ ] **Step 2:** `python3 -B -m unittest` in `suffix-engine/emulator`: the new tests fail, the old pass.
- [ ] **Step 3:** implement; the docstrings of the three scripts say what the waits are.
- [ ] **Step 4:** all tests pass.
- [ ] **Step 5:** commit `test: the sweep waits by the touch that follows`.

### Task 2: A program on the emulator reads the box

**Files:**
- Create: `suffix-engine/emulator/helper/Box.java`, `suffix-engine/emulator/box.py`, `suffix-engine/emulator/test_box.py`

**Interfaces (produces):**
- The program's lines on standard input and its one-line answers:
  - `text` → `text <escaped>` | `hint <escaped>` (the box shows its hint) | `nobox`. Connects if it is not connected; reads every 100 ms until two reads in a row are equal, 3 s at most; stays connected.
  - `empty` → `yes` | `no`. Connects if needed; looks every 50 ms until the box shows its hint or holds no text, 1.5 s at most.
  - `release` → `ok` (lets go of the accessibility service; nothing if not connected). `quit` ends it. On start it prints `ready`.
  - Escapes: `\\` for a backslash, `\n`, `\r`, `\t`.
  - `Looper.prepareMainLooper()` first; `UiAutomation(Looper, IUiAutomationConnection)`, `UiAutomationConnection()`, `connect()` and `disconnect()` by reflection, as the spike in `/home/kadirhas/.local/share/eklemeli-wp41-emulator/spike/src/Box.java`.
- `box.parse(reply) -> (kind, text)`; `box.escape(text)` (used by the tests' stand-in).
- `box.tools(adb, env=os.environ) -> (javac, d8, android_jar)`: the JDK from `JAVA_HOME_21`, else `JAVA_HOME`, else the newest `~/.local/share/ekle-toolchain/jdk-21*`; the kit from `ANDROID_HOME`, else two folders above `adb`; the newest `build-tools/*/d8` and `platforms/*/android.jar`. Raises `box.Missing("<what is missing>")`.
- `box.build(adb) -> str`: `suffix-engine/emulator/build/box.jar`, compiled only when missing or older than `helper/Box.java` (`javac -source 11 -target 11`, `d8 --min-api 30`).
- `box.Box(command, limit=8.0)`: `start()`, `text() -> str | None` (the hint is returned as the text; `None` for `nobox`), `empty() -> bool`, `release()`, `stop()`. A reply that does not come within `limit`, or a dead program: the program is started once more and asked again; if that fails too, `box.Gone` is raised.
- `box.start(adb, sh) -> Box | None`: builds, pushes to `/data/local/tmp/eklemeli-box.jar`, starts `adb shell CLASSPATH=... app_process / Box`; prints one line with the reason and returns `None` when it cannot.

- [ ] **Step 1: failing tests** (`test_box.py`; the stand-in is a small Python program the test writes into a temporary folder and `Box([sys.executable, path])` runs)

```python
def test_a_reply_is_read_with_its_new_lines(self):
    self.assertEqual(("text", 'a\nb\t"c" \\ ğ'), box.parse('text a\\nb\\t"c" \\\\ ğ'))
    self.assertEqual(("hint", "İleti gönder"), box.parse("hint İleti gönder"))
    self.assertEqual(("nobox", ""), box.parse("nobox"))
    self.assertEqual(("text", ""), box.parse("text "))
    for text in ["", "a\\nb", "x\ny\r\tz\\", "ş ç 'q' \"w\""]:
        self.assertEqual(("text", text), box.parse("text " + box.escape(text)))
def test_the_text_the_hint_and_no_box(self):      # stand-in answers text / hint / nobox in turn
    self.assertEqual(["Gel \nGit ", "İleti gönder", None], [reader.text(), reader.text(), reader.text()])
def test_empty_and_release(self):                   # stand-in: empty -> yes, then no; release -> ok
def test_a_program_that_died_is_started_once_more(self):   # stand-in exits after its first answer
    self.assertEqual(["a", "a"], [reader.text(), reader.text()])
def test_a_program_that_never_answers_is_given_up(self):   # stand-in prints ready, then sleeps; limit=0.5
    with self.assertRaises(box.Gone): reader.text()
def test_what_is_missing_is_named(self):            # tools() with ANDROID_HOME and the JDK pointing at empty folders
    with self.assertRaises(box.Missing) as missing: box.tools("/nowhere/platform-tools/adb", {"JAVA_HOME_21": empty, "ANDROID_HOME": empty})
    self.assertIn("javac", str(missing.exception))
def test_the_newest_tools_of_the_kit_are_taken(self):     # fake tree with build-tools/36.0.0 and 37.0.0, platforms/android-35 and android-37.0
def test_the_program_is_built_again_only_when_its_source_is_newer(self):  # box.stale(source, jar)
```

- [ ] **Step 2:** the tests fail (no module `box`).
- [ ] **Step 3:** write `Box.java` and `box.py`. Replies are read from an unbuffered binary pipe with `select` so that a limit can end a read.
- [ ] **Step 4:** the tests pass; `box.build` compiles the program on this computer.
- [ ] **Step 5 (emulator):** with 0.25.0 installed and the message box open, type ten lines of `mark-list.txt` (among them one with `"` and one with `^`) and after each read the box with the program and with the screen dump: the ten pairs are equal; an emptied box gives the hint by both and `empty()` is true; `dumpsys accessibility` shows no UiAutomation service after `release()`. Write down the time of a read.
- [ ] **Step 6:** commit `test: a program on the emulator reads the text box`.

### Task 3: The scripts read with the program, and emptying is checked

**Files:**
- Modify: `suffix-engine/emulator/type_list.py`, `type_marks.py`, `sweep.py`; tests beside them

**Interfaces:**
- Consumes: `box.Box`, `box.start`, `box.Gone` (Task 2); `Pace` (Task 1).
- Produces: `type_list.BOX = None` (a started `box.Box`, set by the sweep); `type_list.read_box() -> str | None` (the program if `BOX`, else the screen dump as `type_marks.field_text` reads it; on `box.Gone` it prints one line, sets `BOX = None` and reads with the dump); `type_list.clear(pace)` with `BOX`: the two key steps with `pace.empty` between, `BOX.empty()`; if not empty, once more with 0.4 s waits; if still not, prints `the box still holds text`; then `BOX.release()`. Without `BOX` as today.
- `type_marks.type_line` and `type_list.type_field`: after the touches `time.sleep(pace.end)`, then `read_box()` (`""` for no box in `type_line`, `None` in `type_field`, as today).
- The fast pace's `end` becomes 0.2 and `empty` 0.15 when the program reads, and stays 0.6 and 0.4 with the dump.
- `sweep.run_all`: the program is started after each run's `clean_start` (the first `adb root` restarts adbd) and stopped after the run; `"reading the box with the screen dump: <reason>"` where it cannot start.

- [ ] **Step 1: failing tests** with a stand-in object for `BOX` (methods `text`, `empty`, `release` that record their calls) and `type_list.sh` replaced by a recorder:
  - `clear` with a box that is empty: one pair of key steps with `sleep 0.15`, then `empty`, then `release`, in that order.
  - `clear` with a box that is empty only the second time: two pairs of key steps, the second with `sleep 0.4`.
  - `clear` with a box that is never empty: two pairs, the printed line, `release` still called.
  - `read_box` with a box that raises `box.Gone`: the dump is asked, `type_list.BOX` is `None` afterwards.
  - `type_line` asks for the touches, then reads; the returned text is the box's.
- [ ] **Step 2–4:** fail, implement, pass.
- [ ] **Step 5 (emulator):** `sweep.py run - --only short-words,marks --out <folder>`: both lists as their baselines; the log shows no fallback line.
- [ ] **Step 6:** commit `test: the sweep reads the box with its program and checks that it is empty`.

### Task 4: A clean start waits for what it needs

**Files:**
- Modify: `suffix-engine/emulator/sweep.py`, `test_sweep.py`

**Interfaces (produces):**
- `sweep.wait_until(check, limit, every=0.5, sleep=time.sleep, clock=time.time) -> bool`: calls `check()` until it is true or `limit` seconds passed; the answer says which.
- `sweep.settled(looks) -> bool`: true when the last two of `looks` are equal and not empty.
- `open_field(package, last)`: after `am start`, up to 6 s for `mInputShown=true`; if it is not there, the tap on the box and up to 4 s more. Then, if `last` (the start that is typed on), the fixed 12 s; else at least 3 s and until the listing of the word lists on disk (`ls -l` of the package's `files/dicts/*/`, path read off the emulator in Step 1) is the same in two looks 1.5 s apart, 12 s at most.
- `clean_start` calls `open_field(package, last=again == 2)`.

- [ ] **Step 1 (emulator):** find where 0.25.0 keeps its copied word lists after a clean start and what `ls -l` shows there for the release package (as root) and the debug package (`run-as`).
- [ ] **Step 2: failing tests**

```python
def test_a_wait_ends_when_its_condition_is_met_or_its_time_is_up(self):
    answers, slept = iter([False, False, True]), []
    now = [0.0]
    self.assertTrue(sweep.wait_until(lambda: next(answers), 6, 0.5, sleep=lambda s: (slept.append(s), now.__setitem__(0, now[0] + s)), clock=lambda: now[0]))
    self.assertEqual([0.5, 0.5], slept)
    self.assertFalse(sweep.wait_until(lambda: False, 2, 0.5, sleep=lambda s: now.__setitem__(0, now[0] + s), clock=lambda: now[0]))
def test_the_word_lists_are_settled_when_two_looks_agree(self):
    self.assertFalse(sweep.settled(["a 10"]))
    self.assertFalse(sweep.settled(["", ""]))
    self.assertFalse(sweep.settled(["a 10", "a 20"]))
    self.assertTrue(sweep.settled(["a 10", "a 20", "a 20"]))
```

- [ ] **Step 3–4:** implement, pass.
- [ ] **Step 5 (emulator):** `sweep.py run - --only short-words,twins-swedish-keys,plain-english-first --out <folder>` (the three layouts): all as their baselines; the seconds of a clean start before and after are written down.
- [ ] **Step 6:** commit `test: a clean start waits for the keyboard and its word lists`.

### Task 5: The pace is found, and the proof

**Files:**
- Modify: `suffix-engine/emulator/sweep.py` (the defaults, the docstring's times), `docs/wp29-notes.md` (the table's minutes), `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (7.28's "it takes time", a state line, what was settled under 7.35)
- Create: `docs/wp41-notes.md`

- [ ] **Step 1:** the five quick Turkish-layout lists (`space,short-words,suggestions,languages,twin-choices`) at `--short 0.05` and at `--short 0.0`, each with `--bar` at the full pause and at twice it: per setting the lines that differ and the lines typed twice. A setting is good when nothing differs; among the good ones the default is the one with the fewest second typings, and of those the slower `--short` (room for a busy computer). If a line differs at every setting, type it `--steady`: as the baseline there means the pace is the cause and the rule for its touch gets a longer wait (named in `kinds`); not as the baseline there means the pace is not the cause, and it is reported, not fitted.
- [ ] **Step 2:** the defaults in `sweep.py`; tests of Task 1 follow the chosen values.
- [ ] **Step 3:** the whole sweep twice, one after the other, each into its own folder outside the repository: both end with 0. Minutes of each run and of everything beside the old 185.
- [ ] **Step 4:** `docs/wp41-notes.md` (what was measured, what was built, how to run, the two sweeps' times per list, what was tried and gave nothing, what is left); the minutes in `docs/wp29-notes.md` and 7.28; the state line.
- [ ] **Step 5:** commit `docs: the sweep at its new pace, typed twice`.

### Task 6: Review, merge

- [ ] An independent review of the whole branch against 7.35 and this plan (fresh context, the diff and the two documents); its findings fixed with tests or written into the notes as left.
- [ ] If the proof of Task 5 is met: search the outgoing commits for work mentions, fast-forward `main`, push. No tag. Emulator shut down.
