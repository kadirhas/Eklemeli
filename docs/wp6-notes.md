# Work package 6 notes

Date: 2026-11-30. Design: section 7.10 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plans: `docs/superpowers/plans/2026-11-30-wp6-wrong-letter-engine.md` for the engine half, `docs/superpowers/plans/2026-11-30-wp6-wrong-letter-keyboard.md` for the keyboard half.

Package 6 was built in two halves: first the engine, which can be tried in a terminal, then the keyboard (version 0.5.0). The sections follow that order.

## Engine half: what the engine does now

- **One wrong letter is forgiven.** When the typed letters begin no word the engine knows, it tries every version with one letter replaced by a neighbouring key, in any position, including the first. The versions that begin known words are ranked by how common they are, and the bar shows the best one and its continuations.
- **It stays out of the way of correct words.** It only looks for a fix when the typed letters begin nothing in the pack, nothing the user has taught it, are not a word of another enabled language, the sentence is Turkish, and at least 3 letters are typed.
- **It names the fix the space may write.** That is a complete word that is written at least 3 times as often as the next possible fix. The keyboard half decides whether the space actually writes it.
- **A typo written once is still corrected; written twice, it is the user's word.** In the keyboard half, undoing a fix with backspace will count as a use.
- **A removed word is forgotten.** All its uses go, in every capitalisation, so it needs two uses again.
- **The engine knows no keyboard layout.** Which letter may stand for which comes in as a table. The terminal tools build it from the Turkish Q key positions; the keyboard half builds it from the keys on screen. Package 9 (Turkish letters from plain typing, design 7.14) builds on the same search.

Try it: `suffix-engine/demo.sh yaoacak yaoac tapacak gwldim kwndim yapacaklar yaoan`

```
yaoacak     →  [ yapacak ]  [ yapacağım ]  [ yapacağız ]   corrected; the space writes yapacak
yaoac       →  [ yapacak ]  [ yapacağım ]  [ yapacağız ]   corrected
tapacak     →  [ tapacaklar ]  [ tapacağım ]  [ tapacaksın ]
gwldim      →  [ geldim ]   corrected; the space writes geldim
kwndim      →  [ kendim ]  [ kendimi ]  [ kendime ]   corrected; the space writes kendim
yapacaklar  →  [ yapacakları ]  [ yapacaklarını ]  [ yapacaklarım ]
yaoan       →  [ yalan ]  [ yalancı ]  [ yalanla ]   corrected; the space writes yalan
```

`tapacak` is a correct word ("will worship"), so it is left alone. `yaoan` meant as `yapan` becomes `yalan`, because `o` sits between `p` and `l` and `yalan` is more common. Package 7 (where the finger landed) is the step that can tell those two apart.

## Measurement

Run with `suffix-engine/typos.sh` (about 2.5 minutes). Unit: occurrences of the held-back test words, each word counted as often as it occurs (20,813,020 occurrences). Each word gets one wrong letter: a random letter replaced by a random neighbouring key on the Turkish Q layout, the same every run. The engine runs as in a Turkish sentence, with an empty personal table and no other language.

Scope: words of at least 3 letters that the pack has as a complete word, 18,602,824 occurrences (89.4% of all).

- **Not looked at: 14.8% of the scope.** The wrong letter gives letters the engine knows, so it does not look for a fix. In 8.3% of the scope that is another complete word (`tapacak`, `geldin` for `geldim`), which no keyboard can tell from intent. In 6.6% it is only the start of a word (`bie`, `feldi`): HeliBoard's own correction may still catch those, the engine leaves them by design. The numbers below are shares of the other 15,841,932 occurrences.
- **Right after the wrong letter**, a slot holds the intended word or a form it starts with: **79.2%**. That is the moment the user used to delete and retype.
- **After the whole word**, the intended word is in a slot: **99.4%**.
- **At the space** (margin 3): **98.2% fixed right, 0.3% fixed wrong, 1.5% left as typed.** Over the whole scope, including the typos it does not look at, that is about 83.7% fixed right.

**The risk** is measured on words the pack does not have, written correctly. The test words cannot show it: the test set holds back a tenth of every word's occurrences, so almost all of them are in the pack. Instead: the words of the frequency list seen fewer than 3 times, which the pack leaves out (1,296,210 occurrences). The space would change **8.9%** of them. That is an estimate, not a bound: the list also holds typos (in 20 random examples about 7 were typos), and in the keyboard HeliBoard's Turkish dictionary and the user's own words protect some such words; but the list is mostly long words, while a user's own unknown words (names, brands) are often short, and short words are changed more often:

| length | occurrences | changed at the space |
|---|---|---|
| 3-4 letters | 20,113 | 17.2% |
| 5-6 letters | 118,280 | 12.2% |
| 7-9 letters | 362,927 | 9.3% |
| 10+ letters | 794,890 | 8.0% |

Most of the correct long words changed differ from a common form in a personal ending one key away: `tanıştırırdık` → `tanıştırırdım`, `sahnedeysem` → `sahnedeysen`.

| margin | protection | fixed right | fixed wrong | left as typed | correct unknown words changed |
|---|---|---|---|---|---|
| 1.5 | none | 99.0% | 0.6% | 0.4% | 9.1% |
| **3.0** | **none** | **98.2%** | **0.3%** | **1.5%** | **8.9%** |
| 10.0 | none | 97.5% | 0.1% | 2.4% | 8.6% |
| 3.0 | leave a word that parts from known words only in its last letter | 76.6% | 0.2% | 23.2% | 5.0% |
| 3.0 | leave a complete word plus one letter | 89.3% | 0.2% | 10.4% | 6.2% |

Why margin 3 and no protection:

- Going from 3 to 1.5 gains 0.8 points of right fixes for 0.3 points of wrong ones, and a wrong fix costs more than a missed one: a missed fix still sits in the centre slot. Going to 10 saves 0.2 points of wrong fixes for 0.7 points of right ones.
- Both protections save fewer correct words than they cost typo fixes, because typos are far more frequent than correct words the pack lacks. The first one stays in the engine as a switch, off (`PersonalEngine.Answer.FIX_TAIL`), in case the phone shows otherwise.
- A correct word the space changes is safe once the user keeps it twice: undoing the fix counts as a use.

**Time:** mean 38 µs per answer for a mistyped word, slowest 0.4 ms (`dönüştürebüleceğimiz`), on the PC, fastest of 3 runs over 44,520 words. The phone is slower; the keyboard half checks it there.

## Keyboard half: what the keyboard does now

Plan: `docs/superpowers/plans/2026-11-30-wp6-wrong-letter-keyboard.md`. Version 0.5.0 (versionCode 9).

- **Neighbours from the keys on screen.** `KeyboardLetters` takes the letter keys of the keyboard that is showing, lowercases capital keys with the pack's language (`I` → `ı`, `İ` → `i`), and measures distances in the keyboard's own units: across, the usual gap between neighbouring keys of a row; down, the usual gap between rows. On the Turkish layout this gives exactly the terminal's table. The table is kept for the last keyboard shown.
- **The bar.** `SuffixChain.answer` passes the table to the engine, so a word with one wrong letter gets the corrected word and its continuations. Not when HeliBoard's own dictionaries of the pack's language have the typed letters as a word, as typed, in small letters or with only the first letter capital (names: `kerem` is the name `Kerem`); the typing history does not count there, because it learns a typo the first time it is written.
- **The space.** The engine's `clearFix()` becomes an auto-correction in `Suggest.kt` when all of these hold: HeliBoard's auto-correction setting is on (and the field allows it), HeliBoard has no auto-correction of its own, the word is being typed (not resumed by moving the cursor into it; a word kept open by a tapped form counts as typed, so `gidiyor` tapped and `ız` typed becomes `gidiyoruz`), it has no digits, is not mostly capitals, and no word in HeliBoard's suggestions continues the typed letters (`grea` on the way to `great`, in any language). The fix takes the centre slot and the typed word stays in the bar.
- **Other languages first while they continue.** For a corrected word, HeliBoard's suggestions that continue the typed letters take two slots before the engine's one.
- **Undo.** HeliBoard's own revert puts the typed letters back with one backspace and takes back what was learned from the fix. It then reopens the word, and the next space or punctuation commits it and teaches it once. So a word kept twice is trusted, as the two-use rule wants; no extra learning call was needed.
- **The user's capital.** A correction that lands on a word the user writes with a capital keeps it (`fihma` → `Figma`).
- **Removal.** Removing a word from the bar also calls `SuffixChain.forget`, which tries the word as it is, lowercased with the pack's rules, with no language's rules (`FIGMA` → `figma`) and with every other enabled language's rules.

Not done, on purpose:

- **The table in `SuffixChain.continues`.** The form before an automatic space is always a tapped word the engine knows, so it is never corrected, and the table changes nothing there.

Limits:

- **HeliBoard's own corrections still never run after a tap.** HeliBoard marks a word kept open by a tapped form as resumed and does not auto-correct it. The engine's fix runs there (the word carries a mark, `isKeptOpenAfterTap`), HeliBoard's own correction does not, as before this package.
- **Fields that take the mark off a word** (some search bars and address bars): after an undo the word is not reopened, so it is not learned; HeliBoard's own history does not learn it there either.
- **Tests hand the bar over by hand.** The keyboard's tests compute the bar with the real code and hand it to the input logic, because the test service shows no keyboard. The emulator check below covers the real hand-over.

## Emulator check (2026-11-30)

Debug build 0.5.0 on the Android 15 emulator, Turkish layout with English and Swedish, an empty personal table, the messaging app's field freshly opened. Every step was read from a screenshot.

| Typed | Bar | After the key |
|---|---|---|
| `yaoacak` (sentence start) | `Yaoacak` · **`Yapacak`** · `Yapacağım`, the fix marked to be written | space: `Yapacak ` |
| backspace | `Yapacağım` · `Yapacak` · `Yapacağız`, nothing marked | `Yaoacak` back, open for editing |
| space, then `yaoacak` + space | | kept once; the second time it is still fixed: `yapacak` |
| backspace, space, `yaoacak` + space | | kept twice; the third time it stays `yaoacak` |
| `The brea` | `brea` · **`break`** · `breaking` | HeliBoard's own English correction, as before (the sentence is English) |
| `Bugün bir brea` | `breda` · `break` · `breaking`, nothing marked | space leaves `brea`; the pack has no fix for `brea`, so this row does not test the guard |
| `Bugün bir grea` (second build) | `grea` · **`great`** · `gres` | the Turkish fix `gres` is held back because English continues the letters; the space writes HeliBoard's own `great`, as before this package |
| `Biz gid`, tap `gidiyor`, `ız` (second build) | `gidiyorız` · **`gidiyoruz`** · `gidiyoruzdur` | space: `gidiyoruz ` |
| long press on `yaoacak` in the bar, then the bin | | gone from `suffixchain_personal.tsv`; `yaoacak` + space gives `yapacak` again |
| `dönüştürebüleceğimiz` | **`dönüştürebileceğimiz`** | |

Time for the whole bar update (HeliBoard's lookups included) while typing `dönüştürebüleceğimiz`: 12 to 26 ms per key on the emulator. The phone is still to be checked.

Seen along the way: a typo kept twice is one of the user's words, so it also shows among the most used words in the bar before a word (package 5). Removing it from the bar takes it out.
