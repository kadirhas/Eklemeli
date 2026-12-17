# Work package 13: a digit hit for a letter in a word of another language, and an offer that can be seen — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A digit of the number row hit for the letter under it is fixed at the space also in a word of another enabled language (`toge4her` → `together`), a digit that was meant stays, and the offer for a typed word that may be a slip stands among the three words the strip shows; version 0.12.0.

**Architecture:** The engine already reads a word with digits towards the pack's language. Where that names no fix the space may write, it now also replaces each digit by a letter under it, as far as the tap speaks for that letter, and asks the caller whether the result is a word of another language: the same question the keyboard and the bench already answer from HeliBoard's word lists. The answer travels the existing way (`PersonalEngine.Answer` → `SuffixBar.answer` → `SpaceRule.mayWrite`), so the space, the bar, the take-back and the recording need no new path. The offer is moved once more after `Suggest.kt` has put the typed word into the list.

**Tech stack:** Kotlin (app, and the engine and cli modules under `suffix-engine/`), Gradle, kotlin.test, JUnit and Robolectric in the app's tests, Python with `adb` for the emulator list.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.17. For the digit fix of 0.8.0 that this extends: section 7.13 and `docs/wp8-notes.md`.

## Global constraints

- **Nothing changes outside the new kind.** After Task 1 the reports are made once on that state and kept in `/home/kadirhas/.local/share/eklemeli-wp13-before/`: `replay.sh` on the three recordings in one call, `taps.sh`, `plain.sh`, `eval.sh`. After Task 3, after Task 5 and at the end they print the same, apart from lines with times, the new rows, and from Task 7 on nothing else. The proof block of each recording (lines agreeing with the phone, words written as on the phone) never changes. A recording's path is given on the command line and written nowhere in the repository; the recordings are in `/home/kadirhas/.local/share/eklemeli-recordings/`.
- **No word of a real recording in the repository:** not in tests, notes, commit messages or this plan. From a replay only counts are written down.
- **Anti-goals of 7.17:** a wanted word with a digit is never changed (`mp3`, `win10`, `b2b`, `h264`, a number, a digit touched in the middle of its key); a keyboard with Turkish as its only language behaves as 0.11.1; the Turkish digit fix of 0.8.0 behaves as before.
- **The values of 7.17:** a digit is read as a letter only when the tap speaks for that letter with a support of at least 0.3 (the number a fix for the start of a word needs); two readings that are both words: the tap decides at the rule's margin (3.0), else the list's count decides when it is at least 30 points ahead on its scale of 0 to 255, else nothing is written and both are offered. The kind goes into the keyboard at 3 newly right for each newly broken and at least 5 newly right in all, counted over the three recordings (Task 4).
- With `FixRule.KEYBOARD`, `FixRule.PLAIN` and their `withNames()` every answer of the engine stays what it is; no existing test is changed except where a signature gains a parameter with a default.
- The engine module stays free of Android code, keyboard layouts and Turkish rules: JVM 11 bytecode, no dependency besides the Kotlin standard library.
- Version 0.12.0, version code 20. No tag, no merge into `main` and no push in this plan: each needs the owner's word at the stop.
- Build and test the engine and cli from `suffix-engine/` after `. ./env.sh`: `./gradlew -q :engine:test :cli:test`; totals are read from `*/build/test-results/test/*.xml`. App tests from the repository root with `ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time. `InputLogicTest` has one known failure of HeliBoard's own (`insertLetterIntoWordHangulFails`).
- Work goes on on the branch `wp13-digit-slips-other-languages`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- **A wanted word that reads as a word once its digit is a letter** (`co2` → `cow`, `ps5` → `psy` where a list has it). With the digit touched in the upper part of its key it stays; tests `aDigitTouchedInItsMiddleStaysInAWordOfAnotherLanguage` (Task 2), `` `a digit touched in its middle stays in a word of English` `` (Task 5). With the digit touched low it is changed once, one backspace puts it back, and it is not changed again: `aDigitWordTakenBackIsLeftAlone` (Task 3), `` `a digit fix of English taken back is left alone` `` (Task 5).
- **A capital at the start.** `Toge4her` at the start of a sentence becomes `Together`, and `In4o` becomes `Into`, not `İnto` and not left because `ın4o` was asked: the engine lowers the typed text with the pack's rules, where a capital `I` is `ı`. Tests `aCapitalIIsReadAsAnotherLanguageWritesIt` (Task 2), `` `a digit fix of English keeps the capital of its language` `` (Task 5).
- **Turkish as the only language, and a Turkish word first.** With no other language enabled no question is asked and nothing changes; with English enabled `geli5or` still becomes `geliyor`. Tests `withoutAnotherLanguageNothingIsRead` (Task 2), the two existing tests `` `a digit fix is written and taken back` `` and `` `a digit touched in its middle stays` `` unchanged, `` `with Turkish alone a digit in an English word stays` `` (Task 5).
- **Fields and states where no fix is written today:** correction switched off, a field without suggestions, a word reopened with backspace, a word that came from a tapped form (`keptLetters`), a password-like string with two digits (`a1b2c3`). Tests `aDigitInsideATappedFormIsNotRead`, `moreThanThreeDigitsAreNotRead` (Task 2), `` `a reopened word with a digit is left` `` (Task 5).
- **The offer under each way the strip shows the typed word.** Typed word hidden, typed word in the middle (HeliBoard's setting), a correction of HeliBoard's pending, a typed capital; and a bar with fewer than three words. Tests of Task 6, each asserting the offer's place in the strip, not its index in the list.

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/ReplayReport.kt`, `Main.kt` (modify) | a row is a change to the session's rule; the rows for the new kind |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt` (modify) | `Change.OTHER_LANGUAGE`; `FixRule.otherLanguageDigits`, `otherLanguageSupport`, `otherLanguageAhead`, `withOtherLanguageDigits()` |
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (modify) | the readings towards another language; a digit word left alone |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/DictWords.kt`, `Replay.kt`, `RecordingFile.kt`, `ReplayCases.kt` (modify) | how common a word is, for the bench; a session of 0.12.0 |
| `suffix-engine/cli/src/test/resources/made-up-recording-0.12.txt` (new) | a made-up session of 0.12.0 |
| `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardPicture.kt` (modify) | every keyboard's rule reads digits towards another language |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (modify) | the count question; `fixTakenBack` for a digit word |
| `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (modify) | the fix's capital in its own language; `keepOfferShown` |
| `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (modify) | the offer moved after the typed word is in the list |
| `app/src/recorder/.../recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/.../recording/Recording.kt` (modify) | the session's setting, the count questions |
| `suffix-engine/emulator/digit-list.txt` (new), `type_marks.py` (modify if a digit key is missing) | the made-up list |
| `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `docs/wp13-notes.md` (new), the design document (modify) | version 0.12.0 and the record |

