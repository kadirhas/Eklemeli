# Work package 14 notes: the next word from the word before

Design: section 7.21 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-22-wp14-next-word.md`. Version 0.15.0 (code 26).

## What was built

- **A tool that counts word pairs** (`next-count` and `next-pack` in the model builder, `suffix-engine/build-next-words.sh`): from a text of one sentence per line it counts which word follows which, also across a comma, and which word starts a sentence; a word the text writes with a capital inside a sentence more often than not is taken for a name and left out, except English `I` and its short forms.
- **Three tables**, one per language, in `app/src/main/assets/suffixchain/`: pairs seen at least 20 times in the first 150 million words of the subtitle text, at most 100 next words per word. `suffix-engine/DATA-SOURCES.md` has the source, the credit, the command and the checksums.

  | Table | Pairs | behind words | Bytes |
  |---|---|---|---|
  | `tr.next` | 360,422 | 63,586 | 2,752,547 |
  | `en.next` | 233,770 | 28,079 | 1,386,652 |
  | `sv.next` | 183,855 | 22,962 | 1,108,636 |

- **The engine** (plain Kotlin): the word before the cursor (`Sentences`), a table and its two questions (`NextWords`), which table answers and what is never a guess (`NextWordGuesses`), and how a guess shares the bar's places (`NextWordBar`).
- **The bench** (`suffix-engine/next.sh`): rebuilds, for every word of a recording, the bar before its first letter and after one and two letters, and counts how often the word is among the three.
- **The keyboard:** the three moments of 7.21 (below), only where "Next-word suggestions" is on and the suffix bar is active, also in incognito mode. No new switch.
- **The recording** marks an entry that came from a table with the kind `next`, and every `bar` line names the language the bar went by (`lang`). The reader and the bench read recordings of 0.7.0 to 0.15.0.

## The bar with a table

- **Before a word:** HeliBoard's first two guesses stay, the table's best word takes the third place; where HeliBoard has fewer, the table fills up to three. Then the fill words as before.
- **Behind a tapped form** (7.19): the one place for a guess holds the table's best word; HeliBoard's own guess where the table has none.
- **While a word is typed:** one place holds the word that the word before and the typed letters point to. A pair HeliBoard learned from the owner's typing comes before the table's word. An engine fix, a correction and an offer keep their places; the guess takes the first place that is left, from the first letter on.
- **A guess is only shown.** The space writes what it wrote in 0.14.1. A tapped guess is written like any tapped word, with its space.
- **Never a guess:** a name, a word HeliBoard holds back as offensive, a word that neither the pack nor a word list of an enabled language has, the word before itself.
- **The word before** is read from the text in front of the cursor, across a comma, a quote or a bracket. A dot, a question mark, an exclamation mark, a line break or the start of the field: the table answers for the start of a sentence. Behind a number, and where the word touches a digit, `@`, `_` or `/`: no guess from the table.
- **Which table:** the sentence's language as the bar takes it (7.19); where that table has nothing behind the word before, the table of another enabled language that has the word.

## The bench on the four recordings

**The result: the gate of 7.21 is met.** The word the owner typed next is among the three on the bar before the first letter in 488 of 3,164 places (15.4%; the gate is 13%, today's bar 341 or 10.8%), and after one letter in 448 of 1,613 (27.8%; the gate is 26%, today 349 or 21.6%). It is also met on each half of the sessions alone (15.4% and 27.8% on both).

**What is counted.** The four recordings of 2026-12-06, 2026-12-10, 2026-12-15 and 2026-12-21: 101 sessions, 3,755 word lines. 528 words that were taken back and 63 that are not letters are left out; 3,164 places remain. One place is one word the owner kept. "Today" is the bar as recorded, "with the tables" the same bar rebuilt as 0.15.0 builds it. After one and two letters only words typed straight through, with a bar line at that moment, are counted, as in the measurement. Counts only; no word of a recording is printed.

| | Places | Today | With the tables | Newly right | Newly wrong |
|---|---|---|---|---|---|
| Before the first letter | 3,164 | 341 (10.8%) | 488 (15.4%) | 186 | 39 |
| in a Turkish sentence | 1,495 | 62 (4.1%) | 120 (8.0%) | 71 | 13 |
| in another language | 1,669 | 279 (16.7%) | 368 (22.0%) | 115 | 26 |
| After one letter | 1,613 | 349 (21.6%) | 448 (27.8%) | 117 | 18 |
| in a Turkish sentence | 786 | 105 (13.4%) | 150 (19.1%) | 53 | 8 |
| in another language | 827 | 244 (29.5%) | 298 (36.0%) | 64 | 10 |
| After two letters | 1,430 | 507 (35.5%) | 574 (40.1%) | 83 | 16 |
| in a Turkish sentence | 734 | 210 (28.6%) | 231 (31.5%) | 29 | 8 |
| in another language | 696 | 297 (42.7%) | 343 (49.3%) | 54 | 8 |
| One place only, before the first letter | 3,164 | 200 (6.3%) | 247 (7.8%) | 164 | 117 |

"Newly wrong" is a place where the recorded bar held the word and the rebuilt bar does not: the table's word took the place of an entry that was right. "One place only" is the bar behind a tapped form, counted on every place: there the table's word replaces HeliBoard's one guess, and it loses 117 to win 164.

**The sentence's language** comes from the recording's `engine` line in 3,101 places and from the word before in 63; in 379 places the bench cannot tell which of the other languages it was and asks their tables in the order of the session's languages. 1,495 places are Turkish, 1,523 English, 146 Swedish.

### The values the builder chose, and how

Each was changed alone, all sessions, the rest as built.

| What | Before the first letter | After one letter | After two letters | Size of the three tables |
|---|---|---|---|---|
| As built: seen at least 20 times, at most 100 next words per word | 488 | 448 | 574 | 5.2 MB |
| Seen at least 50 times | 483 | 444 | 568 | |
| Seen at least 200 times | 472 | 436 | 564 | |
| At most 20 next words per word | 488 | 428 | 545 | |
| At most 50 next words per word | 488 | 447 | 557 | |
| No limit per word | 488 | 452 | 577 | 8.7 MB |
| Names kept | 490 | 447 | 576 | |
| Without asking whether the keyboard knows the word | 489 | 448 | 574 | |
| Without the answer of another language's table | 488 | 447 | 573 | |
| The guess first only from two letters | 488 | 440 | 574 | |
| Today's entry first at every length | 488 | 440 | 564 | |

- **20 and 100:** a rarer pair still helps, and a limit below 100 costs places while a word is typed. No limit is 4 places better after one letter and takes the tables above the 8 MB the design allows; after two letters it gets 24 newly wrong against 16.
- **The guess takes the first free place from the first letter on.** The design left "first from two letters" as the starting point. From the first letter it is right in 8 places more after one letter, on both halves (209 against 203 and 239 against 237), with no more places newly wrong. One constant (`NextWordBar.GUESS_FIRST_FROM`) puts it back.
- **Names and the question "does the keyboard know the word"** cost 2 and 1 places before the first letter; they are there so that the bar shows no name of a film and no word no list has.

### Where the bench differs from the measurement

- **After one letter, today: 349 of 1,613, not 365 of 1,615.** In 16 places the bar line at that moment already held the whole word as the typed letters, and the measurement counted the typed entry as a hit. The bench counts only an entry the owner could have tapped instead of typing. After two letters 507 against 508, the same way.
- **Places without a bar line before the first letter: 292, not 336.** The 336 were counted on all word lines; among the kept places it is 292, which is the measurement's own number for them (268 and 24).

## On the emulator

Android 15, Turkish layout with English and Swedish, number row shown, SMS app. The published 0.14.1 and the locally signed 0.15.0, each from a clean install with no typing history, the same lines in the same order. The helpers, runs and bar pictures are kept outside the repository. Bars are written left · middle · right.

| Moment | 0.14.1 | 0.15.0 |
|---|---|---|
| after `teşekkür` and a space | bu · bir · ne | ederiz · **ederim** · etmek |
| then `e` | evet · et · ett | et · **ederim** · evet |
| then `ed` | ediyor · eder · ederim | the same |
| after `çok` and a space | bu · bir · ne | güzel · **iyi** · fazla |
| then `g` | gel · git · get | git · **güzel** · gel |
| then `gü` | gü · ğu · güzel (the space writes `ğu`) | the same, and the space writes `ğu` |
| behind `teşekkür,` | bir · teşekkür · bu | ederiz · ederim · etmek |
| an empty field, and after `Geldim. ` | Bir · Teşekkür · Bu | Evet · Bu · Ne |
| then `B` | Bu · Bir · By | the same |
| `gel`, and the right slot tapped | Geliyorlar · Geliyorum · teşekkür | Geliyorlar · Geliyorum · musun |
| after `thank` and a space | God · you · goodness | the same: the table's `you` is there already |
| after `I am very ` | well · good · much | the same |
| after `tack` and a space, the bar going by English | on · a · any | on · a · but |

- **Taps.** `teşekkür`, a space and a tap on the middle wrote `Teşekkür ederim ` with its space; the bar then showed longer forms and one guess. `çok`, `g` and a tap on the middle wrote `Çok güzel `. In an English sentence a tap on `much` wrote `I am very much`, and the space comes with the next letter, as for every word HeliBoard writes itself (7.19 gives the space at once to a word of the pack).
- **A guess is only shown.** `çok`, `g` and a space wrote `Çok g `. Every line of the list wrote the same text in 0.15.0 as in 0.14.1.
- **Switches.** With the suffix bar off, and with "Next-word suggestions" off, ten bars each (before a word, after one and two letters, behind a tapped form, after an English word) were the same in 0.14.1 and 0.15.0. In incognito mode 0.15.0 showed the guesses.
- **The recording build** marked the table's entries `next`, a tapped one in its `pick` line too, and wrote `lang` on every `bar` line (`tr`, and `en` after `I`). `recording.sh` read the file: 34 words, 187 keys.
- **What a learned pair does was not seen.** `kedi masa` typed five times: HeliBoard's history offered no `masa` behind `kedi` in either version, so "a learned pair comes before the table's word" rests on the unit tests.
- **The user's most used words give way.** In 0.14.1 the bar behind `kedi` showed `masa`, as a fill word (the most used words of the typing so far). In 0.15.0 the table has three words behind `kedi` (mi · gibi · yavrusu) and the fill words get no place. The design puts the table before the fill words, and the bench counts this trade on real typing (39 places lost, 186 won); on a made-up list that repeats two words it goes the other way.
- **The sentence's language decides the table.** Behind `tack`, while the bar went by English, the English table answered (`but`), not the Swedish one (`för`). That is package 16's subject.
- **Odd guesses seen:** behind a single letter typed as a word (`y`) the Turkish table offers `a · e · o`.
- **One run was thrown away.** After the first clean start of 0.15.0 the keyboard wrote `Jedi mass` for `kedi masa` and left `gü` alone. It was the known half-copied word list of a first start (`docs/wp13-notes.md`), not the build: two more clean runs of the same APK wrote what 0.14.1 writes, and the helper now starts the keyboard three times and prints the sizes of the copied lists.

## Size and time

- **Size.** The signed APK is 59,141,604 bytes against 53,888,522 for the published 0.14.1: 5.25 MB more, below the 8 MB the design allows. The recording APK is 59,166,025 bytes. `check-apks.sh` passes on both.
- **Loading.** The three tables are opened in 30 to 66 ms after the pack, mapped from the APK, not read into memory.
- **Time per bar update,** from the recording builds of both versions typing the same 34 words one after the other on a PC that was busy with other work: while a word is typed a median of 158 ms in both (152 updates each); before a word 170 ms in 0.14.1 and 196 ms in 0.15.0 (33 each). The plan asked for the debug log with and without tables; the two recording builds give the same comparison with the released code.
- **The replay** of the four recordings (`replay.sh`) prints what it printed before the package, but for the columns of milliseconds.

## What is open

- **Merge, push and release** each wait for the owner's word.
- **The builder's calls** of 7.21, which the owner has not spoken to one by one, and two more from the bench: the guess takes the first free place from the first letter on, and the tables hold pairs seen at least 20 times, at most 100 per word.
- **A phone test, and a new recording.** The four recordings chose the values and passed the line; the halves say the choice does not hang on a few sessions, but the first independent look is typing that the tables have not been tuned on. From 0.15.0 a recording says which entries came from a table and whether one was tapped.
- **The user's own most used words before a word** give way to the table's words (above). If the phone shows that they are missed, one of the three places can stay theirs; the bench can count that trade first.
- **A word that two languages have** (`tack`) is answered by the table of the language the bar goes by. It belongs to package 16, the sentence's language.
- **A single letter as the word before** gets guesses from the table.
- **A tapped guess of another language** gets its space with the next letter, HeliBoard's way, while a tapped word of the pack gets it at once (7.19).
- **Not seen on the emulator:** a learned pair in front of the table's word; a table that cannot be read (both rest on unit tests).
