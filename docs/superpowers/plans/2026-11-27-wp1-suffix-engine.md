# Work Package 1: Suffix Engine on the PC — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A language-neutral suffix-chain engine, a Turkish language pack built with Zemberek, a terminal demo, and a taps-per-word measurement, all running on the PC with no Android tooling.

**Architecture:** The model builder analyses a Turkish word-frequency list with Zemberek and writes a language pack: one line per attested word form, keyed by lemma plus the ids of its non-empty suffixes. The engine loads the pack into a trie over those keys and answers `suggest(typed)` from counts alone; it contains no grammar rules. A CLI wraps the engine for the demo and for a simulated-typist evaluation.

**Tech Stack:** Kotlin on the JVM, Gradle (Kotlin DSL) with wrapper, JUnit 5 via `kotlin.test`, Zemberek-NLP 0.20.1 (model builder only), Temurin JDK 21 installed under the home directory.

**Spec:** `/home/kadirhas/keyboard/docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`

## Global Constraints

- The `engine` module has no dependency except the Kotlin standard library: no Android, no Zemberek. It compiles to JVM 11 bytecode so the Android app can use it later.
- Zemberek is used only in `model-builder`. Zemberek is Apache-2.0; its notice is kept in `suffix-engine/DATA-SOURCES.md`.
- The text collection's licence is recorded in the repository. Only counts are stored, never the text.
- All tooling installs under `/home/kadirhas/.local/share/ekle-toolchain/`, without `sudo`.
- The repository is local only in this package: no remote is added and nothing is pushed.
- Commits use the repo-local identity `31936408+kadirhas@users.noreply.github.com`.
- This package touches only `docs/` and `suffix-engine/`, so the history can be replayed on top of HeliBoard's in work package 2.
- The suggestion bar has 3 slots. A step is at most 2 suffixes by default; both are settings.

**Deviations from the spec, decided here:**

- `engine/` and `model-builder/` live under `suffix-engine/` as a standalone Gradle build, so they build without the Android SDK.
- The pack holds per-stem chains of attested forms only. Class-level chains (spec 7.2 item 2) are deferred to work package 5, where foreign stems need them. Task 5 measures how many test tokens the attested-forms pack misses, and that number decides whether class chains must come earlier.
- The pack format is gzip-compressed text. A compact binary format is a work package 3 concern.

## Review Focus

1. Typed text in capitals with Turkish letters (`KİTAP`, `IŞIK`): suggestions must equal those for `kitap`, `ışık`.
2. Typed text with an apostrophe, digit or space (`ankara'`, `yap2`): empty list, no exception.
3. Two lemmas with the same written form (`yüz` noun and verb): each suggestion text appears once.
4. A malformed pack line: loading fails with an error naming the line number.
5. A one-letter prefix on the full Turkish pack: `suggest` answers in under 20 ms on this PC (measured in Task 5, not a unit test).

---

## File Structure

```
suffix-engine/
  settings.gradle.kts            three modules: engine, model-builder, cli
  build.gradle.kts               shared Kotlin/JVM setup
  gradle/libs.versions.toml      pinned versions
  .gitignore                     build/, .gradle/, data/
  DATA-SOURCES.md                licences of Zemberek and the frequency list
  engine/src/main/kotlin/suffixchain/engine/
    PackEntry.kt                 PackEntry, key helpers
    PackIO.kt                    PackWriter, PackReader (gzip text)
    LanguagePack.kt              trie built from entries, surface index
    SuffixEngine.kt              Suggestion, EngineOptions, suggest()
  engine/src/test/kotlin/suffixchain/engine/
    TinyPack.kt                  hand-made test pack
    PackIOTest.kt, SuffixEngineTest.kt
  model-builder/src/main/kotlin/suffixchain/builder/
    Segmenter.kt                 Segmentation, Segmenter interface
    ZemberekSegmenter.kt         the only file that imports Zemberek
    PackBuilder.kt               frequency lines + Segmenter -> PackEntry list
    CountSplit.kt                token-level train/test split
    Main.kt                      build-pack command
  model-builder/src/test/kotlin/suffixchain/builder/…
  cli/src/main/kotlin/suffixchain/cli/
    Demo.kt                      bar printout for words; interactive mode
    Simulator.kt                 simulated typist
    Eval.kt                      eval command, prints the report
    Main.kt                      dispatches demo | eval
  cli/src/test/kotlin/suffixchain/cli/SimulatorTest.kt
  demo.sh, build-pack.sh, eval.sh   thin wrappers that set JAVA_HOME
docs/wp1-results.md              measured numbers and chosen defaults
```

