# 0.22.0: a space after every tap, whatever the word

Built on 2026-12-28 from the owner's word of 2026-12-27 and design section 7.30. No word of a recording is in this note; the examples are made up, and the long Turkish word is the one of the owner's report.

## What was wrong

Since 0.13.0 a word tapped on the bar gets its space at once (7.19). That was built for the taps Eklemeli writes itself: a form of the pack, a word the user taught, a word the pack knows. Every other tapped word went through HeliBoard's own pick. HeliBoard does not write the space there: it owes it, and writes it with the next letter. On the screen the tap seemed to have left its space out.

Counted on the recordings of December that were made on 0.13.0 or later (2,143 words, 249 taps, a session that is in two files counted once): 120 taps were Eklemeli's own, 118 of them with the space; 129 were HeliBoard's, all with the space owed. Eight of the 129 were entries of several words. After the 129 came a letter 47 times, nothing more in that box 45 times, a mark such as a comma 16 times, a backspace 8 times, something else 13 times.

## The change

`InputLogic.onPickSuggestionManually`, HeliBoard's pick: at its end the space is written at once and marked as the space behind a tap of the chain is (`mChainFormBeforeSpace`, `mChainCursorAfterSpace`, `mChainFormUsuallyEnds`, the space state "weak"). Everything that follows such a space was there since 0.13.0 and now holds for these words too: a typed space is the one already there and a second makes a dot, a comma or a dot takes the space and gets its own, an Enter that starts a new line leaves none, a backspace takes the space and opens the word, and where the engine reads endings onto the word the bar offers them and a tap on one replaces the word and its space.

The condition for the space is one function for both kinds of tap now (`tapGetsItsSpace`): HeliBoard's own rule for automatic spaces, a language that has spaces, no space or mark behind the cursor, not an address.

**Which taps do not change.** An emoji or a mark tapped on the bar; an app's own completion; a word that replaces the one under the cursor; a word that replaces a swiped word; a tap with HeliBoard's switch "Autospace after picking a suggestion" off.

## The builder's calls

- **Only while the pack's language is typed.** The space at once is asked of `SuffixChain.isActiveFor`, as the rule for chain taps is: without Turkish among the keyboard's languages, or with "Suffix suggestions" off, a tap is HeliBoard's as it was. A keyboard set to English alone keeps the owed space. The design had not said this; HeliBoard's own tests for its pick stay as they were because of it.
- **An entry that replaces more than the typed letters keeps the owed space.** HeliBoard offers such entries around a word with a digit in it (`SuggestedWordInfo.wordToReplace`). It deletes the longer text in the box itself, without counting the letters it took, so right after it the keyboard's idea of where the cursor is is wrong; a space marked there could not be found again. Rare, and as before.
- **The bar behind these words is narrower than behind a word of the chain** (after the review, see below). In a sentence of another language, and behind a word with a capital inside, it is HeliBoard's guesses. In a Turkish sentence it is two endings and a guess: a word tapped whole is taken as a word that ended, whatever the table of learned words says (`mChainFormUsuallyEnds` is set true, `usuallyEndsAfter` is not asked).
- **A deleted space is counted for these words as well.** Behind a tap of the chain, a space that is deleted and typed over is counted for the form (`PersonalEngine.spaceWasWrong`). Read from the code: the count only moves the share of uses that end at the form (`endShare`), which only `usuallyEndsAfter` asks, which only decides whether the bar behind a later tap of that form shows two or three longer forms. It teaches no word and no stem and changes no suggestion or correction. For a foreign word the engine reads with Turkish endings it is wanted. For a word the pack does not know it leaves one line with a count in the table of learned words, and nothing reads it.
- **A word opened again by the backspace counts as a tapped form that stayed open,** as in 7.19: letters typed onto it are read like a word being typed. On the emulator an English word opened that way and given an `s` that makes no word was corrected back at the space, as it would be when typed whole.
- **The README is not changed.** Its sentence already says that the keyboard writes the space after every tap.
- **The bench was not run on the recordings.** The engine is unchanged. The bench's reader of places (`NextPlaces`) learned the new space (see the review); no recording made before 0.22.0 has such a line, so they read as before.

## Tests

`InputLogicTest`, 338 tests (320 before): a word of another language, a word nobody knows and an entry of several words get the space; a tap behind another tap's space and a tap with a space still owed leave one space; a comma, two spaces, Enter; an address, a space behind the cursor, an emoji, the switch off, the cursor inside a word, no Turkish on the keyboard: as before; the recorder's line. Behind the space: a backspace opens the word, a held backspace deletes cleanly (also in a box that takes the mark off the word), nothing is taught for a word nobody knows, the bar's longer forms in a Turkish sentence and none in an English one, a word of the chain tapped next. Four older tests that expected the owed space on a Turkish keyboard were rewritten to the new rule.

The nine tests for what lies behind the space passed without a further change to the keyboard. That they can fail was shown once by removing the three marks: four of them failed.

Run one class at a time: three classes started in one command froze, as the whole suite does. The other 23 classes pass. `insertLetterIntoWordHangulFails` is HeliBoard's known failure.

The tests' stand-in for a text box got one line: a deletion that reaches in front of the marked word leaves an empty mark where it ended. It threw before, and no test had used that path.

## On the emulator

