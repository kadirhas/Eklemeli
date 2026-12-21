# Work package 21 notes: letters that are no word, and the keyboard's own first suggestion

Design: section 7.20 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-21-wp21-first-suggestion.md`.

## The rule on the four recordings, before the keyboard is touched

**The result.** Counted as the bench counts, the rule at its floor of 0 gets 15 words newly right and changes 5 strings the owner had kept: exactly the line of 3 for 1. A kept string is one nobody touched again, so the bench has to take it as meant. **The owner read the five on 2026-12-21, each with what the rule would write and the words around it, in a file outside the repository: all five were slips left standing, and for four of them the word the rule writes is the word that was meant.** Counted so, the rule has 19 newly right and none newly broken over the four recordings, and the gate is met.

**What is counted.** The four recordings of 2026-12-06, 2026-12-10, 2026-12-15 and 2026-12-21, replayed in one call with the app's word lists: 101 sessions, 3,449 whole words, of which the owner meant 922 as another word than the typed letters, typed 2,447 right and left 80 unclear. Counts only; `a+b` is whole words + rebuilt words. The bench prints one report per recording; the tables below are their sums, added up outside the repository.

- **right, wrong, left:** of the words meant as another word, those the row writes as meant, as a third word, and as typed.
- **newly right, newly broken:** against the rule of 0.13.1 on every session, not against the keyboard that wrote the session, so a digit slip that 0.12.0 reads already is no gain here.
- **A kept string:** typed letters that are no word of any list and nothing the engine knows, written as typed and not touched again. It can be a slip left standing.
- **The floor:** a word's count in the lists (0 to 255), lowered by what the touches leave open, has to reach it. On keys of the phone's proportions a wrong key touched in its middle takes about 104 points off, one touched four tenths of the way towards the meant key about 21, a missing letter 51, a letter too many 39.

**Undecidable for want of a candidate: 0 of the 55 words the rule could act on** (10, 13, 14 and 18 in the four recordings). Every bar line of such a word holds a word of the keyboard's own list. 9 other words are undecidable for every row, the base included, because the bench does not reproduce their line of the recording.

### In all

Every row is the whole rule of 0.13.1 with the new rule on top. The rows from `point 1.05` on have the rule's own floor, 0.

| Row | right | wrong | left | newly right | newly broken | bars disturbed |
|---|---|---|---|---|---|---|
| `as 0.13.1` | 776 | 8 | 130 | - | - | - |
| `first suggestion, floor 0` | 791 | 9 | 114 | 15+0 | 5 | 0 |
| `first suggestion, floor 20` | 789 | 9 | 116 | 13+0 | 5 | 0 |
| `first suggestion, floor 40` | 788 | 9 | 117 | 12+0 | 5 | 0 |
| `first suggestion, floor 60` | 787 | 9 | 118 | 11+0 | 4 | 0 |
| `first suggestion, floor 80` | 784 | 9 | 121 | 8+0 | 4 | 0 |
| `first suggestion, floor 100` | 782 | 9 | 123 | 6+0 | 3 | 0 |
| `first suggestion, floor 120` | 779 | 9 | 126 | 3+0 | 3 | 0 |
| `first suggestion, floor 140` | 777 | 9 | 128 | 1+0 | 1 | 0 |
| `first suggestion, point 1.05` | 788 | 9 | 117 | 12+0 | 5 | 0 |
| `first suggestion, point 1.12` | 793 | 9 | 112 | 17+0 | 5 | 0 |
| `first suggestion, second 10 behind` | 789 | 9 | 116 | 13+0 | 5 | 0 |
| `first suggestion, from 2 characters` | 791 | 9 | 114 | 15+0 | 7 | 0 |
| `first suggestion, a continued word too` | 791 | 10 | 113 | 15+0 | 6 | 0 |
| `first suggestion, where the bar's language is the pack's` | 792 | 9 | 111 | 16+0 | 5 | 0 |
| `first suggestion, in any sentence` | 795 | 10 | 101 | 19+0 | 5 | 0 |
| `first suggestion, also over words of another list` | 793 | 9 | 112 | 17+0 | 9 | 0 |

The rows with the bar's language and with any sentence have 2 and 15 more undecidable words (no word of the keyboard's own on the bar line): in a Turkish sentence the engine fills the bar with its own entries.

One word with a digit that 0.13.1 leaves as typed is written as a word that was not meant, under every floor (the column "wrong" goes from 8 to 9). It needed a fix by hand before and needs one after; the bench does not count it as broken.

### Letters only, and with a digit

| Row | letters only: newly right | newly broken | with a digit: newly right | newly broken |
|---|---|---|---|---|
| `first suggestion, floor 0` | 11+0 | 4 | 4+0 | 1 |
| `first suggestion, floor 20` | 9+0 | 4 | 4+0 | 1 |
| `first suggestion, floor 40` | 9+0 | 4 | 3+0 | 1 |
| `first suggestion, floor 60` | 9+0 | 3 | 2+0 | 1 |

### The kept strings

Strings that are no word and were kept: 86 in the four recordings (69 letters only, 17 with a digit). 7 of the 17 with a digit are changed by the rule of 0.13.1 already (a session older than 0.12.0, whose keyboard left a digit slip that the owner kept); they are not this rule's doing.

| Row | kept strings it changes | letters only | with a digit |
|---|---|---|---|
| `first suggestion, floor 0`, `20` and `40` | 5 | 4 | 1 |
| `first suggestion, floor 60` and `80` | 4 | 3 | 1 |
| `first suggestion, floor 100` and `120` | 3 | 2 | 1 |
| `first suggestion, floor 140` | 1 | 1 | 0 |

**Every newly broken word of the floor rows is such a kept string;** no word that was meant as another word and was right under 0.13.1 is broken. Each of the 5 was typed once in its recording. The other 81 kept strings stay as typed at every floor.

| Recording | words the rule could act on | floor 0: newly right | kept strings changed |
|---|---|---|---|
| 2026-12-06 | 10 | 4 | 1 |
| 2026-12-10 | 13 | 0 | 3 |
| 2026-12-15 | 14 | 5 | 0 |
| 2026-12-21 | 18 | 6 | 1 |

### The two halves

Half 0 is the sessions with an even number in their recording (51 sessions), half 1 those with an odd number (50).

| Row | half 0: newly right | newly broken | half 1: newly right | newly broken |
|---|---|---|---|---|
| words the rule could act on | 17 | | 38 | |
| `first suggestion, floor 0` | 6 | 2 | 9 | 3 |
| `first suggestion, floor 20` | 5 | 2 | 8 | 3 |
| `first suggestion, floor 40` | 4 | 2 | 8 | 3 |
| `first suggestion, floor 60` | 3 | 2 | 8 | 2 |
| `first suggestion, floor 80` | 2 | 2 | 6 | 2 |
| `first suggestion, floor 100` | 2 | 2 | 4 | 1 |
| `first suggestion, floor 120` | 1 | 2 | 2 | 1 |
| `first suggestion, floor 140` | 0 | 1 | 1 | 0 |
| `first suggestion, point 1.05` | 4 | 2 | 8 | 3 |
| `first suggestion, point 1.12` | 6 | 2 | 11 | 3 |

### The gate

The line of 7.13, 7.17 and 7.20: at least 5 newly right in all, 3 for each newly broken, and in neither half more newly broken than newly right.

**How it went.** The rows first reached from a floor of 60 to 140, the range of the sketch in 7.20, and the rule's floor was 100. As counted then, no row met the line (the floor of 60: 11 newly right and 4 newly broken, where 12 were needed; the floor of 100: 6 and 3), and every newly broken word was a kept string. The plan stopped there for the owner, who read the four kept strings that the floor of 60 changes and a fifth that only a lower floor changes.

**The owner's reading (2026-12-21).** All five were slips left standing. For four the word the rule writes is the word that was meant; for one (changed from the floor of 120 down, in half 0) another word was meant, so the rule turns one wrong string into another wrong word there. None was a string that was meant.

**The floor, set after that reading.** With the five read, no floor from 0 to 140 breaks a word in either half, and the lowest gets the most right. So three rows below 60 were added, and the numbers are set as the plan says, on each half by itself:

| | half 0 | half 1 | all sessions |
|---|---|---|---|
| floor 0, as the bench counts: newly right and newly broken | 6 and 2 | 9 and 3 | 15 and 5 |
| floor 0, with the owner's reading | 7 and 0 | 12 and 0 | 19 and 0 |
| floor 60, with the owner's reading | 4 and 0 | 10 and 0 | 14 and 0 |
| floor 100, with the owner's reading | 3 and 0 | 5 and 0 | 8 and 0 |

- **On both halves the floor of 0 is the row with the most newly right, and it holds the line of 3 for 1 on each even as the bench counts.** The rule's floor is 0.
- **There is room below it.** A throwaway look outside the repository, which asks the bench's own `Replay` with other numbers and agrees with the bench on every row both have, went on down: from a floor of -20 to -80 the same five kept strings are changed and no sixth, with 15 to 17 newly right; only without any floor are two more kept strings changed (7, with 19 newly right), and from -60 down a second word becomes a wrong word. So the floor of 0 does not sit on the edge of what the owner has read.
- **The other numbers stay:** a point of the count weighs as a factor of 1.08 of support, two letters may be wrong in up to three typed characters and three from four, the rule is asked from three characters, and a suggestion that continues the typed letters holds it back. `point 1.12` gets 2 more right on half 1 and none on half 0; it is not clearly better on both halves. `second 10 behind` loses 2 words and spares no kept string. `from 2 characters` and `a continued word too` gain nothing and change 2 and 1 more kept strings, which nobody has read.
- **What the floor of 0 means for a string that was meant:** one key hit in its middle is read as its neighbour only for a word counted above about 104 of 255, two such keys for no word at all. A string changed against its typist's will costs one backspace, once: the letters taken back are left alone from then on (goal 3 of 7.20).

### What bounds the reach

Of the words meant as another word, the rule of 0.13.1 leaves 130 as typed. For 58 of them the word that was meant is the first word of the keyboard's own list on the bar; for 42 another word stands there, for 28 none, and for 2 the recording has no bar line that names the kind of its words. Of the 58, counted at the floor of 60 by the throwaway look:

| | Words |
|---|---|
| Written by the rule at the floor of 60 | 11 |
| The rule could act and the reading stays under the floor of 60 (written at the floor of 0) | 4 |
| The rule could act and the touches do not read as the word (more than one letter too many or missing, a key that is no neighbour) or speak too weakly for it | 6 |
| The words before show a Turkish sentence | 21 |
| The bar's language is Turkish | 9 |
| Shorter than three characters | 1 |
| Another condition: the letters are a word of a list or known to the engine, a suggestion continues them, or correction was off | 6 |

- **The sketch in 7.20 got 13 to 17 right; the bench gets 15 at the floor of 0 and 6 at the sketch's floor of 100.** The sketch counted against the keyboard of each session. Here every row is counted against 0.13.1, which reads a digit slip itself: 34 words with a digit are right under `as 0.13.1` before this rule is asked.
- **The words this rule adds have two or three slips.** With one changed letter allowed in a word, the floor of 60 still writes 1 of its 11 (and 1 of its 4 kept strings). Presumably a word with one wrong letter seldom reaches the rule because the keyboard's own correction or the engine has written it; that was not counted.

### The rows that are reported only, and the row for package 16

- **`in any sentence`** (the rule also in a sentence the keyboard takes for Turkish): 19 newly right, 4 more than the rule, with the same five kept strings; one more word becomes a wrong word, and 15 more are undecidable. A non-goal of 7.20; not taken.
- **`where the bar's language is the pack's`**: 16 newly right, one more than the rule, on half 1. The bar's language is what protects the first word of a Turkish sentence; not taken for one word.
- **`also over words of another list`**, for package 16: typed letters that are a word of some list, with a first suggestion from another list counted at least 30 points higher that passes the test. 17 newly right and 9 newly broken: 2 more right than the rule and 4 more broken, all four of them words that were typed right. A word of a list cannot be told from a slip by the touches and the count alone, which is what 7.20 says of it.

## What is built

1. **The engine** says how strongly the touches speak for reading typed letters as a given word (`WordReadings.of`), and decides whether the keyboard's own first suggestion may be written (`FirstSuggestion.writes`): the support of the reading and the count of the word together must clear the floor. The numbers are fields of `FixRule`.
2. **The bench** keeps the kind of each word of a recorded bar line and asks the rule, where neither the keyboard's own correction nor the engine has a fix, with the first word of the keyboard's own list on that line and that word's count in the app's word lists. Sixteen rows, each the whole rule of 0.13.1 with the new rule on top, stand in a block of their own and are counted against 0.13.1 on every session.
3. **The keyboard** asks the rule in the engine block of `Suggest.kt`, where neither its own correction nor the engine has a fix and the space's conditions for a fix of unknown letters hold, about the first suggestion of its own list, if that word comes from a list of a language other than Turkish (`SuffixBar.suggestionFix`, `SuffixChain.suggestionFix`). A yes goes on as an engine fix: the space writes it, the bar shows it as a correction, one backspace takes it back, and the letters taken back are left alone from then on (`SuffixChain.fixTakenBack`). The rule is part of the keyboard's `FixRule` wherever another language is enabled.
4. **The recording** names on each `engine` line the suggestion the rule looked at, its support, its count and whether the space writes it, or `null` where the rule was not asked; a word the rule wrote says `"by":"suggestion"`. The bench reads recordings of 0.7.0 to 0.14.0, takes the candidate and its count from the line where it is there, and counts a session of 0.14.0 as not reproduced where its own decision differs from the line's. A made-up recording of 0.14.0, typed by a keyboard test (`InputLogicTest`), is replayed by the bench's tests.

## On the emulator, against 0.13.1

The list `suffix-engine/emulator/suggestion-list.txt` (28 lines of made-up text) was typed with `type_marks.py` on an Android 15 emulator, on the debug builds of 0.13.1 and of this branch (commit `22a3f9f1`), each on a keyboard with cleared data that was started twice, on the Turkish layout with the number row shown.

| Languages | This branch | 0.13.1 | Lines on which the two differ |
|---|---|---|---|
| Turkish, English, Swedish | 28 of 28 as the list says | 22 of 28 | 6, each a line the rule is for |
| Turkish alone | 17 of 28 | 17 of 28 | 0 |

- **The six lines** are the three with a digit for a letter and one more wrong key (`toge4jer`, `sho6kd`, `ab8yt`), the two with letters alone (`tgw` to `the`, once with a next word), and `sho6kd` as the first word of the field (`Should`). 0.13.1 leaves each as typed. The line with the fix taken back holds the same text on both builds, because the backspace restores what 0.13.1 never changed; the recording of the branch names the rule for 7 words, these six and that one.
- **Everything else is the same on both builds:** the strings that stay (touched in the middle of the wrong keys, random letters, a code, a name, `hea4`, a digit too many), the words the keyboard's own correction writes, the string left alone after its fix was taken back, and the lines after Turkish words.
- **With Turkish alone** the rule has no list of another language and is never asked: 17 lines are as the list says on both builds, the other 11 are lines that need the English list, the first line among them.

**What the emulator showed that the plan did not expect.**

1. **The keyboard's own correction already writes most single slips in letters alone.** `wjst` with both wrong keys touched near the border to the meant ones is written as `what` by 0.13.1, and so are `shoukd`, `becuse` and `teh` wherever they are touched. The rule's own ground on the emulator is letters with a digit, which the keyboard's own correction never changes, and letters touched only a little towards the meant key: `tgw` with each wrong key 20 pixels from its middle (a key is 90 wide) is left by 0.13.1 and written as `the` by the rule; touched in the middle it stays on both. For that touch `type_marks.py` got the marks `‹` and `›`, with a test.
2. **A digit too many is not dropped** (`wee4k` stays): the engine reads a digit as a letter under it, never as a key hit in passing. A digit whose touch points at the other letter under it is not read as the first either (`wha5` touched on the half over the `y`).
3. **After a Turkish word nothing changes, but with a digit the engine's rule of 0.12 can already act there.** With the bar going by Turkish, `sho6kd` after `Bugün` is written as `should` by 0.13.1 and by this branch alike (the recording names the engine, not this rule). The list's Turkish lines therefore use letters alone.
4. **How long the bar goes by Turkish is the keyboard's count of the last words,** not the field: one Turkish word did not turn it, two Turkish sentences did, and it then stayed for the first word of the next field. There the rule is not asked, as designed.

**One line in one run was not written.** The list was typed three times on the branch with three languages (the first time with other Turkish lines at its end). In the second run `ab8yt` stayed as typed although the rule had said yes: the answer for that word took 1.2 seconds on a busy PC, and at the space the keyboard waits half a second for a pending answer in a debug build (0.2 seconds in a release build, `GET_SUGGESTED_WORDS_TIMEOUT`), for any correction. In the first and third run the line was written.

**The time of a bar update** (the recording's `ms`, every bar line of a run with three languages):

| Run | Bar lines | Median | Where the rule looked at a suggestion | Where it did not |
|---|---|---|---|---|
| This branch, PC busy | 282 | 351 ms | 341 ms (40 lines) | 352 ms (242) |
| This branch, PC calmer | 299 | 123 ms | 122 ms (42 lines) | 124 ms (257) |
| 0.13.1 | 298 | 171 ms | none | 171 ms (298) |

Inside a run the lines where the rule looked take as long as the others. Between runs the median moves by a factor of three with how busy the PC is, more than anything between the builds, so the plan's ten words on each build say nothing by themselves (their medians in the busy run: 556 ms on the branch, 174 ms on 0.13.1).

## The other reports

Made once more with the final bench (after the review's fixes) and compared with the reports from before the package:

| Report | Lines | Differing |
|---|---|---|
| Replay of the four recordings, without the row `as 0.13.1`, the new block and the tables of times | 2,213 | 0 |
| `eval` | 64 | 1, a line of times |
| `plain` | 252 | 5, all lines of times |
| `taps` | 186 | 3, all lines of times |

Every `today` row and every proof block is unchanged. The replay, whole and by halves, is also line for line the report made when the floor was set, the tables of times aside (2,639, 2,592 and 2,550 lines, none differs): neither the rule about touch points nor the recording's new field moved a number of the tables above.

## Calls made while building

- **The bench asks the rule only where the engine names no clear fix at all,** written or not, as the keyboard will. A fix the space's conditions hold back is not replaced by the first suggestion.
- **`engineKnows`** also counts letters whose start the engine knows and letters with a name among the fixes: the rule leaves a few more strings alone than the plan's list says.
- **A digit is never the key too many,** but `wha4t` reads as `what` with the digit as the `t` and the typed `t` dropped, when the digit's touch passes the two conditions of 7.17.
- **A typed capital `I`** that is not the word's `i` is read from the key of `ı` where the keyboard has one, else from the key of `i`.
- **Letters equal to the candidate but for capitals are no fix** (`paris`, `Paris`): the capital is the keyboard's own business.
- **The row `a continued word too` is a switch of the bench's row,** not a number of the rule: the keyboard has no such switch.
- **A row counted against another row** stands in its own block only.
- **Under a rule without the first suggestion the bench asks no word list for it.** The first comparison with the report from before the package showed one word of 989 newly "resting on a word list"; a test holds that now.
- **The line of kept strings counts what the row changes and the base does not,** and names what the base changes already beside it.
- **The floor went below the range the plan's rows had,** after the owner's reading took away every newly broken word of that range; the rows for 0, 20 and 40 were added so that the choice can be counted again from the repository.
- **A key beside is read only from a touch.** Without touch points every key around a typed letter counted 0.05 of support, about 39 points, which is less than a touch in the middle of the wrong key costs (about 104): text without touch points would have been rewritten more readily than touched letters. Now a letter without a touch point is not read as its neighbour by this rule (`Meant.hasTouch`); a missing letter and a letter too many are read as before. On a keyboard with real keys a wrong neighbouring letter is therefore not fixed by this rule.
- **The keyboard's answer for the recording also carries a no:** `SuffixChain.suggestionFix` answers with the word, its support and its count whenever the rule looked at a suggestion, and says whether the space writes it.
- **The bench takes the candidate's count from the line** before it asks the app's lists, so that a recording can be replayed without them.
- **The engine's two search-time tests** (a limit of 20 ms for one answer) failed on and off while the PC was busy, on the code from before the package as well (three of three runs there under the same load). The closing runs print such a failure and do not count it.
- **The signed 0.14.0 was installed over a signed 0.13.0,** the build the emulator held, not over 0.13.1, which changed one code file and no stored data against 0.13.0.

## The signed builds

The release and the recording APK of 0.14.0, built and signed locally, pass `.github/check-apks.sh` (no recorder in the normal one, the recording one has it, the same certificate, version code 24). The release build of that moment (before the review's fixes) installed over a signed 0.13.0 on the emulator kept its settings (Turkish, English, Swedish, the number row) and its 19 own words, and typed eight lines of the list as the list says: the canary, `toge4jer`, `sho6kd`, `tgw` with a next word, `tgw` in the middle of its keys, the code, the fix taken back, and the same letters left alone afterwards.

## The review

One independent review of the whole branch, by reading. No critical finding. What it found and what was done:

1. **A word typed with the capital `I` of the Turkish keys was taken for no word.** In small letters by Turkish rules `Its` is `ıts`, which no English list has, so the rule could be asked about a correct word and write `It's` for it. The lists are now asked letter by letter as well. Test `aWordWithACapitalIIsStillAWordOfAList`, seen failing first.
2. **The texts said more than the rule does.** "Touched in the middle of its keys, a string stays" holds for two wrong keys. At the floor of 0 one wrong key touched in its middle is read for a word counted above about 104 of 255, a missing letter costs about 51 points and a letter too many about 39, without any touch speaking for it. A name no list has, one letter from a common word, can be changed once. The code stands: it is the floor the gate was met with. The changelog, the README and the design now say it.
3. **The bench would have counted the keyboard's own corrections in a session of 0.14.0 as not reproduced:** the line says the rule was not asked, and the bench asked the bar's first word all the same. Under the rule of its session the bench now follows the line. Two tests, seen failing first.
4. **The reader counted only the engine's words as fixes written,** while a take-back of the rule's word counted as taken back. It counts both now. One test, seen failing first.

