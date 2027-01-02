#!/usr/bin/env python3
"""Types a list of words and sentences on the emulator's keyboard and says how they came out.

    type_list.py run <list> <label> --part "turkish first" [--package P] [--out DIR] [--pause S]
    type_list.py compare <a.tsv> <b.tsv>

`run` types every line of one part of the list with the plain letters of a keyboard that has no
key for the Turkish letters (c g i o s u for ç ğ ı ö ş ü), key by key at the key centres of the
US layout on the 1080-pixel-wide emulator with the number row shown, reads the text field back
and writes `<label>.tsv`: group, expected, typed, got, one line of the list a row. Words are
typed several to a field with a space after each; a sentence is typed alone. If the field does
not hold as many words as were typed, the words of that field are typed again one by one.

`compare` prints for each of the two files, by group of the list: how many words came out right,
as another word, or were left as typed; and every line the first file got right and the second
did not.

Before a run: the emulator is up, the keyboard under test is selected with Turkish on the
layout `qwerty`, and a text field is open with the keyboard showing (`docs/wp9-notes.md`,
"On the emulator").
"""
import argparse
import html
import os
import re
import subprocess
import sys
import time

import box

ADB = os.environ.get("ADB", "adb")
PLAIN = {"ç": "c", "ğ": "g", "ı": "i", "ö": "o", "ş": "s", "ü": "u"}

# Key centres of the US layout with the number row shown, 1080 pixels wide.
KEYS = {" ": (540, 2190)}
for _n, _c in enumerate("qwertyuiop"):
    KEYS[_c] = (54 + 108 * _n, 1770)
for _n, _c in enumerate("asdfghjkl"):
    KEYS[_c] = (108 + 108 * _n, 1906)
for _n, _c in enumerate("zxcvbnm"):
    KEYS[_c] = (216 + 108 * _n, 2046)

WORDS_PER_FIELD = 6

# The kind of a touch says how long the touch before it is waited behind: a letter only has to be
# taken, and the touch itself waits for that; a key that writes a word (the space, a mark, enter),
# takes one back or changes the keys needs the keyboard's words to be ready; and a tap on the bar
# needs the bar to show them.
LETTER, WRITES, BAR_TAP = "letter", "writes", "bar"


class Pace:
    """The waits of a run, in seconds: `short` behind a touch that a letter follows, `full` behind
    one that a writing key follows and behind the last of a line, `bar` before a tap on the bar,
    `end` before the box is read, `empty` behind each step of emptying the box."""

    def __init__(self, short, full, bar, end, empty):
        self.short, self.full, self.bar, self.end, self.empty = short, full, bar, end, empty

    @staticmethod
    def steady(pause):
        """Every touch followed by the same wait, as the lists were typed before the waits had kinds."""
        return Pace(pause, pause, pause, 0.6, 0.4)


def pace_of(pace):
    """A pace as it is; a number is the steady pace with that wait."""
    return pace if isinstance(pace, Pace) else Pace.steady(pace)


def tap_line(points, kinds, pace):
    """The shell line that touches [points] in order: behind each touch the wait the kind of the
    next touch asks for, behind the last the full one."""
    if len(points) != len(kinds):
        raise ValueError("%d touches with %d kinds" % (len(points), len(kinds)))
    wait = {LETTER: pace.short, WRITES: pace.full, BAR_TAP: pace.bar}
    steps = []
    for at, (x, y) in enumerate(points):
        behind = wait[kinds[at + 1]] if at + 1 < len(points) else pace.full
        steps.append("input tap %d %d; sleep %s" % (x, y, behind))
    return "; ".join(steps)


def kinds_of(text):
    """The kind of each touch of plain text: its only key that writes is the space."""
    return [WRITES if c == " " else LETTER for c in text]


def plain(text):
    """The letters someone types who has no key for the Turkish letters, in small letters."""
    small = text.replace("İ", "i").replace("I", "i").lower()
    return "".join(PLAIN.get(c, c) for c in small)


def same(expected, got):
    """True if `got` is `expected` but for capitals; a capital I or İ stands for either small letter."""
    if len(expected) != len(got):
        return False
    for e, g in zip(expected, got):
        if e == g:
            continue
        if g in "Iİ" and e in "ıiIİ":
            continue
        if e in "Iİ" and g in "ıiIİ":
            continue
        if e.lower() == g.lower():
            continue
        return False
    return True


