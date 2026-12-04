# Recording Mode Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A second APK, `Eklemeli_<version>-recording.apk`, with a mode behind the hidden debug settings that, while switched on from a toolbar key, writes the whole typing history (keys with touch points, the bar, fixes, undos) to a text file on the phone, stops by itself, and can be shared; plus a reader on the PC that prints a summary of a recording.

**Architecture:** A build type `recording` is `release` plus the recorder; the normal `release` APK gets an empty stand-in. The recorder's code lives in `io.github.kadirhas.eklemeli.recording` under `app/src/recorder/`: the rules for when recording runs (`RecordingState`, no Android), the file (`RecordingFile`), the text of each line (`RecordingLines`), and one object the keyboard calls (`Recording`). HeliBoard's files get one-line marked calls at the places where the swipe-typing study already has its calls. The PC reader is a new command of `suffix-engine/cli`; the two sides share one made-up recording as a test fixture.

**Tech Stack:** Kotlin/Java in the `app` module, `kotlinx.serialization.json` (already a dependency of the app) for the lines, Robolectric tests (`InputLogicTest`, `io.github.kadirhas.eklemeli.*`), `suffix-engine/cli` (plain Kotlin, JUnit 5), the Android 15 emulator.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` section 7.12.

## Global Constraints

- Nothing is recorded while the mark is not on screen, or in a field for a password. Every recording call starts with one check, and with recording off that check is all that runs.
- Recording stops when the key is tapped again, when a field of another app opens, 15 minutes after it was switched on, when the file reaches 10 MB, when the mode is switched off, and when the keyboard is restarted. It never starts by itself.
- It pauses (nothing recorded, no dot, the 15 minutes keep running) in a password field, a no-learning field, with HeliBoard's incognito mode on, in an email-address field, in a field that is not for text, and whenever the bar is not on screen.
- The file is `recording/recording.txt` under `Context.getNoBackupFilesDir()`. It leaves the phone only through Share. The typing thread never waits for the disk.
- Pasted text is recorded as a length only. The personal table is not part of the file.
- The normal APK carries no recorder: `app/src/recorder/` is compiled into the build types `recording`, `debug`, `debugNoMinify` and `runTests`; `release` and `nouserlib` get `app/src/noRecorder/`. Every function of `Recording` that shared code calls exists in both folders with the same signature; from Task 2 on, `./gradlew :app:compileReleaseKotlin :app:compileReleaseJavaWithJavac` passes at every commit.
- `suffix-engine/engine` gets no change. Changes to HeliBoard's own files are small and marked `// Eklemeli`.
- The repository holds only a made-up recording. Repository text contains only Eklemeli content.
- Run test classes separately (`--tests`); HeliBoard's full run hangs. Every shell call starts with `. suffix-engine/env.sh; export ANDROID_HOME=<toolchain>/android-sdk`.
- Version 0.7.0, `versionCode` 11. Work on the branch `wpR-recording-mode`; no merge, push or tag without the owner's word.

## Review Focus

1. The file cannot be written (storage full, folder gone): recording stops with a message, the keyboard keeps typing. Task 4 test `a file that cannot be written stops recording and does not throw`.
2. Typed text with a line break, a quote, an emoji or `ğ`: it stays one line and reads back the same. Task 5 test `text with a line break and a quote stays one line`.
3. The Record key is tapped in a password field, or incognito mode is switched on in the middle of a recorded field: no recording, no dot, at once. Task 3 test `the key in a password field does not start`, Task 6 test `incognito switched on in the field pauses at once`.
4. Share is pressed while recording runs: the shared copy ends with a whole line. Task 4 test `a copy made while lines are queued holds whole lines only`.
5. The phone sleeps during the 15 minutes: recording is over when it wakes, although no timer fired. Task 6 test `after 15 minutes the first event stops recording even if the timer did not fire`.

---

## The lines of the file

