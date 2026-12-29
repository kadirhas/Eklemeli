# Package 37: the bar looks two words back

Design section 7.33. Behind two words that begin a common phrase the bar shows the phrase's next word (`have a nice` → `day`); a guess that follows the two words often enough takes the first place before a word; and the one guess while a word is typed uses the two words before (`as soon as` + `p` → `possible`). Nothing that is written changes: a guess is only shown.

## The proof, before the keyboard was touched

Run on 2026-12-29 with `suffix-engine/next.sh --proof` and `suffix-engine/phrases.sh`, on two folders of tables: triples seen at least 50 times and at least 100 times in the first 150 million words of each language's text. The recordings are everyday typing from 2026-12-06 on: 163 sessions, 5,008 places where a kept word begins. The hard sentences of 2026-12-25 are left out wherever they stand (6 sessions), and the test sessions of 2026-12-28 are counted apart (6 sessions, 115 places). The reports print counts only.

**The count the design was written on is met again.** The design counted 1,389 bars of 0.15.0 or later: the word among the recorded three for 235 (16.9%), first for 99 (7.1%). This reader finds 1,448 such bars, 250 (17.3%) and 104 (7.2%); it also counts the words tapped from the bar with their space, which the earlier count left out. The 70 phrases give the design's numbers exactly: 53 first, 32 with the pairs alone.

**1. The share from which a guess takes the first place.** A guess from the two words before, moved to the first place before the first letter: how often it was moved (from another entry), how often it was the written word, and how often the entry that lost the place was. The rule: the lowest share at which the moved guesses are right at least three times as often as the entries that lost the place, and on neither half of the sessions less often.

| Tables | Moved from | All: moved | right | lost entry right | First half | Second half | Rule |
|---|---|---|---|---|---|---|---|
| seen 50 times | 30% | 126 | 33 | 15 | 60, 17, 9 | 66, 16, 6 | not met |
| | 40% | 68 | 22 | 7 | 32, 13, 4 | 36, 9, 3 | met |
| | 50% | 41 | 14 | 4 | 19, 8, 2 | 22, 6, 2 | met |
| | 70% | 14 | 9 | 1 | 8, 6, 0 | 6, 3, 1 | met |
| seen 100 times | 30% | 104 | 29 | 10 | 48, 15, 5 | 56, 14, 5 | not met |
| | 40% | 56 | 19 | 4 | 25, 11, 2 | 31, 8, 2 | met |
| | 50% | 34 | 12 | 3 | 14, 7, 1 | 20, 5, 2 | met |
| | 70% | 11 | 7 | 1 | 7, 5, 0 | 4, 2, 1 | met |

**Chosen: triples seen at least 100 times, moved from 40%** (`NextWordBar.STRONG_SHARE = 80` of 200). Both folders pass from 40%; their gain is the same (right less lost: 15), and the rule then takes the tables named later, the smaller ones. With 50 times the word is among the three for six more places before the first letter (846 against 840), at 2.1 MB more.

**2. The lines the package is held to**, for the chosen tables and share against the pairs alone (the bar of 0.23.1, rebuilt the same way):

| | Places | The pairs alone | With two words | Line | |
|---|---|---|---|---|---|
| Among the three, before the first letter | 5,008 | 808 | 840 | not under | met |
| Among the three, after one letter | 2,503 | 724 | 730 | not under | met |
| Turkish sentences, before the first letter | 2,420 | 221 | 226 | at most 3 under | met |
| Turkish sentences, after one letter | 1,203 | 242 | 241 | at most 3 under | met |
| English sentences, before the first letter | 2,317 | 532 | 556 | at most 3 under | met |
| English sentences, after one letter | 1,188 | 432 | 438 | at most 3 under | met |
| Swedish sentences, before the first letter | 271 | 55 | 58 | reported | |
| Swedish sentences, after one letter | 112 | 50 | 51 | reported | |
| In the first place, before the first letter | 5,008 | 418 | 438 | not under | met |

