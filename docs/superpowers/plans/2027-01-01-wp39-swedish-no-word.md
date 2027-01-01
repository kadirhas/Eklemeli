# Package 39: Swedish letters that are no word, and the pairs the table cut away. Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Plain letters that are no word and have two or more Swedish spellings with `å` or `ä` (`ater`) are written as the spelling that is meant, and the rule of 7.31 gets the pairs the Swedish table cut away.

**Architecture:** The Swedish table of word pairs gets a third part, the kept pairs, which only `NextWords.weight` reads (file version 4). The builder tool counts how often each word with a second reading stands in the text and writes a small order list, `sv.order`, that ships beside the table. `MarkedTwins.ask` gets a branch for letters that are a word nowhere: it is handed the corrector's own correction and chooses among the twins by the pair, then the order list, then the list's count. The bench (`cli twins`) proves it on public text and on the recordings before the keyboard is touched; in the keyboard the branch stands in the corrector's place in `Suggest.kt`, behind the engine's fix, the next suggestion and the short-word rule.

**Tech Stack:** Kotlin in `suffix-engine/engine`, `suffix-engine/model-builder` and `suffix-engine/cli` (JUnit through `kotlin("test")`), Kotlin and Java in `app/` (Robolectric: `SuggestTest`, `io.github.kadirhas.eklemeli.*`), shell (`build-next-words.sh`, `twins.sh`), the emulator lists under `suffix-engine/emulator/`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.34 (with 7.31 for the rule it extends, 7.21 and 7.33 for the table, 7.26 for a correction that changes no letter).

## Global Constraints

- The new branch is asked only where the keyboard's own corrector has a correction for the typed letters, that correction is one of the twins, capitals aside, and the space of 0.24.0 would write it. It never makes a correction where 0.24.0 makes none and never takes one from another rule.
- Order at the space: the rule of 7.31 first, as today; then the engine's fix, the next suggestion and the short-word rule, as today; only where none of them writes does the new branch stand in the corrector's place.
- The reading of the sentence's language is not asked for the new branch. The typed letters are no candidate there.
- The choice: the highest weight behind the word before (the 100 and the kept pairs as one table); equal, none or no word before: the order list; a twin the list lacks stands behind those it has; then the higher count in the Swedish list; then the corrector's own word.
- Nothing is remembered and nothing left alone. One backspace restores the typed letters.
- `NextWords.weight` alone reads the kept pairs. `after`, `afterTwo`, `share`, `followers`, `pairs`, `has` answer as with the tables of 0.24.0, word for word.
- File version 4 for all three tables; Turkish and English with no kept pairs; the reader takes version 4 only.
- The order list ships for Swedish only and is read only where the letters are a word of no enabled language.
- The proof's seven lines (Task 5) are a gate: if one is not met, the build stops and the owner hears the numbers. The keyboard (`app/`) is not touched before.
- Version 0.25.0, version code 41. A changelog section, a news file in English and Turkish (`fastlane/metadata/android/{en-US,tr-TR}/changelogs/41.txt`; Turkish with "siz", written as Turkish, in the voice of the earlier ones), a paragraph in the README.
- Nothing about a person, an employer or an app's name goes into the repository. Recordings and the text collections stay outside it (`/home/kadirhas/.local/share/eklemeli-recordings/`, `/home/kadirhas/.local/share/eklemeli-wp14-corpora/`); reports print counts, and words only from public text. Only scripts that print counts are run on a recording.
- Test classes of the app are run one per Gradle call (`--tests`), under a timeout. `insertLetterIntoWordHangulFails` is HeliBoard's known failure.
- One heavy job at a time on this computer (a text reading, a signed build, the emulator). One emulator at a time: `pgrep -a qemu-system` first, `ANDROID_SERIAL` pinned.
- No merge into `main`, no push, no tag: the owner's word is needed for each.

## Review Focus

