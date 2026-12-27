# Package 34: the space after every tap, whatever the word. Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A word tapped on the bar that is HeliBoard's own pick gets its space at once, and behind that space everything behaves as behind the space of a chain tap.

**Architecture:** `InputLogic.onPickSuggestionManually` keeps committing the word as it does today. Where it sets the owed space (`SpaceState.PHANTOM`) it now writes the space and sets the three fields a chain tap sets (`mChainFormBeforeSpace`, `mChainCursorAfterSpace`, `mChainFormUsuallyEnds`), so the comma, the typed space, the backspace, the longer form and the bar are handled by the code of 7.19. The condition for a tap's space is taken out of `onPickSuffixContinuation` into one method both paths ask.

**Tech Stack:** Java and Kotlin in `app/`, Robolectric tests (`InputLogicTest`), the emulator lists under `suffix-engine/emulator/`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.30 (and 7.19, 7.15 for what lies behind the space).

## Global Constraints

- Which taps follow the chain rule does not change: `SuffixChain.handles` is not touched, apart from its comment.
- No space at once for: an emoji entry, an app's own completion (`KIND_APP_DEFINED`), a mark from the bar (`PunctuationSuggestions`), a tap with the cursor inside a word, a tap that replaces a swiped word, HeliBoard's switch "Autospace after picking a suggestion" off. These keep today's behaviour exactly.
- The space's other conditions are those of 7.19, unchanged: automatic spaces on, the language has spaces, the text before the cursor does not look like a web or e-mail address, no space or mark behind the cursor.
- The engine (`suffix-engine/engine`) is not changed. The bench report must be the same before and after.
- Version 0.22.0, version code 37. A news file per version in English and Turkish (`fastlane/metadata/android/*/changelogs/37.txt`); Turkish with "siz", written as Turkish.
- Nothing about a person, an employer or an app's name goes into the repository; recordings are named by numbers only.
- Test classes are run one by one (`--tests`), never the whole suite. `insertLetterIntoWordHangulFails` is HeliBoard's known failure.
- No merge into `main`, no push, no tag: the owner's word is needed for each.

## Review Focus

1. A tap right behind the space of another tap (chain or HeliBoard's): the words stand one space apart, never two. Test in Task 1.
2. A space still owed from a place where it could not be written, then a tap where it can: one space between the words, one behind. Test in Task 1.
3. A held backspace after such a tap, also in a box that takes the mark off words: deletes cleanly, no word written twice. Test in Task 2.
4. An entry that replaces more than the letters being typed (`getWordToReplace`): the space stands behind the new text and the text in front is whole. Test in Task 1.
5. A deleted space behind a word the pack does not know must not teach the engine a word or a stem. Test in Task 2.

---

### Task 1: The space is written at once

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`onPickSuffixContinuation`, `onPickSuggestionManually`)
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (the comment of `handles` only)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Produces: `private boolean tapGetsItsSpace(SettingsValues settingsValues)` in `InputLogic`: the expression that `onPickSuffixContinuation` computes today as `spaceFollows`, moved unchanged. Task 2 relies on `mChainFormBeforeSpace` being the tapped entry's whole text after a HeliBoard pick with its space.

- [ ] **Step 1: Baseline.** Run `InputLogicTest`, `SuggestTest` and `io.github.kadirhas.eklemeli.*`, and keep the counts. Run the bench (`suffix-engine/replay.sh` on the recordings, as `docs/wp33-notes.md` says) and keep its report outside the repository.

- [ ] **Step 2: Write the failing tests** in `InputLogicTest`, next to `a tapped guess that only a list has is written as HeliBoard writes its own` (which is rewritten, with `in an English sentence the guess is tapped like a suggestion` and `a guess of a word only a list has is tapped while typing`, to expect the space):

