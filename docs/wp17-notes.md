# Work package 17 notes: settings that help from the first word

Design: section 7.18 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-15-wp17-friendlier-defaults.md`. Built on 2026-12-15 as version 0.11.2 (version code 19).

## In short

- **Three of HeliBoard's switches are on where nobody touched them:** "More auto-correction", "Always show suggestions" (also in web fields) and "Autospace after punctuation". Four values in `Defaults.kt`.
- **On an install that was never touched,** the same four lines typed in nine fields before and after: a wrong key is fixed at the space in 6 of 6 fields that can be corrected (before: 2), a comma gets its space in 6 of 6 (before: 0), the bar is empty only in a password field (before: also in the system settings' search).
- **The price, measured:** in the same 6 fields `rapor.pdf` now comes out as `rapor. pdf`, also in a web page's user-name box, which 0.11.1 left alone in every line. The owner accepted it on 2026-12-15 with these results in hand.
- **Unchanged in every line that was typed:** the browser's address bar, an e-mail box, a password box. (An address bar whose text has a space in it does get the mark's space; see "Found by the independent review".)
- **An update needs no reinstall:** an untouched 0.11.1 updated in place has the three on; one with the three stored as off keeps them off.
- **One fix beyond the four values:** no capital after a dot inside an address (`ali@ornek.Com` → `ali@ornek.com`).

## What an untouched install is

Every earlier emulator run wrote its settings by file. This one did not: the debug package was uninstalled, installed, enabled and selected, and nothing else.

- The settings file holds two numbers (`version_code`, `emoji_max_sdk`) and no setting. It still holds only those after the whole list was typed: reading a setting stores nothing.
- On a phone in Turkish the keyboard is the Turkish layout, the pack is loaded (the log's "loaded tr.pack" line), and a message field that was just opened shows `Bu · Bir · Ne`.
- On a phone in English it is an English QWERTY keyboard alone, on a phone in Swedish a Swedish one alone (`å ö ä`). Neither has Turkish. A field that was just opened shows an empty bar there.

## The list, before and after

Phone in Turkish, Android 15 emulator. "Before" is the published 0.11.1 (debug build), "after" the final build of this package, each on an install that was never touched. `␣` is a space. A cell that changed is in bold.

| Field | Build | `gelirkem␣` | `gelirken,sonra` | `rapor.pdf` | `ali@ornek.com` | Bar |
|---|---|---|---|---|---|---|
| Message (SMS app) | before | `Gelirken␣` | `Gelirken,sonra` | `Rapor.pdf` | `Ali@ornek.com` | words |
| | after | `Gelirken␣` | **`Gelirken, sonra`** | **`Rapor. Pdf`** | `Ali@ornek.com` | words |
| System settings' search | before | `gelirkem␣` | `gelirken,sonra` | `rapor.pdf` | `ali@ornek.com` | empty |
| | after | **`gelirken␣`** | **`gelirken, sonra`** | **`rapor. pdf`** | `ali@ornek.com` | **words** |
| Web page, text box | before | `gelirken␣` | `gelirken,sonra` | `rapor.pdf` | `ali@ornek.com` | words |
| | after | `gelirken␣` | **`gelirken, sonra`** | **`rapor. pdf`** | `ali@ornek.com` | words |
| Web page, user-name box | before | `gelirkem␣` | `gelirken,sonra` | `rapor.pdf` | `ali@ornek.com` | words |
| | after | **`gelirken␣`** | **`gelirken, sonra`** | **`rapor. pdf`** | `ali@ornek.com` | words |
| Web page, search box | before | `Gelirkem␣` | `Gelirken,sonra` | `Rapor.pdf` | `Ali@ornek.com` | words |
| | after | **`Gelirken␣`** | **`Gelirken, sonra`** | **`Rapor. Pdf`** | `Ali@ornek.com` | words |
| Web page, box of several lines | before | `Gelirkem␣` | `Gelirken,sonra` | `Rapor.pdf` | `Ali@ornek.com` | words |
| | after | **`Gelirken␣`** | **`Gelirken, sonra`** | **`Rapor. Pdf`** | `Ali@ornek.com` | words |
| Web page, e-mail box | before | `gelirkem` | `gelirken@sonra` | `rapor.pdf` | `ali@ornek.com` | words |
| | after | `gelirkem` | `gelirken@sonra` | `rapor.pdf` | `ali@ornek.com` | words |
| Web page, password box | before | `gelirkem␣` | not typed | `rapor.pdf` | not typed | empty |
| | after | `gelirkem␣` | not typed | `rapor.pdf` | not typed | empty |
| Firefox's address bar | before | `gelirkem␣` | `gelirken/sonra` | `rapor.pdf` | `ali@ornek.com` | words |
| | after | `gelirkem␣` | `gelirken/sonra` | `rapor.pdf` | `ali@ornek.com` | words |

Reading it:

- **A wrong key fixed at the space:** 2 of 6 before, 6 of 6 after (the six fields that can be corrected: the first six rows).
- **The comma's space:** 0 of 6 before, 6 of 6 after.
- **A dot inside a file name gets a space:** 0 of 6 before, 6 of 6 after. This is the price. In a field with automatic capitals the next letter is a capital too (`Rapor. Pdf`), as since 0.10.0 with the setting on.
- **The three kinds that must refuse** are the same in all their lines. In the e-mail box the layout has `@` where the comma is, and a space cannot be typed; in the address bar it has `/` there.
- **Firefox's boxes showed words on the bar already in 0.11.1:** they do not ask for none. Its text box also asks for correction; its user-name box (`autocorrect="off"`), its search box and its box of several lines do not, and those three are where "More auto-correction" changes the first column.
- **A held backspace** (1.2 s) in the web text box after `gelirken sonra` deletes cleanly, before and after.

## An update in place

| Start | After installing the new build over it |
|---|---|
| 0.11.1, never touched (settings' search: `gelirkem␣`, `gelirken,sonra`, `rapor.pdf` stay as typed) | `gelirken␣`, `gelirken, sonra`, `rapor. pdf`; none of the switches stored |
| 0.11.1 with "More auto-correction", "Always show suggestions" and "Autospace after punctuation" stored as off | all three still stored as off; the three lines stay as typed |

## A phone in English and in Swedish

Fresh installs of the new build, never touched.

| Phone | Field | Typed | Written |
|---|---|---|---|
| English | message | `helo␣`, `hello,you`, `report.pdf` | `Help␣`, `Hello, you`, `Report. Pdf` |
| English | settings' search | the same | `help␣`, `hello, you`, `report. pdf`; the bar shows words |
| Swedish | message | `välkomen␣`, `hej,du`, `rapport.pdf` | `Välkommen␣`, `Hej, du`, `Rapport. Pdf` |
| Swedish | settings' search | the same | `välkommen␣`, `hej, du`, `rapport. pdf` |

`helo` → `help` is the correction's own choice of word, not part of this package.

## The capital inside an address

The first run of the new build wrote `Ali@ornek.Com` in the three fields with automatic capitals (message, web search box, web box of several lines); 0.11.1 untouched wrote `Ali@ornek.com`. Cause: with "Autospace after punctuation" on, a dot behind a word leaves a space owed to the next letter, and the shift state is chosen as if that space were there. Inside an address the space is never written, but the capital was. It is HeliBoard's behaviour with the setting on, so a phone that had the setting on has had it all along; the new default would have given it to every phone. `InputLogic.getCurrentAutoCapsState` now counts the owed space only where it will be written (`automaticSpaceAllowed`). Test: `no capital after a dot inside an address` (an e-mail address and `http://…`). The table above is from the build with this fix.