Typed with the signed build of 0.22.0, the keyboard set to Turkish and English.

By hand, each from a clean start:

| Typed | In the box |
|---|---|
| `this is a beau`, the left word tapped | `This is a beauty ` (the space at once) |
| then `x` | `This is a beauty x` |
| then a comma | `This is a beauty, ` |
| then a backspace | `This is a beauty`, the word open again |
| then a backspace, `s`, a space | `This is a beautiful ` (the open word is corrected like a typed one) |
| `bugün yaptıracaklarımızdand`, the middle entry (three words) tapped | `Bugün yaptıracak karışmış dans ` (the space at once) |
| then `a` / a comma / a backspace / a space / two spaces | `… dans a` / `… dans, ` / `… dans` / one space / `… dans. ` |

The lists (`sweep.py`, all ten): the 747 earlier lines came out as the baseline. Nine lines are new at the end of `space-list.txt` (756 lines now) and were added to the baseline: the taps above with what follows them. They stand last because a tap teaches the keyboard the tapped word, which moves it in the bar for the lines after it; for the same reason the first of the Turkish lines writes another entry than the four after it.

One of the nine did not come out the same in every run. `this_is_a_beauL,` wrote `This is a beautiful, ` in two runs of a build before the review's fixes and `This is a beauty, ` in two runs of 0.22.0 itself. Both are the tapped word with the comma and one space, which is what the line is for; which of the two words stood in the left place is the bar's order after two earlier taps on `beauty`. The cause of the difference was not found (the fixes changed nothing that teaches a word, so the time the bar had before the tap is the likelier reason). The list says so above the lines. The eight others came out the same in all four runs.

In the first of the two earlier runs one old line (a tap of the chain and two spaces) wrote two spaces where the baseline has a dot, while the computer was busy. It came out as the baseline in the three runs after it.

## The review

One independent reader went through the whole branch with the design and the plan. No crash, no double space, no lost space and no wrong deletion for any kind of tapped text (several words, a mark at the end, a capital, an emoji's two-part letters, an address, a swipe after the tap). Fixed from it, each with a test that failed first:

- **Turkish look-alikes on the bar.** The engine answers for any letters. Behind English `is` in an English sentence the bar held `iste` and `istiyor` in place of two of HeliBoard's guesses, and a tap on `iste` replaced `is`. Behind HeliBoard's tapped word the endings are now shown, and a tap on one goes on with the word, only while the sentence is read as Turkish (`InputLogic.longerFormsFollowTheTap`).
- **A correction's forms on the bar.** Behind letters with a wrong key, tapped to keep them, the bar held the forms of the corrected word. An answer for other letters than the tapped ones is no longer taken for longer forms (`SuffixBar.barAfterAutomaticSpace`), behind any tap.
- **No guess in sight.** Behind such a word three endings took all three places. Now two and a guess.
- **A capital inside a word.** The engine writes its forms in small letters with the first capital or all capitals of what was typed, so behind a brand's name the bar offered it in small letters. Behind a word with a capital inside the bar is HeliBoard's guesses.
- **An apostrophe or a hyphen.** HeliBoard never wrote its owed space in front of a mark that joins words: `hello` tapped and `'s` typed gave `hello's`. With the space written at once it gave `hello 's`. Such a mark typed right behind the space of HeliBoard's tapped word now takes the space. Behind a tap of the chain nothing changes: there the mark has stood behind the space since 0.13.0 (`Ankara 'da`; the bar offers the name's forms), and making the two alike is one line and the owner's call.
- **Four tests that tested nothing.** They set the text after the language, and a new text box falls back to the default layout in the test service, so they ran without Turkish and passed for that reason. The text is set first now and each asserts that Turkish is typed.
- **Two sentences of the changelog** that the code did not bear out (HeliBoard's switch, Enter).
- **The bench.** `NextPlaces` took the space of a tap only from a `pick` line that says `open`. A HeliBoard pick writes `open` false and a `word` line without a separator; with a backspace behind it the word before was counted as taken back. Now the space of such a tap is read (`cli` tests: 339).

**Left as it is, at the owner's word (2026-12-28).** Two points were put to the owner with a count on the same recordings (247 taps with a space written or owed):

- An Enter key that searches or sends hands the text over with the tap's space at its end; only an Enter that starts a line takes it. The same has held for taps of the chain since 0.13.0. Counted: the Enter key was pressed 5 times in all, 3 of them for a new line, and never an Enter with an action right after a tap. 54 taps were the last thing before the box changed, each time through the app's own button, where the keyboard is not asked before the app takes the text. Taking the space off before the Enter's action would have changed none of the 247.
- An apostrophe typed behind a tap of the chain stands behind the space (`Ankara 'da`). Counted: an apostrophe was typed 9 times, 7 of them inside a word being typed and none right after a tap or after a tap and a backspace; no hyphen was typed.

Both stay as built. They are worth a second look with the first recording made on 0.22.0.

**Smaller points, not changed:** with "Autospace after punctuation" off a comma behind these taps gets no space; a word opened again by the backspace shows the alternatives stored at the tap; "Shift removes autospace" does not act behind these taps; the two news texts do not say "while Turkish is one of the keyboard's languages"; no test for a tap that replaces a swiped word. Older than this version: an entry that replaces more than the typed letters and whose word the pack knows leaves the text in front.
