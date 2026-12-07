# Work package 8, second half: the keyboard — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The keyboard fixes a digit of the number row that was hit for the letter under it, offers on the bar the far more common word that a typed word may have been meant as, and its recording says enough for the bench to replay a recording of this version; version 0.8.0.

**Architecture:** The engine gets the rule the keyboard uses (`FixRule.KEYBOARD`: today's rule, digits, and the two numbers for a word as typed), and `SpaceRule` never lets the space write a fix for a word as typed. The app hands the number-row keys and that rule to `KeyGrid`, hands the taps over also for a word its dictionaries have, and shows the engine's word for a word as typed in one slot of the bar. The recording writes what the bench could not know, and the bench answers each session under the rule its version had.

**Tech stack:** Kotlin (app, and the engine and cli modules under `suffix-engine/`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, the Android emulator for the last check.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.13 ("The keyboard half"). The first half's results and the owner's decisions of 2026-12-07: `docs/wp8-notes.md`.

## Global constraints

- **No word of a real recording in the repository:** not in tests, notes, commit messages, this plan, or any file inside the project folder. Everything uses made-up words. From a real recording only counts and categories are printed, never typed text.
- **The owner's decisions (2026-12-07):** into the keyboard goes a digit for a letter, and nothing else is written at the space. A fix for a typo that is a word is offered on the bar and not written at the space. A letter too many, a letter missing, a Turkish letter mix-up and "a reading by spelling alone yields" stay off.
- HeliBoard's own rule for its own corrections stays: it never corrects a word with a digit (`Suggest.kt`, the line with `wordComposer.hasDigits()` in its own conditions is not touched). Where HeliBoard has a correction of its own, it still wins.
- Nothing about taps is stored outside a recording.
- The engine module stays free of Android code, keyboard layouts and Turkish rules: JVM 11 bytecode, no dependency besides the Kotlin standard library.
- With `FixRule.TAPS` and `FixRule.ONE_LETTER` every answer of the engine stays what it is.
- The bench reads recordings of 0.7.0, 0.7.1 and 0.8.0. For the recording of 0.7.1 its report is the same as before this plan, except the rows of the settings for a typo that is a word (now offered, not written) and the new row of the keyboard's rule.
- Version 0.8.0, version code 13. No tag and no push in this plan; a push and a release each need the owner's word.
- Build and test the engine and cli from `suffix-engine/` after `. ./env.sh`: `./gradlew :engine:test :cli:test -q`. App tests from the repository root with `ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`: `./gradlew :app:testDebugUnitTest --tests '<class>' -q`, one class at a time. `InputLogicTest` has one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- Work on the branch `wp8-keyboard`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- A digit that was meant stays, at the space and on the bar: `a4`, `mp3`, a number, a word of another language with a digit, and a digit between letters touched in the middle of its key. Tests `aDigitThatWasMeantStays` (Task 2, `SuggestTest`) and `aDigitTouchedInItsMiddleStays` (Task 2, `InputLogicTest`).
- A digit that did not come from a touch on the number row (the popup of a letter key, a word reopened by the cursor) is never read as a letter, and the keyboard without a number row answers as before: test `aDigitWithoutATouchOnTheNumberRowStays` (Task 2, `SuffixChainTest`), and on the emulator a digit typed on the symbols layout (Task 6).
- HeliBoard's own correction for a word with a digit is still never written: test `theKeyboardsOwnCorrectionStillLeavesAWordWithADigit` (Task 2, `SuggestTest`).
- The word offered for a word as typed is never written by the space, also with auto-correction on and no correction of HeliBoard's, and it never takes the centre from HeliBoard's own correction: tests `theSpaceLeavesAWordThatHasAnOffer` (Task 3, `InputLogicTest`) and `anOfferNeverTakesTheCentre` (Task 3, `SuffixBarTest`).
- A recording of 0.7.1 gives the same proof and the same known misses as before (4,822 of 4,825 lines; 879 of 879 written words; 38 known misses among whole words): checked by a real replay in Task 5, and by the unchanged tests on the made-up recording.

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (modify) | `FixRule.KEYBOARD` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SpaceRule.kt` (modify) | a fix for a word as typed is never written |
| `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`, `KeyboardPicture.kt` (modify) | the number row joins the picture; readings carry the keyboard's rule |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (modify) | taps also for a dictionary word; the questions asked, for the recording |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (modify) | the offer and its slot |
| `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (modify) | a digit fix may be written; the offer reaches the bar |
| `app/src/recorder/.../recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/.../recording/Recording.kt` (modify) | the new fields of an `engine` line |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `ReplayCases.kt`, `Replay.kt`, `ReplayReport.kt`, `Main.kt` (modify) | a session's version, the new fields, the rule a session was recorded with |
| `suffix-engine/cli/src/test/resources/made-up-recording-0.8.txt` (new) | a made-up session of 0.8.0 |
| `app/build.gradle.kts`, `CHANGELOG.md`, `docs/wp8-notes.md`, the design document (modify) | version 0.8.0 and the record |

---

### Task 1: The keyboard's rule, and a word as typed is offered only

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt`, `SpaceRule.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt`, `SpaceRuleTest.kt`, and the bench tests that assumed a written word fix (`ReplayTest.kt`, `ReplayReportTest.kt`)

**Interfaces:**
- Produces: `FixRule.KEYBOARD: FixRule` = `FixRule.MISSED.copy(wordSupport = 0.3, wordTimes = 10.0)`. `SpaceRule.mayWrite(facts, FixFor.A_WORD, …)` is `false` for any facts. The bench setting named `keyboard`.

The two numbers: every setting tried in the first half (tap 0.3 to 0.8, 3 to 20 times as often) touches the same two words of the recording; with 10 times and more no other right word gets an offer. 0.3 is what a fix for the start of a word needs today (`startSupport`).

- [ ] **Step 1: Write the failing tests**

`PersonalEngineTest`:
```kotlin
@Test
fun theKeyboardsRuleIsTheMeasuredOneWithAnOfferForAWord() =
    assertEquals(FixRule.MISSED.copy(wordSupport = 0.3, wordTimes = 10.0), FixRule.KEYBOARD)
```
`SpaceRuleTest`: `aFixForAWordAsTypedIsNeverWritten`: with facts that let every other kind through (`correctionOn = true`, `composing = true`, everything else false), `mayWrite(facts, FixFor.A_WORD, packSentence = true)` is `false`, and the same call with `FixFor.UNKNOWN_LETTERS` is `true`.

- [ ] **Step 2: Run them, see both fail** (`KEYBOARD` unresolved; `A_WORD` gives `true`).

- [ ] **Step 3: Add `FixRule.KEYBOARD` with a KDoc that names the owner's decision and `docs/wp8-notes.md`; make the `A_WORD` branch of `SpaceRule.mayWrite` return `false` and rewrite its KDoc sentence** ("a fix for a word as typed is offered on the bar and never written: the owner's decision of 2026-12-07").

- [ ] **Step 4: Bring the bench tests in line.** Tests that expected the space to write a word fix now expect the typed word to stay and the meant word in `Outcome.wordFixes` (report column "offered"). No test is deleted. Add the setting `Setting("keyboard", FixRule.KEYBOARD)` after `missed` in `Main.kt`.

- [ ] **Step 5: Run `./gradlew :engine:test :cli:test -q`.** Expected: no output, all green.

- [ ] **Step 6: Replay the real recording** (all sessions and each half) and note, numbers only, the row `keyboard` in the ledger. Expected: newly right 7 whole and 0 rebuilt, 2 right words changed, as `missed`; column "offered" 1; column "kept, offered a fix" 1 or 2; the proof unchanged. A different row is a finding: stop and read it before going on.

- [ ] **Step 7: Commit** — `feat: the rule the keyboard uses, and a word as typed is offered and never written`.

---

### Task 2: The keyboard fixes a digit hit for a letter

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`, `KeyboardPicture.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt`, `SuffixChainTest.kt`, `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`

**Interfaces:**
- Consumes: `FixRule.KEYBOARD` (Task 1); `KeyGrid.of(keys, locale, withDigits = true)`; `KeyGrid.reading(xs, ys, keptLetters, typed, rule)`; `SpaceRule.mayWrite(facts, fixFor, packSentence, fixReplacesEveryDigit)`.
- Produces: `KeyboardLetters.pictureOf` builds its grid with the digit keys; `KeyboardPicture.reading(points, typed)` reads with `FixRule.KEYBOARD`.

- [ ] **Step 1: Write the failing tests.** Made-up words only; the tests' engine is the small test pack the existing tests use, with `yapıyor` in it (add the word to the test pack's words if it is missing).
  - `KeyboardLettersTest.theNumberRowJoinsThePicture`: a picture from letter keys and digit keys; the reading of `yapı5or`, the `5` touched 0.45 row gaps below the middle of its key, names `y` among the guesses at index 4 with a support above 0.3; touched in the middle, its best guess at index 4 is the digit itself.
  - `SuffixChainTest.aDigitHitForALetterIsFixed`: with that picture pinned, `SuffixChain.answer("yapı5or", points)` has source `CORRECTED` and `clearFix()?.text == "yapıyor"`.
  - `SuffixChainTest.aDigitWithoutATouchOnTheNumberRowStays`: the same word with the digit's point negative (a popup), and the same word with `points = null` (reopened): no clear fix. With a picture without digit keys: no clear fix.
  - `SuggestTest.theSpaceWritesAFixThatReplacesTheDigit`: `yapı5or` typed with the low touch: the suggested words will auto-correct to `yapıyor`.
  - `SuggestTest.aDigitThatWasMeantStays`: `a4`, `mp3`, `2024`, and `yapı5or` with the digit touched in the middle: no auto-correction.
  - `SuggestTest.theKeyboardsOwnCorrectionStillLeavesAWordWithADigit`: a word with a digit for which only HeliBoard's dictionary has a correction and the engine has none: no auto-correction.
  - `InputLogicTest.aDigitFixIsWrittenAndTakenBack`: type `yapı5or` with the low touch, space: the text is `yapıyor `; one backspace: the text is `yapı5or`, as for any fix that is taken back.
  - `InputLogicTest.aDigitTouchedInItsMiddleStays`: the same keys with the digit touched in the middle, space: `yapı5or `.

- [ ] **Step 2: Run each class, see the new tests fail** for the reason that the picture has no digit keys and the space refuses a word with a digit.

- [ ] **Step 3: Implement.** `KeyboardLetters.pictureOf(keys, locale)` calls `KeyGrid.of(keys, locale, withDigits = true)`. `KeyboardPicture.reading` passes `rule = FixRule.KEYBOARD`. In `Suggest.kt` the call of `SpaceRule.mayWrite` passes `fixReplacesEveryDigit = fix.word.none { it.isDigit() }`.

- [ ] **Step 4: Run the five app test classes one at a time.** Expected: all pass; `InputLogicTest` with its one known failure.

- [ ] **Step 5: Commit** — `feat: a digit of the number row hit for the letter under it is fixed`.

---

### Task 3: The word a typed word may have been meant as is offered on the bar

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`, `SuffixBar.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`, `SuffixBarTest.kt`, `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`

**Interfaces:**
- Consumes: `PersonalEngine.suggest(typed, guessStems, isOtherWord, meant, packSentence, inDictionary)`; `Answer.typedIsWord`, `Answer.clearFix()`.
- Produces:
  - `SuffixChain.answer(typed, points, packSentence)` hands the reading of the taps to the engine also when HeliBoard's dictionaries of the pack's language have `typed`, and passes `inDictionary`. With a letter table pinned for tests (`setLetterSwapsForTest`) a dictionary word gets no evidence, as before.
  - `SuffixBar.BarAnswer(entries, source, fix, fixIsForStart, offer: SuggestedWordInfo? = null)`: `offer` is `answer.clearFix()` when `answer.typedIsWord`, written like the entries, kind `KIND_CORRECTION`, from `SuffixChain.SOURCE`.
  - `SuffixBar.merge(typed, stock, engine, stockWillAutoCorrect, engineLanguagePreferred, fix, correcting, offer: SuggestedWordInfo? = null)`: with an offer the result is the list without it, with the offer put at index 2 (the third slot), or at the end if the list is shorter; an offer that is already among the first three is not added again; an offer alone (no engine entries, no fix) still changes the bar.
  - `Suggest.kt` passes the offer to `merge` and never sets `hasAutoCorrection` for it.

- [ ] **Step 1: Write the failing tests.** The test pack needs a pair of made-up-safe words one neighbouring key apart of which one is written at least ten times as often: use `geldi` (often) and `beldi` is not a word, so take the pair from the test pack's own words; if none fits, add `kalın` with a high count and `kalım` with a low one (`n` and `m` are neighbours).
  - `SuffixChainTest.aWordAsTypedGetsItsTaps`: `kalım` with the last letter touched 0.45 key gaps towards `n`, in a sentence of the pack's language: the answer has `typedIsWord` and `clearFix()?.text == "kalın"`. With the last letter touched in its middle: no clear fix.
  - `SuffixChainTest.aDictionaryWordThePackLacksIsLeftAsBefore`: a word only HeliBoard's dictionary has: source and suggestions as before, no fixes.
  - `SuffixBarTest.anOfferTakesTheThirdSlot`: stock of three, engine of two, an offer: the result's index 2 is the offer, the first two are what `merge` gives without the offer.
  - `SuffixBarTest.anOfferNeverTakesTheCentre`: `stockWillAutoCorrect = true` with an offer: index 0 is `stock[0]`. With a single stock word and no engine entries: the offer is at index 1.
  - `SuffixBarTest.anOfferAlreadyShownIsNotDoubled`.
  - `SuggestTest.aWordThatMayBeATypoGetsAnOfferAndNoCorrection`: `kalım` with the edge touch: the bar holds `kalın` among its first three words and will not auto-correct.
  - `InputLogicTest.theSpaceLeavesAWordThatHasAnOffer`: the same keys, space: the text is `kalım `.
  - `InputLogicTest.aTapOnTheOfferWritesIt`: the same keys, a tap on `kalın` in the bar: the text holds `kalın` and not `kalım`.

- [ ] **Step 2: Run each class, see the new tests fail.**

- [ ] **Step 3: Implement** as the Interfaces block says. In `SuffixChain.answer`: `val inDictionary = isWordOfDictionaries(typed, current)`; the evidence is `null` only when `inDictionary` and a letter table is pinned.

- [ ] **Step 4: Run the five app test classes one at a time, and `./gradlew :engine:test :cli:test -q`.** Expected: all pass, the known failure aside.

- [ ] **Step 5: Commit** — `feat: the far more common word a typed word may have been meant as is offered on the bar`.

---

### Task 4: The recording says what the bench could not know

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`, `Suggest.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingLinesTest.kt`, `RecordingTest.kt`

**Interfaces:**
- Produces: an `engine` line of 0.8.0 has, beside the fields of 0.7.1:
  - `"offer"`: the word offered for a word as typed, or `null`;
  - `"changes"`: the kinds of change of the engine's first fix, as the names of `suffixchain.engine.Change` (`["DIGIT"]`), empty without a fix;
  - `"continuedPack"`, `"continuedOther"`: a suggestion of a dictionary of the pack's language, of another dictionary, continues the typed letters (`"continued"` stays);
  - `"inDictionary"` is the existing `"inPackDicts"` (no new field);
  - `"asked"`: every string the engine asked "is this a word of another enabled language" about for this answer, each once: `[{"w": "…", "other": true}]`.
- `Recording.engine(typed, fix, forStart, packSentence, mayWrite, stockCorrection, continuedPack: Boolean, continuedOther: Boolean, offer: String?)` in both flavours.
- `SuffixChain.lastAsked: List<Pair<String, Boolean>>`: the questions of the last `answer`, collected only while `Recording.live()`.

- [ ] **Step 1: Write the failing tests.** `RecordingLinesTest.anEngineLineOf080`: the line built from made-up values holds the five new fields with exactly the values given, and the fields of 0.7.1 unchanged. `RecordingTest.theEngineLineCarriesTheQuestionsAsked`: with the recording live and a dictionary of another language in the test, one `engine` line has an `asked` entry for the typed letters with the answer the dictionary gives.

- [ ] **Step 2: Run, see them fail.**

- [ ] **Step 3: Implement.** The session line's `version` already tells the reader which fields to expect; no format number is added.

- [ ] **Step 4: Run the recording test classes and `SuggestTest`.** Expected: pass.

- [ ] **Step 5: Commit** — `feat: the recording writes the kind of a fix, the offer and the answers the engine was given`.

---

### Task 5: The bench replays a recording of 0.8.0

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `ReplayCases.kt`, `Replay.kt`, `ReplayReport.kt`
- Create: `suffix-engine/cli/src/test/resources/made-up-recording-0.8.txt`
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/RecordingFileTest.kt` (or the existing reader test), `ReplayCasesTest.kt`, `ReplayTest.kt`

**Interfaces:**
- Consumes: the fields of Task 4; `FixRule.KEYBOARD`.
- Produces:
  - `RecSession(lines, autoCorrection, version: String)`.
  - `RecordedFacts` gains `offer: String? = null`, `continuedPack: Boolean? = null`, `continuedOther: Boolean? = null`, `asked: Map<String, Boolean> = emptyMap()`; `null` and empty for a recording of 0.7.
  - `Replay.recordedRule(session: Int): FixRule`: `FixRule.KEYBOARD` for a session whose version is 0.8 or later, `FixRule.TAPS` before. The proof, `writesWhatThePhoneWrote`, "not reproduced" and the report's row `today` use it in place of `FixRule.TAPS`.
  - The answers in `asked` count as the recording's own answers to "is this a word of another language". With `continuedPack` and `continuedOther` present, a case is no longer undecidable for the language of a continuation.
  - In the proof, for a line whose answer is for a word as typed, the bench's clear fix is compared with `offer`, and `mayWrite` must be false.
  - The `recording` command (`RecordingReader`) prints a recording of 0.8.0 without complaint; the new fields are optional for a recording of 0.7.

- [ ] **Step 1: Write `made-up-recording-0.8.txt`:** one session with `"version":"0.8.0-recording"`, the keyboard of the made-up recording with its number row, and four made-up words: a digit fix written (`yapı5or` → `yapıyor`, the `engine` line with `"changes":["DIGIT"]`, `mayWrite` true), a digit that stays (`a4`), a word as typed with an offer (`kalım`, `"offer":"kalın"`, `mayWrite` false), and a start fix under a continuation with `continuedPack` true and `continuedOther` false. Every `engine` line carries `asked`.

- [ ] **Step 2: Write the failing tests.**
  - `aSessionSaysItsVersion`: 0.7 file → `"0.7.1-recording"`; the new file → `"0.8.0-recording"`.
  - `theNewFieldsOfAnEngineLineAreRead` (`ReplayCasesTest`): offer, both continuation flags and the asked answers of the made-up 0.8 session; all four absent for the 0.7 file.
  - `aSessionIsAnsweredUnderTheRuleOfItsVersion` (`ReplayTest`): `recordedRule` is `TAPS` for the 0.7 file and `KEYBOARD` for the 0.8 file; the proof of the 0.8 file has every line decidable and agreeing; the digit fix is written (`writesWhatThePhoneWrote`), and the offered word is left at the space.
  - `anAskedAnswerIsTheRecordingsOwn` (`ReplayTest`): a string that only an `asked` entry answers is not a gap and is not counted as answered by a word list.

- [ ] **Step 3: Run, see them fail.**

- [ ] **Step 4: Implement.**

- [ ] **Step 5: Run `./gradlew :engine:test :cli:test -q`.** Expected: green; every test on the 0.7 made-up recording unchanged.

- [ ] **Step 6: Replay the real recording of 0.7.1.** Expected, numbers only: 4,822 of 4,825 lines, 231 of 234 with a fix, 879 of 879 written words, 246 whole words meant as another word, 38 known misses. Anything else is a finding.

- [ ] **Step 7: Commit** — `feat: the bench answers a session under the rule of its version and reads the fields of 0.8.0`.

---

### Task 6: On the emulator

**Files:**
- Modify: `docs/wp8-notes.md` (section "On the emulator")

The recipe for typing at exact pixels is in the builder's notes of the earlier packages (`docs/wp7-notes.md`, `docs/wpR-notes.md`). Turkish with English and Swedish, a field just opened, the number row shown. The emulator needs `/dev/kvm` to be writable; if it is not, this task stops there, the notes say that the check is open, and the owner is told.

- [ ] **Step 1: Build the debug APK of the branch and install it.**
- [ ] **Step 2: Type and note the result of each:**
  1. `yapı5or`, the `5` touched at its lower edge: the bar shows `yapıyor` while typing, the space writes it, one backspace brings `yapı5or` back.
  2. `yapı5or`, the `5` touched in its middle: stays.
  3. `a4`, `mp3`, `2024`: stay.
  4. An English word with a digit (`win10`): stays.
  5. `yapı`, then `5` typed on the symbols layout, then `or`: stays.
  6. The number row switched off in the settings, `yapı` + `5` from the symbols layout + `or`: stays, nothing crashes.
  7. A pair found in the pack with the terminal tool (one neighbouring key apart, one word at least ten times as often): the rarer word typed with the differing letter touched at the edge towards the other key shows the other word in the bar; the space leaves the typed word; a tap on the offer writes it.
  8. The same word touched in the middle: no offer.
- [ ] **Step 3: Time per key on a long word** (`değerlendirilemeyeceklerinden`, and the same with one digit in it), as the earlier packages measured it, against the installed 0.7.1 build of `main` before this branch. Expected: no difference worth naming (the PC says about 0.01 ms in the middle).
- [ ] **Step 4: Write the results into the notes; a failed line is a finding to fix with a test before going on.**
- [ ] **Step 5: Commit** — `docs: the keyboard half on the emulator`.

---

### Task 7: Version 0.8.0 and the record

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 13`, `versionName = "0.8.0"`), `CHANGELOG.md`, `docs/wp8-notes.md`, `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`

