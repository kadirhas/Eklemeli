# Work package 12 notes: names get their capital and their apostrophe (engine half)

Date: 2026-12-10. Design: section 7.16 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-10-wp12-names-engine.md`.

This is the first of two halves. **The keyboard on the phone is unchanged:** no file of the app was touched, the app still ships the pack of 0.10.0, and there is no new version. Everything below was measured in the terminal, on a development pack that holds the names. The second half (the keyboard, version 0.11.0) gets its own plan after the decisions at the end of this page.

## In short

- **The engine now reads a listed name typed in one piece with its suffix:** `ankaraya` → `Ankara'ya`, `ankara` → `Ankara`, `ahmetler` → `Ahmetler`, on a keyboard without Turkish letters `gokhanin` → `Gökhan'ın`, and behind a typed apostrophe `ankara'ya` → `Ankara'ya`. The bar offers a name's forms.
- **The list holds 9,279 names** written 50 times or more in the text collection, and 2,091 "double words" (a name and an ordinary word at once, such as `can`), which are read as names only behind a typed apostrophe.
- **Words the pack knows are never touched.** Letters that are a word or form of the pack are not read as a name, so the 20.8 million held-back words stay as they are; that zero is a check of the rule, not a finding. What names change in ordinary text shows in the words the pack lacks: of 214,452 such words in the collection, 6,139 (6.0% of their occurrences) are written as a name. Most are names (`londra` → `Londra`); some are not (`herneyse` → `Herne'yse`, decision 2).
- **Names typed joined are written right about two times in three** (64.7% by estimated use). Nearly all the rest is left as typed, on purpose: 32.0% because the name is also a word of English or Swedish in small letters (`john`, `jack`, `bill`, but also `amerika` and `isa`, which the Swedish list holds). Written wrong: 0.1%.
- **In the owner's recording nothing changes:** of 935 words, 0 would be written differently, with names alone and with both switches of decisions 5 and 6. 69 of them, typed in small letters, read as a name or a name's form, and every one is held back as a word of English or Swedish. The bench cannot see a word typed with an apostrophe (its reader ends a word there), so the recording says nothing about those.
- **Two faults showed on the first lists and are fixed,** each with a test that failed first: the plural after a name got an apostrophe (`türkleri` → `Türk'leri`, now `Türkleri`), and a name that the lexicon spells with a circumflex was missing (`hollanda` → `Holland'a`, now `Hollanda`).
- **An independent review of the whole branch found no critical fault and six important points; all six are fixed,** each with a test that failed first. The largest: a name that is itself another name with "-ce" or "-li" got an apostrophe (`türkçenin` → `Türkçe'nin`, now `Türkçenin`); the bar lost a name's forms whenever the typo search had a guess, which under real taps is nearly always; and the typo search wrote names that the direct reading deliberately holds back. The last one lowers a number: names typed with one wrong key are fixed right 54.9% of the time, not 82.0%.
- **One cost showed that the design had no rule for:** a wrong key in an ordinary word can leave letters that read as a name (`tani` for `yani` → `Tani`). It hits 0.31% of the words typed with one wrong key. A switch that writes a clear typo fix first brings that to 0.03%; it is built, measured, and off until the owner decides (decision 6).
- **The owner decided all nine points as recommended on 2026-12-11** (last section).

## What was built

