# Work package 10: a comma or a dot behind the word — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** With HeliBoard's setting "Autospace after punctuation" on, a comma, dot, `!` or `?` always ends up directly behind the word, and the space behind a mark is written at once and taken back when the next key shows it is not wanted; with the setting off everything is as 0.9.0; version 0.10.0.

**Architecture:** The rules live in one small class without Android code, `MarkSpace`, that is asked with the key, the end of the text before the cursor, the character behind it and whether the cursor is right behind a space the keyboard wrote, and answers with a `Step`: take the space away or not, write the key or not, write a space or not, and what the next key finds. `InputLogic.handleSeparatorEvent` asks it once per separator key and carries the step out around HeliBoard's own code, which stays in place for everything the step leaves alone. "Right behind the keyboard's space" is a sixth space state, `SpaceState.AFTER_MARK`, so that every place where HeliBoard already ends a space state (a letter, a backspace, a moved cursor, a new field, a tapped word) ends this one too.

**Tech stack:** Kotlin (`MarkSpace`, tests, the recorder, the bench under `suffix-engine/cli`), Java (`InputLogic.java`, `SpaceState.java`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, Python with `adb` for the emulator list.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.15, with "Found while planning" at its end (added with this plan).

## Global constraints

- **With the setting off nothing changes.** `Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION` is false unless the user switched it on. Then no line of this plan's code may write, delete or record anything, and every existing test passes unchanged.
- **The rules hold only where all of this is true:** `settingsValues.mAutospaceAfterPunctuation`, `settingsValues.shouldInsertSpacesAutomatically()`, `settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces`, nothing is selected, and the key reached `handleSeparatorEvent`. Everywhere else: 0.9.0.
- **Marks.** Goal 2 (a space behind the mark): `. , ! ? ; :`, each only if the language lists it in `symbols_followed_by_space` and not in `symbols_preceded_by_space`. Goals 1 and 4 (the mark goes in front of a space): `. , ! ?` under the same two lists.
- **A new space is written only where HeliBoard would write its remembered one:** the conditions of `insertAutomaticSpaceIfOptionsAndTextAllow`, checked with the mark already in the text. Where they refuse, HeliBoard's remembered space stays as armed today. A space that is only moved needs no such check.
- **One space, one owner.** Where a rule of this plan writes a space, `mSpaceState` is not left as `PHANTOM`.
- HeliBoard's tests keep passing as they are, in particular `autospace`, `autospaceButWithTextAfter`, `noAutospaceInUrlField`, `noAutospaceForDetectedUrl`, `noAutospaceForDetectedEmail`, `urlDetectionThings`, `` `don't accidentally detect some other text fields as URI` ``, `` `autospace still happens after "` `` and its two neighbours, `` `autospace in json editor` ``, `` `double space results in period and space, and delete removes the period` ``, and the eleven tests around the automatic space after a tapped form.
- Changes to HeliBoard's files stay small and are marked `// Eklemeli` as before. `MarkSpace` imports nothing of HeliBoard or Android.
- **No word of a real recording in the repository**, and its path is written nowhere in it. `recording.sh` and `replay.sh` on the owner's recording must print after Task 5 what they print on `main`, apart from lines with times; of that comparison only "the same" or the number of differing lines is printed. A recording made on the emulator is pulled into the session's scratch folder only.
- Version 0.10.0, version code 15. No tag in this plan: a release needs the owner's word. `main` is merged and pushed at the end under the owner's standing go-ahead for package commits, after the outgoing commits were searched for anything personal.
- App tests from the repository root after `. suffix-engine/env.sh`, with `ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time; totals are read from `app/build/test-results/testDebugUnitTest/TEST-*.xml`. `InputLogicTest` has one known failure, `insertLetterIntoWordHangulFails`; a HeliBoard class that hangs at the end of a long sequence is run again alone. The bench from `suffix-engine/`: `./gradlew -q :cli:test`.
- Work on the branch `wp10-punctuation`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. New scripts under `suffix-engine/` need `git add -f`.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- **A web address or an e-mail address typed by hand in an ordinary field gets no space inside.** `http://example.net` and `mail@example.com` come out as typed. Tests: HeliBoard's `noAutospaceForDetectedUrl` and `noAutospaceForDetectedEmail` (they fail in Task 2 until the conditions and the slash are right), `` `a slash takes the place of the keyboard's space` `` (Task 3).
- **Two owners for one space.** A word tapped from HeliBoard's suggestions leaves a remembered space, and a mark tapped from the bar is swapped with a typed space; neither may end with two spaces or with a second space at the next letter. Tests `` `a picked word and a mark get one space` `` (Task 2), `` `a mark tapped from the bar gets one space` `` (Task 3).
- **The state outlives its moment.** After the cursor was moved away and back, or the app changed the text, the space before the cursor is the user's: a typed space is written, a dot stays behind it. Tests `` `after the cursor moved the space is the user's` `` (Task 3) and the row "state says own space, text does not end with one" (Task 1).
- **A field that takes no automatic spaces, and the setting off.** A password field with the setting on, and every row with the setting off, come out as 0.9.0. Tests `` `with the setting off every row is as before` `` and `` `no space behind a mark in a password field` `` (Task 2), `` `with the setting off no space line is recorded` `` (Task 5).
- **A correction taken back where no space was written.** The mark corrects the word but a space already follows the cursor: one backspace must put the typed letters back without eating a character of the text behind. Test `` `a correction in front of a space is taken back whole` `` (Task 4).

---

### Task 1: `MarkSpace`, the rules as a table

**Files:**
- Create: `app/src/main/java/io/github/kadirhas/eklemeli/MarkSpace.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/MarkSpaceTest.kt`

**Interfaces:**
- Produces:

```kotlin
object MarkSpace {
    /** [after] at the end of the text. */
    const val END = -1

    /** What the next key finds. */
    enum class Leaves { AS_BEFORE, OWN_SPACE, MOVED_TYPED_SPACE, TYPED_SPACE, OWED_SPACE }

    /**
     * What a separator key does. [takesSpace]: the space before the cursor is deleted first.
     * [writesKey]: false only for a typed space that is already there. [writesSpace]: a space
     * is written behind what the key wrote.
     */
    data class Step(val takesSpace: Boolean, val writesKey: Boolean, val writesSpace: Boolean, val leaves: Leaves)

    @JvmField val NOTHING = Step(false, true, false, Leaves.AS_BEFORE)

    /**
     * [key]: the separator's code point. [before]: the end of the text before the cursor, three
     * code points or more where there are that many, after a word that was being typed is written.
     * [after]: the code point behind the cursor, or [END]. [behindOwnSpace]: the keyboard wrote
     * the space before the cursor and nothing happened since. [closesQuote]: a `"` typed now
     * would close a quote.
     */
    @JvmStatic
    fun step(
        key: Int, before: CharSequence, after: Int, behindOwnSpace: Boolean, closesQuote: Boolean,
        followedBySpace: java.util.function.IntPredicate, precededBySpace: java.util.function.IntPredicate,
    ): Step
}
```

- The rules, first match wins. "A mark" is a key that `followedBySpace` accepts and `precededBySpace` does not. `own` is `behindOwnSpace` and `before` ends with a space; when `behindOwnSpace` is true but `before` does not end with a space, the rows for "not own" apply.

| # | When | Step (takesSpace, writesKey, writesSpace, leaves) |
|---|---|---|
| 1 | own, key is a space | false, false, false, `TYPED_SPACE` |
| 2 | own, key is `\n` | true, true, false, `AS_BEFORE` |
| 3 | own, key is a mark out of `. , ! ?` | true, true, true, `OWN_SPACE` |
| 4 | own, key is `"` and `closesQuote`, or its type is `Character.END_PUNCTUATION`, or it is `”` | true, true, false, `OWED_SPACE` if `followedBySpace` accepts the key or it is `"`, else `AS_BEFORE` |
| 5 | own, key is `/` | true, true, false, `AS_BEFORE` |
| 6 | own, any other key | `NOTHING` |
| 7 | not own, key is a mark out of `. , ! ?`, `before` ends with a letter and exactly one space | true, true, `spaceFits`, `MOVED_TYPED_SPACE` if `spaceFits` else `AS_BEFORE` |
| 8 | not own, key is a mark out of `. , ! ? ; :`, `before` ends with a letter, and `spaceFits` | false, true, true, `OWN_SPACE` |
| 9 | anything else | `NOTHING` |

`spaceFits`: `after` is `END`, `\n`, or a letter or digit (`Character.isLetterOrDigit`). "A letter" is `Character.isLetter` of the code point.

- [ ] **Step 1: Write the failing test.** `MarkSpaceTest`, plain JUnit, no Robolectric. A helper `step(key: Char, before: String, after: Int = MarkSpace.END, own: Boolean = false, closesQuote: Boolean = false, followed: String = ".,;:!?)]}&$€£", preceded: String = "([{&")`. One test per row group, each row an `assertEquals` with the input in its message:

```kotlin
private val write = MarkSpace.Step(false, true, true, MarkSpace.Leaves.OWN_SPACE)
private val swap = MarkSpace.Step(true, true, true, MarkSpace.Leaves.MOVED_TYPED_SPACE)
private val move = MarkSpace.Step(true, true, true, MarkSpace.Leaves.OWN_SPACE)
private fun take(leaves: MarkSpace.Leaves) = MarkSpace.Step(true, true, false, leaves)

@Test fun aMarkBehindAWordGetsASpace() {
    for (mark in ".,!?;:") assertEquals(write, step(mark, "Gelirken"), "$mark")
    assertEquals(write, step('.', "yaptı"))
    assertEquals(write, step(',', "hello", after = 't'.code))
    assertEquals(write, step(',', "hello", after = '5'.code))
    assertEquals(write, step(',', "hello", after = '\n'.code))
}
@Test fun noSpaceWhereOneFollowsOrASignDoes() {
    assertEquals(MarkSpace.NOTHING, step(',', "hello", after = ' '.code))
    assertEquals(MarkSpace.NOTHING, step(',', "hello", after = ')'.code))
}
@Test fun aMarkBehindADigitASignOrNothingIsLeftAlone() {
    for (before in listOf("3", "10", "\"hello\"", "(geldim)", "", "5 ", "a  ", "Tamam. "))
        for (mark in ".,") assertEquals(MarkSpace.NOTHING, step(mark, before), "$before$mark")
}
@Test fun aMarkTakesThePlaceOfOneSpaceBehindAWord() {
    for (mark in ".,!?") assertEquals(swap, step(mark, "Gelirken "), "$mark")
    assertEquals(MarkSpace.NOTHING, step(';', "geldim "))
    assertEquals(MarkSpace.NOTHING, step(':', "geldim "))
    assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step(',', "hello ", after = ' '.code))
}
@Test fun otherKeysAreLeftAlone() {
    for (key in "()&$-/\" \n") assertEquals(MarkSpace.NOTHING, step(key, "geldim"), "$key")
    assertEquals(MarkSpace.NOTHING, step('\n', "geldim "))
    assertEquals(MarkSpace.NOTHING, step(' ', "geldim "))
}
@Test fun behindTheKeyboardsSpace() {
    for (mark in ".,!?") assertEquals(move, step(mark, "Tamam. ", own = true), "$mark")
    assertEquals(MarkSpace.NOTHING, step(':', "Geldim. ", own = true))
    assertEquals(MarkSpace.NOTHING, step(';', "Geldim. ", own = true))
    for (bracket in ")]}") assertEquals(take(MarkSpace.Leaves.OWED_SPACE), step(bracket, "(geldim. ", own = true), "$bracket")
    assertEquals(take(MarkSpace.Leaves.OWED_SPACE), step('"', "\"geldim. ", own = true, closesQuote = true))
    assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step('”', "“geldim. ", own = true))
    assertEquals(MarkSpace.NOTHING, step('"', "Tamam. ", own = true))
    assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step('/', "http: ", own = true))
    assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step('\n', "Tamam. ", own = true))
    assertEquals(MarkSpace.Step(false, false, false, MarkSpace.Leaves.TYPED_SPACE), step(' ', "Tamam. ", own = true))
    for (key in "(-&$@") assertEquals(MarkSpace.NOTHING, step(key, "Tamam. ", own = true), "$key")
}
@Test fun theStateSaysOwnSpaceButTheTextDoesNotEndWithOne() {
    assertEquals(write, step(',', "Tamam", own = true))
    assertEquals(MarkSpace.NOTHING, step(' ', "Tamam", own = true))
}
@Test fun aLanguageThatWritesASpaceInFrontOfAMark() { // French
    val preceded = "([{&;:!?"
    assertEquals(MarkSpace.NOTHING, step('?', "Bonjour", preceded = preceded))
    assertEquals(MarkSpace.NOTHING, step('?', "Bonjour ", preceded = preceded))
    assertEquals(MarkSpace.NOTHING, step('!', "Bonjour. ", own = true, preceded = preceded))
    assertEquals(write, step(',', "Bonjour", preceded = preceded))
    assertEquals(swap, step('.', "Bonjour ", preceded = preceded))
    assertEquals(MarkSpace.NOTHING, step(',', "hello", followed = ""))
}
```

- [ ] **Step 2: Run it.** `./gradlew -q :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.MarkSpaceTest'`. Expected: does not compile, `MarkSpace` unresolved.
- [ ] **Step 3: Write `MarkSpace`** with the interface and the table above.
- [ ] **Step 4: Run it again.** Expected: 8 tests, 0 failed.
- [ ] **Step 5: Commit.** `feat: the rules for a space next to a mark, as a table`

