# Package 39: Swedish letters that are no word, and the pairs the table cut away

Design section 7.34. Since 0.23.0 the word before chooses between `har` and `här`, where the plain letters are a word themselves. Plain letters that are a word nowhere (`ater`) were left to the keyboard's own corrector, which writes the spelling its list counts higher (`åter`) and writes it again after it was taken back. This package lets the word before, and behind it a small list of which spelling text has more often, choose among such spellings where the corrector was about to write one of them. The Swedish table also keeps the pairs that its limit of 100 next words a word had cut away, for the words this rule and the rule of 0.23.0 ask about.

## The proof, before the keyboard was touched

The tables, the order list, the rule and the bench's report were built first. `suffix-engine/twins.sh` ran the rule on the PC on 2027-01-01 with the pack, the word lists, the Swedish table and the order list that ship, on the three text collections of package 14 and on ten recordings. All seven lines of the design are met; nothing in `app/` was changed before that.

**1. Swedish text, the words of 7.31** (a plain spelling that is a word itself). 39,051,944 words behind the first 150,000,000, typed with a plain `a`, the sentence read as Swedish. Per 1,000 words of text:

| | 0.24.0 | 0.25.0 | the design's count | limit |
|---|---|---|---|---|
| Wrong today (no rule at all) | 105.41 | 105.41 | | 95 to 115 |
| Wrong under the rule | 11.63 | 8.61 | 8.61 | at most 9.5 |
| of them a marked word left plain | 6.23 | 4.42 | 4.42 | |
| of them a right plain word changed | 3.73 | 3.13 | 3.13 | at most 4.0 |
| of them the wrong one of several marked words | 1.66 | 1.06 | 1.06 | |

The rule is the one of 0.23.0; it has 17,271 more pairs to ask. The design counted with a table that kept every pair; the shipped table, which keeps only the pairs the rule can ask about, answers the same.

**2. The same text, letters that are a word nowhere with two or more spellings.** They stand 3.27 times in 1,000 words. The corrector is modelled as the spelling with the higher count in the list.

| | per 1,000 words | limit |
|---|---|---|
| Wrong under the model of today | 1.26 | 1.0 to 1.5 |
| Wrong under the rule | 0.17 | at most 0.3 |

The design's own count, made with a script and a slightly different list of words, had 1.24 and 0.15. The spellings that carry the gain, per 1,000 words (how often, wrong today, wrong under the rule): `förlat` 0.56 / 0.56 / 0.002; `ater` 0.15 / 0.13 / 0.014; `vagar` 0.07 / 0.05 / 0.006. What is left is spread thin: `lasa` 0.023, `laxa` 0.016, `laste` 0.014, `begar` 0.011 and nothing else above 0.007.

**3. Turkish and English text, typed as written, the sentence not read as Swedish.** The first 3,000,000 lines each. The new branch is not asked there (the text has no corrector); the row shows the price of the kept pairs behind a word that is clearly Swedish.

| | words | written as a twin | per 1,000 | 0.24.0 | limit |
|---|---|---|---|---|---|
| Turkish | 11,754,625 | 51 | 0.0043 | 0.0038 | 0.05 |
| English | 16,539,909 | 224 | 0.0135 | 0.0028 | 0.05 |

The English cases are `men at` (written `men ät`, 99 times), `man at` (57) and `man an` (40): two words in a row that are both Swedish and English. The design named this price before the build.

**4. The recordings.** Ten files, 215 stays, 7,127 word lines and 456 words finished by a tap; none of the 415 keyboards drawn has a key for `å` or `ä`.