- **The model builder lists names.** A word of the text collection that Zemberek reads as a name alone and as nothing else, written at least 50 times, becomes a name of the pack with its spelling (`İstanbul`). A word that is also an ordinary word is kept as a double word. A file in the repository, `suffix-engine/names-struck.txt`, holds the names struck by hand, each with its reason. A double word is kept if it is written 3 times or more.
- **A name built from another name takes no apostrophe.** Where the lexicon also reads a name as another name with "-ce" or "-li" (`Türkçe`, `İngilizce`, `Afrikalı`, `Çinli`: 31 of the listed names), what follows is written without the apostrophe (`Türkçenin`), unless the user types one. Five names only look built (`Maurice` is not `Mauri` with "-ce") and keep the apostrophe; they are in `suffix-engine/names-with-mark.txt`.
- **The builder marks every suffix chain a name can carry:** with the apostrophe (case endings, possessives, "to be": `Ankara'ya`, `Ahmet'ti`), without it (the plural, "their", and suffixes that build a new word: `Ahmetler`, `Türkleri`, `Ankaralı`), or only behind a typed apostrophe ("my" and "your": `Ayşe'm`).
- **The pack carries the names** (format 5). A pack of format 4, such as the one in the app today, still opens and has no names.
- **The engine reads a name from joined letters, from plain letters and behind a typed apostrophe,** and offers a name's next forms on the bar. Where the bar holds guesses at other words, the name comes first: the name and its forms when the letters are a name, the most frequent name when they only begin one. A guess that the space is going to write keeps the first place. A word of English or Swedish keeps its word and still gets the names in the bar. A name typed as it is written, capital included, is not taken for a typo. All of this sits behind a switch of the rule (`FixRule.names`); with the switch off, every answer is what it was. The switch is off in the app.
- **A terminal command measures it** (`suffix-engine/names.sh`, about five minutes), and the replay bench can answer a recording with names (`replay --names`, counts only, with names alone and with both switches).

## The numbers

Unit: occurrences, each word counted as often as it is written, unless a row says words. The text collection is film subtitles in small letters and without apostrophes, so nothing in it says where an apostrophe was meant; "names typed joined" below are therefore built, not found: every listed name with every suffix chain that takes the apostrophe, weighted by how often the name is written and how common the chain is.

| What was typed | Size | Result with names |
|---|---|---|
| Held-back ordinary text, as it is | 20,779,888 | 0 changed (words of the pack are never read as names; a check) |
| Words the pack lacks, seen 3 times or more, as they are | 214,452 words, 13,669,795 occurrences | 6,139 words written as a name, 818,407 occurrences (6.0%): a name alone 721,412, with an apostrophe 32,629, with a suffix without one 64,366 |
| Words the pack lacks, seen once or twice, as they are | 1,274,192 | 10,586 changed (0.83%); by reading, most are names with a suffix (`acostaya` → `Acosta'ya`) and some are wrong (`adalıydı` → `Adal'ıydı`) |
| Names typed joined, Turkish layout | 91,771 forms, weight 1,670,898 | right 64.7%, written otherwise 0.1%, left 35.2% |
| The same, US layout in plain letters | weight 1,670,888 | right 64.4%, another word 0.6%, left 35.1% |
| Of those, forms that need a Turkish letter restored | weight 326,858 | right 71.1%, another word 1.2%, left 27.6% |
| Held-back ordinary text typed plain on the US layout | 20,779,888 | 0 written as a name |
| Ordinary words with one wrong key (simulated finger) | 17,024,038 | fixed right 81.0% (today 81.3%); written as a name 0.31% (today 0) |
| The same, with "a clear typo fix first" | 17,024,038 | fixed right 81.3%; written as a name 0.03% |
| Names typed joined with one wrong key | weight 1,504,636 | fixed right 0.0% without the typo search, 54.9% with it; fixed wrong 2.8% and 3.0%; the rest is left |
| The owner's recording | 935 words | 0 written differently, with names alone and with both switches |

Why a name typed joined is left (shares of all names typed joined):

- 32.0%: the name is a word of English or Swedish in small letters. The bar offers the name; the space does not write it.
- 1.8%: the joined letters are themselves a word of English or Swedish.
- 1.1%: the joined letters are a word of the pack (`bana` is not `Ban'a`).
- 0.3%: two readings are about as likely.

Other numbers:

