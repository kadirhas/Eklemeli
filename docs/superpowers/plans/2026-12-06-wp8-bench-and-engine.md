# Work package 8, first half: the replay bench and the engine's new kinds of fix — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A terminal command replays a recording through the engine's real code and says, per kind of mistake and per rule, how many recorded misses are fixed and how many right words are broken; the engine can fix a digit hit for a letter, a typo that is a word, a letter missing or too many and a Turkish letter mix-up, each behind a switch that is off in the rule the app uses.

**Architecture:** The arithmetic that turns key rectangles and touch points into the engine's evidence (`KeyGrid`), and the conditions under which the space writes the engine's fix (`SpaceRule`), move from the app into the engine module, so that the app and the bench run the same code. The bench (cli module) reads a recording into cases, labels each with what was meant from what the owner did next, asks `PersonalEngine` under a given `FixRule` with the recorded taps and facts, and compares. `FixRule` grows one field per new kind; `FixRule.TAPS`, which the app uses, keeps every new field off, so the app's answers do not change in this half.

**Tech stack:** Kotlin (engine and cli modules under `suffix-engine/`, a few app files), Gradle, kotlin.test, kotlinx.serialization (cli only).

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.13. Background: 7.10, 7.11, 7.12, `docs/wp7-notes.md`, `docs/wpR-notes.md`.

## Global constraints

- **No word of a real recording in the repository:** not in tests, notes, commit messages, this plan, or a file inside the project folder. Everything here uses made-up words. The `replay` command prints counts, categories and single letters, and writes no file. The path of a real recording is given on the command line and written nowhere in the repository.
- With `FixRule.TAPS` and with `FixRule.ONE_LETTER` every answer of the engine is exactly what it is today: every existing test of the engine, the cli and the app passes unchanged, apart from a changed call where a signature grows.
- The app behaves as before in this half: no version change, no changelog entry, nothing released.
- The engine module stays free of Android code, keyboard layouts and Turkish rules: JVM 11 bytecode, JDK 11 API, no dependency besides the Kotlin standard library. Which letters are partners (`ı`/`i`) and which keys exist is told to it.
- Units as before: x in key gaps, y in row gaps, both measured from the letter keys only, so that adding the number row changes no existing number.
- A kind counts as worth switching on when, on the half of the sessions its numbers were not set on, it fixes at least three known misses for each right word it breaks or bar it disturbs, and at least five in all (whole and rebuilt words together, shown apart). The owner sees the counts and decides near the line.
- Build and test the engine and cli from `suffix-engine/` after `. ./env.sh`. App tests: from the repository root with `ANDROID_HOME` set, `./gradlew :app:testDebugUnitTest --tests '<class>'`, one class at a time. Scripts under `suffix-engine/` are ignored by the root `.gitignore`: add them with `git add -f`.
- Work on the branch `wp8-missed-corrections`; nothing is pushed. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- A recording of 0.7.0 (bar lines without `of`, every keyboard line with its keys) and a session without an `end` line are read like one of 0.7.1: test `anOlderRecordingAndASessionWithoutAnEndAreRead` (Task 3).
- A typed word that differs from the written one only in capitals, also `İ`/`i` and `I`/`ı` by Turkish rules, is neither a miss nor a fix: test `aCapitalIsNotAMistake` (Task 3).
- Letters that came from a tapped form (a `pick` that kept the word open) are never replaced in the replay, and a letter from a popup has no touch point and breaks nothing: test `keptLettersAndPopupLettersInACase` (Task 4).
- A word with a digit for which no replacement gives a known word (`mp3`, `a4`, `yap2`) gets no fix and nothing throws, with the digit switch on: test `aDigitThatMakesNoWordIsLeft` (Task 6).
- A word of 48 letters with every tap near a border, with dropped and added letters switched on, answers within 20 ms on the PC: test `aLongWordStaysFastWithLengthChanges` (Task 8).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/KeyGrid.kt` (new) | Drawn keys and touch points in pixels → a `Meant` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SpaceRule.kt` (new) | May the space write the engine's fix |
| `.../engine/Meant.kt`, `TapModel.kt`, `PersonalEngine.kt`, `PersonalTable.kt` (modify) | The new kinds, their switches, the words left alone |
| `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`, `KeyboardPicture.kt` (modify) | Thin wrappers over `KeyGrid` |
| `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (modify) | Calls `SpaceRule` |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt` (new) | A recording as sessions of lines |
| `.../cli/ReplayCases.kt` (new) | Lines → cases, what was meant, the kind of difference |
| `.../cli/Replay.kt` (new) | A case under a rule → what the space would write; the proof |
| `.../cli/ReplayReport.kt` (new) | The tables |
| `.../cli/Main.kt`, `TurkishQ.kt`, `RecordingReader.kt` (modify), `suffix-engine/replay.sh` (new) | The command |
| `suffix-engine/cli/src/test/resources/made-up-replay.txt` (new) | A made-up recording with a case of every sort and kind |
| `docs/wp8-notes.md` (new) | Results, in numbers |

---

### Task 1: `KeyGrid`, the shared reading of keys and touch points

A move with no change in behaviour.

**Files:** create `KeyGrid.kt` and `engine/src/test/kotlin/suffixchain/engine/KeyGridTest.kt`; modify `KeyboardLetters.kt`, `KeyboardPicture.kt`; `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt` must pass unchanged.

**Interfaces (produced):**

