#!/usr/bin/env python3
"""Types every list of this folder on the emulator with one build and says what changed.

    sweep.py run <apk|-> [--quick] [--only NAME[,NAME]] [--out DIR] [--package P]
                         [--pause S] [--short S] [--bar S] [--steady]
    sweep.py compare <DIR>
    sweep.py accept <DIR> [--only NAME[,NAME]]

The lists hold made-up words and sentences, each with a group of rules behind it (the comma and
the dot, digits, names, slips in English words, the sentence's language, plain typing, the rules
at the space, short words, Swedish `å` and `ä` from a plain `a`, and the choice among such spellings of letters that are no
word). `baseline/<run>.tsv` holds, line by line, what the last released
version wrote for them. `run` installs the APK ("-" keeps the installed one), and for each run
gives the keyboard a clean start (its data cleared, the settings of the run written, started
three times: the first start after its data was cleared can read half a word list; once the
keyboard shows, the first two starts wait only until the copied word lists no longer change,
the third a fixed time), types the
list, writes `<DIR>/<run>.tsv` and prints every line that came out other than the baseline has
it. A line that differs is typed a second time, and only what differs twice is reported: the
emulator drops a touch now and then. (A list's first run, before it has a baseline, is measured
against what the list itself expects; and a line with a backspace or a tap on the bar is never
typed twice, because the keyboard remembers a word taken back and a word tapped.) The command ends with 1 if a line differs.

A difference is a defect, or a change that was meant. A change that was meant is taken over
with `accept`, which writes the results of a run over the baseline: the commit that changes a
rule then shows in its diff of `baseline/` what the rule changed on screen.

The wait behind a touch is chosen by the touch that follows it: `--short` before a letter or a
digit, where the keyboard only has to have taken the key before; `--pause` before a key that
writes a word, takes one back or changes the keys, and behind the last touch of a line; `--bar`
before a tap on the bar. `--steady` waits `--pause` behind every touch, as the lists were typed
before, and reads the box with a dump of the screen as before: a line that differs can be typed
that way to tell the pace from the keyboard.

One list, `space`, is always typed that way: its last lines tap the same word four times, and
what the keyboard has learned and taken back by the fourth follows the minutes that passed.

The box is read by a small program that `box.py` builds and starts on the emulator for each list
(`helper/Box.java`); where it cannot be built or started the run says so and reads with the dump.

`--quick` types the runs marked quick (the rules at the space and the newest lists), about 40
minutes; all runs take about an hour and 40 minutes (`docs/wp41-notes.md`).

Before a run: the emulator `eklemeli` is up (1080 pixels wide, Android 15, `adb root` allowed)
and its message app is installed; nothing else is asked. If another emulator is up too, say which
one is meant: `export ANDROID_SERIAL=emulator-5554`. The package is the release one
(`io.github.kadirhas.eklemeli`, also the recording build) unless `--package` names the debug one.
"""
import argparse
import os
import shutil
import subprocess
import sys
import tempfile
import time

import box
import type_list
import type_marks

HERE = os.path.dirname(os.path.abspath(__file__))
BASELINE = os.path.join(HERE, "baseline")
RELEASE = "io.github.kadirhas.eklemeli"
SERVICE = "helium314.keyboard.latin.LatinIME"
OTHERS = "de§KeyboardLayoutSet=MAIN:qwerty;fr§KeyboardLayoutSet=MAIN:qwertz;hu§KeyboardLayoutSet=MAIN:qwerty;"
SUBTYPES = {
    # the layout, then which language comes first
    ("tr", "tr"): "tr§KeyboardLayoutSet=MAIN:turkish,SecondaryLocales=en-US:sv,SupportTouchPositionCorrection",
    ("us", "tr"): "tr§KeyboardLayoutSet=MAIN:qwerty,SecondaryLocales=en-US,SupportTouchPositionCorrection",
    ("us", "en"): "en-US§KeyboardLayoutSet=MAIN:qwerty,SecondaryLocales=tr,SupportTouchPositionCorrection",
    ("sv", "sv"): "sv§KeyboardLayoutSet=MAIN:qwerty+,SecondaryLocales=tr:en-US,SupportTouchPositionCorrection",
}


