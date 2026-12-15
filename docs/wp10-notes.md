# Work package 10 notes: a comma or a dot sits behind the word

Date: 2026-12-09. Design: section 7.15 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-08-wp10-punctuation.md`. Version 0.10.0, version code 15.

Everything here is for HeliBoard's setting "Autospace after punctuation" (Settings, Text correction) switched on. It was off unless the user switched it on; since 0.11.2 (package 17, `docs/wp17-notes.md`) it is on unless the user switched it off.

## In short

- **The nine rows of the design table come out as designed:** nine of nine with 0.10.0, four of nine with 0.9.0. `Gelirken ` and a comma give `Gelirken, ` on the screen at once, also after a word tapped from the bar.
- **Of a list of 49 short lines typed on the emulator, 0.10.0 writes 49 as the list expects and 0.9.0 writes 21.** The two builds differ on 28 lines; every one is in the table below.
- **With the setting off, none of the 49 lines differs** between 0.9.0 and 0.10.0.
- **Two things were put to the owner, who confirmed both on 2026-12-09** ("For the owner", below): a field that shows no suggestions is left as in 0.9.0, and a sign such as `*` typed right behind the keyboard's space stays behind it (`*Not: *`).
- **The emulator found one fault that no test had shown,** fixed with a test: after a `?` typed on the page of symbols, the letters came back small, so the next word had no capital. 0.9.0 does the same.
- **The review found three more,** all fixed with a test that failed first; one of them could delete a character of the text, with a second setting of HeliBoard's switched on.
- **The recording says what happened to such a space,** and the reader and the replay on the PC read a recording made on the emulator with this build. Their reports of the owner's recording are what they were before the package.
- **Nobody has typed with it on a phone.** The emulator's taps land in the middle of the keys, one at a time.

## For the owner

**Decided on 2026-12-09.** Point 1 stays as built: the space in such fields is an annoyance in SwiftKey that this keyboard should avoid. Point 2 stays as built: the space behind `Not:` is welcome; `: -)` for `:-)` is the annoying side of it. A smiley with a nose gets no rule of its own: the owner types it rarely, and the more common use of a `-` behind a colon should be the one that needs no extra key.

1. **A field that shows no suggestions gets no space from the new rules** (user names, file names, code fields, many search fields). The first build wrote it there, and `rapor.pdf` came out as `rapor. pdf`, where 0.9.0 wrote `rapor.pdf`: HeliBoard's remembered space was only ever armed behind a word that was being typed, and such a field has none. The builder's call is to leave these fields as they were. The cost: in the search of the system settings, `gelirken,` gets no space and `gelirken ,` keeps its space in front, as in 0.9.0. Giving such fields the space too is one line.
2. **A sign typed right behind the keyboard's space stays behind it.** Five lines of the list show both sides:

   | Keys | 0.9.0 | 0.10.0 |
   |---|---|---|
   | `*not:*` | `*not:*` | `*not: *` |
   | `tamam:-)` | `Tamam:-)` | `Tamam: -)` |
   | `'geldim.'` | `'Geldim.'` | `'Geldim. '` |
   | `tamam.*önemli*` | `Tamam.*önemli*` | `Tamam. *önemli*` |
   | `dedi_ki,'gel'` | `Dedi ki,'gel'` | `Dedi ki, 'gel'` |

   A `*`, `_`, `'` or `-` opens something as often as it closes it. 0.9.0 was right where it closes and wrong where it opens; 0.10.0 is the other way round, and its space is on the screen, where one backspace deletes it. Bold in a chat app (`*Not:*`) therefore needs a backspace before the closing sign when the text inside ends with a mark. A rule that tells the two apart, as the one for `"` does by counting, is not built: it is a decision about what the keyboard should guess.

## What the keyboard does now