- [ ] **Step 1: `CHANGELOG.md`, section `## 0.8.0`,** in the plain words of the earlier sections: a digit of the number row hit instead of the letter under it is fixed (`yapı5or` → `yapıyor`), a digit that was meant stays; a word that may be a slip of a far more common word gets that word in the bar and is never changed by the space; the `-recording` file writes more per answer; the reader and the bench on the PC read 0.7.0, 0.7.1 and 0.8.0. Made-up examples only.
- [ ] **Step 2: Design document.** In 7.13: the owner's decisions of 2026-12-07 under "The owner's decisions", and one paragraph "As built" with the kinds that are on and off and the reason in a line each, pointing to `docs/wp8-notes.md`. In 7.12: the new fields of the `engine` line. In section 10: package 8 as done.
- [ ] **Step 3: `docs/wp8-notes.md`:** a section "The keyboard half" (what the app does now, the row `keyboard` of the bench, what was not built and why: `leaveAlone` is not called because nothing is written for a word as typed; a fix with another number of letters is not in the app's tests because those kinds are off), and the list "Left for the keyboard half" replaced by what is still open after it.
- [ ] **Step 4: Run every suite once more:** `./gradlew :engine:test :cli:test -q`, the five app classes, and the recording test classes. Build both APK flavours (`assembleRelease` is the release workflow's; here `:app:assembleDebug` and the recorder flavour's debug build must succeed).
- [ ] **Step 5: Commit** — `feat: version 0.8.0`.
