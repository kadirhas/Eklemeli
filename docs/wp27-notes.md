# Package 27 notes: a correction that changes no letter (version 0.20.0)

The owner chose this package on 2026-12-24 from the count of corrections that are taken back, and said to go on building while away. The design (7.26) changed twice under the numbers. The owner read the report of it the same evening and said to merge and release: 0.20.0.

## What was found

Unit: the four recordings of 2026-12-06 to 2026-12-21, read by scripts outside the repository; counts and labels only, no word of a recording.

The count of 2026-12-24 (657 corrections at the space, 90 taken back) named three small groups that held most of the keyboard's own mistakes: a mark on a letter only, HeliBoard against the engine's first candidate, and a word written all in capitals. Case by case they are 65 word lines in 3,755, all written by HeliBoard's own corrector, and one cause runs through them:

- A short word is typed with one wrong key. Two letters in 19 of the 36 capitals cases, three in 16.
- HeliBoard looks the letters up in the lists of every enabled language without looking at capitals or marks, and finds the same letters as an abbreviation or as a word of another language with a mark. Every capitals form is an entry of one of the keyboard's own lists.
- No shift key was touched in any of the 36, and it is not the Turkish capital rule.
- The word the owner ended with was the typed letters with one letter replaced in 26 of the 37 that could be followed, by a neighbouring key in all 22 where the touch could be read, and one of a language's 100 commonest words in 19.

Version 0.19.0 still does it. On the emulator, with made-up text and every key touched in its middle: `i am tc ` gave `I am TC `, `the dor is ` gave `The dör is `.

## The rule, and what it does

Design 7.26: where HeliBoard's correction only respells the typed letters (capitals, or a mark), the engine's fix is written if the space's conditions allow it, else the next suggestion under the rule of 7.20. Where neither is written, the respelling is written as before.

Unit for the table: the whole words the bench follows, 3,449; 57 of them have such a correction, 55 could be tied to their word line. Each was followed to the word that stood at its place in the end.

| What the owner did with the 55 | Words |
|---|---|
| Kept the respelling | 17 |
| Took it back, and nothing stood there in the end | 7 |
| Took it back, the typed letters were meant | 1 |
| Took it back, another word was meant | 30 |