1. `sv.order` missing from the assets or unreadable, or a table without kept pairs: the keyboard falls back to the list's count and then the corrector's own word; it never crashes and never writes where 0.24.0 writes nothing. Test in Task 6.
2. A first capital: `Ater` and `Förlat` from the automatic shift at the start of a sentence, a corrector's word with a capital (`Åter`), a twin the list has with a capital only. The chosen twin keeps the typed capital; the comparison with the corrector's word is capitals aside. Tests in Tasks 4 and 6.
3. A twin taken back with one backspace and the same letters typed again: written again, no mark set, the owner's table unchanged in what it leaves alone. Test in Task 6, a line in Task 7.
4. Another rule writes (the engine's fix over the corrector's twin): the bar, the offer and the recording name no twin of the new branch. Test in Task 6.
5. Correction off, a reopened word, a box that asks for no correction, and a key in mid-word where the corrector has no correction: the branch is not asked or only offers; what the space writes is 0.24.0's. Test in Task 6.

---

### Task 1: The answers of 0.24.0, saved before the reader changes

The branch is `v0.24.0` plus documents (`git diff --stat v0.24.0 HEAD` names the design only), so the working tree's tools and tables are 0.24.0's.

**Files:** none in the repository. Outputs go to `/home/kadirhas/.local/share/eklemeli-recordings/analysis/wp39/build/v0.24.0/`.

- [ ] **Step 1:** Check `git diff --stat v0.24.0 HEAD -- suffix-engine app` is empty.
- [ ] **Step 2:** Save, with the recordings in one call, oldest first, as `docs/wp37-notes.md` ran them: `suffix-engine/next.sh --proof <recordings>` → `next.out`; `suffix-engine/phrases.sh` → `phrases.out`; for `tr`, `en`, `sv`: `cli next-dump <table>` → `<language>.pairs.txt` with its `sha256sum`; `suffix-engine/twins.sh <text folder> <recordings>` → `twins.out` (about 15 minutes); `ls -l` of the three tables → `sizes.out`.
- [ ] **Step 3:** Check the saved `twins.out` against `analysis/wp39/bench-shipped.out` of the design session: the proof lines agree (11.63 wrong per 1,000).

### Task 2: The table's third part (engine)

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/NextWords.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NextWordsTest.kt`
- Modify where a test writes a table by hand or pins the version: found by the failing tests.

**Interfaces (produced):**

```kotlin
// NextWords
val keptCount: Int                                   // the pairs of the third part
fun weight(before: String, next: String): Int        // the 100 first, then the kept pairs; 0 where neither has the pair
fun isKept(before: String, next: String): Boolean    // the pair is one of the third part; for reports on the PC
internal const val VERSION = 4
// NextWordsWriter.write(..., kept: Map<String, List<Pair<String, Long>>> = emptyMap())
//   before (Sentences.START allowed) -> next words with their counts; a pair that also stands in `followers` is refused
```

The file, behind the second level: the number of kept pairs K, then K rows of 8 bytes sorted by their two numbers: the number of the word before (N for the start of a sentence), then three bytes for the next word's number and one for the weight, as a pair of the first part. The file ends there. `open` checks K, every number and the order (strictly rising, so no pair twice). A word that stands only in a kept pair gets a number like any other.

- [ ] **Step 1: Failing tests** in `NextWordsTest`:
  - `aKeptPairAnswersWeightAndNoOtherQuestion`: followers `jag -> (har 500)`, kept `jag -> (äter 40)`, `<start> -> (jaså 30)`. `weight("jag", "äter") == NextWordsWriter.weight(40)`, `weight(Sentences.START, "jaså") == NextWordsWriter.weight(30)`, `weight("Jag", "ÄTER")` the same; `after("jag", 10) == listOf("har")`; `"äter" !in followers()`; `pairs().toList()` holds one pair; `keptCount == 2`; `isKept("jag", "äter")` and `!isKept("jag", "har")`.
  - `aWordBeforeWithOnlyKeptPairsHasNoFollowers`: kept `han -> (äter 25)` alone beside another word's followers: `!has("han")`, `after("han", 3).isEmpty()`, `weight("han", "äter") > 0`.
  - `aTableWithoutKeptPairs`: `keptCount == 0`, `weight` 0 for a pair it lacks.
  - `aPairOfThe100IsNotKeptTwice`: `write` with the same pair in both throws `IllegalArgumentException`.
  - `aFileOfVersion3IsRefused`: a written table with its version byte set to 3 throws with "version 3".
  - `aKeptPartCutShortOrOutOfOrderIsRefused`: the last 4 bytes dropped; two rows swapped.
- [ ] **Step 2:** Run `./gradlew :engine:test --tests 'suffixchain.engine.NextWordsTest'` in `suffix-engine/`: the new tests fail to compile or fail.
- [ ] **Step 3:** Implement in `NextWords` and `NextWordsWriter`; the class comment describes version 4.
- [ ] **Step 4:** `./gradlew :engine:test :cli:test :model-builder:test`: pass (tests that open the shipped tables fail until Task 3 writes them; name them in the commit if any).
- [ ] **Step 5:** Commit `feat: the table of word pairs keeps pairs for the rule's questions (file version 4)`.

