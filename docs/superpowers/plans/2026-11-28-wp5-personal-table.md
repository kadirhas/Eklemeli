# Work package 5: the personal stem table — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The keyboard learns from the owner's typing, offers Turkish suffixes for words the pack does not have (`branch` → `branche`, `push` → `pushladım`), and never shows an empty bar where suggestions are allowed.

**Architecture:** The language pack gains *class chains*: the suffix chains of all native stems of one sound class, stored as ordinary pack entries under a placeholder stem, plus a small rule that maps a stem to its class. The engine module gains a personal table (word counts, stem classes, wrong automatic spaces) and a `PersonalEngine` that blends it into the answers. The app only wires this to HeliBoard: the bar, the learn and unlearn calls, and the fill words.

**Tech stack:** Kotlin (engine, builder, app glue), Java (HeliBoard's `InputLogic`), Zemberek on the PC only.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, sections 7.5, 7.7, 7.8, 7.9 and the slot table in 7.3.

## Global constraints

- The engine stays free of Android code, Zemberek and Turkish rules. Everything Turkish is in `model-builder` and ends up as data in the pack.
- With the pack's language not enabled, or the setting off, the bar is identical to HeliBoard's.
- The suggestions for Turkish words must not change for a user with an empty personal table: the evaluation tables of `eval.sh` stay identical.
- Nothing leaves the phone. The table is one file in the app's private storage and is cleared together with HeliBoard's typing history.
- Learning follows HeliBoard's own rules for when a word may be learned (not in incognito mode, not in fields without suggestions, not with personalised suggestions switched off).
- Changes to HeliBoard's files stay small and are marked `Eklemeli`.

## Decisions made here (builder's calls)

| Question | Decision |
|---|---|
| Where do "suffix chains per sound class" come from? | From the pack's own entries: every form of a noun-like lemma that starts with the lemma text gives the chain "rest of the form" for the lemma's class. Verb chains for foreign stems come from native verbs in `-la/-le`, cut before the `l`. |
| What is a sound class? | Last vowel group (`a ı`, `e i`, `o u`, `ö ü`) × last letter (vowel, voiceless consonant, other). The rule is a text line in the pack, so the engine has no Turkish in it. |
| Pack format | Compiled format version 3: one more section holding the rule. Class chains are ordinary entries whose stem is one private-use character per class. |
| How do the user's counts change the ranking? | Up to two of the three slots go to forms the user has written before (ordered by how often the user's text passes through them); the rest stay the pack's. A word no dictionary knows needs two uses. |
| When is a stem learned? | When a committed word is not in the pack and splits into a stem and a complete class chain, and the stem is a word of another enabled language, a word the user typed before, or an already learned stem. The class that fits the typed chain is stored. |
| First guess for an unlearned stem | Only when the sentence is in the pack's language, the pack has nothing for the typed text, and the stem is at least 3 letters. Both spellings (written vowel and its front/back counterpart) are offered. |
| Automatic space with learning | share = (pack share × 4 + times the user ended the word here) / (4 + times the user's words passed through here + times the user deleted the automatic space and went on). |
| Fill words | After HeliBoard's own next-word guesses: the user's most used words, then the pack's most frequent words. Only where HeliBoard would show next-word guesses at all. |

## Review focus

- A typo committed once must not come back as a suggestion or block auto-correction: plain words need two uses.
- An English sentence must keep HeliBoard's bar: no guessed Turkish suffixes when the sentence is not Turkish.
- A damaged or half-written table file must load as an empty table, never crash the keyboard.
- Backspacing over a word must take back what was learned from it, as HeliBoard does for its own history.
- A word of 1 letter, with digits or with an apostrophe is never learned and never split.

---

### Task 1: class chains and the stem rule in the pack

**Files:** create `engine/.../StemRule.kt`, `model-builder/.../ClassChains.kt`; modify `PackIO.kt`, `LanguagePack.kt`, `PackCompiler.kt`, `CompiledPack.kt`, `SuffixEngine.kt`, `Segmenter.kt`, `ZemberekSegmenter.kt`, builder `Main.kt`; tests `StemRuleTest`, `ClassChainsTest`, additions to `PackIOTest`, `CompiledPackTest`.

**Produces:**
- `class StemRule(harmony: Map<Char, Int>, alternate: List<Int>, ending: Map<Char, Int>, otherEnding: Int, verbLink: List<String>)` with `harmonyCount`, `harmonyOf(stem): Int` (−1 when no letter decides), `endingOf(stem): Int`, `alternateOf(harmony): Int`, `nounMark(harmony, ending): Char`, `verbMark(harmony): Char`, `verbLinkOf(harmony): String`, `encode(): String`, `StemRule.decode(text)`, `StemRule.isMark(c)`.
- `LanguagePack.of(language, entries, stemRule = null)`, `LanguagePack.stemRule`, `CompiledPack.stemRule`.
- `ClassChains.build(entries, rule, nounPos: Set<String>, verbPos: Set<String>, minLemmas: Int): List<PackEntry>`.
- Text pack: optional second line `#stem-rule <encoded>`.

- [ ] Tests first: rule round trip; `harmonyOf("branch") == a-group`, `harmonyOf("sync") == -1`; class chains from a hand-made list (`ev`, `evi`, `evler`, `el`, `eli` → class `e/other` has `i` with both counts, `kitap`/`kitabı` contributes nothing for `ı`); `başla`, `başladı`, `başlıyor` → verb class `a` has `la`, `ladı`, `lıyor`; a compiled pack keeps its rule; a version 2 pack is refused.
- [ ] Implement; `./gradlew test` in `suffix-engine`.
- [ ] Rebuild both packs (`build-pack.sh`, `build-release-pack.sh`); `eval.sh` gives the same tables as `data/eval-report.txt`; record pack size and class-chain counts.
- [ ] Commit.

### Task 2: engine questions about stems

**Files:** modify `SuffixEngine.kt`; test `StemSuggestTest`; fixtures `TinyPack` gain a rule and class entries.

**Produces:**
- `SuffixEngine.stemRule: StemRule?`
- `stemSteps(stem, rest, harmony): StemSteps` with `nouns` and `verbs`, each a ranked `List<Suggestion>` of whole words.
- `harmoniesOfChain(stem, rest): List<Int>`: classes in which `rest` is a complete chain after `stem`.
- `stemEndShare(stem, rest, harmony): Double`
- `formsThrough(word): List<String>` and `stemFormsThrough(stem, rest, harmony): List<String>`: the word and the shorter forms it is built on.
- `commonWords(n): List<String>`: the pack's most frequent complete words, without class entries.

- [ ] Tests first, then implement; precomputed answers must also work for class prefixes.
- [ ] Commit.

### Task 3: the personal table and `PersonalEngine`

**Files:** create `engine/.../PersonalTable.kt`, `engine/.../PersonalEngine.kt`; tests `PersonalTableTest`, `PersonalEngineTest`.

**Produces:**
- `PersonalTable`: `count(word)`, `add(word, delta)`, `harmonyOf(stem)`, `setHarmony(stem, h)`, `continuedAfterSpace(form)`, `addContinued(form)`, `words()`, `clear()`, `write(out)`, `PersonalTable.read(input)` (never throws on bad lines).
- `PersonalEngine(engine, table)`:
  - `suggest(typed, guessStems: Boolean, isOtherWord: (String) -> Boolean): Answer` where `Answer(suggestions, source)` and `Source` is `PACK`, `LEARNED_STEM`, `GUESSED_WHOLE`, `GUESSED_PART`, `OWN_WORD` or `NONE`.
  - `learn(word, isOtherWord)`, `unlearn(word)`, `spaceWasWrong(form)`, `clear()`
  - `knows(word)`, `endShare(form)`, `keepsAsTyped(word, guessStems, isOtherWord)`, `topWords(n)`

- [ ] Tests first: `göndereyim` typed once is offered at `gönder`; a plain unknown word needs two uses; `branche` learned makes `branch` offer front-vowel forms and `branchten`; `push` guessed in a Turkish sentence offers a noun step and a `-la` verb, nothing in an English sentence; one deleted automatic space after a 0.6 form stops the space, ending the word there again brings it back; unlearn reverses learn; write and read round trip; garbage file gives an empty table.
- [ ] Implement; commit.

### Task 4: the keyboard

**Files:** modify `SuffixChain.kt`, `SuffixBar.kt`, `Suggest.kt`, `InputLogic.java`, `DictionaryFacilitatorImpl.kt`; tests in `SuffixChainTest`, `SuffixBarTest`, `SuggestTest`, `InputLogicTest`; `TestPack` gains the rule and class entries.

- [ ] `SuffixChain`: owns the `PersonalEngine`, loads and saves the table file (written a few seconds after a change, on a background thread, to a temporary file first), holds the dictionary facilitator for "is this a word of another enabled language" and "is the sentence in the pack's language".
- [ ] `Suggest.kt`: continuations come from `PersonalEngine.suggest`; a guessed stem that is still an unfinished foreign word gets one slot; a word the table says to keep is not auto-corrected; an empty typed word gets fill words after HeliBoard's own guesses.
- [ ] `DictionaryFacilitatorImpl`: `addToUserHistory` → learn, `unlearnFromUserHistory` → unlearn (only words learned in the last minute), `clearUserHistoryDictionary` → clear.
- [ ] `InputLogic`: a letter or a continuation tap right after deleting an automatic space reports `spaceWasWrong`; a continuation tapped right after an automatic space takes the shorter form's count back.
- [ ] The test classes named in the notes of packages 3 and 4 pass as before.
- [ ] Commit.

### Task 5: on a device, notes, version

- [ ] Emulator, Turkish with English and Swedish, debug and release builds: the sequence for the notes (learned form, `branche` → `branchi`, `pushladım`, wrong automatic space remembered, empty field and after a space, an English sentence unchanged), the table file survives a restart, no crash in the log.
- [ ] `docs/wp5-notes.md`, design section "Settled in work package 5", version 0.4.0, commit.
