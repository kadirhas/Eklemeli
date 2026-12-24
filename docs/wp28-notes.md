# Package 28 notes: a short word with one key beside the meant one (version 0.21.0)

The owner approved the rule and the setting "common words only" on 2026-12-24. Design 7.27. No word of a recording is in this file; the scripts and their outputs are outside the repository.

## The sketch

Unit: one word line; 3,755 in the four recordings of 2026-12-06 to 2026-12-21, 1,845 of them with 2 to 4 letters. The rule could be asked for 126 (the letters are no word of the sentence's language, typed without going back into the word, and the phone wrote no other word): 45 of two letters, 57 of three, 24 of four. Each was followed to the word that stood at its place in the end. The touch was measured as the share of the way from the middle of the typed key to the middle of the other key.

Two and three letters, touch a quarter of the way or more:

| Setting | Words written | Right | Broken | Wrong before and after | Nothing in the end |
|---|---|---|---|---|---|
| Any word of the sentence's language | 60 | 36 | 7 | 6 | 11 |
| Words counted 150 or more | 47 | 30 | 4 | 2 | 11 |
| Only letters that are a word of no enabled language | 25 | 16 | 1 | 1 | 7 |

- Four letters give nothing: 0 to 7 right against 2 to 11 broken over the settings tried.
- Without a touch condition the rule breaks about as many as it fixes.
- A trigger in between (a word of another enabled language is replaced only by a word far more common) changed little.
- A helper made the first count; the main session counted the table above again with its own script and got the helper's numbers.

## The rule as built, on the bench

Unit: the 3,449 whole words the bench follows; against the rule of 0.20.0; each changed word followed to the end.

| Support | Count | Changed | Right | Broken | Wrong before and after | Nothing in the end |
|---|---|---|---|---|---|---|
| 0.018 | 150 | 38 | 23 | 5 | 3 | 7 |
| 0.004 | 150 | 39 | 23 | 5 | 3 | 8 |
| 0.05 | 150 | 33 | 21 | 4 | 2 | 6 |
| 0.09 | 150 | 29 | 19 | 4 | 1 | 5 |
| 0.018 | 100 | 47 | 29 | 7 | 4 | 7 |
| 0.018 | 0 | 52 | 30 | 8 | 7 | 7 |
| 0.018 | 200 | 20 | 12 | 4 | 1 | 3 |

The first row is what was built. Of its 38: 26 were left as typed by the phone and 12 stood behind a respelling (7.26). The line set before building (3 right for each broken, at least 20 right) is met.

Why fewer than the sketch's 30: the bench follows whole words only, leaves a word to the engine where the engine has any fix, and reads the touch with the keyboard's own model, which also weighs how far the touch lies from the line between the two keys.

"Broken" is an upper count: a word that was kept may be a typo left standing, and nobody read the words.

## On a new recording

A keyboard of 0.21.0 names the word on the engine line (`"short":"in"`) and writes `"by":"short"` on the word line. Whether the owner then kept the word is read as for any other word; the count above can be made again with those lines alone.

## Tests

Each failed before its change, except the three keyboard tests that say what stays.

- Engine: `ShortWordTest` (11), `SpaceRuleTest` (`aShortWordIsWrittenWhereASuggestionContinuesTheLetters`).
- Bench: `ReplayTest` (6: the word a key away, what stays, the keyboard's own correction to another word, behind a respelling, the gap where nobody says the sentence's language, the rule of a version), `SentenceListsTest` (the count of a word in the sentence's language).
- Keyboard: `SuggestTest` (5: written when the touch leans; stays on the middles of the keys; stays for a word of the sentence's language; yields to a correction to another word; read behind capitals), `RecordingLinesTest` (the field and `by`).
