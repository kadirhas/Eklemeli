# Work package 23 notes: the recorder reminds, and starts by itself in the Google app

Design: section 7.23 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-23-wp23-recorder-reminds.md`. Version 0.17.0 (code 28). Everything here is the recording APK; the normal APK carries none of it.

## What was built

- **The arrow's place** (`SuggestionStripView.updateKeys`, `onClick`, `onLongClick`): the incognito icon, the red dot (`Recording.wantsMark`), the red ring (`Recording.wantsRing`, the new drawable `ic_record_ring`) or the arrow, in that order. A tap on the dot or the ring goes to `Recording.markTapped()`; a hold on either opens the toolbar; while the toolbar is open a tap there closes it whatever is drawn. After a tap on the Record key in the opened toolbar the toolbar closes.
- **The list of apps and the owner's stop** (`RecordingMemory`): one small JSON file, `no_backup/recording/state.json`, beside the recording. It holds `apps` (package names in which a recording was started by hand), `stopped` (automatic apps in which the owner stopped), the days the two messages about the file were last shown, and `automatic` only if someone wrote one (the emulator check does; no setting does). It is read once when the keyboard starts; a file that cannot be read counts as empty. It is written to a second file and renamed, never on the path of a key.
- **The automatic start** (`Recording.fieldReady`, called from `LatinIME.onStartInputViewInternal` right after the box's settings are loaded, so that the session line holds the settings of its own box): the mode is enabled, nothing is recorded, the box is an ordinary text box, the app is an automatic app (built in: `com.google.android.googlequicksearchbox`), the owner has not stopped it there, and the file is below its limit.
- **Two kinds of recording** (`RecordingState`): one begun in an automatic app, by itself or by hand, counts its 15 minutes from the last line written and ends with `idle`; every other one counts from its start and ends with `time`, as before. Both end at another app.
- **Dots** (`TypedText`): for the running recording the recorder keeps the words and signs that went through the keyboard (typed letters, the written word, a tapped suggestion, what a fix taken back brought back, every sign a key wrote). `before`, `after` and `deleted` keep a run of letters and digits only if it is one of these words, or the part of one that the cursor or the edge of the text cuts; everything else becomes `•`, one per character, blanks kept. Matching is exact, capitals included.
- **The file's size is asked before a start** (`RecordingFile.FULL_BYTES`, 64 KB under the 10 MB limit): at the limit nothing starts and no lone `end` line is written. From 8 MB the start's message says that the file is almost full, at most once a day.
- **One message at a time:** a message of the recorder now replaces the one before it (`KeyboardSwitcher.showToast` with `replace`), so a start right after a stop shows the start.
- **The lines:** `session` has `start` (`key`, `ring`, `auto`), `field` has `imeOptions`, `end` can say `idle`. The PC reader's code did not change; its tests got a made-up session of 0.17.0 (`MadeUpReplay.lines17`).
- **The debug page:** "Forget the apps" under "Delete recording" names the listed apps and empties the list after one question. It neither names nor removes the Google app, and it leaves the owner's stop.

## Found on the emulator and fixed in this package

Three things the emulator showed that the plan did not expect. Each was fixed with a test that failed first.

1. **A pasted word nobody touched was in the file.** Right after a paste through the app's own menu the cursor rests behind the last pasted word, and the keyboard takes that word up as the word being typed. Its `engine` and `bar` lines named it (and forms built on it), and a space typed behind it wrote a `word` line with it. Moving the cursor to the start did the same for the first word. 7.23 only expected this for a word the owner puts the cursor in and changes. **Now:** the lines about the word the keyboard holds (`engine`, `bar`, `word`, and an `undo` or `table` line of such a word) are left out while that word was not typed in this recording and no letter was typed into it or deleted from it since the keyboard took it up. The same holds for the last word of a draft that stood in the box before the recording. A word of this recording that the keyboard takes up again keeps all its lines, and so does the beginning of one. `TypedText.hides` and `knows`; the class is now synchronized, because the `engine` line comes from the thread that looks up suggestions.
2. **While a recording ran, the first key in a browser's address bar was not recorded** when the box before it was a password box: the bar kept the password box's icon until it next got words, and a box without suggestions gets none. The dot is drawn by the box's settings, which are loaded after `Recording.fieldOpened`; 0.16.0 behaves the same. **Now** `Recording.fieldReady` redraws the mark while a recording runs too.
3. **Four tests in `InputLogicTest` that type the made-up recordings of the bench came out with other times**, because the recorder asked the clock once more per line. Only a recording that counts from its last line asks it now, so the file of a recording started by hand is byte for byte what 0.16.0 wrote, plus the two new fields.

What is still not covered by the dots, as 7.23's prices say: a pasted word of which the owner deletes or adds a letter. From that key on the lines name what is left of the word (deleting three letters of a pasted `uçtu` leaves `uçt`, `uç`, `u` in three `engine` lines, with the forms the bar offered).

## Checked on the emulator (2026-12-23)

Android 15 emulator, Turkish keys with English and Swedish, number row shown, recording mode enabled. Every line was run with the debug build and again with the signed `Eklemeli_0.17.0-recording.apk`, installed over the signed `0.16.0-recording`; where the two differ it is said. The message app is the emulator's SMS app; the browser is Firefox with the page `suffix-engine/emulator/fields.html`. All typed and pasted text was made up.

**The list empty.**

| Step | Seen |
|---|---|
| The message app, nothing started yet | the arrow |
| The arrow, then the Record key | the toolbar closes by itself, the dot is red, the message "Recording is on. It stops when you leave this app, or after 15 minutes."; the session line says `start` `key`; the app is on the list |
| A tap on the dot | "Recording stopped.", the ring stands, the `end` line says `key` |
| The app closed and opened again | the ring |
| A tap on the ring | the dot, the same start message; `start` `ring` |
| A hold on the dot, then a tap there | the toolbar opens, the tap closes it, the recording runs on |
| A hold on the ring, then a tap there | the toolbar opens, the tap closes it, nothing starts |
| The browser, not on the list | the arrow; the two taps start there too and put it on the list |
| The password box of the browser, once it is on the list | the incognito icon, as HeliBoard draws it for a password box; back in the text box the ring |

**The start by itself,** with `{"automatic":["org.mozilla.firefox"]}` in the state file and the keyboard restarted.

| Step | Seen |
|---|---|
| The page's text box | the dot and "Recording started by itself. Tap the red dot to stop."; `start` `auto`; the list of apps unchanged |
| The box of several lines | the dot stays; a `field` line of its own (`inputType` 311457 against 295073) |
| The password box, three letters typed | the incognito icon; no line in the file |
| The address bar, two letters typed | the dot at once and both keys in the file (`inputType` 17: the keyboard sees it as an ordinary text box). Before the fix above the first key was missing |
| The message app, its box opened | the recording ends with `app`; the ring stands there (it is on the list) |
| Back in the browser | a new session, `start` `auto`, with its message |
| A tap on the dot | "Recording stopped. It stays off in this app until you tap the red ring."; the state file names the browser under `stopped` |
| The keyboard stopped and started, the browser's box opened | the ring; no new session in the file |
| A tap on the ring | the dot and "Recording is on. In this app it starts by itself again."; `start` `ring`; `stopped` is empty again |
| The message app and back | `start` `auto` again |
| Going to the message app without opening its keyboard, and back | the recording runs on: it ends at another app only when the keyboard opens there, as before |

**Left alone.** A recording that started by itself, the keyboard left open, nothing typed: the `end` line says `idle`, 15 minutes and 7 seconds after the session line (15 minutes after its last line), on both builds. Afterwards the ring stands. Two keys typed then are **not** recorded and the ring stays: a recording starts where a box opens or at a tap on the ring, not at a key. One tap on the ring recorded the next word. This is only observed, as the plan asked; it is not changed.

**The dots.** In the message app, while recording: `Kırmızı balon uçtu` pasted through the app's own menu, the cursor sent to the start and back to the end, three letters deleted, a word typed.

| What | In the file |
|---|---|
| The `field` and `cursor` lines | `••••••• ••••• ••••`, the real lengths, blanks in place |
| `balon`, `Kırmızı`, and `uçtu` before a letter of it was deleted | nowhere (before the fix above: `uçtu` and `Kırmızı` in `engine` and `bar` lines) |
| The three deleted letters | `backspace` lines with `•`; from the first one on, `engine` and `bar` lines name what is left (`uçt`, `uç`, `u`): the price 7.23 names |
| A space and `geldim` typed behind the untouched paste (signed build) | no `word` line for the pasted word; `geldim` with all its lines |
| `geldim` deleted again letter by letter | `backspace` lines with its letters |
| `Evet` typed at the start of an empty box (automatic capital), two letters deleted | `E`, `Ev`, `Eve`, `Evet` in the lines, `t` and `e` in the `backspace` lines |
| The text pasted again and one tap into its first word | one `cursor` line with dots, nothing else |

**The file's size,** padded with lines through `adb`, the keyboard restarted to see it.

| File | Seen |
|---|---|
| 8.5 MB, a tap on the ring | the dot and "Recording is on. The recording file is almost full: share it, then delete it." |
| The same, a second start the same day | the ordinary start message |
| At the limit, a tap on the ring | the ring stays, "Nothing is recorded: the recording file is full. Share it, then delete it.", the file's size unchanged |
| At the limit, the Record key in the toolbar | the same, and the toolbar closes |
| At the limit, the automatic app's box (debug build) | the ring and the same message once; a second box of the page: the ring, no message |

**The debug page** (debug build): "Forget the apps" showed the message app's name as the phone gives it, asked "Forget these apps? The ring shows again after the next recording you start in each.", and after the yes showed "No app yet. …"; the message app showed the arrow again; the automatic app stayed.

**The PC reader:** `suffix-engine/recording.sh` read the recordings of both runs (19 and 12 sessions; ended by `key`, `app` and `idle`, one without an `end` line where the keyboard was reinstalled).

**The APKs:** `.github/check-apks.sh` passes (the normal APK has no recorder, the recording APK has it; same certificate, version code 28). The signed recording APK installed over `0.16.0-recording` and kept the languages, the number row, the recording mode and the old recording; with no state file yet the message app showed the arrow. The signed normal APK, installed over it, shows the arrow in the message app and in the browser although the state file of the recording APK is still there and names both; a password box shows the incognito icon as before.

**Time per key with recording on.** The time from a key to the bar's new words, as the recording's `bar` lines hold it (`ms`), for `değerlendirilemeyeceklerinden` typed three times, 88 bar lines a run, signed builds, the same emulator session, an empty box:

| | middle | nine in ten under | slowest |
|---|---|---|---|
| 0.16.0-recording, run 1 | 150 ms | 205 ms | 328 ms |
| 0.16.0-recording, run 2 | 141 ms | 178 ms | 387 ms |
| 0.17.0-recording, run 1 | 135 ms | 154 ms | 362 ms |
| 0.17.0-recording, run 2 | 129 ms | 147 ms | 582 ms |

No slowdown; the two runs of a build differ as much as the builds do. The emulator is several times slower than a phone, and `docs/wp8-notes.md` measured another number (the debug log's time for one bar), so these are not to be compared with it. The phone is not measured.

**After the review's fixes,** with the rebuilt signed recording APK on a clean package: a recording started on the ring begins `session`, `field`, `key`; `Evet` typed with the automatic capital has its `table` line (`learn`, `evet`); `Final report`, put on the clipboard while nothing was recorded and pasted through the app's menu while recording, then a space and `branch` typed behind it: no line of the session holds a piece of either pasted word, the `field` line reads `Evet ••••• ••••••`, and the questions on the `engine` lines are about `branch` and its beginnings only. The rebuilt normal APK, installed over it, types and shows its forms as before. `.github/check-apks.sh` passes for the rebuilt pair. The longer list above was run with the build before these fixes.

**Seen and not understood.** Twice, with the debug build and nothing being recorded, the browser's text box entered right after its password box kept the password box's bar: the incognito icon and no suggestions, also after three letters were typed. 21 further tries of the same steps did not show it, and no log of a failing try exists. In that state nothing is recorded and no ring shows. It looks like the box the browser reports to the keyboard, not like the recorder (the recorder does not decide whether the bar has suggestions), but that is a guess. Whether 0.16.0 does it is not known.

**Smaller things seen:** the browser opens a box several times in a row, so a session there can begin with two or three `field` lines; right after a paste the first `cursor` line has an empty `before` (the keyboard has not read the new text yet); the file is written in batches, so a line can reach the disk a few seconds after its key. A normal APK installed over the recording one with only the Record key in its toolbar shows an empty toolbar, as before this package.

## Found by the review and fixed

One independent review of the whole branch, after the emulator run. Verdict "with fixes"; each fix has a test that failed first.

1. **What the keyboard asked about a pasted word was written on a later line.** When a word ends, the keyboard asks its English and Swedish dictionaries about it (to decide what the space writes, and when it learns the word), and those questions travel in the `asked` field of the next `engine` line. For a pasted English word that nobody touched, followed by a space and a typed letter, that field named the word. The emulator run had pasted a Turkish word of the pack, which is not asked about. **Now** the questions are kept only for a word that was typed here (`Recording.asksAbout`, asked in `SuffixChain.answer`, `keepsAsTyped` and `learn`). The questions of a typed word that still wait are no longer thrown away when the cursor comes to rest on a pasted word.
2. **`table` lines of words typed with a capital were missing.** The table keeps `Bugün` as `bugün`, and the hidden-word rule compared exactly, so the first word of every sentence lost its `learn` line. The bench rebuilds the owner's table from these lines. **Now** `table` lines are matched capitals aside.
3. **A held backspace through pasted text could uncover the word it stopped in front of** (it deletes two characters at a time after the first twenty, and the last piece could be a blank and a letter), and so could a selection deleted behind a word. **Now** only a deletion that cuts into the word left at the cursor counts as a change of it.
4. **After a tap on the ring the `field` line came after the first key.** The PC reader drops the word that is open at a `field` line, so the first word of every recording started on the ring was lost as a case. **Now** a start on the ring writes the line at once.

Fixing 3 took the `word` line of `her` out of the bench's made-up digit recordings (after a fix of `toge4her` is taken back, the keyboard takes up the letters behind the digit). The stretches of letters beside a digit in a typed word now count as typed words, and those lines are written as in 0.16.0.

Not changed, from the review's smaller points: the normal APK's arrow becomes long-clickable for an accessibility service, with no action behind it; the state file is renamed without a sync, so a power loss right after a stop can lose it; with the bar hidden in the settings the Google app writes a session line and shows the start message at every box and records nothing; a letter typed onto a word that was taken up again and then deleted shows as a dot.

## Decided differently from the plan

- **The made-up recording of the phone's own line tests** (`made-up-recording.txt`) got its two new fields in task 4, not task 8: `RecordingLinesTest` compares the phone's lines with that file word for word.
- **`Recording.markTapped()` does nothing where neither the dot nor the ring is drawn,** and the bar keeps HeliBoard's own line for a tap on the arrow.
- **`KeyboardSwitcher.showToast` got `@JvmOverloads` and a `replace` argument**; on Android 12 and older, where the message is a real toast, the recorder's previous toast is cancelled.
- **The quiet stop** (no "stopped: another app" message when a recording starts by itself in the same moment) is decided in `Recording.fieldOpened`. When HeliBoard's incognito key is switched, `fieldReady` is not called: a recording that ran out while it paused ends there without a message, and nothing starts by itself until the next box opens.
- **`fieldReady` also redraws the arrow's place** when nothing starts, and since the emulator check also while a recording runs.
- **Older tests type what they expect to read.** Three `RecordingTest` tests and two `InputLogicTest` tests expected text in the file that they had put into the box without typing it; 28 more `RecordingTest` tests wrote `engine`, `bar` or `word` lines for words nobody had typed. They now type first (the 28 through a one-letter helper, `touch()`).
- **The lines left out for a word that was not typed,** and the clock asked only by a recording that counts from its last line: see "Found on the emulator" above.

## What only the owner's phone can show

The emulator has no Google app, so the built-in automatic app was never run there; the browser stood in for it through the state file.

1. Gemini's box starts a recording by itself, with its message, and so does the Google app's search box.
2. A stop there (the dot or the Record key) still holds the next day and after a restart of the phone.
3. The first recording's `field` lines: whether Gemini's box and the search box differ in `inputType` or `imeOptions`. If they do, the PC can count them apart.
4. Whether the message at every automatic start is in the way.
5. Whether the ring's tap and the hold for the toolbar feel right with two thumbs, and how often a stray tap starts or stops a recording.
6. Pasting into Gemini while it records: the pasted text should be dots, and nothing about it in the lines until a letter of it is changed.

## Open

- The price that is left with the dots (a pasted word of which a letter is deleted or added) could be closed by leaving out the lines until the word is ended; that would also hide the owner's own corrections of a word typed before the recording, and was not decided.
- A recording does not start at a key after it ended by itself with the keyboard still open (above).
- The text box that kept the password box's bar (above).
- The names on "Forget the apps" rely on the phone telling the keyboard other apps' names; where it does not, the package name is shown.
