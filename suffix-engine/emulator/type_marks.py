#!/usr/bin/env python3
"""Types lines with marks on the emulator's keyboard, key by key, and says what the field holds.

    type_marks.py run <list> <label> [--package P] [--out DIR] [--pause S] [--layout tr|us|sv]
    type_marks.py compare <a.tsv> <b.tsv>

A line of the list is `<keys><TAB><what the field should hold>`. In `<keys>` a letter is its key
on the Turkish layout, `_` the space, `<` the backspace, `^` enter, `S` shift, `L` `C` `R` a tap on
the left, middle or right slot of the bar. Behind a digit, `↓` `↙` `↘` touch it below its key, in
the gap towards the letters where it is still the digit that is written (in the middle of its
width, on its left half, on its right half), and `↡` just above the letter keys, half way between
the two letters under it, in place of the middle of its key; behind a letter, `←` `→` touch it
near the border to its neighbour and `‹` `›` a little towards it (20 pixels from the middle of a
key 90 wide). With `--layout us` a letter is its key on the US layout
(Turkish typed on a keyboard without the Turkish keys), which has no key for `ç ğ ı ö ş ü`; with
`--layout sv` it is its key on the Swedish layout, which has `å ä ö` and none of `ç ğ ı ş ü`. A comma, a full stop and a digit are keys of the letters; any
other mark is typed from the symbols page: the script changes the page, taps the mark and changes
the page back. In what the field should hold, `\\s` is a space and `\\n` a new line (a space at
the end of a line of a file is easily lost). Lines starting with # are comments, but for a line
`#layout us`, `#layout sv` or `#layout tr`: the lines under it are typed only in a run with that layout.

`run` empties the field before each line, types it, reads the field and writes `<label>.tsv`:
keys, expected, got, one line of the list a row. `compare` prints for each of the two files how
many lines hold what the list expects, and every line on which the two differ.

Before a run: the emulator is up (1080 pixels wide), the keyboard under test is selected with the
Turkish layout and the number row shown, and a text field is open with the keyboard showing
(`docs/wp10-notes.md`, "On the emulator").
"""
import argparse
import html
import os
import re
import sys
import time

import type_list

# Key centres of the Turkish layout with the number row shown, 1080 pixels wide.
LETTERS = {" ": (540, 2190), ",": (215, 2190), ".": (862, 2190), "\b": (1012, 2046), "\n": (1000, 2190)}
for _n, _c in enumerate("1234567890"):
    LETTERS[_c] = (54 + 108 * _n, 1620)
for _n, _c in enumerate("qwertyuıopğü"):
    LETTERS[_c] = (45 + 90 * _n, 1770)
for _n, _c in enumerate("asdfghjklşi"):
    LETTERS[_c] = (50 + 98 * _n, 1906)
for _n, _c in enumerate("zxcvbnmöç"):
    LETTERS[_c] = (180 + 90 * _n, 2046)
LETTERS["S"] = (66, 2046)  # shift

# The US layout with the number row shown: its letters as `type_list.py` has them, the rest where the Turkish layout has it.
US_LETTERS = {key: at for key, at in LETTERS.items() if not key.isalpha() or key == "S"}
US_LETTERS.update(type_list.KEYS)

# The Swedish layout with the number row shown, read off a screenshot of it: eleven keys in each of
# the first two rows (`å` behind `p`, `ö` and `ä` behind `l`), the rest where the Turkish layout has it.
SV_LETTERS = {key: at for key, at in LETTERS.items() if not key.isalpha() or key == "S"}
for _n, _c in enumerate("qwertyuiopå"):
    SV_LETTERS[_c] = (round(49 + 98.2 * _n), 1770)
for _n, _c in enumerate("asdfghjklöä"):
    SV_LETTERS[_c] = (round(49 + 98.2 * _n), 1906)
for _n, _c in enumerate("zxcvbnm"):
    SV_LETTERS[_c] = (round(245 + 98.2 * _n), 2046)
LAYOUTS = {"tr": LETTERS, "us": US_LETTERS, "sv": SV_LETTERS}

# The symbols page, read off a screenshot of it. The key that changes the page is the same on both.
PAGE_KEY = (80, 2190)
SYMBOLS = {}
for _n, _c in enumerate("%\\|=[]<>{}"):
    SYMBOLS[_c] = (54 + 108 * _n, 1770)
for _n, _c in enumerate("@#₺_&-+()/"):
    SYMBOLS[_c] = (54 + 108 * _n, 1906)
