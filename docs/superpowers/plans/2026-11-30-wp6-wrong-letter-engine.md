# Work package 6, engine half: forgiving a wrong letter — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The engine finds the word a mistyped word was meant as when one letter hit a neighbouring key, offers it with its continuations, names the fix the space may write, and forgets a word the user removes; the terminal shows and measures it.

**Architecture:** A `LetterSwaps` table says which letter a typed letter may have been meant as; the engine knows no layout and gets the table from outside (the terminal tools build it from the Turkish Q key positions, the keyboard half will build it from the keys on screen). `PersonalEngine.suggest` tries every one-letter swap only when the typed letters begin nothing it knows, ranks the swapped versions by how common they are, and returns them under a new source `CORRECTED` together with the complete words the space may write. A new `typos` command puts one wrong letter into each held-back word and reports what the bar and the space make of it.

**Tech stack:** Kotlin (engine and cli modules under `suffix-engine/`), Gradle, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.10 (owner's decisions and builder's calls of 2026-11-30).

## Global constraints

- The engine stays free of Android code, Zemberek, keyboard layouts and Turkish rules: JVM 11 bytecode, JDK 11 API, no dependency besides the Kotlin standard library. Which letter may stand for which arrives as a `LetterSwaps` table.
- Without a `LetterSwaps` table every answer is exactly what it is today; the app is not changed in this half.
- A correction is looked for only when the typed letters begin nothing the engine knows (pack, learned stems, the user's words), the word is not a word of another enabled language, the sentence is in the pack's language, and at least 3 letters are typed. Exactly one letter may be wrong, in any position, including the first.
- A word written at least twice (`USES_TO_TRUST`) is never corrected; a word written once still is. Undoing a fix counts as a use (the keyboard half calls `learn` for it).
- A removed word loses all its uses and has to be written twice again to come back.
- Build and test from `suffix-engine/` after `. ./env.sh`. Scripts under `suffix-engine/` are ignored by the root `.gitignore`; add them with `git add -f`.
- Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

- A correctly typed word the pack has but that nothing follows (`yapacaklar`) must not be corrected: test `aCorrectWordIsNeverCorrected` (Task 2).
- A word typed with a capital or in capitals (`Yaoacak`) is corrected like its small letters, and the suggestions come in the pack's spelling (the keyboard capitalises them): test `capitalsDoNotMatter` (Task 2).
- Typed text with a digit or other non-letter (`yao2`) and text longer than 64 letters gives no correction and no exception: test `onlyLettersAreCorrected` (Task 2).
- A typo the user wrote once is still corrected; written twice it is left alone, also while it is being typed: test `aWordKeptTwiceIsNoLongerCorrected` (Task 2).
- Removing a word written in several capitalisations removes all of them: test `removingCoversEveryCapitalisation` (Task 3).

---

### Task 1: The letter table and the Turkish Q key positions

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/LetterSwaps.kt`
- Create: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/LetterSwapsTest.kt`
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TurkishQ.kt`
- Create: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/TurkishQTest.kt`

**Interfaces:**
- Produces: `class LetterSwaps(alternatives: Map<Char, String>)` with `fun of(letter: Char): String` (the letters [letter] may have been meant as, never itself, nearest first; `""` if none) and `companion fun fromKeyCentres(centres: Map<Char, Pair<Double, Double>>, reach: Double = NEIGHBOUR_REACH): LetterSwaps`, `const val NEIGHBOUR_REACH = 1.35`.
- Produces: `object TurkishQ { val centres: Map<Char, Pair<Double, Double>>; val swaps: LetterSwaps }` in the cli module.

- [ ] **Step 1: Write the failing tests**

`LetterSwapsTest`:
```kotlin
@Test fun neighboursAreTheKeysWithinReach() {
    // x in key widths, y in rows
    val swaps = LetterSwaps.fromKeyCentres(mapOf('a' to (0.0 to 0.0), 'b' to (1.0 to 0.0), 'c' to (2.0 to 0.0), 'd' to (0.5 to 1.0), 'e' to (3.5 to 1.0)))
    assertEquals("bd", swaps.of('a'))   // b at 1.0, d at 1.118: nearest first
    assertEquals("acd", swaps.of('b'))  // a and c at 1.0 (equal distance: by letter), d at 1.118
    assertEquals("b", swaps.of('c'))    // d and e are 1.80 away
    assertEquals("", swaps.of('e'))
}
@Test fun aLetterIsNeverItsOwnAlternative() = assertEquals("b", LetterSwaps(mapOf('a' to "ab")).of('a'))
@Test fun anUnknownLetterHasNone() = assertEquals("", LetterSwaps(mapOf('a' to "b")).of('z'))
```

`TurkishQTest`:
```kotlin
@Test fun oMayHaveBeenMeantAsTheKeysAroundIt() = assertEquals(setOf('ı', 'p', 'k', 'l'), TurkishQ.swaps.of('o').toSet())
@Test fun eMayHaveBeenMeantAsTheKeysAroundIt() = assertEquals(setOf('w', 'r', 'd', 's'), TurkishQ.swaps.of('e').toSet())
@Test fun twoRowsApartIsNotANeighbour() = assertTrue('m' !in TurkishQ.swaps.of('o'))
```

- [ ] **Step 2: Run them to see them fail**

Run: `cd suffix-engine && . ./env.sh && ./gradlew :engine:test --tests 'suffixchain.engine.LetterSwapsTest' :cli:test --tests 'suffixchain.cli.TurkishQTest'`
Expected: compilation fails, `LetterSwaps` and `TurkishQ` are unresolved.

- [ ] **Step 3: Implement `LetterSwaps` and `TurkishQ`**

`fromKeyCentres`: for each pair of different letters, the distance is `sqrt(dx² + dy²)` with x in key widths and y in rows; keep the pairs within `reach`, order each letter's list by distance, then by letter. The constructor drops a letter from its own list.

`TurkishQ.centres`, measured from HeliBoard's Turkish Q layout on a 1080-pixel-wide screen (key width 90 px) and divided by 90 across, rows numbered down:
- row 0 `qwertyuıopğü`: x = (45 + 90·n) / 90
- row 1 `asdfghjklşi`: x = (50 + 98·n) / 90
- row 2 `zxcvbnmöç`: x = (180 + 90·n) / 90

- [ ] **Step 4: Run the tests to see them pass**

Same command. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add suffix-engine/engine/src/main/kotlin/suffixchain/engine/LetterSwaps.kt suffix-engine/engine/src/test/kotlin/suffixchain/engine/LetterSwapsTest.kt suffix-engine/cli/src/main/kotlin/suffixchain/cli/TurkishQ.kt suffix-engine/cli/src/test/kotlin/suffixchain/cli/TurkishQTest.kt
git commit -m "feat: a table of which letter a typed letter may have been meant as, built from key positions"
```

### Task 2: Corrections in the personal engine

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/SuffixEngine.kt` (add `wordCount`)
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (`Source`, `Answer`, `suggest`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt` (new section `// ---- a wrong letter ----`)

**Interfaces:**
- Consumes: `LetterSwaps.of(letter)` (Task 1).
- Produces:
  - `SuffixEngine.wordCount(form: String): Long` — how often the text had exactly this word (sum of end counts of its nodes), any capitalisation; 0 if unknown.
  - `PersonalEngine.Source.CORRECTED` — "the typed letters begin nothing known, but with one letter changed they do; the suggestions are for the changed letters".
  - `class Answer(val suggestions: List<Suggestion>, val source: Source, val fixes: List<Suggestion> = emptyList())` with `fun clearFix(margin: Double = FIX_MARGIN): Suggestion?` and `companion object { const val FIX_MARGIN = 3.0 }`. `fixes` are complete words the typed letters may have been meant as, `score` = how often each is written, `steps` = 0, most frequent first, then by text. `clearFix` returns `fixes[0]` if it is the only one or `fixes[0].score >= margin * fixes[1].score`, else null.
  - `fun suggest(typed: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, swaps: LetterSwaps? = null): Answer`

- [ ] **Step 1: Write the failing tests**

Use `personal()` and `isEnglish` from the test class. `fun swaps(vararg pairs: Pair<Char, String>) = LetterSwaps(mapOf(*pairs))`, `val oToP = swaps('o' to "p")`, and a helper `fun PersonalEngine.fix(typed: String, s: LetterSwaps, turkishSentence: Boolean = true) = suggest(typed, turkishSentence, isEnglish, s)`.

```kotlin
@Test fun aWrongLetterGetsTheWordItWasMeantAs() {
    val answer = personal().fix("yaoacak", oToP)
    assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
    assertEquals("yapacak", answer.suggestions[0].text)
    assertTrue(answer.suggestions.map { it.text }.containsAll(listOf("yapacaklar", "yapacağım")))
    assertEquals("yapacak", answer.clearFix()?.text)
}
@Test fun halfWayTheBarFollowsTheChangedLetters() {
    val answer = personal().fix("yaoac", oToP)
    assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
    assertEquals("yapacak", answer.suggestions[0].text)
    assertEquals(null, answer.clearFix()) // "yapac" is not a word
}
@Test fun theFirstLetterMayBeTheWrongOne() =
    assertEquals("yapacak", personal().fix("tapacak", swaps('t' to "y")).suggestions[0].text)
@Test fun aCorrectWordIsNeverCorrected() {
    val engine = personal()
    val complete = engine.fix("yapacaklar", swaps('r' to "t", 'a' to "e")) // nothing follows it in the pack
    assertEquals(PersonalEngine.Source.NONE, complete.source)
    assertTrue(complete.suggestions.isEmpty() && complete.fixes.isEmpty())
    assertEquals(PersonalEngine.Source.PACK, engine.fix("yapacak", oToP).source)
}
@Test fun atLeastThreeLetters() {
    val wToE = swaps('w' to "e")
    assertEquals("ben", personal().fix("bwn", wToE).clearFix()?.text)
    assertEquals(PersonalEngine.Source.NONE, personal().fix("bw", wToE).source)
}
@Test fun onlyInASentenceOfThePacksLanguage() =
    assertEquals(PersonalEngine.Source.NONE, personal().fix("yaoacak", oToP, turkishSentence = false).source)
@Test fun aWordOfAnotherLanguageIsNotCorrected() =
    assertEquals(PersonalEngine.Source.NONE, personal().suggest("bwn", true, { it == "bwn" }, swaps('w' to "e")).source)
@Test fun aWordKeptTwiceIsNoLongerCorrected() {
    val engine = personal()
    engine.type("yaoacak")
    assertEquals("yapacak", engine.fix("yaoacak", oToP).clearFix()?.text) // once is not enough
    engine.type("yaoacak")
    assertEquals(null, engine.fix("yaoacak", oToP).clearFix())
    assertEquals(PersonalEngine.Source.OWN_WORD, engine.fix("yaoa", oToP).source)
}
@Test fun aCorrectionMayLandOnTheUsersOwnWord() {
    val engine = personal()
    engine.type("figma", "figma")
    val answer = engine.fix("figna", swaps('n' to "m"))
    assertEquals("figma", answer.suggestions[0].text)
    assertEquals("figma", answer.clearFix()?.text)
}
@Test fun aCorrectionMayLandOnAFormOfALearnedStem() {
    val engine = personal()
    engine.type("branche")
    assertEquals("branchten", engine.fix("branchtwn", swaps('w' to "e")).clearFix()?.text)
}
@Test fun twoCloseCorrectionsAreBothShownAndTheSpaceLeavesTheWord() {
    val pack = LanguagePack.of("tr", listOf(PackEntry("kal", emptyList(), "kal", 100), PackEntry("kel", emptyList(), "kel", 90)))
    val engine = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6)
    val answer = engine.suggest("kwl", true, { false }, swaps('w' to "ae"))
    assertEquals(listOf("kal", "kel"), answer.suggestions.map { it.text })
    assertEquals(listOf("kal", "kel"), answer.fixes.map { it.text })
    assertEquals(null, answer.clearFix())
    assertEquals("kal", answer.clearFix(1.05)?.text)
}
@Test fun clearFixNeedsTheMargin() {
    fun answer(vararg scores: Long) = PersonalEngine.Answer(emptyList(), PersonalEngine.Source.CORRECTED, scores.mapIndexed { i, s -> Suggestion("w$i", s, 0) })
    assertEquals("w0", answer(300, 100).clearFix(3.0)?.text)
    assertEquals(null, answer(300, 101).clearFix(3.0))
    assertEquals("w0", answer(5).clearFix(3.0)?.text)
    assertEquals(null, answer().clearFix(3.0))
}
@Test fun capitalsDoNotMatter() {
    assertEquals("yapacak", personal().fix("Yaoacak", oToP).suggestions[0].text)
    assertEquals("yapacak", personal().fix("YAOACAK", oToP).clearFix()?.text)
}
@Test fun onlyLettersAreCorrected() {
    assertEquals(PersonalEngine.Source.NONE, personal().fix("yao2", oToP).source)
    assertEquals(PersonalEngine.Source.NONE, personal().fix("o".repeat(65), oToP).source)
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `cd suffix-engine && . ./env.sh && ./gradlew :engine:test --tests 'suffixchain.engine.PersonalEngineTest'`
Expected: compilation fails (`CORRECTED`, `clearFix`, the fourth parameter of `suggest` are unresolved).

- [ ] **Step 3: Implement**

Move today's body of `suggest` into `private fun plain(text: String, guessStems: Boolean, isOtherWord: (String) -> Boolean): Answer` (`text` already normalised, called under `lock`), so it can be asked about each swapped version. Then, in `suggest`, after `plain` answered with `Source.NONE`:

1. Look for corrections only if `swaps != null`, `guessStems`, `text.length >= SHORTEST_TO_CORRECT` (new constant, 3), and the typed word is not known as typed: not `engine.knows(text)`, no `stemReading(text)`, not written `USES_TO_TRUST` times, not `isOtherWord(text)`, no `guessedReading(text, isOtherWord)`.
2. A *version* is `text` with exactly one letter replaced by one of `swaps.of(that letter)`. Ask `plain(version, guessStems = false, isOtherWord)` for each; corrections do not land on stems guessed from another language.
3. A version's *word weight*: `engine.wordCount(version)` if above 0; else its own count if written at least `USES_TO_TRUST` times; else 1 if `stemReading(version)` is not null; else 0. A version with word weight above 0 is a complete word.
4. A version counts if its `plain` source is not `NONE` or it is a complete word. Its *weight* is the larger of its word weight and the score of its first suggestion.
5. Order the versions by weight, highest first, then by text.
6. `suggestions`: the best version itself if it is a complete word (score = word weight, steps 0), then its own suggestions. If a second version exists and `second.weight * Answer.FIX_MARGIN > best.weight`, its top entry (itself if complete, else its first suggestion) becomes the third entry, or the last one if there are fewer. Then the top entry of every further version, in order. Drop entries equal to `text`, keep the first of each text, take `slots`.
7. `fixes`: every complete version as `Suggestion(version, wordWeight, 0)`, ordered by word weight, then text.
8. Nothing counts: return `plain`'s answer unchanged.

- [ ] **Step 4: Run the tests to see them pass**

Run: `./gradlew :engine:test`
Expected: PASS, all engine tests, including the existing `PersonalEngineTest` cases unchanged.

- [ ] **Step 5: Commit**

```bash
git add suffix-engine/engine/src/main/kotlin/suffixchain/engine/SuffixEngine.kt suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt
git commit -m "feat: a word with one wrong letter gets the word it was meant as and its continuations"
```

### Task 3: Forgetting a removed word

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt`
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt` (new section `// ---- removing a word ----`)

**Interfaces:**
- Produces: `fun forget(word: String)` — every use of [word] is forgotten, in every capitalisation, so it has to be written twice again to come back; stems it taught stay. Increments `changes` only if something was forgotten.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun aRemovedWordHasToBeWrittenTwiceAgain() {
    val engine = personal()
    engine.type("figma", "figma")
    assertEquals("figma", engine.texts("fig")[0])
    engine.forget("figma")
    assertEquals(PersonalEngine.Source.NONE, engine.source("fig"))
    engine.type("figma")
    assertEquals(PersonalEngine.Source.NONE, engine.source("fig"))
    engine.type("figma")
    assertEquals("figma", engine.texts("fig")[0])
}
@Test fun removingCoversEveryCapitalisation() {
    val table = PersonalTable()
    val engine = personal(table)
    engine.type("Figma", "figma", "Figma")
    engine.forget("FIGMA")
    assertEquals(0, table.count("Figma") + table.count("figma"))
    assertTrue(engine.topWords(5).isEmpty())
}
@Test fun removingAPackFormOnlyDropsTheUsersCounts() {
    val engine = personal()
    engine.type("göndereyim")
    engine.forget("göndereyim")
    assertEquals(StemPack.engine().suggest("gönder").map { it.text }, engine.texts("gönder"))
}
@Test fun removingAnUnknownWordChangesNothing() {
    val engine = personal()
    val before = engine.changes
    engine.forget("zzz")
    assertEquals(before, engine.changes)
    engine.type("figma")
    engine.forget("figma")
    assertTrue(engine.changes > before + 1)
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :engine:test --tests 'suffixchain.engine.PersonalEngineTest'`
Expected: compilation fails, `forget` is unresolved.

- [ ] **Step 3: Implement `forget`**

Under `lock`: for every written spelling in `table.words()` whose normalised form equals the normalised [word], `table.add(spelling, -count)` and `index(spelling, text, -count)`; drop matching entries from `recent`; call `changed()` once if anything was removed.

- [ ] **Step 4: Run the tests to see them pass**

Run: `./gradlew :engine:test`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt
git commit -m "feat: a word removed from the bar is forgotten and has to be written twice again"
```

### Task 4: The terminal shows and measures it

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Demo.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt` (usage line and `typos` command)
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TypoEval.kt`
- Create: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/TypoEvalTest.kt`, `suffix-engine/cli/src/test/kotlin/suffixchain/cli/DemoTest.kt`
- Create: `suffix-engine/typos.sh` (as `eval.sh`, running `cli typos "$PWD/data/tr.pack" "$PWD/data/tr.test.tsv"`)
- Create: `docs/wp6-notes.md`
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (`FIX_MARGIN`, if the measurement says so)
- Modify: `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (7.10, the margin)

**Interfaces:**
- Consumes: `TurkishQ.swaps` (Task 1), `PersonalEngine.suggest(…, swaps)`, `Answer.clearFix(margin)`, `Answer.fixes` (Task 2).
- Produces: `Demo.bar(personal: PersonalEngine, typed: String): String`; `class TypoEval(engine: SuffixEngine, swaps: LetterSwaps, testWords: List<Pair<String, Long>>)` with `fun typoOf(word: String): Pair<String, Int>?` (the word with one letter replaced, and its position) and `fun report(margins: List<Double>): String`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// DemoTest
@Test fun theBarShowsTheCorrectionAndWhatTheSpaceWrites() {
    val line = Demo.bar(PersonalEngine(StemPack.engine(), slots = 3), "yaoacak")
    assertTrue(line.startsWith("[ yapacak ]"))
    assertTrue(line.endsWith("corrected; the space writes yapacak"))
}
// TypoEvalTest
@Test fun aTypoChangesExactlyOneLetterToANeighbourAndIsTheSameEveryRun() {
    val eval = TypoEval(StemPack.engine(), TurkishQ.swaps, emptyList())
    val (typo, at) = eval.typoOf("yapacak")!!
    assertEquals(typo, eval.typoOf("yapacak")!!.first)
    assertEquals("yapacak".removeRange(at, at + 1), typo.removeRange(at, at + 1))
    assertTrue(typo[at] in TurkishQ.swaps.of("yapacak"[at]))
}
@Test fun theReportNamesItsDenominator() {
    val report = TypoEval(StemPack.engine(), TurkishQ.swaps, listOf("yapacak" to 10L, "gönderdim" to 5L)).report(listOf(3.0))
    assertTrue("15 occurrences" in report)
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :cli:test`
Expected: compilation fails.

- [ ] **Step 3: Implement the demo**

`Demo.bar` asks `personal.suggest(typed, true, { false }, TurkishQ.swaps)` and prints the slots as today; with `Source.CORRECTED` it appends `   corrected`, and with a `clearFix()` it appends `; the space writes <fix>`. `printBars` and `interactive` build `PersonalEngine(engine, slots = 3)` once and use it; `printLearning` passes `TurkishQ.swaps` too.

- [ ] **Step 4: Implement `TypoEval` and the `typos` command**

`typoOf`: `Random(word.hashCode().toLong() * 31 + SEED)` picks a position among the letters that have alternatives, then one of that letter's alternatives; null for words without such a letter.

`report` works on one `PersonalEngine(engine, slots = 3)` with an empty table, `guessStems = true`, `isOtherWord = { false }`. Every number is a share of occurrences (test words weighted by their counts). It prints, in this order:
1. The scope: test occurrences of words with at least 3 letters that the pack has as a complete word ("N occurrences"), out of all test occurrences.
2. Undetectable: the share of N whose typo is itself a word of the pack or begins one (the engine answers it without correcting), so no keyboard could tell it from intent. Everything after this is a share of the rest (D).
3. Right after the wrong letter: at the typed letters up to and including the wrong one, at least 3 letters, a slot holds the intended word or a form the intended word starts with.
4. After the whole word: the intended word is in a slot.
5. At the space, for each margin: fixed right, fixed wrong, left as typed.
6. The risk: test occurrences of words with at least 3 letters that the pack does not have, typed correctly; for each margin, the share the space would change, as a share of those occurrences and of all test occurrences. Note under it that in the keyboard HeliBoard's Turkish dictionary and the user's own words protect many of them, so this is an upper bound.
7. Time per `suggest` on the whole typo words: mean and slowest, after one warm-up pass.

A share of an empty set prints as `n/a`.

`Main.kt`: `typos <pack> <test.tsv>` runs `TypoEval(SuffixEngine(Eval.openPack(pack)), TurkishQ.swaps, words).report(listOf(1.5, 2.0, 3.0, 5.0, 10.0))` and prints it; the test file is read as `Eval.main` reads it.

- [ ] **Step 5: Run the tests to see them pass**

Run: `./gradlew :engine:test :cli:test`
Expected: PASS.

- [ ] **Step 6: Run the measurement and the demo**

Run: `./typos.sh > data/typos-report.txt; cat data/typos-report.txt` and `./demo.sh yaoacak yaoac tapacak gwldim kwndim yapacaklar`
Expected: the report prints all seven parts; the slowest `suggest` is below 5 ms; the demo shows `yapacak` first for the first three and nothing changed for `yapacaklar`.

- [ ] **Step 7: Choose the margin**

Take the smallest measured margin at which wrong fixes are at most a tenth of right fixes. If it is not 3.0, change `Answer.FIX_MARGIN` and run `./gradlew :engine:test` again (adjust `twoCloseCorrectionsAreBothShownAndTheSpaceLeavesTheWord` only if the new value is below 1.11). Write the chosen value and the rule into the builder's call "When the space fixes it" in design 7.10.

- [ ] **Step 8: Write `docs/wp6-notes.md`**

A "Work package 6 notes" file like `docs/wp5-notes.md`: what the engine does now (in plain words, with the demo lines), the measurement with its unit, denominator and scope before the numbers, the chosen margin and why, and what the keyboard half still has to do (the neighbours from the keys on screen, the bar and the space in `Suggest.kt`, HeliBoard's Turkish dictionary as "a word of an enabled language", undoing a fix calling `learn`, removing from the bar calling `forget`).

- [ ] **Step 9: Check that the app still builds**

Run: `cd /home/kadirhas/keyboard && . suffix-engine/env.sh && export ANDROID_HOME=$HOME/.local/share/ekle-toolchain/android-sdk && ./gradlew :app:compileDebugKotlin`
Expected: BUILD SUCCESSFUL (the app calls `suggest` without swaps and gets today's answers).

- [ ] **Step 10: Commit**

```bash
git add -f suffix-engine/typos.sh
git add suffix-engine/cli docs/wp6-notes.md docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt
git commit -m "feat: the terminal shows corrections and measures them on the held-back words"
```