---

### Task 1: A row of the bench is a change to the session's rule

Owed since 0.8.0: every row but `today` asks under a fixed rule built on `FixRule.TAPS`, so on a session of 0.8.0 or later it counts every digit fix, and since 0.11.0 every name, as broken.

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/ReplayReport.kt` (`Setting`, line 178 where a case's rule is chosen), `Main.kt` (`replaySettings`)
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/ReplayReportTest.kt`

**Interfaces:**
- Produces: `class Setting(val name: String, val change: (FixRule) -> FixRule, val spread: Double = TapModel.SPREAD, val shiftAcross: Double = 0.0, val shiftUp: Double = 0.0, val ofTheSession: Boolean = false)`. A case is asked under `setting.change(replay.recordedRule(case.session))`; for `ofTheSession` the change is not looked at.

- [ ] **Step 1: Write the failing test** `aRowStartsFromTheRuleOfItsSession` in `ReplayReportTest`: on the made-up recording of 0.11 (`made-up-recording-0.11.txt`), a setting `Setting("same", { it })` gives, for every case, the outcome of the `today` row (0 newly right, 0 newly broken, 0 bars disturbed).
- [ ] **Step 2: Run it** (`./gradlew -q :cli:test --tests '*ReplayReportTest*'`); expected: does not compile, `Setting` has no `change`.
- [ ] **Step 3: Change `Setting` and its use.** In `Main.kt` every row becomes the same change as before, applied to the session's rule: `{ it.copy(digits = true) }`, `{ it.copy(spellingYields = true) }` and so on; the two rows that name a whole rule stay whole (`"missed"` → `{ FixRule.MISSED }`, `"keyboard"` → `{ FixRule.KEYBOARD }`). The `length` rows copy their four values onto the session's rule.
- [ ] **Step 4: Run the cli tests;** all pass.
- [ ] **Step 5: Make the reports of this state** into `/home/kadirhas/.local/share/eklemeli-wp13-before/` (`replay-all.txt` from one `replay.sh` call with the three recordings, `taps.txt`, `plain.txt`, `eval.txt`). Check against the state before this task: every `today` row and every proof block is unchanged; in the other rows the count of newly broken words falls by the digit fixes and names the session's keyboard wrote, and no count of newly right words falls. The counts of each row before and after go into `docs/wp13-notes.md` (created here, Task 4 adds to it).
- [ ] **Step 6: Commit** `fix(bench): a row is a change to the rule of the session's keyboard`.