class Run:
    """One list typed from a clean start: `kind` is the script that reads it (`marks` for
    `type_marks.py`, `list` for `type_list.py` with its `part`), `layout` the keys, `first` the
    keyboard's first language. A `steady` run is typed the old way whatever the sweep's pace: the
    full pause behind every touch, the box read with a dump of the screen."""

    def __init__(self, name, list, kind, layout, part=None, first="tr", quick=False, steady=False):
        self.name, self.list, self.kind, self.layout = name, list, kind, layout
        self.part, self.first, self.quick, self.steady = part, first, quick, steady


RUNS = [
    # Steady: its last lines tap one word four times (`this_is_a_beauL...`), and which word the bar
    # offers at the fourth tap follows what the keyboard has learned and taken back by then. The
    # engine takes a word back only within a minute of learning it (`UNLEARN_MILLIS`), so that
    # depends on how fast the list is typed: at the pace of the baseline the fourth tap writes
    # `beautiful`, at the new pace `beauty`, and with five seconds behind each such line three
    # other lines change (typed on 2027-01-02). The baseline was typed the old way; so is the list.
    Run("space", "space-list.txt", "marks", "tr", quick=True, steady=True),
    Run("short-words", "short-list.txt", "marks", "tr", quick=True),
    Run("suggestions", "suggestion-list.txt", "marks", "tr", quick=True),
    Run("languages", "language-list.txt", "marks", "tr", quick=True),
    Run("twins", "twin-list.txt", "marks", "tr", quick=True),
    Run("twins-swedish-keys", "twin-list.txt", "marks", "sv", first="sv"),
    Run("twin-choices", "twin-choice-list.txt", "marks", "tr", quick=True),
    Run("marks", "mark-list.txt", "marks", "tr"),
    Run("digits", "digit-list.txt", "marks", "tr"),
    Run("names", "name-list.txt", "marks", "tr"),
    Run("names-plain", "name-list.txt", "marks", "us"),
    Run("plain-turkish-first", "plain-list.txt", "list", "us", part="turkish first"),
    Run("plain-english-first", "plain-list.txt", "list", "us", part="english first", first="en"),
]


def settings(run):
    """The keyboard's settings file for a run: its layout and languages, and the number row shown."""
    subtype = SUBTYPES[(run.layout, run.first)]
    return "\n".join([
        "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>",
        "<map>",
        '    <string name="additional_subtypes">%s%s</string>' % (OTHERS, subtype),
        '    <string name="enabled_subtypes">%s</string>' % subtype,
        '    <string name="selected_subtype">%s</string>' % subtype,
        '    <boolean name="show_number_row" value="true" />',
        "</map>",
    ]) + "\n"


def named(lines):
    """A name for each line: the line itself, and for a line typed a second time "<line> (again)"."""
    seen, out = {}, []
    for line in lines:
        times = seen.get(line, 0)
        seen[line] = times + 1
        out.append(line if not times else "%s (again)" % line if times == 1 else "%s (again %d)" % (line, times))
    return out


def lines_of(run):
    """What names each line of a run's list, in the order it is typed."""
    return list(expected_of(run))


def expected_of(run):
    """{name of a line: what its list expects the field to hold}, in the order of the list. For a
    word list that is the line itself; its capitals may come out otherwise."""
    path = os.path.join(HERE, run.list)
    if run.kind == "marks":
        entries = type_marks.read_list(path, run.layout)
        return dict(zip(named([keys for keys, _ in entries]), [expected for _, expected in entries]))
    entries = type_list.read_list(path)[run.part]
    return dict(zip(named(["%s | %s" % entry for entry in entries]), [line for _, line in entries]))


def write_rows(path, rows):
    with open(path, "w", encoding="utf-8") as tsv:
        for line, got in rows:
            tsv.write("%s\t%s\n" % (line, got.replace("\n", "\\n")))


def read_rows(path):
    rows = []
    with open(path, encoding="utf-8") as lines:
        for raw in lines:
            line, tab, got = raw.rstrip("\n").partition("\t")
            if tab:
                rows.append((line, got.replace("\\n", "\n")))
    return rows


def same_for(run):
    """How two results of a line of [run] are compared. Word for word; a word list without the
    capital of its first letter: a line typed alone starts the box and gets the keyboard's capital,
    the same line typed in a group does not, and which of the two happened is the run's doing."""
    if run.kind != "list":
        return lambda a, b: a == b
    return lambda a, b: a == b or (bool(a) and bool(b) and a[1:] == b[1:] and type_list.same(a[0], b[0]))


