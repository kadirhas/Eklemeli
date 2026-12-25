# 0.21.2: two neighbouring letters in the wrong order, and a name typed with its mark

Built on 2026-12-25 at the owner's word, after the count of the sixth recording (`docs/wp31-notes.md`) and a line of the emulator's list. The design is section 7.29. No word of a recording is in this note; the examples are made up.

## The rule for two letters in the wrong order

**What it does.** `geliyroum` and a space give `geliyorum`. The letters must be no word of any enabled language and nothing the engine reads; no other rule and no correction of HeliBoard's may write another word; the bar must go by Turkish; and turning one pair of neighbours must give exactly one word that the Turkish list counts 100 times or more. One backspace takes it back and the letters are left alone afterwards.

**How it was counted.** The bench replayed all six recordings (about 4,700 words) with the rule as a row of its own (`swapped letters`). The rule writes 5 words: 3 the owner had then corrected by hand to exactly that word, 1 stayed and was marked as a slip by the owner in the count of 2026-12-25, 1 stayed and is not marked. No word that was kept and known to be meant is changed.

**How to read the bench's table.** It shows `0+0` newly right and `2` newly broken for the rule. Both come from how the bench knows what was meant: a word that was kept counts as meant, so the two kept words are "broken" although one is a marked slip; and a word corrected by hand in a later step has no known meant word, so the three gains do not show. The five were checked one by one with a print that names no letters (source of the engine's answer, length, capital, the turned word's count).

**One thing the first replay showed.** Two of the three hand-fixed words were not written at first. Both began with a capital, and for letters with a capital the engine also searches the names a key away. It had found a name it was not sure enough to write, and the rule had taken that as "the engine knows these letters". It now takes only a name the letters are with no letter changed (`SwappedLetters.engineKnows`).

**Cheap on the phone.** The keyboard asks the pack for the turned words first. Most unknown letters have none, and then no word list is asked and nothing else is computed. (The first version asked the lists for every unknown word; the made-up recordings of the tests showed it as one more question per word.)

**On the emulator** (Turkish keys with English and Swedish added, the recording build, so that each word's line says who wrote it): twelve made-up forms with one pair turned all came out as the word. HeliBoard's own corrector wrote seven of them (`geliyroum`, `bilmiyroum`, `söyleyecğeim`), the new rule the five it left (`yapamıyroum`, `görüşüürz`, `yapacaklarımzı`, `düşünüyroum`, `gelemeyecğeim`). The rule fills in where the corrector's list ends; it does not replace it. One backspace took `düşünüyorum` back, the letters were marked, and they stayed the next time, with a capital too. In an English sentence `yapamıyroum` stayed.

A trap for whoever writes the next list: a line that comes out right says nothing about which rule wrote it. Two of the first example lines were HeliBoard's own corrections, and one of them was written again after a backspace, as HeliBoard does (it trusts a word once it was kept twice). That looked like a defect of the new rule until the recording build named the writer.

**After the review.** An independent reader found no defect in the wiring and three cases the rule should leave, all closed before the release, each with a test that fails without it:

- `canmı`, the question word written without its space, is one turned pair from `canım`. Letters that end in the question word behind a word of the pack stay.
- A rare word of the pack about which the engine says nothing was no word to the rule. Where the pack has the typed letters, the turned word must be there 1,000 times as often.
- The rule was asked behind a correction of HeliBoard's that only respells the letters. That correction now stands.

The five words of the count come out the same after these.

**To know on the phone.**

- A name no list has, typed with a capital in a Turkish sentence, whose letters with one pair turned are a common Turkish word, is written as that word the first time. One backspace, and it stays from then on.
- The rule does nothing in an English or Swedish sentence. HeliBoard's corrector turns the common English pairs itself.
- A pair turned in a word with a second slip stays as typed.

## A name typed with its mark

**What was seen.** The emulator's names list has `Ankara'ya` twice and then `Ankara'da`, typed with capital and apostrophe. The last came out as `Ankara'ya`. The note of package 29 put it down to a busy computer; it is a defect that reproduces from a clean keyboard, in 0.21.0 as well.

**Cause.** HeliBoard's corrector learns what the user writes. Two written `Ankara'ya` made that form strong enough to be written for `Ankara'da`: for the corrector the two differ in one letter. Eklemeli blocks a correction that drops the mark or splits the word, and it kept a typed name form once a correction of it had been taken back, but not the first time.

**Fix.** A name of the pack, the mark, and a complete chain behind it: kept as typed (`PersonalEngine.keepsAsTyped`). The capital is still added for `ankara'da`. Letters behind the mark that are no chain (`Ankara'yx`) are left to the corrector as before.

**How often.** On the six recordings 11 words were typed with an apostrophe; none was changed. The owner never met this; the list did.

## Checked

- **Tests.** Engine and bench 958 tests, none failing. The keyboard's classes: `SuggestTest` 108, `SuffixChainTest` 78, `SuffixBarTest` 47, `RecordingTest` 130, `RecordingLinesTest` 22, `KeyboardPagesTest` 4, `KeyboardLettersTest` 15, `InputLogicTest` 304 with the one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- **The bench on the six recordings.** It answers the recorded lines as before the change (for example 4,822 of 4,825 on the first file and 1,146 of 1,149 on the sixth, the same numbers as before), and the rule writes the 5 words named above.
- **The emulator, everything** (`sweep.py`, the release build of 0.21.2, about two hours): all 732 lines of the ten lists as the baseline, among them the `Ankara'da` line as the baseline had hoped for; the 9 new lines at the end of `suggestion-list.txt` as written there, and taken into the baseline.
- **The build.** Debug, signed release and recording files; the normal file has no recorder, the certificate is the one of every release, version code 35.

## Not built

A missing or an extra letter (14 slips against 36 right words in the owner's marks); a turned pair towards an English or Swedish word; letters that are not neighbours.
