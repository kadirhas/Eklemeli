# Work package 9 notes: Turkish letters from plain typing

Date: 2026-12-08. Design: section 7.14 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plans: `docs/superpowers/plans/2026-12-07-wp9-plain-letters-engine.md` and `docs/superpowers/plans/2026-12-08-wp9-plain-letters-keyboard.md`.

Package 9 was built in two halves. The first is the engine, tried and measured in a terminal; these notes start with it, as they were written at the stop between the halves, when nothing in the app had changed. The owner's answers follow ("Decided by the owner"), then what they changed in the engine ("After the owner's decisions"), then the second half: the keyboard, version 0.9.0, typed on the emulator against 0.8.0 ("The keyboard half", which has its own summary).

## In short

- **Typed without a wrong key, the space writes 96.7% of the words that need a Turkish letter right**, writes another word for 0.2% and leaves 3.1%. Of the words that need no letter it changes 0.16%. Two thirds of what is left is the question word `mı` and its forms, which only the word before can decide.
- **The suffix bar works from plain letters** (`ogr` → `öğren · öğret · öğrenci`) and saves 37.3% of the typing actions on a US layout, against 39.5% on the Turkish layout.
- **All six words that 0.8.0 left as typed are written right in the terminal, and two of the three it split in two.** The third, `ogrenemediklerimizden`, is a form the pack does not have; such words stay with HeliBoard, as the design says.
- **With a wrong key in the word, the US layout fixes nearly as many words as the Turkish one** (85.0% against 88.5% at the middle finger), **but writes another word for about 4% of them**, against 0.3%. The cause is known and not built: point 5 for the owner.
- **A Turkish word whose plain spelling is in the keyboard's English list is left at the start of a sentence, as designed**; that costs 4.2 points there, nearly all of it in a handful of very common words (`hiç`, `önce`, `böyle`, `eğer`, `tüm`): point 2 for the owner.
- **A keyboard with the Turkish keys gets the answers it got before.** The replay of the owner's recording and the simulated typing on the Turkish layout print the same reports as before the package.
- **Time per answer stays in today's range** on the PC, typed without a wrong key: 0.012 ms in the middle against 0.008 ms, and 2.7 ms at the slowest while a long word is typed against 2.3 ms. With a wrong key the search takes about twice as long as on the Turkish layout (0.11 against 0.06 ms on average).

## What the engine does now

- **The pack names the pairs.** For Turkish: `c ç`, `g ğ`, `i ı`, `o ö`, `s ş`, `u ü`, one way only. They are written by the model builder and stored in the pack (format 4). A pack of the older format still opens and restores nothing; the pack in the app is such a pack until the keyboard half rebuilds it.
- **The keyboard on screen decides.** Of the pack's pairs, the engine is handed those whose letter has no key (`KeyGrid.of(..., plainLetters)`, `PlainLetters.lacking`). A long press is not a key. With every letter on screen nothing is handed over, and every answer is the one of 0.8.0.
- **Readings.** For every typed word: the letters as they are, and every version with some of them restored, as far as something known begins that way. A restored letter is a change of its own kind (`Change.RESTORED`): it needs no evidence from the tap, does not count as a wrong letter, and any number of letters of a word may be restored. The letters of a tapped form and a letter typed by long press stay as they are.
- **The bar** shows the continuations of all readings together: the owner's own forms first, then by how often a form is written. A reading that is a complete word leads its own continuations.
- **The space** writes the reading that is written most often, if it is written at least three times as often as the next one (`FixRule.restoreMargin`); the typed letters count as a reading when they are a word of the pack. Otherwise it writes nothing, and the best other reading is offered.
- **Held back by:** a word of another language outside a sentence of the pack's language (then it is only offered), and a word whose restore was taken back (`PersonalEngine.leaveAlone`).
- **Not held back by:** a reading of the letters as a foreign word with a suffix chain by spelling alone (`bugun` as `bug` with `-un`), the keyboard's own list having the plain spelling (`simdi`), or the table of learned words having it from plain typing under 0.8.0. `keepsAsTyped` no longer tells the keyboard to keep such a word.
- **A wrong key beside plain letters** goes through the search for typos with restores allowed next to its other changes; restored letters do not use up the wrong letters a word may have (`ogrwndim` → `öğrendim`). A tap meant for the plain key of a missing letter that landed on the key beside it is read as that letter too (`yaptum` → `yaptım`); the measurement found that gap, see "With a finger".
- **All of it sits behind one rule.** `FixRule.PLAIN` is the keyboard's rule with `restoreMargin = 3`; under every other rule the margin is infinite and nothing restores. The app hands over no pairs yet.

Try it: `suffix-engine/demo.sh --us <words>` types on a US layout; without `--us` it is the Turkish layout as before. The demo knows no English and takes every word as part of a Turkish sentence. It prints the three first forms of the bar and what the space does; that the bar shows the word the space will write is for the keyboard half.

```
ogr              →  [ öğren ]  [ öğret ]  [ öğrenci ]
ogrendim         →  [ öğrendim ]  [ öğrendimse ]; the space writes öğrendim
yapacaklarindan  →  [ yapacaklarından ]; the space writes yapacaklarından
gorustugumuzde   →  [ görüştüğümüzde ]  [ görüştüğümüzden ]; the space writes görüştüğümüzde
simdi            →  [ şimdi ]  [ şimdiye ]  [ şimdilik ]; the space writes şimdi
bugun            →  [ bugün ]  [ bugünkü ]  [ bugünler ]; the space writes bugün
cok              →  [ çok ]  [ çoktan ]  [ çök ]; the space writes çok
isi              →  [ işi ]  [ isim ]  [ işin ]; the space writes işi
oldu             →  [ olduk ]  [ olduğun ]  [ olduğunu ]; the space leaves it; offered: öldü
kis              →  [ kişi ]  [ kişisel ]  [ kişiler ]; the space writes kış
sure             →  [ süre ]  [ sürekli ]  [ süreç ]; the space writes süre
ogrwndim         →  [ öğrendim ]  [ öğrendimse ]  [ öğrendin ]   corrected; the space writes öğrendim
yaptum           →  [ yaptım ]  [ yaptımsa ]  [ yaptık ]   corrected; the space writes yaptım
```

On the Turkish layout: `ogr → (no suggestions)`, as before.

## Measurement

Run with `suffix-engine/plain.sh` (about 3 minutes; the report is written to `suffix-engine/data/plain-report.txt`, which is not committed) and, for the finger, `cli taps <pack> <test words> <full list> --us` (about 10 minutes).

