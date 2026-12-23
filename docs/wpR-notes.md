# Work package R notes: the recording mode

Date: 2026-12-04. Design: section 7.12 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-01-wpR-recording-mode.md`. Version 0.7.0 (version code 11).

## What was built

- **Two APKs from one code base.** `Eklemeli_0.7.0-release.apk` is the keyboard for everyone and holds no recorder. `Eklemeli_0.7.0-recording.apk` is the same keyboard with the recording mode; its About page shows `0.7.0-recording`. Both have the same app id, signature and version code, so either installs over the other. The recorder's code sits in `app/src/recorder/` and is compiled into the build types `recording`, `debug`, `debugNoMinify` and `runTests`. `release` and `nouserlib` get the empty stand-in from `app/src/noRecorder/`.
- **The release workflow** builds both APKs, prints both certificates, runs `.github/check-apks.sh` and attaches both. The check stops the release if the normal APK's code holds the text `eklemeli-recording-`, if the recording APK's code does not, or if the certificates or version codes differ. From 0.7.0 on the release page ends with one sentence that says what the `-recording` file is.
- **HeliBoard's swipe-typing study is switched off** with one constant (`STUDY_IS_OFF` in `GestureDataGathering.kt`): it never records, and its page, reminders and toolbar key are not shown. Its code stays, so that upstream's own removal merges cleanly.
- **Enabling the mode** (recording APK only): About → tap the version five times → Debug settings → "Recording mode". This puts a Record key first into the toolbar and shows three more lines: the size of the recording, Share, Delete. The switch refuses while the toolbar mode is "hidden", because without the bar there is no red dot.
- **Recording.** The Record key starts and stops it. While it is on in the field being typed in, the arrow at the left of the bar is a red dot. It stops by itself when a field of another app opens, 15 minutes after the start, when the file reaches 10 MB, when the mode is switched off, and when the keyboard is restarted; a short message says why (not after a restart). It pauses, with no dot, in password fields, fields that ask for no learning, with incognito mode on, in e-mail address fields, in fields that are not for text, and whenever the bar is not on screen.
- **The file** is `no_backup/recording/recording.txt` in the app's private folder: outside Android's backup and outside HeliBoard's settings backup. One line per event, each a small JSON object; the fields are listed in the plan under "The lines of the file" and written by `RecordingLines.kt`. Lines are queued and written by a background thread.
- **Share** copies the file to the cache as `eklemeli-recording-<date>.txt` and opens the share sheet with that file and nothing else. **Delete** asks once, ends a running recording, and removes the file and the shared copy.
- **On the PC:** `suffix-engine/recording.sh <file>` prints, per session, its length, keys, words, fixes written and taken back, slots tapped, automatic spaces deleted and the slowest bar. It refuses a line the keyboard does not write and names its number. This is the proof that a recording can be read; the analysis is package 8's work.
- **A real recording never goes into the repository.** The tests use a made-up one (`suffix-engine/cli/src/test/resources/made-up-recording.txt`), and `.gitignore` ignores `eklemeli-recording-*`. Keep a real recording outside the project folder.

## How to use it

As it is since 0.17.0 (design 7.23, `docs/wp23-notes.md`).

1. Install `Eklemeli_<version>-recording.apk` over the normal one. Enable the mode once, as above.
2. **The first time in an app:** in a chat where nothing matters, tap the arrow at the left of the bar, then the Record key. The toolbar closes and the dot turns red. From then on this app is on the list.
3. **Every later time in that app:** while nothing is recorded, a red ring stands in the arrow's place. Tap it once to start; tap the red dot once to stop. A short message confirms both. Hold the ring or the dot to open the toolbar; tap there again to close it.
4. **In the Google app** (Gemini, the search box) recording starts by itself when the keyboard opens. Tap the dot to stop: it then stays off in that app, also after a restart, until you tap the ring.
5. A recording also ends by itself: when you type in another app, and after 15 minutes (in the Google app 15 minutes after the last thing was written, everywhere else 15 minutes after the start).
6. Debug settings → "Share recording", and send the file to yourself. From 8 MB the keyboard asks for this once a day; at 10 MB nothing more is recorded until the file is deleted ("Delete recording"). "Forget the apps" on the same page empties the list of apps that show the ring.
7. On the PC, outside this folder: `<path to>/suffix-engine/recording.sh <the file>`.

## Checked on the emulator (2026-12-04)

Android 15, Turkish with English and Swedish. Debug build for the first six points, the two signed 0.7.0 APKs for the last.

- **The key, the dot, the message.** In a message field that was just opened: arrow, then Record. The dot replaced the arrow and "Recording is on. It stops when you leave this app, or after 15 minutes." showed.
- **What was typed is in the file, in order.** `Bugün`, then `yaoacak` with the `o` tapped 41 pixels towards `p`, then `yaoacak` with the `o` in the middle of its key: the two `o` lines have `x` 806 and `x` 765. Both words were written as `yapacak`, and both `word` lines say `heliboard`: HeliBoard's own Turkish dictionary corrects this word, so the engine's fix was not the one that wrote it (the `engine` line has `mayWrite` false and `stockCorrection` true). On the way, `yao` typed in the middle of the key shows an engine fix in the bar (`kind` `fix`, `mayWrite` true).
- **Tapped forms.** `yapacak` and `yaptık` stayed open (`autoSpace` false); `yaptığını` got its automatic space (`autoSpace` true). Deleting that space wrote a `backspace` line with `" "` and an `undo` line with `autospace`.
- **Held backspace and the cursor.** Seven deleted letters are seven `backspace` lines. A tap into `yapacak` wrote a `cursor` line: from 25 to 11, `Bugün yapac` before, `ak yapacak yap` after.
- **Views, another app, a password field.** While the clipboard view was open, a paste inside it left nothing in the file; only the opening and closing of the view are there. Opening the browser's address bar stopped the recording with "Recording stopped: another app." and the arrow came back. With recording started in the browser, a password box showed no dot and nothing typed in it is in the file; the text box next to it brought the dot back.
- **The reader, Share, Delete.** The reader accepted the file (two sessions). Share opened the share sheet with `eklemeli-recording-2026-12-04.txt` and nothing filled in. Delete asked once, and the size line then said that nothing is recorded.
- **Speed.** Time for one update of the bar, from HeliBoard's debug log, 31 key presses each: recording off 44 ms on average (median 38, the first run after the install), on 38 ms (median 36), off again 34 ms (median 34). No difference that can be told from the run-to-run spread. The recording itself measured 125 to 155 ms from a key to its bar, which includes the time HeliBoard waits on purpose before it updates the bar; the first key after the start took about 570 ms.
- **The two APKs.** `check-apks.sh` passed. The recording APK installed over a 0.6.0 release build: language settings and the table of learned words were kept, About showed `0.7.0-recording`, and the minified build wrote a readable file (version `0.7.0-recording` in its session line). The normal 0.7.0 APK installed over that: no Record key in the toolbar or in the toolbar settings, no recording lines on the debug page, although the stored settings still name the key.

Found during this check and fixed: Delete left the copy that Share had made in the cache (now removed too, with a test), and the size line was not read again when coming back to the page.

Not done as the plan says: the emoji view could not be opened on the emulator's layout (it has no emoji key), so the "nothing is recorded inside a view" check used the clipboard view; the emoji view is covered by a unit test. The install check used the 0.6.0 release build that was already on the emulator (signed with the release key) instead of a fresh download of the published file.

## Decided differently from the plan

- **`own` in a bar line** means: the engine knows the word and the pack alone does not. The plan's "the engine knows the word" is true for every word of the pack. A pack word that is ranked higher because the owner uses it often still shows `own` false; the engine has no question for that.
- **`ms` in a bar line** is given once, for the first bar after a letter or a backspace. A later update without a key has -1.
- **The field line** is written once the dot is on screen, which can be a moment after the field opened.
- **A fix taken back:** its `undo` line is written right after its `backspace` line. The `table` line for what is unlearned comes just before the `backspace` line.
- **Where a key is filtered out.** A key that a build does not offer (Record in the normal APK, the study's key everywhere) is left out where the toolbar keys are read and in the settings lists, because the stored settings name every key.
- **Delete ends a running recording** first; lines after the delete would have no beginning.
- **The file provider** is named in a manifest that only the builds with the recorder merge (`app/src/recorder/AndroidManifest.xml`).
- **The release-page sentence** is added from 0.7.0 on only, because the workflow that rewrites old release pages would otherwise add it to versions that have no `-recording` file.
- **The finger's first touch** (where and when it landed, next to the point the keyboard works with) is not recorded. Two fingers can be down at once, so it needs a store per finger in HeliBoard's touch code and more values through every key event; that is not "cheap". The engine's other candidates and their scores are recorded (the first three).

## Found by the independent review

One review of the whole branch, by a reader who had not seen the work. No wrong recording in a password or incognito field was found, and no way for the recorder to reach the normal APK. Two defects were fixed, each with a test that failed first:

- **A tapped clipboard suggestion could be written in full.** With letters typed and the word still open, a tap on the clipboard suggestion in the bar closes the word with the clipboard text as its separator, and the `word` line held that text. The line now has an empty separator. Not checked on the emulator again.
- **Share with no room on the phone took the keyboard down.** The copy for sharing could not be written and nothing caught it. Share now shows "The recording could not be copied for sharing. Is there room left on the phone?" and the recording stays as it is.

Left as they are, for a later package or the owner's word:

- **Record tapped with the file already at 10 MB:** the dot is red for a moment, nothing is kept, and a lone `end` line is added, which makes the reader report the session before it wrongly. Delete the recording first.
- **A phone that runs full in the middle of a line** can leave half a line; the reader then refuses the file at that line until the half line is removed by hand.
- **The rule "no dot, no recording" is tested with a stand-in for the bar.** The real bar was checked on the emulator only (password box, clipboard view, another app).
- `RecordingState`'s field kind is read from HeliBoard's suggestion thread without being marked for that; no way to lose a pause through it was found.
- The normal APK keeps the engine's last answer in memory for a recorder it does not have (never written anywhere).
- In `InputLogic.java` the backspace wrapper sits between upstream's comment and upstream's method, and five import lines carry no `// Eklemeli` mark.
- `check-apks.sh` looks at the code of the two APKs, not at their manifests or resources.
- Seen and left: a field that asks for no suggestions or holds a web address is recorded like any text field; a stop by the timer while the keyboard is hidden shows no message (the `end` line says why); with the toolbar mode "suggestion strip only" the mode can be enabled although there may be no place for the Record key; a tapped form that ends its word has a `pick` line and no `word` line, so the reader's "words" leaves it out.

