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

The gain is small in everyday typing, as the design said: 32 more words among the three in 5,008 places, 20 more in the first place. Most of it is English (24 of the 32 and 13 of the 20).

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

## What the keyboard does (0.24.0)

- **The two words before** are read from the text before the cursor (`Sentences.before`, the same 48 characters as in 0.23.1), also across a comma; for a sentence's second word they are the sentence's start and its first word. Where the second word back cannot be told (a number or a sign stands there, the 48 characters are used up, the box gives no text) the pairs answer as in 0.23.1.
- **Before a word** (`SuffixBar.beforeWord`, `NextWordBar.beforeWord`): HeliBoard's first two guesses, then the table's best word that is not among them, as in 0.23.1; the table's list now starts with the words that follow the two words before. Where the table's first word comes from the two words and its share is at least 40% (`NextWordBar.STRONG_SHARE = 80` of 200), it takes the first place and the others move one place to the side. Where that word is HeliBoard's first guess already, nothing moves and HeliBoard's entry stays.
- **While a word is typed** (`SuffixBar.guessWhileTyping`): a pair HeliBoard has for the word before, else the table's best word behind the two words that starts with the typed letters, else the pairs' best.
- **Behind a tapped form** that has longer forms the bar is 0.23.1's: the longer forms first, one guess at the side. The guess now asks the two words before, the tapped form being the second of them (`SuffixChain.wordBeforeForm`), and is never moved.
- **A table of 0.23.1's version,** or one that is cut short, is refused when it is opened; the pack still loads and the bar has no table guess.
- **The recording:** `next2` for a word from the two words before, `next2-first` where it took the first place by the rule, `next2-first-own2` where the word that took it was HeliBoard's second guess (the bench puts it back among HeliBoard's guesses when it puts the bar of the pairs alone together), `next` for a pair's word as before.

## The bar on the emulator

Android 15, Turkish layout with English and Swedish, number row shown, SMS app; the signed recording builds of 0.23.1 and 0.24.0, each from a clean install with no typing history, the same made-up lines in the same order, each line in a recording session of its own and the box cleared before it. The bars are the last `bar` line of each session, written in the order of their places: the first is the middle of the bar, the second its left, the third its right. Marks: ¹ a pair's guess (`next`), ² a guess from the two words before (`next2`), ²↑ one that took the first place by the rule (`next2-first`), ²↑ʰ one that took the first place and was HeliBoard's second guess (`next2-first-own2`), ⁺ a word of the suffix bar (a longer form of the tapped word, or a word for the typed letters); no mark is HeliBoard's own guess. The bars are those of the final build (typed again after the review's fix; only the kind of `what` behind `no matter` differs from the first build's). The helpers and the recordings of these runs are kept outside the repository.

**An empty history.** Six phrases per language from `suffix-engine/phrases/`, typed up to their last word. By the phrases report `i would like`, `no matter` and `sooner or` are strong and `have a nice`, `thank you so` and `as a matter of` weak; of the Swedish six the first four are strong, of the Turkish six the first three.