| Under the rule | Words |
|---|---|
| Changed in all | 13 |
| Now the word the owner ended with | 9 (4 by the engine's fix, 5 by the next suggestion) |
| Kept before, now changed | 2 |
| Nothing stood there in the end | 2 |
| Left as before | 42 |

The 2 that break: one word the owner kept in capitals in a sentence where the engine had a fix of its own, and one kept with a mark where the next suggestion scored.

## Measured and not built

| Variant | Further words changed | Right | Broken | Wrong before and after | Nothing in the end |
|---|---|---|---|---|---|
| The typed letters stay where nothing better is found | 42 | 1 | 15 | 21 | 5 |
| Every correction of HeliBoard's yields to the engine's fix | 7 | 3 | 2 | 2 | 0 |

A third variant asks less instead of more: the rule only where the sentence's language (7.22) does not spell the word so. It changes 4 words instead of 13: 2 right, 0 broken, 2 with nothing in the end.

The first row was the first design, and the reason it fell is worth keeping: taking the capitals away does not give the owner the word. Behind 21 of these corrections stands a typo that no rule fixes, and it has to be fixed by hand whether it shows in capitals or not; and 15 words were wanted in capitals.

## What is left

The 21, and the two-letter words in general: one neighbouring key wrong, the meant word among the commonest of its language. The rule of 7.20 starts at three letters and is not asked in a Turkish sentence; the engine does not fix a word that short. It is its own package.

A first sketch of such a rule was counted on the recordings the same day, outside the repository and by a helper whose numbers were not checked a second time. Unit: one word line; 3,755 in all, 1,845 of them with 2 to 4 letters. The rule: the typed letters are no word of the sentence's language, a word of that language's list is one neighbouring key away, and the touch lay at least 15% of the way towards that key. Asked only where the phone wrote no other word (126 lines), it writes 41 to 76 words over the settings tried: 26 to 42 become the word the owner ended with, 5 to 12 that were kept are changed. The gain is in words of two and three letters; four letters give none. Without the touch condition it breaks as many as it fixes. The rule's shape was read off the same recordings, so these are upper estimates.

## The guard for an abbreviation that was meant

Found on the emulator, not on the recordings. Built without it, the made-up `i will trt ` with every key touched in its middle gave `I will try `, and `trt izle ` at the start of a box gave `Try izle `; 0.19.0 writes `TRT`. The cause is the rule of 7.20 itself: for letters that are no entry of any list it reads a wrong key touched in its middle (about 104 points) for a common word, and `try` is counted 133. Behind a respelling the letters are an entry of a list, so the score must reach 60 there (`FixRule.respellingFloor`): a key touched in its middle is then read only for a word counted 164 or more.

On the recordings (unit and following as above) the rule with the floor behind a respelling at 0, 10, 20, 40 and 60 writes the same 13 words: 9 right, 2 broken, 2 with nothing in the end. At 80 one right word is lost. The floor does not tell the 2 broken from the 9: it only protects what the recordings hardly hold, an abbreviation typed precisely next to a common word.

## How the numbers were made

- The bench (`suffix-engine/replay.sh <recording>`) has a block "The keyboard's own correction, against "as 0.19.0"" with the rule and the three variants as rows. It reads what was meant from the first thing the owner did after a word. Several of these words were typed a second time, corrected the same way again and only then fixed, so that block counts the rule as breaking them: it says 1 newly right and 8 newly broken over the four recordings.
- The table above follows each word to what stood at its place in the end: a script outside the repository asks the bench's classes what each rule writes for each word, ties the word to its `word` line by session, typed letters and written word, and walks the deletions and retypings after it. One of the 14 words the rule changes could not be tied.
- The sentence's language for the third variant: the reading of 7.22 run over the written words of each file from its start (`SentenceLists`), the recorded language where a file has one.

## On a new recording

A keyboard of 0.20.0 names the correction on the engine line of a word where it was of this kind (`"respelled":"TC"`). Together with the fields that were there before, three cases can be counted: `mayWrite` true (the engine's fix was written), `suggestion.writes` true (the next suggestion was), neither (the respelling was written). Whether the owner then kept the word is read as for any other word.

## Tests

Each failed before its change, except where said.

- Engine: `StockRuleTest` (6), `SpaceRuleTest` (`theKeyboardsOwnCorrectionYieldsToAFixForLettersThatAreNoWord`).
- Bench: `ReplayTest` (the rule on made-up words: the next suggestion behind capitals and behind a mark, the engine's fix, a respelling that stays, a correction to another word that does not yield, the three rows, the rule of a version, two lines of 0.20.0 reproduced), `ReplayReportTest` (the block and its rows). `SentenceListsTest` (4) was written after its code.
- Keyboard: `SuggestTest` (5 new: 3 failed before the change; the 2 that say what stays passed before and after), `RecordingLinesTest` (the field).
- The guard: `FirstSuggestionTest` (`behindARespellingAKeyHitInItsMiddleIsReadForTheCommonestWordsOnly`), `ReplayTest` (`behindARespellingAKeyHitInItsMiddleKeepsTheRespelling`), `SuggestTest` (`an abbreviation typed on the middles of its keys keeps its capitals beside a common word`). The last two passed at first because their made-up word was counted too low to be written under any rule; with a word counted 150 they failed for the right reason, then passed.
- The recording's field as a word, after the review: the two `ReplayTest` lines of 0.20.0 asked for what the rule of 0.19.0 writes and failed (`what` and the engine's fix instead of the capitals) before the bench read the word from the line.

Run on the branch's last state: engine and bench 868 tests, 0 failures; the keyboard's classes listed below.

## The review

An independent reader of the two first commits, reading only. No defect in the keyboard's path.

- Important, fixed: once a respelling had yielded, a recording of 0.20.0 did not say which word the keyboard would have written, so the row "as 0.19.0" of the bench wrote what 0.20.0 wrote and the block could not judge the rule on the very recording that is to be its first independent look. The engine line now names the word, and the bench takes it.
- The reader's arithmetic that a key touched in its middle is read for a common word behind a respelling was confirmed on the emulator and became the guard above.
- Stale comments, fixed.
- Left for later, all on rows of the bench that no keyboard asks under or on recordings that do not exist yet: the shortcut "the phone did not ask" compares whole rules, so on a recording of 0.14 to 0.19 the rows of this block ask the bar where the row "as 0.19.0" does not; the row "by sentence" does not find a word with an automatic first capital in its list; the row "else typed" writes the typed letters where the engine's fix equals the respelling.
- Not judged by the reader, and not measured here: how often, on a keyboard without Turkish letters, an engine fix that is not a restore now takes the place of a respelling with a mark that was right; how often the keyboard's list has a word of the pack's language right behind a respelling (the rule then writes the respelling; the made-up `dor` touched towards `f` did so on the emulator).