**Unit and scope.** Occurrences of the held-back test words, each word counted as often as it occurs: 20,813,020. Every word is typed on a US layout in the plain letters of its keys. 8,300,855 occurrences (39.9%) need at least one letter restored; 12,479,033 need none; 33,132 have a letter the layout cannot type at all (`â î û`) and are left out. The engine alone answers, asked as the keyboard asks it with Turkish first and English added, with an empty table of learned words. What HeliBoard's own corrector does on the phone is not in any number here: where the engine "leaves" letters that are no word, HeliBoard still decides on the phone.

### 1. The space, typed without a wrong key

Shares of the occurrences that need a letter restored; the last column is a share of those that need none.

| margin | right | another word | left: the typed letters are a word | left: they are no word | need none: changed |
|---|---|---|---|---|---|
| **3** | **96.7%** | **0.2%** | **2.8%** | **0.3%** | **0.16%** |
| 5 | 96.3% | 0.1% | 2.9% | 0.7% | 0.14% |
| 10 | 95.4% | 0.1% | 3.7% | 0.8% | 0.06% |
| 3, sentence not known | 92.5% | 0.2% | 3.4% | 4.0% | 0.15% |

"Sentence not known": the words before do not show a Turkish sentence, as at the start of one. Every row but the last is inside a Turkish sentence.

What is behind the numbers at margin 3 (the words were listed with a throwaway script from the same public text; the counts are occurrences in the held-back text):

- **Left, the typed letters are a word (2.8%).** Two of the 2.8 points are the question word: `mı` (126,183), `mü`, `mısın`, `mısınız`, `mıydı` and their like. `mi` and `mu` are words too and are written more often, and which of them is meant follows from the vowels of the word before. The design decides by how often a word is written and not by the words around it, so these stay as typed. The rest are pairs such as `ise`/`işe` (13,042), `oldu`/`öldü` (6,440), `sakin`/`sakın` (5,192).
- **Another word (0.2%).** `soyle` is written `söyle` where `şöyle` was meant (3,894); `oldugunu` becomes `olduğunu` where `öldüğünü` was meant (1,183).
- **Left, no word (0.3%).** `olmus`: `olmuş` is written 2.9 times as often as `ölmüş`, just under the margin (7,285 and 2,518). Then `dis`, `dus`, `basin`.
- **Need none, changed (0.16%).** A third of it is one word: `su` is written `şu` (6,666), because `şu` is written 6.5 times as often. Then `adi`, `bas`, `tur`. The figure is too high: the held-back text has plain spellings of its own, and putting them right is counted here as a change (`simdi` 505, `yardim` 223, `ayni` 215, `sekilde` 117).
- **By the number of restored letters** the share written right rises: 96.4% for one letter, 97.0% for two, 98.0% for three, 98.8% for four or more. Words of 11 letters or more: 99.9% right, and of those that need no letter 0.02% are changed. The long forms, which this keyboard is for, are the safest.
- **Margin 10 against 3:** 1.3 points fewer words are written right (`su` typed for `şu` alone is 42,868 occurrences, `soyle` for `söyle` 13,473), in exchange for 0.1 points fewer written as another word and 0.10 points fewer changed among the words that need none. Counted per 1,000 typed words that is about 5 fewer right for about 1 fewer wrong.
- **Sentence not known:** 4.2 points fewer are written right, because a word that is an entry of the keyboard's English list stays outside a Turkish sentence. The entries are `hic` (50,343), `once` (42,058), `boyle` (36,301), `eger` (32,043), `tum` (22,644), `gun` (22,267), `is` (18,319), `gore` (14,682). 91.6% of those occurrences are words the pack counts 10,000 times or more, 98.5% words it counts 1,000 times or more.

If the reading that is written most often were written whatever the margin, the occurrences left as no word (0.3%) would come out right for 0.2% and as another word for 0.1%.

### 2. The bar

The typist of the first measurement (`docs/wp1-results.md`): taps a form whenever that is cheaper than typing on; three slots. Typing actions saved against typing every letter and the space:

| layout | saved | for words of 11 letters or more |
|---|---|---|
| US, typed plain | 37.3% | 45.2% |
| Turkish Q | 39.5% | 48.0% |

The Turkish row is the number of the first measurement. On the US layout the three slots are shared by the readings (`ol` shows forms of `ol…` and `öl…`), and a reading that is a complete word takes a slot of its own, which on the Turkish layout the typed word does not need. How much each of the two costs was not measured apart.

### 3. Words the pack lacks, typed plain

The words of the full list seen fewer than three times, typed plain: 1,289,588 occurrences. The pack lacks the word, so the count takes every change as a wrong one.

| | changed | occurrences |
|---|---|---|
| all | 7.0% | 1,289,588 |
| their own letters are plain | 9.3% | 610,415 |
| they have a letter the layout lacks | 5.0% | 679,173 |

On the Turkish layout the same count is 1.1% (`docs/wp7-notes.md`). But the figure says little here: this part of the list is mostly plain or half-plain spellings and typos of the text itself. Of 80 changed words picked at random (40 of each row), 76 were, by the builder's reading, put right by the change (`konusulacak` → `konuşulacak`, `yansidigi` → `yansıdığı`, `kustahligi` → `küstahlığı`, `buraua` → `buraya`), 2 were changed wrongly (`tokmuş`, typed `tokmus`, became `yokmuş`) and 2 could be either. So this count gives no reason for a least count for a restored word.

### 4. Words of the other language that a restore changes

Of the 128,309 words of at least three letters in the keyboard's English list that the US layout types as they are, 372 are written as a Turkish word inside a Turkish sentence (margin 3). Outside one, every one of them stays. By how often the written word is counted: 89 at 1,000 or more, 119 from 100, 105 from 10, 59 under 10. The first twenty:

`hic` → `hiç`, `once` → `önce`, `boyle` → `böyle`, `eger` → `eğer`, `tum` → `tüm`, `gun` → `gün`, `gore` → `göre`, `sag` → `sağ`, `gec` → `geç`, `bes` → `beş`, `adi` → `adı`, `dort` → `dört`, `sure` → `süre`, `sans` → `şans`, `ask` → `aşk`, `aldin` → `aldın`, `kopek` → `köpek`, `adina` → `adına`, `ragmen` → `rağmen`, `super` → `süper`.

Most of the common ones are hardly English (`hic`, `eger`, `tum`, `gec`, `bes`); the list has them all the same. English words someone might mean are among them too: `once`, `gun`, `sure`, `ask`, `super`, further down `one`, `care`, `virus`, `bag`. The first 60 are in `plain-report.txt`.

### 5. The keyboard's own word list of the language

