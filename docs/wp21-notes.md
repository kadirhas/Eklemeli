# Work package 21 notes: letters that are no word, and the keyboard's own first suggestion

Design: section 7.20 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-21-wp21-first-suggestion.md`.

## State on 2026-12-21

The engine and the bench are built (plan Tasks 1 to 3). **Counted as the bench counts, the gate is not met: at its best row the rule gets 11 words newly right and changes 4 strings the owner had kept, where 12 newly right would be needed for 4.** All 4 are strings nobody touched again, so the bench has to take them as meant; whether they were meant or were slips left standing only their typist can say. They are listed, each with what the rule would write and the words around it, in a file outside the repository for the owner to read. The keyboard is not touched (plan Tasks 4 to 6 wait for the owner's word), and no version is made.

## What is built

1. **The engine** says how strongly the touches speak for reading typed letters as a given word (`WordReadings.of`), and decides whether the keyboard's own first suggestion may be written (`FirstSuggestion.writes`): the support of the reading and the count of the word together must clear a floor. The numbers are fields of `FixRule`; the rule is off for every keyboard (`FixRule.firstSuggestion` is false unless `withFirstSuggestion()` is asked for, and no keyboard asks).
2. **The bench** keeps the kind of each word of a recorded bar line and asks the rule, where neither the keyboard's own correction nor the engine has a fix, with the first word of the keyboard's own list on that line and that word's count in the app's word lists. Thirteen rows, each the whole rule of 0.13.1 with the new rule on top, stand in a block of their own and are counted against 0.13.1 on every session.

Tests: the engine's 424 (396 before the package), the bench's 242 (221 before), all passing.

## The rule on the four recordings

**What is counted.** The four recordings of 2026-12-06, 2026-12-10, 2026-12-15 and 2026-12-21, replayed in one call with the app's word lists: 101 sessions, 3,449 whole words, of which the owner meant 922 as another word than the typed letters, typed 2,447 right and left 80 unclear. Counts only; `a+b` is whole words + rebuilt words. The bench prints one report per recording; the tables below are their sums, added up outside the repository.

- **right, wrong, left:** of the words meant as another word, those the row writes as meant, as a third word, and as typed.
- **newly right, newly broken:** against the rule of 0.13.1 on every session, not against the keyboard that wrote the session, so a digit slip that 0.12.0 reads already is no gain here.
- **A kept string:** typed letters that are no word of any list and nothing the engine knows, written as typed and not touched again. The bench takes such a string as meant; it can be a slip left standing.

**Undecidable for want of a candidate: 0 of the 55 words the rule could act on** (10, 13, 14 and 18 in the four recordings). Every bar line of such a word holds a word of the keyboard's own list. 9 other words are undecidable for every row, the base included, because the bench does not reproduce their line of the recording.

### In all

| Row | right | wrong | left | newly right | newly broken | bars disturbed | verdict |
|---|---|---|---|---|---|---|---|
| `as 0.13.1` | 776 | 8 | 130 | - | - | - | - |
| `first suggestion, floor 60` | 787 | 9 | 118 | 11+0 | 4 | 0 | near the line |
| `first suggestion, floor 80` | 784 | 9 | 121 | 8+0 | 4 | 0 | off |
| `first suggestion, floor 100` | 782 | 9 | 123 | 6+0 | 3 | 0 | near the line |
| `first suggestion, floor 120` | 779 | 9 | 126 | 3+0 | 3 | 0 | off |
| `first suggestion, floor 140` | 777 | 9 | 128 | 1+0 | 1 | 0 | off |
| `first suggestion, point 1.05` | 780 | 9 | 125 | 4+0 | 3 | 0 | off |
| `first suggestion, point 1.12` | 783 | 9 | 122 | 7+0 | 4 | 0 | off |
| `first suggestion, second 10 behind` | 781 | 9 | 124 | 5+0 | 3 | 0 | off |
| `first suggestion, from 2 characters` | 782 | 9 | 123 | 6+0 | 4 | 0 | off |
| `first suggestion, a continued word too` | 782 | 9 | 123 | 6+0 | 4 | 0 | off |
| `first suggestion, where the bar's language is the pack's` | 783 | 9 | 120 | 7+0 | 3 | 0 | near the line |
| `first suggestion, in any sentence` | 784 | 9 | 113 | 8+0 | 3 | 0 | near the line |
| `first suggestion, also over words of another list` | 783 | 9 | 122 | 7+0 | 6 | 0 | off |

The rows `point`, `second`, `from 2 characters`, `a continued word too` and the three after them have the floor of 100. The last two rows with the bar's language and the sentence have 2 and 15 more undecidable words (no word of the keyboard's own on the bar line): in a Turkish sentence the engine fills the bar with its own entries.

### Letters only, and with a digit

| Row | letters only: newly right | newly broken | with a digit: newly right | newly broken |
|---|---|---|---|---|
| `first suggestion, floor 60` | 9+0 | 3 | 2+0 | 1 |
| `first suggestion, floor 80` | 7+0 | 3 | 1+0 | 1 |
| `first suggestion, floor 100` | 5+0 | 2 | 1+0 | 1 |
| `first suggestion, floor 120` | 2+0 | 2 | 1+0 | 1 |
| `first suggestion, floor 140` | 1+0 | 1 | 0+0 | 0 |

One word with a digit that 0.13.1 leaves as typed is written as a word that was not meant, under every row (the column "wrong" goes from 8 to 9). It needed a fix by hand before and needs one after; the bench does not count it as broken.

### The kept strings

Strings that are no word and were kept: 86 in the four recordings (69 letters only, 17 with a digit). 7 of the 17 with a digit are changed by the rule of 0.13.1 already (a session older than 0.12.0, whose keyboard left a digit slip that the owner kept); they are not this rule's doing.

| Row | kept strings it changes | letters only | with a digit |
|---|---|---|---|
| `first suggestion, floor 60` | 4 | 3 | 1 |
| `first suggestion, floor 80` | 4 | 3 | 1 |
| `first suggestion, floor 100` | 3 | 2 | 1 |
| `first suggestion, floor 120` | 3 | 2 | 1 |
| `first suggestion, floor 140` | 1 | 1 | 0 |

**Every newly broken word of the floor rows is such a kept string;** no word that was meant as another word and was right under 0.13.1 is broken. Each of the 4 was typed once in its recording. 3 of the 4 are in the recording of 2026-12-10, which has no newly right word; the other three recordings together have 11 newly right and 1 newly broken at floor 60:

| Recording | words the rule could act on | floor 60: newly right | newly broken | floor 100: newly right | newly broken |
|---|---|---|---|---|---|
| 2026-12-06 | 10 | 2 | 1 | 1 | 0 |
| 2026-12-10 | 13 | 0 | 3 | 0 | 3 |
| 2026-12-15 | 14 | 4 | 0 | 3 | 0 |
| 2026-12-21 | 18 | 5 | 0 | 2 | 0 |

### The two halves

Half 0 is the sessions with an even number in their recording (51 sessions), half 1 those with an odd number (50).

| Row | half 0: newly right | newly broken | half 1: newly right | newly broken |
|---|---|---|---|---|
| words the rule could act on | 17 | | 38 | |
| `first suggestion, floor 60` | 3 | 2 | 8 | 2 |
| `first suggestion, floor 80` | 2 | 2 | 6 | 2 |
| `first suggestion, floor 100` | 2 | 2 | 4 | 1 |
| `first suggestion, floor 120` | 1 | 2 | 2 | 1 |
| `first suggestion, floor 140` | 0 | 1 | 1 | 0 |
| `first suggestion, point 1.05` | 1 | 2 | 3 | 1 |
| `first suggestion, point 1.12` | 2 | 2 | 5 | 2 |

### The gate

The line of 7.13, 7.17 and 7.20: at least 5 newly right in all, 3 for each newly broken, and in neither half more newly broken than newly right.

- **Setting the numbers on one half and reading them on the other does not work as counted.** On half 1 the row with the most newly right at 3 for each newly broken is the floor of 60 (8 and 2). On half 0 no row reaches 3 for 1: the best is the floor of 60 with 3 and 2. Half 0 decides 5 words at that floor and fewer at every higher one, which is too few to set a number on.
- **Over all sessions no row meets the line.** The floor of 60 has 11 newly right and 4 newly broken (12 would be needed), the floor of 100 has 6 and 3 (9 would be needed). In neither half does a floor of 60 to 100 break more than it gets right.
- **The line turns on the kept strings.** If one of the 4 kept strings that the floor of 60 changes was a slip left standing, the row meets the line (it then has at most 3 newly broken for at least 11 newly right; with the written word being the one that was meant, 12 and 3). If all 4 were meant, it does not. In package 13 the five kept strings of this kind were all slips; that says nothing about these four.
- **The file for the owner** holds the 4 strings, and a fifth that only a floor of 40 or lower changes, each with what the rule would write and the words around it. It is outside the repository.

**The numbers.** Nothing is changed in `FixRule`: the floor stays at 100, a point of the count at a factor of 1.08, two wrong letters up to three typed characters and three from four, as Task 1 set them, and the rule stays off. Proposed, if the owner's reading puts the line within reach: the floor of 60, the row with the most newly right among the rows; the other numbers as they are. No other row is clearly better on both halves: `second 10 behind` loses a word and spares none, `from 2 characters` and `a continued word too` break one more and gain none.

### What bounds the reach

Of the words meant as another word, the rule of 0.13.1 leaves 130 as typed. For 58 of them the word that was meant is the first word of the keyboard's own list on the bar; for 42 another word stands there, for 28 none, and for 2 the recording has no bar line that names the kind of its words. Of the 58:

| | Words |
|---|---|
| Written by the rule at the floor of 60 | 11 |
| The rule could act and the reading stays under the floor of 60 | 4 |
| The rule could act and the touches do not read as the word (more than one letter too many or missing, a key that is no neighbour) or speak too weakly for it | 6 |
| The words before show a Turkish sentence | 21 |
| The bar's language is Turkish | 9 |
| Shorter than three characters | 1 |
| Another condition: the letters are a word of a list or known to the engine, a suggestion continues them, or correction was off | 6 |

- **The sketch in 7.20 got 13 to 17 right; the bench gets 6 to 11.** The sketch counted against the keyboard of each session. Here every row is counted against 0.13.1, which reads a digit slip itself: 34 words with a digit are right under `as 0.13.1` before this rule is asked.
- **The words this rule adds have two or three slips.** With one changed letter allowed in a word, the floor of 60 still writes 1 of its 11 (and 1 of its 4 kept strings). Presumably a word with one wrong letter seldom reaches the rule because the keyboard's own correction or the engine has written it; that was not counted.

These counts, the floors below 60 (0, 20 and 40: 15, 13 and 12 newly right, 5 newly broken each) and two more limits at the floor of 60 (one wrong letter up to three typed characters and two from four: 6 newly right and 2 newly broken; from four characters: 8 and 3) come from a throwaway look outside the repository that asks the bench's own `Replay` with other numbers. It agrees with the bench on every row both have. None of them is proposed: each gives up newly right words to spare kept strings whose reading is the open question.

### The rows that are reported only, and the row for package 16

- **`in any sentence`** (the rule also in a sentence the keyboard takes for Turkish): 8 newly right and 3 newly broken at the floor of 100, 2 more right than the plain row. 15 more words are undecidable there. A non-goal of 7.20; not proposed.
- **`where the bar's language is the pack's`**: 7 and 3, one more right than the plain row. The bar's language is what protects the first word of a Turkish sentence; not proposed for one word.
- **`also over words of another list`**, for package 16: typed letters that are a word of some list, with a first suggestion from another list counted at least 30 points higher that passes the test. 7 newly right and 6 newly broken: one more right than the plain row and three more broken, all three of them words that were typed right. A word of a list cannot be told from a slip by the touches and the count alone, which is what 7.20 says of it.

## The other reports

The replay of the four recordings is, apart from times, the row `as 0.13.1` and the new block, line for line the report from before the package (2,213 lines compared, none differs): every `today` row and every proof block is unchanged.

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
