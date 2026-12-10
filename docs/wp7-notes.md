# Work package 7 notes

Date: 2026-12-01. Design: section 7.11 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plans: `docs/superpowers/plans/2026-12-01-wp7-taps-engine.md` for the engine half, `docs/superpowers/plans/2026-12-01-wp7-taps-keyboard.md` for the keyboard half.

Package 7 was built in two halves: first the engine, which can be tried in a terminal, then the keyboard (version 0.6.0). The sections follow that order.

## Engine half: what the engine does now

- **Up to three wrong letters are fixed.** One wrong letter from three typed letters, as before; two from four typed letters; three from eight.
- **Where the tap landed counts.** The engine has a picture of every letter key: the middle of the key and how far a finger scatters around it. From it comes, for each tap, how well it speaks for the keys around the one that was hit: equally well at the border between two keys, about 0.03% for a tap in the middle of its own key.
- **A fix is scored by how common the word is, times what the taps say.** The space writes the best fix when it is clearly ahead of the next one (3 times, as before) and its score reaches a floor. So a common word needs little support from the taps and a rare word needs a tap near the border.
  - The floor is 0.5. What a tap in the middle of the wrong key still fixes depends on where the meant key lies:

    | the meant key | what the tap says for it | the space writes the word if it is written |
    |---|---|---|
    | beside the hit key, top or bottom row | 0.03% | about 1,500 times or more (`yao!acak` → `yapacak`) |
    | beside the hit key, middle row (its keys are a little wider apart) | 0.008% | about 6,600 times or more |
    | in the row above or below | practically nothing | never; the word is still offered in the bar (`tanıştırırdık!`, `g!e!o!i!y!o!r!`) |

    Package 6 wrote `geliyor` for `geoiyor` wherever the `o` was hit. Now a clean hit in the middle of a key in the wrong row is read as meant, and the fix only shows in the bar.
  - The user's own words and forms of learned stems are not held to the floor. With one changed letter they are fixed as in package 6, whatever the tap says. With two or three changed letters the taps must speak for the change (0.001 for all changed letters together; not measured), so that a new word near one of the user's words is not rewritten into it.
- **A typo that still begins a word is fixed when its tap speaks for it** (`feldi` typed with the `f` near the `g`: the bar keeps `feldispat`, the space writes `geldi`). The tap has to speak at least 0.3 for the other key. Package 6 left all of these alone.
- **A complete word is never changed**, wherever its taps landed (`gelsin` with the `n` tapped next to `m` stays).
- **The engine still knows no keyboard.** It gets, for every typed letter, the letters it may have been meant as, each with a number between 0 and 1. The letter table of package 6 is one way to give that (every neighbour counts fully, one wrong letter, no floor); the picture of the keys with the touch points is the other.
- **The picture is plain numbers per key** (middle, scatter across, scatter down), the same for every key. A later package can put learned numbers in their place; package 8 did not, because the first recording showed that learned numbers would break more words than they fix (design 7.13).

Try it: `suffix-engine/demo.sh`. A plain letter has no touch point. `o/p` is an `o` tapped near the border towards `p` (where the tap speaks half as well for `p` as for `o`). `o!` is an `o` tapped in the middle of its key.

```
yaoacak          →  [ yapacak ]  [ yapacağım ]  [ yapacağız ]   corrected; the space writes yapacak
yao/pacakls/ar   →  [ yapacaklar ]  [ yapacakları ]  [ yapacaklarını ]   corrected; the space writes yapacaklar
yao/pan          →  [ yapan ]  [ yapanlar ]  [ yapana ]   corrected; the space writes yapan
yao/lan          →  [ yalan ]  [ yalancı ]  [ yalanla ]   corrected; the space writes yalan
yao!an           →  [ yapan ]  [ yapanlar ]  [ yapana ]   corrected; the space writes yapan
f/geldi          →  [ feldispat ]; the space writes geldi
f!eldi           →  [ feldispat ]
tanıştırırdık!   →  [ tanıştırırdım ]   corrected
tanıştırırdık/m  →  [ tanıştırırdım ]   corrected; the space writes tanıştırırdım
g!e!o!i!y!o!r!   →  [ geliyor ]  [ geliyorum ]  [ geliyorlar ]   corrected
gelsin/m         →  [ gelsinler ]
```

