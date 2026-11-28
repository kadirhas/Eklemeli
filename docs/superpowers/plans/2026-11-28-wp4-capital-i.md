# Work Package 4: The Capital İ/I Decision per Word — Implementation Plan

**Goal:** A first letter that the keyboard capitalised by itself is written the way the word's language writes it: `İyi günler`, `I think`, `If you`, whatever the layout's own language is.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, goal 4 and the "Per-word capital i" row of section 8.

## What happens today

The capital comes from the key. A shifted keyboard holds each key's capital, made with the layout's language: on a Turkish layout the `i` key gives `İ` and the `ı` key gives `I`; on any other layout the `i` key gives `I`. The typed word keeps that letter. Suggestions are already capitalised with the language of the dictionary they come from, so only the typed word itself is wrong.

## Approaches

| | A. Decide in place while typing, and again at the space (chosen) | B. Decide only at the space, as an auto-correction | C. Change the key itself |
|---|---|---|---|
| How | After each letter the keyboard looks at which languages know the word and rewrites the first letter if needed. At the space it decides once more for the finished word | The typed word keeps the key's capital until the space, then is corrected like a typo | Show `I` or `İ` on the shifted key depending on the sentence's language |
| For | The word reads right as soon as its language is clear; what the spec asks for | Smallest change | No rewriting |
| Against | The first letter can change once while typing | Wrong letter on screen for the whole word; nothing happens where auto-correction is off | The language of a word is not known before it is typed |

**A**, with B's mechanism for the decision at the space: there the change is committed like an auto-correction, so backspace right after it puts the key's own letter back.

## The rule

1. **Only an automatic capital is re-decided.** A capital typed with shift is the user's choice and is never touched. That is also how to overrule the keyboard: press shift and type the letter.
2. **Only when it matters.** The keyboard remembers which capital the key gave. It asks each enabled language how it would capitalise that key's letter. If all agree (every letter except `i` with Turkish or Azerbaijani among the languages), nothing happens. The dotless `ı` key gives `I` in every language, so it is never touched.
3. **Languages with evidence decide.**
   - At the space: a language has evidence if the finished word is in its dictionary, or in the suffix pack for the pack's language.
   - While typing: also if the pack has continuations for the letters, or a dictionary of that language suggests a word starting with them.
4. If every language with evidence wants the same capital, that capital is written. If they disagree, or none has evidence, the sentence's language decides (the language HeliBoard currently prefers; the layout's language when it has no preference).
5. A tapped suggestion keeps its own capital.

## Global constraints

- With one language enabled, or languages that agree on every capital, nothing changes anywhere: the new code returns before doing any lookup.
- No extra lookups for words whose first letter was not capitalised automatically.
- HeliBoard files get small, marked hooks; the logic lives in `io.github.kadirhas.eklemeli.CapitalLetter`.
- All tests that passed before still pass.

## Tasks

### Task 1: The decision (`CapitalLetter.decide`)

Files: `app/src/main/java/io/github/kadirhas/eklemeli/CapitalLetter.kt` (new), `app/src/test/java/io/github/kadirhas/eklemeli/CapitalLetterTest.kt` (new).

- [x] Failing tests: Turkish layout with English: `İyi` stays, `İf` → `If`, `İn` follows the sentence, an unknown word follows the sentence, the `ı` key's `I` is never touched, `a` is never touched; English layout with Turkish: `Iyi` → `İyi`; one language only: untouched; English and Swedish agree and outvote nobody; a word known only capitalised (`I`, `İstanbul`) counts.
- [x] Implement; tests pass.

### Task 2: Evidence from the dictionaries and the pack

Files: `DictionaryFacilitator.java`, `DictionaryFacilitatorImpl.kt` (`isValidWord(word, locale)`), `SuffixChain.kt` (`knows`), `CapitalLetter.redecide`.

- [x] `adjustConfidences` undoes an automatic capital with each language's own rules (`Is` is `is` for English), so typing English on a Turkish layout raises English.

### Task 3: Hooks in the keyboard

Files: `WordComposer.java` (`setFirstCodePoint`), `InputLogic.java`.

- [x] Failing tests in `InputLogicTest`: while typing, at the space, backspace after the space, manual shift untouched, tapped suggestion untouched, single language untouched.
- [x] Remember the key's capital when an automatically capitalised word starts; forget it on a tap.
- [x] Re-decide when new suggestions arrive for the word being typed; re-decide at the commit when no other correction is pending.

### Task 4: Check, document, release

- [x] Test classes: `io.github.kadirhas.eklemeli.*`, `InputLogicTest`, `SuggestTest`, and the others listed in `docs/wp3-notes.md`.
- [x] Emulator, Turkish layout with English and Swedish added: `İyi günler`, `I think`, `If you`, `Is this` after English text, backspace after a changed capital, shift + `i`.
- [x] `docs/wp4-notes.md`, spec section 8, version 0.3.0, tag.

### Added during task 4: an update must not reset settings

Testing the release build as an update showed that every Eklemeli update re-ran HeliBoard's old settings conversions, which reset the language list this feature depends on. Fixed in `AppUpgrade.kt` with `UpdateKeepsSettingsTest`; see `docs/wp4-notes.md`.
