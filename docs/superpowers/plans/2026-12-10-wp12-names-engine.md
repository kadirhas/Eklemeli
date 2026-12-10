# Work package 12, first half: names with an apostrophe in the engine, and their measurement — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The engine reads a listed name typed in one piece with its suffix (`ankaraya` → `Ankara'ya`, `ankara` → `Ankara`, `ahmetler` → `Ahmetler`), offers a typed name's forms on the bar, and a terminal command says on the text collection how often that comes out right and how often an ordinary word is touched; the app behaves as before.

**Architecture:** The model builder stops skipping names: it writes a list of names (letters, spelling, count, plain or double) into the pack, and the suffix chains a name may carry under two new sets of class marks, with the apostrophe inside the chain's spelling where it belongs. `SuffixEngine` answers "which form is this name with these letters after it"; `PersonalEngine` adds name readings beside the readings it has, behind a new switch of `FixRule`, and hands the space a fix of a new kind. A new command of the terminal tool measures it; the replay bench gets an option to answer under the new rule.

**Tech stack:** Kotlin (modules `engine`, `cli`, `model-builder` under `suffix-engine/`), Gradle, kotlin.test, Zemberek 0.20.1 in the model builder only.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.16. Background: 7.5, 7.8, 7.11, 7.13, 7.14; `docs/wp9-notes.md` for how the plain-letter half was measured.

## Global constraints

- **The app behaves as before in this half:** no version change, no changelog entry, nothing released, `app/src/main/assets/suffixchain/tr.pack` is not rebuilt, no file under `app/` changes. `FixRule.KEYBOARD`, `FixRule.PLAIN` and every older rule keep `names = false`.
- **Nothing changes without the switch.** Under a rule with `names = false`, every answer of the engine is exactly what it is today, also on a pack that holds names. Every existing test of the engine, the cli and the model builder passes unchanged, apart from a changed call where a signature grows.
- **Reports that must not change.** `suffix-engine/taps.sh`, `suffix-engine/plain.sh`, `suffix-engine/eval.sh` and `suffix-engine/replay.sh` on the owner's recording print at the end of this half what they print on `main`, apart from time lines. Their output before the first change is kept outside the project folder (Task 1, step 1). The path of the recording is given on the command line and written nowhere in the repository.
- **No word of a real recording in the repository:** not in tests, notes, commit messages, this plan, or a file inside the project folder. Everything here uses made-up words. A report on a recording prints counts only.
- **The engine module stays free of Android code, keyboard layouts and Turkish:** JVM 11 bytecode, JDK 11 API, no dependency besides the Kotlin standard library. The apostrophe, the names and the kinds of suffix appear only in the model builder's Turkish segmenter, in pack data and in tests.
- **In doubt the word is left.** A wrong apostrophe is worse than a missing one (7.16, anti-goals).
- **Values from the spec:** a plain name needs at least 50 occurrences (`--name-min-count`, shown at 20, 50 and 200 by the measurement); two name readings are decided by a margin of 3; names join the typo search only if the measurement shows them breaking at most a third of what they fix.
- Build and test from `suffix-engine/` after `. ./env.sh`: `./gradlew :engine:test :cli:test :model-builder:test`. Scripts under `suffix-engine/` are ignored by the root `.gitignore`: add them with `git add -f`. Files under `suffix-engine/data/` are not committed.
- Work on the branch `wp12-apostrophe-names`; nothing is pushed. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. No option that skips the repository's hooks.
- Nothing personal or about anyone's workplace goes into any file or commit message.

## Review Focus

- A typed word with the mark in an odd place (`'ankara`, `ankara'`, `ankara''ya`, `an'kara'ya`) or with a curly apostrophe (`ankara’ya`) gets the answer it gets today or the name's bar, and nothing throws: test `theMarkInOddPlaces` (Task 4).
- Capitals in the typed word (`İstanbula`, `İSTANBULA`, `Ankaraya`) are read by the pack's rules; the written word takes the name's spelling and keeps further typed capitals: test `capitalsInATypedName` (Task 3).
- A pack of format 4, which the app ships during this half, opens under a rule with `names = true`, has no names and answers as before: test `aPackOfFormat4OpensWithoutNames` (Task 1) and `aPackWithoutNamesAnswersAsBefore` (Task 3).
- A name none of whose letters decides a harmony group (`ng`), and a name of one letter in the builder's input: the first is read alone and never with a chain, the second is not listed; nothing throws: tests `aNameWithoutAHarmonyGroupStandsAlone` (Task 3) and `aNameOfOneLetterIsNotListed` (Task 2).
- A name followed by 30 letters, and typed letters in which every cut is a name (`anaanaanaana…`), answer within 20 ms on the PC, warmed up: test `longLettersAfterANameStayFast` (Task 3).

## Files

