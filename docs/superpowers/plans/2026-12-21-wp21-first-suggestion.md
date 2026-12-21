# Work package 21: letters that are no word, and the keyboard's own first suggestion — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In a sentence the keyboard does not take for Turkish, typed letters that are no word are written at the space as HeliBoard's own first suggestion when the touches and the word's count speak for it (`wjst` → `what`, `toge4jer` → `together`), a string that was meant stays, and the bench proves it on the four recordings before the keyboard is touched; version 0.14.0.

**Architecture:** The engine gets one new question, free of any word data: how strongly do the touches speak for reading the typed letters as one given word (`WordReadings.of`). A small rule object beside `SpaceRule` (`FirstSuggestion`) turns that support and the word's count into a yes or no, with its numbers in `FixRule`. The keyboard asks it in `Suggest.kt` about the first suggestion of HeliBoard's list, only where neither HeliBoard nor the engine writes anything, and hands a yes on as an engine fix, so the space, the bar and the take-back use the existing path. The bench asks the same object with the candidate it reads from the recorded bar.

**Tech stack:** Kotlin (app, and the engine and cli modules under `suffix-engine/`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, Python with `adb` for the emulator list.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.20. For the terms it builds on: 7.13 (the bench, `SpaceRule`), 7.17 (digits towards another language, the mark of a taken-back word) and `docs/wp13-notes.md`.

## Global constraints

- **Nothing changes outside the new rule.** Before Task 1 the reports are made once on `main`'s state and kept in a folder outside the repository: `replay.sh` on the four recordings in one call, `taps.sh`, `plain.sh`, `eval.sh`. After Task 2, after Task 4 and at the end they print the same, apart from lines with times and the new rows and blocks. The proof block of each recording never changes. A recording's path is given on the command line and written nowhere in the repository.
- **No word of a real recording in the repository:** not in tests, notes, commit messages or this plan. From a replay only counts are written down. Examples are made up (`wjst`, `toge4jer`).
- **Anti-goals of 7.20:** a keyboard with Turkish as its only language behaves as 0.13.1; a word HeliBoard corrects itself and a word the engine fixes today are written as in 0.13.1; in a sentence the keyboard takes for Turkish, by the words before (`packSentence`) or by the bar's language (`sentenceIsInPackLanguage`), nothing changes.
- **What 7.17 leaves, stays:** letters with a digit that 7.17 reads as two words without deciding (`hea4`) are not written by this rule. A digit is read as a letter only under 7.17's two conditions (`FixRule.otherLanguageSupport` 0.3 and `FixRule.otherLanguageDepth` 0.4).
- **The values of 7.20, where it pins them:** from three characters; the sketch's starting numbers are a factor of 1.08 for each point of the count, a floor of 100, two wrong letters up to three typed characters and three from four, one letter too many 0.05 (0.2 beside its like) and one missing 0.02 (the bench's `length` rows). The floor, the factor and the wrong-letter limits are set in Task 3 and nowhere else. The gate: 3 newly right for each newly broken and 5 newly right in all, counted against the rule of 0.13.1 on every session.
- With every rule that exists today (`FixRule.KEYBOARD`, `PLAIN`, `withNames()`, `withOtherLanguageDigits()`) every answer of the engine and every row of the bench stays what it is; no existing test is changed except where a signature gains a parameter with a default.
- The engine module stays free of Android code, keyboard layouts and Turkish rules: JVM 11 bytecode, no dependency besides the Kotlin standard library.
- Version 0.14.0, version code 24. No tag, no merge into `main` and no push in this plan: each needs the owner's word at the stop.
- Build and test the engine and cli from `suffix-engine/` after `. ./env.sh`: `./gradlew -q :engine:test :cli:test`; totals are read from `*/build/test-results/test/*.xml`. App tests from the repository root with `ANDROID_HOME` set to the toolchain's SDK: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time. `InputLogicTest` has one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- Work goes on on the branch `wp21-first-suggestion`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- **A string that was meant and lies one key from a common word** (a user name such as `jonh`, an abbreviation, a product name). Touched in the middle of its keys it stays: `lettersTouchedInTheMiddleOfTheirKeysAreNoReading` (Task 1), `` `a string typed in the middle of its keys stays` `` (Task 4). Touched towards the other key it is changed once, one backspace puts it back, and it is not changed again: `` `a suggestion fix taken back is left alone` `` (Task 4).
- **Letters the pack's alphabet lacks (`q`, `w`, `x`) and a capital.** `Wjst` at the start of a sentence becomes `What`; a typed capital `I` on the Turkish layout reads as the `i` of an English word; a taken-back string with `w` in it is still remembered. Tests `aCapitalIIsTheIOfTheWord`, `lettersOutsideThePacksAlphabetAreRead` (Task 1), `` `a suggestion fix keeps the typed capital` ``, `` `a taken-back string with w is left alone` `` (Task 4).
- **The first word of a Turkish sentence, and Turkish alone.** A Turkish form no list has, typed first in a field while the bar's language is Turkish, stays; with no other language enabled nothing is asked. Tests `` `where the bar's language is the pack's nothing is written` ``, `` `with Turkish alone letters that are no word stay` `` (Task 4), `inASentenceOfThePackNothingIsWritten` (Task 1).
- **Fields and states where no fix is written today:** correction switched off, a field without suggestions, a word reopened with backspace, letters behind a tapped form (`keptLetters`), mostly capitals, a suggestion that continues the typed letters (`grea` → `great` stays, the word may be unfinished). Tests `theLettersOfATappedFormAreNeverRead` (Task 1), `` `a reopened word is left by the suggestion rule` ``, `` `a continued word is left by the suggestion rule` `` (Task 4).
- **A candidate that is no word of another language's list, or none at all:** an emoji, a contact's name, a word of the pack's language, an empty list, a candidate with a space or a digit in it. Nothing is written. Tests `aCandidateWithoutACountIsNeverWritten` (Task 1), `` `a suggestion of the pack's language is not written by the rule` `` (Task 4).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/WordReading.kt` (new) | how strongly the touches speak for reading typed letters as one given word |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/FirstSuggestion.kt` (new) | the rule: when the space may write the first suggestion |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (modify) | the rule's numbers in `FixRule`, `withFirstSuggestion()` |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/ReplayCases.kt`, `Replay.kt`, `ReplayReport.kt`, `Main.kt` (modify) | the candidate from the recorded bar; the rule in an outcome; rows against 0.13.1; the kept strings; a session of 0.14.0 |
| `suffix-engine/cli/src/test/resources/made-up-recording-0.14.txt` (new) | a made-up session of 0.14.0 |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`, `SuffixBar.kt`, `KeyboardPicture.kt` (modify) | the question on the keyboard; the fix remembered for a take-back; every keyboard's rule |
| `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (modify) | the rule asked where nothing else writes |
| `app/src/recorder/.../recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/.../recording/Recording.kt` (modify) | the candidate, its support and count on the `engine` line; `by` `suggestion` |
| `suffix-engine/emulator/suggestion-list.txt` (new) | the made-up list for the emulator |
| `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `docs/wp21-notes.md` (new), the design document (modify) | version 0.14.0 and the record |

---

### Task 1: The engine says how strongly the touches speak for a word, and the rule decides

**Files:**
- Create: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/WordReading.kt`, `FirstSuggestion.kt`
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (`FixRule`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/WordReadingTest.kt`, `FirstSuggestionTest.kt` (new)

**Interfaces:**
- Consumes: `Meant.at(index, typed): List<LetterGuess>`, `Meant.digitDepth`, `Meant.keptLetters`, `Meant.rule`, `Change`, `TapModel.fromKeyCentres` and `KeyGrid` as `PersonalEngineTest` and `KeyGridTest` build them for made-up keys.
- Produces:
  - `FixRule` gains, each with the default given: `firstSuggestion: Boolean = false`, `suggestionFloor: Double = 100.0`, `suggestionPoint: Double = 1.08`, `suggestionShortest: Int = 3`, `suggestionWrongShort: Int = 2` (up to three typed characters), `suggestionWrongLong: Int = 3` (from four), `suggestionExtra: Double = 0.05`, `suggestionExtraNear: Double = 0.2`, `suggestionMissing: Double = 0.02`, `suggestionAhead: Double = 0.0` (0: a second suggestion is not looked at), `suggestionAnySentence: Boolean = false`, `suggestionBarSentence: Boolean = false`, `suggestionOverWords: Boolean = false`; and `fun withFirstSuggestion(): FixRule = copy(firstSuggestion = true)`.
  - `class WordReading(val support: Double, val wrong: Int, val changes: Set<Change>)`
  - `object WordReadings { fun of(typed: String, word: String, meant: Meant): WordReading? }`
  - `object FirstSuggestion` with
    `class Facts(val typedIsWordOfAList: Boolean, val engineKnowsTyped: Boolean, val leftAlone: Boolean, val packSentence: Boolean, val barInPackLanguage: Boolean, val typedCount: Int = 0)`,
    `fun score(reading: WordReading, count: Int, rule: FixRule): Double`,
    `fun writes(typed: String, candidate: String, count: Int, meant: Meant, facts: Facts, second: Pair<String, Int>? = null): WordReading?` (the reading if the space may write `candidate`, else null).

**What `WordReadings.of` does** (the tests below pin it; the body is the implementer's):
- Both texts are compared in small letters made with `Locale.ROOT`; a typed capital `I` counts as `i`. An apostrophe in `word` is skipped at no cost. Anything in `word` besides letters and apostrophes: null.
- A typed letter equal to the word's letter costs nothing. A different one needs a guess of `meant.at(index, typedLetter)` with that letter: kinds `NEIGHBOUR` and `MIX_UP` count with their support; kind `DIGIT` only with a support of at least `rule.otherLanguageSupport` and `meant.digitDepth(index, digit)` of at least `rule.otherLanguageDepth`. No such guess: no reading that way.
- A digit in `typed` is always read as a letter, never kept and never dropped.
- At most one change of length: one typed letter dropped (support times `suggestionExtraNear` if the letter repeats the typed letter beside it or is a `NEIGHBOUR` guess of it, else `suggestionExtra`), or one letter of `word` added (times `suggestionMissing`). Each counts as one wrong letter.
- Positions below `meant.keptLetters` must be equal and nothing is dropped or added among them.
- Wrong letters in all: at most `suggestionWrongShort` for `typed.length <= 3`, else `suggestionWrongLong`. Of all ways to read, the one with the highest support is returned; `typed` equal to `word` after lowering and without apostrophes gives support 1.0 and wrong 0.

**What `FirstSuggestion.writes` does:** null unless all hold: `meant.rule.firstSuggestion`; `typed.length >= suggestionShortest`; `typed` is letters, or letters and digits; `count > 0`; not `facts.engineKnowsTyped`, not `facts.leftAlone`; not `facts.packSentence` and not `facts.barInPackLanguage` (with `suggestionBarSentence` only `packSentence` is looked at, with `suggestionAnySentence` neither); `facts.typedIsWordOfAList` is false (with `suggestionOverWords`: or `count - facts.typedCount >= rule.otherLanguageAhead`); a reading exists with `wrong >= 1` or a skipped apostrophe; `score >= suggestionFloor`, where `score = count + ln(support) / ln(suggestionPoint)`; and, with `suggestionAhead > 0` and a `second` that has a reading, the candidate's score is at least `suggestionAhead` points above the second's.

- [ ] **Step 1: Write the failing tests** in `WordReadingTest.kt`, on a made-up row of keys with touch points as `PersonalEngineTest` makes them (a helper `meantOf(typed, touches, rule = FixRule.KEYBOARD.withNames().withOtherLanguageDigits().withFirstSuggestion())`):

  - `theSameLettersReadWithFullSupport`: `of("what", "what", m)` has support 1.0, wrong 0.
  - `aLetterTouchedTowardsItsNeighbourIsRead`: `wjst` with `j` touched on the border to `h` and `s` on the border to `a` reads as `what` with wrong 2 and support above 0.2.
  - `lettersTouchedInTheMiddleOfTheirKeysAreNoReading`: the same letters touched in the middle of `j` and `s`: support below 0.001 (or null).
  - `aLetterThatIsNoNeighbourIsNoReading`: `wpat` as `what`: null.
  - `anApostropheCostsNothing`: `dont` as `don't`: support 1.0, wrong 0; `dpnt` with `p` touched towards `o` as `don't`: wrong 1.
  - `oneLetterTooManyAndOneMissing`: `whaat` as `what`: support 0.2, wrong 1; `whqat` (`q` no neighbour of `h` or `a` on the made-up keys) as `what`: 0.05; `wht` as `what`: 0.02; `wt` as `what`: null (two missing).
  - `aDigitIsReadOnlyBelowItsKeyAndWithSupport`: `toge4jer` with `4` touched 0.5 rows below its middle towards `t` and `j` towards `h` reads as `together`, wrong 2; with `4` touched in the middle of its key: null; with a digit left over (`toge4her` as `toge4her`): null.
  - `theLettersOfATappedFormAreNeverRead`: `keptLetters = 2`, a wrong letter at position 0: null.
  - `moreWrongLettersThanTheRuleAllows`: three wrong letters in a three-letter word: null; in a four-letter word: a reading.
  - `aCapitalIIsTheIOfTheWord`: typed `Into` and typed `In4o` (digit low, towards `t`) read as `into`.
  - `lettersOutsideThePacksAlphabetAreRead`: `qyick` with `y` towards `u` reads as `quick`.

  and in `FirstSuggestionTest.kt` (facts default to "no word, engine knows nothing, not left alone, no pack sentence, bar not in the pack's language"):

  - `aCommonWordTheTouchesSpeakForIsWritten`: `wjst` → `what`, count 190, border touches: not null.
  - `aRareWordNeedsMoreFromTheTouches`: the same touches, count 60: null; with `suggestionFloor = 40.0`: not null.
  - `theScoreIsTheCountLoweredByTheSupport`: `score(WordReading(1.0, 1, …), 150, rule) == 150.0`; with support `1 / 1.08`: `149.0` (within 1e-9).
  - `aCandidateWithoutACountIsNeverWritten`: count 0: null.
  - `inASentenceOfThePackNothingIsWritten`: `packSentence = true`: null; `barInPackLanguage = true`: null; the latter with `suggestionBarSentence = true`: not null.
  - `whatTheEngineKnowsOrWasTakenBackStays`: `engineKnowsTyped`, `leftAlone`, `typedIsWordOfAList` each alone: null.
  - `shorterThanThreeStays`: `wj` → `we`: null; with `suggestionShortest = 2`: not null.
  - `theRuleSwitchedOffWritesNothing`: under `FixRule.KEYBOARD`: null.
  - `aSecondSuggestionCloseBehindHoldsItBack`: with `suggestionAhead = 10.0`, a second word with the same reading and a count 5 lower: null; 20 lower: not null; with `suggestionAhead = 0.0` both: not null.
  - `aWordOfAnotherListYieldsOnlyOnTheBenchRow`: `typedIsWordOfAList = true`, `typedCount = 100`, count 140: null; with `suggestionOverWords = true`: not null; with count 120: null.

- [ ] **Step 2: Run them** (`./gradlew -q :engine:test --tests '*WordReadingTest*' --tests '*FirstSuggestionTest*'`); expected: do not compile, `WordReadings` is not defined.
- [ ] **Step 3: Add the `FixRule` fields and `withFirstSuggestion()`** to `Meant.kt`, with a KDoc line each that names 7.20.
- [ ] **Step 4: Write `WordReading.kt`**: a walk over the typed letters and the word's letters with the best support kept; no word data, no engine state.
- [ ] **Step 5: Write `FirstSuggestion.kt`** as described above.
- [ ] **Step 6: Run the engine's tests** (`./gradlew -q :engine:test`); expected: all pass, the count is the count before plus the new tests.
- [ ] **Step 7: Commit** (`feat: the engine says how strongly the touches speak for a word, and when the first suggestion may be written`).

### Task 2: The bench asks the rule with the recorded bar's first word

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/ReplayCases.kt` (`RecordedBar`, where a `bar` line is read), `Replay.kt` (`outcome`, `Outcome`, `Gap`, `ruleOf`), `ReplayReport.kt`, `Main.kt` (`replaySettings`)
- Test: `ReplayCasesTest.kt`, `ReplayTest.kt`, `ReplayReportTest.kt`, with `MadeUpReplay.kt` for the made-up session

**Interfaces:**
- Consumes: Task 1's `WordReadings`, `FirstSuggestion`, `FixRule.withFirstSuggestion()`; `Replay.counting(asking)` for a word's count, `Case.barSentence`, `Case.packSentence`, `RecordedFacts.inPackDicts`, `inOtherLanguage`, `stockCorrection`, `Replay.ask(...)`'s `Said`, `PersonalEngine.isLeftAlone`.
- Produces:
  - `RecordedBar(words, willWrite, stock, kinds: List<String> = emptyList())` with `fun firstOfTheKeyboard(typed: String): String?` (the first word of kind `heliboard` that is not the typed word, capitals aside; null if the line has none) and `fun secondOfTheKeyboard(typed: String): String?`.
  - `Gap.NO_CANDIDATE`: the rule could act and the bar line holds no word of the keyboard's own.
  - `Outcome` gains `bySuggestion: Boolean = false` (the word written is the rule's).
  - `Setting` gains `against: String? = null`: the row is counted against the row of that name, not against today's.
  - Rows in `Main.kt`, each a whole rule built on `Replay.ruleOf("0.13.1")`: `as 0.13.1` (the base, no change), `first suggestion, floor 60`, `80`, `100`, `120`, `140`; `first suggestion, point 1.05` and `1.12` (floor 100); `first suggestion, second 10 behind` (`suggestionAhead = 10.0`); `first suggestion, from 2 characters`; `first suggestion, where the bar's language is the pack's`; `first suggestion, in any sentence`; `first suggestion, a continued word too`; `first suggestion, also over words of another list` (`suggestionOverWords`); all with `against = "as 0.13.1"`.

- [ ] **Step 1: Write the failing tests.**
  - `ReplayCasesTest.aBarLineKeepsTheKindOfEachWord`: a made-up `bar` line with words of kinds `typed`, `continuation`, `heliboard`, `heliboard`: `firstOfTheKeyboard` is the third word, `secondOfTheKeyboard` the fourth; a line without the field `kind` (older than the field): null.
  - `ReplayTest.theFirstSuggestionIsWrittenWhereNothingElseWrites`: a made-up session in which `wjst` (border touches) ends at a space after an English word, the bar holds `what` as the keyboard's first word, the lists count it 190: under `ruleOf("0.13.1")` the outcome writes `wjst`, under `.withFirstSuggestion()` it writes `what` and `bySuggestion` is true.
  - `ReplayTest.whereTheKeyboardsOwnCorrectionIsWrittenTheRuleIsNotAsked`: the same with `stock` true on the bar line: the outcome writes the stock word under both rules.
  - `ReplayTest.whereTheEngineHasAFixTheRuleIsNotAsked`: typed letters the engine fixes into a word of the made-up pack: the same word under both rules.
  - `ReplayTest.aBarWithoutAWordOfTheKeyboardIsUndecidable`: the made-up session's bar line holds only `typed` and `continuation`: `gap == Gap.NO_CANDIDATE` under the new rule, null under the old.
  - `ReplayTest.inASentenceOfThePackTheRuleWritesNothing`: the case with `packSentence` true, and with `barSentence` true: `wjst` stays.
  - `ReplayTest.aSessionOf014IsAnsweredUnderTheNewRule`: `Replay.ruleOf("0.14.0-recording").firstSuggestion` is true, `ruleOf("0.13.1").firstSuggestion` false.
  - `ReplayReportTest.aRowIsCountedAgainstTheRowItNames`: two settings, `as 0.13.1` and one `against` it, on a made-up session of 0.11 with a digit slip 0.12 fixes: the second row's newly right is 0 for that word (it is right in the base already), where against today's it would be 1.
  - `ReplayReportTest.theReportSaysFirstHowManyWordsAreUndecidableForTheRule` and `...countsTheKeptStringsARowChanges`: the block of Step 4 names both counts for the made-up session.
- [ ] **Step 2: Run them** (`./gradlew -q :cli:test --tests '*ReplayCasesTest*' --tests '*ReplayTest*' --tests '*ReplayReportTest*'`); expected: do not compile.
- [ ] **Step 3: Read the kinds** of a `bar` line into `RecordedBar` (the field is `kind` on each word; absent on lines older than the field) and add `firstOfTheKeyboard`, `secondOfTheKeyboard`.
- [ ] **Step 4: Ask the rule in `Replay.outcome`**, after the engine's own fix and the keyboard's own correction: only where `stockWord == null` and the engine's fix is not written. The facts: `typedIsWordOfAList` = `facts.inPackDicts || facts.inOtherLanguage` (without recorded facts: the `Asking` of the case), `engineKnowsTyped` = the answer's source is none of `NONE` and `CORRECTED`, or `typedIsWord`, or `restored`, or `said.keepsAsTyped`; `leftAlone` from the table at `case.tableAt`; `packSentence`, `barInPackLanguage` from the case; counts from `counting(asking)`. The space's conditions are `SpaceRule.mayWrite(facts, FixFor.UNKNOWN_LETTERS, packSentence = false, fixReplacesEveryDigit = true)`, which the row `a continued word too` asks with both `continued` flags false. A candidate that 7.17 leaves undecided (the engine's answer has `otherLanguage` and no clear fix) is not written. No keyboard word on the line where every other condition holds: `Gap.NO_CANDIDATE`. From 0.14.0 the candidate is the recorded one (Task 5).
- [ ] **Step 5: The report.** `Setting.against`; a block "The first suggestion, against 0.13.1" after "Rules next to today's" with, in this order: the words undecidable for want of a candidate, of the words the rule could act on; then per row right, wrong, left, newly right (whole + rebuilt), newly broken, each also split into letters only and with a digit; then per row "Strings that are no word and were kept: N, changed: M" (typed right, written as typed, not a word of a list), letters only and with a digit; the verdict of `ReplayReport.verdict` per row. `--half` works on the block as on the others.
- [ ] **Step 6: `ruleOf`**: a version of 0.14 or later is `newest.withFirstSuggestion()`.
- [ ] **Step 7: Run the cli's and the engine's tests**; expected: all pass. Run the four reports of the global constraints; expected: the same as before the package apart from times, the new rows and the new block.
- [ ] **Step 8: Commit** (`feat: the bench asks the first-suggestion rule with the recorded bar`).

### Task 3: The gate, on the four recordings

Nothing is written into the repository in this task but numbers.

- [ ] **Step 1: Replay** the four recordings in one call with the app's word lists (`suffix-engine/replay.sh <the four files>`), once whole, once with `--half 0`, once with `--half 1`. Keep the three reports outside the repository.
- [ ] **Step 2: Read the undecidable share first.** If more than one word in ten of those the rule could act on is undecidable, stop and report to the owner before any other number.
- [ ] **Step 3: Set the numbers.** For each half, the row with the most newly right at 3 for each newly broken; the rule keeps the floor, the point and the wrong-letter limits that hold on both halves (the stricter floor of the two). If a row other than the plain ones (`second 10 behind`, `from 2 characters`, `where the bar's language is the pack's`, `a continued word too`) is clearly better on both halves, say so in the notes and take it into the rule; `in any sentence` and `also over words of another list` are reported only.
- [ ] **Step 4: Judge.** With those numbers over all sessions: at least 5 newly right and 3 for each newly broken, and in neither half more newly broken than newly right. If a half decides fewer than five words, say so.
- [ ] **Step 5: Where the line turns on kept strings,** write the kept strings a row changes, each with what the row would write and the sentence around it, into a file outside the repository for the owner to read (as for package 13), and stop.
- [ ] **Step 6: Write `docs/wp21-notes.md`:** the tables (counts only), the numbers chosen and why, the row for package 16 with its counts, and the verdict. Put the chosen numbers into `FixRule`'s defaults and into `Main.kt`'s rows if they differ from Task 1's; run the engine's and the cli's tests. Commit (`docs: the first-suggestion rule on the four recordings`).
- [ ] **Step 7: Stop if the gate is not met.** Tasks 4 to 6 wait for the owner's word; Task 7 then records the bench alone.

### Task 4: The keyboard writes it

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardPicture.kt` (the rule of every keyboard gains `withFirstSuggestion()`), `SuffixChain.kt`, `SuffixBar.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt`
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`, `SuggestTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`, `KeyboardLettersTest.kt`

**Interfaces:**
- Consumes: Task 1's `FirstSuggestion.writes`, `WordReading`; `SpaceRule.mayWrite`; `SuffixChain.answer`, `keepsAsTyped`, `otherWordCounts`, `sentenceIsInPackLanguage`, `isWordOfDictionaries`, `otherWords`; `PersonalEngine.isLeftAlone`, `leaveAlone`.
- Produces:
  - `SuffixChain.suggestionFix(typed: String, candidate: String, second: String?, points: TouchPoints?, packSentence: Boolean, answer: PersonalEngine.Answer): SuggestionFix?` (`answer` is the engine's answer for the same letters, which `SuffixBar.answer` has just got and keeps in `lastEngineAnswer`: the engine is not asked a second time) with `class SuggestionFix(val word: String, val support: Double, val count: Int)`; it builds the facts (as Task 2 Step 4 does on the bench) and asks `FirstSuggestion.writes`. It also remembers the pair (`typed`, `word`) it last said yes to.
  - `SuffixBar.suggestionFix(typed, capsMode, first: SuggestedWordInfo?, second: SuggestedWordInfo?, points, packSentence): SuggestedWordInfo?`: null unless `first` comes from a dictionary of a language other than the pack's; the entry is written with the typed capital under `Locale.ROOT`, kind as an engine fix has it.
  - `SuffixChain.fixTakenBack` marks `typed` as left alone when (`typed`, `written`) is the remembered pair.

- [ ] **Step 1: Write the failing tests** (Turkish layout with English enabled, made-up dictionaries as the tests of 7.17 set them up; touches at exact points):
  - `InputLogicTest`: `` `letters that are no word become the first suggestion` `` (`today wjst ` with border touches → `today what `); `` `a string typed in the middle of its keys stays` ``; `` `a suggestion fix keeps the typed capital` `` (`Wjst ` at the start → `What `); `` `a digit and a second mistake are fixed` `` (`today toge4jer ` → `today together `); `` `two words for a digit stay undecided` `` (`today hea4 ` touched between `r` and `t` stays, as in 0.13.1); `` `a suggestion fix taken back is left alone` `` (one backspace gives `wjst`, the same touches typed again stay); `` `a taken-back string with w is left alone` ``; `` `where the bar's language is the pack's nothing is written` ``; `` `after a word only Turkish has nothing is written` ``; `` `with Turkish alone letters that are no word stay` ``; `` `a reopened word is left by the suggestion rule` ``; `` `a continued word is left by the suggestion rule` ``; `` `with correction off the suggestion rule writes nothing` ``.
  - `SuggestTest`: `` `a word HeliBoard corrects itself is its own` `` (the rule is not asked: the written word and the list are as in 0.13.1); `` `a suggestion of the pack's language is not written by the rule` ``; `` `the suggestion fix leads the bar and the typed word stays within reach` `` (the fix at `SuggestedWords.INDEX_OF_AUTO_CORRECTION`, the typed word in the list).
  - `SuffixChainTest`: `` `the facts of the suggestion rule` `` (a word of a list, a word of the user's written twice, a left-alone string: each null); `KeyboardLettersTest`: every keyboard's rule has `firstSuggestion`.
- [ ] **Step 2: Run them**, one class at a time; expected: fail (the new ones), the others pass.
- [ ] **Step 3: `KeyboardPicture`**: the rule gains `withFirstSuggestion()` where it gains `withOtherLanguageDigits()`.
- [ ] **Step 4: `SuffixChain.suggestionFix` and the remembered pair; `fixTakenBack`.** Where nothing is learned (as `fixTakenBack` says today) no mark is kept.
- [ ] **Step 5: `SuffixBar.suggestionFix`.**
- [ ] **Step 6: `Suggest.kt`**, in the block that computes `engineFix`: where `engineFix == null`, `!hasAutoCorrection` and the answer names no fix for the space, ask `SuffixBar.suggestionFix` with `suggestionsContainer.firstOrNull()` and the entry behind it; write it only if `SpaceRule.mayWrite(spaceFacts, FixFor.UNKNOWN_LETTERS, packSentence = false, fixReplacesEveryDigit = true)`; then treat it as `engineFix` (it leads `SuffixBar.merge` as a fix, `hasAutoCorrection = true`). Mark the lines `// Eklemeli` as the neighbours are.
- [ ] **Step 7: Run the app's test classes** named above and `SuffixBarTest`, `ShownEntriesTest`, `RecordingTest`, `RecordingLinesTest`; expected: all pass but HeliBoard's one known failure.
- [ ] **Step 8: Commit** (`feat: letters that are no word are written as the first suggestion when the touches speak for it`).

### Task 5: The recording says it, and the bench replays 0.14.0

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `Suggest.kt` (the call), `suffix-engine/cli/.../ReplayCases.kt` (`RecordedFacts`, `factsOf`), `Replay.kt`
- Create: `suffix-engine/cli/src/test/resources/made-up-recording-0.14.txt`
- Test: `RecordingLinesTest`, `RecordingTest` (app), `RecordingFileTest`, `ReplayTest` (cli)

**Interfaces:**
- Produces: `Recording.engine(...)` gains `suggestion: String?`, `suggestionSupport: Double`, `suggestionCount: Int`, `suggestionWrites: Boolean` (last, in both source sets); the `engine` line gains `"suggestion": {"w", "support", "count", "writes"}` or `null`; `RecordingLines.decidedBy` answers `suggestion` for a word the rule wrote; `RecordedFacts` gains `suggestion: String? = null`, `suggestionWrites: Boolean? = null` (null for a recording older than 0.14.0).

- [ ] **Step 1: Write the failing tests:** the line's JSON with and without a candidate; `decidedBy` (`suggestion` before `engine` when the written word is the rule's); the reader takes the fields and leaves them null on the made-up recording of 0.12; on `made-up-recording-0.14.txt` (a made-up session in which the rule writes one word, leaves one for its touches and one is taken back) the bench's proof block agrees with every line, and the bench takes the candidate from the `engine` line, not from the bar.
- [ ] **Step 2: Run them**; expected: fail.
- [ ] **Step 3: Write the fields** in both `Recording.kt` and in `RecordingLines.kt`; the candidate is recorded whenever the rule was asked, written or not.
- [ ] **Step 4: Read them** on the bench and prefer them to the bar's first word.
- [ ] **Step 5: Run** the classes of Step 1 and the whole of `:engine:test :cli:test`; expected: pass. `.github/check-apks.sh` is run in Task 7.
- [ ] **Step 6: Commit** (`feat: the recording names the suggestion the rule looked at`).

### Task 6: On the emulator, against 0.13.1

- [ ] **Step 1: Write `suffix-engine/emulator/suggestion-list.txt`** in the style of `digit-list.txt` (made-up lines; a first line that checks the English list answers; marks for a letter touched towards a neighbour, added to `type_marks.py` with a test each if the marks it has do not reach a letter key's border): goal 1 (`wjst`, a word of six letters with one wrong key, a missing letter, `toge4jer`), touched towards the meant key and in the middle of the wrong one; a random string of letters and one of letters and digits; a name no list has; `hea4`; a fix taken back and typed again; the same line after a Turkish word and as the first word while the bar's language is Turkish; a word HeliBoard corrects itself.
- [ ] **Step 2: Type it** on the debug builds of 0.13.1 and of this branch, with Turkish, English and Swedish and with Turkish alone (a keyboard with cleared data, started twice before the run, see `docs/wp13-notes.md`). Expected: with English and Swedish every line as the list says on this branch, and on 0.13.1 only the lines the rule is for differ; with Turkish alone the two builds do not differ.
- [ ] **Step 3: Time** a bar update with and without the rule on ten words (the recording's `ms`); expected: no difference beyond the scatter.
- [ ] **Step 4: Add the counts to `docs/wp21-notes.md`** and commit (`test: the first-suggestion rule on the emulator`).

### Task 7: Version 0.14.0 and the record

- [ ] **Step 1: `app/build.gradle.kts`**: `versionCode = 24`, `versionName = "0.14.0"`. `CHANGELOG.md`: a section `## 0.14.0` that says what a user notices, with the made-up examples and what does not change (Turkish alone, Turkish sentences). `README.md`: one paragraph under "What it does today" and the status line. The design document: "Set in the build" under 7.20 and the state line of section 10. `docs/wp21-notes.md`: tests run with their counts, calls made while building, what was not built.
- [ ] **Step 2: Build both APKs** signed as for a release and run `.github/check-apks.sh <release.apk> <recording.apk>`; expected: passes. Type eight lines of the list on the signed build installed over a signed 0.13.1.
- [ ] **Step 3: One independent review** of the whole branch against 7.20 and this plan's Review Focus; fix what it finds, each with a test seen failing first.
- [ ] **Step 4: Run every report of the global constraints and every test class once more** on the final code; write the totals into the notes. Commit (`chore: version 0.14.0`).
- [ ] **Step 5: Stop.** Merge, push and the tag `v0.14.0` each wait for the owner's word.
