# Work package 8 notes: the corrections the keyboard missed

Date: 2026-12-06, numbers counted again on 2026-12-07 after the review of the branch. Design: section 7.13 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan of the first half: `docs/superpowers/plans/2026-12-06-wp8-bench-and-engine.md`.

This is the first half: everything on the PC. The app behaves as in 0.7.1; nothing is released.

All numbers below come from the first real recording (version 0.7.1, 2026-12-04 to 12-06). No word of it is in this file: the examples are made up.

## The replay bench

`suffix-engine/replay.sh <recording> [<recording> ...]` replays a recording through the engine's own code, with the pack the app ships, and prints counts. It writes no file and prints no typed text. The recording stays where its owner keeps it, outside this repository.

**Shared code.** The reading of key rectangles and touch points (`KeyGrid`) and the conditions under which the space writes the engine's fix (`SpaceRule`) now live in the engine module. The app calls them through thin wrappers, the bench calls them with the recorded keys, taps and facts.

**What it reads.**

| | |
|---|---|
| Sessions | 26 |
| Keys | 6,588 |
| Words ended by a separator | 1,033 |
| Taps on the bar | 100 |
| Cases | 989 |
| of them whole words | 935 |
| of them rebuilt words | 46 |
| of them taps on a longer form | 8 |
| Words left out: not typed key by key | 110 |
| Digits before a first letter (never part of a word) | 7 |

- A *whole word* is a word that reached its end, or a tap on the bar that changes the typed letters by one of the kinds of mistake. It is scored on what the space would write.
- A *rebuilt word* has one run of backspace inside it: the owner saw the slip before the end. The bench puts the word together as it would have reached the space (`gömder`, four letters deleted, then `nderdim` typed, is replayed as `gömderdim`, meant as `gönderdim`). The phone never had this word, so only the engine is asked. These count as support.
- A *tap on a longer form* of correctly typed letters is there for the cost side: a fix shown at that moment would disturb the bar.
- Of the 110 words left out, 91 are words the owner went back into after they had ended (the keyboard reopens such a word without touch points), 11 follow a moved cursor, a new field or text from elsewhere, 5 are tapped forms reopened by deleting their automatic space, 2 are the typed letters that came back after a fix was taken back, 1 did not match the keys seen.

**What was meant** is read from what the owner did next:

1. kept as the keyboard wrote it: that word;
2. a fix taken back: the typed letters;
3. a run of backspace right after the word that deletes more than the separator: the word that stood there in the end, if the difference is one of the kinds (a wrong neighbouring key in up to three places, a digit for a letter under it, a Turkish letter for its partner, one letter missing or too many, alone or with one wrong neighbouring key). Otherwise the word counts as reworded: 15 of the 935;
4. a tap on the bar that changes the typed letters by one of the kinds: the tapped word;
5. only the separator deleted and then a tap on the bar that does not go on with the word and differs from it by one of the kinds: the tapped word. Found by the review of the branch; before it, 4 such typos counted as typed right.

Not covered: a word put right after the cursor was moved back into it. Its first writing counts as typed right, and what was typed after the move is left out. The recording has 11 words typed after a moved cursor, a new field or text from elsewhere, so this is a handful at most.

A word that differs from what was written only in capitals (`İyi`, `iyi`, `Iyi`) counts as the same word.

**What the bench cannot know.**

- The keyboard's own corrector does not run on the PC. Where the recording says its correction would be written, that word is taken from the file under every rule.
- "Is this a word of another enabled language" is answered by the recording only for letters that were typed: 2,609 different strings. While it searches, the engine also asks about the starts of a word, and a rebuilt word was never typed as such. For those strings the bench asks the keyboard's own dictionaries of the other languages the recording names (English and Swedish), read from the files the app ships (`DictWords`, `replay.sh` passes their folder). The recording's own answer always comes first. On all 2,609 strings the recording answers, the lists give the same answer. Without the lists 453 of the 4,825 `engine` lines, 115 of the 935 whole words and 21 of the 46 rebuilt words could not be decided; with them all can. Under today's rule the answer for 137 of the 989 cases rests on a list.
- The table of the owner's learned words is not in a recording. The bench starts with an empty one and follows what the recording says was learned and taken back.

## The proof

Before any new rule is judged, the bench has to give the phone's own answers under today's rule. Every `engine` line of the recording was answered again:

| | Lines |
|---|---|
| `engine` lines | 4,825 |
| can be decided (the file, or for 453 of them a word list, answers everything the engine asks) | 4,825 |
| of them the bench agrees with the phone, in the fix and in "the space may write it" | 4,822 (99.9%) |
| lines where the file or the bench names a fix | 234 |
| of them agree | 231 (98.7%) |

