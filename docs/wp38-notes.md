# 0.23.1: the bar without the wait

Built on 2026-12-29 from the owner's word of the same day and design section 7.32. No word of a recording is in this note.

## Why

The owner asked why they use the bar less than on the keyboard they used before, and named HeliBoard's wait before the bar as a possible reason. A recording shows how long a right guess stood before the next touch (2026-12-28, everyday typing: the bar a median of 118 ms after the space, a key every 153 ms, 38 of 97 right guesses in the middle place under 100 ms). It cannot show whether a bar that stands longer would be looked at. So this version does not argue from a count: it takes the wait away and leaves a switch, and the owner types both ways.

## The change

HeliBoard asks for every refresh of the bar through one timer, 100 ms after the key. In 0.23.0 the order after a key was: the key writes; the text box reports its new cursor to the keyboard a few milliseconds later; the bar is refreshed at 100 ms.

- **The refresh now comes with the box's report.** The timer still runs, as the latest moment. When the box reports a cursor that is where the keyboard expects it (`LatinIME.onUpdateSelection`), it has taken in every key so far, and the waiting refresh is queued at once (`LatinIME.UIHandler.theFieldHasCaughtUp`). It runs after the report has done its own work.
- **The rule** is `BarRefresh.comesWithTheReport(withoutWait, heldKey, backspace, lookAtTheCursor)` (new, `io.github.kadirhas.eklemeli`): true for a letter, a space, a mark, a tap on the bar and a written text while the setting is on. `LatinIME.UIHandler.postUpdateSuggestionStrip(inputStyle, heldKey, backspace)` asks it and remembers the answer until the refresh runs or is cancelled.
- **What keeps the wait:** a backspace, single or held; the refresh that ends a look for the word at the cursor (`InputStyle.RECORRECTION`); `postResumeSuggestions`; every refresh while the setting is off. The number itself (`config_delay_in_milliseconds_to_update_suggestions`, 100) is untouched: the fixes for a held backspace of 0.3.1, 0.4.1 and 0.14.1 lean on that timing.
- **The setting:** `bar_without_wait` (`Settings.PREF_BAR_WITHOUT_WAIT`, default on, `SettingsValues.mBarWithoutWait`), on the text-correction screen behind "Suffix suggestions", shown where suggestions are on. Texts in English, Turkish and Swedish.

## The first build and why it was replaced

The first build posted the refresh with no wait at all (`BarRefresh.delayMs`, 0 ms). The independent review of the branch found that the refresh then runs before the box's report of the same key, and that the refresh can write:

- **A box that takes the mark off the word.** Its report closes the word on the keyboard's side (0.3.1). A refresh before that report still sees the word open; when it changes the underline or the first letter's capital, it writes the word into a box that holds no mark, and the letters stand twice.
- **A box that answers late** (Firefox's address bar, 0.14.1). Asked right after a deletion it gives the text from before it; the keyboard then throws its own right copy away.

Neither was seen on the emulator. In Firefox's address bar, single backspaces and letters at `input tap` pace (two a second) were clean both ways. At typing speed (one script, a key every 150 or 300 ms) the text was garbled with the setting on and off alike: Firefox on this emulator takes 200 to 650 ms to answer, too slow to tell the two apart. Because the order of events had changed for certain and the emulator could not show it harmless, the mechanism was changed so that the order is 0.23.0's again.

## The builder's calls

- **The refresh comes with the box's report, not with no wait at all** (approach D of design 7.32, after the review). Where a box reports late, or not at all, the bar comes at 100 ms as before.
- **Every backspace keeps the wait,** not only a held one. The bar behind a deletion matters least, and deletions are where boxes were seen to answer late.
- **The refresh after a move of the cursor keeps the wait** (`InputStyle.RECORRECTION`): it belongs to the cursor's timing, not to typing.
- **The switch does not depend on "Suffix suggestions".** With both off the keyboard's timing is HeliBoard's.
- **No field in the recording.** The `ms` of a bar line shows the state.
- **Two states, no number to set.**

## Tests

- `BarRefreshTest` (6): a key; a held key; a backspace; the look at the cursor; switched off in every case; the default.
- `InputLogicTest`, "the bar without the wait" (7 new, the test's box reports by hand): the refresh is queued at the report and not before, and a second report brings no second one; a report that is behind the keys brings nothing; a held backspace, a single backspace and the setting off keep the wait; in a box that takes the mark off, the word is closed before the refresh runs and the next letters are written once; after a single backspace in a box that answers late the bar waits until the box has caught up.
- Watched failing first: the rule's tests (the rule did not exist), and the two tests of the single backspace (before the backspace was passed to the rule).
- Green after the change: `InputLogicTest` (349, with HeliBoard's one known failure, `insertLetterIntoWordHangulFails`), `SuggestTest` (121), `SuffixBarTest` (51), `BarRefreshTest` (6).

## On the emulator

Signed APKs of 0.23.1 on a clean package (Turkish with English and Swedish, number row); the typed lines are made up. Times are the `ms` of the recording's bar lines: from the key to the bar's new words.

| Three lines typed slowly (a tap every half second), 137 keys | Setting on | Setting off |
|---|---|---|
| After a letter (117 bars), median | 79 ms | 144 ms |
| After a space (20 bars), median | 136 ms | 159 ms |
| All bars, nine in ten under | 149 ms | 177 ms |

The box held the same text both ways. The first build, in an earlier emulator session, had 70 against 138 ms after a letter and 111 against 134 after a space: the same gain (about 65 ms after a letter, about 23 after a space), so waiting for the report costs nothing that shows here.

**The space gains less than a letter, and why.** A throwaway build of the first mechanism with timing lines (never committed; numbers only) split a refresh into its steps. The search for the words takes a median of 5 ms before a word and 15 to 20 ms while typing. The step before it, `RichInputConnection.getTextAtCursor`, asks the app twice for the text around the cursor, and right behind a space the app answered after a median of 56 ms (32 ms behind a word's first letter, 15 ms later in the word): it is still busy with the word the space just wrote. The old wait covered that. How long an app takes on the phone is not known from the emulator.

**At typing speed** (the same lines by one script, a key about every 190 ms on this emulator) the emulator cannot judge. Under that load a bar took about 165 ms from the key with the setting on and off alike, and about as many letters had their bar before the next key (62 and 65 of 117 with it on in two runs, 69 and 64 with it off). The first build had 95 against 72 in its one run. So on a loaded device, where the app is slow to report, this mechanism gains nothing, and the first one gained some. The phone's recording has to show which case the phone is: bar lines with `ms` well under 100 after a letter mean the report came in time.

**A held backspace.** In the SMS box, a line of 77 characters and a hold of 2.5 seconds, the setting switched in turn: 62 and 57 characters left with it on, 60 and 57 with it off. A longer hold empties the box both ways. In Firefox's address bar with the setting on the hold deletes from the end and writes no word again.

**Keys without a pause.** A ten-letter word and a space five times, 55 taps by one script with 120, 60 and 25 ms between taps: every letter, in order, each time, with the setting on and off. The 55 taps took 7.2, 5.2 and 2.9 seconds with it on and 9.0, 5.4 and 3.1 with it off: the keys are not held up.

**Firefox's address bar, single keys.** A word three times with single backspaces and letters inside it, at two keys a second, setting on: the text is right and the keyboard logged no "cached text out of sync".

**The settings screen** in Turkish shows the switch behind "Ek önerileri"; a tap stores `bar_without_wait` false, a second tap true (looked at with the first build; the screen is unchanged since).

**The lists.** The whole safety net on the final signed release build (`sweep.py run`, twelve lists, 857 made-up lines): every line came out as its baseline. It was typed in two parts on the same day and the same installed build. After the eighth list (299 lines) the run stopped with "the keyboard does not show after a clean start"; a second emulator of another session had started twenty minutes before and the machine was heavily loaded, the keyboard's log held no crash, and by hand the keyboard came up at once. The remaining four lists (558 lines) were then typed with `--only` and compared with `sweep.py compare` over the whole folder. An earlier sweep on the first build was stopped after about 60 lines when the mechanism had to change; it is no result.

## The review

One independent review of the whole branch, of the first build. No critical finding; three important ones, all answered by the change of mechanism above or by a measurement:

1. **The refresh ran before the box's report and can write.** Answered by the change: the order is 0.23.0's again, and a backspace keeps the wait.
2. **The green tests never ran the new order.** With the change the tests' order (report, then refresh) is the real one again; seven tests pin where the refresh is queued.
3. **A key might be felt later,** because the refresh's work sits right behind the key. Measured as far as the emulator can: taps 25 ms apart take no longer with the setting on than off. Not measured: the feel on the phone. The owner is told.

Minor findings, not acted on:

- A refresh for a word taken up again is fetched on another thread and posted when it is done; a key landing inside that lookup can now get its own bar first and the older one on top, until the next key. Not seen.
- With "show suggestions" off and auto-correction on, the switch is hidden, yet the refresh still comes with the report: work for a bar nobody sees, as at 100 ms before.

Found on the way, not new in this version: in Firefox's address bar on this emulator, single backspaces and letters at typing speed garble the text with the timing of 0.23.0 as well. `docs/wp19-notes.md` ("What is left" under 0.14.1) names the cause. It was not seen at two keys a second, and the owner has not reported it from the phone.
