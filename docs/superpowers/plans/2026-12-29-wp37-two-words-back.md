# Package 37: the bar looks two words back. Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Behind two words that begin a common phrase the bar shows the phrase's next word (`have a nice` → `day`), in the middle place where it follows them often enough, and the one guess while a word is typed uses two words before (`as soon as` + `p` → `possible`).

**Architecture:** Each language's table of word pairs (`*.next`, design 7.21) gets a second level in the same file: for two words in a row, the words that follow, each with its share. The engine (`NextWords`, `NextWordGuesses`, `NextWordBar`, plain Kotlin) asks the two words first and fills up with the pairs; a guess from the second level whose share reaches `NextWordBar.STRONG_SHARE` takes the first place before a word. The builder tool counts the triples in the text it counts the pairs in. The bench (`cli next`, a new `cli phrases`) replays the recordings and a list of 70 phrases through that code and sets the share by a rule; that proof is a gate before the keyboard is touched.

**Tech Stack:** Kotlin in `suffix-engine/engine`, `suffix-engine/model-builder` and `suffix-engine/cli` (JUnit through `kotlin("test")`; `. ./env.sh` for the JDK), Kotlin and Java in `app/` (Robolectric: `SuggestTest`, `InputLogicTest`, `io.github.kadirhas.eklemeli.*`), the emulator scripts under `suffix-engine/emulator/`.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.33 (with 7.21 for the table and the bar's sharing, 7.19 and 7.30 for the bar behind a tapped form).

## Global Constraints

- A guess is only shown: the space never writes it, and no correction, fix or offer loses its place to it. Typed text comes out as with 0.23.1.
- The pairs of every table are those of 0.23.1's file with the same weights (`NextWords.weight` answers the same; 7.31 leans on it).
- What is never a guess, on both levels: a name, a word HeliBoard holds back while "Block offensive words" is on, a word the keyboard does not know, the word before itself. Such a word may be one of the two words before.
- The table is chosen as today, by the sentence's language and the one word before. In it the two words are asked first, the pairs' words follow.
- The move to the first place happens only before a word, only for a guess of the second level, never behind a tapped form that has longer forms, never for a pair's guess. The share is not under 30%.
- While a word is typed a pair of HeliBoard's for the word before still comes first, then the table.
- The three tables together are at most 4,000,000 bytes larger than 0.23.1's (5,250,559 bytes together).
- A question to the table costs under a millisecond per key; tables are mapped, never copied into memory on the phone.
- No new setting. Table guesses follow "Next-word suggestions"; with the suffix bar off the bar is stock HeliBoard's.
- Share on one byte: `NextWords.SHARE_FULL = 200` is "every time"; a share is `times the three words stood in a row / times the two words before stood in a row`.
- Version 0.24.0, version code 40. A news file per version in English and Turkish (`fastlane/metadata/android/*/changelogs/40.txt`); the Turkish is written as Turkish with "siz", not translated, and is shown to the owner in the report.
- Recordings and the text collections stay outside the repository; reports print counts, and words only from the phrase files and the tables. Nothing about a person, an employer or an app's name goes into the repository.
- Test classes are run one by one (`--tests`). `insertLetterIntoWordHangulFails` is HeliBoard's known failure.
- One emulator at a time (`pgrep -a qemu-system` first, `ANDROID_SERIAL` pinned).
- No merge into `main`, no push, no tag: the owner's word is needed for each. Work continues on the local branch `wp37-two-words-back`.

## Review Focus

1. The second word back cannot be read: the 48 characters the keyboard gets are used up, a number or an `@` stands there, or the field gives no text. Expected: the pairs answer as in 0.23.1, no crash. Tests in Tasks 2 and 7.
2. A strong guess that is already HeliBoard's first or second guess, or a fill word. Expected: three different words, the guess first, nothing twice. Tests in Tasks 3 and 7.
3. A table of 0.23.1's version, or one cut short inside the second level. Expected: refused when opened, the pack still loads, the bar is HeliBoard's. Tests in Tasks 2 and 7.
4. The best follower of two words is a word the keyboard holds back or does not know. Expected: the next follower is the guess and its own share decides whether it is strong. Test in Task 3.
5. Capitals and marks in the two words before: a sentence's first word with its capital (`Thank you so`), a comma between the two words, Turkish `İ`/`I`. Expected: found as in small letters by the table's language. Tests in Tasks 2 and 3.

---

### Task 1: The pairs of 0.23.1, written down

Done first, while the reader still opens 0.23.1's files.

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/NextWords.kt`, `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt`
- Create: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/ShippedTablesTest.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NextWordsTest.kt`

**Interfaces (produced):**

```kotlin
// NextWords: for the PC, not for a key press
fun pairs(): Sequence<Triple<String, String, Int>>   // every pair as (word before, next word, weight), words in the table's small letters, Sentences.START as before for a sentence's start; in the file's order
```

`cli next-dump <table>` prints one line per pair, `before<TAB>next<TAB>weight`, sorted by the line's text, `<s>` for the start of a sentence.

- [ ] **Step 1: Write the failing test** `NextWordsTest.everyPairIsWalked`: a table of three pairs and a sentence start gives exactly those four triples with their weights.
- [ ] **Step 2: Run** `./gradlew :engine:test --tests 'suffixchain.engine.NextWordsTest'`. Expected: compile failure.
- [ ] **Step 3: Implement** `pairs()` and the `next-dump` command (with its line in the usage text).
- [ ] **Step 4: Write `ShippedTablesTest`:** for `tr`, `en` and `sv` the SHA-256 of the dump of `app/src/main/assets/suffixchain/<lang>.next` equals a constant in the test. Fill the three constants from `cli next-dump` run on the shipped tables now. Run `./gradlew :cli:test --tests 'suffixchain.cli.ShippedTablesTest'`. Expected: pass.
- [ ] **Step 5: Commit** (`test: the pairs of 0.23.1's tables are pinned`).

### Task 2: The table's second level, and the two words before

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/NextWords.kt` (reader and `NextWordsWriter`), `Sentences.kt`, `app/src/main/assets/suffixchain/{tr,en,sv}.next` (re-packed, pairs only), `app/src/test/java/io/github/kadirhas/eklemeli/TestPack.kt` (`nextWords`, `nextWordsBytes` take `twoWords`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NextWordsTest.kt`, `SentencesTest.kt`

**Interfaces (produced):**

```kotlin
/** Two words in a row and what follows them: [times] how often the two stood in a row, [followers] next words in small letters with how often each followed. */
class TwoWords(val twoBack: String, val before: String, val times: Long, val followers: List<Pair<String, Long>>)

// NextWords (file version 3)
val twoCount: Int                      // two-word entries
val tripleCount: Int                   // their followers in all
fun afterTwo(twoBack: String, before: String, limit: Int, letters: String = "", heldBack: Boolean = false): List<String>   // as after(); empty where the table lacks the two words
fun share(twoBack: String, before: String, next: String): Int   // 0..SHARE_FULL; 0 where the table lacks any of it
fun followers(): Set<String>           // now of both levels
companion: const val SHARE_FULL = 200; internal const val VERSION = 3

// NextWordsWriter
fun write(language: String, followers: Map<String, List<Pair<String, Long>>>, shown: Map<String, String>, out: OutputStream,
          heldBack: Set<String> = emptySet(), twoWords: List<TwoWords> = emptyList())
internal fun share(count: Long, times: Long): Int   // min(SHARE_FULL, round(200.0 * count / times)); 0 for times <= 0

// Sentences
/** [word] as wordBefore gives it; [twoBack] the word before it in the same sentence, START where [word] is the sentence's first word, null where it cannot be told or [word] is START. */
class Before(val word: String, val twoBack: String?)
fun before(text: CharSequence): Before?          // null where wordBefore(text) is null
fun wordBefore(text: CharSequence): String?      // = before(text)?.word, behaviour unchanged
```

The file: everything of version 2, then the number of two-word entries C; C rows of 12 bytes sorted by (first number, second number): the number of `twoBack` (N for the start of a sentence), the number of `before`, and where its followers begin; one more number, the followers in all; then the followers, 4 bytes each: three for the next word's number, one for its share. A two-word entry has at least one follower, most frequent first (ties by the word's number). `twoBack` may be `Sentences.START`, `before` never. Every number is checked in `open` as the pairs' are; words of the second level get numbers like any other word. `twoBack` and `before` are found in any capitals, lowered by the table's language.