```kotlin
/** A key as it is drawn: the code it writes and the centre of its rectangle, in pixels. */
class DrawnKey(val code: Int, val centreX: Int, val centreY: Int)

class KeyGrid private constructor(/* centres, across, down, locale, model */) {
    val across: Double   // the usual gap between neighbouring letter keys of a row, in pixels
    val down: Double     // the usual gap between letter rows, in pixels
    /** What the letters of [typed] may have been meant as. [xs]/[ys]: one touch point per typed letter in pixels, negative for none; null arrays: no letter has one. */
    fun reading(xs: IntArray?, ys: IntArray?, keptLetters: Int, typed: String, rule: FixRule = FixRule.TAPS): Meant
    /** For every letter how far it was touched from the middle of its own key, "dx,dy" in the grid's units, "-" without a point. Names no letter. */
    fun offsets(xs: IntArray?, ys: IntArray?, typed: String): String
    /** True if the keys of [a] and [b] are near enough for one to be guessed for the other. */
    fun areNeighbours(a: Char, b: Char): Boolean
    /** The letter keys one row below [digit]'s key whose middles are less than 0.75 key gaps to the side; empty for a grid without digits. */
    fun lettersUnder(digit: Char): List<Char>
    companion object {
        const val OWN_KEY_REACH = 0.75
        fun of(keys: List<DrawnKey>, locale: Locale, spread: Double = TapModel.SPREAD, shiftAcross: Double = 0.0, shiftUp: Double = 0.0,
               withDigits: Boolean = false, partners: Map<Char, Char> = emptyMap()): KeyGrid
    }
}
```

`of` is today's `KeyboardLetters.measure` (letter keys only, units from the median gaps, capitals as their small letters in `locale`) followed by today's `KeyboardPicture` (`TapModel.fromKeyCentres(centres, spread, spread * across / down)`, the taps of `KeyboardPicture.taps` and `tapOf` with the 0.75 reach). `shiftAcross`/`shiftUp` move the middle of every key's scatter (in the grid's units, right and up positive); With `withDigits` the grid also keeps where the digit keys are, for `lettersUnder`; the units still come from the letter keys alone. What a tap on a digit is guessed as comes in Task 6, and `partners` is used from Task 7 on. `KeyboardLetters.pictureOf` builds a `KeyGrid` from `LetterKey`s; `KeyboardPicture` keeps its public functions and delegates.

- [ ] **Step 1: Write the failing tests** (`KeyGridTest`; `keys` = `q w e` at x 45, 135, 225, y 80 and `a s` at x 50, 148, y 245; locale `tr`):

```kotlin
@Test fun unitsComeFromTheLetterKeys() { assertEquals(90.0, grid.across); assertEquals(165.0, grid.down) }
@Test fun aTapAtTheBorderSpeaksForTheNeighbour() =
    assertEquals(1.0, grid.reading(intArrayOf(90), intArrayOf(80), 0, "q").at(0, 'q').first { it.letter == 'w' }.support, 1e-9)
@Test fun aNegativePointIsNoPoint() =
    assertEquals(TapModel.NO_TAP, grid.reading(intArrayOf(-1), intArrayOf(-1), 0, "q").at(0, 'q')[0].support)
@Test fun aPointFarFromItsOwnKeyIsNoPoint() =   // 0.76 key gaps to the right of q's middle
    assertEquals(TapModel.NO_TAP, grid.reading(intArrayOf(114), intArrayOf(80), 0, "q").at(0, 'q')[0].support)
@Test fun aCapitalIsItsSmallLetter() = assertEquals('w', grid.reading(intArrayOf(90), intArrayOf(80), 0, "Q").at(0, 'q')[0].letter)
@Test fun keptLettersAreNotReplaced() = assertEquals(emptyList(), grid.reading(null, null, 1, "q").at(0, 'q'))
@Test fun aShiftMovesTheMiddle() {   // the scatter's middle 0.1 key gaps to the right: a tap there is a centre tap
    val shifted = KeyGrid.of(keys, tr, shiftAcross = 0.1)
    assertTrue(shifted.reading(intArrayOf(54), intArrayOf(80), 0, "q").at(0, 'q')[0].support < grid.reading(intArrayOf(54), intArrayOf(80), 0, "q").at(0, 'q')[0].support)
}
@Test fun offsetsNameNoLetter() = assertEquals("0.50,0.00", grid.offsets(intArrayOf(90), intArrayOf(80), "q"))
@Test fun theLettersUnderADigit() {   // digits 1 and 2 at x 54 and 162, y -85: 1 lies over q, 2 over w and e
    val withDigits = KeyGrid.of(keys + digitKeys, tr, withDigits = true)
    assertEquals(listOf('q'), withDigits.lettersUnder('1')); assertEquals(listOf('w', 'e'), withDigits.lettersUnder('2'))
    assertEquals(emptyList(), grid.lettersUnder('1')); assertEquals(grid.down, withDigits.down)
}
```

- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'suffixchain.engine.KeyGridTest'` → FAIL (no `KeyGrid`).
- [ ] **Step 3: Implement `KeyGrid`; turn `KeyboardLetters` and `KeyboardPicture` into wrappers.**
- [ ] **Step 4: Run** the engine tests, then `KeyboardLettersTest`, `SuffixChainTest` and `helium314.keyboard.latin.SuggestTest` of the app → PASS, no test file of the app changed.
- [ ] **Step 5: Commit** `refactor: the reading of keys and touch points moves into the engine module`.

### Task 2: `SpaceRule`, one function for "may the space write the fix"

**Files:** create `SpaceRule.kt`, `SpaceRuleTest.kt`; modify `Suggest.kt` (the `engineFix` expression, lines 166-177 today).

**Interfaces (produced):**

```kotlin
/** What the keyboard knows when it decides whether the space may write the engine's fix. */
class SpaceFacts(
    val correctionOn: Boolean,            // HeliBoard's conditions: the setting and the field allow a correction
    val stockCorrection: Boolean,         // HeliBoard has a correction of its own that it will write
    val composing: Boolean,
    val reopened: Boolean,                // reopened by the cursor, and not kept open by a tapped form
    val hasDigits: Boolean,
    val mostlyCapitals: Boolean,          // mostly capitals and not all capitals
    val endsWithQuote: Boolean,
    val continuedInPackLanguage: Boolean, // a suggestion from a dictionary of the pack's language continues the typed letters
    val continuedInOtherLanguage: Boolean,
)
enum class FixFor { UNKNOWN_LETTERS, START_OF_A_WORD, A_WORD }
object SpaceRule {
    fun mayWrite(facts: SpaceFacts, fixFor: FixFor, packSentence: Boolean, fixReplacesEveryDigit: Boolean = false): Boolean
}
```

`mayWrite` is today's expression: all of `correctionOn`, `!stockCorrection`, `composing`, `!reopened`, `!mostlyCapitals`, `!endsWithQuote`; `!hasDigits || fixReplacesEveryDigit`; and no continuation that holds it back: for `UNKNOWN_LETTERS` any continuation does; for `START_OF_A_WORD` only one in another language outside a pack sentence; for `A_WORD` none does (design 7.13, situation 3). `Suggest.kt` builds the facts in one pass over `suggestionsContainer` and passes `fixReplacesEveryDigit = false`, `FixFor.A_WORD` never, until the keyboard half.

- [ ] **Step 1: Write the failing tests** (`SpaceRuleTest`; `ok` = a `SpaceFacts` with which today's fix is written; `with` is a helper of the test that copies it with a continuation in the pack's language, in another language, or a digit):

```kotlin
@Test fun writtenWhenNothingHoldsItBack() = assertTrue(SpaceRule.mayWrite(ok, FixFor.UNKNOWN_LETTERS, false))
@Test fun eachOfHeliBoardsConditionsHoldsItBack() { /* correctionOn=false, stockCorrection, !composing, reopened, mostlyCapitals, endsWithQuote: each alone → false */ }
@Test fun aContinuationHoldsBackAFixForUnknownLetters() { /* in either language → false, also in a pack sentence */ }
@Test fun aStartFixYieldsOnlyToAnotherLanguageOutsideAPackSentence() {
    assertTrue(SpaceRule.mayWrite(ok.with(pack = true), FixFor.START_OF_A_WORD, false))
    assertFalse(SpaceRule.mayWrite(ok.with(other = true), FixFor.START_OF_A_WORD, false))
    assertTrue(SpaceRule.mayWrite(ok.with(other = true), FixFor.START_OF_A_WORD, true))
}
@Test fun aFixForAWordIsNotHeldBackByAContinuation() = assertTrue(SpaceRule.mayWrite(ok.with(pack = true, other = true), FixFor.A_WORD, false))
@Test fun aDigitHoldsItBackUnlessTheFixReplacesEveryDigit() {
    assertFalse(SpaceRule.mayWrite(ok.with(digits = true), FixFor.UNKNOWN_LETTERS, false))
    assertTrue(SpaceRule.mayWrite(ok.with(digits = true), FixFor.UNKNOWN_LETTERS, false, fixReplacesEveryDigit = true))
}
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement; call it from `Suggest.kt`** (marked `// Eklemeli`). **Step 4: Run** `SpaceRuleTest`, then the app's `SuggestTest`, `InputLogicTest`, `io.github.kadirhas.eklemeli.SuffixBarTest` → PASS unchanged.
- [ ] **Step 5: Commit** `refactor: one function decides whether the space writes the engine's fix`.

### Task 3: A recording as cases

**Files:** create `RecordingFile.kt`, `ReplayCases.kt`, `RecordingFileTest.kt`, `ReplayCasesTest.kt`, `made-up-replay.txt`; modify `RecordingReader.kt` (it reads through `RecordingFile` and keeps its checks and its tests).

**Interfaces (produced):**

```kotlin
class RecLine(val kind: String, val t: Long, val json: JsonObject)          // one line; helpers text(name), number(name), flag(name)
class RecSession(val lines: List<RecLine>, val autoCorrection: Boolean)
object RecordingFile { fun read(lines: Sequence<String>): List<RecSession> } // throws RecordingFormatException as RecordingReader does

class TypedLetter(val char: Char, val x: Int, val y: Int)                    // x, y negative: no touch point
class RecordedFacts(val typed: String, val fix: String?, val forStart: Boolean, val source: String, val inPackDicts: Boolean,
    val inOtherLanguage: Boolean, val packSentence: Boolean, val barSentence: Boolean, val mayWrite: Boolean, val continued: Boolean)
class RecordedBar(val words: List<String>, val willWrite: Int, val stock: Boolean)
enum class Sort { WHOLE, REBUILT, CONTINUATION_TAP }
enum class Kind { NEIGHBOUR, DIGIT, MIX_UP, MISSING, EXTRA, MISSING_AND_NEIGHBOUR, EXTRA_AND_NEIGHBOUR }
class Case(val sort: Sort, val session: Int, val letters: List<TypedLetter>, val keptLetters: Int, val keys: List<DrawnKey>,
    val facts: RecordedFacts?, val bar: RecordedBar?, val phoneWrote: String?, val meant: String?, val kind: Kind?) {
    val typed: String
}
class CaseList(val cases: List<Case>, val notFromKeys: Int, val unclear: Int, val digitsFirst: Int)
object ReplayCases {
    fun of(sessions: List<RecSession>, partners: Map<Char, Char>, locale: Locale): CaseList
    /** The kind of difference between [typed] and [meant], null if there is none of the kinds or they are the same. */
    fun kindOf(typed: String, meant: String, grid: KeyGrid, partners: Map<Char, Char>, locale: Locale): Kind?
}
```

