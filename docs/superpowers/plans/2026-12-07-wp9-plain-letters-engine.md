# Work package 9, first half: Turkish letters from plain typing in the engine, and its measurement — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The engine reads plain-typed letters as the Turkish letters a keyboard lacks (`ogr` offers `öğrendim`, `yapacaklarindan` is written `yapacaklarından`), and a terminal command says on the held-back text how often that comes out right, wrong or is left; the app behaves as before.

**Architecture:** The pack names which letters a plain keyboard lacks for which key; the key grid hands the engine those the keyboard at hand really lacks, through `Meant`. `PersonalEngine` gains *readings*: the typed letters with any number of such letters restored, pruned letter by letter against what it knows. Readings feed the bar for every word and decide the space by how often each is written; the existing typo search may restore letters beside its other changes. Everything is behind `FixRule.restoreMargin`, which no rule the app uses sets, and the app hands over no plain letters, so the app's answers do not change in this half.

**Tech stack:** Kotlin (modules `engine`, `cli`, `model-builder` under `suffix-engine/`), Gradle, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.14. Background: 7.10, 7.11, 7.13, `docs/wp7-notes.md`, `docs/wp8-notes.md`.

## Global constraints

- **The app behaves as before in this half:** no version change, no changelog entry, nothing released, `app/src/main/assets/suffixchain/tr.pack` is not rebuilt. `FixRule.KEYBOARD`, `FixRule.TAPS`, `FixRule.MISSED` and `FixRule.ONE_LETTER` keep `restoreMargin` infinite.
- **Nothing changes without restores.** With a `Meant` whose `restoresOf` answers "" for every letter, every answer of the engine is exactly what it is today: every existing test of the engine, the cli and the app passes unchanged, apart from a changed call where a signature grows.
- **Two reports must not change.** `suffix-engine/taps.sh` and `suffix-engine/replay.sh` on the owner's recording print at the end of this half what they print on `main`. Their output before the first change is kept outside the project folder (Task 1, step 1). The path of the recording is given on the command line and written nowhere in the repository.
- **No word of a real recording in the repository:** not in tests, notes, commit messages, this plan, or a file inside the project folder. Everything here uses made-up words.
- **The engine module stays free of Android code, keyboard layouts and Turkish:** JVM 11 bytecode, JDK 11 API, no dependency besides the Kotlin standard library. The pairs `c ç`, `g ğ`, `i ı`, `o ö`, `s ş`, `u ü` appear only in the model builder's Turkish segmenter, in the terminal tool's layouts and in tests.
- **A pair goes one way:** the plain letter may stand for the letter the keyboard lacks, never the other way round.
- **Margins:** a restored word is written if it is written at least 3 times as often as the next reading; the measurement shows 3, 5 and 10.
- Build and test the engine and cli from `suffix-engine/` after `. ./env.sh`. App tests: from the repository root with `ANDROID_HOME` set, `./gradlew :app:testDebugUnitTest --tests '<class>'`, one class at a time. Scripts under `suffix-engine/` are ignored by the root `.gitignore`: add them with `git add -f`. Files under `suffix-engine/data/` are not committed.
- Work on the branch `wp9-plain-letters`; nothing is pushed. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- A pack built for 0.8.0 (format 3, no plain letters) still opens, answers as before and restores nothing: test `aPackOfTheOlderFormatOpensWithoutPlainLetters` (Task 1).
- A keyboard that has a key for some of the letters only (`ö` but not `ğ`), and a letter typed by long press on a plain keyboard (`ögrendim`): only what the keyboard lacks is restored, the typed `ö` stays: tests `onlyTheLettersWithoutAKeyAreHandedOver` (Task 2) and `aLetterTypedByLongPressStays` (Task 3).
- Capitals in the typed word (`İsik`, `Isik`, `ISIK`) are read by the pack's rules and restore to `ışık`; nothing throws: test `capitalsAreReadByThePacksRules` (Task 3).
- A word of 40 letters that are all restorable answers within 20 ms on the PC, warmed up: test `aLongWordOfRestorableLettersStaysFast` (Task 3).
- A typed word with a digit or an apostrophe beside restorable letters (`gun2`, `ogrendim'`) gets the answer it gets today and nothing throws: test `aDigitOrAQuoteBesideRestorableLetters` (Task 4).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PlainLetters.kt` (new) | The pairs as text, and which of them a set of keys lacks |
| `.../engine/PackIO.kt`, `LanguagePack.kt`, `PackCompiler.kt`, `CompiledPack.kt`, `SuffixEngine.kt` (modify) | The pack carries its pairs; format 4, format 3 still read |
| `suffix-engine/model-builder/.../Segmenter.kt`, `ZemberekSegmenter.kt`, `Main.kt` (modify) | The Turkish pairs reach the pack |
| `.../engine/Meant.kt`, `TapModel.kt`, `KeyGrid.kt` (modify) | `Change.RESTORED`, `FixRule.restoreMargin`, `Meant.restoresOf` |
| `.../engine/PersonalEngine.kt` (modify) | Readings: the bar, the space, the typo search with restores, `keepsAsTyped` |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Layout.kt` (new) | A keyboard of the terminal tool; the US layout |
| `.../cli/TurkishQ.kt`, `Finger.kt`, `Demo.kt`, `TapEval.kt`, `Eval.kt`, `Main.kt` (modify) | Typing on either layout |
| `.../cli/PlainEval.kt` (new), `suffix-engine/plain.sh` (new) | The measurement of 7.14 |
| `docs/wp9-notes.md` (new) | Results, in numbers, and what the owner decides at the stop |

---

### Task 1: The pack carries its plain letters

**Files:** create `PlainLetters.kt`, `engine/src/test/kotlin/suffixchain/engine/PlainLettersTest.kt`; modify `PackIO.kt`, `LanguagePack.kt`, `PackCompiler.kt`, `CompiledPack.kt`, `SuffixEngine.kt`, `Segmenter.kt`, `ZemberekSegmenter.kt`, model-builder `Main.kt`; tests in `PackIOTest.kt`, `CompiledPackTest.kt`, `ZemberekSegmenterTest.kt`.

