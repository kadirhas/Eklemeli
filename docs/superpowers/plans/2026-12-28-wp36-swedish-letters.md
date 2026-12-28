# Package 36: Swedish å and ä from a plain a. Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On a keyboard with Swedish and without keys for `å` and `ä`, the space writes a plain spelling that is a word (`ar`, `pa`, `har`) as the marked word the word before speaks for, in a sentence read as Swedish or behind a clearly Swedish word, and the bar shows the other twin.

**Architecture:** One rule in the engine module without Android code (`MarkedTwins`), fed with facts as functions: the Swedish list's count, a pair's weight in the Swedish table of 7.21, the typed letters' count in the other languages, whether the word before is clearly Swedish. A bench report (`cli twins`, `twins.sh`) hands it the shipped pack, lists and table over public text and over the recordings; the keyboard hands it the same facts in `Suggest.kt` through `SuffixBar` and `SuffixChain`, before every other rule at the space. The proof on the bench is a gate: the keyboard is not touched before its four lines are met.

**Tech Stack:** Kotlin in `suffix-engine/engine` and `suffix-engine/cli` (JUnit through `kotlin("test")`), Kotlin and Java in `app/` (Robolectric: `SuggestTest`, `InputLogicTest`, `io.github.kadirhas.eklemeli.*`), the emulator lists under `suffix-engine/emulator/`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.31 (with 7.21 for the table, 7.22 for the reading, 7.14 and 7.17 for the space's conditions and the offer's place).

## Global Constraints

- The rule is asked only where the pack's language is one of the keyboard's languages, Swedish is one too, and the keyboard on screen has an `a` key and lacks a key for `å` or for `ä`; a letter the keyboard has a key for is never read from `a`.
- Asked for: two letters or more, letters only, at least one `a`, no capital behind the first letter, at most `MOST_PLAIN = 4` letters `a`. A lone `a` never.
- A twin is a spelling the Swedish main dictionary counts above 0, as written or in small letters. No margin. Equal weights: the higher list count; still equal: the typed letters.
- It writes in two places only: the sentence is read as Swedish; or the word before is clearly Swedish (the 30 points of 7.22) and a pair of the table chose the twin. Never by the list's count alone outside a Swedish sentence, never at the start of a sentence there.
- Nothing is remembered: no "leave alone" mark is asked or set, the owner's own table does not hold the rule back.
- No new data file; `sv.next` and the dictionaries ship as they are.
- Turkish and English typing is written as in 0.22.0: outside the two places the rule answers nothing, at every key.
- Version 0.23.0, version code 38. A news file per version in English and Turkish (`fastlane/metadata/android/*/changelogs/38.txt`); Turkish with "siz", written as Turkish. The README's Turkish section goes to the owner before it is public.
- Nothing about a person, an employer or an app's name goes into the repository. Recordings and the text collections stay outside it; reports print counts, and words only from public text.
- Test classes are run one by one (`--tests`). `insertLetterIntoWordHangulFails` is HeliBoard's known failure.
- No merge into `main`, no push, no tag: the owner's word is needed for each.

## Review Focus

1. A twin taken back with one backspace, then the same letters typed again behind the same word: written again, no mark kept, the owner's table unchanged in what it leaves alone. Test in Task 5.
2. Letters on the way to a longer word (`sa` to `saker`) in a Swedish sentence: the twin leads the bar at `sa`, is gone at `sak`, and the space behind `saker` writes `saker`. Test in Task 5.
3. Correction off, a reopened word, a box that asks for no correction: nothing is written, the chosen twin is shown as an offer. Test in Task 5.
4. The Swedish table or the Swedish dictionary missing or not loaded yet, and a keyboard page without letters on screen when the word ends: no twin, no crash, the last letter page's keys decide. Test in Task 4.
5. A first capital from the Turkish layout (`İ`, `I`) and from the start of a sentence (`Ar` as `Är`), and a word before with a capital or across a comma. Tests in Tasks 1 and 5.

---