**How the lines become cases.** Per session, keep the word being typed: a `key` whose `out` is one letter or digit adds a letter with its `x`, `y` (none on a popup letter); a `pick` with `open` true replaces it by the picked word without touch points and sets `keptLetters` to its length; a `backspace` with `what` "letter" takes the deleted letters off its end; a `cursor`, `field`, `other` or `view` line, and a key that writes anything else, empties it. `keys` is the last keyboard written or named before the last letter; `facts` the last `engine` line whose `typed` equals the letters; `bar` the last `bar` line.

- **WHOLE from a `word` line** not written by a tap (`by` is not "pick"). If the kept letters differ from the line's `typed` (capitals aside), the case is counted in `notFromKeys` and dropped. `phoneWrote` is `written`. `meant`: the `typed` letters if an `undo` of a fix follows; else, if a run of backspace follows directly (only `engine`, `bar`, `table`, `keyboard` lines between) that deletes more than the separator, the next `word`'s `written` or `pick`'s word N, provided `kindOf(typed, N)` is a kind or N is the typed or the written word, and otherwise null (counted in `unclear`); else `written`.
- **WHOLE from a `pick`** at the end of typed letters T, when `kindOf(T, picked)` is a kind: `meant` is the picked word, `phoneWrote` the bar's `willWrite` word or T.
- **CONTINUATION_TAP:** a `pick` whose word begins with T and is longer.
- **REBUILT:** a word that reached a WHOLE case with exactly one run of backspace inside it and a known `meant` M. C is the letters before the run, k the number deleted, N the letters typed after it. The rebuilt word is C + N.drop(j) with its touch points, for the first j of k, k−1, k+1, …, 0 for which `kindOf(rebuilt, M)` is a kind; none: no case. `facts`, `bar`, `phoneWrote` are null.
- `digitsFirst` counts digits written straight before the first letter of a word (the keyboard never makes them part of it).

**`kindOf`**, letters compared in small letters of `locale`. Same length: every differing place is a digit typed for a letter under it (`grid.lettersUnder`, the grid built with digits), a partner pair, or neighbouring keys (`grid.areNeighbours`); at most three places. Any digit: `DIGIT`; all partners: `MIX_UP`; else `NEIGHBOUR`. One letter longer or shorter: after taking one letter out of the longer, equal: `EXTRA` (typed longer) or `MISSING`; equal but for one neighbouring place: `EXTRA_AND_NEIGHBOUR`, `MISSING_AND_NEIGHBOUR`. Anything else: null.

**`made-up-replay.txt`:** two sessions (the first as 0.7.0 writes it, the second as 0.7.1, without an `end` line), a keyboard with the Turkish Q letter rows and the number row, and one case each of: a word typed right and kept; `yaoacak` fixed by the engine and kept; a fix taken back; `yapı5or` left and retyped by hand as `yapıyor`; `geldin` left and changed to `geldim`; `yaptıım` left and changed to `yaptım`; a word reworded; `gömder` with one backspace run inside it finished as `gönderdim`; a tap on `yapacak` after `yap`; a tap on `yaptım` after `yaptın`; a word after a tapped form kept open; a word with a popup letter; `İyi` written for `iyi`; `2` then `de`.

- [ ] **Step 1: Write the failing tests:**

```kotlin
// RecordingFileTest
@Test fun anOlderRecordingAndASessionWithoutAnEndAreRead() { assertEquals(2, sessions.size); assertTrue(sessions[0].autoCorrection) }
@Test fun aBrokenLineIsRefusedWithItsNumber() = assertEquals(3, assertFailsWith<RecordingFormatException> { read(madeUp.take(2) + "{") }.lineNumber)
// ReplayCasesTest (cases of made-up-replay.txt, found by their typed letters)
@Test fun aKeptWordWasMeant() = assertEquals("yapacak", case("yapacak").meant)
@Test fun aFixTakenBackMeantTheTypedLetters() = assertEquals("yaoacak", takenBack.meant)
@Test fun aWordRetypedByHandMeantWhatStoodThereInTheEnd() { assertEquals("yapıyor", case("yapı5or").meant); assertEquals(Kind.DIGIT, case("yapı5or").kind) }
@Test fun theKinds() { assertEquals(Kind.NEIGHBOUR, case("geldin").kind); assertEquals(Kind.EXTRA, case("yaptıım").kind); assertEquals(Kind.NEIGHBOUR, case("yaptın").kind) }
@Test fun aRewordedWordIsUnclear() = assertEquals(1, list.unclear)
@Test fun aBackspaceRunIsRebuiltAsIfTypedOn() { val c = list.cases.single { it.sort == Sort.REBUILT }; assertEquals("gömderdim", c.typed); assertEquals("gönderdim", c.meant); assertNull(c.facts) }
@Test fun aTapOnAContinuationIsItsOwnSort() = assertEquals("yap", list.cases.single { it.sort == Sort.CONTINUATION_TAP }.typed)
@Test fun aCapitalIsNotAMistake() { assertNull(case("İyi").kind); assertNull(ReplayCases.kindOf("Iyi", "ıyı", grid, partners, tr)) }
@Test fun keptLettersAndTouchPoints() { assertEquals(7, afterTappedForm.keptLetters); assertTrue(withPopup.letters.any { it.x < 0 }) }
@Test fun aDigitBeforeTheFirstLetterIsCountedNotACase() = assertEquals(1, list.digitsFirst)
```

- [ ] **Step 2: Run** `./gradlew :cli:test --tests 'suffixchain.cli.ReplayCasesTest' --tests 'suffixchain.cli.RecordingFileTest'` → FAIL.
- [ ] **Step 3: Implement.** `TurkishQ` gains `val partners: Map<Char, Char>` (`ı`/`i`, `o`/`ö`, `u`/`ü`, `c`/`ç`, `s`/`ş`, `g`/`ğ`, both ways).
- [ ] **Step 4: Run** all cli tests → PASS, `RecordingReaderTest` unchanged.
- [ ] **Step 5: Commit** `feat: a recording read as cases, each with what was meant`.