## Tests

- `FriendlyDefaultsTest` reads the settings as an untouched install has them, per kind of field: plain, no suggestions, web text, the three password kinds and a number password, the three address kinds, number fields; a switch stored as off stays off, and so does the switch for web fields.
- `UpdateKeepsSettingsTest`: an update keeps a switch that was set by hand, and writes none that nobody touched.
- `InputLogicTest`: a wrong letter is fixed with untouched settings in a field that asks for no correction, and left with "More auto-correction" switched off; a field that takes no suggestions is treated as any text field when the bar shows there (`ali. veli`, `rapor. pdf`), and left as before with "Always show suggestions" off; no capital after a dot inside an address.
- Fifteen older tests were written for one of the three switches off without saying so (fourteen in `InputLogicTest`, one in `SuggestTest`). Each now stores the value it was written for; none changed what it asserts. Among them the two made-up recordings for the bench: a recording of 0.9.0 or 0.11.0 says the mark's space is off unless it was set.
- Run on 2026-12-15: `InputLogicTest` 231 with HeliBoard's one known failure (`insertLetterIntoWordHangulFails`); `SuggestTest`, `io.github.kadirhas.eklemeli.*` and `SubtypeTest` 322, none failed. Before the package: 538 in the same classes, the same one failure (549 in the first run of the package, which already held the eleven new tests of `FriendlyDefaultsTest` and `UpdateKeepsSettingsTest`).