`Sentences.before`: the second word back is read by the rules of the first: skipped characters between words, a sentence end or the text's start gives `START`, a digit gives null, a word that touches a digit, `@`, `_` or `/` gives null.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// NextWordsTest
@Test fun twoWordsAreFollowedByTheirOwnWords()        // ("have","a") -> to; ("a","nice") times 100 -> day 60, guy 25: afterTwo("a","nice",3) == [day, guy]; share == 120 and 50
@Test fun twoWordsTheTableLacksGiveNothingAndAShareOfZero()
@Test fun theStartOfASentenceIsAFirstWord()            // TwoWords(Sentences.START, "kusura", 10, [bakma to 6]): afterTwo(START, "Kusura", 1) == [bakma]
@Test fun twoWordsAreFoundInAnyCapitalsByTheTablesLanguage()   // tr: ("İYİ","Kİ"), en: ("Thank","YOU")
@Test fun typedLettersNarrowTheSecondLevel()           // letters "g" -> only guy; a follower equal to the letters is left out
@Test fun aHeldBackFollowerComesOnlyWhereAsked()
@Test fun aHeldBackWordAsOneOfTheTwoWordsIsAnsweredLikeAnyOther()
@Test fun aShownSpellingIsKeptOnTheSecondLevel()       // en ("as","soon") -> "I" shown with its capital
@Test fun aShareIsCappedAtFull()                       // count 7 of times 5 -> 200
@Test fun aTableWithoutASecondLevelAnswersItsPairsAsBefore()
@Test fun aFileOfVersionTwoIsRefused()
@Test fun aFileCutInsideTheSecondLevelIsRefused()      // every cut length between the pairs' end and the file's end
@Test fun aTwoWordEntryOutOfOrderOrWithoutFollowersIsRefused()
@Test fun followersNamesBothLevels()
// SentencesTest
@Test fun theSecondWordBack() {
    assertEquals("soon", Sentences.before("as soon as ")!!.twoBack)
    assertEquals("nice", Sentences.before("have a nice, day ")!!.twoBack)          // across a comma
    assertEquals(Sentences.START, Sentences.before("Done. Thank ")!!.twoBack)       // the sentence's first word
    assertEquals(Sentences.START, Sentences.before("thank ")!!.twoBack)             // the text's start
    assertNull(Sentences.before("in 2024 we ")!!.twoBack)                           // a number between
    assertNull(Sentences.before("0nd then ")!!.twoBack)                             // a word that touches a digit
    assertNull(Sentences.before("a@b then ")!!.twoBack)
    assertNull(Sentences.before("Done. ")!!.twoBack)                                // word is START
    assertNull(Sentences.before("win10 "))                                          // as wordBefore
}
```
- [ ] **Step 2: Run** the two classes. Expected: compile failure.
- [ ] **Step 3: Implement** reader, writer and `Sentences.before`. `afterTwo` and `share` are a binary search over the rows and a walk along one entry's followers.
- [ ] **Step 4: Re-pack the three shipped tables** from the kept counts with the unchanged limits: `suffix-engine/build-next-words.sh <text folder> 20 100` (the counts in `suffix-engine/data/next/` are there, so no text is read). Run `./gradlew :engine:test :cli:test`. Expected: all pass, `ShippedTablesTest` with the constants of Task 1, `HeldBackTest` as before. If the kept counts are missing, stop and say so; do not count the pairs anew.
- [ ] **Step 5: Run** the app's `SuffixChainTest` and `SuffixBarTest`. Expected: pass (the tables load as version 3).
- [ ] **Step 6: Commit** (`feat(engine): a second level in the table of word pairs, and the two words before`).

### Task 3: Which words are guessed, and the strong guess's place

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/NextWordGuesses.kt`, `NextWordBar.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/NextWordGuessesTest.kt`, `NextWordBarTest.kt`

