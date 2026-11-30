# Forgiving a Wrong Letter: Keyboard Half Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The keyboard on the phone uses the engine's one-wrong-letter lookup: the bar shows the corrected word and its continuations, and the space writes the fix when it is clear.

**Architecture:** The engine half (`PersonalEngine.suggest(..., swaps)`, `Answer.clearFix()`, `forget`) is done. This half builds the neighbour table from the keys on screen (`KeyboardLetters`), passes it through `SuffixChain`, lets `Suggest.kt` turn a clear fix into an auto-correction when HeliBoard has none, and wires bar removal to `forget`. Undoing a fix uses HeliBoard's existing revert; the reopened word is then learned like any typed word.

**Tech Stack:** Kotlin/Java in HeliBoard's `app` module, Robolectric tests (`InputLogicTest`, `SuggestTest`), the engine module under `suffix-engine/engine`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` section 7.10; hand-offs at the end of `docs/wp6-notes.md`.

## Global Constraints

- The space writes a fix only with HeliBoard's auto-correction setting on and when HeliBoard has no auto-correction of its own for the word; "where HeliBoard already corrects, its correction stays".
- The fix must pass `Answer.clearFix()` (margin 3.0, `FIX_TAIL` 0); no new thresholds.
- One backspace right after a fix puts the typed letters back (HeliBoard's revert).
- A word kept against a fix is trusted on its second use, not its first. HeliBoard's typing history must not shortcut this.
- A word removed from the bar leaves Eklemeli's table, in every capitalisation.
- Neighbours come from the letter keys on screen; the engine stays free of any layout.
- Repository text contains only Eklemeli content (no personal or work remarks). Run test classes separately (`--tests`); HeliBoard's full run hangs.

## Review Focus

1. A correct Turkish word that HeliBoard's Turkish dictionary has but the pack lacks (a name such as `Kerem`) must not be changed at the space. Task 3 test `a word of HeliBoard's dictionary in the pack's language is not corrected`.
2. An English word being typed in a Turkish sentence (`brea` on the way to `bread`) must not be changed at the space while HeliBoard still completes it. Task 4 test `a completion of the typed letters wins over a correction`.
3. A word the user resumed by moving the cursor into it is never auto-corrected (HeliBoard's rule). Task 4 condition `!wordComposer.isResumed`, test `no fix for a resumed word`.
4. A typo kept once and written again is still fixed; kept twice it stays. Task 5 test `a typo kept twice is left alone`.
5. Typing with shift on (all capitals) must use the same neighbours as small letters. Task 2 test `capital keys give the neighbours of their small letters`.

---

### Task 1: Corrections keep the user's spelling

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (`corrected`, `Version.top`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt`

**Interfaces:**
- Produces: `Answer.suggestions` and `Answer.fixes` of a `CORRECTED` answer carry the user's spelling (`Figma`) for a word the user writes with a capital.

- [ ] **Step 1: Write the failing test** `a correction that lands on a word the user writes with a capital keeps it`: learn `Figma` twice (in pack language), `suggest("fihma", true, { false }, LetterSwaps(mapOf('h' to "g")))` → `suggestions[0].text == "Figma"`, `clearFix()?.text == "Figma"`.
- [ ] **Step 2: Run** `cd suffix-engine && ./gradlew :engine:test --tests '*PersonalEngineTest*'` → FAIL (`figma`).
- [ ] **Step 3: Implement** a private `spelled(text: String): String` (the `Own.written` form if it has a capital, else `text`), used where `corrected` builds `Suggestion(best.text, ...)`, `Version.top()` and `fixes`. `Version` gets the spelled text at construction so `top()` stays simple.
- [ ] **Step 4: Run** the engine tests → all pass (155 + 1).
- [ ] **Step 5: Commit** `fix: a correction that lands on the user's own capitalised word keeps the capital`

Note: the hand-off "pass the table to `SuffixChain.continues`" is dropped. The form before an automatic space is always a tapped word the engine knows (`SuffixChain.handles`), so it is never corrected and the table changes nothing there. Say so in `docs/wp6-notes.md` (Task 5).

### Task 2: Neighbours from the keys on screen

**Files:**
- Create: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt`

**Interfaces:**
- Produces: `object KeyboardLetters { fun swapsOf(keyboard: Keyboard, locale: Locale): LetterSwaps; internal fun swapsOf(keys: List<LetterKey>, locale: Locale): LetterSwaps }` and `internal class LetterKey(val code: Int, val centreX: Int, val centreY: Int)`.

- [ ] **Step 1: Write the failing tests**
  - `the Turkish layout in pixels gives the terminal's table`: the three letter rows of Turkish Q as `LetterKey`s at pixel centres (row 1 `qwertyuıopğü` x = 45 + 90n; row 2 `asdfghjklşi` x = 50 + 98n; row 3 `zxcvbnmöç` x = 180 + 90n; rows at y = 1685, 1850, 2015) → for every letter, `swapsOf(keys, tr).of(c) == LetterSwaps.fromKeyCentres(centres).of(c)` where `centres` are the same rows in key widths (pixel x / 90, row index as y), as in `suffix-engine/cli/.../TurkishQ.kt`. Check `of('o')` contains `p` explicitly.
  - `capital keys give the neighbours of their small letters`: the same rows as capitals (`QWERTYUIOPĞÜ`, `ASDFGHJKLŞİ`, `ZXCVBNMÖÇ`) give the same table under `Locale("tr")` (`I` → `ı`, `İ` → `i`).
  - `keys that are not letters are left out`: adding a comma and a space key changes nothing.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.KeyboardLettersTest'` → FAIL (no class).
- [ ] **Step 3: Implement.** Keep keys whose code is a letter (`Character.isLetter`), lowercased with `locale` to one char. Units come from the keys themselves: x unit = median gap between neighbouring key centres within a row (keys grouped by `centreY`); y unit = median gap between neighbouring row centres. Then `LetterSwaps.fromKeyCentres`. `swapsOf(keyboard, locale)` maps `keyboard.sortedKeys` to `LetterKey(key.code, key.x + key.width / 2, key.y + key.height / 2)` and caches the result for the last keyboard (a `WeakReference<Keyboard>` plus locale).
- [ ] **Step 4: Run** the test class → PASS.
- [ ] **Step 5: Commit** `feat: the neighbour table for wrong letters comes from the keys on screen`

### Task 3: SuffixChain passes the table, knows HeliBoard's own words, forgets removed words

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitator.java` (new default method), `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitatorImpl.kt` (override)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`

**Interfaces:**
- Consumes: `KeyboardLetters.swapsOf(keyboard, locale)` (Task 2).
- Produces:
  - `SuffixChain.useKeyboard(keyboard: Keyboard)` (`@JvmStatic`): keeps the table for later answers.
  - `SuffixChain.answer(typed)` now passes the table unless `typed` (as typed, or lowercased with the pack's locale) is a word of HeliBoard's dictionaries in the pack's language without typing history.
  - `SuffixChain.forget(word: String)` (`@JvmStatic`): `personal.forget` for `word` and for `word.lowercase(l)` for the pack's and every other enabled locale; saves if anything changed.
  - `SuffixChain.setLetterSwapsForTest(swaps: LetterSwaps?)`: pins a table; `useKeyboard` does not replace a pinned one. `setEngineForTest` clears the pin.
  - `DictionaryFacilitator.isWordOfDictionaries(word: String, locale: Locale): Boolean` (default: `isValidWord(word, locale)`); `DictionaryFacilitatorImpl` checks `ALL_DICTIONARY_TYPES` without `Dictionary.TYPE_USER_HISTORY` in the locale's group. Reason: HeliBoard's history learns a typo on its first use, which would trust it after one keep.

- [ ] **Step 1: Write the failing tests** (pin `LetterSwaps(mapOf('o' to "p", 'w' to "e"))`):
  - `a word with one wrong letter is answered as the word it was meant as`: `answer("yaoacak").source == CORRECTED`, `clearFix()?.text == "yapacak"`; without a pinned table and without `useKeyboard` → not `CORRECTED`.
  - `a word of HeliBoard's dictionary in the pack's language is not corrected`: with a facilitator stand-in whose `isWordOfDictionaries("yaoacak", tr)` is true, `answer("yaoacak").source != CORRECTED`. Use the existing test pattern in `SuffixChainTest` for dictionaries; if it has none, a Mockito mock of `DictionaryFacilitator` with `mainLocale`/`currentLocale` = tr.
  - `a removed word is forgotten in every capitalisation`: learn `FIGMA` twice (`learn("FIGMA", false)`), `suggest("FIG")` offers it; `forget("FIGMA")` → `suggest("FIG")` no longer offers it.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.SuffixChainTest'` → FAIL.
- [ ] **Step 3: Implement** as in Interfaces. The table is a `@Volatile` field.
- [ ] **Step 4: Run** `SuffixChainTest`, `SuffixBarTest`, `CapitalLetterTest` → PASS.
- [ ] **Step 5: Commit** `feat: the keyboard looks up wrong letters with its own keys and forgets removed words`

### Task 4: The bar and the space

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (`answer`, `merge`)
- Modify: `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (Eklemeli block in `getSuggestedWordsForNonBatchInput`)
- Test: `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`

**Interfaces:**
- Consumes: `SuffixChain.useKeyboard`, `SuffixChain.answer` (Task 3).
- Produces:
  - `class SuffixBar.BarAnswer(val entries: List<SuggestedWordInfo>, val source: PersonalEngine.Source, val fix: SuggestedWordInfo?)`; `SuffixBar.answer(typed, capsMode): BarAnswer`. `fix` is `clearFix()` capitalised like the entries, source `SuffixChain.SOURCE`, kind `KIND_CORRECTION`; null unless the source is `CORRECTED`.
  - `SuffixBar.merge(typed, stock, engine, stockWillAutoCorrect, engineLanguagePreferred, fix: SuggestedWordInfo? = null, correcting: Boolean = false)`: with `fix`, the head is `fix` then `engine`. With `correcting`, every stock word that continues the typed letters counts as "other", whatever its language, and such words take two slots before the engine's one.

- [ ] **Step 1: Write the failing tests** in `SuggestTest` (Turkish typing locale, `SuffixChain.setLetterSwapsForTest(LetterSwaps(mapOf('o' to "p")))`, `enableAutocorrect(confidenceVeryAggressive)`):
  - `a clear fix goes to the centre and is written at the space`: stock empty, `"yaoacak"` → `willAutoCorrect`, `[1].word == "yapacak"`, `[1].sourceDict === SuffixChain.SOURCE`, `"yaoacak"` at index 2.
  - `no fix at the space with auto-correction off`: settings `PREF_AUTO_CORRECTION` false → `!willAutoCorrect`, `[1].word == "yapacak"` (still in the bar).
  - `HeliBoard's own auto-correction stays`: stock `suggestion("yapacam", 650000, turkish)` → `willAutoCorrect`, `[1].word == "yapacam"`, `[1].sourceDict !== SuffixChain.SOURCE`.
  - `a completion of the typed letters wins over a correction`: stock `suggestion("yaoacakx", 1000, Locale.ENGLISH)` → `!willAutoCorrect`, `[1].word == "yaoacakx"`, `"yapacak"` still among the first three shown.
  - `no fix for a resumed word`: same as the first test but `wc.setIsResumed`-equivalent (HeliBoard's `WordComposer.resumeSuggestionOnLastComposedWord` or the field used by `isResumed`) → `!willAutoCorrect`. If the test helper cannot resume a word, pin it in `InputLogicTest` instead (Task 5).
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'helium314.keyboard.latin.SuggestTest'` → the new tests FAIL.
- [ ] **Step 3: Implement.** In the Eklemeli block: call `SuffixChain.useKeyboard(keyboard)` first. Take the fix only when all hold: `isCorrectionEnabled`, `!hasAutoCorrection` (HeliBoard's, after `keepsAsTyped`), `wordComposer.isComposingWord`, `!wordComposer.isResumed`, `!wordComposer.hasDigits()`, `!(isMostlyCaps && !isAllUpperCase)`, `trailingSingleQuotesCount == 0`, and no stock word continues the typed letters. Then `hasAutoCorrection = true` (make it a `var`); HeliBoard's later code puts the typed word at index 2. Pass `correcting = source == CORRECTED` to `merge`.
- [ ] **Step 4: Run** `SuggestTest` (all, the `...Fails` ones excepted), `SuffixBarTest` → PASS.
- [ ] **Step 5: Commit** `feat: a word with one wrong letter is fixed at the space when the fix is clear`

### Task 5: Typing end to end, removal, notes

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/LatinIME.java` (`removeSuggestion`)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`
- Modify: `docs/wp6-notes.md`, `CHANGELOG.md` (new `## 0.5.0` section, not released), design 7.10 "Settled in the keyboard half" lines

**Interfaces:**
- Consumes: everything above; `SuffixChain.forget` (Task 3).

- [ ] **Step 1: Write the failing tests** in `InputLogicTest` (`typeTurkish()`, pinned table `'o' → "p"`):
  - `a word with one wrong letter is fixed at the space`: `chainInput("yaoacak ")` → `text == "yapacak "`.
  - `backspace right after a fix puts the typed letters back`: then `functionalKeyPress(KeyCode.DELETE)` → `text == "yaoacak"`.
  - `a typo kept twice is left alone`: twice: `chainInput("yaoacak ")`, DELETE, `input(' ')`, `chainInput("ve ")`; the second round's first space still gives `yapacak`; a third `chainInput("yaoacak ")` ends in `yaoacak `.
  - `removing a word from the bar forgets it`: `chainInput("figma figma ")`, `"figma" in chainSuggestions("fig")`; `latinIME.removeSuggestion("figma")` → not in `chainSuggestions("fig")`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'helium314.keyboard.latin.InputLogicTest'` → removal FAILS; the others show whether HeliBoard's revert path learns the kept word once. If `a typo kept twice` fails because the reopened word is never learned, call `SuffixChain.learn(originallyTypedWord, false)` in `revertCommit` only for a reverted Eklemeli fix and record that in the notes; if it fails because it is learned twice, find the second call and remove it. Do not change the two-use rule.
- [ ] **Step 3: Implement** `removeSuggestion`: also `SuffixChain.forget(word)` (`// Eklemeli`).
- [ ] **Step 4: Run** `InputLogicTest`, `SuggestTest`, `io.github.kadirhas.eklemeli.*`, and the engine tests → PASS (only known `...Fails`).
- [ ] **Step 5: Notes.** In `docs/wp6-notes.md` replace "Keyboard half: still to do" with what the keyboard does now, the dropped `continues` item and why, and the limit that in fields that take the composing mark off (`mFieldDropsComposingRegion`) a reverted word is not reopened and so not learned, as with HeliBoard's own history. Bump `versionCode` 9 / `versionName` 0.5.0 in `app/build.gradle.kts`; add the `## 0.5.0` changelog section.
- [ ] **Step 6: Commit** `feat: undoing a fix keeps the word, removing a word from the bar forgets it (0.5.0, not released yet)`

### Task 6: Emulator check

- [ ] Debug build, Turkish + English + Swedish, a freshly opened SMS field: type `yaoacak` → bar shows `yapacak` first; space → `yapacak `; backspace → `yaoacak`; type `brea` → bar leads with English, space does not change it; long-press a learned word in the bar → it is gone. Check the `performUpdateSuggestionStripSync() : X ms` lines for `dönüştürebüleceğimiz`-length typos. Record results in `docs/wp6-notes.md`.
