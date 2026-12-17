# Package 19, a space after every tap and fill words of the sentence's language: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A word tapped on the bar is always followed by a space, so the next word no longer sticks to it, and before a word the bar stops showing the user's most used words of another language; shipped as 0.13.0.

**Architecture:** The tap handler (`InputLogic.onPickSuffixContinuation`) stops asking the 50% share whether to write the space; the share moves to the bar behind the space, where it decides between three longer forms and two with a next-word guess. A word opened again by a backspace on that space is marked as an open tapped form, so what was built for open forms keeps working on the one path that is left. `SuffixChain.fillWords` filters the user's most used words by the sentence's language. The engine (`suffix-engine/engine`) is not touched.

**Tech Stack:** Kotlin and Java (HeliBoard), Robolectric unit tests, Gradle, the Android 15 emulator (AVD `eklemeli`) driven with adb.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.19.

## Global Constraints

- Which taps follow the chain rule does not change (goal 1 of the spec). A pick of HeliBoard's own keeps its space that comes with the next letter.
- The space is written under exactly today's conditions in `onPickSuffixContinuation`: `shouldInsertSpacesAutomatically()`, `mCurrentLanguageHasSpaces`, no text that looks like a web or e-mail address. Where they fail the word stays open as today.
- The share keeps its formula and its value `0.5`; it decides the third slot behind the space, nothing else.
- "Belongs to the pack's language" is asked of the pack and the taught stems (`PersonalEngine.knows`), never of HeliBoard's Turkish dictionaries. Dictionaries of other languages are asked without the typing history (`DictionaryFacilitator.isWordOfDictionaries(word, locale)`).
- No new setting, no change to the engine module, no rule for `3. kat`.
- Version 0.13.0, version code 22. Never lower or reuse a version code.
- HeliBoard's full unit test run hangs: run test classes one by one with `--tests`. Tests named `...Fails` are HeliBoard's known failures.
- Build environment: `. suffix-engine/env.sh; export ANDROID_HOME=/home/kadirhas/.local/share/ekle-toolchain/android-sdk`. Stop the Gradle daemons before an emulator run and build nothing while it types.
- Emulator artefacts (runs, screenshots, APKs) go to `/home/kadirhas/.local/share/eklemeli-wp19-emulator/`, never into the repository. Recordings stay in `/home/kadirhas/.local/share/eklemeli-recordings/`; print numbers only.
- Nothing personal in the repository, the changelog or the notes.
- No push, no tag: merging, pushing and the release wait for the owner's word.

## Review Focus