### Task 4: Replay under a rule, the proof, the command

**Files:** create `Replay.kt`, `ReplayTest.kt`, `suffix-engine/replay.sh`; modify `Main.kt`.

**Interfaces (produced):**

```kotlin
enum class Gap { OTHER_LANGUAGE, CONTINUATION_LANGUAGE, NOT_REPRODUCED }
enum class HeldBy { BAR_LANGUAGE, TOO_SHORT, READ_AS_OTHER_LANGUAGE, KNOWN_AS_TYPED, IN_DICTIONARY, NO_CANDIDATE, FLOOR, MARGIN, START_SUPPORT, CONTINUED, STOCK, OTHER }
class Outcome(val writes: String, val engineFix: String?, val gap: Gap?, val heldBy: HeldBy?, val nanos: Long)
class Proof(val lines: Int, val decidable: Int, val agree: Int, val withFix: Int, val withFixAgree: Int, val causes: Map<String, Int>)
class Replay(engine: SuffixEngine, sessions: List<RecSession>, locale: Locale, partners: Map<Char, Char>) {
    val cases: CaseList
    /** What the space would write for [case] under [rule], with the keys read by [spread] and the shifts. */
    fun outcome(case: Case, rule: FixRule, spread: Double = TapModel.SPREAD, shiftAcross: Double = 0.0, shiftUp: Double = 0.0): Outcome
    /** Every engine line of the recording answered again under FixRule.TAPS and compared with what the line says. */
    fun proof(): Proof
}
```

- **The engine's answer** for a case: `PersonalEngine.suggest(typed, guessStems = facts.barSentence, isOtherWord = oracle, meant, packSentence = facts.packSentence)`, where `meant` is `KeyGrid.of(case.keys, …).reading(…)`, or null when `facts.inPackDicts` (as the app does today; Task 9 changes this for rules with situation 3).
- **The oracle** answers "is this a word of another language" from every `engine` line of the same recording (`typed` in small letters → `inOtherLanguage`). A string it was never told about makes the outcome `Gap.OTHER_LANGUAGE`.
- **The table of learned words** starts empty per recording and follows the `table` lines in order (`learn`, `unlearn`, `forget`, `spaceWrong`), `learn` with the `barSentence` of the line before it.
- **`writes`:** if the case's bar says HeliBoard's correction would be written (`willWrite` ≥ 0 and `stock`): that word. Else the engine's clear fix if `SpaceRule.mayWrite` lets it through, with facts from the session (`autoCorrection`), the typed letters (digits, capitals, a quote) and the line (`continued`); else the typed letters. `continued` does not say in which language: for a `START_OF_A_WORD` fix outside a pack sentence the rule is asked both ways, and if the answers differ the outcome is `Gap.CONTINUATION_LANGUAGE`. A REBUILT case has no facts: `writes` is the engine's clear fix or the typed letters, with the last known `barSentence` and `packSentence` of its word.
- **A case the bench cannot reproduce:** if under `FixRule.TAPS` the engine's fix or `mayWrite` differs from the case's own `engine` line, the outcome under every rule is `Gap.NOT_REPRODUCED`.
- **`heldBy`**, for a case whose `meant` differs from `writes`: the first condition in the order of the enum that explains why the meant word was not written.
- **The proof:** every `engine` line with its word's letters and touch points; decidable if the oracle knows every string asked. The limit of the design (2 in 100) applies to `withFix`: lines where the file or the bench names a fix. `causes` names what the bench can tell by itself (a recorded candidate the pack lacks, a source of `OWN_WORD` or `LEARNED_STEM`: "words learned before the recording"); the rest is "unexplained".
- **The command:** `cli replay <pack> <recording> [<recording> ...]`; `replay.sh` takes the app's pack `../app/src/main/assets/suffixchain/tr.pack` and passes its arguments on, like `recording.sh`. In this task it prints the first two blocks of Task 5's report (what was read, the proof).

- [ ] **Step 1: Write the failing tests** (`ReplayTest`, on `made-up-replay.txt` with `StemPack.engine()`):

```kotlin
@Test fun todaysRuleWritesWhatThePhoneWrote() = assertEquals("yapacak", replay.outcome(case("yaoacak"), FixRule.TAPS).writes)
@Test fun aWordTheEngineCannotFixIsLeft() { val o = replay.outcome(case("yapı5or"), FixRule.TAPS); assertEquals("yapı5or", o.writes); assertEquals(HeldBy.NO_CANDIDATE, o.heldBy) }
@Test fun heliBoardsOwnCorrectionIsTakenFromTheFile() = assertEquals(stockCase.phoneWrote, replay.outcome(stockCase, FixRule(margin = 1.0)).writes)
@Test fun aStringTheFileNeverAnsweredIsAGap() = assertEquals(Gap.OTHER_LANGUAGE, replay.outcome(caseAskingAboutAStem, FixRule.TAPS).gap)
@Test fun keptLettersAndPopupLettersInACase() { assertEquals(afterTappedForm.typed, replay.outcome(afterTappedForm, FixRule.TAPS).writes); replay.outcome(withPopup, FixRule.TAPS) }
@Test fun theProofAgreesOnTheMadeUpRecording() { val p = replay.proof(); assertEquals(p.withFix, p.withFixAgree); assertTrue(p.withFix >= 1) }
@Test fun aLearnedWordFollowsTheTableLines() { /* a word with two `learn` lines before it is kept as typed afterwards */ }
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** all cli tests → PASS.
- [ ] **Step 5: Run the proof on the real recording** (`./replay.sh <path given by the owner>`). Expected: at least 98 of 100 lines with a fix agree, or every further disagreement has a named cause. If not, find the cause (first suspects: the grid's units against the phone's, capitals, words learned before the recording) and repair the bench before going on. Put the two shares and the causes into `docs/wp8-notes.md`.
- [ ] **Step 6: Commit** `feat: replay a recording through the engine and prove it against the phone's answers`.