## Known limits

- **The price** above: a user-name or file-name box that asked for no suggestions or no correction gets both, and a dot gets its space. A login name such as `ali.veli` comes out as `ali. veli` unless the space is deleted. The switches to turn off are named in the changelog.
- **"Always show suggestions" can make an app misbehave** that handles its text in its own way; HeliBoard marks the setting "may cause issues". Only Firefox, the SMS app and the system settings were tried here.
- **Words typed where the app asks for no correction** now count towards HeliBoard's personal dictionary, which skipped them.
- **Someone who had left a switch off on purpose without ever tapping it** gets it switched on by the update: the keyboard cannot tell that from never having looked.
- **Not tried:** a real phone; apps other than the three above; a web page's rich text box; a second word in the address bar; a field that declares no type at all (it has no bar, before and after); landscape.
- **Languages** are not part of this package: a phone that is not in Turkish starts without Turkish (proposed as package 18).

## Found by the independent review

One review of the whole branch, by reading (2026-12-15). No defect in the code; six points, all about what the new values reach or what these pages claimed. The changelog, the README and this page were corrected for the first three.

- **A web-address field takes the mark's space once its text has a space in it:** `whois ornek.com` in a browser's address bar comes out as `whois ornek. com`. Such a field is protected only while its text has no space, which HeliBoard wants (its tests `autospace works in URL field when input isn't URL`). The emulator typed each line into an empty address bar and did not see it.
- **An e-mail address with a dot before its `@`,** typed outside an e-mail field, gets the space: `ali.veli@ornek.com` comes out as `Ali. Veli@ornek.com` in a message and as `ali. veli@ornek.com` in a user-name box of plain text. The check for an address needs the `@` before the cursor.
- **A field that only asked for no suggestions also learns now:** a word typed there enters the typing history and the table of learned words, and can show on the bar in other apps. A word is corrected at any separator (`.`, `_`, `/`), not only at the space; the Next or Done key corrects nothing, so a user name of one word followed by Next stays as typed. This reaches apps that show a secret in a plain box that asks for no suggestions (a recovery code, a licence key). Password fields, incognito mode and the no-learning flag still hold.
- **HeliBoard forces "no suggestions" on some of Firefox's web fields** (`AppWorkarounds.kt`: fields of several lines that ask for correction, because a page's script can disturb a word that is still underlined). With the bar on in web fields that guard no longer keeps the bar away. None of the six boxes typed here was of that kind (all showed a bar in 0.11.1 already), so the run did not try it.
- **With HeliBoard's "URL detection" switched on by hand** (off unless set), the mark's space now comes first: `bla.com` in a message becomes `bla. com` where it stayed one word, and an address field is corrected. Five of the fifteen older tests are of this kind.
- **The `http://` row of the test for the capital** passes with or without the fix: after `://` the word is still being typed. It stays as a guard. A row the fix is expected to change and that no test holds: `bak www.ornek.com` in a message.

## To run it again

Start the emulator, uninstall the package, install the build, wait a few seconds, enable and select it, and check that it is the selected keyboard before typing: the first run of this package typed its whole list into the emulator's own keyboard. Serve `suffix-engine/emulator/fields.html` from a copy outside the repository (`python3 -m http.server 8765`, `adb reverse tcp:8765 tcp:8765`) and open `http://localhost:8765/fields.html` in Firefox; the server's log holds what each box contains. An untouched install has no number row: the letter rows of the Turkish layout are at y = 1685, 1850 and 2015, the bottom row at 2180. After an update in place the keyboard is hidden: tap the field before typing.