### Task 2: a mark behind a word gets its space, and takes a typed one's place

Goals 1, 2 and 3 of the spec, and the rows with the setting off.

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/SpaceState.java`
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`handleSeparatorEvent`, `insertAutomaticSpaceIfOptionsAndTextAllow`)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Consumes: `MarkSpace.step(...)`, `MarkSpace.Step`, `MarkSpace.Leaves` (Task 1).
- Produces:
  - `SpaceState.AFTER_MARK = 5`: the space before the cursor was written by the keyboard behind a mark; a backspace deletes it as any character.
  - `private boolean automaticSpaceAllowed(SettingsValues)` in `InputLogic`: the condition of `insertAutomaticSpaceIfOptionsAndTextAllow`, taken out of it unchanged and used by it.
  - `private MarkSpace.Step markSpaceStep(Event, InputTransaction)`: `MarkSpace.NOTHING` unless the conditions of "The rules hold only where" are true; else `MarkSpace.step` with `mConnection.getTextBeforeCursor(4, 0)`, the first code point of `mConnection.getTextAfterCursor(1, 0)` or `MarkSpace.END`, `behindOwnSpace` = the transaction's space state is `AFTER_MARK` or `SWAP_PUNCTUATION`, `closesQuote` = `mConnection.isInsideDoubleQuoteOrAfterDigit()`, and the two lists of `settingsValues`.
  - How `handleSeparatorEvent` carries a step out (Tasks 3 to 5 build on this order):
    1. The block for the automatic space after a tapped form and the writing of the word that was being typed stay first, unchanged.
    2. `step = markSpaceStep(...)`. If `!step.writesKey`: `mSpaceState = SpaceState.WEAK`, `inputTransaction.setRequiresUpdateSuggestions()`, return (the double-space countdown is not started). If `step.takesSpace`: `mConnection.removeTrailingSpace()`.
    3. HeliBoard's code runs as it is and writes the key. When the step is not `NOTHING`, `tryStripSpaceAndReturnWhetherShouldSwapInstead` is not called (no swap, no second strip).
    4. After it, unless `isInlineEmojiSearchAction()`: if `step.writesSpace` and (`step.takesSpace` or `automaticSpaceAllowed(settingsValues)`), a space is written, `mSpaceState` becomes `AFTER_MARK` for `OWN_SPACE` and `SWAP_PUNCTUATION` for `MOVED_TYPED_SPACE`, and `inputTransaction.setRequiresUpdateSuggestions()` is called, so that the bar shows what it shows after a typed space. If the space was not written, `mSpaceState` stays what HeliBoard's code made it. `OWED_SPACE` sets `SpaceState.PHANTOM`.

- [ ] **Step 1: Pin today's behaviour.** In `InputLogicTest`, a new section "package 10: a space next to a mark". This test is written before any change and must pass at once and at the end:

```kotlin
@Test fun `with the setting off every row is as before`() {
    for ((typed, held) in listOf(
        "hello,you" to "hello,you", "hello.you" to "hello.you", "hello ,you" to "hello ,you", "hello .you" to "hello .you",
        "hello..." to "hello...", "ne?!" to "ne?!", "(geldim.)" to "(geldim.)", "geldim.:)" to "geldim.:)", "3,5" to "3,5",
    )) {
        reset()
        chainInput(typed)
        assertEquals(held, text, typed)
    }
    reset()
    pickSuggestion("hello")
    chainInput(",you")
    assertEquals("hello, you", text) // HeliBoard's remembered space after a tapped word, as before
}
```

Run: `./gradlew -q :app:testDebugUnitTest --tests 'helium314.keyboard.latin.InputLogicTest'`. Expected: this test passes; the class has its one known failure.

- [ ] **Step 2: Write the failing tests.** `private fun markSpaceOn() = latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }`.

```kotlin
@Test fun `a mark behind a typed word gets its space at once`() {
    for (mark in ".,!?;:") {
        reset(); markSpaceOn()
        chainInput("hello$mark")
        assertEquals("hello$mark ", text)
        assertEquals(SpaceState.AFTER_MARK, spaceState)
        chainInput("you")
        assertEquals("hello$mark you", text)
    }
}
@Test fun `a picked word and a mark get one space`() {
    markSpaceOn()
    pickSuggestion("hello")
    input(',')
    assertEquals("hello, ", text)
    chainInput("you")
    assertEquals("hello, you", text)
}
@Test fun `a mark behind a tapped form with its automatic space gets the space`() {
    markSpaceOn()
    chainInput("yap")
    pickContinuation("yapacak")
    assertEquals("yapacak ", text)
    input(',')
    assertEquals("yapacak, ", text)
    assertEquals(SpaceState.AFTER_MARK, spaceState) // the user typed no space: a backspace deletes it plainly
    chainInput("sonra")
    assertEquals("yapacak, sonra", text)
}
@Test fun `a slid word and a mark get one space`() {
    markSpaceOn()
    glideTypingInput("hello")
    input(',')
    chainInput("you")
    assertEquals("hello, you", text)
}
@Test fun `no space where one follows the cursor`() {
    markSpaceOn()
    setText("hello there"); setCursorPosition(5)
    input(',')
    assertEquals("hello, there", text)
    assertEquals("hello,", textBeforeCursor)
}
@Test fun `a space is written in front of a letter behind the cursor`() {
    markSpaceOn()
    setText("hellothere"); setCursorPosition(5)
    input(',')
    assertEquals("hello, there", text)
}
@Test fun `a mark behind a digit or a sign is left to HeliBoard`() {
    for ((typed, held) in listOf("3,5" to "3,5", "10.30" to "10.30", "(hello).you" to "(hello). you")) {
        reset(); markSpaceOn()
        chainInput(typed)
        assertEquals(held, text, typed)
    }
}
@Test fun `a mark takes the place of a typed space`() {
    for (mark in ".,!?") {
        reset(); markSpaceOn()
        chainInput("hello $mark")
        assertEquals("hello$mark ", text)
        assertEquals(SpaceState.SWAP_PUNCTUATION, spaceState)
        chainInput("you")
        assertEquals("hello$mark you", text)
    }
    reset(); markSpaceOn()
    setText("hello ")
    input('.')
    assertEquals("hello. ", text) // a space that stood there counts as typed
}
@Test fun `a colon or semicolon after a typed space stays behind it`() {
    for (typed in listOf("geldim :)", "geldim ;)")) {
        reset(); markSpaceOn()
        chainInput(typed)
        assertEquals(typed, text)
    }
    reset(); markSpaceOn()
    setText("hello  ") // two spaces: neither is taken
    input('.')
    assertEquals("hello  .", text)
}
@Test fun `the next word starts with a capital after a dot and not after a comma`() {
    markSpaceOn()
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
    chainInput("tamam.")
    assertEquals(TextUtils.CAP_MODE_SENTENCES, latinIME.mInputLogic.getCurrentAutoCapsState(settingsValues))
    reset(); markSpaceOn()
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
    chainInput("tamam,")
    assertEquals(0, latinIME.mInputLogic.getCurrentAutoCapsState(settingsValues))
}
@Test fun `the bar after a mark is the bar after a typed space`() {
    chainInput("hello, "); handleMessages() // setting off: the space is typed
    val afterTypedSpace = latinIME.mInputLogic.mSuggestedWords.let { words -> (0 until words.size()).map { words.getWord(it) } }
    reset(); markSpaceOn()
    chainInput("hello,"); handleMessages()
    assertEquals(afterTypedSpace, latinIME.mInputLogic.mSuggestedWords.let { words -> (0 until words.size()).map { words.getWord(it) } })
}
@Test fun `no space behind a mark in a password field`() {
    markSpaceOn()
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
    chainInput("hello,you")
    assertEquals("hello,you", text)
}
```

- [ ] **Step 3: Run them.** Expected: the eleven new tests fail on their first assertion about the text or the state (`AFTER_MARK` unresolved until `SpaceState` has it: add the constant first and run again to see the text assertions fail), except `` `a colon or semicolon after a typed space stays behind it` ``, `` `a mark behind a digit or a sign is left to HeliBoard` `` and `` `no space behind a mark in a password field` ``, which pin what must not change and pass.
- [ ] **Step 4: Implement** `SpaceState.AFTER_MARK`, `automaticSpaceAllowed`, `markSpaceStep` and the four-part order in `handleSeparatorEvent` as the Interfaces block says. Steps that Task 3 completes (`!writesKey`, `takesSpace` for the rows behind the keyboard's own space) are carried out here already, since the order is one piece of code; their tests come in Task 3.
- [ ] **Step 5: Run `InputLogicTest`.** Expected: all new tests pass; `noAutospaceForDetectedUrl` may fail until Task 3's slash is in (`http: //`): if it does, note it in the ledger and go on to Task 3 before committing; every other existing test passes, one known failure.
- [ ] **Step 6: Commit** (together with Task 3 if `noAutospaceForDetectedUrl` was red). `feat: a mark behind a word gets its space at once and takes a typed space's place`

