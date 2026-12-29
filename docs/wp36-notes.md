# Package 36: Swedish å and ä from a plain a

Design section 7.31. The owner types Swedish on a keyboard without keys for `å` and `ä` and wrote a plain `a` for both; the words stayed plain wherever the plain spelling is a word too (`ar`, `pa`, `har`, `sa`). This package lets the word before choose, through the table of Swedish word pairs that ships since 0.15.0.

## The proof, before the keyboard was touched

`suffix-engine/twins.sh` runs the rule on the PC with the pack, the word lists and the Swedish table that ship (`cli twins`, `TwinReport.kt`). It was run once, on 2026-12-28, on the three text collections of package 14 and on the nine recordings; the Swedish part was run a second time the same day after the review corrected one count (see "The review" below), and the numbers here are the corrected ones. All four lines of 7.31 are met.

**1. Swedish text, typed with a plain `a`, the sentence read as Swedish.** 39,051,944 words behind the first 150,000,000, which the table was counted on. Per 1,000 words of text:

| | per 1,000 words | limit |
|---|---|---|
| Words with a choice to make (a list word whose plain spelling has two or more spellings in the list) | 214.3 | |
| Wrong today (a marked word whose plain spelling is a word stays plain) | 105.4 | 95 to 115: the bench counts as the measurement did |
| Wrong under the rule | 11.6 | at most 15 |
| of them a marked word left plain | 6.2 | |
| of them a right plain word changed | 3.7 | at most 5 |
| of them the wrong one of several marked words | 1.7 | |
| A plain word the list lacks, changed | 0.07 | |
| Plain letters that are a word of no language (`hjalpa`), left to the keyboard's own corrector | 3.3 | |

So about nine of ten words that come out wrong today come out right. The spellings that carry it, per 1,000 words (how often, wrong today, wrong under the rule): `ar` 33.1 / 33.1 / 0.35; `har` 21.9 / 8.7 / 3.0; `pa` 12.7 / 12.6 / 0.07; `var` 9.7 / 0.7 / 0.4; `sa` 9.5 / 7.7 / 0.8; `dar` 3.5 / 3.5 / 0.02; `far` 3.0 / 2.6 / 0.15; `da` 2.9 / 2.8 / 0.03; `fran` 2.2 / 2.2 / 0.02. `har` against `här` is the pair the word before decides least well: a third of what is wrong today stays wrong.

With the reading taken as not Swedish, where only a clearly Swedish word before lets the rule write (the second word of a first Swedish sentence): 71.5 written right and 1.6 written wrong per 1,000 words.

**2. Text of the other languages, typed as written, the sentence not read as Swedish.** The first 3,000,000 lines each.

| | words | written as a twin | per 1,000 | limit |
|---|---|---|---|---|
| Turkish | 11,754,625 | 45 | 0.004 | 0.05 |
| English | 16,539,909 | 47 | 0.003 | 0.05 |

The cases are Swedish or Swedish-looking pairs inside those collections: `ur var`, `dum pa`, `va pa` in the Turkish one, `man an` (40 of the 47) in the English one.

**3. The recordings.** Nine files, 177 stays, 6,180 word lines; none of the 354 keyboards drawn has a key for `å` or `ä`. Of 4,959 kept words in sentences that hindsight takes as Turkish or English the rule would write another word for 0 (limit 2). In the sentences hindsight takes as Swedish (316 kept words) it would write a twin for 29 words; for 24 of them the twin is what stood there in the end, for 5 a kept word stood there as another word. The owner often leaves a plain spelling as it is, so the 5 are not all the rule's mistakes; they were not read one by one.

**4. The bar.** A twin on the bar at one of a word's keys, written or offered: 0.03 words per 1,000 of Turkish text and 0.13 of English (limit 1). In Swedish text a twin is shown without being written (an offer) at 33 complete words per 1,000 (limit 100), and behind 21 keys per 1,000.

## Calls of the build beyond the design

- **How many `a` a word may have.** A word with more than four is not asked about: every `a` doubles or triples the spellings to look up. No list word with a choice has more.
- **A Swedish list word counted 0 is no word**, as for the tables of word pairs: the list holds such words only to never suggest them.
- **Outside a Swedish sentence the bar offers a twin only with a pair of its own.** In a Swedish sentence a twin is also offered where its count comes within 40 points of the typed letters' count; behind a single clearly Swedish word that would put Swedish words on the bar of a Turkish sentence.
- **The bench's report prints the 50 most common plain spellings** (7.31 said 25): the emulator's list is built from the 50.
- **The Turkish section of the README is not changed.** It is a short summary of the keyboard for Turkish; the English part has the new paragraph.

## On the emulator