| File | Responsibility |
|---|---|
| `suffix-engine/engine/src/main/kotlin/suffixchain/engine/Names.kt` (new) | A name of the pack; the list with exact and by-start lookup; its text form |
| `.../engine/StemRule.kt`, `PackIO.kt`, `LanguagePack.kt`, `PackCompiler.kt`, `CompiledPack.kt` (modify) | Marks for name chains; the pack carries its names; format 5, format 4 still read |
| `.../engine/SuffixEngine.kt` (modify) | A name with letters after it: its form, its next steps |
| `.../engine/Meant.kt` (modify) | `Change.NAME`; `FixRule.names`, `nameMargin`, `namesInTypos`; the rules `NAMES` and `PLAIN_NAMES` |
| `.../engine/PersonalEngine.kt` (modify) | Name readings: the space, the bar, a typed mark, with restores and with a wrong key |
| `suffix-engine/model-builder/.../Segmenter.kt`, `ZemberekSegmenter.kt`, `ClassChains.kt`, `Main.kt` (modify) | Which words are names, which chains take the mark, the least count, the struck names |
| `suffix-engine/names-struck.txt` (new) | Names struck by hand, each with its reason |
| `suffix-engine/cli/src/main/kotlin/suffixchain/cli/NameEval.kt` (new), `Main.kt` (modify), `suffix-engine/names.sh` (new) | The measurement of 7.16 |
| `.../cli/ReplayArgs.kt`, `Replay.kt`, `ReplayReport.kt` (modify) | `--names`: a recording answered under the rule with names |
| `suffix-engine/build-pack.sh` (modify) | The development pack is built with names |
| `docs/wp12-notes.md` (new) | Results in numbers, the lists for the owner, the decisions at the stop |

---

### Task 1: The pack carries its names

**Files:** create `engine/.../Names.kt`, `engine/src/test/kotlin/suffixchain/engine/NamesTest.kt`; modify `StemRule.kt`, `PackIO.kt`, `LanguagePack.kt`, `PackCompiler.kt`, `CompiledPack.kt`, `SuffixEngine.kt`; tests in `StemRuleTest.kt`, `PackIOTest.kt`, `CompiledPackTest.kt`.

**Interfaces (produced):**

```kotlin
// Names.kt
/**
 * @param letters the name in small letters by the pack's language ("istanbul")
 * @param spelling the name as it is written ("İstanbul")
 * @param onlyTypedMark a name that is also an ordinary word: read only behind a typed mark
 */
class Name(val letters: String, val spelling: String, val count: Long, val onlyTypedMark: Boolean)

class Names(val mark: Char?, names: List<Name>) {
    val size: Int
    fun find(letters: String): Name?
    /** True if a name that is not [Name.onlyTypedMark] is [start] or begins with it. */
    fun begins(start: String): Boolean
    /** The names that are not [Name.onlyTypedMark] and begin with [start], most frequent first. */
    fun startingWith(start: String, limit: Int): List<Name>
    /** First line the mark, then one name a line: letters TAB spelling TAB count TAB 0|1. "" for [NONE]. */
    fun encode(): String
    companion object { val NONE: Names; fun decode(text: String): Names }
}

// StemRule.kt
fun nameMark(harmonyGroup: Int, endingGroup: Int): Char       // 0xE200 + harmonyGroup * 16 + endingGroup
fun typedNameMark(harmonyGroup: Int, endingGroup: Int): Char  // 0xE300 + harmonyGroup * 16 + endingGroup
// StemRule.isMark is true for all four sets of marks.

// PackIO.kt: PackText.names, PackWriter.write(..., names: Names = Names.NONE)
//   text lines "#names-mark <char>" and "#name <letters>\t<spelling>\t<count>\t<0|1>", before the entries
// LanguagePack.of(..., names: Names = Names.NONE), LanguagePack.names
// CompiledPack: FORMAT_VERSION = 5, FIRST_VERSION_WITH_NAMES = 5, val names: Names
//   one more text section after the plain letters, its length in the header after theirs
// SuffixEngine: val names: Names get() = pack.names
```

