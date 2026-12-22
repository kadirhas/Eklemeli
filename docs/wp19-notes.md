# Work package 19 notes: a space after every tap, and fill words of the sentence's language

Design: section 7.19 of `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`. Plan: `docs/superpowers/plans/2026-12-17-wp19-space-after-tap.md`. Built on 2026-12-17 as version 0.13.0 (version code 22).

## In short

- **Every tap that follows the chain rule writes the form and a space,** wherever HeliBoard writes automatic spaces. The end share of goal 1 no longer decides the space. One condition was removed from `InputLogic.onPickSuffixContinuation`; the branch that keeps the word open is still there for text that looks like an address, for a field without automatic spaces (an e-mail address, a password), for automatic spaces switched off, and for a tap in front of a space or a mark that already stands behind the cursor.
- **The share decides the bar's third slot behind the space:** two longer forms and a next-word guess behind a form at which the word ends at least half the time, three longer forms behind any other (`SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds)`). It is asked before the tap itself is counted as a use that ended there. `SuffixChain.AUTO_SPACE_END_SHARE` is now `USUALLY_ENDS_SHARE`, `endsWordAfter` is `usuallyEndsAfter`; formula and value are unchanged.
- **A word opened again by a backspace on the tap's space is an open tapped form:** `handleBackspaceEvent` marks it (`WordComposer.setKeptOpenAfterTap`) when the word that is composing after the backspace is the tapped form. Its letters count as meant, and a wrong letter typed onto it is fixed at the space, as on a form that stayed open before.
- **Fill words:** `SuffixChain.fillWords` asks each of the user's most used words whether it belongs to the sentence's language (`belongsToSentence`), most used first, until it has enough.
- **The engine module is untouched.** The bench on the three recordings gives the same report before and after.

## What changed for the person typing

| Typed | 0.12.1 | 0.13.0 |
|---|---|---|
| `gel`, tap `geliyor` (the word ends there in 20% of uses), then `b` | `geliyorb`, one word | `geliyor b` |
| tap `gel`, tap `geliyor`, tap `geliyorum` | `geliyorum␣`, the first two taps left the word open | `gel␣`, `geliyor␣`, `geliyorum␣`: each tap replaces the form before and its space |
| tap `geliyor`, type `um` | `geliyorum` | `geliyor um`; with one backspace before the `um`: `geliyorum` |
| tap `geliyor`, `.` | `geliyor.` | `geliyor.` |
| tap `geliyor`, Enter | no space before the line break | the same |
| tap `geliyor` behind text that looks like an address | stays open | stays open |
| tap `geliyor` behind `gel` in `gel yarın` | `geliyor yarın` (`yapacak`: `yapacak␣␣yarın`) | `geliyor yarın`, the word stays open (`yapacak` too) |
| tap `yapacak` (60%) | `yapacak␣` | the same |

`␣` is a space. The shares are those of `TestPack`.

## What the pack knows

`ShippedPackTest` (in `suffix-engine/cli`) loads the pack the app ships and asserts that it does not know `the` and `to` and knows `bir`. The fill-word rule asks the pack, not HeliBoard's Turkish dictionaries, whether a word is Turkish, so it holds only while that test passes. It passed before anything was built.

## The bench

`suffix-engine/replay.sh` on the three recordings (2026-12-06, 12-10, 12-15) before the first change and after the last: 1,799 lines each. 123 of them are timings in milliseconds, which differ from run to run. The other 1,676 lines are the same in both runs.

## Fill words: the cost of asking

Left to the builder by the design. Measured with a throwaway unit test: a table whose 32 most used words all fail the filter, so the whole list is walked, took 0.7 ms a call with the test's stand-in dictionaries (0.003 ms with no dictionaries). The plan's line was 2 ms, so the filter is asked every time and nothing is kept between bars. The stand-in dictionaries are not a phone's; in the usual case the walk stops after a handful of words.

## Tests