def read_list(path):
    """The list as {part: [(group, line)]}, in the order of the file."""
    parts = {}
    part = group = None
    with open(path, encoding="utf-8") as lines:
        for raw in lines:
            line = raw.strip()
            if line.startswith("## part:"):
                part = line[len("## part:"):].strip()
                parts[part] = []
                group = None
            elif line.startswith("## group:"):
                group = line[len("## group:"):].strip()
            elif line and not line.startswith("#"):
                if part is None or group is None:
                    raise ValueError("a line before the first part and group: " + line)
                parts[part].append((group, line))
    return parts


def batches(entries):
    """Lines of one group typed into one field: words several together; a sentence alone, and so
    every word of a group whose name ends in "each alone" (a word that must start a sentence)."""
    out = []
    for group, line in entries:
        alone = " " in line or group.endswith("each alone")
        last = out[-1] if out else None
        if alone or last is None or last[0] != group or last[2] or len(last[1]) >= WORDS_PER_FIELD:
            out.append((group, [line], alone))
        else:
            last[1].append(line)
    return [(group, lines) for group, lines, _ in out]


def split_field(got, lines):
    """What the field holds for each typed line, or None if it cannot be told apart."""
    if got is None:
        return None
    if len(lines) == 1:
        return [got.strip()]
    words = got.split()
    return words if len(words) == len(lines) else None


def outcome(expected, typed, got):
    """right, left (as typed) or another, word by word; a line whose words cannot be matched counts as another."""
    e, t, g = expected.split(), typed.split(), got.split()
    if len(g) != len(e):
        return {"right": 0, "left": 0, "another": len(e)}
    counts = {"right": 0, "left": 0, "another": 0}
    for ew, tw, gw in zip(e, t, g):
        counts["right" if same(ew, gw) else "left" if same(tw, gw) else "another"] += 1
    return counts


def read_tsv(path):
    rows = []
    with open(path, encoding="utf-8") as lines:
        for line in lines:
            fields = line.rstrip("\n").split("\t")
            if len(fields) == 4:
                rows.append(tuple(fields))
    return rows


def summary(rows):
    """{group: counts} in the order of the rows, with "in all" last."""
    groups = {}
    total = {"right": 0, "left": 0, "another": 0}
    for group, expected, typed, got in rows:
        counts = outcome(expected, typed, got)
        mine = groups.setdefault(group, {"right": 0, "left": 0, "another": 0})
        for name, n in counts.items():
            mine[name] += n
            total[name] += n
    groups["in all"] = total
    return groups


def compare(a_path, b_path, out=sys.stdout):
    a, b = read_tsv(a_path), read_tsv(b_path)
    for path, rows in ((a_path, a), (b_path, b)):
        out.write("%s: %d lines\n" % (os.path.basename(path), len(rows)))
        out.write("  %-38s %6s %6s %8s %6s\n" % ("group", "words", "right", "another", "left"))
        for group, c in summary(rows).items():
            words = c["right"] + c["another"] + c["left"]
            out.write("  %-38s %6d %6d %8d %6d\n" % (group, words, c["right"], c["another"], c["left"]))
    by_line = {(group, expected): got for group, expected, _, got in b}
    worse = []
    for group, expected, typed, got in a:
        other = by_line.get((group, expected))
        if other is None:
            continue
        mine, theirs = outcome(expected, typed, got), outcome(expected, typed, other)
        if theirs["right"] < mine["right"]:
            worse.append((group, expected, got, other))
    out.write("right in %s and not in %s: %d lines\n" % (os.path.basename(a_path), os.path.basename(b_path), len(worse)))
    for group, expected, got, other in worse:
        out.write("  [%s] %s: %s -> %s\n" % (group, expected, got, other))
    return worse


# ---- the emulator ----------------------------------------------------------------------------


def sh(command):
    return subprocess.run([ADB, "shell", command], capture_output=True, text=True).stdout


def tap_text(text, pace):
    sh(tap_line([KEYS[c] for c in text], kinds_of(text), pace_of(pace)))


# A dump of the screen. The file of the dump before is removed in the same line: a dump that fails
# (it does while another program holds the accessibility service) writes none and says nothing, and
# the old file would be read as this line's text.
DUMP = "rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml >/dev/null"


