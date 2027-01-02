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
     - **Replaced on 2026-12-17 (owner's decision, 7.19):** from package 19 the space follows every such tap, also below 50%. In three recordings the word that stayed open was never typed on by hand, and in 14 of 29 such taps the next word was typed onto it. The share now only decides what the bar shows behind the space.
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

### 7.11 Where the finger landed, and several wrong letters (owner's decision, 2026-12-01)

**Intent.** After a short time with package 6 on the phone the owner reports: typing with one hand, the suffix bar makes this keyboard better than SwiftKey; typing with both hands it is behind. With both hands the owner types fast and leans on the keyboard to clean up. The owner's mistakes are wrong letters, a neighbouring key instead of the right one, often more than one in a word. Package 6 fixes a word with exactly one wrong letter; everything else ends in backspace and retyping. SwiftKey fixes such words, but learns them word by word, so every suffix form has to be taught and a newly learned form makes its sister forms look like typos. This keyboard knows the forms already; what it lacks is trust in a fix. The owner also wants it to grow more sure of the owner's own habits over time: that is the package after this one.

**Goals.**

1. A word with two wrong letters is fixed at the space when the fix is clear (`yaoacaklsr` → `yapacaklar`), and the bar offers the meant word and its continuations while it is typed.
2. Where each tap landed counts. A tap near the edge towards another key speaks for that key; a tap in the middle of a key speaks for the key itself. This picks between fixes (`yaoan`: `yapan` or `yalan`) and holds a fix back when the taps say the letters were meant.
3. Correct words the pack lacks are changed less often than in package 6 (8.9% in its measurement), not more, although more kinds of typo are now fixed.
4. A typo that still begins a known word but is not one (`feldi`, `bie`) is fixed at the space too, when the taps support it. Package 6 skips these (6.6% of one-letter typos in its measurement).
5. What a tap on a spot probably meant is kept as plain numbers per key, so that the next package can replace the same-for-everyone numbers with the owner's own.

**Non-goals for this package.**

- Learning anything from the owner's taps or fixes. Nothing about taps is stored.
- Missing, extra or swapped letters, and a missed space bar. The owner's mistakes are wrong letters.
- Changing a word that is a complete known word as typed (`geldin` meant as `geldim`), wherever the taps landed.
- Changing how HeliBoard's own correction works, or which of the two wins: where HeliBoard has a correction of its own, it stays, as in package 6.
- Words written by sliding a finger over the keys.

**Anti-goals.**

- The bar's continuations get worse for correctly typed words. A fix may take a slot from a continuation only on evidence from the taps.
- The engine learns a keyboard layout or anything about Android. It still gets numbers from whoever knows the keys.
- Typing gets noticeably slower on long words.

**Constraints, found in the code.**

- The keyboard already stores where each letter of the word being typed was touched (`WordComposer.getInputPointers()`, one x and y per letter, in the same pixels as the keys' positions, after HeliBoard's touch correction). `Suggest.kt` has the word composer in hand where it asks the engine. Only HeliBoard's own correction reads these points today.
- Some letters have no touch point: a letter from a long-press popup, a hardware keyboard, and a letter with no key of its own on the keyboard showing (the capital first letter of a tapped form while the small letters show).
- The letters of a tapped form, and of a word reopened by moving the cursor into it, get the centres of their keys (`InputLogic.java`, both calls of `setComposingWord` with `getCoordinatesForCurrentKeyboard`). By the points alone they look like taps in the middle of every key; `WordComposer.isResumed` and `isKeptOpenAfterTap` tell them apart from typed letters.
- The terminal has no real taps. The measurement has to simulate a finger.

**Approaches considered (2026-12-01).**

| | A. As planned for package 7 | B. Taps as evidence, several wrong letters (chosen) | C. Learning first, without taps | D. B and learning together |
|---|---|---|---|---|
| How | One wrong letter; the place of the tap picks between fixes | Every letter is scored by where its tap landed; the fix is the known word that explains all taps best, with up to two wrong letters | Count which letter the owner types for which, from fixes kept or undone | Both at once |
| Gain | Smallest | Covers the owner's real mistakes; taps make two-letter fixes safe | "More sure over time" soonest | Everything |
| Cost | Two wrong letters and learning stay open | The same picture of a key for everyone, until the next package | Cannot tell a meant `o` from a slipped one in the same word; two-letter fixes stay risky | Largest; nothing reaches the phone until all of it is done |

The owner chose B, and learning as the next package (8). Restoring Turkish letters moves to package 9. Learning in package 8 builds on B's numbers per key (builder's reading of "C becomes the next package": by then the taps are there, so learning uses both the taps and the count of which letter stands for which).

**How it works (builder's calls, to be set by the measurement and checked on the phone).**

- **A picture of each key.** A finger aiming at a key scatters around the middle of the key. The picture is: the middle of each letter key and how wide the scatter is, across and down, in the keyboard's own units (the gap between keys of a row, the gap between rows; as `KeyboardLetters` measures today). From it comes, for a tap at a spot, how likely each nearby key was the one meant, relative to the key that was hit: about equal at the border between two keys, a small fraction of a percent for a tap in the middle of the hit key. The picture lives in the engine module as plain arithmetic with no Android in it, so the terminal and the keyboard share it. Package 8 will replace the middle and the scatter per key with learned ones.
- **What the engine gets.** For each typed letter, the letters it may have been meant as, each with that number. `PersonalEngine` keeps knowing no layout. A letter with no touch point gets its neighbours with one fixed number (builder sets it; the terminal demo, which has no taps, uses the same). The letter table of package 6 (`LetterSwaps`) may be kept beside this or folded into it; package 9 needs a table with no taps at all.
- **Scoring a fix.** A candidate is the typed word with one or two letters replaced. Its score is how often the word is written, times the numbers of the replaced letters. So a common word needs less support from the taps than a rare one, and two replaced letters need both taps to speak for it.
- **When the space writes it.** The best complete word, if its score is clearly ahead of the next candidate's (a margin, as in package 6) and above a floor. The floor stands for "a word the pack lacks, typed right": it is what makes a tap in the middle of a key count as meant. `tanıştırırdık` typed with clean taps stays; `yaoacak` is still fixed to the very common `yapacak` even with a tap in the middle of `o`. Margin and floor are set by the measurement.
- **The user's own words and forms of learned stems are not held to the floor.** Their weight is the number of uses (2 or more) or 1, against tens of thousands for a common pack word, so no floor on pack counts could let them through, and `fihma` → `Figma` works today. They keep the rule of package 6: the fix must be clearly ahead of the next candidate, with the tap numbers counted in on both sides. The terminal measurement runs with an empty personal table and cannot show this; unit tests with a personal table cover it, and the phone is the check.
- **Letters of a tapped form are never replaced.** The form is one the engine knows, so only the letters typed after it can be wrong (`gidiyor` tapped, `ız` typed). The word composer remembers how many letters came from the tap; this is a small marked addition to a HeliBoard file. A reopened word is not fixed at the space at all, as in package 6.
- **Typed letters that begin a known word but are not one.** Here the user may simply not be done (`ded` on the way to `dedim`, one key from the common `der`). The bar keeps its continuations; a fix takes the centre slot, and the space writes it, only when the taps support it much more strongly than the floor asks for other words. The measurement sets how strongly, and counts both sides: such typos fixed, and correct words in the middle of typing whose centre slot is taken by a fix. If the cost side is not small, this part stays switched off and the notes say so.
  - On the phone one condition of package 6 stands in the way: the space refuses the engine's fix whenever a HeliBoard suggestion continues the typed letters, and for letters that begin a Turkish word HeliBoard's Turkish dictionary usually has one. The keyboard half therefore first checks on the emulator what version 0.5.0 does with such typos (`feldi`, `bie`), since HeliBoard's own correction may fix the common ones already. Only if a share worth having is left: a continuation from HeliBoard's dictionaries of the pack's language no longer blocks a fix that passed this stricter test, because the engine already knew the letters begin a Turkish word and decided on the taps. A continuation in another language keeps blocking (`grea` on the way to `great`), and HeliBoard's own correction keeps winning.
- **How many wrong letters, and from what length.** One wrong letter from three typed letters, as now. Two wrong letters from a longer word; the measurement sets the length. Three wrong letters are measured for long words and taken only if wrong fixes stay as low as with two.
- **The search** tries replacements letter by letter and drops a start as soon as nothing known begins with it, so that two wrong letters do not cost the square of one. It must also find the user's own words and forms of learned stems, as package 6 does.
- **Everything else stays as package 6 settled it:** when the engine looks for a fix at all (Turkish sentence, not a word of another enabled language, not a word of HeliBoard's Turkish dictionaries), what the bar shows for a corrected word, the conditions in `Suggest.kt` under which the space may write the fix, undo with one backspace, the two-use rule, removal from the bar.

**Set in the engine half** (measurement and reasons in `docs/wp7-notes.md`):

- The picture: every key scatters 0.25 of a key width around its drawn centre, round on the glass. A letter without a touch point counts 0.05 for each key around it.
- Two wrong letters from 4 typed letters, three from 8.
- The margin stays 3. The floor is 0.5, in the units "times written in the text collection, times what the taps say". With it a tap in the middle of the wrong key still fixes a word written about 1,500 times or more when the meant key is beside it (`yapacak`; about 6,600 times in the middle row, whose keys are a little wider apart); a rarer word typed that way is left. A tap in the middle of a key in the wrong row never fixes anything: the word is only offered in the bar, where package 6 wrote it. So "a tap in the middle of a key counts as meant" holds for rare words and for the wrong row: a higher floor cost more fixes than it protected words.
- One of the user's own words, or a form of a learned stem, with one changed letter is fixed as in package 6. With two or three changed letters the taps must speak for the change (0.001 for the changed letters together; a guard added after the review, not measured), or every new word near one of the user's words would be rewritten into it.
- Typed letters that begin a known word but are not one: the tap must speak at least 0.3 for the other key. In the measurement a fix was named at 0.4% of the starts of correctly typed words. Whether the phone lets these fixes through is still open (see the keyboard half).
- Measured with a simulated finger of middle scatter, of the words with a wrong letter: 88.5% fixed right and 0.3% fixed wrong, against 78.0% and 1.1% for the rule of package 6; correct words the pack lacks changed: 1.1% against 9.0%.

**Known trade-off.** If a user's taps for one key regularly land well inside the neighbouring key (the owner's `p` on `o`), the same-for-everyone picture reads them as meant. Such a typo is then fixed only if the word is common enough to clear the floor, which is less often than in package 6, where the place of the tap did not count. The measurement reports this case separately (a finger that is off to one side). Package 8 is the remedy. Measured with the floor at 0.5, the loss is small: a finger whose `p` is aimed 0.4 key widths towards `o` gets 94.0% of those typos fixed, against 94.5% with the rule of package 6.

**Measurement (terminal, before the keyboard half).** A new `suffix-engine/taps.sh` measures with a simulated finger (`typos.sh` keeps the package 6 report): for every letter of a test word a tap is drawn around the middle of its key, and the key under the tap is the letter typed. Typos then come out as they would from a finger: mostly near borders, sometimes two in a word. The same for every run. Reported, each as a share of occurrences and next to the package 6 rule on the same taps:

- how many words come out with no, one, two, and more wrong letters;
- at the space: fixed right, fixed wrong, left as typed, for one and for two wrong letters;
- the risk: correct words the pack lacks (the same list as in package 6), typed with taps that all hit their keys, changed at the space;
- typed letters that begin a known word: typos fixed, and correct words in the middle of typing with a slot taken;
- the owner's case: a finger that is off to one side for one key;
- time per answer.

The scatter of a real finger is an assumption. The measurement runs at three widths (narrow, middle, wide; the builder picks them by the share of letters they send to a wrong key, about 1, 5 and 10 in 100) and the notes give all three. The numbers show direction, not the owner's real gain. A real figure needs the owner's own taps, which package 8 brings.

**Keyboard half.** `Suggest.kt` hands the touch points of the word being typed to the engine along with the letters; `KeyboardLetters` gives the picture of the keys on screen. Tests cover a letter without a touch point, a tapped form followed by typed letters, a letter deleted and typed again, and a capital. The emulator taps at exact pixels, so the check there is real: the same wrong letter typed near the border and in the middle of the key must give different results at the space.

**Built in two halves with a stop between**, as package 6 was: the engine with the terminal measurement, then the keyboard. Version 0.6.0.

**Set in the keyboard half** (emulator check and reasons in `docs/wp7-notes.md`):

- The middle of a key is its drawn centre. HeliBoard adds no shift to touch points.
- A touch point more than 0.75 of a key gap across, or of a row gap down, from its own letter's key counts as no touch point, and so does every letter of a reopened word.
- For a typo that still begins a word the bar shows the typed word, the fix and one continuation, and only when the space will write the fix.
- Version 0.5.0 left 5 of 10 such typos as typed on the emulator, so a continuation from HeliBoard's dictionaries of the pack's language no longer holds such a fix back.
- The sentence's language (owner's idea, 2026-12-01): once a word before, in the same sentence, is a word of the pack's language and of no other enabled language, a whole word of another language (`vet`) and a continuation in another language (`version`) no longer hold back the fix for a typo that begins a word of the pack. Nothing changes at the start of a sentence or for a word written twice.
- For letters that begin a word of the pack, a reading as an untaught word of another language with a suffix chain (`feldi` as Swedish `fel` with `-di`) no longer stops the fix. This is a change to the engine made in the keyboard half: with English and Swedish added it had left almost no such typo to fix.

**Left to the builder.** The shape of the picture (one scatter for all keys or per row; the exact curve). The numbers: scatter widths for the measurement, the default width in the keyboard, margin, floor, the number for a letter without a touch point, the length from which two wrong letters are tried. Whether the middle of a key is its drawn centre or shifted as HeliBoard's own touch correction assumes. How the touch points travel from `Suggest.kt` to the engine. The search's time limit. Whether `LetterSwaps` stays.

### 7.12 Recording mode (owner's decision, 2026-12-01)

**Intent.** Seven packages added many behaviours, and most of the builder's calls in them were never checked against real use: the questions were asked, and the owner could not answer them from memory. The measurements so far use a simulated finger whose scatter is an assumption (7.11). The owner wants a mode that, while switched on, writes down exactly how the keyboard is used, so that real typing answers those questions and package 8 (learning the owner's tapping habits) is designed on real taps. The owner switches it on quickly from the keyboard, only in conversations where nothing matters, and brings the file to the PC by sharing it from the phone.

**Goals.**

1. While recording is on, the whole history is kept, in order: every key with its time and where the finger landed, every backspace, every cursor move, what the bar showed, which slot was tapped, what the space wrote and whether it was taken back. From the file alone one can follow a misspelling to its repair, including a wrong word accepted by mistake and fixed some words later.
2. The record includes the typed text. The owner: "that's the whole point".
3. Switching on and off takes one or two taps on the keyboard, and it is always visible on the keyboard that recording is on.
4. Recording ends by itself, so that a forgotten switch does not record a conversation that matters.
5. The file holds enough to read the taps again on the PC with other rules: the positions of the keys, and with each answer of the engine what the keyboard had told it about the typed word. This is an approximate second run, not an exact one: the engine also asks HeliBoard's dictionaries about other strings while it searches, and those answers are not recorded. Where a second run would need one, it counts the case as undecidable and reports how many there were.
6. The file reaches the PC as one text file that the owner shares from the phone (for example as an email attachment to themselves). The keyboard sends nothing by itself and fills in no address.

**Non-goals.**

- Statistics or charts on the phone. The analysis happens on the PC.
- The analysis itself, and running the engine again with other rules: that is the design work of package 8. This package ends with a reader that proves a file can be read.
- Recording words written by sliding a finger over the keys. A slide is noted as one event with the word it gave.
- Knowing which conversation the owner is in. The keyboard knows the app, not the chat.

**Anti-goals.**

- Anything is recorded while the mark is not on screen, or in a field for a password.
- A recording leaves the phone in any way other than the owner pressing Share: not through the network (the app has no permission for it), not through Android's backup, not through HeliBoard's settings backup.
- Typing gets slower, with recording on or off.
- A real recording ends up in the repository.
- The normal APK, the one everybody else installs, carries the recorder.

**This changes 7.11 on purpose.** Package 7 said "nothing about taps is stored". That stays true for the keyboard in normal use. Taps are stored only while recording is on, only in the recording file.

**Constraints, found in the code.**

- The app asks for no network permission (checked in the built 0.6.0 release APK), so it cannot send a file anywhere.
- HeliBoard already carries machinery of this kind for its swipe-typing study (`helium314.keyboard.latin.utils.GestureDataGathering.kt`, `GestureDataGatheringSettings.kt`, `settings/screens/gesturedata/`): a toolbar key (`ToolbarKey.BACKGROUND_GATHERING`, `KeyCode.BACKGROUND_GATHERING`) handled in `KeyboardActionListenerImpl.onCodeInput`, a check per field for where it may run (`isBackgroundGatheringUsed`: not in incognito, password, no-learning, email-address or non-text fields), one-line calls from `InputLogic.java` and `Suggest.kt`, and sharing a file through a `FileProvider` (`gesturedata/Share.kt`, manifest entry `GestureFileProvider`). It only runs when the swipe library is loaded, which this app does not ship, so it is asleep here. Upstream marks it for removal (its end date in the code is 1 January 2027).
- A toolbar key shows its on/off state through `setToolbarButtonActivatedState` in `ToolbarUtils.kt`. Which keys are in the toolbar is a setting (`PREF_TOOLBAR_KEYS`); `upgradeToolbarPrefs` adds a new key to existing settings as "not shown". With the default toolbar mode the keys sit behind the arrow at the left of the bar; a key can be pinned beside the bar in the settings.
- The arrow at the left of the bar is already replaced by an icon while incognito mode is on (`SuggestionStripView.updateKeys`), and is then shown also where the toolbar is not expandable.
- The bar is not always on screen: there is none with the toolbar mode "hidden" and while the phone is locked (`LatinIME.java`, `SettingsValues.java`), the emoji and clipboard views cover it while their keys still write text, a hardware keyboard hides the whole keyboard, and the bar can be swiped away (`KeyboardSwitcher.kt`, `SuggestionStripView.kt`).
- `app/build.gradle.kts` names each APK `Eklemeli_<version>-<build type>.apk`, and Android compiles the folder `app/src/<build type>/` only into that build type. The release workflow (`.github/workflows/release-apk.yml`) builds, checks and attaches the `release` APK only. Unit tests run against the `debug` build type.
- The debug settings page (`settings/screens/DebugScreen.kt`) is hidden in a release build until the version line on the About page has been tapped five times.
- The manifest has `android:allowBackup="true"`, so Android's own backup may copy the app's files. Files under `Context.getNoBackupFilesDir()` are never copied. HeliBoard's settings backup copies only files that match its own list of patterns (`BackupRestorePreference.kt`).
- Where each letter of the word being typed was touched is in `WordComposer.getInputPointers()`; `KeyboardLetters.pictureOf` already reads the letter keys of the keyboard on screen. Each key press reaches `KeyboardActionListenerImpl.onCodeInput(primaryCode, x, y, isKeyRepeat)`.
- The events to record already pass through a few places: `InputLogic.onCodeInput`, `handleBackspaceEvent`, `onPickSuggestionManually` and `onPickSuffixContinuation`, `commitCurrentAutoCorrection`, `commitChosenWord`, `revertCommit`, `onUpdateSelection`; the bar in `LatinIME.showSuggestionStrip` / `setSuggestedWords`; the engine's answer in `Suggest.kt`; a field opening in `LatinIME.onStartInputViewInternal`; learning in `SuffixChain.learn`, `unlearn`, `forget`, `spaceWasWrong`.

**Approaches considered (2026-12-01).**

| | A. A second APK from the same code (chosen) | B. One APK, the mode hidden in the debug settings | C. Built only on the PC, never published |
|---|---|---|---|
| How | The recording code is compiled only into `Eklemeli_<version>-recording.apk`, attached to each release next to the normal one | The recording code is in the one published APK; it does nothing until the mode is enabled on the hidden debug page | A private build moved to the phone by hand |
| Gain | The normal APK contains no recording code | Least work; one file to install; nothing new in the release workflow | Nothing about it is public |
| Cost | Two APKs per release; a second build to test | The public app carries code that can record typed text, behind a hidden switch | Breaks the rule that the phone installs from the releases page; a hand-made step for every version |

The owner first chose B, as the least work, and changed to A on 2026-12-04: one APK with the recording feature and one without "sounds fairer".

Decided before that, as one way with no real alternative: the recorder is the keyboard's own code beside HeliBoard's study, called from the same kinds of places, not built on top of the study's classes, because upstream is about to delete those.

**The owner's decisions.**

- Two APKs: one with the recording mode, one without.
- The record includes the typed text, and the whole tap history.
- The switch is on the keyboard.
- Recording stops by itself when the owner leaves the app or after 15 minutes, whichever comes first.
- The file comes to the PC as a text file the owner shares from the phone, "without sending it to anyone".
- HeliBoard's swipe-typing study is switched off in this app completely, so that the only recording in the app is this one.
- The picture below of how it looks and behaves ("everything looks great").

**What the owner sees.**

- **Two files on the releases page.** `Eklemeli_<version>-release.apk` is the keyboard for everyone and has no recording mode. `Eklemeli_<version>-recording.apk` is the same keyboard with it. Both are the same app with the same signature, so either installs over the other and keeps the settings and the learned words, as long as the version is not older than the one installed. The About page of the recording APK shows the version with `-recording`. Everything below is about the recording APK.
- **Enabling the mode, once.** About → tap the version five times → Debug settings → "Recording mode". This puts a Record key into the toolbar and shows three more lines on the debug page: the size of the recording, Share, Delete. Switching "Recording mode" off again takes the key out of the toolbar and stops a running recording; it does not delete the file.
- **The switch.** The Record key in the toolbar: the arrow at the left of the bar, then the key. Pinned beside the bar in the toolbar settings, it is one tap. The key shows as activated while recording is on.
- **The mark.** While recording is on in the field being typed in, the arrow at the left of the bar is a red dot, also where the toolbar is not expandable:
  ```
  off:  [>]  yapacak | yapacaklar | yapacağım
  on:   [●]  yapacak | yapacaklar | yapacağım
  ```
- **Stopping.** Recording stops when the owner taps the key again, when a field of another app opens, 15 minutes after it was switched on, when the file reaches its size limit, and when the keyboard is restarted by the system. When it stops by itself, a short message on screen says so and why. It never starts by itself.
- **Pausing.** In a password field, a field that asks for no learning (a private browser tab), with HeliBoard's incognito mode on, in an email-address field and in a field that is not for text (numbers, phone), nothing is recorded and the dot is not shown; the 15 minutes keep running. Back in an ordinary field of the same app, the dot and the recording return.
- **No bar, no recording.** Whenever the bar, and so the dot, is not on screen, recording pauses in the same way: in the emoji and clipboard views, with a hardware keyboard, while the bar is swiped away, on the lock screen. The file notes only that the view was opened and closed. With the toolbar mode "hidden" the mode cannot be used; the debug page says so instead of enabling it.
- **The file.** Share opens Android's share sheet with the recording as a text file named `eklemeli-recording-<date>.txt`, with no address, subject or text filled in. Delete asks once and then removes the file. Sharing does not delete.

**How it works (builder's calls).**

- **One recorder object in the keyboard's own package** (`io.github.kadirhas.eklemeli.recording`), called through one-line, marked calls from the HeliBoard files named under the constraints. Every call starts with one check of "is recording on in this field"; with recording off that check is all that runs.
- **Two APKs from one code base.** A new build type `recording` is the `release` build type (same app id, same signing key, same shrinking) with `-recording` added to the version's name. The recorder's code sits in a folder of its own that is compiled into `recording` and into the build types used for tests and the emulator. `release` gets a stand-in in its place: the same object with the same functions, all empty, and a constant that says the recorder is not there. Wherever the shared code would show something of the mode (the Record key, the lines on the debug page), it asks that constant. What the normal APK still holds: the empty stand-in and its one-line calls (the shrinker may remove them), and the key's icon and name as unused resources. It holds no code that records, no file provider, and the key can never appear.
- **The release workflow** builds both APKs, checks both signatures, and attaches both. Before it publishes, it checks that the normal APK does not contain the recorder (a string that only the recorder holds must be absent from it and present in the recording APK) and stops if it does.
- **Where the state lives.** Whether the mode is enabled is a setting. Whether recording is running, in which app it was switched on and when it ends are kept in memory only, so a restart of the keyboard always comes back with recording off. "Leaving the app" means: a field opens whose app (`EditorInfo.packageName`) is not the one in which recording was switched on. Hiding the keyboard and coming back to the same app keeps it on. The 15 minutes run from the switch-on and are checked at every event and by a timer, so the dot goes out on time even while nothing is typed.
- **Writing.** Events are put in a queue and written by a background thread; the file is brought up to date when a word ends and when a field closes. The typing thread never waits for the disk.
- **The file** is one text file under `getNoBackupFilesDir()`, private to the app: one line per event, each a small JSON object with a kind, the milliseconds since the session began, and its fields. Sessions follow each other in the same file. The limit is 10 MB (mail attachments are usually limited to 20–25 MB); at the limit recording stops with the message.
- **Sharing** copies the file to the app's cache folder under the dated name and hands it to the share sheet through a small file provider of the keyboard's own (a marked addition to the manifest). The personal table (7.8) is not part of the file: it holds words from everything the owner has typed, not only from the recorded conversations. What the PC needs from it is recorded word by word instead (see the bar and the engine's answer below).
- **HeliBoard's study** is switched off with one marked constant that the study's own checks read: it never records, its page, its reminder pop-ups and its toolbar key are not shown. Its code and its manifest entry stay, so that pulling in upstream's own removal stays simple.
- **Version** 0.7.0. The work-package number is "R" (it sits between 7 and 8, and the later packages keep their numbers); notes go to `docs/wpR-notes.md`.

**What is recorded.** One line per event; the names are the builder's to choose.

| Event | Holds |
|---|---|
| Session begins | date and time; the app version; the app being typed in; the enabled languages; the settings that change behaviour (auto-correction, the automatic-space share of 7.3, automatic space after punctuation, personalised suggestions, one-handed mode, upright or landscape) |
| Keyboard shown | every key of the keyboard on screen with what it writes and its rectangle in pixels; again whenever the keyboard changes (symbols, shift layer with other letters, rotation, one-handed mode) |
| Field opened | the kind of field; up to 100 characters before the cursor and 40 after it |
| Key | what the key wrote; the touch point the keyboard works with (the one `WordComposer` stores); whether it is a repeat of a held key or a letter from a long-press popup |
| Backspace | what was deleted (a letter, a selection, a word); whether it is a repeat |
| Bar | the whole list of suggestions in order (the first ones are the slots on screen), each with its kind (continuation, fix, HeliBoard suggestion, fill word, the typed word) and whether it comes from the owner's own words or a learned stem; which one the space would write, and whether that is HeliBoard's own correction; how long it took from the key to the bar |
| Engine's answer | the fix it named, if any, and whether it is a fix for a typo that begins a word; what the keyboard told the engine about the typed word: whether HeliBoard's dictionaries of the pack's language have it, whether it is a word of another enabled language, and both readings of the sentence's language (the one for the engine and the one for the bar); the conditions in `Suggest.kt` that decided whether the space may write the fix (HeliBoard's own correction, a suggestion that continues the typed letters) |
| Slot tapped | which slot, the word, its kind; whether the word stayed open; whether an automatic space was added |
| Word written | the letters typed, the word written into the field, and who decided it: as typed, the engine's fix, HeliBoard's correction, a tapped slot, the capital-letter rule of package 4 |
| Taken back | a fix or an automatic space undone with backspace, and what was put back |
| A space next to a mark (since 0.10.0, section 7.15) | that the keyboard wrote a space behind a mark, moved the space in front of the cursor behind it, took that space away, or wrote nothing for a typed space because its own was there |
| Cursor moved | when the owner moves the cursor or selects text: the old and new place, and the text around the new place (100 before, 40 after) |
| Text not from keys | a paste, a clipboard suggestion, a slide over the keys: the kind and the length; for a slide also the word. The pasted text itself is not recorded: it was not typed, and the clipboard may hold something that matters. Voice input belongs to another app: only the press of the voice key is noted |
| View opened or closed | the emoji or clipboard view, during which nothing is recorded |
| Table changed | a word or stem learned, taken back, or removed from the bar by a long press (7.8, 7.10) |
| Session ends | why: the key, another app, the 15 minutes, the size limit, the mode switched off. After a restart of the keyboard by the system this line is missing, and no message can be shown |

A typo that the owner leaves as it is cannot be seen from the events. Those are marked on the PC by reading the text.

**On the PC.** The engine's command-line tool gets a command that reads a recording and prints a summary per session: minutes, keys, words, fixes written and taken back, slots tapped, automatic spaces deleted, the slowest bar. It refuses a file with a line it does not understand and says which, and it accepts a session without an end line. This is the check that the file is complete and readable; the analysis is package 8's work. The repository holds only a made-up recording for the tests. A real recording is the owner's private text: it is analysed outside the project folder and never committed; `.gitignore` gets a pattern for the shared file's name as a second guard.

**README and release page.** The README is not changed (owner: no need, since the recording mode is a version of its own). The release page of every version ends with one sentence that says what the `-recording` file is: the same keyboard with a recording mode for the developer's own analysis of typing; everyone else takes the `-release` file. (Builder's call, so that nobody installs it by accident.)

**Tests and the emulator check.**

- Unit tests with a clock that the test moves: recording stops at 15 minutes, at another app, at the size limit, and after a restart; it pauses in each kind of field listed and whenever the bar is not on screen, and comes back; nothing is written while off or paused; a line of each kind reads back as written.
- Tests in the style of `InputLogicTest`: typing a word, a fix at the space, taking it back, a tapped form with an automatic space and its deletion, a held backspace, and a cursor move each leave the expected events in order.
- On the emulator (Turkish with English and Swedish, a field just opened): the key and the dot; the same wrong letter typed near the border and in the middle of the key gives two different recorded touch points; leaving the app stops it with the message; a password field pauses it; the file is read from the phone and passed through the PC reader; Share opens the share sheet with the file attached; Delete removes it; the time per key with recording on against off.
- The two built APKs: the recording APK installs over the published normal one and keeps settings and learned words; the normal APK installs back over it; the normal APK shows no Record key and no recording lines on the debug page, and passes the workflow's check.

**Left to the builder.** The names of events and fields. The icon of the key and the exact look of the dot. The wording of the on-screen messages. The size limit and the numbers of characters around the cursor. Whether the finger's first touch (place and time) can be recorded next to the stored touch point without cost, and whether the engine's best other candidates and their scores can be added to its answer without slowing it; both are wanted if cheap. How the timer is kept. Whether the file provider is new or shares an existing one. Test strategy beyond the list above.

**Set in the build** (work package R, 2026-12-04; see `docs/wpR-notes.md`):

- The recorder is compiled into the build types `recording`, `debug`, `debugNoMinify` and `runTests` from `app/src/recorder/`; `release` and `nouserlib` get the stand-in from `app/src/noRecorder/`. The text the workflow looks for is the start of the shared file's name, `eklemeli-recording-`.
- The Record key is put first into the toolbar. A key a build does not offer is left out where the toolbar keys are read and in the settings lists, since the stored settings name every key.
- The size limit is 10 MB, the text around the cursor 100 characters before and 40 after, the text read for a backspace 48 characters. The engine's first three candidates for a fix are recorded with their scores.
- The finger's first touch is not recorded: it needs a store per finger in HeliBoard's touch code, which is not cheap.
- "From the owner's own words or a learned stem" is recorded as: the engine knows the word and the pack alone does not. A pack word that is ranked higher by the owner's use is not marked.
- The time from the key to the bar is given for the first bar after a letter or a backspace only.
- The line for a field is written once the dot is on screen. A fix taken back is written right after its backspace line.
- Delete ends a running recording, and removes the copy made for sharing as well as the file.
- The file provider is the keyboard's own, named only in the manifest of the builds with the recorder, and can hand out the folder `cache/recording` only.
- The release page says what the `-recording` file is from 0.7.0 on; older pages are not changed.
- The lines that hold the text around the cursor show whatever is in the field, so text that was pasted, also through the app's own menu, can end up in the file although a paste itself leaves only its length. Owner's decision (2026-12-04): it stays as it is; nothing is pasted while recording. Changed by 7.23 (2026-12-23): text that was not typed is written as dots in these lines.
- Since 0.7.1 (owner's decision after the first real recording, 2026-12-04, which grew by about 9 KB per word): a bar line holds the first six words of the bar's list and the number of all of them; a keyboard is written with its keys once per session and named by its number when it comes back.
- Since 0.8.0 (package 8, so that a replay on the PC has less to guess): an `engine` line also has `offer` (the word offered for typed letters that are a word), `changes` (the kinds of change of the engine's first candidate), `continuedPack` and `continuedOther` (a suggestion of the pack's language, of another language, continues the typed letters; `continued` stays), and `asked` (the strings the engine asked "is this a word of another enabled language" about, with the answers). A string is in `asked` once per session, and again only if its answer changes. Only questions about the letters being typed, a word being learned and a form of the bar are kept; the question about the words before the cursor is not, because those may have been pasted.

### 7.13 The corrections the keyboard missed, and a bench that replays a recording (owner's decision, 2026-12-06)

**Intent.** The first real recording (2026-12-04 to 12-06, version 0.7.1: 26 sessions, 6,588 keys, 1,033 words ended by a separator, mostly two thumbs) shows where the keyboard still leaves the owner to backspace and retype. Package 8 was planned as "learn the owner's tapping habits" (7.11). The recording says that is not where the gain is: a picture of each key learned from the owner's own taps, tested on sessions it had not seen, got 26 to 32% of the known slips right and changed 2.2 to 2.7% of the taps that were right, which breaks about twice as many words as it fixes. What separates a slip from a meant letter is where the single tap landed (94% of slips lie on the half of the wrong key that faces the meant one), and 0.6.0 uses that already. So the package is re-aimed (owner, 2026-12-06): fix the kinds of mistake the keyboard missed, and judge every new rule by replaying the recording on the PC before it reaches the phone. The owner corrects practically every slip while typing ("I think I corrected every single tap"), so the recording itself says what was meant.

**What the recording shows** (numbers only; no word of a recording appears in this repository).

- The keyboard changed 174 words at the space, capitals aside: HeliBoard's own correction 161, the engine's fix 13. 12 were taken back, all HeliBoard's.
- Words that stayed wrong at the space and were then put right by hand or by a tap on the bar, with a kind that can be read off the letters:

  | Kind | Known cases | What the engine had said |
  |---|---|---|
  | One to three wrong neighbouring keys | 19 | No fix in 18. Of the 16 fixed by hand, the meant word is in the pack's word list in 14, and 8 are a listed word as typed (`geldin` meant as `geldim`), which 7.11 left out on purpose. What the engine made of the typed letters in those 16: a known word or the start of one 7, nothing known and no fix found 4, a word of another language with a suffix 3, a search that did not reach the meant word 1, the meant word named but not written 1. |
  | A digit of the number row for a letter below it | 12 | No fix in any: the engine does not read a word with a digit, and both correctors refuse to change one. The meant word is a pack word in all 12, and HeliBoard had it on the bar in all 8 that reached the space. |
  | A letter missing or too many | 8 | No fix. 4 also have a wrong neighbouring key. Of the 4 plain ones, 3 are a listed word as typed. |
  | A Turkish letter mix-up (`ı`/`i`, `o`/`ö`, `u`/`ü`, `c`/`ç`, `s`/`ş`, `g`/`ğ`) | 4 | No fix. All 4 are a listed word as typed. |

- More slips never reached the space because the owner went back first: 61 runs of backspace for a wrong neighbouring letter and about 28 for a missing or extra letter. What the space would have written there is in the file too (the bar line before the backspace).
- Digits: a digit stood between letters 22 times, and every one of those taps landed in the lowest fifth of the digit key or below its edge (middle value 1.15 key heights from the key's top). Of 34 digits typed in numbers, 11% landed that low (middle value 0.61). Digits came before letters 7 times and after them 3 times.
- The taps themselves: scatter 0.29 key widths (the simulation of 7.11 assumed 0.25), a drift of 0.04 key widths to the right and 0.03 row heights up, 29% of taps in the outer fifth of their key.

These are small numbers from one person's thousand words. They show direction; the bench (below) is what turns them into a decision per kind.

**Goals.**

1. **A bench.** A command of the engine's terminal tool replays a recording through the engine's real code, with the recorded taps and the recorded keys, under any set of rules, and reports: misses fixed right, fixed wrong, left; right words broken; cases it cannot decide. Before any new rule is judged, it must reproduce under today's rules what the phone's engine answered.
2. **A digit hit for a letter** is offered on the bar with its continuations while typing and fixed at the space (`yapı5or` → `yapıyor`: on the Turkish layout `5` lies over `y`). A digit that was meant stays (`a4`, `mp3`, a number).
3. **A wrong neighbouring key where the engine is silent today.** The typed letters are a word themselves (`geldin` for `geldim`), or one of today's conditions held the fix back although the taps spoke for it. The bench names the condition for every known miss before a rule is changed.
4. **A letter missing or one too many** (`geliyrum`, `geliyoorum`), alone or together with one wrong neighbouring key.
5. **A Turkish letter mix-up** (`yapti` for `yaptı`). Where the typed letters are a word themselves (`açı` and `acı` are both words), the other word is offered on the bar and never written at the space.
6. **Each kind is a switch of its own with numbers of its own.** A kind ships switched on only if the bench shows that it fixes clearly more than it breaks. A kind that does not stays in the engine switched off, and the notes say why.
7. The picture of a key is set from real taps instead of the assumption of 7.11: one scatter and one shift for all keys, from the recording.

**Non-goals.**

- Learning from the owner's taps, per key or per person. Measured above; dropped. Nothing about taps is stored outside a recording, as in 7.11 and 7.12.
- HeliBoard's own corrections: which ones it makes, and the 12 it made that were taken back. No pattern was found that the engine could veto on (3 of 26 changed listed words were taken back, against 9 of 148 others). The bench counts them; nothing changes. Where HeliBoard has a correction of its own, it still wins, as in 7.10.
- Running HeliBoard's corrector on the PC. It is a native library with binary dictionaries.
- A digit hit for the first letter of a word. HeliBoard writes a digit that begins a word straight into the field and starts the word with the next letter (`InputLogic`, where a word is begun only by a letter), so the engine never sees it, and `2de` reaches it as `de`. Changing how a word begins is not worth it for 7 cases in the recording, some of which will have been meant. The bench counts them.
- A word reopened by moving the cursor into it, words written by sliding, a missed space bar, two letters in the wrong order.
- A sentence model. The engine still knows how common a word is, not which word follows which.

**Anti-goals.**

- A word, sentence or fragment from a real recording in the repository: in tests, notes, the changelog, commit messages, this document, or a report file inside the project folder. The owner: the chats are not important, but they must never be public or indexed. Everything public carries counts and made-up examples.
- A rule tuned until it fits this one recording and then called proven. Numbers are set on part of the sessions and reported on the rest, and the measurement with a simulated finger (7.11) must not get worse.
- Correctly typed words changed more often than in 0.7.1 without the bench having shown the price.
- Typing gets noticeably slower on long words.
- The engine learns a keyboard layout or anything about Android.

**Constraints, found in the code.**

- The engine corrects only when the typed letters begin nothing it knows, the bar's language is the pack's, and at least three letters are typed (`PersonalEngine.suggest`). Letters that begin a known word but are not one get a fix only when one tap speaks for it (`withStartFixes`). Letters that are a word as typed are never looked at (`isKnownAsTyped`). When HeliBoard's dictionaries of the pack's language have the typed word, the keyboard does not even hand the taps over (`SuffixChain.answer` passes no `Meant`).
- A word with a digit: `SuffixEngine.normalize` gives up on anything that is not a letter, so the engine answers nothing. The picture of the keys holds letter keys only (`KeyboardLetters.measure`). In `Suggest.kt` both the engine's fix and HeliBoard's own correction are refused when `wordComposer.hasDigits()`. A digit typed after a letter stays part of the word being typed until the space; a digit cannot begin a word, and a word reopened later starts after the digit, because HeliBoard does not count a digit as a letter of a word (`SpacingAndPunctuations.isWordCodePoint`). The number row has 10 keys over a top letter row of 12, so a digit lies over two letters (`8` over `o` and `p`, `5` almost wholly over `y`).
- A fix has as many letters as were typed: the search (`PersonalEngine.corrected`) replaces letters in place, and `Meant.at(index, typed)` gives the evidence by the place of the typed letter.
- What the engine is told by the keyboard, besides letters and taps: whether the bar's language is the pack's, whether the words before show a sentence of the pack's language, whether HeliBoard's dictionaries of the pack's language have the typed word, and a question it may ask about any string, "is this a word of another enabled language". A recording holds the first three and the answer to the fourth for the typed letters only, on every `engine` line. Because letters are typed one at a time, the earlier `engine` lines of a word often answer the question for its starts, but not always: the bar is refreshed at most every 100 ms, so letters typed faster leave no line for the start between them, and a tapped form leaves none for its starts.
- What decides whether the space writes the engine's fix sits in `Suggest.kt`: HeliBoard has no correction of its own, no suggestion continues the typed letters (with the exceptions of 7.11), and HeliBoard's own conditions for a correction. The recording holds the outcome per `engine` line (`mayWrite`) and two of the facts behind it: `stockCorrection`, which is taken before the keyboard decides to keep one of the user's own words, so the `bar` line's `willWrite` and `stock` are what say that HeliBoard's correction would be written; and `continued`, which says that some suggestion continues the letters but not in which language. The other conditions (auto-correction on, the word not reopened, no digit, not mostly capitals, no quote mark at the end) can be read from the session line and the typed letters, except a reopened word, which shows as a cursor move before it.
- The arithmetic that turns key rectangles and touch points into what the engine gets lives in the app (`KeyboardLetters.measure`, `KeyboardPicture.taps`, the 0.75 reach); the terminal tool has its own fixed Turkish Q layout (`TurkishQ`). A recording carries every key's rectangle in pixels and every key press's touch point.
- The personal table is not in a recording (7.12, on purpose). A recording holds what was learned or removed while it ran (`table` lines) and, for the first words of each bar, whether the engine knew them beyond the pack (`own`).
- A real recording lives outside the project folder, in a folder that is neither in git nor in the backup of the project. The analysis so far printed counts and single letters only.

**Approaches considered (2026-12-06).**

*How much goes in.*

| | A | B (chosen) | C |
|---|---|---|---|
| What | The bench, digits, wrong neighbouring keys including typos that are words | A, and a letter missing or too many, and Turkish letter mix-ups | The bench and digits only |
| Gain | The two largest kinds | Every kind the recording shows | A sure, small win soon |
| Cost | Two kinds stay open | A new kind of search in the engine for about 12 more known cases per 1,000 words; the larger package | Most misses stay |

The owner chose B: with each kind a switch that the bench judges, the worst case is to learn with numbers that a kind does not pay.

*How rules are judged.*

| | 1. Replay in the terminal tool (chosen) | 2. Scripts that imitate the rules | 3. Replay on the emulator |
|---|---|---|---|
| How | The recording is read by the engine's own tool; the engine's real code answers for the recorded letters and taps; HeliBoard's part is taken from the file | Scripts outside the repository count what a rule would do | The recorded taps are played into the real keyboard on the emulator |
| Gain | The numbers are the engine's own; seconds per run; any rule can be tried | Quickest to write | HeliBoard's corrector takes part |
| Cost | HeliBoard's part is fixed to what the file says | Not the code that ships, so the numbers do not carry over | Hours per run for 6,588 keys; depends on timing and on the table of learned words |

The owner left this to the builder; 1 is the builder's call. The emulator is used at the end for a handful of made-up words per kind, as in the packages before.

**The owner's decisions (2026-12-06).**

- Package 8 is the corrections the keyboard missed and a bench that replays the recording; learning tapping habits is dropped.
- Scope B, each kind judged separately.
- Whether a fix for a typo that is a word is written at the space or only offered on the bar is decided by the owner at the stop between the two halves, on the bench's numbers.
- Nothing of the recorded text becomes public.
- Version 0.8.0. (The owner first leaned to 0.7.x, since 0.7.0 brought nothing for other users, and left it to the builder: so far the middle number rises when the keyboard gains a behaviour.)

**The owner's decisions at the stop between the two halves (2026-12-07),** on the bench's numbers (`docs/wp8-notes.md`):

- Into the keyboard goes a digit hit for the letter under it, and nothing else.
- A letter too many stays off.
- A fix for a typo that is a word is offered on the bar and not written at the space.
- "A reading by spelling alone yields" stays off until there is more recording.

**As built (0.8.0, 2026-12-07).** The measurements are in `docs/wp8-notes.md`.

- *On:* a digit of the number row for the letter under it (7 known misses fixed on the recording for 2 words with a digit changed; nothing changes in simulated typing). The space writes it when the fix leaves no digit in the word. A digit read as a letter always needs the support of the tap, also for an own word or a form of a learned stem, and a word with a digit that HeliBoard's dictionaries have is left.
- *On, offered only:* a word typed with one letter near the border of a neighbouring key, where the word that gives is written at least ten times as often. It takes the third place of the bar's list (the third slot, unless HeliBoard puts the typed word on the bar too) and is never written by the space. The recording had two such cases, one for and one against, so it is shown and not written.
- *Off:* a letter too many (passes the recording on rebuilt words only, fails simulated typing); a letter missing (fixes nothing, slow); a letter for its Turkish partner (no case to measure); no floor (fails simulated typing); a reading by spelling alone yields (one fix short of the line; the owner's call); a bar in another language, two letters, the recording's own picture of the keys (fix nothing).
- *Not built from the list of the keyboard half below:* a fix with another number of letters in the app's tests, and "a fix for a word taken back once is not made again" in the app (`leaveAlone` is in the engine): with those kinds off and nothing written for a word, there is nothing to take back.
- The rule the keyboard uses is `FixRule.KEYBOARD`; the bench answers a session of a recording under the rule of the version that wrote it.

**The bench (builder's calls).**

- **The command.** `suffix-engine/replay.sh <recording> [<recording> ...]`, in the terminal tool beside `recording`. It takes the pack the app ships.
- **Shared code, not a copy.** The arithmetic that makes the engine's evidence out of key rectangles and touch points moves from the app into the engine module, without Android in it; the app keeps thin wrappers. The conditions under which the space writes the engine's fix become one plain function in the engine module that `Suggest.kt` calls with its facts and the bench calls with the recorded ones. Both moves change no behaviour; the existing tests must pass unchanged.
- **Cases.** Two sorts, reported apart.
  - *Whole words:* a `word` line, and a tap on a bar slot where the typed letters are the tapped word with one of the mistakes above in it. Each has the typed letters, their touch points, the keyboard on screen, and the facts of its last `engine` and `bar` lines. These are scored on what the space writes.
  - *Rebuilt words:* a run of backspace inside a word, where the owner saw the slip before the end. The word is rebuilt as it would have reached the space had the owner typed on: the letters and taps up to the backspace, then the letters and taps that followed the corrected spot in the finished word. The phone never had this word, so HeliBoard's part is unknown; these are scored on the engine alone (it names the meant word as a clear fix, another word, or nothing) and are counted as support, not as proof.
  - A tap on a bar slot that continues correctly typed letters is a case of a third sort, for the cost side only: the rule must not put a fix on the bar there. Such a tap counts as "bar disturbed" if it does.
- **What was meant.** Read from what the owner did next, by rules written down in the notes and tested on the made-up recording:
  - kept as the keyboard wrote it: that word was meant;
  - a fix taken back: the typed letters were meant;
  - changed by hand or by a tap on the bar right after: the word that stood there in the end, if the change is one of the kinds above; otherwise the case is "reworded or unclear" and counts on neither side;
  - a backspace run inside a word: the word that was finished after it, if the run changed one spot in one of the kinds above.
- **What the space would write under a rule.** If the `bar` line says HeliBoard's own correction would be written (`willWrite` with `stock`), that word; nothing in this package changes that. Otherwise the engine's fix under the rule, if the shared function lets it through with the recorded facts; otherwise the typed letters.
- **The questions the file cannot answer.** "Is this a word of another language" comes from every `engine` line of the same recording (typed letters and their answer); a string that never was typed letters has no answer. The table of learned words starts empty and follows the `table` lines. A new fix of situation 2 below, on a line with `continued` and without a sentence of the pack's language, would need the language of the continuing suggestion, which the file lacks. A case whose answer rests on one of these gaps is counted as undecidable, per kind and per gap, and left out of both sides. The builder may add word lists for the other languages to shrink this share, but a gap is never filled with a guess that is then counted as a result.
- **Proof first.** Under today's rule (`FixRule.TAPS`, today's conditions) the bench's fix and its `mayWrite` must equal the recorded ones on the `engine` lines it can decide. Two shares are reported: over all such lines, and over the lines where the file or the bench names a fix, which is the one that counts (most lines have no fix on either side and agree for free). Every disagreement is put down to a named cause. If more than 2 in 100 of the lines with a fix disagree without one, the bench is repaired before any rule is judged.
- **The report**, per rule next to today's, per kind and in all: known misses fixed right, fixed wrong, left; words that were right and would be changed; undecidable; the time per answer. For every known miss under today's rule: the condition that held the fix back (language of the bar, fewer than three letters, a reading as a word of another language, the floor, the margin, more wrong letters than the length allows, a meant key out of reach, the word was known as typed, HeliBoard's dictionary had it, a suggestion continued it). A list of single cases shows them without their letters: the length, where the change sits, its kind, the tap's offset, how common the two words are.
- **Not fitted to one recording.** The numbers of a rule are set on about half of the sessions and reported on the other half, and the other way round. `taps.sh` (the simulated finger of 7.11) is run with the final rules; its "fixed wrong" and "correct words the pack lacks changed" are reported next to those of 0.7.1.
- **Who runs it.** The builder, on this PC, on the owner's recording. The file's path is given on the command line and is written nowhere in the repository.
- **Privacy.** The command prints counts, categories and single letters. It writes no file. The tests use the made-up recording, which gets made-up cases of every kind.

**The kinds of mistake (builder's calls, to be set by the bench).**

One search, as in 7.11, with more kinds of change. Each change brings a number for how well the evidence speaks for it, the score of a candidate stays "how often the word is written, times those numbers", and each kind has a switch.

| Change | Evidence |
|---|---|
| A neighbouring key (7.11) | Where the tap landed, from the picture of the keys |
| A digit to a letter key below it | The same: the number-row keys join the picture as keys that can be typed but are never what was meant. A digit touched at its lower edge speaks for the letters under that spot; a digit touched in the middle speaks for itself |
| A Turkish letter to its partner | One fixed number: the tap says nothing, the other key was hit on purpose |
| A typed letter dropped | A fixed number, higher when the letter repeats the one beside it or is a neighbouring key of it |
| A letter added | A fixed number, the lowest: nothing was typed that could speak for it |

Three situations decide how much evidence a fix needs:

1. **The typed letters begin nothing known** (today's case). All kinds apply. A changed number of letters counts as one of the wrong letters the length allows, and at most one letter is dropped or added per word.
2. **The typed letters begin a known word but are not one** (7.11's stricter case). The kinds with evidence from a tap apply as today, and digits by nature fall under 1.
3. **The typed letters are a word** (new). Only when the tap speaks strongly for the other key and the other word is written many times more often than the typed one; the bench sets both numbers. A letter mix-up is not written at the space here: the other key was hit in its middle, so nothing but how common the two words are could decide, and the rarer word (`açı`) would be changed every time it is meant. Its partner is offered on the bar instead, under the same "many times more often". A changed number of letters is not tried here: nothing but a sentence model could tell `geldi` from `geldim`. One letter is changed, not more: two mixed-up letters in a word that is a word as typed (`ilik` for `ılık`) are left. For this the keyboard hands the taps to the engine also when HeliBoard's dictionaries have the typed word, and says so as a fact instead of withholding them. A suggestion that continues the typed letters does not hold such a fix back, in whatever language: a word that is complete is nearly always the start of longer ones (634 of 755 listed words in the recording had a continuation), and the owner ended it. What holds it back is the typed word being a word of another enabled language too, outside a sentence of the pack's language, as in 7.11. Both facts are in the file, so the bench can decide these cases.

Further:

- **The conditions that held known misses back** (the language of the bar, the reading as a word of another language with a suffix, the floor, the reach) are loosened one at a time on the bench, each as a switch, only where the report shows misses behind them.
- **The picture of the keys** takes its scatter and shift from the recording, one for all keys. The bench compares it with 0.25 and no shift.
- **Digits where they are meant.** A digit after the last letter is judged like one between letters: the tap and the dictionary decide. The bench reports digits by where they sit. Which letters a digit may stand for comes from the picture: the letter keys under it.
- **A fix for a word taken back once is not made again.** In situation 3 the typed word is a real word, so the two-use rule of 7.10 does not protect it. The table of learned words remembers the typed word after one undo, and the engine leaves it from then on. Removing the word from the bar (long press) forgets this too.
- **When a kind is switched on.** On the sessions its numbers were not set on, it fixes at least three known misses for each right word it breaks or bar it disturbs, and it fixes at least five, whole and rebuilt words together and shown apart; and `taps.sh` shows no rise in wrong fixes worth naming. Below that it stays off. The owner sees the counts themselves at the stop, not only the verdict; with numbers this small a kind near the line is the owner's call.

**The keyboard half.**

- The number-row keys reach the picture, and a digit in the word no longer stops the engine's fix when the fix replaces every digit of the word. HeliBoard's own rule for its own corrections stays.
- The taps are handed over also for a word HeliBoard's dictionaries have (situation 3).
- A fix with another number of letters is written and taken back like any other.
- **What the bar shows.** For situations 1 and 2 as today (7.10, 7.11). For situation 3, what the owner chose at the stop: written at the space (then the bar shows the typed word, the fix and one continuation, as 7.11 does for a typo that begins a word), or offered only (the fix takes one slot beside the typed word's continuations and the space leaves the word). A letter mix-up between two words is always offered only.
- **The recording APK** writes, on each `engine` line, the kind of the fix, the language of a suggestion that continues the letters, and every answer HeliBoard's dictionaries gave the engine for that word, so that a later replay has fewer cases it cannot decide. The reader and the bench read recordings of 0.7.0, 0.7.1 and 0.8.0.
- **Tests.** Engine tests for every kind and situation with made-up words, and for each switch off. Tests in the style of `InputLogicTest`: a digit fix written and taken back, a fix with one letter more and one less, a real-word fix taken back and then left alone.
- **On the emulator** (Turkish with English and Swedish, a field just opened, taps at exact pixels): `yapı5or` with the `5` touched at its lower edge is fixed and with the `5` touched in the middle stays; `a4` and a number stay; one made-up word per kind that is switched on; a word of another language with a digit stays; the time per key on a long word against 0.7.1.
- **Then the owner records again** with 0.8.0, and the bench compares the two recordings: misses per 1,000 words by kind, fixes taken back.

**Built in two halves with a stop between.**

1. **On the PC:** the shared code, the bench and its proof, the kinds in the engine, the report. The app behaves as before. At the stop the owner gets one table: per kind, misses fixed, right words broken, undecidable, and the builder's "on" or "off"; and decides how a fix for a typo that is a word is shown.
2. **The keyboard,** the emulator check, version 0.8.0 (version code 13), notes in `docs/wp8-notes.md`.

**Left to the builder.** The names of commands, switches and fields. Every number: the fixed evidence for a letter mix-up, a dropped and an added letter; the two numbers of situation 3; the scatter and shift; from which length a changed number of letters is tried. The exact rules that read "what was meant" from the lines after a case. How the search stays fast with added and dropped letters, and its time limit. How the table of learned words stores "left alone after an undo". Whether word lists of the other languages are added to the bench. How sessions are split in two. Whether the time between two key presses (the recording has it, HeliBoard keeps it per letter) is worth adding as evidence for a doubled letter. Test strategy beyond the lists above.

### 7.14 Turkish letters from plain typing (owner's decision, 2026-12-07)

**Intent.** Many people write Turkish on a keyboard that has no keys for `ç ğ ı ö ş ü`: they type `ogrendim` and leave the letters to the keyboard's correction. The owner knows two such people, both on the ordinary US layout; one of them tests this keyboard every day and believes it already does this. For everyday words it does, through HeliBoard's own corrector. But that is HeliBoard's work on whole words of its list, and the part that makes this keyboard what it is, the suffix bar, gets nothing from plain letters; long words, which this keyboard exists for, are where the correction breaks. The owner types the Turkish letters on a Turkish layout and wants this for those two people: it must change nothing in the owner's own typing.

**What 0.8.0 does today.** Measured on the emulator on 2026-12-07: Turkish as the keyboard's language with the layout `qwerty`, English added, an empty table of learned words; 49 made-up words typed in plain letters, each followed by a space.

- Of 39 words that need letters restored and have one reading:

  | At the space | Words | Examples |
  |---|---|---|
  | Written right | 30 | `gorusuruz` → `görüşürüz`, `dusunuyorum` → `düşünüyorum`, `gittigimizde` → `gittiğimizde` |
  | Left as typed | 6 | `simdi`, `bugun`, `ogrendim`, `yaptim`, `soyledi`, `soyleyeceklerini` |
  | Split into two words | 3 | `yapacaklarindan` → `yapacaklar insan`, `gorustugumuzde` → `görüştüğümüz de`, `ogrenemediklerimizden` → `öğrenemez illerimizden` |

- The text collection has the Turkish spelling of 8 of those 9 (all but `öğrenemediklerimizden`), so the pack can be expected to know them.
- Of 5 words with two readings, `oldu`, `on`, `isi` and `aci` stayed and `kis` became `kış`. Five words without Turkish letters stayed.
- The bar while typing shows HeliBoard's whole-word guesses: `ogr` gives `Ogr · Öğr · Öğretim`; `ogrendim` gives `Öğrendik · Öğrendim · Öğrencim`, and the space still leaves the word. `simdi` gives `Simdim · Simdir · Simdin`: suffix steps on `simdi` itself.
- Not tested: English as the keyboard's language with Turkish added.
- In the terminal the engine alone answers nothing for `ogr`, `ogrendim`, `yaptim` and `yapacaklarindan`, and `cokey` for `cok`.

A count on the raw word list of the text collection (words seen three times or more, by how often each is written, nothing else): 38% of the words of running text contain at least one of the six letters, and 12% contain two or more. "The reading written most often wins if it is written three times as often as the next" restores 95.7% of them, writes another word for 0.3% and leaves 4.0%; of the words without such letters it changes 0.5%. That list also holds plain-typed spellings from the collection, so the last figure is too high. The measurement of the first half replaces these numbers.

**Goals.**

1. **The suffix bar works from plain letters.** `ogr` offers forms that begin with `öğr`, a tap on one goes on with the chain as for any word, and plain letters typed after a tapped form are read the same way (`öğrendi` tapped, `gimiz` typed).
2. **The space writes the word with its letters restored** when that is clear, also for the long forms that are split or left today (`yapacaklarindan` → `yapacaklarından`).
3. **The keyboard no longer stands in the way of a restore.** `bugun` is not kept as typed because `bug` is an English word that could carry `-un`, nor `simdi` because HeliBoard's Turkish list holds that plain spelling.
4. **A word with two readings** is written as the one that is far more common (`isi` → `işi`); otherwise the engine leaves it and the bar offers the other (`oldu` stays, `öldü` is offered).
5. **It works on a phone that has been used with 0.8.0.** What that version learned from plain typing (`bugun` as one of the user's words, `bug` as a stem) does not stop the restore.
6. **Words of the other enabled languages stay** unless the words before show a Turkish sentence (`sure`, `gun`). Since the owner's decision of 2026-12-08, on a keyboard whose own language is Turkish, not the ones whose Turkish reading is a common word (below).
7. **Plain letters and a wrong neighbouring key in one word** are read together (`ogrwndim` → `öğrendim`).
8. **The engine stays free of Turkish and of layouts.** Which letters a plain keyboard lacks for which key comes from the pack; which of them the keyboard on screen lacks comes from the keyboard.

**Non-goals.**

- Any change on a keyboard that shows keys for all of a language's letters, such as the Turkish layouts.
- A setting that restores letters although the keys are there (someone who has the Turkish layout and types plain anyway).
- Letters of other languages (Swedish `å ä ö` on a US layout): there is no pack for them.
- Words that neither the pack nor the table of learned words knows: names (`Gokhan`), rare long forms. HeliBoard's corrector decides those as today, its splits into two words included.
- The circumflex letters `â î û`.
- A sentence model. Which of two readings is meant is decided by how often each is written, not by the words around it.
- A hardware keyboard, words written by sliding, a word reopened by moving the cursor into it.
- The red underline of the spell checker under a plain-typed word that was left standing.
- A recording from the two people this is for. The recording APK would allow it; it is their text and the owner's decision, and the package does not depend on it.

**Anti-goals.**

- **Anything changes on a keyboard that has the keys.** With every letter of the pack's pairs on screen, the engine must be given exactly what 0.8.0 gives it. The replay of the owner's recording and the simulated typing of 7.11 must print the same reports as before.
- **A word that 0.8.0 writes right comes out wrong**, without being counted and explained (the emulator list below).
- A word of another language is changed outside a Turkish sentence, other than the common Turkish words of the owner's decision of 2026-12-08 (below).
- Noticeable lag: the search now runs on every key of every word, not only when the typed letters begin nothing.
- The engine learns Turkish, or a layout.

**Constraints, found in the code.**

- The engine looks the typed letters up as they are (`PersonalEngine.plain`, `SuffixEngine.suggest`). Letters are changed only when the typed ones begin nothing known (`corrected`), or one letter on the evidence of its tap (`withStartFixes`, `withWordFixes`).
- Package 8 left a kind of change "a letter for its partner" in the engine (`Change.MIX_UP`, `FixRule.mixUpSupport`, the `partners` of `TapModel` and `KeyGrid.of`): one fixed number as evidence, counted as one of the wrong letters the length allows, never written over a word that is a word as typed, and switched off (`mixUpSupport` 0). It was made for a Turkish layout, where the other key was hit on purpose. Only the terminal tools pass partners (`TurkishQ.partners`); the app passes none.
- `PersonalEngine.keepsAsTyped` protects a word that reads as a word of another language followed by a suffix chain, by its spelling alone, when the pack has no form through those letters; `Suggest.kt` then drops HeliBoard's own correction (`hasAutoCorrection`). The keyboard's English list has `bug`, `soy`, `yap` and `ogre`, so `bugun`, `soyledi` and `yaptim` fit that (a word of another language is tried with both vowel groups); the cases themselves were not traced, and `ogrendim` is not explained.
- HeliBoard's Turkish list (`main_tr.dict`) holds plain spellings as entries: `simdi`, `isi` and `aci` are in it, `bugun`, `cok` and `yaptim` are not. A word of that list is a word as typed, so HeliBoard does not correct it, and the engine leaves a word of that list that the pack does not count (`SuffixChain.answer`, `inDictionary`).
- Whether the space writes the engine's fix is `SpaceRule.mayWrite`: never when HeliBoard has a correction of its own, and for unknown letters never when a suggestion continues them.
- What the keyboard tells the engine comes from the keys on screen (`KeyboardLetters.pictureOf`, `KeyGrid.of`), so which letters have a key is known there. The engine is on whenever the pack's language is the keyboard's language or one added to it (`SuffixChain.isActiveFor`).
- HeliBoard lets a language be typed on another layout; the US layout is `qwerty`. With Turkish as the language its letter keys offer the Turkish letters on a long press (`locale_key_texts/tr.txt`); a long-press letter has no touch point.
- With Turkish as the language the `i` key writes `İ` as a capital, and package 4 decides per word between `I` and `İ` (`CapitalLetter.kt`). The engine reads capitals with the pack's rules.
- The pack carries its language and the stem rule as text in its header (`CompiledPack`, format 3; `PackIO`). The model builder writes them.
- The terminal tools type on one fixed layout (`TurkishQ`, `Finger`). They can read the keyboard's own dictionaries (`DictWords`: `main_tr.dict`, `main_en-US.dict`), so "a word of English" and "a word of HeliBoard's Turkish list" can be asked on the PC. HeliBoard's corrector itself cannot run there (7.13).
- The engine can mark a word as "left alone" after a fix was taken back (`PersonalEngine.leaveAlone`, since 0.8.0); the app does not call it yet.

**Approaches considered (2026-12-07).** Who writes the word at the space.

| | A. HeliBoard first, as for wrong letters | B. The engine first for restoring (chosen) | C. The bar only |
|---|---|---|---|
| How | HeliBoard's correction is written wherever it has one; the engine restores only where HeliBoard is silent | When restoring letters alone gives a word the engine knows, and it is clear, the engine writes it; HeliBoard decides the rest | The engine shows restored forms and suffix steps on the bar; the space stays HeliBoard's |
| Gain | Least change at the space | The broken long forms are fixed; for every word the engine knows, the terminal's answer is what the phone writes | Smallest |
| Cost | Where HeliBoard is wrong it has a correction, so the splits stay; what the phone writes depends on a corrector that cannot run on the PC | Where both have an answer and differ, the engine wins: needs a before-and-after check against 0.8.0 | Long words stay broken |
| The 39 test words, estimated | about 36 right | about 38 right | about 32 right |

The owner chose B.

**The owner's decisions (2026-12-07).**

- This package is for people who write Turkish on a US layout and rely on the correction. The one who tests daily writes Turkish first and mixes English words into Turkish sentences; for English he uses another keyboard.
- It applies only where the keyboard lacks the letters, and must not disturb typing on a Turkish layout.
- The engine decides first for restoring (B).
- Version 0.9.0.

**How it works (builder's calls).** The owner saw these as a list together with the approaches: the keyboard on screen decides, the margin for two readings, taking back, words of English, plain letters with a wrong key, the existing search as the base, and how it is judged. The owner chose B and objected to none; the rest is the builder's.

- **Which letters, and when.** The pack names, for a plain letter, the letters of its language that a plain keyboard lacks: for Turkish `c ç`, `g ğ`, `i ı`, `o ö`, `s ş`, `u ü`, one way only. The keyboard hands the engine, for a typed letter, the letter of its pair only if the keyboard on screen has no key for that letter. A long press does not count as a key. On a Turkish layout no pair is left, and nothing below happens.
- **A change of its own kind.** A restored letter is not a mistake: the typist had no other key. It gets a kind of its own beside those of 7.13, with these differences from "a letter for its partner", which stays as it is and off: it needs no evidence, it does not count as one of the wrong letters the length allows, and any number of letters of a word may be restored.
- **Readings.** For every word, not only for letters that begin nothing: the typed letters as they are, and every version with some of its restorable letters restored, as far as something known begins that way (the pack, the user's own words, learned stems, as in 7.10). The search goes letter by letter and gives a start up as soon as nothing known begins with it, as the search of 7.11 does. The letters of a tapped form are never changed.
- **The bar.** The continuations of all readings together, ranked as today: the user's own forms first (package 5), then by how often a form is written. So `gor` shows forms of `gör…`, and `ol` shows forms of `ol…` and `öl…` by how common they are. When the space will write a restored word, the bar shows it as it shows a fix today, with the typed word beside it to keep.
- **At the space.** The candidates are the complete words among the readings, the typed letters included if they are a word. The one written most often is written if it is at least three times as common as the next (the margin of 7.10; the measurement shows 3, 5 and 10 side by side). If the typed letters are that word, or no reading is that far ahead, the engine writes nothing and the best other reading takes the third place of the bar, like the offer of 7.13. HeliBoard's own correction, if it has one for the word, is then written as today (`acik` has the readings `açık` and `acık`; 0.8.0 writes `açık`): B gives the engine the first say, not the only one. The one exception is a word whose restore the user took back: that word is kept as typed against HeliBoard's correction too, or the mark would not hold. This departs from 7.13 on purpose: there a word that is a word as typed is never written over, because on a Turkish layout the other key was hit on purpose. On a plain keyboard `isi` is all that someone who means `işi` can type.
- **What holds a restore back.**
  - The typed letters are a word of another enabled language, and the words before do not show a sentence of the pack's language (`wordsBeforeShowPackLanguage` of 7.11). At the start of a sentence such a word stays. (Changed by the owner's decision of 2026-12-08, below: on a keyboard whose own language is the pack's, such a word is restored after all when the restored word is counted 10,000 times or more in the pack.)
  - The user took a restore of this very word back once (below).
  - HeliBoard's conditions for any correction: the setting, the field, a word reopened by the cursor, mostly capitals, a quote mark at the end.
  - Not: a correction of HeliBoard's own, or a suggestion that continues the typed letters in whatever language. The typist ended the word, and the engine knows a word for these letters.
  - Not: a reading of the typed letters as a word of another language with a suffix chain by spelling alone (`bugun`). Such a reading yields to a restored word of the pack, at the space and in `keepsAsTyped`.
  - Not: that the user wrote the plain word before, however often, or that it reads as a form of a stem the user taught. Until this version nothing restored these words, so on a plain keyboard every one of them was learned as typed (`PersonalEngine.learn` counts each written word; `bugun` written in a Turkish sentence teaches `bug` as a stem), and that says nothing about what was meant. From this version on, a plain word can still be written without a restore having been refused: a word of English at the start of a sentence. So against a restore to a word of the pack, the two-use rule of 7.10 and a taught stem do not protect; only taking the restore back does. While a restore of a plain word is clear, that plain word is also not put on the bar as one of the user's own forms. Nothing is deleted from the table, and everywhere else the user's own words and taught stems count as before.
  - Not: that HeliBoard's dictionaries of the pack's language have the typed letters. 7.10 leaves such a word alone, to protect names, which the pack lacks. But that list holds plain spellings too (`simdi`), so being listed does not say the word was meant, and the rule would keep the commonest words from being restored. A name of that list whose restored reading is a word of the pack is therefore restored like any other word, and taking the restore back keeps it; measurement 5 lists those words. (Changed on 2026-12-07 after the design was approved, when the list was read on the PC; told to the owner with the plan.)
- **Plain letters with a wrong key.** The search of 7.11 and 7.13 runs on, now with restores allowed beside its other changes: a version may have restored letters and up to as many wrong letters as its length allows. A fix with any change other than restores follows today's rules without exception: the taps, the floor, the margin, and HeliBoard's correction first where it has one. (Added by the owner's decision of 2026-12-08, below: typed letters that have a reading are also looked at for one wrong key, and a restored word is written only if it stands against that fix.)
- **Taking back and learning.** One backspace right after the space puts the typed letters back, as for any fix. The typed word is then left alone from then on (the "left alone" mark of 7.13, now called by the app); removing the word from the bar by a long press forgets that. A restored word that stays is learned like any written word. A plain word that no reading explains is learned as today, on its second use.
- **Capitals.** A restored word keeps the capitals of the typed one, letter by letter, in the pack's language: a capital `i` key restored to `ı` is written `I`. Where package 4 would re-decide the first capital, it decides on the restored word.
- **Speed.** The search for readings runs on every key. The first half measures the time per answer on long words with many restorable letters, next to today's; the keyboard half measures the time per key on the emulator against 0.8.0. If it cannot be made fast enough on the pack as it is, the pack gets a second index by plain spelling; that is the fallback, not the plan.
- **Proof that a full keyboard is untouched.** With no pair handed over, the engine's path is the one of 0.8.0. Tests hold this, and at the end of each half `replay.sh` on the owner's recording and `taps.sh` must print what they print on `main` today.

**Measurement (first half, in the terminal).** A new command of the terminal tool, with a US layout beside `TurkishQ`. Everything is counted by occurrences in the held-back text.

1. **The space, no typos.** Every word typed in the plain letters of its keys. Of the words that need a letter restored: written right, written as another word, left by the engine. Of the words that need none: changed. Both for margins 3, 5 and 10, by the number of restored letters, and for words of 11 letters or more. The words the engine leaves are split in two: the typed letters are a word themselves (they stay on the phone too), and the typed letters are no word (there HeliBoard decides on the phone, which the terminal cannot show). For the second group the table also says what "the most common reading is written, margin or not" would give: right and wrong.
2. **The bar.** The simulated typist of 7.4 on the US layout: typing actions saved, in all and for words of 11 letters or more, next to the same typist on the Turkish layout (39.5% and 48.0% in `docs/wp1-results.md`).
3. **Words the pack lacks,** typed plain (the list of 7.10: words of the full list seen fewer than three times): how many the space changes.
4. **English words.** Every word of the keyboard's English dictionary that a restore would turn into a word of the pack, with how common that word is: the count, and the list sorted by it. Inside a Turkish sentence these are changed, outside they stay; the list is for the owner to read at the stop.
5. **HeliBoard's Turkish list.** How many plain spellings of words of the pack are themselves entries of `main_tr.dict`. And the entries of that list that the pack does not count and a restore would change (names among them), sorted by how common the restored word is: the count, and the list for the owner to read at the stop. And the cause, by name, for each of the six words 0.8.0 left as typed.
6. **With a finger.** The simulated finger of 7.11 on the US layout, typing plain: fixed right, fixed wrong, left, for no, one and two wrong keys, next to the Turkish layout's numbers.
7. **Time per answer,** and the two reports that must not change (above).

**The stop between the halves.** The owner gets one table from 1 to 3 and 6, and the lists of 4 and 5, and decides what the numbers leave open: the margin if 3 is not clearly the best; whether a word of another language at the start of a sentence stays (the plan) or is restored when it is common enough; and whether typed letters that are no word and have no clear reading are left to HeliBoard (the plan) or written as their most common reading.

**The keyboard half.**

- `KeyboardLetters` hands over the pack's pairs that the keyboard on screen lacks. `Suggest.kt` and `SpaceRule` get the new case: a fix made of restores alone is written although HeliBoard has a correction or a suggestion continues the letters. `keepsAsTyped` yields as above. The revert of a restore marks the word as left alone.
- The recording APK writes the new kind on its `engine` line; the reader and the bench read 0.9.0 and answer a session under the rule of its version.
- **Tests** in the style of `InputLogicTest` on a US layout: a restore written and taken back and then left alone, also against HeliBoard's correction; a restore written although the table holds the plain word with two uses and a stem taught by it, as 0.8.0 leaves them; a word with two readings that the engine leaves, with the other on the bar; a tapped form followed by plain letters; a word of English inside and outside a Turkish sentence; plain letters with a wrong key; a capital; and the same words on a Turkish layout, where nothing may happen.
- **On the emulator.** A list of a few hundred made-up words and short sentences, kept in the repository, typed in plain letters into 0.8.0 and into the new build, once with an empty table and once with the table 0.8.0 leaves after the same list was typed twice: Turkish first with English added (the larger part), and English first with Turkish added. For both builds: right, another word, left; and every word that 0.8.0 wrote right and the new build does not, by name and with its cause. Beside the list: the bar for `ogr`, a tap and plain letters after it, `sure` and `gun` inside and outside a Turkish sentence, an undo, a few words on the Turkish layout, and the time per key on a long word against 0.8.0.
- Version 0.9.0 (version code 14), notes in `docs/wp9-notes.md`.

**Built in two halves with a stop between,** as packages 6 to 8 were: the engine with the terminal measurement, then the keyboard.

**Left to the builder.** The names of the kind, the command and the fields. How the pack stores its pairs (a pack built for 0.8.0 has none) and how the model builder is told them. The margin's default before the measurement. Whether a restored word of the pack needs a least count, if measurement 3 shows rare words changed. How the readings and the typo search share one walk, and its time limit. How the bar orders a restored word among the typed word's own continuations when both begin known words. How the emulator list is typed and compared, and whether that helper lives in the repository. Whether the US layout of the terminal tool is a second fixed layout or read from a file. Test strategy beyond the lists above.

**Set in the engine half (2026-12-08; numbers and lists in `docs/wp9-notes.md`).**

- The kind is `Change.RESTORED`. The rule is `FixRule.PLAIN`: the keyboard's rule with `restoreMargin = 3`; under every other rule the margin is infinite and nothing restores. The pairs are a text section of the pack (format 4; a pack of format 3 opens and restores nothing), named by the model builder's Turkish segmenter, and `KeyGrid.of` hands the engine those whose letter has no key on screen.
- Measured on the held-back text typed plain, without a wrong key: margin 3 writes 96.7% of the words that need a letter right, another word for 0.2%, leaves 3.1%, and changes 0.16% of the words that need none; margins 5 and 10 write fewer words right (96.3% and 95.4%) for 0.1 points fewer written wrongly. At the start of a sentence, where a word of the English list stays, 92.5% are written right. The bar saves 37.3% of the typing actions on the US layout, against 39.5% on the Turkish one. Time per answer on the PC: 0.012 ms in the middle against 0.008 ms with the Turkish letters typed, 2.7 ms at the slowest against 2.3 ms.
- The readings are not held back by the keyboard's guess of the sentence's language (`guessStems`), only by what this section names. With a reading, the fixes of 7.11 for a typo that still begins a word are not looked for, and a restore of mistyped letters is written without regard to the fixes for a wrong key (`vir` → `vır` where `bir` was meant): with a wrong key in the word, about 4% come out as another word, against 0.3% on the Turkish layout. Not built; put to the owner at the stop.
- A tap meant for the plain key of a missing letter that lands on the key beside it is read as that letter (`yaptum` → `yaptım`): the search of 7.11 tries a neighbouring key's letter also as the letters it is restored to.
- No least count for a restored word: the words the pack lacks that plain typing changes are nearly all plain spellings and typos of the text itself. No second index in the pack.
- The replay of the owner's recording and the simulated typing on the Turkish layout print what they printed before the package.

**The owner's decisions after the engine half (2026-12-08).** The owner took all five recommendations of `docs/wp9-notes.md`.

1. The margin is 3.
2. A word of another language outside a Turkish sentence is restored after all when the restored word is common: counted 10,000 times or more in the pack (`Once` → `Önce`, `Hic` → `Hiç`; about 30 words of the list in the notes, and short ones such as `is`). A rarer one stays. Measured, this brings back 91.6% of the 4.2 points that the start of a sentence cost. The price, named to the owner: an English sentence that starts with `Once`, `Sure`, `Super`, `Ask` or `Gun`; one backspace takes the restore back and the word is then left alone.
   - Builder's call: this holds on a keyboard whose own language is the pack's. On a keyboard of another language with Turkish added, such a word stays outside a Turkish sentence, as first planned. The decision's reason is people who write Turkish first; whoever sets English first writes English sentences, and there `Sure` at the start of a sentence must stay.
   - The number is a field of the rule (`FixRule.restoreOtherFrom`), so the keyboard chooses it with the rule.
3. Typed letters that are no word and have no clear reading are left to HeliBoard.
4. No rule of their own for names of HeliBoard's Turkish list.
5. A typo beside plain letters, built in the engine before any work in the app (builder's calls on how):
   - **Which typed letters.** Under a rule that restores, letters that have a reading and that nothing knows as typed, where a typo fix is looked for today (the sentence, the length, not a word of the keyboard's own lists). Letters that are a word of the pack as typed, with a reading beside them (`kin`), stay as they are: the margin against the typed word decides.
   - **The other candidates.** The words the typed letters become with one letter read as the neighbouring key its tap speaks for, as for the start of a word on the Turkish layout (7.11), that key's letter also as a letter it is restored to, and the other letters as typed or restored.
   - **One list.** The restored words count by how often they are written, the others by that times what the tap says. A restored word is written if it leads by the margin of restoring; `vir` typed with the `v` touched towards `b` no longer becomes `vır`. A word with a wrong key is written if it leads by the margin of the other fixes and its tap reaches what a fix for the start of a word needs: `bir`. If neither holds, the engine writes nothing and HeliBoard decides, as before.
   - **Without a reading.** Typed letters that begin a word as typed and have no reading (`defil` begins `defile`) get the same candidates, so the key beside `g` is read as `ğ`: `değil`.
   - **At the space** a restored word is written as before, also against HeliBoard's own correction. A word with a wrong key follows the rules of a fix for the start of a word: HeliBoard's correction first.
   - **Judged by** the finger on the US layout (measurement 6): with a wrong key, clearly fewer words written as another word than 4.1%, not fewer right than 85.0%; without a wrong key not under 99.0% right; and the two reports that must not change.

**Set in the keyboard half (2026-12-08; numbers in `docs/wp9-notes.md`, "The keyboard half").**

- **The keyboard decides, key by key.** The app hands the engine the pack's pairs, and `KeyGrid.of` keeps those whose letter has no key on the keyboard on screen (`KeyGrid.lacking`). If none is left the engine is asked under `FixRule.KEYBOARD`, as in 0.8.0. Otherwise under `FixRule.PLAIN` when the keyboard's own language is the pack's, and under the same rule without the 10,000 rule when the pack's language is one added to another (`KeyboardPicture.rule`). A pair counts only where the plain letter has a key, so the symbols page lacks nothing.
- **A page without letters keeps the picture of a keyboard that lacks letters.** The symbols and their second page have no letter keys, so read on their own they lack nothing. Shown over a keyboard that lacks letters they leave its picture in place (`SuffixChain.useKeyboard`): a word that ends with a space pressed on that page was typed on the letters, and a restore taken back there is marked like any other. Over a keyboard with every letter such a page takes the picture's place, as in 0.8.0. Found by the review; on the emulator 0.9.0 before the fix made no mark after `sure`, the page of symbols, a space and a backspace.
- **At the space** a fix made of restores alone is a case of its own (`FixFor.RESTORED`): it is written although HeliBoard has a correction or a suggestion continues the letters, and held back only by HeliBoard's conditions for any correction and by a digit in the word. A fix with a wrong key beside the restores follows the rules of a fix for the start of a word.
- **The bar** shows a restore as it shows a fix, with the typed word beside it. A word with two readings that the engine leaves gets the other reading among the first three places, once; with nothing else to show it takes the first place, like any continuation.
- **Taking back.** The revert of a restore marks the typed word as left alone (`SuffixChain.restoreTakenBack`, called from `InputLogic.revertCommit`); the mark is kept in the table's file, and a word that carries it is kept also against HeliBoard's own correction. The revert of a fix that is no restore marks nothing, as in 0.8.0. Builder's call: no mark in incognito mode or with personalised suggestions off, where nothing typed is stored.
- **A name the user wrote with its letters twice is restored from then on** (`gokhan` after `gökhan` was written twice, though the pack has neither): whoever writes a name with its letters has said how it is spelled.
- **The recording** says on its `engine` line whether a fix restored letters (`restore`), on every `keyboard` line which letters the keyboard lacks and whether its own language is the pack's (`lacks`, `ownLanguage`), and a table line `leaveAlone` when a restore is taken back. The bench answers a case under the rule of its keyboard: a keyboard that lacks letters is asked under the plain rule whatever rule a report setting names, and a restore is a kind of its own in the report (`RESTORE`), shown only where a recording has one. A recording of 0.8.0 or older lacks nothing and is replayed as before.
- **The pack the app ships** is format 4 with the six pairs, built from the same word list; for 2,000 words and every start of each it answers as the old one.
- **The bar ranks a step guessed by spelling after the forms of every reading.** Typed letters that read as a word of another language with a suffix (`ogren` as `ogre` with `-n`) get steps guessed by spelling; those are scored by how often a step is taken at all, not by how often a word is written, and stood before the forms of `öğren` until the emulator showed it.
- **The dictionaries' main language is the keyboard's own.** HeliBoard listed a keyboard's languages from a hash set and took the first for the main one; for English with Turkish added that was Turkish, and the engine was never told a word is English. Found on the emulator and fixed in `DictionaryFacilitatorImpl.getUsedLocales`; for Turkish with English, and with English and Swedish, the list is what it was.
- **Where the engine writes nothing, HeliBoard's own correction still decides.** With Turkish first, a rarer word of English at the start of a sentence is only offered its restore by the engine, and HeliBoard then writes `Bag` as `Bağ`, as 0.8.0 does. The 10,000 rule adds the common words that HeliBoard left (`Sure`, `Super`, `Ask`).
- **On the emulator, against 0.8.0,** on a US layout: 334 of 343 words of the list right with Turkish first (0.8.0: 262), the same with the table 0.8.0 leaves; 118 of 123 with English first (0.8.0: 106). One word 0.8.0 wrote right comes out wrong: the name `Gülşen`, whose plain letters are also the far more common `gülsen`.
- **Not built:** a word with an apostrophe inside (`Ankara'yi`), the letters `â î û`, and a capital `I` typed on a keyboard with English first (the engine reads it as `ı`, as in 0.8.0).

### 7.15 A comma or a dot sits behind the word, and a space follows it (owner's decision, 2026-12-08)

**Intent.** The owner types on this keyboard every day and comes from SwiftKey. There a comma or a dot always ends up directly behind the word, with a space behind it that is on the screen at once. Here the result depends on how the word was written, and the owner cannot see what the next letter will do. In the owner's words: "in swift key even if the word ends with a space, if I press a dot it will remove the space first. and if I place a comma and space is automatic, the screen also shows that, in eklemeli the space is there but you don't see it on screen but when you type either you get gelirken, alirsin or you end up gelirken,alirsin". The owner has HeliBoard's setting "Autospace after punctuation" switched on.

**What 0.9.0 does today.** Typed on the emulator on 2026-12-08: Turkish layout, English added, "Autospace after punctuation" on, a message field. The left column is what is done, the right what the field holds after the next word's letters.

| What is done | What the field holds |
|---|---|
| word typed, comma, word | `Gelirken,` and only with the next letter `Gelirken, alirsin` |
| word typed, dot, word | `Gelirken.` and then `Gelirken. Alirsin` |
| word typed, space, comma, word | `Gelirken ,alirsin` |
| word typed, space, dot, word | `Gelirken .alirsin`, no capital |
| word tapped from the bar, comma, word | `Geldi,alirsin` |
| word tapped from the bar, dot, word | `Gelirken.alirsin`, no capital |
| a next-word guess tapped, comma, word | `Gelirken bir,alirsin` |
| word typed, space, backspace, comma, word | `Gelirken, alirsin` |
| word typed, comma, space typed, word | `Gelirken, alirsin` (one space) |

Why, read in `InputLogic.handleSeparatorEvent`:

- HeliBoard's setting writes nothing when the mark is typed. It remembers to write a space before the next letter, and only if the mark ended a word that was still being typed. Other events drop what it remembers.
- A space that was typed is taken away, or swapped with the mark, only for a mark tapped from the suggestion bar, never for a mark from a key.
- After a word tapped from the bar this keyboard writes a space by itself (design goal 1). Its own code, since version 0.2.0, takes that space away when a mark follows, and remembers nothing for the space behind the mark. The owner's `gelirken,alirsin` is this.

**Goals.** All with the setting on, in a field for ordinary text. "A word" below is text that ends with a letter, however it was written: typed, corrected by the space, tapped from the bar, written by sliding.

1. **The mark sits directly behind the word.** A comma, dot, exclamation mark or question mark that follows a word and one space takes the space's place: `Gelirken ` and `,` give `Gelirken,`. It does not matter whether the space was typed or written by the keyboard.
2. **A space follows the mark, and it is written at once.** After a comma, dot, exclamation mark, question mark, semicolon or colon behind a word, the field holds the mark and a space before the next key is pressed: `Gelirken, `. The owner's choice (A, below). Where a space already follows the cursor, none is written: a comma put behind `hello` in `hello there` gives `hello, there`.
3. **The next word starts as after a typed space:** with a capital after a dot, an exclamation mark or a question mark where automatic capitals are on, and with the bar's guesses for the next word.
4. **The space is taken back when the next key shows it is not wanted:**
   - a dot, comma, exclamation mark or question mark moves in front of it: `Tamam. ` and two more dots give `Tamam... `, `Ne? ` and `!` give `Ne?! `. A colon or semicolon does not: it is written behind the space, so that `Geldim. ` and `:)` give `Geldim. :)`;
   - a closing bracket or a closing quote takes its place: `(geldim. ` and `)` give `(geldim.)`, and the next word gets its space as it does today after a bracket;
   - enter takes it away, so that no line ends with a space;
   - a typed space is not added to it: the field holds one space.
5. **One backspace deletes that space, the next one the mark.** After a backspace nothing writes the space again.
   **If the mark took the place of a space the user had typed** (goal 1), the first backspace puts back what was typed instead: `add ` and `.` give `add. `, one backspace gives `add .`, and the keyboard leaves that alone. This is how a mark after a space is typed on purpose, and it is what HeliBoard does for a mark tapped from the bar.
6. **One backspace right after a correction still puts the typed letters back.** When the mark made the keyboard correct or restore the word (`gelirkem,` written as `gelirken, `), the first backspace gives `gelirkem, `: the typed letters with the mark and its space, as it gives the typed letters and the mark today.
7. **The recording follows.** A space the keyboard writes behind a mark, and a space it takes away, are in the recording as such, so that the text can still be followed key by key and the bench reads a recording of this version.

**Non-goals.**

- A mark behind a digit or behind a sign (`3,5`, `10.30`, `"hello",`, `(geldim).`): this section writes no space there. Whatever HeliBoard does there today, with its remembered space, stays; its tests for a comma behind a quote and for a colon in a JSON editor keep passing.
- The dot that two typed spaces make (HeliBoard's own rule, with its own way back by one backspace): it stays as it is, and its space does not count as one this section wrote.
- A semicolon or colon after a typed space: the space stays (`geldim :)`). Only goal 2 holds for these two marks.
- Web addresses, file names and abbreviations in a field for ordinary text: `google.com` comes out as `google. Com` and `a.m.` as `a. M. `, as they do today with the setting on. One backspace after the dot deletes the space, and the letters then follow the dot directly.
- Marks that a language writes with a space in front (French `?` and `!`): HeliBoard's own rules for that language decide, as today.
- Brackets, quotes, the ampersand and currency signs: as today.
- Fields in which HeliBoard writes no automatic spaces (passwords, web and e-mail addresses): as today.
- A new setting, or another default for the existing one.

**Anti-goals.**

- Anything changes with the setting off. It is off unless the user switched it on, and then every case of the table above must come out as 0.9.0 writes it.
- A space is written twice, or a mark is left with a space in front that the user did not type on purpose.
- The first backspace after a correction no longer puts the typed letters back.
- A message's text changes in a way the user cannot see and undo with backspaces.

**Constraints, found in the code.**

- The space behind a mark has to be real text in the field. What HeliBoard remembers instead is lost when an app reports the cursor in a way it does not expect, and it is never visible.
- `InputLogic.handleSeparatorEvent` already has three cases for a space next to a mark: HeliBoard's swap for marks from the bar, its remembered space, and this keyboard's automatic space after a tapped form (`isRightAfterAutomaticChainSpace`). The new rule must name which of them it replaces when the setting is on, and leave all three as they are when it is off.
- Putting typed letters back after a correction compares the text before the cursor with the word and the separator that were written (`revertCommit`). A space behind the mark has to be part of what it compares.
- Two typed spaces become a dot and a space (HeliBoard's double-space period). A typed space that is swallowed because the keyboard's space is already there must not count as the first of two.
- Which marks a language writes with a space behind or in front is in HeliBoard's per-language lists (`symbols_followed_by_space`, `symbols_preceded_by_space`).

**Approaches considered (2026-12-08).** How the space behind the mark arrives.

- **A. Written at once, taken back when the next key shows it was wrong.** What the owner describes from SwiftKey. The screen always shows what the field holds. Cost: a message that ends with `Tamam.` is sent with a space at its end, and there are more cases in which the keyboard edits text it wrote itself.
- **B. Remembered and written with the next letter, as today,** with the faults of the table fixed. Nothing is ever written that has to be taken back. Cost: the space stays invisible, and it still depends on the app whether it arrives.
- **C. Only the fault after a tapped word fixed.** The smallest change; it leaves a typed space in front of a mark and the invisible space as they are.

The owner chose A on 2026-12-08 ("go with a"). For how it is built the builder weighed two ways: more cases inside `handleSeparatorEvent`, or the decision in a class of its own that is asked with the text before the cursor, the key and the settings, and answers what to delete and what to write. The builder's call is the second: the rules can then be tested as a table without a keyboard around, and HeliBoard's file gets a few calls instead of a fourth set of cases.

**How it works (builder's calls).**

- **The setting** is HeliBoard's "Autospace after punctuation". On: the rules of this section. Where they write a space (a mark behind a letter), HeliBoard's remembered space is not armed as well; everywhere else it works as today. Off: 0.9.0.
- **Which marks.** Goal 2: `. , ! ? ; :`, as far as the keyboard's language lists the mark as followed by a space and not as preceded by one. Goal 1: `. , ! ?` only, because `:` and `;` after a space begin `:)` and `;)`.
- **Behind what.** The character before the mark, after a space was taken away, is a letter. A digit, another sign or the start of the field get no space from this rule.
- **In front of what.** The space is written when the cursor is at the end of the text or of a line, or in front of a letter or a digit. In front of a space or a sign it is not. This needs the one character behind the cursor.
- **"Right behind the keyboard's space"** is a state like the one after a tapped form: it holds while the cursor has not moved and the text before it still ends with the mark and the space. Goals 4 and 5 apply only in that state. A space the user typed is never taken away by goal 4; by goal 1 it is. A typed space that is swallowed (goal 4) ends the state: from then on the space counts as typed.
- **After a tapped form** the automatic space is taken away in front of the mark as today, and the mark then gets its space by goal 2.
- **A mark tapped from the bar** keeps HeliBoard's swap, which already ends with the mark and a space; it must not get a second space.

**How it is judged.**

- The table above, typed again with the setting on, and every row of the goals as a test that goes from the key to the text field (`InputLogicTest`).
- The same rows with the setting off: the field holds what 0.9.0 writes.
- On the emulator, 0.9.0 and the new build side by side on a list of about 40 short lines typed by a script (the nine rows above, the cases of goals 4 to 6, digits, `...`, `?!`, brackets, a tapped form, a next-word guess, two typed spaces, a message field and a search field).
- A recording made on the emulator with the new build is read by the bench.

**Built in one piece,** version 0.10.0. There is no engine work and nothing to measure in the terminal.

**Asked by a reader before the plan, and answered above (builder's calls, 2026-12-08):** what happens behind a quote or bracket; text behind the cursor; a mark after a space on purpose; a colon behind the keyboard's space; the dot of two typed spaces.

**Left to the builder.** The name and shape of the class. How the state is kept and when it ends. How the correction's separator is stored so that goal 6 holds. The fields of the recording. Whether a mark behind a word written by sliding needs a case of its own.

**Found while planning (builder's calls, 2026-12-08).** Read off the code and HeliBoard's tests; the plan is `docs/superpowers/plans/2026-12-08-wp10-punctuation.md`.

- **A slash takes the place of the keyboard's space,** like a closing bracket. Without this `http://` typed by hand in a message would come out as `http: //`, which 0.9.0 does not do.
- **A new space is written only where HeliBoard would write its remembered one** (not in text that looks like a web or e-mail address: `mail@example.com` stays whole). Where it refuses, the remembered space stays as today.
- **HeliBoard's setting "shift removes autospace":** where it is on, shift pressed right behind the keyboard's space deletes that space, as it drops the remembered space today.
- **A mark tapped from the bar.** After HeliBoard's swap the cursor counts as right behind the keyboard's space, so goal 4 holds there too. Tapped behind a word without a space, the mark gets its space like a typed one.
- **A space that already stood behind the word** when the cursor was put there counts as typed: a dot takes its place, and one backspace puts it back.
- **After a correction is taken back** (goal 6) the space is still the keyboard's: a typed space is not added to it.
- **A word written by sliding** needs no case of its own.
- **The state** is a sixth space state next to HeliBoard's five, so that it ends wherever those end: at a letter, a backspace, a moved cursor, a tapped word, a new field.
- **The recording** gets one new line, `space`, that says `written`, `moved`, `taken` or `kept`.

**Found while building (builder's calls, 2026-12-08).** Typed on the emulator; `docs/wp10-notes.md` has the runs.

- **A mark typed on the page of symbols.** The keyboard's space is written there too, so the page is left by its own key and no longer by a typed space. HeliBoard brought letters that were left in the middle of a word back small, whatever the text asked for, so `nasılsın?` and `iyi` came out with a small `i` (0.9.0 did the same with its remembered space). The letters are now asked for the capital again when they come back (`KeyboardState.loadLayout`). Going back to the letters by itself after such a mark was weighed and dropped: `?!`, `...` and `.)` are typed on that page. This one line also holds with the setting off: there it shows where letters were left in the middle of a word and the text asks for a capital when they come back, for instance after an enter pressed on that page. The 49 lines typed with the setting off came out as in 0.9.0.
- **No capital behind `.)` or `."`** in Turkish: `(Geldim.) sonra`. This is HeliBoard's own rule (only a language with American typography looks behind a closing bracket or quote for the dot), and a typed space gives the same. Goal 3 says "as after a typed space", so it stays.

**Found by the review (builder's calls, 2026-12-09).** One reviewer read the whole branch; `docs/wp10-notes.md` has the list.

- **A field that takes no suggestions is left as in 0.9.0.** HeliBoard's remembered space was only ever armed behind a word that was being typed, and in a field without suggestions (user names, file names, code, many search fields) no word is. The first build wrote the space there: `rapor.pdf` came out as `rapor. pdf`. The rules now ask what HeliBoard asked (`needsToLookupSuggestions`). The cost: in a search field without a bar a comma gets no space. The owner confirmed it on 2026-12-09: the space in such fields is an annoyance in SwiftKey that this keyboard should not have.
- **A sign typed right behind the keyboard's space stays behind it:** `*Not:*` comes out as `*Not: *`, `tamam:-)` as `tamam: -)`, `'geldim.'` as `'geldim. '`. 0.9.0 wrote these without the space, and wrote `Tamam.*önemli*` and `Dedi ki,'gel'` without one too. A `*`, `_`, `'` or `-` opens as often as it closes, so taking the space back for them trades one of these for the other; a rule that tells them apart (as the one for `"` does, by counting) is not built. One backspace deletes the space. The owner accepted this on 2026-12-09: the space in `Not: ` is welcome, `: -)` for `:-)` is the annoying side of it.
- **The space is the keyboard's only where the keyboard wrote it.** A correction's separator can also end with a space that came with text put in whole (a key that writes several characters, the clipboard). The word whose mark got the keyboard's space is remembered as such, and only that one leaves the state "right behind the keyboard's space" when its correction is taken back; shift that deletes the space takes it from that separator too.

### 7.16 Names with an apostrophe before the suffix (owner's decision, 2026-12-10)

**Intent.** Turkish separates a name from its case ending with an apostrophe: `Ankara'ya`, `Ahmet'in`. The owner writes such words in one piece and in small letters (`ankaraya`), knows that this is wrong, and wants the keyboard to write the capital and the apostrophe by itself. The owner's words: "I don't use them but they are grammatically wrong. It would be nice to get a fix automatically." On 2026-12-08 the owner had already said that words with an apostrophe need handling; that came up because 0.9.0 restores no letters in them (7.14).

**What 0.10.1 does today.** Measured on the emulator on 2026-12-10: the Turkish layout with English and Swedish added, the number row shown, an empty table of learned words; made-up words, each typed after `bugün ` and followed by a space.

| Typed | Words | At the space |
|---|---|---|
| A name with a suffix, joined, small letters | 14 | 12 stay as typed (`ankaraya`, `istanbulda`, `ahmetin`, `mehmete`, `ayşeyle`, `gökhanın`, `izmirden`, `hayriye`, `denize`, `canın`, `googleda`, `elifin`); 2 are split in two: `türkiyede` → `Türkiye de`, `almanyadaki` → `Almanya daki` |
| A name alone, small letters | 3 | all stay: `ankara`, `ahmet`, `istanbul` |
| A name with a plural or word-building suffix | 2 | both stay: `ankaralı`, `ahmetler` |
| Joined, with a typed capital | 2 | both stay: `Ankaraya`, `Ahmetin` |
| With a typed apostrophe | 11 | 8 stay as typed (`Ankara'da`, `İzmir'e`, `Ayşe'nin`, `Ahmet'in`, `ahmet'in`, `istanbul'da`, `Gökhan'ın`, `merge'i`); **3 lose the apostrophe:** `Ankara'ya` → `Ankaraya`, `ankara'ya` → `ankaraya`, `Almanya'dan` → `Almanyadan` |

- The three that lose their apostrophe are the ones whose joined spelling is an entry of HeliBoard's Turkish list (`ankaraya` and `almanyadan` are; `ankarada`, `izmire`, `ayşenin` and `ahmetin` are not). The removal itself was not traced in the code.
- `Ankara'ya` and `Almanya'dan` were typed again on an empty table and lost the apostrophe again; `ankara'ya` was typed once, after `ankaraya` and `Ankaraya` had been typed in the same run.
- Not looked at: the bar while such a word is typed and after a typed apostrophe; a US layout.

**What the word data knows.**

- The pack leaves names and abbreviations out on purpose (`ZemberekSegmenter.SKIPPED`), so the engine answers nothing for `ankaraya`.
- The word list of the text collection was cut at every apostrophe: no line of it holds one, the pieces stand alone (`nin` 167,503 times, `nın` 142,978), and `ankaraya` is counted twice against `ankara` 597 times. So the list says how often a name is written, and not which suffix follows which name. It is in small letters except for 41,363 lines that keep a capital `İ` (`İstanbul` 1,861 times beside `istanbul` 61), so a name's count is the sum of its lines. 2,321 lines hold a backtick where an apostrophe stood (`amerika`ya` 14 times).
- Zemberek reads a joined name with its suffix (`ankaraya` as `Ankara` with the dative), gives the name's spelling (`İstanbul`), and says for each suffix whether it is word-building; `ankaralı` and `ahmetler` come out as word-building and plural.
- Its list of names is not clean. Of the list's words seen three times or more, 15,016 read only as a name (7.06 million of 224 million occurrences), and 8,397 of those are words of the keyboard's English list. Among the frequent ones that are not: `amerika`, `londra`, `ingiltere`, and also `aber`, `taki`, `naber`. It reads `buyrun` as a name `Buyr` with a suffix, and 21,499 ordinary words (10.9 million occurrences, 4.9% of the text; `bana`, `sadece`, `çünkü`) can also be read as a name with a suffix that would take an apostrophe.
- In Zemberek's source the common first names (`Ahmet`, `Ayşe`, `Mehmet`, `Gökhan`) and the foreign ones are only in the file collected from text (26,650 entries, the unclean part); the hand-kept files hold places and rarer names. The lexicon the builder uses does not count `Ali`, `Deniz`, `Barış` or `Özgür` as names at all, and reads `Tom`, `Joe` and `Max` as abbreviations. Some names are also ordinary words for it (`can`, `tanrı`, `ay`, `mine`), and the word list then gives one count for both.
- HeliBoard's Turkish list (180,841 entries) has no entry with an apostrophe. It holds names in small letters (`ankara`, `ankaraya`, `ahmet`, `ayşe`) and some with a capital (`İstanbul`, `Türkiye`, `Almanya`; 13,731 entries with a capital in all), and lacks `Ankara` and `Ahmet`.
- In the owner's recording of 1,033 words: 9 words were written with an apostrophe, 7 of them put there by the keyboard, all 7 words of English or Swedish. About 5 words read only as a name with a suffix that needs an apostrophe; 34 more read both that way and as an ordinary word.

**Goals.**

1. **A listed name typed in one piece with its suffix is written with its capital and the apostrophe at the space,** when the typed letters can be nothing else: `ankaraya` → `Ankara'ya`, `türkiyede` → `Türkiye'de`, `almanyadaki` → `Almanya'daki`.
2. **A listed name alone gets its capital** (`ankara` → `Ankara`), and so does one with a plural or word-building suffix, which take no apostrophe: `ankaralı` → `Ankaralı`, `ahmetler` → `Ahmetler`, `ahmetlere` → `Ahmetlere`.
3. **A typed apostrophe is never taken out.** `Ankara'ya` stays. Typed in small letters, a listed name before the apostrophe gets its capital (`ankara'ya` → `Ankara'ya`).
4. **The bar follows a name once it is typed.** After `Ankara` it offers the name's most likely forms with the apostrophe (`Ankara'ya · Ankara'da · Ankara'nın`); a tap keeps the word open and the chain goes on (`Ankara'da` → `Ankara'daki`). After a typed `Ankara'` the same forms are offered. Before the name is complete it is offered only where the typed letters begin nothing else the engine knows, so the bar for ordinary words stays as it is.
5. **A word that is also an ordinary word is never changed at the space, and the bar offers no name for it:** `bana`, `sadece`, `canın`, `denize`. A name that is also an ordinary word is read as a name only behind a typed apostrophe (`can'ın` → `Can'ın`).
6. **It works from plain letters** (7.14): on a keyboard without the Turkish keys `istanbula` → `İstanbul'a`, `gokhanin` → `Gökhan'ın`, and with a typed apostrophe `Ankara'yi` → `Ankara'yı`.
7. **One backspace takes it back,** and that word is then left alone, as for a restored word (7.14).
8. **The engine stays free of Turkish.** Which stems are names, how a name is spelled, which suffix chains take the mark and what the mark is come from the pack.

**Non-goals.**

- Names the list lacks: a less common first name, a surname, a new app. The owner chose a built-in list and no learning (below).
- Deciding from the sentence whether `deniz` is the sea or a person. A name that is also an ordinary word (`Deniz`, `Can`, `Barış`, `Gül`, `Özgür`, and `Ali`, which the word data counts as the adjective) is offered on the bar at most.
- Abbreviations (`TBMM'de`), numbers (`5'te`, `2026'da`) and foreign words that are no names (`merge'i`). A typed apostrophe in them stays as typed, under goal 3.
- A stem that changes before its suffix when spoken (`zonguldağa` for `Zonguldak'a`): only the unchanged name is read (`zonguldaka`).
- A foreign name whose suffix follows the sound and not the spelling, beyond what the by-sound chains of 7.5 already allow.
- Names of two words (`New York'a`), names of institutions, titles.
- The curly apostrophe: the keyboard writes the one its key writes.
- Words written by sliding, a hardware keyboard, a word reopened by moving the cursor into it.
- HeliBoard's own apostrophes in words of other languages (`dont` → `don't`): untouched.
- A text collection that kept its apostrophes (approach 3 below).

**Anti-goals.**

- **An apostrophe or a capital written into an ordinary word** (`bana` → `Ban'a`, `buyrun` → `Buyr'un`). A wrong apostrophe is worse than a missing one: in doubt the word is left. Every way this can happen is counted before the keyboard is touched (the measurement below).
- A typed apostrophe is removed.
- Anything changes for a word in which no listed name can be read. The replay of the owner's recording and the simulated typing of 7.11 and 7.14 print what they print on `main`, apart from the words a name reading touches, which are counted.
- Noticeable lag.
- The engine learns Turkish.
- Text of the owner's recording in the repository: numbers and made-up examples only.

**Constraints, found in the code.**

- The engine answers only for letters (`SuffixEngine.normalize` gives up on any other character), so text with an apostrophe has never been read, on any layout (`docs/wp9-notes.md`).
- HeliBoard keeps a word open through an apostrophe (it is a word connector), so the word that reaches the engine and the space is `Ankara'ya` as a whole.
- A stem from outside the pack gets its suffixes from the chains of its sound class (`ClassChains`, `StemRule`; 7.5 and 7.8). Those chains are built from the pack's own nouns and verbs, carry the ids of their suffixes in the readable pack, and are stored by spelling in the compiled one.
- The engine already shows a word of the user's with the capitals it was written with (`PersonalEngine.spelled`).
- A typed word that reads as a known word plus a chain teaches that word as a stem (`noteStem`, `isStemCandidate`): a word of another enabled language, asked also with a capital, or a word the user wrote alone; HeliBoard's Turkish list is not asked. The English list has `Ankara`, so on a phone in use with English added a name may already be a taught stem, and the joined form one of the user's own words.
- Whether the space writes the engine's fix is `SpaceRule.mayWrite`; a fix made of restores alone is a case of its own that is written although HeliBoard has a correction (`FixFor.RESTORED`, 7.14). A fix taken back can mark the typed word as left alone (`PersonalEngine.leaveAlone`, `SuffixChain.restoreTakenBack`).
- "A word of another enabled language" is asked with the word as typed and with a capital first letter (`SuffixChain.otherWords`); the English list holds `London` and `Claire` only with a capital, and `john`, `bill`, `mark` and `google` in small letters too.
- The pack is format 4 (7.14); the app ships its own.
- The spell checker has code of its own for a word with a single quote (`AndroidSpellCheckerSession`), and asks the engine through `SuffixChain.acceptsSpelling`.

**Approaches considered (2026-12-10).** First, which names:

| | A. A built-in list (chosen) | B. A, and names learned from the user |
|---|---|---|
| How | Well-known names come with the word data | A word written twice with a capital inside a sentence counts as a name from then on |
| Gain | Works from the first day | Reaches the names no list has |
| Cost | A name the list lacks is never helped | More to build; needs the user to write the capital |

The owner chose A: "A works better, because I won't do B anyway, so it would never learn." The owner does not type capitals for names.

Then, how it is built:

| | 1. Names in the engine's word data (chosen) | 2. A rule in the keyboard, at the space | 3. Counts from a text that kept its apostrophes |
|---|---|---|---|
| How | The pack gets the names as marked stems; their suffixes come from the by-sound chains | A names file beside the pack; a listed name followed by a valid chain gets its capital and apostrophe when the word ends | A second text collection, so that `Ankara'ya` is a counted form |
| Gain | The bar offers the forms; it combines with restored letters and with the typo search; it is measured in the terminal first | About one session less | The bar ranks a name's suffixes by what is really written |
| Cost | The pack is rebuilt in a new format; two halves | Nothing on the bar; apart from restoring and typo fixes; judged only by lists typed on the emulator | A new source and licence, a much larger build; the unclean list of names stays a problem |

The owner chose 1.

**The owner's decisions (2026-12-10).**

- The keyboard writes the capital and the apostrophe by itself for names typed in one piece.
- A built-in list of well-known names; no learning from the user's capitals.
- Names go into the engine's word data (approach 1).
- The removal of a typed apostrophe is fixed in this package, and a word that is also an ordinary word is left at the space and offered on the bar. Both were put to the owner with the baseline; the owner's answer was "this sounds great". The offer on the bar was then dropped by the builder ("Double words" below) and put to the owner again with this section; the owner agreed.
- Three guards were put to the owner with the approaches, and the owner then chose approach 1 without objecting to them: a name counts only if it is written often enough on its own in the text collection; a word that is also an ordinary word is never changed; and before the keyboard is touched the owner gets the most frequent names the rule would write, to strike the wrong ones.

**How it works (builder's calls).** Everything below is the builder's. The owner saw the main calls as a list with this section (a name alone gets its capital; the plural and word-building suffixes; words of English and Swedish; the "my" and "your" endings; the bar; what does not hold the fix back; the typed apostrophe; the switch for the typo search; the least count) and approved the section on 2026-12-10.

- **The list.** The model builder stops skipping names. A word of the text collection that Zemberek reads as a name alone, with no suffix, and as nothing else, whose letters are no word or form of the pack, and that is written at least a least number of times, becomes a name of the pack: its letters, its spelling from Zemberek's lexicon (`İstanbul`), and its count, summed over the lines that differ only by a capital. The least number starts at 50 and is set at the stop. A file in the repository holds the names struck by hand, each with its reason; the builder strikes the plain non-names it finds (`aber`, `naber`, `taki`), the owner the rest.
- **Double words.** A word that Zemberek reads as a name alone and also as something else (`can`, `tanrı`, `mine`), or whose letters are a word or form of the pack, is kept as a name of a second kind: read only behind a typed apostrophe (`can'ın` → `Can'ın`), never from joined letters, never offered on the bar, and with no least count, since its count is the ordinary word's. The first plan was to offer such a name on the bar; with one count for both readings that would put `Tanrı'm` on the bar for `tanrım` and `Han'ım` for `hanım`. `Ali`, `Deniz` and their like are not names for Zemberek at all and are not in the list. Whether a few double words should be treated as plain names is the owner's decision at the stop, on the list of measurement 1.
- **Which suffixes take the mark.** A name's forms come from the noun chains of its sound class. The builder marks each chain: with the mark (the first written suffix is a case ending, a possessive, or an ending of "to be": `Ankara'ya`, `Ayşe'nin`, `Ahmet'ti`, `Ankara'dır`, `Almanya'daki`); without it (the first written suffix is the plural or word-building: `Ahmetler`, `Ankaralı`, `Türkçe`, and whatever follows them); or not for names (the verb link of 7.5: no `Ankaraladım`). A chain that begins with "my" or "your" (`Ayşe'm`, `Julia'n`) takes the mark but is read only behind a typed apostrophe: joined, it is too often another word (`julian`, Swedish `annan`). Where the same letters are also a chain of the first kind, that one counts (`ahmetin`). Zemberek names the kind of each suffix; the mark itself is named by the pack.
- **Reading typed letters.** Beside every reading the engine has today: a listed name followed by a complete chain of its class, or by the start of one while the word is being typed. With an apostrophe typed, the letters before it must be a listed name and the letters after it a chain that takes the mark, or its start; anything else with an apostrophe gets no answer, as today.
- **At the space** the engine writes the name's spelling, the mark where the chain takes it, and the chain, when all of these hold:
  - The letters as typed, and as restored on a plain keyboard, are no word or form of the pack.
  - The letters as typed are no word of another enabled language, in small letters or with a capital, inside a Turkish sentence or not (`annan`).
  - No apostrophe was typed: the name is not a double word and the chain does not begin with "my" or "your".
  - The name is not a word of another enabled language in small letters. `bill`, `mark` and `google` are, so `billi` and `googleda` stay what package 5 made them, a foreign word with a Turkish ending; `london` is listed there only as `London`, so `londonda` → `London'da`. A name held back by this is offered on the bar.
  - The user has not taken this very word back (below).
  - HeliBoard's conditions for any correction: the setting, the field, a word reopened by the cursor, mostly capitals.
  - If the letters read as two names (`hayriye`: `Hayri'ye` or `Hayriye`), the more likely is written only when it leads by the margin of 7.14; otherwise the word stays and the bar offers both.
- **What does not hold it back.**
  - A correction of HeliBoard's own or a suggestion that continues the letters: HeliBoard's correction is what splits `türkiyede` today. The fix is written as a restore is (7.14).
  - That HeliBoard's Turkish list has the joined spelling (`ankaraya`): the list holds such spellings, and that says nothing about what was meant (the same finding as for `simdi` in 7.14). Measurement 6 lists what this costs.
  - That the user wrote the joined word before, or taught the name as a stem. Until this version nothing else could be written, so every phone in use has learned them. Only taking the fix back protects the typed word. Nothing is deleted from the table.
- **A typed apostrophe is kept.** No correction, HeliBoard's or the engine's, is written if it differs from the typed word only by a missing apostrophe, with or without a change of capitals. This holds for every word, listed name or not.
- **Capitals.** The written word takes the name's spelling. Capitals the user typed beyond that are kept, and a word typed mostly in capitals is not touched (HeliBoard's condition).
- **The bar.** Once the typed letters are a listed name, or a name and the start of a chain, its forms are ranked with whatever else those letters begin, by count; how a form's count is estimated from the name's count and its chain is left to the builder. While the letters are only the start of a name, the name is offered only if they begin nothing else the engine knows: the counts come from film subtitles, where `Sarah` is written more often than `sarhoş`, and the bar for ordinary words must not change. When the space will write a name, the bar shows it as it shows a fix, with the typed word beside it to keep.
- **Plain letters.** On a keyboard that lacks letters, the name and the chain are read through the restores of 7.14, before and after a typed apostrophe.
- **A wrong key.** Names join the typo search of 7.11 and 7.13 as candidates with their counts, under that search's rules without exception (the taps, the floor, the margin, HeliBoard's correction first). This is a switch: it stays off if measurement 4 shows it breaking more than a third of what it fixes, the bar of 7.13.
- **Taking back and learning.** One backspace right after the space puts the typed letters back and marks that word as left alone; removing it from the bar by a long press forgets the mark (7.14). A name form that stays is counted for the user like any written word; how the table holds a word with a mark is left to the builder, and a table written by 0.10.1 must still be read.
- **The spell checker** accepts what the rule writes: a listed name with its capital, alone or with a chain, with the mark where it belongs.
- **Speed.** Time per answer in the first half next to today's; time per key on the emulator against 0.10.1 in the second.

**Measurement (first half, in the terminal).** Counted by occurrences unless a list is named.

1. **The list.** How many names at least counts of 20, 50 and 200. The 300 most frequent names the rule would write, and the 50 most frequent double words (by the one count they share with the ordinary word), as files for the owner to read.
2. **Ordinary text.** Every word of the held-back text typed as it is on the Turkish layout: how many the space now changes, and the most frequent of them by name. The same for the words of the full list seen fewer than three times (the list of 7.10). And the simulated typist of 7.4 on the held-back text: the share of typing actions the bar saves, which must be what it is on `main`.
3. **Names typed joined.** The collection has no text with apostrophes, so two stand-ins: the joined name forms that the word list itself holds (6,231 words, 199,409 occurrences), with how many the rule writes and the 100 most frequent of what it writes, for reading; and every listed name with every chain of its class that takes the mark, typed joined: written right, written otherwise, left.
4. **With a finger.** The simulated finger of 7.11 on the Turkish layout: ordinary words with one wrong key that now come out as a name form, against the same run without names; and name forms with one wrong key: fixed right, fixed wrong, left.
5. **Plain letters.** Listed names and their forms typed on the US layout of 7.14: right, another word, left; and the held-back ordinary words typed plain that now come out as a name.
6. **The keyboard's lists.** The entries of HeliBoard's Turkish list that the rule would change, sorted by count, for the owner to read; how many listed names are words of its English list in small letters.
7. **The owner's recording, replayed.** How many words the space would write differently, split into a capital alone and a capital with the mark. Numbers only; the words are shown to the owner on request and outside the repository.
8. **Time per answer,** and the reports that must not change.

**The stop between the halves.** The owner gets one table from 2 to 5 and 7 and the lists of 1, 3 and 6, and decides: the least count; which names to strike; whether any double word should be treated as a plain name; whether a name alone gets its capital (goal 2) if the numbers show a cost; and whether names join the typo search.

**The keyboard half.**

- The app ships the new pack. `Suggest.kt` and `SpaceRule` get the new case and the rule that keeps a typed apostrophe; the revert marks the word; `acceptsSpelling` accepts the forms.
- The recording APK writes the new kind on its `engine` line; the reader and the bench read 0.11.0 and answer a session under the rule of its version.
- **Tests** in the style of `InputLogicTest`: a name written with its capital and mark, taken back, and then left alone; a name alone; a plural and a word-building suffix; a typed apostrophe kept, also where HeliBoard's list has the joined spelling; a typed apostrophe after a name in small letters; an ordinary word that reads as a name with a suffix; a double word left as typed, and given its capital behind a typed apostrophe; a chain that begins with "my" or "your", joined and behind a typed apostrophe; a name that is a word of English; a word of Swedish that reads as a name with a suffix; two name readings; the start of a name that also begins an ordinary word; a joined form the table already holds as the user's own word and a name already taught as a stem; a tap on a name's form and the chain after it; the same on a US layout with plain letters.
- **On the emulator.** The baseline list of this section, grown to about 150 made-up names, forms and short sentences, some of them English and Swedish, and kept in the repository, typed into 0.10.1 and into the new build: on the Turkish layout with English and Swedish added, and on a US layout. For both builds: right, another word, left; and every line 0.10.1 wrote right and the new build does not, by name and with its cause. Beside the list: the bar after `ankar`, after `Ankara` and after `Ankara'`; a tap and the chain after it; an undo; the red underline; and the time per key against 0.10.1.
- Version 0.11.0 (version code 17), notes in `docs/wp12-notes.md`, a changelog section, and a paragraph in the README.

**Built in two halves with a stop between,** as packages 6 to 9 were: the engine with the terminal measurement, then the keyboard. The package is number 12; package 11 (the store listing) is proposed and not started, and the two do not depend on each other.

**Left to the builder.** The names of the kind, the command and the fields. How the pack stores the names, their spellings, the mark and the kind of each chain (format 5; a pack of format 4 opens and has no names). How a name form's count is estimated. Whether a foreign name is tried with both vowel groups as a foreign stem is (7.5). How the table of learned words holds a name's forms. How the lists for the owner are written out, and where the struck names are kept. Test strategy beyond the lists above.

**Set in the engine half** (2026-12-10; results in `docs/wp12-notes.md`). No file of the app changed; the app's pack has no names yet.

- **Names.** The pack is format 5: after the plain letters it carries the mark and a list of names, each with its letters, its spelling, its count and its kind (plain, a double word, or a name that takes no mark). The chains are ordinary pack entries under two new sets of placeholders, one for chains read from joined letters (spelled with the mark or without it) and one for the chains read only behind a typed mark. The rule has the switches `names`, `nameMargin` (3), `namesInTypos` and `typoBeforeName`; the kind of change is `NAME`; `FixRule.NAMES` and `FixRule.PLAIN_NAMES` are today's two rules with names. The command is `cli names` (`names.sh`), and `replay --names` counts a recording.
- **How a form's count is estimated:** the name's count times the share of the chain among everything that follows a name of its sound class, the name alone included.
- **Changed against the text above.** A chain that begins with "their" is written without the mark, like the plural: the collection reads the letters of `türkleri` as "their", and after a name they are the plural with an ending. A name the lexicon spells with a circumflex that the text does not write is listed as the text writes it (`Hollanda`). Where the letters with letters restored are a word of the pack, no name is read or offered. A name that is another name with "-ce" or "-li" (`Türkçe`, `Afrikalı`) takes no mark where none is typed (`Türkçenin`); names that only look built are in `suffix-engine/names-with-mark.txt`, and a name that ends in the plural (`Alpler`) keeps the mark. The struck names are in `suffix-engine/names-struck.txt` (64).
- **Added: a clear typo fix before a name** (`typoBeforeName`, off). The measurement showed a wrong key in an ordinary word reading as a name (`tani` for `yani`) in 0.31% of the words typed with one wrong key; with the switch it is 0.03%, and names typed cleanly lose 0.1 points. The owner decides at the stop.
- **Added: the bar and the typo search.** Letters that are a word of another language keep that word and get the names in the bar. In a bar of guesses at other words the names stand first (the name with its forms, or the most frequent name the letters begin), behind a guess the space is going to write. Text that is a name as it is written, capital included, is no typo, except under `typoBeforeName`. In the typo search a name is held back by what holds it back as typed: letters left alone, a word of another language, a name that is such a word in small letters.
- **The numbers.** 9,279 names at a least count of 50 (11,394 at 20, 5,169 at 200) and 2,091 double words. Words of the pack are never read as names. Of the 214,452 words of the collection that the pack lacks, 6,139 are written as a name (6.0% of their occurrences). Of the names typed joined, by estimated use, 64.7% are written right, 0.1% otherwise, and 35.2% are left, 32.0% because the name is a word of English or Swedish in small letters. With names in the typo search, 54.9% of names typed with one wrong key are fixed right, and the switch breaks 1.0% of what it fixes. The bar's saving is 39.5090% against 39.5109%: a name's form takes a slot at 815 of 685,276 starts. In the owner's recording, 0 of 935 words would be written differently, with names alone and with both switches; the bench does not see words typed with a mark.
- **Left out.** Nothing of the keyboard: how a word with a mark is left alone or learned, the rule that keeps a typed mark against the keyboard's own correction, the spell checker. How common a small word of another language is in its list is not read.
- **Decided by the owner at the stop (2026-12-11), every point as recommended in `docs/wp12-notes.md`.** The least count stays at 50. Struck: `herne`, `internet`, and six words typed in plain letters that are also names. No double word becomes a plain name. A name alone gets its capital. The keyboard half turns on `namesInTypos` and `typoBeforeName`. A name that is a small word of another enabled language stays offered only; the keyboard half reads how common that word is in its list, so that a rare one no longer holds the name back, with a measurement of its own. The bar stays as built and is judged on the phone. `Osmanlı` takes no mark; a name that ends in the plural keeps it.

**Set in the keyboard half** (2026-12-11, version 0.11.0; results in `docs/wp12-notes.md`, "The keyboard half").

- **The rule.** Every keyboard asks under the rule with names (`FixRule.withNames`): `names`, `namesInTypos` and `typoBeforeName` are on. A recording of 0.11.0 or later is replayed under it.
- **The small-word number is 100** (of 255, the count of the word in its list). Below it a word of another enabled language in small letters no longer holds a name back. Measured on the development pack: names typed joined are written right 85.5% by estimated use (64.8% with any small word), otherwise 0.11%, left 14.4%.
- **A name's form in the table.** The table of learned words holds text with the mark in a map of its own: counted, offered first once written twice, forgotten, and left alone when its fix was taken back (joined letters, a capital before a typed mark, restored letters). Text with the mark that is a word of another language is no name. A bar entry that is no word of the pack and that the space would write as a name is dropped.
- **At the space** a name is written as a restored word is (7.14). A correction of the keyboard's own with fewer marks than were typed is none, for every word: wider than "differs only by a missing apostrophe" above, after the review (`merge'i` was still corrected to `merge`). Every keyboard asks whether a word is kept as typed with its reading.
- **A name alone that another enabled language's list holds with a capital** is left to the keyboard's own correction, as the rule above says for a word of another language: on the emulator `ankara`, `mehmet` and `mustafa` stay and `İstanbul`, `Paris` and `Berlin` are written, as in 0.10.1. Put to the owner as an open point.
- **The recording** has `name` on an engine line and `small` in its asked list; in the bench a name written with its mark is a kind of its own.
- **The app's pack** is format 5 with 8,170 plain names (9,271 before the strike below), 2,091 double words and 5,412 name chains; every line of an ordinary word is what it was.
- **On the emulator,** against 0.10.1: 169 of 169 lines as the list expects on the Turkish layout (0.10.1: 67), 32 of 32 on the US layout (0.10.1: 7), no line worse; on the data 0.10.1 leaves, 165 of 169.
- **On a keyboard without the Turkish keys** only a word with a wrong key comes before a name; letters restored to a word the user wrote do not (after the review).
- **Everyday words of English are no names** (found by the review, the owner's decision of 2026-12-11). A plain name whose letters the keyboard's English list (en-US) counts at least 100 in small letters and does not have with a capital is struck: 1,101 names (`With`, `Hotel`, `Review`), in `suffix-engine/names-struck.txt`; `Van` is kept by hand. The Swedish and the British list are not asked: they write names in small letters. Section 9 of the names report lists what the rule still finds. **A word and a name at once** (the owner's decision of 2026-12-11, built as 0.11.1 on 2026-12-14): 264 more names are common English words that the English list has with a capital too (`Bill`, `Jack`, but also `Good`, `House`), and its numbers do not tell the two apart. They are struck except 30 first names kept by hand, which are listed in `suffix-engine/names-struck.txt`; `Whit` is struck with them, because `white` would otherwise be read as `Whit'e` on a keyboard with Turkish only. **Known and not settled:** with Turkish as the only language, 8 of 11,160 common English words are still read as a listed name with an ending (`little` → `Litt'le`, `police` → `Police`); with English added, none is. Results in `docs/wp12-notes.md`, last section.
- **Not built:** names that take their endings against their last vowel (`Kemal'in`); a take-back of a fix behind a typed mark that also restored letters.

### 7.17 A digit hit for a letter in a word of another language, and an offer that can be seen (owner's decision, 2026-12-15)

**Intent.** Since 0.8.0 a digit of the number row hit for the letter under it is fixed at the space when the word is Turkish (`yapı5or` → `yapıyor`). The owner also writes English, and some Swedish, on the same keyboard, and there the same slip is left standing: they delete and retype. They called a fix for it "small and important" on 2026-12-10 and asked for it on 2026-12-15, after the third recording. The same recording showed that the offer of 0.8.0 (a typed word that may be a slip of a far more common word is shown on the bar, 7.13) never stood where it could be seen on the owner's phone; putting it there is part of this package.

**What 0.11.1 does today.**

- The engine reads a word with digits only towards the pack's language: `PersonalEngine.withDigits` looks for a Turkish word, a word of the user's or a form of a learned stem, and answers nothing in a sentence that is not known to be Turkish. HeliBoard's own correction never changes a word with a digit (`Suggest.kt`, the `hasDigits()` condition).
- The pieces a fix needs are there: the picture of the keys knows which letters lie under each digit and what the tap says for each (`KeyGrid.lettersUnder`, `TapModel`), the keyboard can ask the word lists of the other enabled languages whether letters are a word and how common it is (`SuffixChain.otherWords`, `mainDictionaryFrequency`), and the space writes an engine fix that leaves no digit in the word (`SpaceRule.mayWrite`).
- The offer is put third in the list the engine and HeliBoard share (`SuffixBar.withOffer`). After that `Suggest.kt` puts the typed word in front of the list, and under some conditions a second time behind it (a correction is pending, the typed word has a capital, or HeliBoard's setting that shows the typed word in the middle). The strip shows three words. Read from the code, not yet tried: with the typed word in the list twice the offer is the fourth word behind it and is not shown. The emulator check of 0.8.0 ran with that setting off.

**What the recordings show** (counts only; the owner's text is never quoted).

| Recording | Words | Digit slips in a sentence not read as Turkish | Fixed by the keyboard | Saved by a tap on the bar |
|---|---|---|---|---|
| 2026-12-10 | 446 | 8 | 0 | 0 |
| 2026-12-15 | 1,147 | 15 | 0 | 3 |

- In the third recording the Turkish fix wrote 7 words, of which the owner took 1 back. Two more words with a digit in English text were meant with it; both were touched in the upper part of the digit's key (0.46 and 0.80 key heights from its top), and each of the 15 slips at 1.05 or further down, below the key's lower edge. In the second recording 7 of the 8 slips were touched between 1.09 and 1.19, and one at 0.71.
- The offer was named on 14 lines of the second and third recording. HeliBoard itself had the word second in the list on 2. On the other 12 the offer was the fifth entry of the list. It stood at the end of a word 5 times and was never tapped; in 2 of the 4 hidden ones the owner then wrote the offered word by hand.

**Goals.**

1. **A digit hit for a letter in a word of another enabled language is fixed at the space:** `toge4her` → `together`, `myck3t` → `mycket` (on the Turkish layout `4` lies over `t` and `r`, `3` over `e` and `r`).
2. **A digit that was meant stays:** `mp3`, `win10`, `b2b`, `h264`, a number, a word with the digit touched in the middle of its key.
3. **One backspace** after the fix puts the typed letters back, and the same letters are then left alone.
4. **The offer of 7.13 is one of the three words the strip shows,** however the typed word is shown beside it.

**Non-goals.**

- A digit as the first character of a word (HeliBoard never makes it part of the word, 7.13).
- A word with a digit and a second mistake (`toge4jer`): the lists answer "is this a word", they are not searched for near words.
- A fix shown before the word is complete: while letters are still missing the lists have nothing to say, and the bar stays as today.
- Two-character words (`t5`): too short to tell from what was meant, as in 0.8.0.

**Anti-goals.**

- A wanted word with a digit is changed.
- Anything changes for a keyboard with Turkish as its only language, or for the Turkish fix of 0.8.0: the three recordings come out word for word as on the phone for every case this section does not name.

**Approaches.**

| | Approach | Trade-off |
|---|---|---|
| 1 | **Chosen.** Each digit is read as a letter under it, and the result is asked of the other languages' word lists, which the keyboard already holds | A few questions per word; the tap guard of 0.8.0 carries over; the bench can replay it with the same lists on the PC. Only a whole word is found |
| 2 | Let HeliBoard's own correction change a word with a digit | One condition less in `Suggest.kt`, but no look at where the digit was touched, so `win10` is at risk, and its corrector does not run on the PC, so the recordings could not judge it |
| 3 | English and Swedish word data inside the engine | The engine could search near words too, but the pack grows and repeats lists the keyboard already ships |

The owner approved approach 1 with the design below on 2026-12-15 ("package 13 sounds good").

**The design.**

- **When.** The typed text has letters and at least one digit, is at least as long as 0.8.0 asks, is no word of a list as it stands (`mp3`), and the reading of 0.8.0 towards the pack's language names nothing. The sentence's language does not matter: an English word in a Turkish sentence is read the same way.
- **The readings.** Every digit is replaced by a letter under it (at most two per digit), and only by a letter the tap speaks for as strongly as a fix at the start of a word needs (a support of 0.3, the builder's call; the bench also reports lower values): a digit touched in the middle of its key was meant. A reading counts if a list of another enabled language has it, in small letters or with a capital.
- **One reading counts:** it is the fix.
- **Two readings count** (`ca4`: `cat` and `car`): the tap decides when it speaks clearly for one letter; when it does not, the reading the lists count far higher is the fix. When neither decides, nothing is written and both stand on the bar. The two margins are the builder's, set on the bench.
- **At the space** the fix is written under the conditions of a fix for unknown letters (`SpaceRule`), with the sentence's language taken out of them for this kind. It leads the bar as a Turkish digit fix does. The word is written the way it was typed (a capital stays).
- **Taking back** works as for any engine fix. If 0.8.0 does not yet remember a taken-back digit word as left alone, this package adds that for both languages.
- **The offer.** It is placed so that it is among the three entries the strip shows in each of the cases above: typed word hidden, typed word in the middle, a correction pending, a typed capital. The builder first reproduces the hidden offer on the emulator with the strip set as on the owner's phone, then fixes it at the place the typed word is added.
- **The recording** says that a fix came from another language's list, keeps the questions asked for it like any other, names in the session line the setting that shows the typed word, and says on each bar line which entries the strip shows.
- **The bench** answers a session of 0.12.0 or later under the new rule and an older one under its own. It gets a row for the new kind and a count of words with a digit that the rule changes although the owner kept them. The rows other than `today` start from the rule of the session's keyboard (owed since 0.8.0; without it they count every digit fix and every name as broken).

**Proof, before the keyboard is touched.** The three recordings are replayed with the app's word lists. Reported: of the known digit slips outside Turkish sentences, how many come out as the owner meant, how many otherwise; how many kept words with a digit would be changed; and that every other word is written as before. The kind goes into the keyboard at 3 newly right for each newly broken and 5 newly right in all, the line of 7.13. Below it the owner decides.

**Tests and the emulator.** Engine tests with made-up words for each goal, non-goal and anti-goal; tests in the style of `InputLogicTest` and `SuggestTest` for the fix written and taken back and for the offer's place in each of its four cases. On the emulator (Turkish layout with English and Swedish, the number row shown, taps at exact pixels) a short list is typed on 0.11.1 and on the new build: the examples of goals 1 and 2 with the digit touched at its lower edge and in its middle, `ca4`, the Turkish `yapı5or`, a keyboard with Turkish alone, and one offer with the strip set each way.

**Version.** Package 13, version 0.12.0 (versionCode 20; 19 went to 0.11.2, which was built first), built in one piece: bench and engine first, then the keyboard, one independent review of the whole branch. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner has not spoken to them one by one): every enabled language other than the pack's is asked, not English and Swedish by name; the readings are tried in any sentence; the bar is unchanged until the word is complete; the recording's new fields.

**Set in the build** (2026-12-17; results in `docs/wp13-notes.md`).

- **The gate.** Over the three recordings the new kind, at a support of 0.3, gets 8 words newly right that the owner corrected by hand and changes 5 that they had left standing. The owner read those five with their sentences: all five were slips left standing, and the row writes the meant word for each. Counted so it is 13 newly right and none broken, and the keyboard part was built. Lower supports (0.05, 0.001) gain nothing and the lowest breaks one more word.
- **The numbers of the rule:** a digit is read as a letter under it when the tap speaks for the letter with at least 0.3 against the digit; of two words the taps do not tell apart, the one the lists count at least 30 points higher (of 255) is written; at most three digits in a word are read.
- **Where the rule starts on the keys.** A digit is written for a touch anywhere between its key and the letter's key below. On keys of the phone's proportions the tap speaks for the letter with 0.3 from about 1.05 key heights below the top of the digit's key, which is in that gap, and on the emulator the rule starts there. Most of the owner's recorded slips lie in the gap, a few on the lowest part of the key. A digit touched on its key stays (the bound below).
- **A Turkish word first, where the sentence is Turkish.** "When" above says the new reading is tried where the reading of 0.8.0 "names nothing". Built, as the plan has it: where that reading names no fix that is clear. The owner kept the build on 2026-12-17. A Turkish word it names without writing it (under the floor, or two within the margin) does not hold a clear word of another language back; the bench measured the rule this way. The reading of 0.8.0 is asked only in a sentence the keyboard takes for Turkish, as before. So `ca4` (`car` is a word of Turkish too) becomes `car` in a Turkish sentence wherever the `4` was touched low, and in an English sentence `car` or `cat` by the touch.
- **A digit touched on its own key is never read towards another language** (`FixRule.otherLanguageDepth`, 0.4 row gaps below the key's middle, about where the key ends). Added after the independent review: on wide, low keys (a phone held sideways) the lower part of a digit's key lies nearer to the letter's middle than to its own, and the tap's support alone read a digit pressed normally as a letter. On the three recordings and on the emulator's list the bound changes nothing. The reading of 0.8.0 towards Turkish has no such bound and is unchanged.
- **The capital of a fix from another language** is made by no language's rules in particular, so that `In4o` becomes `Into` and not `İnto`.
- **Taking back** leaves a digit word alone for both languages; 0.8.0 had not remembered it.
- **The offer** is moved to the last entry the strip shows, after the typed word is in the list; the middle stays the typed word or HeliBoard's correction. Seen hidden on the emulator before the change with "Always use middle suggestion" on, as read from the code.
- **The bench:** a row other than `today` is now a change to the rule of the session's keyboard. The proof blocks of the three recordings are word for word as before the package.
- **On the emulator,** 31 made-up lines on 0.11.2 and on the new build: with English and Swedish added 18 and 31 lines as expected, 13 differ; with Turkish alone the two builds do not differ.
- **Not from this package, and not changed:** at the first start after an install with cleared data HeliBoard can open a bundled word list before its copy to the device is complete; the keyboard then knows only part of the English list until it is started again (notes, "What went wrong on the way").

### 7.18 Settings that help from the first word (owner's decision, 2026-12-15)

**Intent.** A new user who installed Eklemeli and changed no setting saw nothing fixed and went back to their old keyboard. The owner asked on 2026-12-15 for the settings a fresh install starts with to be the most helpful ones. Much of what 0.5.0 to 0.11.1 added hangs on three of HeliBoard's switches that are off until someone finds them; the owner has all three on.

**What 0.11.1 does with untouched settings** (read from the code; the first step of the build tries it on an install that was never touched, which no earlier package did: every emulator run wrote its settings by file).

- **"More auto-correction" is off.** The space fixes a word only where the app's field asks for correction, or is a field of several lines that is no web, address or e-mail field and takes suggestions (`InputAttributes.mInputTypeShouldAutoCorrect`). Everywhere else the word stays as typed, and the engine's own fixes stay away with it (wrong key, digit, Turkish letters, names: `correctionOn` in `Suggest.kt`). Search fields and most one-line fields are of that kind.
- **"Always show suggestions" is off,** and its switch for web fields is on. Where the app asks for no suggestions the bar stays empty and no word is tracked, so nothing is offered and nothing is fixed (`SettingsValues.needsToLookupSuggestions`).
- **"Autospace after punctuation" is off.** All of 7.15 (a comma or a dot directly behind the word, its space on the screen at once) is for that setting on, so a fresh install has none of it.
- On already: auto-correction, suggestions, the suffix bar, automatic capitals, personalised suggestions. The strength of the correction ("modest") is not part of this package: no number says it should change.

**The change.** Four values in `Defaults.kt`, nothing else in the app:

| Setting | 0.11.1 | From this package |
|---|---|---|
| More auto-correction (`PREF_MORE_AUTO_CORRECTION`) | off | on |
| Always show suggestions (`PREF_ALWAYS_SHOW_SUGGESTIONS`) | off | on |
| Don't always show suggestions for web edit fields (`PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT`) | on | off |
| Autospace after punctuation (`PREF_AUTOSPACE_AFTER_PUNCTUATION`) | off | on |

The third line belongs to the second switch: with it the bar also shows in a browser's text fields, as on the owner's phone.

**An update.** A setting nobody touched is not stored, so it reads the new value: the update switches the three on for every phone where they were never touched, with no reinstall. A setting that was chosen, on or off, is stored and stays. The keyboard cannot tell "never looked at it" from "saw it and left it off"; for the second kind the changelog says where to switch it back (Settings, Text correction).

**What a field can still refuse.** These do not depend on the three switches and stay as they are:

- A password field shows no suggestions, tracks no word and is never corrected, in an app or on a web page.
- A field for a web address or an e-mail address is not corrected (HeliBoard's "URL detection" is off) and gets no automatic space. Its bar now shows words.
- A field that is no text field (numbers, a phone number, a date) has no bar.
- Incognito mode and a field that asks for no learning learn nothing.

**What changes besides the wanted.** A field that asked for no suggestions and is none of the above (a user name, a file name, many search fields) is now treated like any text field: the bar shows words, the space corrects, and a mark gets its space. Section 7.15 left such fields alone (`rapor.pdf` stayed `rapor.pdf`) because no word was tracked there; that reason is gone once the bar shows, so `rapor.pdf` typed in such a field is expected to come out as `rapor. pdf`, as it does today on a phone with the three switches on. One backspace after the dot takes the space back. HeliBoard marks "Always show suggestions" as "may cause issues" and names web fields as their most common place: an app that handles its text in its own way can misbehave when a word is underlined while it is typed. The owner's phone has run so since 2026-12-11 with no such report; the build tries a browser and a few fields of this kind on the emulator and writes down what it sees, and the size of this cost is put to the owner with those results before a release. Words typed in fields that ask for no correction now also count towards HeliBoard's personal dictionary, which skipped them (`DictionaryFacilitatorImpl`).

**Not in this package.** The first keyboard's languages: a fresh install takes the phone's languages, one keyboard each, so a phone that is not in Turkish starts without Turkish, and no language is added to another. That, and a short page at first start, is proposed as package 18. The strength of the correction. A switch of Eklemeli's own.

**Tests.** A unit test reads the settings as an untouched install has them, per kind of field (plain, no suggestions, web text, password, web address, e-mail address), and an update from 0.11.1 with the three switched off by hand keeps them off. The tests of 7.15 for a field without suggestions say which setting they stand for. On the emulator: an install that was never touched, on a phone in Turkish, typed before and after the change in a message field, a search field, a browser's address bar and a web page with a text, a user-name, an e-mail and a password field; and a short run with the phone in English and in Swedish.

**Version.** 0.11.2, version code 19.

**Set in the build** (2026-12-15; results in `docs/wp17-notes.md`).

- **An install that was never touched** stores two numbers and no setting, on a phone in Turkish shows the Turkish layout with the pack loaded and words on the bar, and stores nothing more while it is typed on.
- **On the emulator,** the same four lines in nine fields before and after: a wrong key is fixed at the space in 6 of the 6 fields that can be corrected (0.11.1: 2), a comma gets its space in 6 of 6 (0.11.1: 0), and the bar is empty only in the password field (0.11.1: also in the system settings' search). The browser's address bar, an e-mail box and a password box are the same in every line. The price is as written above, in 6 of 6: `rapor.pdf` comes out as `rapor. pdf`, also in a web page's user-name box, which 0.11.1 left alone in every line. A held backspace in a web text box deletes cleanly.
- **An update in place** from an untouched 0.11.1 switches the three on and stores nothing; from a 0.11.1 with the three stored as off they stay off.
- **A phone in English or Swedish** starts with that language's keyboard alone, and the three switches do the same there.
- **One change beyond the four values,** found by the run: with the mark's space on, the letter after a dot was made a capital as if the space were coming, also inside an address, where none is written (`ali@ornek.Com`). `InputLogic.getCurrentAutoCapsState` now counts the owed space only where it will be written. This was HeliBoard's behaviour with the setting on; the new default would have given it to everyone.
- **A web-address field** is kept free of automatic spaces by the input logic, not by its settings, and only while its text has no space in it (`InputLogicTest`, `noAutospaceInUrlField` and `autospace works in URL field when input isn't URL`): an address typed there stays as typed, a search of several words gets the mark's space. The sentence above about such a field holds for an address only.
- **Found by the independent review,** in `docs/wp17-notes.md`: what the new values reach beyond the list that was typed (learning in fields that asked for no suggestions, an e-mail address with a dot before its `@`, HeliBoard's guard for some of Firefox's web fields, "URL detection" set by hand).
- **Decided by the owner (2026-12-15), with the before and after in hand:** the price in fields that asked for no suggestions is accepted, and 0.11.2 goes out as it is.

### 7.19 A space after every tap, and fill words of the sentence's language (owner's decision, 2026-12-17)

**Intent.** Two things the owner sees every day. A word tapped on the bar sometimes gets no space, and the next word is then typed onto it and has to be taken apart by hand. And before a word the bar shows `to the bir` in almost every sentence, whatever its language. Both were raised on 2026-12-11 and counted on the recordings; the owner asked on 2026-12-17 which rule the recordings favour, having chosen 50% on 2026-11-27 "based on intuition", and took the answer: a space after every tap.

**What the recordings say about the space** (three recordings, 2,626 words, 259 taps on the bar; counted by scripts outside the repository that print numbers only).

- 151 taps followed the chain rule of goal 1 (a Turkish word, a fix, or any word in a Turkish sentence). 122 got the automatic space, 29 stayed open without one. The other 108 were HeliBoard's own picks, which this package does not touch.
- **The 29 without a space.** In 14 the next word was typed onto the tapped one: 8 were taken apart with backspaces, 2 by a tap on a two-word suggestion, 4 stayed in the text as one word. The other 15: a mark (5), the field was left (5), the space key (2), a backspace (2), a longer form tapped (1). A suffix typed by hand onto the open word: 0.
- **The 122 with a space.** Next came a letter of the next word (54), the field was left or the recording ended (29), a mark or Enter (23), a backspace (8), a longer form tapped (3), another word tapped (2), other (3). Of the 8 backspaces, 5 went on to delete the tapped word, 1 left the field and 2 typed letters; one of those two is a suffix typed by hand, the other cannot be read.
- 25 of the 29, and 126 of the 151, were whole words (a suggestion of HeliBoard's, a fix, or the typed word itself), not a step of the suffix chain.
- The simulation of work package 1 had "always" at 39.5% overall, the same as 50%, at 44.5% against 48.0% on words of 11 letters or more, and at 7.0 deleted spaces per 100 words against 1.2 (`docs/wp1-results.md`). Its typist types on by hand after a tap wherever that is cheaper. The owner did so once in 151 taps, perhaps twice.

**Approaches** (put to the owner on 2026-12-17 with the counts above).

1. **A space after every tap. Chosen.** On the recorded taps: no word stuck to a tapped one, and 3 or 4 single backspaces that a space is the reason for, against 1 or 2 today (the one or two suffixes typed by hand, which cost that backspace today as well, and the 2 open taps that were followed by a backspace).
2. *A space after every tap, except behind a form whose space was deleted before.* Differs from 1 in one or two forms: of the 8 deleted spaces only 1 or 2 were deleted to go on with the word. Not chosen: less predictable, for nothing measurable.
3. *Keep 50%, and put the space in afterwards once the letters typed since the tap fit no known word.* Of the 13 cases that can be followed, 2 are caught at the first letter, 5 by the second, 9 by the third, 10 by the fourth, and 3 never, because a suggestion still continued the letters. Not chosen: the text moves apart under the finger, and a third to a half still stick.
4. *Never a space* (the design before 2026-11-27): the 54 taps that were followed at once by the next word would each have needed a space by hand. Not considered further.

**The rule.** A tap that follows the chain rule writes the form and a space at once. Which taps follow the chain rule stays as in goal 1. The space is written where it is written today for a form of 50% or more, under the same conditions (`InputLogic.onPickSuffixContinuation`: HeliBoard's automatic spaces are on, the language has spaces, the text before the cursor does not look like a web or e-mail address). Where those conditions fail, the word stays open as today.

Everything behind the space is what package 3 built for the automatic space, and stays:

- a tap on a longer form of the same word replaces the form and its space, and gets its own space;
- a comma, a dot or Enter takes the space away, and 7.15 gives the mark its own;
- a space typed right after it is not doubled;
- one backspace removes the space and opens the word again with its continuations, and letters typed then go on with the word;
- a letter starts the next word.

```
type  ya                →  [ yap ]         [ yapı ]        [ yani ]
tap   yap               →  "yap "          [ yapacak ]     [ yapar ]       [ yaptım ]
tap   yapacak           →  "yapacak "      [ yapacaklar ]  [ yapacaktım ]  [ yapacaksın ]
type  b                 →  "yapacak b"     the next word has begun
```

**The bar behind the space (builder's call, for the owner to confirm).** Today it shows two longer forms and the best guess for the next word (section 8). That stays for a form at which the word ends at least half the time. Behind a form below that, which until now kept the word open, it shows three longer forms and the guess moves behind them: such a form usually goes on, and before a word the bar held the word that was then typed for 46 of 1,260 words in Turkish sentences. So the share of goal 1 keeps its formula (section 8, "The automatic space") and its 50%, and decides the third slot in place of the space. An automatic space deleted to go on with the word still lowers the share for that form; from now on that brings the third longer form, and no longer takes the space away. `SuffixChain.AUTO_SPACE_END_SHARE` and `endsWordAfter` get names that say so.

**A word opened again by that backspace (builder's call).** Since package 6 a wrong letter typed onto a tapped form that stayed open is fixed at the space (`gidiyor` and a typed `ız` give `gidiyoruz`), while a word the cursor went back into is never changed. With the space after every tap, the backspace is the only way to an open tapped form, so a word opened by a backspace on its automatic space counts as such a form and not as a word gone back into: its typed letters are fixed as before, and its tapped letters count as meant.

**The price.**

- Going on by hand after a tap costs a backspace first. Goal 1's "after `yapacak`, typing `l` narrows the bar" holds for a `yapacak` that was typed, and for a tapped one only after that backspace. A word of another language tapped in a Turkish sentence (`branch`) is continued by a tap when the bar has the form, and by a backspace and the letters when it does not.
- A tap on a word that was not wanted costs one backspace more than an open word would.
- A field that is left right after a tap keeps the space at its end (5 of the 29; already so for the 122). Enter takes it away.

**Fill words: what the recordings say.**

- In all three recordings the fill slots held two words: `the` (1,579 times) and `to` (724 times). They are the owner's two most used words; the third, `bir`, is a word of the pack. Cause: `SuffixChain.fillWords` takes `PersonalEngine.topWords`, the user's most used words of any language, ahead of the pack's common words.
- In sentences taken as Turkish, 758 of 1,260 bars before a word held one of the two. Over all sentences a fill word was the word then typed once in 2,362.
- The sentence's language as the keyboard has it today (`SuffixChain.sentenceIsInPackLanguage`, HeliBoard's current language) agreed with the next word in 670 of 714 cases where it said Turkish and the word belonged to one language only, and in 587 of 612 where it said another language.
- **What the rule below can give, at best:** with the fill slots holding the most written words of sentences of the same language, counted on the same recordings and so flattering, the word then typed stands among the three for 70 of 1,260 words in Turkish sentences in place of 46, and for 175 of 1,102 in place of 169 elsewhere. The owner tapped about one such word in twenty (12 of 225). This part changes what the bar looks like; it saves next to no typing. Guesses that follow the words before are package 14.

**Fill words: the rule.** Of the user's most used words, a fill slot shows only those that belong to the sentence's language:

- **In a sentence of the pack's language:** a word the pack knows, or a word that is in no dictionary of another enabled language (a name, a word of the user's own).
- **In a sentence of another language:** a word in the dictionaries of that language, or a word that neither the pack nor any enabled language's dictionary knows.
- A word of two languages (`ben`, `on`) shows in both.
- "The pack knows" is asked of the pack and the stems the user taught, not of HeliBoard's Turkish dictionaries: those answered yes for `the` and `to` on 56 of the 83 recorded lines where one of the two was the typed word. The dictionaries of the other languages are asked without the typing history (`DictionaryFacilitator.isWordOfDictionaries`), which holds every word ever typed in a sentence taken as that language.
- The pack's most frequent words follow in a sentence of the pack's language, as today, and are left out elsewhere, as today (section 8, "Fill words"). In a sentence of another language a slot can so stay empty where it showed a word of the wrong language.
- The sentence's language is taken as the rest of the keyboard takes it. Making it better is package 16.

**Not in this package.**

- No capital after a number and a dot (`3. kat`): 0 cases in three recordings, and a sentence that ends in a number would lose its capital.
- A setting for the space. The owner's rule is the only one.
- A pick of HeliBoard's own (an English or Swedish word in a sentence of that language): its space still comes with the next letter.
- Next-word guesses from a model (package 14), the sentence's language (16), a field that declares no type.

**Left to the builder.** Whether the filter over the most used words is kept between bars or asked each time (up to 32 words, a few dictionary questions each). What the recording's session line writes for the share of goal 1, which no reader uses (`RecordingLines`, `autoSpaceShare`); a `pick` line keeps `open` and `autoSpace` as they are. The new names.

**Tests.**

- First step of the build, before any change: the pack does not know `the` and `to` and knows `bir`, in a unit test on the shipped pack. If it knows one of them, the rule's first line needs another test of "belongs to the pack's language", and the owner hears of it.
- `InputLogicTest`: a tap on a form below 50% writes the form and a space; then a longer form tapped replaces both; a comma sits behind the word and gets its space; a backspace opens the word and a letter goes on with it; a letter without the backspace starts the next word; the next word typed after such a tap is written apart (the 14 cases); in an address field the word stays open. The tests that expect an open word after a tap are rewritten, not deleted.
- `SuffixBarTest`: three longer forms behind a form below 50%, two and a guess from 50%.
- `SuffixChainTest`: fill words with a table that holds `the`, `to`, `bir`, a word of two languages and a name, in a sentence of the pack's language and in an English one.
- The bench (`suffix-engine/replay.sh`) on the three recordings before and after: the engine is not touched, so every line it reads must come out the same.
- On the emulator against 0.12.1, Turkish with English and Swedish, with HeliBoard's "typed word in the middle" as on the owner's phone: a tap on a short stem and the next word typed at once; the chain `ya`, `yap`, `yapacak`, `yapacaklar` by taps alone; a tap, a backspace and a suffix typed by hand; a tap and a comma; a tap and Enter; a tapped fix; a tap in a browser's address bar; the bar before a word in a Turkish and in an English sentence, with `the` and `to` taught first.

**Version.** 0.13.0, version code 22. The README's two sentences about the open word and the remembered space are rewritten with it, and the changelog says that a suffix typed by hand after a tap now needs a backspace first.

**Set in the build (2026-12-17).**

- **The pack does not know `the` and `to`** and knows `bir` (`ShippedPackTest`, run before any change), so the rule's first line stands as written.
- **Names.** `SuffixChain.USUALLY_ENDS_SHARE` and `usuallyEndsAfter`; `SuffixBar.afterAutomaticSpace` takes `usuallyEnds`.
- **The recording's session line** writes `autoSpaceShare` as 0 from 0.13.0. A `pick` line of a tap that follows the chain rule has `autoSpace` true wherever the space was written.
- **The filter over the most used words is asked each time,** most used first, and only until enough words are found. A walk of all 32 took 0.7 ms in a unit test with stand-in dictionaries, under the 2 ms set for keeping a list between bars.
- **The word opened by a backspace** is marked in `handleBackspaceEvent`, when the word composing after the backspace is the tapped form. In a field where words are not marked again (7.10's fields that take the mark off) nothing is composing and nothing is marked.
- **The bench** gives the same report before and after, its timings aside.
- **The share is asked before the tap is counted.** The tapped form is learned as one more use that ended there; asked after that, a form just under one half, or one whose space was deleted once, showed two longer forms and a guess again. Found on the emulator, fixed, and held by a test.
- **No space in front of a space or a mark.** A word tapped in the middle of a text, with a space or a mark already behind the cursor, stays open and gets no space of its own. The section did not speak of this case; 0.12 wrote a second space there behind a form of 50% or more. Found by the review.
- **Asked for after the space is gone,** the bar behind a tap's space is the guesses as they came: they arrive on another thread and can be late. Found by the review.
- **Two spaces after a tap make no dot,** as 7.15 has it for a typed space behind a space the keyboard wrote. Now true behind every tap. The owner decided on 2026-12-17 that the first typed space after a tap shall count as the first of two; that is version 0.13.1 (`CHANGELOG.md`), built and released on 2026-12-18.
- **A browser's address bar** gets the space behind a tapped word that does not look like an address, as 0.12 already wrote it there behind a form of 50% or more. The plan had expected no space in that field.
- **Words of both languages.** The pack has `is`, `in` and `on` as Turkish words, so by the rule these English words still show before a word in a Turkish sentence once they are among the most used. Not changed in this package; the owner decided on 2026-12-17 to take it up with package 16, the sentence's language.
- **On the emulator** against 0.12, same keys on both: `Yap bugün` where 0.12 wrote `Yapbugün`, `Yapacak bugün` for a tapped fix where 0.12 wrote `Yapacakbugün`, the chain by three taps, comma and Enter as before, `Geliyor um` for an ending typed without the backspace. Before a word in a Turkish sentence `geldim · dedim · bir` where 0.12 showed `to · the · dedim` (`docs/wp19-notes.md`).

### 7.20 Letters that are no word, and the keyboard's own first suggestion (owner's decision, 2026-12-21)

**Intent.** The owner writes English on the same keyboard and compared one English sentence on Eklemeli and on SwiftKey on 2026-12-21: SwiftKey needed no correction by hand, Eklemeli needed some, and they were slower for it. Their words for what they want: letters that are no word should go to the likeliest common word, also when several keys of a short word are wrong, "unless I'm writing something very random such as a product key". The typo rules of 7.11 and 7.13 look for words of the pack's language only; in an English sentence HeliBoard's own correction is alone, apart from the digit reading of 7.17.

**What 0.13.1 does today.**

- For every typed word HeliBoard makes a list of suggestions, best first, and writes the first at the space when its score for it clears a line the user can set (`Suggest.shouldBeAutoCorrected`, "Auto-correction confidence"). A word with a digit is never corrected by it (`hasDigits()`).
- The engine's fixes are words of the pack's language, the user's own words and forms of learned stems (`PersonalEngine.corrected`), and, for a digit, a whole word of another language's list (7.17). A word with a digit and a second mistake is a non-goal of 7.17.
- The pieces a decision needs are there: where each letter was touched and what the touch says for the keys around it (`TouchPoints`, `Meant.at`, `Meant.digitDepth`), how common a word is in the lists of the other enabled languages (`SuffixChain.otherWordCounts`, 0 to 255), whether typed letters are a word of any list or of the user's, and the conditions under which the space may write an engine fix (`SpaceRule.mayWrite`).

**What the recordings show.** Counted on 2026-12-21 by a sketch in a script outside the repository, not by the bench; counts only, the owner's text is never quoted. The four recordings (2026-12-06 to 2026-12-21), every app, sentences the keyboard did not take for Turkish: 2,185 words of two or more characters.

| After the space, fixed by hand as a typo | Words |
|---|---|
| The typed letters are no word of any list | 34 (17 with a digit; 30 typed before 0.12) |
| The typed letters are a word of some list | 47 (15 a word of English; 32 a word only of Swedish, Turkish or the owner's) |
| A change by HeliBoard that was wrong | 13 |
| In all | 94 (4.3%) |

- For 22 of the 34 the word that was meant stood first among the other words on the bar. HeliBoard did not write it: the word had a digit, or the score was under its line.
- Letters that are no word and were left and kept: 58 (43 letters only, 15 with a digit). A kept string can be a slip left standing; in 7.17 all five such digit strings were.
- A sketch of this section's rule (the first other word on the bar is written when touch and count speak for it) got 13 to 17 of the 34 right and 2 wrong, and changed 2 to 4 of the 43 kept letter strings and 9 to 12 of the 15 kept digit strings, depending on its floor. A search of the English list by the engine itself got 12 to 16 right, and every word it put first was also first on the bar.
- 12 of the 34 are reached by neither: the meant word is first on no list.

**Goals.**

1. **Letters that are no word are written as HeliBoard's first suggestion at the space, when the touches and how common the word is speak for it:** `wjst` → `what`, `toge4jer` → `together` (made-up examples; `j` lies beside `h`, `s` beside `a`, `4` over `t`).
2. **A string that was meant stays:** a product key, a user name, a name no list has, an abbreviation, a word the touches do not speak for.
3. **One backspace** after the fix puts the typed letters back, and the same letters are then left alone.
4. **The bench says before the keyboard is touched** what the rule would have done in the four recordings, and counts what package 16 needs (below).

**Non-goals.**

- Typed letters that are a word of some list (the 47): whether such a word was meant turns on the words before and on the sentence's language (packages 14 and 16).
- A wrong change by HeliBoard (the 13): its own corrections are untouched.
- A meant word that is not HeliBoard's first suggestion. The engine does not search the other languages' lists.
- A sentence the keyboard takes for Turkish, by the words before or by the bar's language: there the rules of 7.11 to 7.17 stand alone. The first word of a Turkish sentence is protected by the second of the two.
- Learning the owner's own scatter of touches (7.13 measured no gain).

**Anti-goals.**

- A string that was meant is changed, more often than the gate allows.
- Anything changes for a keyboard with Turkish as its only language, for a word HeliBoard corrects itself, or for a word the engine fixes today: the four recordings come out word for word as on the phone for every case this section does not name.
- Typing gets slower: the test looks at one word.

**Approaches.**

| | Approach | Trade-off |
|---|---|---|
| A | **Chosen.** HeliBoard's own first suggestion, tested by the engine with the touches and the word's count | No new word data on the phone; HeliBoard's search already looks at the words before; the bench can replay it, because a recording holds the bar. Reaches only a word HeliBoard puts first (22 of 34) |
| B | The engine searches the other languages' lists itself, as it does the pack | Independent of HeliBoard's order, and in the sketch no further: each word it found was first on the bar too. The lists would have to be loaded into the engine on the phone (memory, start-up time, a reader of HeliBoard's dictionary format) |
| C | Lower HeliBoard's confidence line and lift its ban on digits | The smallest change, but its scores are in no recording, so nothing can be proven before it is built, and it acts on Turkish sentences as well |

The owner chose the scope (strings that are no word; the words of another list are only counted) and approach A on 2026-12-21.

**The design.**

- **When.** The space, or another separator, ends a typed word of at least three characters, letters or letters and digits, and all of these hold: the letters are no word of any list of an enabled language, as typed or with a capital; the engine knows nothing for them (no word of the pack, of the user's, no form of a learned stem, no name) and they were not taken back before; neither HeliBoard nor the engine has a correction it will write; and nothing says the sentence is in the pack's language, neither the words before (`packSentence`, 7.11) nor the language the bar goes by (`sentenceIsInPackLanguage`, the test of 7.17). In the sketch every word the rule wrote lay where both say so; where only the bar's language was Turkish it wrote nothing in 26 cases.
- **What 7.17 leaves, stays.** Letters with a digit that 7.17 reads as two words without deciding between them (`hea4`) are not written by this rule either: both stay on the bar, as the owner approved on 2026-12-15. This rule adds only the word with a digit and a second mistake.
- **The candidate** is the first suggestion of HeliBoard's list that is not the typed word, the one HeliBoard's own decision looks at. It must be a word of a list of an enabled language other than the pack's.
- **The test.** The engine is asked how strongly the touches speak for reading the typed letters as that word (a new question of `PersonalEngine`, beside `corrected`). A letter typed as itself costs nothing. A different letter counts with what its touch says for that letter's key (`Meant.at`): a key beside it, or for a digit a letter under it, and a digit only under the two conditions of 7.17 (its touch speaks for the letter with at least 0.3, and it was touched below its own key). One letter too many or one missing counts with the numbers the bench's `length` rows use. An apostrophe the word has and the typist left out costs nothing; capitals do not count. A word that cannot be read this way from the typed letters is no fix.
- **The decision.** The support of that reading and the count of the word together must clear a floor: a common word needs less from the touches than a rare one. How a point of the count is weighed against the support, the floor, and how many letters may differ are the builder's, set on the bench (the sketch: a factor of 1.08 for each point, a floor between 60 and 120, two wrong letters up to three typed and three from four).
- **At the space** the fix is written under the conditions of a fix for unknown letters (`SpaceRule`): correction is on, a word is being typed and was not reopened, not mostly capitals, no quote at its end, no suggestion continues the typed letters. A word with a digit is written only as a word without one. The word keeps a typed capital, made by no language's rules in particular (as in 7.17).
- **The bar** shows the word the space will write the way it shows a correction of HeliBoard's, and the typed letters stay within reach.
- **Taking back** works as for any engine fix. The letters taken back are then left alone by this rule, from the first time (the mark of 7.17, for a string without a digit too).
- **The recording** says for such a word which suggestion was tested, its support and count, and whether the space will write it; the word's line names this rule as the one that wrote it.
- **The bench** answers a session of 0.14.0 or later under the new rule and an older one under its own. It takes the candidate from the recorded bar (the first word of HeliBoard's on the last bar line of the word) and the count from the app's lists. A bar line holds the first six entries of the merged list, so a line can lack HeliBoard's first word where the engine had entries of its own; such a word is undecidable, and the share of undecidable words is reported before any other number. In the sketch it was none of the 108 strings the rule could act on (the 34 typos, the 58 kept and 16 reworded): the engine knows nothing for such letters and HeliBoard's first word stood right behind the typed one. From 0.14.0 the recording names the candidate itself. New rows: the rule at several floors; with a second suggestion that must lie clearly behind; from two characters; where the bar's language is the pack's; in any sentence; without the condition about a continuing suggestion. One more row changes no rule of the keyboard and is there for package 16: typed letters that are a word of one language's list, with a first suggestion from another language's list that is counted at least 30 points higher and passes the test.

**Proof, before the keyboard is touched.** The four recordings are replayed with the app's word lists. Every row of this section is counted against the rule of 0.13.1 on every session, not against the rule of the session's keyboard, so that a digit slip 0.12.0 fixes already is no gain of this rule. Reported: newly right and newly broken words in all, for letters only and for strings with a digit; the kept strings that are changed; and that every other word is written as before. The numbers of the rule are set on about half of the sessions and reported on the other half, and the other way round (7.13, the bench's `--half`); the rule keeps the numbers that hold on both. It goes into the keyboard at 3 newly right for each newly broken and 5 newly right in all, the line of 7.13 and 7.17, counted over all sessions with those numbers, and only if neither half by itself has more newly broken than newly right. The cases are few (34 typos, 30 of them from before 0.12): if a half decides fewer than five words, the builder says so and the owner decides. Where the line turns on kept strings that may be slips left standing, the owner reads them, with what the rule would write, in a file outside the repository, as in 7.17. Below the line the owner decides.

**Tests and the emulator.** Engine tests with made-up words for each goal, non-goal and anti-goal; tests in the style of `InputLogicTest` and `SuggestTest` for the fix written and taken back, the string left alone afterwards, a word HeliBoard corrects itself, a sentence of the pack's language, and a keyboard with Turkish alone. On the emulator (Turkish layout with English and Swedish, the number row shown, taps at exact pixels) a short list is typed on 0.13.1 and on the new build: the examples of goal 1 touched towards the meant key and in the middle of the wrong one, a random string, a string with a digit and a second mistake, a fix taken back and typed again, the same lines with Turkish alone.

**Version.** Package 21, version 0.14.0 (version code 24), built in one piece: bench and engine first, then the keyboard, one independent review of the whole branch. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner has not spoken to them one by one): the rule stays out of a sentence the keyboard takes for Turkish, by either of its two tests; from three characters; the candidate must be a word of a language other than the pack's; a string taken back once is left alone for good; the conditions about a continuing suggestion and a reopened word carry over from 7.13; the gate is counted against 0.13.1, with numbers set on one half of the sessions and read on the other; a word whose bar line lacks HeliBoard's first word is undecidable; the row for package 16.

**Set in the build** (2026-12-21; results in `docs/wp21-notes.md`).

- **The numbers.** The score is the word's count plus the logarithm of the support to the base 1.08 (`FixRule.suggestionPoint`), and the floor is 0 (`FixRule.suggestionFloor`); from three characters (`suggestionShortest`); the second suggestion is not looked at (`suggestionAhead` 0). At this floor one wrong key touched in the middle of its own key is read as its neighbour only for a word counted above about 104 of 255. A missing letter costs about 51 points and a letter too many about 39, with no touch needed: a string that was meant and lies that close to a common word is changed once, and one backspace puts it back. The plan's sentence that a string touched in the middle of its keys stays holds for two wrong keys, not for one.
- **The gate.** As the bench counts, floor 0 gives 15 words newly right for 5 kept strings changed over the four recordings, exactly three for one. The owner read the five kept strings on 2026-12-21: each was a slip left standing, for four of them the rule's word was the meant one. With that reading the count is 19 newly right and none broken. The floor was set after the reading; the five are the same strings down to a floor of -80.
- **A key beside is read only from a touch.** A letter without a touch point (text typed by a program, a key of a hardware keyboard) is not read as its neighbour by this rule (`Meant.hasTouch`). Missing and extra letters are read as before.
- **Names.** `FirstSuggestion.asks` and `.writes` in the engine; `SuffixChain.suggestionFix`, `SuffixBar.suggestionFix` and the engine block of `Suggest.kt` in the keyboard. The rule is part of the keyboard's `FixRule` (`withFirstSuggestion`) wherever a language other than the pack's is enabled.
- **The recording's `engine` line** ends with `suggestion`: null where the rule was not asked, else the word, its support, its count and whether the space writes it. A word line says `"by":"suggestion"`. The bench takes the candidate and its count from that line where it is there, and counts a session of 0.14.0 as not reproduced where its own decision differs from the line's.
- **A word typed with the capital `I` of the Turkish keys** is asked of the other languages' lists letter by letter as well (`Its` is `ıts` in small letters by Turkish rules, which no list has). Found by the review; before the fix the rule could write `It's` for `Its`.
- **A line of 0.14.0 that names no suggestion** says the rule was not asked. Under the rule of that session the bench then does not ask it either; it used to ask the bar's first word and count the keyboard's own corrections as not reproduced. The reader counts a word the rule wrote among the fixes written. Both found by the review.
- **On the emulator** HeliBoard's own correction already writes most single slips in letters alone; the rule's lines there are letters with a digit and letters touched a little towards the meant key. A digit too many is not dropped. Where the bar goes by Turkish and the letters hold a digit, 7.17's rule can already act, on 0.13.1 as well.
- **At the space the keyboard waits 0.2 seconds** for a suggestion still being worked out (`GET_SUGGESTED_WORDS_TIMEOUT`; half a second in a debug build), as for every correction. An answer that comes later leaves the letters as typed.

### 7.21 The next word from the word before (owner's decision, 2026-12-22)

**Intent.** The owner on 2026-12-15: the bar "never tries to guess my next word. Swiftkey was great about it, maybe they are using something more advanced than lists, but if thats the case we should upgrade as well." Today the bar before a word holds HeliBoard's own guesses and then fill words (7.9, 7.19), and while a word is typed nothing of Eklemeli's looks at the word before. On 2026-12-22 the owner chose: guesses from the word before both before the first letter and while a word is typed; word pairs counted from text now, with a neural model measured beside them for comparison; guesses that get better with use; and Turkish with whole words, as measured.

**What 0.14.1 does today.**

- **Before a word** (`Suggest.getNextWordSuggestions`, then `SuffixBar.fill`): HeliBoard's guesses come first. They have two sources that a recording cannot tell apart: the pairs HeliBoard has learned from the user's typing, in every language, and a list of pairs inside its English dictionary (from 2014; the Turkish and Swedish dictionaries have none). Free places take fill words: the user's most used words of the sentence's language, then the pack's most common words.
- **While a word is typed** the bar holds the engine's continuations for a word of the pack's language (7.3) and HeliBoard's suggestions for the others. HeliBoard's own search weighs the word before with the same two sources; the engine does not look at it (`PersonalEngine.suggest` takes the typed letters).
- **Behind a tapped form** the bar shows longer forms and one guess for the next word (7.19).

**What the recordings say.** Counted on 2026-12-21 and 2026-12-22 by scripts outside the repository, not by the bench; counts only. Unit: a place where a word begins, in the four recordings (2026-12-06 to 2026-12-21): 3,164 kept words (528 words taken back by backspace and 63 that are not letters are left out). "Right" = the word then written stood among the three on the bar. The language of a place is taken with hindsight (the word, two before, two after); taken from the words before only it is the same for 3,106 of the 3,164. Two text collections were counted: film subtitles (OpenSubtitles 2018, the first 150 million words of each language) and Tatoeba sentences (Turkish 3.7 million words, English 15.8 million, Swedish 0.3 million).

| Right among the three | Places | Today | With pairs from subtitles | With pairs from Tatoeba |
|---|---|---|---|---|
| Before the first letter, pairs alone | 3,164 | 343 (10.8%) | 431 (13.6%) | 404 (12.8%) |
| Before the first letter, today's first two and the best pair | 3,164 | 343 (10.8%) | 498 (15.7%) | 479 (15.1%) |
| The same, Turkish sentences | 1,475 | 54 (3.7%) | 120 (8.1%) | 103 (7.0%) |
| The same, English sentences | 1,533 | 274 (17.9%) | 352 (23.0%) | 353 (23.0%) |
| After one letter, today's first and the best pair | 1,615 | 365 (22.6%) | 499 (30.9%) | 456 (28.2%) |
| The same, Turkish sentences | 774 | 108 (14.0%) | 182 (23.5%) | 146 (18.9%) |
| The same, English sentences | 776 | 241 (31.1%) | 297 (38.3%) | 290 (37.4%) |
| After two letters, the best pair and today's first | 1,431 | 509 (35.6%) | 610 (42.6%) | 596 (41.6%) |

- The rows "after one letter" and "after two letters" count only words typed straight through with a bar on screen at that moment, and give the pairs as many places as today's bar had for longer words (usually two; the third holds the typed letters).
- Two and three words before add about one point. Pairs seen fewer than 20 times in 150 million words add nothing.
- A table of all pairs seen 20 times or more is small: Turkish 690 thousand pairs (about 3.2 MB before compression), English 476 thousand (1.6 MB), Swedish 400 thousand (1.4 MB).
- Pairs learned from the owner's own 3,000 recorded words add nothing on top of a collection yet. HeliBoard's guesses and the pairs are right for partly different words (right by either one before the first letter: 599 of 3,164), which is why they share the bar.
- With one place only, as behind a tapped form: the best pair is right for 243 (7.7%), today's first guess for 178 (5.6%).
- The words that are guessed right are short (Turkish 3.3 letters, English 2.5), and the owner tapped 29 of the 340 that today's bar had right. This package changes how often the bar is right; how much typing that saves depends on taps, and the next recording is the first look at that.
- Swedish has 156 places, too few to judge by itself.

**Goals.**

1. **Before a word the bar shows a word that often follows the word before,** in the sentence's language, from the first day: `teşekkür` → `ederim`, `thank` → `you` (made-up examples).
2. **While a word is typed, one place can hold the word that the word before and the typed letters point to:** after `çok`, the letter `g` shows `güzel` beside the chain's own first entry.
3. **What the user writes often keeps its place:** HeliBoard's learned guesses stand before the table's.
4. **A guess is only shown.** The space never writes it, and no correction, fix or offer loses its place to it.
5. **The bench says before the keyboard is touched** how often the new bar would have been right in the recordings, with the real table and the real rule.

**Non-goals.**

- A neural model on the phone. One is measured on the PC beside this package (below); if it is clearly ahead, it is a package of its own.
- More than one word before (about one point).
- Guessing a Turkish stem and leaving the suffixes to the chain. The owner accepted Turkish as measured on 2026-12-22.
- Pairs learned into Eklemeli's own table. HeliBoard's history learns them today, and the recordings show no gain from more at this amount of typing.
- The sentence's language itself (package 16) and suffix forms that fit the sentence (package 15).
- A table for other languages than Turkish, English and Swedish. The builder tool takes any language's text; a table can be added later.
- Typed letters with a mistake, or plain letters for Turkish ones (7.14): the guess must start with the letters as typed.

**Anti-goals.**

- A guess takes the place of HeliBoard's correction, of an engine fix or of an offer (7.13, 7.17, 7.20), or changes what the space writes.
- Typing gets slower: asking the table costs less than a millisecond per key, and the table is loaded away from the typing thread.
- A name or a word HeliBoard holds back as offensive shows up as a guess.
- The app grows by more than 8 MB.
- With the suffix bar switched off the bar differs from stock HeliBoard (7.3).

**Approaches.**

| | Approach | Trade-off |
|---|---|---|
| A | **Chosen.** Eklemeli's own table of word pairs, one file per language beside the pack, read by the engine | The same code for Turkish, English and Swedish, before the first letter and while typing; the rule that shares the three places is ours; the bench can replay the recordings through the real code. New data files and a new builder tool |
| B | HeliBoard dictionaries that carry next-word data (ready-made ones exist for the three languages, built from Leipzig text) | Little new code before the first letter. But it replaces the Turkish dictionary that the fixes of 7.10 to 7.20 ask what a word is, with a list of 1.4 million web words; the sharing of the places is HeliBoard's; the bench cannot replay it; and Turkish while typing stays as it is, because that bar is the engine's |
| C | A neural model on the phone | Not measurable or buildable today on the phone side; measured on the PC as a ceiling |

The owner chose approach A on 2026-12-22.

**The design.**

- **The table.** One file per language in `assets/suffixchain/`, built on the PC by a new tool of the model builder from a text of one sentence per line. For every word, and for the start of a sentence, it holds the words that most often follow, with how often: pairs seen at least a set number of times, at most a set number per word (the builder sets both on the bench; the counts above used 20 in 150 million words, and at most 100 next words per word costs about a third of the size). Words are counted in small letters by the language's rules, and a word that is kept although the text writes it with a capital (below) is stored with it. The engine (plain Kotlin, no Android) reads it and answers two questions: the most frequent words after a given word, and the same for words that start with given letters.
- **Which text.** The subtitle text that the pack's word counts also come from (OpenSubtitles 2018 as published by OPUS), the first 150 million words of each language, as in the measurement. Tatoeba sentences were measured beside it: English is the same from either, Turkish gets about three quarters of the gain before the first letter and about half after one letter. `suffix-engine/DATA-SOURCES.md` names the source and the credit it asks for, and the table can be rebuilt from another text without a change to the code.
- **What is never a guess.** A word that the text writes with a capital inside a sentence more often than not (a name; Tatoeba's sentences are full of `Tom` and `Mary`), except the few words a language always writes so, which the builder tool lists per language and which are shown with their capital (English `I`, `I'm`, `I'll`, `I've`, `I'd`; `I` is among the most frequent next words of English); a word HeliBoard holds back as offensive under its own setting; a word that neither the pack nor a list of an enabled language has; the word before itself.
- **The word before** is the last word in front of the cursor in the same sentence, also across a comma, a colon, a semicolon, a quote or a bracket: the measurement counted pairs that way, and the builder tool does. A dot, a question mark, an exclamation mark, a line break or the start of the field ends the sentence, and the table then answers for the start of a sentence. HeliBoard's own word before stops at every such mark (`NgramContextUtils`), so behind a comma it has no guesses of its own; the keyboard reads the word for the table from the text before the cursor itself, and HeliBoard's part stays as it is.
- **Which table.** That of the sentence's language as the bar takes it today (7.19: `sentenceIsInPackLanguage`, otherwise HeliBoard's current language). Where that table has nothing behind the word before, the table of another enabled language that has that word answers: the word before says more about the next word than the count of the sentence so far.
- **Before a word.** HeliBoard's first two guesses, then the table's best guess that is not among them, then what is left of the two lists, then fill words as today. At the start of a sentence or a field the table answers with the words that most often start a sentence. A guess gets the capital the place asks for, as fill words do.
- **Behind a tapped form** the one place for a guess (7.19) takes the table's best word behind that form, and HeliBoard's first guess where the table has none.
- **While a word is typed.** The table is asked for words behind the word before that start with the typed letters and are longer than them. Before the table is asked, HeliBoard's own next-word guesses for this word before (the list the bar showed before the first letter, which `Suggest` keeps) are searched for a word that starts with the typed letters: a pair the user has typed before comes first here too, in every language. Today a learned pair of the pack's language never reaches the bar while a word is typed, because the engine's entries fill it (`SuffixBar.merge`). The word found, from HeliBoard's guesses or else from the table, takes one of the places for longer words, beside today's first entry; where it is already on the bar nothing changes. HeliBoard's correction, an engine fix and an offer keep their places, and the guess is shown only if a place is left. The two orders measured above (today's entry first, or the pair first, which matters where only one place is free or both lists name the same word) are the builder's to choose on the bench.
  - In a sentence of the pack's language today's entries are steps of the chain, and the guess is a whole word (`güzel`). Tapped, it is a word of the pack like any other: the space of 7.19 follows and its longer forms stand behind it.
  - In another language the guess is tapped like one of HeliBoard's own suggestions.
- **Learning.** Unchanged, and already there: HeliBoard's history learns a pair when it is typed, forgets one that is not used, and follows "Personalised suggestions" and incognito mode. Its guesses stand first before a word and, by the rule above, in the guess's place while a word is typed. The table itself never changes on the phone.
- **Settings.** No new switch. The guesses appear where next-word guesses appear today (HeliBoard's "Next-word suggestions"), only while the suffix bar is active, and also in incognito mode: they say nothing about the user.
- **The recording** marks a bar entry that came from the table with a kind of its own, so that the next recording can count how often such a guess is right and how often it is tapped.
- **The bench** gets a report on the recordings for this section: for every kept place, the bar this section would build from the recorded HeliBoard entries and the real table, before the first letter, after one letter and after two, against the recorded bar. A place is counted as in the measurement: a word line whose word is letters and was not taken back by backspace (a word typed again counts once, with the bar of its first letter); "after one letter" and "after two" only for a word typed without a backspace and with a bar line between that letter and the next key. The bench reports its own counts beside the measurement's 3,164, 1,615 and 1,431 and says where they differ. Places with no bar line before the first letter (336 of the 3,164: the bar had not caught up with the typing) are counted as the measurement did, with the bar this section would build, and reported a second time without them. The sentence's language is not in a recording before the first letter: the bench takes pack language or not from the word's first `engine` line (`barSentence`) and from the word before where the word has none, and between the other enabled languages it takes the one whose table knows more of the up to four words before; places where that cannot be told are counted and reported first. From this package on the recording's bar line names the language the bar went by. Rows: the two orders while typing; the table with and without names; with and without the test that the keyboard knows the word; with and without the answer of another language's table; several values of "seen at least" and "at most per word".

**Proof, before the keyboard is touched.** The bench's report is run on the four recordings with the table that will ship. It uses the sentence's language as the bench can read it from the recording (above), not hindsight, so its numbers may lie a little under the table above; the difference is reported. The values the builder chooses on the bench are set on about half of the sessions and read on the other half, and the other way round (the bench's `--half`). The package goes into the keyboard if, over all sessions, the bar before the first letter is right for at least 13% of the places (today 10.8%) and after one letter for at least 26% (today 22.6%), and Turkish sentences alone are not below today at either moment. Below that line the owner decides.

**The neural comparison** (not part of the package). On 2026-12-22 a ready-made neural model for English and one for Turkish (each about 500 MB, far too big for a keyboard) are run on the PC over the same places, reading up to 20 words before. They are a ceiling: what a model could reach that does not have to fit a phone. The result is written to `docs/wp14-notes.md` when the package is built. If the ceiling lies clearly above the pairs, the next step is a small model trained on the same text as the table and measured the same way; that is the owner's decision then.

**Tests and the emulator.** Engine tests with a small made-up table for both questions, for the three languages' small letters and for a word the table lacks. Tests of the bar's sharing in the style of `SuffixBarTest`: before a word with none, one and three guesses of HeliBoard's; behind a tapped form; while typing beside a continuation, beside a fix, beside an offer and beside HeliBoard's correction; a name and an unknown word in the table. In the style of `InputLogicTest`: a tapped guess before a word and while typing, in a Turkish and in an English sentence, and the space after a guess that was only shown. On the emulator against 0.14.1 (Turkish with English and Swedish, the typing history empty and then with a pair typed three times): the bar before a word and after one letter in a Turkish and an English sentence, at the start of a field, behind a tapped form, in incognito mode, and with the suffix bar switched off.

**Version.** Package 14, version 0.15.0 (version code 26), built in one piece: builder tool, table and bench first, then the keyboard, one independent review of the whole branch. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner has not spoken to them one by one): HeliBoard's guesses keep the first two places before a word and the table gets the third; one place for the table's word while typing; names, offensive words and words the keyboard does not know are never guessed; another language's table answers where the sentence's has nothing; the word before is read across a comma; while a word is typed a learned pair of HeliBoard's comes before the table's word; `I` and its forms are kept with their capital, every other capitalised word is struck; the bench's reading of the sentence's language and its count of places without a bar line; no new switch, and guesses also in incognito mode; the line of 13% and 26%; no learning of pairs in Eklemeli's own table.

**Left to the builder.** The file's format; "seen at least" and "at most per word"; the order while typing; how the table is loaded and kept in memory; the kind's name in the recording.

**As built (2026-12-22, `docs/wp14-notes.md`).** Pairs seen at least 20 times, at most 100 next words per word: three tables of 2.8, 1.4 and 1.1 MB, and an APK 5.26 MB larger. While a word is typed the guess takes the first place that a fix or a correction does not hold, from the first letter on: 8 places better after one letter than "from two letters", on both halves of the sessions. The bench's line was met: before the first letter 488 of 3,164 places (15.4%; today 10.8%), after one letter 448 of 1,613 (27.8%; today 21.6%, counted without the bars that already held the whole word as typed), and Turkish sentences above today at both moments (8.0% against 4.1%, 19.1% against 13.4%). The table is mapped from the APK, and a table that cannot be read is left out while the pack still loads. The recording's kind is `next` and its bar line names the language as `lang`. Behind a tapped form the table is not asked where "Next-word suggestions" is off. Two points changed after the review of the branch. HeliBoard holds a word back as offensive by a mark on the word in its dictionary, not by its count, and the keyboard cannot ask for that mark; so the tables carry the mark themselves, on the dictionaries' marked words and, for Turkish, on the forms the pack builds on one (470, 1,345 and 140 words). A marked word is a guess only where "Block offensive words" is off: HeliBoard's own switch decides, as this section says and as the owner asked again on 2026-12-23 ("heliboard already have a setting for it, let's utilize it"). The bench's counts did not change by one place. And a sentence in a language that has no table gets no guess from another language's table.

### 7.22 The sentence's language (owner's decision, 2026-12-23)

**Intent.** The owner on 2026-12-15: "the language detection is not perfect. When I start typing very obvious swedish word such as jag and start my second word, it fixes based on turkish for example. if I write ar it writes ar and does not even suggest är", and in English `i` and forms like `ill` are sometimes left where SwiftKey writes `I` and `I'll`. On 2026-12-17 the owner added the English words that show as fill words before a word in a Turkish sentence (`is`, `in`, `on`; 7.19). All of these ask the same question: which language is this sentence in. On 2026-12-23, shown the counts below, the owner chose to make the answer to that question better, for the whole keyboard, and to leave out a rule of its own for `ill` and Swedish letters from plain typing.

**What 0.15.0 does today.** With more than one language on a keyboard, HeliBoard keeps a number per language (`DictionaryFacilitatorImpl.adjustConfidences`; all start at 1). After each written word, a language whose dictionaries have the word gains 1, without limit. A language that lacks it falls to 2 if it was above 2, else loses 1, and loses 1 more if another language has the word. The language with the highest number is the sentence's language; a tie goes to the keyboard's first language. The numbers live as long as the keyboard's process and are the same in every app and every text box.

Everything that asks for the language asks this number:

- HeliBoard's own suggestions: those of a language at 0 count 0.7, at 1 0.85, from 2 in full (`getWeightForLocale`).
- HeliBoard's own correction, where the typed letters are a word of one language and the first suggestion a word of another: the suggestion is written only if its language is the sentence's (`Suggest.shouldBeAutoCorrected`). `i` is a word of the Swedish list and `im` of the Turkish and the Swedish, so `I` and `I'm` are written only while the number stands on English.
- The language whose typing history learns a word (`findDictGroupForAddingWord`).
- Eklemeli: whether the sentence is in the pack's language (`SuffixChain.sentenceIsInPackLanguage`), which decides the engine's fixes, what is learned, the fill words (7.19) and the table of word pairs (7.21).

Three things make the number go wrong:

- **Yes or no.** The lists overlap. `ar` is a word of the Turkish list and of the Swedish (counted 104 and 105 on the dictionaries' scale of 0 to 255, where `är` has 205), `jag` is in the English list (62; Swedish 146), `ben` in the Swedish, `is`, `on` and `car` in the Turkish. Of the 3,164 words below, about half are in more than one of the three lists (counted with a Turkish list that is larger than the pack). A word that every list has moves nothing, and a word typed without its Swedish letter counts for the language it happens to be a word of.
- **The tie.** After Turkish text (Turkish above 2), `jag` leaves Turkish, English and Swedish at 1 each, and Turkish keeps the sentence. `ar` then gains for Turkish and Swedish alike.
- **One number for every app.** Opening an app in which the owner writes English, after one in which they write Turkish, starts with Turkish.

**What the recordings say.** Counted on 2026-12-23 by scripts outside the repository, not by the bench; counts only. Unit: a word that stayed in the text, in the four recordings (2026-12-06 to 2026-12-21): 3,164 words, of which 3,107 have the keyboard's reading on record ("Turkish" or "another language"; which other language is not recorded before 0.15.0). The language a word was really written in is taken with hindsight, from the word, the two before and the two after, as in 7.21: 1,475 Turkish, 1,533 English, 156 Swedish (155 of them in one app). Hindsight is itself not always right.

| The sentence was | Words with a reading | Read wrong | Typed again after a backspace: read wrong | read right |
|---|---|---|---|---|
| English | 1,499 | 81 (as Turkish) | 26 of 81 (32%) | 100 of 1,418 (7.1%) |
| Turkish | 1,454 | 50 (as another language) | 9 of 50 (18%) | 130 of 1,404 (9.3%) |
| Swedish | 154 | 8 (as Turkish) | 3 of 8 | 17 of 146 (11.6%) |
| All | 3,107 | 139 (4.5%) | | |

- **Where.** 53 of the 139 are among the first four words of a stay in an app (368 such words with a reading). The other 86 are spread over 2,739 later words, in 59 stretches: 40 of one word, 13 of two, 6 longer.
- **The language goes with the app.** Inside one stay in an app it changed 4 times in 3,164 words. One app is Turkish for 1,295 of 1,314 words, another English for 1,469 of 1,510.
- **English or Swedish.** HeliBoard's rule, run on the PC over the written words with the three main dictionaries (it then agrees with the recorded reading for 97.7% of word lines), has the right one of the three languages for 2,958 of 3,164 words (93.5%); 45 English words were typed while it stood on Swedish, 16 Swedish words while it stood on English.
- **`i` and `im`,** outside the app with Swedish: `i` was typed small 59 times and left small 6 times, 3 of them in a sentence read as Turkish. `im` was typed 14 times: the keyboard wrote `I'm` for 6, the owner tapped it for 2, 6 stayed (2 read as Turkish). For those read as "another language" the recording cannot say whether the number stood on English or on Swedish.
- **`ill` and `id`** were typed once each in 3,565 words.
- **Swedish words typed without their letter** (`a` for `ä` or `å`): 3. Two got their letter (one by HeliBoard's correction, one by a tap), one stayed, in a sentence read as Turkish.
- **What the rule below reaches,** run on the PC on the same words, with a public Turkish count list standing in for the pack: the reading "Turkish or not" is wrong for 38 words in place of 139 (46 with the softer start of a sentence); the right one of three languages for 3,116 words (98.5%) in place of 2,958; of the first four words of a stay in an app 349 of 373 in place of 283; Turkish words read as Turkish 1,470 of 1,475 in place of 1,428. Without the memory per app: wrong for 96, and 271 of the 373. These numbers come from the recordings the rule was made on, so they flatter it; the bench repeats them with the real pack (below).

**Goals.**

1. The keyboard is wrong about the sentence's language for at most half as many words as today, measured by the bench on the four recordings before the keyboard is touched.
2. One reading for the whole keyboard: HeliBoard's suggestions and correction, the typing history, the engine's fixes, the fill words and the word pairs all go by it, as they go by HeliBoard's number today.
3. An app starts in the language that was last written in it.
4. A word that several languages have shows as a fill word only in sentences of a language in which it is common.

**Non-goals.**

- A rule that writes `I'll` for `ill` and `I'd` for `id` by the word before. Tried on the PC on 2026-12-23 with the shipped table of 7.21 against Tatoeba's English sentences: it writes `I'll` for 16,264 of 17,954 places and wrongly changes 56 of 1,203 places where `ill` was meant. The owner typed `ill` once in the recordings, so nothing can be said for or against it from their typing; left out at the owner's word, to be taken up if it is missed on the phone.
- Swedish letters from plain typing as 7.14 does for Turkish. This package only checks on the emulator whether HeliBoard's own correction writes `är` once the sentence is read as Swedish, and reports it.
- The engine's own questions "is this a word of another language" (7.10, 7.11, 7.17, 7.20) and the rule of the words before (`SuffixChain.wordsBeforeShowPackLanguage`). They stay as they are.
- A language per chat or per text box, the language an app asks for (`EditorInfo.hintLocales`), a setting, anything shown on the keyboard about the language.
- Keyboards with one language: nothing changes for them.

**Anti-goals.** Turkish sentences read as Turkish less often than today. A reading that turns on one word of another language inside a sentence (`bugün meeting var mı` stays Turkish from the first word to the last).

**Approaches** (2026-12-23).

1. **A reading of Eklemeli's own in place of HeliBoard's number, for the whole keyboard. Chosen.** It counts a word for the languages in which it is common, remembers the language per app, and gives a tie to the language written last. HeliBoard's three uses read their number from it.
2. *Keep HeliBoard's number and change only the tie and the memory per app.* On the PC: the right one of three languages for 3,004 words (94.9%) where the chosen rule has 3,116. `jag ar` still counts `ar` for Turkish and Swedish alike. Not chosen.
3. *A reading used by Eklemeli's own parts only, beside HeliBoard's number.* The fill words and the engine's fixes would follow it; `I`, `I'm` and `är` are written by HeliBoard's own correction and would not. Two readings could also disagree on one screen. Not chosen.

**The reading.** A number per enabled language, from 0 to 4, all 1 at first. After each written word (where HeliBoard changes its number today):

- For each language the keyboard asks how common the word is there, on the dictionaries' scale of 0 to 255: the count of the language's main dictionary, for the word as written, in small letters by the language's rules, or with a first capital, whichever is highest. For the pack's language the count comes from the pack and the user's own table (`PersonalEngine`), brought onto the same scale; HeliBoard's Turkish dictionary counts `ben` and `var` far too low to be compared with the other lists (134 and 155; Swedish `ben` has 134 too).
- A word no enabled language has changes nothing (a name, a typo, a word of the user's own). So does a word found in the contacts or the app names, as today.
- Otherwise the languages in which the word is within 30 points of its highest count gain 1, up to 4. A language that has the word with a lower count loses 1; a language that lacks it loses 2; never below 0.
- **The sentence's language** is the one with the highest number. A tie goes to the language that last gained alone; if that one is not among the highest, to the first in the keyboard's order.
- **The start of a sentence.** Before the first word of a sentence is counted, numbers above 2 fall to 2, so that a sentence in another language is followed from its second word and not from its third. On the PC this costs 8 words in 3,107 (46 read wrong in place of 38) and gives nothing that the recordings can show, since the language changed inside an app 4 times. It is in because the owner's report is this case; the owner chose it on 2026-12-23. Without it the first two words of such a sentence are read in the old language.
- **Half a point (the owner's question, 2026-12-23).** A word that two languages hold about equally (`im`: Turkish and Swedish) already gains for both and counts against the third; half a point each in place of one changes nothing that can be measured (45 words read wrong on the PC in place of 46). A gain for a language in which the word is far rarer (`is`: half a point for Turkish beside English) was tried and is not taken: 160 to 179 words read wrong, more than today, because most short English words are rare words of the Turkish list too and Turkish then keeps gaining through English text. Losing half a point there in place of one: 49.

What that does, from a keyboard that has been in Turkish (run on the PC with the stand-in list). The language in brackets is the one the word is typed under: what the keyboard took the sentence for before it saw that word. The first word of a sentence in another language is therefore always typed under the old one, and counts for its own language once it is written:

```
jag[tr] har[sv] katt[sv] i[sv] kött[sv]          i stays small
jag[tr] ar[sv] trott[sv]                         whether är is then written is HeliBoard's correction: checked on the emulator
maybe[tr] i[en] should[en] go[en]
the[tr] meeting[en] is[en] on[en] monday[en]
bugün[tr] meeting[tr] var[tr] mı[tr]
ben[tr] hayriye[tr] swishledim[tr] dedim[tr]
okay[tr] ben[en] de[tr] geliyorum[tr]            the price of the softer start: one word
ok[tr] im[tr] coming[tr]                         not helped: ok and im are common in the Turkish list
```

HeliBoard's uses read the reading's numbers in place of their own, by their own formulas: the weight of a language's suggestions, the correction between two languages, the history that learns a word, and the language that is "clearly preferred" where a word is added to the personal dictionary or struck (`clearlyPreferredDictionaryGroup`).

**Each app.** When a text box of another app opens, the numbers of the app that is left are kept under its name, and the numbers kept for the new app are taken; an app not seen before starts with all numbers at 1. The language that last gained alone, which decides a tie, is kept and stored with the numbers of its app; in an app not seen before it is the one of the app just left. The numbers are stored on the phone with the keyboard's settings, as HeliBoard already stores a layout per app (`Settings.saveSubtypeForApp`), so that they outlast the keyboard's process. What is stored per app is its name and a number per language; it leaves with "clear typing history" and when the keyboard's languages change. Nothing is stored for an app while its text box asks for no learning (incognito); the reading itself still follows the typing there, as today.

**Fill words.** 7.19's rule stays, with one change: where it says a word "is in the dictionaries" of a language or "the pack knows" it, a word that several enabled languages have counts only for those in which it is within the same 30 points of its highest count. `is`, `in`, `on` and `car` are then English words only, and `ben` a Turkish one. The price: a Turkish word that is far more common in English (`on`, ten) no longer shows before a word in a Turkish sentence, where it showed only if it was among the user's most used words. It is still suggested while it is typed.

**The recording** writes the reading with every word: the language and the numbers. The reader on the PC takes files with and without them.

**The bench** gets a report for this section (`suffix-engine/`, in the style of `next.sh`): the reading run over the recorded words with the real pack and the shipped dictionaries, against today's reading as recorded, per language, for the first four words of a stay in an app and for later words, against hindsight. It also counts the small `i` and the `im` of English sentences that were typed while the reading stood on English, today (as far as recorded) and by the rule; HeliBoard's own correction is not replayed, so this row says what becomes possible, not what is written. The reading is a class of the engine module without Android code, so that bench and keyboard run the same lines.

**Hindsight on the bench (builder's call).** For a kept word (counted as in 7.21: letters, not taken back by a backspace) the bench takes the word, the two kept words before and the two after, inside the same stay in an app and across the ends of sentences and text boxes, and adds up per language each word's count as the reading asks for it, 0 where the language lacks the word. The language with the highest sum is the word's language; on a tie, the language found for the kept word before, and Turkish for the first word of a stay. This is not the hindsight of the table above, which used counts from film subtitles, so the bench's numbers for today will differ from 139 and 50. The bench runs the reading over all sessions in their order, because the numbers carry from one stay to the next, and counts on each half (`--half`).

**Proof, before the keyboard is touched.** On the four recordings the bench must show, against its own count of today's reading as recorded: words read wrong ("Turkish or not") at most half of today's, on all sessions and on each half of them; Turkish words read as another language no more than today's; the values (30 points, the limit of 4) set on one half of the sessions and read on the other. The start of a sentence is a switch of the reading that the bench reports both ways, with and without the fall to 2. First of all the bench's count for today is looked at: if it lies outside 110 to 170 words read wrong, where the table above has 139, the bench measures something else than this section, and the build stops there. If the proof is not reached, the build stops too, and the owner hears the numbers.

**Tests and the emulator.** Engine tests of the reading with made-up counts: the sentences above, a tie, a word no language has, the start of a sentence, a change of app and back. Tests that HeliBoard's three uses follow the reading (`SuggestTest` in the style of its tests of several languages; the existing ones are rewritten where they expect the old numbers, not deleted). `SuffixChainTest` for the fill words with a word of two languages. On the emulator against 0.15.0, Turkish with English and Swedish: the sentences above typed after Turkish text; `jag ar` and what is written; `maybe i should go`; an English sentence with `im`; one app left in English and another in Turkish, each opened again; the bar before a word in a Turkish sentence with `is` and `on` among the most used words; the keyboard stopped and started between two apps.

**Version.** Package 16, version 0.16.0 (version code 27): the reading and the bench first, the proof, then the keyboard, one independent review of the whole branch. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner has not spoken to them one by one): the reading replaces HeliBoard's number instead of standing beside it; the numbers 30 and 4, to be set on the bench; a word of no list changes nothing, where today it pulls every language down; the numbers per app are stored on the phone and leave with the typing history; nothing is stored for a box that asks for no learning; the fill words go by the same 30 points.

**Left to the builder.** How the pack's counts are brought onto the dictionaries' scale. What a language without a main dictionary counts. How many apps are remembered. The names. Where exactly the start of a sentence is taken from. The form of the reading in the recording.

**As built (2026-12-23, `docs/wp16-notes.md`).** The proof was reached before the keyboard was touched: on the four recordings the bench counts 143 words read wrong today (inside the 110 to 170 this section expected) and 25 by the rule as built, 18 and 7 on the two halves of the stays where today has 76 and 67; Turkish words read as another language 8 against 50; the right one of three languages for 3,132 of 3,164 words. Three things differ from the section above.

- **The highest number is 6, not 4.** Set on the even stays among 20, 30 and 40 points by 3, 4 and 6: 30 points and 6 have the fewest wrong words there (18) and 7 on the odd stays. 4 would be 5 words worse in 3,101.
- **A sentence starts with numbers of at most 3, not 2.** With 2, as first built, the emulator showed the anti-goal: behind a full stop `Bugün meeting var mı` had `var` typed under English, because `Bugün` lifts Turkish from 2 to 3, `meeting`, which the Turkish list lacks, takes it to 1, English has 1 too and the tie goes to the language that last gained alone. `Okay ben de geliyorum` was written with `Ben`. With 3 both stay Turkish, and a sentence that begins with a word Turkish lacks (`jag`, `maybe`, `the`) still turns at its second word. On the bench 3 reads 25 words wrong where 2 reads 35 and no fall 30, and it has the fewest on the even stays among none, 2, 3 and 4. The price: where the first word of the other language is also a rarer Turkish word (`okay`), the sentence is followed from its third word. The example list above was made with a stand-in list that has `meeting`; with the real pack its `okay ben` line and its `bugün meeting` line are as described here.
- **What the recording writes** is the reading while the word was typed, before the word itself is counted: the recorder writes the word's line first, and the bench compares its own reading at the same moment.

What was left to the builder: the pack's counts come onto the scale as `222 + ln(count / highest count) / ln(1.07)`, between 1 and 255, and a word the pack reads without counting it is 60; a language without a main dictionary counts a word its other dictionaries have as 100; 200 apps are remembered; the start of a sentence is taken from the text in front of the cursor as the typing history takes it (`NgramContext.isBeginningOfSentenceContext`). The keyboard tells its dictionaries the app when a text box opens and writes the numbers when the app changes and when the keyboard hides. "A box that asks for no learning" is incognito mode, a box that says so (a private browser tab), a password, and also "Personalized suggestions" switched off, which deletes what was stored as it deletes the typing history. From one such box to the next in the same app the reading goes on; the first box of the app that is kept again starts from what the app had stored (the review of the branch found that every such box started over, and it was fixed).

On the emulator against 0.15.0 (Turkish with English and Swedish): behind a full stop `Jag har katt i kött` is Swedish from `har` (0.15.0: from `i`), `Maybe i should go` writes `I` (0.15.0: `i`), `The meeting is on Monday` is English from `meeting` (0.15.0: from `is`); the Turkish words after such a line are Turkish from the second (0.15.0: up to all three typed under the other language). `jag ar trott` writes `ar` in both versions, and `är` is not offered once the sentence is read as Swedish, because `ar` is a Swedish word. `ok im coming` stays as typed, as expected above. An app left in English and one left in Turkish each open as they were left, after a stop of the keyboard too, where 0.15.0 opens each in the language of the other; Swedish typed in a private tab leaves the stored numbers as they were, where in 0.15.0 it stood at 10 in the next app. `is` and `on`, taught as most used words, show before a word in an English sentence and no longer in a Turkish one. A keyboard with Turkish alone wrote the same text on every line as 0.15.0. Seen and left: a keyboard stopped while it shows loses the numbers of the words since it last hid; HeliBoard's settings backup carries the stored app names; the rest is in the notes.

### 7.23 The recorder reminds, and starts by itself in Gemini (owner's decision, 2026-12-23)

**Intent.** Every package since 8 is judged on the owner's recordings, and 0.14.0 to 0.16.0 have no recording yet. The owner on 2026-12-23: "the problem with recorder is that I sometimes forget to activate." Offered a recorder that starts by itself in chosen apps, a reminder, or one that stays on all day, they chose: "B is better, because I mostly write in Turkish on whatsapp and for some conversation I don't want it recorded. for gemini I mostly write in english, and you can actually record almost all of them". So the keyboard reminds where the owner decides per conversation, and starts by itself in the Google app, where Gemini lives. A second annoyance, in their words: "sometimes I remember to record, but i forget to close the settings, then I can't see the suggestions" (the toolbar stays open over the bar after the Record key was tapped).

**What the recordings say.** Counts only, from the five files of 2026-12-04 to 2026-12-21, by a script outside the repository. Unit: a session (from a `session` line to its `end` line), 103 in all.

- How they ended: 57 at another app, 29 at the 15 minutes, 9 by the Record key, 8 without an `end` line (the keyboard was restarted). Of the 29 that the 15 minutes ended, 2 had a key in the last two minutes before the stop and 4 in the last five. The limit rarely cut typing short; it ended recordings that had been left.
- 35 sessions are in the Google app (`com.google.android.googlequicksearchbox`), with 103 `field` lines. All 103 have the same `inputType`, 2801665: text with the flag for several lines (`TYPE_TEXT_FLAG_MULTI_LINE`). The owner records there in Gemini. Whether the Google app's search box has another kind is not in the recordings, and the emulator's image has no Google app. Asked whether search should be kept out, the owner on 2026-12-23: "that's fine. I don't mind recording google search as well." So the automatic start goes by the app alone, and the kind of box is not asked.
- Five apps are recorded in regularly, two more once each.
- The last three files are 1.9, 5.3 and 4.9 MB; the last holds 1,129 whole words, so about 4.3 KB per word, and the 10 MB limit holds about 2,200 words. No file reached the limit.

**Goals.**

1. Where the owner has recorded before, the keyboard shows that it is not recording, for as long as it is not, without interrupting.
2. Starting there is one tap, and the toolbar is never left open by it.
3. In the Google app, where Gemini lives, recording starts without a tap.
4. What the owner stops there stays unrecorded until they start again themselves.
5. The owner hears about a full file before it loses them recordings.
6. Text that the owner did not type in the recording, such as a pasted piece, is not readable in the file.

**Non-goals.**

- A page to choose which apps start by themselves. There is one, built in.
- Filling the list of apps from recordings made before this version. The first start in each app is the old two taps.
- A change to the 15 minutes or to leaving the app for a recording outside the Google app (the owner's decision of 2026-12-01 stands).
- A larger file. The limit stays at 10 MB, which a mail attachment carries.
- Knowing which conversation the owner is in, or telling Gemini from Google search. The keyboard still knows the app and the kind of box, not the chat.
- Hiding a pasted word that the owner puts the cursor in and changes (see the prices).

**Anti-goals.**

- Recording starts by itself anywhere but in the Google app.
- Recording comes back by itself in the Google app after the owner stopped it there, also after the keyboard or the phone was restarted.
- A word that was pasted and never touched can be read in the file.
- Anything is recorded while the red dot is not on screen (7.12, unchanged).
- The toolbar can no longer be reached where the ring or the dot stands.
- The normal APK behaves differently in any way, or carries any of this.
- Typing gets slower.

**This changes 7.12 on purpose.** 7.12 said "It never starts by itself": it now does, in the Google app only, at the owner's word. 7.12's goal 4 (recording ends by itself, so that a forgotten switch does not record a conversation that matters) does not hold in the Google app; the owner's stop there takes its place. A tap on the red dot stops the recording; in 7.12 it opened the toolbar. The lines with the text around the cursor no longer show whatever is in the box (7.12, "What the file does not protect"): what was not typed is dots.

**Constraints, found in the code.**

- Whether recording runs, in which app and since when is `RecordingState` (`app/src/recorder/.../recording/RecordingState.kt`), in memory only. `Recording.toggle` (the Record key, through `KeyCode.TOGGLE_RECORDING` in `KeyboardActionListenerImpl`) starts and stops; `Recording.fieldOpened`, called from `LatinIME.onStartInputViewInternal` and when incognito mode is switched, stops at another app and pauses by the kind of box (`fieldKindOf`). `Recording.live()` is the one check before anything is written: on, the box allows it, the dot is on screen, the time is not over.
- The arrow at the left of the bar is `toolbarExpandKey` in `SuggestionStripView`; `updateKeys` draws the incognito icon, the red dot (`Recording.wantsMark`) or the arrow, and `onClick` opens and closes the toolbar. The key has no listener for a hold today. Its click listener is set only when the toolbar mode is expandable. `isRecordingMarkShown` tells the recorder that the dot is drawn and visible.
- A toolbar key's tap goes through `onClickToolbarKey` to `onCodeInput`; nothing closes the toolbar afterwards unless HeliBoard's setting "Auto hide toolbar" is on (off by default), which closes it when the bar gets new words.
- `RecordingFile` stops a recording when a line would take the file past its limit. A start with the file already at the limit turns the dot red for a moment and leaves a lone `end` line (a known defect, `docs/wpR-notes.md`).
- The PC reader (`suffix-engine/cli/.../RecordingFile.kt`) checks that every line has the fields of its kind and accepts fields it does not know; it reads the `why` of an `end` line as a word without checking it.
- Text from the box reaches the file in three places, all in `Recording`: `fieldShown` (100 characters before the cursor, 40 after, once per box), `cursor` (the same, at every move of the cursor that is not typing) and `backspace` (what was deleted, read off the 48 characters before the cursor, or the whole selection). The PC tools do not read `before` and `after`; of `deleted` they use the length, and the letters only for a letter deleted from the word being typed (`ReplayCases.kt`, `NextPlaces.kt`).
- When the cursor lands in a word, HeliBoard takes that word up as the word being typed (`restartSuggestionsOnWordTouchedByCursor`); the bar's and the engine's lines then hold it like typed letters.
- HeliBoard's settings backup copies the settings file. Files under `no_backup/` are in neither that backup nor Android's (7.12).
- Every function that shared code calls on `Recording` must also exist, empty, in the stand-in under `app/src/noRecorder/`.

**Approaches considered (2026-12-23).**

| | A. The recorder decides, the bar draws (chosen) | B. HeliBoard's pinned keys | C. An Android notification |
|---|---|---|---|
| How | The recorder's own rules learn the list of apps, the automatic start and the owner's stop. The bar asks the recorder what stands in the arrow's place and what a tap does | The Record key is pinned beside the bar in listed apps | A reminder from outside the keyboard when a listed app is typed in |
| Gain | The ring is where the eye is; everything stays in the code that only the recording APK carries | Less new code in the bar | Nothing changes on the keyboard |
| Cost | Marked changes in `SuggestionStripView` | Takes width from the three words; pinning is one setting for all apps; not the ring the owner chose | A new permission; away from where the owner looks while typing |

The owner left the how to the builder; A is the builder's choice.

**The owner's decisions (2026-12-23).**

- The reminder, not an automatic start, in every app but Gemini; in Gemini recording starts by itself.
- The reminder is a red ring in the arrow's place that stays while nothing is recorded; one tap on it starts; holding it opens the toolbar. Chosen over a short message and over a question on the bar.
- The ring shows only in apps the owner has recorded in before. Chosen over every text box of every app.
- After the owner stops a recording in Gemini, it stays off there until they tap the ring. Chosen over coming back by itself after a while.
- Google search may be recorded too ("I don't mind recording google search as well"), so the phone check of the search box is not needed.
- Pasted pieces are written as dots in the lines with the text around the cursor, in every app ("okay do b"). Chosen over leaving it as in 7.12, because their condition of 2026-12-04, not to paste while recording, cannot hold where recording starts by itself.

**What the owner sees.** All of this is the recording APK with the mode enabled.

```
an app on the list, not recording   [○]  yapacak | yapacaklar | yapacağım    tap: start   hold: toolbar
recording                           [●]  yapacak | yapacaklar | yapacağım    tap: stop    hold: toolbar
any other app                       [>]  yapacak | yapacaklar | yapacağım    as today
```

- **The arrow's place.** The first line that fits decides:

  | Situation | Drawn | A tap | A hold |
  |---|---|---|---|
  | HeliBoard's incognito mode is on | the incognito icon | as today | as today |
  | Recording is on and this box is recorded | red dot | stops the recording | opens the toolbar |
  | Not recording, an ordinary text box, and the app is on the list | red ring | starts a recording | opens the toolbar |
  | Everything else: an app not on the list, a box in which nothing is recorded, a recording that pauses | arrow | opens the toolbar, as today | nothing, as today |

  While the toolbar is open, a tap on the arrow's place closes it, whatever is drawn there. With a toolbar mode that cannot be opened, the ring and the dot still show and take their tap; a hold does nothing.
- **The list of apps.** An app is put on the list when the owner starts a recording in it by hand, with the Record key or the ring. After the update the list is empty, so the first start in each app is as in 7.12: the arrow, then the Record key. The app that starts by itself (the Google app) always counts as on the list, without being written on it: an automatic start adds nothing to the list. The debug page gets a line "Forget the apps" under Delete, which names the apps on the list and empties it after one question; it neither names nor removes the Google app. Deleting the recording leaves the list.
- **The Record key closes the toolbar.** After a tap on the Record key in the toolbar, to start or to stop, the toolbar closes and the bar shows its words again.
- **The Google app.** When the keyboard opens in an ordinary text box of the Google app and nothing is being recorded, recording starts: the dot is red and a short message says that recording started. That is Gemini's box and also the search box, and any other text box of that app (builder's call after the owner's answer: the app alone decides, so the automatic start cannot stop working when an update changes the kind of Gemini's box). A password box and a box that asks for no learning pause there as everywhere.
- **Stopping in the Google app.** A tap on the dot (or the Record key) stops, and the message says that it stays off here until the ring is tapped. From then on the ring stands in the Google app's text boxes and nothing starts there by itself, also after the keyboard or the phone was restarted. A tap on the ring (or the Record key) starts a recording and switches the automatic start back on. A stop in the search box so also holds for Gemini, and the other way round.
- **When a recording in the Google app ends by itself.** At another app, as everywhere, and 15 minutes after the last thing was written to the file. So it does not stop while the owner types, and it starts again the next time the keyboard opens in the Google app. This holds for every recording begun there, also one begun with a tap.
- **Everywhere else** a recording started by hand runs and ends as in 7.12: 15 minutes from the start, another app, the key.
- **A stop by a tap on the dot** shows a short message, because one tap can happen by accident. The Record key in the toolbar stops without a message, as before, except in the Google app: there the dot and the Record key both show the message that it stays off, because that stop lasts.
- **The file.** At 8 MB a message at the start of a recording says that the file is almost full and asks to share and delete it; it shows at most once a day. With the file at its limit nothing starts: a tap on the ring or the Record key shows the message that the file is full, and in the Google app the ring stands and that message shows at most once a day.
- **Text that was not typed.** In every app, the file's lines with the text around the cursor and with what a backspace deleted show only what the owner typed through the keyboard in this recording. Everything else in the box (a piece pasted through the app's menu, text an app wrote, a draft from before the recording) stands there as dots, one `•` per character, with its spaces and line breaks.
- **The normal APK** shows the arrow everywhere, as before.

**Prices, said to the owner.** In a listed app the toolbar needs a hold instead of a tap. A stray tap on the ring starts a recording, and one on the dot stops it; a message shows each. Everything typed in the Google app, searches included, is in the file unless the owner stops it; the bench's counts for that app will hold search words beside Gemini's sentences. A draft typed before a recording began shows as dots, and so can a word of which letters were deleted in the middle. Not covered by the dots: a pasted word that the owner puts the cursor in. The keyboard takes it up as the word being typed, and the bar's and the engine's lines hold it like a typed word, one word at a time and only where the owner edits.

**How it works (builder's calls).**

- **The recorder decides.** `Recording` gets one question for the bar: what stands in the arrow's place for the box on screen (nothing of its own, the ring, the dot), and one call for a tap there (start, or stop). `SuggestionStripView` draws the answer, sends the tap, and opens the toolbar on a hold when the ring or the dot is drawn. `Recording.wantsMark` and the check "the dot is on screen" stay what `live()` goes by. The stand-in answers "nothing of its own", so the shared code's path in the normal APK is the one of today. The ring is a drawable beside `ic_record_dot`, in the same red, an unused resource in the normal APK like the dot.
- **Two kinds of recording.** A recording begun in an automatic app (by itself or by a tap) counts its 15 minutes from the last line written. A recording begun anywhere else follows 7.12 unchanged. Both end at another app. The kind is fixed at the start.
- **The automatic start** is decided where a box opens (`Recording.fieldOpened`), after the stop at another app has been handled: the mode is enabled, nothing is being recorded, the app is an automatic app, the box is an ordinary text box (`FieldKind.TEXT`, so not with incognito on), the owner has not stopped it there, and the file is below its limit.
- **An automatic app** is a package name. Built in is one, the Google app (`com.google.android.googlequicksearchbox`). The recorder's state file may hold another list in its place; no setting shows it. It exists so that the emulator, which has no Google app, can check the automatic start on the signed build.
- **Since 0.21.3 a second one is built in, Duolingo (`com.duolingo`)**, at the owner's word of 2026-12-27 ("you can always turn on recording on duolingo as well"). Everything said here of the Google app holds there: the start in an ordinary text box, the stop that holds until the ring is tapped, the end at another app or after 15 minutes. An app that was on the list of apps started by hand and is now automatic is no longer counted on that list.
- **What is kept on the phone** besides the recording: one small file beside it under `no_backup/recording/`, so in no backup. It holds the list of apps (package names), the apps in which the owner stopped the automatic start, the day the "almost full" and "full" messages were last shown, and the list of automatic apps if one was written. It is read once when the keyboard starts and written when it changes, not on the typing path. "Recording mode" switched off and on leaves it. Going back to the normal APK leaves it on the phone, like the recording.
- **The owner's stop** is set when a recording is stopped by the dot or the Record key while the app on screen is an automatic app, and cleared when a recording is started by hand in an automatic app. A stop by the time, the size, another app or the mode switch does not set it. Neither does Delete on the debug page, which today ends a running recording with the same reason as the key (`deleteRecording` in `RecordingShare.kt`): the owner's stop must come from the two taps themselves, not from the reason.
- **The session line of an automatic start** must hold the settings of the box it starts in. `Recording.fieldOpened` is called in `LatinIME.onStartInputViewInternal` before the settings are loaded again for the new box, and the session line reads them (auto-correction depends on the box, and the bench replays a session by it). So either the automatic start is decided after that reload, or its session line is written after it.
- **One message at a time.** The keyboard shows one message and drops a second one that comes while the first is still up (`KeyboardSwitcher.showToast`). Where two fall together (a stop at another app followed by an automatic start; a start with the file almost full; a start right after a stop), one text says both or the later one wins, and the "almost full" message counts as shown for the day only when it was really shown.
- **The `field` line gets the box's `imeOptions`** (a number, as `inputType`). With the two numbers the PC can tell the search box from Gemini's box, if they differ on the owner's phone, and count them apart.
- **Dots for what was not typed.** The recorder keeps, for the running recording only, what the owner wrote through the keyboard: the letters typed for a word and the word written for them, the word being typed, a tapped suggestion, a slid word, the text of a key that writes several characters, the letters that a fix taken back brings back, and every sign that a key wrote. Before `before`, `after` and `deleted` are written, each run of letters and digits in them stays if it is one of these words (a word with an apostrophe or a hyphen counts by its runs), or a part of one where the cursor or the edge of the text read cuts through it; a sign that is no letter, digit or blank stays if a key wrote that sign in this recording; blanks and line breaks stay; every other character becomes `•`, one per character as Kotlin counts them, so no length changes. For a backspace, what was deleted is worked out on the real text first and then judged with the text before the cursor it was the end of; a deleted selection is judged as a text of its own. A new recording starts with nothing known. All of it is in `Recording`, in the recorder's source set; the shared code hands over the same text as today. What a paste with the keyboard's key or a clipboard suggestion held is still never handed over (7.12).
- **The file's size** is asked before a start, so that a start at the limit is refused instead of leaving a lone `end` line. How the size is known without the typing thread waiting for the disk is the builder's call.
- **The file's lines.** The `session` line gets `start`: `key` (the Record key), `ring` or `auto`. An `end` line can say `idle` (15 minutes after the last line, in a recording begun in an automatic app). The PC reader needs no change to read them, nor for the dots; its made-up recording for the tests gets a session with the new field, the new word and dots in a `cursor` and a `backspace` line, and `recording.sh` prints the new `why` word like the others.
- **Version** 0.17.0, version code 28. Both APKs get the number; the changelog says that the normal APK does not change. Notes go to `docs/wp23-notes.md`, and "How to use it" in `docs/wpR-notes.md` is brought up to date. The README is not changed.

**Tests and the emulator check.**

- Unit tests with a clock that the test moves, beside the existing `RecordingStateTest` and `RecordingTest`: what stands in the arrow's place in each situation of the table; an app joins the list at a start by hand and not at an automatic start; the automatic start begins only when all its conditions hold; a stop by the dot or the Record key in an automatic app holds through a new recorder that reads the state file again, a start by hand clears it, and Delete on the debug page does not set it; the session line of an automatic start holds the settings of its own box, after a box with auto-correction off; a recording begun in an automatic app ends 15 minutes after its last line and not before while lines are written, and ends at another app; a recording begun elsewhere still ends 15 minutes after its start; no start at the limit and no lone `end` line; the "almost full" message once a day; "Forget the apps" empties the list and leaves the owner's stop.
- Unit tests for the dots: a `field` and a `cursor` line over text that was not typed hold dots of the same length, with the blanks in place; words typed in the recording stay, also the word being typed, a word the keyboard changed (both the typed letters and the written word) and a word that the cursor or the edge cuts; a sign that was typed stays and one that was not is a dot; a backspace through text that was not typed writes dots in `deleted`, letter by letter and as a selection, and through a typed word its letters; a new recording no longer knows the words of the one before.
- The reader's tests: a session with `start`, the new `why` word and lines with dots reads, and the bench follows a word with a deleted letter as before; a file without `start` reads as before.
- On the emulator (Turkish with English and Swedish), with the debug build and the signed recording APK:
  - With an empty list the arrow shows in the message app; the old two taps start, the toolbar closes by itself, the dot is red. A tap on the dot stops with its message and the ring stands. After the app is closed and opened again the ring stands; a tap starts; a hold on the ring and on the dot opens the toolbar, and a tap there closes it. The browser, not on the list, shows the arrow. A password box in a listed app shows the arrow.
  - The automatic start, with the state file naming the browser as the automatic app: on the page `suffix-engine/emulator/fields.html` the text box and the box of several lines start by themselves, and the address bar too if the keyboard sees it as an ordinary text box; the password box shows the arrow and nothing of it is in the file; going to the message app ends the recording there, and coming back starts a new one. A tap on the dot stops, and after the keyboard is stopped and started again the ring still stands in the browser and the file has no new session; a tap on the ring starts, and the next visit starts by itself again. A recording left alone ends with `idle` (with the limit shortened for the check, or the clock moved).
  - The dots: while recording, a made-up text is pasted through the app's own menu, the cursor is moved to its end, three of its letters are deleted with backspace and a word is typed behind it. None of the pasted words is in the file, the typed word is, and the lines have the lengths of the real text. A tap into a pasted word is tried once, and what the file then holds is written into the notes.
  - The file padded to 8 MB gives the "almost full" message once; padded to the limit, nothing starts, a tap on the ring says why, and the file gets no line.
  - The recording made in these runs passes `recording.sh`.
  - The signed recording APK installs over the 0.16.0 one and keeps the settings; the normal APK shows the arrow everywhere, and `check-apks.sh` passes.
  - The time per key with recording on, against 0.16.0 in the same emulator session.
- On the owner's phone, which the emulator cannot stand in for: Gemini starts by itself, and so does the Google app's search box; the stop there holds over a day; the `field` lines of the first recording show whether the two boxes can be told apart.

**Left to the builder.** The wording of the messages. How the words of a recording are kept and matched, and which character stands for a dot if `•` turns out to be in the way. The look of the ring. The format of the state file. How the 15 minutes after the last line are timed. Whether the message at an automatic start is shown at every start or less often, if it turns out to be in the way on the emulator. How the app names are shown on "Forget the apps". Test strategy beyond the list above.

**As built (2026-12-23, version 0.17.0, `docs/wp23-notes.md`).** What differs from the section above:

- **More than the text around the cursor is kept out of the file.** On the emulator the keyboard took up the word the cursor rests behind right after a paste, and that word was in the `engine` and `bar` lines, and in a `word` line once a space was typed behind it, though nobody had touched it. The lines about the word the keyboard holds (`engine`, `bar`, `word`, and an `undo` or `table` line of such a word) are now left out while that word was not typed in this recording and no letter was typed into it or deleted from it since the keyboard took it up; what the keyboard asks its dictionaries on behalf of such a word (while it looks up suggestions, ends the word or learns it) is not kept for a later line either (`Recording.asksAbout`, found by the review). A deletion counts as a change of the word left at the cursor only if it cut into that word. The price named above becomes: a pasted word of which the owner deletes or adds a letter, or for which they tap a suggestion, is named from then on.
- **What counts as typed is a little wider than "a run compared exactly".** The table of the owner's words keeps a word without the capital that began its sentence, so its `table` lines are matched capitals aside, by Turkish rules and by none. The stretches of letters beside a digit in a typed word count as typed words (`her` of `toge4her`): the keyboard takes such a stretch up as a word after a fix is taken back, and the bench reads that line.
- **A start on the ring has the line about the box written at once** (`Recording.attach` got a call back into the keyboard for it). The Record key's path did that already; without it the line came after the first key, where the PC reader drops the open word.
- **The automatic start is decided in a second call,** `Recording.fieldReady`, right after the box's settings are loaded (the section offered this as one of two ways). The same call redraws the arrow's place, also while a recording runs: before, a box without suggestions that was opened after a password box kept the password box's icon and lost its first key (0.16.0 does that too).
- **A message of the recorder replaces the one before it** (`KeyboardSwitcher.showToast` got a `replace` argument, shared code), so that a start right after a stop shows the start. The section only said that the later one wins.
- **A recording started by hand in an automatic app is not written on the list of apps:** that app counts as on the list anyway.
- **"Forget the apps" shows the apps' names** as the phone gives them, and the package name where the phone gives none.
- **Only observed, not solved:** with the keyboard left open for more than 15 minutes in an automatic app, the recording ends with `idle`, the ring stands, and the next key is not recorded. A recording starts where a box opens or at a tap on the ring, not at a key.
- **Seen twice on the emulator and not understood:** in the browser, a text box entered right after its password box kept the password box's bar (no suggestions, the incognito icon) until the box was entered again; 21 further tries of the same steps did not show it, and no log of a failing try exists. Nothing is recorded in that state. Whether 0.16.0 does the same is not known.

### 7.24 Small fixes: softened forms, one capital, and boxes that do not say they are text boxes (owner's decision, 2026-12-24)

**Intent.** Package 24 was the list of small points left over from 7.18, 7.19 and 7.22, with one rule: a point is built only if the four recordings show more fixed than broken. Counted that way, none of the points about text has a case (`docs/wp24-notes.md`): the Turkish capital on `It`, `Is`, `In` was never wrong in 6 words, no word stood behind a number and a dot, `ill` was typed once. On 2026-12-24 the owner decided what the package holds instead: two defects of the engine found by reading its code, and the one point the recordings cannot count, because nothing is recorded where no bar shows: boxes in which the bar stays empty and nothing is corrected. The rule `ill` → `I'll` is dropped until more recordings exist; the owner's two remarks stay with it: SwiftKey always writes `I'll` and that has never annoyed them, and an `ill` they left in a recording may be one they were too lazy to fix, so a count of it has to read the words around it.

**Your forms that soften the stem's last letter.** The bar puts the forms the user wrote before ahead of the list's (7.8). They were found by their first letters alone, so a form that changes the last letter of the shorter one was not among them: with `kitabım` written three times, `kitap` showed the list's forms first. The engine now also keeps, for a form of the list, the user's words that are built on it without beginning with its letters (`PersonalEngine`, the index `builtOn`). It matters only while the shorter form stands complete in the box, tapped or typed in full.

**One capital is no spelling.** A word of the list written once with a capital, or once in capitals with caps lock, was offered that way from then on, and the engine's own fix for a typo of it was the capital form (on the emulator the keyboard still wrote the small word at the space, with `YAPACAK` beside it on the bar). Everything else the keyboard learns takes two uses (7.8); now a capital on a word of the list takes two writings too. A word the list does not have keeps the capital of its first writing (`Figma`). The price the owner accepted: a name that is also a word of the list (`Deniz`) gets its capital from the second writing.

**Boxes that do not say they are text boxes.**

- **What happened.** An app tells the keyboard what a box is with a number: its kind (text, number, phone, date), and for text how to write in it (a capital at each word, several lines, no suggestions). HeliBoard gives a bar, correction and learning only to a box whose kind is "text" (`InputAttributes`), and no setting can change that. A box that names the how but leaves the kind out gets letters and nothing else. The owner's report is Google's contact app: an empty bar in a new contact's name boxes, and in its notes box "I can't write sentences properly because nothing is fixed"; Google's own keyboard shows suggestions there. The reading of 2026-12-11 stands: the keyboard showed letters with the automatic capital, which it only does when the box asks for capitals, and the recorder refused the box as "not text".
- **The rule.** A box that leaves the kind out and says how to write in it is a text box, with everything it did ask for: its capitals, its lines, that it holds a person's name. If it marks itself as a text password it is a password box and nothing is shown or learned.
- **Left as they were, three cases.**
  - A box that says nothing at all. That is what an app declares when it wants the keys themselves, a terminal for one, and a word held open there can double letters. HeliBoard writes letters there one by one and sends the backspace as a key; that does not change. A draft of this package made an exception for Google's contact app by name; the review of the package pointed out that an ordinary Android text box that says nothing at all takes no keyboard text in the first place, so the exception had nothing to act on and was taken out.
  - A box whose mark may mean something else. The numbers are shared between the kinds: the one that marks a web address in a text box marks a password in a number box, and the one for an e-mail address marks a time in a date box. An app that wrote its number password without the kind would be read as a web address box, shown suggestions and recorded. Those two marks without a kind are left alone (found by the review).
  - A box that asks for no suggestions and names no kind: likely one that cannot hold an open word, and the app said what it wants.
- **The same box again.** When an app restarts its input it hands the same box over again, and the keyboard keeps what it knows about it. That comparison (`InputAttributes.isSameInputType`) is made with the kind filled in; without that, every restart in such a box would have counted as a new box (found by the review).
- **The recorder.** Such a box is recorded like any text box, since the recorder asks the same question as the keyboard. Where the Record key refuses a box that is no text box, the message now ends with the number the app declared ("kind 0x2000"), so that the next report from a phone names its cause. A password box, a box that asks for no learning and an e-mail box keep the plain message.
- **Where.** `AppWorkarounds.adjustInputType`, HeliBoard's own place for apps that declare the wrong thing (it corrects Firefox there). Every question about a box's kind is asked of the adjusted number, so the keys shown, the bar, the correction, the learning and the recorder agree.
- **What could go wrong.** An app that leaves the kind out, says how to write, and cannot hold an open word: nothing would show there while a word is typed, or letters could double. None is known. The way back is one line.
- **Not known.** What Google's contact app declares. The signs of 2026-12-11 fit "asks for capitals, leaves the kind out", which the rule covers; if the bar there is still empty, the Record key's message says the number.
- **Tests.** `NoTypeBoxTest` (a box with capitals or lines and no kind gets words and corrections, and so does one for a person's name; a box that says nothing stays, also in the contact app; number, phone and date boxes stay; the three text password marks; the two shared marks and a wish for no suggestions are left alone; no learning where the box asks for none; the same box handed over again is the same box), two typing tests in `InputLogicTest` (a word stays open while it is typed; letters written one by one where the box says nothing), and the recorder's kinds and messages in `RecordingTest`. Each new behaviour was seen failing first.
- **Only the owner's phone can show** that the contact app's name and notes boxes now have a bar and are corrected. The emulator's contact app is the older open one, whose boxes always said "text".

### 7.25 The first start: which languages, and what the bar does (owner's decision, 2026-12-24)

**For whom.** A person who installs Eklemeli and changes no setting. Package 17 (7.18) gave them the switches; this package gives them the right languages and one look at what the bar does. Nothing here is for the owner's own typing. It was drafted with options in the night of 2026-12-23/24; on 2026-12-24 the owner chose the page for the languages ("your draft looks good, let's go with that"), no tick for English on a phone in Turkish only ("some people don't write in two languages"), and the second page with its box to try.

**What a fresh install did before.**

- The first start showed HeliBoard's three screens: switch the keyboard on in Android's settings, choose it, "all set". Nothing said what Eklemeli does.
- The keyboard took the phone's languages, one keyboard for each, and added no language to another.
  - A phone in Turkish got a Turkish keyboard and no English: an English word is unknown there, is not suggested, and can be "fixed" into a Turkish one.
  - A phone in English got an English keyboard and no Turkish: the suffix bar, the reason for this keyboard, never showed, because it works only where Turkish is one of the keyboard's languages.
- Putting two languages into one keyboard was possible (Settings, Languages & Layouts, a language, "Multilingual typing"), but a new user does not find it.

**Page 1: "Which languages do you type in?"** It shows in the welcome sequence right after the keyboard was chosen and before "all set".

- The list holds the languages whose word list is in the app (18 today), each in its own words (`Türkçe`, `Svenska`): Turkish first, then the phone's languages, then the rest in the order of their codes. Other languages are added in the settings as before.
- Ticked when it opens: Turkish and the phone's own languages. Nothing else: on a phone in Turkish only, English is not ticked (the owner's decision).
- A phone in a language of a country without its own word list gets the nearest list, the same on every phone: English of Sweden or Australia the British one, Portuguese of Angola the Brazilian one.
- The answer becomes ONE keyboard: the Turkish letters, with the other ticked languages added to it. A ticked language with other letters (Russian, Greek, Bulgarian) becomes a keyboard of its own, as HeliBoard does it. Without Turkish ticked the keyboard is the first ticked language's, and Eklemeli's bar stays off, as before.
- "Continue" needs at least one tick. The way out without an answer is the back key.
- It is saved the way HeliBoard's own language screens save (`additional_subtypes`, `enabled_subtypes`, `selected_subtype`), so the settings show and change the result like any other keyboard.

**Who is asked.** Only a fresh install on which nobody has chosen languages. An update of an installed keyboard marks the question as answered (`AppUpgrade`), so a keyboard that runs on the phone's languages without a choice keeps them. An installed keyboard that is switched off and set up again is not asked either.

**Page 2: "How it works".** Three lines and a box to type in:

1. As you type Turkish, the rest of the word shows above the keys: type `gel` and tap one of the words.
2. A wrong key is fixed when you press space: `yaoacak` becomes `yapacak`.
3. If you did not want a fix, press backspace once.

- The box is an ordinary text box of several lines that starts no sentence with a capital, so `gel` stays `gel`. What is typed there is learned like anywhere else; `geliyor` and `yapacak` are common words. Builder's call: a box that asks for no learning would show the incognito icon in the bar, on the one page that explains the bar.
- The same page opens again from the settings' first page ("How it works", above "About"). The language page does not open again: its answer would replace keyboards someone has since arranged in Languages & Layouts, which is where languages are changed.
- The two pages use the app's ordinary look, HeliBoard's welcome screens their own colours (builder's call, no number says either way).

**Texts.** English, Turkish and Swedish (`eklemeli_strings.xml`). The Turkish is in the voice of the owner's public texts: "siz" without stiffness, written as Turkish. HeliBoard's own Turkish closing line of the welcome screens said `Tebrikler, artık hazırsın!` ("sen") between lines that say "siz"; the owner found it inconsistent and `hazırsınız` unnatural, and asked for a line about the keyboard instead of one to the reader.

**Where.** `FirstLanguages` (what is offered, what is ticked, the keyboards the ticks become, the saving) and `FirstStart` (the two pages), both Eklemeli's own; three marked lines in `WelcomeWizard`, one in `AppUpgrade`, and the settings line in `MainSettingsScreen` and `SettingsNavHost`.

**Tests.** `FirstLanguagesTest` (what is offered and in which order, the ticks for a phone in Turkish, in English, in Swedish with English, the nearest list, one keyboard with the others added, a language with other letters, no Turkish, what is saved, who is asked) and two in `UpdateKeepsSettingsTest` (an update is not asked, also where no language was chosen; a fresh install is). The pages themselves are checked by eye on the emulator, with pictures.

**Not in this package.** The strength of the correction. A page for the recording APK. Any permission. A look or theme. The order of the list after the phone's languages (English second on a phone in Turkish would read better than Bulgarian).

### 7.26 A correction that changes no letter (builder's proposal, built 2026-12-24; released the same day at the owner's word, given on the builder's report)

**Intent.** On 2026-12-24 the corrections the owner takes back were counted on the four recordings: 90 of 657. Three small groups held most of the keyboard's own mistakes, and the owner chose the package that looks at them. Looked at case by case (`docs/wp27-notes.md`), they are one thing. A short word is typed with one wrong key (the made-up `tc` for `to`). HeliBoard's corrector looks the letters up in the word lists of every enabled language without looking at capitals or at the marks on letters, finds the same letters as an abbreviation (`TC`) or as a word of another language with a mark (`dor` as `dör`), and writes that. No letter was corrected: the wrong key is still there, now in capitals. Such a correction is called a respelling here.

**How often.** Unit: the whole words the bench follows in the four recordings, 3,449. In 57 of them the keyboard's own correction was a respelling (37 in capitals, 18 with a mark, 2 the bench could not tie to a word line). Of the 55, the owner kept 17 and took 38 back. Of the 38: for 7 nothing stood at the place in the end, in 1 the typed letters were meant, and in 30 another word was, nearly always the typed letters with one letter replaced by a neighbouring key.

**The rule.** A respelling is the weakest correction the keyboard makes, so it steps aside for the two rules that read where the keys were touched:

1. the engine's own fix, where the space's conditions let it be written (7.10, 7.11): the keyboard's own correction held it back until now;
2. else the next word of the keyboard's own list, under the rule of 7.20 with all its conditions (three letters or more, no sentence of the pack's language, the touches and the word's count speak for it). The rule is asked about the suggestions behind the respelling, and its score must reach 60 there instead of 0.

The 60 is a guard for an abbreviation that was meant. Under 7.20 a wrong key touched in its middle (about 104 points) is read for a common word, which is right for letters that are no entry of any list. Behind a respelling the letters are such an entry. On the emulator, built without the guard, the made-up `i will trt ` with every key touched in its middle came out as `I will try `, where 0.19.0 wrote `TRT`; forty other three-letter abbreviations typed the same way kept their capitals. With the guard a key touched in its middle is read only for a word counted 164 or more of 255, and a touch that leans towards the other key is read as before. On the recordings no word is written differently for any value up to 60; at 80 one right word is lost.

Where neither is written, the respelling is written as before. A correction of the keyboard's own that changes a letter is left alone, and so is a first capital (`ali` as `Ali`, `i` as `I`): names and the start of a sentence are not this rule's business. What a respelling is: the same letters, and either every letter of the written word a capital (two letters or more) where the typist wrote no capital behind the first letter, or the same letters once the marks are taken off (`ı` counts as `i`).

**What it does on the recordings.** Each of the 55 was followed to the word that stood at its place in the end. The rule changes 13: 9 become the word the owner ended with (4 by the engine's fix, 5 by the next suggestion), 2 that the owner kept are changed, and for 2 nothing stood there in the end. That is 9 fixed for 2 broken, above the line the bench uses (3 for 1, at least 5). It is small: 9 words in 3,449, about a tenth of the corrections that are taken back. It is also measured on the recordings it was found on; a recording made on 0.20.0 is the first independent look.

**Measured and not built.**

- *The typed letters where nothing better is found.* The first design: a respelling is not written at all, and the typed letters stay. On the 42 respellings the rule above leaves alone that breaks 15 words the owner kept as the keyboard wrote them (an abbreviation that was meant in capitals, as `PC` typed `pc` would be), is right once, and leaves 21 as wrong as before: the owner still has to fix a typo, only one in small letters.
- *Only where the sentence's language does not spell the word so* (the reading of 7.22). It would change 4 words instead of 13: 2 right, none broken, 2 with nothing in the end. It gives up 7 of the 9 to save the 2.
- *Every correction of the keyboard's own yields to the engine's fix,* not only a respelling. On the 7 further words that changes: 3 right, 2 broken, 2 wrong before and after. Not enough.

**What is left.** The 21 words where the owner meant another short word and no rule writes it: two or three letters, one neighbouring key wrong. The rule of 7.20 is not asked for two letters, nor in a Turkish sentence, and the engine has no fix for so short a word. A rule for them is its own package and was not designed here.

**In the code.** `StockRule.respelling` in the engine says what a respelling is. `SpaceRule.mayWrite` takes `stockYields`. `Suggest.kt` asks both rules where the correction is a respelling, and hands the rule of 7.20 the suggestions behind it. `FirstSuggestion.Facts.behindRespelling` and `FixRule.respellingFloor` are the guard. The recorder's engine line names the correction in `respelled` where it was one (once it has yielded, no other line says which word the keyboard would have written, and a replay under an older rule needs it), and its `suggestion` is then the word behind the respelling. On the bench, `FixRule.respellingYields` is the rule (a keyboard since 0.20.0, `Replay.ruleOf`); three more switches are the rows above, and no keyboard asks under them. The report has a block "The keyboard's own correction" counted against the rule of 0.19.0.

**A limit of the bench's reading.** The bench reads what was meant from the first thing the owner did after a word. Several of these words were typed again, corrected the same way again, and only then fixed; the bench takes the second wrong correction for what was meant and counts the rule as breaking it. So the block in its report says 1 newly right and 8 newly broken for this rule, where following each word to its end says 9 and 2. The numbers above are from that following, done by a script outside the repository; the notes say how.

**Tests.** `StockRuleTest` (what is a respelling and what is not), `SpaceRuleTest` (the correction yields only when asked to), `ReplayTest` and `ReplayReportTest` (the rule and its rows on made-up words; a line of 0.20.0 is reproduced), `SentenceListsTest`, and in the keyboard `SuggestTest` (capitals and a mark yield to the next suggestion; a respelling yields to the engine's fix; it stays where the touches speak for no other word; an abbreviation typed on the middles of its keys keeps its capitals beside a common word; a correction to another word does not yield) and `RecordingLinesTest` (the new field). `FirstSuggestionTest` has the guard.

### 7.27 A short word with one key beside the meant one (approved by the owner 2026-12-24, built and released the same night at the owner's word)

**Intent.** What 7.26 left: a word of two or three letters typed with one wrong key, where the owner meant an everyday word (the made-up `ib` for `in`). Nothing fixes these. The engine's own search does not reach words that short, the rule of 7.20 starts at three letters and needs a suggestion of HeliBoard's own, and HeliBoard's corrector leaves the letters alone because they are often a word of another enabled language.

**The rule.** At the space, for two or three typed letters with no capital behind the first:

1. the letters are no word of the language the sentence is read as (7.22), in small letters; a word of another enabled language does not count;
2. one letter replaced by a key beside it gives a word of that language counted 150 or more of 255;
3. the touch of that letter speaks for the other key with at least 0.018 against its own, which on keys of one row is a touch a quarter of the way from the middle of its key to the middle of the other;
4. of several such words the most common is written.

It is asked only where nothing else writes another word: the engine has no fix, the rule of 7.20 writes nothing, and HeliBoard's corrector has no correction or only a respelling (7.26). The space's conditions hold as for any fix (correction on, a word being typed, not reopened), but a suggestion that continues the letters does not hold it back: every two letters begin some word. Letters the owner took back before stay, and so do letters the engine keeps as typed (a word the owner has written before). In a sentence of the pack's language a complete word of the pack is a word, whatever its list says. Letters typed with a first capital that the list has with that capital are that entry, a name, and stay (`Jim` is not read as `Him`); the same letters typed small are no word. Backspace takes the word back as for any fix.

**Three settings were put to the owner** (the sketch outside the repository; unit: one word line, 3,755 in the four recordings, 102 where the rule could be asked; each followed to the word that stood there in the end): any word of the sentence's language, 36 right and 7 broken; common words only, 30 and 4; only letters that are a word of no enabled language, 16 and 1. The owner chose the common words.

**The check before the keyboard.** The sketch measured the touch by geometry; the keyboard has its own touch reading. So the rule was built in the engine and on the bench first, with the line: at least 3 right for each broken and at least 20 right. Unit: the 3,449 whole words the bench follows, against the rule of 0.20.0. The rule changes 36: 21 become the word the owner ended with, 5 that were kept (one of them after being taken back once) are changed, 3 were wrong before and are wrong after, and for 7 nothing stood there in the end. Before the review's conditions (below) it was 38, 23 and 5; on that build the support at 0.05 gave 21 and 4, words counted 100 or more 29 and 7, any word 30 and 8. The line is met; the numbers were not tuned further. They are measured on the recordings the pattern was found on: a recording made on 0.21.0 is the first independent look.

**In the code.** `ShortWord.fix` in the engine (`FixRule.shortWord`, `shortWordSupport`, `shortWordCount`; `FixFor.SHORT_WORD` in `SpaceRule`). `Suggest.kt` asks it last, through `SuffixBar.shortWordFix` and `SuffixChain.shortWordFix`, which asks HeliBoard's dictionaries of the sentence's language. The recorder's engine line names the word in `short`, and the word line says `by` `short`. On the bench `Replay.outcome` asks it with `SentenceLists.count`; a keyboard since 0.21.0 asks under it (`Replay.ruleOf`).

**After the review.** An independent reader found that the keyboard and the bench did not ask under the same conditions, and that a name typed with its capital could be replaced. The conditions now sit in one place, `ShortWord.Facts`, which both hand in: taken back before, kept as typed by the engine, the engine has a fix of its own. The name with its capital is in `ShortWord.fix`. The reader also found that the recorder dropped the new field on its way to the file; `RecordingTest` now reads it from the file.

**To know on the phone.** A short word of another enabled language, written while the sentence is still read as the first (the Turkish `ne` at the start of a switch, read as English), can be changed when the touch leans: the owner chose this over the narrow setting. And an abbreviation the list has only in capitals gives way when the touch leans (`hr` towards `e`).

**Not built.** Four letters (no gain on the recordings: HeliBoard corrects those itself), two wrong keys, a missing or an extra letter, words with a capital in the list (names and abbreviations are never written by the rule), a row of its own in the bench's report.

**Tests.** `ShortWordTest`, `SpaceRuleTest`, `ReplayTest` (the rule on made-up words; where nobody says the sentence's language it is a gap), `SentenceListsTest`, and in the keyboard `SuggestTest` and `RecordingLinesTest`.

### 7.28 A list the emulator types before each version (the owner's choice 2026-12-24, built the same night)

**Why.** Every rule of sections 7.9 to 7.27 was typed on the emulator once, when it was built, with a list of made-up lines written for it. After that the list lay still: the next package typed its own list and trusted the tests for the rest. The tests hold the engine and the keyboard's decisions, each on its own; what the field holds after real touches, with HeliBoard's corrector, the bar and the rules together, only the emulator shows. With some twenty rules at the space, a change to one can move another without a test seeing it.

**What.** `suffix-engine/emulator/sweep.py` types all the lists with one build and compares each line with what the last released version wrote for it (`suffix-engine/emulator/baseline/<run>.tsv`, one line of the list and the field's text per row). The lists are the ones the packages wrote (the comma and the dot, digits, names, suggestions for English slips, the sentence's language, plain typing), and two new ones for what had no list of its own: the rules at the space in a row (`space-list.txt`) and short words (`short-list.txt`). All of it is made-up text.

**A run.** Each list starts from a keyboard that knows nothing: its data cleared, the run's settings written, started three times (the first start after a clearing can read half a word list). A line that comes out other than the baseline is typed a second time and reported only if it differs twice: the emulator drops a touch now and then. A line with a backspace or a tap on the bar is typed once: the keyboard remembers a word taken back and a word tapped, and a second typing would change what the lines after it show. On a list's first run, before it has a baseline, the list's own expected text stands in.

**A difference is a defect or a change that was meant.** A meant change is taken over with `sweep.py accept`, and the commit that changes a rule then shows in `baseline/` what the rule changed on screen. The baseline is what the keyboard wrote, not what is right: a line the keyboard gets wrong today stays in it as it is, and the list's own column says what was hoped for.

**What it does not see.** Touches on the emulator land where they are aimed; a thumb does not. Boxes of other apps (the phone's contact app, a browser) are not typed into; the lists use the message app's box. The bar is read only where a line taps it. And it takes time: the quick part (the rules at the space and the newest lists, `--quick`) about 40 minutes, everything about an hour and 40 minutes since package 41 (7.35; `docs/wp41-notes.md` has the measured times, three hours before it).

**Before a release:** the quick part for a change that stays inside one rule, everything for a change to the engine's search, the tap model, or HeliBoard's shared code.

### 7.29 Two neighbouring letters in the wrong order, and a name typed with its mark (the owner's word 2026-12-25, built the same day)

**Why the letters.** The engine's search reads a typed letter as the key beside it, as a digit above it or as a letter the keyboard lacks; it never changes the order of letters. HeliBoard's corrector turns some pairs and leaves others, mostly in long Turkish forms its list does not have. In the sixth recording (hard sentences, 189 words) no word with two letters in the wrong order was fixed at the space. The owner marked 69 words of all six recordings that are no word and that nothing fixed: for a missing letter 6 slips stood against 24 right words and for one too many 3 against 12, so neither gets a rule; for two swapped letters 5 slips stood against no right word.

**The rule** (`SwappedLetters.fix`, switched on with `FixRule.withSwappedLetters`). Typed letters, four or more, letters only, no capital behind the first: each pair of neighbouring letters is turned in its place, one pair at a time, and the pack is asked how often it has the result. If exactly one such word is counted 100 times or more (`swappedCount`), it is the fix. Two different words, or none, and the letters stay. A first capital `I` is tried as both of the Turkish small letters. The word comes back in small letters; the keyboard gives it the capital it was typed with.

**Two things the letters themselves decide.** The Turkish question word written without its space (`canmı` for `can mı`) is one turned pair from the ending for "my" (`canım`), for every noun that ends in a consonant: letters that end in `mı`, `mi`, `mu` or `mü` behind a word of the pack stay. And where the pack has the typed letters themselves, the turned word must be there 1,000 times as often (`swappedTimes`): a pack is counted on text that has slips in it (one of the owner's five words is in the pack 4 times, the word it was meant as 50,000 times), but a rare word of its own is still a word.

**Where it is asked.** Last at the space (`Suggest.kt`): behind the engine's fix, the first suggestion for letters that are no word (7.20) and the short word (7.27), and only where HeliBoard's own correction writes nothing: a correction that only respells the letters (7.26) stands too. The space's conditions are those of letters that are no word (`FixFor.UNKNOWN_LETTERS`): correction on, a word being typed, no digit, not mostly capitals, no suggestion that continues the letters.

**What holds it back** (`SwappedLetters.Facts`, handed in by the keyboard and by the bench alike):

- the letters are a word of a list of an enabled language;
- the engine reads the letters as they are (a word or a start of the pack, a name, letters restored, kept as typed), has a clear fix of its own, or reads them as a word of another language. A guess at a name a key away, which the engine itself was not sure enough to write, does not count (`SwappedLetters.engineKnows`): letters typed with a capital are always searched among the names too, and two of the owner's slips began a sentence part with a capital;
- the bar does not go by the pack's language. The pack's count says nothing about an English sentence, and HeliBoard's corrector knows the common English pairs itself;
- the letters were taken back before.

The keyboard asks the pack first: most letters have no such word, and then no list is asked anything.

**Taken back.** One backspace restores the typed letters, as for every correction. The pair is remembered as the first suggestion's is (7.20), and the letters are left alone from then on.

**Counted on the six recordings** (about 4,700 words) with the bench: the rule writes 5 words and changes nothing else. 3 of them the owner then corrected by hand to exactly that word, 1 was kept and marked as a slip by the owner later, 1 was kept and is not marked yet. The bench's own table calls the two kept words "newly broken" (it takes a kept word as meant) and does not see the three hand fixes as gains; the row `swapped letters` is to be read with that in mind. A count of 20 or of 1,000 in place of 100 writes the same 5.

**Beside HeliBoard's corrector.** It is asked first and turns many pairs itself: of twelve made-up forms typed on the emulator it wrote seven and left five, all five of them longer forms its list does not have, and those the rule wrote. The rule fills in where that list ends.

**In the recording.** The keyboard's line for a word names the word in `swapped`, and the word's own line says `by` `swapped`. The bench asks the rule for a keyboard of 0.21.2 or later.

**Over a reading by spelling alone (0.21.3; the owner's word of 2026-12-27: count, and build only if it makes sense).** The seventh recording had two words with a turned pair that the owner fixed by hand to exactly the turned word, and the rule had been held for both. The engine keeps letters as typed when their beginning is a word of another enabled language's list and the rest is a complete Turkish chain (`branchten`, 7.6); both slips happened to read that way, as `yarnı` reads as `yarn` with `-ı`. That one reading no longer holds the rule back (`FixRule.withSwapsOverSpelling`, on in the keyboard since 0.21.3):

- It is told apart by asking the engine twice: the letters are kept as typed with the lists, and not kept when no list is asked (`PersonalEngine.keepsBySpellingAlone`). A stem the user wrote or taught is kept without a list, so it holds as before, and so does every other reason the engine has (a word or a start of the pack, a name, restored letters).
- Against such a reading the turned word must be one of the very common ones: 1,000 times or more in the pack (`swappedSpellingCount`) where 100 is enough for letters nobody reads. Whether two turned words stand against each other is judged at 100 as everywhere, so that the keyboard's first question to the pack and the bench agree.
- A slip that was written once has taught its beginning as a stem (7.6), and a correction by hand does not take the stem back: the rule reads such letters the first time only. Found by the review; left as it is.
- Everything else is the rule as it was: one turned pair, exactly one word, the bar by the pack's language, not taken back before, no word of a list.

Where the engine keeps letters as typed, HeliBoard's own correction is not written either, so for these words the rule is the only one that is asked.

Counted on the seven recordings (about 5,500 words) with the bench: the engine kept 38 words by spelling alone; 4 of them are one turned pair from a word of the pack; the change writes 3. Two are the hand-fixed slips of the seventh recording. The third had stayed; the owner's mark of 2026-12-25 for it says a slip, with the meant word not decided between the turned word and another one. (On 2026-12-27, after the release and with the sentence in front of them, the owner named the turned word: 3 right, none wrong.) The fourth is held by the rule's other guards. A floor of 100 in place of 1,000 writes the same 3. The count is small and does not reach five words by itself; it was built as the closing of a gap in a rule that had reached them, and because no word known to be meant is changed. Price: a foreign word typed on purpose with a Turkish ending for the first time, and one turned pair from a very common Turkish word (`fromu`, `formu`), is written as that word; one backspace, and it stays.

**Why the name.** The emulator's list (7.28) showed, for the release before, one line that was not as hoped: `Ankara'da`, typed with its capital and its mark, came out as `Ankara'ya`. It reproduces from a clean keyboard and is older than the list: HeliBoard's corrector learns the forms the user writes, and after `Ankara'ya` had been written twice it offered that form for the other suffix, strongly enough to be written. The engine kept a name typed with its mark only after a correction of it had been taken back. Now a name of the pack with the mark and a complete chain behind it is kept as typed from the first time (`PersonalEngine.keepsAsTyped`); the capital is still added, and letters behind the mark that are no chain are left to the corrector as before. On the six recordings 11 words were typed with an apostrophe and none was changed, so the owner never met this.

**Not built.** A pair turned in a word with a second slip; letters that are not neighbours; a turned word of another language; a missing or an extra letter (the count above).

**Tests.** `SwappedLettersTest`, `NameTypingTest`, `ReplayTest` (the rule on made-up words, the version it starts with), and in the keyboard `SuggestTest`, `RecordingTest` and `RecordingLinesTest`. On the emulator: lines at the end of `suggestion-list.txt`, and the `Ankara'da` line of `name-list.txt`.

### 7.30 The space after every tap, whatever the word (the owner's word 2026-12-27)

**Intent.** Since 7.19 a tapped word gets its space at once, but only when the tap follows the chain rule of goal 1. Every other tap is HeliBoard's own pick (`InputLogic.onPickSuggestionManually`): the word is written, and its space is owed and comes with the next letter. Those are a word from the list of another language, a fill word or a guess of another language, a several-word entry, and a word that neither the pack nor the user's table knows. The owner reported it on 2026-12-27 for a long Turkish word the pack does not have: the tap "works, but it doesn't put a space visually, but when I continue typing I get the space". Asked whether every tap should write its space at once, they answered "if you recommend yes", and on the design below "whatever you recommend based on the counts".

**Counted** (the sessions recorded on 0.13.0 or later, 2,143 words, 249 taps on the bar; a script outside the repository that prints numbers only).

- 120 taps followed the chain rule: 118 got the space, 2 stayed open where no space is written.
- 129 were HeliBoard's own picks, with the space owed: more than half of the taps. By app: a search app 59, a language course 49, three chat apps 21. 8 of them were entries of several words.
- What came after those 129: a letter of the next word (47, the space came with it); nothing, the tapped word was the last thing written in the box or in the recording (45, of them 31 in the language course); a mark (16); a backspace (8); a digit, another tap, a cursor move, the space key, Enter (13).

**Approaches.**

1. **HeliBoard's pick stays, and its owed space is written at once. Chosen.** The word is committed as HeliBoard commits it (with its alternatives, its learning, the recorder's lines), then the space is written and marked as the space of a tap, so everything behind it is the code of 7.19. Where the space may not be written, the pick is HeliBoard's as before, space owed.
2. *Every tap through the chain's own path* (`onPickSuffixContinuation`). The same text on the screen, but the word loses what HeliBoard does for its own picks, and where no space is written an English word would stay open with Turkish continuations. More to go wrong for nothing seen.
3. *Only the word nobody knows* (the reported case). Leaves the other taps, most of the 129, as they are.

**The rule.** A tap on a word of the bar that is HeliBoard's own pick writes the word and a space at once, when all of these hold:

- HeliBoard's switch "Autospace after picking a suggestion" is on (its default). With it off HeliBoard owes no space, and none is written.
- The conditions of 7.19 for a tap's space: automatic spaces are on, the language has spaces, the text before the cursor does not look like a web or an e-mail address, and no space or mark already stands behind the cursor.
- The entry is a word: not an emoji. A mark tapped from the bar is a key press as before (7.15), and an app's own completion is written by the app as before.
- The tap does not replace a word: not with the cursor inside a word, and not for a word that was swiped.

An entry of several words (`bir şey`) gets one space, behind its last word.

Behind that space everything is as behind the space of a chain tap (7.19, 7.15): a comma, a dot or Enter takes it away and the mark gets its own; a space typed right after it is not doubled and counts as the first of two that make a dot; one backspace removes it and the word at the cursor is open again; a longer form tapped replaces the word and its space; a letter starts the next word. The bar behind it shows longer forms where the engine has some (a word of another language in a Turkish sentence: `meetingi`), with the guess for the next word in the third place if the word usually ends there, and the guesses alone where it has none.

```
0.21  tap  work      →  "work"        then  s  →  "work s"
0.22  tap  work      →  "work "       then  s  →  "work s"
      tap  bir şey   →  "bir şey "
      tap  work  ,   →  "work, "      tap  work  ␣ ␣  →  "work. "
```

**The price,** on the 129 taps.

- The 45 after which nothing more was written leave a space at the end of the box, as the taps of 7.19 do. Enter takes it away; a send or search button of the app does not. That the language course takes an answer with a space at its end is assumed, not tried: the first thing for the phone.
- The 8 followed by a backspace cost one backspace more: the first one now removes the space, where it removed the word's last letter.
- The 47 and the 16 write the same text as before.

**Not in this package.** An emoji tapped on the bar, a tap that replaces a swiped word or the word under the cursor, an app's completions: as before. A setting. Any change to which taps follow the chain rule.

**Left to the builder.** Whether a word opened again by the backspace counts as a tapped form that stayed open (7.19) also for these words; what a deleted space teaches for a word the pack does not know; where the condition is asked so that both paths share it.

**Tests.** `InputLogicTest`: a word of another language, a word nobody knows and an entry of several words, each tapped and followed by nothing, a letter, a comma, two spaces, a backspace, and a longer form; a tap in an address, in front of a space, of an emoji, with the switch off, with the cursor inside a word: as before. The tests that expect HeliBoard's owed space are rewritten, not deleted. The recorder's `pick` line says `autoSpace`. On the emulator: lines for these taps in `space-list.txt`, and the whole list of 7.28 against its baseline, where only lines that end right after such a tap may differ.

**Version.** 0.22.0, version code 37.

**Set in the build** (2026-12-28; results in `docs/wp34-notes.md`).

- The space at once is written only while the pack's language is among the keyboard's languages and "Suffix suggestions" is on (`SuffixChain.isActiveFor`), as the rule of 7.19 is. A keyboard without Turkish stays HeliBoard here, with the owed space.
- An entry that replaces more than the typed letters (HeliBoard's entry for a word with a digit in it) keeps the owed space: HeliBoard deletes that text in the box without counting it, and the place behind a space written there would not be known.
- A word opened again by the backspace counts as a tapped form that stayed open, as in 7.19.
- A deleted space is counted for these words as for a form of the chain. The count only arranges the bar behind a later tap of the same word; no word and no stem is learned from it.
- The condition for the space is one function for both kinds of tap (`InputLogic.tapGetsItsSpace`), asked before the word is written.
- The bar behind these words: in a Turkish sentence two endings the engine reads onto the word and a guess for the next word; in a sentence of another language, behind a word with a capital inside, and where the engine's answer is for other letters than the tapped ones (a correction), HeliBoard's guesses. A tap on an ending goes on with the word only where the bar shows endings.
- An apostrophe or a hyphen typed right behind the space of such a word takes the space (`hello's`), as HeliBoard never owed a space in front of it. Behind a tap of 7.19 nothing changes.
- An Enter key that searches or sends does not take the space away; only an Enter that starts a line does. The sentence above ("Enter takes it away") holds for that one. Whether the keyboard takes the space off before an app's action is left to the owner.

### 7.31 Swedish å and ä from a plain a (owner's decision, 2026-12-28; approved by the owner the same day)

**Intent.** The owner writes Swedish on the Turkish layout, which has a key for `ö` and none for `å` or `ä`, and types both as a plain `a`. On 2026-12-15: "if I write ar it writes ar and does not even suggest är". On 2026-12-28, after typing the same Swedish sentences on SwiftKey and on Eklemeli: "I have a turkish layout on both, and I always written them with a. That's what I mean, swiftkey is amazing at fixing har or här based on the context, eklemeli misses that completely." In that test Eklemeli left `aker`, `pa` and `har` where `åker`, `på` and `här` were meant, in a sentence it read as Swedish; the longer words (`hjälpa`, `trädgården`, `förstår`) came out right. The wish is that the space writes the word with its letter, and that between two words that both exist (`har`, `här`) the word before decides. It was left out of 7.22 on purpose and is this package.

**What 0.22.0 does today.** HeliBoard's corrector looks letters up without their marks, so for letters that are no word it finds the marked word and writes it (`hjalpa`). Where the plain letters are themselves a word of the Swedish list, nothing is corrected: `ar`, `pa`, `har`, `sa`, `dar`, `da`, `far` are all entries of that list (`pa` is counted 83 of 255 and `på` 202, `har` 194 and `här` 158). The bar showed `åker` second for `aker` and nothing for `pa` and `har`. Nothing in the keyboard looks at the word before when it corrects. 7.14 restores letters for the pack's language only.

**How often.** Counted on 2026-12-27 and 2026-12-28 by scripts outside the repository, on the Swedish text collection of 7.21; nothing of the owner's. The pairs were counted on its first 150 million words and the rule was tried on words behind them (29 million for the first count, 22.6 million for the others). Unit: a word of the tried text; "wrong" = the text has another word than the rule would have written for its plain spelling. The Swedish list is HeliBoard's (196,738 words).

- 18.7 of 100 words have `å` or `ä`. For 10.5 of 100 the plain spelling is itself a word of the list, so it stays as typed today. For 7.75 of 100 it is no word and the corrector has to write it. 9.9 of 100 are plain words that have a marked twin and must stay (`har`, `att`, `var`, `han`, `vad`).
- It is concentrated: `ar` alone is 3.3 of 100 words; the 20 most common plain spellings hold 81% of today's wrong words, 200 hold 98%.

| Wrong words per 1,000 words of text | Marked word left plain | Right plain word changed | Wrong one of several marked | Together |
|---|---|---|---|---|
| Today | 105 | 0 | 1 | 106 |
| The more common of the twins, always | 14.0 | 4.3 | 1.3 | 19.6 |
| The word before, counts of every pair | 4.2 | 2.9 | 0.4 | 7.5 |
| The word before, the table of 7.21 as shipped, else the list's count | 7.2 | 4.0 | 1.0 | 12.2 |
| The same without the table's cut of 100 next words per word | 4.9 | 3.2 | 0.5 | 8.5 |
| Two words before, counts of every sequence | 3.2 | 2.5 | 0.4 | 6.0 |

- **A margin does not pay.** Asking that the marked word be 10 times ahead of the plain one behind that word, with the shipped table: 15.6 marked words left plain and 3.0 right plain words changed, 19.6 together in place of 12.2.
- **Where in the sentence.** Of the 105 words left plain today, 12 are the first word of their sentence, 28 the second, 16 the third and 49 a later one.
- **The language has to be looked at.** The same rule run over Turkish and English text of the same collection (12 and 17.5 million words), with no look at the sentence's language, changes 7 of 1,000 Turkish words and 22 of 1,000 English words (`sana` as `såna`, `a` as `å`).
- **Behind a clearly Swedish word it is safe without the reading.** A narrow form of the rule, which writes only behind a word that is clearly Swedish (the Swedish list counts it 30 points higher than the Turkish and the English list do, or they lack it) and only where the shipped table has the marked word behind that word: it changes 0.012 of 1,000 Turkish words and 0.003 of 1,000 English words. On the Swedish text it writes 24.8 of the 29.6 marked words per 1,000 that stand second in their sentence, and 0.7 wrongly. The lists stood in for the reading's own comparison (7.22), which takes Turkish counts from the pack.
- **An offer on the bar outside Swedish sentences: rare for whole words, not while they are typed.** An offer of the most common marked twin, shown where the Swedish list counts it 30 points higher than the Turkish and English lists count the typed letters, would show for 0.76 of 1,000 complete Turkish words and 0.61 of 1,000 English ones, and would name the meant word for 8.2 of the 12.9 marked first words per 1,000 words of Swedish text. But the bar is built at every key, from the letters so far, and `sa`, `ar`, `pa`, `har` and `ga` all pass that test (`så` 178 against 108 for the Turkish `sa`): about 38 of 1,000 Turkish words begin with one of the five (`sana`, `saat`, `para`, `arkadaş`; counted on a public Turkish count list by the reader of this section). So this offer is not built.

All of it is counted on film subtitles and tried on film subtitles. The owner's Swedish is about 6 of 100 of the words they type (48 of 770 in the seventh recording), nearly all in one app.

**Goals.**

1. In a sentence read as Swedish, a plain spelling that is a word and has a marked twin is written as the word the word before speaks for: at most 15 wrong words per 1,000 words of Swedish text on the bench, where today has about 106.
2. The second word of a Swedish sentence is reached although the sentence is not yet read as Swedish (`Jag ar`).
3. Where the rule may write, the other twin is on the bar, so that one tap corrects the rule.
4. Turkish and English typing is written as in 0.22.0.

**Non-goals.**

- `ö` typed as `o` (an English layout). Not counted; the owner's layout has the key.
- A keyboard without Turkish among its languages. The tables of 7.21 and every rule of Eklemeli's at the space are asked only while the pack's language is one of the keyboard's languages; this rule sits with them.
- Letters that are a word of no enabled language (`hjalpa`). HeliBoard's corrector writes those today and keeps them. The build counts on the emulator how many of the common ones it leaves, and reports them.
- An offer of the marked word where the rule may not write: the first word of a box that is still read as another language (`Ar du …`) stays plain and the bar shows nothing for it. It was among the proposals of 2026-12-28 and fell to the count above. The second word is reached by the rule itself.
- A table of its own for these words (approach B below), two words before, learning from what the owner takes back.
- The marks of other languages (German, French).

**Anti-goals.** A Turkish or an English word written as a Swedish one in a Turkish or English sentence. A Swedish offer on the bar in most Turkish sentences (`da`, `var`, `han`, `sana` are plain spellings with a twin). A right `har` that cannot be kept.

**Approaches** (2026-12-28).

- **A. A rule at the space that asks the Swedish table of 7.21 as it ships, and the list's count where the table says nothing. Chosen by the owner.** No new data, the APK does not grow. About 12 wrong words per 1,000 words of Swedish text.
- *B. A plus a small table of its own:* the pairs whose second word is one of the 3,603 twin words, without the cut of 100 next words per word (57,886 pairs seen 20 times, of which the shipped table holds 40,000; about a quarter of a megabyte). About 8 wrong per 1,000. For the owner the difference is about 1 word in 4,000 they type. Left for later, if misses show on the phone.
- *The more common twin, always.* 19.6 wrong per 1,000, and it can never write `här`, the owner's own example, because `har` is the more common word.
- *Two words before.* 6.0 against 7.5 on counts of everything, for a table several times the size.
- *HeliBoard's corrector with other weights.* It does not correct letters that are a word, and it does not look at the word before.

**The rule.**

*Which keyboards.* Swedish is one of the keyboard's languages, the pack's language is too, and the keyboard on screen has no key for `å` and none for `ä`, read from the keyboard as 7.14 reads the pack's letters (`KeyboardLetters`). A letter the keyboard has a key for is never read as another: on a layout with `ä` and without `å` only `å` is tried. On the Swedish layout the rule is never asked.

*Which letters.* The letters typed for one word, at the space or the mark that ends it: two letters or more, letters only (no digit, no apostrophe), with at least one `a`, no capital behind the first letter. A lone `a` is never read as `å`. A first capital is kept on what is written (`Ar` as `Är`).

*The twins.* Every spelling that the typed letters give when one or more of their `a` are read as `å` or as `ä`, and that the Swedish main dictionary counts above 0, as written or in small letters. A dictionary count of 0 is no word here, as in 7.21. Letters with more `a` than the builder's bound (so many that the spellings cannot all be asked within a key's time) have no twins.

*When it is asked.* The typed letters have a twin, and they are themselves a word: of the Swedish list, or of the list of another enabled language, or of the pack. Letters that are a word nowhere stay with HeliBoard's corrector (non-goal). So `nar`, which the Swedish list lacks and the Turkish has, is asked. Such letters stand in step 3 with the highest count another enabled language has for them (the pack's count for the pack's language, on the scale of 7.22), not with 0: `när` (far above the Turkish `nar`) is written, and the English `at` is not written as `åt`.

*The choice.* The candidates are the typed letters and their twins.

1. The word before is taken as 7.21 takes it (`SuffixChain.wordBefore`: in the same sentence, also across a comma; the start of a sentence is a word before of its own; none where it cannot be told). The Swedish table is asked how often each candidate follows it. To be added to `NextWords`: the stored weight of one pair, 0 where the table does not have the pair.
2. If the table has at least one of them behind that word, the candidate with the highest weight is chosen. Equal weights: the higher count in the Swedish list. Still equal: the typed letters.
3. If the table has none of them behind that word, or no word before can be told, the candidate with the highest count in the Swedish list is chosen; the typed letters where they are equal. Typed letters the Swedish list lacks count as said above.
4. There is no margin (counted above).

*Where it may write.* The chosen candidate is written, if it is a twin, in one of two places:

- **The sentence is read as Swedish:** the reading of 7.22, at the moment the word is typed, as the bar goes by it (`SuffixChain.barLanguage`).
- **Or the word before is clearly Swedish** and step 2 chose the twin, whatever the reading says: Swedish is the only enabled language in which that word is common (`LanguageReading.commonIn`, the 30 points of 7.22). Step 3 never writes here, and neither does the start of a sentence.

Elsewhere the typed letters stay, and only the bar may show a twin (below).

*The space's conditions* are those of a restored word in 7.14: correction is on, a word is being typed and was not reopened, it has no digit and is not mostly capitals. A suggestion that continues the typed letters does not hold the rule back, and neither does a correction of HeliBoard's own for the same letters. The rule is asked before Eklemeli's other rules at the space; where it writes, they are not asked, and where it writes nothing, everything is as in 0.22.0, also when it chose the typed letters.

*What does not hold it back.* That the owner has written the plain spelling before: their table has `ar` and `pa` from every Swedish sentence typed so far, and the rule would never run. A mark "leave alone" on the plain spelling (7.14, 7.20) is not asked, and the rule sets none.

*Taking back.* One backspace right after the space restores the typed letters, as for every correction. Nothing is remembered: the next `har` is decided again by its own word before. Both twins are words the owner needs, so one that is "left alone from then on", the rule of 7.14, would switch the rule off for the most common words within a week. Proposed to the owner on 2026-12-28 with the other five points; they answered with the choice of approach and corrected none.

*What is learned.* The word that stands in the text is learned and counted by the reading of 7.22 as any written word is: `är` then counts for Swedish alone, where `ar` counted for Turkish and Swedish alike.

**The bar.** It is built at every key from the letters typed so far, and the rule is asked for those letters as it will be at the space, as the bar of 7.14 is. So inside a place where the rule may write, letters on the way to a longer word show a twin too (`sa` on the way to `saker` has `så` in the middle), and outside such a place the bar shows no twin at all, at no key: neither `sana` nor `para` in a Turkish sentence shows a Swedish word.

- Where the space will write a twin, it stands in the middle as every correction does, with the typed letters beside it; a tap on them keeps them.
- Where the rule may write and chose the typed letters (`har` behind `jag`), the best twin is offered, shown and never written, as 7.13 offers a word for a typo that is a word. Only if the table has that twin behind the word before, or the Swedish list counts it at most 40 points under the typed letters: `här` (158 against 194) is offered, `ätt` for `att` is not. The 40 is to be checked on the bench (proof 4).
- A second marked twin (`år` beside `är`) takes the third place only where the table has it behind the word before; otherwise that place keeps what the bar has today, and the letter is reached by a long press on `a`.
- A twin that HeliBoard's own suggestions already show is not shown twice. An offer takes the place an offer takes today (7.17).

**The recording.** The keyboard's line for a word names the chosen twin in a field of its own, with what let it be written (`read` for the reading, `before` for the word before, nothing where it was only offered), and the word's own line says `by` with the rule's name. The reader on the PC takes files with and without the field. The bench asks the rule for a keyboard of 0.23.0 or later (`Replay.ruleOf`).

**In the code** (names are the builder's). The rule is a class of the engine module without Android code, like `ShortWord` and `SwappedLetters`: it takes the typed letters, the letters the keyboard lacks, the word before, and three questions as functions (a word's count in the Swedish list, a pair's weight in the table, whether a word is clearly Swedish), and answers with the chosen word and whether it was step 2 or step 3. The keyboard and the bench hand in the same facts. In the keyboard it is asked in `Suggest.kt` beside the other rules, through `SuffixBar` and `SuffixChain`, which ask HeliBoard's Swedish dictionary and the table.

**Proof, before the keyboard is touched.** The rule and a bench report for it are built first (`suffix-engine/`, in the style of `next.sh`; the Swedish, Turkish and English text is read from a folder outside the repository, named on the command line, and the report prints counts only). The build stops and the owner hears the numbers if one of these is not reached:

1. Swedish text, the words behind the first 150 million, with the sentence taken as read as Swedish: at most 15 wrong words per 1,000 words of text among the words with a choice to make, and at most 5 of them right plain words that were changed. The report also has the row for today (it must lie between 95 and 115, or the bench measures something else than this section), the rule with the reading taken as not Swedish (the narrow place alone), and the 25 most common plain spellings.
2. Turkish and English text, with the sentence taken as not read as Swedish and the real pack and lists behind "clearly Swedish": at most 0.05 changed words per 1,000 words of each.
3. The recordings, with the reading as recorded (files since 0.16.0 have it with every word; in older files a sentence recorded as Turkish is not Swedish and the rest is taken by the bench's hindsight of 7.22). Two rows. Kept words of sentences that hindsight takes as Turkish or English: at most 2 changed in all the recordings (about 5,900 words); a third stops the build. Changed words in Swedish sentences are followed to what stood there in the end, as in 7.26; the Swedish words of the recordings are few (about 250), so this row is reported whatever it says, and it stops the build only if more kept words are changed than words become what the owner ended with.
4. The bar, counted at every key of every word (the letters so far, as the keyboard asks). Turkish and English text with the sentence taken as not read as Swedish: a twin on the bar, written or offered, at any key of at most 1 word in 1,000. Swedish text with the sentence taken as read as Swedish: a complete word shows an offer (a twin that the space will not write) for at most 1 word in 10; the number per key is reported.

**Tests and the emulator.** Engine tests of the rule with made-up counts: `det har` and `jag har`, `ar` behind a word the table has and behind one it lacks, two marked twins (`ar`: `är`, `år`), a word of another language's list (`nar`), letters that are no word, a lone `a`, the English `at` in a Swedish sentence, a capital, a keyboard with one of the two letters, the narrow place with and without a pair, the start of a sentence in both places. In the keyboard `SuggestTest` (the rule writes before HeliBoard's correction; a Turkish sentence keeps `da` and `var`; the offer), `RecordingLinesTest`, `ReplayTest`. A new list for the emulator's sweep (7.28), Turkish with English and Swedish on the Turkish layout, typed with 0.22.0 first as the baseline: the owner's five test sentences of 2026-12-28 typed plain; the 50 most common plain spellings, each behind a word that speaks for the marked word and behind one that speaks for the plain one; a Swedish sentence as the first thing in a box left in Turkish and in one left in English (the first word stays plain, the second is written); Turkish and English sentences with `da`, `var`, `han`, `sana`, `para`, `a`, `at`, and the bar read at each key of `sana`; an English sentence that begins with `A` right behind a Swedish one; a twin taken back with backspace, and the same word typed again; a tap on the offer; the Swedish layout (nothing may change). The baseline also answers the non-goal's question: which common plain spellings that are no word 0.22.0 leaves.

**Version.** Package 36, version 0.23.0 (version code 38): the rule and the bench first, the proof, then the keyboard, the full sweep (the change is in HeliBoard's shared code at the space), one independent review of the whole branch. A changelog section, a news file for the version, a paragraph in the README; its Turkish section goes to the owner before it is public. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner agreed to the six proposals of 2026-12-28 as a whole; these go beyond them, fill them in, or, the first, take one back): no offer where the rule may not write; plain letters that are a word of another enabled language and not of the Swedish list (`nar`) are asked too, with that language's count; two letters or more; the rule is asked before Eklemeli's other rules and before HeliBoard's correction; no "leave alone" mark is asked or set; equal weights go to the list's count and then to the typed letters; the offer's bound of 40 points and the second twin's place; the proof's four lines and their numbers; the rule needs Turkish among the keyboard's languages.

**A reader's check** (a fresh reader, asked to plan from this section, 2026-12-28) found four things, all worked in above: the bar is built at every key, so the offer outside Swedish sentences would have shown in Turkish words; letters the Swedish list lacks counted 0 and a lone `a` became `å`; proof 3 said two things; a second marked twin had no place on the bar.

**Left to the builder.** The names. The bound on the number of `a`. How the keyboard's missing letters are read for Swedish beside the pack's (`KeyboardLetters.pictureOf` takes the letters to look for). The form of the field in the recording. Where exactly in `Suggest.kt` the rule is asked, as long as its word is written before any other. Whether the bench's Swedish report reads the text itself or a file of counts made from it once.

**Set in the build** (2026-12-28; results in `docs/wp36-notes.md`).

- The proof was reached before the keyboard was touched. Swedish text, per 1,000 words: 105 wrong today, 11.6 under the rule (limit 15), of them 3.7 right plain words changed (limit 5), 6.2 left plain and 1.7 another marked word. Turkish text 0.004 changed words per 1,000 and English 0.003 (limit 0.05). The recordings: none of the 4,959 kept Turkish and English words changed; in Swedish sentences 29 twins, 24 of them what stood there in the end. The bar: a twin at a key of 0.03 Turkish and 0.13 English words per 1,000 (limit 1); an offer at 33 complete Swedish words per 1,000 (limit 100).
- A word with more than four `a` is not asked about. No list word with a choice has more.
- A Swedish list word counted 0 is no word, as for the tables of word pairs.
- Outside a Swedish sentence the bar offers a twin only where the table has it behind the word before; the 40 points count in a Swedish sentence alone. Where the space's own conditions for writing a correction do not hold, a chosen twin is shown as an offer.
- The rule is asked for a marked letter only where the keyboard on screen has an `a` and lacks that letter's key, read from the drawn keys of the letters' page (`KeyGrid.letters`); on the symbols page the answer of the letters' page stands.
- The word before is read at every key, also with next-word suggestions off. Measured on the emulator: under a millisecond more per key in the middle.
- The recording: the keyboard's line has `twin` with the word and, where it was written, `by` (`read` or `before`); the word's own line says `by: twin`. The replay takes the recorded twin as a fact, as it takes the keyboard's other recorded facts, and writes it under the rule of 0.23.0 or later.
- The bench's report prints the 50 most common plain spellings (the proof above said 25): the emulator's list is built from them. A marked word the rule is not asked about (a lone `å`) counts as left plain, not as left to the corrector (the review's finding).
- The emulator's list is typed in two runs, one on the Turkish layout and one on the Swedish one; the bar at each key of `sana` was looked at in pictures, as a list line holds only what the field holds.
- On the emulator: 86 of the list's 93 lines come out as meant (47 with 0.22.0). The price was seen twice (`en saga` became `en säga`, `du satt` became `du sätt`). The seven Turkish and English sentences behind Swedish ones did not change. The older lists came out as their baselines but for the two Swedish lines that changed as meant.

### 7.32 The bar without the wait (owner's decision, 2026-12-29)

**Intent.** The owner on 2026-12-29, asking why they use the bar less than on the keyboard they used before: "either the keyboard is working much better or the bar is not working for me in one way somehow. maybe this is the reason. the problem of measuring things in recordings is that it does not show what would have happen if something would be different for some cases." The reason they mean: HeliBoard refreshes the bar 100 ms after a touch. Counted on everyday typing (2026-12-28): the bar comes a median of 118 ms after the space, the owner touches a key every 153 ms, and of 97 right guesses in the middle place before a word 38 stood under 100 ms before the next touch. A recording cannot say whether they would look at a bar that stands longer. So this version lets them try it: the bar comes at once, and a switch brings the wait back.

**What 0.23.0 does.** Every refresh of the bar is asked for through one timer (`LatinIME.UIHandler.postUpdateSuggestionStrip`), which fires 100 ms later (`config_delay_in_milliseconds_to_update_suggestions`). A refresh that is still waiting when the space is pressed is done at once, so that the space writes by the newest bar (`InputLogic.commitCurrentAutoCorrection`); the wait therefore never changed what is written. The same number also times a second thing: taking a word under the cursor up again (`postResumeSuggestions`), on which the fixes for a held backspace lean (0.3.1, 0.4.1, 0.14.1).

**Goals.**

1. **The bar is refreshed right after a letter, a space, a mark and a tap on the bar:** as soon as the text box has taken the key in.
2. **One switch brings back the wait of 0.23.0,** so that the owner can type some days each way and a recording shows the same person on both.
3. **What the keyboard writes does not change:** the emulator's lists come out as their baselines.

**Non-goals.**

- Making the work for a bar faster. It takes what it takes (a median near 120 ms on the owner's phone for the whole way from key to bar, of which 100 ms is the wait).
- A slider or a number to set. Two states are what the comparison needs.
- Two words before (package 37).

**Anti-goals.**

- A held backspace deletes more slowly, or a word is written again behind it (the reports of 0.3.0, 0.4.0 and 0.14.0).
- A key is felt later than in 0.23.0.

**Approaches.**

| | Approach | Trade-off |
|---|---|---|
| A | Built first, replaced after the review (see D). No wait for the refresh of the bar; the wait stays for a key that repeats while held, and for taking a word up again. A switch brings the old wait back | One small change at one place. But the refresh then runs before the field has reported the key, and that report can change what the keyboard believes: a field that took the mark off the word closes it (0.3.1), and a field that answers late is asked too early (0.14.1) |
| B | No wait only before a word (behind a space or a tap), the old wait while a word is typed | Less work per key, but the bar while typing is where most right guesses stand (64% of words with a letter to go) |
| C | Change the number for everything | Also moves the timing that the held-backspace fixes lean on |
| D | **Chosen (2026-12-29, after the review of A).** The refresh keeps its place behind the field's report of the key, as in 0.23.0, but no longer waits out the 100 ms: it runs when the field reports the cursor where the keyboard expects it, and after 100 ms at the latest. A backspace keeps the wait, like a held key. A switch brings the old wait back | The order of events stays that of 0.23.0. Where a field reports late, or not at all, the bar gains nothing |

**The design.**

- **The timer.** Every refresh is still posted with HeliBoard's 100 ms; that is the latest moment. A refresh asked for by a letter, a space, a mark, a tap on the bar or a written text is also marked as one that may come with the field's report. When the field reports a cursor (`LatinIME.onUpdateSelection`) that is where the keyboard expects it, the field has taken in every key so far: the waiting refresh is taken off the timer and queued at once. It runs after the report has done its own work (closing a word whose mark the field took off, for one). A report that is behind the keys brings nothing. A backspace, single or held, keeps the wait: a long delete should not work out a bar for each deleted letter, and Firefox's address bar was seen to answer with the text from before a deletion for a moment (0.14.1). The refresh that ends a look for the word at the cursor (`RECORRECTION`) and `postResumeSuggestions` keep their wait.
- **The switch.** Settings → Text correction, in the suggestions group, shown where suggestions are on: "Suggestions without a wait" (Turkish "Önerileri hemen göster"), on by default. Off is 0.23.0's timing in every case. It does not depend on the suffix bar's own switch.
- **The recording** needs no new field: the time from a key to the bar's new words is in every bar line (`ms`), and it shows which way a session was typed.

**Proof before the phone.** On the emulator with the signed APKs, in one emulator session: the same text typed with the switch on and off, and the recording's time from key to bar for both (the wait should be gone from it, about 100 ms less); a held backspace over a long text with the switch on deletes as with it off; the emulator's lists (`sweep.py`) come out as their baselines with the switch on.

**Tests.** The rule as a plain function with a test (a key; a held key; a backspace; the look at the cursor; switch off). The setting's default. In `InputLogicTest`, with the test's field reporting by hand: the refresh is queued at the report and not before; a report behind the keys brings nothing; a backspace and the switch off keep the wait; in a field that takes the mark off, the word is closed before the refresh runs.

**Version.** Package 38, version 0.23.1 (version code 39), built in one piece with one independent review. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner agreed to "the bar without the wait, with a switch back", not to these one by one): the wait stays for a held key and for every backspace; the refresh comes with the field's report instead of with no wait at all (approach D, after the review); the switch's place, name and default; no field in the recording; the switch is independent of the suffix bar's.

### 7.33 The bar looks two words back (owner's decision, 2026-12-29; approved by the owner the same day)

**Intent.** The owner on 2026-12-28, after typing the same 45 sentences on the keyboard they used before and on Eklemeli: it "was just better at suggesting the next words, sometimes in pair even so with less taps I could type the sentence. Especially around very noticable patterns such as 'as soon as possible' 'the difference between'. I found myself that I can just trust it more because it is rewarding". On 2026-12-29: "that's some of the reason why I know I can depend on" it. They look at the middle place of the bar first. Eklemeli's tables look one word back (7.21, which left more than one word out at "about one point"): behind `as soon as` they know only `as`. On 2026-12-29 the owner chose two words before; an entry of two words in one tap was counted the same day and is not built (their decision); and of the ways to build it they chose the one in which a guess that follows the two words often takes the middle place (approach B below).

**What 0.23.1 does.**

- **The table** (7.21) holds, for every word and for the start of a sentence, the words that most often follow it: pairs seen at least 20 times in the first 150 million words of each language's text, at most 100 per word (`tr.next` 2.8 MB, `en.next` 1.4 MB, `sv.next` 1.1 MB; `NextWords`).
- **Before a word** (`SuffixBar.beforeWord`, `NextWordBar.beforeWord`): HeliBoard's first two guesses, then the table's best word that is not among them, then the rest. On the owner's phone the commonest bar is two guesses of HeliBoard's and the table's word in the third place (997 of 2,491 recorded bars). Where HeliBoard has no guess the table's word is first, which is the middle place.
- **While a word is typed** (`SuffixBar.guessWhileTyping`): one place for a guess from the word before and the typed letters, a pair HeliBoard has for this word before first, else the table's word.
- **Behind a tapped form** one guess from the table behind that form (`SuffixBar.barAfterAutomaticSpace`).
- The Swedish letters of 7.31 ask the same table how strongly two words belong together (`NextWords.weight`).

**What the counts say.** Counted on 2026-12-29 by scripts outside the repository; counts only. Unit: a place where a word begins and the word stood in the end. Everyday typing: 4,773 such words in all recordings from 2026-12-06 on (2,270 in Turkish sentences, 2,224 English, 279 Swedish); the test of 2026-12-28 (sentences written for it, full of stock phrases; sessions 9 to 14 of that day's file) is counted apart: 103 words. Left out: the hard sentences of 2026-12-25 (a stress test, 167 words; that day's file and the first three sessions of the file of 2026-12-27, which are the same sessions again), and any other session that a later file holds again is counted once. Triples (two words and the word behind them) were counted in the same text as the pairs.

*Against the bar the phone really showed* (versions 0.15.0 and later, which have the table's guess; before the first letter):

| | Places | The word among the three, today | With the two-word guess where the table's guess stands | The word in the middle, today | With it |
|---|---|---|---|---|---|
| Everyday typing | 1,389 | 235 (16.9%) | 236 | 99 (7.1%) | 98 |
| The test of 2026-12-28 | 85 | 32 (37.6%) | 36 | 22 (25.9%) | 25 |

*The same, with the guess moved to the middle where it follows the two words often* (everyday typing; the share here is of everything that followed the two words in the text):

| Moved from a share of | Triples seen 50 times: moved | right | the entry that lost the middle was right | Triples seen 100 times: moved | right | the entry that lost the middle was right |
|---|---|---|---|---|---|---|
| 70% | 4 | 3 | 0 | 4 | 3 | 0 |
| 50% | 17 | 6 | 1 | 14 | 6 | 0 |
| 30% | 48 | 14 | 5 | 39 | 13 | 1 |
| 20% | 102 | 21 | 9 | 87 | 19 | 5 |
| always | 349 | 30 | 25 | 316 | 28 | 19 |

The entry that loses the middle stays on the bar, one place to the side; the count of words among the three does not change with the share.

*Stock phrases.* 70 common phrases made up for this check (30 English, 20 Swedish, 20 Turkish; not from the recordings): is the phrase's last word the table's first guess behind the words before it?

| | Phrases | One word before (today) | Two words before | Of those, the last word follows the two words at least half the time | at least 30% of the time |
|---|---|---|---|---|---|
| English | 30 | 14 | 23 | 9 | 16 |
| Swedish | 20 | 10 | 17 | 12 | 15 |
| Turkish | 20 | 8 | 13 | 5 | 9 |

The phrases (a phrase of two words is asked behind the start of a sentence and its first word; all 70 count, also one the table cannot answer):

- English: `as soon as possible`, `the difference between`, `looking forward to`, `let me know`, `at the same time`, `on the other hand`, `as far as i`, `in front of`, `thank you so much`, `i don't know`, `a lot of`, `by the way`, `as well as`, `one of the`, `in order to`, `for the first time`, `to be honest`, `no matter what`, `at the end of`, `i would like to`, `have a nice day`, `in my opinion`, `as a matter of fact`, `sooner or later`, `what do you think`, `it depends on`, `in the middle of`, `i was wondering if`, `take care of`, `make sure that`.
- Swedish: `tack så mycket`, `hur mår du`, `i alla fall`, `på grund av`, `för det mesta`, `vad tycker du`, `jag vet inte`, `så fort som möjligt`, `i början av`, `ha det bra`, `med andra ord`, `det spelar ingen roll`, `för första gången`, `till och med`, `jag tror att`, `hur som helst`, `i slutet av`, `vi ses i morgon`, `det beror på`, `om en stund`.
- Turkish: `çok teşekkür ederim`, `bir an önce`, `her ne kadar`, `kusura bakma`, `görüşmek üzere`, `ne zaman gelirsin`, `en kısa zamanda`, `hiç fark etmez`, `ne demek istiyorsun`, `bana öyle geliyor`, `bir şey değil`, `her şey yolunda`, `ne yazık ki`, `bu arada`, `haberin olsun`, `iyi ki varsın`, `ne var ne yok`, `kolay gelsin`, `geçmiş olsun`, `ilk defa`.

(The share in this table is of all the times the two words stood in a row, a sentence that ends behind them counted; it is the share the table will hold, and a little lower than the one in the table above for the same three words.) The result is the same for triples seen 20, 50 or 100 times. Examples of what the table alone would show: `have a nice` → `day · guy · little` (today `to · and · of`); `thank you so` → `much · long · sure` (today `i · you · much`); `her şey` → `yolunda · yoluna · için` (today `yok · var · değil`). The owner's own example is a weak one: behind `as soon as` the order is `i · possible · you`, so `possible` comes with the letter `p`. `sooner or` → `later` follows every time; `the difference` → `between` 34% of the time, `thank you so` → `much` 37%, `have a nice` → `day` 9%.

- **Everyday typing gains little.** Before the first letter nothing in the table's own place, and four to eleven more right words in the middle of 1,389 with the move. After one letter, of 765 words typed straight through with a bar: about 12 words would newly be on the bar and 4 are at risk (the pair's guess was the right one); after two letters 4 and 0. These two are bounds, not a replay. In Turkish sentences nothing is gained in everyday typing at any moment.
- **The gain is on phrases,** in all three languages, and in the test sentences (among the three 32 → 36 of 85).
- **Size.** 4 bytes a triple and about 10 for each two words that have any: triples seen at least 20 times 12.0 MB for the three languages together, at least 50 times 3.7 MB (English 1.6, Swedish 1.2, Turkish 0.9), at least 100 times 1.7 MB (0.7, 0.6, 0.4).
- **Three words before** would put `possible` first behind `as soon as`. Of the 13 phrases of four words or more, 12 already have their last word first with two words.
- **An entry of two words in one tap:** right in both words for 18 of 4,033 places, and where its first word was right the second was wrong about four times as often as right.
- A recording cannot say whether the owner would look at a better bar (their own point, 7.32). This package is judged by them on the phone, on the phrases they know.

**Goals.**

1. **Behind two words that begin a common phrase the bar shows the phrase's next word:** `have a nice` → `day`, `çok teşekkür` → `ederim`, `tack så` → `mycket`.
2. **A word that follows the two words before often enough stands in the middle place,** where the owner looks first, also where HeliBoard has guesses of its own.
3. **While a word is typed the one guess from the words before uses two of them:** behind `as soon as`, the letter `p` shows `possible`.
4. **Where the two words say nothing the bar is today's:** the pairs answer as they do now.
5. **The bench says before the keyboard is touched** what the new bar would have shown in the recordings and on the list of phrases, with the real tables and the real rule.

**Non-goals.**

- An entry of two words in one tap (counted above; the owner's decision of 2026-12-29).
- Three words before.
- A pair's guess (one word before) moved to the middle. It keeps the third place of 7.21; the bench reports what the same rule would do for it, for a later decision.
- Phrases learned from the owner's typing into Eklemeli's tables. HeliBoard's history keeps learning what it learns today.
- The Swedish letters of 7.31: that rule keeps asking the pairs.
- A switch for the new guesses. They follow "Next-word suggestions" as the table's guesses do.
- Everything 7.21 left out: a neural model, a Turkish stem without its suffixes, other languages, typed letters with a mistake.

**Anti-goals.**

- Those of 7.21 hold: a guess is only shown, the space never writes it; no correction, fix or offer loses its place to it; a question to the table costs less than a millisecond per key; no name and no word HeliBoard holds back is a guess; with the suffix bar switched off the bar is stock HeliBoard's.
- A pair of today's tables is lost or gets another weight: 7.31 and the bench's numbers for 7.21 would move.
- The app grows by more than 4 MB.
- The middle place often holds a wrong word where a right one stood before. The bench's rule for the share (below) bounds it.

**Approaches.**

| | Approach | Trade-off |
|---|---|---|
| A | A second level in each language's table: for two words in a row, the words that follow. Its guess stands where the table's guess stands today: third before a word, behind HeliBoard's first two | The smallest change, and the rule of 7.21 that the user's own pairs stand first is kept. But on the owner's phone `day` behind `have a nice` then stands at the side, where they look last, and the count shows no gain there |
| B | **Chosen.** A, and a guess that follows the two words often enough takes the first place, the middle of the bar | The phrase's word is where the owner looks. The price: at that place the table's word stands before a pair HeliBoard learned from the user, against 7.21's rule; the entry that loses the middle moves one place to the side |
| C | Three words before | `possible` first behind `as soon as`. The table is several times larger and 12 of the 13 longer phrases gain nothing |

The owner chose B on 2026-12-29, told "at least about half the time" for the share and the price above.

**The design.**

- **The table.** Each language's file gets a second level beside its pairs: for two words in a row, and for the first word of a sentence together with the sentence's start, the words that most often follow, most frequent first, each with the share of the times it follows (so that the keyboard can tell a strong guess). Triples seen at least a set number of times in the same 150 million words: 50 or 100, set on the bench; the count shows no difference between them on the phrases, and 100 moves a little more cleanly to the middle. One file per language as today, with a new version number; the pairs in it are those of 0.23.1's file with the same weights, built from the counts that are kept (`suffix-engine/data/next/`), and a test compares the two.
- **Counting.** The builder tool counts the triples in the text it counts the pairs in, with the same rules for words, small letters, sentences and marks between words (`Sentences`), and keeps what it counted beside the pairs, so that a table with other limits is made without reading the text again.
- **What is never a guess** is 7.21's list, unchanged and for both levels: a name, a word HeliBoard holds back (by its switch), a word the keyboard does not know, the word before itself. A name or a held-back word may be one of the two words before: the user typed it.
- **The two words before** are read as the word before is today: the last two words in front of the cursor in the same sentence, also across a comma. For the second word of a sentence they are the sentence's start and its first word. Where the second word back cannot be told (a number or a sign like `@` stands there, or the text the keyboard gets is too short), the pairs answer alone.
- **Which table** is chosen as today, by the sentence's language and the word before (7.21). In that table the two words are asked first; the pairs' words follow behind them, so that the list is never shorter than today's.
- **Before a word.** As today (HeliBoard's first two, then the table's best that is not among them, then the rest), with the table's list as above. One new step: where the table's first word comes from the two words before and its share is at least a set value, it takes the first place, and the bar that would otherwise have stood follows behind it. The share is set on the bench by the rule below, and is not under 30%.
- **While a word is typed.** The one guess is, in this order: a pair of HeliBoard's for the word before that starts with the typed letters (as today), the table's best word behind the two words before that starts with them, the pairs' best such word. It takes the place it takes today.
- **Behind a tapped form** that has longer forms (a tapped word of the pack in a Turkish sentence, 7.19 and 7.30) the bar keeps its shape: the longer forms stand where they stand today, so that a second tap reaches them, and the one guess keeps its place (the third, or behind three longer forms where the word usually goes on). The guess is asked with the word before the form and the form, and it does not take the middle there, however strong. Behind any other tapped word the bar is the bar before a word, with the rule above.
- **The start of a sentence** is answered by the pairs as today.
- **Learning and settings.** Unchanged. No new switch.
- **The recording** gives a guess from two words before a kind of its own, and marks one that took the first place by the rule, so that a recording on this version can count how often such a guess is right and how often it is tapped.
- **The bench.** The report of 7.21 (`next.sh`) takes whole files today. It gets a way to leave sessions out and to report sessions apart, named by file and session number on the command line, and counts a session that a later file holds again once. It reads the second word back from the recording and gets rows for: today's tables; the new tables with the guess in the table's place; with the move to the first place at shares of 30%, 40%, 50% and 70%; triples seen 50 and 100 times; the same move for a pair's guess (for later). For each row with a move: how often a guess was moved, how often it was right, and how often the entry that lost the first place was right. A second, small report takes a file of phrases kept in the repository (the 70 above; made up, so they may be shown) and prints for each what the real tables and rule put on the bar behind the words before its last word, with no guesses of HeliBoard's and with two guesses of HeliBoard's that are other words.

**Proof, before the keyboard is touched.** Both reports are run with the tables that will ship. The recordings are those of the count above: everyday typing from 2026-12-06 on, without the hard sentences of 2026-12-25 and with a repeated session once. The test sessions of 2026-12-28 are reported apart and belong to neither the rule nor the lines below. The share and "seen at least" are set on about half of the sessions and read on the other half, and the other way round (`--half`), by this rule: the lowest of the shares 30%, 40%, 50% and 70% at which, over all sessions, the moved guesses are right at least three times as often as the entries that lost the first place to them, and on neither half less often than those entries. If none of the four meets it, the package is built as approach A; if only 70% does, it is built with 70%. Either way the owner is told with the numbers. The package goes into the keyboard if:

- the three tables together are at most 4 MB larger than today's;
- on the recordings the written word stands among the three as often as with today's tables or more, before the first letter and after one letter, over all places; in Turkish and in English sentences alone it is not more than three places under today's at either moment (Swedish is reported; 279 words are too few for a line);
- before the first letter the written word stands in the first place at least as often as with today's tables;
- on the phrases, with no guesses of HeliBoard's, the last word is the first entry for at least 48 of the 70 (the count above expects 53; today's tables 32), and in each language for more phrases than with today's tables.

Below that line the owner decides.

**Tests and the emulator.** Engine tests with a small made-up table: two words that have followers, two words that have none (the pairs answer), the sentence's start with a first word, typed letters, a name and a held-back word among the followers and as one of the two words, a file of 0.23.1's version (it is refused, as any other version is today). Tests of the bar's sharing in the style of `NextWordBarTest` and `SuffixBarTest`: a strong guess before none, one and three guesses of HeliBoard's; a strong guess that is already HeliBoard's second; a guess under the share; while typing beside a learned pair, beside a fix and beside a correction; behind a tapped form. `Sentences`: the two words across a comma, at a sentence's second word, behind a number. On the emulator with the recording APK against 0.23.1 (Turkish with English and Swedish): six of the phrases per language with an empty typing history, and again after a pair behind the same word was typed three times; `as soon as` and the letter `p`; a tapped form; "Next-word suggestions" off; the suffix bar off; and the emulator's lists (`sweep.py`) come out as their baselines, since nothing that is written changes.

**Version.** Package 37, version 0.24.0 (version code 40), built in one piece: builder tool, tables and bench first, then the keyboard, one independent review of the whole branch. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner chose two words before, no entry of two words, and approach B at "about half the time"; on 2026-12-29 they approved the section with the first and the fifth of these put to them, the others not one by one): the share may go down to 30% if the bench's rule allows it (at half, 26 of the 70 phrases reach the middle; at 30%, 40); the rule itself (three times as often right as the entry that lost the place); all three languages get the second level, though Turkish gains only on phrases (it costs 0.4 to 0.9 MB); the table is chosen by one word before as today, and the pairs fill the list behind the two-word guesses; while a word is typed a learned pair of HeliBoard's still comes first; behind a tapped Turkish word that has longer forms the guess stays at the side and the longer forms keep the middle; a pair's guess is not moved to the middle; which recordings count in the proof (the hard sentences and the test sessions do not); no switch; the lines of the proof (4 MB, three places, 48 of 70); the list of phrases goes into the repository.

**Left to the builder.** The file's format and how the share is stored; how the triples are counted within the PC's memory; "seen at least" and the share, by the rule above; how much text before the cursor the keyboard asks for (today 48 characters, which two long words can exceed); how the bench reads the second word back; the names of the new kind and mark in the recording; which phrases are typed on the emulator.

**As built (2026-12-30, version 0.24.0, `docs/wp37-notes.md`).** The proof was reached before the keyboard was touched, on 163 sessions of everyday typing (5,008 places). The rule chose triples seen at least 100 times and a share of 40% (`NextWordBar.STRONG_SHARE = 80` of 200): a guess moved 56 times, right 19 times, the entry that lost the first place right 4 times, on neither half less often right than lost; at 30% the rule is not met (29 against 10), and the tables of triples seen 50 times tie at 40% (22 against 7) and are twice as large. All lines met: the three tables are 1,808,495 bytes larger (7,059,054); the written word is among the three for 840 places against 808 before the first letter and 730 against 724 after one letter, Turkish 226 against 221 and 241 against 242, English 556 against 532 and 438 against 432; in the first place 438 against 418; the last word of 53 of the 70 phrases is the first entry (pairs alone 32; English 23 against 14, Swedish 17 against 10, Turkish 13 against 8), and 33 of them reach the share. The count of this section was reproduced closely, not exactly (1,448 recorded bars with 250 and 104, against 1,389 with 235 and 99: the bench's reader also counts a word that was tapped). On the emulator the six phrases per language show what the phrases report says, strong guesses first and weak ones third behind HeliBoard's two, on a clean install and in incognito; with "Next-word suggestions" off no table guess, with the suffix bar off HeliBoard's bar. A pair typed three times did not come onto HeliBoard's bar on either version, so "a learned pair comes first while typing" rests on the unit tests, as in 7.21. While a word is typed the two words change few bars: `as soon as` and a `p` showed `possible` in 0.23.1 already and `no matter` and a `w` showed `what` (HeliBoard's own guess); `her şey` and a `y` now shows `yolunda` first, where 0.23.1 showed `yap`, `yok` and `ya`. A question to the table costs about 6 µs on the PC with two words before (2 µs with one). The emulator's lists on the final build: 855 of 857 lines as the baseline; the two others are one word with swapped letters, left as typed in a minute in which the emulator stood still, and the list typed again was the baseline's on both versions (the notes say what the log showed). What differs from the section above, and the builder's calls:
- **The share is stored on one byte** per next word, in steps of half a percent (0 to 200), and the file holds no count of a triple: 3 bytes for the next word and 1 for the share. The file's version is 3; the keyboard refuses a file of version 2 as any other.
- **The text the keyboard reads stays at 48 characters.** Where they are used up before the second word back begins, the keyboard does not guess at a cut word: the pairs answer.
- **A moved guess is known by its score** (300, `SuffixBar.STRONG_SCORE`): the recording reads its kind `next2-first` from it, and nothing else does. After the review: where the strong guess is HeliBoard's first guess already, nothing moves and HeliBoard's entry stays (kind `heliboard`); where it was HeliBoard's second, the score is 301 and the kind `next2-first-own2`, and the bench puts the word back among HeliBoard's guesses, so that a recording of 0.24.0 can still be read as the bar of 0.23.1.
- **Behind a tapped form** the two words are the word before the tapped form and the form itself, read from the text before the cursor after the tap's space; where the text does not end in the form, the pairs answer.
- **The bench** knows a repeated session by its start time, takes the halves as every other remaining session of each file, counts a guess as moved only where the first entry changes, and reports the places whose recorded bar names its language (0.15.0 and later) as a group of their own beside the bar the phone showed.
- **Not built, as planned:** three words before, an entry of two words, a pair's guess moved to the first place (estimated at 50%: 32 right against 12 lost, under the rule's three to one).

### 7.34 Swedish letters that are no word, and the pairs the table cut away (owner's decision, 2027-01-01; approved by the owner the same day)

**Intent.** The owner types Swedish `å` and `ä` as a plain `a` (7.31). In the recording of 2027-01-01 one word came out wrong five times of five: they typed `ater`, meant `äter`, and the space wrote `åter`; four times they deleted it and tapped `äter`, once they went back into the word. On 2027-01-01: "wouldn't the keyboard learn after I fix multiple äter to åter? I'd expect to have some sort of learning, increasing the frequency of the words or word pairs similar to swiftkey." Of three candidates put to them they chose two: this rule, and a test of why learned pairs do not come (package 40, not this section). The wish here is that letters which are no word and have more than one marked spelling come out as the word that is meant, from the first time. When the count below showed that the word before alone would not do it, and that the pairs the table of 7.21 cuts away matter more for the words of 7.31 than for these, the owner chose to take both in one package: "c+ makes more sense then".

**What 0.24.0 does today.** The rule of 7.31 is asked only where the typed letters are themselves a word of an enabled language (`MarkedTwins.ask` answers nothing where they are a word nowhere). Letters that are no word stay with the keyboard's own corrector, which looks letters up without their marks and writes the spelling its list counts higher: `åter` (146) over `äter` (132), `förlät` (79) over `förlåt` (77), `jäsa` (90) over `jaså` (47). It does not look at the word before, and it writes the same word again after it was taken back. Where the rule of 7.31 is asked, it asks the Swedish table of 7.21, which holds for each word its 100 most frequent next words; `jag äter` and `han äter` are not among the 100 of `jag` and `han`, and the start of a sentence has no `jaså` among its 100.

**How often.** Counted on 2027-01-01 by scripts outside the repository and by the bench of 7.31 (`twins.sh`), on the Swedish text collection of 7.21, on the words behind its first 150 million (37 and 39 million words), which the table never saw; nothing of the owner's but the last paragraph. Unit: a word of the tried text; "wrong" = the text has another word than would have been written for its plain spelling.

*Letters that are no word.* 219 plain spellings are a word of no shipped list and have two or more marked spellings in the Swedish list; they are 3.27 of 1,000 words of text. Today is modelled as the corrector writing the spelling with the higher number in the list; the emulator's baseline of 7.31 and the recording agree with that model.

| Wrong words per 1,000 words of text | |
|---|---|
| Today: the higher number in the list | 1.24 |
| The word before with the table as shipped, else the higher number | 0.64 |
| The spelling that is more frequent in text, no look at the word before | 0.22 |
| The word before with the table as shipped, else the more frequent in text | 0.20 |
| The word before with every pair seen 20 times, else the higher number | 0.20 |
| The word before with every pair seen 20 times, else the more frequent in text | 0.15 |

- The shipped table has a pair for 49 of 100 such words, the table without the cut for 87.
- The list's numbers are the cause. Six spellings hold 1.02 of the 1.24: `förlat` 0.56, `jasa` 0.18, `ater` 0.13, `vagar`, `arlig`, `arligt`. In the first 150 million words `förlåt` stands 81,855 times and `förlät` 499, `jaså` 25,301 and `jäsa` 30, `äter` 19,445 and `åter` 2,903. For 50 of the 219 spellings the text has another spelling first than the list.
- Of the 1.24, 0.74 are the first word of their sentence (`Förlåt`, `Jaså`).
- For the 38 such spellings that are a word of the Turkish or an English list (`sag`, `halla`, `gang`; 7.31 asks these already) the order of the text does not help: 0.34 wrong with the shipped table and the list's number, 0.39 with the text's order. It is left out for them.

*The words of 7.31, with the cut-away pairs.* The bench of 7.31, run with the tables of 0.24.0 and again with a Swedish table that keeps every pair seen 20 times (it answers the rule's questions as the kept pairs of this section will):

| Per 1,000 words of text | Tables of 0.24.0 | Every pair kept |
|---|---|---|
| Swedish text: marked word left plain | 6.23 | 4.42 |
| Swedish text: right plain word changed | 3.73 | 3.13 |
| Swedish text: wrong one of several marked | 1.66 | 1.06 |
| Swedish text: together | 11.63 | 8.61 |
| Swedish text: a complete word with an offer on the bar | 33 | 57 |
| Turkish text: words written as a twin | 0.0038 | 0.0044 |
| English text: words written as a twin | 0.0028 | 0.0135 |

- The price is in the last row: behind a word that is clearly Swedish the rule writes whatever the reading says, and with more pairs it writes more often in English text (`men at` as `men ät` 99 times, `man at` as `man åt` 57 times in 16.5 million words). It stays under the 0.05 of 7.31.
- The cut-away pairs are few: of the pairs seen 20 times whose second word the rule can ask about, the shipped table holds 39,779 and cuts 16,965 (15,066 for the words of 7.31, 1,899 for the letters that are no word).

*The owner's own typing.* The five `ater` all stood in sentences read as Swedish. Behind the word that stood before them the shipped table has no pair for either spelling in all five, and the table without the cut has `äter` ahead in one. The text's order writes `äter` in all five. On all ten recordings (442 kept words in Swedish sentences) the rule of 7.31 writes the same 41 twins with every pair kept as with the tables of 0.24.0: the gain of the kept pairs is counted on subtitles and is not seen in the owner's typing so far, where about one word would be expected at this size.

All of it is counted on film subtitles and tried on film subtitles.

**Goals.**

1. Letters that are no word and have two or more marked spellings are written as the meant word: at most 0.3 wrong words per 1,000 words of Swedish text on the bench, where the model of today has about 1.24.
2. The owner's five `ater` are written as `äter` when the recording is replayed.
3. The words of 7.31: at most 9.5 wrong words per 1,000 words of Swedish text, where 0.24.0 has 11.6.
4. Turkish and English typing is written as in 0.24.0, within the 0.05 of 7.31.
5. The tables answer every question about the next word (7.21, 7.33) as those of 0.24.0 do, word for word. The bar itself changes in Swedish typing only where a twin is shown: with more pairs the rule of 7.31 offers a twin at about 31 of 1,000 keys in place of 21, and such an offer takes the place of the guess for the typed letters, as every offer does today.

**Non-goals.**

- Learning from what the owner takes back, and from their own pairs (package 40 looks at why HeliBoard's learning does not act; a rule on two take-backs was counted on 2027-01-01 and helps one word in a month of typing, this one).
- Letters that are no word and have one marked spelling (`hjalpa`): the corrector has one choice and writes it.
- The text's order for letters that are a word of another enabled language (`sag`, `halla`): counted above, no gain.
- Kept pairs for Turkish and English: nothing asks for them.
- `ö` typed as `o`, a keyboard without Turkish among its languages, two words before for these words: as in 7.31.

**Anti-goals.** Letters that 0.24.0 leaves as typed (a word the owner taught the keyboard, letters the corrector has no correction for) written as a Swedish word. A table that answers a question about the next word otherwise than 0.24.0's. A Swedish word written in Turkish or English typing more often than 7.31 allows.

**Approaches** (2027-01-01).

- *A. The rule of 7.31 asked for these letters too, with the table as shipped, and the list's number where it has no pair.* No new data. 0.64 wrong per 1,000; none of the owner's five cases.
- *B. A, and where the table has no pair, a small list that ships says which spelling is more frequent in text.* 0.20; five of five. A list of a few kilobytes.
- *C. B, and the table keeps the pairs it cuts away for these letters.* 0.15. Alone not worth the change to the table: 0.05 per 1,000.
- **C+. B, and the table keeps the cut-away pairs for every word the rule can ask about, the words of 7.31 among them. Chosen by the owner.** 0.15 for these letters and 8.6 in place of 11.6 for the words of 7.31 (its approach B of 2026-12-28, left for later there). The Swedish table grows by about 17,000 pairs.
- *Learning from the owner's fixes.* Not chosen for this package; under B their word does not need it.
- *Other numbers in the Swedish list.* The list is HeliBoard's and is replaced with every update of it; and no number decides between `åter` and `äter`, which are both needed.

**The rule for letters that are no word.**

*Which letters.* As 7.31 (two letters or more, letters only, one to four `a`, no capital behind the first, on a keyboard that lacks the key), and: they are a word of no enabled language, neither of the Swedish list nor of another's nor of the pack; and two or more of the spellings of 7.31 ("the twins": one or more `a` read as a letter the keyboard lacks, counted above 0 in the Swedish main dictionary) exist for them.

*When it is asked.* Only where the keyboard's own corrector has a correction for these letters, that correction is one of the twins, capitals aside, and the space of 0.24.0 would write it. Such a correction changes no letter, only a mark, so it is the weakest the keyboard makes (7.26): it yields to the engine's fix, to the keyboard's next suggestion and to the short-word rule where their own rules let them write. That order stays. The rule of 7.31 is asked first, as today; then those three, as today; and only where none of them writes does this rule stand in the corrector's place. So it never makes a correction where 0.24.0 makes none, and never takes one from another rule: it chooses which marked spelling is written where 0.24.0 writes one. Because a Swedish word is written either way, the reading of the sentence's language (7.22) is not asked here: this holds in every sentence and for the first word of a box. The price: where the engine's fix wins over the corrector's twin today (a Turkish word one key away, in a sentence read as Swedish), it wins as before; the emulator's lines show how often.

*The choice.* The candidates are the twins; the typed letters are none.

1. The word before is taken as in 7.31 (the start of a sentence is a word before of its own). The Swedish table is asked for each twin's weight behind it, in its 100 and in its kept pairs (below). The highest weight is chosen.
2. Where no twin has a pair behind that word, where the highest weights are equal, or where no word before can be told: the twin that stands first in the order list (below) among those still equal.
3. A twin the order list lacks stands behind every twin it has; among such twins the higher count in the Swedish list, and then the corrector's own word.

*What is written.* The chosen twin, with the typed first capital, under the space's conditions for a twin (7.31). Where the chosen twin is the corrector's own word, the corrector writes it as in 0.24.0.

*Taking back.* One backspace restores the typed letters. Nothing is remembered and nothing is left alone, as in 7.31. What the keyboard's own history learns from a word that stands is unchanged.

*The bar.* Built at every key as in 7.31, and only at a key where the rule is asked: where another rule's word will be written, the bar is that rule's, as today. The chosen twin stands in the middle with the typed letters beside it; the next twin by the same order takes the third place, so that one tap writes the other spelling, with or without a pair. That place is an offer's place (7.17): the guess for the typed letters (7.21) gives way there as it does to every offer. A word that HeliBoard's own suggestions already show is not shown twice.

**The order list.** For every plain spelling that is no word of the Swedish list and has two or more marked spellings in it (257 today, the 38 of another list among them; the rule reads the list only where the letters are a word of no enabled language): its marked spellings, the most frequent in the text first. The times are counted by the builder tool on the text the pairs were counted on (the first 150 million words) and kept beside the pairs in `data/next/`. The kept pairs of that folder have no times with them, so the text is read once more; as for the second level of 7.33, the pairs and names of that reading must be the kept ones, or the build stops. Equal times go by the higher count in the list. It ships for Swedish only.

**The kept pairs.** The Swedish table gets a third part: every pair seen 20 times or more that the cut of 100 next words per word left out and whose second word is a word the rule can ask about. Those are the words of the Swedish list (counted above 0, small letters) that share their plain spelling with another such word: the marked spellings, and the plain spelling where it is a list word (`har` with `här` and `hår`; `åter` with `äter`). About 3,100 words and 17,000 pairs today. Words whose plain spelling has no second reading (`hjälpa`) are not among them. What the table strikes from its own pairs (names) is struck from the kept pairs too.

- `NextWords.weight` answers from the 100 and from the kept pairs; for the rule the two are one table. Every other question (`after`, `afterTwo`, `share`, `followers`, `pairs`) reads what it reads today and answers as with the table of 0.24.0.
- The file's version becomes 4. The Turkish and English tables are written in the same version with no kept pairs. The reader takes version 4 only: the tables ship inside the app.
- The rule of 7.31 itself is unchanged; it gets more pairs. That changes what it writes (the table above), what it offers on the bar (57 offers per 1,000 Swedish words in place of 33), and where the narrow place behind a clearly Swedish word writes.

**The recording.** The keyboard's line names the chosen twin as in 7.31; what let it be written gets a third value beside `read` and `before`, for "the corrector was about to write a twin". The replay takes the recorded twin as a fact, as for 7.31, and writes it under the rule of 0.25.0 or later (`Replay.ruleOf`); it cannot ask the rule itself, having neither the word before nor the table. What the new rule would have written in files of older keyboards is the recordings' row of `TwinReport` (proof 4), which has both and takes the corrector's own word from the file (the keyboard's line names it since 0.20.0, the bar's line before).

**In the code** (names are the builder's). `MarkedTwins.Facts` gets the corrector's correction (null where it has none) and the order list's answer for plain letters; `MarkedTwins.ask` gets the branch for letters that are a word nowhere, with a place and a step of its own. `NextWords` and `NextWordsWriter` get the third part; the builder tool (`next-count`, `next-pack`) counts the times of the words with a second reading, writes the order list and keeps the pairs; `build-next-words.sh` hands it the Swedish dictionary for the list of those words, as it hands the dictionaries to `held-back` today. In the keyboard the rule is asked where it is asked today (`Suggest.kt`, through `SuffixBar.twin` and `SuffixChain.markedTwin`), with the first suggestion where it is the corrector's correction. `TwinReport` gets the rows of the proof; it models the corrector on public text as the spelling with the higher count, which is the model of the count above.

**Proof, before the keyboard is touched.** The tables, the order list, the rule and the bench's report are built first. The build stops and the owner hears the numbers if one of these is not reached:

1. Swedish text behind the first 150 million words, the sentence taken as read as Swedish, the words of 7.31: at most 9.5 wrong per 1,000 words, of them at most 4.0 right plain words changed; the row for today between 95 and 115 as in 7.31.
2. The same text, letters that are no word with two or more twins, the corrector modelled as the higher count: the model of today between 1.0 and 1.5 wrong per 1,000 words; under the rule at most 0.3. The report lists the 25 spellings with the most wrong words under the rule.
3. Turkish and English text, the sentence taken as not read as Swedish: at most 0.05 words written as a twin per 1,000 of each, with the most frequent ones listed. The new branch is not asked there (the text has no corrector); the row is for the kept pairs.
4. The recordings. Kept words of sentences that hindsight takes as Turkish or English: at most 2 changed in all. The cases of the new branch (the phone's corrector wrote a twin of letters that are a word nowhere and have two or more): how many the rule writes as another twin, and for how many of those that twin is what stood there in the end. "In the end" follows a word that was taken back to what was typed or tapped in its place; the recordings' row of 7.31 follows typed words only and is extended for taps, since the owner tapped four of the five. A word that was changed later through the cursor cannot be followed and is counted on its own. The owner's five `ater` must be among the cases, and the rule must write the `ä` spelling for all five; at least four of them must count as what stood there in the end. Counts only. More kept words changed than words made what the owner ended with stops the build.
5. The bar in Swedish text: a complete word shows an offer for at most 1 word in 10. Turkish and English text: a twin on the bar at any key of at most 1 word in 1,000.
6. The next-word guesses: the benches of 7.21 and 7.33 (`next.sh --proof` on the recordings, `phrases.sh`) print the same numbers with the new tables as with those of 0.24.0, and the pairs that `NextWords.pairs` lists are the same for all three languages. The reader of version 4 refuses the tables of 0.24.0, so their outputs (the two benches and a dump of the pairs) are saved first, before the reader is touched, from the tag `v0.24.0`.
7. The Swedish table grows by at most 250 kilobytes.

**Tests and the emulator.** Engine tests with made-up counts: `ater` behind a word with a pair for `äter`, behind one with a pair for `åter`, behind one with none (the order list), at the start of a sentence, with the corrector's word being each of the two, with no correction (nothing asked), with a correction that is no twin (nothing asked), letters with three twins (`halla` where it is a word nowhere), a twin the order list lacks, a capital, a keyboard that has one of the two keys, letters that are a word of another language (the rule of 7.31 as before). `NextWords`: a kept pair answers `weight` and is in no answer of `after`; a table without kept pairs; a file of version 3 is refused. In the keyboard `SuggestTest` (the rule writes in place of the corrector's twin; a word the corrector leaves stays; the third place), `RecordingLinesTest`, `ReplayTest`. The emulator's twin list (7.28, 7.31) gets lines, typed with 0.24.0 first as the baseline: the 15 most frequent of these spellings, each behind a word that speaks for one spelling, behind a word that speaks for the other, and as the first word of a sentence; `Förlat` and `Jasa` as the first word of a box left in Turkish and of one left in English; `ater` taken back with a backspace and typed again; a tap on the third place; ten lines with words of 7.31 behind a word whose pair the table of 0.24.0 cut away, chosen from the bench's report. The whole sweep is typed: the change is in the tables and in shared code at the space.

**Version.** Package 39, version 0.25.0 (version code 41): the builder tool, the tables and the order list, the rule and the bench first, the proof, then the keyboard, the full sweep, one independent review of the whole branch. A changelog section, a news file for the version (the Turkish one in the voice of the earlier ones), a paragraph in the README. Merge, push and release each wait for the owner's word.

**The builder's calls in this section** (the owner chose C+ and was shown five calls on 2027-01-01 without correcting them; the first of these takes one of the five back): the rule is asked wherever the space of 0.24.0 would write the corrector's twin, not only in a sentence read as Swedish, and only there, behind the engine's fix, the next suggestion and the short-word rule; the typed letters are no candidate; the order list decides before the list's count and only for letters that are a word nowhere; the other twin always has the third place; the kept pairs serve the narrow place of 7.31 too, at the price shown for English text; the bar's next-word guesses do not read the kept pairs; a tapped word counts as what stood there in the end; the proof's seven lines and their numbers.

**A reader's check** (a fresh reader, asked to plan from this section against the code, 2027-01-01) found three things, all worked in above: the section did not say whether the new rule stands before or behind the rules of 7.26, to which a correction that changes only a mark yields today; the recordings' row followed typed words only, so the owner's four taps would not have counted; and goal 5 read as if the bar never changed, while more offers of a twin take the place of a guess. It also showed that the text has to be read again for the times, and that the outputs of 0.24.0 have to be saved before the table's reader changes.

**Left to the builder.** The names. Where the order list is stored (a part of `sv.next` or a small file beside it) and how the keyboard reads it. The layout of the kept pairs in the file. How the corrector's word reaches the rule at every key. The value's name in the recording. Whether `TwinReport` reads the corrector's model from the dictionaries it already opens.

**Set in the build** (2027-01-01; results in `docs/wp39-notes.md`).

- The proof was reached on all seven lines before the keyboard was touched. Swedish text, the words of 7.31: 8.61 wrong per 1,000 words (11.63 with the table of 0.24.0), of them 3.13 right plain words changed. Letters that are a word nowhere: 1.26 wrong under the model of today, 0.17 under the rule. Turkish text 0.004 words written as a twin per 1,000, English 0.014. The recordings: none of 5,666 kept Turkish and English words changed; five cases of the new branch, the owner's one word each time, the other twin written for all five and for four of them what stood there in the end. The bar: an offer at 60.5 complete Swedish words per 1,000. The next-word benches and the pairs as with the tables of 0.24.0. The Swedish table 142,444 bytes larger.
- The order list is a small text file beside the table, `sv.order`: 261 lines, the twins of a plain spelling in the order of their times in the text, no counts. The keyboard reads it once at its start; without it the list's count decides.
- The words the table keeps pairs for are the list's words that share their plain spelling with another, limited to what the rule can be asked about (letters only, two or more, at most four places for a mark): 3,603 words, 17,271 kept pairs. The kept pairs are rows of eight bytes behind the second level, sorted and found by a search.
- The corrector's word reaches the rule where HeliBoard's correction stands and changes no letter (the respelling of 7.26). With correction off, in a word taken up again and at a key where the corrector has no correction, nothing is asked and nothing of the branch is shown.
- The value in the recording is `corrector`. Where the rule chooses the corrector's own twin the line names the other twin as an offer, without `by`.
- `TwinReport` models the corrector from the dictionaries it already opens (the higher count); for the recordings it takes the corrector's own word from the file. "In the end" follows a taken-back word past words that were taken back themselves; a cursor placed right behind a word counts as in it.
- The emulator's lines are a list of their own (`twin-choice-list.txt`, 62 lines): 43 as meant with 0.24.0, 60 with 0.25.0. The whole sweep (13 lists, 919 lines) with the signed 0.25.0: twelve lists as their baselines line for line, and in the list of 0.23.0 (`twins`, 93 lines) six lines changed, all to the meant text (86 → 92 as meant; four by a kept pair, two by the new rule; typed twice). Nothing Turkish or English changed (`docs/wp39-notes.md`).
- **Found on the emulator, not built:** `Förlat` as the first word behind a Turkish or an English sentence stays as typed, as in 0.24.0. The keyboard takes the letters for a foreign word that can carry Turkish endings there and keeps such a word as typed, so its corrector is about to write nothing and the rule is not asked. Asking the rule where the keyboard holds its own corrector back would write where 0.24.0 writes nothing; it is put to the owner as a question.

### 7.35 The sweep in half the time (the owner's choice, 2027-01-01; approved by the owner 2027-01-02)

**Why.** The sweep of 7.28 had grown to 919 lines in 13 lists and took about three hours with 0.25.0. The owner waits for it before every release ("these sweeps are taking so much time") and asked for a package that makes it faster. It is tooling only: no list, no baseline and no code of the keyboard changes, so it has no version and no news text.

**Where the time goes (measured on the emulator with 0.25.0, 2027-01-01).** The sweep is 13,000 touches in 700 boxes, with 13 clean starts.

| Part | Measured | Share of the sweep |
|---|---|---|
| The script's pause after every touch | 0.45 s | about half |
| The keyboard's own work for a key | about 0.2 s (0.47 s in the first minute after a boot) | about a fifth |
| Reading the box after a line (`uiautomator dump`, which waits a second for a quiet screen) | 2.3 to 3.9 s | about a quarter, with the 0.6 s wait before it |
| Emptying the box | 1.2 s, of which 0.8 s are waits | the rest, together with |
| A clean start | about 85 s (three starts of 24 s) | the clean starts |

Sending a touch costs 0.02 s where no key is. Of the 13,000 touches 9,610 are followed by a letter or a digit, and 3,390 by a space, a mark, a backspace, a tap on the bar or the end of the line.

**Approaches.**
- *One open channel for the touches* (the first idea: `sendevent`, or one program on the emulator that sends them). Not taken: the sending is 0.02 s of a touch; what takes the time is the pause and the keyboard.
- *Compiling the keyboard's code on the emulator after the install.* Tried: the time for a key did not change.
- *Two emulators that share the lists.* Not now: one emulator typing without pauses kept the computer's 12 threads about three quarters busy, and a stalled emulator shows as lines that differ. Not tried with two.
- *Pace by what follows, and a reader for the box* (taken, the owner's approval): the waits go where the keyboard needs them, and the box is read by a program that is already running.

**What changes.**
1. **The pause depends on the touch that follows.** Before a letter or a digit a short pause; before a space, a mark, enter, a backspace, shift, the key that changes the page, a tap on the bar, and behind the last touch of a line, the full pause. The keyboard has to have its words ready before a key that writes one or taps one; between two letters it only has to have taken the key, and the touch itself already waits for that. The values are found by typing (the builder's call), starting from 0.05 s and 0.45 s.
2. **A small program on the emulator reads the box.** `suffix-engine/emulator/helper/` holds its source (Java, run by the emulator's `app_process`, as `uiautomator` itself is); the sweep builds it with the tools of the Android kit when it is missing or older than its source, into a folder git does not keep, and starts it once per list. It reads the same thing the screen dump reads: the text of the first text box on screen as the accessibility service sees it (an empty box reads as its hint, as before). It connects to that service for each read and lets go of it again, as the dump does: while the keyboard is typed on, no accessibility service is on, as on the owner's phone. A read is repeated until two in a row say the same, so that a late answer of the text box is not missed. Where the program cannot be built or started, the scripts read with the screen dump as before and say so.
3. **Emptying the box** waits less and is checked: the box is read, and emptied again if it still holds text.
4. **A clean start** keeps its three starts (the first start after cleared data can read half a word list). Each wait ends when what it waits for is there (the keyboard shows; the word lists on disk no longer grow), with the old wait as the upper limit. The third start, the one that is typed on, keeps a fixed wait for the lists to be read.
5. **The old pace stays** as a switch (`--steady`): every touch followed by the full pause. A line that differs can be typed at the old pace before anyone reads code.

**Proof.** With the signed 0.25.0 the whole sweep at the new pace comes out as the baseline, line for line, two times in a row, and nothing is taken over with `accept`. A line that holds only at the old pace gets a longer wait by a rule that names why; the baseline is not moved to fit the pace. The time of both sweeps is written down beside the 185 minutes of the old pace.

**Expected.** About half the time: about an hour and a half for everything, about 40 minutes for the quick part (80 today). It is a sum of the measured parts, not a promise; the keyboard's 0.2 s for a key is the floor no pause gets under.

**What it does not do.** It types the same lines, so a list of 181 names still takes its keys. Which lists are typed before which release stays as 7.28 has it.

**What was settled while building (2027-01-02; `docs/wp41-notes.md`).**
- *The proof was reached.* The whole sweep with the signed 0.25.0, typed twice in a row: 919 lines as their baselines both times, no line typed a second time, nothing taken over with `accept`; 99 and 101 minutes against 185. That is a little more than half the time, not half: the expected sum left out the two points below.
- *The waits are 0.05 s before a letter and 0.45 s before a key that writes, before a tap on the bar and behind a line.* No wait at all before a letter saved 2 minutes in 22 and left no room; a longer wait before a tap on the bar was not needed.
- *Against item 4, the waits for the keyboard to show stay fixed.* What the emulator reports about the keyboard is not to be trusted in the first seconds after it was stopped and selected again, and a keyboard that shows at once is hidden again when the message app comes to the front; two versions with a condition left the keyboard hidden. Only the wait for the word lists ends on a condition (the copied lists no longer change), and a fourth start is made if they differ between the second and the third. A clean start takes 66 s, 85 before.
- *Against the proof's rule for a line that holds only at the old pace, the list `space` is typed the old way as a whole.* Its last four lines tap one word, and the engine takes a learned word back only within a minute, so what the bar offers at the fourth tap follows the minutes the list took. No wait reproduced the old timing (a longer wait before the tap: the same line differs; five seconds behind each line that teaches: three other lines change). The baseline was not moved.
- *The program holds the accessibility service from the read behind a line until the next emptying is checked,* not for the read alone: connecting for each read failed most times. Every line is still typed with no accessibility service on.
- *The review's finding:* a program that was given up is ended on the emulator, and a screen dump removes the file of the dump before, so that a dump that fails cannot be read as a line's text.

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

**Settled in work package 7** (see `docs/wp7-notes.md`), to be tuned on the phone:

- **The picture of the keys** comes from the letter keys on screen, in the units of package 6; `Suggest.kt` hands the engine the touch points HeliBoard already stores for the word being typed.
- **The word composer remembers how many letters came from a tapped form** (`getKeptLetters`), a marked addition to a HeliBoard file. Those letters are never replaced.
- **A fix for a typo that still begins a word** takes the centre slot only when the space will write it, under the conditions of package 6, except that a continuation in the pack's own language does not hold it back.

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
| 7 | Where the finger landed, and several wrong letters (7.11; owner's decision, 2026-12-01). Built in two halves with a stop between: the engine with the terminal measurement, then the keyboard | A word with two wrong letters is fixed at the space; in a rare word, a wrong letter typed near the border of its key is fixed and the same letter typed in the middle of the key is left |
| R | Recording mode (7.12; owner's decision, 2026-12-01), before package 8 | Switch recording on in a chat, see the red dot, share the file, and get a summary of the session from the PC |
| 8 | The corrections the keyboard missed, and a bench that replays a recording (7.13; owner's decision, 2026-12-06, in place of "learning the owner's tapping habits", which the first recording measured as no gain). Built in two halves with a stop between: the bench and the engine on the PC, then the keyboard | A digit hit for a letter is fixed at the space (`yapı5or` → `yapıyor`); a table that says, per kind of mistake, how many of the recorded misses are now fixed and how many right words are broken |
| 9 | Turkish letters from plain typing (7.14; owner's decision, 2026-12-07), for people who write Turkish on a US layout. Built in two halves with a stop between: the engine with the terminal measurement, then the keyboard | `ogre` on a US layout offers `öğret`, `öğren` and `öğrenci`, and the space writes `yapacaklarindan` as `yapacaklarından`; a Turkish layout behaves as before |
| 10 | A comma or a dot sits behind the word, and a space follows it (7.15; owner's decision, 2026-12-08). Built in one piece | `Gelirken ` and a comma give `Gelirken, ` on the screen at once, also after a word tapped from the bar; with HeliBoard's setting off nothing changes |
| 12 | Names with an apostrophe before the suffix (7.16; owner's decision, 2026-12-10). Built in two halves with a stop between: the engine with the terminal measurement, then the keyboard | `ankaraya` and a space give `Ankara'ya`; after `Ankara` the bar offers `Ankara'ya · Ankara'da · Ankara'nın`; a typed `Ankara'ya` keeps its apostrophe |
| 13 | A digit hit for a letter in a word of another language, and an offer that can be seen (7.17; owner's decision, 2026-12-15). Built in one piece: bench and engine first, then the keyboard | `toge4her` and a space give `together` while `win10` stays; a typed word that may be a slip of a far more common word shows that word among the three on the bar |
| 17 | Settings that help from the first word (7.18; owner's decision, 2026-12-15). Built in one piece | On a phone where no setting was touched, a typo in a search field is fixed at the space, the bar shows words in the browser, and `gelirken,` shows its space at once |
| 19 | A space after every tap, and fill words of the sentence's language (7.19; owner's decision, 2026-12-17). Built in one piece | `yap` tapped from the bar is followed by a space, and the next word typed at once stands apart; `yapacak` can still be reached by a second tap; before a word in a Turkish sentence the bar no longer shows `the` and `to` |
| 21 | Letters that are no word, and the keyboard's own first suggestion (7.20; owner's decision, 2026-12-21). Built in one piece: bench and engine first, then the keyboard | In an English sentence `wjst` and a space give `what` when the touches speak for it, and a random string stays; a table that says how many of the recorded typos are now fixed and how many kept strings are changed |
| 14 | The next word from the word before (7.21; owner's decision, 2026-12-22). Built in one piece: builder tool, table and bench first, then the keyboard | Before a word and after its first letters the bar shows a word that often follows the word before (`teşekkür` → `ederim`); a table that says how often the new bar would have been right in the recordings |
| 23 | The recorder reminds, and starts by itself in Gemini (7.23; owner's decision, 2026-12-23). Built in one piece; only the recording APK changes | In an app recorded in before, a red ring stands in the arrow's place and one tap starts the recording; in the Google app (Gemini, and its search) the dot is red without a tap; the Record key closes the toolbar; text that was not typed is dots in the file |
| 24 | Small fixes: softened forms, one capital, and boxes that do not say they are text boxes (7.24; owner's decision, 2026-12-24). Built in one piece | With `kitabım` written often, `kitap` offers it first; `YAPACAK` typed once with caps lock is not offered in capitals from then on; a new contact's name box in Google's contact app has a bar and is corrected (the owner's phone shows that) |
| 18 | The first start: which languages, and what the bar does (7.25; owner's decision, 2026-12-24). Built in one piece | A fresh install asks "Which languages do you type in?" with Turkish and the phone's languages ticked and makes one keyboard of the answer; a second page shows the bar in three lines with a box to try it in; an update asks nothing |
| 27 | A correction that changes no letter (7.26; built 2026-12-24 at the owner's word to go on while away, the design not read by them yet). Built in one piece: count, bench and engine first, then the keyboard | Where HeliBoard would write `TC` for `tc` or `dör` for `dor`, the engine's fix or the next suggestion is written when the touches speak for it; a table that says what the rule does with the 57 such corrections of the recordings |
| 28 | A short word with one key beside the meant one (7.27; the owner chose the setting "common words only" on 2026-12-24). Bench and engine first, with a check on the recordings before the keyboard was touched | `ib` typed with the touch leaning towards `n` comes out as `in` | 0.21.0 |
| 29 | A list the emulator types before each version, and small leftovers (7.28; the owner's choice, 2026-12-24). The lists of the packages in one command, a baseline per list, two new lists | `sweep.py run <apk>` types 732 made-up lines and names every line that came out other than with the last version | (no version; with the next) |
| 30 | Ready for F-Droid (the owner's choice, 2026-12-24; `docs/wp30-notes.md`). The store folder holds Eklemeli's own texts and pictures, a recipe was tried with F-Droid's tools | F-Droid's scanner finds nothing, and the app built from the tag equals the published APK | (no version) |
| 31 | Two fixes from a test on the phone (`docs/wp31-notes.md`; the owner's word, 2026-12-25). A longer form tapped for the only word of a box keeps the letters both forms share; the space writes no correction that splits the typed word | Tests with a box that starts over when emptied; the emulator's lists come out as the baseline. The app in which it was seen is not on the emulator | 0.21.1 |
| 32 | Two neighbouring letters in the wrong order, and a name typed with its mark (7.29; the owner's word, 2026-12-25; `docs/wp32-notes.md`). Letters that are no word are written as the common word of the pack they are with one pair turned; a name typed with its apostrophe keeps the suffix that was typed | On the six recordings the rule writes 5 words: 3 the owner had fixed by hand to that word, 1 marked as a slip, 1 open. The emulator's lists: all 732 earlier lines as the baseline, the `Ankara'da` line now as hoped, and 9 new lines | 0.21.2 |
| 33 | Swapped letters over a word of another language with an ending, and the recorder starts by itself in Duolingo (7.29 and 7.23; the owner's word, 2026-12-27; `docs/wp33-notes.md`). Counted on the seventh recording first | On the seven recordings the change writes 3 words: 2 the owner had fixed by hand to that word, 1 a slip that had stayed and was meant as that word (the owner's mark, 2026-12-27). The emulator's quick lists: all 103 earlier lines as the baseline, and 6 new lines | 0.21.3 |
| 34 | A space after every tap, whatever the word (7.30; the owner's word, 2026-12-27; `docs/wp34-notes.md`). A tapped word that is not Eklemeli's own went through HeliBoard's pick, which only owes the space; now it is written at once and marked like the space behind a tap of the chain | On the recordings made on 0.13.0 or later: 249 taps in 2,143 words, 129 of them with the space only owed. The emulator's lists: all 747 earlier lines as the baseline, and 9 new lines | 0.22.0 |
| 36 | Swedish `å` and `ä` from a plain `a` (7.31; the owner's decision, 2026-12-28; `docs/wp36-notes.md`). On a keyboard without those keys, with Turkish and Swedish among its languages, the space writes the marked word where the sentence is read as Swedish or the word before is clearly Swedish and the shipped table of word pairs chooses; nothing is remembered. The rule and its proof on the bench came first | Swedish text: 105 wrong words per 1,000 today, about 12 under the rule; Turkish and English text under 0.005 changed words per 1,000; no kept Turkish or English word of the recordings changed. The emulator's lists: of 756 earlier lines 754 as the baseline and 2 Swedish lines changed as meant; 101 new lines, 86 of the 93 on the Turkish layout as meant (47 with 0.22.0) | 0.23.0 |
| 38 | The bar without the wait (7.32; the owner's decision, 2026-12-29; `docs/wp38-notes.md`). The bar is refreshed right after a key, not 100 ms later; a held key and a word taken up again keep the wait; one setting brings the old wait back | The owner types some days each way. On the emulator the time from a key to the bar's new words with the setting on and off, a held backspace, and the lists against their baselines (the notes have the numbers) | 0.23.1 |

| 37 | The bar looks two words back (7.33; the owner's decision, 2026-12-29; `docs/wp37-notes.md`). Each language's table gets a second level, for two words in a row; a guess that follows them often enough takes the middle place. Builder tool, tables and bench first, then the keyboard | `have a nice` shows `day`, `çok teşekkür` shows `ederim`, and behind `as soon as` the letter `p` shows `possible`; a table that says what the new bar would have shown in the recordings and on a list of 70 phrases | 0.24.0 |
| 39 | Swedish letters that are no word, and the pairs the table cut away (7.34; the owner's decision, 2027-01-01). Where the keyboard's own corrector is about to write one of several marked spellings (`ater`: `åter`, `äter`), the word before chooses, and a small list of which spelling is more frequent in text where no pair speaks; the Swedish table keeps the pairs it cut away for the words the rule asks about. Builder tool, tables and bench first, then the keyboard | `ater` comes out as `äter`, `Förlat` as `Förlåt`, `Jasa` as `Jaså`; a table that says what the rule would write on Swedish text and in the recordings. **Built 2027-01-01** (`docs/wp39-notes.md`): letters that are no word written wrong 1.26 → 0.17 per 1,000 Swedish words, the words of 0.23.0's rule 11.6 → 8.6; 0 of 5,666 recorded words changed against what was kept; emulator 43 → 60 of the 62 new lines as meant, the older lists unchanged but for six Swedish lines that came right. `Förlat` as the first word behind a Turkish or an English sentence stays as typed (not built, the owner's question) | 0.25.0 |
| 41 | The sweep in half the time (7.35; the owner's choice, 2027-01-01). Tooling only: the pause after a touch depends on the touch that follows, a small program on the emulator reads the box, emptying and clean starts wait for what they need. No list, baseline or keyboard code changes; no version | `sweep.py run <apk>` types the same 919 lines against the same baselines in about half the time. Done on 2027-01-02: twice in a row as the baselines, 99 and 101 minutes against 185 (`docs/wp41-notes.md`) |

**State on 2027-01-02:** package 41 (7.35) is built (`docs/wp41-notes.md`): the whole sweep with the signed 0.25.0 came out as its baselines twice in a row, in 99 and 101 minutes against 185. Two points differ from the design and are written under 7.35: the waits for the keyboard to show stay fixed, and the list `space` keeps the old pace. One independent review; its one finding in the code is fixed. No version. Package 39 was released as 0.25.0 on 2027-01-01.

**State on 2027-01-01 (evening):** package 39 (7.34) is built as version 0.25.0 on a local branch (`docs/wp39-notes.md`): the proof was reached on all seven lines, the emulator types 60 of its 62 new lines as meant (43 with 0.24.0) and its older lists as before but for six Swedish lines that came right, one independent review found no defect in the keyboard's path. It is not merged and not released: each waits for the owner's word. Open: `Förlat` as the first word behind a Turkish or an English sentence, which stays as typed.

**State on 2027-01-01:** package 39 (7.34) was designed after a count on Swedish text and on the recording of that day: the word before alone does not reach the owner's word, a list of the more frequent spelling does, and the owner chose to keep the table's cut-away pairs for the words of 7.31 as well. The owner approved the section the same day, with the builder's calls and the three prices named to them. Nothing of it is built.

**State on 2026-12-30:** package 37 (7.33) is released as version 0.24.0 (`docs/wp37-notes.md`): the bench's proof was reached on all lines with triples seen at least 100 times and a share of 40%, the tables are 1.8 MB larger, the keyboard asks the two words before at the three places of the bar, and the recording names such a guess. The emulator's lists: 855 of 857 lines as the baseline on the final build; the two others were one word in a minute in which the emulator stood still, and the list typed again was the baseline's on 0.23.1 and on 0.24.0. The owner said on 2026-12-29 that it may be released once it is done. Open: their phone test and a recording on 0.24.0.

**State on 2026-12-29 (evening):** package 38 was released as 0.23.1 at the owner's word. Package 37 (7.33), the bar looks two words back, was designed after a count (size of the table, the bars the phone really showed, 70 stock phrases); the owner chose the approach in which a strong guess takes the middle place. Nothing of it is built.

**State on 2026-12-29 (later):** package 36 was released as 0.23.0 at the owner's word. Package 38 (7.32), the bar without the wait, is built as version 0.23.1 on a local branch (`docs/wp38-notes.md`); it is not merged and not released: each waits for the owner's word. Chosen next by the owner: package 37, the bar looks two words back (counted on 2026-12-29: about one point in everyday typing, seven to nine on stock phrases; an entry of two words was counted and is not built).

**State on 2026-12-29:** package 36 (7.31) is built as version 0.23.0 on a local branch (`docs/wp36-notes.md`): the bench's proof was reached on all four lines, the keyboard writes Swedish `å` and `ä` for a plain `a` at the space, the recording names the twin, and the whole sweep was typed on the emulator with the signed APK. An independent review found no defect in the keyboard's code; its finding about one of the bench's counts was fixed, and the number moved from 11.3 to 11.6. It is not merged and not released: each waits for the owner's word. Open for the owner: the builder's calls of 7.31, the price (a right plain word changed about 4 times in 1,000 words of Swedish), and their phone.

**State on 2026-12-28:** package 34 (7.30) is built as version 0.22.0 (`docs/wp34-notes.md`): every word tapped on the bar gets its space at once while Turkish is one of the keyboard's languages, and what follows that space (a letter, a comma, a typed space, a backspace) behaves as behind a tap of the chain. An independent review found no lost or double space; its points about the bar and about an apostrophe behind such a tap were fixed. Two points were put to the owner with a count (the notes have it): the space of a tap stays in front of an Enter that searches or sends, and an apostrophe behind a tap of the chain stays behind the space; neither case occurs in the recordings, and both stay as built. The owner said to merge and release it: 0.22.0. Open: the owner's phone test, and a recording made on 0.22.0.

**State on 2026-12-27:** a seventh recording (770 new words, everyday typing, most of it on 0.21.2) is the first independent look at 0.20.0 to 0.21.2: hand fixes after the space fell to 4.7% of words (7.8% in the fifth recording) and corrections taken back to 10.9% (16.7%). It showed two turned pairs the rule of 0.21.2 had not written; version 0.21.3 (7.29, `docs/wp33-notes.md`) closes that gap and adds Duolingo to the apps where the recorder starts by itself (7.23).

**State on 2026-12-25 (evening):** version 0.21.2 (7.29, `docs/wp32-notes.md`) adds the one rule the count of the sixth recording left standing, two neighbouring letters in the wrong order, and repairs the line the emulator's list had shown: a name typed with its apostrophe is no longer changed into another form of the name. Open: the owner's mark for the one word the rule writes that they kept, and a recording on 0.21.2.

**State on 2026-12-25 (later):** a sixth recording, hard sentences typed to a chat app, showed two defects, fixed as version 0.21.1 at the owner's word (`docs/wp31-notes.md`): a second tap on the bar could empty a box whose only word it replaced, and the space could split one long typed word into several. A rule for a missing or extra letter was counted with the owner's marks and is not built (14 slips against 36 right words); a rule for two swapped letters waits for a count on the bench. Open: the owner's phone test of the first fix, which the emulator cannot show.

**State on 2026-12-25:** package 29 (7.28) is built without a version of its own (`docs/wp29-notes.md`): the emulator types all lists in one command against a baseline recorded with 0.21.0, and one leftover of packages 21 and 28 is fixed in the engine (the mark of a word taken back, at a sentence start), which the phone does not show. Package 30 prepared the F-Droid listing (`docs/wp30-notes.md`); the request to F-Droid is the owner's to make, and F-Droid asks for six months in public first. The web page and the store texts were brought up to 0.21 and wait on a branch for the owner's reading of the Turkish.

**State on 2026-12-24 (late night):** package 28 (7.27), a short word with one key beside the meant one, is built as version 0.21.0 (`docs/wp28-notes.md`). The owner approved the rule and its setting; the check on the bench was met (21 right, 5 broken). The owner read the report (the count, the review's fixes, what to expect on the phone, the builder's calls) and said to push and release it: 0.21.0. Open: the owner's phone test, and a recording made on 0.21.0 as the first independent look.

**State on 2026-12-24 (night):** the owner read the report of package 27 (what was found, what the rule does on the recordings, the builder's calls) and said to merge and release it: 0.20.0. Open: the owner's phone test, a recording made on 0.20.0 as the first independent look, and the short words with one neighbouring key wrong as a package of their own.

**State on 2026-12-24 (evening):** package 27 (7.26), a correction that changes no letter, is built as version 0.20.0 on a local branch (`docs/wp27-notes.md`). The owner chose the package and said to go on building while away; the design itself, which changed twice under the numbers, they have not read. It is not merged and not released: both wait for their word.

**State on 2026-12-24 (noon):** package 18 (7.25), the first start, is built as version 0.19.0 from the night's draft and the owner's three answers of the morning (the page, no tick for English on a phone in Turkish only, the box to try), with the settings line that opens the second page again and a Swedish wording (`docs/wp18-notes.md`). It is not merged and not released: each waits for the owner's word, and the Turkish texts for their reading.

**State on 2026-12-24 (morning):** package 24 (7.24) is built as version 0.18.0: the two engine changes of the night with the owner's answers of the morning (keep both; no `I'll` rule until more recordings), and boxes that do not say they are text boxes (`docs/wp24-notes.md`). It is not merged and not released: each waits for the owner's word. Only the owner's phone can show the contact app. The same morning the owner shelved package 15 (the count showed too few cases) and approved the draft of package 18.

**State on 2026-12-24:** version 0.17.1 is no package: it fixes defects found by reading the keyboard's and the bench's code, each with a test that failed first (`docs/fixes-0.17.1-notes.md`). The bench now reads a tapped word as a place, which moves the counts of 7.21 and 7.22 a little on the same recordings; both gates still hold.

**State on 2026-12-23 (night):** package 23 (7.23), the recorder that reminds and starts by itself in Gemini, was designed, with the owner's two answers of the same night (the whole Google app records by itself; pasted text is written as dots); nothing of it is built.

**State on 2026-12-23 (night):** package 23 (7.23) is built as version 0.17.0: the recording APK reminds with a red ring, starts by itself in the Google app and writes dots for what was not typed; the normal APK does not change. Checked on the emulator with the debug build and the signed recording APK (`docs/wp23-notes.md`). It is not merged and not released: each waits for the owner's word. Only the owner's phone can show that Gemini and the search box start by themselves and that a stop there holds over a day.

**State on 2026-12-23 (evening):** package 16 (7.22) is built as version 0.16.0 on the bench and in the keyboard, and typed on the emulator against 0.15.0 (`docs/wp16-notes.md`). The bench's proof was reached on the four recordings. It is not merged and not released: each waits for the owner's word. Open for the owner: the two values that differ from 7.22 (the highest number 6, the fall at the start of a sentence to 3) and the builder's calls of the section.

**State on 2026-12-23:** package 16 (7.22), the sentence's language, was designed; nothing of it is built.

**State on 2026-12-22 (evening):** package 14 (7.21) is built as version 0.15.0 on the bench and in the keyboard, and typed on the emulator against 0.14.1 (`docs/wp14-notes.md`). The bench's line was met on the four recordings. It is not merged and not released: each waits for the owner's word. Open for the owner: the builder's calls of 7.21, the guess taking the first free place from the first letter on, and the result of the neural comparison.

**State on 2026-12-22:** package 14 (7.21), the next word from the word before, was designed; nothing of it is built. The owner approved the section and chose the subtitle text for the table the same day.

**State on 2026-12-21:** package 21 (7.20) is built as version 0.14.0 on the bench and in the keyboard, typed on the emulator against 0.13.1 (`docs/wp21-notes.md`), and released on 2026-12-21 at the owner's word. 0.14.1 (2026-12-22) is a fix for a report from the owner's phone: a held backspace over words that are not open only deletes, so that a field which answers late can no longer make the keyboard write a deleted word again (`docs/wp19-notes.md`, "Changed in 0.14.1"); built and checked on the emulator, and released on 2026-12-22 at the owner's word. It also catches an error of HeliBoard's own code that stopped the keyboard right after its service started on Android 17 (the same notes).

**State on 2026-12-11:** packages 1 to 10 and R are built and released. Package 8 is version 0.8.0; its next step is the owner's second recording, which the bench compares with the first. Package 9 (7.14) is version 0.9.0, released on 2026-12-08: the engine, measured in the terminal, and the keyboard, typed on the emulator against 0.8.0 (`docs/wp9-notes.md`). Package 10 (7.15) is version 0.10.0, released on 2026-12-09 and typed on the emulator against 0.9.0 (`docs/wp10-notes.md`). Version 0.10.1 (2026-12-10) gives Eklemeli its own icon (`docs/superpowers/specs/2026-12-10-app-icon-design.md`). Proposed next, not started: package 11, Eklemeli's own store listing (`docs/wp11-store-listing-proposal.md`). Package 12 (7.16), names with an apostrophe before the suffix, is built as version 0.11.0 on 2026-12-11 on its branch, typed on the emulator against 0.10.1 (`docs/wp12-notes.md`); merging, pushing and the release wait for the owner's word. Package 12 was released as 0.11.0 on 2026-12-11; 0.11.1 (2026-12-14) strikes the words of English that are a word and a name at once. Package 17 (7.18), settings that help from the first word, is built as version 0.11.2 on 2026-12-15 and typed on the emulator against an untouched 0.11.1 (`docs/wp17-notes.md`). Package 13 (7.17), a digit hit for a letter in a word of another language and an offer that can be seen, was built as version 0.12.0 and typed on the emulator against 0.11.2 (`docs/wp13-notes.md`); it was released on 2026-12-17. Version 0.12.1 (2026-12-17) is a fix in HeliBoard's own code: key vibration no longer stays dead after a do-not-disturb period that began or ended without a change of the ring mode (`CHANGELOG.md`), checked on the emulator and released the same day. Package 19 (7.19), a space after every tap and fill words of the sentence's language, is version 0.13.0, built and released on 2026-12-17 (`docs/wp19-notes.md`). Version 0.13.1 (2026-12-18) lets two spaces after a tapped word make a dot (`CHANGELOG.md`). Package 20 (2026-12-18), being found, is built on its branch and changes nothing in the app: a web page in Turkish and English published from `site/`, a Turkish section in the README and Eklemeli's own store texts (`docs/superpowers/specs/2026-12-18-being-found-design.md`, `docs/wp20-notes.md`); going public waits for the owner's word. Package 21 (7.20), letters that are no word and the keyboard's own first suggestion, was designed on 2026-12-21; nothing of it is built.

**Order: engine first (builder's call).** The engine is the only part that might not work well, it needs no Android tooling, and the owner can judge the suggestions in a terminal before any effort goes into the phone side.

## 11. Left to the builder

- The on-disk format of the language pack.
- The exact definition of stem classes, guided by what Zemberek reports.
- Which text collection to use, within the licence rule in 7.6.
- Default values of the tunable settings, decided by the measurement in 7.4.
- How Android tooling is installed on the PC, and how the APK gets to the phone.
- Test strategy for each package.

## 12. Later

- Built as package 9 (7.14, version 0.9.0): restoring Turkish letters from plain typing, for people who write Turkish on a UK or US layout (`ogrendim` → `öğrendim`). HeliBoard's own lookup already ignores the marks for whole words in its list (its letter table maps `ö` to `o`, `ğ` to `g`, `ş` to `s`, `ı` to `i`), but the suffix bar gets nothing. Unlike a wrong letter, several letters per word may need restoring, and the lookup must run on every word, not only when the typed letters begin nothing (`cok` → `çok`; `isi` may be `işi`, `ısı` or `isi`). Builds on the lookup of 7.10.
- Language packs for Finnish, Hungarian, Estonian.
- F-Droid listing: proposed as package 11 (`docs/wp11-store-listing-proposal.md`).
- Being found by search engines and chatbots: package 20, with its own design (`docs/superpowers/specs/2026-12-18-being-found-design.md`). Posts about Eklemeli on other sites were left out by the owner on 2026-12-18.
- Designed as package 12 (7.16): proper nouns with an apostrophe before the suffix (`Ankara'ya`), from a built-in list. Left for later there: names the list lacks, abbreviations and numbers before a suffix (`TBMM'de`, `5'te`).
- Built as package 14 (7.21, version 0.15.0): the next word from the word before, from a table of word pairs. Left for later there: a neural model on the phone (measured on the PC as a ceiling), more than one word before (designed as package 37, 7.33: two words before; left for later there: three words, an entry of two words in one tap, a pair's guess in the middle place), a Turkish stem guessed without its suffixes, tables for other languages.
- Proposed as package 15 (owner's wish, 2026-12-15; not designed): suffix suggestions that fit the sentence. Today a word's continuations are ranked by the word alone (7.3), so after `ben bunu yap` the bar may show `yaparsın` beside `yaparım`. It starts with a count on the recordings of how often the words before say which person is meant. Counted on 2026-12-24 on the four recordings: 105 verbs in the first or second person in 2,531 Turkish words, 81 of them with no pronoun before; behind a pronoun the wanted form was already on the bar for 22 of 24, and a rule would show it earlier for 2 words and later for 3. Shelved by the owner the same day, to be looked at again if many suggestions in the wrong person are seen.
- Built as package 36 (7.31, version 0.23.0): Swedish `å` and `ä` from a plain `a`, chosen by the word before. Left for later there: a small table of its own for these words and plain letters that are no word (both built as package 39, 7.34, version 0.25.0; left for later there: a word the keyboard keeps as typed behind a Turkish or an English sentence, such as `Förlat`), `ö` from `o`, a keyboard without Turkish, the first word of a box.
- Designed as package 16 (7.22, 2026-12-23): the sentence's language. Left for later there: a rule that writes `I'll` for `ill` by the word before, and Swedish letters from plain typing. As it was proposed on 2026-12-15: The owner sees a Swedish sentence treated as Turkish after its first word (`jag`), `ar` left as it is with no `är` on the bar, and in English `i` and `ill` sometimes left where they should become `I` and `I'll`. Read from the code: the language comes from HeliBoard's counter per language (`DictionaryFacilitatorImpl.adjustConfidences`), which after Turkish text needs two words of another language to leave Turkish, gives a tie to the keyboard's first language, and counts a Swedish word typed with `a` for `ä` or `å` as the Turkish word it also is; and no letter of Swedish is restored from plain typing as Turkish letters are (7.14). In the three recordings: 30 times `i` alone, 4 left small, each without `I` on the bar; 12 of `ill`, `im`, `ive`, `id`, 7 corrected, 3 tapped, 2 left; about 40 words in a Swedish sentence, too few to judge. It starts with a replay of that counter over the recordings with the app's word lists.
- Learning the user's own tapping habits for fixing wrong letters, possibly with a heat map of where keys are really hit (7.10). It was planned as package 8, on the numbers per key of 7.11, until the first recording showed it would break about twice as many words as it fixes; package 8 was re-aimed at the corrections the keyboard missed (7.13).
- Missing, extra or swapped letters, and a missed space bar (left out of 7.11).
- No capital after a number and a dot (`3. kat`), left out of 7.19: no case in three recordings. HeliBoard has the rule for German only.
- Built as package 18 (7.25, version 0.19.0): the first start. Left for later there: the order of the list, a page for the recording APK.
- Built as package 27 (7.26, version 0.20.0): a correction that changes no letter. Left for later there: a rule for a short word with one wrong neighbouring key (two or three letters, also in a Turkish sentence), which is what most of these corrections hide; the Turkish capital on `It` in an English sentence; other words to choose from after the space.
