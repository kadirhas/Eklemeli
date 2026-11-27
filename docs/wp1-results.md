# Work package 1 results

Date: 2026-11-27, corrected the same day after an independent review. Reproduce with `suffix-engine/build-pack.sh`, then `suffix-engine/eval.sh` and `suffix-engine/demo.sh`.

## Findings

1. **The engine works on real Turkish.** The pack holds 537,269 word forms in 4.0 MB, built in about 30 seconds.
2. **On long words the design clearly beats an ordinary keyboard: 46–48% of typing actions saved against 38% for words of 11 letters or more.** These are 6% of the words typed.
3. **Overall the lead is small: 38.7–39.5% against 36.3–38.3%.** Three quarters of all words typed are 7 letters or shorter, and an ordinary keyboard is already good at those.
4. **The automatic space matters more than the suffix chain for the overall number.** Never adding a space after a tap saves only 28%. Adding it when the word usually ends there (the 50% rule) brings 39.5%. The same rule on plain whole-word suggestions, without the suffix engine, reaches 39.1%.
5. **The suffix chain is what wins on long words.** With the same 50% rule, whole-word suggestions save 42.4% on words of 11+ letters; the suffix chain saves 48.0%.
6. **What the bar shows after an automatic space is worth about one point.** If it keeps offering continuations of the word just tapped, the saving is 39.5%; if it moves on to the next word, 38.7%.

## What was measured

A simulated typist enters every held-back word and uses the suggestion bar whenever it helps. One action is one letter key, one tap on the bar, one deleted space, or the space after the word. "Saving" is the share of actions avoided compared with typing every letter and the space (6.72 actions per word).

- **Test set:** 20,813,020 word occurrences, a random 10% of the occurrences of every word in the subtitle frequency list, held back before the pack was built.
- **Left out of both pack and test:** 6.5% of occurrences that Zemberek did not recognise as Turkish (names, foreign words, typos) and 0.7% in forms seen fewer than 3 times.
- **Ordinary keyboard:** the three most frequent whole words that start with the typed letters, from the same pack. A tap ends the word and adds the space. This is not SwiftKey; it is ordinary completion fed the same data, so the comparison isolates the behaviour, not the data.

Limits of this measurement:

- **Every test form is in the pack by construction**, because rare forms were filtered out before the split. The numbers say nothing about forms the pack has never seen. Those are at most the 0.7% above.
- The typist never mistypes and always spots the best slot. Real savings are lower for every row.
- Next-word prediction before the first letter is not modelled for any row.
- Subtitles are conversational, but they are not the owner's own chat messages.

## Like for like: the cheapest-route typist

This typist finds the cheapest way to enter each word, including deleting an automatic space when that pays off. All rows use the same typist.

| Keyboard | Saving | Saving, 11+ letters | Deleted spaces per 100 words |
|---|---|---|---|
| Ordinary: whole words, every tap adds the space | 38.3% | 37.7% | 8.3 |
| Whole words with the 50% rule, no suffix engine | 39.1% | 42.4% | 1.8 |
| Suffix chain, 50% rule, bar moves on after an automatic space | 38.7% | 46.4% | 2.9 |
| **Suffix chain, 50% rule, bar still offers continuations** | 39.5% | 48.0% | 1.2 |

The ordinary keyboard reaches 38.3% only by deleting a space 8.3 times per 100 words, which a person would not do. With a typist who taps a slot only when it is the whole word, it saves 36.3% (table below). Its realistic value lies between the two.

## Choosing the threshold

Suffix chain, cheapest-route typist, bar still offers continuations after an automatic space.

| Automatic space after a tapped form when the word ends there | Saving | Saving, 11+ letters | Deleted spaces per 100 words |
|---|---|---|---|
| Never (as first designed) | 28.0% | 41.9% | 0.0 |
| Only when nothing can follow | 33.3% | 46.4% | 0.2 |
| At least 95% of the time | 36.6% | 47.5% | 0.3 |
| At least 90% | 37.1% | 47.6% | 0.4 |
| At least 80% | 38.2% | 47.8% | 0.6 |
| At least 70% | 38.6% | 47.9% | 0.7 |
| **At least 50%** | 39.5% | 48.0% | 1.2 |
| At least 30% | 40.2% | 47.7% | 2.0 |
| Always | 39.5% | 44.5% | 7.0 |

If the bar moves on after an automatic space, 50% is still a good choice: 70% gives 38.1%, 50% gives 38.7%, 30% gives 39.0% with 4.8 deleted spaces per 100 words.

"How often the word ends there" is taken from the pack: occurrences of exactly this form divided by occurrences of this form and everything built on it.

