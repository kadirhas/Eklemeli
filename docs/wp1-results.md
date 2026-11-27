# Work package 1 results

Date: 2026-11-27. Reproduce with `suffix-engine/build-pack.sh`, then `suffix-engine/eval.sh` and `suffix-engine/demo.sh`.

## Findings

1. **The engine works on real Turkish.** The pack holds 534,345 word forms of 21,288 lemmas in 4.0 MB, built in about 30 seconds.
2. **Keeping the word open after every tap, as designed, saves less than an ordinary keyboard on average: 27.9% against 36.2%.** The reason is the space. An ordinary keyboard adds it for free after a tapped word; a keyboard that keeps the word open makes the user press it every time, and three quarters of all words typed are 7 letters or shorter.
3. **On long words the suffix chain wins clearly: 41–44% against 25–31% for words of 11 letters or more.** These are 6% of the words typed.
4. **A variant gets both: 37.6% overall.** A tap keeps the word open for further taps, but a letter typed after a tap starts the next word, and the keyboard adds the space itself. It beats the ordinary keyboard from 8 letters up and is 2 points behind it on words of 1–4 letters.
5. **Finding 4 changes behaviour the owner agreed to** ("after `yapacak`, typing `l` narrows the bar"). It is the owner's decision, to be made before work package 3.

## What was measured

A simulated typist enters every held-back word and uses the suggestion bar whenever it helps. One action is one letter key, one tap on the bar, or the space after the word. "Saving" is the share of actions avoided compared with typing every letter and the space.

- **Test set:** 20,813,020 word occurrences (364,748 distinct forms), a random 10% of the occurrences of every word in the subtitle frequency list. They were held back before the pack was built.
- **Left out of both pack and test:** 6.5% of occurrences that Zemberek did not recognise as Turkish (names, foreign words, typos) and 0.7% below the minimum count.
- **Typing every letter plus the space:** 6.72 actions per word.
- **Ordinary keyboard row:** the three most frequent whole words that start with the typed letters, from the same pack. A tap ends the word and the space is free. This is not SwiftKey; it is ordinary completion fed the same data, so the comparison isolates the behaviour, not the data.

Limits of this measurement:

- The typist never mistypes and always spots the best slot. Real savings are lower for every row.
- Next-word prediction before the first letter is not modelled for any row.
- Subtitles are conversational, but they are not the owner's own chat messages.

## Overall

| Setting | Actions per word | Of which taps | Saving |
|---|---|---|---|
| Ordinary keyboard (whole words, tap ends the word, space free) | 4.28 | 0.92 | 36.2% |
| Whole words, but a tap keeps the word open | 4.88 | 1.38 | 27.4% |
| Suffix chain, 1 step per tap | 5.10 | 1.64 | 24.1% |
| Suffix chain, up to 2 steps, distinct branches first | 4.92 | 1.74 | 26.7% |
| Suffix chain, up to 2 steps | 4.87 | 1.64 | 27.5% |
| Suffix chain, up to 3 steps, distinct branches first | 4.90 | 1.74 | 27.1% |
| **Suffix chain, up to 3 steps (as designed; engine default)** | 4.84 | 1.63 | 27.9% |
| Suffix chain with automatic space, up to 2 steps | 4.22 | 1.30 | 37.1% |
| **Suffix chain with automatic space, up to 3 steps** | 4.19 | 1.30 | 37.6% |

## By word length

Share of all word occurrences in brackets.

| Setting | 1–4 letters (36.8%) | 5–7 (38.9%) | 8–10 (18.0%) | 11–13 (5.3%) | 14+ (0.9%) |
|---|---|---|---|---|---|
| Ordinary keyboard | 36.8% | 38.7% | 35.1% | 30.9% | 25.4% |
| Suffix chain, up to 3 steps (as designed) | 13.4% | 26.8% | 35.2% | 41.2% | 44.0% |
| Suffix chain with automatic space, up to 3 steps | 34.6% | 38.7% | 38.6% | 38.2% | 35.0% |

## Mixed model: automatic space only when the word probably ends

Proposed by the owner on 2026-11-27. A tap keeps the word open. After a tapped form, the keyboard adds the space itself when the word usually ends there; otherwise letters keep extending the word, as designed. If the automatic space was wrong, the user deletes it and types on, and the keyboard remembers that for this form.

"How often the word ends there" is taken from the pack: occurrences of exactly this form divided by occurrences of this form and everything built on it.

| Automatic space after a tapped form when the word ends there | Saving | Saving, 11+ letters | Wrong spaces per 100 words |
|---|---|---|---|
| Never (as designed) | 27.9% | 41.8% | 0.0 |
| Only when nothing can follow | 33.2% | 46.4% | 0.2 |
| At least 95% of the time | 36.5% | 47.4% | 0.3 |
| At least 90% | 37.0% | 47.6% | 0.4 |
| At least 80% | 38.1% | 47.7% | 0.6 |
| At least 70% | 38.5% | 47.8% | 0.7 |
| At least 50% | 39.4% | 47.9% | 1.2 |
| At least 30% | 40.1% | 47.6% | 2.0 |
| Always | 39.4% | 44.4% | 7.0 |

For comparison, the ordinary keyboard saves 36.2% overall and 30.0% on words of 11+ letters.

Two caveats specific to this table. The typist here plans the cheapest route for every word, where the tables above use a simpler typist, so these rows are slightly more favourable. And "wrong spaces" counts only the cases where deleting the space was still the cheapest route; a real user will meet more of them.

## Decisions taken from the numbers

- **Engine defaults:** up to 3 steps per tap, no distinct-branch rule (`EngineOptions(slots = 3, maxSteps = 3, preferDistinct = false)`). This was the best row in both typing models.
- **Class-level suffix chains stay in work package 5.** Only 0.20% of test occurrences were forms missing from the pack, so attested forms are enough for known Turkish stems.

## Known weaknesses

- **Speed on one-letter prefixes.** The slowest (`k`) took 31 ms on this PC against a 20 ms target, and a phone is several times slower. The fix belongs in work package 3: the model builder computes the answers for one- and two-letter prefixes once and stores them in the pack.
- **Zemberek offers several readings of a word and the builder keeps one**, chosen without the sentence (longest stem, then fewest suffixes). This puts some forms in the wrong branch. Example: `yaptık` is filed as "that … did" (`yaptığı`, `yaptığını` build on it), so it outranks `yaptı` after `yap`.
- **Foreign stems get no suggestions yet** (`push`). That is work package 5.

## Demo output

```
yap             →  [ yapma ]  [ yapıyor ]  [ yaptık ]
yapacak         →  [ yapacağım ]  [ yapacağız ]  [ yapacaksın ]
yapacaklar      →  [ yapacakları ]  [ yapacaklarını ]  [ yapacaklarım ]
yapacaklarınız  →  [ yapacaklarınızı ]  [ yapacaklarınızdan ]  [ yapacaklarınızın ]
kitap           →  [ kitabı ]  [ kitaplar ]  [ kitapları ]
gel             →  [ geldi ]  [ geliyor ]  [ geldik ]
geliyor         →  [ geliyorum ]  [ geliyorlar ]  [ geliyorsun ]
ev              →  [ evet ]  [ eve ]  [ evin ]
git             →  [ gidiyor ]  [ gitme ]  [ gide ]
push            →  (no suggestions)
```