`yao/pan` and `yao/lan` are the pair package 6 could not tell apart: it wrote `yalan` for both. `yao!an`, the `o` hit in its middle, becomes `yapan`: `p` is the key beside `o`, `l` is in the row below, and a finger slips sideways far more easily than a whole row down.

## Measurement

Run with `suffix-engine/taps.sh` (about 13 minutes; the full report is written to `suffix-engine/data/taps-report.txt`).

**What is assumed.** The terminal has no real taps, so a simulated finger types the words: every tap is drawn from a normal scatter around the middle of its key, round on the glass, and the key under the tap is the letter typed. How wide a real finger scatters is not known here. The measurement therefore runs three fingers, chosen by how many letters they send to a wrong key, and the engine's picture of the keys stays at its default (0.25 of a key width) for all three, because the keyboard does not know the user's finger either. The numbers show direction and size under this assumption; they are not a measurement of anyone's real typing. Real taps come with package 8.

**Unit and scope.** Occurrences of the held-back test words, each word counted as often as it occurs (20,813,020 occurrences). In scope: words of at least 3 letters that the pack has as a complete word, 18,602,824 occurrences (89.4%). A word is typed once for every 500 of its occurrences, at most 200 times, so that one draw of a very frequent word does not decide a share. Words with a letter that has no key on the layout are left out (33,132 occurrences, 0.18% of the scope). Turkish sentence, empty personal table, no other language. "Package 6 rule" is the rule of package 6 applied to the same typed letters.

| finger: scatter, in key widths | letters on a wrong key (worked out from the scatter, not counted) | words with a wrong letter | of those: one, two, three or more wrong letters |
|---|---|---|---|
| narrow, 0.20 | about 1 in 100 | 5.4% | 97.2%, 2.8%, 0.0% |
| middle, 0.25 | about 5 in 100 | 19.2% | 89.8%, 9.4%, 0.8% |
| wide, 0.30 | about 10 in 100 | 37.6% | 78.2%, 18.2%, 3.6% |

**At the space, all words with a wrong letter** (shares of those words):

| finger | package 6 rule: fixed right | fixed wrong | left | with taps: fixed right | fixed wrong | left |
|---|---|---|---|---|---|---|
| narrow | 85.4% | 0.2% | 14.4% | 90.6% | 0.1% | 9.3% |
| middle | 78.0% | 1.1% | 21.0% | 88.5% | 0.3% | 11.2% |
| wide | 66.5% | 2.2% | 31.2% | 84.1% | 0.7% | 15.2% |

