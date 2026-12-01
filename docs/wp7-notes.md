# Work package 7 notes

Date: 2026-12-01. Design: section 7.11 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan for the engine half: `docs/superpowers/plans/2026-12-01-wp7-taps-engine.md`.

Package 7 is built in two halves. The engine half is done and can be tried in a terminal; the keyboard on the phone does not change until the keyboard half.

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
- **The picture is plain numbers per key** (middle, scatter across, scatter down), the same for every key today. Package 8 can put learned numbers in their place.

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

Plan for the keyboard half: `docs/superpowers/plans/2026-12-01-wp7-taps-keyboard.md`. Checked on the emulator on 2026-12-01 before any change, with a debug build that behaves as version 0.5.0: Turkish layout with English and Swedish, an empty personal table, after `Bugün ` so that the sentence is Turkish. Ten typos that begin a known word but are not one, each with its wrong letter tapped near the border towards the meant key (where the tap speaks half as well for the meant key as for the hit one). In the terminal the engine's new rule writes the meant word for all ten.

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

## Hand-offs for the keyboard half

- **Touch points.** `Suggest.kt` has the word composer; its input pointers hold x and y per letter in the pixels of the keys. They have to be turned into the units of the picture (key widths across, rows down), as `KeyboardLetters` measures the keys today, and handed over with `TapModel.reading(taps, keptLetters = …)`. The picture is built from the keys on screen with `TapModel.fromKeyCentres`; its scatter down is the scatter across times key gap over row gap, so that it is round on the glass.
- **The middle of a key.** The picture uses the drawn centre. HeliBoard's own touch correction assumes fingers land a little off it. On the emulator, log where taps land against the centres before trusting the drawn centre.
- **Tapped forms.** The word composer has to remember how many letters came from a tapped form (`keptLetters`); those letters are never replaced. A reopened word is not fixed at the space, as before.
- **Letters without a touch point** (popup letters, a hardware keyboard, the capital first letter of a tapped form): pass null for them.
- **A touch point that is not on its letter's key.** The picture then gives every nearer key full support, which is the behaviour of package 6 for that letter. If the phone produces such points, treat them as "no touch point" instead. `TapModel.reading` keeps the list of taps it is given; hand it a copy.
- **`SuffixBar.answer` only takes the fix of a corrected answer today.** An answer with `startIsKnown` carries a fix too, with the bar's continuations untouched; the bar needs a rule for it (the fix in the centre, continuations in the other two slots).
- **Typos that still begin a word, on the phone.** The space refuses the engine's fix whenever a HeliBoard suggestion continues the typed letters, and HeliBoard's own correction may already fix the common cases. First check on the emulator what version 0.5.0 does with `feldi` and `bie`; only if a share worth having is left, let a continuation from HeliBoard's Turkish dictionaries no longer block a fix of this kind (design 7.11).
- **The emulator taps the middle of a key** unless told otherwise. With the floor at 0.5 a common word is fixed even so; the check "the same wrong letter near the border and in the middle gives different results" needs a rare word (`tanıştırırdık`) or a pair like `yaoan`.
- **Time on the phone**, on long words with several taps near borders.
- Everything package 6 settled stays: when the engine looks for a fix at all, undo with one backspace, the two-use rule, removal from the bar.