## The simple typist

This typist taps the longest slot that is the start of the word and never deletes anything. The step-size settings were chosen from these rows.

| Setting | Actions per word | Of which taps | Saving |
|---|---|---|---|
| Ordinary keyboard (tap only on the whole word, space free) | 4.28 | 0.92 | 36.3% |
| Whole words, but a tap keeps the word open, no automatic space | 4.87 | 1.38 | 27.4% |
| Suffix chain, 1 step per tap, no automatic space | 5.05 | 1.68 | 24.9% |
| Suffix chain, up to 2 steps, distinct branches first | 4.91 | 1.74 | 26.9% |
| Suffix chain, up to 2 steps | 4.86 | 1.64 | 27.6% |
| Suffix chain, up to 3 steps, distinct branches first | 4.89 | 1.74 | 27.1% |
| **Suffix chain, up to 3 steps (engine default)** | 4.84 | 1.63 | 27.9% |

By word length, share of all word occurrences in brackets:

| Setting | 1–4 letters (36.8%) | 5–7 (38.9%) | 8–10 (18.0%) | 11–13 (5.3%) | 14+ (0.9%) |
|---|---|---|---|---|---|
| Ordinary keyboard | 36.8% | 38.8% | 35.2% | 30.9% | 25.4% |
| Whole words, tap keeps the word open | 15.4% | 27.3% | 33.4% | 36.7% | 37.2% |
| Suffix chain, up to 3 steps | 13.4% | 26.9% | 35.3% | 41.3% | 44.2% |

Without an automatic space, most of the long-word gain over the ordinary keyboard comes from keeping the word open; the suffix chain adds 4.6–7.0 points on top of that for words of 11+ letters.

## Decisions taken from the numbers

- **The 50% rule** (owner's decision): a tap keeps the word open, and the keyboard adds the space itself when the word ends at the tapped form at least 50% of the time.
- **Engine defaults:** up to 3 steps per tap, no distinct-branch rule (`EngineOptions(slots = 3, maxSteps = 3, preferDistinct = false)`).
- **Class-level suffix chains stay in work package 5.** Forms the pack has never seen are at most 0.7% of occurrences.

## Fixed after the review

- **Step counting past a changing stem.** After `gidiyo` or `istiyo` the engine counted the stem as still unfinished, because `git` and `iste` are not the literal start of those letters. It now counts from the longest form no longer than the typed text.
- **Rarer spellings were dropped.** `burda` (27,712 occurrences) shared a key with `burada` and vanished. Each rarer spelling is now kept as a word of its own.
- **The comparison above** now uses one typist for all rows and states what the bar is assumed to show after an automatic space.

## Known weaknesses

- **Speed on one-letter prefixes.** The slowest (`k`) took 34 ms on this PC against a 20 ms target, and a phone is several times slower. The fix belongs in work package 3: the model builder computes the answers for one- and two-letter prefixes once and stores them in the pack.
- **Zemberek offers several readings of a word and the builder keeps one**, chosen without the sentence (longest stem, then fewest suffixes). This puts some forms in the wrong branch. Example: `yaptık` is filed as "that … did" (`yaptığı`, `yaptığını` build on it), so it outranks `yaptı` after `yap`.
- **Stems that lose a vowel** (`burun` → `burnu`) are still counted one step too far while the stem is being typed.
- **The source list lowercased capital I as i.** Words such as `ışık` appear partly as `işık`, which Zemberek rejects; about 37,000 occurrences are lost.
- **The source list repeats some words in different capitalisation.** The test file therefore lists 5,921 words twice; the counts are right, the number of distinct forms is slightly overstated.
- **A damaged pack file** fails with a read error that does not name the line.
- **Foreign stems get no suggestions yet** (`push`). That is work package 5.

## Demo output

```
yap             →  [ yapma ]  [ yapıyor ]  [ yaptık ]
yapacak         →  [ yapacağım ]  [ yapacağız ]  [ yapacaksın ]
yapacaklar      →  [ yapacakları ]  [ yapacaklarını ]  [ yapacaklarım ]
yapacaklarınız  →  [ yapacaklarınızı ]  [ yapacaklarınızdan ]  [ yapacaklarınızın ]
kitap           →  [ kitabı ]  [ kitaplar ]  [ kitapları ]
gel             →  [ geldi ]  [ geliyor ]  [ geldik ]
gidiyo          →  [ gidiyor ]  [ gidiyorum ]  [ gidiyoruz ]
burd            →  [ burda ]  [ burdan ]  [ burdayım ]
push            →  (no suggestions)
```