**Interfaces (produced):**

```kotlin
// PlainLetters.kt
object PlainLetters {
    /** "c:ç g:ğ i:ı" for {c=ç, g=ğ, i=ı}; keys in order; "" for an empty map. */
    fun encode(pairs: Map<Char, String>): String
    /** Reads what [encode] wrote. Fails with IllegalArgumentException on anything else. */
    fun decode(text: String): Map<Char, String>
    /** [pairs] without every letter that is in [keys]; a plain letter with nothing left is dropped. */
    fun lacking(pairs: Map<Char, String>, keys: Set<Char>): Map<Char, String>
}
// PackIO.kt: optional line "#plain-letters <encode()>" after the stem-rule line
data class PackText(val language: String, val entries: List<PackEntry>, val stemRule: StemRule?, val plainLetters: Map<Char, String> = emptyMap())
fun PackWriter.write(language: String, entries: Sequence<PackEntry>, out: OutputStream, stemRule: StemRule? = null, plainLetters: Map<Char, String> = emptyMap())
// LanguagePack.kt
fun LanguagePack.Companion.of(language: String, entries: List<PackEntry>, stemRule: StemRule? = null, plainLetters: Map<Char, String> = emptyMap()): LanguagePack
val LanguagePack.plainLetters: Map<Char, String>
// CompiledPack.kt: FORMAT_VERSION = 4, also opens 3
val CompiledPack.plainLetters: Map<Char, String>
// SuffixEngine.kt
val SuffixEngine.plainLetters: Map<Char, String>
// Segmenter.kt
val Segmenter.plainLetters: Map<Char, String> get() = emptyMap()
```

Format 4 is format 3 with one more header field and one more section: the header grows from 56 to 60 bytes, the int at offset 56 is the length of the encoded pairs in chars, and their chars follow the stem rule's as a padded section. `PackCompiler.write` gets an internal parameter `formatVersion: Int = CompiledPack.FORMAT_VERSION` that writes the layout of 3 when asked (no field, no section), for the test of the older format only.

- [ ] **Step 1: Keep today's reports.** Before any change, on this branch: run `./taps.sh` (about 13 minutes) and copy `data/taps-report.txt` to a folder outside the project; run `./replay.sh <the owner's recording>` and keep its output in the same folder; run `./eval.sh > <that folder>/eval-before.txt`. These are the "before" of Task 8.

- [ ] **Step 2: Write the failing tests.**

```kotlin
// PlainLettersTest.kt
private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

@Test fun pairsSurviveTheirText() {
    assertEquals("c:ç g:ğ i:ı o:ö s:ş u:ü", PlainLetters.encode(turkish))
    assertEquals(turkish, PlainLetters.decode(PlainLetters.encode(turkish)))
    assertEquals(emptyMap(), PlainLetters.decode(""))
    assertEquals(mapOf('a' to "åä"), PlainLetters.decode("a:åä"))
    assertFailsWith<IllegalArgumentException> { PlainLetters.decode("c") }
    assertFailsWith<IllegalArgumentException> { PlainLetters.decode("cç:x") }
}

@Test fun whatAKeyboardLacks() {
    assertEquals(turkish, PlainLetters.lacking(turkish, "qwertyuiopasdfghjklzxcvbnm".toSet()))
    assertEquals(emptyMap(), PlainLetters.lacking(turkish, "qwertyuıopğüasdfghjklşizxcvbnmöç".toSet()))
    assertEquals(mapOf('g' to "ğ"), PlainLetters.lacking(mapOf('g' to "ğ", 'o' to "ö"), "goö".toSet()))
    assertEquals(mapOf('a' to "ä"), PlainLetters.lacking(mapOf('a' to "åä"), "aå".toSet()))
}

// PackIOTest.kt
@Test fun thePlainLettersLineSurvives()   // write with turkish, read back: plainLetters == turkish; without: empty map and no such line

// CompiledPackTest.kt
@Test fun plainLettersSurviveCompiling()  // LanguagePack.of("tr", TinyPack.entries, null, turkish) compiled and opened: plainLetters == turkish
@Test fun aPackOfTheOlderFormatOpensWithoutPlainLetters() {
    // compiled with formatVersion = 3: opens, plainLetters is empty, and SuffixEngine.suggest("yap")
    // equals the answer of the same pack compiled as format 4
}
@Test fun anUnknownFormatIsRefused()       // version 5 in the header: IllegalArgumentException naming versions 3 and 4

// ZemberekSegmenterTest.kt
@Test fun theTurkishSegmenterNamesItsPlainLetters() { assertEquals(turkish, ZemberekSegmenter().plainLetters) }
```

- [ ] **Step 3: Run them to see them fail.** `./gradlew :engine:test --tests '*PlainLettersTest' --tests '*PackIOTest' --tests '*CompiledPackTest' :model-builder:test --tests '*ZemberekSegmenterTest'`. Expected: compilation fails on `PlainLetters`.

- [ ] **Step 4: Implement** the interfaces above. `ZemberekSegmenter.plainLetters` is the map `turkish` of the test. The model builder's `Main` passes `segmenter.plainLetters` to `PackWriter.write` and to `LanguagePack.of`.

- [ ] **Step 5: Run the tests, then the whole engine and model-builder suites.** `./gradlew :engine:test :model-builder:test`. Expected: all pass.

- [ ] **Step 6: Rebuild the terminal's pack and check that suggestions did not change.** `./build-pack.sh && ./eval.sh > /tmp/eval-after.txt` (any folder outside the project) and `diff` with `eval-before.txt` of step 1. Expected: no difference except lines that hold a time.

- [ ] **Step 7: Commit.** `feat: the pack names the letters a plain keyboard lacks`

---

### Task 2: What the keyboard lacks reaches the engine

**Files:** modify `Meant.kt`, `TapModel.kt`, `KeyGrid.kt`; tests in `TapModelTest.kt`, `KeyGridTest.kt`.

**Interfaces.**

- Consumes: `PlainLetters.lacking` (Task 1).
- Produces:

```kotlin
// Meant.kt
enum class Change { NEIGHBOUR, DIGIT, MIX_UP, DROPPED, ADDED,
    /** A letter the keyboard has no key for was meant by its plain letter: not a mistake. */
    RESTORED }                       // appended last: the bits of the others stay