Left as they are, each small: the answer and the looked-at suggestion pass between two threads through shared fields, so a recording can in a rare case say that the rule was not asked for a word it wrote; the pair remembered for a take-back is never cleared; the left-alone mark is stored in small letters by Turkish rules, so a string taken back with a capital `I` may not be recognised in small letters; `Meant.hasTouch` is not passed on by one wrapper of the engine that the rule does not go through; the bench names a missing candidate also where the bar had room and showed none; the gate's sums are made by scripts outside the repository.

**What the proof does not show.** The floor was set after the owner's reading of the five kept strings, on the same recordings it is judged on: no part of the data was held out for it. As the bench counts, the two halves give 6 for 2 and 9 for 3. The next recording is the first independent look; a floor of 60 is the fallback (14 words on the four recordings).

## What was not built

- **Words that are a word of some list** (a typo that is itself a word of Swedish or Turkish): counted by the bench's row for package 16, not changed in the keyboard.
- **A digit too many is not dropped,** and a digit is read only as a letter under it, under the two conditions of 7.17.
- **A capital in the middle of a sentence is no sign of a name** to this rule.
- **The first word of a Turkish sentence right after English ones** can be asked about by the rule while the keyboard still goes by English: the sentence's language is package 16.
- **The keyboard does not wait longer at the space:** an answer later than 0.2 seconds leaves the letters as typed, as for every correction.
- **No search of the other languages' lists by the engine** (approach B) and no change to the keyboard's own confidence (approach C).