### Task 1: The rule and the pair's weight (engine)

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/MarkedTwins.kt`
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/NextWords.kt`, `NextWordGuesses.kt`, `Meant.kt` (`FixRule`), `SpaceRule.kt` (`FixFor`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/MarkedTwinsTest.kt`, `NextWordsTest.kt`

**Interfaces (produced):**

```kotlin
// NextWords
fun weight(before: String, next: String): Int      // the stored byte of the pair, 0 where the table lacks the pair or a word; Sentences.START as before
// NextWordGuesses
fun weight(language: String, before: String, next: String): Int   // 0 for a language without a table
// FixRule
val markedTwins: Boolean = false; val twinOfferWithin: Int = 40; fun withMarkedTwins(): FixRule
// FixFor
TWIN   // SpaceRule.mayWrite answers as for RESTORED

object MarkedTwins {
    const val LANGUAGE = "sv"; const val PLAIN = 'a'; const val MARKED = "åä"
    const val SHORTEST = 2; const val MOST_PLAIN = 4
    enum class Step { PAIR, COUNT }                 // step 2, step 3 of the design
    enum class Place(val recorded: String) { READ("read"), BEFORE("before") }
    /** Of MARKED the letters a keyboard with these letter keys (small letters) lacks; "" without an `a` key. */
    fun lacking(keys: Set<Char>): String
    class Facts(
        val lacking: String, val before: String?, val sentenceIsSwedish: Boolean,
        val count: (String) -> Int,                 // the Swedish main list, spelled exactly so; 0 or below: no word
        val weight: (before: String, word: String) -> Int,
        val otherCount: (String) -> Int,            // small letters: the highest count another enabled language has; below 0: none
        val clearlySwedish: (String) -> Boolean,    // asked for the word before only
    )
    /** All words in small letters. [writes]: the twin the space writes; [offer]: shown, never written; [second]: another marked twin with a pair. */
    class Answer(val chosen: String, val step: Step, val place: Place, val writes: String?, val offer: String?, val second: String?)
    fun ask(typed: String, rule: FixRule, facts: Facts): Answer?
}
```

`ask` answers null where the rule is not asked or has no place: the place is decided first (a Swedish sentence; else a word before that is neither null nor `Sentences.START` and is clearly Swedish), so that outside it no list is asked. Letters are lowered letter by letter and by no language's rules. A spelling's count is the higher of `count(small)` and, for typed letters with a first capital, `count` of the spelling with that capital. Typed letters the Swedish list does not count above 0 stand with `otherCount`; below 0 the rule is not asked. In the place `BEFORE` an answer exists only for `Step.PAIR`. `offer` (only where `chosen` is the typed letters): the best twin, by weight and then count, if the table has it behind the word before, or, in the place `READ` only, if its count is at most `rule.twinOfferWithin` under the typed letters' count. `second` (only where a twin is written): the best other twin whose pair has a weight above 0.

- [ ] **Step 1: Write the failing tests** (`MarkedTwinsTest`, made-up counts and weights in maps; `swedish(...)` builds `Facts` with `sentenceIsSwedish = true`):

```kotlin
@Test fun `the word before decides between har and här`()            // det: här 87 > har 60 → writes "här"; jag: har 90 > här 0 → chosen "har", writes null, offer "här" (158 against 194)
@Test fun `behind a word the table lacks the list's count decides`() // ar 105, är 205 → writes "är", Step.COUNT; no word before (null) the same
@Test fun `equal weights go to the list's count and then to the typed letters`()
@Test fun `two marked twins`()                                        // ar: är by pair, år with a pair → second "år"; år without a pair → second null
@Test fun `letters of another language's list stand with its count`() // nar: sv 0, other 90, när 171 → "när"; at: sv 0, other 200, åt 150 → null writes, no offer (50 under)
@Test fun `letters that are a word nowhere are not asked`()           // hjalpa: counts 0, other -1 → null
@Test fun `a lone a, a digit, an apostrophe and a capital inside are not asked`()
@Test fun `a first capital is counted as written and in small letters`()   // "Ar" → writes "är"; "Asa" with only "Åsa" counted → writes "åsa"; "İgar" and "Igar" → "igår"
@Test fun `a keyboard with one of the two letters tries the other only`()  // lacking "å": ar → "år" although är counts higher; lacking "": null
@Test fun `more a than the bound has no twins`()                       // five a → null
@Test fun `the offer's bound`()                                        // att 230, ätt 120 → no offer; with a pair for ätt → offer
@Test fun `outside a Swedish sentence only a pair behind a clearly Swedish word writes`()
// before "jag" clearly Swedish, pair jag→är: writes, Place.BEFORE; no pair at all → null; before not clearly Swedish → null and count never asked;
// Sentences.START and null → null; pair chose the typed letters → writes null, offer only with a pair
@Test fun `the rule switched off answers nothing`()
```
and in `NextWordsTest`: `weight` of a pair the table has (the writer's `weight(count)`), of a pair it lacks, of an unknown word, behind `Sentences.START`, in other capitals.

- [ ] **Step 2: Run them.** `cd suffix-engine && . ./env.sh && ./gradlew :engine:test --tests 'suffixchain.engine.MarkedTwinsTest' --tests 'suffixchain.engine.NextWordsTest'`. Expected: compile failure on the missing names.
- [ ] **Step 3: Implement** the interfaces above.
- [ ] **Step 4: Run** `./gradlew :engine:test`. Expected: all pass (the count of tests before plus the new ones).
- [ ] **Step 5: Commit** (`feat(engine): marked twins of a plain a, and a pair's weight`).

### Task 2: The bench report on public text and on the recordings

**Files:**
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TwinReport.kt`, `suffix-engine/twins.sh` (added with `git add -f`)
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt` (the `twins` command and its usage), `NextPlaces.kt` (`Written.before`), `LanguageWords.kt` (`WrittenWord.before`)
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/TwinReportTest.kt`

**Interfaces:**
- Consumes: `MarkedTwins`, `NextWords.weight`, `DictWords.readCounted`, `LanguageReport.counts` and `hindsight`, `Sentences.of`, `ReplayArgs.dictionary`.
- Produces:

```kotlin
/** The keyboard's facts on the PC: the shipped pack, lists and Swedish table. [others]: the enabled languages beside Swedish. */
class TwinBench(swedish: Map<String, Int>, table: NextWords, counts: (String) -> Map<String, Int>, others: List<String>) {
    fun facts(before: String?, sentenceIsSwedish: Boolean, lacking: String = MarkedTwins.MARKED): MarkedTwins.Facts
    fun ask(typed: String, before: String?, sentenceIsSwedish: Boolean): MarkedTwins.Answer?   // memo per (before, typed, reading)
}
object TwinReport {
    class SwedishRows(val words: Long, val choices: Long, val today: Long, val missed: Long, val changed: Long, val wrongTwin: Long,
        val unlistedChanged: Long, val toCorrector: Long, val narrowRight: Long, val narrowWrong: Long, val offersAtWord: Long, val keys: Long, val offersAtKey: Long)
    fun swedish(sentences: Sequence<List<String>>, bench: TwinBench): SwedishRows   // every word typed as its plain spelling
    class OtherRows(val words: Long, val changed: Long, val wordsWithTwinOnBar: Long)
    fun other(sentences: Sequence<List<String>>, bench: TwinBench): OtherRows       // typed as written, the reading taken as not Swedish
    class RecordingRows(val keptOther: Int, val changedOther: Int, val swedishWords: Int, val written: Int, val endedWithTwin: Int, val keptPlainChanged: Int, val keysWithMarkedLetter: Int)
    fun recordings(words: List<WrittenWord>, truth: List<String?>, bench: TwinBench): RecordingRows
}
```

`cli twins <pack> --dicts <folder> --tables <folder> (--text <file.gz> --as sv|other [--skip-words N] [--lines N] | <recording> ...)`. `twins.sh <text folder> [<recording> ...]` runs the Swedish text behind its first 150,000,000 words (the words `build-next-words.sh` counted), the first 3,000,000 lines of `tr.txt.gz` and of `en.txt.gz`, then the recordings, and prints the four proof lines with "met" or "NOT met" behind each.

Definitions, as the measurement of 7.31 had them: a word of the text in small letters; its plain spelling has `å` and `ä` as `a`; "a choice to make" = the word is a Swedish list word and its plain spelling has two or more list spellings; today's wrong = a marked word whose plain spelling is a list word; a word with capitals inside, a digit or an apostrophe is passed over and breaks no sentence. On the recordings: a kept word's sentence is Swedish by the recorded `lang` where the file has it, else not Swedish where `readAsPack` is true, else by hindsight; "ended with" is the written word if kept, else the next kept word of the same stay.

- [ ] **Step 1: Write the failing tests** (`TwinReportTest`, a table written with `NextWordsWriter`, small lists):

```kotlin
@Test fun `a marked word typed plain is counted as today's wrong word and as right under the rule`()
@Test fun `a right plain word the rule changes is counted as changed`()
@Test fun `letters that are no word go to the corrector's count and are no wrong word`()
@Test fun `the narrow place writes the second word behind a clearly Swedish first one`()
@Test fun `Turkish text behind a word that is not clearly Swedish is never changed and shows no twin at any key`()
@Test fun `an offer is counted at the complete word and at each key`()
@Test fun `a recording's Swedish row follows a word to what stood there in the end`()
@Test fun `a recording's kept Turkish word that the rule changes is counted`()
```
- [ ] **Step 2: Run** `./gradlew :cli:test --tests 'suffixchain.cli.TwinReportTest'`. Expected: compile failure.
- [ ] **Step 3: Implement.** The text is read line by line through `GZIPInputStream`, sentences by `Sentences.of`; the Swedish list's own count and the other languages' counts through `LanguageReport.counts` (the pack's count for Turkish). The 25 most common plain spellings with their three counts are printed for the Swedish text.
- [ ] **Step 4: Run** `./gradlew :cli:test`. Expected: all pass.
- [ ] **Step 5: Commit** (`feat(bench): the report for marked twins on text and recordings`).

### Task 3: The proof (gate)

- [ ] **Step 1: Run** `suffix-engine/twins.sh <the folder of the text collections> <all recordings, oldest first>` (both outside the repository) with its output kept outside the repository.
- [ ] **Step 2: Read the four lines against 7.31:** (1) Swedish text: at most 15 wrong per 1,000 words among the words with a choice, at most 5 of them right plain words changed, today's row between 95 and 115; (2) Turkish and English: at most 0.05 changed per 1,000 each; (3) recordings: at most 2 kept words changed in sentences taken as Turkish or English; the Swedish row reported; (4) the bar: a twin at any key of at most 1 word in 1,000 of Turkish and of English text, an offer at a complete word for at most 1 word in 10 of Swedish text.
- [ ] **Step 3: If a line is not met, stop:** the keyboard is not touched, the numbers go to the owner. A defect of the bench itself (today's row outside 95 to 115) is fixed and the run repeated.
- [ ] **Step 4: Write the numbers into `docs/wp36-notes.md`** (created here) and commit (`docs: the proof of package 36`).

### Task 4: The keyboard's facts

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt`, `KeyboardPicture.kt`, `SuffixChain.kt`, `app/src/main/java/helium314/keyboard/latin/DictionaryFacilitator.java`, `DictionaryFacilitatorImpl.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt`, `SuffixChainTest.kt`

**Interfaces (produced):**

```kotlin
// KeyboardPicture
val twinLetters: String              // MarkedTwins.lacking of the picture's letter keys; rule gains .withMarkedTwins()
// DictionaryFacilitator
default int languageCount(String word, Locale locale)   // the reading's count (7.22): the pack's for its language; Impl's private function made the override
// SuffixChain
fun markedTwin(typed: String, before: String?): MarkedTwins.Answer?
```

`markedTwin` answers null without a pack, dictionaries, a Swedish table, Swedish among the enabled languages, or `twinLetters`; the sentence is Swedish where `facilitator.currentLocale.language` is `sv`; `clearlySwedish` is `facilitator.languagesWhereCommon(word) == setOf(<the Swedish locale>)`; `otherCount` is the highest `languageCount` over the other enabled languages and `LanguageReading.spellings`. `useKeyboard` keeps the `twinLetters` of the last page with letters when a page without letters is shown. None of its questions is kept for the recording.

- [ ] **Step 1: Write the failing tests:** `KeyboardLettersTest`: the Turkish keys lack both letters, keys with `ä` lack `å` only, Swedish keys lack none, capital keys count as small, keys without `a` lack none. `SuffixChainTest` (a test facilitator with a Swedish, a Turkish and an English list, and a table through `setNextWordsForTest`): `ar` behind a word the table has in a Swedish sentence; the same in a Turkish sentence behind a clearly Swedish word and behind a word Turkish has too (`han`); no table, no Swedish language, Swedish keys: null each; a symbols page shown after the letters keeps the answer.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.KeyboardLettersTest' --tests 'io.github.kadirhas.eklemeli.SuffixChainTest'`. Expected: compile failure.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run both classes.** Expected: pass.
- [ ] **Step 5: Commit** (`feat: the keyboard's facts for marked twins`).

### Task 5: The space and the bar

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt`, `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt`
- Test: `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`

**Interfaces:**
- Consumes: `SuffixChain.markedTwin`, `SpaceRule.mayWrite(spaceFacts, FixFor.TWIN, ...)`, `wordBeforeOnce` of `Suggest.kt`.
- Produces: `class SuffixBar.TwinEntries(val fix: SuggestedWordInfo?, val offer: SuggestedWordInfo?, val answer: MarkedTwins.Answer)` and `fun SuffixBar.twin(typed: String, capsMode: CapsMode, before: String?, spaceMayWrite: Boolean): TwinEntries?`. With `spaceMayWrite` false a chosen twin is the offer. Entries get the capital of no language in particular (`Locale.ROOT`), source `SuffixChain.SOURCE`, kind correction.

In `Suggest.kt`, right after `spaceFacts`: the twin is asked first. Where it has a fix, the engine's fix and the three rules behind it are not asked (`engineFix`, `suggestionFix`, `shortFix`, `swappedFix` stay null), `spaceFix` is the twin, and `merge` gets the second twin as its offer. Where it has only an offer, that offer goes to `merge` in place of the engine's own, and everything else is as in 0.22.0.

- [ ] **Step 1: Baseline.** Run `SuggestTest`, `InputLogicTest` and `io.github.kadirhas.eklemeli.*`; keep the counts.
- [ ] **Step 2: Write the failing tests** (`SuggestTest`, Turkish keys, Turkish with English and Swedish, a Swedish table):

```kotlin
@Test fun `in a Swedish sentence the space writes the twin the word before speaks for`()      // "det har" → här first, the typed letters beside it
@Test fun `the twin is written before HeliBoard's own correction and the engine's fix`()
@Test fun `where the rule chose the typed letters the twin is offered and not written`()      // "jag har": no correction, här in the third place
@Test fun `a second marked twin with a pair takes the third place`()
@Test fun `a Turkish sentence keeps da and var and shows no twin at any key of sana`()
@Test fun `the second word of a first Swedish sentence is written behind a clearly Swedish word`()   // reading still Turkish: "Jag ar" → är; "Ar" as a first word stays, no twin shown
@Test fun `letters on the way to a longer word show the twin and lose it again`()             // sa → så leads; sak → no twin; saker + space stays
@Test fun `with correction off or a reopened word the twin is only offered`()
@Test fun `a first capital stays on the twin`()                                               // "Ar" behind a Swedish word → "Är"
@Test fun `the Swedish layout is never asked`()
```
and in `InputLogicTest`: `a twin taken back is written again the next time` (type, space, backspace → the typed letters; `SuffixChain` leaves nothing alone; the same letters and a space again → the twin) and `a tap on the typed letters keeps them`.

- [ ] **Step 3: Run them.** Expected: fail on the missing twin.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run the three classes and `io.github.kadirhas.eklemeli.*`.** Expected: the baseline's counts plus the new tests; any other failing test is read and is a defect.
- [ ] **Step 6: Commit** (`feat: the space writes Swedish å and ä for a plain a`).

### Task 6: The recording and the replay

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingLines.kt`, `Recording.kt`, `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `Suggest.kt` (the call), `suffix-engine/cli/src/main/kotlin/suffixchain/cli/ReplayCases.kt` (`RecordedFacts.twin`, `twinBy`), `Replay.kt` (`Outcome.byTwin`, `ruleOf`), `RecordingReader.kt`, `ReplayReport.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingLinesTest.kt`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/ReplayTest.kt`

The `engine` line gets, only where the rule answered with a twin, `"twin": {"w": <word>, "by": "read" | "before"}`, without `by` where the twin was only offered; the `word` line says `by: "twin"` (`decidedBy` asks it first after `pick` and `typed`). On the PC `RecordedFacts` reads the field (absent in older files), `ruleOf` gives `withMarkedTwins()` from 0.23.0, and under such a rule the replay writes the recorded twin that has a `by`, before every other rule: the word before and the table are not in a case, so the keyboard's recorded answer is the fact, as its own correction is. `RecordingReader` counts `by: "twin"` as a correction.

- [ ] **Step 1: Write the failing tests:** `RecordingLinesTest`: the field with and without `by`, absent without a twin; `decidedBy` says `twin`. `ReplayTest`: a 0.23.0 session whose line has a written twin is written so and counted `byTwin`; the same line under 0.22.0's rule is not; an offered twin writes nothing; a file without the field reads as before; `ruleOf("0.23.0-recording").markedTwins` and not `ruleOf("0.22.0")`.
- [ ] **Step 2: Run** the two classes. Expected: fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :cli:test`, the recorder's test classes, and `suffix-engine/replay.sh` on the recordings. Expected: tests pass; the replay report as before the package but for timings (no recording is of 0.23.0).
- [ ] **Step 5: Commit** (`feat: the recording names the twin, and the replay reads it`).

### Task 7: The emulator, the version and its texts

**Files:**
- Create: `suffix-engine/emulator/twin-list.txt`, `fastlane/metadata/android/en-US/changelogs/38.txt`, `fastlane/metadata/android/tr-TR/changelogs/38.txt`
- Modify: `suffix-engine/emulator/sweep.py` (the new list), `suffix-engine/emulator/baseline/*` (through `sweep.py accept` only), `app/build.gradle.kts` (`versionCode = 38`, `versionName = "0.23.0"`), `CHANGELOG.md` (`## 0.23.0`), `README.md`, `docs/wp36-notes.md`, the design (7.31 "Set in the build", the table of section 10, the state line, the "Later" line)

- [ ] **Step 1: Write `twin-list.txt`** as 7.31 lists it: the five test sentences of 2026-12-28 typed plain; the 50 most common plain spellings of the bench report, each behind a word that speaks for the marked word and behind one that speaks for the plain one; a Swedish sentence first in a box left in Turkish and in one left in English; Turkish and English sentences with `da`, `var`, `han`, `sana`, `para`, `a`, `at`, and the bar at each key of `sana`; an English sentence that begins with `A` right behind a Swedish one; a twin taken back and typed again; a tap on the offer; the Swedish layout.
- [ ] **Step 2: The baseline with 0.22.0.** The released APK types the new list (`sweep.py run`, `ANDROID_SERIAL` pinned, output outside the repository); its lines are accepted as the list's baseline. From them: which common plain spellings that are no word 0.22.0 leaves (the non-goal's question), into the notes.
- [ ] **Step 3: Build the signed release APK** of the branch as `docs/wp29-notes.md` says, and run the whole sweep. Expected: every old line as its baseline; in the new list the lines 7.31 says change. Each differing line is read and written into the notes with its reason; then `sweep.py accept`, and `test_sweep.py` passes.
- [ ] **Step 4: Time per key** on the emulator for a word with four `a` in a Swedish sentence, into the notes.
- [ ] **Step 5: Version, changelog, the two news files, the README paragraph, the notes, the design's "Set in the build", row 36 and the state line.** The changelog names the price as 7.31 has it (about 4 right plain words changed per 1,000 words of Swedish text, one backspace takes it back) and what is not built (the first word of a box, `ö` from `o`).
- [ ] **Step 6: Commit** (`test:` for the list and baseline, `chore: version 0.23.0, with its news and notes`).
- [ ] **Step 7: One independent review of the whole branch** against section 7.31 and this plan's Review Focus; its findings are fixed with tests or written into the notes as deferred. Then stop: merge, push and tag are the owner's word.
