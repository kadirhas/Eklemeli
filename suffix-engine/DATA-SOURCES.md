# Data sources

The Turkish language pack is built from two outside sources, and the tables of word pairs from a third (last section). The pack stores word forms and
counts only; it contains no text from the collection.

## Zemberek-NLP 0.20.1

- Use: splits Turkish words into stem and suffixes while the pack is built. It runs on the
  development machine only and is not part of the engine or the app.
- Project: https://github.com/ahmetaa/zemberek-nlp
- Licence: Apache License 2.0. Copyright 2018 Ahmet A. Akın, Mehmet D. Akın.

## FrequencyWords, Turkish full list (OpenSubtitles 2018)

- Use: how often each word form occurs, taken from film and TV subtitles.
- Project: https://github.com/hermitdave/FrequencyWords
- File: https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/tr/tr_full.txt
- SHA-256: `62fed3d295a3250920f8a151f597cb28208633b6ff6e7bff90faed51ee86a9a5`
- Licence: content CC-BY-SA-4.0, code MIT. The lists were generated from the OpenSubtitles
  2018 corpus published by OPUS (http://opus.nlpl.eu/OpenSubtitles2018.php).

## Build of 2026-11-27

`./build-pack.sh` (minimum count 3, 10% of occurrences held back for testing, seed 42):

| | |
|---|---|
| Word occurrences in the list | 224,163,257 |
| Below the minimum count | 0.7% |
| Not analysed as Turkish (names, foreign words, typos) | 6.5% |
| Held back for testing | 9.3% |
| Pack entries (word forms) | 537,269 |
| Lemmas and stand-alone spellings | 24,212 |
| Pack size | 4.0 MB compressed |

## The pack in the app

`../app/src/main/assets/suffixchain/tr.pack` is built by `./build-release-pack.sh`: the same sources and minimum count, but from all occurrences, with nothing held back for testing. Since 0.11.0 it carries the names, under the same switches as `./build-pack.sh` (format 5: 537,358 word forms and 8,490 class chains, every line of them as in the pack of 0.10.1; 7,936 plain names, 2,091 double words and 5,412 name chains in 24 sets, with 1,407 names struck: 1,101 of them everyday words of English, and since 0.11.1 another 233 that are a word of English and a name at once, and `Whit`; 31.4 MB, SHA-256 `84ea9289e120b7ed807c4d07c6ba38a5ca8c07a479293b88769bfa4212b96ced`). The pack of 0.9.0 to 0.10.1 was format 4, 30.7 MB, SHA-256 `a3720c4277dd58c2028b240c9e0dcba8eff976dd4da08cee1fe10b589edc1e33`.

## The tables of word pairs (since 0.15.0)

`../app/src/main/assets/suffixchain/tr.next`, `en.next` and `sv.next` hold, for every word and for the start of a sentence, the words that most often follow it, with how often. They hold counts of word pairs only, no text of the collection.

- Use: the bar's guess for the next word from the word before (design 7.21).
- Source: the subtitle collection OpenSubtitles 2018 as published by OPUS (http://opus.nlpl.eu/OpenSubtitles2018.php), the one-language text files of Turkish, English and Swedish; of each the first 150 million words.
- Credit: http://www.opensubtitles.org/, and P. Lison and J. Tiedemann, 2016, "OpenSubtitles2016: Extracting Large Parallel Corpora from Movie and TV Subtitles", in Proceedings of the 10th International Conference on Language Resources and Evaluation (LREC 2016).
- Built by `./build-next-words.sh <folder with tr.txt.gz, en.txt.gz and sv.txt.gz>`: pairs seen at least 20 times, at most 100 next words per word. A word that the text writes with a capital inside a sentence more often than not is left out as a name (English `I`, `I'm`, `I'll`, `I've` and `I'd` are kept and shown with their capital). The tool takes any text of one or more sentences a line, so a table can be rebuilt from another text without a change to the code.
- Words the keyboard holds back carry a mark in the table. HeliBoard's dictionaries in `../app/src/main/assets/dicts/` mark the words it does not suggest unasked while "Block offensive words" is on. The script reads those marks (`main_tr.dict`; `main_en-US.dict` and `main_en-GB.dict`; `main_sv.dict`) and gives the same words a mark in the table; for Turkish also a form that the pack builds on a marked word, unless the dictionary has that form as a word of its own without the mark. The keyboard guesses a marked word only where "Block offensive words" is off. `HeldBackTest` in the bench checks the three shipped tables against the shipped dictionaries.

Build of 2026-12-22:

| | Words read | Pairs seen 20 times or more | Words struck as names | Words the keyboard holds back | Next words with the mark | Pairs in the table | Words with a next word | Size | SHA-256 |
|---|---|---|---|---|---|---|---|---|---|
| `tr.next` | 150,000,000 | 690,338 | 44,119 | 470 (137 in the dictionary, 333 forms) | 158 | 360,422 | 63,586 | 2,753,619 bytes | `d5b32243476d8438068ba9c2a29e9147189343094c71b1062a6cfb206529c78d` |
| `en.next` | 150,000,008 | 475,673 | 23,715 | 1,345 | 183 | 233,770 | 28,079 | 1,387,984 bytes | `6a7003b931708700f571a230351e3962fd3d38b24bb03d5522b511cfdea63e66` |
| `sv.next` | 150,000,003 | 399,839 | 27,023 | 140 | 41 | 183,855 | 22,962 | 1,108,956 bytes | `6aa1d18c0b05d92b841b9800c9d13666ea9b3aace2ec915787319fd216b8929d` |

The three files together are 5.2 MB (5,250,559 bytes).

### Their second level (since 0.24.0)

Since 0.24.0 each table also holds, for two words in a row and for the first word of a sentence together with the sentence's start, the words that most often follow them, each with the share of the times it follows (design 7.33). They are counted in the same reading of the same text, so the source and the credit are the ones above, and the files still hold what was counted, no text of the collection.

- Use: the bar's guess from the two words before, and its place on the bar (a guess that follows them at least 40% of the time takes the first place before a word).
- Built by the same script: a triple seen at least 100 times (the script's fifth argument), every next word of it kept, names struck and held-back words marked as on the first level. The triples seen 50 times or more are kept on the PC beside the pairs (`data/next/<language>.triples.tsv`, not in the repository), so a table with another limit is made in seconds. `docs/wp37-notes.md` has the count that chose 100 times and 40%.
- The pairs of each file are those of the build of 2026-12-22, with the same weights: `ShippedTablesTest` in the bench holds a checksum of them.

Build of 2026-12-29:

| | Triples seen 50 times or more | Two words in a row that have a next word in the table | Next words behind them | Size | SHA-256 |
|---|---|---|---|---|---|
| `tr.next` | 128,008 | 16,476 | 53,027 | 3,165,738 bytes | `8d8688d35e6417eb6714d33bbf8b42b39a72314c930fe0ce1436e622bd4bb97b` |
| `en.next` | 248,455 | 26,021 | 109,581 | 2,138,942 bytes | `3ce92cd7686acba61845d8e3546e82280802f8662d7322816caebbebca8d8629` |
| `sv.next` | 192,141 | 21,908 | 95,346 | 1,754,374 bytes | `5ed0295d1f84c6009dcb8cdc5152daae437e47bfc489ca7b1b8e2c9843c8bdf7` |

The three files together are 7.1 MB (7,059,054 bytes), 1.8 MB more than before.

### The kept pairs of the Swedish table and the order list (since 0.25.0)

Since 0.25.0 the Swedish table has a third part, and a small list stands beside it (design 7.34). Both are counted on the same text, so the source and the credit are the ones above, and they hold what was counted, no text of the collection.

- Use: the choice among Swedish spellings with `å` or `ä` of letters typed with a plain `a`. The kept pairs are read for that question only (`NextWords.weight`); the bar's guesses do not see them.
- The kept pairs: every pair seen 20 times or more that the limit of 100 next words per word had cut away and whose second word shares its plain spelling with another word of HeliBoard's Swedish dictionary (`main_sv.dict`; `cli twin-words` lists them: 3,603 words under 1,742 plain spellings). 17,271 pairs, for 1,482 of those words.
- `../app/src/main/assets/suffixchain/sv.order`: for each of the 261 plain spellings that are no word of that dictionary and have two or more such words, the words in the order of how often the text has them. A text file, one spelling a line; it holds the order only, no counts.
- Built by the same script. How often each of the 3,603 words stands in the first 150 million words is counted in a reading of its own and kept on the PC (`data/next/sv.times.tsv`, not in the repository); the script reads the text again only where the dictionary's words have changed.
- The pairs of the first level and the second level of all three files are those of the builds above: `ShippedTablesTest` holds a checksum of them. The files are written in version 4; the Turkish and the English one keep no pairs and grow by the 4 bytes that say so.

Build of 2027-01-01:

| | Kept pairs | Size | SHA-256 |
|---|---|---|---|
| `tr.next` | 0 | 3,165,742 bytes | `589f4d21ec280411f0602a122917be09e55f97222b1702b91f0a20af4f4907dc` |
| `en.next` | 0 | 2,138,946 bytes | `7016cddca34f5fb2bdd4beaeafaabf0b7189e9601651ed486cdc35cc1daab5ca` |
| `sv.next` | 17,271 | 1,896,818 bytes | `0719a0b18411d5863877dc6ffc0d4c23d048642238d6c5b57dbd732865941dbe` |
| `sv.order` | | 7,051 bytes | `605d64ed440bb932f18ee48343c6cb7153a37150fb9241666e6e5c260f399cbe` |

The three tables together are 7.2 MB (7,201,506 bytes), 142 kB more than before.