| Typed | 0.23.1 | 0.24.0 |
|---|---|---|
| `have a nice` | `and` · `I` · `to` ¹ | `and` · `I` · `day` ² |
| `i would like` | `a` · `that` · `to` ¹ | `to` ²↑ · `a` · `that` |
| `no matter` | `and` · `what` · `of` ¹ | `what` ²↑ʰ · `and` · `how` ² |
| `sooner or` | `a` · `not` · `something` ¹ | `later` ²↑ · `a` · `not` |
| `thank you so` | `I` · `that` · `you` ¹ | `I` · `that` · `much` ² |
| `as a matter of` | `a` · `this` · `the` ¹ | `a` · `this` · `fact` ² |
| `as soon as` | `a` · `an` · `you` ¹ | `a` · `an` · `I` ² |
| `as soon as` and a `p` | `possible` ¹ · `på` · `part` | `possible` ² · `på` · `part` |
| `det spelar ingen` | `fara` ¹ · `aning` ¹ · `roll` ¹ | `roll` ²↑ · `fara` ¹ · `aning` ¹ |
| `till och` | `jag` ¹ · `det` ¹ · `du` ¹ | `med` ²↑ · `jag` ² · `från` ² |
| `hur som` | `en` ¹ · `du` ¹ · `jag` ¹ | `helst` ²↑ · `en` ¹ · `du` ¹ |
| `vi ses i` | `don't` · `mean` · `en` ¹ | `morgon` ²↑ · `don't` · `mean` |
| `med andra` | `sidan` ¹ · `är` ¹ · `som` ¹ | `ord` ² · `kvinnor` ² · `sidan` ¹ |
| `jag tror` | `att` ¹ · `du` ¹ · `inte` ¹ | `att` ² · `inte` ² · `det` ² |
| `çok teşekkür` | `ederim` ¹ · `ederiz` ¹ · `etmek` ¹ | `ederim` ²↑ · `ederiz` ² · `etmek` ¹ |
| `en kısa` | `bir` ¹ · `sürede` ¹ · `zamanda` ¹ | `zamanda` ²↑ · `sürede` ² · `bir` ¹ |
| `ne var ne` | `kadar` ¹ · `oldu` ¹ · `zaman` ¹ | `yok` ²↑ · `de` ² · `kadar` ¹ |
| `her şey` | `yok` ¹ · `var` ¹ · `değil` ¹ | `yolunda` ² · `yoluna` ² · `için` ² |
| `geçmiş` | `en` ¹ · `olsun` ¹ · `bir` ¹ | `olsun` ² · `zaman` ² · `en` ¹ |
| `haberin` | `var` ¹ · `yok` ¹ · `olsun` ¹ | `olsun` ² · `var` ² · `yok` ² |
| `çok teşekkü`, then `teşekkür` tapped in the middle | `teşekkürler` ⁺ · `teşekkürlerim` ⁺ · `ederim` ¹ | `teşekkürler` ⁺ · `teşekkürlerim` ⁺ · `ederim` ² |

