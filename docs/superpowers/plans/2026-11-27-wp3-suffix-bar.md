# Work Package 3: The Suffix Bar in the Keyboard — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eklemeli's suggestion bar offers suffix-chain continuations for Turkish words, a tap keeps the word open, and the keyboard adds the space itself under the 50% rule.

**Architecture:** The engine gets a compiled, memory-mapped pack so it is small and fast on a phone. The app includes the engine as a Gradle composite build and ships the compiled Turkish pack as an uncompressed asset. Eklemeli code lives in its own package, `io.github.kadirhas.eklemeli`; HeliBoard's files get three small hooks: one in `Suggest.kt` (what the bar shows), one in `InputLogic.java` (what a tap does), one at start-up (loading the pack).

**Tech Stack:** Kotlin, the existing `suffix-engine` build (Kotlin plugin aligned to HeliBoard's 2.4.0), `java.nio` buffers, HeliBoard's Robolectric tests, an Android 15 emulator for the end-to-end check.

**Spec:** `/home/kadirhas/keyboard/docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (goal 1, sections 7.3, 7.4, 8) and `/home/kadirhas/keyboard/docs/wp1-results.md`.

## Global Constraints

- With the setting "Suffix suggestions" off, or with no Turkish among the enabled languages, the bar and every tap behave exactly as in HeliBoard. All HeliBoard unit tests that passed before this package still pass.
- The engine stays free of Android and Zemberek, JVM 11 bytecode.
- Engine suggestions never become an auto-correction and never displace one: when HeliBoard is about to auto-correct, its correction keeps the centre slot.
- Automatic-space threshold: the word ends at the tapped form at least 50% of the time (`endCount / passCount` summed over the nodes with that written form). A constant in this package; a setting later.
- Up to 3 steps per tap, forms may extend each other (the measured defaults).
- Asking the engine must not block typing: the pack loads on a background thread and the bar is plain HeliBoard until it is ready. Worst-case `suggest` on the PC stays under 2 ms after this package (a phone is assumed 10 times slower).
- Learning from the user's picks and from deleted automatic spaces is work package 6. Foreign stems are work package 5. Per-word capital i is work package 4; in this package engine suggestions are capitalised with Turkish rules.
- Nothing private goes into the repository; every push is preceded by the private-term search.

**Decisions on the spec's open points for this package:**

- The automatic space is inserted at once and visibly. One backspace removes it and HeliBoard's existing "resume the word under the cursor" takes over.
- After an automatic space the bar shows two continuations of the word just tapped and one next-word guess: best continuation in the centre, second continuation on the left, next word on the right. To be tuned on the phone.
- Sharing the three slots while a word is being typed (spec 7.3), made concrete: a HeliBoard suggestion from another language counts as "the word is also valid there" only if it starts with the typed letters. If none does, the engine takes all three slots. If some do, the sentence's preferred language gets two slots and the other gets one.

## Review Focus

1. A Turkish word typed with a capital first letter or in all capitals: continuations follow the same capitalisation, with İ/ı handled by Turkish rules.
2. Cursor moved into the middle of a word, or text selected: no continuation is applied to the wrong span of text.
3. Password fields, URL and e-mail fields, and fields that switch suggestions off: the engine stays silent, as HeliBoard's own suggestions do.
4. A tap on a continuation after an automatic space when the text has changed meanwhile (cursor moved, text edited by the app): the tap must not delete unrelated text.
5. The pack is missing, truncated or of an unknown format version: the keyboard works as HeliBoard and does not crash.

---

### Task 1: Compiled pack in the engine

**Files:** `suffix-engine/engine/src/main/kotlin/suffixchain/engine/CompiledPack.kt` (new), `PackCompiler.kt` (new), `SuffixEngine.kt` (works on `CompiledPack`), `LanguagePack.kt` (kept as the builder-side tree), tests.

**Produces:**

```kotlin
class CompiledPack private constructor(/* buffers */) {
    val language: String
    val formCount: Int
    companion object {
        const val FORMAT_VERSION = 2
        fun open(buffer: java.nio.ByteBuffer): CompiledPack      // heap or memory-mapped; throws IllegalArgumentException on bad magic/version/size
    }
}
object PackCompiler {
    /** Flattens a LanguagePack into the compiled format, including the answers for busy prefixes. */
    fun compile(pack: LanguagePack, options: EngineOptions, out: java.io.OutputStream, busyPrefixThreshold: Int = 1000)
}
class SuffixEngine(pack: CompiledPack, options: EngineOptions = EngineOptions()) {
    fun suggest(typed: String): List<Suggestion>
    /** Share of occurrences in which the word ended at exactly this form; 0.0 if unknown. */
    fun endShare(form: String): Double
}
```

Layout decisions: nodes in depth-first order so a subtree is a contiguous index range; per node `parent`, `depth`, `endCount`, `passCount`, `subtreeEnd`, `surfaceId`; distinct surfaces sorted, stored as one character block with offsets, plus the node list of each surface; a table of precomputed answers (top 8) for every prefix whose range of surfaces exceeds `busyPrefixThreshold`, valid only for the `EngineOptions` it was compiled with. All integers big-endian, read through buffer views.

- [ ] **Step 1: Failing tests.** Every existing `SuffixEngineTest` case runs against a pack compiled from `TinyPack` and still passes (the test helper compiles to a byte array and opens it). New: `endShare("yapacak") == 300.0/570`, `endShare("yapacaktım") == 1.0`, `endShare("zzz") == 0.0`, `endShare("yüz") == 120.0/130`; a pack compiled with `busyPrefixThreshold = 0` gives the same `suggest` results as one compiled with a huge threshold, for every prefix of every TinyPack surface; with different `EngineOptions` than compiled, the table is ignored and results still match a fresh computation; `open` rejects a truncated buffer, a wrong magic and version 99 with `IllegalArgumentException` (Review Focus 5).
- [ ] **Step 2:** Run `./gradlew :engine:test`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run `./gradlew test`. Expected: PASS (cli and model-builder adapted to the new engine constructor by compiling in memory).
- [ ] **Step 5:** Commit.

### Task 2: Compiled Turkish pack

- [ ] **Step 1:** `build-pack.sh` also writes `data/tr.pack.bin` via `PackCompiler`. `eval.sh` loads the compiled pack.
- [ ] **Step 2:** Run `./eval.sh`. Expected: the savings in `docs/wp1-results.md` are unchanged to one decimal; the slowest prefix is now under 2 ms. Record compiled size and the slowest and mean `suggest` time in `docs/wp3-notes.md`.
- [ ] **Step 3:** If the compiled pack is larger than 30 MB, raise the minimum count until it fits, re-run the evaluation and record the cost in saving.
- [ ] **Step 4:** Copy the pack to `app/src/main/assets/suffixchain/tr.pack` and record in `DATA-SOURCES.md` how it was produced. Commit.

### Task 3: The engine inside the app

**Files:** `settings.gradle`, `app/build.gradle.kts`, `suffix-engine/gradle/libs.versions.toml`, `suffix-engine/engine/build.gradle.kts`, new package `app/src/main/java/io/github/kadirhas/eklemeli/` with `SuffixChain.kt`; hooks in `LatinIME` start-up and HeliBoard's settings (one switch).

**Produces:**

```kotlin
object SuffixChain {
    const val AUTO_SPACE_END_SHARE = 0.5
    val SOURCE: Dictionary                       // marks a SuggestedWordInfo as coming from the engine
    fun start(context: Context)                  // loads assets/suffixchain/<language>.pack on a background thread; safe to call repeatedly
    fun isActiveFor(locales: Collection<Locale>, enabledBySetting: Boolean): Boolean
    fun suggest(typed: String): List<Suggestion> // empty until loaded
    fun endsWordAfter(form: String): Boolean     // endShare(form) >= AUTO_SPACE_END_SHARE
    fun setEngineForTest(engine: SuffixEngine?)
}
```

- [ ] **Step 1:** Composite build: `includeBuild("suffix-engine")` in the root settings; engine `group = "io.github.kadirhas.eklemeli"`; Kotlin plugin of `suffix-engine` set to 2.4.0; app depends on `io.github.kadirhas.eklemeli:engine`; `androidResources.noCompress += "pack"`.
- [ ] **Step 2: Failing test** (Robolectric, new file `app/src/test/java/io/github/kadirhas/eklemeli/SuffixChainTest.kt`): with a tiny engine set through `setEngineForTest`, `suggest("yap")` is non-empty and `endsWordAfter` follows the 50% rule; with no engine both are empty/false; `isActiveFor(listOf(Locale("tr")), true)` is true, with `listOf(Locale.ENGLISH)` false, with the setting off false; `start` with a missing asset leaves the engine absent and does not throw (Review Focus 5).
- [ ] **Step 3:** Implement `SuffixChain`, the start-up call and the setting "Suffix suggestions" (default on) next to HeliBoard's suggestion settings.
- [ ] **Step 4:** `./gradlew :app:testDebugUnitTest` — the new tests pass and no previously passing test fails. `./gradlew :app:assembleDebug` builds; the APK contains `assets/suffixchain/tr.pack` stored uncompressed.
- [ ] **Step 5:** Commit.

### Task 4: What the bar shows

**Files:** `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (new), one hook in `Suggest.kt`, tests in `app/src/test/java/io/github/kadirhas/eklemeli/SuffixBarTest.kt`.

**Produces:**

```kotlin
object SuffixBar {
    /**
     * @param stock HeliBoard's suggestions in display order, without the typed word
     * @param engine continuations from the engine, already capitalised
     * @param stockWillAutoCorrect true when stock[0] is an auto-correction
     * @param engineLanguagePreferred true when the sentence's preferred language is the pack's
     * @return the list to show; stock is returned unchanged when engine is empty
     */
    fun merge(typed: String, stock: List<SuggestedWordInfo>, engine: List<SuggestedWordInfo>,
              stockWillAutoCorrect: Boolean, engineLanguagePreferred: Boolean): List<SuggestedWordInfo>
    fun afterAutomaticSpace(continuations: List<SuggestedWordInfo>, nextWords: List<SuggestedWordInfo>): List<SuggestedWordInfo>
}
```

- [ ] **Step 1: Failing tests** for `merge`: engine empty → stock unchanged (same instances, same order); no stock entry of another language starts with the typed letters → first three are the engine's, then the remaining stock without duplicates; some do and the engine language is preferred → engine, engine, other, then the rest; not preferred → other, other, engine, then the rest; `stockWillAutoCorrect` → `stock[0]` stays first, engine entries follow; an engine entry equal to a stock entry appears once. For `afterAutomaticSpace`: `[continuation 1, continuation 2, next word 1, …]` arranged so that the centre is continuation 1, left continuation 2, right next word 1; with one continuation the next words fill up.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement, and call `merge` from `Suggest.getSuggestedWordsForNonBatchInput` just before the typed word is put at index 0, only when `SuffixChain.isActiveFor(...)`, the input style is typing, and the word being composed has the cursor at its end (Review Focus 2). Engine entries are capitalised with the pack's locale according to the caps mode (Review Focus 1).
- [ ] **Step 4:** Add a `SuggestTest`-style test: with the engine set and Turkish active, the suggested words for `yap` contain engine entries marked with `SuffixChain.SOURCE`; with the setting off the list equals the stock list. Run `:app:testDebugUnitTest`. Expected: PASS, nothing else newly failing.
- [ ] **Step 5:** Commit.

### Task 5: What a tap does

**Files:** `SuffixTap.kt` in the Eklemeli package for the decisions, a hook at the top of `InputLogic.onPickSuggestionManually`, a hook where next-word predictions are shown, tests appended to `InputLogicTest.kt` in one marked block.

Behaviour for a tapped suggestion whose source is `SuffixChain.SOURCE`:

1. `endsWordAfter(form)` false → the composing word becomes `form`; nothing is committed; no space; the bar is refreshed.
2. true → `form` is committed and a space inserted at once; the position after the space and `form` are remembered.
3. While the remembered position still matches the cursor and the text before it still ends with `form` + space, the bar is `SuffixBar.afterAutomaticSpace(...)`; a tap on a continuation there removes `form` + space and applies rule 1 or 2 to the new form. Anything else forgets the remembered form (Review Focus 4).
4. Any other suggestion takes HeliBoard's path, unchanged.

- [ ] **Step 1: Failing tests** (TinyPack engine; `yapacak` has end share 300/570 → 2; `yaptı` 400/750 → 2; add entries so one form is below 50%): type `yap`, tap a below-50% form → text is the form, still composing, no space; tap a form at or above 50% → text is `form␣`, not composing; then tap a continuation from the bar → text is `continuation` (+ space by its own share), with nothing else deleted; after an automatic space, backspace → text is `form` and the word is being composed again; after an automatic space, move the cursor, then tap a stale continuation → handled as a plain HeliBoard pick; capitalised input `Yap` → tapped form keeps the capital; in a password field no engine entries are offered (Review Focus 3); with the setting off, tapping behaves as HeliBoard.
- [ ] **Step 2:** Run. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run `:app:testDebugUnitTest`. Expected: PASS, nothing else newly failing.
- [ ] **Step 5:** Commit.

### Task 6: On an emulator, then a release

- [ ] **Step 1:** Start a headless Android 15 emulator with the system language set to Turkish; install the debug APK; enable and select the keyboard with `adb shell ime`.
- [ ] **Step 2:** In a text field type `yap` by tapping keys; screenshot: the bar shows engine continuations. Tap one that stays open; screenshot. Tap one that ends the word; screenshot shows the space and the mixed bar. Press backspace; screenshot shows the word open again. `logcat` has no `FATAL EXCEPTION`.
- [ ] **Step 3:** Measure in `logcat` how long the pack takes to load and how long `suggest` takes on the emulator for `y`, `ya`, `yap`; record in `docs/wp3-notes.md`.
- [ ] **Step 4:** Version `0.2.0` (code 2). Private-term search on the outgoing commits. Push `main` and the tag `v0.2.0`; watch the workflow; confirm the release has the APK.
- [ ] **Step 5:** Hand over to the owner with what to try on the phone.
