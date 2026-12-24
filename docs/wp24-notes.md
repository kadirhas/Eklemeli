# Package 24 notes: the small fixes (not approved, not released)

Written in the night of 2026-12-23/24 on a local branch. Package 24 was a list of small points left over from packages 16, 17 and 19, with one rule: a fix is kept only if the four recordings show more fixed than broken. Measured that way, none of the listed points has a case to fix. What the branch holds instead are two defects of the engine found by reading its code the same night, which change what the bar prefers and were therefore held out of 0.17.1. Nothing here is decided: every point ends in a question for the owner.

## The listed points, measured

Unit: the four recordings of 2026-12-06 to 2026-12-21, counted by scripts outside the repository; counts only.

| Point | Cases | Verdict |
|---|---|---|
| The Turkish capital on `It`, `Is`, `In` at a sentence start, right after Turkish text | The `i` key gave an automatic capital 8 times (6 words kept): 4 in Turkish sentences written `İ`, 2 in English sentences written `I`. None wrong | Not built. The owner types the English `I` with the `ı` key (46 times), where nothing is decided |
| No capital behind a number and a dot (`3. sırada`) | 0 words behind a number and a dot | Not built. HeliBoard has the rule for German only; taking it over also takes the capital from a sentence that follows one ending in a number |
| `ill` → `I'll` by the word before | `ill` typed once, `id` once | Not built. The rule itself was measured for package 16 on other text: it writes 9 of 10 `I'll` typed as `ill` and wrongly changes 1 real `ill` in 20 |
| A box that declares no type (a contact's name field) gets a bar | Not in the recordings: nothing is recorded where no bar shows | A question. An app that wants raw keys declares no type either, and a bar there can break it |

## What the branch holds

Two changes in `PersonalEngine`, each with tests that failed before the change.

### Your forms that soften the stem's last letter

The bar puts the forms you wrote before ahead of the list's (`yapacak` typed, your `yapacaklar` first). Those were found by their first letters alone, so a form that changes the last letter of the shorter one was not among them: with `kitabım` written three times and `kitapta` once, `kitap` showed `kitapta` and then the list's forms, and `kitabım` only where the list ranked it. One letter earlier (`kita`) both were found. Now the engine also keeps, for a form of the list, your words that are built on it without beginning with its letters.

- Tests: `aFormThatChangesTheStemsLastLetterIsOneOfTheUsersFormsToo` (was `kitapta, kitaplar`, wanted `kitabım, kitapta`), `theUsersFormsOfAStemAreOrderedByUseWhateverTheirLetters` (was `yapacaklar, yapacağım`, wanted the other order). `aSoftenedFormIsTheUsersFormWhileAWritingOfItIsLeft` covers taking the form back and a keyboard that starts again with the table; it was seen to fail with the index deliberately broken (a form forgotten at the first taking back gave `kitaplar`).
- When it matters: only while the shorter form stands complete in the box: it was tapped, or typed in full (also on the way to another word: `git` on the way to `gitti`, where a softened `gidiyorum` of yours now competes for a place). Someone who types `kitabım` letter by letter never has `kitap` in the box.
- On the recordings: of 380 taps on the bar, none softened the letters typed before it, and none of the 3 longer forms tapped behind a tapped word did. So no case that the change would have helped. Replayed through the engine as it learns from the recordings (732 pairs of a kept word and a shorter form of it): where the word begins with the form, 672 of 673 keep their place and one moves from fifth to fourth, neither visible; where the word softens the form (59 pairs), the word is among the first three 37 times against 35, moves up 5 times and down by one place 3 times, still visible.

### One capital is no spelling

A word of the list written once with a capital, or once in capitals with caps lock, was offered that way from then on, and a typo was corrected to it (`YAPACAK` once, then `yaoacak` gave `YAPACAK`). Everything else the keyboard learns from you takes two uses. Now a capital on a word of the list takes two writings too. A word the list does not have keeps the capital of its first writing (`Figma`, `Slackte`).

- Tests: `aPackWordWrittenOnceInCapitalsIsNotWrittenInCapitalsFromThenOn` (was `YAPACAK`, wanted `yapacak`; after the second writing `YAPACAK`); `aPackWordWrittenOnceWithACapitalIsStillKeptAsTypedSmall` (the question "is this word kept as typed" still went by the one capital; found by the review of the branch). `aPackWordWrittenWithACapitalDoesNotHideTheSmallOne` now writes the word twice.
- The price: a name that is also a word of the list (`Deniz`) is offered with its capital from the second writing, not the first.
- On the recordings: `replay.sh` gives the same report line for line with and without both changes.

## Checked

The engine's tests (537) and the bench's (304); in the app `SuffixChainTest` (77), `SuffixBarTest` (47) and `InputLogicTest` (298, with HeliBoard's own `insertLetterIntoWordHangulFails`). Not typed on the emulator and not built as an APK: the branch carries no version. An independent review of the branch found no defect in the index (every path that removes a word was read) and the two test points above, both taken up; it also notes that one caps-lock writing of a word the list does not have (`SLACKTE`) still sticks, which is the exception as built.

## Questions for the owner

1. The softened forms: keep (it is how the bar is described to work, and the recordings show no harm), or leave out for lack of a case?
2. One capital: two writings for a word of the list as built, or keep the first writing (a name like `Deniz` right away, at the price of one caps-lock word sticking)?
3. `I'll` by the word before: build it as a small package although `ill` was typed once in four recordings?
4. A bar in boxes that declare no type: try it on the phone in the contact app, or leave it?
