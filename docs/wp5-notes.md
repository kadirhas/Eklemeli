# Work package 5 notes

Date: 2026-11-28. Plan: `docs/superpowers/plans/2026-11-28-wp5-personal-table.md`. Version 0.4.0.

## What the keyboard does now

All of this applies with "Suffix suggestions" on and Turkish among the enabled languages. Learning also needs HeliBoard's "Personalised suggestions" to be on, which is the default.

- **It learns the forms you write.** Every word you finish is counted in a table on the phone. From then on, up to two of the three slots show forms you have written, most used first; the third stays the pack's best guess.
  - A form written once is offered when half of it is typed: `göndereyim` appears at `gönde`, not at `g`.
  - A form written twice or more competes from the first letter.
  - A word nobody knows (not in the pack, not in a dictionary) needs two uses. A typo written once does not come back.
- **Words of other languages take Turkish suffixes.**
  - In a Turkish sentence, an English or Swedish word of three or more letters that the pack does not have gets two Turkish slots: the most likely noun step and the verb "I did it". `push` shows `pushlar`, `pushladım`; `commit` shows `commiti`, `commitledim`. The third slot stays HeliBoard's own completion, if it has one.
  - The first guess follows the written vowel. The other vowel group is one letter away: `branch` + `e` shows `branche`.
  - Once you have written such a form, the stem is learned with the vowel group you used. `branche` written once gives `branchi`, `branchte`, `branchten`, `branchledim`, in any sentence, and no back-vowel forms any more.
  - A word you wrote before that is in no dictionary works the same way: `slack`, then `slackte`.
  - Such a word is not auto-corrected: `branchten` stays `branchten`.
  - A whole word of the other language teaches nothing: `then` is not `the` + `n`.
- **The automatic space follows you.** For each form the keyboard combines the pack's "the word ends here" share with what you did at that form.
  - If you delete an automatic space and go on with the word, that counts against the space. For a form the pack gave 60%, once is enough.
  - Every time you end the word at that form counts for the space. In the 60% example, once brings it back.
  - A continuation tapped right after an automatic space counts as well, but half as much.
- **The bar is never empty before a word.** In an empty field and after a space, the slots that HeliBoard's own next-word guesses leave free show your most used words (two uses or more), then the most frequent Turkish words.
  - Only where HeliBoard shows next-word guesses at all: not in password fields, not where an app asks for no suggestions, not with "Next-word suggestions" off.
  - In a sentence that is in another language, the Turkish fill words are left out. HeliBoard's own guesses and your most used words still show.
  - A fill word tapped right after an automatic space is the next word. Only a longer form of the word before the space replaces it.
- **Deleting takes back.** Backspacing into a word within a minute of writing it removes it from the table again, as HeliBoard does for its own history.
- **Nothing is learned** in incognito mode. Switching "Personalised suggestions" off clears the table.

![Learning and foreign stems on an Android 15 emulator](images/wp5-emulator.png)

The screenshot shows one message typed on the Turkish layout with English and Swedish added, starting with an empty table. Top to bottom: the empty field with fill words; `push` in a Turkish sentence; `pushladım` tapped, which ends the word; after `branche` was typed once, `brancht`; `gitti` tapped, with its automatic space; the space deleted, `gittim` written, and `gitti` tapped again: now the word stays open and the user's own `gittim` leads.

## Decisions made in this package

The design left these to the builder; they are recorded in the design under "Settled in work package 5".

| Question | Decision | Why |
|---|---|---|
| Where do suffixes for a new stem come from? | From the pack's own forms, grouped by the sound class of the word they belong to | The pack never had "chains per class"; deriving them needs no new data and keeps the engine free of Turkish rules |
| How strong is one frequent word? | Each dictionary word counts with at most 5,000 occurrences | Without the cap, `söyle` and `bekle` alone decided how every `-le` verb behaves |
| Which verb form is shown first for a new stem? | `-ladım` / `-ledim`, named in the pack's rule | The counts would pick `pushlama` or `pushlar`; the agreed example was `pushladım` |
| How many slots for the user's own forms? | Two of three | The pack's best guess stays visible, so new forms can still be discovered |
| When may a stem be guessed from spelling? | Turkish sentence, three letters or more, nothing in the pack | Otherwise every English word in an English sentence would get Turkish endings |

## How it is built

- **Pack.** Format version 3. It now also holds 8,490 class chains in 16 classes (12 for nouns, 4 for verbs in `-la/-le`) and one line of text with the rule that sorts a stem into its class. Size 30.7 MB, 0.4 MB more than before.
- **Engine** (`suffix-engine/engine`, no Android code):
  - `StemRule`: the rule, read from the pack.
  - `SuffixEngine`: answers for a stem and a class, and lists the pack's most frequent words.
  - `PersonalTable`: word counts, stem classes and wrong automatic spaces, as a small text file.
  - `PersonalEngine`: blends the table into the answers.