- 12.4% of the occurrences that need a letter restored are spelled plain like an entry of HeliBoard's Turkish list (`simdi`, `isi`, `aci`). The keyboard takes those plain letters for a word as typed, which is why 0.8.0 leaves them.
- 20,532 entries of that list are plain as spelled and not counted by the pack. A restore changes 374 of them inside a Turkish sentence: 105 into a word counted 1,000 times or more, 120 from 100, 104 from 10, 45 under 10. The first twenty:

  `hic` → `hiç`, `boyle` → `böyle`, `artik` → `artık`, `hicbir` → `hiçbir`, `tesekkur` → `teşekkür`, `gore` → `göre`, `lazim` → `lazım`, `yalniz` → `yalnız`, `cabuk` → `çabuk`, `yaninda` → `yanında`, `bos` → `boş`, `AC` → `aç`, `boylece` → `böylece`, `yuksek` → `yüksek`, `yasli` → `yaşlı`, `olum` → `ölüm`, `aci` → `acı`, `olu` → `ölü`, `sans` → `şans`, `kizin` → `kızın`.

  Nearly all of the 374 are plain spellings that the list should not have. Names are among them, by the builder's reading of the list: about 20 entries with a capital that are names or places (`Atina`, `Kore`, `Fas`, `Olsen`, `Duke`, `Sagan`), about 15 names stored in small letters (`hamdi`, `hayri`, `niyazi`, `sabri`, `selami`, `soner`, `yasin`), and about 30 abbreviations in capitals (`SSK`, `UCLA`, `YSK`), which HeliBoard's own rule for words in capitals keeps. Point 4 for the owner.

- **The six words 0.8.0 left as typed,** by name:

  | word | in HeliBoard's Turkish list | the pack counts the plain spelling | the engine told 0.8.0 to keep it as typed | now | the space writes |
  |---|---|---|---|---|---|
  | `simdi` | yes | 4,616 times | no | no | `şimdi` |
  | `bugun` | no | never | yes | no | `bugün` |
  | `ogrendim` | no | never | yes | no | `öğrendim` |
  | `yaptim` | no | never | yes | no | `yaptım` |
  | `soyledi` | no | never | yes | no | `söyledi` |
  | `soyleyeceklerini` | no | never | yes | no | `söyleyeceklerini` |

  `simdi` stayed because HeliBoard's list has it and the engine had nothing to say against a word. The other five stayed because of this keyboard: each reads, by spelling alone, as a word of English with a Turkish suffix chain (the English list has `bug`, `yap`, `soy` and `ogre`), and for such a word `keepsAsTyped` told the keyboard to drop HeliBoard's correction. Which English word each was read from was not traced one by one. Under a rule that restores, that reading yields to a restored word of the pack.

### 6. With a finger

The simulated finger of package 7 types every word on the US layout, a missing letter on the key of its plain letter. In scope: words of at least 3 letters that the pack has as a complete word, 18,569,692 occurrences typed. As in package 7 the finger's scatter is assumed, not measured.

Words typed with no wrong key: 99.2% come out right, 0.1% as another word, 0.6% are left (all three fingers; these include the words that need no letter).

Words typed with at least one wrong key, next to the Turkish layout's numbers of package 7:

| finger | US, plain: comes out right | another word | left | Turkish Q: fixed right | fixed wrong | left |
|---|---|---|---|---|---|---|
| narrow, 0.20 | 87.2% | 3.6% | 9.2% | 90.6% | 0.1% | 9.3% |
| middle, 0.25 | 85.0% | 4.1% | 10.9% | 88.5% | 0.3% | 11.2% |
| wide, 0.30 | 79.9% | 4.3% | 15.8% | 84.1% | 0.7% | 15.2% |

By the number of wrong keys at the middle finger: one, 85.2% right, 4.2% another word, 10.6% left (3,643,153 occurrences); two, 86.8%, 3.2%, 10.0% (460,744); three or more, 49.5%, 1.0%, 49.5% (45,287). The US columns are worked out from the three rows of each finger in `suffix-engine/data/taps-us-report.txt`.

- **The first run of this table found a gap, which is fixed.** With one wrong key only 74.2% came out right at the middle finger, and 20.4% were left. A tap meant for the `i` key that stands for `ı` and landed on `u` (`yaptum`) found no fix: the search tried the neighbouring key's letter only as it is, never the letter it is restored to. That is fixed with a test (commit `1b591258`); the table above is the run after the fix.
- **What is left is the column "another word": about 4% against 0.1 to 0.7%.** On the Turkish layout a typo that happens to be a word is left standing. On the US layout the mistyped letters are far more often a word once letters are restored, and the engine then writes that word, because a restore needs no evidence: `vir`, typed for `bir` with the finger on `v`, is written `vır`. Of the 4.2 points at one wrong key, 3.9 are such restores, and 2.8 are restores to a word the pack counts under 1,000 times (`hayit` → `hayıt` for `hayır`, `artil` → `artıl` for `artık`), where the word that was meant is far more common. The search for typos is not asked at all when a reading with restored letters begins or is a word, so `gub` (for `gün`; `güb` begins `gübre`) gets no fix either. And `defil` (for `değil`) gets none because it begins `defile`: the fix for a typo that still begins a word changes one letter to its neighbour as it is and restores nothing. The plan had these down as not built; point 5 for the owner.
- **The risk** as package 7 counts it (correct words the pack lacks, every tap on its key): the space changes 7.1 to 7.5%. This is the count of section 3 again, and what is said there holds here.

### 7. Time per answer

On the PC, the 2,000 longest held-back words that need a letter restored, each asked once after a warm-up, and every start of those words, as the bar asks while they are typed (37,992 answers):

| | the full word: middle | slowest | every start: middle | slowest |
|---|---|---|---|---|
| typed plain on the US layout | 0.012 ms | 0.22 ms | 0.010 ms | 2.7 ms |
| typed with their own letters on the Turkish layout | 0.008 ms | 0.17 ms | 0.006 ms | 2.3 ms |

Three runs gave 0.011 to 0.020 ms for the middle of the first row and 0.07 to 0.22 ms for its slowest answer; the machine was busy during the one with 0.020. The plan's limits were twice today's middle and 20 ms for the slowest answer, so the search was left as it is. A unit test holds a word of 40 restorable letters under 20 ms.

These figures are for typing without a wrong key. The review timed the rest: the search for a typo, on words with a wrong key, takes 0.110 ms on average on the US layout against 0.060 ms on the Turkish one (slowest 6.5 against 5.9 ms); every start of the 30,000 most frequent words has its middle at 0.0098 against 0.0048 ms, which is at the plan's limit of twice today's; strings of nothing but restorable letters, up to five long, take 3.7 ms at the slowest. Nothing grows out of bounds. The phone is slower; the keyboard half measures the time per key there.

### The two reports that must not change

