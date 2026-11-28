# Work package 4 notes

Date: 2026-11-28. Plan: `docs/superpowers/plans/2026-11-28-wp4-capital-i.md`. Released as version 0.3.0.

## What the keyboard does now

With Turkish and at least one other language enabled for the same layout, a first letter that the keyboard capitalised by itself follows the language of the word:

- **While the word is typed.** The `i` key of a Turkish layout gives `İ`. As soon as the letters fit only another language, the first letter changes to `I` (`İf` becomes `If`). When they fit both or neither, the language of the sentence decides: in English text the letter is `I` from the first keystroke, in Turkish text it stays `İ`.
- **At the space.** The finished word is checked once more, now as a whole word. A lone `İ` becomes `I`, because no Turkish word is spelled `i`.
- **Backspace right after the space** puts the key's own letter back, as after any auto-correction.
- **On a layout of another language** with Turkish added, the same rule runs the other way: `Iyi` becomes `İyi`.
- **Never touched:** the `ı` key (its capital is `I` in every language), a capital typed with shift, a tapped suggestion, and every keyboard without two languages that disagree on a capital.

![Capital I and İ on an Android 15 emulator](images/wp4-emulator.png)

The screenshot shows one message typed on the Turkish layout with English and Swedish added, only with the `i` key and no shift. Top to bottom: `i` after Turkish text stays `İ`; `i` after English text is `I` at once; `is`; `ist` is still open between the languages; the finished `İstiyorum`, and a lone `i` that became `I` at the space; backspace brings `İ` back.

## What was already there

On version 0.2.1, HeliBoard's own auto-correction already turned `İ`, `İf`, `İn` and `İs` into `I`, `If`, `In` and `Is` at the space, because `İf` is no word and `If` is the nearest one. That needs auto-correction to be on and the correction to win its score. The typed word showed the wrong letter until the space.

What this package adds on top:

- The letter is right while the word is typed.
- The decision does not depend on auto-correction: it also works in fields and with settings where auto-correction is off.
- A Turkish word typed on another language's layout gets its dot.
- HeliBoard's count of which language is being typed was wrong for these words; see below.

## How it is built

- **`CapitalLetter`** (`io.github.kadirhas.eklemeli`) holds the rule. It has no list of letters or languages: it asks each enabled language how it capitalises the key's letter and acts only when the answers differ.
- **Who counts as knowing the word:** HeliBoard's dictionaries, asked one language at a time, and the suffix pack for Turkish. While typing, also a language whose dictionary suggests a word starting with the typed letters, and the pack when it has continuations.
- **Hooks in HeliBoard's files**, each marked "Eklemeli":
  - `InputLogic.java`: remembers the capital the key gave; decides when new suggestions arrive and when the word is committed.
  - `WordComposer.java`: `setFirstCodePoint` rewrites the first letter and keeps the rest of the word's state.
  - `DictionaryFacilitator.java`, `DictionaryFacilitatorImpl.kt`: `isValidWord(word, locale)` asks one language.
- **Language count fixed.** After each word HeliBoard raises or lowers a confidence per language. For an automatic capital it undid the capital with the current language's rules, so `Is` typed in a Turkish sentence was looked up as `ıs` and lowered English. It now undoes the capital with each language's own rules.

## Also fixed: an update no longer resets settings

Found while testing the release build on the emulator. Since version 0.1.0 every update of Eklemeli ran all of HeliBoard's old settings conversions again. HeliBoard decides which conversions to run from the version number of the previous install, and Eklemeli's version numbers (1, 2, 3 ...) are below all of HeliBoard's (4301 at the fork), so each update looked like an update from an ancient HeliBoard. Run on current settings, the conversions damage them: in the test, a Turkish layout with English and Swedish added came out as plain Turkish, and the list of extra layouts was garbled.

Since 0.3.0 a version number below 1000 is read as "settings in the format of HeliBoard 4301", and no old conversion runs (`AppUpgrade.kt`). The update to 0.3.0 itself is already safe.

Settings changed by earlier updates are not repaired. Worth a look after installing 0.3.0: Settings → Languages & Layouts, where Turkish should list the languages added to it.

## Verified

| What | How | Result |
|---|---|---|
| The rule | `CapitalLetterTest` | 13 tests pass |
| Settings survive an update | `UpdateKeepsSettingsTest`; on the emulator, settings stored by version 0.2.1 with three languages, then the 0.3.0 release build installed over it | 2 tests pass, and they fail without the fix; on the emulator the languages were unchanged after the update |
| The keyboard, both layouts | `InputLogicTest`, 12 new tests | 93 of 94 pass; the one failure, `insertLetterIntoWordHangulFails`, also fails without these changes |
| Other tests | `SuffixBarTest`, `SuffixChainTest`, `SuggestTest` and 12 more HeliBoard test classes, run one by one | all pass except HeliBoard's own `detectEmojiAtStartFails`, `firstGraphemeFails`, `lastGraphemeFails` |
| On a device | Android 15 emulator, Turkish layout with English and Swedish added, debug and release builds | the sequence in the screenshot; `İyi günler. I think. If you. Is it`; a capital typed with shift is not changed while typing; no crash in the log |

## Not verified

- **On a real phone.**
- **A layout of another language with Turkish added, on a device.** Covered by unit tests only.
- **The language count before the fix, on a device.** On the new build, `if` and a space as the first input after a restart raised English from 1 to 2 (the debug build shows the counts on the space bar). That the old build lowered it instead is read from the code, not measured.

## Known limits

- **A word of both languages at the start of a sentence in the other language.** `in`, `it` and `is` are Turkish words too. After Turkish text, `Is this` starts as `İs`; after English text, `İn aşağı` starts as `In`. The sentence's language is HeliBoard's guess from the words before.
- **A capital typed with shift** is not decided by this rule, but HeliBoard's auto-correction still applies to it: shift + `i` + `f` + space gives `If`, as in 0.2.1. Backspace takes it back.
- **Only the first letter.** A word typed in all capitals keeps the layout's letters (`İNTERNET`).
- **After the letter changed to `I`, Turkish continuations in the bar are those of `ı`** (`Işık`), until the word turns out to be Turkish and the letter changes back.
- **Swipe typing** is not covered.

## Changed in 0.3.1

Reported by the owner from the phone, in Firefox's address bar and in Google Photos' search: holding backspace wrote the word a second time behind itself (`yapıyorumyapıyo`, `murmurat`).

- **Cause.** Some text fields take the keyboard's mark off the word being typed and report that with an unchanged cursor. HeliBoard then refreshed its copy of the text and marked the word again 100 ms later, but until then it still treated the word as open. A held backspace repeats every 50 ms, so the next key wrote the whole word as new text.
- **Fix.** On such a report the keyboard closes the word on its side at once (`InputLogic.onUpdateSelection`). The word is marked again 100 ms later, as before.
- **Verified.** Three new tests in `InputLogicTest` with a text field that drops the mark; before the fix they produced `murmurat` and `yapıyorumyapıyoru`. 96 of 97 tests in the class pass; the one failure is HeliBoard's `insertLetterIntoWordHangulFails`.
- **Not verified.** That these two apps drop the mark is concluded from the doubled text, not observed. It was never reproduced on the emulator; the owner's phone is the check.