- **Rewritten, not deleted** (`InputLogicTest`): the eight tests that expected an open word after a tap now expect the space, or reach the open word by a tap and one backspace and keep what they asserted about it (a wrong letter fixed at the space, plain letters read, taps read, the kept letters, the capital of a tapped suggestion). "A deleted automatic space is remembered for the form" still asserts that the share falls, and now that the next tap gets its space all the same.
- **New** (`InputLogicTest`): a mark, Enter, a typed space and a longer form after the space behind a form below the share; such a form in an address field; a held backspace after a tap, also in a field that takes the mark off words.
- **Four of the new ones passed before the change** (the mark, the typed space, the longer form, the address field): the open word of 0.12.1 reached the same text another way. They guard the behaviour; they did not show the change. Fifteen tests failed before the change and pass after it.
- `SuffixBarTest`: three longer forms and then the guess behind a form that usually goes on.
- `SuffixChainTest`: fill words in a Turkish and in an English sentence with two words of English only, a name and a word of both languages; a word that only the typing history of English has does not count as English.
- **Enter in the test field.** The test service took Enter as an action it does not implement. It now has a value for the field's options, and the test asks for a field whose Enter writes a line break.
- **The three made-up recordings** (0.9, 0.11, 0.12) are files as those versions wrote them. The session line of 0.13.0 writes `autoSpaceShare` as 0; the tests put 50 back with the other fields that differ by version.
- **The stand-in dictionaries of `InputLogicTest`** answered `isValidWord` only. They now answer `isWordOfDictionaries` from the same word sets, as real lists would.
- **Run one class at a time.** `InputLogicTest`, `SuggestTest` and `io.github.kadirhas.eklemeli.*` given to one Gradle call hung for 22 minutes without output; each alone ends in under a minute.

## Known limits

