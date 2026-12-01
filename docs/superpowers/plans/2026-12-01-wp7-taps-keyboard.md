# Where the Finger Landed: Keyboard Half Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The keyboard on the phone hands the engine where each letter was touched, so that a word with up to three wrong letters is fixed at the space when the taps speak for the fix, and a letter tapped in the middle of its key is read as meant.

**Architecture:** The engine half is done (`TapModel`, `Meant`, `FixRule.TAPS`, `Answer.startIsKnown`) and is not changed here. This half builds the picture of the keys from the keyboard on screen (`KeyboardLetters.pictureOf`), turns the word composer's touch points into the picture's units (`KeyboardPicture.reading`), passes them through `SuffixChain.answer`, and lets `SuffixBar` and `Suggest.kt` show and write a fix for typed letters that still begin a word. The word composer learns to remember how many letters came from a tapped form.

**Tech Stack:** Kotlin/Java in HeliBoard's `app` module, Robolectric tests (`InputLogicTest`, `SuggestTest`, `io.github.kadirhas.eklemeli.*`), the engine module under `suffix-engine/engine` (read only), the Android 15 emulator.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` section 7.11; hand-offs at the end of `docs/wp7-notes.md`.

## Global Constraints

- No new numbers for fixing: the rule is `FixRule.TAPS` (margin 3, floor 0.5, two wrong letters from 4 typed letters, three from 8, start support 0.3, own support 0.001), the scatter is `TapModel.SPREAD` 0.25, a letter without a touch point counts `TapModel.NO_TAP` 0.05. The one number this half adds is the reach of a touch point from its own key (0.75, Task 3).
- `suffix-engine/engine` gets no change. It knows no keyboard and no Android.
- Nothing about taps is stored. The one log line (Task 4) is written in debug mode only and holds distances, not letters.
- Where HeliBoard has a correction of its own, it stays. A complete known word is never changed. A word reopened by moving the cursor into it is not fixed at the space. Everything package 6 settled stays (undo with one backspace, the two-use rule, removal from the bar).
- The letters of a tapped form are never replaced.
- Changes to HeliBoard's own files are small and marked `// Eklemeli`.
- Repository text contains only Eklemeli content. Run test classes separately (`--tests`); HeliBoard's full run hangs. Every shell call starts with `. suffix-engine/env.sh; export ANDROID_HOME=<toolchain>/android-sdk`.
- Version 0.6.0, `versionCode` 10. Work on a branch `wp7-taps-keyboard`; no merge, push or tag without the owner's word.

## Review Focus

1. The keyboard changed between typing and asking (rotation, one-handed mode): old touch points lie far from the new keys and must count as "no touch point", not as taps on other keys. Task 3 test `a point far from its letter's key is no touch point`.
2. A word reopened by moving the cursor into it carries the centres of its keys; they must not be read as clean taps. Task 3 test `a reopened word has no touch points`, Task 5 test `no fix for a resumed word`.
3. A correct word in the middle of typing (`ded` on the way to `dedim`) keeps its continuations unless the tap speaks for another key. Task 5 test `the same typo tapped in the middle keeps its continuations`.
4. A letter deleted and typed again counts where it was touched the second time. Task 6 test `a letter deleted and typed again counts where it was touched last`.
5. Letters with no touch point at all (pasted text, a hardware keyboard, a long-press letter) still get package 6's kind of fix for a common word. Task 4 test `without touch points a common word is still fixed`.

---

### Task 1: What version 0.5.0 does today (emulator, no code)

The app on `main` still passes the letter table, so a debug build of `main` behaves as 0.5.0.