### Task 2: The engine reads a digit as a letter of a word of another language

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Meant.kt`, `PersonalEngine.kt` (`suggest`, `suggestWithoutNames`, `withDigits`)
- Test: `suffix-engine/engine/src/test/kotlin/suffixchain/engine/PersonalEngineTest.kt` (a new block behind the digit tests of 0.8.0)

**Interfaces:**
- Produces:
  - `Change.OTHER_LANGUAGE`, appended after `NAME`.
  - `FixRule.otherLanguageDigits: Boolean = false`, `otherLanguageSupport: Double = 0.3`, `otherLanguageAhead: Int = 30`, and `fun withOtherLanguageDigits(): FixRule = copy(otherLanguageDigits = true)`.
  - `PersonalEngine.suggest(typed, guessStems, isOtherWord, meant, packSentence, inDictionary, isOtherSmallWord, otherWordCount: (String) -> Int = { 0 })`: `otherWordCount` says how common a word of another language is on its list's scale of 0 to 255, 0 for no word. It is asked only when two readings are both words and the tap does not decide.
  - The answer for such a reading: `Source.CORRECTED`; `suggestions` are the readings that are words, the fix first; `fixes` holds one `Fix(text, count = 1, support, held = false, changed = <digits replaced>, changes = setOf(Change.DIGIT, Change.OTHER_LANGUAGE))` when a reading is clear and is empty when none is; `unknownTail` is the text's length.

The algorithm, since the tests do not pin its order:

```
withDigits(typed, ...):
  as today up to the pack's answer, but the pack is asked only where it is today
      (guessStems or rule.otherSentences); call its answer `pack` (may be null)
  if pack has a clear fix, or the rule has no otherLanguageDigits: return pack
  other = readings(typed)
  return other if it has a fix; else pack if not null; else other

readings(typed):
  text = typed in small letters by Locale.ROOT; give up unless it is letters and digits,
         at least rule.shortest long, with at most 3 digits
  for each digit at index i (not below meant.keptLetters):
      letters_i = meant.at(i, digit) of kind DIGIT with support >= rule.otherLanguageSupport,
                  the two best supported at most
      none: give up
  every combination (at most 8): support = product of its letters' supports
  keep those where isOtherWord(combination)
  none: null.  one: it is the fix.
  several, best support first: the first is the fix if its support >= rule.margin * the second's;
      else the one whose otherWordCount is at least rule.otherLanguageAhead above every other;
      else no fix.