### Task 5: The report

**Files:** create `ReplayReport.kt`, `ReplayReportTest.kt`; modify `Main.kt`.

**Interfaces (produced):** `class Setting(val name: String, val rule: FixRule, val spread: Double = TapModel.SPREAD, val shiftAcross: Double = 0.0, val shiftUp: Double = 0.0)`; `object ReplayReport { fun of(replay: Replay, settings: List<Setting>, half: Int? = null, sheet: Boolean = false): String }`. `Main.kt` holds the list of settings to compare (today's first), and takes `--half 0|1` (sessions with an even or odd number) and `--cases`.

The blocks, each with its denominator in words:

1. What was read: sessions, keys, words ended; cases by sort; left out: not from keys, unclear; digits before a first letter.
2. The proof (Task 4).
3. Known misses under today's rule, by `Kind` and `HeldBy`.
4. Per setting and per `Kind`, and in all: whole words fixed right, fixed wrong, left; rebuilt words where the engine names the meant word, another word, nothing; right words changed (a whole case that today ends as meant and under the setting does not); bars disturbed (a CONTINUATION_TAP case where the setting writes a fix); undecidable, by `Gap`; and the verdict of the global constraint ("on", "off", "near the line").
5. Time per answer: middle value and slowest.
6. With `--cases`: one line per known miss without its letters: sort, kind, length, place of the change, the tap's offset from its key's middle, how often the typed and the meant word are written in the pack, `HeldBy` today, and "right", "wrong" or "left" per setting.

- [ ] **Step 1: Write the failing tests:**

```kotlin
@Test fun everyBlockNamesItsDenominator() { assertTrue("of 2 sessions" in report); assertTrue("known misses" in report) }
@Test fun theReportHoldsNoWordOfTheRecording() = assertTrue(wordsOfTheMadeUpRecording.none { it in reportWithSheet })
@Test fun aSettingThatFixesNothingIsOff() = assertTrue("| today " in report && "off" in report)
@Test fun aHalfCountsOnlyItsSessions() = assertTrue("of 1 sessions" in ReplayReport.of(replay, settings, half = 1))
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** all cli tests → PASS; run on the real recording and read block 3: it is the list of work for Tasks 6 to 10.
- [ ] **Step 5: Commit** `feat: the replay report, per kind of mistake and per rule`.

### Task 6: A digit hit for a letter

**Files:** modify `Meant.kt`, `TapModel.kt`, `KeyGrid.kt`, `PersonalEngine.kt`, their tests, `TurkishQ.kt`; `Main.kt` gets a setting with `digits = true`.

**Interfaces (produced):**

```kotlin
enum class Change { NEIGHBOUR, DIGIT, MIX_UP, DROPPED, ADDED }
class LetterGuess(val letter: Char, val support: Double, val change: Change = Change.NEIGHBOUR)
data class FixRule(/* today's seven */, val digits: Boolean = false /* more fields in Tasks 7 to 9 */)   // a data class, so that one number can be varied with copy()
class Fix(/* today's */, val changes: Set<Change> = setOf(Change.NEIGHBOUR))
```

- With `withDigits` the digit keys join the picture as keys that can be typed and are never guessed for another key. A digit's guesses are `lettersUnder(digit)`, each with the tap's support as for any key, marked `Change.DIGIT`.
- `PersonalEngine.suggest`: when the rule has `digits`, the typed text is letters and digits with at least one of each, at least three long, and `guessStems` holds, the search of `corrected` runs on it; a digit is never kept. Without the switch a word with a digit answers as today (nothing).
- `Replay` builds its grid with digits and passes `fixReplacesEveryDigit` to `SpaceRule` when the clear fix has no digit.

- [ ] **Step 1: Write the failing tests** (`PersonalEngineTest`, a `Meant` stub that guesses `p` 0.9 and `o` 0.1 for `8`, with `FixRule.TAPS.copy(digits = true)`):

```kotlin
@Test fun aDigitTouchedTowardsALetterIsThatLetter() = assertEquals("yapacak", fix("ya8acak", digits))
@Test fun withoutTheSwitchADigitWordAnswersNothing() = assertEquals(PersonalEngine.Source.NONE, personal().suggest("ya8acak", true, isEnglish, stub).source)
@Test fun aDigitThatMakesNoWordIsLeft() { assertNull(fix("yap2", digits)); assertNull(fix("mp3", digits)); assertNull(fix("a4", digits)) }
@Test fun aDigitTouchedInTheMiddleStays() = assertNull(fix("ya8acak", digitsWithSupport(1e-4)))      // 300 × 1e-4 is under the floor
@Test fun theFixSaysItsKind() = assertEquals(setOf(Change.DIGIT), answer("ya8acak", digits).fixes[0].changes)
// TapModelTest / KeyGridTest
@Test fun aDigitsGuessesAreTheLettersUnderIt() { /* 8 over o and p: both guessed, a tap low and to the right speaks for p */ }
@Test fun aDigitIsNeverGuessedForALetter() = assertTrue(grid.reading(xs, ys, 0, "p").at(0, 'p').none { it.letter.isDigit() })
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** all engine and cli tests → PASS; the bench's proof on the real recording is unchanged.
- [ ] **Step 5: Run the report** on each half of the real recording; note the `DIGIT` rows.
- [ ] **Step 6: Commit** `feat: the engine reads a digit of the number row as the letter under it, behind a switch`.

### Task 7: A Turkish letter mix-up

**Interfaces (produced):** `FixRule.mixUpSupport: Double = 0.0` (0: not tried). `TapModel` takes `partners: Map<Char, Char>`; `reading(…, rule)` adds to a letter's guesses its partner with `rule.mixUpSupport`, marked `Change.MIX_UP`, unless the tap already supports that letter better as a neighbour. `KeyGrid.of(…, partners)` passes them on.

- [ ] **Step 1: Write the failing tests** (`TapModelTest`, `PersonalEngineTest` with a grid of `TurkishQ` and its partners):

```kotlin
@Test fun aPartnerIsGuessedWithTheRulesNumber() = assertEquals(0.1, model.reading(taps, FixRule.TAPS.copy(mixUpSupport = 0.1)).at(4, 'i').first { it.letter == 'ı' }.support)
@Test fun withoutTheSwitchNoPartner() = assertTrue(model.reading(taps).at(4, 'i').none { it.letter == 'ı' })
@Test fun aLetterMixUpIsFixed() = assertEquals("yaptı", fix("yapti", FixRule.TAPS.copy(mixUpSupport = 0.1)))   // 400 × 0.1 clears the floor
@Test fun withoutTheSwitchItIsLeft() = assertNull(fix("yapti", FixRule.TAPS))
```

- [ ] **Steps 2-4:** run → FAIL; implement; all tests PASS. **Step 5:** report with 0.05, 0.1, 0.2. **Step 6: Commit** `feat: a letter's Turkish partner as a fix, behind a switch`.

### Task 8: A letter missing or one too many

**Interfaces (produced):** `FixRule.extraSupport`, `extraNearSupport`, `missingSupport: Double = 0.0` (0: not tried), `lengthChangeFrom: Int = Int.MAX_VALUE`.

In `corrected`, from `lengthChangeFrom` typed letters on, the walk may once per word drop the typed letter (`extraNearSupport` if it repeats the letter before or after it or is among that letter's neighbour guesses, else `extraSupport`; `Change.DROPPED`) or put a letter before the place it stands at (`missingSupport`; `Change.ADDED`; the letters tried are those with which something known goes on, as `mayBegin` says). A length change counts as one wrong letter of `mostWrong`, so with one more neighbouring key from `twoWrongFrom` on. The typed letters keep their own evidence: `Meant.at` is asked with the place of the typed letter. Only when the typed letters begin nothing known (situation 1).

- [ ] **Step 1: Write the failing tests** (`PersonalEngineTest`; `len` = `FixRule.TAPS.copy(extraSupport = 0.05, extraNearSupport = 0.2, missingSupport = 0.02, lengthChangeFrom = 5)`):

```kotlin
@Test fun aDoubledLetterIsDropped() = assertEquals("yaptım", fix("yaptıım", len))
@Test fun aMissingLetterIsAdded() = assertEquals("yapacak", fix("yapcak", len))
@Test fun aLengthChangeAndAWrongNeighbour() = assertEquals("yapacak", fix("yaoacakk", len, tapsNearBorderFor(2)))
@Test fun notTwoLengthChanges() = assertNull(fix("yapcakk", len))
@Test fun notBelowTheLength() = assertNull(fix("yptı", len))
@Test fun withoutTheSwitchesAsToday() { assertNull(fix("yaptıım", FixRule.TAPS)); assertNull(fix("yapcak", FixRule.TAPS)) }
@Test fun aWordThatBeginsSomethingKnownGetsNoLengthChange() = assertNull(fix("yapacakl", len))   // on the way to "yapacaklar"
@Test fun aLongWordStaysFastWithLengthChanges() { /* 48 letters, every tap near a border, len: under 20 ms after warming up */ }
```

- [ ] **Steps 2-4:** run → FAIL; implement; all tests PASS. **Step 5:** report with `lengthChangeFrom` 4, 5, 6 and the three numbers halved and doubled. **Step 6: Commit** `feat: a letter missing or too many as a fix, behind switches`.

### Task 9: A typo that is a word, and words left alone

**Files:** modify `Meant.kt`, `PersonalEngine.kt`, `PersonalTable.kt`, tests; `Replay.kt`.

**Interfaces (produced):**

```kotlin
// FixRule
val wordSupport: Double = Double.POSITIVE_INFINITY   // the evidence the changed letter needs when the typed letters are a word; infinite: never
val wordTimes: Double = Double.POSITIVE_INFINITY     // how many times more often the fix must be written than the typed word
// PersonalEngine
fun suggest(typed, guessStems, isOtherWord, meant = null, packSentence = false, inDictionary: Boolean = false): Answer
class Answer(/* today's */, val typedIsWord: Boolean = false, val typedCount: Long = 0)
fun leaveAlone(word: String)          // a fix for this word was taken back: it is not changed again
fun isLeftAlone(word: String): Boolean
// PersonalTable: a fourth kind of line, "k<TAB>word<TAB>1"
```

- A word as typed means here: the pack counts it (`engine.wordCount(text) > 0`). It is looked at only if the rule's `wordSupport` is finite, `guessStems` holds, it is not left alone, the user did not write it twice (their own words stay), and it is not a word of another language outside a pack sentence. The fixes are the complete pack words one changed letter away (`NEIGHBOUR` or `MIX_UP`), as `withStartFixes` collects them. `clearFix`: the first needs `support ≥ wordSupport`, `count ≥ wordTimes × typedCount`, and the margin over the second, and it must not be a `MIX_UP`: a partner word is in `fixes` when it is written `wordTimes` as often, to be offered on the bar, and is never the clear fix. The report counts such a case as "offered" when the meant word is among the fixes, in a column of its own.
- A word that only HeliBoard's dictionaries have (`inDictionary` and not in the pack) stays as today: no fix.
- `forget(word)` also ends `leaveAlone`.
- `Replay`: for a setting whose rule has situation 3 the taps are handed over also when `facts.inPackDicts`, with `inDictionary = true`, and the fix goes to `SpaceRule` as `FixFor.A_WORD`.

- [ ] **Step 1: Write the failing tests** (`PersonalEngineTest`, a pack of its own built like `StemPack` with `geldim` 2000, `geldin` 100, `acı` 500, `açı` 20; `word` = `FixRule.TAPS.copy(wordSupport = 0.5, wordTimes = 5.0, mixUpSupport = 0.1)`):

```kotlin
@Test fun aWordTappedAtTheBorderOfAMuchCommonerWordIsFixed() = assertEquals("geldim", fix("geldin", word, lastTapNearBorderTowards('m')))
@Test fun aWordTappedInTheMiddleStays() = assertNull(fix("geldin", word, centreTaps))
@Test fun theCommonerWordIsNeverChangedIntoTheRarer() = assertNull(fix("geldim", word, lastTapNearBorderTowards('n')))
@Test fun withTodaysRuleAWordIsStillNotChanged() = assertNull(fix("geldin", FixRule.TAPS, lastTapNearBorderTowards('m')))
@Test fun aMixUpThatIsAWordIsOfferedAndNeverWritten() {   // "açı" and "acı" are both words: 500 against 20
    val answer = answer("açı", word, centreTaps)
    assertEquals(listOf("acı"), answer.fixes.map { it.text }); assertNull(answer.clearFix())
    assertTrue(answer("acı", word, centreTaps).fixes.isEmpty())   // the commoner word is offered nothing
}
@Test fun theUsersOwnWordStays() { engine.type("geldin", "geldin"); assertNull(fix("geldin", word, lastTapNearBorderTowards('m'))) }
@Test fun aWordOfAnotherLanguageStaysOutsideAPackSentence() { /* isOtherWord("geldin") true: null; with packSentence: "geldim" */ }
@Test fun aWordLeftAloneStays() { engine.leaveAlone("geldin"); assertNull(…); engine.forget("geldin"); assertEquals("geldim", …) }
@Test fun leftAloneSurvivesWritingAndReading() { /* write, PersonalTable.read, isLeftAlone */ }
@Test fun aDictionaryWordThePackLacksStays() = assertNull(fix("kerem", word, tapsNearBorders, inDictionary = true))
```

Situation 3 changes one letter. Two partner letters in a word that is a word as typed (`ilik` for `ılık`) are left.

- [ ] **Steps 2-4:** run → FAIL; implement; all tests PASS, and the proof on the real recording is unchanged.
- [ ] **Step 5:** report with `wordSupport` 0.3, 0.5, 0.8 and `wordTimes` 3, 5, 10, 20, on each half.
- [ ] **Step 6: Commit** `feat: a typo that is a word as a fix, behind switches; a word left alone after an undo`.

### Task 10: Measure, set the numbers, write the notes

**Files:** modify `Main.kt` (the final settings), `Meant.kt` (a named rule `FixRule.MISSED` with the chosen numbers; `TAPS` untouched), `docs/wp8-notes.md`.

- [ ] **Step 1: The picture.** Compare spread 0.25 without shift against the recording's scatter and drift (spread 0.29, 0.04 key gaps right, 0.03 row gaps up) under today's rule: known misses fixed, right words changed. Keep the better; the notes give both.
- [ ] **Step 2: The conditions that held known misses back.** For each `HeldBy` with at least three known misses in block 3 of the report (candidates: `BAR_LANGUAGE`, `READ_AS_OTHER_LANGUAGE`, `FLOOR`), add one switch to `FixRule` that loosens only that condition, with an engine test for the switch on and off, and report it like a kind. A condition with fewer misses stays as it is and the notes say how many.
- [ ] **Step 3: The numbers of each kind.** Set each on sessions of one half, report on the other, then the other way round; take the numbers that hold on both. Apply the global constraint's line to each kind and each switch of Step 2.
- [ ] **Step 4: `FixRule.MISSED`** = `TAPS` with every kind that came out "on", and the picture of Step 1 as `KeyGrid.MEASURED_SPREAD`, `MEASURED_SHIFT_ACROSS`, `MEASURED_SHIFT_UP` (`TapModel.SPREAD` untouched). Run `./taps.sh` with it beside `TAPS` (about 13 minutes): "fixed wrong" and "correct words the pack lacks changed" go into the notes next to today's.
- [ ] **Step 5: Write `docs/wp8-notes.md`,** numbers only: what the bench reads and how it labels; the proof's two shares and the causes of disagreement; block 3; one table for the stop (per kind: whole words fixed right / wrong / left, rebuilt words, right words changed, bars disturbed, undecidable by gap, "on"/"off"/"near the line", on each half and in all); the `taps.sh` rows; the time per answer; what is left for the keyboard half (the app still uses `TAPS`; `Suggest.kt` passes no digits and never `A_WORD`; the taps are not yet handed over for a dictionary word; `leaveAlone` is not yet called on an undo; the recording APK's new fields).
- [ ] **Step 6: Run everything once more:** `./gradlew :engine:test :cli:test`, the app's `SuggestTest`, `InputLogicTest`, `io.github.kadirhas.eklemeli.*` classes one at a time → PASS with HeliBoard's one known failure; `git status` shows no file of a recording; read the made-up recording, the notes and the branch's commit messages once more: every example word in them is one of this plan's made-up words.
- [ ] **Step 7: Commit** `docs: results of the replay bench and the numbers of the new kinds`, then stop: the owner gets the table and decides how a fix for a typo that is a word is shown.
