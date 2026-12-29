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

(written after the runs)

## The review

(written after the review)