Where the difference comes from, at the middle finger (3,561,996 occurrences with a wrong letter; each row's shares are of that row):

| wrong letters | the typed letters | occurrences | package 6 rule: right / wrong | with taps: right / wrong |
|---|---|---|---|---|
| one | begin nothing known | 2,804,124 | 99.0% / 0.2% | 98.9% / 0.1% |
| one | begin a known word but are not one | 132,113 | 0% / 0% | 50.2% / 0.0% |
| one | are another word | 260,708 | 0% / 0% | 0% / 0% |
| two | begin nothing known | 331,326 | 0% / 9.6% | 90.3% / 2.4% |
| two | begin a known word but are not one | 2,528 | 0% / 0% | 0% / 47.3% |
| three or more | begin nothing known | 28,707 | 0% / 0.0% | 52.4% / 0.6% |

- The gain is in the words with two wrong letters, which package 6 either left or "fixed" into a wrong word by changing one letter, and in the typos that still begin a word.
- One row gets slightly worse: one wrong letter, 99.0% → 98.9% (wide finger: 98.8% → 97.9%). The floor leaves a rare word whose tap landed far from the border.
- A typo that is another complete word (7.4% of the words with a wrong letter) is left, as designed.
- Two wrong letters in letters that still begin a known word are rare (0.07% of the words with a wrong letter) and go wrong half the time: there the engine only tries one changed letter.

**The risk: correct words the pack lacks.** The words of the frequency list seen fewer than 3 times (1,274,060 occurrences typed with every tap on its key). The share the space changes:

| | package 6 rule | with taps: narrow | middle | wide |
|---|---|---|---|---|
| all lengths | 9.0% | 0.9% | 1.1% | 1.3% |
| 3-4 letters | 18.5% | 4.3% | 4.8% | 4.8% |
| 5-6 letters | | 2.3% | 2.6% | 2.8% |
| 7-9 letters | | 1.1% | 1.4% | 1.5% |
| 10+ letters | | 0.5% | 0.7% | 0.8% |

As in package 6 this list also holds typos: of 20 changed words picked at random, about 7 were, by the builder's reading, typos that the change put right (`psikolıjik` → `psikolojik`, `aslonda` → `aslında`).

**The cost of fixing typos that still begin a word.** Correct words in the middle of typing, every tap on its key: of their starts of at least 3 letters that are not words themselves (26,539,977), a fix is named for 0.2% (narrow), 0.4% (middle), 0.6% (wide). There the centre slot would show a fix instead of a continuation, and a space typed at that moment would write it.

**A finger that is off to one side on one key.** Scatter 0.25, the `p` aimed 0.4 key widths towards `o`. Of the words with a `p`, 29.0% come out with only that letter wrong (261,997 occurrences). Package 6 rule: 94.5% fixed right, 1.3% wrong. With taps: 94.0% right, 0.1% wrong. The design expected a clear loss here; with the floor at 0.5 it is half a point, because most such words are common enough to be fixed whatever the tap says.

**Time:** mean 37 µs per answer for a word with a wrong letter at the narrow and middle finger, 39 µs at the wide one; slowest 0.34 ms (`kuşkulanur`), on the PC. Package 6 measured 38 µs. After a learned stem from outside the pack the search is held to the letters a suffix chain can begin with; a unit test keeps a 46-letter word there under 20 ms. The phone is slower; the keyboard half checks it there.

## Why these numbers

The rule table at the end of `taps-report.txt` compares the chosen rule with rules that differ from it in one thing, at the middle finger. "Balance" is fixed right minus three times fixed wrong, in points: a wrong fix counts as three missed ones, the trade package 6 made.

| | fixed right | fixed wrong | balance | correct unknown words changed | starts with a fix |
|---|---|---|---|---|---|
| package 6 rule | 78.0% | 1.1% | 74.7 | 9.0% | 0% |
| **chosen: floor 0.5, two wrong from 4 letters, three from 8, starts from 0.3** | **88.5%** | **0.3%** | **87.6** | **1.1%** | **0.4%** |
| floor 0 | 89.7% | 0.4% | 88.5 | 14.0% | 0.4% |
| floor 0.1 | 89.3% | 0.3% | 88.3 | 1.8% | 0.4% |
| floor 1 | 87.9% | 0.3% | 87.0 | 0.9% | 0.4% |
| floor 10 | 83.3% | 0.3% | 82.4 | 0.3% | 0.4% |
| one wrong letter only | 79.9% | 0.8% | 77.4 | 1.1% | 0.4% |
| two wrong letters from 6 letters | 87.3% | 0.5% | 85.9 | 1.1% | 0.4% |
| two wrong letters from 3 letters | 88.7% | 0.2% | 88.1 | 1.1% | 0.4% |
| three wrong letters never | 88.1% | 0.3% | 87.2 | 1.1% | 0.4% |
| three wrong letters from 6 letters | 88.7% | 0.3% | 87.7 | 1.1% | 0.4% |
| starts never | 86.7% | 0.3% | 85.8 | 1.1% | 0% |
| starts from support 0.5 | 87.7% | 0.3% | 86.8 | 1.1% | 0.2% |
| margin 1.5 | 88.7% | 0.4% | 87.6 | 1.1% | 0.4% |
| margin 10 | 88.1% | 0.2% | 87.4 | 1.1% | 0.4% |

- **The floor.** Without a floor the balance is best, but 14.0% of correct unknown words are changed, more than with the rule of package 6, and a tap in the middle of a key would never count as meant. The first small floor takes most of that away (0.1: 1.8%) for little; beyond 1 every step costs more fixes than it protects words. Counted per 100 typed words at the middle finger, with a changed correct word weighed like a wrong fix and 2 unknown correct words assumed in 100, the floors from 0.1 to 0.5 are within a tenth of a word of each other; 0.5 is the careful end of that flat stretch.
- **Two wrong letters from 4 typed letters.** Allowing them in shorter words gives more right fixes and fewer wrong ones: without the second letter, a short word with two typos gets a wrong one-letter fix. From 3 letters measures half a point better still, but a three-letter word with two letters changed is mostly another word, and short correct unknown words are the ones changed most (5.0% against 4.8%). 4 was taken.
- **Three wrong letters from 8.** Fixed wrong among words with three or more wrong letters falls from 2.0% to 0.6%, below the share for two wrong letters (2.8%), which was the condition. From 6 or 7 letters measures a tenth of a point better; 8 was taken as the careful value.
- **Starts from support 0.3.** Plus 1.8 points of balance for a fix named at 0.4% of correct starts, under the limit of 0.5% set before the measurement. On the phone this part is still conditional, see below.
- **Margin 3** stays: 1.5 and 10 are no better.
- **Not measured:** the number for a letter without a touch point (0.05, `TapModel.NO_TAP`; in the terminal demo, which mixes letters with and without touch points, such a letter is far more suspect than one tapped in its middle), the support the user's own words need with several changed letters (0.001), and how the user's own words fare against pack words when taps count; the test words are typed with an empty personal table.
- **The pack in the measurement holds back a tenth of the text** for testing. The shipped pack counts every word about 11% higher, so the floor of 0.5 acts like 0.45 there.

## Keyboard half: what 0.5.0 does with typos that still begin a word

Plan for the keyboard half: `docs/superpowers/plans/2026-12-01-wp7-taps-keyboard.md`. Checked on the emulator on 2026-12-01 before any change, with a debug build that behaves as version 0.5.0: Turkish layout with English and Swedish, after `Bugün ` so that the sentence is Turkish. The personal table held a few words from earlier checks, none of the ten typos; version 0.5.0 never fixes a typo of this kind itself, and HeliBoard's own correction does not read that table. Ten typos that begin a known word but are not one, each with its wrong letter tapped near the border towards the meant key (where the tap speaks half as well for the meant key as for the hit one). In the terminal the engine's new rule writes the meant word for all ten.

| Typed (meant) | Bar: left · centre · right | After the space |
|---|---|---|
| `feldi` (geldi) | `geldi` · `feldispat` · `geldiği` | `feldi`, left |
| `bie` (bir) | `bie` · **`bir`** · `bienal` | `bir`, HeliBoard's own correction |
| `bem` (ben) | `bem` · **`ben`** · `bembeyaz` | `ben`, HeliBoard's own correction |
| `olsu` (oldu) | `olsunlar` · `olsun` · `olsunlardı` | `olsu`, left |
| `vet` (ver) | `veterinere` · `veteriner` · `veta` | `vet`, left |
| `olam` (olan) | `olam` · **`olan`** · `olamaz` | `olan`, HeliBoard's own correction |
| `büyül` (büyük) | `büyül` · **`büyük`** · `büyüle` | `büyük`, HeliBoard's own correction |
| `versi` (verdi) | `versiyon` · `versin` · `version` | `versi`, left |
| `nak` (bak) | `nakli` · `nakit` · `nakna` | `nak`, left |
| `çol` (çok) | `çol` · **`çöl`** · `çoluk` | `çöl`, HeliBoard's own correction, to another word than the meant one |

HeliBoard's own correction puts 4 of the 10 right, changes 1 into another word, and leaves 5 as typed. **Decision** (the plan's rule: 3 or more left): a continuation from HeliBoard's Turkish dictionaries no longer holds back a fix of this kind. A continuation in another language still does, and HeliBoard's own correction still wins, so `çol` stays HeliBoard's `çöl`.