One JSON object per line. Every line has `e` (the kind) and `t` (milliseconds since the session's first line). The names are fixed here because the phone and the PC must agree.

| `e` | Fields |
|---|---|
| `session` | `at` (local date and time, ISO), `version`, `versionCode`, `app` (package), `languages` (list), `settings`: `autoCorrection`, `autoSpaceShare` (the automatic-space share of 7.3), `autospaceAfterPunctuation`, `personalised`, `oneHanded`, `landscape` |
| `keyboard` | `id` (which keyboard: letters, shifted, symbols…), `width`, `height`, `n` (since 0.7.1: the number of this keyboard in its session, from 1), `keys`: list of `c` (code), `l` (what it writes), `x`, `y`, `w`, `h` in pixels. Since 0.7.1 `keys` is there only the first time a session writes a keyboard; later the line names it by `n` |
| `field` | `kind` (`FieldKind.word`), `inputType`, `before` (up to 100 characters), `after` (up to 40) |
| `key` | `c`, `out` (what it wrote), `x`, `y` (absent without a touch point), `repeat`, `popup` (true when the event has no touch point) |
| `backspace` | `deleted` (the text that went), `what` (`letter`, `selection`, `word`), `repeat` |
| `engine` | `typed`, `fix` (or null), `forStart`, `fixes` (the first three of `PersonalEngine.Answer.fixes`: `w`, `score`), `source` (`PersonalEngine.Source` name), `inPackDicts`, `inOtherLanguage`, `packSentence` (`SuffixChain.wordsBeforeShowPackLanguage`), `barSentence` (`sentenceIsInPackLanguage`), `mayWrite`, `stockCorrection`, `continued` |
| `bar` | `words`: list of `w`, `kind` (`typed`, `continuation`, `fix`, `fill`, `heliboard`), `own` (since 0.7.1 the first six words only); `of` (since 0.7.1: how many words the list had); `willWrite` (index, or -1), `stock` (the word to write is HeliBoard's own correction), `ms` (since the last `key` or `backspace`) |
| `pick` | `slot`, `w`, `kind`, `open`, `autoSpace` |
| `word` | `typed`, `written`, `by` (`typed`, `engine`, `heliboard`, `pick`, `capital`), `sep` |
| `undo` | `what` (`fix`, `autospace`), `back` (what was put back) |
| `cursor` | `from`, `to`, `selEnd`, `before` (100), `after` (40) |
| `other` | `kind` (`paste`, `clipboard`, `slide`, `voice`, `text`), `len` (absent if not known), `w` (for `slide` and `text` only) |
| `view` | `which` (`emoji`, `clipboard`), `open` |
| `table` | `what` (`learn`, `unlearn`, `forget`, `spaceWrong`), `w` |
| `end` | `why` (`StopReason.word`) |

`by` is decided in this order: a tapped slot is `pick`; written equal to typed is `typed`; written equal to the fix of the last `engine` line whose `mayWrite` was true is `engine`; written differing from typed only in the first letter's capital is `capital`; anything else is `heliboard`.

The made-up recording (Task 5 creates it at `suffix-engine/cli/src/test/resources/made-up-recording.txt`, exactly these 21 lines):

```
{"e":"session","t":0,"at":"2026-01-05T20:15:00","version":"0.7.0","versionCode":11,"app":"com.example.chat","languages":["tr","en","sv"],"settings":{"autoCorrection":true,"autoSpaceShare":50,"autospaceAfterPunctuation":false,"personalised":true,"oneHanded":false,"landscape":false}}
{"e":"keyboard","t":0,"id":"letters","width":1080,"height":760,"n":1,"keys":[{"c":121,"l":"y","x":540,"y":0,"w":98,"h":150},{"c":97,"l":"a","x":0,"y":150,"w":98,"h":150}]}
{"e":"field","t":1,"kind":"text","inputType":1,"before":"","after":""}
{"e":"key","t":900,"c":121,"out":"y","x":588,"y":70,"repeat":false,"popup":false}
{"e":"key","t":1100,"c":97,"out":"a","x":50,"y":220,"repeat":false,"popup":false}
{"e":"engine","t":1105,"typed":"ya","fix":null,"forStart":false,"fixes":[],"source":"PACK","inPackDicts":false,"inOtherLanguage":false,"packSentence":false,"barSentence":true,"mayWrite":false,"stockCorrection":false,"continued":true}
{"e":"bar","t":1121,"words":[{"w":"ya","kind":"typed","own":false},{"w":"yap","kind":"continuation","own":false},{"w":"yapıyorum","kind":"continuation","own":true}],"of":3,"willWrite":-1,"stock":false,"ms":21}
{"e":"pick","t":2000,"slot":2,"w":"yapıyorum","kind":"continuation","open":true,"autoSpace":true}
{"e":"backspace","t":2600,"deleted":" ","what":"letter","repeat":false}
{"e":"undo","t":2600,"what":"autospace","back":"yapıyorum"}
{"e":"table","t":2900,"what":"spaceWrong","w":"yapıyorum"}
{"e":"key","t":2900,"c":100,"out":"d","repeat":false,"popup":true}
{"e":"bar","t":2934,"words":[{"w":"yapıyorumd","kind":"typed","own":false}],"of":1,"willWrite":-1,"stock":false,"ms":34}
{"e":"word","t":4000,"typed":"yaoacak","written":"yapacak","by":"engine","sep":" "}
{"e":"undo","t":4500,"what":"fix","back":"yaoacak"}
{"e":"word","t":5000,"typed":"yaoacak","written":"yaoacak","by":"typed","sep":" "}
{"e":"cursor","t":6000,"from":18,"to":3,"selEnd":3,"before":"yap","after":"ıyorumd yaoacak "}
{"e":"other","t":7000,"kind":"paste","len":12}
{"e":"view","t":8000,"which":"emoji","open":true}
{"e":"view","t":9000,"which":"emoji","open":false}
{"e":"end","t":12000,"why":"time"}
```

---

### Task 1: HeliBoard's swipe-typing study is switched off

**Files:**
- Modify: `app/src/main/java/helium314/keyboard/latin/utils/GestureDataGathering.kt`, `GestureDataGatheringSettings.kt`, `app/src/main/java/helium314/keyboard/settings/screens/MainSettingsScreen.kt` (line 85), `app/src/main/java/helium314/keyboard/settings/SettingsActivity.kt` (line 147)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/StudyIsOffTest.kt`

**Interfaces:**
- Produces: `const val STUDY_IS_OFF = true // Eklemeli` at the top of `GestureDataGathering.kt`.

- [ ] **Step 1: Write the failing tests** (Robolectric, with `JniUtils.sHaveGestureLib = true` and the study's switch set on in the settings, so that only the constant holds it back):
  - `the study never records`: `setUseBackgroundGathering(context, textFieldInfo)` is `false`.
  - `the study's test field is an ordinary field`: `GestureDataGatheringSettings.isInActiveGatheringMode(infoWithTheStudysOption)` is `false`.
  - `the study's toolbar key is never offered`: `"BACKGROUND_GATHERING,true".filterBackgroundGatheringToolbarKeys(prefs)` is empty.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "io.github.kadirhas.eklemeli.StudyIsOffTest"`. Expected: 3 failures.
- [ ] **Step 3:** Make the three functions answer "off" first when `STUDY_IS_OFF`, and add `&& !STUDY_IS_OFF` to the two conditions that show the study's page and its reminder pop-up. No study code is deleted and the manifest entry stays.
- [ ] **Step 4:** Run the test class. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: HeliBoard's swipe-typing study is switched off`.

### Task 2: Two APKs

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `.github/check-apks.sh` (add with `git add -f`)
- Modify: `app/build.gradle.kts` (build types and source sets), `.github/workflows/release-apk.yml`, `.github/release-notes.sh`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecorderIsHereTest.kt`

**Interfaces:**
- Produces: in both folders `object Recording { const val AVAILABLE: Boolean }` (`true` in `recorder`, `false` in `noRecorder`); later tasks add every function to both, empty in `noRecorder`. In `recorder` also `const val SHARED_NAME = "eklemeli-recording-"`, the start of the shared file's name (Task 4 uses it), which is the string `check-apks.sh` looks for.
- Decisions:
  - `create("recording") { initWith(getByName("release")); versionNameSuffix = "-recording" }`, with `matchingFallbacks += "release"` if a dependency needs it. The file name comes out as `Eklemeli_<version>-recording.apk` by the existing naming.
  - Source sets: `src/recorder/java` and `src/recorder/res` for `recording`, `debug`, `debugNoMinify`, `runTests`; `src/noRecorder/java` for `release`, `nouserlib`. Manifest entries of the recorder (Task 8) are merged into the same four build types and into no other.
  - `.github/check-apks.sh <release.apk> <recording.apk>` exits non-zero unless `SHARED_NAME`'s text is absent from the first APK's `classes*.dex` and present in the second's, and both APKs have the same signing certificate and the same `versionCode`.
  - The workflow builds `:app:assembleRelease :app:assembleRecording`, prints both certificates, runs `check-apks.sh` before publishing, and attaches both files. `release-notes.sh` ends every release text with one sentence: the `-recording` file is the same keyboard with a recording mode for the developer's own analysis of typing; everyone else takes the `-release` file.

- [ ] **Step 1: Write the failing test** `the test build has the recorder`: `assertTrue(Recording.AVAILABLE)`.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "io.github.kadirhas.eklemeli.recording.RecorderIsHereTest"`. Expected: does not compile.
- [ ] **Step 3:** Add the build type, the source sets and the two `Recording` objects.
- [ ] **Step 4:** Run the test. Expected: PASS. Run `./gradlew :app:compileReleaseKotlin`. Expected: success.
- [ ] **Step 5:** With the signing values loaded into the environment, run `./gradlew :app:assembleRelease :app:assembleRecording`. Expected: `Eklemeli_0.6.0-release.apk` and `Eklemeli_0.6.0-recording.apk`; `aapt2 dump badging` gives `versionName='0.6.0'` and `versionName='0.6.0-recording'`, the same package name and `versionCode`.
- [ ] **Step 6:** Write `check-apks.sh` and change the workflow and `release-notes.sh`. Run `sh .github/release-notes.sh 0.6.0`. Expected: the 0.6.0 text followed by the sentence. (`check-apks.sh` cannot pass yet: nothing uses `SHARED_NAME` before Task 4. It is run in Task 10.)
- [ ] **Step 7:** Commit: `build: a second APK, -recording, that will carry the recording mode`.

### Task 3: When recording runs (`RecordingState`)

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingState.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingStateTest.kt` (plain JUnit, no Robolectric)

**Interfaces:**
- Produces:
  ```kotlin
  enum class StopReason(val word: String) { KEY("key"), OTHER_APP("app"), TIME("time"), SIZE("size"), FILE("file"), MODE_OFF("off") }
  enum class FieldKind(val word: String) { TEXT("text"), PASSWORD("password"), NO_LEARNING("noLearning"), EMAIL_ADDRESS("email"), NOT_TEXT("notText") }
  class RecordingState(private val now: () -> Long) {
      val isOn: Boolean
      val startedAt: Long
      /** false, and stays off, unless [field] is TEXT. */
      fun start(app: String, field: FieldKind): Boolean
      fun stop()
      /** OTHER_APP if recording was on and [app] is not the app it was started in (it is then off); else null. */
      fun fieldOpened(app: String?, field: FieldKind): StopReason?
      /** true once LIMIT_MS have passed since start; the caller stops. */
      fun expired(): Boolean
      /** on, and the field last opened is TEXT. */
      val fieldAllows: Boolean
      companion object { const val LIMIT_MS = 15 * 60 * 1000L }
  }
  ```

- [ ] **Step 1: Write the failing tests** with `var clock = 0L; val state = RecordingState { clock }`:
  - `off until started`: `isOn` false, `fieldAllows` false, `expired()` false.
  - `the key in a password field does not start`: `start("a", FieldKind.PASSWORD)` is false and `isOn` false; the same for `NO_LEARNING`, `EMAIL_ADDRESS`, `NOT_TEXT`.
  - `a field of another app stops it`: after `start("a", TEXT)`, `fieldOpened("b", TEXT)` is `OTHER_APP` and `isOn` false; `fieldOpened(null, TEXT)` likewise.
  - `another field of the same app keeps it on`: `fieldOpened("a", TEXT)` is null, `isOn` true.
  - `a password field of the same app pauses and an ordinary one resumes`: after `fieldOpened("a", PASSWORD)` `isOn` true and `fieldAllows` false; after `fieldOpened("a", TEXT)` `fieldAllows` true.
  - `fifteen minutes`: `clock = LIMIT_MS - 1` → `expired()` false; `clock = LIMIT_MS` → true.
  - `the pause does not stop the clock`: start, `fieldOpened("a", PASSWORD)`, `clock = LIMIT_MS` → `expired()` true.
  - `a second start begins a new fifteen minutes`: start, stop, `clock = 1000`, start → `startedAt == 1000`.
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "io.github.kadirhas.eklemeli.recording.RecordingStateTest"`. Expected: does not compile.
- [ ] **Step 3:** Implement `RecordingState`. `isOn` is `@Volatile`.
- [ ] **Step 4:** Run the test class. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: the rules for when the recording mode records`.

### Task 4: The file (`RecordingFile`)

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingFile.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingFileTest.kt` (plain JUnit with a temporary folder)

**Interfaces:**
- Consumes: `StopReason` (Task 3).
- Produces:
  ```kotlin
  class RecordingFile(val file: File, private val limit: Long = LIMIT_BYTES, private val onStop: (StopReason) -> Unit) {
      /** Queues a line and returns at once. Lines queued after onStop was called are dropped. */
      fun append(line: String)
      /** Asks the writer thread to put the queue on disk; does not wait. */
      fun flush()
      /** Waits until everything queued is on disk (tests, Share, Delete). */
      fun awaitWritten()
      val size: Long
      fun delete()
      /** A copy named <Recording.SHARED_NAME><yyyy-MM-dd>.txt in [folder], ending with a whole line. */
      fun copyTo(folder: File, date: java.time.LocalDate): File
      companion object {
          const val LIMIT_BYTES = 10L * 1024 * 1024
          fun of(context: Context) = File(context.noBackupFilesDir, "recording/recording.txt")
      }
  }
  ```
  One writer thread; `onStop(SIZE)` once when a line would take the file past `limit`, `onStop(FILE)` once when writing throws.

- [ ] **Step 1: Write the failing tests:**
  - `lines are appended in order, one per line`: append `a`, `b`, `awaitWritten()` → file text is `"a\nb\n"`.
  - `a second file object continues the same file`.
  - `at the limit recording is told to stop and the line that does not fit is not written`: `limit = 10`, append `"12345"`, `"123456"` → `onStop` got `SIZE` exactly once, file text is `"12345\n"`.
  - `a file that cannot be written stops recording and does not throw`: `file` is a path below an existing plain file → `append("a")`, `awaitWritten()` → `onStop` got `FILE` exactly once, no exception.
  - `delete removes the file and size is 0`.
  - `a copy made while lines are queued holds whole lines only`: append 1,000 lines, call `copyTo` without waiting → the copy's text ends with `"\n"` and its name is `eklemeli-recording-2026-01-05.txt` for that date.
  - `append returns while the disk is slow`: 10,000 appends return in under 200 ms before `awaitWritten()`.
- [ ] **Step 2:** Run `--tests "io.github.kadirhas.eklemeli.recording.RecordingFileTest"`. Expected: does not compile.
- [ ] **Step 3:** Implement `RecordingFile` (UTF-8; the folder is created on first write).
- [ ] **Step 4:** Run the test class. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: the recording file, written in the background with a size limit`.

### Task 5: The text of each line (`RecordingLines`) and the made-up recording

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingLines.kt`, `suffix-engine/cli/src/test/resources/made-up-recording.txt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingLinesTest.kt` (plain JUnit)

**Interfaces:**
- Produces: `object RecordingLines` with one function per kind of the table above, each taking `t: Long` first and plain values after it (no Android types), returning the line without the line break. Names: `session`, `keyboard`, `field`, `key`, `backspace`, `engine`, `bar`, `pick`, `word`, `undo`, `cursor`, `other`, `view`, `table`, `end`; plus `fun decidedBy(typed: String, written: String, picked: Boolean, engineFix: String?): String` for the `by` rule. Helper types: `class KeyRect(val code: Int, val label: String, val x: Int, val y: Int, val w: Int, val h: Int)`, `class BarWord(val word: String, val kind: String, val own: Boolean)`, `class FixScore(val word: String, val score: Double)`.

- [ ] **Step 1:** Create the made-up recording with the 21 lines given above.
- [ ] **Step 2: Write the failing tests:**
  - `every kind writes the fields of the made-up recording`: for each kind, build a line with the function and compare its set of field names (also inside `settings`, `keys`, `words`, `fixes`) with the first line of that kind in `../suffix-engine/cli/src/test/resources/made-up-recording.txt`. For `key` compare with the line that has a touch point; a second assertion: `key` without a touch point has no `x` and `y` and `popup` true.
  - `text with a line break and a quote stays one line`: `word(5, "a\n\"b", "ğ😀", "typed", " ")` contains no `'\n'`, and parsed back gives the same four strings.
  - `who decided`: `decidedBy("yap", "yapacak", true, null) == "pick"`; `("yap", "yap", false, "yapı") == "typed"`; `("yaoacak", "yapacak", false, "yapacak") == "engine"`; `("in", "İn", false, null) == "capital"`; `("teh", "the", false, null) == "heliboard"`.
- [ ] **Step 3:** Run `--tests "io.github.kadirhas.eklemeli.recording.RecordingLinesTest"`. Expected: does not compile.
- [ ] **Step 4:** Implement with `kotlinx.serialization.json.buildJsonObject`.
- [ ] **Step 5:** Run the test class. Expected: PASS.
- [ ] **Step 6:** Commit: `feat: the lines of a recording, and a made-up recording for the tests`.

### Task 6: The switch, the mark and the stops (`Recording`)

**Files:**
- Create: `app/src/main/res/drawable/ic_record.xml` (the key), `app/src/main/res/drawable/ic_record_dot.xml` (a red dot that the theme does not recolour)
- Modify: both `Recording.kt` files of Task 2 (the real one and the stand-in), `app/src/main/java/helium314/keyboard/latin/utils/ToolbarUtils.kt` (`ToolbarKey.RECORD` at the end of the enum; `getCodeForToolbarKey`; `setToolbarButtonActivatedState`; `setToolbarButtonsActivatedStateOnPrefChange`), `keyboard/internal/keyboard_parser/floris/KeyCode.kt` (`const val TOGGLE_RECORDING = -10055`, added to the "heliboard only" list), `keyboard/internal/KeyboardIconsSet.kt` (three styles), `keyboard/KeyboardActionListenerImpl.kt` (`onCodeInput`: `TOGGLE_RECORDING`, and the existing `TOGGLE_INCOGNITO_MODE` branch), `latin/suggestions/SuggestionStripView.kt` (`updateKeys`), `latin/LatinIME.java` (`onCreate`, `onStartInputViewInternal`), `latin/settings/DebugSettings` and `Defaults.kt`, the strings file that holds Eklemeli's other strings
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingTest.kt` (Robolectric)

**Interfaces:**
- Consumes: `RecordingState`, `RecordingFile`, `RecordingLines`.
- Produces:
  ```kotlin
  object Recording {
      const val PREF_MODE = "eklemeli_recording_mode"      // also DebugSettings.PREF_RECORDING_MODE, default false
      /** From LatinIME.onCreate. [markOnScreen]: the dot is drawn and visible now. [refreshMark]: redraw the bar's arrow. */
      fun attach(context: Context, markOnScreen: () -> Boolean, refreshMark: () -> Unit, show: (Int) -> Unit)
      @JvmStatic val isOn: Boolean
      /** The dot is to be drawn: on, and the field allows it. */
      @JvmStatic val wantsMark: Boolean
      /** The one check of every recording call: on, field allows, the dot is on screen, and not expired (expiry stops here). */
      @JvmStatic fun live(): Boolean
      fun toggle(editorInfo: EditorInfo?)
      @JvmStatic fun fieldOpened(editorInfo: EditorInfo?)
      fun fieldKindOf(editorInfo: EditorInfo?, incognito: Boolean): FieldKind
      fun stop(reason: StopReason)
      /** Enables or disables the mode: puts RECORD into / takes it out of PREF_TOOLBAR_KEYS as shown, and stops with MODE_OFF. */
      fun setMode(context: Context, enabled: Boolean)
      fun startForTest(lines: MutableList<String>, now: () -> Long = { 0 }, markOnScreen: () -> Boolean = { true })
      fun resetForTest()
  }
  ```
- Decisions:
  - The clock is `SystemClock.elapsedRealtime()`, which counts sleep. A message posted on the main handler for `LIMIT_MS` stops recording while nothing is typed; because such a message can be late after sleep, `live()` and `fieldOpened` check `expired()` too.
  - `fieldKindOf` follows the study's `isBackgroundGatheringUsed`: `InputAttributes(editorInfo, false, "")`; password → `PASSWORD`; `mNoLearning` or `incognito` → `NO_LEARNING`; email variation → `EMAIL_ADDRESS`; not `TYPE_CLASS_TEXT` → `NOT_TEXT`; else `TEXT`. `incognito` is read from the setting `PREF_ALWAYS_INCOGNITO_MODE` itself, because `SettingsValues` reloads late.
  - `toggle` while off: only with the mode enabled; `state.start(app, kind)`; on success writes `session` (the `keyboard` and `field` lines follow in Task 7) and shows `recording_on`; in a field that pauses it shows `recording_not_here`. While on: `stop(KEY)`.
  - `stop` writes the `end` line, flushes, redraws the mark, removes the timer, and for every reason but `KEY` shows a message (`recording_stopped_app`, `_time`, `_size`, `_file`, `_off`).
  - The RECORD key is offered in the toolbar and in the toolbar settings only where `Recording.AVAILABLE` and while the mode is enabled; the model is `filterBackgroundGatheringToolbarKeys` and its callers. `ToolbarKey.RECORD`, `KeyCode.TOGGLE_RECORDING`, the icons and the strings are shared code and resources; `Recording.toggle` in `noRecorder` is empty.
  - `SuggestionStripView.updateKeys`: incognito keeps its icon; else with `Recording.wantsMark` the arrow shows `ic_record_dot` and is visible in every toolbar mode; else as today. New `fun isRecordingMarkShown(): Boolean` (the dot is the arrow's drawable and `toolbarExpandKey.isShown`). `LatinIME` passes `markOnScreen = hasSuggestionStripView() && mSuggestionStripView.isRecordingMarkShown()`.
  - `LatinIME.onStartInputViewInternal` calls `Recording.fieldOpened(editorInfo)` right after `setGestureDataGatheringMode`; the `TOGGLE_INCOGNITO_MODE` branch calls it again with `latinIME.currentInputEditorInfo`.

- [ ] **Step 1: Write the failing tests** (`startForTest` gives an in-memory list of lines; `info(app, inputType)` builds an `EditorInfo`):
  - `off, nothing is live and nothing is written`.
  - `the key starts and the first line is the session`: mode enabled, `toggle(info("a", text))` → `isOn`, first line's `e` is `session` and its `app` is `a`.
  - `the key does nothing while the mode is disabled`.
  - `the key again stops with the reason key`: last line is `end` with `why` `key`.
  - `another app's field stops with the reason app`.
  - `a password field pauses`: `fieldOpened(info("a", password))` → `isOn`, `wantsMark` false, `live()` false.
  - `incognito switched on in the field pauses at once`: set `PREF_ALWAYS_INCOGNITO_MODE` true, `fieldOpened(sameInfo)` → `live()` false; set false, `fieldOpened(sameInfo)` → `live()` true.
  - `no bar, not live`: `markOnScreen = { false }` → `isOn` true, `live()` false.
  - `after 15 minutes the first event stops recording even if the timer did not fire`: clock at `LIMIT_MS`, `live()` is false, `isOn` false, last line `end` with `why` `time`.
  - `disabling the mode stops and takes the key out of the toolbar`: after `setMode(context, false)` `isOn` false, last line's `why` is `off`, and the stored `PREF_TOOLBAR_KEYS` does not show `RECORD`.
  - `enabling the mode puts the key into the toolbar`.
  - `the size limit stops with the reason size`: `stop(StopReason.SIZE)` → `isOn` false.
  - `a restarted keyboard is off`: start, then `resetForTest()` (a new process holds nothing) and `attach` again → `isOn` false although the mode is still enabled, and no `end` line was written.
- [ ] **Step 2:** Run `--tests "io.github.kadirhas.eklemeli.recording.RecordingTest"`. Expected: does not compile.
- [ ] **Step 3:** Implement `Recording` and the modifications listed. The toolbar key's name string is `record` (the names follow `key.name.lowercase()`).
- [ ] **Step 4:** Run `RecordingTest`, `RecordingStateTest` and `helium314.keyboard.latin.InputLogicTest`. Expected: PASS (HeliBoard's known `...Fails` tests aside).
- [ ] **Step 5:** Commit: `feat: the Record key, the red dot and the stops of the recording mode`.

### Task 7: What is recorded while typing

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`, `app/src/main/java/io/github/kadirhas/eklemeli/SuffixBar.kt` (keeps the engine's last answer: `@JvmStatic var lastEngineAnswer: PersonalEngine.Answer?`), `SuffixChain.kt` (`fun factsForRecording(typed: String): Triple<Boolean, Boolean, Boolean>`: in the pack language's dictionaries, a word of another enabled language, `sentenceIsInPackLanguage`; and the `table` calls where `learn`, `unlearn`, `forget`, `spaceWasWrong` really change the table), `helium314/keyboard/latin/inputlogic/InputLogic.java`, `latin/suggestions/Suggest.kt`, `latin/LatinIME.java`, `keyboard/KeyboardSwitcher.kt`
- Test: `app/src/test/java/helium314/keyboard/latin/InputLogicTest.kt` (a new block `// ------- Eklemeli: the recording mode ---------`), `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingTest.kt`

**Interfaces:**
- Consumes: `Recording.live()`, `RecordingLines`, `Recording.startForTest`.
- Produces, all `@JvmStatic` on `Recording`, each returning at once unless `live()`:
  ```kotlin
  fun keyboard(keyboard: Keyboard)                       // remembered always; its line is written before the next key line after a change
  fun fieldShown(inputType: Int, before: CharSequence?, after: CharSequence?)
  fun key(code: Int, out: String?, x: Int, y: Int, repeat: Boolean)   // x, y: Constants.NOT_A_COORDINATE without a touch point
  fun backspace(before: CharSequence?, after: CharSequence?, selection: CharSequence?, word: Boolean, repeat: Boolean)
  fun engine(typed: String, fix: String?, forStart: Boolean, packSentence: Boolean, mayWrite: Boolean, stockCorrection: Boolean, continued: Boolean)
  fun bar(words: SuggestedWords)
  fun pick(words: SuggestedWords, picked: SuggestedWordInfo, open: Boolean, autoSpace: Boolean)
  fun word(typed: String, written: String, picked: Boolean, separator: String)
  fun undo(what: String, back: CharSequence)
  fun cursor(from: Int, to: Int, selEnd: Int, before: CharSequence?, after: CharSequence?)
  fun other(kind: String, length: Int, word: String?)    // length < 0: not known
  fun view(which: String, open: Boolean)                 // the one call that asks "on and field allows" instead of live()
  fun table(what: String, word: String)
  ```
- Where the calls go (each one line, marked `// Eklemeli`, inside `if (Recording.live())` when an argument costs a call to the app):

  | Call | Place |
  |---|---|
  | `keyboard` | `KeyboardSwitcher.kt`, where a keyboard is set on the main keyboard view (`setKeyboard`) |
  | `fieldShown` | `LatinIME.onStartInputViewInternal`, after `mInputLogic.startInput(...)`, with 100 characters before the cursor and 40 after |
  | `key` | `InputLogic.onCodeInput`, for an event that is not a delete, with `event.getMX()`, `getMY()` (the point `WordComposer` stores) |
  | `backspace` | `InputLogic.handleBackspaceEvent`: text before the cursor (48 characters) and the selection read at the start, text before the cursor read at the end; `deleted` is what is gone |
  | `undo("autospace", …)` | `handleBackspaceEvent`, where `mChainFormReopened` becomes non-null |
  | `undo("fix", …)` | `InputLogic.revertCommit`, with `originallyTypedWord` |
  | `engine` | `Suggest.kt`, after `engineFix` is decided: `mayWrite = engineFix != null`, `stockCorrection = stockHasAutoCorrection`, `continued` = some suggestion continues the typed letters |
  | `bar` | `LatinIME.setSuggestedWords` |
  | `pick` | `InputLogic.onPickSuffixContinuation` once `endsWord` is known (`open = true`), and `onPickSuggestionManually` on HeliBoard's own path (`open = false`, `autoSpace = false`) |
  | `word` | `InputLogic.commitChosenWord`, with the word composer's typed word; `picked` is `commitType == LastComposedWord.COMMIT_TYPE_MANUAL_PICK` |
  | `cursor` | `InputLogic.onUpdateSelection`, after the early return for an expected update |
  | `other` | `InputLogic`: `KeyCode.CLIPBOARD_PASTE` (`paste`), `KeyCode.VOICE_INPUT` (`voice`, length 0), `onTextInput` (`text`, with the text), the end of a slide (`slide`, with the word); the clipboard suggestion in `LatinIME` (`clipboard`) |
  | `view` | `KeyboardSwitcher.kt`: `setEmojiKeyboard`, `setClipboardKeyboard` (open), and the return to a letter keyboard (close) |
  | `table` | `SuffixChain.learn`, `unlearn`, `forget`, `spaceWasWrong` |

- Decisions: `bar`'s `kind` comes from the entry: `KIND_TYPED` → `typed`; an entry made by `SuffixBar` is `continuation`, `fix` or `fill` by its kind (if `SuffixBar.entry` does not already mark its entries apart from HeliBoard's, give them a source of their own); everything else `heliboard`. `own` is `SuffixChain.knows(word)`, asked for the first three words only. `ms` is the time since the last `key` or `backspace` call. `engine`'s `fixes` come from `SuffixBar.lastEngineAnswer`. The file is flushed after every `word` line and in `LatinIME.onFinishInputViewInternal`.

- [ ] **Step 1: Write the failing tests** in `InputLogicTest` (helper `recorded()` returns the lines since `Recording.startForTest`, parsed; `kinds()` their `e` values):
  - `typed letters are recorded with their touch points`: `typeTurkishWithTouchPoints()`, `tap('y', 588 to 70)` → one `key` line with `out` `y`, `x` 588, `y` 70.
  - `a fix at the space and taking it back`: the typing of the existing test for a two-letter fix (`yaoacak` with border taps), space, backspace → a `word` line with `typed` `yaoacak`, `written` `yapacak`, `by` `engine`; then an `undo` line with `what` `fix`, `back` `yaoacak`.
  - `a tapped form with its automatic space, and the space deleted`: `pickContinuation("yapıyorum")` → a `pick` line with `open` true and `autoSpace` true; backspace → `backspace` with `deleted` `" "` followed by `undo` with `what` `autospace`; a further letter → `table` with `what` `spaceWrong`.
  - `a held backspace is recorded as repeats`: three repeated deletes → three `backspace` lines, the last two with `repeat` true.
  - `a cursor move is recorded with the text around it`: `setText("yap gel")`, `setCursorPosition(3)` → a `cursor` line with `to` 3, `before` `yap`, `after` ` gel`.
  - `pasted text leaves only its length`: after a paste of `gizli şey` no line contains `gizli`.
  - `nothing is recorded while paused`: `markOnScreen = { false }`, type a word → no `key` line.
  - `off, typing writes nothing`.
  In `RecordingTest`: `the bar line names kinds and the word the space will write` (a `SuggestedWords` built as in `SuffixBarTest`, with a fix → `willWrite` 1, `kind` `fix`); `the keyboard line comes before the first key after a change`; `the emoji view is noted though nothing in it is recorded`.
- [ ] **Step 2:** Run both test classes. Expected: the new tests fail.
- [ ] **Step 3:** Implement the calls and the bodies.
- [ ] **Step 4:** Run `InputLogicTest`, `helium314.keyboard.latin.SuggestTest`, `io.github.kadirhas.eklemeli.*`. Expected: PASS, no test that passed before fails.
- [ ] **Step 5:** Try the two "wanted if cheap" items of the spec: the finger's first touch (place and time, from `PointerTracker`) as `dx`, `dy`, `dt` on the `key` line. Add them only if no new work runs with recording off; otherwise leave them out and say so in the notes. (The engine's other candidates are already in as `fixes`.)
- [ ] **Step 6:** Commit: `feat: the recording mode writes keys, the bar, fixes and what was taken back`.

### Task 8: The debug page: the mode, the size, Share, Delete

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingShare.kt` (`class RecordingFileProvider : FileProvider()`, `fun shareIntent(context: Context, copy: File): Intent`), `app/src/recorder/res/xml/recording_path.xml`
- Modify: `app/src/main/AndroidManifest.xml` (a provider entry modelled on `GestureFileProvider`, authority `${applicationId}.recording`), `app/src/main/java/helium314/keyboard/settings/screens/DebugScreen.kt`, the strings file
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingShareTest.kt` (Robolectric)

**Interfaces:**
- Consumes: `Recording.setMode`, `RecordingFile.of`, `copyTo`, `size`, `delete`, `awaitWritten`.
- Decisions: the rows are a composable of the recorder, `@Composable fun RecordingRows()` in `RecordingShare.kt`, with an empty one of the same name in `app/src/noRecorder/`; `DebugScreen.kt` calls it. The provider entry goes into a manifest that only the four build types with the recorder merge. Four rows on the debug page, the last three only while the mode is enabled: "Recording mode" (switch on `PREF_RECORDING_MODE`; with toolbar mode `HIDDEN` it stays off and shows `recording_needs_bar`), the size (a plain row, in KB or MB), "Share recording" (disabled with an empty file), "Delete recording" (asks once). Share copies to `File(cacheDir, "recording")` with today's date, and `shareIntent` is `ACTION_SEND`, type `text/plain`, `EXTRA_STREAM` the provider's URI, `FLAG_GRANT_READ_URI_PERMISSION`, wrapped in a chooser, with no `EXTRA_EMAIL`, `EXTRA_SUBJECT` or `EXTRA_TEXT`.

- [ ] **Step 1: Write the failing tests:**
  - `the share intent carries the file and nothing else`: action `ACTION_SEND`, type `text/plain`, the stream's last path segment is `eklemeli-recording-<today>.txt`, and none of the three extras is present.
  - `the recording is outside the settings backup`: `RecordingFile.of(context)` relative to the app's files folder matches none of the backup's patterns, and its path contains `no_backup`.
  - `the mode cannot be enabled without a bar`: with toolbar mode `HIDDEN`, the row's handler leaves `PREF_RECORDING_MODE` false.
- [ ] **Step 2:** Run `--tests "io.github.kadirhas.eklemeli.recording.RecordingShareTest"`. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the test class. Expected: PASS.
- [ ] **Step 5:** Commit: `feat: enable the recording mode, share and delete the recording from the debug settings`.

### Task 9: The reader on the PC

**Files:**
- Create: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/RecordingReader.kt`, `suffix-engine/recording.sh` (runs `cli recording <file>`; add with `git add -f`, the root `.gitignore` ignores `*.sh`)
- Modify: `suffix-engine/cli/src/main/kotlin/suffixchain/cli/Main.kt` (`args.size == 2 && args[0] == "recording"`), `suffix-engine/cli/build.gradle.kts` and `suffix-engine/gradle/libs.versions.toml` (`org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0`, for the `cli` module only), the root `.gitignore` (`eklemeli-recording-*`)
- Test: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/RecordingReaderTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  class SessionSummary(val at: String, val app: String, val minutes: Double, val keys: Int, val words: Int,
      val fixesWritten: Int, val fixesTakenBack: Int, val slotsTapped: Int, val autoSpacesDeleted: Int,
      val slowestBarMs: Long, val ended: String?)
  class RecordingFormatException(val lineNumber: Int, message: String) : Exception(message)
  object RecordingReader {
      fun read(lines: Sequence<String>): List<SessionSummary>
      fun print(sessions: List<SessionSummary>, out: Appendable)
  }
  ```
  A session runs from a `session` line to the line before the next one. `minutes` is the last `t` divided by 60,000. `fixesWritten` counts `word` lines with `by` `engine`; `fixesTakenBack` `undo` with `what` `fix`; `autoSpacesDeleted` `undo` with `what` `autospace`; `ended` is the `why` of the `end` line or null. An unknown `e`, a line that is not a JSON object, a line before the first `session`, and a missing field of the table above raise `RecordingFormatException` with the line's number (from 1).

- [ ] **Step 1: Write the failing tests:**
  - `the made-up recording`: one session; `at` `2026-01-05T20:15:00`, `app` `com.example.chat`, `minutes` 0.2, `keys` 3, `words` 2, `fixesWritten` 1, `fixesTakenBack` 1, `slotsTapped` 1, `autoSpacesDeleted` 1, `slowestBarMs` 34, `ended` `time`.
  - `a session without an end line is accepted`: the made-up lines without the last one → `ended` null, `minutes` 0.15, the other numbers unchanged.
  - `two sessions in one file are two summaries`: the made-up lines twice → 2.
  - `an unknown kind is refused with its line number`: line 4 replaced by `{"e":"nope","t":1}` → `RecordingFormatException` with `lineNumber` 4.
  - `a line with a missing field is refused`: the `word` line without `by` → exception with that line's number.
  - `a file that does not begin with a session is refused`: `lineNumber` 1.
  - `an empty file gives no sessions`.
- [ ] **Step 2:** Run `cd suffix-engine && ./gradlew :cli:test --tests "suffixchain.cli.RecordingReaderTest"`. Expected: does not compile.
- [ ] **Step 3:** Implement with `Json.parseToJsonElement`. `print` writes one block per session, one number per line with its name in words.
- [ ] **Step 4:** Run the test class and `./recording.sh cli/src/test/resources/made-up-recording.txt`. Expected: PASS, and the block for one session with the numbers of the first test.
- [ ] **Step 5:** Commit: `feat: a reader on the PC that sums up a recording`.

### Task 10: The emulator check, the notes, version 0.7.0

**Files:**
- Create: `docs/wpR-notes.md`
- Modify: `app/build.gradle.kts` (`versionCode = 11`, `versionName = "0.7.0"`), `CHANGELOG.md` (`## 0.7.0`), `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md` (a list "Set in the build" at the end of 7.12 for anything decided differently)

- [ ] **Step 1:** Build and install the debug build on the emulator (Turkish with English and Swedish; recipe in the project notes of earlier packages). Enable the mode: About → version five times → Debug settings → Recording mode. Check that the Record key is in the toolbar.
- [ ] **Step 2:** In a freshly opened SMS field: tap the arrow, then Record. Screenshot: the red dot is in place of the arrow and the message showed. Type `yaoacak` twice after `Bugün `, once with the `o` near the border to `p` and once in the middle of the key, each followed by a space; tap a continuation that gets an automatic space and delete the space; hold backspace; move the cursor into a word.
- [ ] **Step 3:** Open the emoji view and pick one, come back; press Home and open a field of another app. Expected: the message "stopped: another app", the arrow is back.
- [ ] **Step 4:** Start again and open a password field of the same app (for example a browser page with a password box). Expected: no dot there, and no line from it in the file.
- [ ] **Step 5:** Read the file: `adb shell run-as io.github.kadirhas.eklemeli.debug cat no_backup/recording/recording.txt` into the session's scratch folder (not the project folder), then `suffix-engine/recording.sh <file>`. Expected: the reader accepts it; the two `o` taps have different `x`; the emoji is in no line; the lines of Step 2 are there in order.
- [ ] **Step 6:** Share: the share sheet opens with `eklemeli-recording-<date>.txt` attached and nothing filled in. Delete: the size row shows 0.
- [ ] **Step 7:** Time per key from the debug log, 30 letters each with recording off and on. Expected: no visible difference; the notes give both figures.
- [ ] **Step 8:** Build the signed `release` and `recording` APKs and run `sh .github/check-apks.sh` on them. Expected: it passes. Install the published 0.6.0, type a few words so that the table has something, then install the `recording` APK over it: settings and learned words are still there, About shows `0.7.0-recording`; repeat Steps 1 and 2 in short (the build is minified; the lines must still carry their names). Then install the `release` APK over it: it installs, the Record key is gone from the toolbar and its settings, and the debug page has no recording rows.
- [ ] **Step 9:** Write `docs/wpR-notes.md`: what was built, the emulator results, what was decided differently from the plan, what is still open for the phone. Write the changelog entry (the README is not changed). Bump the version.
- [ ] **Step 10:** Run `io.github.kadirhas.eklemeli.*`, `InputLogicTest`, `SuggestTest`, and `suffix-engine`'s tests. Expected: PASS (HeliBoard's known failure aside).
- [ ] **Step 11:** Commit: `docs: notes, changelog and version 0.7.0 for the recording mode`. Stop here: merging, pushing and the tag `v0.7.0` wait for the owner's word.
