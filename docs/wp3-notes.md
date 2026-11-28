# Work package 3 notes

Date: 2026-11-27. Plan: `docs/superpowers/plans/2026-11-27-wp3-suffix-bar.md`. Released as version 0.2.0; corrected in 0.2.1 (see "Changed in 0.2.1").

## What the keyboard does now

For Turkish, with "Suffix suggestions" switched on (Settings → Text correction; on by default):

- **While a word is typed**, the bar shows the engine's most likely longer forms of it.
- **A tap on a form that usually continues** (the word ends there less than half the time) makes that form the word being typed. Nothing is committed and no space is added; letters and further taps extend it.
- **A tap on a form that usually ends the word** commits it and adds a space at once.
- **Right after such a space**, the bar shows two continuations of the word and the best next-word guess. A tap on a continuation replaces the form and the space.
  - Backspace removes the space and reopens the word.
  - A space typed there is not doubled.
  - Punctuation typed there attaches to the word.
- **Every tapped Turkish word follows this rule**, not only the engine's own continuations: HeliBoard's spelling corrections and next-word guesses too, as long as the pack knows the word and it does not come from another language's dictionary.
- **An auto-correction keeps the centre slot.** Engine suggestions are never applied automatically.
- **Other languages share the bar** when one of their suggestions starts with the typed letters: two slots for the language the sentence is in, one for the other.

With the setting off, with no Turkish among the enabled languages, or while the language pack has not loaded, the keyboard behaves as HeliBoard.

![The suffix bar on an Android 15 emulator](images/wp3-emulator.png)

The screenshot shows, top to bottom: `Yap` typed; `Yapıyor` tapped, word still open; `Yapıyorsun` tapped, space added; backspace, word open again; `Yapıyorsunuz` tapped; `b` typed after the automatic space; `b` deleted and a full stop typed.

## How it is built

- **Engine.** The pack is compiled into one block of bytes that is read in place (`CompiledPack`), so it can be memory-mapped and uses no Java heap. Prefixes shared by more than 1,000 forms have their answers computed when the pack is built.
- **Pack.** `app/src/main/assets/suffixchain/tr.pack`, 30.3 MB, 537,358 forms, stored uncompressed in the APK. Built by `suffix-engine/build-release-pack.sh` from all occurrences in the frequency list.
- **App.** The engine is included as a Gradle composite build. Eklemeli's code is in `io.github.kadirhas.eklemeli` (`SuffixChain`, `SuffixBar`). HeliBoard's files have these hooks, each marked "Eklemeli":
  - `Suggest.kt`: mixes continuations into the suggestions.
  - `InputLogic.java`: what a tap on a continuation does; the bar and the handling of space and punctuation after an automatic space.
  - `LatinIME.java`: starts loading the pack.
  - `Settings.java`, `Defaults.kt`, `SettingsValues.java`, `TextCorrectionScreen.kt`: the setting.

## Verified

| What | How | Result |
|---|---|---|
| Engine and tools | `suffix-engine`: `./gradlew test` | 65 tests pass |
| Same suggestions as before the new format | every row of the evaluation tables compared with the previous run | identical |
| Speed on the PC | `eval.sh`, 75,850 distinct prefixes | mean 1.9 µs, slowest 0.16 ms |
| Loader and bar rules | `SuffixChainTest`, `SuffixBarTest` | 14 tests pass |
| What the bar shows | `SuggestTest`, 7 new tests | 36 of 36 pass |
| What a tap does | `InputLogicTest`, 18 new tests | 81 of 82 pass; the one failure, `insertLetterIntoWordHangulFails`, also fails without these changes |
| Other HeliBoard tests that start the keyboard or parse layouts | 8 test classes | 37 of 38 pass; the one failure, `detectEmojiAtStartFails`, also fails without these changes |
| On a device | Android 15 emulator, system language Turkish, debug APK | the sequence in the screenshot; no crash in the log |

## Changed in 0.2.1

Reported by the owner from the phone: after the typo `kwndim`, tapping the offered `kendim` added no space and showed no further suggestions. The rule in 0.2.0 applied only to suggestions that came from the engine; `kendim` came from HeliBoard's spell-checker and took HeliBoard's own path, whose space appears only with the next letter. Since 0.2.1 the rule applies to every tapped word the pack knows. Checked on the emulator: `Kwndim`, tap `Kendim` → the word stays open and the bar shows `Kendime`, `Kendimi`, `Kendimiz`; tap `Kendimi` → space added, bar shows its continuations.

## Not verified

- **On a real phone.** The owner's phone is the next test.
- **Speed and loading time on a device.** The bar appeared without visible delay on the emulator, but nothing was timed there.
- **Turkish, English and Swedish enabled together on a device.** The sharing rule is covered by unit tests only.
- **The next-word slot after an automatic space.** On the emulator HeliBoard had no next-word guesses to offer, so the third slot showed a continuation.
- **HeliBoard's whole test suite in one run.** It hangs in HeliBoard's own start-up code under the test runner, with or without these changes, so the classes were run separately.

## Known limits

- **Size.** The release APK grows by about 30 MB because the pack is stored uncompressed.
- **A tapped form that ends the word is recorded in HeliBoard's typing history** even if the user then continues it with another tap. Fixed in 0.4.0: the shorter form is taken back.
- **Capital i.** Continuations follow Turkish capitalisation rules. Deciding I or İ per word across languages is work package 4.
- Learning from the user's picks and from deleted automatic spaces is work package 6; foreign stems are work package 5.