def differing(before, now, same=lambda a, b: a == b):
    """[(line, what the baseline holds, what the run wrote)] for every line the two do not share
    by [same]; None on the side that lacks the line."""
    old, new = dict(before), dict(now)
    out = [(line, got, new.get(line)) for line, got in before if line not in new or not same(got, new[line])]
    out += [(line, None, got) for line, got in now if line not in old]
    return out


def shown(text):
    return "(no such line)" if text is None else "[%s]" % text.replace("\n", "\\n")


def report(differences, counts, out=sys.stdout):
    """Prints what differs, run by run; True if nothing does."""
    clean = True
    for name, lines in differences.items():
        if not lines:
            out.write("%-22s %d lines, all as the baseline\n" % (name, counts[name]))
            continue
        clean = False
        out.write("%-22s %d lines, %d differ from the baseline:\n" % (name, counts[name], len(lines)))
        for line, before, now in lines:
            out.write("    %-34s %s -> %s\n" % (line, shown(before), shown(now)))
    return clean


# ---- the emulator ----------------------------------------------------------------------------


def adb(*args):
    return subprocess.run([type_list.ADB] + list(args), capture_output=True, text=True).stdout


def wait_until(check, limit, every=0.5, sleep=time.sleep, clock=time.time):
    """Asks [check] every [every] seconds until it says yes (True) or [limit] seconds have passed (False)."""
    deadline = clock() + limit
    while True:
        if check():
            return True
        if clock() >= deadline:
            return False
        sleep(every)


def lists_command(package):
    """The shell line that lists the word lists the keyboard has copied for itself, with sizes and times."""
    folder = "/data/user/0/%s/files/dicts/*/" % package
    if package == RELEASE:
        return "ls -l %s 2>&1" % folder  # as root: the clean start has asked for it
    return "run-as %s sh -c 'ls -l %s' 2>&1" % (package, folder)


def settled(looks):
    """True when the last two looks at the word lists show the same files, sizes and times: nothing is being copied."""
    return len(looks) >= 2 and looks[-1] == looks[-2] and bool(looks[-1]) and "No such file" not in looks[-1]


def sizes(listing):
    """The word lists of a listing as "language bytes, ...", for the run's log; "none" where there are none."""
    found, language = [], None
    for line in listing.splitlines():
        fields = line.split()
        if line.startswith("/") and line.rstrip().endswith(":"):
            language = line.rstrip().rstrip(":").rstrip("/").rsplit("/", 1)[-1]
        elif language and len(fields) >= 8 and fields[-1].endswith(".dict") and fields[4].isdigit():
            found.append("%s %s" % (language, fields[4]))
    return ", ".join(found) or "none"


def open_field(package, last=True):
    """Opens the message app's box with the keyboard selected, and waits. The start that is typed on
    ([last]) gets a fixed wait for the keyboard to read its word lists: nothing outside says when it
    has. A start before it only has to leave the lists copied: it waits until two looks at them
    agree, and no longer than the fixed wait.

    The waits for the keyboard to show are fixed too. What the emulator reports about it
    (`mInputShown`) is not to be trusted in the first seconds after the keyboard was stopped and
    selected again: it still stands from the keyboard before, and a keyboard that shows at once
    is hidden again when the message app comes to the front."""
    adb("shell", "ime", "enable", "%s/%s" % (package, SERVICE))
    adb("shell", "ime", "set", "%s/%s" % (package, SERVICE))
    adb("shell", "am", "force-stop", "com.google.android.apps.messaging")
    adb("shell", "am", "start", "-a", "android.intent.action.SENDTO", "-d", "sms:5551234")
    time.sleep(6)
    if "mInputShown=true" not in adb("shell", "dumpsys", "input_method"):
        adb("shell", "input", "tap", "400", "2170")
        time.sleep(4)
    if last:
        time.sleep(12)
        return
    time.sleep(3)
    looks = []
    wait_until(lambda: looks.append(adb("shell", lists_command(package)).strip()) or settled(looks), 9, 1.5)


