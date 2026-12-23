# Work package 16 notes: the sentence's language

Design: section 7.22 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-23-wp16-sentence-language.md`. Version 0.16.0 (code 27).

## The bench on the four recordings

**The result: the proof of 7.22 is reached.** With the real pack and the dictionaries that ship, the new reading takes a word for the wrong side of "Turkish or another language" 35 times where the keyboard as recorded did so 143 times, of 3,101 words. On each half of the stays alone: 23 against 76, and 12 against 67. Turkish words read as another language: 12 against 50.

**What is counted.** The four recordings of 2026-12-06, 2026-12-10, 2026-12-15 and 2026-12-21: 101 stays in an app, 3,755 word lines. One unit is one word the owner kept (letters, not taken back by a backspace): 3,164. Of these, 3,101 have the keyboard's own reading on record ("the pack's language or not", from the word's first `engine` line); the two counts of wrong words are of those 3,101. "The right one of the languages" is of all 3,164 and can only be said for the new reading, because a recording before 0.16.0 does not say which other language the keyboard had. The language a word was really written in is taken with hindsight (7.22, "Hindsight on the bench"): Turkish 1,472, English 1,537, Swedish 155. The reading runs over every word line in its order, the words taken back too, and over all stays, because its numbers carry from one stay to the next; a half is the even or the odd stays.

**Today's count lies where 7.22 expected it:** 143 words read wrong (4.6%), inside 110 to 170; the design's own count, with another hindsight, was 139.

Run with `suffix-engine/language.sh <the four recordings>`, and the same with `--half 0` and `--half 1`.

| Words | Kept | With a recorded reading | Read wrong today | Read wrong by the rule | The right one of three languages |
|---|---|---|---|---|---|
| All | 3,164 | 3,101 | 143 (4.6%) | 35 (1.1%) | 3,118 of 3,164 (98.5%) |
| Turkish | 1,472 | 1,447 | 50 (3.5%) | 12 (0.8%) | 1,460 of 1,472 (99.2%) |
| English | 1,537 | 1,502 | 85 (5.7%) | 19 (1.3%) | 1,509 of 1,537 (98.2%) |
| Swedish | 155 | 152 | 8 (5.3%) | 4 (2.6%) | 149 of 155 (96.1%) |
| The first four words of a stay | 373 | 368 | 56 (15.2%) | 19 (5.2%) | 349 of 373 (93.6%) |
| Later words | 2,791 | 2,733 | 87 (3.2%) | 16 (0.6%) | 2,769 of 2,791 (99.2%) |
| All, even stays | 1,577 | 1,550 | 76 (4.9%) | 23 (1.5%) | 1,549 of 1,577 (98.2%) |
| All, odd stays | 1,587 | 1,551 | 67 (4.3%) | 12 (0.8%) | 1,569 of 1,587 (98.9%) |
| Turkish, even stays | 510 | 503 | 16 (3.2%) | 11 (2.2%) | 499 of 510 (97.8%) |
| Turkish, odd stays | 962 | 944 | 34 (3.6%) | 1 (0.1%) | 961 of 962 (99.9%) |

**The switches of the reading, on all stays** (words read wrong of 3,101; the right one of three languages of 3,164):

| Reading | Read wrong | Turkish read as another | The right one of three |
|---|---|---|---|
| As built: within 30 points, numbers up to 6, a sentence starts with at most 2, a memory per app | 35 | 12 | 3,118 |
| Without the fall to 2 at the start of a sentence | 30 | 10 | 3,132 |
| One memory for all apps | 63 | 26 | 3,081 |

The fall to 2 costs 5 words on these recordings, where the language changed inside a stay only a few times; it is in for the case the recordings hardly hold, a sentence in another language after text in the first (7.22). Where it costs: later words of a stay (16 read wrong with it, 5 without). Where it helps: the first four words of a stay (19 against 25). The memory per app is worth 28 words.

**The values.** 7.22 named 30 points and a highest number of 4, "to be set on the bench". Set on the even stays alone, among 20, 30 and 40 points by a highest number of 3, 4 and 6, then read on the odd stays:

| Points / highest number | Even stays: read wrong | Odd stays | All stays | All: Turkish read as another |
|---|---|---|---|---|
| 20 / 3 | 50 | 41 | 91 | 37 |
| 20 / 4 | 26 | 18 | 44 | 19 |
| 20 / 6 | 24 | 14 | 38 | 15 |
| 30 / 3 | 49 | 36 | 85 | 30 |
| 30 / 4 | 25 | 13 | 38 | 13 |
| **30 / 6** | **23** | **12** | **35** | **12** |
| 40 / 3 | 53 | 35 | 88 | 28 |
| 40 / 4 | 25 | 12 | 37 | 11 |
| 40 / 6 | 23 | 11 | 34 | 10 |

The fewest on the even stays are 23, for 30 / 6 and 40 / 6; of the two the one with 7.22's 30 points is taken. So the highest number is **6**, not 4. The difference to 30 / 4 is 3 words in 3,101: the choice follows the rule set beforehand and says little by itself. A highest number of 3 is clearly worse. A highest number of 8 was looked at once, outside the values agreed on: 33 words on all stays, 21 and 12 on the halves. It is not taken: these recordings hold almost no change of language inside a stay, so they reward any reading that holds on to a language longer, and what a higher number costs (a language that is followed later in the middle of a sentence) is what they cannot show.

**`i` and `im` in English sentences** (every word line, the ones taken back too; the keyboard's own correction is not replayed, so this says how often it could have written `I` and `I'm`, not how often it did). A small `i` was typed 59 times: 58 of them while the new reading stood on English; as recorded, 56 were typed while the keyboard read "not Turkish", which may have been English or Swedish. `im`, with a capital too, was typed 15 times: 12 while the new reading stood on English; as recorded, 11 while the keyboard read "not Turkish".

**What the bench cannot say.** Its numbers come from the recordings the rule was designed on, so they flatter it; a new recording is the first independent look. The typing between two recorded stays is not in the file: the bench lets an app start with the numbers of its last recorded stay, the phone will have those of the last typing in that app. A word behind a moved cursor is taken for the start of a sentence; the keyboard reads the text in front of the cursor instead.