- Of 5,666 kept words in sentences that hindsight takes as Turkish or English the rule would write another word for 0 (limit 2).
- The cases of the new branch (the phone's corrector wrote a spelling of letters that are a word nowhere and have two or more): 5. The rule writes the other spelling for all 5. For 4 of them that spelling is what stood there in the end, after the owner took the word back and tapped or typed the other one; into the fifth the cursor was put later, so it cannot be followed. No kept word would be changed.
- The five are the owner's own spelling of one word, named to the bench on the command line (`--case`); for all five the rule writes the spelling that is first in the order list. The design asked for five cases, that spelling for every one, and at least four that count as what stood in the end.
- The rule of 7.31 in sentences that hindsight takes as Swedish (442 kept words): it would write a twin for 41 words; for 32 that twin is what stood there in the end, 8 kept words stood as another word. The three counts are those of 0.24.0, with the kept pairs and with taps followed.

**5. The bar.** In Swedish text a twin is shown without being written at 60.5 complete words per 1,000 (limit 100; 33.5 in 0.24.0). The design expected 57 for the rule of 7.31 with more pairs; the other 3.3 are the letters of the new branch, where the other spelling now always stands in the third place. Behind 31.7 keys per 1,000 (20.7). A twin on the bar at one of a word's keys in other text: 0.05 words per 1,000 of Turkish text and 0.20 of English (limit 1).

**6. The next-word guesses.** The answers of 0.24.0 were saved before the table's reader was touched, from a tree whose code was that of the tag `v0.24.0`: the two benches (`next.sh --proof` on the ten recordings, `phrases.sh`) and a dump of every table's pairs. With the new tables both benches print the same numbers, line for line but for the name of the tables' folder, and the three dumps are the same byte for byte (their SHA-256 values are the ones `ShippedTablesTest` pins).

**7. Size.** The Swedish table grows from 1,754,374 to 1,896,818 bytes: 142,444 more (limit 250,000). The Turkish and the English table grow by the 4 bytes that say they keep no pairs. The order list is a text file of 7,051 bytes with 261 lines.

## What was built for it

- `NextWords` reads a third part of a table, the kept pairs: rows of eight bytes, sorted, found by a search. Only `weight` reads them, the question the twin rule asks; the bar's guesses do not see them. The file version is 4.
- `cli twin-words` lists the words of the Swedish dictionary that share their plain spelling with another: 3,603 words under 1,742 plain spellings, of which 261 are no word themselves. `next-count --times-of` counts how often each stands in the text; `next-pack --twin-words` keeps the cut-away pairs whose second word is one of them (17,271 pairs, for 1,482 of the words) and writes the order list `sv.order`. `build-next-words.sh` does all of it for Swedish.
- `MarkedTwins.ask` has the new branch. It is entered only with the corrector's own correction in hand, and only where that correction is one of two or more spellings of letters that are a word nowhere.
- `cli twins` (`twins.sh`) has the new rows and `--case`.

## The keyboard

Touched only after the proof.

- **How the corrector's word reaches the rule.** At every key `Suggest.kt` already knows whether the keyboard's own correction stands and changes no letter, only a mark or capitals (the "respelling" of 0.20.0). Only then is its word handed to `MarkedTwins.ask`. So the rule is asked exactly where 0.24.0 was about to write a spelling with a mark, and nowhere else: with correction off, in a box that asks for none, in a word taken up again and at a key where the corrector has nothing, no word is handed in and the branch is not entered.
- **Where the answer stands.** The rule of 0.23.0 for letters that are a word is asked first, as before. An answer of the new branch is taken up last: behind Eklemeli's own fix, the next suggestion and the rule for short words. Where one of them writes, the bar and the recording name no spelling of the new branch.
- **The bar.** Where the rule chose another spelling than the corrector's, that spelling leads the bar as every correction does and the corrector's is in the third place. Where it chose the corrector's own, the corrector writes as in 0.24.0 and the other spelling takes the third place.
- **The order list** is read once when the keyboard starts, after the tables. A list that is missing or cannot be read is no list: the count in the word list decides then, and behind it the corrector's own word. Nothing is written that 0.24.0 would not write.
- **Capitals.** The corrector's `Åter` for a typed `Ater` is compared without its capital; the chosen spelling gets the typed capital. A word typed in capitals throughout is not asked about, as in 0.23.0.
- **The recording and the replay.** `by` on the keyboard's line has the third value `corrector`. `cli replay` writes such a spelling for files of 0.25.0 and later, and only where the keyboard's own correction is what it would have written at that point.

## On the emulator

A new list, `suffix-engine/emulator/twin-choice-list.txt`, 62 made-up lines typed on the Turkish layout with English and Swedish added, as the run `twin-choices` in the quick part of the sweep. It was typed with the released 0.24.0 first (that run is the baseline of commit `1ff21acb`), then with the signed 0.25.0.

| | 0.24.0 | 0.25.0 |
|---|---|---|
| Lines as meant, of 62 | 43 | 60 |

The 17 lines that changed, all to what was meant:

| Typed | 0.24.0 | 0.25.0 | decided by |
|---|---|---|---|
| `vi ater` | `vi åter` | `vi äter` | the word before |
| `Ater` (a sentence's start) | `Åter` | `Äter` | the sentence's start, or the list |
| `oj förlat` | `oj förlät` | `oj förlåt` | the word before |
| `Förlat` (a sentence's start) | `Förlät` | `Förlåt` | the sentence's start, or the list |
| `Jasa`, three times (behind Swedish, Turkish and English text) | `Jäsa` | `Jaså` | the sentence's start, or the list |
| `hej halla` | `hej hålla` | `hej hallå` | the word before |
| `tredje vagen` | `tredje vägen` | `tredje vågen` | the word before |
| `med gangen` | `med gången` | `med gängen` | the word before |
| `hennes lar` | `hennes lär` | `hennes lår` | the word before |
| `vi sags` | `vi sägs` | `vi sågs` | the word before |
| `glömde lasa` | `glömde läsa` | `glömde låsa` | the word before |
| `en ratta` | `en rätta` | `en råtta` | the word before |
| `de ater`, taken back, typed again | `de ater de åter` | `de ater de äter` | written again, nothing remembered |
| `de ater` and a tap on the third place | `de aterosklerotik` | `de åter` | the other spelling is there |
| `inte rad` (a word of 0.23.0's rule) | `inte rad` | `inte råd` | a kept pair |

The 43 lines that were right before are right still: the corrector's higher count was the meant spelling there, or the table of 0.24.0 already had the pair (11 of the 12 lines with a pair that the table of 0.24.0 had cut away came out right with 0.24.0 too: where the word before says nothing, the rule of 0.23.0 writes the more common spelling, and that was the meant one).

**The two lines that are not as meant: `Förlat` as the first word behind a Turkish and behind an English sentence.** It stays `Förlat`, with 0.25.0 as with 0.24.0. The bar shows `Förlatmak`, `Förlatma`, `Förlatacak` there: behind such a sentence the keyboard takes the letters for a foreign word that can carry Turkish endings, and a word read so is kept as typed, so its own corrector is about to write nothing and the rule is not asked. That is the design's line (the rule changes which spelling is written, never whether one is), and it is also the limit of this package: `förlat` is the most frequent of these spellings. `Jasa` in the same two places is corrected, and now to `Jaså`. Whether the rule should also be asked where the keyboard holds its corrector back is a question for the owner; it is not built.

No line shows Eklemeli's own fix written over a spelling of the new branch.

### The whole sweep

All 13 lists of the sweep (919 lines) were typed with the signed 0.25.0. Twelve came out as their baselines, line for line (826 lines): the space, the short words, the suggestions, the languages, the Swedish keys, the new list above, the marks, the digits, the names with and without their apostrophe, and the two lists of plain words. Nothing Turkish or English changed.

In `twins`, the list of 0.23.0 (93 lines), six lines changed, all to what the list means. It was typed a second time and the same six came out again. As meant: 86 of 93 with 0.24.0, 92 with 0.25.0.

| Typed | 0.24.0 | 0.25.0 | why |
|---|---|---|---|
| `vill andra` | `vill andra` | `vill ändra` | a kept pair |
| `en saga` | `en säga` | `en saga` | a kept pair |
| `du satt` | `du sätt` | `du satt` | a kept pair |
| `Har ar jag`, first in a field left in Turkish | `Har ar jag` | `Har är jag` | a kept pair: the table of 0.23.0 had `är` behind `här` only (`docs/wp36-notes.md`), now also behind the plain `har` |
| `men halla` | `men hålla` | `men hallå` | the new rule: `halla` is no word |
| `och förlat` | `och förlät` | `och förlåt` | the new rule: `förlat` is no word |

The one line still not as meant is the known one of 0.23.0: an English sentence that begins with `A` right behind a Swedish one (`Å cat sat at home`).

## Calls of the build beyond the design

- **Which words the table keeps pairs for.** The words of `cli twin-words` are limited to what the rule can be asked about: letters only, two or more, at most four places for a mark. The design said "a word the rule can ask about".
- **A taken-back word is followed past words that were taken back themselves.** "What stood there in the end" is the next word of the same stay that was kept, typed or tapped. The row of 7.31 looked at the very next word only; a correction that comes again and is taken back again would have hidden what the owner ended with. On these recordings the row of 7.31 does not change by it (32 before and after).
- **The cursor right behind a word counts as the cursor in it.** A word into which the cursor was put later cannot be followed; the bench also takes a cursor placed right behind the word's last letter so, since that is where one goes to delete it.
- **The other spelling on the bar is counted as an offer** in the fifth line, although the design's limit was written for the offers of 7.31. It adds 3.3 per 1,000 words.
- **The times of the words are counted again when the dictionary changes.** `build-next-words.sh` compares the words of the kept times with the dictionary's and reads the text once more where they differ; the pairs and names of that reading must be the kept ones, or the script stops.
- **With correction off nothing is asked and nothing of the new branch is shown.** The plan had a test in which the other spelling was still offered there; the design asks the rule only where the corrector's correction is about to be written, and that is what was built. HeliBoard's own suggestions are on the bar as before.
- **Where the rule chooses the corrector's own spelling,** the keyboard's line in a recording names the other spelling as an offer, without `by`, and the word's line says `heliboard`: the corrector wrote it. The bench's report finds such words by asking the rule again.
- **The replay writes a recorded spelling of the new branch only where the keyboard's own correction is what it would write at that point,** and under the rule of 0.25.0 or later.
- **The emulator's lines are a list of their own** and not new lines in the list of 0.23.0: the keyboard keeps its reading of the language and its corrector's memory from line to line, so new lines in the old list would have moved the old lines. Of the 15 spellings a second word before is typed only where text has one that speaks for the other spelling; there are 12 lines for kept pairs, not ten.
- **`Förlat` behind a Turkish or an English sentence stays,** see above. The news texts and the README name `Förlåt` for Swedish text only.

## Left open by the review

One independent review of the whole branch (2027-01-01) found no defect in the keyboard's path. Not built, for a later package or the next build of the tables:

- The bench's row for the recordings counts a case only where the word's line says `heliboard`. In a file of 0.25.0 or later a word whose spelling the rule changed says `twin`, so the row will show only the cases in which the rule agreed with the corrector. Before the next recording is read with it, the row has to count those words too.
- `build-next-words.sh` takes the kept times of the words when their words are the dictionary's; if the pairs are counted again from another text, the old times file has to be deleted by hand. A failing step leaves its part files behind, and the order list is written before the table.
- For letters that are a word outside the places of 0.23.0's rule, a corrector's word makes the rule count spellings it does not need. The order list is read a moment after the tables are in use.
- No test types a word for which the next suggestion or the short-word rule wins over a spelling of the new branch (the engine's fix has one), and none asks about `ATER`.
