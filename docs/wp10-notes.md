# Work package 10 notes: a comma or a dot sits behind the word

Date: 2026-12-09. Design: section 7.15 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-08-wp10-punctuation.md`. Version 0.10.0, version code 15.

Everything here is for HeliBoard's setting "Autospace after punctuation" (Settings, Text correction) switched on. It is off unless the user switched it on.

## In short

- **The nine rows of the design table come out as designed:** nine of nine with 0.10.0, four of nine with 0.9.0. `Gelirken ` and a comma give `Gelirken, ` on the screen at once, also after a word tapped from the bar.
- **Of a list of 44 short lines typed on the emulator, 0.10.0 writes 44 as the list expects and 0.9.0 writes 21.** The two builds differ on 23 lines; every one is in the table below.
- **With the setting off, none of the 44 lines differs** between 0.9.0 and 0.10.0.
- **The emulator found one fault that no test had shown,** fixed with a test: after a `?` typed on the page of symbols, the letters came back small, so the next word had no capital. 0.9.0 does the same.
- **The recording says what happened to such a space,** and the reader and the replay on the PC read a recording made on the emulator with this build. Their reports of the owner's recording are what they were before the package.
- **Nobody has typed with it on a phone.** The emulator's taps land in the middle of the keys, one at a time.

## What the keyboard does now

- **The rules are a table of their own** (`MarkSpace`, no Android code): asked with the key, the text before the cursor, the character behind it and whether the cursor is right behind the keyboard's own space, it answers whether a space is taken away, whether the key is written, whether a space is written and what state is left. `MarkSpaceTest` holds the rows.
- **`InputLogic.handleSeparatorEvent` asks it** once the word before the mark is written, and only where the setting is on, the field takes automatic spaces, the language writes spaces and nothing is selected. It then takes the space away (if the answer says so), writes the key as HeliBoard does, and writes the space behind it. HeliBoard's own swap for a mark tapped from the bar, its remembered space and this keyboard's automatic space after a tapped form stay; where the table writes a space the remembered one is not armed as well.
- **"Right behind the keyboard's space" is a sixth space state** (`SpaceState.AFTER_MARK`). It ends where HeliBoard's states end: at a letter, a backspace, a moved cursor, a tapped word, a new field.
- **A correction made by the mark** keeps the space as part of what was written, so that one backspace puts the typed letters back with the mark and its space (`revertCommit`).
- **Shift** pressed right behind the keyboard's space deletes it where HeliBoard's setting "shift removes autospace" is on, as it drops the remembered space today.
- **Coming back from the page of symbols,** letters that were left small are asked for the capital again (`KeyboardState.loadLayout`; found on the emulator, below).
- **The recording** has a new line `space` with `written`, `moved`, `taken` or `kept`. The reader and the replay know it; a word ended by a mark with its space is read like one ended by a space.

## Tests

| Where | What | Tests |
|---|---|---|
| `MarkSpaceTest` | the rules as a table | 8 |
| `InputLogicTest`, section "package 10" | every goal from the key to the text field, the rows with the setting off, the recording | 31 (the class has 195; one fails as before, HeliBoard's own Hangul test) |
| `KeyboardStateTest` | the letters shown when the page of symbols is left | 5 |
| `RecordingTest` | the new line, and what a backspace takes back with it | 2 (and the new line in `RecordingLinesTest`'s table of every kind of line) |
| the bench (`suffix-engine/cli`) | the new line is read, and a word ended by a mark with its space | 176 in all, 2 new |
| `test_type_marks.py` | the script that types the list | 11 |

Every app test class was run one at a time on the final code, and the bench's tests after them. All pass except the seven of HeliBoard's own that fail in every version and that the notes of packages 4, 5 and 9 list: `insertLetterIntoWordHangulFails`, `firstGraphemeFails`, `lastGraphemeFails`, `detectEmojiAtStartFails` and three of `XLinkTest`, which fetch web pages.

Ten of the eleven tests for "taken back by the next key" passed as soon as they were written, because the order built for goals 1 to 3 already carried them. That they bite was shown by forcing "right behind the keyboard's space" to false: six of them and HeliBoard's own test for a typed web address then fail.

## On the emulator

**What was typed.** `suffix-engine/emulator/mark-list.txt`: 44 short made-up lines, each with what the field should hold in 0.10.0. `suffix-engine/emulator/type_marks.py` empties the field, types a line key by key, reads the field back, and goes on with the next line. A line counts as right if the field holds exactly what the list expects, spaces at the end included. In the keys `_` is the space, `<` the backspace, `^` enter, and `L` `C` `R` a tap on the left, middle or right word of the bar; a mark other than comma and dot is typed from the page of symbols. In the results `␣` is a space at the end and `⏎` a new line.

**Where.** Emulator `eklemeli` (Android 15, 1080 pixels wide), the debug builds of `main` (0.9.0) and of this branch, HeliBoard's Turkish layout with English added, the number row shown, the table of learned words emptied before each run, the message field of the messaging app (it starts a sentence with a capital).

**To run it again:** start the emulator, install the build, select the keyboard with the Turkish layout and the number row, switch "Autospace after punctuation" on, open a text field so that the keyboard shows, and run `python3 type_marks.py run mark-list.txt <label>` in `suffix-engine/emulator`; `compare <a.tsv> <b.tsv>` prints the lines on which two runs differ. Start from an empty table of learned words: the list types `geldim` several times, and after an earlier run the bar offers it where the list expects `geldi` and `bir`.

**Every line.** The last column is 0.10.0 with the setting off; 0.9.0 with the setting off wrote the same on all 44.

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
| `3,5` | `3,5` | the same | as 0.9.0 on |
| `10.30` | `10.30` | the same | as 0.9.0 on |
| `google.com` | `Google. Com` | the same | `Google.com` |
| `google.<com` | `Googlecom` | `Google.com` | as 0.9.0 on |

**The 23 lines that differ,** by what changed:

- **A space in front of the mark is gone (3):** `gelirken_,alırsın`, `gelirken_.alırsın`, `ne_?!`.
- **A space behind the mark after a word from the bar (4):** `gelL,alırsın`, `gelC.alırsın`, `gelirken_C,alırsın`, `yapCC,sonra`.
- **The space is on the screen before the next key (7):** `tamam,`, `evet!`, `tamam...`, `ne?!`, `tamam.,`, `gelirkem,`, `geldim.:)`. In the first six 0.9.0 holds the same text without the space at the end; it would have written the space with the next letter. `Geldim.:)` got none in 0.9.0.
- **A capital after a `?` from the page of symbols (1):** `nasılsın?iyi`.
- **Backspace (8):** `tamam.<`, `tamam,<<`, `tamam,<sonra`, `tamam_.<`, `tamam_,<sonra`, `gelirkem,<`, `gelirkem,<sonra`, `google.<com`. In 0.10.0 the first backspace deletes the keyboard's space (or puts a typed space back in front of the mark) and the mark stays; in 0.9.0 there was no space on the screen, so it deleted the mark. This is goal 5 of the design, and it is the one place where a habit changes: taking back a comma now takes two backspaces. `google.<com` is the way to write an address in a message: 0.9.0 deleted the dot.

**The 21 lines that are the same** include the rows 0.9.0 already wrote right, the dot that two spaces make, digits (`3,5`, `10.30`), `http://`, `geldim :)`, enter behind a dot (no space is left at the end of the line), and `google.com`, which comes out as `Google. Com` in both; the design leaves that.

