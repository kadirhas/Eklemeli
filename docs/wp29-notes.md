# Package 29: a list the emulator types before each version

Design section 7.28. The owner chose it on 2026-12-24 ("a safety net"), with the small leftovers of the earlier packages. No version of its own: nothing in it changes what the phone writes in a way one would see, so it rides with the next version.

## What there is now

`suffix-engine/emulator/sweep.py`, one command for all lists:

```
cd suffix-engine/emulator
export ADB=<android-sdk>/platform-tools/adb
python3 -B sweep.py run <the release APK> --out <a folder outside the repository>     # everything
python3 -B sweep.py run <the release APK> --quick --out <folder>                       # the quick part
python3 -B sweep.py compare <folder>      # say again what differs from the baseline
python3 -B sweep.py accept <folder>       # the results become the baseline (a change that was meant)
```

The emulator `eklemeli` must be up. The command installs the APK, and for every list clears the keyboard's data, writes the list's settings and types. It prints each line as it is typed and, at the end, every line that came out other than `baseline/<run>.tsv` has it; it ends with 1 if there is one.

| Run | List | Lines | Quick | Minutes (0.21.0, this computer) |
|---|---|---|---|---|
| `space` | `space-list.txt` (new) | 28 | yes | 8 |
| `short-words` | `short-list.txt` (new) | 22 | yes | 6 |
| `suggestions` | `suggestion-list.txt` | 28 | yes | 8 |
| `languages` | `language-list.txt` | 16 | yes | 8 |
| `marks` | `mark-list.txt` | 49 | | 11 |
| `digits` | `digit-list.txt` | 31 | | 9 |
| `names` | `name-list.txt`, Turkish keys | 181 | | 43 |
| `names-plain` | `name-list.txt`, English keys | 32 | | 6 |
| `plain-turkish-first` | `plain-list.txt`, English keys, Turkish first | 265 | | 31 |
| `plain-english-first` | `plain-list.txt`, English keys, English first | 80 | | 14 |

The quick part is about half an hour, everything about two and a half hours. Most of a list's time is the clean start and the wait after each touch.

Since package 41 (2027-01-02, `docs/wp41-notes.md`) the wait follows the touch that comes next and a program on the emulator reads the box: the 13 lists of 0.25.0 (919 lines) take about an hour and 40 minutes where they took three hours, the quick part about 40 minutes. That note has the minutes per list.

`test_sweep.py` holds the lists and the baselines together without an emulator: every run names a list that reads, every run has a baseline and every baseline a run, and a baseline holds its list's lines in the list's order.

## The two new lists

Made-up lines, as in all lists.

- **`space-list.txt`: the rules at the space in a row.** A wrong key in a Turkish word, right words that must stay, the capital `I`, taps on the bar with the space and the dot behind them (0.13), the bar before the first letter (0.15), a correction that changes no letter (0.20), one capital that does not make a spelling (0.18), a fix taken back.
- **`short-list.txt`: short words (0.21).** The touch leaning towards the key of a common word, the same letters hit in the middle, words of the sentence's language that must stay, the Turkish list, a fix taken back, and the line of this version's fix.