- [ ] **Step 1:** Build and install the debug build of `main` (`./gradlew :app:assembleDebug`), Turkish + English + Swedish, personal table deleted, a freshly opened SMS field. Rebuild the tap helper in the session's scratch folder from the key centres in the emulator recipe: a letter taps its key centre; `a/b` (same-row neighbours only) taps 41 px from `a`'s centre towards `b` in rows 1 and 3, 45 px in row 2. That is where the tap speaks half as well for `b` as for `a`.
- [ ] **Step 2:** After `Bugün ` (so the sentence is Turkish), type each of these with its marked letter near the border, press space, and read the result from a screenshot: `f/geldi` (geldi), `bie/r` (bir), `bem/n` (ben), `ols/du` (oldu), `vet/r` (ver), `olam/n` (olan), `büyül/k` (büyük), `vers/di` (verdi), `n/bak` (bak), `çol/k` (çok). In the terminal the engine writes the word in brackets for every one of them.
- [ ] **Step 3:** Record the table (typed, bar, after the space) in `docs/wp7-notes.md` under a new heading "Keyboard half: what 0.5.0 does with typos that still begin a word". **Decision:** if the space leaves 3 or more of the 10 as typed, Task 5 builds the variant "a Turkish continuation does not hold a start fix back"; with 2 or fewer it builds the variant "holds back" and the notes say that HeliBoard's own correction already covers these typos.
- [ ] **Step 4: Commit** `docs: what version 0.5.0 does with typos that still begin a word (work package 7, keyboard half)`

### Task 2: The word composer remembers the letters of a tapped form

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/WordComposer.java`
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Produces: `public int getKeptLetters()`: how many letters at the start of the word came from a tapped form that stayed open; 0 for every other word.

- [ ] **Step 1: Write the failing tests** (`typeTurkish()`, `composer` is the test's word composer):
  - `a tapped form that stays open counts its letters as kept`: `chainInput("ge")`, `tapContinuation("geliyor")` → `composer.keptLetters == 7`; `chainInput("um")` → still 7.
  - `backspace into a tapped form shortens what is kept`: after the tap, two `functionalKeyPress(KeyCode.DELETE)` → 5; `chainInput("or")` → still 5.
  - `a typed word keeps nothing`: `chainInput("gel")` → 0; after `tapContinuation("geliyor")`, `chainInput("um ")` → 0.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'helium314.keyboard.latin.InputLogicTest'` → FAIL (no `keptLetters`).
- [ ] **Step 3: Implement** a field `mKeptLetters`: set to `mCodePointSize` in `setKeptOpenAfterTap()`; `Math.min(mKeptLetters, mCodePointSize)` after a `KeyCode.DELETE` in `applyProcessedEvent`; 0 wherever `mIsKeptOpenAfterTap` is cleared; copied in `copy()`. `setFirstCodePoint` keeps both `mIsKeptOpenAfterTap` and `mKeptLetters` across its `reset()` (today it loses the mark).
- [ ] **Step 4: Run** the class → PASS (only the known `...Fails`).
- [ ] **Step 5: Commit** `feat: the word composer remembers how many letters came from a tapped form`

### Task 3: The picture of the keys on screen

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardLetters.kt` (`swapsOf` goes, `pictureOf` comes)
- Create: `app/src/main/java/io/github/kadirhas/eklemeli/KeyboardPicture.kt`
- Create: `app/src/test/java/io/github/kadirhas/eklemeli/TurkishKeys.kt` (test fixture)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/KeyboardLettersTest.kt` (rewritten for the picture)

**Interfaces:**
- Consumes: `WordComposer.getKeptLetters()` (Task 2); `TapModel.fromKeyCentres`, `TapModel.reading`, `Tap`, `Meant` from the engine.
- Produces:
  - `class TouchPoints(val xs: IntArray, val ys: IntArray, val keptLetters: Int)` with `companion fun of(composer: WordComposer): TouchPoints?`: null for a word written by sliding and for a resumed word that was not kept open by a tap; else copies of the first `size()` x and y values of `composer.inputPointers` and `composer.keptLetters`.
  - `class KeyboardPicture` with `fun reading(points: TouchPoints?, typed: String): Meant` and `internal fun offsets(points: TouchPoints?, typed: String): String`.
  - `KeyboardLetters.pictureOf(keyboard: Keyboard, locale: Locale): KeyboardPicture` (cached for the last keyboard, as `swapsOf` was) and `internal fun pictureOf(keys: List<LetterKey>, locale: Locale): KeyboardPicture`.
  - Test fixture `object TurkishKeys { val keys: List<LetterKey>; val picture: KeyboardPicture; fun centre(letter: Char): Pair<Int, Int>; fun towards(letter: Char, other: Char): Pair<Int, Int>; fun points(word: String, vararg towards: Pair<Int, Char>, keptLetters: Int = 0): TouchPoints }`: the three letter rows at the pixel centres `KeyboardLettersTest` uses today; `towards` is the point 45% of the way from `letter`'s centre to `other`'s; `centre` and `towards` take a capital as its small letter; `points` puts every letter at its key centre except the given positions, which lie towards the given key.