- **Builder** (`suffix-engine/model-builder`): `ClassChains` derives the class chains; the Turkish rule is in `ZemberekSegmenter`.
- **App.** `SuffixChain` owns the table and its file (`suffixchain_personal.tsv` in the app's private storage, written three seconds after a change). Hooks in HeliBoard's files, each marked "Eklemeli":
  - `Suggest.kt`: where the continuations come from, no auto-correction for the user's own words, the fill words.
  - `InputLogic.java`: learn and unlearn next to HeliBoard's own history calls; the deleted automatic space.
  - `DictionaryFacilitatorImpl.kt`: clearing the table together with the typing history.
- **Try it on the PC:** `cli learn <pack> branch,push +branche branch` in `suffix-engine` shows the bar before and after a word is learned.

## Verified

| What | How | Result |
|---|---|---|
| Engine, builder and tools | `suffix-engine`: `./gradlew test` | 122 tests pass (65 before this package) |
| Turkish suggestions unchanged for a new user | `eval.sh` on the rebuilt pack, every table compared with the run of package 3 | identical |
| Speed on the PC | `eval.sh`, 75,850 distinct prefixes | mean 2.2 µs, slowest 0.54 ms |
| The keyboard | `SuffixChainTest`, `SuffixBarTest`, `SuggestTest`, `InputLogicTest`, `CapitalLetterTest`, `UpdateKeepsSettingsTest` | 189 of 190 pass; the one failure, `insertLetterIntoWordHangulFails`, is HeliBoard's own and fails without these changes |
| Other HeliBoard tests | 13 test classes, run one by one, before the review fixes below | all pass except HeliBoard's own `detectEmojiAtStartFails`, `firstGraphemeFails`, `lastGraphemeFails` |
| On a device, debug build | Android 15 emulator, Turkish layout with English and Swedish added, empty table | the sequence in the screenshot; a fill word tapped after an automatic space stays the next word; an English sentence shows HeliBoard's own bar, no Turkish; after a restart the table is read back (10 words) and `Branch` offers `Branche`, `Branchte`; no crash in the log |
| On a device, release build | the signed 0.4.0 build installed over the published 0.3.0 | the three languages are still set; fill words, `push` → `pushladım`, `branche` → `branchte`, `branchten`; the table file is written; no crash in the log |
| Time per bar update on the emulator | debug build, 92 updates read from the log | half under 18 ms, 95% under 80 ms, slowest 193 ms. Not measured on the version before, so this says nothing about a change |
| Loading | log line of the loader | pack and table ready 0.5 s after the keyboard starts; 2.8 to 8.5 s on the first start after an install |

## Independent review

A second reviewer read the whole change on its own, without the reasoning behind it, and reported seven defects. All were real, all are fixed, each with a test:

| Found | Fixed by |
|---|---|
| A fill word tapped right after an automatic space replaced the word just written | Only a form offered as a continuation replaces the word |
| An English word in a Turkish sentence could teach a wrong stem (`then` as `the` + `n`) | A whole word of another language teaches nothing |
| A tapped own word that the pack lacks (`figma`) never got its space | Such a word ends where the user ended it |
| `ankara` was protected from being corrected to the user's own `Ankara` | The protection follows the spelling the user writes |
| The table was written to disk while the suggestions had to wait | A copy is written; the file is synced before it replaces the old one |
| `It` at the start of a sentence, stored as `it`, could not be taken back | Taking back tries the word without its capital in each language |
| A damaged table file could name a class the pack does not have | Such a class counts as unknown |

Two more came up on the emulator and are fixed: a tapped `pushladım` stayed open because an untaught stem had no "word ends here" figure, and a form just written (`pushladım`) was treated as a new stem (`pushladımladım`).

## Not verified

- **On a real phone.**
- **Mixed Turkish and English typing at length.** There is no text collection to measure it with; the owner's phone is the judge.
- **Timing on a phone,** and timing against the version before this package.
- **HeliBoard's link tests** (`XLinkTest`): 3 of its 5 tests fail here. They fetch web pages and check the links in the README and the layout pages. This package added no link (the README has the same 59 before and after); whether they failed before was not checked.
- **A large table.** The limits were tested with 20,000 words in a unit test, not on a device.

## Known limits

- **Fill words stay small after holding backspace.** If a field is emptied by holding backspace, the fill words are not capitalised until the next key. After a full stop, in a new field and after deleting key by key they are.
- **In an English or Swedish sentence the bar can still be empty** before a word, until you have words you used twice. HeliBoard has next-word guesses for English, fewer for other languages.
- **A newly learned stem re-reads the whole table once,** on the typing thread. With a few thousand words that is not noticeable; it was not timed with 20,000.
- **The first guess can be wrong or odd.** `merge` shows `mergesi`, because the written word ends in a vowel. Typing the form you want once fixes that stem for good.
- **Noun plural and verb look alike.** For a new stem, `pushlar` leads as a noun form; the verb forms follow after `pushl`.
- **No apostrophe.** `merge'i` is not taken apart; only forms written in one piece are learned (`mergei`).
- **A wrongly learned stem stays** until its class is overwritten by a form in another vowel group, or the table is cleared.
- **The table has no setting of its own.** It follows "Personalised suggestions" and is cleared with it.
- **Word counts never fade.** A word used a lot last year stays on top. The table keeps at most 20,000 words and drops the least used ones first.
- **A mistyped Turkish word** still gets no suffix suggestions. That is work package 6.