## Keyboard half: what the keyboard does now

Version 0.6.0 (versionCode 10).

- **The picture of the keys comes from the keyboard on screen.** `KeyboardLetters.pictureOf` takes the letter keys that are showing; capital keys count as their small letters. The middle of a key is its drawn centre: HeliBoard adds no shift to touch points, and on the emulator a tap on a key's centre is reported within 0.01 of a key width of it. Units as in package 6: across, the usual gap between neighbouring keys of a row; down, the usual gap between rows. The scatter is `TapModel.SPREAD` across and the same distance on the glass down.
- **The touch points come from the word being typed.** HeliBoard already stores one per letter. `Suggest.kt` copies them (`TouchPoints.of`) and `KeyboardPicture.reading` turns them into the picture's units for the engine.
- **Letters without a touch point** count `TapModel.NO_TAP` for each key around them, so a common word is still fixed as in package 6. These are:
  - a letter from a long-press popup or a hardware keyboard;
  - every letter of a word reopened by moving the cursor into it. HeliBoard gives those the centres of their keys, which would read as clean taps;
  - a point more than 0.75 of a key gap across, or of a row gap down, from the middle of its own letter's key. Such a point was not made on the keyboard as it is now (it was turned or resized since). A key ends at 0.5, so a tap just across a border still counts.