The three lines that disagree have a candidate that neither the pack nor the bench's table knows: a word the owner had taught the phone before the recording began. No disagreement is unexplained. The limit of the design was 2 in 100 of the lines with a fix without a named cause.

The `engine` lines say what the engine answered. What the space then wrote is compared as well: 879 of the 935 whole words ended at a separator, so the recording holds what the phone wrote for them (the other 56 are taps on the bar). Under today's rule the bench writes the same word for 879 of the 879.

Without the word lists the same proof covers 4,372 lines, of which 4,370 agree, and 108 lines with a fix, of which 106 agree (98.1%). The 453 lines that only a list makes decidable therefore agree with the phone but for one, which is of the same cause.

## Known misses under today's rule

A *known miss* is a word the owner meant as another word than its typed letters and that today's rule does not write.

| Whole words, of 935 | |
|---|---|
| meant as another word | 246 |
| of them written as meant today (the keyboard's own corrector included) | 205 |
| of them written as a third word | 1 |
| of them left as typed | 37 |
| of them undecidable: the bench does not give the phone's answer for the word | 3 |
| typed right | 674 |
| of them kept | 662 |
| of them changed by a fix | 12 |
| unclear (reworded) | 15 |

Of the 46 rebuilt words the engine names the meant word for 3 and nothing for 43.

What held the meant word back is the first condition that applies, in the order of the columns.

| Whole words | Known misses | Bar in another language | Under three letters | Read as another language | A word as typed | Not among the fixes | Under the floor |
|---|---|---|---|---|---|---|---|
| A neighbouring key | 20 | 9 | 3 | 4 | 1 | 2 | 1 |
| A digit for a letter | 12 | 4 | 0 | 0 | 0 | 8 | 0 |
| A letter for its Turkish partner | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| A letter missing | 3 | 1 | 1 | 0 | 1 | 0 | 0 |
| A letter too many | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| A letter missing and a neighbouring key | 1 | 0 | 0 | 0 | 0 | 1 | 0 |
| In all | 38 | 16 | 4 | 4 | 2 | 11 | 1 |

| Rebuilt words | Known misses | Bar in another language | Under three letters | Read as another language | A word as typed | Not among the fixes | Under the floor |
|---|---|---|---|---|---|---|---|
| A neighbouring key | 10 | 5 | 0 | 1 | 0 | 1 | 3 |
| A digit for a letter | 2 | 0 | 1 | 0 | 0 | 1 | 0 |
| A letter missing | 2 | 0 | 1 | 0 | 1 | 0 | 0 |
| A letter too many | 18 | 7 | 0 | 0 | 1 | 10 | 0 |
| A letter missing and a neighbouring key | 1 | 1 | 0 | 0 | 0 | 0 | 0 |
| A letter too many and a neighbouring key | 10 | 4 | 0 | 0 | 0 | 6 | 0 |
| In all | 43 | 17 | 2 | 1 | 2 | 18 | 3 |

**The largest column is not the engine's.** Of the 16 whole words and 17 rebuilt words held back because the bar was in another language, 14 and 15 were meant as a word that the English or Swedish word list has and the pack does not: typos in English and Swedish. Of the other 4, 3 are words both a list and the pack have and 1 is a word of the pack only. The engine corrects Turkish only; typos in the other languages are for the keyboard's own corrector of that language, which missed them. Loosening the condition on the bench fixes none of the 33 (below). The `replay` command does not print this count; it was made once with the same word lists.

## The kinds and the conditions, one by one

Every row is a rule that differs from today's in one thing. "Newly right" is whole words plus rebuilt words that the rule gets right and today's rule does not. A whole word is right when the space would write it. A rebuilt word is right when the engine names the meant word as its clear fix: the phone never had that word, so the conditions of the space and the keyboard's own corrector are not replayed for it. Rebuilt words are support, not proof. "Broken" is whole words that end as meant today and not under the rule: right words changed, and typos that today's rule fixes and the rule leaves. No rule disturbed a bar (a fix named at one of the 8 taps on a longer form). The 3 undecidable whole words are the same under every rule and are all in half 0; with the word lists nothing else is undecidable.

The line for switching a kind on has two parts (design 7.13). On the recording: at least three newly right for each one broken, and at least five newly right. "Near the line": one fix more or one break fewer would reach it. And in simulated typing (`taps.sh`): no rise in wrong fixes worth naming. The verdicts of this table are the first part only; the second part is the next section. Half 0 is the 13 sessions with an even number (136 whole words meant as another word, 23 rebuilt words), half 1 the 13 with an odd number (110 and 23).

| Rule | Sessions | Newly right, whole | Newly right, rebuilt | Right words changed | Typos no longer fixed | On the recording |
|---|---|---|---|---|---|---|
| **A digit for a letter under it** | all | 7 | 0 | 2 | 0 | on |
| | half 0 | 4 | 0 | 1 | 0 | near the line |
| | half 1 | 3 | 0 | 1 | 0 | off (under five) |
| **A letter for its Turkish partner**, evidence 0.05, 0.1, 0.2 | all | 0 | 0 | 0 | 0 | off |
| **A letter too many**, evidence 0.025, beside its like 0.1, from 5 letters | all | 0 | 10 | 1 | 0 | on |
| | half 0 | 0 | 3 | 0 | 0 | off (under five) |
| | half 1 | 0 | 7 | 1 | 0 | on |
| **A letter missing**, evidence 0.01, from 5 letters | all | 0 | 0 | 0 | 0 | off |
| **A typo that is a word**, tap 0.3 to 0.8, written 3 to 20 times as often | all | 1 | 0 | 1 | 0 | off |
| | half 0 | 0 | 0 | 0 | 0 | off |
| | half 1 | 1 | 0 | 1 | 0 | off |
| No floor | all | 1 | 3 | 0 | 0 | near the line |
| | half 0 | 1 | 3 | 0 | 0 | near the line |
| | half 1 | 0 | 0 | 0 | 0 | off |
| A reading by spelling alone yields | all | 3 | 1 | 0 | 0 | near the line |
| | half 0 | 2 | 0 | 0 | 0 | off (under five) |
| | half 1 | 1 | 1 | 0 | 0 | off (under five) |
| A fix under a bar in another language | all | 0 | 0 | 0 | 0 | off |
| A fix from two letters | all | 0 | 0 | 0 | 0 | off |
| The keys as the recording shows them | all | 0 | 1 | 0 | 2 | off |
| A digit and a letter too many together | all | 6 | 10 | 3 | 0 | on |
| | half 0 | 4 | 3 | 1 | 0 | on |
| | half 1 | 2 | 7 | 2 | 0 | on |

What the table does not show:

- **A digit.** The rule also writes a third word for one typo that today is left as typed. Of the 12 typos with a digit, 4 stay because the bar was in another language. The 2 right words changed are words with a digit between letters that the owner left standing. Every word of the recording with a digit among its letters, these and the 8 others counted as typed right included, has the digit touched 0.42 to 0.58 row gaps below the middle of its key, as a finger does that aimed at the letter row. The bench cannot tell a typo left standing from a digit that was wanted.
- **A letter too many.** All 10 are rebuilt words: the owner saw the doubled letter and went back, and the engine names the meant word for the letters as they would have stood. Whether the space would then have written it is not replayed (see above). Of 18 rebuilt words with a letter too many it names 6, and of 10 with a letter too many and a wrong neighbouring key 4; 11 of the 28 were typed under a bar in another language. It names another word for 1 rebuilt word, and changes 1 right whole word. There is no whole word among its fixes, and on half 0 alone it stays under five. It passes the first part of the line and fails the second (next section).
- **How the numbers of "a letter too many" were tried.** First numbers: evidence 0.05, beside its like 0.2, a missing letter 0.02, from 5 letters. Tried: from 4 and from 6 letters, all three halved, all three doubled, halved from 4 and from 6, each kind alone. Halved from 5: 3 newly right and 0 broken on half 0, 7 and 1 on half 1. Halved from 4: 8 and 1 on half 1, 3 newly right and 2 broken on half 0. With the first numbers the two kinds together gave 10 newly right and 4 broken, with doubled numbers 11 and 6.
- **A letter missing** fixes nothing and names another word for 2 rebuilt words. It is also the slow one (below).
- **A letter for its partner.** The recording has 3 such typos. The keyboard's own corrector already writes 2 as meant, the third is under a bar in another language. Nothing to measure.
- **A typo that is a word.** Of the 989 cases the pack counts the typed letters of 403 as a word. The rule touches 2 of them, and the same 2 under all twelve settings: one typo fixed and one right word changed. Both have three letters, both were touched more than half a row gap below the middle of the key, and in both the other word is written more than a hundred times as often. No number separates them. Offered and not written: no typo; one right word more with "3 times" and "5 times as often".
- **No floor** also writes a third word for one typo and names another word for one rebuilt word. All its 4 fixes are in half 0. Floors of 0.1 and 0.25 change nothing.
- **A reading by spelling alone**: typed letters that read as a word of another language followed by a Turkish suffix chain, which today stops the fix. With the switch a fix that is clear wins over that reading: 3 whole words and 1 rebuilt word newly right, nothing broken, one short of five.
- **A fix under a bar in another language** fixes none of the 33 and writes a third word for one typo. A word of the pack as typed is still looked at only under a Turkish bar.
- **A fix from two letters.** 4 whole words and 2 rebuilt words have two letters. None is fixed by the length alone, and the rule names another word for 1 rebuilt word.
- **A word as typed** held back 2 whole and 2 rebuilt words: fewer than three, so it got no switch of its own beyond the kind above.

## Simulated typing

`taps.sh` types the test words of the pack with a simulated finger (scatter 0.25) and counts what a rule does to them. It is the second part of the line: a rule that passes the recording must not raise the wrong fixes here.

The full run, about 35 minutes:

| Rule | Typos fixed right | Typos fixed wrong | Typos left | Correct unknown words changed |
|---|---|---|---|---|
| today | 88.5% | 0.3% | 11.2% | 1.1% |
| a digit and a letter too many (0.025, beside its like 0.1, from 5 letters) | 84.2% | 1.1% | 14.7% | 11.9% |

A correct unknown word is a word the pack does not have, typed without a mistake: a name, a new word. One in nine of them changed is not a rise to argue about. Which of the two kinds does it, and whether other numbers avoid it, on every tenth test word (about 5 minutes a run; today's row differs a little from the full run):

| Rule | Typos fixed right | Typos fixed wrong | Correct unknown words changed |
|---|---|---|---|
| today | 85.2% | 0.4% | 1.1% |
| a digit | 85.2% | 0.4% | 1.1% |
| a letter too many, only beside its like, 0.03 | 84.6% | 0.5% | 4.0% |
| a letter too many, only beside its like, 0.1 | 83.4% | 0.6% | 5.3% |
| a letter too many, 0.001 and 0.005 | 84.8% | 0.5% | 4.9% |
| a letter too many, 0.005 and 0.02 | 83.8% | 0.7% | 7.5% |
| a letter too many, 0.025 everywhere | 81.7% | 1.1% | 10.8% |
| a digit and a letter too many, from 7 letters | 82.6% | 0.7% | 10.1% |
| a digit and a letter too many, from 5 letters | 80.5% | 1.2% | 12.0% |

- **A digit** changes nothing here: the simulated finger never types a digit. Simulated typing speaks neither for it nor against it.
- **A letter too many** fails with every number tried. The cheapest variant still changes more than three times as many correct unknown words as today and fixes fewer typos. The engine has no evidence from the touch for a letter too many: its support is one fixed number, and a second one where the letter repeats the letter beside it or is a neighbouring key of it. That cannot tell a doubled letter from a word that has it. Evidence that could: the time between the two touches, which the recording has for every key and the engine does not get. That is a change of the design, not of a number.
- **A reading by spelling alone** cannot be measured here: the test has no words of another language, so its row is today's row.
- **No floor**, in the full run: 89.7% fixed right, 0.4% fixed wrong, and 14.0% of the correct unknown words changed (35.5% of those with three or four letters). Floors of 0.1 and 0.25 change 1.8% and 1.4%.

## Digits by where they sit

| The digit sits | Typos | Written as meant | A third word | Left |
|---|---|---|---|---|
| between letters (`yapı5or`) | 11 | 6 | 1 | 4 |
| after the last letter | 1 | 1 | 0 | 0 |

The two rebuilt words with a digit are not named under the rule either; one of them has two letters.

Two things the review of the branch found and that are now in the rule:

- A digit is read as a letter under it or stays; it is never dropped as "a letter too many" (`yapacak5` meant with its digit would have lost it).
- A digit without a touch point (from the popup of a key, in a reopened word, or touched further than 0.75 key gaps from its key) gives no reading as a letter.

## The picture of the keys

Today the engine reads a touch as a scatter of 0.25 key gaps around the middle of the key. The recording's own taps scatter by 0.29 and sit 0.04 key gaps to the right and 0.03 row gaps above the middle. Under today's rule that picture names one rebuilt word more and leaves 2 typos that today's picture fixes (both in half 1). Today's picture stays.

## The rule that came out

`FixRule.MISSED` is `FixRule.TAPS` with a digit read as a letter under it, and nothing else. On the recording: 7 typos newly right for 2 right words changed, where the 2 are words with a digit the owner left standing. In simulated typing it is today's rule. `FixRule.TAPS` and `TapModel.SPREAD` are untouched, and the app still uses them.

Everything else stays off behind its switch:

| | Why it is off |
|---|---|
| A letter too many | passes the recording (rebuilt words only), fails simulated typing |
| A letter missing | fixes nothing, slow |
| A letter for its Turkish partner | no case to measure |
| A typo that is a word | two cases, one for and one against |
| No floor | near the line on the recording, fails simulated typing |
| A reading by spelling alone yields | one fix short of the line on the recording; simulated typing cannot measure it; the owner's call |
| A bar in another language, two letters, the recording's picture of the keys | fix nothing |

## Time per answer

On the PC, every case asked a second time, of 989 answers per rule:

| Rule | Middle | Slowest |
|---|---|---|
| today | 0.01 ms | 0.8 to 1.4 ms |
| a digit (`FixRule.MISSED`) | 0.01 ms | 0.6 to 1.0 ms |
| a letter too many | 0.01 ms | 0.5 ms |
| a letter missing | 0.01 ms | 1.6 to 2.5 ms |
| a typo that is a word | 0.01 ms | 0.5 ms |

The ranges are the slowest answer in three runs (all sessions and each half). An earlier run of the same table had single answers of 5 to 11 ms for a digit, a typo that is a word and the missing letter; only the missing letter is slower in every run. The words of the recording are short. The review timed 300 long words of the pack: today 0.16 ms in the middle and 5.4 ms at the slowest, a letter too many and a letter missing together 0.98 ms and 6.0 ms. All of this is the PC; the time per key on the phone is not measured.

## What is in the engine and the bench now

- `FixRule` is one set of numbers and switches. With `TAPS` every answer is as in 0.7.1; each kind and each loosened condition is off unless its number or switch is set: `digits`, `mixUpSupport`, `extraSupport` and `extraNearSupport`, `missingSupport`, `lengthChangeFrom`, `wordSupport` and `wordTimes`, `otherSentences`, `spellingYields`, `shortest`.
- An answer says which kinds of change a fix made (`Fix.changes`), and for typed letters that are a word of the pack, `typedIsWord` with the words it may have been meant as.
- A word the owner took a fix back for can be left alone from then on (`PersonalEngine.leaveAlone`, a line of its own in the table's file; removing the word from the bar ends it).
- The report of the bench: what was read, the proof, the known misses by kind and by what held them, every rule next to today's in all and per kind, digits by where they sit, the time per answer, and with `--cases` one line per known miss without its letters. `--half 0` and `--half 1` count one half of the sessions.
- `taps.sh` lists today's rule, `FixRule.MISSED` and "a letter too many" (0.025, 0.1, from 5 letters) next to the rows it had.

## Left for the keyboard half

- The app still uses `FixRule.TAPS` and the picture without the number row: `KeyGrid.of` is called without digits and partners.
- `Suggest.kt` still refuses any word with a digit and never passes `FixFor.A_WORD`.
- The touch points are not yet handed over for a word the keyboard's dictionaries have, and `inDictionary` is not yet passed.
- `leaveAlone` is not yet called when a fix is taken back.
- A fix with another number of letters is not yet written and taken back in the app's tests.
- The recording does not yet write the kind of a fix, the language of a suggestion that continues the letters, or the dictionaries' answers to the engine.
- The recording does not yet say when a word was put right after the cursor moved back into it; the bench leaves those words out.

## For the owner at the stop

1. Which kinds go into the keyboard. The bench says: a digit for a letter, and nothing else. Its cost is a word with a wanted digit between letters, touched at the lower edge of the number key; the recording has 2 words that may be that or typos left standing.
2. A letter too many is the kind with the most known misses (28 rebuilt words) and cannot be had with the evidence the engine gets today. Giving the engine the time between two touches is a change of the design.
3. How a fix for a typo that is a word is shown. The recording has two such cases, one fixed and one broken whatever the numbers, so it does not decide this.
4. "A reading by spelling alone yields" is one fix short of the line: 4 known misses fixed, no right word changed. Its risk is a foreign word with a Turkish ending, typed right and changed into a Turkish word; simulated typing has no such words, and the 674 right words of the recording were not counted for how many are of that sort. Proposal: off for now, counted again on the next recording.

**Decided by the owner on 2026-12-07:**

1. Into the keyboard goes a digit for a letter, and nothing else.
2. A letter too many stays off.
3. A fix for a typo that is a word is offered on the bar and not written at the space.
4. "A reading by spelling alone yields" stays off until there is more recording.
