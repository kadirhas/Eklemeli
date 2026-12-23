# Work package 16 notes: the sentence's language

Design: section 7.22 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-23-wp16-sentence-language.md`. Version 0.16.0 (code 27).

## What was built

- **The rule** (`SentenceLanguage`, plain Kotlin in the engine module, so that the bench and the keyboard run the same lines): a number per language from 0 to 6, all 1 at first. A written word gains 1 for the languages in which its count is within 30 points of its highest count; a language that has it with a lower count loses 1, a language that lacks it loses 2. A word no language has changes nothing. The sentence's language is the one with the highest number; a tie goes to the language that last gained alone, and if that one is not among the highest, to the first in the keyboard's order. Before the first word of a sentence, numbers above 3 fall to 3. The numbers are kept per app, for the last 200 apps, and go to a text and back.
- **The pack's counts on the dictionaries' scale** (`PackScale`): `222 + ln(count / the pack's highest count) / ln(1.07)`, between 1 and 255. A word the pack reads or the user taught, but does not count, is 60.
- **The bench** (`suffix-engine/language.sh`): the rule run over the written words of recordings, against the reading that was recorded and against hindsight; counts only.
- **The keyboard** (`LanguageReading` between the rule and HeliBoard's dictionaries): HeliBoard's own counter of languages (`DictionaryFacilitatorImpl`) now reads its numbers from the rule, so everything that asked that counter follows it without a change of its own: the weight of a language's suggestions, the correction between two languages (`I`, `I'm`), the typing history that learns a word, the "clearly preferred" language, and Eklemeli's question whether the sentence is in the pack's language. Each language is asked for the word as written, in small letters by its own rules, and with a first capital. A language whose main dictionary is not there counts a word its other dictionaries have as 100.
- **Each app.** When a text box opens, the keyboard tells the rule the app's name (`LatinIME.onStartInputView`). The numbers are written to the keyboard's settings (`eklemeli_language_per_app`: app names with a number per language, no text) when the app changes and when the keyboard hides. Nothing is written in incognito mode, in a box that asks for no learning (a private browser tab, a password) or with "Personalized suggestions" off; switching "Personalized suggestions" off deletes what was written, and numbers stored for another list of languages are dropped. The reading itself still follows the typing in such a box, and from one such box to the next in the same app; the first box of that app that is kept again starts from what the app had stored.
- **Fill words** (`SuffixChain.belongsToSentence`): a word that several languages have counts only for those in which it is within the same 30 points of its highest count.
- **The recording** writes `lang` and `numbers` on every word line: the reading while the word was typed. The reader and the bench read recordings of 0.7.0 to 0.16.0, and the bench's report says for a file of 0.16.0 how often the keyboard's own reading is the hindsight language.
- **A keyboard with one language** has no reading: nothing is counted and nothing is stored.

## The bench on the four recordings

**The result: the proof of 7.22 is reached.** With the real pack and the dictionaries that ship, the new reading takes a word for the wrong side of "Turkish or another language" 25 times where the keyboard as recorded did so 143 times, of 3,101 words. On each half of the stays alone: 18 against 76, and 7 against 67. Turkish words read as another language: 8 against 50.

**What is counted.** The four recordings of 2026-12-06, 2026-12-10, 2026-12-15 and 2026-12-21: 101 stays in an app, 3,755 word lines. One unit is one word the owner kept (letters, not taken back by a backspace): 3,164. Of these, 3,101 have the keyboard's own reading on record ("the pack's language or not", from the word's first `engine` line); the two counts of wrong words are of those 3,101. "The right one of the languages" is of all 3,164 and can only be said for the new reading, because a recording before 0.16.0 does not say which other language the keyboard had. The language a word was really written in is taken with hindsight (7.22, "Hindsight on the bench"): Turkish 1,472, English 1,537, Swedish 155. The reading runs over every word line in its order, the words taken back too, and over all stays, because its numbers carry from one stay to the next; a half is the even or the odd stays.

**Today's count lies where 7.22 expected it:** 143 words read wrong (4.6%), inside 110 to 170; the design's own count, with another hindsight, was 139.

Run with `suffix-engine/language.sh <the four recordings>`, and the same with `--half 0` and `--half 1`.

| Words | Kept | With a recorded reading | Read wrong today | Read wrong by the rule | The right one of three languages |
|---|---|---|---|---|---|
| All | 3,164 | 3,101 | 143 (4.6%) | 25 (0.8%) | 3,132 of 3,164 (99.0%) |
| Turkish | 1,472 | 1,447 | 50 (3.5%) | 8 (0.6%) | 1,464 of 1,472 (99.5%) |
| English | 1,537 | 1,502 | 85 (5.7%) | 16 (1.1%) | 1,515 of 1,537 (98.6%) |
| Swedish | 155 | 152 | 8 (5.3%) | 1 (0.7%) | 153 of 155 (98.7%) |
| The first four words of a stay | 373 | 368 | 56 (15.2%) | 18 (4.9%) | 352 of 373 (94.4%) |
| Later words | 2,791 | 2,733 | 87 (3.2%) | 7 (0.3%) | 2,780 of 2,791 (99.6%) |
| All, even stays | 1,577 | 1,550 | 76 (4.9%) | 18 (1.2%) | 1,556 of 1,577 (98.7%) |
| All, odd stays | 1,587 | 1,551 | 67 (4.3%) | 7 (0.5%) | 1,576 of 1,587 (99.3%) |
| Turkish, even stays | 510 | 503 | 16 (3.2%) | 8 (1.6%) | 502 of 510 (98.4%) |
| Turkish, odd stays | 962 | 944 | 34 (3.6%) | 0 (0.0%) | 962 of 962 (100.0%) |

**The switches of the reading** (words read wrong of 3,101; the right one of three languages of 3,164):

| Reading | Read wrong, all stays | Even stays | Odd stays | Turkish read as another | First four words of a stay / later | The right one of three |
|---|---|---|---|---|---|---|
| **As built: within 30 points, numbers up to 6, a sentence starts with at most 3, a memory per app** | **25** | **18** | **7** | **8** | **18 / 7** | **3,132** |
| No fall at the start of a sentence | 30 | 23 | 7 | 10 | 25 / 5 | 3,132 |
| A sentence starts with at most 2 (7.22's first value) | 35 | 23 | 12 | 12 | 19 / 16 | 3,118 |
| A sentence starts with at most 4 | 28 | 22 | 6 | 11 | 23 / 5 | 3,134 |
| One memory for all apps | 66 | 38 | 28 | 26 | 58 / 8 | 3,078 |

The memory per app is worth 41 words, nearly all of them among the first four words of a stay.

**The fall at the start of a sentence is to 3, not to 7.22's 2.** The bench was first run with 2, and the keyboard was built and typed with it. On the emulator, behind a full stop, `Bugün meeting var mı` then had `var` typed under English: the fall leaves Turkish at 2, `Bugün` lifts it to 3, `meeting`, which the Turkish list lacks, takes 2 away, English stands at 1 too, and the tie goes to the language that last gained alone. That is the anti-goal of 7.22, in every sentence whose second word is a word of another language. `Okay ben de geliyorum` came out as `Okay Ben de geliyorum` for the same reason. With 3 the Turkish number is one higher at that moment and the sentence stays Turkish, while a sentence that begins with a word Turkish lacks (`jag`, `maybe`, `the`) still turns at its second word, since 3 less 2 is level with the 1 the other language gained. Set on the even stays among "no fall", 2, 3 and 4: 3 has the fewest (18), and on the odd stays it reads 7 against 12 for the fall to 2. What 3 costs against 2: a sentence in another language whose first word Turkish has as a rarer word (`okay`) is followed from its third word. A fall to 4 would not turn at the second word any more (`jag` would leave Turkish at 2 against 1).

**The values.** 7.22 named 30 points and a highest number of 4, "to be set on the bench". Set on the even stays alone, among 20, 30 and 40 points by a highest number of 3, 4 and 6, then read on the odd stays. The table is with the fall to 3 (with a highest number of 3 that is no fall at all); with the fall to 2, where the values were first set, the same cell had the fewest.

| Points / highest number | Even stays: read wrong | Odd stays | All stays | All: Turkish read as another |
|---|---|---|---|---|
| 20 / 3 | 46 | 38 | 84 | 33 |
| 20 / 4 | 21 | 13 | 34 | 14 |
| 20 / 6 | 18 | 8 | 26 | 9 |
| 30 / 3 | 46 | 34 | 80 | 28 |
| 30 / 4 | 21 | 9 | 30 | 10 |
| **30 / 6** | **18** | **7** | **25** | **8** |
| 40 / 3 | 51 | 34 | 85 | 28 |
| 40 / 4 | 22 | 9 | 31 | 10 |
| 40 / 6 | 19 | 7 | 26 | 8 |

The fewest on the even stays are 18, for 20 / 6 and 30 / 6; of the two the one with 7.22's 30 points is taken. So the highest number is **6**, not 4. The difference to 30 / 4 is 5 words in 3,101: the choice follows the rule set beforehand and says little by itself. A highest number of 3 is clearly worse. A highest number of 8 was looked at once, outside the values agreed on and with the fall still at 2: 33 words on all stays where 6 had 35. It is not taken: these recordings hold almost no change of language inside a stay, so they reward any reading that holds on to a language longer, and what a higher number costs (a language that is followed later in the middle of a sentence) is what they cannot show.

**`i` and `im` in English sentences** (every word line, the ones taken back too; the keyboard's own correction is not replayed, so this says how often it could have written `I` and `I'm`, not how often it did). A small `i` was typed 59 times: all 59 while the new reading stood on English; as recorded, 56 were typed while the keyboard read "not Turkish", which may have been English or Swedish. `im`, with a capital too, was typed 15 times: 12 while the new reading stood on English; as recorded, 11 while the keyboard read "not Turkish".

**What the bench cannot say.** Its numbers come from the recordings the rule was designed on, so they flatter it; a new recording is the first independent look. The typing between two recorded stays is not in the file: the bench lets an app start with the numbers of its last recorded stay, the phone will have those of the last typing in that app. A word behind a moved cursor is taken for the start of a sentence; the keyboard reads the text in front of the cursor instead.

**The other two reports did not move.** `replay.sh` and `next.sh` on the four recordings print what they printed before the package, the times per answer aside: neither asks for the sentence's language anew, both read it from the recording.

## On the emulator

Android 15, Turkish layout with English (US) and Swedish, number row shown, the SMS app. 0.15.0 and 0.16.0, each from a clean install with no typing history, the same keys in the same order. The lines are in `suffix-engine/emulator/language-list.txt`; all text is made up. The `-recording` builds give the language each word was typed under (0.16.0 writes it with the word, for 0.15.0 it is the language of the word's last bar), the debug builds show the numbers on the space bar. The helpers, runs and pictures are kept outside the repository.

**The language each word was typed under.** In brackets: what the keyboard took the sentence for before it saw that word. Every line was typed into an empty box, after the line above it.

Words of another language behind three Turkish words, no full stop:

```
0.15.0
Bugün[tr] hava[tr] güzel[tr] jag[tr] har[tr] katt[tr] i[sv] kött[sv]
Bugün[sv] hava[sv] güzel[sv] jag[tr] ar[sv] trott[sv]
Bugün[sv] hava[sv] güzel[sv] maybe[tr] i[tr] should[en] go[en]
Bugün[en] hava[tr] güzel[tr] the[tr] meeting[tr] is[en] on[en] Monday[en]
Bugün[en] hava[en] güzel[tr] bugün[tr] meeting[tr] var[tr] mı[tr]
Bugün[tr] hava[tr] güzel[tr] okay[tr] ben[tr] de[tr] geliyorum[tr]
Bugün[tr] hava[tr] güzel[tr] ok[tr] im[tr] coming[tr]

0.16.0
Bugün[tr] hava[tr] güzel[tr] jag[tr] har[tr] katt[tr] i[sv] kött[sv]
Bugün[sv] hava[tr] güzel[tr] jag[tr] ar[sv] trott[sv]
Bugün[sv] hava[tr] güzel[tr] maybe[tr] I[en] should[en] go[en]
Bugün[en] hava[tr] güzel[tr] the[tr] meeting[en] is[en] on[en] Monday[en]
Bugün[en] hava[tr] güzel[tr] bugün[tr] meeting[tr] var[tr] mı[tr]
Bugün[tr] hava[tr] güzel[tr] okay[tr] ben[tr] de[tr] geliyorum[tr]
Bugün[tr] hava[tr] güzel[tr] ok[tr] im[tr] coming[tr]
```

The same behind a full stop, so that the other language starts a sentence:

```
0.15.0
Bugün[tr] hava[tr] güzel[tr] Jag[tr] har[tr] katt[tr] i[sv] kött[sv]
Bugün[sv] hava[sv] güzel[sv] Jag[tr] ar[tr] trott[tr]
Bugün[sv] hava[tr] güzel[tr] Maybe[tr] i[tr] should[en] go[en]
Bugün[en] hava[tr] güzel[tr] The[tr] meeting[tr] is[en] on[en] Monday[en]
Bugün[en] hava[en] güzel[tr] Okay[tr] ben[tr] de[tr] geliyorum[tr]
Bugün[tr] hava[tr] güzel[tr] Ok[tr] im[tr] coming[tr]

0.16.0
Bugün[tr] hava[tr] güzel[tr] Jag[tr] har[sv] katt[sv] i[sv] kött[sv]
Bugün[sv] hava[tr] güzel[tr] Jag[tr] ar[sv] trott[sv]
Bugün[sv] hava[tr] güzel[tr] Maybe[tr] I[en] should[en] go[en]
Bugün[en] hava[tr] güzel[tr] The[tr] meeting[en] is[en] on[en] Monday[en]
Bugün[en] hava[tr] güzel[tr] Okay[tr] ben[tr] de[tr] geliyorum[tr]
Bugün[tr] hava[tr] güzel[tr] Ok[tr] im[tr] coming[tr]
Bugün[tr] hava[tr] güzel[tr] Bugün[tr] meeting[tr] var[tr] mı[tr]
Bugün[tr] hava[tr] güzel[tr] Meeting[tr] bugün[en] var[tr] mı[tr]
```

- **Words typed under a language that was not theirs** (my reading of the made-up lines; `meeting` and `okay` inside a Turkish sentence count as Turkish): without the full stop 20 of 49 in 0.15.0 and 13 in 0.16.0; behind the full stop 20 of 42 and 11. The first word of a sentence in another language is one of them in both versions, and so is the first Turkish word of the next line (the box is new, the language is the last line's).
- **Going back is faster too.** After a Swedish or English line, 0.15.0 typed up to all three Turkish words of the next line under that language; 0.16.0 only the first.
- **Without a full stop, behind a few Turkish words, `jag har katt` was Turkish in both versions.** The three Turkish words had taken the Turkish number to 6; `jag`, which the Turkish list lacks, and `har`, which it has as a rarer word, take it to 3 against 2 for Swedish. Behind a full stop, where the fall applies, 0.16.0 turns at `har`.
- **The two last lines of the full-stop list** were typed on 0.15.0 in a run of their own: all eight words Turkish. In 0.16.0 `Bugün meeting var mı` is Turkish throughout. `Meeting bugün var mı`, with the English word first, has `bugün` typed under English: the price of turning at the second word, the same as for `jag har`.
- **What was written.** Every line wrote the same text in both versions but two: `maybe i should go` and `Maybe i should go` in 0.15.0, `maybe I should go` and `Maybe I should go` in 0.16.0. `Monday` got its capital in both.
- **`jag ar trott` wrote `ar` and `trott` in both versions.** With the sentence read as Swedish, 0.16.0's bar for `ar` was `ar · are · area` (0.15.0, read as Turkish: `ar · artık · arkadaş`), and for `trott` it offered `trött` without writing it. `är` is not offered: `ar` is a word of the Swedish list. Reported as 7.22 asks, not judged.
- **`ok im coming` stayed `im` in both,** read as Turkish to its last word: `ok` and `im` are common words of the Turkish list, as 7.22 expected.

**Two apps** (debug builds; the numbers are Turkish, English, Swedish as the space bar shows them, the three words are the bar before a letter):

| Step | 0.15.0 | 0.16.0 |
|---|---|---|
| 1. SMS app: `The meeting is on Monday ` typed | 0, 6, 0 | 0, 6, 0 |
| 2. The browser's box, for the first time | 0, 6, 0: you · I · what | 1, 1, 1: you · I · what (level: the tie goes as in the app just left) |
| then `bugün hava çok güzel ` typed | 4, 0, 0: değil · bir · ve | 5, 0, 0: değil · bir · ve |
| 3. The SMS app again | 4, 0, 0: Evet · Bu · Ne | 0, 6, 0: You · I · What |
| then `maybe i ` typed | wrote `Maybe i ` | wrote `Maybe I ` |
| 4. The browser again | 0, 2, 1: you · I · what | 5, 0, 0: evet · bu · ne |
| then `ben ` typed | 1, 0, 2: är · och · i | 4, 0, 0: bir · de · sadece |
| 5. The keyboard stopped (`am force-stop`), then the SMS app | 1, 1, 1: Evet · Bu · Ne | 0, 5, 1: You · I · What |
| 6. The keyboard stopped again, then the browser | 1, 1, 1: an empty bar | 5, 0, 0: evet · bu · ne |
| 7. A private tab: eight Swedish words typed | | the stored text is as before: the browser 4, 0, 0 and the SMS app 0, 5, 1 |
| 8. The SMS app | 0, 0, 10: Det · Jag · Du | 0, 5, 1: You · I · What |
| 9. A normal tab of the browser | 0, 0, 10: det · jag · du | 4, 0, 0: evet · bu · ne |
| then `ben ` typed | 1, 0, 11: är · och · i | 4, 0, 0: bir · de · sadece |

- In 0.15.0 the language goes with the user from app to app, and the Swedish of the private tab stands at 10 in the SMS app afterwards. In 0.16.0 each app opens as it was left, after a stop of the keyboard too, and the private tab leaves no trace.
- **Seen in step 6:** the browser came back with 5, 0, 0, not with the 4, 0, 0 it had after `ben`. The numbers are written when the app changes and when the keyboard hides; the keyboard was stopped while it was showing, so the last word was not written. On a phone that is a keyboard killed in mid-typing.
- The private tab blocks screenshots, so its step is read from the stored text, not from a picture.

**Fill words.** `is` and `on` typed eight times each in two English sentences, so that they are among the most used words. The bar behind a number, where no table has a guess:

| Sentence | 0.15.0 | 0.16.0 |
|---|---|---|
| `Bugün hava çok güzel 12 ` | on · is · bir | bu · bir · ne |
| `The weather is good today 12 ` | on · is | on · is |
| `Yarın okula gidiyorum 12 ` | on · is · bir | bu · bir · ne |

**Turkish alone.** The first list on a keyboard with only Turkish: every line wrote the same text in both versions (`maybe i should go`, `monday`, and `kart` for `katt`). 0.16.0's recording has no `lang` and no `numbers` on its 52 word lines. Of 342 bars and words, one bar differed in its first three places: behind the second `meeting`, 0.15.0 showed `is`, a pair HeliBoard had learned from the line before. An earlier build of 0.16.0, the same in everything a keyboard with one language runs, showed it too: it comes and goes from run to run.

**What was typed on which build.** The lists and the two-apps steps above were typed twice on 0.16.0, first with the fall to 2 and then with the fall to 3; what is written here is the second. After that the review's fix went in ("The review of the branch" below) and the three APKs were built again. On that final build the full-stop list and the two-apps steps were typed once more: every word has the text, the language and the numbers of the run before (59 word lines), and every step of the two apps the same bar and numbers, the stored text after the private tab included. The fix itself was typed with "Force incognito mode" on, in the SMS app: after `The meeting is on Monday ` the numbers stood at 0, 6, 0; with the box closed and opened again the build from before the fix showed 1, 1, 1 and the final build 0, 6, 0, and after `Maybe I ` and the box opened once more 1, 1, 1 against 0, 5, 1. Nothing but the list of languages was stored. Not typed again on the final build: the first list, the fill words and Turkish alone, which the fix does not reach. The signed release APK was built and checked (`.github/check-apks.sh`: no recorder in the normal APK, the same certificate, version code 27) and not typed on by itself: the recording build is the same code with the recorder added.

## What is not built

- **`I'll` for `ill` and `I'd` for `id`** by the word before (7.22, non-goals).
- **Swedish letters from plain typing.** `jag ar` stays `ar`.
- **A setting,** and anything on the keyboard that shows the language (the debug build's space bar aside).
- **A language per chat or per text box,** and the language an app asks for.

## Seen and left

- **The first word of a sentence in another language** is typed under the old one, and the word after an English first word of a Turkish sentence (`Meeting bugün`) under English.
- **A word the old language has as a rarer word** (`okay` in the Turkish list) as the first word of a sentence in another language: the second word is still typed under the old one.
- **`ok im coming`** after Turkish text is not helped.
- **HeliBoard's settings backup carries the stored text** (app names with a number per language): it lies with the other settings.
- **A keyboard stopped while it shows** loses the numbers since it last hid or changed app (above).
- **With "Personalized suggestions" off, or "Force incognito mode" on,** nothing is kept, so each app starts with all languages level and the tie of the app before; inside an app the reading goes on from box to box. 0.15.0 carried its numbers from app to app.
- **An English word written with the Turkish capital** (`İs`, `İt`, `İn`: the capital the keyboard writes at the start of a sentence it still reads as Turkish, for a word both languages have) is asked of English as `İs` and never as `is`, so it counts for Turkish. An English sentence that begins so after Turkish text is followed from about its fourth word, as in 0.15.0. The review of the branch found it; the cause is the capital, which this package does not touch.
- **A word the user taught as a stem** (`slack`) that is also a common word of another language is a fill word in that language's sentences only.
- **The bench and the keyboard differ behind a moved cursor:** the bench takes such a word for the start of a sentence, the keyboard reads the text in front of the cursor.
- **The Turkish section of the README** does not name this version's change.

## The review of the branch

One independent review of the whole branch, after the record was written. No critical finding. What it found and what was done:

- **Fixed: a box that asks for no learning, after another such box of the same app, threw the reading away.** Every box of a private tab started again from the numbers stored for the browser, whatever had just been typed, and with "Force incognito mode" on or "Personalized suggestions" off every box started over; 7.22 says the reading still follows the typing there. Now the reading goes on from one such box to the next, and only the first box that is kept again (the normal tab after the private one) goes back to what the app had stored. Clearing the typing history no longer sets the open numbers back, and what was typed before it is not written afterwards: before the fix the name of the app that was open could be written once more. Tests in `SentenceLanguageTest` and `LanguageReadingTest`, each seen failing first; the bench's report is byte for byte what it was.
- **Not fixed, the builder's call: the Turkish capital on an English word** ("Seen and left" above).
- **For the owner: the highest number, 6 or 4.** The reviewer would not take 6 on a difference of 5 words: with 6, `jag har katt` in the middle of a text, behind Turkish words and without a full stop, is read no faster than in 0.15.0 (the first table above); with 4, `katt` would already be Swedish.
- **Left as they are, small:** the spell checker's own dictionaries read the same stored text and, with two layouts of different language lists, can write an empty memory over it; two layouts with different language lists drop each other's numbers at every switch; numbers since the last save are lost when the list of languages changes; two locales of one language (English US beside UK) never "gain alone", so a level tie goes back to the first language; a word of British English only is no fill word under English (US); a language with only an emoji dictionary counts as having a main dictionary; a contact's name or a word of the personal dictionary, which no list counts, shows as a fill word in sentences of every language; the stored text has no version mark.
- **Tests the section asked for and the branch lacks:** `SuggestTest` shows the weight of a language's suggestions and the preferred language following the reading; the correction between two languages, the history that learns a word and the "clearly preferred" language are covered by the emulator's `I` only.

## What is open

- The owner's phone test, and a new recording as the first independent look: 0.16.0 writes the keyboard's reading with every word, and the bench's report then says how often it is the hindsight language.
- The values are the builder's: 30 points, the highest number 6 (5 words better than 4 on these recordings), the fall to 3 (7.22 said 2).
