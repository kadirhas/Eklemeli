# Data sources

The Turkish language pack is built from two outside sources. The pack stores word forms and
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