### Task 3: right behind the keyboard's space

Goals 4 and 5.

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`handleFunctionalEvent` for shift; whatever of the order of Task 2 the tests below still find wrong)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Consumes: the order of Task 2; `SpaceState.AFTER_MARK`.
- Produces: with `sv.mShiftRemovesAutospace` on, a press on shift in state `AFTER_MARK` deletes the space before the cursor and sets `SpaceState.NONE`, next to the existing line that drops the remembered space. A test helper `private fun tapMarkOnBar(mark: Char)` that hands `inputLogic.onCodeInput` the event of `Event.createPunctuationSuggestionPickedEvent` for the mark, as `LatinIME` does for a tap on the punctuation bar.

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `a mark typed behind the keyboard's space moves in front of it`() {
    for ((typed, held) in listOf("tamam..." to "tamam... ", "ne?!" to "ne?! ", "ne ?!" to "ne?! ", "tamam.," to "tamam., ")) {
        reset(); markSpaceOn()
        chainInput(typed)
        assertEquals(held, text, typed)
        assertEquals(SpaceState.AFTER_MARK, spaceState, typed)
    }
}
@Test fun `a colon behind the keyboard's space is written behind it`() {
    markSpaceOn()
    chainInput("geldim.:)")
    assertEquals("geldim. :)", text)
}
@Test fun `a closing bracket or quote takes the place of the keyboard's space`() {
    for ((typed, held) in listOf("(geldim.)sonra" to "(geldim.) sonra", "\"geldim.\"sonra" to "\"geldim.\" sonra", "tamam:)" to "tamam:)")) {
        reset(); markSpaceOn()
        chainInput(typed)
        assertEquals(held, text, typed)
    }
}
@Test fun `a slash takes the place of the keyboard's space`() {
    markSpaceOn()
    chainInput("http://")
    assertEquals("http://", text)
}
@Test fun `enter takes the keyboard's space away`() {
    markSpaceOn()
    chainInput("tamam.")
    input('\n')
    assertEquals("tamam.\n", text)
}
@Test fun `a typed space behind the keyboard's space is not added`() {
    markSpaceOn()
    chainInput("tamam,")
    press(' ')
    assertEquals("tamam, ", text)
    assertEquals(SpaceState.WEAK, spaceState)
    input(' ') // from here on the space counts as typed
    assertEquals("tamam,  ", text)
}
@Test fun `one backspace deletes the keyboard's space and the next the mark`() {
    markSpaceOn()
    chainInput("tamam,")
    functionalKeyPress(KeyCode.DELETE)
    assertEquals("tamam,", text)
    chainInput("x")
    assertEquals("tamam,x", text) // nothing writes the space again
    reset(); markSpaceOn()
    chainInput("tamam,")
    functionalKeyPress(KeyCode.DELETE); functionalKeyPress(KeyCode.DELETE)
    assertEquals("tamam", text)
}
@Test fun `a backspace after a mark took a typed space's place puts the space back`() {
    markSpaceOn()
    chainInput("add .")
    assertEquals("add. ", text)
    functionalKeyPress(KeyCode.DELETE)
    assertEquals("add .", text)
    chainInput("x")
    assertEquals("add .x", text)
}
@Test fun `a mark tapped from the bar gets one space`() {
    markSpaceOn()
    chainInput("hello ")
    tapMarkOnBar('.')
    assertEquals("hello. ", text)
    chainInput("you")
    assertEquals("hello. you", text)
    reset(); markSpaceOn()
    chainInput("hello")
    tapMarkOnBar(',')
    assertEquals("hello, ", text)
}
@Test fun `after the cursor moved the space is the user's`() {
    markSpaceOn()
    chainInput("tamam.")
    setCursorPosition(0); setCursorPosition(7)
    input(' ')
    assertEquals("tamam.  ", text)
    reset(); markSpaceOn()
    chainInput("tamam.")
    setCursorPosition(0); setCursorPosition(7)
    input('.')
    assertEquals("tamam. .", text)
}
@Test fun `the dot of two typed spaces stays HeliBoard's`() {
    markSpaceOn()
    chainInput("hello")
    input(' '); input(' ')
    assertEquals("hello. ", text)
    assertEquals(SpaceState.DOUBLE, spaceState)
    functionalKeyPress(KeyCode.DELETE)
    assertEquals("hello ", text) // as `double space results in period and space, and delete removes the period`
}
```

and to `` `with the setting off every row is as before` `` the rows `"http://" to "http://"`, `"tamam:)" to "tamam:)"`, `"tamam,  " to "tamam,  "`.

- [ ] **Step 2: Run them.** Expected: each fails or passes for a reason read off the order of Task 2; a test that passes at once is one whose step Task 2 already carried out. Write in the ledger which did. `urlDetectionThings` (its last block, shift after `bla.`) fails with `bla. c` until Step 3.
- [ ] **Step 3: Implement** the shift line and fix what the tests found.
- [ ] **Step 4: Run `InputLogicTest`.** Expected: every test of Tasks 2 and 3 passes, HeliBoard's tests of the Global Constraints pass, one known failure.
- [ ] **Step 5: Commit.** `feat: the keyboard's space behind a mark is taken back when the next key shows it is not wanted`

