# 0.21.3: swapped letters over a word of another language with an ending, and the recorder in Duolingo

Built on 2026-12-27 after the seventh recording, at the owner's word of that day: count the wider rule, build and release it only if the count speaks for it, and let the recorder start by itself in Duolingo as well. The design is in sections 7.29 and 7.23. No word of a recording is in this note; the examples are made up.

## The seventh recording

770 new words of everyday typing, 721 of them on 0.21.2, most in the Google app and WhatsApp. It is the first independent look at 0.20.0 to 0.21.2.

- Words fixed by hand after the space: 36 of 770 (4.7%). In the fifth recording it was 58 of 746 (7.8%).
- Corrections taken back: 15 of 137 (10.9%; fifth recording 16.7%). Three of the 15 were the keyboard's mistake.
- The rule for short words wrote 7 words and the rule for swapped letters 1; none was taken back.
- The sentence's language was read wrong for 4 of 640 words (0.6%).
- No suffix form was tapped twice and no word was split on 0.21.2, so the two fixes of 0.21.1 cannot be judged from this file.

Two words with a turned pair were fixed by hand to exactly the turned word, and the rule of 0.21.2 had written neither.

## Why the rule had been held

The engine keeps letters as typed when their beginning is a word of another enabled language's list and the rest is a complete Turkish chain: `branchten` is `branch` with `-ten`. Both slips happened to read that way, as `yarnı` reads as English `yarn` with `-ı`. The rule of 0.21.2 stood back wherever the engine keeps the letters, and where the engine keeps them HeliBoard's own correction is not written either. So nothing was asked.

## The change

That one reading no longer holds the rule back.

- **Told apart by asking twice.** The letters are kept as typed with the lists of the other languages, and not kept when no list is asked (`PersonalEngine.keepsBySpellingAlone`). A foreign word the user wrote before, alone or with an ending, is kept without a list, so it stays as before. Every other reason the engine has to keep letters holds as before.
- **A higher floor.** Against such a reading the turned word must be in the pack 1,000 times or more (`FixRule.swappedSpellingCount`); 100 is enough where nobody reads the letters. Whether there are two turned words is still judged at 100: two words mean the letters stay.
- **Everything else as in 0.21.2:** one turned pair, exactly one word, the bar by Turkish, not taken back before, no word of a list.

The bench asks so for a keyboard of 0.21.3 or later, and has a row for it (`swapped letters, over a reading by spelling`).

## The count

The bench replayed all seven recordings (about 5,500 words).

- The engine kept 38 words by spelling alone.
- 4 of them are one turned pair away from a word of the pack.
- The change writes 3 of the 4. Two are the hand-fixed slips of the seventh recording. The third had stayed as typed in the fifth recording; asked about it on 2026-12-25, the owner left open which of two words was meant, one of them the turned word. With the sentence in front of them on 2026-12-27, after the release, they named the turned word: a slip that had stayed. The fourth is a start of a word of the pack, which the rule leaves.
- A floor of 100 in place of 1,000 writes the same 3.

So: 2 right, none known to be wrong, 1 open when it was built; 3 right and none wrong with the owner's mark of the same evening. This is less than the five words a rule of its own was asked to show. It was built because it closes a gap in a rule that had shown them, because both words the owner corrected by hand are among the three, and because no word known to be meant is changed. The bench's own table shows `0+0` for the row: it does not see a word fixed by hand as a gain, and takes the kept word as meant.

## After the review

An independent reader went through both commits. The recorder's change and the wiring had no defect. Two points on the rule:

- **Two turned words.** With the higher floor the bench wrote the more common of two turned words, while the keyboard, which asks the pack first at the usual floor, left the letters. The bench and the keyboard must agree, and two words are two words: the letters stay in both (`overAReadingBySpellingASecondTurnedWordStillMakesTheLettersStay`). None of the three words of the count has a second turned word, so the count stands.
- **A slip that stood once has taught its stem.** The engine learns a foreign stem the first time a word with it is written, and a later correction by hand lowers the word's count but leaves the stem. So the rule writes such a slip the first time it is typed; letters that were left standing on an older version stay from then on. Tried on made-up letters and seen in the recording: each of the five words the engine read this way in the seventh recording was learned at the space and unlearned at the hand fix. The two slips of the count were not known when they were typed (the engine's own line says so), so the count stands for the phone. Whether a hand fix should also forget a stem that only that word taught is a question of its own, not touched here.

## The recorder in Duolingo

The recording file starts a recording by itself in the Google app since 0.17.0. Duolingo (`com.duolingo`) is now the second built-in app. Its text boxes are ordinary text boxes in all seven recordings, the kind the automatic start accepts. A stop there holds until the ring is tapped. The normal file does not change.

## To know on the phone

- A foreign word typed for the first time with a Turkish ending, whose letters with one pair turned are a very common Turkish word, is written as that word: `fromu` becomes `formu`. One backspace, and it stays from then on. Most such words have no turned word at all (`worku`, `partyi`).
- A turned pair that was left standing on an older version has taught its beginning as a word, and stays when it is typed again.
- In Duolingo the red dot now comes by itself. A tap on it stops the recording there until the ring is tapped.

## Checked

- **Tests.** Engine and bench 964 tests, none failing. The keyboard's classes: `SuggestTest` 111 (three new), `KeyboardLettersTest` 15, `RecordingMemoryTest` 13 (one new), and `SuffixChainTest`, `SuffixBarTest`, `RecordingTest`, `RecordingLinesTest`, `RecordingShareTest`, `KeyboardPagesTest` as before; `InputLogicTest` with the one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`). Each new test was seen failing first, and the test for a taught stem fails when the second question is left out.
- **The emulator** (`sweep.py`, the release build of 0.21.3, the quick lists: the rules at the space, short words, suggestions, the sentence's language): all 103 earlier lines as the baseline. Six new lines at the end of `suggestion-list.txt`, taken into the baseline: `yarnı` is written as `yarın` and `fromu` as `formu`; `tornu` (the turned word is in the pack fewer than 1,000 times), `worku` (no turned word), `kilti` (two turned words) and `balkı` stay. `balkı` had been expected to become `balık`: the keyboard's own Turkish list has those letters, and a word of a list stays; the list was wrong, not the keyboard. The other six lists were not typed for this version: the change is asked only at the space.
- **The build.** Debug, signed release and recording files; the normal file has no recorder, the certificate is the one of every release, version code 36.

## Not built

A turned pair in letters that begin a word of the pack; a missing or an extra letter; a turned pair towards an English or Swedish word.