## 0.7.1: a smaller file

The first real recording from the phone (2026-12-04, 0.7.0, two short sessions, 95 keys and 14 words) proved the chain: the mailed file was complete, the reader accepted it, and every key line had its touch point. It also showed that the file grows too fast: 125 KB, about 9 KB per word, so the 10 MB limit would come after about a thousand words.

| Kind of line | Lines | Share of the file |
|---|---|---|
| `bar` | 89 | 57% |
| `keyboard` | 11 | 22% |
| `engine` | 61 | 12% |
| `key` | 95 | 6% |
| all others | 47 | 3% |

- **Bar lines** held the whole list behind the bar, up to 26 words on every key. Now: the first six (the three on screen and three more), and `of` says how many there were. A tapped slot still names its word, also from further down the list.
- **Keyboard lines** held all 51 keys each time the letters and the capitals took turns. Now each keyboard gets a number `n` in its session and is written with its keys once; when it comes back, a short line names it. A keyboard with the same name and other keys or another size (another language, one-handed mode) gets a number of its own. A new session starts again at 1.
- The reader reads both versions, and refuses a short keyboard line whose number its session has not written in full.

Checked on the emulator with the signed 0.7.1 APKs (`check-apks.sh` passed, version code 12): six sentences, 55 keys. The two keyboards (letters, and letters with the automatic capital) were written in full once each and named eleven times after that; bar lines held at most six words while their lists had up to 25; the reader accepted the file. The file came to 684 bytes per key, against 1,318 in the real 0.7.0 recording: about half. `bar` lines are now 45% of the file, `engine` lines 26%, `keyboard` lines 13% (less in a longer session). At about seven keys per word that is room for roughly two thousand words in the 10 MB.