Both were made before the first change with a frozen copy of the tool and the pack, kept outside the project, and again at the last commit of this half (`11af7f31`).

- `replay.sh` on the owner's recording: the same report line by line, apart from the times and the width of their column.
- `taps.sh` (the simulated typing on the Turkish layout, 186 lines): the same but for three lines, each a mean time with the slowest answer.

The pack of the measurement was rebuilt in the new format between the two runs of `taps.sh`; the replay uses the pack the app ships, which is unchanged.

The app's own tests pass as on `main`: `SuffixChainTest`, `SuffixBarTest`, `KeyboardLettersTest`, `CapitalLetterTest`, `StudyIsOffTest`, `UpdateKeepsSettingsTest`, the recording tests and `SuggestTest`; in `InputLogicTest` 146 of 147, the one failure, `insertLetterIntoWordHangulFails`, being HeliBoard's own that also fails without these changes.

## Not built

- **Anything in the app.** The keyboard does not hand the pairs over, `Suggest.kt` and `SpaceRule` do not know a restore, taking a restore back does not mark the word, the bar does not show the word the space will write, the recording does not write the new kind, and the app's pack has no pairs.
- **A typo beside plain letters that still begins a word, or is one, once letters are restored** (section 6).
- **A least count for a restored word.** Section 3 gives no reason for one; section 6 does, for letters that were mistyped.
- **A second index in the pack by plain spelling.** The times do not ask for it.

Seen on the way, for the keyboard half:

- The app tells the engine whether to guess stems by HeliBoard's guess of the sentence's language, and that guess can turn to English after plain words that look English (`son`, `can`). The readings do not depend on it.
- A capital `I` typed on a US layout is a small `ı` in Turkish. With Turkish as the language the `i` key writes `İ`, so this matters only if English is the first language.
- A word with `â`, `î` or `û` cannot be typed plain on either layout and is not restored (a non-goal of the design).
- If the bar shows the word the space will write in its own place, the engine's list need not lead with it, which would give a slot back (section 2).
- A word with an apostrophe inside gets no restore (`Ankara'yi`): the engine has never read such text, on any layout. HeliBoard decides it as today. On a plain keyboard this is every name with a suffix.
- An answer can say "restored" and name no word to write, when a reading only begins a word (`gub`). The app must ask for the word and not go by that mark alone.
- A restore to one of the owner's own words that the pack lacks is weighed against the pack's count of the typed letters only, as for a word of the pack. The design lifts the table's protection only against a restore to a word of the pack. The keyboard half's test with a table as 0.8.0 leaves it should have such a case.
- The keyboard half chooses the rule. A keyboard with every letter must be asked under `FixRule.KEYBOARD`; since the review, a word left alone is safe under `FixRule.PLAIN` too (see below).

## For the owner to decide