def clean_start(run, package):
    """The keyboard with its data cleared, the run's settings, and its word lists read."""
    adb("shell", "am", "force-stop", package)
    adb("shell", "pm", "clear", package)
    with tempfile.NamedTemporaryFile("w", suffix=".xml", encoding="utf-8", delete=False) as file:
        file.write(settings(run))
    adb("push", file.name, "/data/local/tmp/sweep.xml")
    os.unlink(file.name)
    folder = "/data/user_de/0/%s/shared_prefs" % package
    target = "%s/%s_preferences.xml" % (folder, package)
    if package == RELEASE:
        adb("root")
        time.sleep(3)
        adb("shell", "U=$(stat -c %%U /data/user_de/0/%s); mkdir -p %s; cp /data/local/tmp/sweep.xml %s; "
                     "chown -R $U:$U %s; chmod 771 %s; chmod 660 %s; restorecon -R %s"
            % (package, folder, target, folder, folder, target, folder))
    else:
        adb("shell", "run-as %s sh -c 'mkdir -p %s && cat /data/local/tmp/sweep.xml > %s'" % (package, folder, target))
    time.sleep(4)
    listings = []
    for again in range(4):
        if again:
            adb("shell", "am", "force-stop", package)
            time.sleep(3)
        open_field(package, last=again >= 2)
        listings.append(adb("shell", lists_command(package)).strip())
        if again >= 2 and listings[-1] == listings[-2]:
            break  # the start that is typed on found the lists as the start before left them
    else:
        sys.exit("the word lists of %s still change after four starts" % package)
    print("word lists: %s" % sizes(listings[-1]), flush=True)
    if not type_list.ours_is_showing(package):
        sys.exit("the keyboard of %s does not show after a clean start" % package)


def type_marks_run(run, package, pace, before):
    """[(line, what the box held)] and how many lines were typed a second time."""
    rows, twice = [], 0
    entries = type_marks.read_list(os.path.join(HERE, run.list), run.layout)
    for name, (keys, _) in zip(lines_of(run), entries):
        if not type_list.ours_is_showing(package):
            sys.exit("the keyboard of %s is not selected or not showing; stopped in %s after %d lines" % (package, run.name, len(rows)))
        got = type_marks.type_line(keys, pace, run.layout)
        if before.get(name, got) != got and not teaches(keys):
            got = type_marks.type_line(keys, pace, run.layout)
            twice += 1
        rows.append((name, got))
        print("%s %-30s %s" % (run.name, name, shown(got)), flush=True)
    type_list.clear()
    return rows, twice


def teaches(keys):
    """True for a line that is not typed a second time: a backspace in it takes a word back, and a
    tap on the bar (L, C, R) writes a word that then moves up in the bar. The keyboard remembers
    both, and the lines after it would come out otherwise."""
    return any(sign in keys for sign in "<LCR")


def type_list_run(run, package, pace, before):
    """[(line, what the box held)] and how many lines were typed a second time."""
    rows, twice = [], 0
    entries = type_list.read_list(os.path.join(HERE, run.list))[run.part]
    for group, lines in type_list.batches(entries):
        if not type_list.ours_is_showing(package):
            sys.exit("the keyboard of %s is not selected or not showing; stopped in %s after %d lines" % (package, run.name, len(rows)))
        names = ["%s | %s" % (group, line) for line in lines]
        got = type_list.split_field(type_list.type_field(lines, pace), lines)
        if got is None or any(not type_list.same(before.get(name, text), text) for name, text in zip(names, got)):
            # a word split or swallowed, or a line other than the baseline: one by one, a second time
            got = [(type_list.type_field([line], pace) or "").strip() for line in lines]
            twice += len(lines)
        rows += list(zip(names, got))
        print("%s: %d of %d lines" % (run.name, len(rows), len(entries)), flush=True)
    type_list.clear()
    return rows, twice


def chosen(only, quick):
    runs = [run for run in RUNS if not quick or run.quick]
    if only:
        wanted = only.split(",")
        unknown = [name for name in wanted if name not in [run.name for run in RUNS]]
        if unknown:
            sys.exit("no run named %s; the runs are %s" % (", ".join(unknown), ", ".join(run.name for run in RUNS)))
        runs = [run for run in RUNS if run.name in wanted]
    return runs


def baseline_of(run):
    path = os.path.join(BASELINE, run.name + ".tsv")
    return read_rows(path) if os.path.exists(path) else []


def measure_of(run):
    """What a line is typed a second time against: the baseline, or on a list's first run what the list expects."""
    return dict(baseline_of(run)) or expected_of(run)


def not_ready(state):
    """What to tell whoever started a run when `adb get-state` answered [state]; None if the emulator answers."""
    if state.strip() == "device":
        return None
    return ("adb reaches no emulator, or more than one is up (see `adb devices`): start the emulator, "
            "or name it with ANDROID_SERIAL=emulator-<port>")


