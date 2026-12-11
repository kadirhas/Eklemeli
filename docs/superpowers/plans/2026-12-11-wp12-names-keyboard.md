# Work package 12, second half: the keyboard — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On the phone, a listed name typed in one piece is written with its capital and its apostrophe at the space (`ankaraya` → `Ankara'ya`), the bar follows a name, a typed apostrophe is never taken out, one backspace takes a fix back for good, and every word in which no name can be read behaves as in 0.10.1; version 0.11.0.

**Architecture:** The engine already reads names behind a switch of the rule (first half). This half switches it on where the keyboard sets its rule, with the two further switches the owner decided, and tells the engine how common a small word of another language is, so that a rare one stops holding a name back. Four things the engine half left open are closed in the engine first (a name's form in the table of learned words, a fix taken back behind a typed apostrophe, a tapped form, the spelling check). Then the app: `SpaceRule` gets a case for a name, `Suggest.kt` writes it and keeps a typed apostrophe against the keyboard's own correction, the revert marks the word, the recording and the bench learn the new kind, the app's pack is rebuilt with the names, and a list typed on the emulator into 0.10.1 and into the new build is the before-and-after check.

**Tech stack:** Kotlin (app, and the engine, cli and model-builder modules under `suffix-engine/`), a little Java (`InputLogic.java`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, Python with `adb` for the emulator list.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.16: "The keyboard half", "How it works", "Set in the engine half" and its last point, the owner's decisions of 2026-12-11. The first half's numbers and what it left for this half: `docs/wp12-notes.md` ("Seen on the way, for the keyboard half", "The decisions").

## Global constraints

- **A word in which no listed name can be read is untouched.** `replay.sh` on each of the owner's recordings, `taps.sh`, `plain.sh` and `eval.sh` must print what they print on `main`, apart from lines with times and the line with the pack's size, after Task 1, after Task 9 and at the end. The reports from before the package are in `/home/kadirhas/.local/share/eklemeli-wp12-before/`; a recording's path is given on the command line and written nowhere in the repository.
- **A pack without names answers as before.** Every test of the app that uses `TestPack.engine()` or `TestPack.engineForPlainTyping()` passes unchanged, although the keyboard's rule now reads names.
- **No word of a real recording in the repository:** not in tests, notes, commit messages, this plan, or any file inside the project folder. From a recording's replay only "the same" or the number of differing lines is printed, never a line.
- **The owner's decisions (2026-12-10 and 2026-12-11), copied from 7.16:** the least count is 50. No double word is a plain name. A name alone gets its capital. `namesInTypos` and `typoBeforeName` are on. A name that is a small word of another enabled language stays offered only, unless that word is rare in its list. The bar stays as the engine half built it and is judged on the phone. `Osmanlı` takes no mark; a name that ends in the plural keeps it. No learning of names from the user's capitals.
- **Anti-goals of 7.16:** no apostrophe or capital written into an ordinary word (`bana`, `canın`, `buyrun`); a typed apostrophe is never removed, by any correction, for any word; in doubt the word is left.
- A fix with a changed letter follows today's rules without exception, also when the word it makes is a name: the taps, the floor, the margin, HeliBoard's own correction first.
- The engine module stays free of Android code, keyboard layouts and Turkish rules: JVM 11 bytecode, no dependency besides the Kotlin standard library. Which stems are names, how a name is spelled and what the mark is come from the pack.
- With `FixRule.KEYBOARD`, `FixRule.PLAIN`, `FixRule.NAMES` and `FixRule.PLAIN_NAMES` every answer of the engine stays what it is; the tests of the first half are not changed.
- Not built, and said so in the notes: names the list lacks, a name that is also an ordinary word read from joined letters (`denize`), abbreviations, numbers and foreign words that are no names (`TBMM'de`, `5'te`, `merge'i`), a stem that changes before its suffix (`zonguldağa`), names of two words, the curly apostrophe, words written by sliding.
- Version 0.11.0, version code 17. No tag, no merge into `main` and no push in this plan: each needs the owner's word at the stop.
- Build and test the engine, cli and model builder from `suffix-engine/` after `. ./env.sh`: `./gradlew -q :engine:test :cli:test :model-builder:test`; totals are read from `*/build/test-results/test/*.xml` (577 tests at the end of the first half). App tests from the repository root with `ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time. `InputLogicTest` has one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- Work goes on on the branch `wp12-apostrophe-names`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. New scripts under `suffix-engine/` need `git add -f`; nothing under `suffix-engine/data/` is committed.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- **A phone that was used with 0.10.1.** Its table holds the joined spelling as one of the user's own words (`ankaraya`, written twice or more) and the name as a taught stem (`ankara`, because the English list has `Ankara`). The name is written all the same, and the bar no longer offers the joined spelling. Tests `aJoinedSpellingLearnedBeforeIsNotOffered` (Task 3, `NameTypingTest`), `` `a joined form learned before is written with its mark` `` (Task 5, `InputLogicTest`); the emulator's run on the table 0.10.1 leaves (Task 10). The typing history of HeliBoard is the part no unit test sees: if that run shows a learned joined form holding the fix back, the names are asked about with the dictionaries without the history (`isWordOfDictionaries`), with a test first.
- **English and Swedish with an apostrophe.** `can't`, `he's`, `it's` and `don't` come out as typed with their small letters, and the bar while they are typed still holds the keyboard's own suggestion. Tests `textWithTheMarkThatIsAWordOfAnotherLanguageHasNoName` (Task 3), `` `a word of English with an apostrophe stays` `` (Task 5); the English lines of the emulator list (Task 10).
- **A typed apostrophe in a word that is no name.** `merge'i`, `5'te`, `TBMM'de` and `Ankara'ya` typed where HeliBoard's list has the joined spelling keep their apostrophe; the engine never answers with fewer marks than were typed. Tests `aCorrectionThatOnlyDropsTheMarkIsNotWritten` (Task 5, `SuggestTest`), `` `a typed apostrophe is kept` `` (Task 5, `InputLogicTest`).
- **A wrong key in an ordinary word that leaves the letters of a name.** `tani` typed for `yani` with the first tap towards `y` becomes `yani`, not `Tani`; and where the space rule holds that typo fix back, the name is not written either. Tests `` `a wrong key that makes a name is fixed as a typo` `` (Task 5, `InputLogicTest`), `aTypoFixHeldBackDoesNotLetTheNameThrough` (Task 5, `SuggestTest`).
- **A fix taken back stays taken back:** for joined letters and behind a typed apostrophe, against HeliBoard's own correction (`türkiyede` must not become `Türkiye de` again), after the table was written and read again, and not in incognito mode or with personalised suggestions off. Tests `aNameTakenBackIsLeftAlone`, `aCapitalTakenBackBehindATypedMarkIsLeftAlone` (Task 3), `takingBackANameLeavesTheWordAlone`, `theMarkOnANameOutlivesTheTablesFile` (Task 6, `SuffixChainTest`), `` `a name taken back is left alone from then on` `` (Task 6, `InputLogicTest`).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (modify) | `FixRule.withNames()`: the rule a keyboard asks under since 0.11.0 |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Names.kt` (modify) | `Names.SMALL_WORD_HOLDS_FROM` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (modify) | a name's form in the table; left alone behind a typed mark; the user's forms first; `keepsAsTyped` with names; `isNameForm`; `endShare` and `continues` for a name's form |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SuffixEngine.kt` (modify) | `nameEndShare` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SpaceRule.kt` (modify) | `FixFor.NAME` |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/DictWords.kt`, `NameEval.kt`, `Main.kt` (modify) | how common a word is in the keyboard's lists; the report's section on small words |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `Replay.kt`, `ReplayCases.kt`, `ReplayReport.kt` (modify) | a session of 0.11.0: its rule, a word with the mark, the new fields |
| `suffix-engine/cli/src/test/resources/made-up-recording-0.11.txt` (new) | a made-up session of 0.11.0 |
| `suffix-engine/build-release-pack.sh` (modify) | the app's pack is built with the names |
| `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardPicture.kt` (modify) | every keyboard's rule reads names |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (modify) | the small-word question; `keepsAsTyped` with the reading; `fixTakenBack`; `continues` and `endsWordAfter` with the reading; `acceptsSpelling`; `onlyDropsMark` |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (modify) | `BarAnswer.fixIsName` |
| `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitator.java`, `DictionaryFacilitatorImpl.kt` (modify) | `mainDictionaryFrequency` |
| `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (modify) | the space rule's new case; a typed mark is kept |
| `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (modify) | the revert of a name |
| `app/src/recorder/.../recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/.../recording/Recording.kt` (modify) | the new fields |
| `app/src/test/java/io/github/kadirhas/eklemeli/TestPack.kt` (modify) | `engineForNames()` |
| `app/src/main/assets/suffixchain/tr.pack` (rebuilt) | the pack with the names (format 5) |
| `suffix-engine/emulator/name-list.txt` (new), `type_marks.py` (modify) | the made-up list, and a shift key and a US layout for the helper |
| `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `docs/wp12-notes.md`, the design document (modify) | version 0.11.0 and the record |

---

### Task 1: Every keyboard asks under the rule with names

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt`
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardPicture.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Replay.kt` (`ruleOf`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NameTypingTest.kt`, `PersonalEngineTest.kt`; `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt`; `suffix-engine/cli/src/test/kotlin/suffixchain/cli/ReplayTest.kt`

**Interfaces:**
- Produces: `fun FixRule.withNames(): FixRule = copy(names = true, namesInTypos = true, typoBeforeName = true)` (a member of `FixRule`; KDoc: "this rule as a keyboard asks under it since 0.11.0: the names of the pack are read, also where a wrong key is looked for, and a clear typo fix is written before a name; the owner's decisions of 2026-12-11").
- `KeyboardPicture.rule` is one of `FixRule.KEYBOARD.withNames()`, `FixRule.PLAIN.withNames()`, `FixRule.PLAIN.copy(restoreOtherFrom = Long.MAX_VALUE).withNames()`, chosen as today.
- `Replay.ruleOf(version)`: 0.11 and later is `FixRule.KEYBOARD.withNames()`; 0.8 to 0.10 `FixRule.KEYBOARD`; before that `FixRule.TAPS`. A version that cannot be read is the newest.

- [ ] **Step 1: The reports from before.** For each recording in the owner's folder of recordings that has no report in `/home/kadirhas/.local/share/eklemeli-wp12-before/`: check out `main` in a second worktree outside the project folder, run `./replay.sh <recording>` there and keep the report beside the others. Only file names are printed.
- [ ] **Step 2: Write the failing tests.**

```kotlin
// NameTypingTest
@Test
fun theKeyboardsRuleHasBothSwitches() {
    val rule = FixRule.KEYBOARD.withNames()
    assertTrue(rule.names && rule.namesInTypos && rule.typoBeforeName)
    assertEquals(FixRule.KEYBOARD, rule.copy(names = false, namesInTypos = false, typoBeforeName = false))
    assertEquals(3.0, FixRule.PLAIN.withNames().restoreMargin)
}

// PersonalEngineTest: a pack without names, asked under the keyboard's rule
@Test
fun aPackWithoutNamesAnswersAsBeforeUnderTheRuleWithNames() {
    for (typed in listOf("yap", "yapacak", "yapacsk", "branchte", "ankaraya", "Ankara'ya", "x")) {
        val before = personal().suggest(typed, true, isEnglish, meant(FixRule.KEYBOARD))
        val now = personal().suggest(typed, true, isEnglish, meant(FixRule.KEYBOARD.withNames()))
        assertEquals(before.suggestions.map { it.text }, now.suggestions.map { it.text }, typed)
        assertEquals(before.clearFix()?.text, now.clearFix()?.text, typed)
    }
}
```

  `personal()`, `isEnglish` and `meant(rule)` are the file's helpers. In `KeyboardLettersTest`, the seven comparisons of a picture's or a reading's rule with `FixRule.KEYBOARD` and `FixRule.PLAIN` now expect those rules `.withNames()`, and `UsKeys.pictureOfAnotherLanguage.rule.restoreOtherFrom` is still `Long.MAX_VALUE`. In `ReplayTest`, a new test `theRuleOfAVersion` expects `Replay.ruleOf("0.11.0-recording") == FixRule.KEYBOARD.withNames()`, `ruleOf("0.10.1") == FixRule.KEYBOARD`, `ruleOf("0.7.1") == FixRule.TAPS`.
- [ ] **Step 3: Run** the four classes. Expected: `withNames` does not compile; with it, the `KeyboardLettersTest` and `ReplayTest` cases fail and the engine's pass.
- [ ] **Step 4: Implement** as the Interfaces say.
- [ ] **Step 5: Run** the engine, cli and model-builder suites, then every test class of the app one at a time. Expected: all pass with the one known failure; no test that uses a pack without names changes its result.
- [ ] **Step 6: The reports that must not change:** `./replay.sh` on each recording, `./taps.sh`, `./plain.sh`, `./eval.sh`, into the scratch folder, compared with the reports from before with time lines and the pack-size line masked. Expected: no other line differs (the app's pack has no names yet). Only the count of differing lines is printed.
- [ ] **Step 7: Commit** — `feat: every keyboard asks the engine under the rule with names`.

---

### Task 2: A rare small word of another language no longer holds a name back

The owner's decision 7. The engine already asks `isOtherSmallWord(name)`; until now the answer was "the list has it in small letters". A first count on the lists and the builder's table of names, by name count: 2,994 of the listed names are small words of the English or the Swedish list and carry 34% of all name use. The lists give every word a number from 0 to 255 for how common it is (`the` 222, `mark` 130, `bill` 131, `rock` 147; `nick` 83, `amerika` in the Swedish list 78, `peter` 56, `charlie` 37; `john` 0, the lists' value for a word they do not suggest). The number that decides is **100**, chosen by the owner on 2026-12-11 over 80 and over leaving the rule as it was: a small word counted 100 or more holds its name back, a rarer one does not. The owner chose it knowing that a few ordinary English words between 80 and 100 (`lemon`, `hint`, `penny`) then get a capital and the mark before a Turkish suffix (`lemona` → `Lemon'a`). At 100 about 1,500 names are let through and about six tenths of the held-back use; this task measures it with the tool and writes the freed names out for reading.

Typed letters that are themselves a word of another language stay that word, as designed (`lemon` alone is never `Lemon`): the number is only asked about the name inside a longer word (`nicke` → `Nick'e`, `billi` stays).

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Names.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/DictWords.kt`, `NameEval.kt`, `Main.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitator.java`, `DictionaryFacilitatorImpl.kt`
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/DictWordsTest.kt` (the file that tests `DictWords.read` today), `NameEvalTest.kt`; `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`; the shadow of the dictionaries in `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Produces (engine): `Names.SMALL_WORD_HOLDS_FROM = 100` in the companion of `Names` (KDoc: "a name that is a word of another enabled language in small letters is offered and not written when that language's list counts the word at least this common, on the lists' scale of 0 to 255").
- Produces (cli): `DictWords.readCounted(bytes: ByteArray): Map<String, Int>`, every word with the number its list gives it; `read` is its keys. `DictWords.smallAsker(lists: List<Map<String, Int>>, from: Int = Names.SMALL_WORD_HOLDS_FROM): (String) -> Boolean`: the word as it stands is in one of the lists with at least `from`.
- Produces (app): `DictionaryFacilitator.mainDictionaryFrequency(word: String, locale: Locale): Int`: the number the main dictionary of `locale` has for `word` as it stands, `Dictionary.NOT_A_PROBABILITY` if it has none; the group is found as `isWordOfDictionaries` finds it. `SuffixChain.answer` hands the engine `isOtherSmallWord = { word -> otherLocales.any { mainDictionaryFrequency(word, it) >= Names.SMALL_WORD_HOLDS_FROM } }`; while a recording runs each such question is kept with its answer for `SuffixChain.takeAskedSmall(): List<Pair<String, Boolean>>`, as `takeAsked` keeps the others.
- Test shadow: `frequenciesByLanguage: Map<String, Map<String, Int>>?` beside `wordsByLanguage`; a word of `wordsByLanguage` without a number counts 150.

- [ ] **Step 1: Write the failing tests.**
  - `DictWordsTest.aWordComesWithItsNumber`: the test dictionary's bytes give the numbers its words were written with; `smallAsker(listOf(mapOf("bill" to 131, "nick" to 83)))` says true for `bill`, false for `nick`, `Bill` and `london`.
  - `NameEvalTest.theReportSaysWhatARareSmallWordLetsThrough`: on the made-up pack of the file, with a list that has `bill` at 131 and one more name of the pack at 60, the report's new section names both numbers, and the row "names typed joined" counts that second name's forms as written.
  - `SuffixChainTest.aRareSmallWordDoesNotHoldItsNameBack`: with `TestPack.engineForNames()` (Task 5 adds it; until then a pack built in the test from two names and one chain), `wordsByLanguage = mapOf("en" to setOf("bill", "mike"))` and `frequenciesByLanguage = mapOf("en" to mapOf("mike" to 60))`: `SuffixChain.answer("mikeye").clearFix()?.text == "Mike'ye"`, and `SuffixChain.answer("billi").clearFix()` is null while its suggestions hold `Bill'i`.
- [ ] **Step 2: Run.** Expected: compile errors for the new functions, then the assertions fail.
- [ ] **Step 3: Implement.** In `DictWords` the byte that `read` skips today ("how common the word is") is the number. In `Main.kt` the `names` command and `replay --names` build their small-word answer with `smallAsker`; the `names` report gets a section "How common the small word is" with one row for each of 60, 80, 100 and 120: names let through, their share of the held-back use, their share of all name use; the rows of section 3 ("names typed joined") are printed for the number 100 and, as before, for "any small word"; and `names-freed.txt` in the `--out` folder lists the 100 most frequent names that 100 lets through, each with its number in each list.
- [ ] **Step 4: Build the development pack again and measure.** `./build-pack.sh` (the eight names struck on 2026-12-11 are in `names-struck.txt`), then `./names.sh` (about eight minutes). Expected: 9,271 plain names; "names typed joined, written right" clearly above the 64.7% of the first half, "written otherwise" not above 0.3%. Read `names-freed.txt`: ordinary words of English or Swedish among the freed names (`lemon`, `hint`, `penny`) are counted and named in the notes. A share written otherwise above 0.3%, or more than a third of the 100 freed names being ordinary words, is a finding: it is put to the owner at the stop with the rows for 60 and 80 beside it, and the number stays 100 until then.
- [ ] **Step 5: Run** the three suites and `SuffixChainTest`. Expected: all pass.
- [ ] **Step 6: Commit** — `feat: a rare small word of another language no longer holds a name back`.

---

### Task 3: The engine keeps a name's form: learned, left alone, spelled

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NameTypingTest.kt`, `PersonalEngineTest.kt`

**Interfaces:**
- A **name's form with the mark** is text with the pack's mark exactly once, a listed name of either kind before it, and behind it a complete chain that takes the mark (`engine.nameForm(name, rest, typedMark = true) != null`, `rest` not empty). Its key in the table's maps is `"<the name's letters><mark><the chain's letters>"` (`ankara'ya`). Any other text with a mark is ignored everywhere, as today. The table's file keeps its format; a `w`, `k` or `c` line may now hold such a word, and a table written by 0.10.1 reads as before.
- `learn`, `unlearn`, `forget`, `leaveAlone`, `isLeftAlone` and `spaceWasWrong` take a name's form with the mark as they take a word of letters. Such a word teaches no stem and is not among `topWords`. The engine keeps these words in a map of their own, apart from `own`: no code that walks letters meets the mark.
- The bar: among a name's forms ([withNameSteps]), those the user wrote `USES_TO_TRUST` times or more stand first, most used first, behind the name the space is going to write. From joined letters and behind a typed mark.
- From joined letters, one of the user's own words is not offered when it is the joined spelling of a name's form that the rule writes (`ankaraya` learned before 0.11.0).
- Typed text with the mark: no name is read if its key is left alone, or if `isOtherWord` knows the text in small letters with its mark (`can't`). `withNames` hands `isOtherWord` on.
- `keepsAsTyped(word, guessStems, isOtherWord, meant, packSentence)`: under a rule with names, a word that is left alone and reads as a name or a name's form (joined, or with the mark) is kept. Everything else as today.
- Produces: `PersonalEngine.isNameForm(word: String): Boolean` — true if `word` is what the rule writes for a name: a listed name's spelling alone, or a name with a complete chain, with the mark where the chain takes it and without where it does not (`Ankara`, `Ankara'ya`, `Ahmetler`, `Can'ın`); the capital of the spelling is required, further capitals are allowed (`ANKARA'YA`). False for `ankara`, `Ankaraya`, `Ankara'lar`, and on a pack without names.

- [ ] **Step 1: Write the failing tests** in `NameTypingTest` (helpers `engine()`, `meant`, `written`, `bar` and `ask` as in the file; `noOther` is new there: `private val noOther: (String) -> Boolean = { false }`):

```kotlin
@Test
fun aNameTakenBackIsLeftAlone() {
    val engine = engine()
    assertEquals("Ankara'ya", engine.written("ankaraya"))
    engine.leaveAlone("ankaraya")
    assertNull(engine.written("ankaraya"))
    assertTrue(engine.keepsAsTyped("ankaraya", true, noOther, meant(FixRule.KEYBOARD.withNames())))
    engine.forget("ankaraya")
    assertEquals("Ankara'ya", engine.written("ankaraya"))
}

@Test
fun aCapitalTakenBackBehindATypedMarkIsLeftAlone() {
    val engine = engine()
    assertEquals("Ankara'ya", engine.written("ankara'ya"))
    engine.leaveAlone("ankara'ya")
    assertTrue(engine.isLeftAlone("Ankara'ya"))
    assertNull(engine.written("ankara'ya"))
    assertEquals("Ankara'ya", engine.written("ankaraya")) // the joined letters are another word to the table
    engine.forget("ankara'ya")
    assertEquals("Ankara'ya", engine.written("ankara'ya"))
}

@Test
fun theUsersFormsOfANameComeFirst() {
    val engine = engine()
    val before = engine.bar("ankara")
    assertTrue(before.indexOf("Ankara'ya") < before.indexOf("Ankara'da"))
    repeat(2) { engine.learn("Ankara'da", true, noOther) }
    val after = engine.bar("ankara")
    assertTrue(after.indexOf("Ankara'da") < after.indexOf("Ankara'ya"))
    assertEquals("Ankara'da", engine.bar("ankara'").first())
    engine.forget("Ankara'da")
    assertEquals(before, engine.bar("ankara"))
}

@Test
fun aWordWithTheMarkThatIsNoNameFormIsNotLearned() {
    val engine = engine()
    val changes = engine.changes
    engine.learn("merge'i", true, noOther)
    engine.learn("Ankara'lar", true, noOther)
    engine.leaveAlone("merge'i")
    assertEquals(changes, engine.changes)
}

@Test
fun aLearnedFormIsTakenBackWithinTheMinute() {
    val engine = engine()
    engine.learn("Ankara'da", true, noOther)
    engine.learn("Ankara'da", true, noOther)
    engine.unlearn("Ankara'da")
    val bar = engine.bar("ankara")
    assertTrue(bar.indexOf("Ankara'ya") < bar.indexOf("Ankara'da"))
}

@Test
fun aJoinedSpellingLearnedBeforeIsNotOffered() {
    val engine = engine()
    repeat(3) { engine.learn("ankaraya", true, noOther) } // what every phone learned before names were read
    assertEquals("Ankara'ya", engine.written("ankaraya"))
    assertFalse("ankaraya" in engine.bar("ankar"))
    assertTrue("Ankara'ya" in engine.bar("ankara"))
}

@Test
fun textWithTheMarkThatIsAWordOfAnotherLanguageHasNoName() {
    val english: (String) -> Boolean = { it == "can't" || it == "can" }
    val engine = engine()
    assertNull(engine.ask("can't", isOtherWord = english).clearFix())
    assertTrue(engine.ask("can't", isOtherWord = english).suggestions.none { it.text.startsWith("Can'") })
    assertEquals("Can'ın", engine.ask("can'ın", isOtherWord = english).clearFix()?.text)
}

@Test
fun whatTheRuleWritesIsANameForm() {
    val engine = engine()
    for (word in listOf("Ankara", "Ankara'ya", "Ahmetler", "Can'ın", "İstanbul'a", "ANKARA'YA")) assertTrue(engine.isNameForm(word), word)
    for (word in listOf("ankara", "ankara'ya", "Ankaraya", "Ankara'lar", "Can", "masa", "merge'i")) assertFalse(engine.isNameForm(word), word)
}
```

  `Can` alone is no name form: a double word is read only behind a typed mark. One more in `PersonalEngineTest`, `aTableWithNameFormsIsWrittenAndReadAgain`: learn `Ankara'da` twice and leave `ankara'ya` alone on an engine with `NamePack.pack()`, write the table, read it into a new engine: both are still there; and a table file with only lines of letters reads as it did.
- [ ] **Step 2: Run** `./gradlew -q :engine:test --tests 'suffixchain.engine.NameTypingTest'`. Expected: `isNameForm` does not compile; with a stub every new test fails except `aWordWithTheMarkThatIsNoNameFormIsNotLearned`, which passes before and after. A test that passes where a failure is expected is looked into before any code is written.
- [ ] **Step 3: Implement.** One private function gives the key of a word for the table (`engine.normalized(word)`, else the key of a name's form with the mark, else null), and the six functions above use it. `rebuildIndex` fills the new map from the table's words.
- [ ] **Step 4: Run** the three suites. Expected: all pass; the tests of the first half unchanged.
- [ ] **Step 5: Commit** — `feat: the engine learns a name's form, leaves it alone when taken back, and says what a name is spelled like`.

---

### Task 4: A tapped form of a name: where the word ends, and what continues it

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SuffixEngine.kt`, `PersonalEngine.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NameTypingTest.kt`

**Interfaces:**
- Produces: `SuffixEngine.nameEndShare(name: Name, rest: String, typedMark: Boolean): Double` — the share of the name's uses that end at this form among those that pass through it, from the chains of its class as `stemEndShare` reads them for a learned stem; 0.0 if `rest` is no complete chain.
- `PersonalEngine.endShare(form, guessStems, isOtherWord)`: for a form that is no form of the pack and of no learned stem and is a name's form as written (`isNameForm`), the name's end share, moved by the user's own uses and deleted spaces as for any form.
- `PersonalEngine.continues(form, longer, guessStems, isOtherWord, meant: Meant? = null)`: asks `suggest` with `meant`, and compares the two words by their table keys, so that a form with the mark can continue a name.

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test
fun aNamesFormEndsTheWordAsOftenAsItsChainDoes() {
    val engine = engine()
    assertEquals(1.0, engine.endShare("Ankara'ya"), 0.001)          // nothing is built on it
    assertEquals(300.0 / 360.0, engine.endShare("Ankara'da"), 0.001) // "Ankara'daki" goes on
    assertTrue(engine.endShare("Ankara") in 0.4..0.6)                // the name alone against all its chains
    assertEquals(0.0, engine.endShare("Ankara'd"), 0.001)
}

@Test
fun aFormWithTheMarkContinuesItsName() {
    val engine = engine()
    val names = meant(FixRule.KEYBOARD.withNames())
    assertTrue(engine.continues("Ankara", "Ankara'ya", true, noOther, names))
    assertTrue(engine.continues("Ankara'da", "Ankara'daki", true, noOther, names))
    assertFalse(engine.continues("Ankara", "Ahmet'in", true, noOther, names))
    assertFalse(engine.continues("Ankara", "Ankara'ya", true, noOther)) // without the rule, as before
}
```

- [ ] **Step 2: Run.** Expected: both fail (0.0 for the first two shares; `continues` has no such parameter).
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the three suites. Expected: all pass.
- [ ] **Step 5: Commit** — `feat: a tapped form of a name knows where the word ends and what continues it`.

---

### Task 5: The space writes a name, and a typed apostrophe is kept

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SpaceRule.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Replay.kt` (`Said.fixFor`)
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt`, `SuffixChain.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (the block from `val chainActive` to `SuffixBar.merge`)
- Modify: `app/src/test/java/io/github/kadirhas/eklemeli/TestPack.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/SpaceRuleTest.kt`; `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`, `SuffixChainTest.kt`; `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`

**Interfaces:**
- Consumes: `FixRule.withNames()` (Task 1); the small-word question (Task 2); `keepsAsTyped` with names (Task 3).
- Produces:
  - `FixFor.NAME` — "they are a name of the pack as the typist wrote it: the capital and the mark are added, no letter is taken for a mistake". `SpaceRule.mayWrite` treats it as `RESTORED`: true unless `!correctionOn`, `!composing`, `reopened`, `mostlyCapitals`, `endsWithQuote` or a digit; neither `stockCorrection` nor a continuation holds it back. The bench uses it where it used `RESTORED` for a name.
  - `SuffixBar.BarAnswer` gets a seventh field `fixIsName: Boolean = false`. In `SuffixBar.answer`: `fix` is `answer.clearFix()` also when the first of `answer.fixes` is a name; `fixIsName` is true if the fix is a name the typed letters are read as, with no letter changed (the fix found among `answer.fixes` by its text has `isName` and `changed == 0`, as `Replay.Said.isName` says it). A typo fix that stands before a name (`typoBeforeName`) keeps the flags it has without names.
  - In `Suggest.kt` the case for the space rule is `NAME` if `fixIsName`, else as today.
  - `SuffixChain.keepsAsTyped(typed, points, packSentence)` always asks with the keyboard's reading; `Suggest.kt` drops the branch on `keyboardLacksLetters()` there.
  - `SuffixChain.onlyDropsMark(typed: String, correction: String): Boolean` — the loaded pack has a mark, `typed` holds it, and `correction` is `typed` without its marks, capitals aside (compared in small letters of the pack's language and of `Locale.ROOT`). In `Suggest.kt`, with `chainActive`: a stock correction for which this is true is no correction (`hasAutoCorrection` is false for it), for every word.
  - `TestPack.engineForNames(): SuffixEngine` — the entries of `engine()` with, re-declared in the app's test code (the app's tests do not see the engine's test fixtures), the words, names and name chains of the engine's `NamePack`, and three more names: `mike`/`Mike` 300 (the class of `hayri`: `Mike'ye`), `gökhan`/`Gökhan` 200 (the class of `can`: `Gökhan'ın`), `kitty`/`Kitty` 100 (the class of `bill`); the mark is `'`.

- [ ] **Step 1: Write the failing tests.**
  - `SpaceRuleTest.aNameIsWrittenAlthoughTheKeyboardHasACorrectionOrAContinuation` and `aNameNeedsTheKeyboardsConditionsForACorrection`, as the two tests for `RESTORED`.
  - `SuffixBarTest`, with `TestPack.engineForNames()` and `TurkishKeys.picture`: `aNameIsTheBarsFix` (`answer("ankaraya", …)`: `fix.word == "Ankara'ya"`, `fixIsName`, not `fixIsRestore`, not `fixIsForStart`); `aNameKeepsTheTypedCapitals` (`ANKARAYA` → `ANKARA'YA`); `aNameHeldBackIsOnTheBarAndIsNoFix` (`billi` with `bill` a common word of English: `fix` null, the entries hold `Bill'i`); `theBarAfterANameShowsItsForms` (`Ankara`: the first three entries are `Ankara'ya`, `Ankara'da` and one more form of the name; `Ankara'`: the same two first); `theStartOfANameThatBeginsAWordIsNotOffered` (`kit`: no `Kitty`; `kitt`: `Kitty`).
  - `SuggestTest`: `aNameIsWrittenAlthoughTheKeyboardHasACorrectionOfItsOwn` (stock corrects `ankaraya` to two words: the word that will be written is `Ankara'ya`); `aCorrectionThatOnlyDropsTheMarkIsNotWritten` (typed `Ankara'da` and typed `merge'i`, stock's first suggestion `Ankarada` and `mergei` with a score that corrects: no auto-correction; typed `dont` with stock `don't`: corrected as today); `aTypoFixHeldBackDoesNotLetTheNameThrough` (letters that read as a name and have a clear typo fix, with a stock correction present: the stock correction is written, not the name).
  - `InputLogicTest`, with a helper `typeTurkishWithNames()` (as `typeTurkishWithTouchPoints`, with `TestPack.engineForNames()`) and `typeNamesOnUsKeys()` (as `typePlainTurkish`, with that pack); each case is the typed keys and what the field holds:
    - `` `a joined name is written with its capital and mark` ``: `ankaraya ` → `Ankara'ya `; `istanbulda ` → `İstanbul'da `; `ankaraya,` → `Ankara'ya,` (with a space behind the comma where the test's settings write one).
    - `` `a name alone gets its capital` ``: `ankara ` → `Ankara `.
    - `` `a plural and a word-building suffix take no mark` ``: `ahmetler ` → `Ahmetler `, `ankaralı ` → `Ankaralı `.
    - `` `a typed apostrophe is kept` ``: `Ankara'ya `, `merge'i ` and `ankara' ` stay as typed.
    - `` `a name in small letters before a typed apostrophe gets its capital` ``: `ankara'ya ` → `Ankara'ya `.
    - `` `an ordinary word that reads as a name stays` ``: `bana ` and `canın ` stay.
    - `` `a double word is a name only behind a typed apostrophe` ``: `can'ın ` → `Can'ın `.
    - `` `my and your only behind a typed apostrophe` ``: `ankaram ` stays, `ankara'm ` → `Ankara'm `.
    - `` `a name that is a common word of English is offered and not written` ``: `wordsByLanguage = mapOf("en" to setOf("bill", "mike"))`, `frequenciesByLanguage = mapOf("en" to mapOf("mike" to 60))`: `billi ` stays; `mikeye ` → `Mike'ye `.
    - `` `letters that are a word of another language stay` ``: with `ahmete` declared a word of Swedish for the test, `ahmete ` stays; `ahmetin ` → `Ahmet'in `.
    - `` `a word of English with an apostrophe stays` ``: with `can't` and `can` words of English, `can't ` stays.
    - `` `two names that are about as likely stay` ``: `hayriye ` stays.
    - `` `a joined form learned before is written with its mark` ``: `SuffixChain.learn("ankaraya", false)` three times and `ankara` taught as a stem (as 0.10.1 left it, with `ankara` a word of English by its capital); then `ankaraya ` → `Ankara'ya `.
    - `` `a wrong key that makes a name is fixed as a typo` ``: a pack entry one neighbouring key from a listed name, typed with that tap towards the word's letter: the word is written, not the name.
    - `` `a name with a wrong key is fixed` ``: `ankarsya` with the `s` touched towards `a` → `Ankara'ya `.
    - `` `plain letters and a name` `` (US keys): `istanbula ` → `İstanbul'a `, `gokhanin ` → `Gökhan'ın `, `Ankara'yi ` → `Ankara'yı `.
    - `` `no name where corrections are off` ``: the input type without auto-correct → `ankaraya `.
    - `` `a pack without names writes no name` ``: with `TestPack.engine()`, `ankaraya ` stays.
- [ ] **Step 2: Run** each class. Expected: compile errors for `FixFor.NAME`, `fixIsName`, `onlyDropsMark`, `engineForNames`; once those exist as stubs the tests that expect a written name fail on the typed text, and the tests that expect the typed text pass before and after, except `a typed apostrophe is kept` where a stock correction is handed in.
- [ ] **Step 3: Implement** in the order engine, bench, `TestPack`, `SuffixBar`, `SuffixChain`, `Suggest.kt`. In `Suggest.kt` keep every changed line marked `// Eklemeli` as the block does, and do not touch HeliBoard's own conditions.
- [ ] **Step 4: Run** `SpaceRuleTest`, the cli suite, `SuffixBarTest`, `SuffixChainTest`, `SuggestTest`, `InputLogicTest`, `CapitalLetterTest`, `MarkSpaceTest`, the recording tests. Expected: all pass, `InputLogicTest` with its one known failure.
- [ ] **Step 5: Commit** — `feat: the space writes a name with its capital and its apostrophe, and a typed apostrophe is kept`.

---

### Task 6: Taking back, learning and tapping

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`revertCommit`, the call of `restoreTakenBack`)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`; `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Consumes: `leaveAlone` and `isNameForm` (Task 3); `endShare` and `continues` (Task 4).
- Produces:
  - `SuffixChain.fixTakenBack(typed: String, written: String)` (`@JvmStatic`) takes the place of `restoreTakenBack`. It marks `typed` as left alone in two cases: `written` only restores letters the keyboard on screen lacks (as today); or `written` is a name's form (`isNameForm`) and its letters, the mark left out, are the letters of `typed`, its mark left out, as they are or with such letters restored. Then it writes `Recording.table("leaveAlone", typed)` and saves the table. A fix that changed a letter marks nothing. Nothing where nothing is learned (personalised suggestions off; the caller leaves incognito mode out).
  - `SuffixChain.endsWordAfter(form)` needs no change of its own; `SuffixChain.continues(form, picked)` hands the keyboard's reading (no touch points) to `PersonalEngine.continues`.
  - `SuffixChain.learn`, `unlearn`, `forget` and `spaceWasWrong` need no change: the engine takes a name's form.

- [ ] **Step 1: Write the failing tests.**
  - `SuffixChainTest`, with `TestPack.engineForNames()` and `TurkishKeys.picture`: `takingBackANameLeavesTheWordAlone` (after `fixTakenBack("ankaraya", "Ankara'ya")`, `answer("ankaraya").clearFix()` is null and `keepsAsTyped("ankaraya")` is true; `forget("ankaraya")` ends it); `takingBackACapitalBehindATypedMark` (`fixTakenBack("ankara'ya", "Ankara'ya")`: `answer("ankara'ya").clearFix()` is null, `answer("ankaraya").clearFix()?.text == "Ankara'ya"`); `takingBackATypoFixThatMadeANameMarksNothing` (`fixTakenBack("ankarsya", "Ankara'ya")`); `takingBackARestoredName` (with `UsKeys.picture`: `fixTakenBack("gokhanin", "Gökhan'ın")` leaves `gokhanin` alone); `theMarkOnANameOutlivesTheTablesFile`; `aNameFormIsLearnedAndForgotten` (`learn("Ankara'da", false)` twice puts it before `Ankara'ya` in `suggest("ankara")`; `forget("Ankara'da")` undoes it).
  - `InputLogicTest`:
    - `` `a name taken back is left alone from then on` ``: `ankaraya ` → `Ankara'ya `; backspace → `ankaraya`; space; `ankaraya ` again → the field ends with `ankaraya ankaraya `.
    - `` `a name taken back is kept against the keyboard's own correction` ``: after the take-back, a stock correction for `ankaraya` is not written.
    - `` `a name taken back in incognito mode leaves no mark` `` and `` `with personalised suggestions off` ``, as the two tests for a restore.
    - `` `a tapped form of a name goes on with the chain` ``: `ankara` typed, the bar's `Ankara'da` tapped: the field holds `Ankara'da` and, where its end share writes the space, `Ankara'da `; the bar then holds `Ankara'daki`; a tap on it gives `Ankara'daki` in place of the shorter form and its space.
    - `` `a tapped name alone` ``: `ankar` typed, `Ankara` tapped, then `Ankara'ya` tapped from the bar after the automatic space: the field holds `Ankara'ya ` or `Ankara'ya`, never `Ankara Ankara'ya`.
    - `` `letters typed after a tapped form of a name` ``: `Ankara'da` tapped and kept open (or its space deleted), `ki` typed, space → `Ankara'daki `.
- [ ] **Step 2: Run.** Expected: `fixTakenBack` does not compile; with it the take-back tests fail on the second `Ankara'ya`, and the tap tests fail where the second tap starts a new word.
- [ ] **Step 3: Implement.** `InputLogic.revertCommit` calls `SuffixChain.fixTakenBack` where it calls `restoreTakenBack` today, before `unlearnWord`.
- [ ] **Step 4: Run** `SuffixChainTest`, `SuggestTest`, `InputLogicTest`, the recording tests. Expected: all pass, with the one known failure.
- [ ] **Step 5: Commit** — `feat: a name taken back is left alone, and a tapped form of a name goes on with its chain`.

---

### Task 7: The spell checker accepts what the rule writes

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (`acceptsSpelling`)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`

**Interfaces:**
- Consumes: `PersonalEngine.isNameForm` (Task 3).
- `SuffixChain.acceptsSpelling(word, locale)` is also true for a name's form as the rule writes it, under the conditions it has today (the engine is in use for the languages the keyboard types).

- [ ] **Step 1: Write the failing test** `aNameAsTheRuleWritesItIsSpelledRight`: with `TestPack.engineForNames()`, `acceptsSpelling` is true for `Ankara`, `Ankara'ya`, `Ahmetler`, `İstanbul'da` and false for `Ankara'lar` and `zzxqwk`; with `TestPack.engine()` it is false for `Ankara'ya`.
- [ ] **Step 2: Run.** Expected: fails for `Ankara'ya`.
- [ ] **Step 3: Implement.** Whether Android hands the checker `Ankara'ya` as one word is seen on the emulator (Task 10); `AndroidSpellCheckerSession` has code of HeliBoard's own for a word with a single quote and is not changed here.
- [ ] **Step 4: Run** `SuffixChainTest`. Expected: passes.
- [ ] **Step 5: Commit** — `feat: the spell checker accepts a name with its apostrophe`.

---

### Task 8: The recording says a name, and the bench replays 0.11.0

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `RecordingLines.kt`; `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`; the call in `Suggest.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `ReplayCases.kt`, `Replay.kt`, `ReplayReport.kt`
- Create: `suffix-engine/cli/src/test/resources/made-up-recording-0.11.txt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingLinesTest.kt`, `RecordingTest.kt`; `suffix-engine/cli/src/test/kotlin/suffixchain/cli/RecordingFileTest.kt`, `ReplayTest.kt`, `ReplayCasesTest.kt`

**Interfaces:**
- Consumes: `BarAnswer.fixIsName` (Task 5), `SuffixChain.takeAskedSmall()` (Task 2), `Replay.ruleOf` (Task 1), `FixFor.NAME`.
- Produces:
  - The `engine` line gets `"name"`: true if the fix is a name the typed letters are read as. `Recording.engine(…, restore: Boolean, name: Boolean)` in both flavours. Its `asked` list gets, for each small-word question, an entry `{"w": …, "small": true|false}` beside the entries with `"other"`.
  - The bench: an engine line without `name` (0.7.0 to 0.10.1) has none. A `small` answer of the file comes before the word lists, as an `other` answer does. In a session of 0.11.0 or later, the pack's mark typed between two letters belongs to the word; in an older session a word ends there, as today, so that the reports of old recordings do not change. A session of 0.11.0 is answered under `FixRule.KEYBOARD.withNames()` on its keyboard (`ruleOn` already carries the switches over).
  - The report counts names in a row of their own where it counts fixes by kind, and the block of `--names` is left out for a session that already read names.

- [ ] **Step 1: Write the failing tests.** `RecordingLinesTest`: the engine line with `name` true and with a `small` question, and without either. `RecordingTest`: typing `ankaraya` with `TestPack.engineForNames()` writes an engine line with `name` true and `changes` `["NAME"]`; typing `billi` writes a `small` question for `bill`. `RecordingFileTest`: a file of 0.10 reads as before; a file of 0.11 gives `name` and the `small` answers. `ReplayCasesTest`: in a session of 0.11.0 the keys `a n k a r a ' y a` and a space are one word, in a session of 0.10.1 two. `ReplayTest` on the new made-up recording: every engine line is answered as recorded, a name the space wrote is counted as written right, and the made-up recordings of 0.7 to 0.9 give the reports they give today (their tests unchanged).
- [ ] **Step 2: Make the made-up recording** as the earlier ones were made: a short session on the Turkish layout written by the test recorder with `TestPack.engineForNames()`: `ankaraya`, `ankara`, `ahmetler`, `ankara'ya`, `billi`, a name taken back and typed again, one ordinary word with a wrong key. Made-up words only.
- [ ] **Step 3: Run.** Expected: failures for the missing fields and for the word that ends at the mark.
- [ ] **Step 4: Implement,** app first, then the bench.
- [ ] **Step 5: Run** the recording tests of the app and `./gradlew -q :cli:test`. Expected: all pass. Then `./replay.sh` on each recording against its report from before, times and the pack-size line masked: no differing line (the count only).
- [ ] **Step 6: Commit** — `feat: the recording says when a name was written` and `feat: the bench replays a recording of 0.11.0 with its names`.

---

### Task 9: The app's pack gets the names

**Files:**
- Modify: `suffix-engine/build-release-pack.sh`
- Rebuilt: `app/src/main/assets/suffixchain/tr.pack`
- Modify: `suffix-engine/DATA-SOURCES.md` (the pack's format, size and checksum), `docs/wp12-notes.md`

- [ ] **Step 1: Keep the old pack** outside the repository (`/home/kadirhas/.local/share/eklemeli-wp12-before/tr.pack.app-0.10.1`).
- [ ] **Step 2: The script.** `build-release-pack.sh` gets the three arguments `build-pack.sh` already passes: `--name-min-count 50 --struck-names $PWD/names-struck.txt --marked-names $PWD/names-with-mark.txt`. Then run it (from `suffix-engine/`, after `. ./env.sh`).
- [ ] **Step 3: Check the pack** with a few lines of `jshell` on the cli's class path, or a test that is not kept: it opens, its format is 5, the mark is `'`, the eight names struck on 2026-12-11 are not in it, `ankara`, `istanbul` and `ahmet` are plain names and `can` is a double word; and for 2,000 words drawn evenly from the old pack's word list the count and the first three suggestions are the same in both packs. Expected: no difference. The number of names of each kind and the size of both files go into the notes. (The release pack is built from all of the text, the development pack from nine tenths: the number of names need not be the 9,271 of Task 2.)
- [ ] **Step 4: Run** the app's `SuffixChainTest` and `UpdateKeepsSettingsTest` (they open the shipped pack), and `./replay.sh` on each recording, `./taps.sh` and `./plain.sh` once more against the reports from before. Expected: tests pass; no differing line apart from times and the pack's size. Then `./replay.sh <recording> --names` is no longer the way to see names on a recording of 0.10: say in the notes how many words of each recording the rule of 0.11.0 would write differently (counts only), with the small-word number of Task 2.
- [ ] **Step 5: Commit** — `feat: the app's pack carries the names`.

---

### Task 10: On the emulator, against 0.10.1

**Files:**
- Create: `suffix-engine/emulator/name-list.txt`
- Modify: `suffix-engine/emulator/type_marks.py`, `test_type_marks.py`
- Modify: `docs/wp12-notes.md` (section "On the emulator")

The recipe for the emulator and its pitfalls is in the notes of the earlier packages (`docs/wp9-notes.md`, `docs/wp10-notes.md`); the emulator needs `/dev/kvm` to be writable. If it is not, this task stops there, the notes say that the check is open, and the owner is told. The baseline of 7.16 was typed with a list kept outside the repository (`/home/kadirhas/.local/share/eklemeli-wp12-emulator/`); its lines are the start of the new list.

- [ ] **Step 1: The helper.** `type_marks.py` gets a key `S` for shift (66, 2046 on the Turkish layout with the number row) and an option `--layout us` that types on the key centres `type_list.py` has for the US layout; its test gets a case for each.
- [ ] **Step 2: The list.** `name-list.txt` in the format of `mark-list.txt` (the keys, a tab, what the field should hold), made up, about 150 lines, each typed after `bugün ` unless it is a sentence of its own:
  - the 32 lines of the design's baseline table;
  - 40 more joined names with a suffix, spread over how common the name is, with every kind of chain (case, possessive, "to be", `-daki`), six of them before a comma or a dot;
  - 10 names alone, 10 with the plural or a word-building suffix, 5 built names (`türkçenin`), 3 that end in the plural (`alplerde`);
  - 15 ordinary words that read as a name with a suffix (`bana`, `sadece`, `canın`, `denize`, `buyrun`) and 5 double words behind a typed apostrophe;
  - 10 names that are small words of English or Swedish, five common (`billi`, `marka`) and five rare by Task 2's list;
  - 10 typed apostrophes that must stay (`merge'i`, `5'te`, `TBMM'de`, `Ankara'ya`, `ankara'`);
  - 10 short English and Swedish sentences, five with an apostrophe (`I can't come`, `he's here`), and 5 Turkish sentences with an English word in the middle;
  - a second part for the US layout, 30 lines: names that need a letter restored, with and without a typed apostrophe.
- [ ] **Step 3: The runs,** each in the background, results under the scratch folder:
  1. 0.10.1 (the debug APK built from `main`), Turkish layout with English and Swedish added, the number row shown, app data cleared: the list once (`tr-0101-empty`), then once more (`tr-0101-again`, which also leaves the table and HeliBoard's history).
  2. The new build installed over it, same data: the list (`tr-0110-table`).
  3. The new build, app data cleared: the list (`tr-0110-empty`).
  4. Turkish with the layout `qwerty`, app data cleared: the US part into 0.10.1 (`us-0101`) and into the new build (`us-0110`).
- [ ] **Step 4: By hand, on the new build, Turkish layout:** the bar after `ankar`, after `Ankara` and after `Ankara'` (a screenshot of each to the scratch folder, for the owner); a tap on a form and the chain after it; a fix, one backspace, the word typed again (stays), then removed from the bar by a long press and typed again (written); the bar while `can't` and `he's` are typed in an English sentence; with Eklemeli selected as the system's spell checker, whether `Ankara'ya` and `Ahmetler` are underlined.
- [ ] **Step 5: Time per key** on a long name form typed joined and on `degerlendirilemeyeceklerinden`, 0.10.1 against the new build, as the earlier packages measured it. Expected: no difference a finger notices.
- [ ] **Step 6: Write the results into the notes:** the table of the six runs (right, another word, left, by group of the list); every line 0.10.1 wrote right and the new build did not, by name and with its cause; what the table and the history of 0.10.1 change. A line that comes out worse and is not explained by a decision of the owner is a finding: a failing test first, then the fix, then that run again.
- [ ] **Step 7: Commit** — `test: a list of names typed on the emulator`, `docs: names on the emulator, against 0.10.1`.

---

### Task 11: Version 0.11.0 and the record

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 17`, `versionName = "0.11.0"`), `CHANGELOG.md`, `README.md`, `docs/wp12-notes.md`, `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (7.16 "Set in the keyboard half"; the state line of section 10)

- [ ] **Step 1: The version** and the section `## 0.11.0` of `CHANGELOG.md` in the voice of the sections above it: what someone who types names in one piece gets (`ankaraya` → `Ankara'ya`, a name alone, the plural without the mark, the bar after a name, plain letters), that a typed apostrophe now stays, one backspace and it stays taken back, names that are also English or Swedish words, and what is not done (names the list lacks, a name that is also an ordinary word, abbreviations and numbers). It says that the list comes from film subtitles and knows well-known names only.
- [ ] **Step 2: The README:** one paragraph under "What it does today", worded from the changelog, and the status line.
- [ ] **Step 3: The notes:** `docs/wp12-notes.md` gets the second half under the first: what was built, the measurement of Task 2, the pack, the emulator, the builder's calls made in this half, what is not built, and what a phone could show. Its title and first paragraph no longer say "engine half" alone. The design: what was set in this half, and the state line.
- [ ] **Step 4: Every suite once more:** engine, cli, model builder; every test class of the app, one at a time; the release and the recording APK built and signed locally and checked with `.github/check-apks.sh <release.apk> <recording.apk>`. Expected: all pass with the one known failure; the totals go into the notes.
- [ ] **Step 5: Commit** — `chore: version 0.11.0`, `docs: the keyboard half of package 12`.
- [ ] **Step 6: One review of the whole branch** by a reviewer with a fresh context, with this plan's Review Focus and the rulings made while building; findings that matter are fixed with a failing test first. Then stop: the owner gets what was built, the numbers, what to try on a phone, and the open points (what Task 2 measured for the small-word number among them). Merging into `main`, pushing and a tag for 0.11.0 each wait for the owner's word.
