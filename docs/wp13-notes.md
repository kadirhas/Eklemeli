# Work package 13 notes: a digit hit for a letter in a word of another language, and an offer that can be seen

Design: section 7.17 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-15-wp13-digit-slips-other-languages.md`.

## What was built

Version 0.12.0 (version code 20), in this order:

1. **The bench.** A row of the replay is a change to the rule of the keyboard that wrote the session, owed since 0.8.0; rows for the new reading; a line that counts the words with a digit the owner kept and a row changes.
2. **The engine.** Typed letters with digits among them, for which the Turkish reading names no clear fix, are read towards the other languages of the keyboard: every digit as a letter under it, where its tap speaks for the letter and it was touched below its own key. One word that a list has is the fix; of two, the touch decides, then how common the lists say they are. A fix that was taken back is left alone from then on.
3. **The offer's place.** A word offered because the typed word may be a slip of it is kept among the three the strip shows.
4. **The keyboard.** Every keyboard asks under the new rule; the capital of a fix from another language is made without Turkish rules; the recording says more (the entries of the bar that were shown, where the typed word stands, the count of a word).
5. **The emulator list,** typed on 0.11.2 and on the new build, and one independent review with its fixes.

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

What the 5 newly broken words are, as far as numbers say it. The bench calls a word "kept" when its typist did nothing about it afterwards, so a slip that was left standing counts as meant. For each word with a digit the recording holds where the digit's key was touched, here in row gaps down from the middle of the key (on the phone the key ends at about 0.41 and the letter's key begins at about 0.59; 0.5 is half-way):

| Words with a digit | How many | Touched, rows below the middle of the digit's key |
|---|---|---|
| Slips the owner corrected by hand or the keyboard fixed, whole words | 18 | 0.33 to 0.58 |
| Kept, and not changed by the row | 11 | three at -0.03, 0.18 and 0.25; eight from 0.46 to 0.58 |
| Kept, and changed by the row | 5 | 0.50, 0.51, 0.51, 0.53, 0.58 |

- All 5 were touched below the digit's key, in the gap towards the letters, where most of the corrected slips lie, and each becomes a word the lists count between 139 and 196 of 255, that is a common word. The three kept words touched in the upper part of the key, where a digit that is meant is touched, stay as typed.
- The eight other kept words touched that low are not changed for want of a word (6), because correction was off in their session (1), or because they are two characters long (1).
- Whether the 5 were slips left standing or words meant with their digit only their typist can say. They are listed, with what the row would write, in a file outside the repository for the owner to read.

### The gate under the order the keyboard asks in (added after the independent review)

The review pointed out that a session from before 0.8.0 has a rule without the digit fix of 0.8.0, so the row `digits, other languages` never asks the pack's language first there, while the keyboard of 0.12.0 does. That is the recording of 2026-12-06, which holds 2 of the 8 newly right and 3 of the 5 kept words the row changes. A fourth row, `digits of both kinds`, switches both readings on in the keyboard's order. On a session of 0.8.0 or later it is the row above; on the older recording it has to equal that row and `digits` together if no word moves from one reading to the other:

| 2026-12-06, "Rules, in all" | right | wrong | left | typed right: kept | changed | newly right | newly broken | kept digit words changed |
|---|---|---|---|---|---|---|---|---|
| `today` | 205 | 1 | 37 | 662 | 12 | - | - | - |
| `digits` (the rule of 0.8.0) | 212 | 2 | 29 | 660 | 14 | 7+0 | 2 | - |
| `digits, other languages` | 206 | 1 | 36 | 659 | 15 | 1+1 | 3 | 3 |
| `digits of both kinds` | 213 | 2 | 28 | 657 | 17 | 8+1 | 5 | 5 |

Every column of the fourth row is the sum of what the two above add to `today`. Asked in the keyboard's order, the new reading gets the same 1+1 words right and changes the same 3 kept words on that recording; the other 2 kept words the fourth row changes are the 2 that `digits` alone changes, by the rule of 0.8.0, which the phone has had since 2026-12-07. On the two later recordings the fourth row has the counts of the third. The gate's counts stand.

A fifth row, `digits, other languages, on the key too`, takes away the bound added after the review (a digit touched on its own key is never read, see "Found by the independent review"). It has the same counts as `digits, other languages` in every table of all three recordings: the bound changes no word there.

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

**Where a slip lands.** The plan's "digit touched at its lower edge" had to be made exact first. On the emulator the digit's key is drawn 113 pixels high and the letters start 26 pixels below it; a touch anywhere in that gap still writes the digit, down to one pixel above the letter's key. The owner's phone has keys of nearly the same proportions (99 pixels high, 21 apart). Its recorded slips lie mostly in that gap and a few on the lowest part of the key (0.33 to 0.58 row gaps below the key's middle, see the table of the gate); the three kept digits that the row leaves alone for where they were touched lie on the upper part of the key. With these proportions the tap speaks for the letter with 0.3 from about 1.05 key heights below the top of the digit's key, which is in the gap. So the list touches a slip at 1.12 key heights (the mark `↓` in the list, with `↙` and `↘` for the left and the right half of the key) and at 1.19 for "just above the letters, between the two under the digit" (`↡`). `type_marks.py` got these marks, each with a test.

The rule starts a few pixels below the digit's key. `4` touched straight above the `t` at rising depth, a new word each time:

| Depth, in key heights from the top of the digit's key | 1.02 | 1.04 | 1.05 | 1.07 | 1.09 |
|---|---|---|---|---|---|
| The word is fixed | no | no | yes | yes | yes |

**Counts.**

| Run | 0.11.2 | This branch | Lines that differ |
|---|---|---|---|
| English and Swedish added: lines as the list expects, of 31 | 18 | 31 | 13 |
| Turkish alone: lines as the list expects, of 31 | 18 | 18 | 0 |
| English and Swedish, "typed word in the middle" on: the offer's 2 lines | 0 | 2 | 2 |

- The 13 lines that differ are the 13 the package is for: 8 slips of goal 1 (`toge4her`, `mo4her`, `myck3t`, `in4o`, with a capital at the start of a field and with a capital typed by shift), 4 of the 5 lines where two words fit, and `ca4` touched above the `t` (see below: that line turns on the sentence's language). Every line of goal 2 (a digit in the middle of its key; `mp3`, `win10`, `b2b`, `h264`, `2025` touched low), the Turkish `yapı5or`, the fix taken back and the offer with the setting off come out the same on both builds.
- With Turkish alone nothing differs: no line is changed that 0.11.2 left, and the Turkish fix is as before.
- **Two words fit.** `hea4` above the `t` is `heat`, on the left half `hear`. Touched just above the letters between `r` and `t`, where the touch speaks for both alike, `sea4` becomes `seat` (the lists count it 144 against 67 for `sear`) and `hea4` stays, with both words on the bar (140 and 132).
- **`ca4` is a case of its own, and the sentence decides it:** `car` is a word of Turkish too. Typed with a recording on the final build: in a sentence the keyboard takes for Turkish (after `bugün`), the Turkish reading is asked first, as since 0.8.0, and `car` is written wherever the `4` was touched low, also straight above the `t`, where its score is just above the rule's floor (0.60 against 0.5). In a sentence it takes for English (after `today the week`), the Turkish reading is not asked and the touch decides between the two words of English: `car` towards the `r`, `cat` above the `t`. The list's two `ca4` lines differ between the builds for that reason alone: by the time they are typed, the new build has fixed the English words of the lines above and takes the sentence for English, and 0.11.2, which left them as typed, still takes it for Turkish. An earlier text of this note gave another reason (a Turkish reading that is "not clear"); the independent review showed it could not be right.
- **Where the rule ends.** `myck3t` with the `3` touched under the middle of its key, as far from the `e` as from the `r` and only 1.12 key heights down, stays: the touch speaks for neither letter strongly enough. The same word touched on the left half or further down is fixed.
- **One backspace** after the fix gives `toge4her` back, and the word typed again the same way stays.
- **The offer** with "typed word in the middle" on: 0.11.2 has another word in the right slot (the tap wrote `geliriniz`, and `Gelirini` at the start of a field), this branch has `gelirim`, after `bugün` and at the start of a field. A capital typed with shift (`Gelirin`) was looked at by picture on a keyboard with cleared data: the offer `Gelirim` stands in the right slot with the setting on and off.

**What went wrong on the way, and is not from this package.** At the first start after an install with cleared data the keyboard can know only part of its English word list: it then says `the`, `week` and `together` are no words, and HeliBoard itself corrects them (`week` to `seek`). HeliBoard copies each bundled list to the device at first use and can open it before the copy is complete; the next start of the keyboard reads the whole file. It happened on 2 of 6 such installs here, while the PC was busy, with the newest build both times and not on its third install; the 0.11.2 build and two earlier builds of this branch were right once each. In the owner's three recordings the phone never said "no word" for a word its lists have (0 of 3,329 strings). For the runs above the keyboard was started twice after each install, and the list's first line (`the week mother`) checks that the English list answers. Not changed here.

The runs, the pictures and the helpers are kept outside the repository.

**After the review's fixes** the list was typed once more on the final debug build, with English and Swedish: 31 of 31 lines as expected. With Turkish alone and "typed word in the middle" on, three more lines for the two changes such a keyboard does get:

| Line, Turkish alone | 0.11.2 | Final build |
|---|---|---|
| `yapı5or` fixed, taken back with one backspace, typed again the same way | fixed again (`yapıyor`) | left as typed |
| `gelirin` with its last letter near the `m`, the strip's right slot tapped, after `bugün` | `geliriniz` | `gelirim` |
| the same at the start of a field | `Gelirini` | `Gelirim` |

**The signed build.** The normal signed APK of 0.12.0 was installed on the emulator over a signed 0.10.1 with its settings (Turkish layout with English and Swedish, the number row): the update keeps them. 16 lines of the list (slips of goal 1, digits that stay, two words that fit, the Turkish fix, the fix taken back, the offer) come out as expected, 16 of 16, on the build from before the review's fixes and again on the final one, installed over it. `.github/check-apks.sh` passes for the final pair: no recorder in the normal APK, the same certificate, version code 20.

## Found by the independent review

One review of the whole branch by a fresh reader, against 7.17 and the plan's review focus. Nothing critical. Five points were taken up in one pass:

1. **On wide, low keys a digit pressed normally could be read as a letter.** The tap model scatters a finger as far down as across. A phone held sideways has keys much wider than its rows are apart, so the lower part of a digit's key lies nearer to the middle of the letter below than to its own, and the tap alone spoke for the letter with more than 0.3 there. `no2` typed with an ordinary touch could have become `now`. **Fixed:** the reading towards another language now also needs the touch to lie at least 0.4 row gaps below the middle of the digit's key, about where the key ends (`FixRule.otherLanguageDepth`, `Meant.digitDepth`). Engine tests seen failing first (`aDigitTouchedOnItsOwnKeyIsNotReadWhateverTheTapSaysForTheLetter`, `oneDigitOfTwoTouchedOnItsKeyHoldsTheWordBack`, `aDigitsTouchSaysHowFarBelowTheMiddleOfItsKeyItLies`); in the app a keyboard 2400 pixels wide with rows 100 apart (`a digit touched on its key stays on wide low keys`), which writes `together` for a digit touched on its key when the bound is taken away. On keys of the phone's proportions the support of 0.3 is reached below the bound, so nothing changes there: same counts on the three recordings (the bench row without the bound), same 31 lines on the emulator. **Seen on the emulator held sideways** (letter keys 178 pixels apart, rows 100 apart, a digit key 195 wide and 77 high), final build, a clean keyboard, `toge4her` at the start of a field with the `4` touched straight above the `t`: 30 pixels below the middle of its key, which is on the key, the word stays; 52 pixels below, in the gap, it becomes `Together`. The recording of those two words replayed on the bench: with the bound the kept word stays, and the row without the bound changes it. So the fault was real on a real keyboard, and the bound is what holds it. **Not changed:** the reading of 0.8.0 towards a Turkish word has no such bound; on a phone held sideways a digit pressed on its key can still become a Turkish word's letter. That is older than this package and is for the owner to decide.
2. **The account of `ca4` was wrong** and the order "Turkish first, where its fix is clear" had no test of its own. **Fixed:** typed again with a recording (see the emulator section) and the texts corrected; `ofAWordOfThePackAndAWordOfAnotherLanguage` holds the three outcomes. It passes without a change to the engine, being a description of what the engine did.
3. **Part of the gate was measured without the keyboard's order.** Re-read with a row that has it; the counts stand (see "The gate under the order the keyboard asks in"). Test `theRowOfBothDigitKindsAsksAsTheKeyboardDoesOnAnySession`, seen failing first.
4. **The test for a reopened word typed its digit in the middle of the key,** where nothing is read anyway. It now types the touches that are fixed in `a digit in a word of English is fixed and taken back`; two more tests type them with correction switched off and in a field that takes no suggestions. All three leave the word as typed.
5. **The changelog said nothing changes with Turkish alone.** Two things do: a Turkish digit fix that was taken back stays taken back, and the offer's place. The entry says so now, and both were typed on the emulator (table above). The entry's other sentences that said more than was built were cut back (both words "on the bar", the offer "always" among the three).

**Left as it is, for the owner to know:**

- The design's "When" tries the new reading where the reading of 0.8.0 "names nothing"; the plan and the build try it where that reading names no fix that is clear. A Turkish word that is named but not written does not hold a clear English word back. The bench measured the build. The owner kept the build on 2026-12-17.
- In a sentence the keyboard takes for Turkish, a Turkish word is written for a digit touched low even when the touch is straight above the other letter (`ca4` above the `t` becomes `car`, with a score just above the floor). The rule of 0.8.0; the sentence's language is package 16's subject.
- At the start of a sentence the Turkish layout's `i` key writes `İ`. An English word typed so with a digit in it (`İn4o`) is not fixed: it stays as typed. `In4o` with a plain capital `I` becomes `Into`.
- A taken-back word is remembered by its letters as Turkish lowers them, so `In4o` and `in4o` are two words to it.
- The mark of a taken-back word stays until the word is removed from the bar by a long press or the learned words are cleared. A word with a digit is so stored on the phone for the first time, only after a take-back and only where the keyboard may learn; in a private window nothing is stored and the word is fixed again each time.
- A wanted word with a digit that reads as a word gets no protection from being typed often: such words are not counted. The first touch below the key changes it once.
- The strip can show less than the recording's `shown` says: HeliBoard shows one word alone when it is too long for a third of the strip, and a bar after swiping leaves the typed word out. The offer's place is kept only while a word is typed with taps.
- When two words of another language fit and none is written, both are on the bar only if the Turkish reading had nothing to show.

## Tests

- Engine: the readings towards another language, their order after the pack's, the capital, the mark of a taken-back digit word, the bound on the key (`PersonalEngineTest`, `KeyGridTest`). Bench: a row is a change to the session's rule, the new rows, the kept digit words, the count question, the recording of 0.12.0 (`ReplayReportTest`, `ReplayTest`, `RecordingFileTest`, `DictWordsTest`).
- App: the fix written and taken back, the digit that stays, Turkish alone, the reopened word, correction off, a field without suggestions, wide low keys, the made-up recording of 0.12.0 (`InputLogicTest`); the offer's place in its four cases (`SuggestTest`, `SuffixBarTest`, `ShownEntriesTest`); the count question and the capital (`SuffixChainTest`); the recorder's new fields (`RecordingTest`, `RecordingLinesTest`); the rule of every keyboard (`KeyboardLettersTest`).
- Run on 2026-12-17 on the final code: engine 396 and bench 220, none failed. App, one class at a time: `InputLogicTest` 242 with HeliBoard's one known failure (`insertLetterIntoWordHangulFails`), `SuggestTest` 83, `SuffixBarTest` 33, `SuffixChainTest` 51, `ShownEntriesTest` 1, `RecordingLinesTest` 15, `RecordingTest` 64, `KeyboardLettersTest` 15, none failed. The typing script's own tests: 27.
- The four reports of the bench against those from before the package: the held-back words typed by a simulated typist, in plain letters and with a simulated finger are line for line the same outside lines with times (64, 252 and 186 lines). In the replay of the three recordings every line from before is still there; 180 lines are new (the new rows and the line about kept digit words).

## Not built

The non-goals of 7.17: a digit as the first character of a word, a word with a digit and a second mistake (`toge4jer`), words of two characters. Also not built: a bound on the key for the Turkish reading of 0.8.0; a count of how often an offer was on the screen (the recording now says which entries were shown, the bench does not count by it yet); any change to how the sentence's language is found (package 16).

## Calls made while building

- Version code 20: 19 went to 0.11.2, which was built after the plan was written.
- The emulator comparison is against 0.11.2, not 0.11.1, and on debug builds; the signed build got the short check above.
- The engine's answer says when its fix is a word of another language, so the capital of the fix and of the offered words is made without Turkish rules (`In4o` becomes `Into`).
- A taken-back digit word is kept under a key of its own, so that such words are still never counted or learned as words.
- In the bench a count that neither the recording nor a list can give makes the case undecidable instead of counting as zero.
- The list touches a slip in the gap below the key, not on the key's edge, after measuring where the emulator and the phone put the border.
- The two-readings lines of the list use `hea4` and `sea4` instead of the design's `ca4`, which turned out to depend on the sentence's language.
- The bound on the key (0.4 row gaps) and the two bench rows were added after the review.

## To run it again

`python3 type_marks.py run digit-list.txt <label> --out <folder> --package <package>` from `suffix-engine/emulator`, with the Turkish layout, English and Swedish added, the number row shown, the keyboard selected and a text field open. After an install with cleared data start the keyboard twice before typing (see "What went wrong on the way"); the list's first line fails if the English list does not answer. The list's lines about `ca4` need a sentence the keyboard takes for English, which the lines above them bring about.