A new list, `suffix-engine/emulator/twin-list.txt`, typed in two runs of the sweep (7.28): `twins`, 93 lines on the Turkish layout with English and Swedish (no key for `å` or `ä`), and `twins-swedish-keys`, 8 lines on the Swedish layout with Turkish and English. The typing tool learned the Swedish layout's keys for it. The list holds the five Swedish sentences of the side-by-side test of 2026-12-28 typed with a plain `a`; the 50 most common plain spellings of the bench's report, each in a sentence read as Swedish, behind a word that in Swedish text stands mostly before the marked form and, where there is one, behind a word that stands before the plain form or a second marked one (70 lines); Turkish and English sentences right behind them; the narrow place; a Swedish sentence first in a field left in Turkish and in one left in English; a take-back; a tap on the offer.

**The baseline, typed with the released 0.22.0.** 47 of the 93 lines come out as meant, and 33 of the 70 lines of the 50 spellings. This also answers the question of 7.31's non-goal, what the keyboard's own corrector makes of plain letters. It changed seven of the 50 spellings, the ones that are no word as typed: `nar`, `fa`, `sag`, `halla`, `gang`, `förlat`, `haller`. In the 10 lines with them it wrote the meant word 6 times and another marked word 4 times (`men såg` for `säg`, `men hålla` for `hallå`, `ett gång` for `gäng`, `och förlät` for `förlåt`): it does not look at the word before. The other 43 spellings it left plain in every line, `pa`, `dar`, `fran`, `ga` and `manga` among them: the Swedish list has them as words.

**0.23.0.** 86 of the 93 lines come out as meant, and 65 of the 70 lines of the 50 spellings. 43 lines differ from the baseline; each was read.

- 39 are the meant word where 0.22.0 left the plain one or wrote another marked word: `det är`, `ett år`, `den här`, `inte på`, `för vår`, `inte så`, `det där`, `du får`, `hej då`, `för våra`, `kommer från`, `inte gå`, `du nåt`, `du väl`, `mer än`, `men säg`, `det åt`, `men låt`, `det lät`, `inte säga`, `inte rätt`, `till vårt`, `ett sätt`, `och håll`, `du säker`, `ett sånt`, `ett gäng`, `du tänker`, `skulle förstå`, `hur många`, `det står`, `hur länge`, `min vän`, `din väg`; two of the five test sentences (`Vi åker till Göteborg på lördag.`, `Kan du hjälpa mig med det här?`; the other three were right before); the narrow place (`Bugün hava güzel jag är`, `… inte på`); the Swedish sentence first in a field left in English (`Har är jag`).
- 2 are the price, a right plain word changed: `en saga` became `en säga` and `du satt` became `du sätt`. The table has no pair for them, and the marked word is the more common one. One backspace takes each back.
- 2 are the last two parts of the list doing what they are there for: the twin taken back with the backspace is written again when the word is typed again (`… det ar det är`), and a tap on the bar's third place writes the offered `här` behind `vi har`.

Lines that stay plain behind a word that speaks for the plain form: `vi har`, `hon sa`, `tre dar`, `min far`, `inget val`, `kom an`, `de saker`, `inte sant`, `den första`, `du vart`, `de andra`, `det var`, `inte vara`, and the spellings without a meant twin (`att`, `han`, `vad`, `bara`, `man`, `ha`, `ta`, `tack`, `aldrig`, `tar`, `fan`, `inga`).

**Not as meant under 0.23.0, 7 lines.**

| Typed | Meant | Written | Why |
|---|---|---|---|
| `en saga` | `en saga` | `en säga` | the price (above) |
| `du satt` | `du satt` | `du sätt` | the price (above) |
| `vill andra` | `vill ändra` | `vill andra` | the rule keeps the far more common plain word; the table has no pair that says otherwise |
| `men halla` | `men hallå` | `men hålla` | `halla` is no word: the keyboard's own corrector writes it, as in 0.22.0 (the non-goal) |
| `och förlat` | `och förlåt` | `och förlät` | the same |
| `Har ar jag`, first in a field left in Turkish | `Här är jag` | `Har ar jag` | the first word of a box stays plain (not built), and behind the plain `har` the table has no pair for `är`: it has it behind `här`. In a field left in English the sentence is read as Swedish by the second word and `är` is written |
| `… det. A cat sat at home` | `A cat` | `Å cat` | not this package: 0.22.0 writes the same. Behind a Swedish sentence the keyboard's own correction makes `Å` of a lone `a` at the start of a sentence |

**Turkish and English sentences right behind the Swedish ones** come out as in 0.22.0, all seven: `Evde para var mı`, `Ben sana da söyledim`, `Han bugün kapalı`, `Beyaz at çok hızlı koştu`, `I saw a cat at home`, `That man had a bad day`, `Han was at a bar`.