After two letters: 880 against 877 of 2,229. With the two words and no move the first place holds the word for 423; the move adds 15. The line of 7.21 is still met (16.8% before the first letter against 13%, 29.2% after one letter against 26%).

The gain is small in everyday typing, as the design said: 32 more words among the three in 5,008 places, 20 more in the first place. Almost all of it is English (24 and 13).

**3. The phrases**, with no guess of HeliBoard's on the bar (`suffix-engine/phrases/`):

| | Phrases | Last word first | With the pairs alone | Strong (40%) |
|---|---|---|---|---|
| English | 30 | 23 | 14 | 12 |
| Swedish | 20 | 17 | 10 | 14 |
| Turkish | 20 | 13 | 8 | 7 |
| All | 70 | 53 | 32 | 33 |

Line: at least 48 of 70, and in each language more than with the pairs alone: met. The tables seen 50 times give the same counts. "Strong" is the phrases whose word would stand first also before guesses of HeliBoard's.

The 17 phrases whose last word is not first, with what the table shows: `as soon as possible` (`I · possible · you`), `let me know` (`go · see · tell`), `at the same time` (`thing · time · way`), `on the other hand` (`side · day · one`), `to be honest` (`a · the · in`), `in my opinion` (`life · office · head`), `make sure that` (`you · that · he`), `för det mesta` (`här · är · första`), `ha det bra` (`så · bra · här`), `om en stund` (`timme · sak · halvtimme`), `ne zaman gelirsin` (`bir · istersen · oldu`), `bana öyle geliyor` (`bakma · geliyor · bakıyorsun`), `bir şey değil` (`yok · var · değil`), `bu arada` (`da · bir · yüzden`), `iyi ki varsın` (`doğdun · geldin · de`), `kolay gelsin` (`değil · bir · gelsin`), `ilk defa` (`olarak · önce · kez`). Seven of them have the word second or third.

**4. Size.**

| | 0.23.1 | Seen 100 times (shipped) | Seen 50 times |
|---|---|---|---|
| `tr.next` | 2,753,619 | 3,165,738 | 3,717,004 |
| `en.next` | 1,387,984 | 2,138,942 | 3,058,509 |
| `sv.next` | 1,108,956 | 1,754,374 | 2,361,378 |
| Together | 5,250,559 | 7,059,054 (+1,808,495) | 9,136,891 (+3,886,332) |

Line: at most 4,000,000 bytes more: met. The shipped second level: Turkish 53,027 next words behind 16,476 times two words, English 109,581 behind 26,021, Swedish 95,346 behind 21,908. The pairs of every file are those of 0.23.1 with the same weights (`ShippedTablesTest`), and every held-back word carries its mark on both levels (`HeldBackTest`).

**5. A pair's guess moved too (for a later decision, not built).** The table holds no counts of pairs, so the share is an estimate from the stored weights. Moved from an estimated 50%: 186 times, right 32, the lost entry right 12; the first place holds the word for 443 against 438. By the rule above (three times as often) it does not pass.

**6. The test sessions of 2026-12-28, apart** (115 places, in no count above): among the three 38 against 37 with the pairs alone; first 29 against 26; moved twice, neither right, no right entry lost. After one letter 32 against 31 of 64.

## How to run it again

```
cd suffix-engine
./build-next-words.sh <folder with the three texts> 20 100 data/next/seen50 50
./build-next-words.sh <folder with the three texts> 20 100 data/next/seen100 100
./next.sh --proof --tables data/next/seen50 --tables data/next/seen100 \
    --skip eklemeli-recording-2026-12-25.txt:all --apart eklemeli-recording-2026-12-28.txt:9-14 <the recordings, oldest first>
./phrases.sh --tables data/next/seen100
```

The triples seen 50 times or more are kept in `data/next/<language>.triples.tsv` (not in the repository), so a table with another limit is made in seconds. Counting them needs about 4.5 GB of memory for a few minutes per language.