**How the picture is built.** Units as today: across, the usual gap between neighbouring key centres of a row; down, the usual gap between rows. A key's middle is its drawn centre divided by those units (HeliBoard adds no vertical shift to touch points: `config_keyboard_vertical_correction` is 0). Scatter across `TapModel.SPREAD`, scatter down `TapModel.SPREAD * across / down`, so that it is round on the glass.

**How a reading is made.** With `points == null`: `model.reading(emptyList())`. Otherwise, for each letter of `typed.lowercase(locale)`, the touch point as `Tap(x / across, y / down)`, or null when: there is no point at that position, a coordinate is negative, the letter has no key in the picture, or the point lies more than 0.75 from the middle of the letter's own key, across or down. If the small letters are not one per typed character, every tap is null. Then `model.reading(taps, keptLetters = points.keptLetters)`.

- [ ] **Step 1: Write the failing tests**
  - `the Turkish layout in pixels gives the terminal's picture`: for every letter and the point 40 px right of its key centre, the guesses of `TurkishKeys.picture.reading(...)` have the same letters in the same order, and supports within 1e-9, as `TapModel.fromKeyCentres(centres, 0.25, 0.25 * 90 / 165)` with the centres in key widths (pixel x / 90, row index) and the tap in the same units.
  - `a tap at the border speaks equally for both keys`: `yaoan` with the `o` at x = 810 → first guess at index 2 is `p`, support above 0.99. `a tap in the middle of a key hardly speaks for its neighbour`: all centres → support of `p` below 0.001.
  - `capital keys give the picture of their small letters` and `keys that are not letters are left out`: as the two tests of today, on guesses.
  - `a point far from its letter's key is no touch point`: the `o` with the point at the centre of `p` → every guess has support `TapModel.NO_TAP`.
  - `a letter without a point is no touch point`: x and y `Constants.NOT_A_COORDINATE`, and a word longer than the arrays → `NO_TAP` there.
  - `a reopened word has no touch points`: a composer filled with `setComposingWord` → `TouchPoints.of` is null; after `setKeptOpenAfterTap()` it is not null and `keptLetters` is the word's length.
  - `the letters of a tapped form are never replaced`: `keptLetters = 3` → `at(0..2, …)` empty, `at(3, …)` not.
  - `small letters that do not match the typed letters one to one give no touch points`: a picture built with `Locale.ROOT`, `typed = "İs"` → every guess `NO_TAP`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.KeyboardLettersTest'` → FAIL.
- [ ] **Step 3: Implement** as above. `offsets` gives, per letter, `dx,dy` from the middle of its own key in the picture's units with two decimals, `-` for a letter without a touch point, separated by spaces; it never contains a letter.
- [ ] **Step 4: Run** the class → PASS.
- [ ] **Step 5: Commit** `feat: the picture of the keys on screen, and the word's touch points in its units`

### Task 4: SuffixChain asks the engine with the touch points

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt`
- Modify: `app/src/test/java/io/github/kadirhas/eklemeli/TestPack.kt` (two entries: `bir` with count 40, `bienal` with count 2)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`