### Task 4: one backspace after a correction puts the typed letters back

Goal 6.

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`handleSeparatorEvent`, `revertCommit`)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Consumes: part 4 of the order of Task 2.
- Produces: when part 4 wrote a new space (not a moved one) and the key's event wrote the word that was being typed, `mLastComposedWord` is replaced by a copy whose `mSeparatorString` is the mark and a space (`new LastComposedWord(old.mEvents, old.mInputPointers, old.mTypedWord, old.mCommittedWord, old.mSeparatorString + " ", old.mNgramContext, old.mCapitalizedMode)`), in a helper `private void lastSeparatorGotItsSpace()`. `revertCommit` then deletes and writes both, as it does for any separator string; after it wrote a separator of a mark and a space, `mSpaceState = SpaceState.AFTER_MARK`. A test helper `private fun autocorrectedBy(suggestion: String, typedWord: String, separator: Char)`, of which `getAutocorrectedWithSpaceAfter` becomes the case with a space.

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `one backspace after a correction by a mark puts the typed letters back`() {
    markSpaceOn()
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
    chainInput("hullo")
    autocorrectedBy("hello", "hullo", ',')
    assertEquals("hello, ", text)
    functionalKeyPress(KeyCode.DELETE)
    assertEquals("hullo, ", text)
    press(' ')
    assertEquals("hullo, ", text) // still the keyboard's space
    chainInput("you")
    assertEquals("hullo, you", text)
}
@Test fun `a correction in front of a space is taken back whole`() {
    markSpaceOn()
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
    setText(" there"); setCursorPosition(0)
    chainInput("hullo")
    autocorrectedBy("hello", "hullo", ',')
    assertEquals("hello, there", text)
    functionalKeyPress(KeyCode.DELETE)
    assertEquals("hullo, there", text)
}
@Test fun `with the setting off a correction by a mark is taken back as before`() {
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
    chainInput("hullo")
    autocorrectedBy("hello", "hullo", ',')
    assertEquals("hello,", text)
    functionalKeyPress(KeyCode.DELETE)
    assertEquals("hullo,", text)
}
```

- [ ] **Step 2: Run them.** Expected: the first fails after the backspace (the text holds `hullo,` and a space too many or too few, or `revertCommit`'s check throws); the second and third pass (they pin what must hold).
- [ ] **Step 3: Implement** `lastSeparatorGotItsSpace()` and the line in `revertCommit`.
- [ ] **Step 4: Run `InputLogicTest`.** Expected: all pass, one known failure.
- [ ] **Step 5: Commit.** `feat: a correction made by a mark is taken back with the mark and its space`

### Task 5: the recording says what happened to the space, and the bench reads it

Goal 7.

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `RecordingLines.kt`; `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`handleSeparatorEvent`, the shift line of Task 3)
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `ReplayCases.kt`
- Modify: `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (7.12: the new line in the list of what a recording holds)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingLinesTest.kt`, `RecordingTest.kt`; `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`; `suffix-engine/cli/src/test/kotlin/suffixchain/cli/RecordingFileTest.kt`, `ReplayCasesTest.kt`

