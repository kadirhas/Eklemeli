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

## Calls of the build beyond the design

- **Which words the table keeps pairs for.** The words of `cli twin-words` are limited to what the rule can be asked about: letters only, two or more, at most four places for a mark. The design said "a word the rule can ask about".
- **A taken-back word is followed past words that were taken back themselves.** "What stood there in the end" is the next word of the same stay that was kept, typed or tapped. The row of 7.31 looked at the very next word only; a correction that comes again and is taken back again would have hidden what the owner ended with. On these recordings the row of 7.31 does not change by it (32 before and after).
- **The cursor right behind a word counts as the cursor in it.** A word into which the cursor was put later cannot be followed; the bench also takes a cursor placed right behind the word's last letter so, since that is where one goes to delete it.
- **The other spelling on the bar is counted as an offer** in the fifth line, although the design's limit was written for the offers of 7.31. It adds 3.3 per 1,000 words.
- **The times of the words are counted again when the dictionary changes.** `build-next-words.sh` compares the words of the kept times with the dictionary's and reads the text once more where they differ; the pairs and names of that reading must be the kept ones, or the script stops.