**The bar at each key of `sana`**, looked at in pictures of the bar, in a field left in Swedish. Behind `ben`: at `sa` the bar leads with `så` in bold, so a space there would write it (the field is still read as Swedish after one Turkish word: the reading's own lag, and what 7.31 says of letters on the way to a longer word); at `san` it leads with the keyboard's own `San`; at `sana` nothing is bold and the word stays. As the first word of the field nothing is bold at any key, and `Sana` stays. Behind `vi har` the bar shows `harika`, `Harry`, `här`: the offer stands in the third place, where an offer has stood since 7.17.

**The whole sweep with the signed 0.23.0** (12 runs, 857 lines, about two and a half hours of typing). Of the 756 lines of the ten older lists, 753 came out as their baseline on the first typing.

- 2 changed as meant, both in the list for the sentence's language: `jag ar trott` is now `jag är trott`, in the line typed alone and in the one typed behind a Turkish sentence. (`trott` stays: `ö` from `o` is not built.)
- 1 differed once: `This is a beau` with a tap on the bar's left place and a comma wrote `beautiful,` where the baseline has `beauty,`. A line with a tap is typed only once, so the list for the space's rules was typed a second time: all 37 lines as the baseline. A touch that fell beside its place, not the keyboard.
- The 8 lines on the Swedish layout are as with 0.22.0: on a keyboard with its own keys for `å` and `ä` nothing changes (`Jag ar har` typed with a plain `a` stays).

The baselines of the two lists that changed as meant (`twins`, `languages`) now hold what 0.23.0 writes.

## Time per key

A signed build with a temporary log line around the question to the rule (the word before, the space's conditions and the rule itself; lengths and microseconds only, removed again) typed Swedish and Turkish sentences on the emulator, on a PC that was busy with other work.

| | questions | median | 9 of 10 under | slowest |
|---|---|---|---|---|
| A Swedish sentence, with words of four `a` (`sammanlagda`, `barnbarnsbarn`) | 100 | 0.37 ms | 4.5 ms | 33 ms |
| of them the letters so far have no `a` (the rule is not asked) | 46 | 0.16 ms | | |
| of them the letters so far have four `a` (up to 81 spellings looked up) | 4 | 0.94 ms | | 7 ms |
| A Turkish sentence (`ben sana para verdim`) | 87 | 0.48 ms | 4.3 ms | 22 ms |
| of them the letters so far have one or two `a` | 39 | 0.8 to 1.0 ms | | |

So a key costs under a millisecond more in the middle, also for the longest words. In a sentence that is not Swedish the question is not free either: for letters with an `a` the rule asks every time whether the word before is clearly Swedish (the review's point M3, deferred: one remembered answer per word before would take it away). The whole bar takes about 160 ms per key on this emulator (`docs/wp14-notes.md`), so none of this is seen.

## The review

One independent review of the whole branch, by a fresh reader with the design, the plan, the ledger's rulings and the diff of the code (reading only: the emulator was typing). It found no defect in the keyboard's code. Nine minor points:

- **Fixed: the bench counted some misses as "left to the corrector".** A marked word the rule is not asked about (a lone `å` typed as `a`; a twin the list has with a capital only, as the bench types small letters) has a plain spelling that is a list word, so nothing corrects it. The Swedish part was run again: wrong under the rule 11.6 per 1,000 words (was 11.3), of them left plain 6.2 (was 5.9); the corrector's row 3.3 (was 3.9). Proof line 1 (at most 15) is met as before. A test that failed first is in `TwinReportTest`.
- **Fixed in this file:** the example of the corrector's row was `nar`, which is a Turkish word and is asked; it is `hjalpa`.
- **Deferred, for a later package:**
  - Outside a Swedish sentence "is the word before clearly Swedish" is asked again at every key (see the times above).
  - On a recording of 0.23.0 the replay can say "not reproduced" for a written twin where the engine also had a fix of its own for the same letters: the phone's line says the engine's fix may not write, because it was not asked.
  - Tests that are missing: three languages in one unit test (the emulator has them); the twin before the engine's own fix (no pair of words could be built for it); Swedish enabled with its dictionary not loaded (read from the code: no twin, no crash).
  - "Block offensive words" is not asked for a twin. No pair is known where the plain spelling is an innocent word.
  - Where the bar shows a twin in place of the engine's own offer, the `engine` line of the recording still names the engine's offer; the `bar` line is right.
  - The recording cannot tell "the rule was asked and kept the typed letters" from "the rule was not asked".
  - The word before is worked out before the rule is asked, also where the rule cannot run (a scan of the text before the cursor).
- **Told to the owner, as the design has it:** nothing is remembered, so a word the rule gets wrong is wrong every time it is typed behind the same word (a name such as `Hakan` in a Swedish sentence); and a Turkish or English word typed while the field is still read as Swedish can be changed (`da` to `då`), which is the reading's own lag (7.22).
