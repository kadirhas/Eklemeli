# Package 41: the sweep in about half the time

Built on 2027-01-02 from the owner's choice of 2027-01-01 and design section 7.35. Tooling only: no list, no baseline and no code of the keyboard changed, so there is no version and no news text. The lists are made up; no word of a recording is in this note.

## The result

The whole sweep (13 lists, 919 lines) was typed twice in a row with the signed 0.25.0, at the new pace. Both times every line came out as its baseline, no line had to be typed a second time, and nothing was taken over with `accept`.

| Run | Lines | Minutes before (0.25.0, 2027-01-01) | First sweep | Second sweep |
|---|---|---|---|---|
| `space` (typed the old way, see below) | 37 | 9 | 8 | 8 |
| `short-words` | 22 | 5 | 3 | 3 |
| `suggestions` | 43 | 9 | 5 | 5 |
| `languages` | 16 | 7 | 4 | 4 |
| `twins` | 93 | 30 | 13 | 14 |
| `twins-swedish-keys` | 8 | 4 | 2 | 2 |
| `twin-choices` | 62 | 16 | 8 | 8 |
| `marks` | 49 | 11 | 6 | 6 |
| `digits` | 31 | 9 | 4 | 4 |
| `names` | 181 | 38 | 19 | 20 |
| `names-plain` | 32 | 8 | 4 | 4 |
| `plain-turkish-first` | 265 | 28 | 16 | 16 |
| `plain-english-first` | 80 | 11 | 6 | 6 |
| **Everything** | 919 | **185** | **99** | **101** |
| The quick part (`--quick`, six lists) | 273 | 76 | 41 | 42 |

A run's minutes are whole minutes and hold its clean start; the last line but one is the sweep's own count, so it is not exactly the sum of the rows. Twelve of the thirteen result files are the baseline's byte for byte in both sweeps. In `plain-turkish-first` five words stand without the capital the baseline has; the comparison has set that aside since package 29 (a word typed alone gets the keyboard's capital, the same word typed in a group does not), and the sweep at the old pace on 2027-01-01 wrote the same file, byte for byte.

The sweep takes a little more than half the time it took (54% of it), not the half the design's sum came to: the list that keeps the old pace and the clean starts are the difference.

## Where the time went

Measured with 0.25.0 before anything was built (the table is in 7.35): the fixed pause of 0.45 s after each of 13,000 touches was about half the sweep, reading the box with `uiautomator dump` (2.3 to 3.9 s for each of 700 boxes) about a quarter, the keyboard's own work for a key about a fifth (0.2 s; this is the floor), and the 13 clean starts of 85 s the rest. Sending a touch costs 0.02 s.

## What was built

All of it is in `suffix-engine/emulator/`.

- **The wait follows the next touch** (`type_list.Pace`, `tap_line`, `kinds_of`; `type_marks.kinds`). Every touch of a line has a kind: a letter or a digit; a key that writes or changes something (space, a mark, enter, backspace, shift, the key that changes the page); a tap on the bar. Before a letter the wait is 0.05 s, before the two other kinds and behind the last touch of a line 0.45 s. A letter right behind a tap on the bar counts as a key that writes. `test_sweep.py` checks for every line of every list that there are as many kinds as touches.
- **A program on the emulator reads the box** (`helper/Box.java`, started and spoken to by `box.py`). It is run by the emulator's `app_process`, as `uiautomator` is, and answers one line for each question: the box's text (read every 100 ms until two reads agree), whether the box is empty, and a request to let go of the accessibility service. It connects to that service at the read behind a line and lets go of it once the next emptying is checked, so every line is typed with no accessibility service on. A read takes about 0.2 s. `box.py` builds the program with the Android kit's `d8` and a JDK when it is missing or older than its source (into `build/`, which git does not keep).
- **Where the program cannot be used, the screen dump reads, and the run says so:** no JDK or kit (the line names what is missing), a program that does not start, or one that stops answering within 8 s twice in a row. What is left of the program on the emulator is then ended, and every dump removes the file of the dump before, so that a dump that fails reads as "no box" and not as the line before.
- **Emptying the box is checked.** The waits are 0.15 s (0.4 s before); the program says whether the box is empty, a box that is not is emptied once more with the old waits, and a box that still holds text prints a line.
- **A clean start** still starts the keyboard three times. The first two starts wait only until the keyboard's copied word lists no longer change (their sizes are printed); a fourth start is made if the lists differ between the second and the third. A clean start takes 66 s (85 before).
- **`--steady`** types the old way in full: 0.45 s behind every touch, the box read with the dump, the old waits. `--short`, `--pause` and `--bar` set the three waits.