- **The list at other least counts:** 11,394 names at 20, 9,279 at 50, 5,169 at 200. The 4,110 names between 50 and 200 carry 6.3% of all name use; the 2,115 between 20 and 50 carry 1%.
- **The bar:** the simulated typist saves 39.5090% of typing actions with names and 39.5109% without. The three slots differ for 815 of 685,276 starts of words, where a name's form takes a slot (`aden` now shows `Aden` first, before `adenozin`). The design asked for the same saving; it is 0.002 points lower. This typist taps the middle of every key and types words of the pack, so it does not see the bar under guesses.
- **The keyboard's own Turkish word list** holds 678 entries in small letters that the rule writes as a name (`allaha` → `Allah'a`, `yahudiler` → `Yahudiler`, `çinde` → `Çin'de`). As designed, that list does not hold the fix back.
- **Names that are small words of another language:** 2,583 of the 9,279 for English, 1,418 for Swedish.
- **Time per answer** on this PC, median: 0.010 ms for long words under every rule. For long forms of names 0.022 ms today, 0.032 ms with names, 0.050 ms with both switches; typed in plain letters on the US layout 0.033, 0.048 and 0.072 ms. The slowest answers are 3 to 4 ms under every rule.

## What was checked to be unchanged

The four reports that describe today's keyboard were made on `main` before the work and again with the finished branch, the review's fixes included: the first measurement (`eval`), the owner's recording replayed with the app's pack (`replay`), plain typing (`plain`) and the tap report (`taps`). With the time values masked, no line differs in the recording, plain-typing and tap reports. In the first measurement one line differs, the size of the development pack: 30,696 KiB and 551,137 forms against 29,992 KiB and 545,738, because the pack now carries the name chains. No file under `app/` differs from `main`. The three modules run 577 tests.

## The recording

The owner's recording was replayed from outside the project folder with the development pack, since the app's pack has no names in this half. Only counts were printed. Of 935 words that ended at a separator, 69 were typed in small letters, read as a listed name or a name's form and are no word of the pack; 66 of those are words of English or Swedish as typed, and the other 3 are forms of a name that is a small word of English or Swedish. So the rule changes none of them, and the same holds with both switches. The bench does not see words typed with an apostrophe: its reader ends a word at every key that is no letter and no digit. The apostrophes the design counted in the recording (section 7.16) are outside these 935 words.

## The lists for reading

`names.sh` writes four lists into `suffix-engine/data/` (not in the repository; made again by the script):

- `names-top.txt`, the 300 most frequent names. It begins John 50,076, Jack 49,036, Charlie 33,453, Michael 33,263, Amerika 32,031, York 31,910. The list is film subtitles: English first names lead, and the first Turkish-spelled entries are Amerika, Allah, İsa, Londra, Çin, İngiliz, İngiltere.
- `names-double.txt`, the 50 most frequent double words. It begins Kadar, Sana, Hadi, Yani, Belki, Büyük: ordinary words that are also names. The first that are mostly names are Sam and Frank.
- `names-joined.txt`, the 100 most frequent joined words of the collection that the rule writes. It begins `londra` → `Londra`, `çin` → `Çin`, `fransa` → `Fransa`, `avrupa` → `Avrupa`. One entry near the top is wrong: `herneyse` → `Herne'yse` (5,609 times in the collection; see decision 2).
- `names-in-tr-list.txt`, the 200 entries of the keyboard's Turkish list that the rule changes, by the name's count.

## What was struck, and why

`names-struck.txt` grew from 3 to 64 names:

- **11 words that are plainly no names:** sounds (`hmm`, `hm`), ordinary words and misspellings the lexicon lists as names (`lâzım`, `yanlız`, `kadarki`, `varmı`), swear words, and a word of Korean (`oppa`).
- **50 ordinary words typed in plain letters** (`artik`, `boyle`, `gun`, `aslinda`, `cunku`): the collection counts the word with its own letters at least 30 times as often as this spelling, so the count of the "name" is really the count of plain typing.

Six words of the second kind are also real names and were left for the owner: `amina`, `sali`, `cope`, `sans`, `hatti`, `katina`.

## What the measurement cannot show

- **No text with apostrophes exists to type from.** How often a name's form is really written is estimated from the name's count and from how common the chain is after ordinary nouns. The 64.7% is a share of that estimate.
- **The names come from film subtitles.** `John` is counted 50,076 times and `Ahmet` 1,329. A Turkish user's own names (family, friends, places) are rare in this text or missing, and a name the list lacks is never written. The recording has too few names to say anything about that.
- **Whether a changed word the pack lacks is right** (the 6.0% and the 0.83% rows) was judged by reading the lists, not counted.
- **The bar under real taps has tests and no number.** The rule that a name comes before guesses was set in the review's fix pass; the typist of the measurement never meets it.
- **The simulated finger** types every word once with exactly one wrong key; real typing has its own mix.
- **Nobody has typed with it.** The keyboard half comes first.