1. **The margin.** The three rows of section 1 side by side: 3 writes 1.3 points more words right than 10 and changes 0.1 points more words wrongly on each side. The builder's recommendation: 3, the margin the other fixes use; one backspace takes a wrong restore back, and the word is then left alone.
2. **A word of another language at the start of a sentence.** As planned it stays, and `Hic`, `Once`, `Boyle`, `Eger`, `Tum` at the start of a sentence are left plain unless HeliBoard corrects them: 4.2 points fewer right there. The other way: restore it there too when the Turkish word is common. From 10,000 counts in this pack that is 30 words of the list of section 4, and two-letter words such as `is`, and brings back 91.6% of the loss; from 1,000 it is 89 words of the list and 98.5%. Its price is an English sentence that starts with `Once`, `Sure`, `Super`, `Ask` or `Gun`. The builder's recommendation: restore from 10,000 counts, because this is for people who write Turkish first, and the take-back keeps an English word for good.
3. **Typed letters that are no word and have no clear reading** (`olmus`): left to HeliBoard as planned, or written as the reading written most often. The second would be right for 0.2% and wrong for 0.1% of the words that need a letter. The builder's recommendation: leave them to HeliBoard; one wrong for two right is a worse trade than any other fix makes.
4. **Names in HeliBoard's Turkish list** (section 5). About 35 names of that list would be restored into a Turkish word: `Kore` → `Köre`, `Atina` → `Atına`, `Soner` → `Söner`, `Yasin` → `Yaşın`. The builder's recommendation: no rule of their own for now. Each costs one backspace once, and a rule that trusts the list would bring back the entries that kept `simdi` from being restored. If names turn out to be changed often in daily use, a rule for a word typed with a capital in the middle of a sentence is the next step.
5. **A typo beside plain letters** (section 6; not one of the plan's four points, the finger brought it up). With a wrong key in the word, about 4% come out as another word, against 0.3% on the Turkish layout, and 0.8.0 probably gets some of these right through HeliBoard (`vir` → `bir`). The builder's recommendation: one more task in the engine before any work in the app, at the start of the keyboard half's plan: for typed letters that are no word, a restored word has to stand against the fixes for a wrong key, each weighed as today by how often the word is written and what the tap says, and a typo that begins a word once letters are restored gets the fix it gets on the Turkish layout. Judged by the table of section 6.

## What the review found

One reviewer with a fresh context read the whole branch after the notes were written. It found nothing critical and no path on which a keyboard with the Turkish keys, or the app as it is, gets another answer. Besides reading the code it compared the tool from before the package with the new one on 16,960 inputs of the terminal demo on the Turkish layout and on 80,000 made-up cases with a table of learned words, under four rules and both pack formats: every answer was the same. On the US layout 59,871 made-up cases threw nothing, restored no letter of a tapped form, and wrote no word that was only to be offered or had been left alone.

Three findings were acted on:

- **A word left alone, asked under the rule that restores on a keyboard that lacks nothing.** `keepsAsTyped` kept every such word, where 0.8.0 does not. Nothing reaches this today, but the keyboard half will mark words as left alone and choose the rule. Now such a word is kept only if it has a letter the keyboard could restore; test `aWordLeftAloneThatHasNothingToRestoreIsKeptAsToday` failed first.
- **The replay had not been recorded as run on the last code.** It had been run with the fix of section 6 built in, before that fix was committed, and nothing recorded it. Both reports were made again at the last commit, after the review's fix; the result is the one above.
- **A test that compared nothing with nothing.** `aDigitOrAQuoteBesideRestorableLetters` asks without taps, so no digit can be read as a letter there. A digit touched for a letter beside restored letters (`sarhos5u` → `sarhoştu`) worked and had no test; it has one now (`aDigitTouchedForALetterIsFixedBesideRestoredLetters`), checked by switching the restore off and seeing it fail.

And the time figures now say what they cover (section 7).

Left as they are, small: an answer for a word left alone is worked out twice; the comment on `Answer.restored` reads as if a word to write always exists; section 5 may count two entries that differ only in capitals twice; section 3 does not leave out a word the pack holds after all, where the finger's count does.

## Decided by the owner on 2026-12-08

The owner took all five recommendations.

1. **The margin is 3.**
2. **A word of another language outside a Turkish sentence is restored when the Turkish word is common:** counted 10,000 times or more in the pack. A rarer one stays, as before. An English sentence that starts with `Once`, `Sure`, `Super`, `Ask` or `Gun` pays for it; one backspace takes the restore back, and the word is then left alone. The builder's call on top: this holds on a keyboard whose own language is the pack's (Turkish with the US layout). On a keyboard of another language with Turkish added, such a word stays outside a Turkish sentence, as first planned: the reason for the decision is people who write Turkish first, and whoever sets English first writes English sentences.
3. **Typed letters that are no word and have no clear reading are left to HeliBoard.**
4. **No rule of their own for names of HeliBoard's Turkish list.**
5. **A typo beside plain letters gets one more task in the engine, before any work in the app.** For typed letters that are no word, a restored word has to stand against the fix for a wrong key, each weighed by how often the word is written and what the tap says; and a typo that begins a word once letters are restored gets the fix it gets on the Turkish layout. Judged by the table of section 6.

How 2 and 5 are built is in section 7.14 of the design ("The owner's decisions after the engine half") and in the plan of the keyboard half, `docs/superpowers/plans/2026-12-08-wp9-plain-letters-keyboard.md`.

## After the owner's decisions

Decisions 2 and 5 changed the engine once more before the keyboard was touched. Measured as in the sections above, with the same pack, word lists and finger; "before" is the end of the engine half.

### A common word that is also a word of English (decision 2)

`plain.sh`, the row "margin 3, sentence not known" (every word typed as at the start of a sentence, where nothing says the sentence is Turkish): 96.4% of the occurrences that need a letter come out right, against 92.5% before; words that need none and are changed, 0.16% against 0.15%. The rows where the sentence is known are unchanged (96.7, 96.3 and 95.4% right at margins 3, 5 and 10).

Of the 372 words of HeliBoard's English list that a restore would change, 30 are now restored outside a Turkish sentence too, because the pack counts the Turkish word 10,000 times or more: `hiç`, `önce`, `böyle`, `eğer`, `tüm`, `gün`, `göre`, `sağ`, `geç`, `beş`, `adı`, `dört`, `süre`, `şans`, `aşk` and fifteen more; the report lists them. The other 342 stay as typed there, as before. This holds on a keyboard whose own language is Turkish; with English first all 372 stay.

### A wrong key beside plain letters (decision 5)

What the engine does now: for typed letters that are no word of the pack, the words one wrong key away are looked for also where the letters have a reading with letters restored, and the key beside a plain key is also read as the letter that key stands for. A restored word is written if the pack counts it three times as often as the best wrong-key word scores; a wrong-key word needs what a fix for letters that begin a word needs on the Turkish layout (the tap has to speak for it). Otherwise nothing is written and both are on the bar.

`demo.sh --us`, where `v/b` is a `v` touched near the border to `b` and `v!` one touched in its middle:

| typed | before | now |
|---|---|---|
| `v/bir` | the space writes `vır` | the space writes `bir` |
| `v!ir` | `vır` | `vır` |
| `gub/n` | nothing | `gün` |
| `def/gil` | nothing | `değil` |
| `hayit/r` | `hayıt` | `hayır` |
| `artil/k` | `artıl` | `artık` |

The finger on the US layout (`taps.sh --us`; 18,569,692 occurrences typed; right, another word, left as typed):

| wrong keys | finger | before | now |
|---|---|---|---|
| one | narrow, 0.20 | 87.0% / 3.6% / 9.3% | 89.8% / 1.4% / 8.9% |
| one | middle, 0.25 | 85.2% / 4.2% / 10.6% | 87.7% / 2.1% / 10.1% |
| one | wide, 0.30 | 81.8% / 4.5% / 13.6% | 84.2% / 2.5% / 13.3% |
| two | middle | 86.8% / 3.2% / 10.0% | 86.8% / 3.7% / 9.5% |
| three or more | middle | 49.5% / 1.0% / 49.5% | 49.5% / 1.0% / 49.5% |
| none | middle | 99.2% / 0.1% / 0.6% | 99.1% / 0.2% / 0.8% |
| any | middle | 96.0% / 1.0% / 2.9% | 96.4% / 0.6% / 2.9% |

- **With at least one wrong key, at the middle finger: 87.2% come out right against 85.0%, and 2.3% as another word against 4.1%** (worked out from the rows by their occurrences). That is what the owner asked to be judged by: another word clearly less often, right not less often.
- **Typed without a wrong key, 0.1 point fewer come out right (99.1% against 99.2%), which is the price.** A tap that lands near a border now lets the word of the neighbouring key stand against a rare restored word: the restore is then not written (0.2 points more are left as typed), and now and then the neighbour's word is written instead (0.1 point). The narrow finger shows the same (99.2% / 0.2% / 0.7%). The plan's limit was 99.0%.
- **Two wrong keys: nothing gained.** The search changes one key only, as on the Turkish layout. Fixing one of two wrong keys writes another word a little more often (3.7% against 3.2%) and leaves fewer as typed.
- **The risk** (correct words the pack lacks, every tap on its key) is unchanged: 7.1, 7.4 and 7.5%.

### Time per answer

4,000 words of the test list typed by the middle finger on the US layout without a wrong key and 4,000 with one, every start of each word asked as the bar asks while it is typed, after a warm-up; two runs of the build before and of this one, on a quiet machine:

| | before: mean | 99 of 100 under | slowest | now: mean | 99 of 100 under | slowest |
|---|---|---|---|---|---|---|
| no wrong key (22,323 answers) | 0.036 to 0.040 ms | 0.26 to 0.30 ms | 3.7 to 3.9 ms | 0.033 to 0.037 ms | 0.23 to 0.26 ms | 3.7 ms |
| a wrong key (27,925 answers) | 0.109 to 0.123 ms | 0.63 to 0.73 ms | 10.9 to 11.0 ms | 0.107 to 0.129 ms | 0.62 to 0.78 ms | 4.6 to 10.4 ms |

The two builds cannot be told apart: the runs of one build differ more than the builds do. The wrong-key search was already asked for these words before; it now also runs where the letters have a reading, which is a small share of what is typed.

### The two reports that must not change, again

- `replay.sh` on the owner's recording, with the bench as it is after the keyboard half's changes to it: the same report line by line, apart from the times and the width of their column.
- `taps.sh` on the Turkish layout (186 lines): the same but for the three lines with a mean time. Their times were higher in this run because the machine was busy; the table above is the time measurement.

## The keyboard half

Plan: `docs/superpowers/plans/2026-12-08-wp9-plain-letters-keyboard.md`. Version 0.9.0, version code 14.

### In short

- **On a US layout the keyboard now writes Turkish from plain letters.** Typed on the emulator, Turkish first: 334 of 343 words of a made-up list come out right, against 262 with 0.8.0. All 150 single words that need a letter are right (0.8.0: 112), and all 30 of them with 11 letters or more (0.8.0: 15).
- **What 0.8.0 learned from plain typing does not stand in the way:** installed over a table that 0.8.0 filled from the same list, 0.9.0 writes the same 334.
- **One word got worse:** the name `Gülşen`, whose plain letters are also the far more common word `gülsen`. No rule for names was the owner's decision 4.
- **A Turkish layout is untouched.** Both builds write the same on HeliBoard's Turkish layout, and the replay of the owner's recording and the simulated typing on the Turkish layout print what they printed before the package.
- **English first, Turkish added:** 118 of 123 words right against 106, and no word of English changed that 0.8.0 left. Getting there took a fix in HeliBoard's own code: such a keyboard took Turkish for its main language.
- **The emulator found two faults that no test and no terminal measurement had shown,** both fixed with a test: that one, and a guessed word in the bar before the real forms.
- **Nobody has typed with it on a phone.** The emulator's taps land in the middle of the keys.

### What the keyboard does now

- **The keyboard on screen decides.** The app hands the engine the pack's six pairs; those whose letter has no key are what the keyboard lacks. A Turkish layout lacks none and is asked as in 0.8.0. A US layout lacks all six and is asked under the rule that restores; with Turkish as the keyboard's own language that rule includes the owner's decision 2 (a common Turkish word is restored although it is a word of English), with English first and Turkish added it does not.
- **The space writes a restore** also where HeliBoard has a correction of its own or a suggestion continues the letters. What still holds it back is what holds any correction back: the setting, the field, a word reopened by the cursor, mostly capitals, a quote mark at the end, a digit in the word.
- **The bar** shows the word the space will write as it shows a fix, with the typed word beside it. A word with two readings that stays (`oldu`) has the other reading (`öldü`) among the first three places.
- **One backspace after the space puts the typed letters back, and the word is then left alone,** also against HeliBoard's own correction; the mark is kept in the file of learned words. A long press on the word in the bar forgets that. In incognito mode and with personalised suggestions off no mark is made.
- **What 0.8.0 learned from plain typing does not stop a restore:** the plain word with two uses, and a stem taught by it (`bug` from `bugun`).
- **The recording** says on each `engine` line whether the fix restored letters, on each `keyboard` line which letters the keyboard lacks and whether its own language is the pack's, and writes a table line when a restore is taken back. The bench reads recordings of 0.7.0 to 0.9.0 and answers each case under the rule of its keyboard.

### Tests

- Engine 299, bench and terminal tool 174, model builder 23: all pass.
- App, every test class run one at a time on the final code. This project's own: `InputLogicTest` 164 with the one failure of HeliBoard's own that every version has (`insertLetterIntoWordHangulFails`), the recording tests 102, `SuggestTest` 73, `SuffixChainTest` 37, `SuffixBarTest` 24, `KeyboardLettersTest` 15, `CapitalLetterTest` 13, `MainLanguageTest` 3, `StudyIsOffTest` 3, `UpdateKeepsSettingsTest` 2: all pass.
- HeliBoard's other test classes (14, with 100 tests): all pass except the six that the notes of packages 4 and 5 already list as failing: `detectEmojiAtStartFails`, `firstGraphemeFails`, `lastGraphemeFails`, and three of `XLinkTest`, which fetch web pages.
- `InputLogicTest` types on a US layout with the app's own code from the key to the text field: a plain word and a long form restored, a word with two readings left, plain letters after a tapped form, a word of English at the start of a sentence with Turkish first and with English first, a wrong key beside plain letters, a capital, a plain word that the table of 0.8.0 holds, a restore taken back and typed again, and the same words on a Turkish layout, where they stay.
- A made-up recording of 0.9.0 is written by the app's recorder in a test and replayed by the bench in another: the bench answers every line as the keyboard did.

### The pack the app ships

The shipped pack (`app/src/main/assets/suffixchain/tr.pack`) was built again with `suffix-engine/build-release-pack.sh`, from the same word list, so that it names the six pairs (`c:ç g:ğ i:ı o:ö s:ş u:ü`). It is format 4 now and 30,717,572 bytes against 30,717,520: 52 bytes more.

- For 2,000 words drawn evenly from the test list, all of them words of the old pack, and for every start of each, the count and the first three suggestions are the same in both packs: no difference.
- `SuffixChainTest` and `UpdateKeepsSettingsTest`, which open the shipped pack, pass.
- `replay.sh` on the owner's recording with the new pack: no differing line apart from the times. `taps.sh` was not run again for this: it reads the measurement's pack, not the shipped one, and its run after the engine's last change is the one above.

### On the emulator, against 0.8.0

**In short.** On a US layout with Turkish first, 0.9.0 writes 334 of the list's 343 words right, where 0.8.0 writes 262; with what 0.8.0 learned from the same list in the table, it is 334 again. With English first and Turkish added it is 118 of 123 against 106. One word that 0.8.0 wrote right comes out wrong (`gulsen`, below). On HeliBoard's Turkish layout both builds write the same. The runs found two faults, both fixed before these numbers were taken.

**What was typed.** `suffix-engine/emulator/plain-list.txt`: 345 lines of ordinary words and made-up short sentences, typed by `suffix-engine/emulator/type_list.py` in the plain letters of a US layout, every word followed by a space, and the text field read back. Words are typed six to a field, a sentence alone. A word counts as right if it came out as the list has it (a capital at the start of a field aside), as left if it stayed as typed, otherwise as another word. Emulator `eklemeli` (Android 15), the debug builds of `main` (0.8.0) and of this branch, number row shown, the table of learned words emptied before a run unless said. The counts are words, not lines.

**Turkish first, English added** (265 lines, 343 words). Right, of the words of each group:

| Group | Words | 0.8.0, empty table | 0.8.0, list typed again | 0.9.0 installed over that | 0.9.0, empty table |
|---|---|---|---|---|---|
| Words that need a letter | 120 | 97 | 96 | 120 | 120 |
| The same, 11 letters or more | 30 | 15 | 15 | 30 | 30 |
| Words that need none | 40 | 40 | 40 | 40 | 40 |
| Two readings, the plain one meant | 10 | 10 | 10 | 10 | 10 |
| Two readings, the other meant | 10 | 0 | 0 | 6 | 6 |
| Names | 15 | 11 | 11 | 11 | 11 |
| Sentences | 59 | 45 | 45 | 58 | 58 |
| Sentences with English words inside | 32 | 28 | 28 | 32 | 32 |
| Sentences whose first word is also English | 27 | 16 | 16 | 27 | 27 |
| **In all** | **343** | **262** | **261** | **334** | **334** |
| Written as another word | | 16 | 17 | 2 | 2 |
| Left as typed | | 65 | 65 | 7 | 7 |

- The two runs of 0.9.0 are the same line by line: what 0.8.0 learned from plain typing (319 words of its own in the table after two passes) changes nothing.
- 0.8.0 wrote half of the long words wrong: 7 left as typed and 8 written as another word (`calisiyorsun` → `çalışıyorsunuz`, `yapabilecegim` → `yapabileceğimiz`, `cagiracagim` → `dağıtacağım`). 0.9.0 writes all 30.
- The 9 words 0.9.0 does not write right:
  - `don`, `yas`, `koy`, `sinirli` stay where `dön`, `yaş`, `köy`, `sınırlı` were meant: the plain word is a word too, and the other is not three times as common. The bar offers it. 0.8.0 left all ten of this group.
  - `tugce`, `mugla`, `eskisehir` stay: names the pack does not have, left to HeliBoard as in 0.8.0.
  - `gulsen` becomes `gülsen`, where the list means the name `Gülşen`. **This is the one word 0.8.0 wrote right and 0.9.0 does not.** The pack has both words and counts `gülsen` far more often, so the engine writes it before HeliBoard's own correction, which knew the name, gets its say. `gülşen` is the third word of the bar. It follows from the decision not to make a rule for names (decision 4).
  - `muzigi biraz kis` ends in `kış` where `kıs` was meant, in both builds.

**English first, Turkish added** (80 lines, 123 words):

| Group | Words | 0.8.0 | 0.9.0 |
|---|---|---|---|
| Turkish words | 40 | 34 | 40 |
| Words of English, each in a field of its own | 20 | 16 | 16 |
| Turkish sentences | 36 | 29 | 35 |
| English sentences | 27 | 27 | 27 |
| **In all** | **123** | **106** | **118** |

- No word that 0.8.0 wrote right comes out wrong. Four words of English change, the same four in both builds: `once`, `gun`, `pic`, `sag` become `Önce`, `Gün`, `Piç`, `Sağ`. In 0.8.0 that can only be HeliBoard's own correction: that version has no rule that restores a letter. For 0.9.0 the rule says the engine only offers the word there (test `aKeyboardOfAnotherLanguageKeepsThatLanguagesWords`); no recording of these four was made to show which of the two writes it.
- `once` in a field of its own becomes `Önce`, and the sentence `once upon a time` comes out right, in both builds. The runs do not say why. The word alone was typed right after the Turkish words and one word of English, the sentence right after a sentence of four English words, and HeliBoard weighs its languages by what was typed last: a guess, not checked.
- The Turkish sentence 0.9.0 does not write right is `sure doldu`: `Sure` at the start of a sentence stays on a keyboard with English first, as decided.

**Two faults the runs found, and their fixes.**

1. **An English keyboard with Turkish added took Turkish for its main language.** The first run with English first turned English into Turkish: `Sure we will come` → `Süre we will come`, `That was super fun` → `That was süper fun`; 9 lines that 0.8.0 wrote right. A recording of it showed that the engine was never told a word is English. The cause is older than this package and in HeliBoard's own code: the list of a keyboard's languages comes out of a hash set, and the first of the list is taken as the main language (`DictionaryFacilitatorImpl.getUsedLocales`). For English with Turkish that order is Turkish, English, so the app's list of "other languages" was empty. Until 0.8.0 nothing made that visible. Fixed: the keyboard's own language is first, the others keep their order (test `MainLanguageTest`). For Turkish with English, and for Turkish with English and Swedish, the list is the same as before the fix, and the Turkish-first list typed again after it came out the same line by line.
2. **A step guessed by spelling stood before the forms of a restored word.** For `ogren` the bar showed `Ogren · Öğren · Ogrenın`: the third word is a step guessed for the English word `ogre`. A guessed step is scored by how often that step is taken at all, a form of the pack by how often it is written, and the two were sorted together. The terminal's measurement of the bar asks without the English list, so it never saw this. Fixed in the engine: steps guessed by spelling come after the forms of every reading (test `aGuessBySpellingAloneComesAfterTheFormsOfAReading`). The bar is now `Ogren · Öğren · Öğrenci`.

**By hand, on 0.9.0 with Turkish first.**

- The bar: `ogr` → `Ogr · Öğr · Öğren` (the middle one is HeliBoard's own correction, as in 0.8.0); `ogre` → `Öğret · Öğren · Öğrenci`; `ogrend` → `Ogrend · Öğrendi · Öğrendik`.
- A tapped form and plain letters: `Öğrendi` tapped, `gimiz` typed: the bar shows `Öğrendigimiz · Öğrendiğimiz · Öğrendiğimizde`, the space writes `Öğrendiğimiz`.
- Taking back: `yaptim` + space → `yaptım`; one backspace → `yaptim`; typed again, it stays `yaptim`. A long press on `yaptim` in the bar and the bin forget that: typed again, it is `yaptım`.
- A wrong key: `ogrwndim` → `öğrendim`; `gub` → `gün`.
- Words of English at the start of a field: `sure` → `Süre` (0.8.0: `Sure`). `bag`, `one`, `care` → `Bağ`, `Öne`, `Çare`, and so does 0.8.0: there the engine only offers, and HeliBoard's own correction writes the word, as before. After a Turkish word (`bugun sure gun bag one care`) every one is restored.
- HeliBoard's Turkish layout, both builds, the same five fields: `yaptim` and `simdi` stay; `gun` and `yapacagim` become `gün` and `yapacağım` in both, by HeliBoard's own correction; `yaptım şimdi` typed with the keys stays.

**Time per key.** The debug build logs how long each update of the bar takes. `degerlendirilemeyeceklerinden` (29 letters) typed twice on each build after a first pass: in the middle 109 and 136 ms for 0.8.0, 90 and 86 ms for 0.9.0; the slowest key after the first two 218 and 285 ms against 196 and 146 ms. The emulator is several times slower than a phone and the spread between two passes is as large as the difference, so this says only that 0.9.0 is not slower. The word itself is written as two words by both builds: the pack does not have it, and HeliBoard decides.

**Not looked at:** a phone. The emulator's taps land on the middle of each key, so nothing here says how the search for a wrong key behaves under a real finger; that is measurement 6 above, in the terminal.

### The reports, at the end

Run on the final code, after the two fixes the emulator led to, with the pack the app ships for the replay:

- **`replay.sh` on the owner's recording:** against the report from before the package, 537 lines each, every differing line is a line with times (36 of them).
- **`taps.sh`, the simulated finger on the Turkish layout:** against the report from before the package, 186 lines each, three lines differ, all three the mean time and the slowest word.
- **`taps.sh --us` and `plain.sh`:** against the reports the first half's numbers above were taken from, no line differs in the first, and in the second only the four lines with times. The bar's 37.3% is unchanged by the fix for guessed steps: that measurement asks without the English list, which is also why it never showed the fault.
- **The APKs build:** debug, `-recording` and `-release`.

### Not built

- **A word with an apostrophe inside** (`Ankara'yi`): the engine has never read such text, on any layout. HeliBoard decides it, as before. On a plain keyboard that is every name with a suffix.
- **A name the pack does not have** (`Tuğçe`, `Muğla`, `Eskişehir`): left to HeliBoard. 11 of the list's 15 names come out right in both builds. A name the user wrote with its letters twice is restored from then on.
- **A capital `I` on a keyboard with English first.** There the `i` key writes `I` as its capital, which the pack's language reads as a capital `ı`; the shifted keyboard then counts as having that letter. Not handled; with Turkish first the key writes `İ` and the question does not arise.
- **The letters `â î û`**, words written by sliding, a hardware keyboard: non-goals of the design.
- **A rule for a word of English at the start of a sentence that HeliBoard itself turns Turkish** (`Bag` → `Bağ`, `One` → `Öne`, with Turkish first, in 0.8.0 as in 0.9.0). The engine holds its own restore back there; HeliBoard's correction is not the engine's to stop, and stopping it would also stop the corrections that are wanted.
- **A setting.** The keyboard on screen decides; there is nothing to switch on.
- **A mark for a restore that is refused another way.** Only the backspace right after the space marks a word as left alone. Tapping the typed word in the bar instead, or typing with HeliBoard's setting "backspace reverts autocorrect" off, leaves no mark, and the word is restored again the next time.

### What a recording could show

Everything above was typed by a script in the middle of the keys, or simulated. A recording made with `0.9.0-recording` on a US layout would show what neither can: how often a restore is taken back, how the search for a wrong key beside plain letters behaves under a real finger (measurement 6 gave 2.3% of words with a wrong key written as another word), and how often a word with two readings is left where the other was meant. The recording says for each fix whether it restored letters, and the bench replays it under the plain rule. Whether such a recording is made is for the owner and the people who type that way to decide; the package does not depend on it.

### What the review found

One reviewer with a fresh context read the keyboard half (16 commits) after the notes above were written, by reading only: it ran nothing. It found nothing critical, and no path that a keyboard with the Turkish keys can reach and that changed. Two findings were acted on:

- **A restore taken back while the page of symbols shows could leave no mark.** The keyboard on screen is looked at every time the bar is filled, and a page of symbols has no letter keys: read on its own it lacks nothing. The reviewer's example (`sure`, the symbols, `?`, backspace) does not show it: the bar is not filled again after a `?`, and on the emulator the build from before the fix made the mark there. A space pressed on the page of symbols does show it. That page stays, the bar is filled again on it, and then: `sure`, the symbols, space gave `Süre `, one backspace gave `Sure` with no mark in the table and no restore in the bar, so the next `sure` was restored again. Now a page without letters leaves the picture of a keyboard that lacks letters in place; over a keyboard with every letter it replaces the picture, as in 0.8.0. On the emulator with the fix the same keys leave the mark, `sure` typed again stays, `yaptim` after it becomes `yaptım`, and the reviewer's example behaves as before (`Şimdi?`, backspace, `Simdi?`, and `simdi` stays from then on). `KeyboardPagesTest` builds the keyboards from the app's own layouts: a QWERTY keyboard with Turkish as its language lacks six letters, and so does one with English as its language, which is not the pack's own; a Turkish layout lacks none on its letters, its capitals and both pages of symbols (the second has a `π`, which is a letter); the two tests for the pages of symbols failed before the fix. Until now every test had pinned a picture, and only the emulator had gone through a real keyboard.
- **The changelog said that with English first no word of English is restored at the start of a sentence.** The emulator shows four that are, in 0.8.0 as in 0.9.0. The sentence now says what the new rule does and that the keyboard's own correction still decides; the two lines above on those four words say what is shown and what is not.

Put to the owner and not decided here: with Turkish first, HeliBoard writes the restore that the engine holds back for a rarer word of English at the start of a sentence (`Bag` → `Bağ`). The owner's decision 2 reads "a rarer one stays, as before", and "as before" is what happens, since 0.8.0 writes `Bağ` too; but the word does not stay. Keeping it would mean stopping HeliBoard's correction there, which changes what 0.8.0 does.

The reviewer also noted, and these are left as they are:

- The fix for the main language changes more of HeliBoard than the list of other languages, for a keyboard whose language was not first before (English with Turkish added): which language wins when two are equally likely, which capital rules the typed word gets, and which language the main dictionary and the spell checker's cache are reset with. All of it is now the keyboard's own language, which is what HeliBoard means there. With three or more languages the order of the added ones can differ from before. `MainLanguageTest` pins the main language for three combinations only.
- One word that only Turkish has switches restoring on for the rest of the sentence, also with English first, and HeliBoard's Turkish list of names counts: `Kerem is sure` gives `iş` and `süre`. The rule is package 7's; its effect is larger now that the rest of the sentence is restored.
- The space asks the engine once more than the bar whenever HeliBoard has a correction, and without saying whether the word is in HeliBoard's dictionaries; by reading this changes nothing that is written.
- No test drives a restore inside a Turkish sentence through `Suggest` with real words before it (it is pinned one layer down and in `InputLogicTest`), and the test for capitals types `Gun`, not a word that starts with a dotted or dotless I.
- A keyboard line of a recording written before the pack is loaded says the keyboard lacks nothing. The made-up recording of 0.7.0 was written again by the tests and now carries two of the new fields; the recording of 0.8.0 still pins the old format.
- With a page of symbols showing, the recording's keyboard line is that page's, while the engine is now asked with the letters' picture: the bench replays a word answered there with the page's keys, and such a line can show as a difference.

Tests after the fix, every app class run again one at a time: the numbers of "Tests" above, and `KeyboardPagesTest` 4 more; the same seven of HeliBoard's own fail and nothing else. The engine and the bench are untouched by the fix, so their tests and the reports at the end stand as they are. The three APKs build.