---

### Task 1: Toolchain, project skeleton, repository

**Files:** everything at the top of `suffix-engine/` above, plus one placeholder test per module.

**Produces:** `suffix-engine/gradlew test` passes for three empty modules; a git repository at `/home/kadirhas/keyboard` with the local identity set.

- [ ] **Step 1:** Download Temurin JDK 21 (`jdk-21.0.13.1+2`, x64 Linux tarball from the Adoptium GitHub release) and Gradle 9.9.3 (`gradle-9.9.3-bin.zip`) into `/home/kadirhas/.local/share/ekle-toolchain/` and unpack. Verify: `…/jdk-21*/bin/java -version` prints 21.
- [ ] **Step 2:** Look up the latest stable Kotlin Gradle plugin on Maven Central and pin it in `gradle/libs.versions.toml`. Write `settings.gradle.kts` and `build.gradle.kts`: `engine` with `jvmTarget = 11` and no dependencies; `model-builder` with JVM 21, depending on `engine` and `zemberek-nlp:zemberek-morphology:0.20.1` from the repository `https://raw.github.com/ahmetaa/maven-repo/master`; `cli` depending on `engine`, with the `application` plugin.
- [ ] **Step 3:** Generate the wrapper with the downloaded Gradle. Add a placeholder test `assertTrue(true)` in each module.
- [ ] **Step 4:** Run `JAVA_HOME=… ./gradlew test`. Expected: `BUILD SUCCESSFUL`, and the Zemberek dependency resolves.
- [ ] **Step 5:** `git init -b main` in `/home/kadirhas/keyboard`; set repo-local `user.email` as in Global Constraints; write `suffix-engine/.gitignore`. Check `git status` shows only `docs/` and `suffix-engine/`. Commit: `chore: suffix-engine build skeleton and design docs`.

### Task 2: Pack format and trie

**Files:** `PackEntry.kt`, `PackIO.kt`, `LanguagePack.kt`, `TinyPack.kt`, `PackIOTest.kt`.

**Produces:**

```kotlin
data class PackEntry(val lemma: String, val suffixIds: List<String>, val surface: String, val count: Long)

object PackWriter { fun write(language: String, entries: Sequence<PackEntry>, out: OutputStream) }
object PackReader { fun read(input: InputStream): Pair<String, List<PackEntry>> }   // language, entries

class LanguagePack private constructor(/* … */) {
    val language: String
    class Node { val parent: Node?; val depth: Int; val surface: String?; val endCount: Long; val passCount: Long; val children: Collection<Node> }
    fun nodesWithSurface(surface: String): List<Node>
    fun nodesWithSurfacePrefix(prefix: String): List<Node>      // surface starts with prefix
    companion object { fun load(input: InputStream): LanguagePack; fun of(language: String, entries: List<PackEntry>): LanguagePack }
}
```

Format: gzip of UTF-8 text. First line `#suffixchain-pack 1 <language>`. Then one line per entry: `lemma|id1|id2<TAB>surface<TAB>count`. A lemma node has depth 0. `passCount` is the node's `endCount` plus all descendants'. Nodes created only as intermediate steps have `surface == null` and `endCount == 0`. Two entries with the same key: counts add, the surface with the larger count wins.

`TinyPack.entries` (language `tr`), used by all engine tests:

| key | surface | count |
|---|---|---|
| `yap` | yap | 1000 |
| `yap\|Fut` | yapacak | 300 |
| `yap\|Fut\|A3pl` | yapacaklar | 80 |
| `yap\|Fut\|A1sg` | yapacağım | 120 |
| `yap\|Fut\|Past` | yapacaktı | 30 |
| `yap\|Fut\|Past\|A1sg` | yapacaktım | 40 |
| `yap\|Aor` | yapar | 250 |
| `yap\|Past` | yaptı | 400 |
| `yap\|Past\|A1sg` | yaptım | 350 |
| `yapı` | yapı | 90 |
| `kitap` | kitap | 500 |
| `kitap\|Acc` | kitabı | 200 |
| `ışık` | ışık | 60 |
| `ışık\|Acc` | ışığı | 20 |
| `yüz#Noun` | yüz | 70 |
| `yüz#Verb` | yüz | 50 |
| `yüz#Verb\|Past` | yüzdü | 10 |

- [ ] **Step 1: Failing tests** in `PackIOTest.kt`:
  - `roundTrip`: write `TinyPack.entries`, read back, equal list and language `tr`.
  - `passCounts`: `nodesWithSurface("yap").single().passCount == 2570`; for `yapacak` it is `570`; for `yaptı` it is `750`.
  - `softenedChildKeepsParent`: `nodesWithSurface("kitabı").single().parent!!.surface == "kitap"`.
  - `prefixLookup`: surfaces of `nodesWithSurfacePrefix("yapacak")` are exactly `{yapacak, yapacaklar, yapacaktı, yapacaktım}` (`yapacağım` does not start with `yapacak`).
  - `sameSurfaceTwoLemmas`: `nodesWithSurface("yüz").size == 2`.
  - `malformedLineNamesLineNumber`: a pack whose 3rd line has two fields fails with an `IllegalArgumentException` whose message contains `line 3`.
- [ ] **Step 2:** Run `./gradlew :engine:test`. Expected: compilation failure.
- [ ] **Step 3:** Implement. Prefix lookup uses a sorted array of surfaces and binary search.
- [ ] **Step 4:** Run `./gradlew :engine:test`. Expected: PASS.
- [ ] **Step 5:** Commit: `feat(engine): language pack format and trie`.

### Task 3: Suggestions

**Files:** `SuffixEngine.kt`, `SuffixEngineTest.kt`.

**Consumes:** `LanguagePack` from Task 2.

**Produces:**

```kotlin
data class Suggestion(val text: String, val score: Long, val steps: Int)
data class EngineOptions(val slots: Int = 3, val maxSteps: Int = 2, val preferDistinct: Boolean = true)
class SuffixEngine(private val pack: LanguagePack, private val options: EngineOptions = EngineOptions()) {
    fun suggest(typed: String): List<Suggestion>
}
```

Algorithm (not determined by the signature):

1. Lowercase `typed` with the pack's language locale. If it is empty or contains a character that is not a letter, return an empty list.
2. Candidates are (a) every node whose surface starts with `typed` and is longer than it, and (b) for every node whose surface equals `typed`, its descendants with a non-null surface. (b) is what offers `yapacağım` after `yapacak` and `kitabı` after `kitap`.
3. For a candidate, the anchor is its deepest proper ancestor whose surface is a prefix of `typed` (or equal to it). `steps = candidate.depth - anchor.depth`; with no such ancestor, `steps = candidate.depth + 1`. Drop candidates with `steps > maxSteps`.
4. Score is `passCount`. Merge candidates with the same surface, summing scores and keeping the smaller `steps`.
5. Sort by score descending, then text. With `preferDistinct`, first take candidates that have no already-taken candidate among their ancestors; if slots remain, fill them with the best of the rest. Without it, take the top `slots`.

