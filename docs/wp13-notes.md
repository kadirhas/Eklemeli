# Work package 13 notes: a digit hit for a letter in a word of another language, and an offer that can be seen

Design: section 7.17 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-15-wp13-digit-slips-other-languages.md`.

## The bench: a row is a change to the rule of the session's keyboard

Owed since 0.8.0. Every row of the replay but `today` asked under one fixed rule built on the rule of 0.7 (`FixRule.TAPS`). On a session of 0.8.0 or later it therefore counted every digit fix the keyboard had written as broken, and since 0.11.0 every name. A row is now a change to the rule of the keyboard that wrote the session (`Setting.change`); `missed` and `keyboard` still name a whole rule.

The three recordings replayed in one call before and after the change, table "Rules, in all" (counts only; `a+b` is whole words + rebuilt words; a cell with an arrow changed):

| Row | 2026-12-06: newly right | newly broken | 2026-12-10: newly right | newly broken | 2026-12-15: newly right | newly broken |
|---|---|---|---|---|---|---|
| `today` | - | - | - | - | - | - |
| `digits` | 7+0 | 2 | 0+0 | 0 | 0+0 | 1 → 0 |
| `mix-up 0.05` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `mix-up 0.1` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `mix-up 0.2` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `length from 5` | 0+10 | 4 | 0+2 | 5 → 3 | 3+9 | 18 → 8 |
| `length from 4` | 0+11 | 6 | 0+2 | 5 → 3 | 4+9 | 18 → 8 |
| `length from 6` | 0+9 | 3 | 0+2 | 5 → 3 | 2+8 | 18 → 8 |
| `length halved` | 0+10 | 1 | 0+2 | 5 → 3 | 2+9 | 15 → 5 |
| `length doubled` | 0+11 | 6 | 0+2 | 5 → 3 | 3+10 | 19 → 9 |
| `length halved from 4` | 0+11 | 3 | 0+2 | 5 → 3 | 3+9 | 15 → 5 |
| `length halved from 6` | 0+9 | 1 | 0+2 | 5 → 3 | 1+8 | 15 → 5 |
| `extra only, halved` | 0+10 | 1 | 0+2 | 5 → 3 | 1+9 | 15 → 5 |
| `missing only, halved` | 0+0 | 0 | 0+0 | 2 → 0 | 2+0 | 10 → 0 |
| `digits + too many` | 6+10 | 3 | 0+2 | 3 | 1+9 | 6 → 5 |
| `missed` | 7+0 | 2 | 0+0 | 0 | 0+0 | 1 |
| `keyboard` | 7+0 | 2 | 0+0 | 0 | 0+0 | 1 |
| `no floor` | 1+3 | 0 | 0+1 → 1+1 | 4 → 2 | 3+1 → 5+1 | 10 → 1 |
| `floor 0.1` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `floor 0.25` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `picture measured` | 0+1 | 2 | 0+0 | 3 → 1 | 1+0 | 11 → 1 |
| `any sentence` | 0+0 | 0 | 2+0 | 2 → 0 | 3+0 → 4+0 | 10 → 0 |
| `spelling yields` | 3+1 | 0 | 0+0 | 2 → 0 | 2+2 | 11 → 1 |
| `from 2 letters` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 1 |
| `word 0.3 x3` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.3 x5` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.3 x10` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.3 x20` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x3` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x5` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x10` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.5 x20` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x3` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x5` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x10` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |
| `word 0.8 x20` | 0+0 | 0 | 0+0 | 2 → 0 | 0+0 | 10 → 0 |

- **Unchanged:** every `today` row, and for each recording the blocks "What was read" and "The proof".
- **The recording of 2026-12-06** was written by 0.7.1, whose rule is the rule the rows started from before: no cell of it changed.
- **No count of newly right words fell** in any table of any recording. Newly broken counts changed in 223 cells and fell in 221.
- **The two that rose,** each from 0 to 1, in the recording of 2026-12-15: `no floor` under NEIGHBOUR and `from 2 letters` under "DIGIT, after the last letter". Both rows now carry what the session's keyboard does (digits read, names among the candidates), so they show what that switch would do on today's keyboard, which is what a row is for.

## The new kind on the three recordings, before the keyboard is touched

Three rows of the bench switch the new reading on, each on top of the rule of the session's keyboard: `digits, other languages` with the tap support of 7.17 (0.3), and two with a lower support. The three recordings replayed in one call with the app's word lists (counts only; `a+b` is whole words + rebuilt words):

**"Rules, in all"**

| Recording | Row | right | wrong | left | typed right: kept | changed | newly right | newly broken |
|---|---|---|---|---|---|---|---|---|
| 2026-12-06 | `today` | 205 | 1 | 37 | 662 | 12 | - | - |
| 2026-12-06 | `digits, other languages` | 206 | 1 | 36 | 659 | 15 | 1+1 | 3 |
| 2026-12-06 | `digits, other languages, support 0.05` | 206 | 1 | 36 | 659 | 15 | 1+1 | 3 |
| 2026-12-06 | `digits, other languages, support 0.001` | 206 | 1 | 36 | 659 | 15 | 1+1 | 3 |
| 2026-12-10 | `today` | 91 | 0 | 13 | 288 | 9 | - | - |
| 2026-12-10 | `digits, other languages` | 93 | 0 | 11 | 288 | 9 | 2+0 | 0 |
| 2026-12-10 | `digits, other languages, support 0.05` | 93 | 0 | 11 | 288 | 9 | 2+0 | 0 |
| 2026-12-10 | `digits, other languages, support 0.001` | 93 | 0 | 11 | 287 | 10 | 2+0 | 1 |
| 2026-12-15 | `today` | 234 | 2 | 55 | 742 | 14 | - | - |
| 2026-12-15 | `digits, other languages` | 238 | 4 | 49 | 740 | 16 | 4+0 | 2 |
| 2026-12-15 | `digits, other languages, support 0.05` | 238 | 4 | 49 | 740 | 16 | 4+0 | 2 |
| 2026-12-15 | `digits, other languages, support 0.001` | 238 | 4 | 49 | 740 | 16 | 4+0 | 2 |
| **all three** | `today` | 530 | 3 | 105 | 1692 | 35 | - | - |
| **all three** | `digits, other languages` | 537 | 5 | 96 | 1687 | 40 | 7+1 | 5 |
| **all three** | `digits, other languages, support 0.05` | 537 | 5 | 96 | 1687 | 40 | 7+1 | 5 |
| **all three** | `digits, other languages, support 0.001` | 537 | 5 | 96 | 1686 | 41 | 7+1 | 6 |

**"Rules, DIGIT"**

| Recording | Row | right | wrong | left | newly right | newly broken |
|---|---|---|---|---|---|---|
| 2026-12-06 | `today` | 0 | 0 | 12 | - | - |
| 2026-12-06 | `digits, other languages` | 1 | 0 | 11 | 1+1 | 3 |
| 2026-12-06 | `digits, other languages, support 0.05` | 1 | 0 | 11 | 1+1 | 3 |
| 2026-12-06 | `digits, other languages, support 0.001` | 1 | 0 | 11 | 1+1 | 3 |
| 2026-12-10 | `today` | 2 | 0 | 5 | - | - |
| 2026-12-10 | `digits, other languages` | 4 | 0 | 3 | 2+0 | 0 |
| 2026-12-10 | `digits, other languages, support 0.05` | 4 | 0 | 3 | 2+0 | 0 |
| 2026-12-10 | `digits, other languages, support 0.001` | 4 | 0 | 3 | 2+0 | 1 |
| 2026-12-15 | `today` | 9 | 0 | 12 | - | - |
| 2026-12-15 | `digits, other languages` | 13 | 2 | 6 | 4+0 | 2 |
| 2026-12-15 | `digits, other languages, support 0.05` | 13 | 2 | 6 | 4+0 | 2 |
| 2026-12-15 | `digits, other languages, support 0.001` | 13 | 2 | 6 | 4+0 | 2 |
| **all three** | `today` | 11 | 0 | 29 | - | - |
| **all three** | `digits, other languages` | 18 | 2 | 20 | 7+1 | 5 |
| **all three** | `digits, other languages, support 0.05` | 18 | 2 | 20 | 7+1 | 5 |
| **all three** | `digits, other languages, support 0.001` | 18 | 2 | 20 | 7+1 | 6 |

- **Every `today` row and every proof block** is as before the rows were added.
- **Words with a digit that the owner kept** (typed with letters and a digit, written as typed, not taken back or typed again): 8, 3 and 5 in the three recordings, 16 in all. Changed under `digits, other languages`: 3, 0 and 2, 5 in all. The same at support 0.05; at 0.001 one more (6).
- **A lower support gains nothing:** the rows at 0.05 and 0.001 get no word right that the row at 0.3 leaves, and the row at 0.001 breaks one more. The number stays 0.3.
- **Word lists:** the row names a fix that today's rule does not for 18 words; for 5 of them a word list of the app answered, for the other 13 the recording's own lines did (the same letters were asked about elsewhere in it).

### The gate

The line of 7.13 and 7.17: at least 5 newly right in all, and 3 for each newly broken. **Counted as the bench counts, the row at 0.3 has 8 newly right (7 whole words and 1 rebuilt) and 5 newly broken: the first half is met, the second is not** (15 would be needed for 5). The plan stops here for the owner: the keyboard part of the digit fix (plan Tasks 5, 7 and 8) waits for their word. The offer's place (Task 6) does not depend on it.

What the 5 newly broken words are, as far as numbers say it. The bench calls a word "kept" when its typist did nothing about it afterwards, so a slip that was left standing counts as meant. For each word with a digit the recording holds where the digit's key was touched, here in rows down from the middle of the key (0.5 is the key's lower edge):

| Words with a digit | How many | Touched, rows below the middle of the digit's key |
|---|---|---|
| Slips the owner corrected by hand or the keyboard fixed, whole words | 18 | 0.33 to 0.58 |
| Kept, and not changed by the row | 11 | three at -0.03, 0.18 and 0.25; eight from 0.46 to 0.58 |
| Kept, and changed by the row | 5 | 0.50, 0.51, 0.51, 0.53, 0.58 |

- All 5 were touched at the lower edge of the digit's key or below it, where the corrected slips lie, and each becomes a word the lists count between 139 and 196 of 255, that is a common word. The three kept words touched in the upper part of the key, where a digit that is meant is touched, stay as typed.
- The eight other kept words touched that low are not changed for want of a word (6), because correction was off in their session (1), or because they are two characters long (1).
- Whether the 5 were slips left standing or words meant with their digit only their typist can say. They are listed, with what the row would write, in a file outside the repository for the owner to read.

### What the row does not reach

Of the 40 whole words with a digit that the owner changed by hand: 11 the keyboard that recorded them fixed already (the rule of 0.8.0), 7 are newly right, 2 come out as another word than the owner wrote in the end, and 20 are left.

- **Left, 13: the sentence was read as Turkish** and the word is one of the pack or was meant as one. That is the part of the rule of 0.8.0 (the recording of 2026-12-06 is older than that rule; the others hold words it left under its floor or with a second mistake).
- **Left, 6: a second mistake in the word** beside the digit, a non-goal of 7.17 (`toge4jer`).
- **Left, 1:** the row names the meant word, and the keyboard's own conditions for a correction hold it back.
- **Another word, 2:** in one the word has a second mistake and the reading of its digit is a word by itself; in the other the owner meant the letter the tap did not speak for, and the result is a word no list has. One backspace puts the typed letters back in both.

## The offer stands where the strip shows it

Since 0.8.0 a word that may be a slip of a far more common word gets that word on the bar (`gelirin` with the last letter touched at the edge towards `m`: `gelirim`). The offer is put third in the bar. The keyboard then adds the typed word in front, and a second time behind it when the typed word is shown in the middle (the setting "typed word in the middle", `center_suggestion_text_to_enter`), when a correction of HeliBoard is pending, or when the typed word got a capital. While a word is typed a strip of three shows the entries 1, 2 and 3 of that list, so the second typed word pushes the offer to entry 4, out of sight.

**Seen on the emulator first** (Android 15, Turkish with English and Swedish, the messaging app, the debug build of this branch before the change, a clean keyboard for each run; `gelirin` at the start of a field and after `ben`, the last letter at the edge towards `m` and in its middle):

| Setting "typed word in the middle" | Last letter | Before the change | After the change |
|---|---|---|---|
| off | at the edge | `geliriniz` · `gelirini` · `gelirim` | the same |
| off | in its middle | `geliriniz` · `gelirini` · `gelirinin` | the same |
| on | at the edge | `gelirini` · `gelirin` · `geliriniz`: **no offer** | `gelirini` · `gelirin` · `gelirim` |
| on | in its middle | `gelirini` · `gelirin` · `geliriniz` | the same |

The same four rows at the start of a field, with a capital (`Gelirin`, `Gelirim`). The reading of the design held: with the setting on the offer was not on the strip.

**The change.** After the typed word is added, the keyboard looks where the offer stands. If it is behind the last entry the strip shows, it moves up to that entry (`SuffixBar.keepOfferShown`); the word that stood there moves one back, into "more suggestions". Only while a word is typed, and only for an offer: a bar without one is untouched. `SuffixBar.shownWhileTyping` says which entries a strip of three shows; a test holds it against the strip's own arithmetic, so a change there fails the test and not the phone.

- The offer takes the strip's right slot; the middle stays the typed word or HeliBoard's correction. The space writes what it wrote before.
- Tests: the list for the four cases (typed word hidden, in the middle, a correction pending, a typed capital) holds the offer among the shown entries; a bar of two words with an offer is as before. In the three cases with a second typed word the offer stood at entry 4 before the change.
- Pictures of the bar for the eight runs are kept outside the repository.

### The owner's reading of the five words (2026-12-17)

The owner read the five kept words that the row changes, each with the sentence around it, in a file outside the repository: **all five were slips left standing, and for each the word the row writes is the word that was meant.** Counted so, the row at support 0.3 has 13 newly right and none newly broken over the three recordings, and the gate is met. The bench cannot know this by itself: it has to take a word nobody touched again as meant, and for a digit touched at the lower edge of its key that reading is wrong more often than right (5 of 5 here).

The one word of unclear meaning that the row changes was a spelling mistake of the typist's own in a language they are learning: the row writes the word as they typed it, without the digit, which is the most a keyboard can do there.

The keyboard part is built on this.

## On the emulator, against 0.11.2

The list is `suffix-engine/emulator/digit-list.txt` (31 made-up lines), typed by `type_marks.py` on the emulator (Android 15, the messaging app, Turkish layout with the number row, a keyboard with cleared data for each run) on the debug build of 0.11.2 and on this branch's.

**Where a slip lands.** The plan's "digit touched at its lower edge" had to be made exact first. On the emulator the digit's key is drawn 113 pixels high and the letters start 26 pixels below it; a touch anywhere in that gap still writes the digit, down to one pixel above the letter's key. The owner's phone has keys of nearly the same proportions (99 pixels high, 21 apart), and its recorded slips lie in that gap, between 1.05 and 1.20 key heights from the top of the digit's key; the digits that were meant lie on the key. So the list touches a slip at 1.12 key heights (the mark `↓` in the list, with `↙` and `↘` for the left and the right half of the key) and at 1.19 for "just above the letters, between the two under the digit" (`↡`). `type_marks.py` got these marks, each with a test.

The rule starts where the slips start. `4` touched straight above the `t` at rising depth, a new word each time:

| Depth, in key heights from the top of the digit's key | 1.02 | 1.04 | 1.05 | 1.07 | 1.09 |
|---|---|---|---|---|---|
| The word is fixed | no | no | yes | yes | yes |

**Counts.**

| Run | 0.11.2 | This branch | Lines that differ |
|---|---|---|---|
| English and Swedish added: lines as the list expects, of 31 | 18 | 31 | 13 |
| Turkish alone: lines as the list expects, of 31 | 18 | 18 | 0 |
| English and Swedish, "typed word in the middle" on: the offer's 2 lines | 0 | 2 | 2 |

- The 13 lines that differ are the 13 the package is for: 8 slips of goal 1 (`toge4her`, `mo4her`, `myck3t`, `in4o`, with a capital at the start of a field and with a capital typed by shift), 4 of the 5 lines where two words fit, and `ca4` touched above the `t`. Every line of goal 2 (a digit in the middle of its key; `mp3`, `win10`, `b2b`, `h264`, `2025` touched low), the Turkish `yapı5or`, the fix taken back and the offer with the setting off come out the same on both builds.
- With Turkish alone nothing differs: no line is changed that 0.11.2 left, and the Turkish fix is as before.
- **Two words fit.** `hea4` above the `t` is `heat`, on the left half `hear`. Touched just above the letters between `r` and `t`, where the touch speaks for both alike, `sea4` becomes `seat` (the lists count it 144 against 67 for `sear`) and `hea4` stays, with both words on the bar (140 and 132).
- **`ca4` is a case of its own:** `car` is a word of Turkish too. Touched towards the `r` it becomes `car` on both builds, by the rule of 0.8.0. Touched above the `t`, 0.11.2 wrote `car` all the same; this branch writes `cat`, because the Turkish reading is not clear there and the English one is.
- **Where the rule ends.** `myck3t` with the `3` touched under the middle of its key, as far from the `e` as from the `r` and only 1.12 key heights down, stays: the touch speaks for neither letter strongly enough. The same word touched on the left half or further down is fixed.
- **One backspace** after the fix gives `toge4her` back, and the word typed again the same way stays.
- **The offer** with "typed word in the middle" on: 0.11.2 has another word in the right slot (the tap wrote `geliriniz`, and `Gelirini` at the start of a field), this branch has `gelirim`, after `bugün` and at the start of a field. A capital typed with shift (`Gelirin`) was looked at by picture on a keyboard with cleared data: the offer `Gelirim` stands in the right slot with the setting on and off.

**What went wrong on the way, and is not from this package.** At the first start after an install with cleared data the keyboard can know only part of its English word list: it then says `the`, `week` and `together` are no words, and HeliBoard itself corrects them (`week` to `seek`). HeliBoard copies each bundled list to the device at first use and can open it before the copy is complete; the next start of the keyboard reads the whole file. It happened on 2 of 6 such installs here, while the PC was busy, with the newest build both times and not on its third install; the 0.11.2 build and two earlier builds of this branch were right once each. In the owner's three recordings the phone never said "no word" for a word its lists have (0 of 3,329 strings). For the runs above the keyboard was started twice after each install, and the list's first line (`the week mother`) checks that the English list answers. Not changed here.

The runs, the pictures and the helpers are kept outside the repository.
