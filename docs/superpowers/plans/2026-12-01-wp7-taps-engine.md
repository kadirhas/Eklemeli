# Work package 7, engine half: where the finger landed, and several wrong letters — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The engine fixes a word with up to two wrong letters, scores every fix by how common the word is and where the taps landed, and the terminal shows and measures it with a simulated finger.

**Architecture:** Whoever knows the keys hands the engine a `Meant`: for each typed letter, the letters it may have been meant as, each with a support number between 0 and 1. `LetterSwaps` (package 6) becomes one `Meant` (every neighbour supported fully, one wrong letter, no floor), `TapModel` (new) makes another from a picture of each key and the touch points. `PersonalEngine` searches replacements letter by letter, drops a start that begins nothing known, and returns fixes with their count and support; `Answer.clearFix` applies a `FixRule` (margin, floor, how many wrong letters). A new `taps` command types the held-back words with a simulated finger and reports the result next to the package 6 rule on the same taps.

**Tech stack:** Kotlin (engine and cli modules under `suffix-engine/`), Gradle, kotlin.test.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.11. Background: section 7.10 and `docs/wp6-notes.md`.

## Global constraints

- The engine stays free of Android code, Zemberek, keyboard layouts and Turkish rules: JVM 11 bytecode, JDK 11 API, no dependency besides the Kotlin standard library. `TapModel` is plain arithmetic on numbers it is given.
- With a `LetterSwaps` every answer is exactly what it is today, and without a `Meant` too. The app is not changed in this half and must still compile and pass its tests.
- A fix is looked for only under the conditions of package 6 (Turkish sentence, not a word of another enabled language, at least 3 letters, not one of the user's trusted words). A complete known word is never changed, wherever the taps landed.
- The user's own trusted words and forms of learned stems are not held to the floor; pack words are.
- Nothing about taps is stored or learned.
- Units: x in key widths, y in rows, as `TurkishQ.centres` and `KeyboardLetters` already use.
- Build and test from `suffix-engine/` after `. ./env.sh`. Scripts under `suffix-engine/` are ignored by the root `.gitignore`; add them with `git add -f`.
- Work on a branch `wp7-taps-engine`; nothing is pushed. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- A complete known word typed with a tap right at the border (`geldin`, the `n` tapped next to `m`) is not changed and gets no fix: test `aCompleteWordIsNotChangedByItsTaps` (Task 3).
- Fewer touch points than letters, or more, or a `null` among them: the letters without a point get `TapModel.NO_TAP`, nothing throws: test `lettersWithoutATouchPointGetTheFixedNumber` (Task 2).
- A typed letter that has no key in the picture (`â` from a popup) is never replaced and does not stop the other letters from being fixed: test `aLetterWithoutAKeyIsLeftAlone` (Task 2).
- A word of 48 letters with every tap near a border answers within 20 ms on the PC: test `aLongWordWithEveryTapNearABorderStaysFast` (Task 3).
- Two wrong letters next to each other, and one in the first and one in the last position, are both found: test `twoWrongLettersAnywhere` (Task 3).

---

### Task 1: `Meant`, `FixRule`, and `LetterSwaps` as the first `Meant`

A refactoring with no change in behaviour: every existing test passes with at most a changed call.

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt`
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/LetterSwaps.kt`, `PersonalEngine.kt` (`Answer`, `suggest`, `corrected`)
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TypoEval.kt` (its `Setting` builds a `FixRule`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt`, `LetterSwapsTest.kt`

**Interfaces (produced):**

```kotlin
/** A letter a typed letter may have been meant as; support 1 = as likely as the typed one, never above 1. */
class LetterGuess(val letter: Char, val support: Double)

/** When the space may write a fix, and how far the search goes. */
class FixRule(
    val margin: Double = 3.0,            // the fix's score must be this many times the next one's
    val floor: Double = 0.0,             // a pack word's score (count × support) must reach this
    val twoWrongFrom: Int = Int.MAX_VALUE,   // typed length from which two letters may be wrong
    val threeWrongFrom: Int = Int.MAX_VALUE,
    val startSupport: Double = Double.POSITIVE_INFINITY, // Task 4; infinity = off
    val tail: Int = 0,                   // package 6's switch, unchanged meaning
) { companion object { val ONE_LETTER = FixRule(); val TAPS: FixRule /* Task 3 */ } }

interface Meant {
    /** For the letter [typed] at [index]: its alternatives, never itself, best supported first. */
    fun at(index: Int, typed: Char): List<LetterGuess>
    val rule: FixRule
}
```

- `LetterSwaps : Meant`: `at` gives `of(typed)` with support 1.0 each; `rule = FixRule.ONE_LETTER`.
- `PersonalEngine.suggest(typed, guessStems, isOtherWord, meant: Meant? = null)`.
- `Answer` gains `val rule: FixRule = FixRule.ONE_LETTER`; `fixes` becomes `List<Fix>` with `class Fix(val text: String, val count: Long, val support: Double, val held: Boolean) { val score: Double get() = count * support }` (`held` = a pack word, held to the floor). `clearFix(rule: FixRule = this.rule): Suggestion?` replaces `clearFix(margin, tail)`; `FIX_MARGIN` and `FIX_TAIL` go, their values live in `FixRule`.

- [ ] **Step 1:** Change the two tests that call `clearFix(margin, tail)` (`clearFixNeedsTheMargin`, `theSpaceLeavesAWordWhoseUnknownPartIsShort`) to `clearFix(FixRule(margin = …, tail = …))`, and add to `LetterSwapsTest`:

```kotlin
@Test fun aLetterTableSupportsEveryNeighbourFully() {
    val swaps = LetterSwaps(mapOf('o' to "pl"))
    assertEquals(listOf('p' to 1.0, 'l' to 1.0), swaps.at(3, 'o').map { it.letter to it.support })
    assertEquals(Int.MAX_VALUE, swaps.rule.twoWrongFrom)
}
```

- [ ] **Step 2:** Run `cd suffix-engine && . ./env.sh && ./gradlew :engine:test` → compile failure.
- [ ] **Step 3:** Implement the interfaces above. `corrected` reads its alternatives through `meant.at`; ranking and fixes still use the raw count (support is 1 everywhere so far).
- [ ] **Step 4:** Run `./gradlew :engine:test :cli:test` → all pass.
- [ ] **Step 5:** Commit: `refactor: the letter table is one way of saying what a letter was meant as`.

---

### Task 2: The picture of a key, and what a tap supports

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/TapModel.kt`
- Create: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/TapModelTest.kt`
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/TurkishQ.kt`, test `TurkishQTest.kt`

**Interfaces (produced):**

```kotlin
class Tap(val x: Double, val y: Double)
/** A key as fingers hit it: the middle of the scatter and its width across and down. */
class KeyPicture(val x: Double, val y: Double, val spreadAcross: Double, val spreadDown: Double)

class TapModel(keys: Map<Char, KeyPicture>, reach: Double = LetterSwaps.NEIGHBOUR_REACH) {
    /** The keys within [reach] of [typed]'s key, each with what [tap] says for it; best first, ties by letter. */
    fun guesses(typed: Char, tap: Tap?): List<LetterGuess>
    /** [taps] by position in the word; the first [keptLetters] letters are never replaced. */
    fun reading(taps: List<Tap?>, rule: FixRule = FixRule.TAPS, keptLetters: Int = 0): Meant
    /** The letter whose key middle is nearest to [tap]; null without keys. */
    fun keyAt(tap: Tap): Char?
    companion object {
        const val SPREAD = 0.25   // of a key width; the default for every key
        const val NO_TAP = 0.05   // support for each neighbour of a letter without a touch point
        fun fromKeyCentres(centres: Map<Char, Pair<Double, Double>>, spreadAcross: Double = SPREAD, spreadDown: Double = SPREAD): TapModel
    }
}
```

Support of key `k` for a tap: `min(1, density(k) / density(typed))`, with `density(k) = exp(-((dx/k.spreadAcross)² + (dy/k.spreadDown)²) / 2) / (k.spreadAcross · k.spreadDown)` and `dx, dy` from the tap to `k`'s middle. Neighbours are decided by key middles and `reach`, as `LetterSwaps.fromKeyCentres` does.

`TurkishQ` gains `const val ROW_IN_KEY_WIDTHS = 165.0 / 90` (rows are 165 pixels apart where keys are 90 wide) and `fun tapModel(spreadAcross: Double = TapModel.SPREAD): TapModel`, whose spread down is `spreadAcross / ROW_IN_KEY_WIDTHS` rows, so that the scatter is round on the glass.

- [ ] **Step 1: Write the failing tests** (`TapModelTest`; `model` has `a` at (0,0), `b` at (1,0), `d` at (0,1), `z` at (5,5), spread 0.25 both ways):

```kotlin
private fun support(typed: Char, x: Double, y: Double, of: Char) = model.guesses(typed, Tap(x, y)).first { it.letter == of }.support

@Test fun aTapInTheMiddleSpeaksForItsOwnKey() = assertEquals(3.35e-4, support('a', 0.0, 0.0, 'b'), 1e-6)
@Test fun aTapAtTheBorderSpeaksForBothKeys() = assertEquals(1.0, support('a', 0.5, 0.0, 'b'), 1e-9)
@Test fun aTapNearTheBorderIsInBetween() = assertEquals(0.2019, support('a', 0.4, 0.0, 'b'), 1e-4)
@Test fun supportNeverExceedsOne() = assertEquals(1.0, support('a', 0.6, 0.0, 'b'), 1e-9)
@Test fun downCountsLikeAcross() = assertEquals(0.2019, support('a', 0.0, 0.4, 'd'), 1e-4)
@Test fun theBestSupportedComesFirst() = assertEquals(listOf('b', 'd'), model.guesses('a', Tap(0.4, 0.0)).map { it.letter })
@Test fun aWiderKeyTakesMoreOfItsNeighbourhood() {
    val wide = TapModel(mapOf('a' to KeyPicture(0.0, 0.0, 0.25, 0.25), 'b' to KeyPicture(1.0, 0.0, 0.5, 0.5)))
    assertEquals(0.0338, wide.guesses('a', Tap(0.0, 0.0))[0].support, 1e-4)
}
@Test fun lettersWithoutATouchPointGetTheFixedNumber() {
    val meant = model.reading(listOf(Tap(0.0, 0.0), null))
    assertEquals(listOf(TapModel.NO_TAP, TapModel.NO_TAP), meant.at(1, 'a').map { it.support })
    assertEquals(listOf(TapModel.NO_TAP, TapModel.NO_TAP), meant.at(7, 'a').map { it.support }) // beyond the taps
    assertEquals(emptyList(), meant.at(-1, 'a'))
}
@Test fun aLetterWithoutAKeyIsLeftAlone() = assertEquals(emptyList(), model.guesses('â', Tap(0.0, 0.0)))
@Test fun keptLettersAreNeverReplaced() {
    val meant = model.reading(listOf(Tap(0.5, 0.0), Tap(0.5, 0.0)), keptLetters = 1)
    assertEquals(emptyList(), meant.at(0, 'a'))
    assertEquals('b', meant.at(1, 'a')[0].letter)
}
@Test fun theKeyUnderATap() { assertEquals('a', model.keyAt(Tap(0.4, 0.1))); assertEquals('b', model.keyAt(Tap(0.6, 0.1))) }
```

`TurkishQTest`: `assertEquals(1.0, TurkishQ.tapModel().guesses('o', Tap(9.0, 0.0)).first { it.letter == 'p' }.support, 1e-9)` (`o` is at x 8.5, `p` at 9.5), and the neighbours of `o` are the same letters as `TurkishQ.swaps.of('o')`.

- [ ] **Step 2:** Run `./gradlew :engine:test --tests 'suffixchain.engine.TapModelTest' :cli:test --tests 'suffixchain.cli.TurkishQTest'` → FAIL (no class).
- [ ] **Step 3:** Implement. `FixRule.TAPS` does not exist yet: give it the provisional value of Task 3 now.
- [ ] **Step 4:** Run the same command → PASS.
- [ ] **Step 5:** Commit: `feat: a picture of each key says what a tap on a spot was probably meant as`.

---

### Task 3: Several wrong letters, support in the score, the floor

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (`corrected`, `Answer.clearFix`), `Meant.kt` (`FixRule.TAPS`)
- Test: `PersonalEngineTest.kt`

**Interfaces:**
- Consumes: `Meant`, `LetterGuess`, `FixRule`, `Fix` (Task 1); `TapModel`, `Tap` (Task 2).
- Produces: `FixRule.TAPS = FixRule(margin = 3.0, floor = 10.0, twoWrongFrom = 6)` (provisional; Task 7 sets the numbers). `Answer.fixes` now carry `support` = the product of the supports of the replaced letters, sorted by `score`.

Decisions:
- **How many letters:** one; two if the typed word has at least `rule.twoWrongFrom` letters; three from `rule.threeWrongFrom`.
- **The search** goes through the positions in order and carries the product of supports. It gives up a start when the product falls below `LEAST_SUPPORT = 1e-6` or when nothing known begins with the start. "Known" must cover everything package 6's `corrected` accepts for a whole version: a word or start of the pack (`engine.knownStart`), a word the user wrote, a form of a learned stem. A version is accepted by the same test as today (`plain(version, false, …).source != NONE` or `wordWeightOf(version) > 0`).
- **Ranking in the bar:** by `weight × support`. The rule "the second version shows in the bar when it is not clearly behind" uses `rule.margin`.
- **`clearFix(rule)`:** null if `unknownTail <= rule.tail` (as today); else the first fix, unless it is `held` and its score is below `rule.floor`, or the second fix's score times `rule.margin` exceeds it.
- `Fix.held` is true when `engine.wordCount(text) > 0`.

- [ ] **Step 1: Write the failing tests.** Helpers: `fun meant(vararg at: Pair<Int, List<LetterGuess>>, rule: FixRule)` builds a `Meant` that answers only at the given positions. Use the test pack's words (`yapacak`, `yapacaklar`, `gönderdim`; read `StemPack` for counts and pick a rarer complete form where "rare" is needed).

```kotlin
@Test fun twoWrongLettersAreFixed()            // "yaoacaklsr", o→p and s→a at support 0.5 each, rule twoWrongFrom = 6:
                                               // clearFix()?.text == "yapacaklar", fixes[0].support == 0.25
@Test fun twoWrongLettersAnywhere()            // neighbours ("yaoscaklar" o→p, s→a) and first + last position
@Test fun shortWordsGetOnlyOneWrongLetter()    // a 5-letter word with two wrong letters, twoWrongFrom = 6: source NONE
@Test fun aThirdWrongLetterNeedsItsOwnLength() // three wrong letters: nothing with threeWrongFrom = MAX_VALUE, fixed with threeWrongFrom = 9
@Test fun theTapPicksBetweenTwoFixes()         // one typed letter, two alternatives that both give words; support 0.9 for the rarer,
                                               // 0.01 for the more common: the rarer is fixes[0] and clearFix(); swapped supports: the other
@Test fun aRareWordNeedsTheTapACommonOneDoesNot() // floor between (rare count × 0.9) and (common count × 0.001)… choose supports so that:
                                               // common word, support 0.001: fixed; rare word, support 0.001: clearFix() == null, still in suggestions
@Test fun theUsersOwnWordIsNotHeldToTheFloor() // "figma" learned twice; "fihma" with h→g at support 0.001, floor 10: clearFix()?.text == "Figma" or "figma" as written
@Test fun aFormOfALearnedStemIsNotHeldToTheFloor() // as aCorrectionMayLandOnAFormOfALearnedStem, support 0.001, floor 10
@Test fun twoWrongLettersMayLandOnTheUsersOwnWord() // the search must not drop the start of an own word
@Test fun aCompleteWordIsNotChangedByItsTaps() // a complete pack word, every letter with a neighbour at support 1.0: source != CORRECTED, clearFix() == null
@Test fun aLongWordWithEveryTapNearABorderStaysFast() // 48 letters, every position with 6 alternatives at support 0.9,
                                               // twoWrongFrom = 6, threeWrongFrom = 9: answers in under 20 ms after a warm-up call
@Test fun withALetterTableNothingChanged()     // LetterSwaps('o' to "p") on "yaoacaklsr": no fix (one wrong letter only)
```

Write each as real assertions with the pack's actual words and counts; the comments above fix what each must prove.

- [ ] **Step 2:** Run `./gradlew :engine:test --tests 'suffixchain.engine.PersonalEngineTest'` → the new tests FAIL.
- [ ] **Step 3:** Implement the search and `clearFix` as decided above.
- [ ] **Step 4:** Run `./gradlew :engine:test :cli:test` → all pass, the package 6 tests unchanged.
- [ ] **Step 5:** Commit: `feat: up to two wrong letters are fixed, scored by how common the word is and where the taps landed`.

---

### Task 4: Typed letters that begin a known word but are not one

**Files:**
- Modify: `PersonalEngine.kt` (`suggest`, `Answer`)
- Test: `PersonalEngineTest.kt`

**Interfaces (produced):** `Answer.startIsKnown: Boolean` (default false). When the typed letters begin something known, are not a complete word (`isKnownAsTyped` false and `wordWeightOf == 0`), and `meant.rule.startSupport` is finite: the answer keeps its suggestions and its source as they are, and carries `fixes` found with **one** replaced letter whose support is at least `START_SEARCH_SUPPORT = 0.2`, with `startIsKnown = true`. `clearFix(rule)` for such an answer: the first fix if its support is at least `rule.startSupport`, it clears the floor (when `held`) and the margin; `tail` does not apply.

- [ ] **Step 1: Write the failing tests** (pick from the test pack a start that is not a word and is one key from a common word; `rule = FixRule(floor = 10.0, startSupport = 0.5)`):

```kotlin
@Test fun aStartThatIsNotAWordIsFixedWhenTheTapSpeaksForIt() // support 0.8: source and suggestions as without `meant`, startIsKnown, clearFix()?.text == the word
@Test fun aStartTypedWithCleanTapsKeepsItsBar()              // support 0.1: fixes empty, clearFix() == null
@Test fun aStartNeedsMoreSupportThanTheSearchAsks()          // support 0.3: the fix is in `fixes`, clearFix() == null, clearFix(FixRule(startSupport = 0.25)) != null
@Test fun switchedOffByDefault()                             // LetterSwaps, and a rule with startSupport infinite: startIsKnown false, fixes empty
@Test fun aCompleteWordThatAlsoBeginsOthersIsLeft()          // "yap"-like: complete word, support 1.0: no fixes
```

- [ ] **Step 2:** Run `./gradlew :engine:test --tests 'suffixchain.engine.PersonalEngineTest'` → FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run `./gradlew :engine:test :cli:test` → all pass.
- [ ] **Step 5:** Commit: `feat: a typo that still begins a word is fixed when the tap speaks for it`.

---

### Task 5: The terminal demo takes taps

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Demo.kt`, `Main.kt` (usage text)
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/DemoTest.kt`

**Interfaces (produced):** `Demo.typed(text: String): Pair<String, List<Tap?>>` reads the demo's notation:
- a plain letter has no touch point (the engine uses `TapModel.NO_TAP`);
- `o/p` is the letter `o` tapped near the border towards `p`: the tap lies 45% of the way from the middle of `o` to the middle of `p`;
- `o!` is `o` tapped in the middle of its key.

`Demo.bar` asks the engine with `TurkishQ.tapModel().reading(taps)` and prints, as today, the slots, `corrected`, and `the space writes …` (also for an answer with `startIsKnown`).

- [ ] **Step 1: Write the failing tests:**

```kotlin
@Test fun theNotationGivesLettersAndTaps() {
    val (letters, taps) = Demo.typed("yao/pa!n")
    assertEquals("yaoan", letters)
    assertEquals(listOf(null, null, 8.95, 0.56, null), taps.map { it?.x?.let { x -> Math.round(x * 100) / 100.0 } }) // o at 8.5, p at 9.5, a at 50/90
    assertEquals(0.0, taps[2]!!.y, 1e-9)
}
@Test fun aLetterAfterTheSlashThatIsNoKeyIsAnError() // Demo.typed("yao/2") throws IllegalArgumentException with the text in its message
```

- [ ] **Step 2:** Run `./gradlew :cli:test --tests 'suffixchain.cli.DemoTest'` → FAIL.
- [ ] **Step 3:** Implement; `Main` prints the message of an `IllegalArgumentException` and exits with 2. Add the notation to the usage text.
- [ ] **Step 4:** Run `./gradlew :cli:test`, then `./demo.sh yaoacak 'yao/pacakls/ar' 'yao/pan' 'yao/lan' 'yao!an' yapacaklar` and read the output: the second gives `yapacaklar`, the third `yapan`, the fourth `yalan`.
- [ ] **Step 5:** Commit: `feat: the terminal demo says where a letter was tapped`.

---

### Task 6: A simulated finger and its report

**Files:**
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Finger.kt`, `TapEval.kt`
- Create: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/FingerTest.kt`, `TapEvalTest.kt`
- Create: `suffix-engine/taps.sh` (as `typos.sh`, command `taps`, output also written to `data/taps-report.txt`)
- Modify: `Main.kt` (command `taps <pack> <test.tsv> [<freq.txt>]`)

**Interfaces (produced):**

```kotlin
/** Types words as a finger would: every tap is drawn around the middle of its key. The same for every run. */
class Finger(val spreadAcross: Double, private val shift: Map<Char, Pair<Double, Double>> = emptyMap(), private val seed: Long = 20261201L) {
    class Typed(val letters: String, val taps: List<Tap>, val wrong: Int)
    /** Null if a letter of [word] has no key. [attempt] gives another draw of the same word. */
    fun type(word: String, attempt: Int = 0): Typed?
}
class TapEval(engine: SuffixEngine, testWords: List<Pair<String, Long>>) {
    fun report(fingers: List<Finger>, rules: List<FixRule>, unknownWords: List<Pair<String, Long>>, every: Int = 1): String
}
```

Decisions:
- A tap is normal around the key's middle (`TurkishQ.centres`, plus the key's `shift`), with `spreadAcross` key widths across and `spreadAcross / TurkishQ.ROW_IN_KEY_WIDTHS` rows down. The typed letter is `TurkishQ.tapModel().keyAt(tap)`. `java.util.Random(word.hashCode() * 31L + seed + attempt)`.
- The engine is always asked with `TurkishQ.tapModel()` at the default spread: the keyboard does not know how wide the user's finger scatters.
- Three fingers: spread 0.20, 0.25, 0.30 of a key width (about 1, 5 and 10 letters in 100 on a wrong key). A fourth for the owner's case: spread 0.25 with `'p'` shifted by −0.4 key widths.
- Scope as in `TypoEval`: test words of at least 3 letters that the pack has as a complete word; every number a share of occurrences. Empty personal table, Turkish sentence, no other language.
- The report says its unit and denominators first, then for each finger:
  1. the share of words typed with 0, 1, 2, and 3 or more wrong letters;
  2. for words with 1 and with 2 wrong letters, split by what the typed letters are (begin nothing known / begin a known word but are not one / are another complete word): fixed right, fixed wrong, left; once under the package 6 rule (`TurkishQ.swaps`) and once under `FixRule.TAPS`;
  3. the risk: `unknownWords` (correct, not in the pack, at least 3 letters) typed with taps that all hit their keys (redraw with `attempt` up to 20 times, else leave the word out and count it): the share the space changes, package 6 rule and `FixRule.TAPS`, and by length as in `TypoEval`;
  4. the cost of Task 4: correct in-scope words typed with taps that all hit their keys; of their starts of at least 3 letters that are not complete words, the share for which `clearFix()` names a fix;
  5. time per answer over all answers asked in 2 and 4: mean and slowest, the fastest of 3 runs.
- For the shifted finger only: words in which a `p` came out as `o` and nothing else is wrong: fixed right, fixed wrong, left, package 6 rule and `FixRule.TAPS`.
- A table over `rules` at the middle finger on every `every`-th word: columns as 2 (all wrong-letter words together: fixed right, fixed wrong, left), 3 and 4.
- The ten most frequent wrong fixes and twenty random changed unknown words, as `TypoEval` prints them.
- `Main` passes the four fingers, `every = 5`, and these rules: floors 0, 3, 10, 30, 100 at `twoWrongFrom = 6`; `twoWrongFrom` 5 and 7 at floor 10; `threeWrongFrom = 9` at floor 10; `startSupport` 0.3, 0.5, 0.7 and off at floor 10; margin 1.5 and 10 at floor 10.

- [ ] **Step 1: Write the failing tests:**

```kotlin
// FingerTest
@Test fun theSameWordIsTypedTheSameEveryRun()   // letters and taps equal on two calls; another attempt differs somewhere in its taps
@Test fun aSteadyFingerHitsEveryKey()           // Finger(0.01).type("yapacak"): letters == "yapacak", wrong == 0
@Test fun aWrongLetterIsTheKeyUnderTheTap()     // Finger(0.6): for 200 pack words, every typed letter == tapModel.keyAt(its tap), wrong counts the differing letters
@Test fun aShiftedKeyIsHitOffToOneSide()        // Finger(0.01, mapOf('p' to (-0.6 to 0.0))).type("yap")!!.letters == "yao"
@Test fun aWordWithALetterWithoutAKeyIsNotTyped() // type("yâp") == null
// TapEvalTest
@Test fun theReportNamesItsDenominator()        // two test words with counts 10 and 5: "15 occurrences" in the report
@Test fun aSteadyFingerMakesNoTypos()           // Finger(0.01): the line for 0 wrong letters says 100.0%
@Test fun everyFingerAndEveryRuleHasItsRow()
```

- [ ] **Step 2:** Run `./gradlew :cli:test` → FAIL.
- [ ] **Step 3:** Implement `Finger`, `TapEval`, the `taps` command and `taps.sh` (`git add -f`).
- [ ] **Step 4:** Run `./gradlew :cli:test` → PASS.
- [ ] **Step 5:** Commit: `feat: the terminal types the test words with a simulated finger and reports what the space makes of them`.

---

### Task 7: Measure, set the numbers, write the notes

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (`FixRule.TAPS`), tests that pin its values
- Create: `docs/wp7-notes.md`, `suffix-engine/data/taps-report.txt`
- Modify: `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (the chosen numbers under 7.11)

- [ ] **Step 1:** Run `./taps.sh`. If it takes more than 20 minutes, raise `every` and say so in the notes.
- [ ] **Step 2: Choose `FixRule.TAPS` from the rule table**, at the middle finger:
  - Only rules whose risk (correct unknown words changed) is at most the package 6 rule's on the same taps qualify.
  - Among those, take the one with the highest "fixed right minus three times fixed wrong" over all wrong-letter words. A wrong fix counts as three missed ones, the trade package 6 made when it chose its margin.
  - `threeWrongFrom` is taken only if the share fixed wrong among words with three wrong letters is no higher than among words with two.
  - `startSupport` is finite only if, in the cost of Task 4, a fix is named for at most 0.5% of the starts; otherwise off, and the notes say what it would have gained.
  - Check the chosen rule at the narrow and the wide finger: if its risk exceeds the package 6 rule's there, move to the next higher floor in the table.
  - If the best rule is at the edge of the tested values (lowest or highest floor), add values beyond it to `Main` and run again.
- [ ] **Step 3:** Write the values into `FixRule.TAPS`, adjust the tests that pin them, run `./gradlew :engine:test :cli:test` → PASS, run `./taps.sh` once more so that `data/taps-report.txt` shows the final rule.
- [ ] **Step 4:** Check that the app still builds and its tests pass: `cd /home/kadirhas/keyboard && . suffix-engine/env.sh && export ANDROID_HOME=$HOME/.local/share/ekle-toolchain/android-sdk && ./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.*'` → PASS.
- [ ] **Step 5:** Write `docs/wp7-notes.md` in the form of `docs/wp6-notes.md`: what the engine does now; how to try it (`demo.sh` with the tap notation, with real output); the measurement with its unit, denominators and the three fingers side by side, package 6 rule next to the new one; the owner's case; why these numbers; what is assumed (the scatter) and what the numbers therefore do and do not show; the hand-offs for the keyboard half (touch points from `Suggest.kt`, `keptLetters` for a tapped form, the emulator check of what 0.5.0 does with `feldi` and `bie` before the Task 4 fix is let through, time on the phone). Put the chosen numbers into design 7.11.
- [ ] **Step 6:** Commit: `docs: what the simulated finger measured, and the numbers chosen from it (work package 7, engine half)`.

Stop here. The keyboard half gets its own plan after the owner has seen the numbers.