```kotlin
@Test fun `a tapped word of another language gets its space at once`() {
    pickSuggestion("hello"); assertEquals("hello ", text); assertEquals("", composingText)
    input('b'); assertEquals("hello b", text)
}
@Test fun `a tapped word nobody knows gets its space at once`()      // typed "qwrtz", the typed word tapped: "qwrtz "
@Test fun `a tapped entry of several words gets one space`()         // pickSuggestion("bir şey"): "bir şey "
@Test fun `a tap behind another tap's space leaves one space`()      // chain tap "geliyor " then pickSuggestion("hello"): "geliyor hello "; and "hello " then "you": "hello you "
@Test fun `a space still owed is written once before a tap`()        // owed space from a place without a tap's space (see the tests at "A tap on a word in the middle of a text"), then a tap at the end: one space each
@Test fun `a comma, two spaces and enter behind HeliBoard's tapped word`()  // "hello, you" · "hello. " (clock advanced as in `a space typed twice after a tap makes a dot`) · "hello\n"
@Test fun `an entry that replaces more than the typed letters gets its space behind it`()  // SuggestedWordInfo with a word to replace
@Test fun `where a tap's space is not written HeliBoard's pick is as before`()
// each: no space after the tap, and the next letter brings what it brought before:
//   text that looks like an address; a space behind the cursor; an emoji entry; "Autospace after picking a suggestion" off;
//   the cursor inside a word; an app's completion
@Test fun `HeliBoard's tapped word is recorded with its space`()      // pick line: open "false", autoSpace "true"; rewrite the assertion in `HeliBoard's own tapped suggestion is recorded as a pick and a word`
```

- [ ] **Step 3: Run them.** `./gradlew :app:testDebugUnitTest --tests helium314.keyboard.latin.InputLogicTest`. Expected: the new tests fail on the missing space; the "as before" test passes already.

- [ ] **Step 4: Implement.** In `InputLogic`:
  - `tapGetsItsSpace(settingsValues)`: the moved condition; `onPickSuffixContinuation` calls it.
  - In `onPickSuggestionManually`, after the owed space of the word before is written and before the word is committed: `spaceAtOnce = settingsValues.mAutospaceAfterSuggestion && !cursorInsideWord && !wasBatchMode && !suggestionInfo.isEmoji() && tapGetsItsSpace(settingsValues)` (`wasBatchMode` read before the commit; the app-completion and punctuation branches return before this point, as today). `Recording.pick(..., false, spaceAtOnce)` moves to this place.
  - With `spaceAtOnce`: ask `SuffixChain.usuallyEndsAfter(suggestion)` before `commitChosenWord` (the commit learns the word); after it, inside the same batch edit, `commitCodePoint(CODE_SPACE)`, `mSpaceState = WEAK`, `mChainFormBeforeSpace = suggestion`, `mChainCursorAfterSpace = getExpectedSelectionStart()`. Without it: `PHANTOM` as today.
  - `SuffixChain.handles`: the comment says what a tap that is not handled now gets.

- [ ] **Step 5: Run `InputLogicTest` again.** Expected: the new tests pass. Every other test that fails is read: one that expected HeliBoard's owed space right after a tap is rewritten to the new text (never deleted); anything else is a defect to fix.

- [ ] **Step 6: Commit** (`feat: a tapped word of any origin gets its space at once`).

### Task 2: Behind the space

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (only if a test below fails)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Consumes: the three fields set in Task 1.

- [ ] **Step 1: Read `PersonalEngine.spaceWasWrong` and `PersonalTable.addContinued`.** Decide from the code: if a continued-count for a form the pack does not know can make `SuffixChain.knows(form)` true, teach a stem or change a suggestion, a HeliBoard pick's deleted space is not reported (a boolean beside `mChainFormBeforeSpace`); otherwise nothing is changed. Write the finding into `docs/wp34-notes.md`.

- [ ] **Step 2: Write the tests.**

```kotlin
@Test fun `a backspace behind HeliBoard's tapped word takes the space and opens the word`()   // "hello " → "hello", then 's' → "hellos"; with the recorder on: an undo line "autospace"
@Test fun `a deleted space behind a word nobody knows teaches nothing`()                      // tap, backspace, a letter, space: SuffixChain.knows(form) false before and after, chainSuggestions(form) unchanged
@Test fun `letters typed onto HeliBoard's tapped word after a backspace stay as typed in an English sentence`()  // "very good" + backspace + "s" + space → "very goods "
@Test fun `a held backspace behind HeliBoard's tapped word deletes cleanly`()                 // as `a held backspace after a tap deletes cleanly` and its twin for a field that drops the composing region
@Test fun `behind a tapped word of another language in a Turkish sentence the bar offers its longer forms`()
// a foreign word the test pack gives suffixes to (as the tests with "branch" do), tapped as HeliBoard's pick after a Turkish word:
// the bar holds a longer form; tapping it replaces the word and its space and gets its own space
@Test fun `behind HeliBoard's tapped word in an English sentence the bar is the guesses`()    // no longer form of the pack on the bar
```

- [ ] **Step 3: Run `InputLogicTest`.** A failing test here shows where the code of 7.19 assumed a chain form: fix it in `InputLogic` in the smallest way, and write the call into the notes.

- [ ] **Step 4: Run the other classes** (`SuggestTest`, `io.github.kadirhas.eklemeli.*`, the recorder's tests) and the bench. Expected: the counts of Task 1 Step 1 plus the new tests; the bench report the same but for timings.

- [ ] **Step 5: Commit** (`test: what lies behind the space of HeliBoard's tapped word`, with any fix as its own `fix:` commit before it).

