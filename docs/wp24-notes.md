# Package 24 notes: the small fixes (version 0.18.0)

Package 24 was a list of small points left over from packages 16, 17 and 19, with one rule: a fix is kept only if the four recordings show more fixed than broken. Measured that way, none of the listed points about text has a case to fix. What the package holds: two defects of the engine found by reading its code in the night of 2026-12-23/24, which change what the bar prefers and were therefore held out of 0.17.1, and boxes that do not say they are text boxes, which the recordings cannot count. The owner decided all of it on 2026-12-24 (design 7.24); their answers are at the end.

## The listed points, measured

Unit: the four recordings of 2026-12-06 to 2026-12-21, counted by scripts outside the repository; counts only.

| Point | Cases | Verdict |
|---|---|---|
| The Turkish capital on `It`, `Is`, `In` at a sentence start, right after Turkish text | The `i` key gave an automatic capital 8 times (6 words kept): 4 in Turkish sentences written `İ`, 2 in English sentences written `I`. None wrong | Not built. The owner types the English `I` with the `ı` key (46 times), where nothing is decided |
| No capital behind a number and a dot (`3. sırada`) | 0 words behind a number and a dot | Not built. HeliBoard has the rule for German only; taking it over also takes the capital from a sentence that follows one ending in a number |
| `ill` → `I'll` by the word before | `ill` typed once, `id` once | Not built. The rule itself was measured for package 16 on other text: it writes 9 of 10 `I'll` typed as `ill` and wrongly changes 1 real `ill` in 20 |
| A box that declares no type (a contact's name field) gets a bar | Not in the recordings: nothing is recorded where no bar shows | Built at the owner's word, see below |

## What the package holds

Two changes in `PersonalEngine` and one in the keyboard, each with tests that failed before the change.

### Your forms that soften the stem's last letter

The bar puts the forms you wrote before ahead of the list's (`yapacak` typed, your `yapacaklar` first). Those were found by their first letters alone, so a form that changes the last letter of the shorter one was not among them: with `kitabım` written three times and `kitapta` once, `kitap` showed `kitapta` and then the list's forms, and `kitabım` only where the list ranked it. One letter earlier (`kita`) both were found. Now the engine also keeps, for a form of the list, your words that are built on it without beginning with its letters.

- Tests: `aFormThatChangesTheStemsLastLetterIsOneOfTheUsersFormsToo` (was `kitapta, kitaplar`, wanted `kitabım, kitapta`), `theUsersFormsOfAStemAreOrderedByUseWhateverTheirLetters` (was `yapacaklar, yapacağım`, wanted the other order). `aSoftenedFormIsTheUsersFormWhileAWritingOfItIsLeft` covers taking the form back and a keyboard that starts again with the table; it was seen to fail with the index deliberately broken (a form forgotten at the first taking back gave `kitaplar`).
- When it matters: only while the shorter form stands complete in the box: it was tapped, or typed in full (also on the way to another word: `git` on the way to `gitti`, where a softened `gidiyorum` of yours now competes for a place). Someone who types `kitabım` letter by letter never has `kitap` in the box.
- On the recordings: of 380 taps on the bar, none softened the letters typed before it, and none of the 3 longer forms tapped behind a tapped word did. So no case that the change would have helped. Replayed through the engine as it learns from the recordings (732 pairs of a kept word and a shorter form of it): where the word begins with the form, 672 of 673 keep their place and one moves from fifth to fourth, neither visible; where the word softens the form (59 pairs), the word is among the first three 37 times against 35, moves up 5 times and down by one place 3 times, still visible.

### One capital is no spelling

A word of the list written once with a capital, or once in capitals with caps lock, was offered that way from then on, and the engine's fix for a typo of it was the capital form (`YAPACAK` once, then `yaoacak` gave `YAPACAK` in the engine's test). On the emulator the keyboard of 0.17.1 still wrote `yapacak` at the space and showed `YAPACAK` beside it; see "On the emulator". Everything else the keyboard learns from you takes two uses. Now a capital on a word of the list takes two writings too. A word the list does not have keeps the capital of its first writing (`Figma`, `Slackte`).

- Tests: `aPackWordWrittenOnceInCapitalsIsNotWrittenInCapitalsFromThenOn` (was `YAPACAK`, wanted `yapacak`; after the second writing `YAPACAK`); `aPackWordWrittenOnceWithACapitalIsStillKeptAsTypedSmall` (the question "is this word kept as typed" still went by the one capital; found by the review of the branch). `aPackWordWrittenWithACapitalDoesNotHideTheSmallOne` now writes the word twice.
- The price: a name that is also a word of the list (`Deniz`) is offered with its capital from the second writing, not the first.
- On the recordings: `replay.sh` gives the same report line for line with and without both changes.

### Boxes that do not say they are text boxes

An app describes a box to the keyboard with a number. HeliBoard gives a bar, correction and learning only where that number says "text". A box that asks for a capital at each word or for several lines and leaves "text" out got letters and nothing else, and no setting could change it. The owner's report is Google's contact app: the name boxes of a new contact and its notes box.