def field():
    sh(DUMP)
    xml = sh("cat /sdcard/ui.xml")
    found = re.search(r'text="([^"]*)"[^>]*class="android.widget.EditText"', xml)
    return html.unescape(found.group(1)) if found else None


# The program that reads the box (a started `box.Box`), where a caller has started one; without it
# the box is read with a dump of the screen, which needs the longer waits of OLD_END and OLD_EMPTY.
BOX = None
OLD_END, OLD_EMPTY = 0.6, 0.4
EMPTY_KEYS = "input keycombination 113 29; sleep %s; input keyevent 67; sleep %s"  # all of it selected, then deleted


def lost(why):
    """The program that reads the box is gone: from here on the screen dump reads, and the run says so.
    What may be left of the program on the emulator is ended first, so that it cannot hold the
    accessibility service while the keyboard is typed on and the screen is dumped."""
    global BOX
    BOX = None
    sh(box.END_ON_DEVICE)
    time.sleep(1)
    print("reading the box with the screen dump from here on: %s" % why, flush=True)


def clear(pace=None):
    """Empties the box. With the program the waits are the pace's and the box is looked at: one that
    still holds text is emptied once more with the old waits. The program then lets go of the
    accessibility service, so that the line is typed with none on."""
    if BOX is None:
        wait = OLD_EMPTY if pace is None else max(pace_of(pace).empty, OLD_EMPTY)
        sh(EMPTY_KEYS % (wait, wait))
        return
    wait = OLD_EMPTY if pace is None else pace_of(pace).empty
    sh(EMPTY_KEYS % (wait, wait))
    try:
        if not BOX.empty():
            sh(EMPTY_KEYS % (OLD_EMPTY, OLD_EMPTY))
            if not BOX.empty():
                print("the box still holds text after it was emptied twice", flush=True)
        BOX.release()
    except box.Gone as why:
        lost(why)
        sh(EMPTY_KEYS % (OLD_EMPTY, OLD_EMPTY))


def end_wait(pace):
    """The wait between the last touch's own wait and the read: the pace's with the program, which
    reads until two reads agree; before a screen dump never less than the old one."""
    return pace.end if BOX is not None else max(pace.end, OLD_END)


def read_box(dump):
    """What the box holds, None if the screen has no text box: by the program where one is started, else by [dump]."""
    if BOX is not None:
        try:
            return BOX.text()
        except box.Gone as why:
            lost(why)
    return dump()


def ours_is_showing(package):
    selected = sh("settings get secure default_input_method").strip()
    shown = "mInputShown=true" in sh("dumpsys input_method")
    return selected.startswith(package + "/") and shown


def type_field(lines, pace):
    pace = pace_of(pace)
    clear(pace)
    for line in lines:
        tap_text(plain(line) + " ", pace)
    time.sleep(end_wait(pace))
    return read_box(lambda: field())


def run(list_path, label, part, package, out_dir, pause):
    entries = read_list(list_path)[part]
    path = os.path.join(out_dir, label + ".tsv")
    done = 0
    with open(path, "w", encoding="utf-8") as tsv:
        for group, lines in batches(entries):
            if not ours_is_showing(package):
                sys.exit("the keyboard of %s is not selected or not showing; stopped after %d lines" % (package, done))
            got = split_field(type_field(lines, pause), lines)
            if got is None:  # a word was split or swallowed: one by one, so that the others still count
                got = [(type_field([line], pause) or "").strip() for line in lines]
            for line, text in zip(lines, got):
                tsv.write("%s\t%s\t%s\t%s\n" % (group, line, plain(line), text))
            tsv.flush()
            done += len(lines)
            print("%s: %d of %d lines" % (label, done, len(entries)), flush=True)
    clear()
    print("written", path)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    modes = parser.add_subparsers(dest="mode", required=True)
    typing = modes.add_parser("run")
    typing.add_argument("list")
    typing.add_argument("label")
    typing.add_argument("--part", required=True)
    typing.add_argument("--package", default="io.github.kadirhas.eklemeli.debug")
    typing.add_argument("--out", default=".")
    typing.add_argument("--pause", type=float, default=0.5)
    comparing = modes.add_parser("compare")
    comparing.add_argument("a")
    comparing.add_argument("b")
    args = parser.parse_args()
    if args.mode == "run":
        run(args.list, args.label, args.part, args.package, args.out, args.pause)
    else:
        compare(args.a, args.b)


if __name__ == "__main__":
    main()