- **The rules are a table of their own** (`MarkSpace`, no Android code): asked with the key, the text before the cursor, the character behind it and whether the cursor is right behind the keyboard's own space, it answers whether a space is taken away, whether the key is written, whether a space is written and what state is left. `MarkSpaceTest` holds the rows.
- **`InputLogic.handleSeparatorEvent` asks it** once the word before the mark is written, and only where the setting is on, the field takes automatic spaces and suggestions, the language writes spaces and nothing is selected. It then takes the space away (if the answer says so), writes the key as HeliBoard does, and writes the space behind it. HeliBoard's own swap for a mark tapped from the bar, its remembered space and this keyboard's automatic space after a tapped form stay; where the table writes a space the remembered one is not armed as well.
- **"Right behind the keyboard's space" is a sixth space state** (`SpaceState.AFTER_MARK`). It ends where HeliBoard's states end: at a letter, a backspace, a moved cursor, a new field. Where it outlives its moment (a word tapped from HeliBoard's suggestions with "autospace after suggestion" off), it does nothing, because the rules also need the text to end with the space.
- **A correction made by the mark** keeps the space as part of what was written, so that one backspace puts the typed letters back with the mark and its space (`revertCommit`). The word whose mark got the space is remembered as such; a separator that ends with a space for another reason is not taken for it.
- **Shift** pressed right behind the keyboard's space deletes it where HeliBoard's setting "shift removes autospace" is on, as it drops the remembered space today, and takes it from the correction's separator too.
- **Coming back from the page of symbols,** letters that were left small are asked for the capital again (`KeyboardState.loadLayout`; found on the emulator, below).
- **The recording** has a new line `space` with `written`, `moved`, `taken` or `kept`. The reader and the replay know it; a word ended by a mark with its space is read like one ended by a space.

## Tests