- **The letters of a tapped form are never replaced.** The word composer remembers how many letters came from the tap (`WordComposer.getKeptLetters`); deleting into the form shortens that. The letters typed after it are read by their taps (`gidiyor` tapped, `ız` typed with the `ı` near `u`: the space writes `gidiyoruz`).
- **A typo that still begins a word.** The bar shows the typed word, the fix, and the best continuation, and the space writes the fix. This is shown only when the space will write it: with auto-correction off, or when anything else holds the fix back, the bar keeps its continuations as before.
  - HeliBoard shows the typed word whenever a correction is pending, which is the way to keep it. So one continuation stays visible, not two.
  - A suggestion from HeliBoard's Turkish dictionaries that continues the typed letters no longer holds such a fix back (the decision above). A continuation in another language still does (`versi` on the way to English `version`), and so does HeliBoard's own correction.
- **One change in the engine.** With English and Swedish added to the keyboard, the engine read `feldi` as Swedish `fel` with the ending `-di`, a word of another language with Turkish suffixes that nobody has written yet, and gave no fix for it, however the `f` was touched. Three-letter words of other languages are everywhere (`fel`, `ols`, `vers`), so hardly any typo of this kind was left to fix. Now, for letters that begin a Turkish word, that reading by spelling alone no longer stops the fix. A whole word of another language (`vet`), a taught stem and a word written twice still do. Letters that begin nothing Turkish keep the old rule (`branchte` is left alone).
- **A log line in debug mode** (`tap offsets:`) gives, per letter, how far it was touched from the middle of its key. It holds no letters. The keyboard itself stores nothing about taps; in debug mode these lines sit in the system log like any other, and HeliBoard's crash report keeps the last lines of that log.

Limits:

- **The same picture for every finger.** Learning the user's own was left out of package 8 (design 7.13).
- **HeliBoard's own correction does not read a tap in the middle of a key as meant.** Where HeliBoard corrects a word itself, it does so wherever the key was hit, as before (`çol` becomes `çöl`).
- **Other languages hold back fixes for typos that begin a word**, at the start of a sentence and until a word that only Turkish has is written (see "The sentence's language" below). With English and Swedish added, `vet` (meant `ver`) is a Swedish word and `versi` (meant `verdi`) is continued by `version`; both stay as typed. `nak` (meant `bak`) is fixed in one run and held back in another, depending on whether HeliBoard suggests Swedish `nakna` at that moment.
- **A typo of this kind that is left and written twice is the user's word**, as with any other word. Written once and left, it can also teach a stem when its start is a word of another language (`feldi` taught `fel`), and the forms of a taught stem are not fixed.
- **A foreign word with a Turkish ending, written for the first time, can now be rewritten** if it also begins a Turkish word, sits one key from a Turkish word, and that letter was tapped near the border. One backspace undoes it, and its second use is trusted.
  - Sized by the independent review on the shipped pack, with 466 hand-picked English and Swedish stems and the Turkish endings (not a dictionary, so the real number of such forms is larger): of 32,802 forms that package 5 keeps as typed, 410 also begin a Turkish word, and 224 of those can now be rewritten by one tap near a border; before, none. Typed correctly by the simulated finger of the engine half, such a form was rewritten in 1.75% of tries on average, at most 6.4% (`keyi` → `leyi`, `hubu` → `hunu`). After one use the form was left alone.