Seen once during this check, not part of this change: right after the update was installed, the keyboard's new process found no language pack ("no language pack in assets/suffixchain" in the log) and so showed no suffix suggestions and wrote no `engine` lines until its process was restarted. Eight more installs, alternating the two APKs, all loaded the pack. The loader tries once per process (`SuffixChain.start`); trying again when the pack is not found would close this.

## Known limits

- **Text that was not typed is not readable, with two exceptions** (since 0.17.0). The lines that hold the text around the cursor (field opened, cursor moved, backspace) show only what was typed through the keyboard in the running recording; everything else in the box (pasted through the app's own menu, written by the app, a draft from before the recording) is written as `•`, one per character, blanks kept. The keyboard also takes up the word the cursor rests on as the word being typed; the `engine`, `bar` and `word` lines about such a word are left out as long as it was not typed in this recording and no letter of it was deleted or added, and what the keyboard asked its dictionaries on its behalf is not written either. A paste with the keyboard's own key, and a tapped clipboard suggestion, leave only their length, as before. The first exception: a pasted word of which a letter is deleted or added, or for which a suggestion is tapped. From then on the lines name the word. The second: a word is "typed" if its letters were typed anywhere in this recording, so a pasted word that the owner also typed stays readable; the letters beside a digit in a typed word (`her` of `toge4her`) count as a typed word too. A recording in the Google app ends 15 minutes after its last line, so it can run for hours and know many words. The dots also cost something: a word typed before the recording began shows as dots, and its lines are missing until it is changed.
- **"Fixes written by the engine" is a narrow count.** It counts words the engine's fix decided. Where HeliBoard's own correction wrote the same word, the line says `heliboard`.
- **After a held backspace** every delete is marked as a repeat, also the first: that is how HeliBoard sends them.
- **Cut** deletes the selection without a `backspace` line; its key line is there.
- **A bar line** is written when the bar is given its words, also while the toolbar keys cover them.
- **A restart of the keyboard** ends a session without an `end` line.
- **Going back to the normal APK** leaves the recording file in the app's private folder, where nothing shows it. Delete it on the debug page before installing the normal APK over the recording one.

## Still open for the phone

Answered since: a file shared to the mail app arrives complete ("0.7.1: a smaller file", above), and a recording of real two-thumb typing holds what package 8 needed (`docs/wp8-notes.md`).

- The stop after 15 minutes and its message while typing; the dot in the apps that are really used.
- Speed with recording on, on the phone.
- The Record key pinned beside the bar.