for _n, _c in enumerate("*\"':;!?"):
    SYMBOLS[_c] = (216 + 108 * _n, 2046)

BAR = {"L": (245, 1507), "C": (570, 1507), "R": (910, 1507)}
NAMED = {"_": " ", "<": "\b", "^": "\n"}
# A mark behind a key that says where the key is touched. Behind a digit: below its key, in the gap
# between the digits and the letters, in the middle of its width, on its left half or on its right
# half; or just above the letter keys, half way between the two letters under it. The digit's key is
# drawn from y 1573 to 1686 and the letter's from 1712 on; a touch down to 1711 still writes the
# digit, and a finger that slips from a letter to the digit lands in that gap (on the owner's phone
# between 1.05 and 1.2 key heights from the top of the digit's key; 1700 is 1.12 and 1708 is 1.19).
# Behind a letter: near the border to its neighbour on the left or on the right, or a little towards it.
DIGIT_LOW_Y = 1700
DIGIT_LOWEST_Y = 1708
LOW = {"↓": 0, "↙": -27, "↘": 27}
BETWEEN = "↡"
FIRST_ROW = "qwertyuıopğü"
ASIDE = {"←": -41, "→": 41, "‹": -20, "›": 20}
PART = "#layout "


def taps(keys, layout="tr"):
    """Where to tap for a line's keys, in order, on the Turkish layout or (`us`) the US one."""
    if layout not in LAYOUTS:
        raise ValueError("no layout %r: tr, us or sv" % layout)
    letters = LAYOUTS[layout]
    out = []
    for at, c in enumerate(keys):
        before = keys[at - 1] if at else ""
        if c in LOW:
            if not before.isdigit():
                raise ValueError("%r in %r stands behind no digit" % (c, keys))
            out[-1] = (out[-1][0] + LOW[c], DIGIT_LOW_Y)
        elif c == BETWEEN:
            if not before.isdigit() or layout != "tr":
                raise ValueError("%r in %r stands behind no digit of the Turkish layout" % (c, keys))
            nearest = sorted(FIRST_ROW, key=lambda letter: (abs(letters[letter][0] - out[-1][0]), letters[letter][0]))[:2]
            out[-1] = ((letters[nearest[0]][0] + letters[nearest[1]][0]) // 2, DIGIT_LOWEST_Y)
        elif c in ASIDE:
            if not before.isalpha() or before in BAR or before == "S" or before not in letters:
                raise ValueError("%r in %r stands behind no letter" % (c, keys))
            out[-1] = (out[-1][0] + ASIDE[c], out[-1][1])
        elif c in BAR:
            out.append(BAR[c])
        elif NAMED.get(c, c) in letters:
            out.append(letters[NAMED.get(c, c)])
        elif c in SYMBOLS:
            out += [PAGE_KEY, SYMBOLS[c], PAGE_KEY]
        else:
            raise ValueError("no key for %r in %r on the layout %s" % (c, keys, layout))
    return out


def kinds(keys, layout="tr"):
    """The kind of each touch of `taps(keys, layout)`, in order (`type_list.LETTER`, `WRITES`,
    `BAR_TAP`): a letter or a digit is a letter; the space, a comma, a full stop, enter, the
    backspace, shift and the three touches of a mark of the symbols page write or change the keys;
    `L C R` tap the bar. The touch right behind a tap on the bar is waited for like a key that
    writes: the tap has written a word, and the bar is filled anew."""
    letters = LAYOUTS[layout]
    out = []
    for c in keys:
        if c in LOW or c == BETWEEN or c in ASIDE:
            continue  # says where the key before it is touched
        if c in BAR:
            mine = [type_list.BAR_TAP]
        elif NAMED.get(c, c) in letters:
            key = NAMED.get(c, c)
            mine = [type_list.LETTER if key != "S" and (key.isalpha() or key.isdigit()) else type_list.WRITES]
        else:
            mine = [type_list.WRITES] * 3
        if out and out[-1] == type_list.BAR_TAP and mine[0] == type_list.LETTER:
            mine[0] = type_list.WRITES
        out += mine
    return out


def read_list(path, layout="tr"):
    """[(keys, what the field should hold)] of the list's part for [layout]: the lines up to the first
    `#layout` line are for the Turkish layout, those under a line `#layout us` for the US one and those
    under `#layout sv` for the Swedish one."""
    entries = []
    part = "tr"
    with open(path, encoding="utf-8") as lines:
        for line in lines:
            line = line.rstrip("\n")
            if line.startswith(PART):
                part = line[len(PART):].strip()
                if part not in LAYOUTS:
                    raise ValueError("a part for the layout %r: tr, us or sv" % part)
                continue
            if not line.strip() or line.startswith("#") or part != layout:
                continue
            keys, tab, expected = line.partition("\t")
            if not tab:
                raise ValueError("a line without what the field should hold: %r" % line)
            taps(keys, layout)  # a key the tables lack is found before the run, not in the middle of it
            entries.append((keys, expected.replace("\\s", " ").replace("\\n", "\n")))
    return entries


def write_tsv(path, rows):
    with open(path, "w", encoding="utf-8") as tsv:
        for row in rows:
            tsv.write("\t".join(field.replace("\n", "\\n") for field in row) + "\n")


def read_tsv(path):
    rows = []
    with open(path, encoding="utf-8") as lines:
        for line in lines:
            fields = line.rstrip("\n").split("\t")
            if len(fields) == 3:
                rows.append(tuple(field.replace("\\n", "\n") for field in fields))
    return rows


def shown(text):
    return "[%s]" % text.replace("\n", "\\n")


def compare(a_path, b_path, out=sys.stdout):
    a, b = read_tsv(a_path), read_tsv(b_path)
    for path, rows in ((a_path, a), (b_path, b)):
        right = sum(1 for _, expected, got in rows if expected == got)
        out.write("%s: %d of %d lines as expected\n" % (os.path.basename(path), right, len(rows)))
    other = {keys: got for keys, _, got in b}
    differing = [(keys, expected, got, other[keys]) for keys, expected, got in a if keys in other and other[keys] != got]
    out.write("%d lines differ\n" % len(differing))
    for keys, expected, got, theirs in differing:
        mark = "" if theirs == expected else "   (expected %s)" % shown(expected)
        out.write("  %-22s %s -> %s%s\n" % (keys, shown(got), shown(theirs), mark))
    return differing


# ---- the emulator ----------------------------------------------------------------------------


FIELD = re.compile(r"""<node[^>]* text=(?:"([^"]*)"|'([^']*)')[^>]*class="android\.widget\.(?:EditText|AutoCompleteTextView)["]""")


def field_text(xml):
    """The text field's text in a dump of the screen (a search field is of another class, and shows its
    hint as its text while it is empty). A text that holds a double quote is written between single ones."""
    found = re.search(FIELD, xml)
    return html.unescape(found.group(1) if found.group(1) is not None else found.group(2)) if found else ""


def type_line(keys, pace, layout="tr"):
    pace = type_list.pace_of(pace)
    type_list.clear(pace)
    type_list.sh(type_list.tap_line(taps(keys, layout), kinds(keys, layout), pace))
    time.sleep(type_list.end_wait(pace))
    return type_list.read_box(dumped) or ""


def dumped():
    """The box's text as a dump of the screen has it."""
    type_list.sh("uiautomator dump /sdcard/ui.xml >/dev/null")
    return field_text(type_list.sh("cat /sdcard/ui.xml"))


def run(list_path, label, package, out_dir, pause, layout="tr"):
    entries = read_list(list_path, layout)
    path = os.path.join(out_dir, label + ".tsv")
    rows = []
    for keys, expected in entries:
        if not type_list.ours_is_showing(package):
            sys.exit("the keyboard of %s is not selected or not showing; stopped after %d lines" % (package, len(rows)))
        got = type_line(keys, pause, layout)
        rows.append((keys, expected, got))
        write_tsv(path, rows)
        print("%s %-22s %s%s" % (label, keys, shown(got), "" if got == expected else "   expected %s" % shown(expected)), flush=True)
    type_list.clear()
    print("written %s: %d of %d lines as expected" % (path, sum(1 for _, e, g in rows if e == g), len(rows)))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    modes = parser.add_subparsers(dest="mode", required=True)
    typing = modes.add_parser("run")
    typing.add_argument("list")
    typing.add_argument("label")
    typing.add_argument("--package", default="io.github.kadirhas.eklemeli.debug")
    typing.add_argument("--out", default=".")
    typing.add_argument("--pause", type=float, default=0.6)
    typing.add_argument("--layout", choices=sorted(LAYOUTS), default="tr")
    comparing = modes.add_parser("compare")
    comparing.add_argument("a")
    comparing.add_argument("b")
    args = parser.parse_args()
    if args.mode == "run":
        run(args.list, args.label, args.package, args.out, args.pause, args.layout)
    else:
        compare(args.a, args.b)


if __name__ == "__main__":
    main()
