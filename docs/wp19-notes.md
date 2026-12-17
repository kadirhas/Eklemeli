# Work package 19 notes: a space after every tap, and fill words of the sentence's language

Design: section 7.19 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-17-wp19-space-after-tap.md`. Built on 2026-12-17 as version 0.13.0 (version code 22).

## In short

- **Every tap that follows the chain rule writes the form and a space,** wherever HeliBoard writes automatic spaces. The end share of goal 1 no longer decides the space. One condition was removed from `InputLogic.onPickSuffixContinuation`; the branch that keeps the word open is still there for an address field and for automatic spaces switched off.
- **The share decides the bar's third slot behind the space:** two longer forms and a next-word guess behind a form at which the word ends at least half the time, three longer forms behind any other (`SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds)`). `SuffixChain.AUTO_SPACE_END_SHARE` is now `USUALLY_ENDS_SHARE`, `endsWordAfter` is `usuallyEndsAfter`; formula and value are unchanged.
- **A word opened again by a backspace on the tap's space is an open tapped form:** `handleBackspaceEvent` marks it (`WordComposer.setKeptOpenAfterTap`) when the word that is composing after the backspace is the tapped form. Its letters count as meant, and a wrong letter typed onto it is fixed at the space, as on a form that stayed open before.
- **Fill words:** `SuffixChain.fillWords` asks each of the user's most used words whether it belongs to the sentence's language (`belongsToSentence`), most used first, until it has enough.
- **The engine module is untouched.** The bench on the three recordings gives the same report before and after.

## What changed for the person typing

| Typed | 0.12.1 | 0.13.0 |
|---|---|---|
| `gel`, tap `geliyor` (the word ends there in 20% of uses), then `b` | `geliyorb`, one word | `geliyor b` |
| tap `gel`, tap `geliyor`, tap `geliyorum` | `geliyorum␣`, the first two taps left the word open | `gel␣`, `geliyor␣`, `geliyorum␣`: each tap replaces the form before and its space |
| tap `geliyor`, type `um` | `geliyorum` | `geliyor um`; with one backspace before the `um`: `geliyorum` |
| tap `geliyor`, `.` | `geliyor.` | `geliyor.` |
| tap `geliyor`, Enter | no space before the line break | the same |
| tap `geliyor` in an address field | stays open | stays open |
| tap `yapacak` (60%) | `yapacak␣` | the same |

`␣` is a space. The shares are those of `TestPack`.

## What the pack knows

`ShippedPackTest` (in `suffix-engine/cli`) loads the pack the app ships and asserts that it does not know `the` and `to` and knows `bir`. The fill-word rule asks the pack, not HeliBoard's Turkish dictionaries, whether a word is Turkish, so it holds only while that test passes. It passed before anything was built.

## The bench

`suffix-engine/replay.sh` on the three recordings (2026-12-06, 12-10, 12-15) before the first change and after the last: 1,799 lines each. 123 of them are timings in milliseconds, which differ from run to run. The other 1,676 lines are the same in both runs.

## Fill words: the cost of asking

Left to the builder by the design. Measured with a throwaway unit test: a table whose 32 most used words all fail the filter, so the whole list is walked, took 0.7 ms a call with the test's stand-in dictionaries (0.003 ms with no dictionaries). The plan's line was 2 ms, so the filter is asked every time and nothing is kept between bars. The stand-in dictionaries are not a phone's; in the usual case the walk stops after a handful of words.

## Tests

- **Rewritten, not deleted** (`InputLogicTest`): the eight tests that expected an open word after a tap now expect the space, or reach the open word by a tap and one backspace and keep what they asserted about it (a wrong letter fixed at the space, plain letters read, taps read, the kept letters, the capital of a tapped suggestion). "A deleted automatic space is remembered for the form" still asserts that the share falls, and now that the next tap gets its space all the same.
- **New** (`InputLogicTest`): a mark, Enter, a typed space and a longer form after the space behind a form below the share; such a form in an address field; a held backspace after a tap, also in a field that takes the mark off words.
- **Four of the new ones passed before the change** (the mark, the typed space, the longer form, the address field): the open word of 0.12.1 reached the same text another way. They guard the behaviour; they did not show the change. Fifteen tests failed before the change and pass after it.
- `SuffixBarTest`: three longer forms and then the guess behind a form that usually goes on.
- `SuffixChainTest`: fill words in a Turkish and in an English sentence with two words of English only, a name and a word of both languages; a word that only the typing history of English has does not count as English.
- **Enter in the test field.** The test service took Enter as an action it does not implement. It now has a value for the field's options, and the test asks for a field whose Enter writes a line break.
- **The three made-up recordings** (0.9, 0.11, 0.12) are files as those versions wrote them. The session line of 0.13.0 writes `autoSpaceShare` as 0; the tests put 50 back with the other fields that differ by version.
- **The stand-in dictionaries of `InputLogicTest`** answered `isValidWord` only. They now answer `isWordOfDictionaries` from the same word sets, as real lists would.
- **Run one class at a time.** `InputLogicTest`, `SuggestTest` and `io.github.kadirhas.eklemeli.*` given to one Gradle call hung for 22 minutes without output; each alone ends in under a minute.

## Known limits

- **The price** of the design: an ending typed by hand after a tap needs a backspace first; a word tapped by mistake costs one backspace more; a field left right after a tap keeps a space at its end.
- **A field that takes the mark off words** (a browser's address bar once it holds a search): after the backspace the word is not marked again there, so nothing is open and nothing typed onto it is fixed. The text itself is right.
- **The sentence's language** is taken as the rest of the keyboard takes it. Where that is wrong, the fill words are of the wrong language too (package 16).
- **A slot can stay empty** before a word in a sentence of another language.

## On the emulator

See the end of this page once the run is written down.