**Interfaces:**
- Produces:
  - A line `{"e":"space","t":<ms>,"what":"written"|"moved"|"taken"|"kept"}`: `RecordingLines.space(t: Long, what: String)`.
  - `@JvmStatic fun space(what: String, endsWord: Boolean)` in both `Recording` objects (`= Unit` without the recorder). With the recorder: the held undo is written first, then the line; if `endsWord` and `what == "written"`, `lastSeparator` gets a space, so that the backspace line of a correction taken back says the whole of what went (`gelirken, `).
  - `InputLogic` calls it once per key at the end of `handleSeparatorEvent`, only where the conditions of "The rules hold only where" are true: `moved` when a space was taken away (by the step, or by the block for the automatic space after a tapped form) and one was written; `written` when one was written only; `taken` when the step took one and none was written; `kept` when the step wrote no key. `endsWord` is true where `lastSeparatorGotItsSpace()` ran. The shift line of Task 3 calls `space("taken", false)`.
  - Bench: `"space" to listOf("what")` in `RecordingFile.FIELDS`; `"space"` in `ReplayCases.BETWEEN`; in `meantAfter`, a `space` line with `what` `written` between the `word` line and the first backspace makes the separator one character longer.

- [ ] **Step 1: Write the failing tests.**
  - `RecordingLinesTest`: `RecordingLines.space(2600, "written")` is `{"e":"space","t":2600,"what":"written"}`, in the style of the table that holds `"undo" to RecordingLines.undo(...)`.
  - `RecordingTest`, `aFixTakenBackBehindAMarkWithItsSpaceDeletesAllOfIt`: `Recording.word("gelirkem", "gelirken", false, ",")`, `Recording.space("written", true)`, `Recording.undo("fix", "gelirkem")`, `Recording.backspace("gelirken, ", "gelirkem, ", null, false, false)`; the kinds are `word, space, backspace, undo`, and the backspace line has `deleted` `gelirken, ` and `what` `word`.
  - `InputLogicTest`, in the recording section:

```kotlin
@Test fun `the recording says what happened to the space next to a mark`() {
    for ((typed, lines) in listOf(
        "hello," to listOf("written"), "hello ." to listOf("moved"), "tamam.." to listOf("written", "moved"),
        "(geldim.)" to listOf("written", "taken"), "geldim.:" to listOf("written"), "3,5" to emptyList(),
    )) {
        reset(); markSpaceOn(); startRecording()
        chainInput(typed)
        assertEquals(lines, recorded("space").map { it.string("what") }, typed)
    }
    reset(); markSpaceOn(); startRecording()
    chainInput("tamam,"); press(' ')
    assertEquals(listOf("written", "kept"), recorded("space").map { it.string("what") })
    assertEquals(listOf("word", "space"), kinds().filter { it == "word" || it == "space" }.take(2)) // behind the word's line
}
@Test fun `with the setting off no space line is recorded`() {
    for (typed in listOf("hello,you", "hello .", "tamam...", "(geldim.)")) {
        reset(); startRecording()
        chainInput(typed)
        assertEquals(emptyList(), recorded("space"), typed)
    }
}
```

  - `RecordingFileTest` (bench): a recording with a `space` line is read; one whose `space` line lacks `what` is refused with the line's number.
  - `ReplayCasesTest`, `aWordEndedByAMarkWithItsSpaceIsReadAsOneEndedByASpace`: built like `afterOnlyTheSpaceOfGeldin`: the made-up recording's `word` line of `geldin` with `"sep":","`, a line `{"e":"space","t":…,"what":"written"}` behind it, two backspace lines that delete the space and the comma, then the pick of `geldim`: `meant` is `geldim`; without the pick `geldin`; and with a third backspace line that deletes a letter and no `word` or `pick` behind it, what `meantAfter` answers today for a word changed by hand.