## Seen on the way, for the keyboard half

- A word with an apostrophe cannot yet be marked as "left alone" or learned as the user's own word: the table of learned words reads letters only. So behind a typed apostrophe neither a take-back nor a word of another language holds the capital back. The design leaves how to hold such a word to the builder of the second half.
- With "a clear typo fix first", the engine counts a typo fix as written that the keyboard's own rule at the space may still hold back.
- `keepsAsTyped`, which tells the keyboard not to correct a word, does not know names yet.
- The bench treats a name as the design says the keyboard will: written as a restored word is, not held back by the keyboard's own correction. If the second half decides otherwise, the recording's count changes with it.
- A name that is a small word of another language is decided by the word lists as they stand. The lists also say how common a word is; that number is not read yet (decision 7).

## The decisions

**Decided by the owner on 2026-12-11: every point as recommended.** In short: the least count stays at 50; `herne`, `internet` and the six plain-typed words (`amina`, `sali`, `cope`, `sans`, `hatti`, `katina`) are struck; no double word becomes a plain name; a name alone gets its capital; names join the typo search; a clear typo fix comes before a name; names that are small words of English or Swedish stay offered only, and the keyboard half reads how common the small word is so that a rare one stops holding a name back; the bar stays as built and is judged on the phone; `Osmanlının` without the apostrophe, and names that end in the plural with it (`Sovyetler'de`).

What this changed in the repository: the eight names are in `suffix-engine/names-struck.txt` (72 struck now). **The numbers on this page were measured before those eight were struck;** the pack is built again in the keyboard half, and the list then has 9,271 plain names. The two switches stay switches of the rule: the keyboard half turns them on where it sets the keyboard's rule.

The points as they were put, each with the recommendation that was taken:


1. **The least count.** At 50 the list has 9,279 names; at 200 it has 5,169 and loses 6.3% of name use; at 20 it gains 2,115 names and 1%. The rare names are where the wrong readings came from (`Tani` 88, `Zeng` 85, `Herne` 79), and also where Turkish names sit in a list made from film subtitles (`Günay` 82). *Recommendation: stay at 50,* with decision 6 switched on, which removes most of the harm of rare names.
2. **Names to strike.** *Recommendation: strike `herne`* (it turns the joined `herneyse` into `Herne'yse`) *and `internet`* (the lexicon writes `İnternet`). The six plain-typed words that are also names (`amina`, `sali`, `cope`, `sans`, `hatti`, `katina`) could go the same way. Beyond that, `names-top.txt` is the list to read: entries such as Rock, City, Black, White, Young, King, and short ones such as Mo, Ba, Box, God, are names in films and words of English. While English is switched on they are held back; on a keyboard with Turkish alone they would get a capital.
3. **Should any double word be treated as a plain name?** The 50 most frequent are ordinary words (Kadar, Sana, Hadi, Yani). *Recommendation: none.* Behind a typed apostrophe they already get their capital (`can'ın` → `Can'ın`).
4. **Does a name alone get its capital** (`ankara` → `Ankara`)? In the collection 2,243 such words are written 721,359 times; in ordinary text and in the recording the rule changed nothing. *Recommendation: yes, as built.*
5. **Do names join the typo search?** With the switch, 54.9% of names typed with one wrong key are fixed right instead of 0%; 42% are left, mostly names that are small words of English or Swedish, which the search holds back as the direct reading does. What it breaks is 1.0% of what it fixes (7,949 against 826,527), far under the third that the design set as the bar. *Recommendation: switch it on.*
6. **A clear typo fix before a name** (new; the design had no rule). Without it `tani`, typed for `yani` with the first tap towards `y`, becomes `Tani`. With it, ordinary words with a wrong key are fixed as today (81.3%), and names typed cleanly lose 0.1 points (64.3% → 64.2%). Ordinary words are far more of what is typed than names are. *Recommendation: switch it on.*
7. **Names that are small words of English or Swedish** (as designed: offered on the bar, never written by the space). This holds back 32.0% of name use, and not only `bill` and `mark`: the Swedish list has `amerika`, `isa` and `rus`, the English list `john` and `peter`. *Recommendation: keep the rule for this version, and in the keyboard half read how common the small word is in its list,* so that a rare one stops holding a name back. That needs a measurement of its own.
8. **The bar.** A name's form can take one of the three slots from an ordinary word (815 of 685,276 starts; saving 0.002 points lower). The design ranks them by count and also asks for an unchanged saving; both cannot hold exactly. Where the bar holds guesses at other words, a name the letters are or begin comes first, behind a guess the space is going to write; on three slots a name with its forms can push the other guesses out. *Recommendation: accept it as built, and look at it on the phone in the keyboard half.*
9. **Which names take no apostrophe.** Built: only "-ce" and "-li" make a name that takes none (`Türkçenin`, `Çinliler`). Two groups are judgement calls. `Osmanlı` follows the rule and is written `Osmanlının`, though `Osmanlı'nın` is common. Names that end in the plural are places and keep the apostrophe (`Sovyetler'de`, `Alpler'in`, `Maldivler'e`). *Recommendation: keep both as built;* each is one line in a list to change, and a typed apostrophe is always kept.