## Tests

Run once more on the final code, after the review's fixes:

| Where | Tests | Failed |
|---|---|---|
| Engine (`:engine:test`) | 427 | 0 |
| Bench (`:cli:test`) | 250 | 0 |
| Keyboard, 20 classes run one at a time | 623 | 1, HeliBoard's own `insertLetterIntoWordHangulFails` |
| Emulator scripts (`test_type_marks`, `test_type_list`) | 28 | 0 |

The keyboard's classes: `SuffixChainTest` 57, `SuffixBarTest` 34, `KeyboardLettersTest` 15, `CapitalLetterTest` 13, `FriendlyDefaultsTest` 9, `KeyboardPagesTest` 4, `MainLanguageTest` 3, `MarkSpaceTest` 8, `StudyIsOffTest` 3, `UpdateKeepsSettingsTest` 4, `VibrationAfterDoNotDisturbTest` 4, `RecorderIsHereTest` 1, `RecordingFileTest` 12, `RecordingLinesTest` 16, `RecordingShareTest` 10, `RecordingStateTest` 11, `RecordingTest` 65, `ShownEntriesTest` 1, `SuggestTest` 86, `InputLogicTest` 267. In this run, on a calm PC, the engine's two search-time tests passed.

Not done again after the review's fixes: the signed builds and the typing on the emulator. The fixes change one line of the keyboard (which lists a typed word is asked of) and the bench.