- [ ] **Step 2: Run them.** App: `RecordingLinesTest`, `RecordingTest`, `InputLogicTest`; bench: `./gradlew -q :cli:test` from `suffix-engine/`. Expected: the app tests do not compile (`space` unresolved); the bench tests fail with "unknown kind of line" and a wrong `meant`.
- [ ] **Step 3: Implement** the line, the two `space` functions, the calls and the three bench changes; add the line to the list in design 7.12.
- [ ] **Step 4: Run all of them, and every recording test class** (`io.github.kadirhas.eklemeli.recording.*`, one class at a time). Expected: all pass. Then `recording.sh` and `replay.sh` on the owner's recording, on `main` and on the branch: print only "the same" or the number of differing lines, times left out.
- [ ] **Step 5: Commit.** `feat: the recording says what the keyboard did with a space next to a mark`

### Task 6: on the emulator, versioned and written up

**Files:**
- Create: `suffix-engine/emulator/mark-list.txt`, `suffix-engine/emulator/type_marks.py`, `suffix-engine/emulator/test_type_marks.py`
- Create: `docs/wp10-notes.md`
- Modify: `app/build.gradle.kts` (`versionCode = 15`, `versionName = "0.10.0"`), `CHANGELOG.md`, the design doc (state line and outline row 10: built)

