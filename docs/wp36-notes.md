# Package 36: Swedish å and ä from a plain a

Design section 7.31. The owner types Swedish on a keyboard without keys for `å` and `ä` and wrote a plain `a` for both; the words stayed plain wherever the plain spelling is a word too (`ar`, `pa`, `har`, `sa`). This package lets the word before choose, through the table of Swedish word pairs that ships since 0.15.0.

## The proof, before the keyboard was touched

`suffix-engine/twins.sh` runs the rule on the PC with the pack, the word lists and the Swedish table that ship (`cli twins`, `TwinReport.kt`). It was run once, on 2026-12-28, on the three text collections of package 14 and on the nine recordings. All four lines of 7.31 are met.

**1. Swedish text, typed with a plain `a`, the sentence read as Swedish.** 39,051,944 words behind the first 150,000,000, which the table was counted on. Per 1,000 words of text:

| | per 1,000 words | limit |
|---|---|---|
| Words with a choice to make (a list word whose plain spelling has two or more spellings in the list) | 214.3 | |
| Wrong today (a marked word whose plain spelling is a word stays plain) | 105.4 | 95 to 115: the bench counts as the measurement did |
| Wrong under the rule | 11.3 | at most 15 |
| of them a marked word left plain | 5.9 | |
| of them a right plain word changed | 3.7 | at most 5 |
| of them the wrong one of several marked words | 1.7 | |
| A plain word the list lacks, changed | 0.07 | |
| Plain letters that are a word of no language (`nar`), left to the keyboard's own corrector | 3.9 | |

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