- [ ] **Step 1: Failing tests** (default options unless stated; compare `map { it.text }`):
  - `suggest("yap") == [yaptı, yapacak, yapar]`
  - with `preferDistinct = false`: `suggest("yap") == [yaptı, yapacak, yaptım]`
  - `suggest("yapacak") == [yapacağım, yapacaklar, yapacaktı]`
  - `suggest("yapacağ") == [yapacağım]`
  - `suggest("kitap") == [kitabı]`
  - `suggest("ya") == [yap, yapı, yaptı]` (two distinct stems, then backfill)
  - with `maxSteps = 1`: `suggest("yap")` does not contain `yaptım` under `preferDistinct = false`
  - `suggest("yü")`: `yüz` appears exactly once, with score `130`
  - Review Focus 1: `suggest("KİTAP") == suggest("kitap")` and `suggest("IŞIK") == [ışığı]`
  - Review Focus 2: `suggest("ankara'")`, `suggest("yap2")`, `suggest("yap ")`, `suggest("")` are all empty
  - `suggest("xyz")` is empty; `suggest("yapacaktım")` is empty (nothing longer)
  - a 500-letter input returns an empty list without throwing
- [ ] **Step 2:** Run `./gradlew :engine:test`. Expected: FAIL.
- [ ] **Step 3:** Implement `suggest`.
- [ ] **Step 4:** Run `./gradlew :engine:test`. Expected: PASS.
- [ ] **Step 5:** Commit: `feat(engine): suffix-chain suggestions`.

### Task 4: Model builder and the Turkish pack

**Files:** `Segmenter.kt`, `ZemberekSegmenter.kt`, `PackBuilder.kt`, `CountSplit.kt`, `Main.kt`, tests, `build-pack.sh`, `DATA-SOURCES.md`.

**Consumes:** `PackEntry`, `PackWriter`.

**Produces:**

```kotlin
data class Piece(val id: String, val surface: String)
data class Segmentation(val lemma: String, val pos: String, val pieces: List<Piece>)   // pieces: non-empty surfaces only
interface Segmenter { fun segment(word: String): Segmentation? }
class ZemberekSegmenter : Segmenter

object PackBuilder {
    fun build(words: Sequence<Pair<String, Long>>, segmenter: Segmenter, minCount: Long): List<PackEntry>
}
object CountSplit { fun split(count: Long, testShare: Double, rng: java.util.Random): Pair<Long, Long> }  // train, test
```

Decisions:

- Entry lemma is `lemma#pos`, so a noun and a verb with the same spelling stay separate.
- `ZemberekSegmenter` uses `TurkishMorphology.createWithDefaults().analyze(word)`. It skips unknown and runtime analyses and proper nouns. Among the rest it takes the analysis with the longest stem, ties broken by fewest pieces, then first. Pieces come from `getMorphemeDataList()`, dropping the stem piece and every piece with an empty surface. If the lemma plus piece surfaces do not account for the word, the stem surface differs from the lemma (softening); that is expected and the entry's `surface` is always the word itself.
- `PackBuilder` lowercases with the Turkish locale, skips words with non-letters and words below `minCount`, and merges equal keys.
- Command: `build-pack --freq <file> --out <pack.gz> --min-count 3 [--test-out <tsv> --test-share 0.1 --seed 42]`. With `--test-out`, each word's count is split by `CountSplit` (binomial draw per token); the pack is built from the train counts and the test counts are written as `word<TAB>count`. Words that Zemberek cannot analyse are left out of both and their token share is printed.
- Text collection: `tr_full.txt` from `hermitdave/FrequencyWords` (OpenSubtitles 2018, content CC-BY-SA-4.0), downloaded to `suffix-engine/data/` (git-ignored).

- [ ] **Step 1: Failing tests:**
  - `PackBuilderTest` with a fake `Segmenter`: two inputs with the same key merge and counts add; a word below `minCount` is absent; `"yap2"` is skipped; `"KİTAP"` is segmented as `kitap`.
  - `CountSplitTest`: `train + test == count` for 1000 random counts; same seed gives the same split; share `0.0` gives `test == 0`.
  - `ZemberekSegmenterTest` (real Zemberek): `segment("yapacaklar")` has `lemma == "yap"`, `pos == "Verb"` and piece surfaces `["acak", "lar"]`; `segment("kitabı")!!.lemma == "kitap"` with piece surfaces `["ı"]`; `segment("qwrtz") == null`; `segment("ankara") == null`.