---

# The keyboard half (version 0.11.0)

## The app's pack

The pack the app ships (`app/src/main/assets/suffixchain/tr.pack`) is built again by `suffix-engine/build-release-pack.sh`, which now passes the three switches of the names (`--name-min-count 50`, the struck names, the names with a mark of their own). It is built from all of the text; the development pack holds back a tenth for testing.

| | pack of 0.10.1 | pack of 0.11.0 |
|---|---|---|
| format | 4 | 5 |
| word forms and class chains | 537,358 and 8,490 | the same, line for line |
| plain names (written 50 times or more) | none | 9,271 |
| double words (read as a name only behind a typed apostrophe) | none | 2,091 |
| names struck by hand | – | 72 |
| name chains | none | 5,412 in 24 sets |
| size of the file | 30,717,572 bytes | 31,438,936 bytes |

What was checked on the new file, with a test that was not kept:

- It opens, its format is 5 and its mark is the apostrophe.
- The eight names struck on 2026-12-11 (`herne`, `internet`, `sans`, `amina`, `sali`, `cope`, `katina`, `hatti`) are not in it. `ankara`, `istanbul` and `ahmet` are plain names; `can` is a double word.
- The text form of both packs was compared in full: every line of an ordinary word is in both, with the same count. For 2,000 words drawn evenly from the old pack's word list, the count and the first three suggestions are the same in both compiled packs, for the whole word and for its first half, with three and with six suggestions asked for. No difference.
- It has 9,271 plain names, as many as the development pack built in Task 2 of this half.

**The reports with the new pack.** `SuffixChainTest` and `UpdateKeepsSettingsTest`, which open the shipped pack, pass. The replay of both recordings, the evaluation, the plain-typing report and the tap report print what they printed on `main`, apart from the times and the line with the pack's size.

**What the rule of 0.11.0 would write differently on the two recordings.** Both were typed with 0.8.0 to 0.10.1, so they are answered once under the rule of their session and once under that rule with names, with the small-word number 100:

| recording | words that ended at a separator | written differently with names |
|---|---|---|
| 2026-12-06 | 935 | 0 |
| 2026-12-10 | 412 | 0 |

The same with names in the typo search and a clear typo fix before a name: 0 and 0. So on what the owner typed in those two recordings, 0.11.0 changes no word. That is the anti-goal holding (no capital and no apostrophe in an ordinary word); it also says that neither recording holds a listed name typed in one piece that the rule may write. A recording of 0.11.0 no longer needs `--names`: the bench answers it under the rule with names by itself and leaves it out of this count.

## On the emulator