**Interfaces:**
- Consumes: `NextWords.afterTwo`, `NextWords.share`, `TwoWords`.
- Produces:

```kotlin
// NextWordGuesses
/** [fromTwo]: how many of [words], at the front, come from the two words before; [share]: the share of words[0] where it is one of them, else 0. */
class Answer(val language: String, val words: List<String>, val fromTwo: Int = 0, val share: Int = 0)
fun after(language: String, others: List<String>, before: String?, letters: String = "", limit: Int = 3, otherTables: Boolean = true,
          heldBack: Boolean = false, twoBack: String? = null, known: (word: String, language: String) -> Boolean): Answer?

// NextWordBar
const val STRONG_SHARE = 100            // half the time; set anew in Task 6 from the bench
fun strong(fromTwo: Int, share: Int, least: Int = STRONG_SHARE): Boolean = fromTwo > 0 && share >= least
fun <T> beforeWord(stock: List<T>, table: List<T>, word: (T) -> String, strong: Boolean = false): List<T>
```

`after`: the table is chosen exactly as today (by `before`). With a `twoBack` that is not null, `ASKED` words of `afterTwo(twoBack, before, …)` come first, then `ASKED` of `after(before, …)`, no word twice (the same in the table's small letters), then the two tests of today (not the word before, `known`), then `limit`. With `before == Sentences.START` the second level is not asked. `beforeWord` with `strong`: the first of `table` stands first and the bar built without `strong` follows it, no word twice.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// NextWordGuessesTest (tables with TwoWords)
@Test fun theTwoWordsAnswerFirstAndThePairsFillUp()     // pairs nice -> [to, and, of]; two (a,nice) -> [day, guy]: words == [day, guy, to], fromTwo == 2, share == share of day
@Test fun aWordOfBothLevelsStandsOnce()
@Test fun withoutASecondWordBackThePairsAnswerAsBefore() // twoBack null: words, fromTwo == 0, share == 0
@Test fun twoWordsTheTableLacksLeaveThePairs()
@Test fun aHeldBackOrUnknownBestFollowerLeavesTheNextWithItsOwnShare()   // best 70% held back, second 20%: words[0] is the second, share == 40
@Test fun theWordBeforeItselfIsNoGuessOnTheSecondLevel()
@Test fun typedLettersAskBothLevels()                    // (as,soon,as)->[i, possible], letters "p" -> [possible], fromTwo == 1
@Test fun theStartOfASentenceAsksNoSecondLevel()
@Test fun aFirstWordIsAskedWithTheSentencesStart()       // twoBack == START
@Test fun anotherLanguagesTableAnswersWithItsOwnTwoWords()
@Test fun capitalsInTheTwoWordsBeforeAreFound()          // "Thank", "You"
// NextWordBarTest
@Test fun aStrongGuessStandsFirstBeforeTwoStockGuesses()  // stock [a, b, c], table [x, y], strong: [x, a, b, c, y]
@Test fun aStrongGuessThatIsTheSecondStockGuessMovesFirst() // stock [a, x, c], table [x, y]: [x, a, y, c]
@Test fun aStrongGuessWithoutStockIsFirstAsBefore()
@Test fun aGuessThatIsNotStrongKeepsTheThirdPlace()       // == today's beforeWord
@Test fun strongNeedsAGuessOfTheSecondLevelAndTheShare()  // strong(0, 200) false; strong(1, 99) false; strong(1, 100) true; strong(1, 60, least = 60) true
```
- [ ] **Step 2: Run** the two classes. Expected: compile failure.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :engine:test`. Expected: all pass.
- [ ] **Step 5: Commit** (`feat(engine): guesses from two words before, and a strong one's place`).

### Task 4: The builder tool counts triples

**Files:**
- Modify: `suffix-engine/model-builder/src/main/kotlin/suffixchain/builder/NextWordsTool.kt`, `suffix-engine/build-next-words.sh`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/HeldBackTest.kt` (only if it needs the new `followers()`)
- Test: `suffix-engine/model-builder/src/test/kotlin/suffixchain/builder/NextWordsToolTest.kt`

**Interfaces:**
- Consumes: `TwoWords`, `NextWordsWriter.write(…, twoWords)`.
- Produces:

```kotlin
class ThreeWords(val twoBack: String, val before: String, val next: String, val count: Long)   // small letters; twoBack may be Sentences.START
class Counted(val pairs: List<Triple<String, String, Long>>, val names: Set<String>, val words: Long, val triples: List<ThreeWords>)
fun count(lines: () -> Sequence<String>, language: String, maxWords: Long, minCount: Int, minTriples: Int = 0): Counted   // 0: no triples
fun twoWords(language: String, triples: Sequence<ThreeWords>, pairCount: (String, String) -> Long?, names: Set<String>,
             minCount: Int, keepNames: Boolean): List<TwoWords>
```

`next-count` gets `--triples-out <tsv>` and `--min-triples N` (default 50): lines `twoBack<TAB>before<TAB>next<TAB>count`, `<s>` for a sentence's start. `next-pack` gets `--triples <tsv>` and `--min-triples N` (default 50); without `--triples` the table has no second level.

Counting: a triple is three numbers in a row of the text's stream, the first a word or a sentence's start, the other two words, none of them rare; the same rules as the pairs. One `LongArray` of keys (`(a * V + b) * V + c`), sorted, runs counted; the pairs' arrays are let go before it is made. `twoWords`: a triple under `minCount` is left out; a follower that is a name and not a shown word is left out unless `keepNames`; `times` is `pairCount(twoBack, before)` from the pairs' file (all pairs seen 20 times, before any limit), and an entry whose two words have no such count is left out; an entry without followers is left out.

`build-next-words.sh <text folder> [seen at least] [at most per word] [out folder] [a triple seen at least]`: where `data/next/<lang>.triples.tsv` is missing, `next-count` reads the text with `--triples-out` and `--min-triples 50`, writing the pairs and names to `*.again` files; the sorted pairs and names must equal the kept ones (`cmp`), else the script stops with a message, and the `.again` files are removed. The fifth argument (default 50 until Task 6 sets it) goes to `next-pack --min-triples`.

- [ ] **Step 1: Write the failing tests** (a text of a few lines, `minCount` 1 or 2):

```kotlin
@Test fun triplesAreCountedInsideASentenceAndAcrossAComma()
@Test fun aSentencesFirstTwoWordsFollowItsStart()          // "<s> thank you"
@Test fun noTripleCrossesASentenceEndOrARareWord()
@Test fun withoutMinTriplesNoTripleIsCountedAndThePairsAreAsBefore()
@Test fun twoWordsTakeTheirTimesFromThePairsAndDropNames() // share of a follower == count / pair count; a name struck, kept with keepNames; "i" kept for en
@Test fun aTripleUnderTheLimitAndAnEntryLeftEmptyAreDropped()
@Test fun aPackedTableAnswersTheTwoWords()                  // count -> twoWords -> NextWordsWriter -> NextWords.afterTwo
```
- [ ] **Step 2: Run** `./gradlew :model-builder:test --tests 'suffixchain.builder.NextWordsToolTest'`. Expected: compile failure.
- [ ] **Step 3: Implement** the tool and the script.
- [ ] **Step 4: Build the tables twice,** outside the assets: `./build-next-words.sh <text folder> 20 100 data/next/seen50 50` and `… data/next/seen100 100` (the first run reads each text once, about 15 minutes a language; `JAVA_OPTS=-Xmx6g` if the heap is short). Expected: the script's `cmp` passes for the three languages; `cli next-dump` of each new table has the SHA-256 of Task 1; the six files' sizes are written down (the count expected about 3.7 MB more for 50 and 1.7 MB more for 100, over the three languages).
- [ ] **Step 5: Run** `HeldBackTest` against each folder's tables (as it runs against the assets), so that no follower of the second level lacks its mark. Expected: pass.
- [ ] **Step 6: Commit** (`feat(builder): triples counted beside the pairs, and packed as the table's second level`).

### Task 5: The bench: the recordings and the phrases

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/NextPlaces.kt`, `NextReport.kt`, `Main.kt` (`next` options, the `phrases` command, usage), `suffix-engine/next.sh`
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/PhraseReport.kt`, `suffix-engine/phrases.sh` (`git add -f`), `suffix-engine/phrases/en.txt`, `sv.txt`, `tr.txt` (the 70 phrases of 7.33, one a line, in its order)
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/NextPlacesTest.kt`, `NextReportTest.kt`, `PhraseReportTest.kt`

**Interfaces:**
- Consumes: `NextWordGuesses.after(…, twoBack)`, `Answer.fromTwo`, `Answer.share`, `NextWordBar.beforeWord(…, strong)`, `NextWordBar.strong`.
- Produces:

```kotlin
// NextPlaces.Place: new field, the `before` of the place that `before` names; null where `before` is null or START
val twoBack: String?
// NextPlaces: a session that an earlier file already held (the same `at` of its session line) is left out, and counted in Places
// NextSetting: new fields
val twoWords: Boolean = true            // false: the pairs alone, which is 0.23.1's bar
val strongShare: Int? = NextWordBar.STRONG_SHARE   // null: never moved
val pairShare: Int? = null              // for a later decision: a pair's guess moved too, from this share, estimated from the stored weights
// NextReport: the groups are "all", "pack", "other" and, new, the sentence's language of each place ("tr", "en", "sv")
// NextReport.Row: new fields, for the moment "before the first letter"
val first: Int; val moved: Int; val movedRight: Int; val lostRight: Int   // lostRight: the entry that stood first without the move was the written word

object NextProof {
    val SHARES = listOf(60, 80, 100, 140)                      // 30%, 40%, 50%, 70%
    class Moved(val moved: Int, val right: Int, val lostRight: Int)
    class Candidate(val tables: String, val share: Int, val all: Moved, val half0: Moved, val half1: Moved)
    fun passes(c: Candidate): Boolean   // all.right >= 3 * all.lostRight && all.right > 0 && half0.right >= half0.lostRight && half1.right >= half1.lostRight
    fun choose(candidates: List<Candidate>): Candidate?        // per table folder its lowest passing share; then the lower share; then the larger all.right - all.lostRight; then the one later in the list (the tables named later)
}

object PhraseReport {
    /** [bar]: the table's three words with no guess of HeliBoard's; [first]: the phrase's last word is bar[0]; [strong]: it would also stand first before two other guesses; [pairsFirst]: first with the pairs alone. */
    class Line(val phrase: String, val bar: List<String>, val first: Boolean, val strong: Boolean, val pairsFirst: Boolean)
    fun lines(language: String, others: List<String>, phrases: List<String>, guesses: NextWordGuesses, strongShare: Int,
              known: (String, String) -> Boolean): List<Line>
}
```

`cli next` gets `--skip <file name>:<sessions>` and `--apart <file name>:<sessions>` (repeatable; `<sessions>` is `all`, `n` or `a-b`, counted from 0 in that file): skipped sessions are in no count, sessions apart get the same rows under a heading of their own and are in no other count and in no half. A session that repeats a skipped one is skipped. The halves are every other remaining session of each file, as `--half` takes them. The report's settings: "as built"; "the pairs alone (0.23.1)"; "two words, never moved"; "moved from 30%", "40%", "50%", "70%"; "a pair's guess moved too, from 50% (estimate)"; and 7.21's own rows as they are. Every `--tables` folder gets all of them. With `--proof` the report ends with the candidates (folder, share, moved, right, lost; over all and per half), the choice of `NextProof.choose`, and the proof's lines for that choice, each with "met" or "NOT met":

1. among the three, before the first letter and after one letter, all places: "as built" at the chosen share is not under "the pairs alone";
2. the same in Turkish sentences and in English sentences alone (the groups `tr` and `en`): not more than three places under; Swedish is printed without a line;
3. in the first place before the first letter, all places: not under "the pairs alone".

`cli phrases <pack> --tables <folder> --dicts <folder> [--share N] <phrases file> ...` (`phrases.sh [--tables <folder>] [--share N]` hands it the three files; the file's name is its language). A phrase's last word is the word to guess; the word before it is `before`; the one before that is `twoBack`, the sentence's start for a phrase of two words. The other two languages are `others`; `known` is the report's own (`NextReport`'s test against the lists and the pack). Printed per phrase: the bar, `first`, `strong`; per language and in all: phrases, `first`, `pairsFirst`, `strong`; and the line "at least 48 of 70 first, and in each language more than with the pairs alone: met / NOT met". Every phrase counts, also one a table cannot answer.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// NextPlacesTest
@Test fun aPlaceKnowsTheSecondWordBack()                 // "have a nice day": day has before nice, twoBack a; a sentence's second word has START; its first has null
@Test fun theSecondWordBackIsUnknownBehindANumberOrAMovedCursor()
@Test fun aSessionOfAnEarlierFileIsReadOnce()
// NextReportTest
@Test fun thePairsAloneRowIsTheOldBar()                   // twoWords = false equals the report of a table without a second level
@Test fun aStrongGuessIsCountedAsMovedRightOrAsLost()     // three made-up places: moved and right; moved while the stock's first was the word; under the share
@Test fun aGuessBehindATappedFormIsNeverMoved()
@Test fun whileTypingTheTwoWordsGuessComesBehindALearnedPair()
@Test fun skippedSessionsAreInNoCountAndSessionsApartInTheirOwn()
@Test fun theProofChoosesTheLowestShareThatPasses() {
    val m = { moved: Int, right: Int, lost: Int -> NextProof.Moved(moved, right, lost) }
    val c30 = NextProof.Candidate("seen100", 60, m(39, 13, 1), m(20, 7, 1), m(19, 6, 0))
    val c50 = NextProof.Candidate("seen100", 100, m(14, 6, 0), m(7, 3, 0), m(7, 3, 0))
    val bad = NextProof.Candidate("seen50", 60, m(48, 14, 5), m(24, 7, 2), m(24, 7, 3))    // 14 < 3 * 5
    val half = NextProof.Candidate("seen50", 80, m(30, 9, 3), m(15, 1, 2), m(15, 8, 1))    // a half with right < lost
    assertSame(c30, NextProof.choose(listOf(bad, half, c50, c30)))
    assertNull(NextProof.choose(listOf(bad, half)))
    assertFalse(NextProof.passes(NextProof.Candidate("x", 60, m(5, 0, 0), m(3, 0, 0), m(2, 0, 0))))   // nothing right
}
// PhraseReportTest (a small table with TwoWords)
@Test fun aPhrasesLastWordIsFirstAndStrong()
@Test fun aWeakLastWordIsFirstButNotStrong()
@Test fun aPhraseOfTwoWordsIsAskedBehindTheSentencesStart()
@Test fun aPhraseTheTableCannotAnswerCountsAsNotFirst()
@Test fun pairsFirstIsWhatThePairsAloneShow()
```
- [ ] **Step 2: Run** the three classes. Expected: compile failure.
- [ ] **Step 3: Implement.** The estimate for `pairShare`: the best follower's `2^(weight/10)` over the sum of that for the word's stored followers; it is named an estimate in the row's name.
- [ ] **Step 4: Run** `./gradlew :cli:test`. Expected: all pass.
- [ ] **Step 5: Commit** (`feat(bench): the next-word report reads two words back, and a report on phrases`).

### Task 6: The proof (gate)

- [ ] **Step 1: Run** `suffix-engine/next.sh --proof --tables <seen50> --tables <seen100> --skip <the file of 2026-12-25>:all --apart <the file of 2026-12-28>:9-14 <all recordings from 2026-12-06 on, oldest first>` and `suffix-engine/phrases.sh --tables <folder> --share <N>` for the chosen folder and share (and for the other folder, for the notes). Recordings and outputs stay outside the repository.
- [ ] **Step 2: Read the result against 7.33.** The choice of `NextProof.choose`; the three lines of the report; the phrases' line; the size: the chosen folder's three tables together at most 9,250,559 bytes. The counts of 7.33 (1,389 bars, 99 first, 235 among the three; 53 phrases first, 32 with the pairs alone) are what to compare with, and a clear gap to them is looked into before it is believed.
- [ ] **Step 3: If nothing passes the share's rule,** the package goes on as approach A: `STRONG_SHARE` is set above `SHARE_FULL` (the move never happens), the tables are the smaller folder's, and the owner is told with the numbers. **If only 70% passes,** it is 70%, and the owner is told. **If a line of the report, the phrases' line or the size is not met, stop:** the keyboard is not touched, the numbers go to the owner.
- [ ] **Step 4: Set what was chosen:** `NextWordBar.STRONG_SHARE`, the fifth argument's default in `build-next-words.sh`, the chosen folder's three tables into `app/src/main/assets/suffixchain/`. Run `./gradlew :engine:test :cli:test` (`ShippedTablesTest`, `HeldBackTest` on the assets). Expected: pass.
- [ ] **Step 5: Write `docs/wp37-notes.md`** (created here): the candidates' table, the choice, the lines, the phrases per language, the sizes, the row for a pair's guess, the sessions apart; and commit (`feat: the tables with their second level, and the proof of package 37`).

### Task 7: The keyboard

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`, `SuffixBar.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt`, `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`barBehindTheTapsSpace`), each change to a HeliBoard file marked `// Eklemeli`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`, `SuffixBarTest.kt`, `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`, `InputLogicTest.kt`, `TestPack.kt` (tables with `TwoWords`)

**Interfaces:**
- Consumes: `Sentences.before`, `NextWordGuesses.after(…, twoBack)`, `Answer.fromTwo`, `Answer.share`, `NextWordBar.strong`, `NextWordBar.beforeWord(…, strong)`.
- Produces:

```kotlin
// SuffixChain
val NEXT_TWO_SOURCE: Dictionary        // "suffix_chain_next_two": a guess from two words before that is a word of the pack
val NEXT_TWO_OTHER_SOURCE: Dictionary  // "suffix_chain_next_two_other"
fun wordsBefore(textBeforeCursor: CharSequence?, typed: String, ngramContext: NgramContext): Sentences.Before?
fun wordBefore(textBeforeCursor: CharSequence?, typed: String, ngramContext: NgramContext): String?   // = wordsBefore(…)?.word
fun nextWords(before: String?, letters: String = "", limit: Int = SuffixBar.SLOTS, twoBack: String? = null): NextWordGuesses.Answer?
fun isFromTable(info: SuggestedWordInfo): Boolean       // all four sources
fun isFromTwoWords(info: SuggestedWordInfo): Boolean
fun tookTheMiddle(info: SuggestedWordInfo): Boolean     // isFromTwoWords && info.mScore == SuffixBar.STRONG_SCORE
// SuffixBar
const val STRONG_SCORE = 300
fun nextWords(before: String?, capsMode: CapsMode, letters: String = "", limit: Int = SLOTS, twoBack: String? = null): List<SuggestedWordInfo>
fun beforeWord(stock: List<SuggestedWordInfo>, capsMode: CapsMode, before: Sentences.Before?): List<SuggestedWordInfo>
fun guessWhileTyping(typed: String, capsMode: CapsMode, before: Sentences.Before?, learned: List<SuggestedWordInfo>): SuggestedWordInfo?
fun barAfterAutomaticSpace(form: String, predictions: SuggestedWords, usuallyEnds: Boolean, nextWordGuesses: Boolean = true, beforeForm: String? = null): SuggestedWords
// InputLogic
public SuggestedWords barBehindTheTapsSpace(SuggestedWords predictions, boolean nextWordGuesses, @Nullable CharSequence textBeforeCursor)
```

- `wordsBefore`: from the text before the cursor as today, with `Sentences.before`; the "0" in front of a text as long as the keyboard asks for stays, so a second word back that the 48 characters cut is not told. Where today's code falls back to `ngramContext`: `word` as today, `twoBack` the sentence's start where `isNthPrevWordBeginningOfSentence(2)`, else the second previous word if it is not empty, else null. The number of characters the keyboard asks for is not changed.
- A guess among the first `answer.fromTwo` gets `NEXT_TWO_SOURCE` or `NEXT_TWO_OTHER_SOURCE` by the test that today picks between `NEXT_SOURCE` and `NEXT_OTHER_SOURCE`; wherever the code asks for those two sources (the tap's path, `isFromTable`), the new ones are their twins.
- `beforeWord`: where `NextWordBar.strong(answer.fromTwo, answer.share)`, the first guess gets the score `STRONG_SCORE` and `NextWordBar.beforeWord(…, strong = true)` builds the bar. Fill words follow as today.
- `barAfterAutomaticSpace`: the one guess is `nextWords(form, CapsMode.OFF, limit = 1, twoBack = beforeForm)`; its place does not change and it never gets `STRONG_SCORE`. `barBehindTheTapsSpace` hands over `Sentences.before(textBeforeCursor)?.takeIf { it.word is the form, capitals aside }?.twoBack`; the call that asks no table hands null.
- `Suggest.kt`: `wordBeforeOnce` becomes the two words; the twin of 7.31 keeps getting the one word.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// SuffixChainTest
@Test fun theTwoWordsBeforeAreReadFromTheText()            // "have a nice " -> (nice, a); "Have " -> (Have, START)
@Test fun aSecondWordBackCutByTheTextTheKeyboardGetsIsNotTold()   // 48 characters ending in two long words: twoBack null, word as today
@Test fun withoutTextTheTwoWordsComeFromTheNgramContext()
@Test fun aGuessFromTwoWordsBeforeHasItsOwnSource()        // isFromTwoWords, isFromTable; a pair's guess is not isFromTwoWords
@Test fun aTableOfVersionTwoIsLeftOutAndThePackStillLoads() // openTables with old bytes -> empty, no throw
// SuffixBarTest (TestPack tables: en (a, nice) -> day 60%, guy; (the, difference) -> between 34%; tr (çok, teşekkür) -> ederim 91%)
@Test fun aStrongGuessTakesTheMiddleBeforeHeliBoardsGuesses()   // stock [to, and, of]: [day, to, and]; day has STRONG_SCORE
@Test fun aStrongGuessThatHeliBoardHasSecondMovesFirstAndStandsOnce()
@Test fun aGuessUnderTheShareKeepsTheThirdPlace()          // [to, and, between]
@Test fun withoutHeliBoardsGuessesTheGuessIsFirstAndFillWordsFollow()
@Test fun withoutASecondWordBackTheBarIsThePairs()
@Test fun whileTypingALearnedPairComesBeforeTheTwoWordsGuess()
@Test fun whileTypingTheTwoWordsGuessComesBeforeThePairs()  // (soon, as) + "p" -> possible
@Test fun behindATappedFormTheGuessLooksTwoWordsBackAndKeepsItsPlace()   // çok + tapped teşekkür: ederim third, longer forms first, no STRONG_SCORE
// SuggestTest
@Test fun beforeAWordTheBarLooksTwoWordsBack()             // text "have a nice ", bigram predictions on
@Test fun withNextWordSuggestionsOffNoTableGuessIsShown()
@Test fun withTheSuffixBarOffTheBarIsHeliBoards()
// InputLogicTest
@Test fun aTappedStrongGuessIsWrittenWithItsSpaceAndNothingElseChanges()
@Test fun theSpaceBehindAShownGuessWritesTheTypedLetters()
@Test fun aTappedTurkishFormGetsItsGuessFromTheWordBeforeItToo()
```
- [ ] **Step 2: Run** the four classes one by one. Expected: compile failure.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `SuffixChainTest`, `SuffixBarTest`, `SuggestTest`, `InputLogicTest`, and the classes of 7.31 (`TwinFacts` users). Expected: pass, but for HeliBoard's known failure.
- [ ] **Step 5: Commit** (`feat: the bar looks two words back, and a strong guess takes the middle`).