- Every strong guess stands first, with HeliBoard's two beside it where it has any; every weak one stands third behind HeliBoard's two (`day`, `much`, `fact`), and first where HeliBoard has none (`ord`, `yolunda`, `olsun`), as a pair's guess does in 0.23.1.
- `no matter`: `what` was HeliBoard's second guess already. It moves to the first place and stands once, and the recording says that it was HeliBoard's second.
- `as soon as` shows `I` behind HeliBoard's two, not `possible`: three words before are not built. With the `p` the guess is `possible` on both versions (the pairs have it behind `as` too); the recording now names the two words as its source.
- **While a word is typed**, on both versions: `her şey` and a `y` shows `yolunda` ² · `yap` ⁺ · `yok` ⁺ on 0.24.0 and `yap` ⁺ · `yok` ⁺ · `ya` ⁺ on 0.23.1; `no matter` and a `w` shows `what` · `was` · `with`, all HeliBoard's own, on both (a guess of HeliBoard's comes before the table's); `ne var ne` and a `y` shows `yap` ⁺ · `yok` ⁺ · `ya` ⁺ on 0.24.0, the guess `yok` being on the bar already, where 0.23.1 put the pair's `yapıyorsun` first. Asked of the shipped tables alone, for 27 of the phrases with the first letter of their last word, the guess differs for four (`no matter` + `w`, `her şey` + `y`, `ne var ne` + `y`, `in my` + `o`): after a letter the one word before is mostly right already, as the design's count said.
- `vi ses i`: HeliBoard's `don't` and `mean` on the bar are 0.23.1's, a guess of its English dictionary behind `i`. Not this package's.
- **The tapped form:** the two longer forms keep the first two places and `ederim` is the one guess at the side, on both versions.

**Beside HeliBoard's own guesses.** For each of the six English phrases another word was typed three times behind the same word (`it was nice try`, `it is like this` and so on, twelve lines three times each), and the phrases were typed again:

| Typed | 0.23.1 | 0.24.0 |
|---|---|---|
| `have a nice` | `and` · `I` · `to` ¹ | `and` · `I` · `day` ² |
| `i would like` | `a` · `that` · `to` ¹ | `to` ²↑ · `a` · `that` |
| `no matter` | `and` · `what` · `of` ¹ | `what` ²↑ʰ · `and` · `how` ² |
| `sooner or` | `a` · `not` · `something` ¹ | `later` ²↑ · `a` · `not` |
| `thank you so` | `I` · `that` · `you` ¹ | `I` · `that` · `much` ² |
| `as a matter of` | `a` · `this` · `the` ¹ | `a` · `this` · `fact` ² |

The bars are those of the empty history: HeliBoard's history offered none of the words typed three times, on either version, as in package 14's check (`docs/wp14-notes.md`). HeliBoard had two guesses of its own from its dictionary in both runs, so the lines show what the design asks for (the strong ones first, the weak ones third); that a learned pair comes before the table's word while a word is typed rests on the unit tests (`SuffixBarTest`, `SuggestTest`).

**"Next-word suggestions" off** (0.24.0): no table guess anywhere.

- `have a nice`: (empty)
- `i would like`: (empty)
- `as soon as p`: `på` · `part` · `peki` ⁺
- `çok teşekkür`: (empty)
- tapped: `teşekkürler` ⁺ · `teşekkürlerim` ⁺ · `teşekkürlerimi` ⁺

**The suffix bar off** (0.24.0): HeliBoard's bar, no table guess.

- `have a nice`: `and` · `I` · `talking`
- `i would like`: `a` · `that` · `you`
- `as soon as p`: `på` · `part` · `o`
- `çok teşekkür`: (empty)
- tapped: (empty)

**Incognito** (0.24.0; the recorder does not run in incognito, so the bars were read from pictures): `have a nice` → `and` · `I` · `day`; `i would like` → `to` · `a` · `that`; `as soon as` and a `p` → `possible` · `på` · `part`; `çok teşekkür` → `ederim` · `ederiz` · `etmek`. The guesses of the first run.

## Size and time

- **The APK:** the signed release build is 60,980,094 bytes, 1,810,168 more than 0.23.1's 59,169,926; the recording build 61,017,406 (0.23.1: 59,206,471). The tables are stored unpacked, so the APK grows by the tables' 1,808,495 bytes and under 2,000 bytes of code.
- **Opening the tables** when the keyboard starts (once; every number of the file is checked, 7.21's way): the emulator's log says 60 to 100 ms for the three tables on the first build's runs and 100 to 296 ms on the final build's, typed while the PC was loaded with other work; 0.23.1 took 29 and 50 ms. About twice the time, for a file a third larger: the second level's rows are checked one by one. It happens on a thread of its own at the lowest priority, as before; no key waits for it.
- **The largest entries** of the second level are not among the 70 phrases: the start of a Turkish sentence with `bu` has 1,087 next words and the start of an English one with `the` 835 (the review's count). A question walks such a list once, 4 bytes a word; that is microseconds, not measured apart.
- **Time of one question to the tables** (the design allows less than a millisecond per key). A loop on the PC over the three shipped tables, mapped as on the phone: every place of the 70 phrases (151 questions, 500 rounds, while the emulator was typing), without the keyboard's question "do I know this word". Before a word: a median of 2.3 µs with one word before (0.23.1's question) and 5.9 µs with two; 99 in 100 under 30 µs. After one letter: 3.2 µs and 4.9 µs; 99 in 100 under 23 µs. On the emulator the whole question of 0.15.0, the dictionary's answers included, took a median of 0.69 ms (`docs/wp14-notes.md`); the second level adds a few thousandths of a millisecond to it.

## The independent review

One reviewer with a fresh context read the whole branch against design 7.33, the plan and its five points of attention. It found no defect in what the keyboard shows or writes, checked the shipped pairs against 0.23.1's files by a count of its own (same pairs, weights, order, spellings and marks) and counted the phrases report again from the tables alone (53, 32 and 33, as above). Three points had to be settled before a release:

1. **The example for "while a word is typed" was not supported.** The changelog and the news said that `no matter` and a `w` shows `what` "until now `with`". That came from the tables alone; on the phone HeliBoard's own guess `what` comes before the table's, in 0.23.1 too. Typed on both versions (above): the example is now `her şey` and a `y`, which shows `yolunda` on 0.24.0 and did not on 0.23.1. Two other wordings were corrected with it ("most of it in English", and the README's sentence about what you write often).
2. **The recording could not tell a moved guess from one HeliBoard had first anyway, and lost HeliBoard's own entry.** The table's copy of the word stood first with the kind `next2-first` also where HeliBoard's first or second guess was the same word, so a later count on recordings of 0.24.0 would have taken the bar of 0.23.1 for worse than it was. Fixed with tests first (`NextWordBarTest`, `SuffixBarTest`, `RecordingTest`, `NextPlacesTest`): HeliBoard's first guess keeps its place and its entry; a moved guess that was HeliBoard's second has the kind `next2-first-own2`, and the bench puts it back among HeliBoard's guesses. The bar's words are the same as before the fix. New build, the emulator's lines typed again.
3. **The emulator's lists** were still being typed when the review read the branch; their result is below, for the final build.

Deferred (minor, not fixed):

- `SuffixBarTest.withoutHeliBoardsGuessesTheGuessIsFirstAndFillWordsFollow` checks the first two words and the bar's length, not that the three words differ.
- "While typing beside a fix and beside a correction" has no test of its own with a guess from two words: it rests on 7.21's tests of the bar's sharing, which do not look at where the guess comes from.
- The bench does not replay the guess behind a tapped form on bars of 0.15.0 and later (it replaces only an entry of HeliBoard's there), so the Turkish lines of the proof neither gain nor lose from that change.
- Where a strong guess was HeliBoard's second guess, the table's spelling is shown, not HeliBoard's (a learned `Day` becomes `day`).
- `NextWords.open` does not refuse a share byte above 200 (it would only read as strong).
- `next.sh` with two `--tables` folders of the same last name stops with an error.

Set aside by the reviewer, and how they stand: a text box that gives less text than asked reads as a sentence's start, as since 7.21, and may now bring a sentence-start guess to the middle; with the cursor right behind a word and no space the bar guesses the next word, as in 0.23.1, now possibly in the middle; the second word back from HeliBoard's own shorter look-back (used where the box gives no text) could be a cut piece, which the table almost never has; a strong guess that is wrong for this user stays in the middle every time, since nothing is learned (the design's non-goal, for the owner to judge on the phone); swipe typing gets no guess from two words; opening the tables touches 1.8 MB more at the keyboard's start, the way 7.21's tables are opened. None is changed in this package.

Not seen on a device: a pair HeliBoard learned from typing beside a strong guess (the unit tests cover the order).

## The emulator's lists on the final build

`sweep.py run` with the final signed release build, all 12 runs, 857 lines (3 hours 20 minutes, the PC loaded with other work): 855 lines as the baseline, and 2 lines of the run `suggestions` other than it. Both are the same word: `bugün yapamıyroum` and `yapamıyroum` stayed as typed, where the baseline has `yapamıyorum` (the swapped letters of 7.29).

It is not a change of this version. What was found:

- **Typed again, the list is the baseline's.** The same list on the same emulator right after the run: 0.23.1 43 of 43 lines as the baseline, the final build of 0.24.0 43 of 43.
- **The emulator stood still at that minute.** Its log of 02:37 has, within 15 seconds: the text box answering the keyboard's question for the word at the cursor after 0.4 to 0.9 s (five warnings), a picture of the keyboard that took 6.3 s, and the message app leaving out 37 and 30 pictures in a row. The run of the list took 13 minutes that time and 9 minutes each time after. The proof was being counted again on the PC during it, beside another program's build.
- **Why two lines from one miss.** The sweep types a line that differs a second time and keeps only the second result. If the first typing left the letters standing, the keyboard had seen them stand once by then (a word that stood is kept by the engine, and the list's own header says the keyboard keeps what it has seen from line to line); the next line is the same word. That part is the likely reading, not traced: what the first typing wrote is not kept.
- **The code.** Nothing on the way of that rule was changed: in HeliBoard's shared code this version changes only which words before the guess is asked with.

How a stalled text box makes the space write no correction was not traced further; it is the same code as in 0.23.1.

**Beside it, in the log:** at 02:22, on the first start after the keyboard's data was cleared, the keyboard's process ended once with an error in HeliBoard's own start code and was started again by the system six seconds later (the sweep starts the keyboard three times, so no line saw it). `App.onCreate` starts `SubtypeSettings.init` and `Settings.init` side by side, and the first asked `Settings.isTablet` before the second had run. The code is HeliBoard's and the same in 0.23.1; it is not changed here.

`test_sweep.py`: 15 tests, all pass.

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
