# Suffix-chain keyboard for agglutinative languages: design

Date: 2026-11-26
Status: approved 2026-11-27; goal 1 revised the same day after the work package 1 measurement
Name: **Eklemeli** (chosen by the owner on 2026-11-27; Turkish for "agglutinative", and it carries a few suffixes itself). Repository: https://github.com/kadirhas/Eklemeli, a fork of HeliBorg/HeliBoard.

## 1. Intent

Turkish builds long words by chaining suffixes: `yap-acak-lar-ınız-dan-dı`. Today's keyboards treat a picked suggestion as a finished word and jump to guessing the next word, so they help with the first part of a long word and then get in the way.

This keyboard's suggestion bar follows the word as it grows. Picking a suggestion keeps the word open and offers the next likely suffixes. Next-word guesses appear only once the word is finished.

The owner wants this for their own daily typing in Turkish, English and Swedish, mixed in one sentence. No existing keyboard does it. Best case, it becomes a community open-source project that others extend to Finnish, Hungarian and similar languages.

The owner is building this with an AI assistant and has no Android development background. Work comes in packages with clean stopping points.

## 2. Goals

1. **Suffix-chain suggestions for Turkish.** Behaviour as agreed with the owner:

   ```
   type  yap            →  [ yapacak ]     [ yapar ]         [ yaptım ]
   tap   yapacak        →  [ yapacaklar ]  [ yapacaktım ]    [ yapacaksın ]
   tap   yapacaklar     →  [ yapacakları ] [ yapacaklarını ] [ yapacaklardı ]
   press space          →  [ next-word guesses ]
   ```

   - **A tap keeps the word open, and the keyboard adds the space itself when the word probably ends there** (owner's decision, 2026-11-27; it replaces "picking a suggestion never adds a space").
     - After a tapped form, the space is added automatically when the word ends at that form at least 50% of the time. The 50% is a setting. The figure comes from the pack: occurrences of exactly this form divided by occurrences of this form and everything built on it.
     - Below that threshold nothing is added: the word stays open and letters keep extending it. `yapacak` usually continues, so it stays open; `yapacağım` usually ends, so it gets the space.
     - If the automatic space was wrong, the user deletes it and types on. The keyboard remembers this for that form (see 7.7).
     - Why: measured in work package 1 (`docs/wp1-results.md`). Never adding the space saves 28% of typing actions, an ordinary keyboard 36–38%, this rule 38.7–39.5%; on words of 11 or more letters it saves 46–48% against 38%. The overall lead is small; the gain is in long words.
   - Typing and tapping mix freely: after `yapacak`, typing `l` narrows the bar to continuations that start with `l`.
   - A tap adds one useful step (up to three suffixes; a setting, chosen by measurement), not a whole finished word. The three slots hold the most likely next steps for that word, ranked from real Turkish text.
   - **Which taps keep the word open (builder's call, for the owner to confirm).** A tapped word stays open when it is a Turkish word, or when it is any word and the sentence is currently Turkish (so `ya` → tap `yap` stays open, and `branch` tapped in a Turkish sentence stays open for `branche`). A tapped English or Swedish word in an English or Swedish sentence behaves exactly as in HeliBoard today, including its automatic space.
2. **Mixed-language sentences** such as "Abi onu ben branche pushladım." without switching keyboards. English and Swedish words keep HeliBoard's normal suggestions and autocorrect.
3. **Foreign stems take Turkish suffixes.** `push` offers `pushladım`. Where spelling and pronunciation give different vowel harmony (`branche` vs `brancha`), both are offered and the user's choice is remembered for that stem.
4. **Correct capital i, decided per word.** Auto-capitalised `iyi` becomes `İyi`; auto-capitalised English `i think` becomes `I think`. The decision uses the language of the word, not one global keyboard language.
5. **Private by construction.** No internet permission, no ads, no data leaves the phone. HeliBoard already works this way and that is kept.
6. **Public repository on the owner's personal GitHub, licensed GPL-3.0.**
7. **The suffix engine is language-neutral.** Turkish is the first language pack. Adding Finnish should mean building a new data file, not changing the engine.

## 3. Non-goals for the first version

- Swipe (glide) typing. The owner does not use it.
- Restoring Turkish letters from plain typing (`yaptim` → `yaptım`). The owner types `ş ğ ı ö ü ç` directly. This is wanted for a later version, so the data format must not make it hard: looking a word up by its plain-letter form should be possible later.
- Any language pack besides Turkish.
- Japanese. Its input problem (converting kana to kanji) is a different kind of problem.
- Play Store or F-Droid listing. Releases are APK files on GitHub.
- Making money. No paid tier, no ads, ever.

## 4. Anti-goals

- **A worse daily keyboard than the one it replaces.** If English and Swedish typing gets worse than stock HeliBoard, the project has failed even if the suffix feature works.
- **Noticeable lag.** Suggestions must appear as fast as HeliBoard's own.
- **AI-written issues or pull requests sent to HeliBoard.** Their `AI_USAGE.md` forbids it. This project is a fork and takes from upstream; it sends nothing back unless a human writes it.

## 5. Constraints

- **Licence.** HeliBoard is GPL-3.0, so the whole app is GPL-3.0. Zemberek is Apache-2.0, which is compatible with GPL-3.0; its notice must be kept.
- **Development machine.** WSL2 Ubuntu on Windows, Java 11 runtime only, no Android SDK, no JDK. Emulator support (KVM) and disk space are available. Everything else must be installed, preferably inside the home directory without `sudo`.
- **Phone.** HeliBoard supports Android 5.0 and up, so the owner's phone is not a constraint.
- **Zemberek cannot run on the phone.** Its current version (0.20.1) is compiled for Java 21 and depends on server-side libraries. Android cannot be relied on to run it. See section 7.
- **Work packages.** Each package ends with something the owner can see or try, and the work can stop there for days.

## 6. Approaches for the base

The owner chose between three ways to get a keyboard to build on.

| | A. Fork HeliBoard | B. Build on FlorisBoard | C. From scratch |
|---|---|---|---|
| Licence | GPL-3.0, forced | Apache-2.0, free choice | Free choice |
| Day one | Complete keyboard with autocorrect, layouts, themes and multilingual typing | No word suggestions or autocorrect in current releases | Nothing usable |
| Our effort goes into | The suffix-chain feature | Rebuilding prediction for three languages first | Everything |
| Main cost | Hooking into a large, older codebase | English and Swedish worse than SwiftKey for a long time | Months before daily use |

**Chosen: A, with GPL-3.0.** The owner's main goal is a keyboard they use every day, and only A gives one from the start. GPL-3.0 also matches what the owner cares about: it stays real open source, and nobody can fold the code into a closed commercial product.

Two things the owner should know about this choice:

- A licence protects code, not the idea. Anyone may write their own suffix-chain keyboard.
- Code written largely by an AI assistant may have weaker copyright protection in some countries. That does not affect using or publishing the project. It could matter if the owner ever wanted to enforce the licence or sell a separate licence for the engine.

## 7. How the suffix engine works (builder's call, made here)

The owner left the technical approach to the builder. This section records the calls made and why.

### 7.1 Two parts: a builder on the PC, an engine on the phone

Three ways to produce suffix suggestions were considered.

| | 1. Run Zemberek on the phone | 2. Whole-word list only | 3. Pre-built suffix model (chosen) |
|---|---|---|---|
| How | Ship the grammar library in the app and ask it at each keystroke | Ship a frequency list of full word forms and complete from it | Use Zemberek on the PC to analyse a large text collection once; ship the result as a compact data file read by a small engine |
| Problem | Compiled for Java 21, heavy dependencies, slow start; may not run on Android at all | Only knows forms it has seen; fails on rare stems and on foreign stems like `push` | More design work up front |
| Other languages | Each needs its own library on the phone | Works, with the same weakness | Each needs only its own data file |

**Chosen: 3.**

- **Model builder** (runs on the PC, never on the phone). It reads a large collection of Turkish text, uses Zemberek to split every word into stem and suffixes, and counts which suffix steps follow which. It writes a **language pack**: one data file.
- **Engine** (runs on the phone and on the PC). A small library written from scratch in Kotlin with no Android code in it and no dependency on Zemberek. It loads a language pack and answers one question: *given what is typed so far, what are the best next steps?*

The engine being free of Android code means it can be tested and demonstrated on the PC before any Android tooling exists.

### 7.2 What a language pack contains

1. **Stems**, each with its class. The class captures what decides the shape of the suffixes: word type (verb or noun-like), last vowel, and how the stem ends. Stems that change when a suffix is added (`kitap` → `kitabı`, `burun` → `burnu`) carry their changed form.
2. **Suffix chains per class**, stored as they are actually written for that class, each with a count of how often it was seen. Because the chains are stored already-spelled per class, the engine needs no vowel-harmony rules of its own. That is what keeps the engine language-neutral.
3. **Per-stem counts** for common stems, so `yap` can rank its own favourite continuations above the class average.

### 7.3 Choosing the three slots

- A candidate is any continuation of the current word by up to three suffixes that is itself a complete, valid word. Three was the best value measured in work package 1; it is a setting.
- **The engine also completes Turkish stems.** For `ya` it offers `yap`, and for `kal` it can offer `kalem` next to `kaldı`. A longer stem and a suffix step compete in one ranking, so Turkish stem completion does not depend on HeliBoard's Turkish dictionary.
- Candidates are ranked by how often real text passes through them, using the stem's own counts where there are enough and the class counts otherwise.
- The three slots may contain a form and its own extension (`yaptı` and `yaptım`). This is a setting; allowing it measured slightly better in work package 1.
- When the typed text is not the start of any Turkish stem or a known stem plus valid suffixes, the engine returns nothing and HeliBoard's normal suggestions and autocorrect are shown unchanged. A misspelled Turkish word is therefore still corrected by HeliBoard.

**Sharing the three slots (builder's call).**

| The word being typed is | The slots hold |
|---|---|
| Valid only as Turkish | Engine candidates in all three |
| Valid only as English or Swedish, sentence not Turkish | HeliBoard's suggestions, untouched |
| Valid in both (`on`, `at`, `can`) | Two slots for the language HeliBoard currently prefers for the sentence, one for the other |
| A foreign word in a Turkish sentence (`push`) | Turkish suffix steps in two slots, HeliBoard's best completion (`pushing`) in one |

With the Turkish pack switched off, the bar must be identical to stock HeliBoard. That is the regression check for the "worse daily keyboard" anti-goal, and it is tested from package 3 on.

### 7.4 Measuring quality

The builder holds back part of the text collection as a test set. A simulated typist types every test word using the bar whenever it helps, and the tool reports **taps and keys per word compared with typing every letter**. This number decides the tunable settings and catches regressions. It is reported at the end of the engine work package.

### 7.5 Foreign stems

When the word being typed is a valid English or Swedish word and the surrounding sentence is Turkish, the engine offers Turkish suffixes for it. The class is guessed from the last written vowel. Because pronunciation can disagree with spelling, the engine also offers the other harmony variant, and stores the user's pick for that stem in a small on-device table.

A foreign stem can be used as a noun (`branche`) or turned into a verb with `-la/-le` (`pushladım`), and the keyboard cannot know which from the English dictionary. So:

- The model builder keeps word-building suffixes such as `-la/-le`, `-lı`, `-sız` in the chains. They are needed for native words too (`temizle-`, `başla-`).
- For a foreign stem, one of the Turkish slots always shows the verb path as a single longer step: the stem, `-la/-le`, and the most common verb ending (`pushladım`). This is the one exception to the one-or-two-suffix rule. The other Turkish slot shows the most common noun step (`pushu`).
- The owner agreed that `push` must offer `pushladım` directly, so reaching it only by typing `l` first is not enough.
- Once the user has picked a path for a stem, that stem's own picks rank first (see 7.7).

### 7.6 Text collection

The builder picks an openly licensed Turkish text collection and records its licence in the repository. Conversational text (for example subtitle-based frequency lists) is preferred over encyclopedia text, because the keyboard is used for chat. Only counts are shipped, never the text itself.

### 7.7 Learning from the user's picks (builder's call, kept narrow)

"Learning" in package 6 means re-ranking only:

- The engine keeps a small on-device table of which continuation the user picked or typed for which stem, and blends those counts into the ranking.
- The same table records every automatic space the user deleted in order to continue the word. Each one lowers that form's "ends here" share for this user, so the keyboard stops adding the space after forms this user tends to extend.
- The language pack stays read-only. The table is a separate small file, so the pack format needs no writable part.
- New words the user types are learned by HeliBoard's existing user history, as today. The engine treats such a word like a foreign stem.
- The table never leaves the phone and is cleared together with HeliBoard's "clear personal data".

### 7.8 One personal stem table (owner's decision, 2026-11-28)

Sections 7.5 and 7.7 were planned as two work packages. They are built as one, around a single on-device table, because learning has to cover most foreign-stem cases anyway.

- **The table** holds, per stem: its sound class (which decides how suffixes are spelled after it), and how often the user used which ending. It also holds the two things 7.7 already listed: which continuations the user picks, and which automatic spaces the user deletes.
- **The user's typing fills it.** When a typed word splits into a stem and a Turkish suffix chain, the stem and its sound class are recorded. Typing `branche` once tells the keyboard that `branch` takes front-vowel suffixes, with no guessing about pronunciation, and makes the other endings of that class available.
- **The other languages' dictionaries only give a first guess.** For a stem the table has not seen, a word HeliBoard knows in English or Swedish is offered Turkish suffixes in a Turkish sentence, in both spellings where spelling and pronunciation may disagree (7.5). They also keep HeliBoard from "correcting" such a word on first use.
- **Needed either way:** suffix chains per sound class in the language pack (7.2 item 2), and splitting a typed word into stem and suffix.
- **Not measurable like the Turkish bar.** There is no large collection of mixed Turkish-English text; the owner's phone is the judge.

### 7.9 A bar that is never empty (owner's decision, 2026-11-28)

After a day of use the owner asked that the bar always shows likely words, also in an empty field and after a space. HeliBoard has next-word guesses only from what it has learned from the user, so at first the bar is blank there. Built in package 5, on the personal table. The slots fill in this order:

1. Words the user typed after the previous word (HeliBoard's own history).
2. The user's most used words.
3. The most common words of the language pack.

Fields where the app asks keyboards for no suggestions keep an empty bar.

### 7.10 Forgiving a wrong letter (owner's decision, 2026-11-28)

A mistyped Turkish word gets suffix suggestions only if HeliBoard's spell-checker happens to know the corrected form; otherwise the user deletes and retypes. Wanted as a package of its own after package 5: the engine also looks up words that are one neighbouring key away from the typed letters, and offers the corrected word and its continuations. Learning a user's own frequent mistaps can follow later.

**What HeliBoard already does.** HeliBoard corrects a neighbouring key itself, but only towards whole words in its own word list (`kwndim` → `kendim`). Since 0.2.1 a tapped correction follows the chain rule. Missing today: while the wrong letter is in the word the engine finds no word starting with those letters, so the bar has no continuations; and long forms that HeliBoard's list does not have (`yaoacaklarından`) are not corrected at all.

**Approaches considered (2026-11-30).**

| | 1. Neighbouring keys (chosen first) | 2. Where the finger landed | 3. Any one-letter mistake |
|---|---|---|---|
| How | Each typed letter may be one of the keys around it; keep the versions that begin a known word, rank by how common they are | As 1, but a tap near the edge towards the other key counts more than one in the middle of the key | Also a missing, extra or swapped letter |
| Gain | Matches this section; measurable in the terminal with artificial typos | Better ranking; the step towards learning the user's tapping habits | Covers more typos |
| Cost | Ranking ignores where exactly the key was hit | Touches more HeliBoard code; hard to simulate in the terminal | Many more candidates, more wrong fixes at the space |

The owner chose 1 now and 2 on top of it as the next package; 3 is too generic. The final goal is learning the user's own tapping habits (the owner presses `o` for `p` more often than other mistakes), possibly with a heat map of where keys are really hit, as SwiftKey does.

**Owner's decisions (2026-11-30):**

- **The fix is offered in the bar and also made at the space** when it is clear, following HeliBoard's auto-correction setting. One backspace right after it puts the typed letters back.
- **A word kept against a fix is learned on its second use, not its first.** Undoing the fix with backspace counts as a use. This is the same two-use rule as for other words no dictionary explains (package 5): one use is a filter against learning typos.
- **A removed word is gone.** Removing a word from the bar (long press) also removes what Eklemeli learned about it, so it has to be used twice again to come back. Today the removal only reaches HeliBoard's dictionaries and the word keeps returning from Eklemeli's table.

**Builder's calls (to be checked on the phone):**

- **When the engine looks for a fix.** Only when the typed letters begin nothing the engine knows (pack, learned stems, the user's words, a word of another language with Turkish suffixes), the word is not a word of any enabled language, the sentence is in the pack's language, and at least three letters are typed. Correctly typed words therefore see no change. Exactly one letter may be wrong, in any position, including the first.
- **Neighbours come from the keyboard layout** on screen: the keys around a key on its own row and the rows above and below. The engine gets them from the keyboard and stays free of any layout; the terminal tools use the Turkish QWERTY layout.
- **The engine takes "which letter may stand for which" as a table**, not as a fixed neighbour rule, so that restoring Turkish letters from plain typing (section 12) can reuse the same lookup with its own table.
- **What the bar shows.** The best corrected form in the centre, then its continuations and other corrections. A correction may also land on one of the user's own words (used twice) or a form of a learned stem.
- **When the space fixes it.** The corrected form must be a complete word of the same length, clearly ahead of the next corrected complete word (the margin is set by the measurement below), and HeliBoard must have no auto-correction of its own for the word: where HeliBoard already corrects, its correction stays, so nothing gets worse than today.
  - Set in the engine half: the fix must be written at least 3 times as often as the next one. The measurement and the reasons are in `docs/wp6-notes.md`.
  - The risk is real: a rare correct form one key away from a common one is changed, mostly a personal ending (`tanıştırırdık` → `tanıştırırdım`). Two protections were measured and not taken, because they cost more good fixes than they save: leaving a word whose letters part from known words only in the last letter, and leaving a complete word plus one letter. The first stays in the engine as a switch (`FIX_TAIL`, off). Undoing a fix counts as a use, so such a word is safe after it is kept twice.
- **Measured in the terminal before the keyboard part**, on the held-back test text with one letter of each word replaced by a random neighbouring key: how often the intended word is in the bar, and at the space how often it is fixed right, fixed wrong, or left. Also the risk: how many correctly typed words the pack does not know would be changed at the space.

## 8. How it plugs into HeliBoard

Findings from reading HeliBoard's source at version 4.3-beta2:

| Need | Where it lives today | Change |
|---|---|---|
| Put engine results in the bar | `Suggest.kt`, `getSuggestedWordsForNonBatchInput`, which merges results from `DictionaryFacilitator.getSuggestionResults` | When the engine recognises the word being typed, its continuations fill the slots. They are marked with a new suggestion kind, "continuation". |
| Keep the word open after a tap | `InputLogic.onPickSuggestionManually` calls `commitChosenWord`, then arms an automatic space and shows next-word predictions | For a pick that stays open under the rule in goal 1: replace the word being composed with the picked form and refresh the bar with its continuations. If the form passes the 50% rule, also add the space. All other picks take the existing path unchanged. |
| Per-word capital i | `Suggest.capitalize(word, capsMode, mainLocale)` always uses the main language | Use the language the word was recognised in. For an auto-capitalised first letter, re-decide `I` or `İ` while the word is still being composed, and at the latest when it is committed. When the word is valid in both languages, fall back to the language HeliBoard already tracks as currently preferred. |
| Know the sentence language | `DictionaryFacilitatorImpl` keeps a confidence score per language | Reuse it; do not build a second language detector. |

**Settled in work package 3** (see `docs/wp3-notes.md`), still to be tuned on the phone:

- After an automatic space the bar shows two continuations of the word just tapped (centre and left) and the best next-word guess (right). Without a next-word guess, a third continuation takes the slot.
- The automatic space is inserted at once and visibly. One backspace removes it and reopens the word. A space typed right after it is not doubled, and punctuation typed right after it attaches to the word.
- While a word is being typed, a suggestion from another language counts as "the word is also valid there" only if it starts with the typed letters; a spelling correction does not.

**Settled in work package 4** (see `docs/wp4-notes.md`):

- Only a capital the keyboard made by itself is re-decided. A capital typed with shift is the user's choice, and it is the way to overrule the keyboard.
- The keyboard remembers which capital the key gave and asks every enabled language how it would capitalise that key's letter. Only if they differ is there anything to decide. With Turkish, English and Swedish that is the `i` key alone; the `ı` key gives `I` everywhere.
- A language counts for a finished word if its dictionary, or the suffix pack for the pack's language, has the word. While the word is still being typed a language also counts if the word may still become one of its words. If all languages that count want the same capital, it is written. If they disagree, or none counts, the sentence's language decides.
- The decision at the space is committed like an auto-correction: backspace right after it puts the key's own letter back.
- A tapped suggestion keeps its own capital. Suggestions were already capitalised by their dictionary's language in the HeliBoard version this fork is based on, so `Suggest.capitalize` needed no change.
- HeliBoard's own count of which language is being typed now undoes an automatic capital with each language's rules. Before, `Is` typed on a Turkish layout was looked up in the English dictionary as `ıs` and counted against English.

**Settled in work package 5** (see `docs/wp5-notes.md`), to be tuned on the phone:

- **Where the class chains come from.** Since package 1 the pack stores whole forms per dictionary word, not chains per class as 7.2 planned. The class chains are now derived from those forms when the pack is built: every form of a noun or adjective that starts with the word itself gives the chain "rest of the form" for the word's class. A class is the last vowel group (`a ı`, `e i`, `o u`, `ö ü`) and the last letter (vowel, voiceless consonant, other). Verb chains for a stem made into a verb come from the native verbs in `-la/-le`.
  - No single frequent word decides: each dictionary word counts with at most 5,000 of its occurrences.
  - The rule that sorts a stem into its class is a line of text in the pack. The engine still has no Turkish in it.
- **The user's forms in the bar.** Up to two of the three slots go to forms the user has written, ordered by how often the user's words were that form or were built on it. The third stays the pack's.
  - A form written once is offered when half of it is typed (`göndereyim` from `gönde`), a form of a learned stem from the stem on.
  - A word that no dictionary and no chain explains needs two uses before it is offered or protected from auto-correction, so a typo does not come back.
- **When a stem is learned.** A written word that the pack does not have, and that is a known word followed by a complete class chain, stores the class its chain belongs to. "Known word" is a word of another enabled language, a word the user wrote before, or an already learned stem. A new stem is only learned in a Turkish sentence.
- **Before a stem is learned,** a word of another enabled language gets Turkish suffixes only in a Turkish sentence, only if the pack has nothing for the typed letters, and only from three letters on. The slots show the most likely noun step and the verb form `-ladım/-ledim` for the written vowel; the other vowel group follows, and typing the vowel picks it (`branch` + `e`).
- **The automatic space** uses: (pack share × 6 + times the user ended the word at this form) ÷ (6 + times the user's words passed through this form + times the user deleted the automatic space and went on). One deleted space turns it off for a form the pack gave 60%; ending the word there once turns it back on.
- **Fill words** appear only where HeliBoard would show next-word guesses, behind those guesses. The pack's most frequent words are left out when the sentence is in another language.
- **Learning follows HeliBoard's typing history:** nothing in incognito mode, in fields without suggestions, or with "personalised suggestions" off; switching that setting off clears the table. A word deleted again within a minute is taken back.

**Settled in work package 6** (see `docs/wp6-notes.md`), to be tuned on the phone:

- **Neighbours** come from the letter keys on screen, in the keyboard's own units (the usual gap between keys of a row, the usual gap between rows); capital keys count as their small letters.
- **The space writes the engine's fix** like an auto-correction, under HeliBoard's conditions for one (setting and field allow it, the word is being typed and not resumed, no digits), only where HeliBoard has no correction of its own and no suggestion of any language continues the typed letters. A word of HeliBoard's dictionaries of the pack's language is not corrected, as typed, in small letters or with only the first letter capital (names); its typing history does not count, because it learns a typo on its first use.
- **Undoing a fix** is HeliBoard's revert; the reopened word is then committed and learned once, which is the use that counts.
- **A word kept open after a tap** counts as typed for the engine's fix (`gidiyor` tapped, `ız` typed: the space writes `gidiyoruz`). HeliBoard's own corrections still do not run on it, as before.

Changes to HeliBoard's own files are kept as small as possible and marked, so that pulling in upstream updates stays manageable. New code lives in its own modules and packages.

## 9. Repository layout

```
engine/          the suffix engine: plain Kotlin, no Android, no Zemberek
model-builder/   PC-only tool: Zemberek + text collection → language pack
app/             HeliBoard fork, depends on engine, ships the Turkish pack
docs/            this design, plans, attribution
```

The repository is a real fork of HeliBoard with its history kept, and with HeliBoard as an upstream remote. The app gets its own name, icon colour and application id so it installs next to SwiftKey and stock HeliBoard.

## 10. Work packages (outline)

Each is a stopping point. The detailed plan is written separately.

| # | Package | The owner can see or try at the end |
|---|---|---|
| 0 | Owner's housekeeping: pick the name, create the fork | Nothing to build |
| 1 | Engine and model builder on the PC, with a small command-line demo and the taps-per-word number | Type `yap` in a terminal and see the three suggestions; walk a whole word |
| 2 | Android tooling on this PC; build unmodified HeliBoard under the new name; install on the phone | The renamed keyboard typing on the phone, no new features yet |
| 3 | Suffix-chain suggestions in the bar; a tap keeps the word open | The headline feature on the phone |
| 4 | Per-word capital i | `İyi günler` and `I think` both come out right |
| 5 | The personal stem table (7.8): learning from the owner's typing and picks, and foreign stems with Turkish suffixes, built as one package. Also the bar that is never empty (7.9) | `branche` typed once makes `branchi`, `branchten` available; `pushladım`; picks and deleted spaces are remembered; likely words in an empty field and after a space |
| 6 | Forgiving a wrong letter (7.10), approach 1: neighbouring keys. Built in two halves with a stop between: the engine with the terminal measurement, then the keyboard | A mistyped word still gets its suffix suggestions, and the space fixes it when the fix is clear |
| 7 | Forgiving a wrong letter, approach 2: where the finger landed (7.10) | Better fixes when a key was hit near its edge |
| 8 | Restoring Turkish letters from plain typing (section 12), on the lookup of package 6 (owner's order, 2026-11-30: after 7, because the owner does not use it and HeliBoard already fixes whole words) | `ogrendim` on a UK or US layout offers `öğrendim` and its continuations |

**Order: engine first (builder's call).** The engine is the only part that might not work well, it needs no Android tooling, and the owner can judge the suggestions in a terminal before any effort goes into the phone side.

## 11. Left to the builder

- The on-disk format of the language pack.
- The exact definition of stem classes, guided by what Zemberek reports.
- Which text collection to use, within the licence rule in 7.6.
- Default values of the tunable settings, decided by the measurement in 7.4.
- How Android tooling is installed on the PC, and how the APK gets to the phone.
- Test strategy for each package.

## 12. Later

- Restoring Turkish letters from plain typing, for people who write Turkish on a UK or US layout (`ogrendim` → `öğrendim`). HeliBoard's own lookup already ignores the marks for whole words in its list (its letter table maps `ö` to `o`, `ğ` to `g`, `ş` to `s`, `ı` to `i`), but the suffix bar gets nothing. Unlike a wrong letter, several letters per word may need restoring, and the lookup must run on every word, not only when the typed letters begin nothing (`cok` → `çok`; `isi` may be `işi`, `ısı` or `isi`). Builds on the lookup of 7.10.
- Language packs for Finnish, Hungarian, Estonian.
- F-Droid listing.
- Proper nouns with an apostrophe before the suffix (`Ankara'ya`).
- Learning the user's own tapping habits for fixing wrong letters, possibly with a heat map of where keys are really hit (7.10).