### Task 8: The recording

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt` (the kind of a bar word and of a pick), `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt` (its description of the file), `NextPlaces.kt` and `RecordingReader.kt` wherever a kind `next` is asked for
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingTest.kt`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/NextPlacesTest.kt`

A bar word and a picked word from two words before are of kind `next2`; one that took the first place by the rule is `next2-first`; a pair's guess stays `next`. On the PC the two new kinds are read wherever `next` is: a table's guess, not one of HeliBoard's.

- [ ] **Step 1: Write the failing tests:** `RecordingTest`: a bar with a strong guess, a weak two-word guess and a pair's guess has the kinds `next2-first`, `next2`, `next`; a tapped strong guess's `pick` line says `next2-first`. `NextPlacesTest`: a bar line with the new kinds gives the same stock and fill entries as with `next`.
- [ ] **Step 2: Run** the two classes. Expected: fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the recorder's test classes, `./gradlew :cli:test`, and `suffix-engine/next.sh` on the recordings. Expected: tests pass; the report as in Task 6 (no recording is of 0.24.0).
- [ ] **Step 5: Commit** (`feat: the recording names a guess from two words before`).

### Task 9: The emulator, the version and its texts

**Files:**
- Create: `fastlane/metadata/android/en-US/changelogs/40.txt`, `fastlane/metadata/android/tr-TR/changelogs/40.txt`
- Modify: `app/build.gradle.kts` (`versionCode = 40`, `versionName = "0.24.0"`), `CHANGELOG.md` (`## 0.24.0`), `README.md` (the line about next-word guesses, English; the Turkish section only with the owner's reading), `suffix-engine/DATA-SOURCES.md` (the table's second level comes from the same text), `docs/wp37-notes.md`, the design (7.33 "As built", row 37 of section 10, the state line)