- [ ] **Step 2:** Run `./gradlew :model-builder:test`. Expected: FAIL.
- [ ] **Step 3:** Implement. If a `ZemberekSegmenterTest` expectation turns out to disagree with what Zemberek returns, print the analyses, adjust the selection rule or the expectation, and record the reason in a comment on the test.
- [ ] **Step 4:** Run `./gradlew :model-builder:test`. Expected: PASS.
- [ ] **Step 5:** Download the frequency list. Run `./build-pack.sh` to produce `data/tr.pack.gz` (train) and `data/tr.test.tsv`. Record in `DATA-SOURCES.md`: both sources, their licences, the download URL and the list's SHA-256. Print and note: entries, lemmas, pack size, share of tokens Zemberek could not analyse.
- [ ] **Step 6:** Commit: `feat(builder): Zemberek segmenter and Turkish pack build`.

### Task 5: Demo, simulated typist, results

**Files:** `Demo.kt`, `Simulator.kt`, `Eval.kt`, `Main.kt`, `SimulatorTest.kt`, `demo.sh`, `eval.sh`, `docs/wp1-results.md`.

**Consumes:** `SuffixEngine`, `LanguagePack`.

**Produces:**

```kotlin
data class TypingCost(val keys: Int, val taps: Int)
class Simulator(private val suggest: (String) -> List<String>) { fun type(word: String): TypingCost }
```

Decisions:

- `demo.sh yap yapacak` prints one line per argument: the typed text and the three slots. `demo.sh` with no arguments is interactive: typing text extends the word, `1`–`3` taps a slot, an empty line starts a new word.
- Simulated typist, at typed text `t` (starting empty; no suggestions are requested for empty text): among the slots, a slot `s` is useful if `s == word`, or `word` starts with `s`, or `word` is among the slots shown for `s` (one look ahead, for softened forms). Tap the longest useful slot (cost 1 tap). Otherwise type the next letter of `word` (cost 1 key). Stop when `t == word`.
- `eval.sh` reads `data/tr.pack.gz` and `data/tr.test.tsv` and reports, weighted by test counts: letters per word; keys plus taps per word; saving in percent; share of test tokens whose word is not in the pack; mean and worst `suggest` time, plus the time for each one-letter prefix (Review Focus 5).
- It reports the same numbers for a **classic baseline** on the same pack: top 3 whole words by `endCount` that start with the typed text. This shows whether suffix chains beat ordinary whole-word completion.
- It runs the grid `maxSteps ∈ {1, 2, 3}` × `preferDistinct ∈ {true, false}`. The best combination becomes the `EngineOptions` default; if it differs from the current default, update the default and the Task 3 tests that depend on it.

- [ ] **Step 1: Failing tests** in `SimulatorTest.kt`, using the engine on `TinyPack`:
  - `type("yapacaklar") == TypingCost(keys = 1, taps = 3)`: key `y`, then taps `yap`, `yapacak`, `yapacaklar`.
  - `type("yapacağım") == TypingCost(keys = 1, taps = 3)`: key `y`, tap `yap`, tap `yapacak` (useful by look-ahead), tap `yapacağım`.
  - `type("xyz") == TypingCost(keys = 3, taps = 0)`.
  - a stub `suggest` that always returns the full word costs `keys == 1, taps == 1`.
- [ ] **Step 2:** Run `./gradlew :cli:test`. Expected: FAIL.
- [ ] **Step 3:** Implement `Simulator`, `Eval`, `Demo`, `Main`, and the wrapper scripts.
- [ ] **Step 4:** Run `./gradlew test`. Expected: PASS for all modules.
- [ ] **Step 5:** Run `./eval.sh`. Write `docs/wp1-results.md`: the grid, the baseline, the chosen defaults, the uncovered-token share with the decision on class chains, the timings, and the demo output for `yap`, `yapacak`, `yapacaklar`, `kitap`, `gel`, `ev`.
- [ ] **Step 6:** If any one-letter prefix takes longer than 20 ms, add a per-pack cache of results for prefixes of length 1 and 2, built at load, and re-measure.
- [ ] **Step 7:** Commit: `feat(cli): demo, simulated typist and WP1 results`.