| Where | What | Tests |
|---|---|---|
| `MarkSpaceTest` | the rules as a table | 8 |
| `InputLogicTest`, section "package 10" | every goal from the key to the text field, the rows with the setting off, the recording, what the review found | 36 (the class has 200; one fails as before, HeliBoard's own Hangul test) |
| `KeyboardStateTest` | the letters shown when the page of symbols is left | 5 |
| `RecordingTest` | the new line, and what a backspace takes back with it | 3 (and the new line in `RecordingLinesTest`'s table of every kind of line) |
| the bench (`suffix-engine/cli`) | the new line is read, and a word ended by a mark with its space | 176 in all, 2 new |
| `test_type_marks.py` | the script that types the list | 11 |

Every app test class was run one at a time on the final code, and the bench's tests after them. All pass except the seven of HeliBoard's own that fail in every version and that the notes of packages 4, 5 and 9 list: `insertLetterIntoWordHangulFails`, `firstGraphemeFails`, `lastGraphemeFails`, `detectEmojiAtStartFails` and three of `XLinkTest`, which fetch web pages.

Ten of the eleven tests for "taken back by the next key" passed as soon as they were written, because the order built for goals 1 to 3 already carried them. That they bite was shown by forcing "right behind the keyboard's space" to false: six of them and HeliBoard's own test for a typed web address then fail.

## On the emulator

**What was typed.** `suffix-engine/emulator/mark-list.txt`: 49 short made-up lines, each with what the field should hold in 0.10.0. `suffix-engine/emulator/type_marks.py` empties the field, types a line key by key, reads the field back, and goes on with the next line. A line counts as right if the field holds exactly what the list expects, spaces at the end included. In the keys `_` is the space, `<` the backspace, `^` enter, and `L` `C` `R` a tap on the left, middle or right word of the bar; a mark other than comma and dot is typed from the page of symbols. In the results `␣` is a space at the end and `⏎` a new line.

**Where.** Emulator `eklemeli` (Android 15, 1080 pixels wide), the debug builds of `main` (0.9.0) and of this branch after the review's fixes, HeliBoard's Turkish layout with English added, the number row shown, the table of learned words emptied before each run, the message field of the messaging app (it starts a sentence with a capital).

**To run it again:** start the emulator, install the build, select the keyboard with the Turkish layout and the number row, switch "Autospace after punctuation" on, open a text field so that the keyboard shows, and run `python3 type_marks.py run mark-list.txt <label>` in `suffix-engine/emulator`; `compare <a.tsv> <b.tsv>` prints the lines on which two runs differ. Start from an empty table of learned words: the list types `geldim` several times, and after an earlier run the bar offers it where the list expects `geldi` and `bir`.

**Every line.** The last column is 0.10.0 with the setting off; 0.9.0 with the setting off wrote the same on all 49.

| Keys | 0.9.0, setting on | 0.10.0, setting on | 0.10.0, setting off |
|---|---|---|---|
| `gelirken,alırsın` | `Gelirken, alırsın` | the same | `Gelirken,alırsın` |
| `gelirken.alırsın` | `Gelirken. Alırsın` | the same | `Gelirken.alırsın` |
| `gelirken_,alırsın` | `Gelirken ,alırsın` | `Gelirken, alırsın` | as 0.9.0 on |
| `gelirken_.alırsın` | `Gelirken .alırsın` | `Gelirken. Alırsın` | as 0.9.0 on |
| `gelL,alırsın` | `Geldi,alırsın` | `Geldi, alırsın` | as 0.9.0 on |
| `gelC.alırsın` | `Gelirken.alırsın` | `Gelirken. Alırsın` | as 0.9.0 on |
| `gelirken_C,alırsın` | `Gelirken bir,alırsın` | `Gelirken bir, alırsın` | as 0.9.0 on |
| `gelirken_<,alırsın` | `Gelirken, alırsın` | the same | `Gelirken,alırsın` |
| `gelirken,_alırsın` | `Gelirken, alırsın` | the same | as 0.9.0 on |
| `tamam,` | `Tamam,` | `Tamam,␣` | as 0.9.0 on |
| `evet!` | `Evet!` | `Evet!␣` | as 0.9.0 on |
| `evet;sonra` | `Evet; sonra` | the same | `Evet;sonra` |
| `nasılsın?iyi` | `Nasılsın? iyi` | `Nasılsın? İyi` | `Nasılsın?iyi` |
| `ne?_evet` | `Ne? Evet` | the same | as 0.9.0 on |
| `tamam._sonra` | `Tamam. Sonra` | the same | as 0.9.0 on |
| `tamam...` | `Tamam...` | `Tamam...␣` | as 0.9.0 on |
| `ne?!` | `Ne?!` | `Ne?!␣` | as 0.9.0 on |
| `ne_?!` | `Ne ?!` | `Ne?!␣` | as 0.9.0 on |
| `tamam.,` | `Tamam.,` | `Tamam.,␣` | as 0.9.0 on |
| `(geldim.)sonra` | `(Geldim.) sonra` | the same | `(Geldim.)sonra` |
| `"geldim."sonra` | `"Geldim." sonra` | the same | `"Geldim."sonra` |
| `(geldim.)_sonra` | `(Geldim.) sonra` | the same | as 0.9.0 on |
| `geldim.:)` | `Geldim.:)` | `Geldim. :)` | as 0.9.0 on |
| `geldim_:)` | `Geldim :)` | the same | as 0.9.0 on |
| `tamam:)` | `Tamam:)` | the same | as 0.9.0 on |
| `tamam.^sonra` | `Tamam.⏎Sonra` | the same | as 0.9.0 on |
| `http://` | `Http://` | the same | as 0.9.0 on |
| `tamam.<` | `Tamam` | `Tamam.` | as 0.9.0 on |
| `tamam,<<` | `Tama` | `Tamam` | as 0.9.0 on |
| `tamam,<sonra` | `Tamamsonra` | `Tamam,sonra` | as 0.9.0 on |
| `tamam_.<` | `Tamam␣` | `Tamam .` | as 0.9.0 on |
| `tamam_,<sonra` | `Tamam sonra` | `Tamam ,sonra` | as 0.9.0 on |
| `gelirken,_<alırsın` | `Gelirken,alırsın` | the same | as 0.9.0 on |
| `gelirkem,` | `Gelirken,` | `Gelirken,␣` | as 0.9.0 on |
| `gelirkem,<` | `Gelirkem,` | `Gelirkem,␣` | as 0.9.0 on |
| `gelirkem,<sonra` | `Gelirkem,sonra` | `Gelirkem, sonra` | as 0.9.0 on |
| `tamam__sonra` | `Tamam. Sonra` | the same | as 0.9.0 on |
| `tamam,__sonra` | `Tamam,  sonra` | the same | as 0.9.0 on |
| `gelL.sonra` | `Geldi. Sonra` | the same | `Geldi.sonra` |
| `yapCC,sonra` | `Yapmak,sonra` | `Yapmak, sonra` | as 0.9.0 on |
| `*not:*` | `*not:*` | `*not: *` | as 0.9.0 on |
| `tamam.*önemli*` | `Tamam.*önemli*` | `Tamam. *önemli*` | as 0.9.0 on |
| `tamam:-)` | `Tamam:-)` | `Tamam: -)` | as 0.9.0 on |
| `'geldim.'` | `'Geldim.'` | `'Geldim. '` | as 0.9.0 on |
| `dedi_ki,'gel'` | `Dedi ki,'gel'` | `Dedi ki, 'gel'` | as 0.9.0 on |
| `3,5` | `3,5` | the same | as 0.9.0 on |
| `10.30` | `10.30` | the same | as 0.9.0 on |
| `google.com` | `Google. Com` | the same | `Google.com` |
| `google.<com` | `Googlecom` | `Google.com` | as 0.9.0 on |

**The 28 lines that differ,** by what changed:

- **A space in front of the mark is gone (3):** `gelirken_,alırsın`, `gelirken_.alırsın`, `ne_?!`.
- **A space behind the mark after a word from the bar (4):** `gelL,alırsın`, `gelC.alırsın`, `gelirken_C,alırsın`, `yapCC,sonra`.
- **The space is on the screen before the next key (7):** `tamam,`, `evet!`, `tamam...`, `ne?!`, `tamam.,`, `gelirkem,`, `geldim.:)`. In the first six 0.9.0 holds the same text without the space at the end; it would have written the space with the next letter. `Geldim.:)` got none in 0.9.0.
- **A capital after a `?` from the page of symbols (1):** `nasılsın?iyi`.
- **Backspace (8):** `tamam.<`, `tamam,<<`, `tamam,<sonra`, `tamam_.<`, `tamam_,<sonra`, `gelirkem,<`, `gelirkem,<sonra`, `google.<com`. In 0.10.0 the first backspace deletes the keyboard's space (or puts a typed space back in front of the mark) and the mark stays; in 0.9.0 there was no space on the screen, so it deleted the mark. This is goal 5 of the design, and it is the one place where a habit changes: taking back a comma now takes two backspaces. `google.<com` is the way to write an address in a message: 0.9.0 deleted the dot.
- **A sign right behind the mark (5):** the five lines of point 2 for the owner. Two of them are better in 0.10.0 and three in 0.9.0.

**The 21 lines that are the same** include the rows 0.9.0 already wrote right, the dot that two spaces make, digits (`3,5`, `10.30`), `http://`, `geldim :)`, enter behind a dot (no space is left at the end of the line), and `google.com`, which comes out as `Google. Com` in both; the design leaves that.

**No capital behind `.)` and `."`.** `(geldim.)sonra` gives `(Geldim.) sonra` in both builds, and so does a typed space there. This is HeliBoard's own rule: only for a language with American typography does it look behind a closing bracket or quote for the dot. The list first expected a capital; the expectation was wrong, and the list now says so.

**The fault found: no capital after a mark from the page of symbols.** The first run of 0.10.0 wrote `Nasılsın? iyi`. The keyboard's space is written while the page of symbols is shown, so the page is left by its own key and not by a typed space, and HeliBoard brought letters that were left in the middle of a word back small, whatever the text asked for. 0.9.0 writes the same lower case for the same reason, with its remembered space. Fixed in `KeyboardState.loadLayout`: letters that were left small are asked for the capital again, as letters left with an automatic capital already were. Capitals that were locked or chosen with shift come back as they were left (`KeyboardStateTest`). The other way, going back to the letters by itself after the mark, was dropped, because `?!`, `...` and `.)` are typed on that page. That first run had 37 of the 43 lines the list had then as expected: this line, the two lines of the paragraph above, and three bar lines that differed only because the table of learned words was not empty.

**With the setting off** the fix is in the code too, and the 49 lines come out as in 0.9.0, also `nasılsın?iyi` (`Nasılsın?iyi`: without a space behind the mark the text asks for no capital). Where it shows with the setting off: letters left in the middle of a word, and the text then asks for a capital when they come back, for instance after an enter pressed on the page of symbols.

**A search field** (the search of the system settings; it starts no sentence with a capital and shows no words in the bar). The nine rows of the design table, setting on: both builds write the same on all nine, `gelirken,alırsın` and `gelirken ,alırsın` among them. This is point 1 for the owner. Before the review's fix 0.10.0 wrote the space there (`gelirken, alırsın`).

**A recording.** Six of the lines were typed with the recording switched on, with the build before the review's fixes. The file has 318 lines, 8 of them `space` lines: 4 `written`, 2 `moved`, 1 `taken`, 1 `kept`. `suffix-engine/recording.sh` and `suffix-engine/replay.sh` read it without an error; the replay decides 70 of its 70 engine lines as the keyboard did and writes what the keyboard wrote for 5 of its 5 words.

**The owner's recording,** read before the package and after it: the reader's report is the same; the replay's report is the same apart from its lines with times, which differ between any two runs.

## What the review found

One reviewer read the whole branch after the last task. Nothing critical; four findings that matter, of which three are fixed and one is left for the owner.

- **Shift, then backspace, after a correction by a mark deleted a character of the text.** With "shift removes autospace" on (it is off unless switched on): `ben hullo,` corrected to `ben hello, `, shift, backspace gave `benhullo, ` where `ben hullo,` is right. Shift took the keyboard's space from the field and not from what the backspace puts back. Fixed; the recorder's copy of the separator too.
- **A space that came with text put in whole counted as the keyboard's,** also with the setting off: after a word corrected by such text (a key that writes several characters, the clipboard) and one backspace, shift deleted that space, and with the setting on a typed space was swallowed. Fixed: only the word whose mark got the keyboard's space is remembered as such.
- **A field that takes no suggestions got the space** (`rapor. pdf`). Fixed by the builder's call; point 1 for the owner.
- **A sign right behind the keyboard's space.** Left as built; point 2 for the owner.

Smaller points, not changed:

- The recording cannot be followed key by key in two places: a typed space that a backspace puts back in front of a mark has no line of its own, and a tapped form's automatic space that a closing bracket takes gets no `space` line. The bench is not misled by either.
- After a correction is taken back behind a mark, the underline with the other suggestions covers the word and the mark.
- The text behind the cursor is asked on every mark; an app that does not answer is read as "end of the text", and the space is written.
- Tests that prove little: the one for a slid word does not look at the text right after the mark; "the bar after a mark is the bar after a typed space" probably compares two empty lists; the helper that presses a key accepts a space behind any key with the setting on, not only behind a mark.

## Calls made while building

- **The capital after a mark from the page of symbols is fixed in HeliBoard's keyboard state,** for both settings (above). If it is wrong: someone who took an automatic capital away with shift, went to the symbols and came back without typing gets the capital again.
- **The line for "shift removes autospace" was built with goals 1 to 3,** not with goal 4 as planned: HeliBoard's own test for a web address went red as soon as the space was real.
- **Three test helpers were changed, not the rules.** The helper that presses a key checked that the key wrote exactly itself; with the setting on it now accepts the space next to a mark. The enter test presses shift and enter, because the test's field sends on a plain enter. The helper for a correction presses the mark without the check for the bar.
- **The made-up recording both sides test with** got one `space` line.
- **The two points for the owner,** above.

## Not built, and left as it is

- **A message that ends with `Tamam.` is sent with a space at its end.** This is the cost of the chosen way that the design names. Enter in a field where it starts a new line takes the space away; enter that sends the message does not.
- **`google.com` in a message** comes out as `Google. Com` with the setting on, as before. One backspace after the dot deletes the space, and the letters then follow the dot.
- **A mark behind a digit or a sign,** the dot that two spaces make, marks a language writes with a space in front: HeliBoard's own rules, untouched.
- **Words with an apostrophe** (`Ankara'ya`): not part of this package.

## What a phone could show

- Whether the space that is taken back feels right at typing speed, with two thumbs.
- Apps that report the cursor in their own way: the state "right behind the keyboard's space" ends when the cursor is reported somewhere else, and the space then counts as typed.
- Whether two backspaces for a comma get in the way.