1. The next word typed right after a tapped form that used to stay open (`geliyor` in `TestPack`, share 0.20): it must stand apart, with one space. (Task 2 unit test, Task 5 emulator.)
2. A held backspace after a tap: the space goes, the word opens, the rest deletes cleanly, and nothing is written twice, also in a field that drops the composing mark (`mFieldDropsComposingRegion`). (Task 2 unit test, Task 5 in Firefox's address bar.)
3. A comma, a dot, Enter and a typed space right after the new space, behind a form below 50%: the mark sits behind the word, Enter leaves no space, the space is not doubled. (Task 2 unit tests.)
4. A wrong letter in a suffix typed by hand after tap and backspace (`geliyor`, backspace, `im` with `i` for `u`): fixed at the space as it is today on an open form. (Task 2 unit test.)
5. The bar before a word in an English sentence with a Turkish-only word among the most used, and in a Turkish sentence with `the` and `to` on top: neither shows; a name and a word of both languages do. (Task 3 unit test, Task 5 emulator.)

---

### Task 1: What 0.12.1 does, and what the pack knows (no change to the app)

**Files:**
- Create: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/ShippedPackTest.kt`
- Create (outside the repository): `/home/kadirhas/.local/share/eklemeli-wp19-emulator/replay-before.txt`

**Interfaces:**
- Produces: `replay-before.txt`, compared in Task 4.

- [ ] **Step 1: `ShippedPackTest.thePackDoesNotKnowTheFillWordsOfEnglish`.** Load the shipped pack (`../../app/src/main/assets/suffixchain/tr.pack` from the `cli` module, the file `replay.sh` passes) and assert on a `PersonalEngine` with an empty table:

```kotlin
assertFalse(personal.knows("the"))
assertFalse(personal.knows("to"))
assertTrue(personal.knows("bir"))
```

- [ ] **Step 2: Run it** (`cd suffix-engine && ./gradlew :cli:test --tests '*ShippedPackTest*'`). Expected: PASS. **If `the` or `to` is known, stop and report:** the rule's first line then needs another test of "belongs to the pack's language", and that is the owner's to hear before anything is built on it.
- [ ] **Step 3: The bench before.** `suffix-engine/replay.sh` on the three recordings of 2026-12-06, 12-10 and 12-15, output to `replay-before.txt`.
- [ ] **Step 4: Commit** (`test: the shipped pack does not know "the" and "to"`).

### Task 2: A space after every tap

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/inputlogic/InputLogic.java` (`onPickSuffixContinuation`, about line 231; `handleBackspaceEvent`, about line 1587)
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (lines 43 and 352 to 357)
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (lines 107 to 128)
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt:631`
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`, `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`

**Interfaces:**
- Produces: `SuffixChain.USUALLY_ENDS_SHARE = 0.5` (was `AUTO_SPACE_END_SHARE`); `SuffixChain.usuallyEndsAfter(form: String): Boolean` (was `endsWordAfter`, same body); `SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds: Boolean)`.

- [ ] **Step 1: Rewrite the tests of the old rule in `InputLogicTest`** (they must fail first). `TestPack`: `geliyor` 0.20, `gel` 0.09, `yap` 0.40, `iste` 0.33 are below 50%; `yapacak` 0.60 is above.

| Test today | Becomes |
|---|---|
| `continuation that rarely ends the word keeps the word open` | `continuation that rarely ends the word gets the space too`: `chainInput("gel")`, `pickContinuation("geliyor")` gives text `"geliyor "`, composing `""`; then `input('b')` gives `"geliyor b"`, composing `"b"` |
| `chain of taps from an open form to a final one` | same taps `gel`, `geliyor`, `geliyorum` from `chainInput("ge")`: text after each is `"gel "`, `"geliyor "`, `"geliyorum "`, composing `""` each time |
| `HeliBoard's own Turkish suggestion that rarely ends the word stays open` | `... gets the space too`: text `"geliyor "`, composing `""` |
| `tapped next-word guess that rarely ends the word stays open` | `... gets the space too`: text `"ben geliyor "` |
| `a deleted automatic space is remembered for the form` | same typing; after it `assert(!SuffixChain.usuallyEndsAfter("yapacak"))`, and a second tap on `yapacak` still gives `"yapacaklar yapacak "` with composing `""` |
| `a tapped form that stays open is recorded without an automatic space` | `a tapped form below the share is recorded with its automatic space`: `listOf("geliyor", "true", "true")` for `w`, `open`, `autoSpace` |
| `a wrong letter typed after a tapped form that stays open is fixed at the space` | `a wrong letter typed after a tap and a backspace is fixed at the space`: after `tapContinuation("geliyor")` add `functionalKeyPress(KeyCode.DELETE)`, assert composing `"geliyor"`, then `typeWord("im")`, `press(' ')`, text `"geliyorum "` |
| the other tests that say "stays open" (about lines 1475, 1744, 1780, 1941) | the same case reached by tap and one backspace; each keeps its assertions on the open word |

  Every other test that names `endsWordAfter` uses the new name.

- [ ] **Step 2: Add the new tests in `InputLogicTest`:**

```kotlin
@Test fun `a mark after the space behind a form below the share attaches to the word`() {
    markSpaceOff(); chainInput("gel"); pickContinuation("geliyor"); press('.')
    assertEquals("geliyor.", text)
}
@Test fun `enter after the space behind a tapped form leaves no space`() {
    chainInput("gel"); pickContinuation("geliyor"); press('\n')
    assertEquals("geliyor\n", text)
}
@Test fun `a space typed after the space behind a form below the share is not doubled`() {
    chainInput("gel"); pickContinuation("geliyor"); press(' ')
    assertEquals("geliyor ", text)
}
@Test fun `a longer form tapped after the space behind a form below the share replaces both`() {
    chainInput("gel"); pickContinuation("geliyor"); pickContinuation("geliyorum")
    assertEquals("geliyorum ", text)
}
@Test fun `a form below the share stays open where HeliBoard adds no space`() {
    setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
    setText("example.com/"); chainInput("gel"); pickContinuation("geliyor")
    assertEquals("example.com/geliyor", text); assertEquals("geliyor", composingText)
}
@Test fun `a held backspace after a tap deletes cleanly`() {
    chainInput("gel"); pickContinuation("geliyor")
    repeat(4) { functionalKeyPress(KeyCode.DELETE) }
    assertEquals("geli", text)
}
```

  If Enter in the test field is consumed as an action and writes no line break, assert `"geliyor"` instead and say so in the notes.

- [ ] **Step 3: `SuffixBarTest`:** `afterAnAutomaticSpaceTwoContinuationsThenTheNextWord` passes `usuallyEnds = true` and keeps its lists; add

```kotlin
@Test fun behindAFormThatUsuallyGoesOnThreeContinuationsThenTheNextWord() {
    val continuations = engine("geliyorum", "geliyorsun", "geliyormuş", "geliyordu")
    val nextWords = listOf(info("ben", turkish))
    assertEquals(listOf("geliyorum", "geliyorsun", "geliyormuş", "ben", "geliyordu"),
        words(SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds = false)))
}
```

- [ ] **Step 4: Run both classes; the rewritten and new tests fail** (`./gradlew :app:testDebugUnitTest --tests 'helium314.keyboard.latin.InputLogicTest' --tests 'io.github.kadirhas.eklemeli.SuffixBarTest'`).
- [ ] **Step 5: Implement.**
  - `SuffixChain`: rename the constant and the function as in Interfaces; the doc comments say that the share decides the bar's third slot behind the space.
  - `onPickSuffixContinuation`: `endsWord` becomes `spaceFollows`, the same conditions without the call to `SuffixChain`; the method's comment says a space follows every such tap where HeliBoard writes automatic spaces.
  - `SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds)`: the first `SLOTS - 1` continuations when `usuallyEnds`, the first `SLOTS` when not, then the next words, then the rest. `barAfterAutomaticSpace` passes `SuffixChain.usuallyEndsAfter(form)`.
  - `handleBackspaceEvent`: when the backspace deleted an automatic chain space (`mChainFormReopened != null`) and, once the word is restarted, the composing word equals that form, call `mWordComposer.setKeptOpenAfterTap()`. In a field where the word is not marked again (`mFieldDropsComposingRegion`) nothing is composing and nothing is set.
  - `Recording.kt:631`: `autoSpaceShare = 0`.
- [ ] **Step 6: Run both classes again: PASS** (HeliBoard's known `...Fails` aside). Then `io.github.kadirhas.eklemeli.*` and `helium314.keyboard.latin.SuggestTest`.
- [ ] **Step 7: Commit** (`feat: a space after every tap on the bar`).

### Task 3: Fill words of the sentence's language

**Files:**
- Modify: `app/src/main/java/io/github/kadirhas/eklemeli/SuffixChain.kt` (`fillWords`, about line 412)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`, `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt`

**Interfaces:**
- Produces: `SuffixChain.fillWords(count: Int): List<String>` with the same signature; private `belongsToSentence(word: String, current: Loaded): Boolean`.

- [ ] **Step 1: The test helper.** `SuffixChainTest.dictionaries(...)` answers `isValidWord` only; make it answer `isWordOfDictionaries(word, locale)` the same way for its English words.
- [ ] **Step 2: Write the failing tests in `SuffixChainTest`** (`TestPack` knows `yap`, `kitap`, `geliyorum`; English words given to the helper: `the`, `to`, `kitap`):

```kotlin
@Test fun inASentenceOfThePackLanguageFillWordsOfAnotherLanguageAreLeftOut() {
    SuffixChain.setEngineForTest(TestPack.engine())
    SuffixChain.setDictionaries(dictionaries(main = turkish, sentence = turkish, "the", "to", "kitap"))
    repeat(5) { SuffixChain.learn("the", false) }
    repeat(4) { SuffixChain.learn("to", false) }
    repeat(3) { SuffixChain.learn("zeynep", false) }   // of no language: stays
    repeat(2) { SuffixChain.learn("kitap", false) }    // of both: stays
    assertEquals(listOf("zeynep", "kitap", "yap"), SuffixChain.fillWords(3))
}
@Test fun inASentenceOfAnotherLanguageFillWordsOfThePackAreLeftOut() {
    // the same four words learned as above (a shared private helper), then:
    SuffixChain.setDictionaries(dictionaries(main = turkish, sentence = Locale.ENGLISH, "the", "to", "kitap"))
    assertEquals(listOf("the", "to", "zeynep", "kitap"), SuffixChain.fillWords(4))
    repeat(6) { SuffixChain.learn("yapar", false) }    // of the pack only
    assertEquals(listOf("the", "to", "zeynep"), SuffixChain.fillWords(3))
}
@Test fun theTypingHistoryDoesNotMakeAWordBelong() {
    // a mock whose isValidWord("yapar", en) is true (the history has it) and whose isWordOfDictionaries("yapar", en) is false
    SuffixChain.setEngineForTest(TestPack.engine())
    SuffixChain.setDictionaries(historyKnowsYapar)   // main = turkish, sentence = Locale.ENGLISH
    repeat(2) { SuffixChain.learn("yapar", false) }
    assertTrue("yapar" !in SuffixChain.fillWords(3))
}
```

  `fillWordsAreTheUsersMostUsedThenThePacksMostFrequent` stays as it is (`merhaba` belongs to no language). In `InputLogicTest`, `a sentence capital does not keep a word from being taken back` asks its `fillWords` in an English sentence, or the test fails for the new reason: adapt it, keep what it proves.

- [ ] **Step 3: Run: the three new tests fail.**
- [ ] **Step 4: Implement `fillWords`:** the user's `PersonalEngine.TOP_WORDS` most used words, filtered by `belongsToSentence`, then the first `count`; the pack's common words behind them as today. `belongsToSentence`, with `known = current.personal.knows(word)` and `inOther(locale)` = `isWordOfDictionaries` for the word in small letters or with a first capital:
  - no dictionaries: true;
  - sentence of the pack's language: `known || otherLocales.none(inOther)`;
  - otherwise: `inOther(facilitator.currentLocale) || (!known && otherLocales.none(inOther))`.

  Asked on every bar before a word: measure one call with a full table in a unit test log; if it is above 2 ms, keep the filtered list until `personal.changes` or the sentence's language changes.
- [ ] **Step 5: Run `SuffixChainTest`, `SuffixBarTest`, `InputLogicTest`: PASS.**
- [ ] **Step 6: Commit** (`feat: fill words of the sentence's language only`).

### Task 4: Version, texts, the bench

**Files:**
- Modify: `app/build.gradle.kts:26-27`, `CHANGELOG.md`, `README.md:29` and `:35`
- Create: `docs/wp19-notes.md`

- [ ] **Step 1: `versionCode = 22`, `versionName = "0.13.0"`.**
- [ ] **Step 2: `CHANGELOG.md`, a section `## 0.13.0`** with these points, worded for a reader who never saw the design: a space follows every word tapped on the bar, also where the word used to stay open; a tap on a longer form, a comma, a dot or Enter still takes the space back; **an ending typed by hand after a tap now needs one backspace first**; before a word the bar no longer shows your most used words of another language; how it was checked (filled in after Task 5).
- [ ] **Step 3: `README.md`.** Line 29 (the suffix bar): the keyboard writes the space itself after every tap, and a tap on what comes next takes the word on. Line 35: the sentence "A deleted automatic space is remembered for that form." goes; the fill-word sentence says "your most used words of the language you are writing in".
- [ ] **Step 4: The bench after.** `suffix-engine/replay.sh` on the same three files; `diff` against `replay-before.txt` must be empty.
- [ ] **Step 5: `docs/wp19-notes.md`:** what changed, the tests rewritten and why, the bench result, and a heading for the emulator run. In the design: the state line under the package table says package 19 is built as 0.13.0, and 7.19 gets a closing part "Set in the build" with whatever the build decided or found.
- [ ] **Step 6: All test classes named in Tasks 2 and 3, and `cd suffix-engine && ./gradlew test`.**
- [ ] **Step 7: Commit** (`chore: version 0.13.0`, `docs: 0.13.0 in the changelog, the README and the notes`).

### Task 5: The emulator, against 0.12.1

**Files:**
- Create (outside the repository): `/home/kadirhas/.local/share/eklemeli-wp19-emulator/before.tsv`, `after.tsv`, screenshots
- Modify: `docs/wp19-notes.md`, `CHANGELOG.md` (how it was checked)

- [ ] **Step 1: Set up.** `[ -w /dev/kvm ]`; Turkish with English and Swedish; the three switches of 7.18 on; HeliBoard's typed word shown in the middle, as on the owner's phone; a clean personal table per build. Published `Eklemeli_0.12.1` debug build first, then this branch's.
- [ ] **Step 2: Type the list on both builds** in the SMS field, reading the text back (`uiautomator dump`) and one bar screenshot per line:

  | Line | Expected on this branch |
  |---|---|
  | `ya`, tap `yap`, type `bugün` | `yap bugün`, apart |
  | `ya`, tap `yap`, tap `yapacak`, tap `yapacaklar` | `yapacaklar ` by taps alone; three longer forms behind `yap ` |
  | `gel`, tap a form, backspace, type an ending by hand, space | one word, the ending joined |
  | tap a form, comma, next word | `form, next` |
  | tap a form, Enter | no space before the line break |
  | a typo, tap the fix, type the next word | apart |
  | tap a form, hold backspace 1.2 s | shrinks cleanly |
  | Firefox's address bar: `ya`, tap `yap`, type on | as 0.12.1 (no automatic space in an address) |
  | Firefox's address bar, a search of two words with a tap and a held backspace | nothing doubled |
  | teach `the` and `to` (each typed three times in an English sentence), then the bar before a word in a Turkish sentence and in an English one | no `the`, `to` in the Turkish one; no Turkish-only word in the English one |

- [ ] **Step 3: Write `before.tsv`, `after.tsv`** and the results into the notes, the design's "Set in the build" and the changelog's last point. Anything that differs from "Expected" is reported, not smoothed over.
- [ ] **Step 4: Signed release and recording builds** as in the earlier packages, `.github/check-apks.sh <release.apk> <recording.apk>`, the release build installed over the published 0.12.1 and one line of Step 2 typed on it.
- [ ] **Step 5: Commit** (`docs: package 19 on the emulator`), then one independent review of the whole branch, and stop: merging, pushing and the tag `v0.13.0` wait for the owner's word.