- **A clean hit on a key in the wrong row is only offered**, as the engine half says: `dönüştürebüleceğimiz` (the `ü` is a row above the `i`) shows `dönüştürebileceğimiz` in the bar, where version 0.5.0 wrote it.
- **That holds with the phone upright only.** The scatter is a share of the key gap and as far down as across. On its side the keys are wide and the rows low, so the same scatter reaches the next row. Worked out, not checked on the emulator: with rows 0.6 of a key gap apart (the review's estimate for the layout on its side; upright it is 1.8), a tap in the middle of a key speaks about 0.05 for the key straight above or below, as much as a letter with no touch point. A clean hit in the wrong row is then written for most words, as in 0.5.0. All checks in this file were made upright.

## The sentence's language (owner's idea, 2026-12-01, after the emulator check)

The owner's point: nobody writes a bare foreign word like `vet` in the middle of a Turkish sentence ("ben vet hayri"); the foreign words that do appear there are a few of the user's own, mostly with Turkish endings ("ben hayriye swishledim").

- **What counts as a Turkish sentence.** One of the words before the one being typed, in the same sentence, is a word of the pack's language and of no other enabled language. A word of the pack's language is a pack form, a form of a taught stem, or a word of HeliBoard's Turkish dictionaries, which have the names the pack lacks (`Hayriye`). `geldim`, `bugün` and `hayriye` count; `ben` does not, because it is also a Swedish word. HeliBoard hands over up to three words back, and none from before the start of the sentence. `SuffixChain.wordsBeforeShowPackLanguage`.
- **What it changes**, only for a typo that still begins a Turkish word, and only when its tap speaks for the fix:
  - letters that are a whole word of another language (`vet`) get their fix (`ver`);
  - a suggestion of another language that continues the letters (`version` for `versi`) no longer holds the fix back.
- **What stays.** At the start of a sentence, and after words that other languages share, nothing changes. A word written twice is the user's word in any sentence. Letters that begin nothing Turkish (`swishledim`, `grea`) are not touched by this rule. HeliBoard's own correction still wins.
- **The cost.** A bare foreign word meant as written, used for the first time in a Turkish sentence, is rewritten if it begins a Turkish word, sits one key from a Turkish word, and that letter was tapped near the border. One backspace undoes it; the second use is trusted.
- **Tested** in the engine (`aWordOfAnotherLanguageYieldsToAStartFixInASentenceOfThePacksLanguage`), in `SuffixChainTest` and in `SuggestTest`.

Checked on the emulator (debug build, Turkish with English and Swedish, the personal table deleted before each group, the field emptied before each line; `a/b` as in the tables below, which were made before this rule):

| Typed | After the space |
|---|---|
| `vet/r` as the first word | `Vet`, left: nothing to go by yet |
| `ben vet/r` | `Ben vet`, left: `ben` is also a Swedish word |
| `ben geldim vet/r` | `Ben geldim ver`; the bar showed `vet` · **`ver`** · `veteriner` |
| `ben hayriye vet/r` | `Ben hayriye ver` |
| `bugün geldim vers/di` | `Bugün geldim verdi` |
| `ben geldim n/bak` | `Ben geldim bak` |
| `bugün geldim versi`, every letter in the middle | left |
| `the vet/r` | `The vet`, left: the sentence is English |
| `ben hayriye swishledim` | left as typed |
| `ben geldim vet/r` after `vet` had been left twice | left: a word used twice is the user's word |

## Emulator check (2026-12-01)

Debug build 0.6.0 on the Android 15 emulator, Turkish layout with English and Swedish, the personal table deleted before the run, the messaging app's field. `a/b` is the letter `a` tapped near the border towards `b`, at the spot where the tap speaks half as well for `b` as for `a`; any other letter is tapped in the middle of its key. Text was read from the field, bars from screenshots.

| Typed | Bar: left · centre · right | After the key |
|---|---|---|
| `yapacak` | | the log gives `0.01,0.01` or `0.01,0.00` for every letter |
| `yao/pacakls/ar` | | space: `yapacaklar `; backspace: `yaoacaklsr` |
| `sahnedeysem` | `sahnedeyken` · `sahnedeysen` · `sahnede yem`, nothing marked | space: stays |
| `sahnedeysem/n` | `sahnedeysem` · **`sahnedeysen`** · `sahnedeyken` | space: `sahnedeysen ` |
| `kitaplarımızdam` | `kitaplarınızdan` · `kitaplarımızdan` · `kitaplarınızdaki`, nothing marked | space: stays |
| `kitaplarımızdam/n` | `kitaplarımızdam` · **`kitaplarımızdan`** · `kitaplarınızdan` | space: `kitaplarımızdan ` |
| `Biz gid`, tap `gidiyor`, `ı/uz` | `gidiyorız` · **`gidiyoruz`** · `gidiyoruzdur` | space: `gidiyoruz ` |
| `Bugün bir grea` | `grea` · **`great`** · `gres` | space: HeliBoard's own `great`, as before |
| `yaoacak`, space, backspace, space, three times | | fixed the first and the second time, left the third: kept twice |
| `dönüştürebüleceğimiz` with three other letters near borders | `Dönüştürebileceğimiz` offered | space: stays (the `ü` is in another row than `i`) |

The ten typos that still begin a word, after `Bugün `:

| Typed (meant) | Bar | After the space | In 0.5.0 |
|---|---|---|---|
| `f/geldi` (geldi) | `feldi` · **`geldi`** · `feldispat` | `geldi` | left |
| `bie/r` (bir) | `bie` · **`bir`** · `bienal` | `bir` | `bir` |
| `bem/n` (ben) | `bem` · **`ben`** · `bembeyaz` | `ben` | `ben` |
| `ols/du` (oldu) | `olsu` · **`oldu`** · `olsun` | `oldu` | left |
| `vet/r` (ver) | `veterinere` · `veteriner` · `veta` | left: `vet` is a Swedish word | left |
| `olam/n` (olan) | `olam` · **`olan`** · `olamaz` | `olan` | `olan` |
| `büyül/k` (büyük) | `büyül` · **`büyük`** · `büyüle` | `büyük` | `büyük` |
| `vers/di` (verdi) | `versiyon` · `versin` · `version` | left: English `version` continues it | left |
| `n/bak` (bak) | `nak` · **`bak`** · `nakit` | `bak` (held back in another run, see Limits) | left |
| `çol/k` (çok) | `çol` · **`çöl`** · `çoluk` | `çöl`, HeliBoard's own | `çöl` |
| `feldi`, every letter in the middle | `geldi` · `feldispat` · `geldiği`, nothing marked | stays | |
| `olsu`, every letter in the middle | `olsunlar` · `olsun` · `olsunlardı`, nothing marked | stays | |

Seven of the ten come out as meant, against four in version 0.5.0.

After the independent review, on a rebuilt debug build: `deneb/n` (meant `denen`; `deneb` begins only words too many steps away to be offered, so the bar has no continuation to show) becomes `denen` at the space. Before the fix the space wrote HeliBoard's first suggestion there, or the keyboard stopped.

**Time** for the whole bar update (HeliBoard's lookups included), per key, on the emulator: 9 to 31 ms while typing `dönüştürebüleceğimiz` with three letters near borders, in two runs; package 6 measured 12 to 26 ms. The first key after the field was emptied took 122 and 132 ms. A temporary log around Eklemeli's part, on a freshly installed build that was slow all over, put that part at 51 of 490 ms for the first key and at 1 to 10 ms for most later keys, with one key at 72 of 145 ms that the two warm runs did not show. Whether version 0.5.0 has the same slow first key was not measured. The phone is still to be checked.

**Release build.** Signed 0.6.0 installed over a locally signed 0.4.0 that was on the emulator (not over the published 0.5.0): `yao/pacakls/ar` becomes `yapacaklar` and comes back with backspace, `sahnedeysem` stays and `sahnedeysem/n` becomes `sahnedeysen`, `f/geldi` becomes `geldi`.