Their expected column was written before the first run and corrected after it: of 50 lines, about a dozen were wrong guesses about the keyboard (which form the bar shows in which place once other lines have taught it; that a space typed behind a tap's own space is swallowed; an arrow behind the wrong letter). None was a defect.

## What the first full run found

On 0.21.0, the older lists came out as their own expected column has them: suggestions 28 of 28, languages 16 of 16, marks 49 of 49, digits 31 of 31, names 181 of 181 on Turkish keys and 32 of 32 on English keys. Plain typing: 257 of 265 with Turkish first and 77 of 80 with English first; the 11 others are the known limits of package 9 that the list holds on purpose (a word with two readings where the other was meant, such as `yaş` and `yas`, and three names). So nothing that packages 10 to 28 built was moved by a later package.

**One line was a defect, and not a dropped touch.** During the baseline run another program started a second emulator and the computer was overloaded for an hour. One line of the names list came out wrong twice in a row (`Ankara'da`, typed with capital and mark, became `Ankara'ya`), and this note first put it down to touches dropped in pairs. That was wrong. The full run before 0.21.1 showed the same line again on a quiet computer, and it reproduces from a clean keyboard on 0.21.0 too: after `Ankara'ya` has been written twice, HeliBoard's corrector writes that form for the other suffix. Typed alone on a clean keyboard the line comes out right, which is why it had looked like chance. Fixed in 0.21.2 (design 7.29). Two lessons of that night stand, both in the tool: with a second emulator up, `adb` answers nothing unless told which one is meant, and the run stops with that message instead of typing into the void; and a run is best made on a computer that does nothing else.

**A word list is compared without its first capital.** In the plain-typing lists a line typed alone starts the box and gets the keyboard's capital; the same line typed in a group of ten does not. Which of the two happened depends on the run (a group that came out oddly is typed again line by line), so 21 lines seemed to differ between two runs of the same keyboard. The comparison now leaves the first letter's capital out for these lists.

**A second typing teaches.** A line that came out other than expected was typed a second time. For a line that taps a word on the bar this changed the lines after it: the word tapped twice had moved up in the bar. Such a line is now typed once, like a line with a backspace.

One line is not what one would hope:

- **After `can` is taken back for `csn`, the next `csn` comes out as `CSN`.** The short-word rule leaves the letters alone, as it should. HeliBoard's own corrector then finds the letters in some list in capitals and writes them so. Section 7.26 covers this kind of correction only where Eklemeli has a word of its own to offer in its place; behind a word that was taken back it has none. It is the group "a word written all in capitals" of the count of corrections taken back; a rule for that group is the owner's to choose. The baseline holds `CSN`, the list's own column `csn`.

## One leftover fixed in the engine

**A word taken back, typed again at a sentence start.** A correction of package 21 (a string that is no word) or package 28 (a short word) that is taken back marks the letters as left alone. The mark was kept in the pack's small letters, and Turkish reads a capital `I` as its dotless letter: `ip` taken back did not hold for `Ip`, and removing `Ip` from the bar did not end the mark of `ip`. The public question (`PersonalEngine.isLeftAlone`) and the removal now look under either spelling of the `i`. Two engine tests failed first.

**On the emulator it does not show, which is why there is no version for it.** The list has the case: `we are ib` with the fix taken back, then `ib` leaning towards `n` as the first word of the box. 0.21.0 already writes `Ib the week`: HeliBoard remembers a word that was kept, the letters are then a word of a list, and the rule is not asked. The mark is the second guard; it now holds by itself, for the day the first one is off. A build with the fix was typed through the whole list: all 732 lines came out as the baseline has them.

An independent reader of the commit found nothing critical or important. Kept from the report:

- The wider match can only hold a correction back, never write one, and only for the two rules above. Two Turkish words that differ in `i` and `ı` alone are words of the pack, where those rules are not asked.
- Not changed, and older than this version: the engine's own lookups of the mark (a restored letter, a name, a digit) still use the exact key. On a keyboard without `ı`, a restore taken back in mid-sentence is probably made again at a sentence start when the word begins with `I`. Read from the code, not typed.

## Leftovers looked at and left

- Package 28: the bench does not read the `short` field back; a candidate is asked of the contact and personal lists too (costs time only); the keyboard's unit tests run with the sentence read as English only (the emulator list now types the Turkish side). No behaviour on the phone depends on them.
- 0.17.1: a count at the largest number wraps (only a damaged file holds one); a backspace run through two words in `replay.sh` (the owner's call whether it is a defect).
- Package 23 (the recording build only): the small points M3 to M9 wait for the first recording made with the reminder.
- Package 18: the first start on a phone with two languages is unit-tested only; the emulator has one.

## README

`README.md` now tells of the shortest words (0.21), a correction that changes no letter (0.20) and the first start's languages page (0.19).

## Tests

Engine and bench: 891 tests, none failing. The keyboard's classes that touch the changed functions (`SuffixChainTest`, `SuffixBarTest`, `KeyboardPagesTest`, `KeyboardLettersTest`, `SuggestTest`, `RecordingTest`) pass; `InputLogicTest` has its one known failure from HeliBoard (`insertLetterIntoWordHangulFails`). The emulator scripts' own tests (`python3 -B -m unittest` in `suffix-engine/emulator`) pass, 14 of them for the sweep.