- [ ] **Step 1: Keep the reports of `main`.** Before any change, from `suffix-engine/`: run `./eval.sh`, `./taps.sh`, `./plain.sh` and `./replay.sh <the owner's recording>` and save each output under `/home/kadirhas/.local/share/eklemeli-wp12-before/` (`eval.txt`, `taps.txt`, `plain.txt`, `replay.txt`). `taps.sh` takes about 13 minutes. Copy `data/tr.pack` there too, as `tr-before.pack`.
- [ ] **Step 2: Write the failing tests.**
  - `NamesTest`: `namesAreReadBackFromTheirText` (three names, one with `onlyTypedMark`, mark `'`: `decode(encode())` gives the same mark, letters, spellings, counts and kinds); `findAnswersForTheLettersOnly` (`find("ankara")` is the name, `find("ankar")` and `find("Ankara")` are null); `beginsAndStartingWithLeaveDoubleWordsOut` (`can` with `onlyTypedMark`: `begins("ca")` false, `startingWith("", 10)` lacks it; two plain names with counts 5 and 9 come back 9 first); `aNameWithATabOrALineBreakIsRefused` (`encode` throws `IllegalArgumentException`); `noNamesIsEmptyText` (`Names.NONE.encode() == ""`, `decode("")` has size 0 and mark null).
  - `StemRuleTest.theFourSetsOfMarksAreApart`: for a rule with 4 harmony groups, the noun, verb, name and typed-name marks are all different characters, none is a letter, and `StemRule.isMark` is true for each.
  - `PackIOTest.aPackWithNamesIsReadBack`; `PackIOTest.aPackWithoutNamesHasNoNameLines` (the text written for `Names.NONE` has no line starting with `#name`).
  - `CompiledPackTest.namesSurviveCompiling`; `CompiledPackTest.aPackOfFormat4OpensWithoutNames` (compiled with `formatVersion = 4` from a pack that has names: opens, `names.size == 0`, `plainLetters` as given, and `SuffixEngine(...).suggest("yap")` equals the format-5 pack's answer).
- [ ] **Step 3: Run them:** `./gradlew :engine:test`. Expected: the new tests fail to compile.
- [ ] **Step 4: Implement** the interfaces above. `Names` keeps its names sorted by letters in arrays and answers by binary search. The compiled pack stores `names.encode()` as one text section, as it stores the plain letters, and decodes it when it opens.
- [ ] **Step 5: Run** `./gradlew :engine:test :cli:test :model-builder:test`. Expected: all pass.
- [ ] **Step 6: Commit** `feat: the pack carries a list of names (format 5)`.

### Task 2: The model builder names the names and their chains

**Files:** modify `model-builder/.../Segmenter.kt`, `ZemberekSegmenter.kt`, `ClassChains.kt`, `Main.kt`, `suffix-engine/build-pack.sh`; create `suffix-engine/names-struck.txt`; tests in `ZemberekSegmenterTest.kt`, `ClassChainsTest.kt`, and a new `model-builder/src/test/kotlin/suffixchain/builder/NameListTest.kt`.

**Interfaces:**

- Consumes: `Name`, `Names`, `StemRule.nameMark`, `StemRule.typedNameMark`, `PackWriter.write(..., names)`, `LanguagePack.of(..., names)` (Task 1).
- Produces:

```kotlin
// Segmenter.kt
enum class NameKind { PLAIN, DOUBLE }
class NameReading(val spelling: String, val kind: NameKind)
enum class ChainKind { WITH_MARK, WITHOUT_MARK, TYPED_MARK_ONLY }
interface Segmenter {
    /** The character that stands between a name and its suffix; null if the language has none. */
    val nameMark: Char? get() = null
    /** [word], in small letters, as a name that stands alone, without a suffix; null if it is none. */
    fun nameOf(word: String): NameReading? = null
    /** How a chain with these suffix ids follows a name. */
    fun chainKind(suffixIds: List<String>): ChainKind = ChainKind.WITH_MARK
}

// NameList (in Main.kt or a file of its own)
object NameList {
    /**
     * @param counts every word of the list in small letters with its count summed over the
     *     lines that differ only by capitals
     * @param struck letters of names left out whatever their count
     */
    fun build(counts: Map<String, Long>, segmenter: Segmenter, minCount: Long, struck: Set<String>): List<Name>
}

// ClassChains.kt
fun buildForNames(entries: List<PackEntry>, classes: StemClasses, mark: Char, kindOf: (List<String>) -> ChainKind, minLemmas: Int, lemmaCap: Long = 5000): List<PackEntry>

// Main.kt: options --name-min-count N (default 50), --struck-names <file>, --names-out <tsv>
```

**Decisions.**

- `ZemberekSegmenter.nameMark` is `'\''`. `nameOf`: among the analyses that are not unknown and not made at run time, one must be a proper noun with no written suffix; the spelling is that dictionary item's lemma. The kind is `DOUBLE` if any analysis is neither a proper noun nor an abbreviation, else `PLAIN`.
- `ZemberekSegmenter.chainKind` looks at the first id: `A3pl`, `Equ`, or a suffix Zemberek calls derivational → `WITHOUT_MARK`; `P1sg`, `P2sg`, `P1pl`, `P2pl` → `TYPED_MARK_ONLY`; anything else → `WITH_MARK`. An empty list is `WITH_MARK`.
- `NameList.build`: a word of two letters or more, all letters, for which `nameOf` answers and that is not struck. `PLAIN` needs `minCount`; `DOUBLE` has no least count and becomes `Name(onlyTypedMark = true)`. A `PLAIN` reading whose word `segmenter.segment` also accepts is listed as double.
- `buildForNames` makes name chains from the noun-like entries exactly as `build` makes noun chains (same weights, same least number of lemmas), and leaves the verb chains out. A chain of kind `WITH_MARK` is the entry `nameMark(h, e)` + `mark` + spelling; `WITHOUT_MARK` is `nameMark(h, e)` + spelling; `TYPED_MARK_ONLY` is `typedNameMark(h, e)` + `mark` + spelling. Share the code with `build`.
- `Main` sums the counts before the least-count test (the list keeps a capital `İ` on some lines: `İstanbul` and `istanbul` are one name), writes the names and the name chains into both forms of the pack, prints how many plain and double names it listed, and with `--names-out` writes every word for which `nameOf` answers and that is written three times or more as `letters TAB spelling TAB count TAB kind TAB listed`, most frequent first; `listed` is 1 for a name the pack holds, and `struck` for a struck one.
- `names-struck.txt`: one name's letters a line, `#` starts a comment. It starts with `aber`, `naber` and `taki`, each with the comment "not a name". `build-pack.sh` passes it, `--name-min-count 50` and `--names-out data/names.tsv`.

- [ ] **Step 1: Write the failing tests.**
  - `ZemberekSegmenterTest.namesThatStandAlone`: `nameOf("ankara")` has spelling `Ankara` and kind `PLAIN`; `nameOf("istanbul")` has spelling `İstanbul`; `nameOf("can")` is `DOUBLE`; `nameOf("ankaraya")`, `nameOf("buyrun")` and `nameOf("geldim")` are null.
  - `ZemberekSegmenterTest.theKindOfAChain`: `chainKind(listOf("Dat"))`, `(listOf("Loc", "Rel"))`, `(listOf("Past"))` and `(emptyList())` are `WITH_MARK`; `(listOf("A3pl", "Dat"))`, `(listOf("With"))` and `(listOf("Equ"))` are `WITHOUT_MARK`; `(listOf("P1sg"))` and `(listOf("P2sg", "Gen"))` are `TYPED_MARK_ONLY`.
  - `NameListTest` with a made-up `Segmenter`: `aPlainNameNeedsTheLeastCount` (count 49 out, 50 in, at `minCount = 50`); `aDoubleWordIsListedWhateverItsCount` (count 3, `onlyTypedMark` true); `aStruckNameIsLeftOut`; `aNameOfOneLetterIsNotListed`; `aWordWithADigitIsNotListed`; `aPlainNameThatIsAlsoAFormOfThePackIsDouble`.
  - `ClassChainsTest.nameChainsCarryTheMarkWhereItBelongs`: from made-up noun entries with the chains `ya` (kind `WITH_MARK`), `lar` (`WITHOUT_MARK`) and `m` (`TYPED_MARK_ONLY`), each shown by three lemmas of one class: the result holds `nameMark + "'ya"`, `nameMark + "lar"` and `typedNameMark + "'m"`, with the counts `build` gives the same chains, and no verb chain.
- [ ] **Step 2: Run** `./gradlew :model-builder:test`. Expected: the new tests fail to compile.
- [ ] **Step 3: Implement** the interfaces and decisions above.
- [ ] **Step 4: Run** `./gradlew :engine:test :cli:test :model-builder:test`. Expected: all pass.
- [ ] **Step 5: Build the development pack:** `./build-pack.sh`. Expected: it prints the counts of plain and double names; `data/names.tsv` begins with well-known names; `./eval.sh` prints what `eklemeli-wp12-before/eval.txt` holds, apart from time lines.
- [ ] **Step 6: Commit** `feat: the model builder lists names and the suffix chains they carry`.

### Task 3: A name typed in one piece, at the space

**Files:** modify `engine/.../Meant.kt`, `SuffixEngine.kt`, `PersonalEngine.kt`; create `engine/src/test/kotlin/suffixchain/engine/NameTypingTest.kt`; a test in `SuffixEngineTest.kt`.

**Interfaces:**

- Consumes: `SuffixEngine.names`, `StemRule.nameMark`, `StemRule.typedNameMark` (Task 1).
- Produces:

```kotlin
// Meant.kt
enum class Change { ..., NAME }   // the typed letters are a name of the pack: its capital, and the mark before its suffix
data class FixRule(..., val names: Boolean = false, val nameMargin: Double = 3.0, val namesInTypos: Boolean = false)
FixRule.NAMES = KEYBOARD.copy(names = true)
FixRule.PLAIN_NAMES = PLAIN.copy(names = true)

// SuffixEngine.kt
/** @param written the name's spelling and the chain as the pack spells it, the mark included */
class NameForm(val written: String, val count: Long)
/**
 * [name] followed by the letters [rest], which never hold the mark: the form if [rest] is a
 * complete chain of the name's class, else null. Without [typedMark]: only a name that is not
 * [Name.onlyTypedMark], with a chain under the name mark, with or without the mark in its
 * spelling. With [typedMark]: any name, only chains spelled with the mark, the typed-name
 * marks included. [rest] empty is the name alone.
 */
fun nameForm(name: Name, rest: String, typedMark: Boolean): NameForm?
/** True if a chain that [nameForm] would accept begins with [rest]. */
fun nameChainBegins(name: Name, rest: String, typedMark: Boolean): Boolean

// PersonalEngine.kt
enum class Source { ..., NAME }   // the typed letters are a name of the pack, alone or with a chain, or begin one
class Fix { val isName: Boolean }  // Change.NAME is among its changes
fun suggest(..., isOtherSmallWord: (String) -> Boolean = isOtherWord): Answer   // a word of another enabled language as it stands, in small letters
```

**Decisions.**

- A form's count: the name's count for the name alone; with a chain, the name's count times the chain's share of its class (the chain's end count over the sum of the end counts of every chain under the class's two name marks), rounded, at least 1. The class is the name's harmony group by its letters and the ending group of its last letter; no second vowel group is tried. A name without a harmony group has no chains.
- Under a rule with `names`, for typed letters without the mark, `PersonalEngine` tries every cut of the normalised letters, longest name first: `names.find(start)` and `nameForm(name, rest, typedMark = false)`. Each hit is a `Fix(text = written, count, support = 1.0, held = false, changed = 0, changes = setOf(Change.NAME))`, and a capital wherever the typed letter at that place was a capital (`ANKARAYA` → `ANKARA'YA`; the keyboard holds a word in capitals back, the engine only has to answer).
- **No name fix at all** when: the typed letters are a word or form of the pack (`engine.knows`); they are a word of another language (`isOtherWord`), inside a sentence of the pack's language or not; the word is left alone (`isLeftAlone`); or the written form equals the typed text.
- **A name fix that is only offered** (`Answer.offerOnly = true`): the name's letters are a word of another language in small letters (`isOtherSmallWord(name.letters)`).
- **Not asked:** `inDictionary`, the user's own words, taught stems. A typed word that is one of the user's own words or a form of a taught stem still gets its name fix; the rest of the answer (suggestions, source) is what it is today.
- `Answer.clearFix`: with a name fix first, never with `offerOnly`; written if its count is at least `rule.nameMargin` times the next name fix's count (`hayriye` with `Hayri'ye` and `Hayriye`), or if it is the only one. Nothing else of `clearFix` applies to it.
- When the typed letters have no other reading, the answer's source is `Source.NAME`; otherwise the source stays and the name fixes are added to `fixes`, first.

- [ ] **Step 1: Write the failing tests** in `NameTypingTest`, on a made-up pack built as `PlainTypingTest` builds its pack: ordinary entries (`masa`, `bana`, `can` with forms `canın`, `canı`), names `ankara` (`Ankara`, 600), `istanbul` (`İstanbul`, 1900), `ahmet` (`Ahmet`, 1300), `hayri` (`Hayri`, 90), `hayriye` (`Hayriye`, 60), `bill` (`Bill`, 500), `ng` (`Ng`, 80), `can` (`Can`, double), and name chains for the classes of these names: `'ya`, `'da`, `'daki`, `'ye`, `'in`, `'a`, `'e`, `lar`, `ler`, `lı`, and typed-only `'m`, `'n`. Rule `FixRule.NAMES` unless said.
  - `aNameWithItsSuffixGetsItsCapitalAndTheMark`: `ankaraya` → clear fix `Ankara'ya`, the fix `isName`; `istanbula` → `İstanbul'a`; `ahmetin` → `Ahmet'in`.
  - `aNameAloneGetsItsCapital`: `ankara` → `Ankara`; typed `Ankara` → no fix.
  - `thePluralAndWordBuildingSuffixesTakeNoMark`: `ahmetler` → `Ahmetler`, `ankaralı` → `Ankaralı`.
  - `anOrdinaryWordIsLeft`: `bana`, `masa`, `canın` and `can` have no name fix.
  - `myAndYourAreNotReadFromJoinedLetters`: `ankaram` has no name fix.
  - `aWordOfAnotherLanguageIsLeft`: with `isOtherWord = { it == "ankaraya" }` no name fix, with `packSentence` true or false.
  - `aNameThatIsASmallWordElsewhereIsOnlyOffered`: with `isOtherSmallWord = { it == "bill" }`, `billin` has the fix `Bill'in` and `clearFix()` is null.
  - `twoNamesNeedTheMargin`: `hayriye` has both fixes and no clear fix (90-based form against 60); with `hayriye` at count 2 the clear fix is `Hayri'ye`.
  - `aWordLeftAloneIsLeft`: after `leaveAlone("ankaraya")` no name fix.
  - `whatTheUserWroteBeforeDoesNotHoldItBack`: after `learn("ankaraya", …)` twice (the user's own word, and `ankara` a taught stem by it), `ankaraya` → `Ankara'ya`.
  - `capitalsInATypedName`: `İstanbula` → `İstanbul'a`; `Ankaraya` → `Ankara'ya`; `ANKARAYA` has the fix `ANKARA'YA`, and `İSTANBULA` does not throw.
  - `aNameWithoutAHarmonyGroupStandsAlone`: `ng` → `Ng`; `nga` has no name fix.
  - `withoutTheSwitchNothingHappens`: under `FixRule.KEYBOARD` the answers for `ankaraya`, `ankara`, `bana` and `ank` equal those of the same pack compiled without names (fixes, suggestions, source).
  - `aPackWithoutNamesAnswersAsBefore`: under `FixRule.NAMES`, on the pack without names, the same four answers equal those under `FixRule.KEYBOARD`.
  - `longLettersAfterANameStayFast`: `ankara` + 30 letters, and `ana` repeated ten times with a name `ana`: each answer within 20 ms after a warm-up of 200 answers.
  - `SuffixEngineTest.aNamesFormAndItsCount`: `nameForm(ankara, "ya", false)!!.written == "Ankara'ya"`; `nameForm(ankara, "lar", false)!!.written == "Ankaralar"`; `nameForm(ankara, "m", false)` null and with `typedMark = true` written `Ankara'm`; `nameForm(can, "ın", false)` null; `nameForm(ankara, "", false)!!.count == 600`; the counts of all forms of one name with a chain sum to at most the name's count plus the number of chains.
- [ ] **Step 2: Run** `./gradlew :engine:test`. Expected: the new tests fail to compile.
- [ ] **Step 3: Implement** the interfaces and decisions above.
- [ ] **Step 4: Run** `./gradlew :engine:test :cli:test :model-builder:test`. Expected: all pass.
- [ ] **Step 5: Commit** `feat: the engine reads a name typed in one piece with its suffix`.

### Task 4: A typed mark, and the bar

**Files:** modify `SuffixEngine.kt`, `PersonalEngine.kt`; tests in `NameTypingTest.kt`.

**Interfaces:**

- Consumes: Task 3.
- Produces:

```kotlin
// SuffixEngine.kt
/** The next forms of [name] after the letters [rest], as written, most likely first; the rules of [nameForm]. */
fun nameSteps(name: Name, rest: String, typedMark: Boolean): List<Suggestion>
```

**Decisions.**

- Typed text that holds the pack's mark exactly once, with letters on both sides or letters before and nothing after, is read as name, mark, rest: `names.find(before)` (a double word too) and the chains with `typedMark = true`. Its suggestions are `nameSteps`; its source is `Source.NAME`. If the letters after the mark are a complete chain and the written form differs from the typed text only by capitals, that form is a name fix (`ankara'ya` → `Ankara'ya`); if it equals the typed text there is no fix. Under a rule that restores, the letters before and after the mark are read through the restores (Task 5).
- Any other text with the mark, and any text with a character that is neither a letter nor the mark, gets the answer it gets today.
- The engine never answers a word with the mark by a fix without it.
- **The bar for typed letters without the mark.** When the letters are a plain name, or a plain name and the start of a chain, `nameSteps(name, rest, false)` are merged into the suggestions by score, the name fix's shown form among them. When the letters only begin a name, names are suggested (`names.startingWith`) only if nothing else begins with them (`mayBegin(start)` is false) and no other reading exists.
- A suggestion for a name is text as written, capital and mark included; `steps` counts the suffixes after the name as for a class chain.

- [ ] **Step 1: Write the failing tests** in `NameTypingTest` (same pack):
  - `aTypedMarkAfterANameInSmallLetters`: `ankara'ya` → clear fix `Ankara'ya`; `Ankara'ya` → no fix, source `NAME`; `ankara'yi` under `FixRule.NAMES` → no fix.
  - `aDoubleWordIsANameBehindATypedMark`: `can'ın` → `Can'ın`; `ankara'm` → `Ankara'm`.
  - `theBarAfterAName`: `ankara` suggests `Ankara'ya` and `Ankara'da` among its first three; `ankara'` suggests the same forms; `ankara'd` suggests `Ankara'da` and `Ankara'daki`; `ankarad` suggests `Ankara'da`.
  - `theBarBeforeTheNameIsComplete`: `ankar` (nothing else begins so) suggests `Ankara`; with an ordinary entry `ankastre` in the pack, `anka` suggests no name.
  - `anUnknownWordWithTheMarkIsAnsweredAsToday`: `tolgahan'a` has no suggestions and no fixes.
  - `theMarkInOddPlaces`: `'ankara`, `ankara''ya`, `an'kara'ya` and `ankara’ya` (curly) give what they give under `FixRule.KEYBOARD`; `ankara'` gives the name's bar; none throws.
  - `noFixDropsATypedMark`: for every test word above that holds the mark, no fix's text lacks it.
- [ ] **Step 2: Run** `./gradlew :engine:test`. Expected: the new tests fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :engine:test :cli:test :model-builder:test`. Expected: all pass.
- [ ] **Step 5: Commit** `feat: a typed apostrophe after a name, and a name's forms on the bar`.

### Task 5: Names from plain letters, and with a wrong key

**Files:** modify `PersonalEngine.kt`; tests in `NameTypingTest.kt`, `PlainTypingTest.kt`.

**Interfaces:** consumes Tasks 3 and 4; produces no new signature.

**Decisions.**

- Under a rule with `names` that restores (`FixRule.PLAIN_NAMES`), the readings of 7.14 also walk into names: a start is kept while a name begins with it, and after a complete name while a chain of its class begins with the rest. A complete reading that is a name form is a fix with the changes `RESTORED` and `NAME` (only `NAME` if no letter was restored). It is a name fix for `clearFix`: the name margin decides between names; against a restored word of the pack, the restored word's rule decides first, and the name fix is written only if no restored word of the pack and no word as typed exists.
- Behind a typed mark the letters before and after are restored the same way (`gokhan'in` → `Gökhan'ın`, `ankara'yi` → `Ankara'yı`).
- With `rule.namesInTypos`, the searches of 7.11 and 7.13 (`corrected`, `oneWrongKey`, `withWordFixes`) take name forms as candidates with their counts, as fixes that are `held` and carry `NAME` beside the change of the wrong key; such a fix follows those searches' rules in `clearFix` (support, floor, margin), not the name rule. Without the switch they never see a name.

- [ ] **Step 1: Write the failing tests** (pack of Task 3 plus the name `gökhan` (`Gökhan`, 200) and the plain letters of `PlainTypingTest`; a `Meant` that lacks the six letters, rule `FixRule.PLAIN_NAMES`):
  - `aNameIsRestoredAndMarked`: `istanbula` → `İstanbul'a`; `gokhanin` → `Gökhan'ın`; `gokhan` → `Gökhan`.
  - `lettersBehindATypedMarkAreRestored`: `ankara'yi` → `Ankara'yı`; `gokhan'in` → `Gökhan'ın`.
  - `aRestoredWordOfThePackComesFirst`: with the ordinary entry `ışık` and a made-up name `isik` (`Isik`, 500), `isik` → `ışık`.
  - `onAFullKeyboardTheRestoresPlayNoPart`: with a `Meant` that lacks nothing, `istanbula` → `İstanbul'a` and `gokhanin` has no fix.
  - `namesStayOutOfTheTypoSearchWithoutTheSwitch`: `ankarsya` with a tap that speaks for `a` under `FixRule.NAMES` has no fix; under `FixRule.NAMES.copy(namesInTypos = true)` its first fix is `Ankara'ya` with `Change.NEIGHBOUR` and `Change.NAME` among its changes.
  - `PlainTypingTest.thePlainRuleWithoutNamesIsUnchanged`: on the pack with names, under `FixRule.PLAIN`, three answers of that file's existing tests are what they are on the pack without names.
- [ ] **Step 2: Run** `./gradlew :engine:test`. Expected: the new tests fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :engine:test :cli:test :model-builder:test`. Expected: all pass.
- [ ] **Step 5: Commit** `feat: names from plain letters, and in the typo search behind a switch`.

### Task 6: The measurement in the terminal

**Files:** create `cli/.../NameEval.kt`, `cli/src/test/kotlin/suffixchain/cli/NameEvalTest.kt`, `suffix-engine/names.sh`; modify `cli/.../Main.kt`.

**Interfaces:**

- Consumes: `FixRule.NAMES`, `FixRule.PLAIN_NAMES`, `namesInTypos`, `PersonalEngine.suggest(..., isOtherSmallWord)`, `SuffixEngine.names`, `nameForm`; the cli's `Layout`, `Finger`, `DictWords`, the typist of `Eval` and the way `PlainEval` types a word and reads what the space writes.
- Produces: the command `cli names <pack> <test.tsv> <full list> --dicts <folder> [--out <folder>]`, and `names.sh`, which runs it on `data/tr.pack`, `data/tr.test.tsv`, `data/tr_full.txt` and the app's dictionaries, prints the report, saves it as `data/names-report.txt` and writes the lists into `data/`.

**The report**, by occurrences unless a list is named (7.16, measurement 1 to 6 and 8):

1. **The list.** How many plain names the pack holds, and how many it would hold at least counts of 20, 50 and 200 (counted from `data/names.tsv`, which holds every candidate with its count). Files: `names-top.txt`, the 300 most frequent plain names with spelling and count; `names-double.txt`, the 50 most frequent double words.
2. **Ordinary text.** Every word of the held-back text typed as it is, on the Turkish layout, under `FixRule.NAMES`: occurrences the space changes, in all and as a share; the 50 most frequent changed words with what they become. The same for the words of the full list seen fewer than three times. The bar's saving by the typist of `Eval` under `FixRule.NAMES` beside `FixRule.KEYBOARD`: the two numbers must be equal.
3. **Names typed joined.** (a) The words of the full list, seen three times or more, that are no word of the pack and that the rule changes: how many words and occurrences, split into "a name with a chain that takes the mark", "a name alone" and "a name with a chain without the mark"; file `names-joined.txt`, the 100 most frequent with what is written. (b) Every plain name with every chain of its class spelled with the mark, typed joined, weighted by the form's count: written right, written otherwise, left; the 30 most frequent of "written otherwise" and "left" by name.
4. **With a finger.** The simulated finger of `TapEval` on the Turkish layout, one wrong key: held-back ordinary words that come out as a name form under `FixRule.NAMES` and under `FixRule.NAMES.copy(namesInTypos = true)`, beside `FixRule.KEYBOARD`; and the name forms of 3b with one wrong key under both: fixed right, fixed wrong, left. One line says whether the switch breaks more than a third of what it fixes.
5. **Plain letters.** On the US layout under `FixRule.PLAIN_NAMES`: the name forms of 3b typed plain: right, another word, left; and the held-back ordinary words typed plain that come out as a name form, beside `FixRule.PLAIN`.
6. **The keyboard's lists.** The entries of `main_tr.dict` in small letters that the rule changes: how many, and file `names-in-tr-list.txt` with the 200 whose name is most frequent. How many plain names are entries of `main_en-US.dict` and of `main_sv.dict` in small letters, with the 30 most frequent by name.
7. **Time per answer** under `FixRule.NAMES` beside `FixRule.KEYBOARD`, as `PlainEval` times it: the middle and the slowest.

`isOtherWord` is `DictWords.asker` of the English and Swedish lists; `isOtherSmallWord` asks the same lists for the word as it stands.

- [ ] **Step 1: Write the failing tests** in `NameEvalTest`, on a made-up pack and made-up lists: `anOrdinaryWordThatReadsAsANameFormIsCounted` (a held-back word `ayşeye`-like made-up form the pack lacks, with its name listed: section 2 counts its occurrences and names it); `theBarSavingIsTheSameWithAndWithoutNames`; `aJoinedNameFormOfTheListIsSortedIntoItsKind` (one of each of the three kinds in 3a); `aSmallWordOfEnglishIsCountedInSection6`; `theReportNamesEverySection` (the seven headings are in the text).
- [ ] **Step 2: Run** `./gradlew :cli:test`. Expected: the new tests fail to compile.
- [ ] **Step 3: Implement** `NameEval` and the command; write `names.sh` after the pattern of `plain.sh`.
- [ ] **Step 4: Run** `./gradlew :cli:test`, then `./names.sh`. Expected: tests pass; the report prints seven sections and the four list files exist in `data/`.
- [ ] **Step 5: Commit** `feat: a terminal command that measures names at the space` (add `names.sh` with `git add -f`).

### Task 7: A recording answered with names

**Files:** modify `cli/.../ReplayArgs.kt`, `Replay.kt`, `ReplayReport.kt`; tests in `ReplayArgsTest.kt`, `ReplayReportTest.kt` (with `MadeUpReplay`).

**Interfaces:**

- Consumes: `FixRule.NAMES`, `FixRule.PLAIN_NAMES`, `Fix.isName`.
- Produces: `replay <pack> --names …`: `ReplayArgs.names: Boolean`. With it, after the usual report, a section "With names": every word of the recording that ended at a separator is asked again under the rule of its keyboard with `names = true`, and the section prints how many the space would then write differently from what the rule of its session writes, split into "a capital alone" and "a capital and the mark", and how many typed words held the mark. Counts only.

- [ ] **Step 1: Write the failing tests:** `ReplayArgsTest.namesIsAnOption`; `ReplayReportTest.theNamesSectionCountsACapitalAndAMark` (a made-up recording with `ankaraya`, `ankara` and `masa` on a pack with names: 2 written differently, 1 a capital alone, 1 a capital and the mark; no typed word in the printed text); `ReplayReportTest.withoutTheOptionTheReportIsUnchanged` (the report of an existing made-up case is the same text with the new code).
- [ ] **Step 2: Run** `./gradlew :cli:test`. Expected: the new tests fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :cli:test`. Expected: all pass.
- [ ] **Step 5: Commit** `feat: the replay bench can answer a recording under the rule with names`.

### Task 8: Measure, prove that nothing else changed, write the notes, stop

**Files:** create `docs/wp12-notes.md`; modify the design (`docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, a part "Set in the engine half" at the end of 7.16).

- [ ] **Step 1: Run the measurement:** `./build-pack.sh`, `./names.sh`. Read `data/names-top.txt`, `names-joined.txt` and `names-in-tr-list.txt`; add to `names-struck.txt` every entry that is plainly no name (a typo, a plain-typed ordinary word, a word of another language), each with its reason; rebuild and run again. Names that are a matter of judgement stay for the owner.
- [ ] **Step 2: The owner's recording.** From outside the project folder: `cli replay <suffix-engine>/data/tr.pack --names --dicts <app dictionaries> <recording>`; note the counts of the section "With names". The development pack is used because the app's pack has no names in this half; say so in the notes.
- [ ] **Step 3: Prove the rest unchanged.** `./eval.sh`, `./taps.sh`, `./plain.sh` and `./replay.sh <recording>` against the four files of Task 1, step 1: no difference apart from time lines. `git status` shows no change under `app/`. Run all three modules' tests.
- [ ] **Step 4: Write `docs/wp12-notes.md`:** what was built, in plain words; one table from sections 2 to 5 of the report and the recording's counts; the size of the list at 20, 50 and 200; the top of each list file, made-up or public names only; what was struck and why; what the measurement cannot show (no text with apostrophes exists to type from; the stand-ins of section 3); "seen on the way" for the keyboard half. End with **the decisions for the owner**, each with a recommendation: the least count; names to strike from the lists; whether any double word becomes a plain name; whether a name alone gets its capital; whether names join the typo search (the line of section 4).
- [ ] **Step 5: Add "Set in the engine half"** to 7.16: the names of the kind, the rules and the switch, format 5, the numbers of the table in two or three sentences, and what was left out.
- [ ] **Step 6: Commit** `docs: package 12, results of the engine half` and stop. The keyboard half gets its own plan after the owner's decisions.