def way_of(run, pace, program):
    """(the waits, whether the program reads the box) for one run: the sweep's, or for a steady run the old way."""
    return (type_list.Pace.steady(pace.full), False) if run.steady else (pace, program)


def run_all(apk, runs, out_dir, package, pace, program=True):
    problem = not_ready(adb("get-state"))
    if problem:
        sys.exit(problem)
    os.makedirs(out_dir, exist_ok=True)
    if apk != "-":
        print(adb("install", "-r", "-d", apk).strip().splitlines()[-1], flush=True)
    version = [line.strip() for line in adb("shell", "dumpsys", "package", package).splitlines() if "versionName" in line]
    print("typing with %s %s" % (package, version[0] if version else "(not installed)"), flush=True)
    begun, lines = time.time(), 0
    for run in runs:
        started = time.time()
        clean_start(run, package)
        print("%s: clean start in %d seconds" % (run.name, round(time.time() - started)), flush=True)
        before = measure_of(run)
        typing = type_marks_run if run.kind == "marks" else type_list_run
        # started for each run: the clean start's first `adb root` starts adbd anew, and the program with it
        waits, reads = way_of(run, pace, program)
        type_list.BOX = box.start(type_list.ADB) if reads else None
        try:
            rows, twice = typing(run, package, waits, before)
        finally:
            if type_list.BOX is not None:
                type_list.BOX.stop()
                type_list.BOX = None
        write_rows(os.path.join(out_dir, run.name + ".tsv"), rows)
        lines += len(rows)
        print("%s: %d lines in %d minutes, %d typed twice" % (run.name, len(rows), round((time.time() - started) / 60), twice), flush=True)
    print("everything: %d lines in %d minutes" % (lines, round((time.time() - begun) / 60)), flush=True)
    return compare(out_dir, runs)


def compare(out_dir, runs=None):
    differences, counts = {}, {}
    for run in runs or RUNS:
        path = os.path.join(out_dir, run.name + ".tsv")
        if not os.path.exists(path):
            continue
        rows = read_rows(path)
        counts[run.name] = len(rows)
        differences[run.name] = differing(baseline_of(run), rows, same_for(run))
    return report(differences, counts)


def accept(out_dir, runs):
    os.makedirs(BASELINE, exist_ok=True)
    for run in runs:
        path = os.path.join(out_dir, run.name + ".tsv")
        if os.path.exists(path):
            shutil.copyfile(path, os.path.join(BASELINE, run.name + ".tsv"))
            print("baseline/%s.tsv is now the result of %s" % (run.name, out_dir))


def pace_of(args):
    """The waits of a run: by the touch that follows, or with `--steady` the same behind every touch."""
    if args.steady:
        return type_list.Pace.steady(args.pause)
    return type_list.Pace(args.short, args.pause, args.pause if args.bar is None else args.bar, 0.2, 0.15)


def arguments(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    modes = parser.add_subparsers(dest="mode", required=True)
    typing = modes.add_parser("run")
    typing.add_argument("apk")
    typing.add_argument("--quick", action="store_true")
    typing.add_argument("--only")
    typing.add_argument("--out", default="sweep-out")
    typing.add_argument("--package", default=RELEASE)
    typing.add_argument("--pause", type=float, default=0.45, help="the wait before a key that writes, and behind a line")
    typing.add_argument("--short", type=float, default=0.05, help="the wait before a letter")
    typing.add_argument("--bar", type=float, default=None, help="the wait before a tap on the bar (the full pause if not given)")
    typing.add_argument("--steady", action="store_true", help="the full pause behind every touch, as before 2027")
    comparing = modes.add_parser("compare")
    comparing.add_argument("dir")
    accepting = modes.add_parser("accept")
    accepting.add_argument("dir")
    accepting.add_argument("--only")
    return parser.parse_args(argv)


def main():
    args = arguments()
    if args.mode == "run":
        clean = run_all(args.apk, chosen(args.only, args.quick), args.out, args.package, pace_of(args), program=not args.steady)
    elif args.mode == "compare":
        clean = compare(args.dir)
    else:
        accept(args.dir, chosen(args.only, False))
        clean = True
    sys.exit(0 if clean else 1)


if __name__ == "__main__":
    main()