**Interfaces:**
- Produces: `type_marks.py run <list> <label> [--package P] [--out DIR] [--pause S]` and `type_marks.py compare <a.tsv> <b.tsv>`, in the manner of `type_list.py`. A line of the list is `<keys><TAB><what the field should hold>`; in `<keys>` a letter is its key on the Turkish layout, `_` the space, `<` the backspace, `^` enter, `L` `C` `R` a tap on the left, middle or right slot of the bar, and a mark or digit the key that writes it, on the page that has it (the script changes the page and comes back). Key centres are a table at the top of the script, for the 1080-pixel-wide emulator with the number row shown; those of the symbols page are measured once from a screenshot. `run` clears the field before each line, types it, reads the field and writes `<label>.tsv` with keys, expected, got. `compare` prints how many lines each file got as expected and every line on which the two differ.

- [ ] **Step 1: The list.** About 40 lines, made-up text: the nine rows of the spec's table; `...`, `?!`, a mark after a typed space and one backspace, a word and a mark and two backspaces; `(geldim.)`, `"geldim."`, `geldim.:)`, `geldim :)`; `3,5`, `10.30`; enter after a dot; two typed spaces behind a word, and behind a mark; a tapped form and a comma, a tapped form and a dot; a next-word guess and a comma; a word the space would correct, a comma, one backspace; `google.com` and one with a backspace after the dot; `http://`. Expected values are what this plan's rules give with the setting on.
- [ ] **Step 2: The script's parser, test first.** `test_type_marks.py`: a line is split into its taps (a mark on the symbols page gives the page key, the mark's key and the page key back; `L` gives the bar's left slot), a comment line and an empty line are skipped, `compare` counts and lists. Run: `python3 -m unittest suffix-engine/emulator/test_type_marks.py`. Expected: fails, no module; then write `type_marks.py`; expected: passes.
- [ ] **Step 3: Version and builds.** Set 0.10.0 and 15. Build the debug, release and recording packages; `.github/check-apks.sh` passes on the two signed ones (the signing values come from the environment and are never printed).
- [ ] **Step 4: Three runs,** each in a message field, Turkish layout, English added: the 0.9.0 debug package with the setting on; the new one with the setting on; the new one with the setting off. Then the nine rows once more in a search field with the new package, setting on. The `.tsv` files stay outside the repository, in `/home/kadirhas/.local/share/eklemeli-wp10-emulator/`. Expected: new build, setting on: every line as the list expects; new build, setting off: every line as 0.9.0 with the setting off would hold it, checked by `compare` against a fourth run of 0.9.0 with the setting off. Every line that differs from its expectation is looked at on the screen and is either a fault (fix it, with a test in `InputLogicTest` that fails first) or a wrong expectation (say why in the notes).
- [ ] **Step 5: A recording on the emulator.** Install the recording package, switch recording on, type six lines of the list, share the file, pull it into the session's scratch folder, and run `suffix-engine/recording.sh` and `suffix-engine/replay.sh` on it. Expected: both read it without a format error, and the file holds `space` lines with all four values.
- [ ] **Step 6: Write up.** `docs/wp10-notes.md`: what was built; the table of the spec with a third column for 0.10.0; the three runs as counts (lines as expected out of lines typed, per run) and every line that differs between 0.9.0 and 0.10.0 with the setting on; what was decided while building (the ledger's rulings); what is not built (the spec's non-goals, and anything found). `CHANGELOG.md`, 0.10.0: what changes for someone with the setting on, that nothing changes with it off, where the setting is, and how to type `google.com` (one backspace after the dot). Design doc: package 10 built.
- [ ] **Step 7: Run every app test class and the bench once more** on the final code. Expected: as before the package plus the new tests; the known failures only.
- [ ] **Step 8: Commit.** `feat: version 0.10.0, a comma or a dot sits behind the word` and `docs: package 10, what was built and seen on the emulator`

After Task 6: one review of the whole branch by a fresh reviewer, one pass of fixes, then merge and push of `main` as the Global Constraints say. No tag.