**What was typed.** `suffix-engine/emulator/name-list.txt`: 169 short made-up lines for the Turkish layout and 32 for the US layout, each with what the field should hold in 0.11.0 on a keyboard that has learned nothing yet. `type_marks.py` types a line key by key into an empty field and reads the field back; it got a key for shift (`S`) and the option `--layout us`, and a list can now hold a part for each layout (`#layout us`). A line counts as right if the field holds exactly what the list expects.

**Where.** Emulator `eklemeli` (Android 15), the debug build of `main` (0.10.1) and of this branch with the new pack, Turkish with English and Swedish added, the number row shown, the message field of the messaging app. Six runs: 0.10.1 from cleared app data, and once more on what that left; the new build installed over it with the same data; the new build from cleared app data; and the US part into both builds from cleared app data.

**The result.** In each cell: right / left as typed / written as another word.

| Group of the list | Lines | 0.10.1, nothing learned | 0.10.1, again | 0.11.0 on that data | 0.11.0, nothing learned |
|---|---|---|---|---|---|
| The lines of the design's baseline table | 32 | 12 / 15 / 5 | 12 / 15 / 5 | 31 / 1 / 0 | 32 / 0 / 0 |
| More joined names with a suffix | 43 | 1 / 36 / 6 | 1 / 39 / 3 | 43 / 0 / 0 | 43 / 0 / 0 |
| Names alone | 15 | 5 / 10 / 0 | 4 / 11 / 0 | 12 / 3 / 0 | 15 / 0 / 0 |
| With the plural or a word-building suffix | 18 | 2 / 14 / 2 | 2 / 15 / 1 | 18 / 0 / 0 | 18 / 0 / 0 |
| Ordinary words that also read as a name with a suffix | 20 | 15 / 5 / 0 | 15 / 5 / 0 | 20 / 0 / 0 | 20 / 0 / 0 |
| Names that are words of English or Swedish | 10 | 5 / 5 / 0 | 5 / 5 / 0 | 10 / 0 / 0 | 10 / 0 / 0 |
| Typed apostrophes that must stay | 12 | 11 / 1 / 0 | 11 / 0 / 1 | 12 / 0 / 0 | 12 / 0 / 0 |
| A typo fix before a name | 1 | 1 / 0 / 0 | 1 / 0 / 0 | 1 / 0 / 0 | 1 / 0 / 0 |
| Sentences of English and Swedish | 10 | 10 / 0 / 0 | 10 / 0 / 0 | 10 / 0 / 0 | 10 / 0 / 0 |
| Turkish sentences with an English word, and with names | 8 | 5 / 3 / 0 | 5 / 3 / 0 | 8 / 0 / 0 | 8 / 0 / 0 |
| **All, Turkish layout** | 169 | 67 / 89 / 13 | 66 / 93 / 10 | 165 / 4 / 0 | 169 / 0 / 0 |
| **US layout** | 32 | 7 / 0 / 25 | – | – | 32 / 0 / 0 |

