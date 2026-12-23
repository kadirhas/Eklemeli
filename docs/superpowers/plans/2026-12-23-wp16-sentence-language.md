# Work package 16: the sentence's language — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** With several languages on a keyboard, the keyboard reads which language a sentence is in from how common its words are in each language, remembers the language per app, and every part that asks for the language goes by that reading; the bench proves it on the four recordings before the keyboard is touched; version 0.16.0.

**Architecture:** A small class in the engine module (plain Kotlin) keeps a number per language and holds the whole rule. The bench runs that class over the written words of the recordings, with the shipped pack and dictionaries, against the reading that was recorded. In the keyboard, `DictionaryFacilitatorImpl` gives up its own counter and reads its numbers from the same class through a thin wrapper that asks the dictionaries and the pack for counts and stores the numbers per app.

**Tech stack:** Kotlin and Java (app), Kotlin (the engine and cli modules under `suffix-engine/`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, `adb` for the emulator.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.22. For the terms it builds on: 7.19 (fill words), 7.21 (the table of word pairs, the bench's places), 7.12 (the recording).

## Global constraints

- **The proof comes first.** Tasks 1 and 2 touch nothing under `app/`. The gate of Task 2 is 7.22's "Proof, before the keyboard is touched". Below that line the work stops and the owner hears the numbers.
- **The rule's values** start at 7.22's: within **30** points of the highest count, numbers from **0 to 4**, all **1** at first, numbers above **2** fall to 2 before the first word of a sentence. A language that has the word with a lower count loses 1, one that lacks it loses 2. The softer start of a sentence is the owner's choice and stays in; the bench reports both ways.
- **Anti-goals of 7.22:** Turkish sentences are not read as Turkish less often than today; one word of another language inside a sentence does not turn the reading (`bugün meeting var mı`).
- **Non-goals of 7.22, not to be built:** a rule for `ill`/`id`; Swedish letters from plain typing; any change to the engine's own "is this a word of another language" questions or to `SuffixChain.wordsBeforeShowPackLanguage`; a setting; anything shown about the language.
- **Nothing else changes.** Before Task 1, `suffix-engine/replay.sh` and `suffix-engine/next.sh` are each run once on the four recordings in one call and their output kept in a folder outside the repository; at the end both print the same, timings aside. `PersonalEngine`, `SpaceRule` and the tables of word pairs are not edited. An existing test is changed only where it expects the old counter's numbers or where a signature gains a parameter; none is deleted.
- **A keyboard with one language** behaves exactly as 0.15.0.
- **No word of a real recording in the repository:** not in tests, notes, commit messages or this plan. The bench prints counts only. A recording's path is given on the command line and written nowhere in the repository. Examples are made up.
- The engine module stays free of Android code: JVM 11 bytecode, no dependency besides the Kotlin standard library.
- Version 0.16.0, version code 27. No tag, no merge into `main` and no push in this plan: each needs the owner's word at the stop.
- Build and test the engine and cli from `suffix-engine/` after `. ./env.sh`: `./gradlew -q :engine:test :cli:test`. App tests from the repository root with `ANDROID_HOME` set to the toolchain's SDK: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time. `InputLogicTest` has one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- Work goes on on the branch `wp16-sentence-language`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. Scripts are added with `git add -f` (the root `.gitignore` ignores `*.sh`). Nothing personal goes into any file or commit message.

## Review Focus

- **Two locales of one language, and a language without a main dictionary.** English (US) beside English (UK): each has its own number, both gain on an English word, and the tie between them goes by the tie rule. A language whose main dictionary is missing counts a word it knows from its other dictionaries as 100. Tests `twoLocalesOfOneLanguageBothGain`, `` `a language without a main dictionary counts a known word as 100` `` (Task 3).
- **Stored numbers that cannot be used.** Text that is cut short or garbled, numbers above the limit, numbers stored for another list of languages: the memory starts empty and nothing is thrown. Tests `garbledMemoryIsDropped`, `memoryOfOtherLanguagesIsDropped` (Task 1), `` `stored numbers of other languages are dropped when the dictionaries are set` `` (Task 4).
- **Capitals and Turkish letters.** `Is` at the start of a sentence is `is` for English and `ıs` for Turkish; `I` alone; `IŞIK`; a word typed in capitals. Each language is asked by its own rules, as written, small, and with a first capital. Test `` `a capital is undone by each language's own rules` `` (Task 3).
- **The keyboard stopped between two apps, and a box that asks for no learning.** After a restart an app starts with the numbers it was left with; a box in incognito mode changes the reading while it is typed in and leaves the stored numbers of its app as they were. Tests `` `numbers survive a new facilitator` ``, `` `an incognito box stores nothing` `` (Task 4).
- **Keyboards the package is not for.** One language: the counter is not asked and nothing is stored. Several languages without the pack (English with Swedish): the reading works from the dictionaries alone. The suffix bar switched off: the reading still serves HeliBoard's own uses. Tests `` `one language stores nothing` ``, `` `without a pack the dictionaries alone decide` `` (Task 3).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SentenceLanguage.kt` (new) | the numbers per language, the rule, the memory per app and its text form; `PackScale` |
| `suffix-engine/engine/src/test/kotlin/suffixchain/engine/SentenceLanguageTest.kt` (new) | its tests |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/LanguageWords.kt` (new) | every written word of a recording with what the reading needs |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/LanguageReport.kt` (new) | hindsight, the rows, the gate |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt` | the command `language` |
| `suffix-engine/language.sh` (new) | runs the report with the shipped pack and dictionaries |
| `app/src/main/java/io/github/kadirhas/eklemeli/LanguageReading.kt` (new) | the keyboard's wrapper: counts from dictionaries and pack, locales, storing |
| `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitatorImpl.kt`, `DictionaryFacilitator.java`, `SingleDictionaryFacilitator.kt` | the counter's uses read the reading |
| `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java`, `LatinIME.java`, `settings/Settings.java` | the start of a sentence, the app, the stored text |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` | the pack's count for a word; fill words by the same 30 points |
| `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingLines.kt`, `Recording.kt` | the reading on every `word` line |
| `docs/wp16-notes.md` (new), `CHANGELOG.md`, `README.md`, `app/build.gradle.kts`, the design's 7.22 | the record |

---

### Task 1: The engine keeps the numbers and holds the rule

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SentenceLanguage.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/SentenceLanguageTest.kt`

**Interfaces:**
- Produces:

```kotlin
/** A count on the dictionaries' scale (0 to 255) for a word of the pack. */
object PackScale {
    const val TOP = 222          // the count the most common word gets
    const val BASE = 1.07        // one point is this factor in how common
    const val KNOWN = 60         // a word the pack does not count but the language knows
    /** -1 if the language lacks the word. [packCount] and [top] as SuffixEngine.wordCount gives them. */
    fun of(packCount: Long, top: Long, knownOtherwise: Boolean = false): Int
}

class SentenceLanguage(
    val languages: List<String>,          // keys in the keyboard's order, at least one
    val near: Int = NEAR, val limit: Int = LIMIT, val startFall: Int? = START_FALL,
    stored: String? = null,               // text of an earlier stored(); unusable text is dropped
) {
    val language: String                  // the sentence's language now
    fun number(language: String): Int     // 0..limit; 0 for a key it does not have
    /** [counts]: key to 0..255; a key that is missing or below 0 lacks the word. */
    fun written(counts: Map<String, Int>, startsSentence: Boolean)
    /** Another app's text box opened; null for an app without a name. [keep] false: the app that is left keeps what it had stored. */
    fun enter(app: String?, keep: Boolean = true)
    fun stored(): String                  // the numbers of every app, the current one included if it may be kept
    fun forget()                          // all numbers 1, no app remembered
    companion object {
        const val NEAR = 30; const val LIMIT = 4; const val START_FALL = 2; const val APPS = 200
        /** The keys in whose language the word is within [near] points of its highest count; empty if none has it. */
        fun commonIn(counts: Map<String, Int>, near: Int = NEAR): Set<String>
    }
}
```

- [ ] **Step 1: Write the failing tests** in `SentenceLanguageTest.kt`. `fun fresh() = SentenceLanguage(listOf("tr", "en", "sv"))`; `fun settled(key: String)` writes `mapOf(key to 200)` four times with `startsSentence = false`.

```kotlin
@Test fun allStartAtOneAndTheFirstLanguageHasTheTie() { val r = fresh(); assertEquals("tr", r.language); assertEquals(listOf(1, 1, 1), listOf("tr", "en", "sv").map(r::number)) }
@Test fun aWordGainsWhereItIsCommonAndCostsTheOthers() {
    val r = fresh(); r.written(mapOf("sv" to 146, "en" to 62), false)
    assertEquals(listOf(0, 0, 2), listOf("tr", "en", "sv").map(r::number))   // tr lacks it: 1 - 2, en has it lower: 1 - 1
    assertEquals("sv", r.language)
}
@Test fun wordsWithinThirtyPointsGainTogether() { val r = fresh(); r.written(mapOf("tr" to 127, "sv" to 109), false); assertEquals(listOf(2, 0, 2), listOf("tr", "en", "sv").map(r::number)); assertEquals("tr", r.language) }
@Test fun thirtyOnePointsApartIsNotNear() { val r = fresh(); r.written(mapOf("tr" to 140, "sv" to 109), false); assertEquals(0, r.number("sv")) }
@Test fun aCountOfZeroIsAWordOfTheList() { val r = fresh(); r.written(mapOf("en" to 0, "sv" to 214), false); assertEquals(listOf(0, 0, 2), listOf("tr", "en", "sv").map(r::number)) }
@Test fun aWordNoLanguageHasChangesNothing() { val r = settled("tr"); r.written(emptyMap(), false); r.written(mapOf("en" to -1), false); assertEquals(4, r.number("tr")) }
@Test fun theNumbersStopAtTheLimit() { val r = settled("tr"); r.written(mapOf("tr" to 200), false); assertEquals(4, r.number("tr")) }
@Test fun oneForeignWordInsideASentenceDoesNotTurnIt() { val r = settled("tr"); r.written(mapOf("en" to 150), false); assertEquals("tr", r.language) }   // tr 2, en 1
@Test fun aSentenceInAnotherLanguageIsFollowedFromItsSecondWord() {
    val r = settled("tr"); r.written(mapOf("sv" to 146, "en" to 62), true)   // tr falls to 2, then loses 2
    assertEquals("sv", r.language)
}
@Test fun withoutTheFallItTakesTwoWords() {
    val r = SentenceLanguage(listOf("tr", "en", "sv"), startFall = null); repeat(4) { r.written(mapOf("tr" to 200), false) }
    r.written(mapOf("sv" to 146, "en" to 62), true); assertEquals("tr", r.language)
    r.written(mapOf("sv" to 194, "tr" to 62), false); assertEquals("sv", r.language)
}
@Test fun theFallComesEvenWhenTheFirstWordIsOfNoList() { val r = settled("tr"); r.written(emptyMap(), true); assertEquals(2, r.number("tr")) }
@Test fun aTieGoesToTheLanguageThatLastGainedAlone() {
    val r = fresh(); r.written(mapOf("en" to 150, "sv" to 10, "tr" to 10), false)   // en 2, tr 0, sv 0
    r.written(mapOf("sv" to 150, "en" to 10), false)                                // sv 1, en 1, tr 0
    assertEquals("sv", r.language)
}
@Test fun aTieWithoutThatLanguageGoesByTheKeyboardsOrder() {
    val r = fresh(); r.written(mapOf("en" to 150, "tr" to 10, "sv" to 10), false)   // en 2, tr 0, sv 0
    r.written(mapOf("tr" to 150, "sv" to 150), false)                               // tr 1, sv 1, en 0
    assertEquals("tr", r.language)
}
@Test fun eachAppKeepsItsNumbers() {
    val r = fresh(); r.enter("one"); repeat(4) { r.written(mapOf("tr" to 200), false) }
    r.enter("two"); assertEquals(listOf(1, 1, 1), listOf("tr", "en", "sv").map(r::number)); assertEquals("tr", r.language)
    repeat(2) { r.written(mapOf("en" to 200), false) }; assertEquals("en", r.language)
    r.enter("one"); assertEquals(4, r.number("tr")); assertEquals("tr", r.language)
    r.enter("two"); assertEquals("en", r.language)
}
@Test fun anAppNotSeenBeforeGetsTheTieOfTheAppJustLeft() { val r = fresh(); r.enter("one"); r.written(mapOf("sv" to 200), false); r.enter("new"); assertEquals("sv", r.language) }
@Test fun enteringTheSameAppAgainChangesNothing() { val r = fresh(); r.enter("one"); r.written(mapOf("en" to 200), false); r.enter("one"); assertEquals(2, r.number("en")) }
@Test fun anAppThatMayNotBeKeptLeavesItsStoredNumbersAlone() {
    val r = fresh(); r.enter("one"); r.written(mapOf("tr" to 200), false); r.enter("two"); r.enter("one")
    r.written(mapOf("en" to 200), false); r.written(mapOf("en" to 200), false); r.enter("two", keep = false)
    r.enter("one"); assertEquals("tr", r.language)
}
@Test fun theMemoryGoesToTextAndBack() {
    val r = fresh(); r.enter("one"); repeat(3) { r.written(mapOf("sv" to 200), false) }; r.enter("two")
    val again = SentenceLanguage(listOf("tr", "en", "sv"), stored = r.stored()); again.enter("one")
    assertEquals("sv", again.language); assertEquals(r.also { it.enter("one") }.number("sv"), again.number("sv"))
}
@Test fun garbledMemoryIsDropped() { for (text in listOf("", "x", "one\ttr=9", r_stored_cut_in_half)) assertEquals(listOf(1, 1, 1), SentenceLanguage(listOf("tr", "en", "sv"), stored = text).also { it.enter("one") }.let { r -> listOf("tr", "en", "sv").map(r::number) }) }
@Test fun memoryOfOtherLanguagesIsDropped() { val r = SentenceLanguage(listOf("tr", "de")); r.enter("one"); r.written(mapOf("de" to 200), false); r.enter("two"); val other = SentenceLanguage(listOf("tr", "en", "sv"), stored = r.stored()); other.enter("one"); assertEquals(1, other.number("tr")) }
@Test fun onlyTheLastTwoHundredAppsAreRemembered() { val r = fresh(); for (i in 0..SentenceLanguage.APPS + 1) { r.enter("app$i"); r.written(mapOf("en" to 200), false) }; r.enter("app0"); assertEquals(1, r.number("en")) }
@Test fun forgetStartsOver() { val r = settled("en"); r.enter("one"); r.forget(); assertEquals("tr", r.language); r.enter("one"); assertEquals(1, r.number("en")) }
@Test fun commonInNamesTheLanguagesNearTheHighestCount() {
    assertEquals(setOf("en"), SentenceLanguage.commonIn(mapOf("tr" to 121, "en" to 200, "sv" to 135)))
    assertEquals(setOf("tr", "sv"), SentenceLanguage.commonIn(mapOf("tr" to 127, "sv" to 109, "en" to -1)))
    assertEquals(emptySet(), SentenceLanguage.commonIn(emptyMap()))
}
@Test fun thePacksCountsComeOntoTheScale() {
    assertEquals(222, PackScale.of(6_000_000, 6_000_000)); assertEquals(212, PackScale.of(3_000_000, 6_000_000))
    assertEquals(1, PackScale.of(1, 6_000_000)); assertEquals(-1, PackScale.of(0, 6_000_000)); assertEquals(60, PackScale.of(0, 6_000_000, knownOtherwise = true))
    assertTrue(PackScale.of(50_000, 6_000_000) in 148..154)
}
```

`r_stored_cut_in_half` is the first half of a real `stored()` text made in the test.

- [ ] **Step 2: Run them and see them fail.** `./gradlew -q :engine:test --tests 'suffixchain.engine.SentenceLanguageTest'` — expected: does not compile.

- [ ] **Step 3: Implement `PackScale` and `SentenceLanguage`.** `PackScale.of` is `max(1, round(TOP + ln(packCount / top) / ln(BASE)))` for a count above 0. `written` in this order: the fall (if `startsSentence` and `startFall` is set), then nothing more if no key has the word, then gains and losses, then "last gained alone" is set if exactly one key gained. The text form starts with a line naming the keys in order; a text whose first line differs, or any line that does not parse, drops the whole memory. Apps beyond `APPS` are dropped oldest-entered first.

- [ ] **Step 4: Run the tests and see them pass**, with the whole engine suite: `./gradlew -q :engine:test`.

- [ ] **Step 5: Commit.** `git add suffix-engine/engine && git commit -m "feat: the engine reads the sentence's language from how common its words are"`

### Task 2: The bench runs the reading over the recordings, and the gate

**Files:**
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/LanguageWords.kt`, `suffix-engine/cli/src/main/kotlin/suffixchain/cli/LanguageReport.kt`, `suffix-engine/language.sh`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt` (the command `language`, beside `next`)
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/LanguageReportTest.kt`

**Interfaces:**
- Consumes: `SentenceLanguage`, `PackScale` (Task 1); `DictWords.readCounted`, `RecordingFile`/`RecSession`, the kept-word rule of `NextPlaces` (a `word` line whose word is letters and was not taken back; a word typed again counts once), `Eval.openPack`, `SuffixEngine.wordCount`, `commonWords`, `PersonalEngine.knows`.
- Produces:

```kotlin
/** One `word` line. [readAsPack]: the recorded `barSentence` of the word's first `engine` line; null without one. [stay]: counts up with every session line. */
class WrittenWord(val stay: Int, val app: String, val written: String, val startsSentence: Boolean, val kept: Boolean, val readAsPack: Boolean?)
object LanguageWords { fun of(sessions: List<RecSession>, firstStay: Int = 0): List<WrittenWord> }

class LanguageSetting(val near: Int = 30, val limit: Int = 4, val startFall: Int? = 2, val perApp: Boolean = true)
object LanguageReport {
    /** key ("tr", "en", "sv" …) to count, for one written word: main dictionaries as written, small by the language's rules and with a first capital, the highest; the pack's language through PackScale. */
    fun counts(word: String, lists: Map<String, Map<String, Int>>, packLanguage: String, packCount: (String) -> Long, top: Long, packKnows: (String) -> Boolean): Map<String, Int>
    /** The hindsight language of every kept word, as 7.22 "Hindsight on the bench" says. Null for words that are not kept. */
    fun hindsight(words: List<WrittenWord>, counts: (String) -> Map<String, Int>, order: List<String>): List<String?>
    class Row(val setting: String, val group: String, val words: Int, val wrongToday: Int, val wrongNew: Int, val rightOfThree: Int)
    fun rows(words: List<WrittenWord>, truth: List<String?>, counts: (String) -> Map<String, Int>, order: List<String>, packLanguage: String, settings: List<LanguageSetting>, half: Int?): List<Row>
    fun print(rows: List<Row>, out: java.io.PrintStream)
}
```

`packKnows` on the bench is what the keyboard uses in Task 3: `PersonalEngine.knows(word)` on an empty table, or the Turkish main list has the word.

The start of a sentence on the bench: the first word of a text box, the first after a moved cursor, and a word whose separator before it ends a sentence, as `NextPlaces` tells `START`.

- [ ] **Step 1: Write the failing tests** with made-up sessions built as the tests of `NextPlaces` build theirs, and made-up lists (`tr`: `geldim` 150, `ben` 200, `var` 195; `en`: `the` 222, `meeting` 120, `is` 200; `sv`: `jag` 146, `har` 194, `ben` 134):

```kotlin
@Test fun theHighestOfThreeSpellingsCounts()            // "Ben" at a sentence start: tr 200, sv 134
@Test fun thePacksCountGoesThroughTheScale()            // packCount 6_000_000 of top 6_000_000 gives 222 for "tr"; 0 and packKnows gives 60; 0 and not known gives no key
@Test fun hindsightLooksTwoWordsEachWayInsideAStay()    // tr tr en tr tr: the English word's language is tr; the window does not cross into the next stay
@Test fun aHindsightTieTakesTheWordBefore()
@Test fun wordsTakenBackAreCountedByTheReadingAndNotInTheRows()   // the reading's state after a deleted English word differs from the state without it; the row's `words` does not count it
@Test fun aRowCountsTodayFromTheRecordedReadingAndNewFromTheRule() // readAsPack true on an English word: wrongToday 1; the rule read it as en: wrongNew 0
@Test fun withoutTheMemoryPerAppTheSecondStayStartsWhereTheFirstEnded()
@Test fun theHalvesCountEvenAndOddStaysOverOneRun()     // half 0 and half 1 add up to the row for all, although the reading ran once over everything
```

Each is written out with its sessions and exact expected numbers.

- [ ] **Step 2: Run them and see them fail.** `./gradlew -q :cli:test --tests 'suffixchain.cli.LanguageReportTest'`.

- [ ] **Step 3: Implement `LanguageWords`, `LanguageReport` and the command.** `cli language <pack> --dicts <folder> [--half 0|1] [--near N] [--limit N] <recording> …`. Without `--near`/`--limit` the rows are: the values of 7.22 with and without the fall to 2, without the memory per app, and `near` 20, 30, 40 by `limit` 3, 4, 6. Groups per row: all, Turkish, English, Swedish (by hindsight), "first four words of a stay", "later words". Two more lines, counts only: the small `i` and the `im` typed in a sentence that hindsight calls English, how many were typed while the reading stood on English by the rule, and how many while the recorded reading was "not the pack's language". The header line says how many kept words there are, how many have a recorded reading, and today's count of words read wrong. `language.sh` follows `next.sh` line for line with `language` in place of `next` and without the tables.

- [ ] **Step 4: Run the tests and see them pass**: `./gradlew -q :cli:test`.

- [ ] **Step 5: Run the report on the four recordings and read the gate.** `./language.sh <the four recordings>`, then with `--half 0` and `--half 1`. In this order:
  1. Today's count of kept words read wrong lies between 110 and 170. If not: stop, report to the owner (the bench's hindsight measures something else than 7.22's table).
  2. Choose `near` and `limit` on `--half 0` alone (fewest words read wrong; on a draw the values of 7.22), then read `--half 1` and all sessions with them.
  3. The gate: with the chosen values and the fall to 2, words read wrong are at most half of today's on all sessions and on each half, and Turkish words read as another language are no more than today's on all sessions.
  If the gate is not met: commit what exists, write the numbers into `docs/wp16-notes.md`, stop, and tell the owner. If it is met: set the chosen values as the defaults in `SentenceLanguage` (and the tests of Task 1 that name them), write the report's rows into `docs/wp16-notes.md` (counts only).

- [ ] **Step 6: Commit.** `git add -f suffix-engine/language.sh && git add suffix-engine docs/wp16-notes.md && git commit -m "feat: the bench runs the reading of the sentence's language over a recording"`

### Task 3: The keyboard's counter reads the reading

**Files:**
- Create: `app/src/main/java/io/github/kadirhas/eklemeli/LanguageReading.kt`
- Modify: `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitatorImpl.kt` (`adjustConfidences`, `currentlyPreferredDictionaryGroup`, `clearlyPreferredDictionaryGroup`, `findDictGroupForAddingWord`, `getWeightForLocale`, the blacklist line that compares `confidence`, `localesAndConfidences`, `DictionaryGroup.confidence`, `resetDictionaries`), `DictionaryFacilitator.java`, `SingleDictionaryFacilitator.kt`, `inputlogic/InputLogic.java` (`performAdditionToUserHistoryDictionary`), `io/github/kadirhas/eklemeli/SuffixChain.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/LanguageReadingTest.kt` (new); `MainLanguageTest.kt`, `SuggestTest.kt` where they expect the old numbers

**Interfaces:**
- Consumes: `SentenceLanguage`, `PackScale` (Task 1, with the values Task 2 chose).
- Produces:

```kotlin
// SuffixChain
/** How common [word] is in the pack's language on the dictionaries' scale, by PackScale; null without a pack or for another language. */
@JvmStatic fun languageCount(word: String, locale: Locale, inDictionaries: Boolean): Int?

// LanguageReading.kt
class LanguageReading(
    val locales: List<Locale>,                         // the dictionary groups' locales, in their order
    private val count: (String, Locale) -> Int,        // -1 where the language lacks the word
    stored: String? = null,
    private val save: (String) -> Unit = {},
) {
    val locale: Locale
    fun number(locale: Locale): Int
    fun written(word: String, startsSentence: Boolean)
    fun commonIn(word: String): Set<Locale>
    fun enter(app: String?, incognito: Boolean)        // Task 4
    fun forget()                                       // Task 4
}

// DictionaryFacilitator.java
void adjustConfidences(String word, boolean wasAutoCapitalized, boolean startsSentence);
/** The enabled languages in which [word] is common (7.22); with one language, that one if it has the word. */
Set<Locale> languagesWhereCommon(String word);
```

A locale's key in `SentenceLanguage` is `locale.toLanguageTag()`. The count the facilitator gives for a locale: the highest `mainDictionaryFrequency` of the word as written, small by the locale's rules, and with a first capital; where `SuffixChain.languageCount` answers, its answer instead; where the locale has no main dictionary, 100 if any of its dictionaries without the typing history has the word; else -1.

- [ ] **Step 1: Write the failing tests** in `LanguageReadingTest.kt`, with counts from a map in the test:

```kotlin
@Test fun `a word is asked of every locale and the sentence follows`()          // jag (sv 146, en 62) then har (sv 194): locale is sv
@Test fun `a capital is undone by each language's own rules`()                  // the count function is asked "Is", "is", "ıs" for tr and "Is", "is" for en; "I" alone finds en 196
@Test fun twoLocalesOfOneLanguageBothGain()                                     // en-US and en-GB beside tr
@Test fun `commonIn names the locales within thirty points`()                   // is: en only; im: tr and sv
```

and against a real `DictionaryFacilitatorImpl()` set up as `MainLanguageTest` sets its own up, with the test's stand-in dictionaries:

```kotlin
@Test fun `the preferred language is the reading's`()                           // two English words after Turkish ones: currentLocale is English
@Test fun `the weight of a language follows its number`()                       // number 0 gives 0.7f, 1 gives 0.85f, 2 and alone at the top gives 1f
@Test fun `a word in the contacts changes nothing`()
@Test fun `a language without a main dictionary counts a known word as 100`()
@Test fun `one language stores nothing`()                                       // adjustConfidences returns at once, localesAndConfidences is null
@Test fun `without a pack the dictionaries alone decide`()                      // SuffixChain.setEngineForTest(null); English with Swedish
@Test fun `the first word of a sentence lets the numbers fall`()                // startsSentence true reaches the reading
```

- [ ] **Step 2: Run them and see them fail.**

- [ ] **Step 3: Implement.** `DictionaryGroup.confidence` becomes a value read from the facilitator's `LanguageReading` (created in `resetDictionaries` whenever there is more than one group, from the groups' locales); `increaseConfidence` and `decreaseConfidence` go. `adjustConfidences` keeps its two early returns (one group, a separator in the word; the contacts and app names) and then calls `reading.written`. `currentlyPreferredDictionaryGroup` is the group of `reading.locale`. `getWeightForLocale`, `findDictGroupForAddingWord`, `clearlyPreferredDictionaryGroup` and the blacklist line keep their formulas and read the new numbers. `InputLogic` passes `ngramContext.isBeginningOfSentenceContext()` at both of its calls, the facilitator's own call in `addToUserHistory` passes the context it has. `SuffixChain.languageCount` uses `engine.wordCount`, the count of `engine.commonWords(1)` as the top, and `personal.knows(word) || inDictionaries` as "known otherwise".

- [ ] **Step 4: Run** `LanguageReadingTest`, `MainLanguageTest`, `SuggestTest`, `SuffixChainTest`, `SuffixBarTest`, `InputLogicTest`, one class at a time. A test that fails because it expected the old counter's numbers is rewritten to the new rule's numbers and named in the commit message; any other failure is a defect to fix.

- [ ] **Step 5: Commit.** `git commit -m "feat: the keyboard's language counter reads Eklemeli's reading of the sentence"`

### Task 4: Each app keeps its language

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/LanguageReading.kt`, `DictionaryFacilitator.java`, `DictionaryFacilitatorImpl.kt` (`resetDictionaries`, `clearUserHistoryDictionary`), `SingleDictionaryFacilitator.kt`, `LatinIME.java`, `settings/Settings.java`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/LanguageReadingTest.kt`

**Interfaces:**
- Consumes: `SentenceLanguage.enter`, `stored`, `forget` (Task 1); `LanguageReading` (Task 3).
- Produces:

```java
// DictionaryFacilitator.java
/** A text box of [packageName] opened; [incognito]: the box asks for no learning. */
void enterApp(@Nullable String packageName, boolean incognito);
// Settings.java
public static final String PREF_LANGUAGE_PER_APP = "eklemeli_language_per_app";
```

`LanguageReading.enter(app, incognito)` calls `SentenceLanguage.enter(app, keep = !leftBoxWasIncognito)` and then `save(stored())`; `written` saves nothing by itself, the numbers are saved when the app changes and when the keyboard's view is hidden (`LatinIME.onFinishInputView`).

- [ ] **Step 1: Write the failing tests:**

```kotlin
@Test fun `an app opened again starts with its own language`()                  // English in "one", Turkish in "two", back in "one": English
@Test fun `numbers survive a new facilitator`()                                 // the saved text given to a second LanguageReading
@Test fun `an incognito box stores nothing`()                                   // English typed in "one" in incognito after Turkish was stored for it: a new reading from the saved text reads "one" as Turkish
@Test fun `stored numbers of other languages are dropped when the dictionaries are set`()
@Test fun `clearing the typing history forgets every app`()                     // clearUserHistoryDictionary: the pref is gone and the numbers are 1
```

- [ ] **Step 2: Run them and see them fail.**

- [ ] **Step 3: Implement.** The stored text lives in the keyboard's shared preferences under `PREF_LANGUAGE_PER_APP`, read in `resetDictionaries` and written with `apply()`. `LatinIME` calls `enterApp` where a text box starts and the settings for that box are loaded (the place where `mIncognitoModeEnabled` of the current settings is the box's own), with `editorInfo.packageName`. `clearUserHistoryDictionary` calls `forget()` and removes the pref.

- [ ] **Step 4: Run** `LanguageReadingTest`, `InputLogicTest`, `SuggestTest`.

- [ ] **Step 5: Commit.** `git commit -m "feat: each app starts with the language last written in it"`

### Task 5: Fill words of two languages, and the recording

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (`belongsToSentence`), `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingLines.kt` (`word`), `Recording.kt` (`word`), `suffix-engine/cli/src/main/kotlin/suffixchain/cli/LanguageWords.kt`
- Test: `SuffixChainTest.kt`, `recording/RecordingTest.kt`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/LanguageReportTest.kt`

**Interfaces:**
- Consumes: `DictionaryFacilitator.languagesWhereCommon`, `localesAndConfidences()` (Task 3).
- Produces: a `word` line with two more fields, `"lang"` (the language tag of the reading after the word was counted) and `"numbers"` (the text of `localesAndConfidences()`); `WrittenWord.recordedLanguage: String?`, null for a file without the field.

`belongsToSentence(word)` with `common = facilitator.languagesWhereCommon(word)`: in a sentence of the pack's language, true if the pack's locale is in `common` or `common` is empty; in a sentence of another language, true if `facilitator.currentLocale` is in `common` or `common` is empty.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// SuffixChainTest, with the stand-in dictionaries given counts: is tr 121 / en 200, on tr 147 / en 195, ben tr 200 / sv 134, de tr 201 / sv 194
@Test fun `a word far more common in English is no fill word of a Turkish sentence`()     // is, on
@Test fun `a word about as common in both shows in both`()                                // de
@Test fun `a Turkish word that Swedish has as a rare one is no fill word of a Swedish sentence`()   // ben
@Test fun `a name no language has still shows in both`()
// RecordingTest
@Test fun `a word line carries the reading`()                                              // lang and numbers present with two languages, absent with one
// LanguageReportTest
@Test fun aFileWithTheRecordedLanguageIsReadAndOneWithoutToo()
```

The existing fill-word tests of `SuffixChainTest` keep their names and get counts for their words.

- [ ] **Step 2: Run them and see them fail.**

- [ ] **Step 3: Implement.** Where a file has `lang`, the bench's header also says for how many kept words the recorded language of three agrees with hindsight.

- [ ] **Step 4: Run** `SuffixChainTest`, `SuffixBarTest`, `RecordingTest`, `:cli:test`.

- [ ] **Step 5: Commit.** `git commit -m "feat: fill words go by where a word is common, and the recording writes the reading"`

### Task 6: The emulator, the version and the record

**Files:**
- Modify: `app/build.gradle.kts` (0.16.0, version code 27), `CHANGELOG.md` (`## 0.16.0`), `README.md` (one paragraph under "What it does today" and the status line), `docs/wp16-notes.md`, the design's 7.22 ("As built") and its state line, `suffix-engine/emulator/` (a list of the lines typed)

- [ ] **Step 1: The two baselines again.** `replay.sh` and `next.sh` on the four recordings print what they printed before Task 1, timings aside. A difference is a defect.

- [ ] **Step 2: Build debug and the signed release and recording APKs**, run `.github/check-apks.sh <release.apk> <recording.apk>`.

- [ ] **Step 3: Type on the emulator** against 0.15.0, Turkish with English and Swedish, the same keys on both builds, and write what each wrote into `docs/wp16-notes.md`:
  - after three Turkish words in one box: `jag har katt i kött`; `jag ar trott` (what is written for `ar`: reported, not judged); `maybe i should go`; `the meeting is on monday`; `bugün meeting var mı`; `okay ben de geliyorum`; `ok im coming`;
  - English typed in one app, Turkish in another, each opened again: the first word's bar and the fill words;
  - the same after `am force-stop` of the keyboard between the two apps;
  - a private browser tab (incognito) typed in Swedish, then the browser's normal tab: the reading is the one stored before;
  - before a word in a Turkish sentence with `is` and `on` taught as most used words, and in an English one;
  - a keyboard with Turkish alone: the lines above come out as on 0.15.0.

- [ ] **Step 4: Write the record.** Changelog entry in plain words (what a user notices: the language is followed faster and per app; `i` and `im` in English after Turkish text; `is`/`on` no longer before a word in Turkish sentences; what is stored per app and how it is cleared). The design's 7.22 gets "As built" with the bench's rows, the chosen values and what the emulator showed, and what differs from the section. `docs/wp16-notes.md` lists what is not built and what was seen and left.

- [ ] **Step 5: Commit**, then ask for one independent review of the whole branch against 7.22 and this plan, fix what it finds with tests, commit, and stop: merging, pushing and the tag `v0.16.0` each wait for the owner's word.