## Where it differs from the design

1. **The waits for the keyboard to show stay fixed** (6 s, a tap on the box if it does not show, 4 s). 7.35 wanted them to end when the keyboard shows. What the emulator reports about that is not to be trusted in the first seconds after the keyboard was stopped and selected again: it still stands from the keyboard before, and a keyboard that shows at once is hidden again when the message app comes to the front. Two versions with a condition left the keyboard hidden after a clean start.
2. **The list `space` is always typed the old way.** Its last four lines tap the same word (`this_is_a_beauL...`). The engine takes a learned word back only within a minute of learning it, so what the bar offers at the fourth tap follows how many minutes the list took: at the pace of the baseline the fourth line writes `beautiful`, at the new pace `beauty`. 7.35 wanted a longer wait by a rule for such a line. No wait reproduces the old timing (2 s before each tap on the bar: the same line differs; 5 s behind each line that teaches: that line is right and three others change), and the baseline is not moved to fit the pace. The list costs about 3 minutes more than it would.

## What was tried and gave nothing

- One open channel for the touches: sending is 0.02 s of a touch.
- Compiling the keyboard's code on the emulator after the install: the time for a key did not change.
- No wait at all before a letter (`--short 0.0`): four quick lists in 20 minutes against 22, with no room left for a busy computer. The default stays 0.05 s.
- A longer wait before a tap on the bar: not needed; every list with such taps came out as its baseline with the full pause.

## How to run

As before (`docs/wp29-notes.md`): `python3 -B sweep.py run <the release APK> --out <a folder outside the repository>`, with `--quick` for the quick part. For the program that reads the box, `JAVA_HOME_21` or `JAVA_HOME` names a JDK and the Android kit is found beside `adb` (or through `ANDROID_HOME`); without them the sweep still runs, at the old speed of reading. A line that differs can be typed again the old way with `--steady --only <run>` to tell the pace from the keyboard.

## The review

One independent review of the whole branch found no way to a false "as the baseline" and no wait without a limit. Its one finding in the code is fixed: after the program was given up, nothing made sure it was gone on the emulator, and a dump taken while it still held the accessibility service would have returned the text of the dump before. Now what is left of a program that was given up is ended on the emulator, and every dump removes the file of the dump before. Checked on the emulator: ending the local side lets go of the service within half a second and the program is gone within three; the new line ends a program that stayed, and a dump works at once behind it; a dump taken while the service is held reads as no box. `short-words` was typed while the program was ended again and again for half a minute: the run gave it up after 8 lines, said so, read the other lines with the dump, and all 22 came out as the baseline; `space`, which always reads with the dump, did too.

Left as they are, each small: the program's own reason for a failure is not carried into the message; a restart of the program prints no line; the 8 s limit of a read is not above the program's own worst case; the deadlines use the wall clock; two equal error texts would count as settled word lists; word lists that still change after four starts end the whole sweep and not only the list; the loop of four starts has no test of its own; `d8` is handed one class file.

## What is left

- The keyboard's 0.2 s for a key and the clean starts are what remains; a faster sweep would need fewer lines or two emulators. Two emulators were not tried: one emulator typing without pauses kept the computer three quarters busy.
- The last lines of `space` depend on the minutes the list takes. On a slower computer they can change at any pace; `space-list.txt` already says that a difference in that word alone is no finding.