```

- [ ] **Step 1: Write the failing tests.** Helpers beside `eightAt`: `private val other = FixRule.TAPS.copy(digits = true).withOtherLanguageDigits()`, a set of made-up English words `together`, `cat`, `car`, `cow`, `into`, `mp3` answered by `isOtherWord`, and counts `cat` 150, `car` 160, `cow` 120.
  - `aDigitIsReadAsALetterOfAWordOfAnotherLanguage`: `toge4her` with `t` 0.9 and `r` 0.4 at index 4, sentence not Turkish (`guessStems = false`) → `clearFix()?.text == "together"`, the fix's changes are `DIGIT` and `OTHER_LANGUAGE`, source `CORRECTED`.
  - `theSameInASentenceOfThePack`: the same with `guessStems = true` → `together`.
  - `aWordOfThePackComesFirst`: `ya8acak` with the helper of 0.8.0 under `other` → `yapacak`, and `isOtherWord` is not asked about any reading.
  - `aDigitTouchedInItsMiddleStaysInAWordOfAnotherLanguage`: `toge4her` with supports 0.04 and 0.01 → no fix, no suggestions.
  - `aListedWordWithADigitStays`: `mp3` with `e` 0.9 at index 2 → `Source.NONE`.
  - `aReadingThatIsNoWordIsLeft`: `win10` with full support for `q` and `p` → no fix.
  - `twoReadingsTheTapDecides`: `ca4` with `t` 0.9, `r` 0.2 → `cat`; with `r` 0.9, `t` 0.2 → `car`.
  - `twoReadingsTheCountDecides`: `ca4` with `t` 0.6, `r` 0.5 and counts `cat` 150, `car` 110 → `cat`.
  - `twoReadingsNeitherDecides`: `ca4` with `t` 0.6, `r` 0.5 and counts 150 and 160 → `clearFix() == null`, suggestions are `cat` and `car`.
  - `withoutTheSwitchNothingChanges`: under `FixRule.KEYBOARD.withNames()` `toge4her` answers as on `main` (`Source.NONE` outside a Turkish sentence).
  - `withoutAnotherLanguageNothingIsRead`: `isOtherWord = { false }` → no fix, and `otherWordCount` is never called.
  - `aDigitInsideATappedFormIsNotRead`: a `Meant` whose `keptLetters` is 5 → no fix for `toge4her`.
  - `moreThanThreeDigitsAreNotRead`: `a1b2c3d4` → no fix, `isOtherWord` asked once at most (for the text as typed).
  - `aCapitalIIsReadAsAnotherLanguageWritesIt`: `In4o` with `t` 0.9 at index 2 → fix `into` (the caller gives it its capital).
  - `aTwoLetterWordIsLeft`: `t5` → no fix (`shortest` is 3).
- [ ] **Step 2: Run them;** expected: do not compile (`withOtherLanguageDigits`).
- [ ] **Step 3: Implement** the three rule fields, the change and the readings as above.
- [ ] **Step 4: Run `:engine:test :cli:test`;** all pass, the digit tests of 0.8.0 unchanged.
- [ ] **Step 5: Commit** `feat(engine): a digit is read as a letter of a word of another language`.

### Task 3: A digit word whose fix was taken back is left alone

`PersonalEngine.leaveAlone` keys the table by letters (`tableKey`), so a word with a digit cannot be marked today, for either language.

**Files:**
- Modify: `suffix-engine/engine/src/main/kotlin/suffixchain/engine/PersonalEngine.kt` (`tableKey`, `withDigits`, `forget`)
- Test: `PersonalEngineTest.kt`

**Interfaces:**
- Produces: `leaveAlone(word)`, `isLeftAlone(word)` and `forget(word)` accept text with digits (key: `engine.normalizedWithDigits(word)`); `withDigits` answers `null` for a text that is left alone, before any question is asked.

- [ ] **Step 1: Write the failing tests** `aDigitWordTakenBackIsLeftAlone` (after `leaveAlone("toge4her")` the answer of Task 2's first test has no fix and no suggestions; the same for `ya8acak` under the rule of 0.8.0), `theMarkOnADigitWordOutlivesTheTablesFile` (write the table, read it, still left alone), `forgettingADigitWordEndsTheMark`.
- [ ] **Step 2: Run them;** expected: FAIL, the fix is still named.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `:engine:test`;** all pass.
- [ ] **Step 5: Compare** the four reports with `eklemeli-wp13-before`: the same.
- [ ] **Step 6: Commit** `feat(engine): a word with a digit can be left alone`.

### Task 4: The bench judges the new kind on the three recordings

**Files:**
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/DictWords.kt`, `Replay.kt` (constructor, `ask`), `Main.kt` (the `--dicts` wiring and `replaySettings`), `ReplayCases.kt` only if a fix with `OTHER_LANGUAGE` needs its kind named
- Test: `DictWordsTest.kt`, `ReplayTest.kt`
- Create: `docs/wp13-notes.md`

**Interfaces:**
- Consumes: Task 1's `Setting`, Task 2's rule and `otherWordCount`.
- Produces: `DictWords.counter(lists: List<Map<String, Int>>): (String) -> Int` (the highest count of the word, in small letters or with a first capital, over the lists; 0 if none has it); `Replay(..., otherWordCounts: ((String) -> Int)? = null)`, passed to `suggest`; rows `"digits, other languages"` = `{ it.withOtherLanguageDigits() }`, `"… support 0.05"` and `"… support 0.001"` = the same with `otherLanguageSupport` set; under the rule tables one line per such row, `Words with a digit the owner kept: <n>, changed under "<row>": <m>` (a kept word: typed with letters and a digit, written as typed, not taken back or retyped).