- The rule (design 7.24): a box that leaves the kind out and says how to write in it is a text box. Left as they were: a box that says nothing at all (an app that wants the keys themselves declares that), a box whose only mark could also be a number password or a time, and a box that asks for no suggestions without naming its kind.
- What the app declares was never seen. The signs of 2026-12-11 (letters with the automatic capital; the recorder's "not text") point to "asks for capitals, leaves the kind out", which the rule covers.
- Tests: `NoTypeBoxTest` (10), two typing tests in `InputLogicTest`, the kinds and two messages in `RecordingTest`. Before the change: a box with only "a capital at each word" got no suggestions, a word did not stay open while typed, a password mark without a kind was not a password box, the recorder said `NOT_TEXT`.
- Not tried on the emulator: it has no Google apps, and its own contact app always said "text". No box of the other kind was found there to type in.
- If the contact app is still empty on the phone: tap the Record key there (the `-recording` file). Its message ends with the number the app declared for the box, for example `kind 0x0` for a box that says nothing at all. A message without a number means a password, no-learning or e-mail box.

### What the review of this change found

A second independent review read the change after it was built.

- **Every restart counted as a new box** (fixed). The keyboard asks "is this the box I had?" by comparing numbers, and compared the app's number with the filled-in one, which never match in exactly the boxes this change touches. So each time such an app restarted its input, the keyboard would have rebuilt itself and forgotten what it knew about the box. Test: `the same box handed over again is the same box`, seen failing first.
- **A number password written without its kind** (fixed). The number that marks a web address in a text box marks a password in a number box. A box declared that way would have been read as a web address box: suggestions, and its keys in a running recording. That mark and the one shared with "a time" are now left alone, and so is a box that asks for no suggestions and names no kind. Tests: `a mark that means a password or a time in another kind of box is left alone`, `a box that asks for no suggestions and names no kind is left alone`, seen failing first.
- **The exception for Google's contact app** (taken out). The draft treated a box that says nothing at all as a text box in that one app. An ordinary Android text box that says nothing at all accepts no keyboard text in the first place, so the exception had nothing to act on.
- **The refusal names the number** (changed). The draft had a second message for a box that says nothing. The number covers that and every other case.
- On the emulator after these fixes (the signed `-recording` build of the next version, which holds this code): in the phone number box of a new contact the Record key answered `Nothing is recorded in this kind of field (kind 0x3).`, nothing was written to the recording, and a line typed in a message box came out as before (`merhaba yaoacak` and a tap on the bar gave `Merhaba yapacak geliyor `). 0 crashes. The 0.18.0 lists above were typed before these fixes and were not typed again.
- Remarks that stand: a digit in such a box is now written as text and no longer sent as a key; the line the recorder writes about a box holds the number the app declared, so it can show a text box without the text kind.

## Checked

On the final code of 0.18.0: the engine's tests (537) and the bench's (304); in the app every test class of Eklemeli's own (`NoTypeBoxTest` 10, `CapitalLetterTest` 13, `FriendlyDefaultsTest` 9, `KeyboardLettersTest` 15, `KeyboardPagesTest` 4, `LanguageReadingTest` 26, `MainLanguageTest` 3, `MarkSpaceTest` 8, `StudyIsOffTest` 3, `SuffixBarTest` 47, `SuffixChainTest` 77, `UpdateKeepsSettingsTest` 4, `VibrationAfterDoNotDisturbTest` 4, and the recorder's eight classes, 224 tests) and `InputLogicTest` (300, with HeliBoard's own `insertLetterIntoWordHangulFails` as the one failure it has always had).

An independent review of the two engine changes (in the night, before the owner's answers) found no defect in the index (every path that removes a word was read) and two test points, both taken up. Its remarks that stand: a softened form also competes while typing through a complete shorter form (`git` on the way to `gitti`), and one caps-lock writing of a word the list does not have (`SLACKTE`) still sticks, which is the exception as built.

## On the emulator

Android 15, the signed normal APKs of 0.17.1 and of 0.18.0, each on a cleared package with Turkish, English and Swedish, the same lines typed key by key.

| Typed | 0.17.1 | 0.18.0 |
|---|---|---|
| `kitabım` three times, `kitapta` once, then `kitap` | bar: `Kitabı`, `Kitapta` (middle), `Kitaplar` | bar: `Kitapta`, `Kitabım` (middle), `Kitabı` |
| `YAPACAK` once with shift, then `yaoacak` | bar: `yaoacak`, `yapacak` (middle, written at the space), `YAPACAK` | bar: `yaoacak`, `yapacak` (middle, written at the space), `yapacağım` |
| the same line a second time | | bar: `yaoacak`, `yapacak` (middle, written), `YAPACAK` |

- The middle place is the bar's first. So `kitabım` leads behind `kitap`, and one writing in capitals no longer puts `YAPACAK` on the bar; the second does.
- A single capital by shift (`ben Yapacak`, then `yaoacak`) wrote `yapacak` on 0.17.1 already.
- The three short lists of the night of 0.17.1, typed on both: the 12 lines with marks and the 16 lines of the language list come out the same letter for letter; of the 8 lines of taps, 2 differ only in which form stood at the tapped place (`Geldi` in one run, `Geliyor` in the other), as the bar learns from the taps before; the spaces are the same. No crash in the log.
- No box without a kind exists on the emulator, so that change was not typed there.
- `.github/check-apks.sh` passes for the signed pair: no recorder in the normal APK, the same certificate, version code 30.

## The owner's answers (2026-12-24)

1. The softened forms: keep.
2. One capital: two writings for a word of the list, as built.
3. `I'll` by the word before: dropped until more recordings exist. Two remarks for that day: SwiftKey always writes `I'll` for `ill` and that has never annoyed them; and an `ill` left in a recording may be one they were too lazy to fix, so a count has to read the words around it.
4. Boxes that declare no type: "I want to try it": built, see above.