data class FixRule(/* ... as today ... */,
    /** A word with letters restored is written if it is written at least this many times as
     *  often as the next reading; infinite if letters are never restored. */
    val restoreMargin: Double = Double.POSITIVE_INFINITY) {
    val restores: Boolean get() = restoreMargin != Double.POSITIVE_INFINITY
    companion object { /** [KEYBOARD] with restoring: the rule a keyboard without the letters uses. */
        val PLAIN = KEYBOARD.copy(restoreMargin = 3.0) }
}

interface Meant { /* at, rule, keptLetters as today */
    /** The letters [typed] may stand for because the keyboard has no key for them ("ö" for
     *  "o"); "" if none, and always "" under a rule that does not restore. */
    fun restoresOf(typed: Char): String = ""
}

// TapModel.kt
class TapModel(keys, reach, digits, partners, restores: Map<Char, String> = emptyMap())
fun TapModel.Companion.fromKeyCentres(centres, spreadAcross, spreadDown, digits, partners, restores: Map<Char, String> = emptyMap()): TapModel

// KeyGrid.kt
fun KeyGrid.Companion.of(keys, locale, spread, shiftAcross, shiftUp, withDigits, partners, plainLetters: Map<Char, String> = emptyMap()): KeyGrid
```

`KeyGrid.of` hands `PlainLetters.lacking(plainLetters, <the small letters that have a key>)` to its `TapModel`. `TapModel.reading(taps, rule, keptLetters)` answers `restoresOf` from its `restores` when `rule.restores`, else "". `Meant.at` is untouched: it never returns a `RESTORED` guess.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// TapModelTest.kt
@Test fun restoresAreOnlyNamedUnderARuleThatRestores() {
    val model = TapModel.fromKeyCentres(mapOf('o' to (8.5 to 0.0), 'p' to (9.5 to 0.0)), restores = mapOf('o' to "ö"))
    assertEquals("ö", model.reading(emptyList(), FixRule.PLAIN).restoresOf('o'))
    assertEquals("", model.reading(emptyList(), FixRule.PLAIN).restoresOf('p'))
    assertEquals("", model.reading(emptyList(), FixRule.KEYBOARD).restoresOf('o'))
    // the taps' own guesses do not change
    assertEquals(model.reading(emptyList(), FixRule.KEYBOARD).at(0, 'o').map { it.letter }, model.reading(emptyList(), FixRule.PLAIN).at(0, 'o').map { it.letter })
}

// KeyGridTest.kt (keys as DrawnKey lists, locale tr)
@Test fun onlyTheLettersWithoutAKeyAreHandedOver() {
    // a US grid (q…p / a…l / z…m): restoresOf('o') == "ö", ('i') == "ı", ('a') == ""
    // the Turkish Q grid of the existing tests: restoresOf is "" for all six plain letters
    // a US grid with one more key "ö": restoresOf('o') == "", restoresOf('g') == "ğ"
    // a US grid with rule FixRule.KEYBOARD: "" for all
}
@Test fun aCapitalKeyCountsAsItsSmallLetter()  // a grid drawn with capital key codes in locale tr still lacks "ı" and has "i"
```

- [ ] **Step 2: Run to see them fail.** `./gradlew :engine:test --tests '*TapModelTest' --tests '*KeyGridTest'`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the whole engine suite.** Expected: all pass, the old tests unchanged.
- [ ] **Step 5: Commit.** `feat: the key grid tells the engine which letters the keyboard lacks`

---

### Task 3: Readings: the bar and the space, for plain letters without typos

**Files:** modify `PersonalEngine.kt`; tests in a new `engine/src/test/kotlin/suffixchain/engine/PlainTypingTest.kt` (the existing test file is 1,500 lines).

**Interfaces.**

- Consumes: `Meant.restoresOf`, `FixRule.restoreMargin`, `Change.RESTORED` (Task 2).
- Produces:

```kotlin
enum class Source { /* ... */
    /** The typed letters begin nothing of the pack as they are, but with letters the keyboard
     *  lacks restored they do; the suggestions are for the restored letters. */
    RESTORED }

class Answer(/* ... as today ... */,
    /** true if [fixes] are the complete words the typed letters become when only letters the
     *  keyboard lacks are restored, most written first; [typedCount] is then how often the
     *  pack has the typed letters themselves (0 if it does not) */
    val restored: Boolean = false,
    /** with [restored]: the space must not write a reading, they are only offered */
    val offerOnly: Boolean = false)
```

**The algorithm** (called under the lock, at the top of `suggest` after `plain` is computed, and only when `meant.rule.restores`, the text has no digit, and some letter at an index from `meant.keptLetters` on has a non-empty `meant.restoresOf`). It is not bound by `FixRule.shortest`: the bar reads from the first letter, and a word of two letters is restored (`on`, `uc`):