**Interfaces:**
- Consumes: `KeyboardLetters.pictureOf`, `KeyboardPicture.reading`, `KeyboardPicture.offsets`, `TouchPoints`, `TurkishKeys` (Task 3).
- Produces:
  - `SuffixChain.answer(typed: String, points: TouchPoints? = null): PersonalEngine.Answer`. The evidence is a pinned letter table if a test set one, else the picture's reading; none if HeliBoard's dictionaries of the pack's language have the word (as today).
  - `SuffixChain.useKeyboard(keyboard)` keeps the picture instead of the letter table.
  - `SuffixChain.setPictureForTest(picture: KeyboardPicture?)`: pins a picture that `useKeyboard` does not replace; `setEngineForTest` clears it. `setLetterSwapsForTest` stays and wins over any picture, so package 6's tests keep running on their table.
  - In debug mode (`DebugFlags.DEBUG_ENABLED`) one log line per answer with tag `SuffixChain`: `tap offsets: ` + `offsets(points, typed)`.

- [ ] **Step 1: Write the failing tests** (`setEngineForTest(TestPack.engine())`, `setPictureForTest(TurkishKeys.picture)`):
  - `two wrong letters near their borders are answered as the word they were meant as`: `answer("yaoacsk", TurkishKeys.points("yaoacsk", 2 to 'p', 5 to 'a'))` → `source == CORRECTED`, `clearFix()?.text == "yapacak"`.
  - `a wrong letter tapped in the middle of its key is offered and not written`: `answer("yaoacak", TurkishKeys.points("yaoacak"))` → `suggestions[0].text == "yapacak"`, `clearFix() == null`.
  - `without touch points a common word is still fixed`: `answer("yaoacak")` → `clearFix()?.text == "yapacak"`.
  - `a typo that still begins a word gets its fix from the tap`: `answer("bie", TurkishKeys.points("bie", 2 to 'r'))` → `startIsKnown`, `"bienal"` among the suggestions, `clearFix()?.text == "bir"`; with `TurkishKeys.points("bie")` → `clearFix() == null`.
  - `a pinned letter table still decides`: `setLetterSwapsForTest(LetterSwaps(mapOf('o' to "p")))`, `answer("yaoacak", TurkishKeys.points("yaoacak"))` → `clearFix()?.text == "yapacak"`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.SuffixChainTest'` → FAIL.
- [ ] **Step 3: Implement** as in Interfaces.
- [ ] **Step 4: Run** `SuffixChainTest`, `SuffixBarTest`, `CapitalLetterTest`, `KeyboardLettersTest` → PASS. The two new pack entries are rare on purpose; if an existing assertion on the most frequent words changes, lower their counts and leave the assertion.
- [ ] **Step 5: Commit** `feat: the suffix engine is asked with where each letter was touched`

### Task 5: The bar and the space

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (`BarAnswer`, `answer`)
- Modify: `app/src/main/java/helium314/keyboard/latin/suggestions/Suggest.kt` (the Eklemeli block of `getSuggestedWordsForNonBatchInput`)
- Test: `app/src/test/java/helium314/keyboard/latin/SuggestTest.kt`

**Interfaces:**
- Consumes: `SuffixChain.answer(typed, points)`, `TouchPoints.of` (Tasks 3 and 4).
- Produces:
  - `SuffixBar.answer(typed: String, capsMode: CapsMode, points: TouchPoints? = null): BarAnswer`; `BarAnswer` gets a fourth value `fixIsForStart: Boolean`. `fix` is `clearFix()` for a corrected answer and for an answer with `startIsKnown`.
  - `Suggest.kt`: `SuffixBar.answer(typedWordString, capsMode, TouchPoints.of(wordComposer))`. A fix for a start is shown only when the space will write it: it goes to `merge` as `fix` under the same conditions as today's `engineFix`, else it is dropped and the bar is the one of today.
  - Test helper: `getSuggestedWords(..., points: TouchPoints? = null)` types the letters with those points instead of `NOT_A_COORDINATE`.

**What the bar shows for a start fix.** HeliBoard shows the typed word whenever a correction is pending, so the three slots are: the typed word (left), the fix (centre), the best continuation (right). The hand-off's "continuations in the other two slots" is not possible without hiding the typed word, which is the way to keep it.