**No capital behind `.)` and `."`.** `(geldim.)sonra` gives `(Geldim.) sonra` in both builds, and so does a typed space there. This is HeliBoard's own rule: only for a language with American typography does it look behind a closing bracket or quote for the dot. The list first expected a capital; the expectation was wrong, and the list now says so.

**The fault found: no capital after a mark from the page of symbols.** The first run of 0.10.0 wrote `Nasılsın? iyi`. The keyboard's space is written while the page of symbols is shown, so the page is left by its own key and not by a typed space, and HeliBoard brought letters that were left in the middle of a word back small, whatever the text asked for. 0.9.0 writes the same lower case for the same reason, with its remembered space. Fixed in `KeyboardState.loadLayout`: letters that were left small are asked for the capital again, as letters left with an automatic capital already were. Capitals that were locked or chosen with shift come back as they were left (`KeyboardStateTest`). The other way, going back to the letters by itself after the mark, was dropped, because `?!`, `...` and `.)` are typed on that page. That first run had 37 of 43 lines as expected: this line, the two lines of the paragraph above, and three bar lines that differed only because the table of learned words was not empty.

**With the setting off** the fix is in the code too, and the 44 lines come out as in 0.9.0, also `nasılsın?iyi` (`Nasılsın?iyi`: without a space behind the mark the text asks for no capital). Where it shows with the setting off: letters left in the middle of a word, and the text then asks for a capital when they come back, for instance after an enter pressed on the page of symbols.

**A search field** (the search of the system settings; it starts no sentence with a capital and shows no words in the bar). The nine rows of the design table with 0.10.0: the six without a tap on the bar come out as in the message field, in small letters (`gelirken, alırsın`, `gelirken. alırsın`). The three with a tap have nothing to tap there; the mark still gets its space (`gel, alırsın`).

**A recording.** Six of the lines were typed with the recording switched on. The file has 318 lines, 8 of them `space` lines: 4 `written`, 2 `moved`, 1 `taken`, 1 `kept`. `suffix-engine/recording.sh` and `suffix-engine/replay.sh` read it without an error; the replay decides 70 of its 70 engine lines as the keyboard did and writes what the keyboard wrote for 5 of its 5 words.

**The owner's recording,** read before the package and after it: the reader's report is the same; the replay's report is the same apart from its lines with times, which differ between any two runs.

## Calls made while building

- **The capital after a mark from the page of symbols is fixed in HeliBoard's keyboard state,** for both settings (above). If it is wrong: someone who took an automatic capital away with shift, went to the symbols and came back without typing gets the capital again.
- **The line for "shift removes autospace" was built with goals 1 to 3,** not with goal 4 as planned: HeliBoard's own test for a web address went red as soon as the space was real.
- **Three test helpers were changed, not the rules.** The helper that presses a key checked that the key wrote exactly itself; with the setting on it now accepts the space next to a mark. The enter test presses shift and enter, because the test's field sends on a plain enter. The helper for a correction presses the mark without the check for the bar.
- **The made-up recording both sides test with** got one `space` line.

## Not built, and left as it is

- **A message that ends with `Tamam.` is sent with a space at its end.** This is the cost of the chosen way that the design names. Enter in a field where it starts a new line takes the space away; enter that sends the message does not.
- **`google.com` in a message** comes out as `Google. Com` with the setting on, as before. One backspace after the dot deletes the space, and the letters then follow the dot.
- **A mark behind a digit or a sign,** the dot that two spaces make, marks a language writes with a space in front: HeliBoard's own rules, untouched.
- **Words with an apostrophe** (`Ankara'ya`): not part of this package.
- **One weak test:** "the bar after a mark is the bar after a typed space" probably compares two empty lists in the test setup. The emulator rows with a tap on the bar after a mark show the bar.

## What a phone could show

- Whether the space that is taken back feels right at typing speed, with two thumbs.
- Apps that report the cursor in their own way: the state "right behind the keyboard's space" ends when the cursor is reported somewhere else, and the space then counts as typed.
- Whether two backspaces for a comma get in the way.