- **No line that 0.10.1 wrote right came out otherwise in the new build,** in any of the runs. So there was no finding to fix.
- **The words 0.10.1 wrote as another word are gone:** the split ones (`Türkiye de`, `Almanya daki`, `Londra ya`, `Rusya daki`), the ones corrected into another word (`fatmaya` → `tatmaya`, `mervenin` → `meyvenin`, `hüseyinle` → `Hüseyinler`, `maldivlere` → `Maldivler`), and the typed apostrophe that was taken out (`Ankara'ya` → `Ankaraya`, `Almanya'dan` → `Almanyadan`).
- **English and Swedish are untouched:** all ten sentences in every run, `I can't come` and `He's here` among them.
- **A phone that was used with 0.10.1** (the review's first point). After the two runs of 0.10.1 the table of learned words held the joined spellings as the user's own words (`ankaraya` six times) and the names as taught stems (`ankara`), and HeliBoard's history held the same. The new build installed over that wrote every joined name with its apostrophe all the same. Four lines differ from a clean start, all of one kind: `istanbul`, `izmir`, `paris` and `berlin` typed alone stay in small letters, because 0.10.1 had kept them twice and a word kept twice is the user's own. On a clean start the keyboard's own correction gives these four their capital (below).

**A name alone, with English added.** The engine leaves letters that are a word of another enabled language alone, in small letters or with a capital (design 7.16), and HeliBoard's English list holds many Turkish names with a capital. So for `ankara`, `istanbul`, `mehmet`, `paris` typed alone the new rule writes nothing, and the keyboard's own correction decides, as it did: it writes `İstanbul`, `İzmir`, `Paris`, `Berlin` and leaves `ankara`, `mehmet`, `mustafa`. A clean 0.10.1 does exactly the same (typed by hand: `Bugün Paris bugün ankara bugün İstanbul bugün Berlin bugün mustafa bugün İzmir`); a recording of the new build shows no fix of the engine and a correction of the keyboard's own for the three it writes. Names the English and Swedish lists lack get their capital from the new rule (`ahmet`, `londra`, `almanya`, `türkiye`, `zeynep`, `ayşe`, `fatma`, `gökhan`). This is put to the owner as an open point.

**By hand, new build, Turkish layout** (pictures in `/home/kadirhas/.local/share/eklemeli-wp12-emulator/shots/`, outside the repository):

- *The bar.* `ahme` shows `Ahmed` and `Ahmet`; `ahmet` shows `Ahmet` and `Ahmet'i`; `ahmetin` shows `Ahmet'in` in the middle, marked as what the space writes. With an apostrophe typed, `ankara'` shows `Ankara'n`, `Ankara'sı` and HeliBoard's `Ankara's`, and `ankara'y` shows `Ankara'yı`, `Ankara'ya`, `Ankara'yla`.
- *The bar for `ankar` and `ankara` does not show the name* while English and Swedish are added: `ankar` is a word of Swedish and `Ankara` one of English, so the bar shows what package 5 builds for a foreign word (`ankarladım`, `ankarası`, `ankaraladım`). After a form of the name was written once, `ankara` shows `Ankara` and `Ankara'sı`. The owner judges the bar on the phone (decision of 2026-12-11).
- *A tap goes on with the chain.* `londra`, a tap on `Londra'sı`: the bar offers `Londra'sında` and `Londra'sını`; a tap on that offers `Londra'sınız` and `Londra'sının`.
- *One backspace, for good.* `ankaraya` and the space give `Ankara'ya`; one backspace gives `ankaraya`; typed again twice it stays. After a long press on `ankaraya` in the bar and a tap on the bin, `ankaraya` is written as `Ankara'ya` again.
- *English.* While `can'` is typed in `I can't come` the bar holds the keyboard's `can't` in the middle, with `Can'ı` and `Can'a` beside it; `he'` shows only HeliBoard's words. The sentence comes out as typed.
- *The spell checker,* with Eklemeli selected as the system's: `Ankara'ya`, `Ahmetler` and `Ayşe'nin` get no red line; `zzxqwk` gets one, and so does `merge'i` (a foreign word with an apostrophe; not compared with 0.10.1).

**Time per key** (the bar's update as the debug build logs it, median of the keys of a line, three times each, US layout, one emulator session):

| | `istanbuldakilerden` | `degerlendirilemeyeceklerinden` |
|---|---|---|
| 0.10.1, just installed | 133 to 153 ms | 129 to 141 ms |
| 0.11.0, just installed | 84 to 94 ms | 103 to 122 ms |
| 0.11.0, installed for an hour | 64 to 69 ms | 68 to 82 ms |

The emulator is several times slower than a phone, and a build is slower right after it is installed. What the numbers say: the names add nothing a finger notices.

**Seen on the way.**
- `istanbuldakilerden` is left as typed by both builds (`istanbuldakiler` is written as `İstanbul'dakiler`). Not looked into.
- `kemal'in` keeps its small letters: the name takes its endings with the front vowels against its last vowel, and a name's chains are read by that vowel. Typed as `kemal'ın` it would get its capital. Other names of this kind (`Bilal`, `Celal`) will do the same.
- `ahmetim` is written as `Ahmet'im`: "I am Ahmet" is an ending of "to be" and takes the mark; the possessive "my Ahmet" is spelled the same.
- Not checked on the emulator: the bar and the space in an app other than the messaging app, and sliding.

