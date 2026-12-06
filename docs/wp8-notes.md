# Work package 8 notes: the corrections the keyboard missed

Date: 2026-12-06. Design: section 7.13 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan of the first half: `docs/superpowers/plans/2026-12-06-wp8-bench-and-engine.md`.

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
4. a tap on the bar that changes the typed letters by one of the kinds: the tapped word.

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

Without the word lists the same proof covers 4,372 lines, of which 4,370 agree, and 108 lines with a fix, of which 106 agree (98.1%). The 453 lines that only a list makes decidable therefore agree with the phone but for one, which is of the same cause.
