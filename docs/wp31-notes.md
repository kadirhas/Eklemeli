# 0.21.1: two fixes from a test on the phone

On 2026-12-25 the owner typed hard sentences to a chat app on 0.21.0, on that app's suggestion, and gave the recording and the chat. Two things they named there are defects, fixed in 0.21.1. No word of the recording is in this note; the examples are made up.

## A longer form tapped for the only word of a box

**What was seen.** A form tapped on the bar, then a longer form of it tapped right away, and the box came back empty. Three times in that recording, each time with the word as the only text of the box. The same second tap behind other words worked five times of five that day, and in every older recording.

**Cause.** For the second tap `onPickSuffixContinuation` deleted the first form and its space and then wrote the longer form, all in one batch. With the word alone in the box, the box is empty between the two steps. That app's box starts its input over whenever it is empty: the recording shows the same restart after a backspace that emptied it. The longer form then no longer arrives.

**Fix.** The letters both forms begin with stay in the text; only the rest and the space are deleted, and only the rest of the longer form is written (`yapacak ` to `yapacaklar `: the space goes, `lar ` is written; `kitap ` to `kitabı `: `p ` goes, `bı ` is written). The box is never empty. The word before, for what the keyboard learns from the tap, is read as it is while a word is being typed. Where no space follows a tap, the word stays open as a whole as before.

**Tested** with a box in the tests that starts over when a deletion empties it (`startsOverWhenEmptied` in `Shadows.kt`). **Not tested** in the app itself: it is not on the emulator. Only the phone shows whether this was the whole cause.

## One typed word split into several

**What was seen.** At the space HeliBoard's corrector wrote two or three words for one long, correctly typed form that the pack does not know. Twice that day. It has nothing to do with deleting inside the word: the same word was kept once and split once.

**Count** on the six recordings (4,690 words): the space wrote several words for one typed word 3 times, and all 3 were taken back at once. A several-word suggestion tapped on the bar by hand was kept 7 times of 9.

**Fix.** While the pack is on, a correction of the keyboard's own that has a space in it is not written at the space (`SuffixChain.splitsWord`, asked in `Suggest.kt` beside the rule for a dropped apostrophe). The bar offers it as before. Without the pack HeliBoard decides as it always did.

## Also in this version

The engine fix and the emulator's list that waited on `main` since package 29 (`docs/wp29-notes.md`).

## Counted the same day, not built

- **A letter missing or one too many.** 69 words on the six recordings that are no word, that nothing fixed, and for which the bar showed a word one letter longer, one shorter or with two letters swapped. The owner marked each: 14 slips, 36 meant as typed, 9 meant as something else, 11 not to be told without the sentence. For a missing letter 6 slips stand against 24 right words, for one too many 3 against 12. No rule.
- **Two letters swapped.** 5 slips, no right word, 2 open. A rule is possible but small (5 to 7 words in 4,690), and the count only saw swaps the bar happened to show. To be counted on the bench against the word lists before anything is built.
