# 0.23.1: the bar without the wait

Built on 2026-12-29 from the owner's word of the same day and design section 7.32. No word of a recording is in this note.

## Why

The owner asked why they use the bar less than on the keyboard they used before, and named HeliBoard's wait before the bar as a possible reason. A recording shows how long a right guess stood before the next touch (2026-12-28, everyday typing: the bar a median of 118 ms after the space, a key every 153 ms, 38 of 97 right guesses in the middle place under 100 ms). It cannot show whether a bar that stands longer would be looked at. So this version does not argue from a count: it takes the wait away and leaves a switch, and the owner types both ways.

## The change

- `BarRefresh.delayMs(withoutWait, heldKey, recorrection, stockDelayMs)` (new, `io.github.kadirhas.eklemeli`): 0 without the wait, HeliBoard's number where the setting is off, where the key repeats while held, and where a word is taken up again under the cursor.
- `LatinIME.UIHandler.postUpdateSuggestionStrip(inputStyle, heldKey)` asks it. The form with one argument means "not a held key". `updateStateAfterInputTransaction` passes whether the key was a repeat; the three calls in `InputLogic` (a tap of the chain, a written text, a pick) are not held keys.
- The message is still sent through `sendMessageDelayed`, with 0: it runs when the key's own work is done, behind anything posted earlier.
- `postResumeSuggestions` and the number itself (`config_delay_in_milliseconds_to_update_suggestions`, 100) are untouched: the fixes for a held backspace of 0.3.1, 0.4.1 and 0.14.1 lean on that timing.
- The setting: `bar_without_wait` (`Settings.PREF_BAR_WITHOUT_WAIT`, default on, `SettingsValues.mBarWithoutWait`), on the text-correction screen behind "Suffix suggestions", shown where suggestions are on. Texts in English, Turkish and Swedish.

## The builder's calls

- **A held key keeps the wait.** A held backspace repeats every 50 ms; without the wait a bar would be worked out for every repeat.
- **A word taken up again keeps the wait** (`InputStyle.RECORRECTION`): that refresh belongs to the cursor's timing, not to typing.
- **The switch does not depend on "Suffix suggestions".** With both off the keyboard's timing is HeliBoard's.
- **No field in the recording.** The `ms` of a bar line shows the state.
- **Two states, no number to set.**

## Tests

- `BarRefreshTest`: the rule's four cases and the default.
- `InputLogicTest`, "the bar without the wait": after a key the refresh is asked for with 0 ms; a held backspace asks with 100 ms; with the setting off a key asks with 100 ms. The test's stand-in for the timer records the wait.
- Unchanged and green: `InputLogicTest` (345, with HeliBoard's one known failure), `SuggestTest` (121), `SuffixBarTest` (51).

## On the emulator

Signed APKs of 0.23.1 on a clean package (Turkish with English and Swedish, number row), all in one emulator session; the typed lines are made up. Times are the `ms` of the recording's bar lines: from the key to the bar's new words.

| Three lines typed slowly (a tap every half second), 137 keys | Setting on | Setting off |
|---|---|---|
| After a letter (117 bars), median | 70 ms | 138 ms |
| After a space (20 bars), median | 111 ms | 134 ms |
| All bars, nine in ten under | 162 ms | 158 ms |

The box held the same text both ways.

**The space gains less than a letter, and why.** A build with temporary timing lines (never committed; numbers only) split a refresh into its steps. The search for the words takes a median of 5 ms before a word and 15 to 20 ms while typing. The step before it, `RichInputConnection.getTextAtCursor`, asks the app twice for the text around the cursor, and right behind a space the app answers after a median of 56 ms (32 ms behind a word's first letter, 15 ms later in the word): it is still busy with the word the space just wrote. The old wait covered that. This is HeliBoard's own way of learning the box's true text and is not changed here; how long an app takes on the phone is not known from the emulator.

**At the owner's speed** (the same lines by one script, a key about every 190 ms on this emulator): the keys came as fast with the setting on as off (186 against 190 ms between keys), and the text was the same. With the setting on 95 of 117 letters had their bar before the next key, with it off 72. The emulator is too slow for more than that: under this load a bar took about 160 ms either way and stood a median of 11 to 14 ms. The phone's recording has to show how long a bar stands there.

**A held backspace.** In the SMS box, a line of 77 characters and a hold of 2.5 seconds, the setting switched off and on in turn: 64, 62, 62, 61, 61, 53, 51 characters left with it off and 62, 61, 61, 53, 51 with it on; the pairs move together from run to run, so the setting makes no difference. A longer hold empties the box both ways. In Firefox's address bar with the setting on the hold deletes from the end and writes no word again.

**Keys without a pause.** A ten-letter word and a space five times, 55 taps by one script with 120, 60 and 25 ms between taps, setting on: every letter, in order, each time.

**The settings screen** in Turkish shows the switch behind "Ek önerileri"; a tap stores `bar_without_wait` false, a second tap true.

**The lists.** (written after the sweep)

## The review

(written after the review)
