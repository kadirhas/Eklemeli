# Work package 9, second half: the keyboard — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On a keyboard without keys for `ç ğ ı ö ş ü`, the suffix bar works from plain letters and the space writes the word with its letters restored (`yapacaklarindan` → `yapacaklarından`), a restore that is taken back stays taken back, and a keyboard with the Turkish keys behaves exactly as 0.8.0; version 0.9.0.

**Architecture:** Two engine tasks come first, from the owner's decisions of 2026-12-08: a common Turkish word is restored although it is a word of English, and a restored word has to stand against the fix for one wrong key. Then the app hands the engine the pack's pairs that the keyboard on screen lacks and asks under the rule that restores only then; `SpaceRule` gets a case of its own for a restore, which is written also where HeliBoard has a correction; the revert of a restore marks the word as left alone. The recording writes the new kind, the bench answers a session under the rule of its keyboard, the app's pack is rebuilt with the pairs, and a list of made-up words typed on the emulator into 0.8.0 and into the new build is the before-and-after check.

**Tech stack:** Kotlin (app, and the engine, cli and model-builder modules under `suffix-engine/`), a little Java (`InputLogic.java`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, Python with `adb` for the emulator list.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.14: "The keyboard half", and "The owner's decisions after the engine half (2026-12-08)". The first half's numbers and what it left for this half: `docs/wp9-notes.md` ("Seen on the way, for the keyboard half", "Decided by the owner on 2026-12-08").

## Global constraints

- **A keyboard that has the keys is untouched.** With every letter of the pack's pairs on screen the engine is asked under `FixRule.KEYBOARD` with no pair, as in 0.8.0. `replay.sh` on the owner's recording and `taps.sh` must print what they print on `main`, apart from lines with times, after Task 2, after Task 7 and at the end. The reports from before the package are in `/home/kadirhas/.local/share/eklemeli-wp9-before/` (`replay-before.txt`, `taps-before.txt`); the recording's path is given on the command line and written nowhere in the repository.
- **No word of a real recording in the repository:** not in tests, notes, commit messages, this plan, or any file inside the project folder. From the recording's replay only "the same" or the number of differing lines is printed, never a line.
- **The owner's decisions (2026-12-08):** margin 3. A word of another language outside a Turkish sentence is restored when the restored word is counted 10,000 times or more in the pack, on a keyboard whose own language is the pack's; with another language first it stays (builder's call, 7.14). Letters that are no word and have no clear reading are left to HeliBoard. No rule for names. A restored word has to stand against the fix for a wrong key.
- A fix with any change other than restores follows today's rules without exception: the taps, the floor, the margin, HeliBoard's own correction first, never for a word of the keyboard's own lists that the pack does not count.
- The engine module stays free of Android code, keyboard layouts and Turkish rules: JVM 11 bytecode, no dependency besides the Kotlin standard library. Which letters a plain keyboard lacks comes from the pack; which of them the keyboard on screen lacks comes from the keyboard.
- With `FixRule.KEYBOARD`, `FixRule.TAPS` and `FixRule.ONE_LETTER` every answer of the engine stays what it is.
- Not built, and said so in the notes: a word with an apostrophe inside (`Ankara'yi`), the letters `â î û`, and a capital `I` typed on a keyboard with English first (the engine reads it as `ı`, as in 0.8.0).
- Version 0.9.0, version code 14. No tag in this plan: a release needs the owner's word. `main` is merged and pushed at the end of the package under the owner's standing go-ahead for package commits, after the outgoing commits were searched for anything personal.
- Build and test the engine, cli and model builder from `suffix-engine/` after `. ./env.sh`: `./gradlew -q :engine:test :cli:test :model-builder:test`; totals are read from `*/build/test-results/test/*.xml`. App tests from the repository root with `ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time. `InputLogicTest` has one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- Work on the branch `wp9-plain-letters`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. New scripts under `suffix-engine/` need `git add -f`; nothing under `suffix-engine/data/` is committed.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- **A Turkish layout after the app hands the pairs over.** Every pair's letter has a key, so the picture asks under `FixRule.KEYBOARD` and names no letter to restore; plain letters typed there stay. Tests `aKeyboardWithEveryLetterAsksAsBefore` (Task 3, `KeyboardLettersTest`) and `` `plain letters on a Turkish layout stay` `` (Task 4, `InputLogicTest`); the two reports (Tasks 2, 7, 9).
- **A clean tap is never taken for a wrong key.** A plain word typed in the middle of its keys is restored as before the search for a wrong key was added, a tap below what the search looks at changes nothing, and the letters of a tapped form are never read as a wrong key. Tests `aCleanTapKeepsTheRestore` and `aWrongKeyIsNotLookedForInATappedForm` (Task 2, `PlainTypingTest`); the row without a wrong key of `taps.sh --us` (Task 2).
- **A restore taken back stays taken back:** at the next space, against HeliBoard's own correction, and after the table was written and read again; and taking back a fix that was no restore marks nothing. Tests `` `a restore taken back is left alone from then on` `` (Task 5, `InputLogicTest`), `aWordLeftAloneIsKeptAgainstTheKeyboardsOwnCorrection` (Task 5, `SuggestTest`), `takingBackAFixThatIsNoRestoreMarksNothing` and `theMarkOutlivesTheTablesFile` (Task 5, `SuffixChainTest`).
- **A word of English at the start of a sentence.** On a keyboard with Turkish first, `gun` becomes `gün` (counted 10,000 times or more) and `super` stays (fewer); with English first both stay; inside a Turkish sentence both are restored on either. Tests `aCommonWordIsRestoredAlthoughItIsAWordOfAnotherLanguage`, `aRarerWordOfAnotherLanguageStaysOutsideASentenceOfThePack` (Task 1, `PlainTypingTest`), `aKeyboardOfAnotherLanguageKeepsThatLanguagesWords` (Task 3, `KeyboardLettersTest`), `` `a word of English inside and outside a Turkish sentence` `` (Task 4, `InputLogicTest`).
- **A phone used with 0.8.0.** The table holds the plain word with two uses and a stem taught by it; the word is restored all the same, and the plain form is not shown as one of the user's own. Test `` `a plain word learned before is still restored` `` (Task 4, `InputLogicTest`); the emulator's run with the table 0.8.0 leaves (Task 8).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (modify) | `FixRule.restoreOtherFrom`; `FixRule.PLAIN` sets it |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (modify) | the common word of another language; the candidates with one wrong key beside the readings; `Fix.isRestore` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SpaceRule.kt` (modify) | `FixFor.RESTORED` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PlainLetters.kt`, `KeyGrid.kt` (modify) | `isRestoreOf`; what a grid lacks |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/PlainEval.kt` (modify) | the row and the list for a word of another language say the new rule |
| `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`, `KeyboardPicture.kt` (modify) | the pairs the keyboard lacks; the rule that goes with the keyboard |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (modify) | hands the pack's pairs over; `keepsAsTyped` with the taps and the sentence; a restore taken back |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (modify) | a restore as the bar's fix; the other reading as the offer |
| `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (modify) | the space rule's new case |
| `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (modify) | the revert of a restore |
| `app/src/recorder/.../recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/.../recording/Recording.kt` (modify) | the new fields |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `Replay.kt`, `ReplayCases.kt`, `ReplayReport.kt` (modify) | a session of 0.9.0 under the rule of its keyboard |
| `suffix-engine/cli/src/test/resources/made-up-recording-0.9.txt` (new) | a made-up session of 0.9.0 on a US layout |
| `app/src/test/java/io/github/kadirhas/eklemeli/UsKeys.kt` (new), `TestPack.kt` (modify) | a US layout and a pack with pairs for the app's tests |
| `app/src/main/assets/suffixchain/tr.pack` (rebuilt) | the pack with the pairs (format 4) |
| `suffix-engine/emulator/plain-list.txt`, `suffix-engine/emulator/type_list.py` (new) | the made-up list and the helper that types it and compares |
| `app/build.gradle.kts`, `CHANGELOG.md`, `docs/wp9-notes.md`, the design document (modify) | version 0.9.0 and the record |

---

### Task 1: A common Turkish word is restored although it is a word of English

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt`, `PersonalEngine.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/PlainEval.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PlainTypingTest.kt`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/PlainEvalTest.kt`

**Interfaces:**
- Produces: `FixRule.restoreOtherFrom: Long = Long.MAX_VALUE` (last parameter; KDoc: "typed letters that are a word of another language, outside a sentence of the pack's language, are restored all the same when the restored word is counted at least this often in the pack; never by default"). `FixRule.PLAIN = KEYBOARD.copy(restoreMargin = 3.0, restoreOtherFrom = 10_000)`.
- `Answer.offerOnly` is now false for such a word; nothing else of `Answer` changes.

- [ ] **Step 1: Write the failing tests** in `PlainTypingTest` (helpers `packOf`, `us`, `isEnglish` as in the file; `gun` is a word `isEnglish` knows):

```kotlin
@Test
fun aCommonWordIsRestoredAlthoughItIsAWordOfAnotherLanguage() {
    val answer = packOf("gün" to 10_000).suggest("gun", true, isEnglish, us(), packSentence = false)
    assertFalse(answer.offerOnly)
    assertEquals("gün", answer.clearFix()?.text)
}

@Test
fun aRarerWordOfAnotherLanguageStaysOutsideASentenceOfThePack() {
    val engine = packOf("gün" to 9_999)
    assertNull(engine.suggest("gun", true, isEnglish, us(), packSentence = false).clearFix())
    assertEquals("gün", engine.suggest("gun", true, isEnglish, us(), packSentence = true).clearFix()?.text)
}

@Test
fun withoutTheNumberAWordOfAnotherLanguageAlwaysStays() {
    val rule = FixRule.PLAIN.copy(restoreOtherFrom = Long.MAX_VALUE)
    val answer = packOf("gün" to 1_000_000).suggest("gun", true, isEnglish, us(rule), packSentence = false)
    assertTrue(answer.offerOnly)
    assertNull(answer.clearFix())
}

@Test
fun onlyThePacksCountMakesAWordCommon() {
    // One of the user's own words, written often, is no word of the pack: the other language's word stays.
    val engine = packOf("gel" to 100)
    repeat(3) { engine.learn("gün", true, isEnglish) }
    assertTrue(engine.suggest("gun", true, isEnglish, us(), packSentence = false).offerOnly)
}
```

- [ ] **Step 2: Run** `./gradlew -q :engine:test --tests 'suffixchain.engine.PlainTypingTest'`. Expected: the first fails (`offerOnly` is true), the third does not compile until the field exists.
- [ ] **Step 3: Add the field and use it.** In `PersonalEngine`, one private function says whether a word of another language holds the restore back, `staysAsOtherWord(text, best: String?, rule, isOtherWord, packSentence)`: `!packSentence && isOtherWord(text) && engine.wordCount(best) < rule.restoreOtherFrom`; `withReadings` (for `offerOnly`) and `spaceRestores` both call it, with the most written reading.
- [ ] **Step 4: Run the engine's tests.** Expected: all pass; `aWordOfAnotherLanguageIsRestoredOnlyInASentenceOfThePack` (count 5,000) passes unchanged.
- [ ] **Step 5: The report.** In `PlainEval`, the row "sentence not known" needs no change of code (it asks under `FixRule.PLAIN`); the text of section 4 does: it now says how many words of the list are restored outside a Turkish sentence too (the restored word counted 10,000 times or more), names them, and says that the rest stay there. Adjust `PlainEvalTest` first to the new sentences (a made-up pack with one word on each side of the number), see it fail, then change the text.
- [ ] **Step 6: Measure.** `./gradlew -q :cli:installDist`, then `./plain.sh > data/plain-report.txt`. Expected: in section 1 the three rows of the margins are what they were (96.7 / 96.3 / 95.4% right); the row "3, sentence not known" is at 96.0% right or more (it was 92.5%; the count on the pack said 91.6% of the loss comes back, about 96.3%), and its "changed" share of the words that need no letter is noted. A lower figure is a finding to explain before going on.
- [ ] **Step 7: Commit** — `feat: a common word is restored although it is a word of another language`.

---

### Task 2: A restored word stands against the fix for a wrong key

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PlainTypingTest.kt`
- Modify: `docs/wp9-notes.md` (the new table of section 6)

**Interfaces:**
- Produces: `PersonalEngine.Fix.isRestore: Boolean` — true if the fix has restored letters and no other change.
- `Answer` with `restored = true`: `fixes` now holds the restored words and, where they were looked for, the words with one wrong key, best `score` first (a restored word's score is its count). `clearFix()` returns the first of them or null:
  - first is a restore: as before, never with `offerOnly`, and `first.count >= rule.restoreMargin × max(second's score, typedCount)`;
  - first is not a restore: `first.support >= rule.startSupport`, a word of the pack reaches `rule.floor`, and `first.score >= rule.margin × second's score`.
- Typed letters that begin something known as typed and have no reading (`defil`): the answer has `startIsKnown = true` as today, its `fixes` are the same candidates.

**The candidates with one wrong key** (private `oneWrongKey(text, meant): List<Fix>`): every complete word (`wordWeightOf > 0`) that `text` becomes when exactly one letter at or after `meant.keptLetters` is replaced by a guess of `meant.at` of kind `Change.NEIGHBOUR` with `support >= START_SEARCH_SUPPORT`, that guess's letter as it is or as one of `meant.restoresOf(guess.letter)`, and every other letter at or after `keptLetters` as typed or as one of its restores. A start with which nothing known begins is given up at once (`mayBegin`), as in `readings`. Each is a `Fix(spelled, wordWeight, guess.support, held = the pack counts it, changed = 1, changes = {NEIGHBOUR} or {NEIGHBOUR, RESTORED})`. If no letter has such a guess, nothing is walked.

**When they are looked for.** Only under a rule that restores, and only where today's path looks for a typo fix: `text.length >= rule.shortest`, `guessStems || rule.otherSentences`, not `inDictionary`, the pack does not count the typed letters, and `isKnownAsTyped(text, isOtherWord, bySpellingToo = false, otherWordToo = !packSentence)` is false. Then:
- with readings: `withReadings` adds them to its fixes;
- without readings, in `withStartFixes`: under a rule that restores the candidates come from `oneWrongKey`; under any other rule the loop that is there today runs unchanged.

- [ ] **Step 1: Write the failing tests** in `PlainTypingTest` (`us(rule, keptLetters, index to guess(letter, support))` as in the file):

```kotlin
private val birVir get() = packOf("vır" to 50, "bir" to 100_000)

@Test
fun aRestoredWordStandsAgainstAWrongKey() {
    val answer = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.5)))
    assertTrue(answer.restored)
    assertEquals("bir", answer.clearFix()?.text)
    assertFalse(answer.fixes[0].isRestore)
    assertEquals(setOf(Change.NEIGHBOUR), answer.fixes[0].changes)
    assertTrue(answer.fixes.any { it.text == "vır" && it.isRestore })
}

@Test
fun aCleanTapKeepsTheRestore() {
    assertEquals("vır", birVir.suggest("vir", true, isEnglish, us()).clearFix()?.text)
    // Below what the search looks at (0.2): as if the tap were clean.
    val faint = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.19)))
    assertEquals("vır", faint.clearFix()?.text)
    assertEquals(1, faint.fixes.size)
}

@Test
fun neitherIsWrittenWhenNeitherLeads() {
    // 200 × 0.5 = 100 against 50: ahead, not three times.
    val answer = packOf("vır" to 50, "bir" to 200).suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.5)))
    assertNull(answer.clearFix())
}

@Test
fun aRestoreThatLeadsTheWrongKeyIsWritten() {
    val answer = packOf("kış" to 30_000, "kuş" to 1_000).suggest("kis", true, isEnglish, us(FixRule.PLAIN, 0, 1 to guess('u', 0.5)))
    assertEquals("kış", answer.clearFix()?.text)
    assertTrue(answer.fixes[0].isRestore)
}

@Test
fun aWrongKeyThatLeadsNeedsWhatAStartNeeds() {
    // Ahead by score, but the tap says less than a fix for the start of a word needs (0.3).
    val answer = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.25)))
    assertEquals("bir", answer.fixes[0].text)
    assertNull(answer.clearFix())
}

@Test
fun aTypoThatBeginsAWordOnceRestoredIsFixed() {
    val engine = packOf("gün" to 5_000, "gübre" to 300)
    val answer = engine.suggest("gub", true, isEnglish, us(FixRule.PLAIN, 0, 2 to guess('n', 0.5)))
    assertEquals("gün", answer.clearFix()?.text)
    assertEquals(setOf(Change.NEIGHBOUR, Change.RESTORED), answer.fixes[0].changes)
    assertNull(engine.suggest("gub", true, isEnglish, us()).clearFix())
}

@Test
fun theKeyBesideAPlainKeyIsReadAsTheLetterItStandsFor() {
    val engine = packOf("değil" to 9_000, "defile" to 40)
    val answer = engine.suggest("defil", true, isEnglish, us(FixRule.PLAIN, 0, 2 to guess('g', 0.5)))
    assertTrue(answer.startIsKnown)
    assertEquals("değil", answer.clearFix()?.text)
    // On a keyboard that lacks nothing the same tap finds no word, as today.
    assertNull(engine.suggest("defil", true, isEnglish, us(FixRule.KEYBOARD, 0, 2 to guess('g', 0.5))).clearFix())
}

@Test
fun aWrongKeyIsNotLookedForInATappedForm() {
    val answer = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 1, 0 to guess('b', 0.5)))
    assertEquals(listOf("vır"), answer.fixes.map { it.text })
}

@Test
fun aWrongKeyIsLookedForOnlyWhereATypoFixIsToday() {
    val tap = us(FixRule.PLAIN, 0, 0 to guess('b', 0.5))
    // The sentence is not taken to be in the pack's language.
    assertEquals("vır", birVir.suggest("vir", false, isEnglish, tap).clearFix()?.text)
    // The keyboard's own list has the typed letters.
    assertEquals("vır", birVir.suggest("vir", true, isEnglish, tap, inDictionary = true).clearFix()?.text)
    // The user wrote the typed letters twice.
    val own = birVir.also { engine -> repeat(2) { engine.learn("vir", true, isEnglish) } }
    assertEquals("vır", own.suggest("vir", true, isEnglish, tap).clearFix()?.text)
    // A word of another language outside a sentence of the pack's language.
    val english = packOf("gün" to 20_000, "gül" to 900_000).suggest("gun", true, isEnglish, us(FixRule.PLAIN, 0, 2 to guess('l', 0.9)))
    assertEquals("gün", english.clearFix()?.text)
}

@Test
fun aWordOfThePackWithAReadingIsNotLookedAtForAWrongKey() {
    val answer = packOf("kin" to 500, "kın" to 100, "kan" to 900_000).suggest("kin", true, isEnglish, us(FixRule.PLAIN, 0, 1 to guess('a', 0.9)))
    assertTrue(answer.fixes.all { it.isRestore })
    assertNull(answer.clearFix())
}
```

One more test pins what the engine does today and the design had left open (it passes before and after; the design gets the sentence in Task 9): `aWordTheUserWroteWithItsLettersIsRestoredFromThenOn` — the table has `gokhan` five times and `gökhan` twice, the pack has neither: `gokhan` is restored to `gökhan`, as the user writes it. Whoever writes a name with its letters twice has said how it is spelled; what plain typing taught before says nothing against it.

- [ ] **Step 2: Run** `./gradlew -q :engine:test --tests 'suffixchain.engine.PlainTypingTest'`. Expected: `isRestore` does not compile; with a stub of it, `aRestoredWordStandsAgainstAWrongKey`, `neitherIsWrittenWhenNeitherLeads`, `aWrongKeyThatLeadsNeedsWhatAStartNeeds`, `aTypoThatBeginsAWordOnceRestoredIsFixed` and `theKeyBesideAPlainKeyIsReadAsTheLetterItStandsFor` fail; the others pass already and must still pass after Step 3. A test that passes where a failure is expected, or the reverse, is looked into before any code is written.
- [ ] **Step 3: Implement** `Fix.isRestore`, `oneWrongKey`, its use in `withReadings` and `withStartFixes`, and the two branches of `clearFix` under `restored`. `keepsAsTyped` gives a word up only for a restore: `answer.restored && answer.clearFix() != null && answer.fixes[0].isRestore`. Update the KDoc of `Answer.restored`, `clearFix`, `withReadings`, `withStartFixes` and `corrected` to say what is true now.
- [ ] **Step 4: Run** `./gradlew -q :engine:test :cli:test :model-builder:test`. Expected: all pass (engine 278 and the new ones, cli 164 with Task 1's change, model-builder 23).
- [ ] **Step 5: Measure with the finger.** `./gradlew -q :cli:installDist`; `./taps.sh --us > data/taps-us-report.txt`; `./plain.sh > data/plain-report.txt`. Compare with the tables of sections 1 and 6 of `docs/wp9-notes.md`. Expected, for the middle finger on the US layout:
  - with at least one wrong key: "another word" clearly under 4.1% (the aim is half or less), "right" not under 85.0%;
  - without a wrong key: "right" not under 99.0% (it was 99.2%);
  - `plain.sh` section 1, margin 3: not under 96.5% right (no tap is given there, so nothing should move);
  - time per answer on the US layout: said beside the old figure (0.110 ms mean with a wrong key); more than twice that is a finding.
  If "right" without a wrong key falls under 99.0%, or "another word" does not fall, the rule is not right yet: look at which words moved (the tool's examples) before changing a number, and record what was changed and why as a ruling.
- [ ] **Step 6: The two reports that must not change.** `./taps.sh` and `./replay.sh <the recording>` into the scratch folder, compared with `taps-before.txt` and `replay-before.txt` with the time lines masked. Expected: no other line differs. Only the count of differing lines is printed.
- [ ] **Step 7: Write the new table into `docs/wp9-notes.md`** as a section "After the owner's decisions": the row of Task 1, the finger's tables before and after, the time, and three or four made-up examples from `demo.sh --us`.
- [ ] **Step 8: Commit** — `feat: a restored word stands against the fix for a wrong key`, then `docs: plain typing with a wrong key, measured again`.

---

### Task 3: The keyboard hands over the letters it lacks

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/KeyGrid.kt`
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`, `KeyboardPicture.kt`, `SuffixChain.kt`
- Create: `app/src/test/java/io/github/kadirhas/eklemeli/UsKeys.kt`
- Modify: `app/src/test/java/io/github/kadirhas/eklemeli/TestPack.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/KeyGridTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt`, `SuffixChainTest.kt`

**Interfaces:**
- Produces (engine): `KeyGrid.lacking: Map<Char, String>` — of the pairs handed to `KeyGrid.of`, those whose letter has no key, under their plain letter; empty on a keyboard that has every letter or was given no pair.
- Produces (app):
  - `KeyboardLetters.pictureOf(keyboard: Keyboard, locale: Locale, plainLetters: Map<Char, String>): KeyboardPicture` — `locale` is the pack's; the keyboard's own language is `keyboard.mId.locale`. The cache also compares the pairs.
  - `internal fun KeyboardLetters.pictureOf(keys: List<LetterKey>, locale: Locale, plainLetters: Map<Char, String> = emptyMap(), ownLanguage: Boolean = true): KeyboardPicture`.
  - `KeyboardPicture(grid, rule)` with `val rule: FixRule` and `val lacking: Map<Char, String>`; `reading(points, typed)` asks under `rule`. The rule: `FixRule.KEYBOARD` if `grid.lacking` is empty; else `FixRule.PLAIN` if `ownLanguage`; else `FixRule.PLAIN.copy(restoreOtherFrom = Long.MAX_VALUE)`.
  - `SuffixChain.useKeyboard` passes `loaded.engine.plainLetters`.
  - `UsKeys` (test): the rows `qwertyuiop`, `asdfghjkl`, `zxcvbnm` with the geometry and the helpers of `TurkishKeys` (`picture`, `pictureWithNumberRow`, `centre`, `towards`, `lowOn`), built with `TestPack.plainLetters`; `UsKeys.pictureOfAnotherLanguage` with `ownLanguage = false`.
  - `TestPack.plainLetters = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")`, compiled into `TestPack.engine()`; new entries: `gün` 20,000, `bugün` 8,000, `süper` 2,000, `oldu` 5,000, `öldü` 3,000, `yap|Fut|A3pl|Acc` `yapacakları` 40.

- [ ] **Step 1: Write the failing tests.**
  - `KeyGridTest.aGridSaysWhichLettersItLacks`: US keys with the six pairs → `lacking` is the six pairs; Turkish Q keys → empty; US keys with no pairs → empty.
  - `KeyboardLettersTest.aKeyboardWithoutTheLettersRestoresThem`: `UsKeys.picture.rule == FixRule.PLAIN`, `UsKeys.picture.reading(null, "yaptim").restoresOf('i') == "ı"`, `restoresOf('y') == ""`.
  - `KeyboardLettersTest.aKeyboardWithEveryLetterAsksAsBefore`: `TurkishKeys.picture` built with `TestPack.plainLetters` has `rule == FixRule.KEYBOARD`, `lacking` empty, and `reading(null, "yaptim").restoresOf('i') == ""`.
  - `KeyboardLettersTest.aKeyboardOfAnotherLanguageKeepsThatLanguagesWords`: `UsKeys.pictureOfAnotherLanguage.rule.restoreOtherFrom == Long.MAX_VALUE` and its `restoreMargin == 3.0`.
  - `SuffixChainTest.plainLettersGetTheBarOfTheirWord`: with `TestPack.engine()` and `UsKeys.picture`, `SuffixChain.answer("yapt").suggestions` has `yaptı` and `yaptım`, and `SuffixChain.answer("yaptim").clearFix()?.text == "yaptım"`; with `TurkishKeys.picture` the second is null and the first list is what it is today.
- [ ] **Step 2: Run** the three test classes. Expected: they do not compile (`lacking`, `rule`, `UsKeys`, `TestPack.plainLetters`).
- [ ] **Step 3: Implement.** `KeyGrid.of` already computes the pairs a keyboard lacks; keep them in a property. The app's changes as the Interfaces say.
- [ ] **Step 4: Run** `KeyGridTest`, then the app's `KeyboardLettersTest`, `SuffixChainTest`, `SuffixBarTest`, `CapitalLetterTest`, `SuggestTest`, `InputLogicTest`. Expected: all pass (`InputLogicTest` with its one known failure). A test of 0.8.0 that fails because of `TestPack`'s new entries is a finding about the entry, not the test: change the entry.
- [ ] **Step 5: Commit** — `feat: the keyboard tells the engine which letters it has no key for`.

---

### Task 4: The space writes a restore, and the bar shows it

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SpaceRule.kt`
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt`, `SuffixChain.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (the block from `val chainActive` to `SuffixBar.merge`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/SpaceRuleTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`, `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`

**Interfaces:**
- Consumes: `Fix.isRestore`, `Answer.restored`, `clearFix()` (Task 2); `KeyboardPicture.rule` (Task 3).
- Produces:
  - `FixFor.RESTORED` — "they are the plain letters of a word: only letters the keyboard has no key for were restored". `SpaceRule.mayWrite(facts, FixFor.RESTORED, …)` is true unless `!correctionOn`, `!composing`, `reopened`, `mostlyCapitals`, `endsWithQuote` or `hasDigits`: neither `stockCorrection` nor a continuation holds it back. The other three cases are what they are.
  - `SuffixBar.BarAnswer` gets a sixth field `fixIsRestore: Boolean = false`. In `SuffixBar.answer`, with `answer.restored`: `fix` is `answer.clearFix()`; `fixIsRestore` says whether it is a restore; `fixIsForStart` is true for a clear fix that is no restore (a wrong key beside plain letters); and with no clear fix `offer` is the most written restored word (`answer.fixes.firstOrNull { it.isRestore }`), in the offer's slot.
  - `SuffixChain.keepsAsTyped(typed: String, points: TouchPoints?, packSentence: Boolean): Boolean` — hands the keyboard's reading and the sentence to `PersonalEngine.keepsAsTyped`. `Suggest.kt` works out `packSentence` and calls `useKeyboard` before it asks.
  - In `Suggest.kt` the case for the space rule is `RESTORED` if `fixIsRestore`, else as today.

- [ ] **Step 1: Write the failing tests.**
  - `SpaceRuleTest.aRestoreIsWrittenAlthoughTheKeyboardHasACorrectionOrAContinuation` (facts with `stockCorrection`, `continuedInPackLanguage` and `continuedInOtherLanguage` all true → true) and `aRestoreNeedsTheKeyboardsConditionsForACorrection` (each of `correctionOn = false`, `composing = false`, `reopened`, `mostlyCapitals`, `endsWithQuote`, `hasDigits` alone → false).
  - `SuffixBarTest`, with `UsKeys.picture`: `aRestoreIsTheBarsFix` (`answer("yaptim", …)`: `fix.word == "yaptım"`, `fixIsRestore`, not `fixIsForStart`); `aRestoreKeepsTheCapitals` (`Yaptim` → `Yaptım`, all capitals `YAPTIM`, and `İsik` → `Işık`); `theOtherReadingIsOffered` (`oldu`: no fix, `offer.word == "öldü"`; merged with an empty stock the bar shows `öldü` in a slot and does not put it in the centre); `theRestoredWordIsShownOnce` (merged, `yaptım` appears once).
  - `SuggestTest`, in the style of its tests that hand in HeliBoard's own correction: `aRestoreIsWrittenAlthoughTheKeyboardHasACorrectionOfItsOwn` (stock corrects `yaptim` to another word: the word that will be written is `yaptım`) and `aWrongKeyBesidePlainLettersYieldsToTheKeyboardsOwnCorrection`.
  - `InputLogicTest`, with a helper `typePlainTurkish()` (as `typeTurkishWithTouchPoints`, with `UsKeys.picture`) and `typeTapped` taking the keys' helper:
    - `` `a plain word is written with its letters` ``: `yaptim` + space → `yaptım `.
    - `` `a long plain form is written with its letters` ``: `yapacagim` + space → `yapacağım `.
    - `` `a word with two readings stays` ``: `oldu` + space → `oldu `.
    - `` `plain letters after a tapped form are read too` ``: `yapacaklar` tapped from the bar, `i` typed, space → `yapacakları `.
    - `` `a word of English inside and outside a Turkish sentence` ``: with `gun` and `super` as words of English: at the start `gun ` → `gün `, `super ` → `super `; after `geliyorum ` both are restored; with `UsKeys.pictureOfAnotherLanguage` both stay at the start.
    - `` `plain letters with a wrong key are fixed` ``: `yaptom` with the `o` touched towards `i` → `yaptım `.
    - `` `a capital is kept` ``: `Yaptim` + space → `Yaptım `.
    - `` `plain letters on a Turkish layout stay` ``: with `TurkishKeys.picture`, `yaptim ` and `yapacagim ` stay.
    - `` `a plain word learned before is still restored` ``: with `bug` as a word of English, `SuffixChain.learn` of `bugun` twice in a Turkish sentence, which is what 0.8.0 left behind (the word with two uses, and `bug` taught as a stem); then `bugun` + space → `bugün `, and the bar for `bugu` does not show `bugun`.
    - `` `nothing is restored where corrections are off` ``: the input type without auto-correct → `yaptim `.
- [ ] **Step 2: Run** each class. Expected: compile errors for `FixFor.RESTORED`, `fixIsRestore`, the new `keepsAsTyped`; once those exist as stubs the tests fail on the written text (`yaptim `), except `a word with two readings stays`, the Turkish layout test and the corrections-off test, which pass before and after.
- [ ] **Step 3: Implement** in the order engine, `SuffixBar`, `SuffixChain`, `Suggest.kt`. In `Suggest.kt` keep every changed line marked `// Eklemeli` as the block does, and do not touch HeliBoard's own conditions.
- [ ] **Step 4: Run** `SpaceRuleTest`, `SuffixBarTest`, `SuffixChainTest`, `SuggestTest`, `InputLogicTest`, `CapitalLetterTest`, the recording tests. Expected: all pass, `InputLogicTest` with its one known failure.
- [ ] **Step 5: Commit** — `feat: the space writes a word with its letters restored, and the bar shows it`.

---

### Task 5: A restore taken back is left alone

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PlainLetters.kt`
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`revertCommit`, beside `Recording.undo("fix", originallyTypedWord)`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PlainLettersTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`, `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`

**Interfaces:**
- Consumes: `KeyboardPicture.lacking` (Task 3); `PersonalEngine.leaveAlone(word)`, `isLeftAlone`, `forget` (engine half).
- Produces:
  - `PlainLetters.isRestoreOf(typed: String, written: String, pairs: Map<Char, String>): Boolean` — the same length, at least one letter differs, and every differing letter of `written` is in `pairs[the typed letter]`. Both normalised by the caller.
  - `SuffixChain.restoreTakenBack(typed: String, written: String)` (`@JvmStatic`): if `written` is a restore of `typed` by the pairs the keyboard on screen lacks, marks `typed` as left alone, writes `Recording.table("leaveAlone", typed)` and saves the table as `unlearn` does; else nothing.
  - `InputLogic.revertCommit` calls it with the typed and the committed word, before `unlearnWord`.

- [ ] **Step 1: Write the failing tests.**
  - `PlainLettersTest.aWordIsARestoreOfItsPlainLetters`: `isRestoreOf("yaptim", "yaptım", pairs)` true; `("yaptim", "yaptim", …)`, `("yaptim", "yaptın", …)`, `("yaptim", "yaptımı", …)`, `("yaptım", "yaptim", …)` and anything with empty pairs false.
  - `SuffixChainTest.takingBackARestoreLeavesTheWordAlone` (with `UsKeys.picture`: after `restoreTakenBack("yaptim", "yaptım")`, `answer("yaptim").clearFix()` is null and `keepsAsTyped("yaptim", null, false)` is true; `forget("yaptim")` ends it), `takingBackAFixThatIsNoRestoreMarksNothing` (`restoreTakenBack("yaptom", "yaptım")`, and any pair with `TurkishKeys.picture`: the word is not left alone), `theMarkOutlivesTheTablesFile` (with a `personalFile`: mark, write, load again as `setEngineForTest` does, still left alone).
  - `SuggestTest.aWordLeftAloneIsKeptAgainstTheKeyboardsOwnCorrection`: after the mark, a stock correction for `yaptim` is not written.
  - `InputLogicTest` `` `a restore taken back is left alone from then on` ``: `yaptim` + space → `yaptım `; backspace → `yaptim`; space, then `yaptim` + space again → `yaptim yaptim `. And `` `a typo fix taken back is not left alone` ``: on the Turkish layout a fixed typo, taken back and typed again, is fixed again as in 0.8.0.
- [ ] **Step 2: Run.** Expected: compile errors, then the tests fail on the second `yaptım`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `PlainLettersTest`, `SuffixChainTest`, `SuggestTest`, `InputLogicTest`, the recording tests. Expected: all pass, with the one known failure.
- [ ] **Step 5: Commit** — `feat: a restore that is taken back is not made again`.

---

### Task 6: The recording says a restore, and the bench replays 0.9.0

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `RecordingLines.kt`; `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`; the call in `Suggest.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `ReplayCases.kt`, `Replay.kt`, `ReplayReport.kt`
- Create: `suffix-engine/cli/src/test/resources/made-up-recording-0.9.txt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingLinesTest.kt`, `RecordingTest.kt`; `suffix-engine/cli/src/test/kotlin/suffixchain/cli/RecordingFileTest.kt`, `ReplayTest.kt`, `MadeUpReplay.kt`

**Interfaces:**
- Consumes: `BarAnswer.fixIsRestore` (Task 4), `KeyboardPicture.rule` and `lacking` (Task 3), `FixFor.RESTORED`.
- Produces:
  - The `engine` line gets `"restore"`: true if the fix is a restore. `Recording.engine(…, offer: String?, restore: Boolean)` in both flavours.
  - The `keyboard` line gets `"lacks"`: `PlainLetters.encode` of what the keyboard on screen lacks (`""` if nothing), and `"ownLanguage"`: whether the keyboard's language is the pack's.
  - The bench: a keyboard line without `lacks` (0.7.0 to 0.8.0) is a keyboard that lacks nothing. A case is answered with a grid built from its keys and the pairs of `lacks`, under `FixRule.PLAIN` (with `restoreOtherFrom` as `ownLanguage` says) if `lacks` is not empty, else under `Replay.ruleOf(version)` as today. The case for the space rule follows `restore`, and where the bench works it out itself, `Fix.isRestore`.
  - The report names restores in a row of their own where it counts fixes by kind.

- [ ] **Step 1: Write the failing tests.** `RecordingLinesTest`: the two lines with the new fields, and without a restore. `RecordingTest`: typing `yaptim` on `UsKeys` writes an engine line with `restore` true and `changes` `["RESTORED"]`. `RecordingFileTest`: a file of 0.8.0 reads as before; a file of 0.9.0 gives `lacks` and `restore`. `ReplayTest` on the new made-up recording: every engine line of the session is answered as recorded, a restore that the space wrote is counted as written right, and the made-up recordings of 0.7 and 0.8 give the reports they give today (their tests unchanged).
- [ ] **Step 2: Make the made-up recording.** A short session on a US layout written by the test recorder (`MadeUpReplay` shows how the earlier ones were made): `yaptim`, `yapacagim`, `oldu`, a restore taken back, one word with a wrong key, one English word at the start of a sentence. Made-up words only.
- [ ] **Step 3: Run.** Expected: failures for the missing fields.
- [ ] **Step 4: Implement,** app first, then the bench.
- [ ] **Step 5: Run** the recording tests of the app and `./gradlew -q :cli:test`. Expected: all pass. Then `./replay.sh <the recording>` against `replay-before.txt`, times masked: no differing line (the count only).
- [ ] **Step 6: Commit** — `feat: the recording says when letters were restored` and `feat: the bench replays a recording of 0.9.0 under the rule of its keyboard`.

---

### Task 7: The app's pack gets the pairs

**Files:**
- Rebuilt: `app/src/main/assets/suffixchain/tr.pack`
- Modify: `docs/wp9-notes.md`

- [ ] **Step 1: Keep the old pack** outside the repository (`/home/kadirhas/.local/share/eklemeli-wp9-before/tr.pack.app-0.8.0`).
- [ ] **Step 2: Rebuild** with `suffix-engine/build-release-pack.sh` (from `suffix-engine/`, after `. ./env.sh`).
- [ ] **Step 3: Check the pack** with a few lines of `jshell` on the cli's class path, or a test that is not kept: it opens, its format is 4, `plainLetters` is the six pairs, and for 2,000 words drawn evenly from the old pack's word list the count and the first three suggestions are the same in both packs. Expected: no difference. The size of both files goes into the notes.
- [ ] **Step 4: Run** the app's `SuffixChainTest` and `UpdateKeepsSettingsTest` (they open the shipped pack), and `./replay.sh` and `./taps.sh` once more against the reports from before. Expected: tests pass; no differing line apart from times.
- [ ] **Step 5: Commit** — `feat: the pack names the letters a plain keyboard lacks`.

---

### Task 8: On the emulator, against 0.8.0

**Files:**
- Create: `suffix-engine/emulator/plain-list.txt`, `suffix-engine/emulator/type_list.py`
- Modify: `docs/wp9-notes.md` (section "On the emulator")

The recipe for the emulator and its pitfalls is in the notes of the earlier packages (`docs/wp7-notes.md`, `docs/wp8-notes.md`); the emulator needs `/dev/kvm` to be writable. If it is not, this task stops there, the notes say that the check is open, and the owner is told.

- [ ] **Step 1: The list.** `plain-list.txt` holds the text as it should come out, one word or one short sentence a line, made up: about 150 words that need letters, spread over how common they are and over lengths (30 of 11 letters or more, built with the terminal tool from forms the pack has); 40 that need none; 20 with two readings; 15 names; and 40 short sentences, 10 of them with an English word in the middle and 10 that start with a word of English (`Sure`, `Once`, `Super`, `Gun`, `Hic` among them). A second, shorter part marked for the keyboard with English first: 60 words and 20 sentences, a third of them English. Lines starting with `#` are comments.
- [ ] **Step 2: The helper.** `type_list.py <list> <label>`: for each line clears the field, types the line's plain letters key by key at the US layout's key centres (read once from the keyboard with `uiautomator`, or the fixed centres of the 1080-wide emulator the earlier packages used), reads the field back and writes `expected<TAB>typed<TAB>got` to `<label>.tsv`; `type_list.py compare <a.tsv> <b.tsv>` prints, per build: right, another word, left as typed, by group of the list, and every line that the first build got right and the second did not. Its own small test with a canned `.tsv` pair lives beside it (`python3 -m unittest`).
- [ ] **Step 3: The runs,** each in the background, results under the scratch folder:
  1. 0.8.0 (the debug APK built from `main`), Turkish with the layout `qwerty`, English added, app data cleared: the list once (`tr-080-empty`), then once more (`tr-080-again`, which also leaves the table).
  2. The new build installed over it, same data: the list (`tr-090-table`).
  3. The new build, app data cleared: the list (`tr-090-empty`).
  4. English first with Turkish added, app data cleared: the short part into 0.8.0 (`en-080`) and into the new build (`en-090`).
- [ ] **Step 4: By hand, on the new build, Turkish first:** the bar for `ogr` (forms of `öğr…`); a form tapped and plain letters after it; `sure` and `gun` at the start of a sentence and after a Turkish word; a restore, one backspace, the word typed again (stays), then removed from the bar by a long press and typed again (restored); HeliBoard's Turkish layout: `yaptim`, `simdi`, `gun` stay as in 0.8.0. A screenshot of the bar for `ogr` and for a restore about to be written goes to the scratch folder for the owner.
- [ ] **Step 5: Time per key** on `degerlendirilemeyeceklerinden` typed plain, 0.8.0 against the new build, as the earlier packages measured it (the `ms` of the bar's lines of a recording build, or the debug log). Expected: no difference a finger notices; the PC said 0.012 ms against 0.008 ms in the middle.
- [ ] **Step 6: Write the results into the notes:** the table of the six runs; every word 0.8.0 wrote right and the new build did not, with its cause; what the two table states change. A word that comes out worse and is not explained by a decision of the owner is a finding: a failing test first, then the fix, then that run again.
- [ ] **Step 7: Commit** — `test: a list of plain words typed on the emulator`, `docs: plain typing on the emulator, against 0.8.0`.

---

### Task 9: Version 0.9.0 and the record

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 14`, `versionName = "0.9.0"`), `CHANGELOG.md`, `docs/wp9-notes.md`, `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (7.14 "Set in the keyboard half"; the state line of section 10; the outline's row of package 9)

- [ ] **Step 1: The version** and the section `## 0.9.0` of `CHANGELOG.md` in the voice of the sections above it: what someone who types Turkish on a US layout gets (the bar from plain letters, long words restored, one backspace and it stays, English words), that a Turkish layout is unchanged, and what is not done (names the pack lacks, a word with an apostrophe, a capital `I` with English first).
- [ ] **Step 2: The notes:** "The keyboard half" in `docs/wp9-notes.md`: what was built, the measurements of Tasks 1, 2 and 8, what is not built, and what the next recording could show. The design: what was set in this half, and the state line.
- [ ] **Step 3: Every suite once more:** engine, cli, model builder; every test class of the app, one at a time; the debug and the recording APK build. Expected: all pass with the one known failure; the totals go into the notes.
- [ ] **Step 4: Commit** — `chore: version 0.9.0`, `docs: the keyboard half of package 9`.
- [ ] **Step 5: One review of the whole branch** by a reviewer with a fresh context, with this plan's Review Focus and the ledger's rulings; findings that matter are fixed with a failing test first. Then stop: the owner gets what was built, the numbers, what to try on a phone, and the open points. `main` is merged and pushed as the constraints say; a tag for 0.9.0 waits for the owner's word.