- [ ] **Step 1: Build the signed release APK and the recording APK** of the branch as `docs/wp29-notes.md` says. The APK's growth over 0.23.1 goes into the notes.
- [ ] **Step 2: The bar on the emulator,** with the recording APK (Turkish with English and Swedish; the recording's `bar` lines are the evidence, as in `docs/wp14-notes.md`), against 0.23.1's recording APK for the same lines:
  - an empty typing history: six phrases per language from `suffix-engine/phrases/`, among them one strong and one weak per language by the phrases report, each typed up to its last word; `as soon as` and then `p`;
  - the same English phrases again after another word was typed three times behind the same word (so that HeliBoard has guesses of its own): the strong ones first, the weak ones third;
  - `çok` typed, `teşekkür` tapped from the bar: the longer forms keep their places, `ederim` is the one guess;
  - "Next-word suggestions" off: no table guess; the suffix bar off: HeliBoard's bar; incognito: guesses as before.
  Each line's bar, with 0.23.1's beside it, goes into the notes.
- [ ] **Step 3: The emulator's lists.** `sweep.py run` with the signed APK. Expected: every line as its baseline (nothing that is written changed); `test_sweep.py` passes. A differing line is a defect to find, not a baseline to accept.
- [ ] **Step 4: Time per key:** the table's question before a word and after one letter, on the emulator or by a loop over the shipped English table on the PC, into the notes (under a millisecond).
- [ ] **Step 5: Version, changelog, the two news files, the README line, the notes, the design's "As built", row 37 and the state line.** The changelog says what the owner should expect: the gain is on common phrases, everyday typing gains little before the first letter; which share was set and what it means for `have a nice` → `day`; behind a tapped Turkish word the guess stays at the side; what is not built (three words, two words in a tap).
- [ ] **Step 6: Commit** (`chore: version 0.24.0, with its news and notes`).
- [ ] **Step 7: One independent review of the whole branch** against section 7.33 and this plan's Review Focus; its findings are fixed with tests or written into the notes as deferred. Then stop: merge, push and tag are the owner's word. The report to the owner names the share that was set, the builder's calls of 7.33 and of this plan (the share on one byte, no count of a triple in the file; the text the keyboard reads stays at 48 characters; the score that marks a moved guess; a repeated session is known by its start time), and shows the Turkish news text.