### Task 3: The builder tool, the order list, and the tables that ship

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/TwinOrder.kt`, `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TwinWords.kt`
- Modify: `suffix-engine/model-builder/src/main/kotlin/suffixchain/builder/NextWordsTool.kt`, `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt`, `suffix-engine/build-next-words.sh`
- Written by the build: `app/src/main/assets/suffixchain/{tr,en,sv}.next`, `app/src/main/assets/suffixchain/sv.order`; kept outside git in `suffix-engine/data/next/`: `sv.twin-words.tsv`, `sv.times.tsv`
- Test: `TwinOrderTest.kt` (engine), `NextWordsToolTest.kt` (model-builder), `TwinWordsTest.kt` (cli)

**Interfaces (produced):**

```kotlin
// engine: the order list (design 7.34). File: UTF-8, one line per plain spelling, sorted:
//   plain<TAB>most frequent marked spelling<TAB>next[<TAB>...]
class TwinOrder(private val byPlain: Map<String, List<String>>) {
    val size: Int
    fun of(plain: String): List<String>               // empty where the list lacks the plain letters
    companion object {
        val NONE: TwinOrder
        fun read(lines: Sequence<String>): TwinOrder   // IllegalArgumentException for a line with fewer than three fields,
                                                       // or a spelling that is not its plain letters with å or ä for an a
        fun lines(order: Map<String, List<String>>): List<String>
    }
}

// cli: `cli twin-words --dict <main_sv.dict> --out <tsv>`, lines plain<TAB>word<TAB>count
object TwinWords {
    class Word(val plain: String, val word: String, val count: Int)
    /** Every word of the list, in small letters and counted above 0, that shares its plain spelling with another such word. */
    fun of(swedish: Map<String, Int>): List<Word>
}

// model-builder
class Counted(..., val times: Map<String, Long>)       // for the words of `timesOf`: how often each stood in the read text
fun count(lines, language, maxWords, minCount, minTriples = 0, timesOf: Set<String> = emptySet()): Counted
fun kept(language, pairs, names, minCount, maxPerWord, keepNames, asked: Set<String>): Map<String, List<Pair<String, Long>>>
    // the pairs `table` cuts with the same arguments, whose next word is in `asked`
fun order(words: List<Triple<String, String, Int>>, times: Map<String, Long>): Map<String, List<String>>
    // (plain, word, list count): for every plain spelling that is none of its own words and has two or more:
    // its words by times, then list count, then spelling
