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
- Words the keyboard holds back are never a next word. HeliBoard's dictionaries in `../app/src/main/assets/dicts/` mark the words it does not suggest unasked while "Block offensive words" is on. The script reads those marks (`main_tr.dict`; `main_en-US.dict` and `main_en-GB.dict`; `main_sv.dict`) and leaves the marked words out as next words. For Turkish it also leaves out a form that the pack builds on a marked word, unless the dictionary has that form as a word of its own without the mark. Such a word stays a word before. `HeldBackTest` in the bench checks the three shipped tables against the shipped dictionaries.

Build of 2026-12-22:

| | Words read | Pairs seen 20 times or more | Words struck as names | Words held back | Pairs in the table | Words with a next word | Size | SHA-256 |
|---|---|---|---|---|---|---|---|---|
| `tr.next` | 150,000,000 | 690,338 | 44,119 | 470 (137 marked, 333 forms) | 359,710 | 63,528 | 2,748,897 bytes | `9622c4e49b19566606882420e166c578763f0d8c8edd9e32cbcd55ca949539be` |
| `en.next` | 150,000,008 | 475,673 | 23,715 | 1,345 | 232,560 | 27,960 | 1,380,155 bytes | `eedd7cd9873defa37b009a77168f3494c2080b0662dda5cfa520058a6790d8a7` |
| `sv.next` | 150,000,003 | 399,839 | 27,023 | 140 | 183,546 | 22,953 | 1,107,306 bytes | `46712574efe07545399588e41009a0ed98de0ef4c82b23da0ac611ba2b6cf095` |

The three files together are 5.2 MB (5,247,835 bytes).