- [ ] **Step 1: Write the failing tests** `counterGivesTheHighestCountOfTheLists` (`DictWordsTest`), `theReportCountsKeptDigitWordsThatARowChanges` (`ReplayReportTest`: a made-up `mp3`-like word a list has stays and counts 1 kept, 0 changed; a made-up kept word that reads as a word with the digit touched low counts 1 kept, 1 changed) and `aDigitInAWordOfAnotherLanguageIsWrittenUnderItsRow` (`ReplayTest`, on a made-up case typed with `MadeUpReplay`: `toge4her` with the digit touched low, a list that has `together`; under the session's rule the outcome writes the typed text, under the new row `together`).
- [ ] **Step 2: Run them;** expected: do not compile.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run `:cli:test`;** all pass.
- [ ] **Step 5: Replay the three recordings** in one call and write into `docs/wp13-notes.md`, as counts only, for each recording and summed: the rows `today` and `digits, other languages` of the tables "Rules, in all" and "Rules, DIGIT" (right, wrong, left, typed right kept and changed, newly right, newly broken), the same for the two other supports, and how many answers rested on a word list. The recordings of 2026-12-10 and 2026-12-15 hold 8 and 15 such slips (7.17); how many of them the bench can decide is not known before this step.
- [ ] **Step 6: The gate.** If the summed row at support 0.3 has at least 5 newly right and at least 3 for each newly broken, go on. If not, write the counts into the notes and stop for the owner: Tasks 5, 7 and 8 wait, Task 6 (the offer) does not depend on it. If a lower support is clearly better at no cost in broken words, say so in the notes and keep 0.3: changing the number is the owner's decision at the stop.
- [ ] **Step 7: Commit** `feat(bench): rows for a digit in a word of another language`.

### Task 5: The keyboard writes it

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardPicture.kt` (the rule), `SuffixChain.kt` (`answer`, a count question beside `otherSmallWords`, `fixTakenBack`), `SuffixBar.kt` (`answer`: the fix's capital)
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`, `SuggestTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`

**Interfaces:**
- Consumes: `FixRule.withOtherLanguageDigits()`, `suggest(..., otherWordCount)`, `leaveAlone` for a digit word.
- Produces: `KeyboardPicture.rule` ends in `.withNames().withOtherLanguageDigits()` on every keyboard; `SuffixChain.otherWordCounts(current): (String) -> Int` (over the other enabled locales, `mainDictionaryFrequency` of the word in small letters and with a first capital, the highest); `SuffixChain.takeAskedCounts(): List<Pair<String, Int>>` for the recording, as `takeAskedSmall`; `fixTakenBack` also marks a typed text with digits when `written` is that text with every digit replaced by a letter and nothing else changed.

- [ ] **Step 1: Write the failing tests** in `InputLogicTest`, with `typeTurkishWithTouchPoints()`, `SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)`, English enabled as the tests around `` `a word of English at the start of a sentence` `` do, and `wordsByLanguage = mapOf("en" to setOf("together", "cat", "car", "into", "mp3"))`:
  - `` `a digit in a word of English is fixed and taken back` ``: `typeTapped("toge4her", low = setOf(4))`, space → `"together "`; delete → `"toge4her"`.
  - `` `a digit fix of English taken back is left alone` ``: after the above, space, then the same word typed again with a space → `"toge4her toge4her "`.
  - `` `a digit touched in its middle stays in a word of English` ``: `typeTapped("toge4her")`, space → `"toge4her "`.
  - `` `a listed word with a digit stays` ``: `typeTapped("mp3", low = setOf(2))` → `"mp3 "`.
  - `` `a digit fix of English keeps the capital of its language` ``: at the start of a field with automatic capitals, `In4o` typed low on the digit → `"Into "`.
  - `` `with Turkish alone a digit in an English word stays` ``: no other language enabled → `"toge4her "`.
  - `` `a reopened word with a digit is left` ``: type the word, space, backspace twice, retype the last letter, space → the digit stays.
  - `` `two readings without a clear one are both offered` `` (`SuggestTest`): `ca4` with the tap between the two letters and no counts → no correction, `cat` and `car` among the words of the result.
  - In `SuffixChainTest`: `takingBackADigitFixLeavesTheWordAlone` for an English and for a Turkish word, and `aChangedLetterTakenBackStillMarksNothing` (the rule for a wrong key is as before).
- [ ] **Step 2: Run the three classes;** expected: the new tests FAIL (the typed text stays).
- [ ] **Step 3: Implement.** The fix's capital: where the fix's changes hold `OTHER_LANGUAGE`, `SuffixBar.answer` capitalises with `Locale.ROOT` in place of the pack's locale.
- [ ] **Step 4: Run** `InputLogicTest`, `SuggestTest`, `SuffixChainTest`, `SuffixBarTest`, `KeyboardLettersTest`; all pass but the known failure.
- [ ] **Step 5: Compare** the four reports with `eklemeli-wp13-before`: the same apart from the rows of Task 4.
- [ ] **Step 6: Commit** `feat: a digit hit for a letter is fixed in a word of another language`.

### Task 6: The offer stands where the strip shows it

Read from the code (7.17): `SuffixBar.withOffer` puts the offer third in the merged list; `Suggest.kt` then adds the typed word at index 0 and, when a correction is pending, the typed word has a capital, or `mCenterSuggestionTextToEnter` is on, once more at `indexOfTypedWord`. While a word is typed the strip leaves index 0 out (`SuggestionStripLayoutHelper.shouldOmitTypedWord` is true for the input style `TYPING`) and a strip of three shows indices 1, 2 and 3 (`getPositionInSuggestionStrip`: middle, left, right), so the offer at index 4 is hidden.

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (behind the block that adds the typed word a second time)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`, `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`
- Create: `app/src/test/java/helium314/keyboard/latin/suggestions/ShownEntriesTest.kt` (in the strip's package: the method it asks is visible only there)

**Interfaces:**
- Produces: `SuffixBar.keepOfferShown(list: MutableList<SuggestedWordInfo>, offer: String?, lastShown: Int)`: if the entry whose word is `offer` stands behind index `lastShown`, it is moved to `lastShown`; a list that is shorter, has no such entry, or has it in front, is left. `SuffixBar.shownWhileTyping(size: Int, stripSize: Int = 3): List<Int>`: the indices of a list of `size` entries that a strip shows while a word is typed (for 6 and 3: 1, 2, 3). `Suggest.kt` calls `keepOfferShown` for the input style `TYPING` with the offer's word and the last of those indices, behind the block that adds the typed word a second time.

- [ ] **Step 1: Reproduce on the emulator first.** Build the debug APK of this branch, switch on "Center suggestion text to enter"'s setting (`center_suggestion_text_to_enter`) and type the made-up pair of `` `a word that may be a typo gets an offer and no correction` `` with the tap towards the other key. Note in `docs/wp13-notes.md` what the strip shows with the setting off and on. If the offer is shown with the setting on, the reading of 7.17 is wrong: stop and find the real cause before changing code.
- [ ] **Step 2: Write the failing tests.** `SuffixBarTest`: `anOfferBehindTheShownEntriesMovesUp`, `anOfferInFrontStays`, `aShortListIsLeft`. `ShownEntriesTest`: `shownWhileTypingIsWhatTheStripShows` (for sizes 1 to 6 and a correction pending or not, `SuffixBar.shownWhileTyping(size)` holds exactly the indices to which `SuggestionStripLayoutHelper.getPositionInSuggestionStrip(index, willAutoCorrect, true, 1, 0)` gives a place from 0 to 2, taken in order until three are placed). `SuggestTest`, four tests named `` `the offer is shown with the typed word hidden` ``, `` `... with the typed word in the middle` ``, `` `... with a correction pending` ``, `` `... with a typed capital` ``: each builds the suggested words for the made-up pair of `` `a word that may be a typo gets an offer and no correction` `` under that case and asserts that the offer's index is in `SuffixBar.shownWhileTyping(list.size)`; and `` `a bar of two words with an offer is left` ``.
- [ ] **Step 3: Run them;** expected: "in the middle" and at least one more FAIL.
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run** `SuffixBarTest`, `SuggestTest`, `InputLogicTest`; all pass but the known failure. Repeat Step 1's typing: the offer is on the strip both ways; a screenshot of each goes beside the notes' text, outside the repository.
- [ ] **Step 6: Commit** `fix: the offer for a typed word stands where the strip shows it`.

### Task 7: The recording says it, and the bench replays 0.12.0

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `RecordingLines.kt`, `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`; `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingFile.kt`, `Replay.kt` (`ruleOf`, the file's answers)
- Create: `suffix-engine/cli/src/test/resources/made-up-recording-0.12.txt`
- Test: `RecordingLinesTest`, `RecordingTest`, `RecordingFileTest.kt`, `ReplayTest.kt`

**Interfaces:**
- Produces: the `session` line's `settings` gain `typedWordShown` (the value of `mCenterSuggestionTextToEnter`); a `bar` line gains `shown`, the indices into its `words` that the strip shows (`SuffixBar.shownWhileTyping` for the input style `TYPING`; otherwise the first three); an `engine` line's `asked` list may hold `{"w": …, "count": n}` beside `other` and `small`; its `changes` may hold `OTHER_LANGUAGE`. `RecordingFile` accepts an entry with exactly one of `other`, `small`, `count`. `Replay` answers a count from the file first, then from `otherWordCounts`. `Replay.ruleOf`: from 0.12 on `FixRule.KEYBOARD.withNames().withOtherLanguageDigits()`; a version that cannot be read is the newest.

- [ ] **Step 1: Write the failing tests:** `RecordingLinesTest` for the three new fields (`typedWordShown`, `shown`, an asked `count`); `RecordingFileTest` `aBarLineWithoutShownIsStillRead` (an older file); `RecordingFileTest` `anAskedCountIsRead` and `anAskedEntryWithTwoAnswersIsRefused`; `ReplayTest` `aSessionOfVersion012IsAnsweredWithDigitsOfOtherLanguages` and `ruleOfKnowsVersion012` (0.11.1 has the switch off, 0.12.0 and 1.0.0 on); the made-up session is typed by the keyboard's own test as for 0.11 and holds one digit fix of an English word and one word with two readings.
- [ ] **Step 2: Run them;** expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the recorder's two test classes and `:cli:test`; all pass. Replay the three recordings: every proof block as in `eklemeli-wp13-before`.
- [ ] **Step 5: Commit** `feat(recording): the count of a word, the typed word's place, and a bench for 0.12.0`.

### Task 8: On the emulator, against 0.11.1

**Files:**
- Create: `suffix-engine/emulator/digit-list.txt` (new files under `suffix-engine/` need `git add -f`)
- Modify: `suffix-engine/emulator/type_marks.py` only if it cannot yet tap a digit at a chosen height

- [ ] **Step 1: Write the list,** made-up lines only, Turkish layout with English and Swedish, number row shown, each line typed after `today ` in a fresh message field: `toge4her` low → `together`; `toge4her` in the middle → stays; `myck3t` low → `mycket`; `mp3`, `win10`, `b2b`, `h264`, `2025` low → stay; `ca4` low on the left half, on the right half, in the middle of the key's width; `Toge4her` at the start of the field → `Together`; `In4o` at the start → `Into`; `yapı5or` low → `yapıyor`; a fix taken back, then typed again → stays; the offer's made-up pair with the strip's setting off and on.
- [ ] **Step 2: Type the list** on the signed 0.11.1 APK (`/home/kadirhas/.local/share/eklemeli-wp12-emulator/apk-0.11.1/`) and on a signed build of this branch, both with English and Swedish, and once on this branch with Turkish alone. Results as a table of counts in `docs/wp13-notes.md`: lines as the list expects per build, lines that differ, and for Turkish alone the lines that differ from 0.11.1 (expected: none).
- [ ] **Step 3: Commit** `test: the emulator list for digits in words of another language`.

### Task 9: Version 0.12.0 and the record

**Files:**
- Modify: `app/build.gradle.kts` (versionCode 20, versionName `0.12.0`), `CHANGELOG.md`, `README.md` (one paragraph under "What it does today"), `docs/wp13-notes.md`, the design document (7.17 gets "Set while building"; the state line of section 10)

- [ ] **Step 1: Write the record.** The notes hold: what was built, the bench's counts of Task 4, the emulator's of Tasks 6 and 8, the totals of the test classes, what is not built (7.17's non-goals), and the calls made while building.
- [ ] **Step 2: Build both APKs** signed as for a release and run `.github/check-apks.sh <release.apk> <recording.apk>`; expected: passes.
- [ ] **Step 3: One independent review of the whole branch** against 7.17 and this plan's Review Focus; fix what it finds with a failing test first, list what is deferred in the notes.
- [ ] **Step 4: Run every test class named in this plan once more,** and the four reports against `eklemeli-wp13-before`.
- [ ] **Step 5: Commit** `chore: version 0.12.0`, and stop: merge, push and release each wait for the owner's word. Hand over with the counts, the open calls, and the signed APKs' folder for a try on the phone.