**Which continuation holds a start fix back** (decided by Task 1):
- variant "holds back": any word in HeliBoard's suggestions that continues the typed letters, as for other fixes today;
- variant "does not hold back": only such a word from a dictionary of another language than the pack's (`info.sourceDict.mLocale?.language != packLanguage`).

- [ ] **Step 1: Write the failing tests** (`SuffixChain.setEngineForTest(TestPack.engine())`, `setPictureForTest(TurkishKeys.picture)`, Turkish typing locale, `enableAutocorrect(confidenceVeryAggressive)`):
  - `two wrong letters near their borders are fixed at the space`: `"yaoacsk"` with `points("yaoacsk", 2 to 'p', 5 to 'a')` → `willAutoCorrect`, `[1].word == "yapacak"`, `[1].sourceDict === SuffixChain.SOURCE`, `[2].word == "yaoacsk"`.
  - `a wrong letter tapped in the middle of its key is offered and not written`: `"yaoacak"`, all centres → `!willAutoCorrect`, `"yapacak"` among the first three.
  - `a typo that still begins a word is fixed when its tap speaks for it`: `"bie"` with `points("bie", 2 to 'r')` → `willAutoCorrect`, words begin `bie`, `bir`, `bie`, `bienal` (typed word, fix, typed word to keep, continuation).
  - `the same typo tapped in the middle keeps its continuations`: all centres → `!willAutoCorrect`, `"bir"` not in the words, `[1].word == "bienal"`.
  - `a start fix is not shown with auto-correction off`: `PREF_AUTO_CORRECTION` false, border tap → `!willAutoCorrect`, `"bir"` not in the words.
  - `a word of another language that continues the letters holds a start fix back`: stock `suggestion("biennial", 1000, Locale.ENGLISH)`, border tap → `!willAutoCorrect`, `"bir"` not in the words.
  - `HeliBoard's own correction stays for a typo that begins a word`: stock `suggestion("bit", 650000, turkish)`, border tap → `willAutoCorrect`, `[1].word == "bit"`.
  - `no fix for a resumed word`: the existing test, now with the picture pinned instead of the table → `!willAutoCorrect`, `"yapacak"` still offered.
  - By Task 1's decision, one of: `a Turkish continuation from HeliBoard holds a start fix back` (stock `suggestion("bienal", 1000, turkish)`, border tap → `!willAutoCorrect`) or `a Turkish continuation from HeliBoard does not hold a start fix back` (the same input → `willAutoCorrect`, `[1].word == "bir"`).
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'helium314.keyboard.latin.SuggestTest'` → the new tests FAIL.
- [ ] **Step 3: Implement** as in Interfaces.
- [ ] **Step 4: Run** `SuggestTest` (the `...Fails` ones excepted), `SuffixBarTest` → PASS.
- [ ] **Step 5: Commit** `feat: the space fixes a word by where its letters were touched, also a typo that still begins a word`

### Task 6: Typing end to end

**Files:**
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`
- Modify only if a test shows the need: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java`

**Interfaces:**
- Consumes: everything above.
- Produces: test helpers `tap(letter: Char, at: Pair<Int, Int>)` (`Event.createSoftwareKeypressEvent(letter.code, 0, at.first, at.second, false)`) and `typeTapped(word: String, vararg towards: Pair<Int, Char>)`, which taps every letter at `TurkishKeys.centre`, the given positions at `TurkishKeys.towards`, and then hands the bar over as `typeWord` does.

- [ ] **Step 1: Write the tests** (`typeTurkish()`, auto-correct input type as `typeTurkishWithWrongLetters`, `setPictureForTest(TurkishKeys.picture)`, no letter table):
  - `two wrong letters near their borders are fixed at the space`: `typeTapped("yaoacsk", 2 to 'p', 5 to 'a')`, `press(' ')` → `text == "yapacak "`; then `functionalKeyPress(KeyCode.DELETE)` → `text == "yaoacsk"`.
  - `a wrong letter tapped in the middle of its key stays`: `typeTapped("yaoacak")`, `press(' ')` → `"yaoacak "`.
  - `a letter deleted and typed again counts where it was touched last`: taps `y`, `a`, `o` at their centres, DELETE, `o` at `towards('o', 'p')`, then `typeTapped("acak")`, `press(' ')` → `"yapacak "`.
  - `letters typed after a tapped form are read by their taps`: `chainInput("ge")`, `tapContinuation("geliyor")`, `typeTapped("ım", 0 to 'u')`, `press(' ')` → `"geliyorum "`.
  - `a typo that still begins a word is fixed when its tap speaks for it`: `typeTapped("bie", 2 to 'r')`, `press(' ')` → `"bir "`; with `typeTapped("bie")` → `"bie "`.
  - `a word with a capital is fixed with its capital`: `typeTapped("Yaoacsk", 2 to 'p', 5 to 'a')`, `press(' ')` → `"Yapacak "`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests 'helium314.keyboard.latin.InputLogicTest'`. These tests exercise Tasks 2 to 5 through the real input path and should pass without new code. A failure is a defect in one of those tasks: fix it there, with the failing test as the proof.