1. *Left alone.* If `table.isLeftAlone(text)`: go on as if no letter could be restored (today's flow, with a `Meant` that restores nothing).
2. *Readings.* Walk the letters in order, as `corrected` does: at each index from `keptLetters` on, go on with the typed letter and with each letter of `restoresOf(typed)`; give a start up when `mayBegin` is false. A full-length version with at least one restored letter is a reading if `plain(version, false, isOtherWord)` has a source other than `NONE` or `wordWeightOf(version) > 0`.
3. *No reading:* today's flow goes on unchanged (Task 4 adds restores to its typo search).
4. *With readings,* the answer is:
   - `fixes`: one `Fix(text, count = wordWeightOf(version), support = 1.0, held = engine.wordCount(version) > 0, changed = 0, changes = setOf(Change.RESTORED))` for each reading that is a complete word, most written first, then by text.
   - `typedCount = engine.wordCount(text)`: the pack's count only. What the user's table holds for the plain letters (uses, a taught stem) does not count here.
   - `suggestions`: the user's own candidates first, as `plain` puts them; then the suggestions of `plain(text)` and of every reading, and every reading that is a complete word as a suggestion with its weight, sorted by score, highest first; without the typed letters themselves, distinct, at most `slots`. One of the user's own words is left out if it is the typed letters or begins with them, has itself a reading that would be written (below), and is not left alone.
   - `source`: `PACK` if `plain`'s source is `PACK`, else `RESTORED`.
   - `offerOnly = !packSentence && isOtherWord(text)`.
   - `restored = true`, `rule = meant.rule`.
5. *`clearFix` with `restored`:* null if `offerOnly` or there is no fix; else with `next = max(count of the second fix or 0, typedCount)`: the first fix if `first.count >= rule.restoreMargin * next`, else null. (So the typed word wins whenever it is at least as common, and one reading with nothing beside it is written.)
6. `inDictionary` does not stop any of this: step 4 comes before today's `if (inDictionary && typedCount == 0L) return plain`.

- [ ] **Step 1: Write the failing tests** in `PlainTypingTest.kt`. Helpers: `packOf(vararg words: Pair<String, Long>)` and `meant(rule, vararg at)` as in `PersonalEngineTest`; `us(rule: FixRule = FixRule.PLAIN, keptLetters: Int = 0)`, a `Meant` whose `at` is empty and whose `restoresOf` is the six Turkish pairs under a rule that restores; `isEnglish` over `setOf("cop", "gun", "sure")`; `stemPackWith(vararg words: Pair<String, Long>)`, a `PersonalEngine` over `StemPack.entries` plus those words as `PackEntry(word, emptyList(), word, count)` with `StemPack.rule`. In `StemPack` a stem that ends in a voiceless consonant and has `o` or `u` takes the chain `u`, so `copu` reads as the English `cop` with a suffix; restored it is `çöpü`.

```kotlin
@Test fun plainLettersBeginTheRestoredWord() {
    val engine = packOf("öğrendim" to 900, "öğrenci" to 700, "öğretmen" to 500)
    val answer = engine.ask("ogr", us())
    assertEquals(PersonalEngine.Source.RESTORED, answer.source)
    assertEquals(listOf("öğrendim", "öğrenci", "öğretmen"), answer.suggestions.map { it.text })
    assertNull(answer.clearFix())                      // "öğr" is no word
}

@Test fun theSpaceWritesTheRestoredWord() {
    val engine = packOf("yapacaklarından" to 170, "yapacak" to 9000)
    val answer = engine.ask("yapacaklarindan", us())
    assertTrue(answer.restored)
    assertEquals("yapacaklarından", answer.clearFix()?.text)
    assertEquals(setOf(Change.RESTORED), answer.fixes[0].changes)
    assertEquals(0, answer.fixes[0].changed)
}

@Test fun ofTwoReadingsTheFarMoreCommonIsWritten() {
    val engine = packOf("isi" to 10, "işi" to 900, "ısı" to 20, "oldu" to 370, "öldü" to 60, "on" to 50, "ön" to 100)
    assertEquals("işi", engine.ask("isi", us()).clearFix()?.text)
    val oldu = engine.ask("oldu", us())
    assertNull(oldu.clearFix()); assertEquals("öldü", oldu.fixes[0].text); assertEquals(PersonalEngine.Source.PACK, oldu.source)
    assertNull(engine.ask("on", us()).clearFix())                       // 100 is not 3 times 50
    assertEquals("ön", engine.ask("on", us(FixRule.PLAIN.copy(restoreMargin = 2.0))).clearFix()?.text)
    assertNull(packOf("işi" to 900, "ısı" to 400).ask("isi", us()).clearFix())
}

@Test fun theBarHoldsTheContinuationsOfAllReadings() {
    val engine = packOf("oldu" to 370, "olur" to 200, "öldü" to 60, "ölüm" to 300)
    assertEquals(listOf("oldu", "ölüm", "olur", "öldü"), engine.ask("ol", us()).suggestions.map { it.text })
}

@Test fun aWordOfAnotherLanguageIsRestoredOnlyInASentenceOfThePack() {
    val engine = packOf("gün" to 5000)
    val start = engine.suggest("gun", true, isEnglish, us(), packSentence = false)
    assertTrue(start.offerOnly); assertNull(start.clearFix()); assertEquals("gün", start.fixes[0].text)
    assertEquals("gün", engine.suggest("gun", true, isEnglish, us(), packSentence = true).clearFix()?.text)
}

@Test fun aReadingBySpellingAloneYields() {            // "cop" is English and could carry "-u"
    val engine = stemPackWith("çöpü" to 4000)
    assertEquals(PersonalEngine.Source.GUESSED_PART, engine.suggest("copu", true, isEnglish).source)   // as today
    assertEquals("çöpü", engine.suggest("copu", true, isEnglish, us(), packSentence = true).clearFix()?.text)
}

@Test fun whatWasLearnedFromPlainTypingDoesNotHoldARestoreBack() {
    val engine = stemPackWith("çöpü" to 4000)
    repeat(3) { engine.learn("copu", true, isEnglish) }                  // an own word, and "cop" a taught stem
    assertEquals("çöpü", engine.suggest("copu", true, isEnglish, us(), packSentence = true).clearFix()?.text)
    assertFalse("copu" in engine.suggest("cop", true, isEnglish, us()).suggestions.map { it.text })
    assertTrue("copu" in engine.suggest("cop", true, isEnglish).suggestions.map { it.text })    // without restores as before
}

@Test fun aRestoreTakenBackIsLeftAlone() {
    val engine = packOf("işi" to 900, "isi" to 10)
    engine.leaveAlone("isi")
    val answer = engine.ask("isi", us())
    assertFalse(answer.restored); assertTrue(answer.fixes.isEmpty())
}

@Test fun aWordOfTheKeyboardsOwnListIsRestoredToo() {
    assertEquals("şimdi", packOf("şimdi" to 480000).suggest("simdi", true, isEnglish, us(), inDictionary = true).clearFix()?.text)
}

@Test fun lettersOfATappedFormAreNotRestored() {
    val engine = packOf("olduğu" to 800, "öldüğü" to 900, "öğrendiğimiz" to 50)
    assertEquals("olduğu", engine.ask("oldugu", us(keptLetters = 4)).clearFix()?.text)
    assertEquals("öğrendiğimiz", engine.ask("öğrendigimiz", us(keptLetters = 7)).clearFix()?.text)
}

@Test fun aLetterTypedByLongPressStays() {
    assertEquals("öğrendim", packOf("öğrendim" to 900, "ogrendim" to 1).ask("ögrendim", us()).clearFix()?.text)
}

@Test fun capitalsAreReadByThePacksRules() {
    val engine = packOf("ışık" to 60)
    for (typed in listOf("İsik", "Isik", "ISIK", "isik")) assertEquals("ışık", engine.ask(typed, us()).clearFix()?.text, typed)
}

@Test fun withNothingToRestoreEveryAnswerIsTodays() {
    // for each of: "yap", "yapacak", "gönder", "zzz", "yaoacak", "branchi", "kin": the answer under
    // meant(FixRule.PLAIN) with restoresOf "" equals the answer under meant(FixRule.KEYBOARD) with the
    // same taps: same source, suggestions, fixes (text, count, support, changes) and clearFix
}

@Test fun aLongWordOfRestorableLettersStaysFast() {
    // "ogusucigo" repeated to 40 letters over StemPack plus 200 made-up words that begin with o/ö/u/ü:
    // 50 warm-up calls, then the median of 50 calls is under 20 ms
}
```

- [ ] **Step 2: Run to see them fail.** `./gradlew :engine:test --tests '*PlainTypingTest'`.
- [ ] **Step 3: Implement** the algorithm above in `PersonalEngine.kt`: the walk as a private function `readings(text: String, meant: Meant, isOtherWord: (String) -> Boolean): List<Version>` beside `corrected`, the answer as `withReadings(plain, text, readings, …)`, and the `restored` branch at the top of `Answer.clearFix`.
- [ ] **Step 4: Run the whole engine suite.** Expected: all pass, `PersonalEngineTest` unchanged.
- [ ] **Step 5: Commit.** `feat: plain letters are read as the letters the keyboard lacks, on the bar and at the space`

---

### Task 4: Plain letters with a wrong key, and what protects a word from correction

**Files:** modify `PersonalEngine.kt`; tests in `PlainTypingTest.kt`.

**Interfaces (produced):**

```kotlin
/** As today; with [meant], a word that [suggest] would restore is not kept: neither one the user
 *  wrote before nor one read as a word of another language with a suffix chain. A word whose
 *  restore was taken back is always kept. */
fun keepsAsTyped(word: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant? = null, packSentence: Boolean = false): Boolean
```

**Behaviour.**

- In `corrected`, when `meant.rule.restores`: at each index from `keptLetters` on, a letter of `meant.restoresOf(typed)` may stand for the typed letter at no cost: `wrong` is not raised, the support is not lowered, the kind `RESTORED` is noted, and it is tried also when `wrong == mostWrong`. A version with no change but restores is not added here (it is a reading of Task 3, and there was none). `Fix.changed` counts the changes that are not restores.
- A fix with any change beside restores is judged as today: `Answer.restored` is false, the source is `CORRECTED`, and `clearFix` uses the floor, the margin and the support of today.
- `keepsAsTyped` with `meant`: false if `suggest(word, guessStems, isOtherWord, meant, packSentence)` is `restored` and its `clearFix()` is not null; true if the word is left alone; else as today.

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun plainLettersAndAWrongKeyAreReadTogether() {
    val engine = packOf("öğrendim" to 13000)
    val typed = object : Meant {                         // "w" touched near "e"; the US pairs
        override fun at(index: Int, typed: Char) = if (index == 3) listOf(LetterGuess('e', 0.5)) else emptyList()
        override val rule = FixRule.PLAIN
        override fun restoresOf(typed: Char) = us().restoresOf(typed)
    }
    val answer = engine.ask("ogrwndim", typed)
    assertEquals(PersonalEngine.Source.CORRECTED, answer.source); assertFalse(answer.restored)
    assertEquals("öğrendim", answer.clearFix()?.text)
    assertEquals(setOf(Change.RESTORED, Change.NEIGHBOUR), answer.fixes[0].changes)
    assertEquals(1, answer.fixes[0].changed); assertEquals(0.5, answer.fixes[0].support, 1e-9)
}

@Test fun restoredLettersDoNotUseUpTheWrongLettersAWordMayHave() {
    // FixRule.PLAIN.copy(twoWrongFrom = Int.MAX_VALUE): "gorusuruz" with one wrong key ("gorusutuz",
    // the "t" touched near "r" with 0.5) still becomes "görüşürüz": four restored letters and one wrong
}

@Test fun withoutSupportFromTheTapAWrongKeyIsNotFixedBesideRestores() {
    // the same word, the tap of the wrong letter speaking 1e-6 for the meant key, the word written 10 times: clearFix is null (the floor of 0.5)
}

@Test fun aWordThatWouldBeRestoredIsNotKeptAsTyped() {
    val engine = stemPackWith("çöpü" to 4000)                                      // as in Task 3
    assertTrue(engine.keepsAsTyped("copu", true, isEnglish))                       // as today
    assertFalse(engine.keepsAsTyped("copu", true, isEnglish, us(), packSentence = true))
    repeat(2) { engine.learn("copu", true, isEnglish) }
    assertFalse(engine.keepsAsTyped("copu", true, isEnglish, us(), packSentence = true))
    engine.leaveAlone("copu")
    assertTrue(engine.keepsAsTyped("copu", true, isEnglish, us(), packSentence = true))
    assertTrue(engine.keepsAsTyped("branchten", true, isEnglish, us()))            // nothing to restore: as today
}

@Test fun aDigitOrAQuoteBesideRestorableLetters() {
    val engine = packOf("gün" to 5000, "öğrendim" to 900)
    for (typed in listOf("gun2", "ogrendim'", "2gun", "o", ""))
        assertEquals(engine.ask(typed, meant(FixRule.KEYBOARD)).clearFix()?.text, engine.ask(typed, us()).clearFix()?.text, typed)
}
```

- [ ] **Step 2: Run to see them fail.** `./gradlew :engine:test --tests '*PlainTypingTest'`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the engine suite and the app's engine-facing tests.** `./gradlew :engine:test`; from the root `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.SuffixChainTest'`, then `...SuffixBarTest`, then `...KeyboardLettersTest`. Expected: all pass unchanged.
- [ ] **Step 5: Commit.** `feat: restored letters beside a wrong key, and a word that will be restored is not kept as typed`

---

### Task 5: The terminal tool types on a US layout

**Files:** create `cli/src/main/kotlin/suffixchain/cli/Layout.kt`, `cli/src/test/kotlin/suffixchain/cli/LayoutTest.kt`; modify `TurkishQ.kt`, `Finger.kt`, `Demo.kt`, `Main.kt`; tests in `FingerTest.kt`, `DemoTest.kt`. `TurkishQTest`, `TapEvalTest` and `TypoEvalTest` pass unchanged.

**Interfaces (produced):**

```kotlin
/** A keyboard of the terminal tools: key middles, x in key widths and y in rows from the top. */
class Layout(val name: String, val centres: Map<Char, Pair<Double, Double>>, val digits: Map<Char, Pair<Double, Double>>, val rowInKeyWidths: Double) {
    /** The key a finger presses for [letter]: its own, else the key of its plain letter in [plainLetters]; null if neither. */
    fun keyFor(letter: Char, plainLetters: Map<Char, String>): Char?
    /** [word] as it comes out when every letter is typed on its key; null if a letter has none. */
    fun typed(word: String, plainLetters: Map<Char, String>): String?
    /** The picture of the keys; the letters of [plainLetters] this layout has no key for can be restored. */
    fun tapModel(spreadAcross: Double = TapModel.SPREAD, plainLetters: Map<Char, String> = emptyMap(), partners: Map<Char, Char> = emptyMap()): TapModel
    companion object {
        val TURKISH_Q: Layout   // the numbers of TurkishQ, which now reads them from here
        val US: Layout          // 1080 pixels wide, keys 108 wide: "qwertyuiop" at x = 0.5 + n, y = 0; "asdfghjkl" at 1.0 + n, y = 1;
                                // "zxcvbnm" at 2.0 + n, y = 2; digits "1234567890" at 0.5 + n, y = -1; rows 165.0 / 108 key widths apart
    }
}
// Finger.kt
class Finger(spreadAcross, shift, seed, val layout: Layout = Layout.TURKISH_Q, val plainLetters: Map<Char, String> = emptyMap())
// Typed.wrong counts the letters whose tap fell on another key than layout.keyFor(letter, plainLetters)
// Demo.kt
fun Demo.printBars(engine: SuffixEngine, words: List<String>, layout: Layout = Layout.TURKISH_Q)
```

`demo <pack> --us word ...` types on `Layout.US` with the pack's plain letters and `FixRule.PLAIN`; `suffix-engine/demo.sh --us ogr` passes the flag through (it already forwards its arguments). The `o/p` and `o!` notations work on either layout. The bar line says, as today for a fix, what the space writes; for a word with an offer it says `the space leaves it; offered: öldü`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// LayoutTest.kt
@Test fun theTurkishLayoutIsTheOneOfTurkishQ()  // Layout.TURKISH_Q.centres == TurkishQ.centres, digits, rowInKeyWidths likewise
@Test fun aPlainKeyboardTypesThePlainLetter() {
    assertEquals("ogrendim", Layout.US.typed("öğrendim", turkish)); assertEquals("isik", Layout.US.typed("ışık", turkish))
    assertEquals("öğrendim", Layout.TURKISH_Q.typed("öğrendim", turkish))
    assertNull(Layout.US.typed("öğrendim", emptyMap())); assertNull(Layout.US.typed("naïve", turkish))
}
@Test fun onlyWhatTheLayoutLacksIsRestored() {
    assertEquals("ö", Layout.US.tapModel(plainLetters = turkish).reading(emptyList(), FixRule.PLAIN).restoresOf('o'))
    assertEquals("", Layout.TURKISH_Q.tapModel(plainLetters = turkish).reading(emptyList(), FixRule.PLAIN).restoresOf('o'))
}
// FingerTest.kt
@Test fun aFingerOnTheUsLayoutAimsAtThePlainKey()  // Finger(0.0, layout = Layout.US, plainLetters = turkish).type("görüşürüz"): letters "gorusuruz", wrong 0
@Test fun theDefaultFingerTypesAsBefore()          // Finger(0.25).type("yapacaklar"): the letters and taps of today's test, unchanged
// DemoTest.kt
@Test fun theUsLayoutShowsTheRestoredWord()        // bar for "yaptim" on Layout.US over a pack with "yaptım": the line names "yaptım" as what the space writes
```

- [ ] **Step 2: Run to see them fail.** `./gradlew :cli:test --tests '*LayoutTest' --tests '*FingerTest' --tests '*DemoTest'`.
- [ ] **Step 3: Implement.** `TurkishQ` keeps every member it has and takes its numbers from `Layout.TURKISH_Q`.
- [ ] **Step 4: Run the whole cli suite.** `./gradlew :cli:test`. Expected: all pass.
- [ ] **Step 5: Try it.** `./demo.sh --us ogr ogrendim yaptim yapacaklarindan oldu isi cok gun`. Expected: `ogr` shows forms of `öğr…`; `ogrendim`, `yaptim`, `yapacaklarindan`, `cok` name the Turkish word as what the space writes; `oldu` is left with `öldü` offered. `./demo.sh ogr yap` (Turkish layout) prints what it prints on `main`.
- [ ] **Step 6: Commit.** `feat: the terminal demo types on a US layout`

---

### Task 6: The measurement of plain typing at the space

**Files:** create `cli/src/main/kotlin/suffixchain/cli/PlainEval.kt`, `cli/src/test/kotlin/suffixchain/cli/PlainEvalTest.kt`, `suffix-engine/plain.sh`; modify `Main.kt` (command and usage).

**Interfaces.**

- Consumes: `Layout.US`, `Layout.typed`, `Layout.tapModel` (Task 5); `DictWords.read`; `Eval.openPack`, `Eval.readTestWords`; `rareWords` of `Main.kt`.
- Produces:

```kotlin
/**
 * @param testWords the held-back words with their counts
 * @param otherWords the words of the keyboard's dictionaries of the other languages, small letters
 * @param ownList the words of the keyboard's own dictionary of the pack's language, as spelled there
 */
class PlainEval(engine: SuffixEngine, testWords: List<Pair<String, Long>>, otherWords: Set<String>, ownList: Set<String>, layout: Layout = Layout.US) {
    /** What the space makes of one word typed plain, without typos. */
    enum class Outcome { RIGHT, OTHER_WORD, LEFT_A_WORD, LEFT_NO_WORD, UNCHANGED, CHANGED }
    fun outcome(word: String, margin: Double, packSentence: Boolean): Outcome?   // null if the layout cannot type the word
    fun report(margins: List<Double>, rareWords: List<Pair<String, Long>>, traced: List<String>): String
}
```

Command: `plain <pack> <test.tsv> <freq.txt> --dicts <folder>`; `plain.sh` runs it on `data/tr.pack`, `data/tr.test.tsv`, `data/tr_full.txt` and `../app/src/main/assets/dicts`, and writes `data/plain-report.txt` with `tee`. The engine is asked as the keyboard asks it with Turkish first and English added: `guessStems = true`, `isOtherWord` from `main_en-US.dict`, `inDictionary` from `main_tr.dict`, the taps all in the middle of their keys.

`outcome`: the word needs restoring if `layout.typed(word)` differs from it. Then `RIGHT` if the space writes the word, `OTHER_WORD` if it writes another, `LEFT_A_WORD` if it writes nothing and the typed letters are a word of the pack, `LEFT_NO_WORD` otherwise. A word that needs none: `UNCHANGED` or `CHANGED`.

**The report**, by occurrences, each section headed by its number in 7.14:

1. For margins 3, 5 and 10, with `packSentence` true: of the words that need restoring, the four shares; of the others, the share changed. The same for 1, 2, 3 and 4 or more restored letters, and for words of 11 letters or more. For `LEFT_NO_WORD`: what "the most written reading is written, margin or not" gives (right, other word). One more line for margin 3 with `packSentence` false.
3. The rare words (seen fewer than three times in the list, typable on the layout, not known to the pack as typed): the share the space changes, in all and by how often the written word is counted (under 10, under 100, under 1,000, more).
4. Every word of `otherWords` of at least three letters that the space changes with `packSentence` true and margin 3: how many, and the first 60 sorted by the count of the written word, as `typed → written (count)`.
5. Of the occurrences that need restoring: the share whose plain spelling is in `ownList`. The entries of `ownList` that the pack does not count and the space changes: how many, and the first 60 as in 4. For each word of `traced` (`simdi`, `bugun`, `ogrendim`, `yaptim`, `soyledi`, `soyleyeceklerini`): is it in `ownList`; does `keepsAsTyped` without `meant` keep it; what the space writes now.
7. The time per answer: the median and the slowest of the 2,000 longest test words that need restoring, typed plain under `FixRule.PLAIN`, next to the same words typed with their own letters on `Layout.TURKISH_Q` under `FixRule.KEYBOARD`.

- [ ] **Step 1: Write the failing tests** over a hand-made pack (`işi` 900, `isi` 10, `oldu` 370, `öldü` 60, `gün` 5000, `yaptım` 350, `açık` 400, `acık` 300, `tamam` 800) with `otherWords = setOf("gun")`, `ownList = setOf("isi", "Suna")`:

```kotlin
@Test fun everyOutcomeIsNamed() {
    assertEquals(Outcome.RIGHT, eval.outcome("yaptım", 3.0, true))
    assertEquals(Outcome.RIGHT, eval.outcome("işi", 3.0, true))
    assertEquals(Outcome.OTHER_WORD, eval.outcome("ısı", 3.0, true))        // "isi" becomes "işi"
    assertEquals(Outcome.LEFT_A_WORD, eval.outcome("öldü", 3.0, true))
    assertEquals(Outcome.LEFT_NO_WORD, eval.outcome("açık", 3.0, true))     // 400 is not 3 times 300
    assertEquals(Outcome.UNCHANGED, eval.outcome("tamam", 3.0, true))
    assertEquals(Outcome.UNCHANGED, eval.outcome("oldu", 3.0, true))
    assertEquals(Outcome.CHANGED, eval.outcome("isi", 3.0, true))
    assertEquals(Outcome.RIGHT, eval.outcome("gün", 3.0, true)); assertEquals(Outcome.LEFT_NO_WORD, eval.outcome("gün", 3.0, false))
    assertNull(eval.outcome("naïve", 3.0, true))
}
@Test fun theReportCountsByOccurrences()   // test words yaptım×3, öldü×1, tamam×6: section 1 at margin 3 says 75.0% right, 25.0% left as a word, 0.0% changed
@Test fun theCollisionsAreListed()          // section 4 holds the line "gun → gün (5000)"; section 5 names "isi" as in the list and changed
@Test fun theReportHoldsEverySection()      // the headings 1, 3, 4, 5 and 7 are there, and a time is printed
```

- [ ] **Step 2: Run to see them fail.** `./gradlew :cli:test --tests '*PlainEvalTest'`.
- [ ] **Step 3: Implement** `PlainEval`, the command in `Main.kt` (usage text included) and `plain.sh` (modelled on `taps.sh`).
- [ ] **Step 4: Run the cli suite, then the command.** `./gradlew :cli:test`, then `./plain.sh`. Expected: a report with numbers in every section; note how long it runs.
- [ ] **Step 5: Commit.** `git add -f suffix-engine/plain.sh`; `feat: a terminal command measures plain typing at the space`

---

### Task 7: The bar from plain letters, and a finger on the US layout

**Files:** modify `Eval.kt`, `TapEval.kt`, `PlainEval.kt`, `Main.kt`; tests in `PlainEvalTest.kt`, `TapEvalTest.kt`.

**Interfaces (produced):**

```kotlin
// PlainEval.kt
/** Typing actions saved by the typist of 7.4 ("suffix chain, 50% rule, bar still offers
 *  continuations") when the bar comes from PersonalEngine on [layout]: in all, and for words of
 *  11 letters or more. The typist's letters are all typed on the layout's keys, also those of a
 *  tapped form. */
fun barSaving(layout: Layout): Pair<Double, Double>
// TapEval.kt
class TapEval(engine, testWords, val layout: Layout = Layout.TURKISH_Q, val plainLetters: Map<Char, String> = emptyMap(), val baseRule: FixRule = FixRule.TAPS)
```

- `barSaving` uses `Eval.runCheapest` with the bar `{ typed -> personal.suggest(layout.typed(typed, plainLetters) ?: typed, true, { false }, layout.tapModel(plainLetters = …).reading(emptyList(), rule)).suggestions.map { it.text }.take(3) }`, rule `FixRule.PLAIN` on `Layout.US` and `FixRule.KEYBOARD` on `Layout.TURKISH_Q`, and `Eval.finality` for the 50% rule. `Eval` gets what `PlainEval` needs made accessible, nothing else.
- The report of `plain` gains section 2: the two savings for `Layout.US` beside those for `Layout.TURKISH_Q`.
- `taps <pack> <test.tsv> [<freq.txt>] --us` runs `TapEval` with `Layout.US`, the pack's plain letters, `baseRule = FixRule.PLAIN` and fingers on that layout, and prints the first table of today's report (fixed right, fixed wrong, left, for no, one and two wrong keys, per finger) and the risk line; a clean word here is one whose taps all hit the key the finger aimed at, and "right" means the meant word with its Turkish letters. Without `--us` the command prints exactly what it prints today. The report of `plain` does not include this; Task 8 runs it.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// PlainEvalTest.kt
@Test fun theBarSavesTypingFromPlainLetters() {
    // a pack with "öğrendim" 900 and "öğrendiğimiz" 50, test words öğrendim×10: on Layout.US the saving is above 0
    // and equals the saving on Layout.TURKISH_Q for the same pack (one reading: the bar is the same)
}
@Test fun theReportHoldsSectionTwo()
// TapEvalTest.kt
@Test fun theUsFingerIsJudgedOnTheWordWithItsLetters() {
    // TapEval over a pack with "görüşürüz" 5000, Layout.US, plain letters, FixRule.PLAIN, Finger(0.0, layout = US, plainLetters):
    // the report counts the word as fixed right although its typed letters differ from it
}
@Test fun theDefaultReportIsUnchanged()   // the existing assertions of TapEvalTest pass as they are
```

- [ ] **Step 2: Run to see them fail.** `./gradlew :cli:test --tests '*PlainEvalTest' --tests '*TapEvalTest'`.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run the cli suite.** Expected: all pass.
- [ ] **Step 5: Commit.** `feat: the plain-typing report measures the bar, and the simulated finger types on a US layout`

---

### Task 8: Measure, prove that a full keyboard is untouched, write the notes, stop

**Files:** create `docs/wp9-notes.md`; modify `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (a paragraph "Set in the engine half" at the end of 7.14, and the state line of section 10).

- [ ] **Step 1: Run the measurement.** `./plain.sh`; `cli/build/install/cli/bin/cli taps "$PWD/data/tr.pack" "$PWD/data/tr.test.tsv" "$PWD/data/tr_full.txt" --us`. Keep both outputs under `suffix-engine/data/`.
- [ ] **Step 2: The two reports that must not change.** `./taps.sh` and `./replay.sh <the owner's recording>`; `diff` each with its "before" from Task 1, step 1. Expected: no difference except times. Any other difference is a defect of this half: find it and fix it before going on.
- [ ] **Step 3: The app.** From the root: `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.*'` one class at a time, and `--tests 'helium314.keyboard.latin.SuggestTest'`, `--tests 'helium314.keyboard.latin.InputLogicTest'`. Expected: as on `main` (HeliBoard's known failure included).
- [ ] **Step 4: If the time per answer of section 7 for plain typing is more than twice today's median or its slowest answer is above 20 ms:** look for the cause in the walk (readings asked twice, `plain` called for versions that are no word and begin nothing) and fix it with a test. A second index in the pack is not built in this half: if the walk cannot be made fast enough, the notes say so with the numbers, and the owner decides at the stop.
- [ ] **Step 5: Write `docs/wp9-notes.md`** in the style of `docs/wp7-notes.md`: what the engine does now, with `demo.sh --us` lines to try; the table of section 1 for the three margins; sections 2 and 3; the finger's table next to the Turkish layout's numbers of `docs/wp7-notes.md`; the counts of sections 4 and 5 with the first twenty words of each list and where the full lists are (`suffix-engine/data/plain-report.txt`, not committed); the cause of each of the six words 0.8.0 left; the times; the proof of step 2 in one sentence; what is not built (anything in the app; a typo that still begins a word, read with restored letters; the least count for a restored word). Then **"For the owner to decide"**: (1) the margin, with the three rows side by side; (2) a word of another language at the start of a sentence: stays, or restored when common, with the list of section 4; (3) typed letters that are no word and have no clear reading: left to HeliBoard, or written as their most written reading, with the two numbers of section 1; (4) the names of section 5, if the list shows any worth protecting. Each with the builder's recommendation in one sentence.
- [ ] **Step 6: Update the design:** "Set in the engine half" with the numbers that were set and the rule's name, and the state line. Commit: `docs: results of plain typing in the engine`.
- [ ] **Step 7: One independent review of the whole branch** against section 7.14 and this plan (a fresh reviewer; it is told that the app must be unchanged and which two reports prove it). Fix what it finds with tests; add "What the review found" to the notes.
- [ ] **Step 8: Stop.** Hand the owner the table and the four decisions. The keyboard half gets its own plan after their answers.