### Task 3: The emulator, the version and its texts

**Files:**
- Modify: `suffix-engine/emulator/space-list.txt`, `suffix-engine/emulator/baseline/*` (through `sweep.py accept` only)
- Modify: `app/build.gradle.kts` (`versionCode = 37`, `versionName = "0.22.0"`), `CHANGELOG.md` (`## 0.22.0`), `README.md` (the sentence about the space after a tap, if it names Turkish words only)
- Create: `fastlane/metadata/android/en-US/changelogs/37.txt`, `fastlane/metadata/android/tr-TR/changelogs/37.txt`, `docs/wp34-notes.md`
- Modify: the design, section 7.30 ("Set in the build"), the table of section 10 (row 34) and a state line

- [ ] **Step 1: Build the signed release APK** of the branch as `docs/wp29-notes.md` says (keys from the toolchain folder through the environment, nothing secret in the project folder).

- [ ] **Step 2: By hand on the emulator first** (Turkish with English and Swedish, clean keyboard, a script that imports `sweep`, `type_list`, `type_marks`): an English word tapped in an English sentence; the long Turkish word of the report typed until the bar has one entry, tapped; a several-word entry tapped; each followed by nothing, a letter, a comma, a backspace. Keep the screens' texts in the notes.

- [ ] **Step 3: New lines at the end of the tap part of `space-list.txt`** for the cases of Step 2 that type the same way from a clean keyboard twice in a row. A line whose bar depends on timing is left out and named in the notes.

- [ ] **Step 4: The whole sweep** (`python3 -B sweep.py run <apk> --out <folder outside the repository>`, `ANDROID_SERIAL` pinned). Expected: every line as the baseline, except lines that end right after a HeliBoard pick or that are new. Each differing line is read and written into the notes with its reason; then `sweep.py accept`, and `test_sweep.py` passes.

- [ ] **Step 5: Version, changelog, the two news files, the README sentence, the notes, the design's "Set in the build", row 34 and the state line.** The changelog says the price as 7.30 has it (a space at the end of a box left after a tap; one backspace more after a tap that was not wanted) and what stays as before.

- [ ] **Step 6: Commit** (`test:` for the list and baseline, `chore: version 0.22.0, with its news and notes`).

- [ ] **Step 7: One independent review of the whole branch** against section 7.30 and this plan's Review Focus; its findings are fixed with tests or written into the notes as deferred. Then stop: merge, push and tag are the owner's word.