- [ ] **Step 3: Run** `InputLogicTest`, `SuggestTest`, `io.github.kadirhas.eklemeli.*`, and `cd suffix-engine && ./gradlew :engine:test` → PASS (only the known `...Fails`).
- [ ] **Step 4: Commit** `test: typing with touch points from the first key to the space`

### Task 7: Emulator check, version, notes

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 10`, `versionName = "0.6.0"`), `CHANGELOG.md` (new `## 0.6.0` section), `docs/wp7-notes.md`, the design (section 8, new "Settled in work package 7" lines; 7.11 where the keyboard half differs from it).

- [ ] **Step 1:** Debug build with debug mode on, Turkish + English + Swedish, empty personal table, a freshly opened SMS field, the tap helper of Task 1. Read every result from a screenshot.
  - **Where taps land.** Type `yapacak` on the key centres and read the `tap offsets:` line: every value within 0.03 of zero. If they are off by the same amount on every key, stop and report; the picture's key middles would need that shift.
  - **Two wrong letters.** `yao/pacakls/ar` + space → `yapacaklar `; backspace → `yaoacaklsr`.
  - **Border against middle.** After `Bugün `: `sahnedeysem` on the centres + space stays; with `m/n` it becomes `sahnedeysen`. Second candidate `kitaplarımızdam` / `m/n` → `kitaplarımızdan`. One of the two must show the difference. A candidate that changes even on the centres is corrected by HeliBoard itself; say so in the notes.
  - **Typos that still begin a word.** The ten of Task 1 with their border taps, and `f` `e` `l` `d` `i` on the centres (must stay). Record how many the space now writes.
  - **A tapped form.** `Biz gid`, tap `gidiyor`, `ı/uz` + space → `gidiyoruz `.
  - **Unchanged from package 6.** `Bugün bir grea` + space gives HeliBoard's `great`; `yaoacak` kept twice with backspace stays the third time.
  - **Time.** The `performUpdateSuggestionStripSync() : X ms` lines while typing `dönüştürebüleceğimiz` with three letters near borders. Package 6 measured 12 to 26 ms per key; above 36 ms on any key, stop and report instead of tuning.
- [ ] **Step 2:** Signed release build installed over the published 0.5.0 (signing values from the toolchain folder into the environment, never into the project): repeat "two wrong letters" and "border against middle".
- [ ] **Step 3: Notes.** In `docs/wp7-notes.md` replace "Hand-offs for the keyboard half" with "Keyboard half: what the keyboard does now" (the picture from the keys on screen, which letters have no touch point, tapped forms, what the bar shows for a start fix, the Task 1 decision and its numbers), "Limits" (the same picture for every finger; HeliBoard's own correction does not read a centre tap as meant; a start fix needs auto-correction on), and the emulator table. Design: the "Settled in work package 7" lines. Changelog `## 0.6.0` in the words of a user. Bump the version.
- [ ] **Step 4: Commit** `feat: where the finger landed decides the fix (0.6.0, not released yet)`
- [ ] **Step 5: Stop.** Report what the emulator showed and ask the owner before merging into `main`, pushing, or tagging `v0.6.0`.