- **The price** of the design: an ending typed by hand after a tap needs a backspace first; a word tapped by mistake costs one backspace more; a field left right after a tap keeps a space at its end.
- **A field that takes the mark off words** (a browser's address bar once it holds a search): after the backspace the word is not marked again there, so nothing is open and nothing typed onto it is fixed. The text itself is right.
- **The sentence's language** is taken as the rest of the keyboard takes it. Where that is wrong, the fill words are of the wrong language too (package 16).
- **A slot can stay empty** before a word in a sentence of another language.
- **English words that are Turkish words too** (`is`, `in`, `on`) still show before a word in a Turkish sentence; see "On the emulator".
- **Not tried:** a real phone; landscape; apps other than the SMS app and Firefox; a field that takes the mark off words on a device (unit test only).

## On the emulator

Android 15 emulator, 2026-12-17. Turkish layout with English and Swedish, the number row shown, HeliBoard's typed word in the middle of the bar, the three switches of 7.18 on as an untouched install has them. "Before" is the debug build of 0.12.0 (0.12.1 changed the vibration code only, nothing that is typed here), "after" the final debug build of this package. Each started from cleared data and got the same keys in the same order; the text was read back from the field and the bar was photographed before every tap. Each run began with the line `merhaba nasılsın iyiyim`, so that the keyboard takes what follows for Turkish.

| Keys | Before (0.12) | After (0.13.0) |
|---|---|---|
| `ya`, tap `Yap`, type `bugün`, space | `Yapbugün␣` | `Yap bugün␣` |
| `ya`, tap `Yap`, tap `Yapıyor`, tap `Yapıyorum` | `Yapıyorum␣` (the first two taps left the word open) | `Yapıyorum␣` (each tap wrote its space; the next replaced form and space) |
| `gel`, tap `Geliyor`, backspace, `um`, space | `Geliyorum␣` | `Geliyorum␣` |
| the same again without the backspace | `Geliyorum␣` (the form stayed open: its space had just been deleted) | `Geliyor um␣` |
| `gel`, tap `Geldi`, comma, `sonra`, space | `Geldi, sonra␣` | `Geldi, sonra␣` |
| `gel`, tap `Geldi`, Enter | `Geldi` and a line break, no space between | the same |
| `yaoacak`, tap the fix `Yapacak`, type `bugün`, space | `Yapacakbugün␣` | `Yapacak bugün␣` |
| `gel`, tap a form, four backspaces | `Geliyo` (of `Geliyorum␣`) | `Geli` (of `Geliyor␣`) |
| `gel`, tap a form, backspace held 1.2 s | `G` | empty field |
| Firefox's address bar: `ya`, tap `yap`, `bugün` | `yapbugün` | `yap bugün` |
| Firefox's address bar: `hava`, space, `ya`, tap `yap` | `hava yap` | `hava yap␣` |
| the same, then `bugün` and backspace held 1.2 s | `hava` | `hava yap` |
| the same up to the tap, then four backspaces | `hava` | `hava␣` |

Nothing was written twice in any line, and every line a backspace shortened is a beginning of what stood there.

**The bar behind the space** (pictures): behind `Yap␣` it shows `Yapıyor · Yapma · Yaptık`, behind `Yapıyor␣` it shows `Yapıyorum · Yapıyorsun · Yapıyordu`: three longer forms, as on the open word before. Behind `Geliyor␣`, at which the word ends more than half the time, `Geliyorlar · Geliyorum · bir`: two and a guess. Behind `Yapıyorum␣`, which has one longer form, `bir · Yapıyorumdur · bu`.

**Found and fixed during this run.** The second `Geliyor` above was tapped after its space had been deleted once to go on with the word. The first build of the package still showed `Geliyorlar · Geliyorum · bir` there. Cause: the tapped form is learned as one more use that ended there before the bar is built, and that one use lifted the share over one half again. The share is now asked before the tap is counted (`InputLogic.mChainFormUsuallyEnds`); the final build shows `Geliyorlar · Geliyorum · Geliyorsun`. Test: "the share as it was before the tap decides the bar behind its space".

**The address bar.** The plan expected the address bar to stay as in 0.12, "no automatic space in an address". That was wrong about 0.12: tapped up to `yapıyorum` in the same address bar, 0.12 writes `yapıyorum bugün`. It left `yap` open there because of the share, not because of the field. The conditions for the space are the same in both builds: a field for an address gets no space while its text looks like an address (`example.com/` in the unit test), and a plain word in it does.

**Fill words.** After `geldim dedim geldim dedim` and an English sentence with `the` three times, `to` three times and `is` once:

| The bar before a word | Before (0.12) | After (0.13.0) |
|---|---|---|
| after `Bugün hava çok güzel␣` | `to · the · dedim` | `geldim · dedim · bir` |
| after `This is Zeynep␣` | `to · the · dedim` | `to · the · is` |
| after `The weather in Stockholm␣` | `have · was · where` | the same |
| after `Yarın okula␣` (now `is` was typed twice) | `to · the · dedim` | `geldim · dedim · is` |

- In an English sentence HeliBoard's own guesses usually fill all three places; the fill words only show where it has none, as after a name.
- **`is` shows in a Turkish sentence.** The pack has `is` as a Turkish word, and `in`, `on` and `car` as well (asked of the shipped pack). By the rule a word of both languages shows in both. For someone whose most used English words include these, they can take the places `the` and `to` held.

**A recording of 0.13.0** made on the emulator (44 keys, three taps, one deleted space): the session line has `autoSpaceShare` 0, the three `pick` lines have `autoSpace` true, and `recording.sh` and `replay.sh` on the PC read the file.

**The signed builds.** The release and the recording APK of 0.13.0, built and signed locally, pass `.github/check-apks.sh` (no recorder in the normal one, the same certificate, version code 22). The release build of that moment (before the review's fixes) installed over a signed 0.12.1 on the emulator kept its settings and its learned words (12 own words in the loader's line) and wrote `yani bugün` for a tapped `yani` and a typed `bugün`, `Yapıyorum` by three taps, and `Geliyorum` for a tap, a backspace and `um`.

Runs (`before.tsv`, `after.tsv`), bar pictures and the APKs are kept outside the repository.

## After the review

One independent review of the whole branch followed the emulator run. What it found and what was done:

- **A crash waiting to happen, fixed.** The bar behind a tap's space is finished on another thread, when the guesses for the next word arrive. When they took longer than 200 ms and a key had taken the space meanwhile, there was no form left to build the bar from, and the keyboard would have stopped. It came in with the fix above; `InputLogic.barBehindTheTapsSpace` now reads the form once and hands the guesses back as they are when it is gone. Test: "the bar behind a tap's space is asked for after the space is gone".
- **A second space in the middle of a text, fixed.** A word tapped in front of a space or a mark that already stood there got its own space as well (`geliyor␣␣yarın`, a space before a dot). 0.12 did this behind a form at which the word usually ends; with a space after every tap it would have been every tap. Now such a tap writes no space and leaves the word open. Test: "a tap in front of a space or a mark writes no second space".
- **The setting's description** still said that a tap keeps the word open. Rewritten in the three languages.
- **Not changed: two spaces after a tap make no dot.** After a tap the first typed space is taken as the one that is already there, and it does not count as the first of two. That is the rule 7.15 set for a typed space behind a space the keyboard wrote. Until now it held behind a form at which the word usually ends, now behind every tap. The owner decided on 2026-12-17 that the first typed space after a tap shall count as the first of two. Built as 0.13.1: the space that is swallowed starts the countdown HeliBoard uses for its double-space dot (`handleSeparatorEvent`); test "a space typed twice after a tap makes a dot", which moves the test clock forward first, because near zero every space counts as the second of two. After tap, backspace and a typed space, the next space is still taken as the tap's space, so the dot comes with the third.
- **Not changed: the bench on the PC** leaves a word out when its tapped form was opened again by a backspace ("reopened", no fix expected). Since 0.13.0 the phone does fix a wrong letter there, so these words are not judged by the bench. It reads the files without error.
- **On the emulator once more, with the final builds.** The debug build from cleared data typed the ten lines of the table above to the same text as before the review. In the middle of a text: `Gel yarın`, the cursor moved behind `Gel`, a tap on `Geliyor` gives `Geliyor yarın` with one space, and a tap on `Geliyorlar` after it `Geliyorlar yarın`; in `Gel yarın.` a tap on `yarınki` behind `yarın` gives `Gel yarınki.` with no space before the dot. The signed release build, made again from the final code and installed over the earlier one, chained three taps (`Yani`, `Yanin`, `Yaninde␣`) and wrote `Gelirim yarın` for a tap behind `Gel` in `Gel yarın`. Both signed builds pass `.github/check-apks.sh`.

## Changed in 0.14.1

Reported by the owner from the phone on 0.14.0: holding backspace after a word written with taps on the bar deleted two letters and then wrote the word again (`başkası` became `başkabaşk`), in Firefox's address bar and in the chat box of another app, on every try. A typed word was not affected, and they had not seen it before 0.13.

- **Why only tapped words, and only since 0.13.0.** A tapped word gets its space at once (7.19). A held backspace then starts outside an open word: it takes the space and goes on through a word that is already written. For that HeliBoard deletes one character, asks the app for the word at the cursor and marks it again, at every repeat of the key (`restartSuggestionsAfterDelete`). A word that is still being typed is only shortened and nothing is asked.
- **What was seen** in Firefox 161's address bar on the Android 15 emulator, with log lines in a debug build:
  1. Right after a deletion the field answers with the text and the cursor from before it. HeliBoard notices that its own copy differs (`cached text out of sync, reloading`) and replaces its correct copy with the outdated one. It then marks the outdated word, which is one letter longer than the text.
  2. The next question, from the bar's update, gets the right text. HeliBoard reloads again; this empties its copy of the marked word while the word stays open on the keyboard's side.
  3. The next repeat shortens the open word. With the copy empty, the whole word is counted as new and the cursor is taken to be a word's length further on (9 became 18).
  4. The delayed step that marks the word at the cursor then asks for a mark behind the end of the text (9 to 18 on a text of 9). The field takes the mark off.
  5. Not seen on the emulator, also not with its processor kept busy: the next repeat coming before the keyboard notices. It shortens the word it believes open, and the field, which has no mark, writes it as new text behind the old one.
- **The 0.3.1 explanation is corrected by this.** There it was concluded from the doubled text that such a field takes the mark off by itself. It takes it off because the keyboard asks for a mark behind the end of the text. The 0.3.1 change stays as it is: it closes the word once the field has reported the lost mark with an unchanged cursor.
- **Fix.** While the backspace key repeats and no word is open, the keyboard only deletes: it does not ask for the word at the cursor, does not mark it, and does not unlearn it (`InputLogic.handleBackspaceEvent`). The word left at the cursor is marked by the delayed step, 100 ms after the last repeat; each repeat puts that step off. A hold that only took the space of a tap leaves the tapped form open as a single backspace does. HeliBoard already skips the same three things in a field it has measured as slow.
- **Verified.** `InputLogicTest`, section "a held backspace over words that are not open": the fake field can answer late after a deletion and takes off a mark that starts behind its text (`Shadows.kt`), both as seen above. Played in the order of the emulator's log, the test got `geliyorlageliyorl` before the change. Five tests, three of which failed before the change; the class has 272 and one fails as before, HeliBoard's own Hangul test. On the emulator with the change, six lines in Firefox's address bar (taps, then a hold or single backspaces): during a hold only deletions are sent, the mark comes after it, single backspaces behave as before.
- **Not verified.** The doubled word never came out on the emulator, so that it is gone is shown by the test, not on a device; the owner's phone is the check, in Firefox and in the other app. The other app's field was not looked at; that it answers late in the same way is a guess.
- **What is left.**
  - A single backspace still asks for the word and marks it at once. Fast single presses in such a field can still mark an outdated word; the worst seen is that one press deletes nothing.
  - If a field still answers with old text 100 ms after the last repeat, the word marked after the hold is outdated, and the next letter typed onto it can bring a deleted letter back.
  - Firefox's address bar also puts deleted characters back by itself during a fast hold (its cursor went from 6 to 8 while only deletions were sent) and takes them away again; the keyboard does not cause that.

### The keyboard stopped and came back

Reported with the same message: since about 0.13 the keyboard sometimes "flashes a bit, like it was shutting down and opening up very quickly", a few times, not at will. This is not a change of 0.13 or 0.14; it is in HeliBoard's own code and shows on Android 17.

- **What the phone had recorded.** Five crash reports (HeliBoard writes one per crash; a released build offers them in the settings only with "Debug Mode" on): three of 0.13.1 on 2026-12-19, two of 0.14.0 on 2026-12-22, the owner's phone with Android 17. All five have the same error and the same path: `LatinIME.onConfigurationChanged`, `KeyboardSwitcher.updateKeyboardTheme`, `LatinIME.setInputView`, `updateSoftInputWindowLayoutParameters`, `Window.setAttributes`, and there `IllegalArgumentException: ... DecorView[InputMethod] not attached to window manager`. In all five the keyboard's service had been created 30 to 70 ms before, in the same process as before (the log lines of the earlier use are still there), in four of them minutes after the last use.
- **Cause, as far as it is known.** `KeyboardSwitcher` outlives the service and still holds the view of the service before. So at the first change of configuration the new service builds its view at once and sets the height of its window (`ViewLayoutUtils.updateLayoutHeightOf`). `Dialog.onWindowAttributesChanged` passes that on to the screen whenever the dialog knows its view, and the screen refuses a view that is not attached. Why Android 17 leaves the keyboard's dialog knowing a view that is not on the screen at that moment was not found out (a first showing that was turned down is one way to get there); Android 15 on the emulator was not seen to do it.
- **Fix.** `updateLayoutHeightOf(Window, ...)` keeps the height in the window's attributes, as before, and catches the refusal with a line in the log. The height is used when the window is put on the screen.
- **Verified.** `WindowHeightTest`: a dialog's window whose view was taken off the screen got the same error before the change and takes the height after it; a window on the screen takes it as before.
- **Not verified.** That the flashes end. They cannot be made at will and the emulator has no Android 17. The check is the phone: no new crash report with this path after 0.14.1 (Settings, Advanced, Debug settings, "Debug Mode", then open the settings again). If the window then comes up with a wrong height once, the line `the window is not on the screen` in the log of a later report would say that this path was taken.
- **Not changed.** `KeyboardSwitcher` still keeps the view of a service that is gone.