// next-count: --times-of <twin-words tsv> --times-out <tsv: word<TAB>times>
// next-pack:  --twin-words <tsv> [--times <tsv> --order-out <file>]
```

- [ ] **Step 1: Failing tests.**
  - `TwinOrderTest`: `read` of `ater\täter\tåter` gives `of("ater") == listOf("äter", "åter")`, `of("hjalpa")` empty; `lines` then `read` gives the same; a line with two fields, and `ater\töter`, throw.
  - `TwinWordsTest`: list `har 194, här 158, hår 120, åter 146, äter 132, hjälpa 100, Åsa 50, asa 0` gives the words `har, här, hår` under `har` and `åter, äter` under `ater`; not `hjälpa`; `åsa` alone under `asa` is left out (its plain spelling is counted 0).
  - `NextWordsToolTest`: `keptPairsAreTheCutOnesOfAskedWords` (three next words behind `jag` with `maxPerWord = 2`: the third is kept only if asked; a name among them is struck; a pair under `minCount` is not kept; `table` itself answers as before); `timesAreCountedForTheAskedWords` (a text of four sentences, `timesOf = setOf("äter", "åter", "aldrig")`: the counts, 0 for a word that never stands, a word under `minCount` still counted); `theOrderGoesByTimesThenCount` (`ater`: `äter` 19445 before `åter` 2903; equal times: the higher count; `har` with `har` itself a word: no entry; one marked spelling: no entry).
- [ ] **Step 2:** Run the three test classes: fail.
- [ ] **Step 3:** Implement. In `build-next-words.sh`, for `sv` only: `cli twin-words` into `data/next/sv.twin-words.tsv`; where `data/next/sv.times.tsv` is missing, `next-count` reads the text once more with `--times-of`, and, as for the triples, the pairs and names of that reading must be the kept ones or the script stops; `next-pack` gets `--twin-words`, `--times` and `--order-out "$OUT/sv.order"`. The script's head comment says so.
- [ ] **Step 4:** Tests pass. Commit `feat: the builder tool keeps the cut-away pairs and writes the order list`.
- [ ] **Step 5: Build the tables** (one reading of the Swedish text, about 10 minutes, `JAVA_OPTS=-Xmx6g`, nothing else heavy running): `./build-next-words.sh /home/kadirhas/.local/share/eklemeli-wp14-corpora`.
- [ ] **Step 6: Proof 6 and 7, and the counts of the design.** Expected: `cli next-dump` of each new table has the SHA-256 saved in Task 1; `next.sh --proof <recordings>` and `phrases.sh` print the saved outputs, line for line (`diff`); `sv.next` has grown by at most 250,000 bytes; `tr.next` and `en.next` by 4 bytes each (the empty third part); the tool's line reports about 17,000 kept pairs behind about 3,100 asked words; `sv.order` has about 257 lines and begins its `ater`, `förlat` and `jasa` lines with `äter`, `förlåt` and `jaså`. A number far off the design's is reported to the owner before going on.
- [ ] **Step 7:** `./gradlew :engine:test :cli:test :model-builder:test` pass with the new tables. Commit the three tables and `sv.order`: `feat: the tables of word pairs in version 4, the Swedish one with its kept pairs, and the order list`.

### Task 4: The rule for letters that are a word nowhere (engine)

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/MarkedTwins.kt`, `Meant.kt` (`FixRule`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/MarkedTwinsTest.kt`

**Interfaces (produced):**

```kotlin
// FixRule
val twinsOfNoWord: Boolean = false; fun withTwinsOfNoWord(): FixRule
// MarkedTwins
enum class Step { PAIR, COUNT, ORDER }                 // ORDER: the order list, the list's count or the corrector's word chose
enum class Place(val recorded: String) { READ("read"), BEFORE("before"), CORRECTOR("corrector") }
class Facts(..., val corrector: String? = null, val order: (plain: String) -> List<String> = { emptyList() })
    // corrector: the keyboard's own correction for the typed letters where the space would write it; null where it has none
```

The branch, in `ask`: entered where `rule.twinsOfNoWord`, `facts.corrector != null`, the typed letters are a word nowhere (the `typedCount < 0` that answers null today), they have two or more twins, and the corrector's word in small letters is one of them. Where `facts.corrector` is null and no place of 7.31 holds, `ask` still answers null before any list is asked. The answer: `chosen` and `writes` the chosen twin, `place = CORRECTOR`, `step = PAIR` where one twin's weight is above every other's, else `ORDER`; `offer = null`; `second` the next twin by the same order, always. The typed letters are no candidate. Every other path of `ask` answers as today.

- [ ] **Step 1: Failing tests** in `MarkedTwinsTest`, with made-up counts (`åter` 146, `äter` 132, order `ater -> äter, åter`) and `FixRule.KEYBOARD.withMarkedTwins().withTwinsOfNoWord()`:
  - `aPairChoosesBetweenTheTwins`: behind `jag` with weight for `äter`: `äter`, `PAIR`, `CORRECTOR`, `second == "åter"`; behind `kom` with weight for `åter`: `åter`, `second == "äter"`.
  - `theOrderListWhereNoPairSpeaks`: behind a word without a pair, with equal weights, with `before == null`, and at `Sentences.START` without a pair: `äter`, `ORDER`.
  - `theStartOfASentenceIsAWordBefore`: `Sentences.START` with a weight for `åter`: `åter`, `PAIR`.
  - `theCorrectorsWordMayBeEitherTwin`: the same answer with `corrector = "åter"` and `"äter"`, and with `"Åter"` for typed `Ater`.
  - `notAskedWithoutACorrection`: `corrector = null`: null, in a sentence read as Swedish too.
  - `notAskedWhereTheCorrectionIsNoTwin`: `corrector = "after"`: null.
  - `notAskedForOneTwin`: `hjalpa` with `hjälpa` alone: null.
  - `threeTwins`: `halla` a word nowhere with `hålla`, `hälla`, `hallå`-like made-up counts and an order of all three: the first, `second` the next by the order.
  - `aTwinTheOrderListLacks`: order names one of two: that one; order empty: the higher count; equal counts: the corrector's word.
  - `theTypedCapitalIsKept`: `Ater` answers in small letters (`äter`), as every answer of `ask`; a twin the list has with a capital only counts for letters typed with a capital.
  - `aKeyboardWithOneOfTheKeys`: `lacking = "å"`: `ater` has one twin left: null.
  - `aWordOfAnotherLanguageStaysWith731`: `sag` with `otherCount` 90: the answer of 7.31 (null outside its places; its own answer inside), with and without `corrector`.
  - `theSentencesLanguageIsNotAsked`: `sentenceIsSwedish = false`, `clearlySwedish` false: the branch answers.
  - `withoutTheRuleNothingChanges`: `FixRule.KEYBOARD.withMarkedTwins()`: null.
- [ ] **Step 2:** Run `./gradlew :engine:test --tests 'suffixchain.engine.MarkedTwinsTest'`: the new tests fail.
- [ ] **Step 3:** Implement; the object's comment and `ask`'s describe the branch.
- [ ] **Step 4:** The class passes, the old tests of the class unchanged. Commit `feat: the twin rule chooses where the corrector was about to write a twin`.

### Task 5: The bench's report and the proof (gate)

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TwinReport.kt` (`TwinBench`, `TwinReport`), `TwinMain.kt` (`TwinProof`, printing), `NextPlaces.kt` and `LanguageWords.kt` (what the recordings' row needs), `suffix-engine/twins.sh`
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/TwinReportTest.kt`, `NextPlacesTest.kt` or the test class that covers `NextPlaces.written`

**Interfaces (produced):**

```kotlin
// TwinBench(swedish, table, counts, others, rule = FixRule.KEYBOARD.withMarkedTwins().withTwinsOfNoWord(), order: TwinOrder = TwinOrder.NONE)
fun isWordNowhere(plain: String): Boolean             // of no enabled language's list and not of the pack
fun corrector(plain: String): String?                 // the model of today: for letters that are a word nowhere, the marked
                                                      // spelling with the highest list count; null where there is none
fun ask(typed: String, before: String?, sentenceIsSwedish: Boolean, corrector: String? = null): MarkedTwins.Answer?
// WrittenWord / NextPlaces.Written: val by: String? (the `by` of the word's line), val tapped: Boolean,
//   val cursorInside: Boolean (a later cursor line of the same box stood inside the word's letters)
// NextPlaces.written(sessions, firstSession = 0, withTaps: Boolean = false); LanguageWords.of(sessions, firstStay = 0, withTaps = false)
// TwinProof: WRONG = 9.5, CHANGED = 4.0, NO_WORD_TODAY_FROM = 1.0, NO_WORD_TODAY_TO = 1.5, NO_WORD_WRONG = 0.3; the rest as today
// cli twins ... [--case <plain letters>]   recordings only: the cases with these typed letters get a line of their own
```

What the report adds:

- *Swedish text.* Letters that are a word nowhere with two or more twins, asked with `corrector(plain)`: per 1,000 words how often, wrong under the model of today, wrong under the rule; the 25 spellings with the most wrong words under the rule. The 25 most frequent `word before, plain letters -> twin` that a kept pair decided right (`NextWords.isKept`), for the emulator's ten lines. Prefixes of a word are asked without a corrector, as today.
- *The recordings.* A case: a `word` line whose `by` is `heliboard`, whose typed letters are a word nowhere with two or more twins, and whose written word is one of them. Counted: the cases; those the rule writes as another twin; of those, how many times that twin stood there in the end, how many were a kept word (a kept word changed), how many cannot be followed (`cursorInside`). "In the end": the written word if it was kept; else the kept word typed or tapped right after it in the same stay. With `--case`, the same four counts for those letters alone, and how often the rule writes the spelling first in the order list for them.
- *Proof lines*, numbered as in 7.34: 1 (the words of 7.31: at most 9.5 wrong, at most 4.0 right plain words changed, today 95 to 115), 2 (no-word letters: the model of today 1.0 to 1.5, the rule at most 0.3), 3 (Turkish and English text: at most 0.05 written as a twin), 4 (the recordings: at most 2 kept Turkish or English words changed; the cases; not more kept words changed than words made what stood in the end), 5 (the bar: an offer at a complete Swedish word at most 100 per 1,000; a twin at a key of at most 1 Turkish or English word in 1,000).

- [ ] **Step 1: Failing tests.**
  - `TwinReportTest.lettersThatAreNoWordAreCountedWithTheCorrectorsModel`: a made-up list and table, three sentences: the new counters (how often, wrong today, wrong under the rule) and the spelling's row.
  - `TwinReportTest.aKeptPairThatDecidesIsNamed`.
  - `TwinReportTest.theRecordingsCasesFollowATakenBackWordToATap`: word lines made by hand: a case taken back and tapped as the other twin (ended), a case kept (a kept word changed), a case with `cursorInside` (on its own), a word the corrector wrote that is no twin (no case), a word with `by: pick` (no case).
  - `NextPlaces`: `aTappedWordIsListedOnlyWithTaps` (without `withTaps` the list is today's), `theWordsLineNamesWhoDecided`, `aCursorInsideAWordIsNoted` (a cursor line whose text before ends with a part of the word and whose text after begins with the rest).
- [ ] **Step 2:** Run the classes: fail.
- [ ] **Step 3:** Implement. `twins.sh` reads `sv.order` from the tables' folder (`TwinMain`: beside `sv.next`; a folder without it is asked with an empty list and says so in the head line) and passes `--case` through.
- [ ] **Step 4:** Tests pass; `./gradlew :cli:test` passes. Commit `feat: the twin report counts the letters that are no word and the recordings' cases`.
- [ ] **Step 5: The proof.** `./twins.sh /home/kadirhas/.local/share/eklemeli-wp14-corpora --case ater <recordings, oldest first>`, output to `/home/kadirhas/.local/share/eklemeli-recordings/analysis/wp39/build/twins-0.25.0.out`. Expected: every proof line says `met`; the `--case` line says 5 cases, 5 written as the `ä` spelling, at least 4 of them what stood there in the end. Proof 6 and 7 are Task 3's.
- [ ] **Step 6: Gate.** One line `NOT met`, or the five cases not found: stop, report the numbers to the owner, touch nothing in `app/`. All met: write the numbers into `docs/wp39-notes.md` (new file: the proof's table, the design's numbers beside them) and commit `docs: the proof of 7.34 on the bench`.

### Task 6: The keyboard

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`, `SuffixBar.kt`, `KeyboardPicture.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt`
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingLines.kt` (comments: the third value), `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Replay.kt` (`ruleOf`, `outcome`), `ReplayCases.kt` and `RecordingFile.kt` (comments and the message that names the values)
- Test: `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`, `RecordingLinesTest.kt`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/ReplayTest.kt`, `RecordingFileTest.kt`

**Interfaces (consumed):** Task 2 (`NextWords.weight`), Task 3 (`TwinOrder.read`, the asset `suffixchain/sv.order`), Task 4 (`Facts.corrector`, `Facts.order`, `Place.CORRECTOR`, `withTwinsOfNoWord`).

**Interfaces (produced):**

```kotlin
// SuffixChain
fun markedTwin(typed: String, before: String?, corrector: String? = null): MarkedTwins.Answer?
    // the order list is read once with the tables from `suffixchain/sv.order`; missing or unreadable: TwinOrder.NONE and one log line
// SuffixBar
fun twin(typed: String, capsMode: CapsMode, before: String?, spaceMayWrite: Boolean, corrector: String? = null): TwinEntries?
    // place CORRECTOR: fix = the chosen twin where the space may write, offer = the next twin; where it may not:
    // fix = null, offer = the chosen twin, or the next one where the chosen twin is the corrector's own word
// KeyboardPicture: the rule ends .withMarkedTwins().withTwinsOfNoWord()
// Replay.ruleOf: 0.25.0 and later -> withTwinsOfNoWord(); a recorded twin with by "corrector" is written only under that rule
```

In `Suggest.kt`: the corrector's word handed in is the first suggestion where `respelled` holds (the keyboard's own correction stands and changes no letter), else null. An answer of place `CORRECTOR` does not hold the engine's fix, the next suggestion or the short-word rule back. Where one of them writes, the twin is dropped: bar, offer and recording are that rule's. Where none writes: if the chosen twin is another word than the corrector's, capitals aside, it is the space's fix, behind the others in `spaceFix`; if it is the corrector's own word, nothing is added and the corrector writes as in 0.24.0. In both cases the bar's offer is the next twin. The recording's `twin` names the chosen twin, with `by: corrector` where the space will write it.

- [ ] **Step 1: Failing tests.**
  - `SuggestTest`: `theRuleWritesInPlaceOfTheCorrectorsTwin` (`ater`, the corrector's `åter`, the order list says `äter`: the space writes `äter`, `åter` has the third place, the typed letters stand beside the middle); `theCorrectorsOwnTwinIsWrittenByTheCorrector` (order says `åter`: the suggested words are 0.24.0's but for `äter` in the third place); `aWordTheCorrectorLeavesStays` (no auto-correction: nothing asked, the list is 0.24.0's); `theEnginesFixStillWins` (an engine fix that may be written: it is written, no twin on the bar); `withCorrectionOffTheTwinIsOnlyOffered`; `theFirstWordOfABoxInATurkishSentence` (`Förlat` with the reading Turkish: written as `Förlåt`); `aTakenBackTwinIsWrittenAgain`; `theRuleOf731IsAskedFirstForAWord` (`nar` unchanged from today's test).
  - `SuffixChainTest`: `theOrderListIsRead`, `withoutAnOrderListTheCountDecides`, `anUnreadableOrderListIsNoList`.
  - `RecordingLinesTest`: an engine line with `twin` and `by: corrector`; the word's line says `by: twin`.
  - `ReplayTest`: a recorded twin with `by: corrector` is written under the rule of 0.25.0 and not under that of 0.24.0; `ruleOf("0.25.0-recording").twinsOfNoWord`, `!ruleOf("0.24.0").twinsOfNoWord`. `RecordingFileTest`: `corrector` is a value of `by`, `other` is refused.
- [ ] **Step 2:** Run each class by itself: the new tests fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Pass, one class per call: `SuggestTest`, `SuffixChainTest`, `RecordingLinesTest`, `InputLogicTest`, `io.github.kadirhas.eklemeli.*`; `./gradlew :engine:test :cli:test :model-builder:test` in `suffix-engine/`.
- [ ] **Step 5:** Commit `feat: letters that are no word are written as the twin that is meant (design 7.34)`.

### Task 7: The emulator

**Files:**
- Modify: `suffix-engine/emulator/twin-list.txt` (new lines), the sweep's baselines under `suffix-engine/emulator/` as `sweep.py accept` writes them
- Outputs outside the repository: `/home/kadirhas/.local/share/eklemeli-wp39-emulator/`

- [ ] **Step 1:** The new lines, in the list's own form: the 15 most frequent no-word spellings of the bench's report, each behind a word that speaks for one spelling, behind a word that speaks for the other, and as the first word of a sentence; `Förlat` and `Jasa` as the first word of a box left in Turkish and of one left in English; `ater` taken back with a backspace and typed again; a tap on the third place; ten lines with words of 7.31 behind a word whose pair 0.24.0's table cut away, from the report's list.
- [ ] **Step 2:** The baseline: the new lines typed with the signed 0.24.0 release (`/home/kadirhas/.local/share/eklemeli-wp37-emulator/apk-0.24.0-final/`), kept as the run of 0.24.0.
- [ ] **Step 3:** Signed release and recording APKs of the branch (version 0.25.0 from Task 8's bump, so do that bump first), `.github/check-apks.sh` passes.
- [ ] **Step 4:** The new lines with 0.25.0. Expected: each line as meant or explained in the notes; the engine's fix over a corrector's twin counted (the price named in 7.34).
- [ ] **Step 5:** The whole sweep with 0.25.0 (`sweep.py run <release apk> --out <folder>`, about 2.5 hours, nothing else heavy). Expected: every older line as its baseline, or a Swedish line changed as meant (a kept pair); a line that differs is typed again before it is called a change. `sweep.py accept` for the meant ones; commit `test: the emulator's lists for 7.34, typed with 0.24.0 and 0.25.0`.

### Task 8: Version and documents

**Files:** `app/build.gradle.kts` (0.25.0, 41), `CHANGELOG.md` (`## 0.25.0`), `fastlane/metadata/android/en-US/changelogs/41.txt`, `fastlane/metadata/android/tr-TR/changelogs/41.txt`, `README.md` (a paragraph under "What it does today" and the status line), `docs/wp39-notes.md`, the design (7.34 "Set in the build", the work packages' row, the "Later" list), `suffix-engine/DATA-SOURCES.md` where it names the tables' sizes or checksums.

- [ ] **Step 1:** The bump and the texts. The Turkish news text from the facts, not from the English sentence.
- [ ] **Step 2:** `tools/site/test_site.py` and the checks that ask for a news file per version pass.
- [ ] **Step 3:** Commit `chore: version 0.25.0`.

### Task 9: One independent review of the whole branch

- [ ] **Step 1:** A fresh reviewer gets the design section, this plan and the diff `v0.24.0..HEAD`, with the Review Focus above; no summary of mine.
- [ ] **Step 2:** Each finding is checked against the code before it is fixed or answered; fixes with tests; deferred minors go into `docs/wp39-notes.md`.
- [ ] **Step 3:** After fixes: the engine, cli and builder tests, the app's classes of Task 6, the proof again where the rule or the tables changed, the affected emulator list again where the keyboard changed.
- [ ] **Step 4:** Report to the owner: the proof's numbers, the emulator's lines, my calls beyond the design, the Turkish news text quoted, what is open. Merge, push and release wait for their word.
