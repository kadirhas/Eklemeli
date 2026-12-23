# Work package 23: the recorder reminds, and starts by itself in the Google app — implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In the recording APK, a red ring in the arrow's place reminds the owner in apps they recorded in before and starts with one tap; in the Google app recording starts by itself and a stop there holds; text that was not typed is written as dots; the owner hears before the file is full; version 0.17.0.

**Architecture:** Everything that decides lives in the recorder's source set (`app/src/recorder/`): a class for the dots, a class for the small state file, the rules in `RecordingState`, and `Recording` as the one object the keyboard calls. The shared code only draws what `Recording` answers and passes taps on: `SuggestionStripView` asks `wantsMark` and `wantsRing`, and `LatinIME` gains one call after a box's settings are loaded. The stand-in under `app/src/noRecorder/` answers "nothing" to every new question.

**Tech stack:** Kotlin and Java (app), kotlinx.serialization for the lines and the state file, JUnit, kotlin.test and Robolectric in the app's tests, Kotlin in `suffix-engine/cli` for the PC reader, `adb` for the emulator.

**Spec:** `docs/superpowers/specs/2026-11-26-suffix-chain-keyboard-design.md`, section 7.23. It changes 7.12 (the recording mode) on purpose; read 7.12 for the lines of the file and the rules that stay.

## Global constraints

- **Only the recording APK changes.** The normal APK shows the arrow everywhere, as before, and `.github/check-apks.sh <release.apk> <recording.apk>` passes. Every function that shared code calls on `Recording` exists, empty, in `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt`. After every task that touches shared code or the stand-in: `./gradlew -q :app:compileReleaseKotlin :app:compileReleaseJavaWithJavac`.
- **Shared code** (`helium314/...`) is changed only in `SuggestionStripView.kt`, `LatinIME.java` and `KeyboardSwitcher.kt` (one parameter), each changed line marked `// Eklemeli`. One new drawable goes to `app/src/main/res/drawable/` beside `ic_record_dot.xml`; new strings go to `app/src/recorder/res/values/recording_strings.xml` only.
- **Anti-goals of 7.23:** nothing starts by itself outside an automatic app; nothing comes back by itself after the owner's stop, also after a restart of the keyboard; nothing is recorded while the dot is not on screen (`Recording.live()` stays the one check); the toolbar stays reachable where the ring or the dot stands; typing gets no slower (nothing new on the path of a key but the dots' bookkeeping, no disk access there).
- **Values of 7.23:** the built-in automatic app is `com.google.android.googlequicksearchbox`; the limit stays `RecordingFile.LIMIT_BYTES` (10 MB); the "almost full" message from 8 MB, at most once a day; the 15 minutes are `RecordingState.LIMIT_MS`; the dot is `•` (U+2022), one per character as Kotlin counts them.
- **The file's lines:** `session` gains `start` (`key`, `ring`, `auto`); `field` gains `imeOptions`; `end` can say `idle`. No other line changes its fields. The PC reader's code is not changed, only its made-up recording and tests.
- **Not built** (7.23's non-goals): a page to choose apps; filling the list from old recordings; telling Gemini from search; hiding a pasted word the cursor is put in; a larger file.
- **Existing tests** are changed only where a signature gains a parameter or where they expect text in a line that the test never typed; none is deleted.
- **No word of a real recording in the repository:** not in tests, notes, commit messages or this plan. Examples are made up.
- Version 0.17.0, version code 28. No tag, no merge into `main` and no push in this plan: each needs the owner's word at the stop.
- App tests from the repository root with `ANDROID_HOME` set to the toolchain's SDK: `./gradlew -q :app:testDebugUnitTest --tests '<class>'`, one class at a time. The cli's tests from `suffix-engine/` after `. ./env.sh`: `./gradlew -q :cli:test`.
- Work goes on on the branch `wp23-recorder-reminds`. Commit messages: conventional commits, plain sentences, ending with `Co-Authored-By: Claude Fable 5.2 <noreply@anthropic.com>`. Commits use the repository's own identity; the `gh` tool is never used. Nothing personal goes into any file or commit message.

## Review Focus

- **A state file that cannot be used.** Cut short, garbled, empty, with a field of the wrong type, or with fields this version does not know: the recorder starts with an empty list, no stop and the built-in automatic app, and nothing is thrown. Tests `a garbled file is an empty memory`, `unknown fields are passed over` (Task 3).
- **A box without an app.** `EditorInfo` null or without a package name, at a box opening and at a tap: the arrow, no start, no crash. Tests `a box without an app shows the arrow and never starts` (Task 5), `a box without an app does not start by itself` (Task 6).
- **Characters that are two long, and Turkish capitals.** A pasted emoji or other character of two `Char`s becomes two dots and is never cut in half; `İ`, `ı`, `I` match exactly, without folding case, so `Işık` typed does not uncover a pasted `ışık`. Tests `a character of two chars is two dots`, `capitals are matched as typed` (Task 1).
- **A deletion across the border of typed and pasted text.** A held backspace that runs from a typed word into pasted text, and a selection that covers both: typed letters stay, the rest is dots, every `deleted` keeps its length. Tests `a backspace run from typed into pasted text`, `a selection over typed and pasted text` (Task 2).
- **The mode switched off and on.** With the mode off there is no ring and no start by itself, also in the automatic app; switching it off while a recording that started by itself runs ends it with `off` and does not set the owner's stop; switched on again, the next box starts. Tests `no ring while the mode is disabled` (Task 5), `the mode switched off ends it without the owner's stop` (Task 6).

## Files

| File | Responsibility |
|---|---|
| `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/TypedText.kt` (new) | what was typed in the running recording; dots for the rest |
| `.../recording/RecordingMemory.kt` (new) | the state file: the list of apps, the owner's stops, the message days, the automatic apps |
| `.../recording/RecordingState.kt` | `StopReason.IDLE`, `Start`, a recording that counts its 15 minutes from the last line |
| `.../recording/RecordingLines.kt` | `start` on the session line, `imeOptions` on the field line |
| `.../recording/RecordingFile.kt` | the two sizes a start asks about |
| `.../recording/Recording.kt` | the box on screen, the ring, the tap, the starts and stops, the messages, the dots in three lines |
| `.../recording/RecordingShare.kt` | "Forget the apps" on the debug page |
| `app/src/recorder/res/values/recording_strings.xml` | the new texts |
| `app/src/noRecorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt` | the new functions, empty |
| `app/src/main/java/helium314/keyboard/latin/suggestions/SuggestionStripView.kt` | draws the ring, sends the tap, opens the toolbar on a hold, closes it after the Record key |
| `app/src/main/java/helium314/keyboard/latin/LatinIME.java` | `fieldReady()` after the settings reload; `imeOptions` to the field line; the recorder's messages replace one another |
| `app/src/main/java/helium314/keyboard/keyboard/KeyboardSwitcher.kt` | `showToast` can replace a message that is still up |
| `app/src/main/res/drawable/ic_record_ring.xml` (new) | the ring, in the dot's red |
| `app/src/test/java/io/github/kadirhas/eklemeli/recording/` | `TypedTextTest`, `RecordingMemoryTest` (new); `RecordingStateTest`, `RecordingLinesTest`, `RecordingTest`, `RecordingShareTest` |
| `suffix-engine/cli/src/test/kotlin/suffixchain/cli/MadeUpReplay.kt`, `RecordingFileTest.kt`, `RecordingReaderTest.kt`, the replay's test | a made-up session of 0.17.0 |
| `docs/wp23-notes.md` (new), `docs/wpR-notes.md`, `CHANGELOG.md`, `app/build.gradle.kts`, the design's 7.23 | the record |

---

### Task 1: What was typed, and dots for the rest

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/TypedText.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/TypedTextTest.kt` (plain JUnit, no Robolectric)

**Interfaces:**
- Produces:

```kotlin
/** What the owner wrote through the keyboard in the running recording, and dots for everything else (design 7.23). Main thread only. */
class TypedText {
    /** A key wrote [codePoint]. */
    fun key(codePoint: Int)
    /** The keyboard wrote [text] for the owner: the letters typed for a word, the word written for them, a separator, a tapped or slid word, the letters a fix taken back brings back. */
    fun wrote(text: CharSequence)
    /** A backspace took [deleted] away from the end of the text before the cursor. */
    fun deleted(deleted: String)
    /** The cursor was moved: the word being typed is no longer followed. */
    fun moved()
    /** A new recording knows nothing. */
    fun clear()
    /** [text] as the file may hold it. [openStart], [openEnd]: the text may begin, end, in the middle of a word. */
    fun shown(text: String, openStart: Boolean, openEnd: Boolean): String
    /** What a backspace deleted, as the file may hold it; [deleted] is the end of [before]. */
    fun shownDeleted(before: String, deleted: String): String
    companion object { const val DOT = '•' }
}
```

The rule, which the tests pin:

- A **run** is a longest stretch of letters and digits (`Character.isLetterOrDigit` on code points). Known words are the runs of everything passed to `wrote`, and the runs the keys built. The **open word** is the run the keys are building now: a letter or digit key adds to it; any other key, `wrote`, `moved` and a `deleted` that is not the end of the open word make it a known word and empty it; a `deleted` that is its end shortens it.
- A run in a text stays if it equals a known word or the open word. A run that touches an open start stays if a known or the open word ends with it; one that touches an open end, if one starts with it; one that touches both, if one contains it.
- A character that is no letter, digit or whitespace stays if a key wrote it or `wrote` held it. Whitespace always stays.
- Every other `Char` becomes `DOT`, so `shown(text, …).length == text.length` always.
- `shownDeleted(before, deleted)` is the last `deleted.length` characters of `shown(before, openStart = true, openEnd = true)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class TypedTextTest {
    private val typed = TypedText()
    private fun type(text: String) = text.codePoints().forEach { typed.key(it) }

    @Test fun `text that was not typed is dots of the same length, blanks in place`() {
        assertEquals("•••••• •••\n••", typed.shown("yarına kal\nva", false, false))
    }
    @Test fun `typed words stay among text that was not typed`() {
        type("masa ")
        assertEquals("•••• masa •••", typed.shown("eski masa var", false, false))
    }
    @Test fun `the typed letters and the word written for them both stay`() {
        typed.wrote("calisiyor"); typed.wrote("çalışıyor")
        assertEquals("calisiyor çalışıyor ••••", typed.shown("calisiyor çalışıyor diye", false, false))
    }
    @Test fun `the word being typed stays`() {
        type("mas")
        assertEquals("••• mas", typed.shown("bir mas", true, true))
    }
    @Test fun `a word cut by an open edge stays, cut by a closed edge it is dots`() {
        typed.wrote("pencere")
        assertEquals("cere ••", typed.shown("cere ve", true, false))   // the start is open: an end of the word
        assertEquals("•• penc", typed.shown("ve penc", false, true))   // the end is open: a start of the word
        assertEquals("nce", typed.shown("nce", true, true))            // both open: a part of the word
        assertEquals("•••• ••", typed.shown("cere ve", false, false))
    }
    @Test fun `a sign that was typed stays, one that was not is a dot`() {
        type("evet, ")
        assertEquals("evet, •••••• •••", typed.shown("evet, başka; var", false, false))
    }
    @Test fun `a word with an apostrophe counts by its runs`() {
        typed.wrote("Ankara'ya")
        assertEquals("Ankara'ya", typed.shown("Ankara'ya", false, false))
    }
    @Test fun `a character of two chars is two dots`() {
        val text = "a \uD83D\uDE00 b"
        assertEquals("• •• •", typed.shown(text, true, true))
    }
    @Test fun `capitals are matched as typed`() {
        typed.wrote("Işık")
        assertEquals("Işık ••••", typed.shown("Işık ışık", false, false))
    }
    @Test fun `a backspace in the word being typed shows its letters`() {
        type("helo")
        assertEquals("o", typed.shownDeleted("say helo", "o")); typed.deleted("o")
        type("lo")
        assertEquals("o", typed.shownDeleted("say hello", "o"))
    }
    @Test fun `a backspace through text that was not typed writes dots`() {
        assertEquals("•", typed.shownDeleted("eski yazı", "ı"))
        assertEquals("•••• ", typed.shownDeleted("eski yazı ", "yazı "))
    }
    @Test fun `the cursor moved, the letters typed so far are still known`() {
        type("mas"); typed.moved()
        assertEquals("mas", typed.shown("mas", false, false))
    }
    @Test fun `a new recording knows nothing`() {
        typed.wrote("masa"); type(","); typed.clear()
        assertEquals("•••••", typed.shown("masa,", false, false))
    }
}
```

- [ ] **Step 2: Run** `./gradlew -q :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.recording.TypedTextTest'`. Expected: does not compile, `TypedText` is missing.
- [ ] **Step 3: Implement `TypedText`** with a `HashSet<String>` of known words, a `HashSet<Int>` of signs and a `StringBuilder` for the open word. The edge checks walk the set; they run at most twice per text.
- [ ] **Step 4: Run the test class.** Expected: all pass.
- [ ] **Step 5: Commit** `feat: the recorder knows what was typed and writes dots for the rest`.

### Task 2: Dots in the field, cursor and backspace lines

**Files:**
- Modify: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/Recording.kt` (`fieldShown`, `cursor`, `backspace`, `key`, `word`, `pick`, `other`, `undo`, `sessionBegins`)
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingTest.kt`

**Interfaces:**
- Consumes: `TypedText` (Task 1).
- Produces: no new function. `Recording` holds one `TypedText`:
  - `sessionBegins()` → `clear()`.
  - `key` (when it writes a character) → `key(codePoint)`; `word` → `wrote(typed)`, `wrote(written)`, `wrote(separator as it is written to the line)`; `pick` → `wrote(picked.word)`; `other` with a word (`slide`, `text`) → `wrote(word)`; `undo` → `wrote(back)`; `cursor` → `moved()`.
  - `fieldShown` and `cursor` write `shown(before, true, true)` and `shown(after, true, true)`.
  - `backspace`: `deleted` is worked out on the real text exactly as today (`gone`, the selection, the fix taken back). A selection is then written as `shown(selection, false, false)`, everything else as `shownDeleted(was, deleted)`; only after that `typed.deleted(deleted)` is called with the real text.
  - What a paste or the clipboard held is still never passed in (`other` with `paste`, `clipboard`).

- [ ] **Step 1: Write the failing tests** in `RecordingTest`, with its helpers `start()`, `last(kind)` and `text(name)`:
  - `` `a field line over text that was not typed holds dots` ``: after `start()`, `Recording.fieldShown(text, "eski yazı ", " sonra")` (Task 4 adds a parameter to this call) gives `before == "•••• •••• "`, `after == " •••••"`.
  - `` `a cursor line shows typed words and dots for the rest` ``: type `masa` with `Recording.key` per letter, `Recording.word("masa", "masa", false, " ")`, then `Recording.cursor(0, 9, 9, "eski masa", " var")`: `before == "•••• masa"`, `after == " •••"`.
  - `` `a backspace through a typed word shows its letters` ``: after the same typing, `Recording.backspace("masa", "mas", null, false, false)`: `deleted == "a"`.
  - `` `a backspace run from typed into pasted text` ``: after typing and writing `masa`, three calls of `Recording.backspace` with `repeat = true` over `"gizli masa"`: `"gizli masa"→"gizli mas"`, then on to `"gizli "→"gizli"`, `"gizli"→"gizl"`: the first gives `a`, the blank gives `" "`, the last gives `•`.
  - `` `a selection over typed and pasted text` ``: `Recording.backspace("", "", "gizli masa", false, false)`: `deleted == "••••• masa"`, `what == "selection"`.
  - `` `a fix taken back still deletes the written word in letters` ``: the existing test `a fix taken back behind a mark with its space deletes all of it` passes unchanged.
  - `` `a new recording does not know the words of the one before` ``: `start()`, write `masa`, stop with the key, `start()` again, `Recording.cursor(0, 4, 4, "masa", "")`: `before == "••••"`.
- [ ] **Step 2: Run** `./gradlew -q :app:testDebugUnitTest --tests 'io.github.kadirhas.eklemeli.recording.RecordingTest'`. Expected: the new tests fail with the real text where dots are expected.
- [ ] **Step 3: Implement** as the Interfaces block says.
- [ ] **Step 4: Run** `RecordingTest` and `RecordingLinesTest`. Expected: all pass; where an older test expected text that the test itself never typed, change the test to type it first, and say so in the commit message.
- [ ] **Step 5: Commit** `feat: text that was not typed is dots in the recording`.

### Task 3: The state file

**Files:**
- Create: `app/src/recorder/java/io/github/kadirhas/eklemeli/recording/RecordingMemory.kt`
- Test: `app/src/test/java/io/github/kadirhas/eklemeli/recording/RecordingMemoryTest.kt` (plain JUnit, a temporary folder)

**Interfaces:**
- Produces:

```kotlin
enum class DailyMessage { ALMOST_FULL, FULL }

/** What the recorder keeps besides the recording (design 7.23): read once, written when it changes. */
class RecordingMemory(private val file: File) {
    /** The apps a recording was started in by hand, without the automatic ones. */
    val apps: Set<String>
    fun isAutomatic(app: String): Boolean
    /** On the list, or automatic. */
    fun isListed(app: String): Boolean
    /** Automatic, and the owner has not stopped it there. */
    fun startsItself(app: String): Boolean
    /** A start by the Record key or the ring: joins the list (an automatic app does not), and takes back the owner's stop. */
    fun startedByHand(app: String)
    /** A stop by the dot or the Record key; kept only for an automatic app. */
    fun stoppedByHand(app: String)
    /** Empties the list. The owner's stops stay. */
    fun forgetApps()
    /** true at most once a day per message, and notes the day. */
    fun mayShow(message: DailyMessage, day: LocalDate): Boolean
    companion object {
        val BUILT_IN = setOf("com.google.android.googlequicksearchbox")
        fun of(context: Context) = File(context.noBackupFilesDir, "recording/state.json")
    }
}
```

The file is one JSON object: `apps` and `stopped` (arrays of package names), `almostFull` and `full` (ISO dates), and `automatic` (an array) only if the file that was read had it; then it takes the place of `BUILT_IN` and is written back unchanged. Written to a file beside it and renamed over it. A file that is missing or cannot be read gives an empty memory.

- [ ] **Step 1: Write the failing tests:**
  - `` `an app joins the list at a start by hand, and stays through a new memory` `` (a second `RecordingMemory` on the same file has it).
  - `` `the built-in app is automatic, listed, and never written on the list` ``: after `startedByHand(BUILT_IN.first())`, `apps` is empty and `isListed` is true.
  - `` `the owner's stop holds through a new memory and a start by hand takes it back` ``: `startsItself` true → `stoppedByHand` → false, also in a new memory → `startedByHand` → true.
  - `` `a stop by hand in another app is not kept` ``.
  - `` `forgetting the apps leaves the owner's stop` ``.
  - `` `a message once a day` ``: `mayShow(ALMOST_FULL, day)` true, again false, the next day true; `FULL` counts on its own; the day survives a new memory.
  - `` `a list of automatic apps in the file takes the place of the built-in one and survives a write` ``: the file `{"automatic":["org.example.browser"]}`; the built-in app is no longer automatic; after `startedByHand("a")` the file still names `org.example.browser`.
  - `` `a garbled file is an empty memory` ``: the files `{`, an empty file, `[]`, `{"apps":3}`: no exception, `apps` empty, the built-in app starts by itself; a later write replaces the file with a good one.
  - `` `unknown fields are passed over` ``: `{"apps":["a"],"later":{"x":1}}` reads `a`.
- [ ] **Step 2: Run** `--tests 'io.github.kadirhas.eklemeli.recording.RecordingMemoryTest'`. Expected: does not compile.
- [ ] **Step 3: Implement `RecordingMemory`** with `kotlinx.serialization.json` as `RecordingLines` uses it.
- [ ] **Step 4: Run the test class.** Expected: all pass.
- [ ] **Step 5: Commit** `feat: the recorder remembers apps, the owner's stops and message days`.

### Task 4: A recording that counts from its last line, and the two new fields

**Files:**
- Modify: `.../recording/RecordingState.kt`, `.../recording/RecordingLines.kt`, `.../recording/Recording.kt` (`write`, `live`, `fieldOpened`, `timeUp`, `stopped`, `fieldShown`, `sessionLine`), `app/src/noRecorder/.../Recording.kt`, `app/src/main/java/helium314/keyboard/latin/LatinIME.java` (`recordFieldIfOwed`), `app/src/recorder/res/values/recording_strings.xml`
- Test: `RecordingStateTest.kt`, `RecordingLinesTest.kt`, `RecordingTest.kt`

**Interfaces:**
- Produces:

```kotlin
// RecordingState.kt
enum class StopReason(val word: String) { KEY("key"), OTHER_APP("app"), TIME("time"), SIZE("size"), FILE("file"), MODE_OFF("off"), IDLE("idle") }
enum class Start(val word: String) { KEY("key"), RING("ring"), AUTO("auto") }
class RecordingState(now: () -> Long) {
    fun start(app: String, field: FieldKind, idle: Boolean = false): Boolean   // idle: the 15 minutes count from the last line
    fun wrote()                    // a line was written; may come from any thread
    fun expired(): Boolean         // as today, or LIMIT_MS since the last wrote() for an idle recording
    val expiry: StopReason         // IDLE for an idle recording, else TIME
    fun remaining(): Long          // milliseconds until expired(), never below 0
}
// RecordingLines.kt
fun session(/* as today */, start: String): String
fun field(t: Long, kind: String, inputType: Int, imeOptions: Int, before: String, after: String): String
// Recording.kt and the stand-in
@JvmStatic fun fieldShown(inputType: Int, imeOptions: Int, before: CharSequence?, after: CharSequence?)
```

`Recording.write` calls `state.wrote()`. Wherever `Recording` stops for the time (`live`, `fieldOpened`, `timeUp`) the reason is `state.expiry`. `timeUp`, when it fires before the recording has expired, posts itself again after `state.remaining()`. `stopped` shows the new text `recording_stopped_idle` ("Recording stopped: nothing was typed for 15 minutes.") for `IDLE`. The session line says `start = Start.KEY.word` until Task 5 passes the real one. `LatinIME.recordFieldIfOwed` passes `field.imeOptions` (0 without a field).

- [ ] **Step 1: Write the failing tests:**
  - `RecordingStateTest`: `` `an idle recording ends 15 minutes after its last line, not after its start` `` (start with `idle = true`; clock to `LIMIT_MS - 1`, `wrote()`; clock to `2 * LIMIT_MS - 2`: not expired; one more millisecond: expired, `expiry == IDLE`); `` `an idle recording that wrote nothing ends 15 minutes after its start` ``; `` `a recording by the rules of 7.12 still ends 15 minutes after its start, whatever was written` `` (`expiry == TIME`); `` `remaining counts down to 0` ``.
  - `RecordingLinesTest`: the session line has `start`; the field line has `imeOptions` as a number.
  - `RecordingTest`: the existing `the field line is written once the dot is on screen` passes `imeOptions = 3` and reads it back; `` `the session line of the Record key says key` ``.
- [ ] **Step 2: Run the three classes.** Expected: do not compile.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** the three classes and the compile of the normal APK's code (Global constraints). Expected: pass.
- [ ] **Step 5: Commit** `feat: a recording can count its 15 minutes from the last line; start and imeOptions in the file`.

### Task 5: The ring, the tap, and starts by hand

**Files:**
- Modify: `.../recording/Recording.kt`, `.../recording/RecordingFile.kt`, `app/src/noRecorder/.../Recording.kt`, `app/src/main/java/helium314/keyboard/latin/suggestions/SuggestionStripView.kt`, `app/src/main/java/helium314/keyboard/keyboard/KeyboardSwitcher.kt` (`showToast`, `showFakeToast`), `app/src/main/java/helium314/keyboard/latin/LatinIME.java` (the `show` lambda given to `Recording.attach`), `app/src/recorder/res/values/recording_strings.xml`
- Create: `app/src/main/res/drawable/ic_record_ring.xml` (the shape of `ic_record_dot.xml` as a ring of the same red and size)
- Test: `RecordingTest.kt`

**Interfaces:**
- Consumes: `RecordingMemory` (Task 3), `RecordingState.start(app, field, idle)`, `Start` (Task 4).
- Produces:

```kotlin
// RecordingFile.kt, companion
const val ALMOST_FULL_BYTES = 8L * 1024 * 1024
const val FULL_BYTES = LIMIT_BYTES - 64 * 1024      // nothing starts with less room than this

// Recording.kt (the stand-in: wantsRing = false, markTapped() = Unit)
/** The ring is to be drawn: the mode is enabled, nothing is recorded, the box on screen is an ordinary text box and its app is listed. */
@JvmStatic val wantsRing: Boolean
/** A tap on the ring (starts, Start.RING) or on the dot (stops, with a message). */
@JvmStatic fun markTapped()
fun memory(context: Context): RecordingMemory        // one per process, like file(context)
fun startForTest(lines: MutableList<String>, now: () -> Long = { 0 }, markOnScreen: () -> Boolean = { true }, timer: Boolean = true,
                 size: () -> Long = { 0 }, memory: RecordingMemory? = null, today: () -> LocalDate = { LocalDate.now() })
```

What `Recording` does:

- **The box on screen.** `fieldOpened` remembers the box's app and `FieldKind` also while nothing is recorded, and calls `refreshMark()` every time. `toggle(editorInfo)` remembers its box the same way before it acts; `markTapped()` acts on the remembered box.
- **A start by hand** (`toggle` while off, `markTapped` on the ring), in this order: the mode is enabled, else nothing; the box has an app and is `FieldKind.TEXT`, else `recording_not_here`; the file's size is below `FULL_BYTES`, else `recording_full` and no line; then `state.start(app, kind, idle = memory.isAutomatic(app))`, `memory.startedByHand(app)`, the session line with `Start.KEY` or `Start.RING`, the timer, `refreshMark()`, one message.
- **The message of a start:** `recording_on_almost_full` if the size is at least `ALMOST_FULL_BYTES` and `memory.mayShow(ALMOST_FULL, today())`; else `recording_on_here` in an automatic app; else `recording_on`.
- **A stop by hand** (`toggle` while on, `markTapped` on the dot): `memory.stoppedByHand(app of the box on screen)`, reason `KEY`. Message: `recording_stopped_stays_off` if that app is automatic; else `recording_stopped_dot` for the dot and none for the key.
- The file's size comes from `size()` in tests and from `file(context).size` otherwise; it is asked at a start and nowhere on the path of a key.

New texts (the wording may be improved, the names are fixed):

| Name | Text |
|---|---|
| `recording_on_here` | Recording is on. In this app it starts by itself again. |
| `recording_on_almost_full` | Recording is on. The recording file is almost full: share it, then delete it. |
| `recording_stopped_dot` | Recording stopped. |
| `recording_stopped_stays_off` | Recording stopped. It stays off in this app until you tap the red ring. |
| `recording_full` | Nothing is recorded: the recording file is full. Share it, then delete it. |

`SuggestionStripView` (each change marked `// Eklemeli`):

- `updateKeys()`: the incognito icon; else the dot if `Recording.wantsMark`; else the ring if `Recording.wantsRing`; else the arrow. The ring is visible in every toolbar mode and keeps its own red, like the dot. `isRecordingMarkShown()` stays true for the dot only.
- The click listener of the arrow's place is set when the toolbar is expandable or the dot or the ring is drawn. A long-click listener is set there only when the dot or the ring is drawn and the toolbar is expandable.
- A tap on the arrow's place: with an expandable toolbar that is open, it closes; else with the dot or the ring drawn, `Recording.markTapped()`; else with an expandable toolbar, it opens.
- A hold on the arrow's place with the dot or the ring drawn and an expandable toolbar opens the toolbar, with the haptic feedback of a long press.
- After a tap on the toolbar key `ToolbarKey.RECORD` in an expandable toolbar: `setToolbarVisibility(false)`.

`KeyboardSwitcher.showToast(text: String, briefToast: Boolean, replace: Boolean = false)`: today a message that comes while another is up is dropped (`showFakeToast` returns when the view is visible). With `replace` the new text takes the place of the one that is up and gets its own full time; the earlier message's hide is cancelled. Only the lambda that `LatinIME` gives to `Recording.attach` passes `true`, so the later message of the recorder always wins (7.23, "One message at a time") and nothing else in the keyboard changes.

- [ ] **Step 1: Write the failing tests** in `RecordingTest` (a `RecordingMemory` on a temporary file and a `size` the test sets, both through `startForTest`):
  - `` `the arrow's place in each situation` ``: the mode on, a text box of an app not on the list: no ring, no dot; after a start and a stop by the key there: the ring; while recording: the dot and no ring; a password box of the listed app: neither; incognito on: neither; a text box of another app: neither.
  - `` `a tap on the ring starts, the session says ring, and the app need not be tapped twice` `` (`marksRefreshed` grew, the message is `recording_on`).
  - `` `a tap on the dot stops with the reason key and a message; the Record key stops without one` ``.
  - `` `an app joins the list at a start by hand` `` (`memory.apps`).
  - `` `no start with a full file: a message and no line` `` for the key and for the ring (`size = FULL_BYTES`; `lines` stays empty; `recording_full`).
  - `` `the almost full message once a day` ``: `size = ALMOST_FULL_BYTES`: the first start says `recording_on_almost_full`, the second the same day `recording_on`, one the next day (`today`) the first again.
  - `` `in an automatic app a start by hand counts from the last line and a stop by hand stays off` ``: a memory whose file names `org.example.auto`: the message of the start is `recording_on_here`; clock past `LIMIT_MS` with a line written in between: still live; the key stops with `recording_stopped_stays_off` and `memory.startsItself` is false; the same for the dot.
  - `` `a box without an app shows the arrow and never starts` ``: `fieldOpened(null)` and `fieldOpened(info(null, text))`, then `markTapped()` and `toggle(null)`: no ring, no line, no exception.
  - `` `no ring while the mode is disabled` ``: a listed app, `Recording.setMode(latinIME, false)`: no ring; `markTapped()` writes nothing.
  - The existing tests of the Record key pass; `the key starts and the first line is the session` also checks `start == "key"`.
- [ ] **Step 2: Run** `RecordingTest`. Expected: does not compile.
- [ ] **Step 3: Implement `Recording`, `RecordingFile`'s two numbers, the stand-in and the texts.**
- [ ] **Step 4: Run** `RecordingTest`, `RecordingFileTest`. Expected: pass.
- [ ] **Step 5: Change `SuggestionStripView` and add the drawable.** Run the compile of the normal APK's code and `./gradlew -q :app:assembleDebug`. Expected: both build.
- [ ] **Step 6: Look at it once on the emulator** with the debug build and the mode enabled: the arrow in an app not recorded in; the two taps start and the toolbar closes by itself; a tap on the dot stops; the ring stands; a tap starts; a hold on ring and dot opens the toolbar and a tap closes it; a tap on the ring and at once one on the dot leaves the stop's message on screen, for its full time. A defect seen here is fixed here.
- [ ] **Step 7: Commit** `feat: a red ring reminds in apps recorded in before; one tap starts and stops`.

### Task 6: The start by itself

**Files:**
- Modify: `.../recording/Recording.kt`, `app/src/noRecorder/.../Recording.kt`, `app/src/main/java/helium314/keyboard/latin/LatinIME.java` (`onStartInputViewInternal`), `app/src/recorder/res/values/recording_strings.xml`
- Test: `RecordingTest.kt`

**Interfaces:**
- Consumes: everything of Task 5.
- Produces:

```kotlin
// Recording.kt (the stand-in: Unit)
/** The settings of the box that fieldOpened was told about are loaded: here a recording starts by itself. */
@JvmStatic fun fieldReady()
```

- `LatinIME.onStartInputViewInternal` calls `Recording.fieldReady()` right after the block that reloads the settings for a different text field (`if (isDifferentTextField || …) { loadSettings(); … }`), before `updateKeyboardTheme`. `Recording.fieldOpened` stays where it is.
- `fieldReady()` starts when all of this holds: the mode is enabled; nothing is recorded; the box on screen has an app, is `FieldKind.TEXT`, and `memory.startsItself(app)`; the file's size is below `FULL_BYTES`. The start is `state.start(app, kind, idle = true)`, the session line with `Start.AUTO`, the timer, `refreshMark()`. It does not call `memory.startedByHand`.
- Its message: `recording_on_almost_full` under the rule of Task 5; else `recording_on_auto` ("Recording started by itself. Tap the red dot to stop.").
- With the file at `FULL_BYTES` or more it does not start, and shows `recording_full` if `memory.mayShow(FULL, today())`.
- **One message.** When `fieldOpened` ends a recording (another app, the time) and the box it was called for will start by itself in `fieldReady()`, the stop's message is not shown; the end line is written as always.
- `deleteRecording` and the mode switch stop through `Recording.stop(reason)`, which never calls `memory.stoppedByHand`.

- [ ] **Step 1: Write the failing tests** in `RecordingTest` (a memory whose file names `org.example.auto` as automatic; `open(app, type)` below means `fieldOpened(info(app, type))` followed by `fieldReady()`):
  - `` `a text box of the automatic app starts by itself` ``: the first line is a session with `start == "auto"`, the message is `recording_on_auto`, the dot is wanted, `memory.apps` is empty.
  - `` `nothing starts by itself` `` in each of: another app; the automatic app's password box; incognito on; the mode disabled; a recording already running in the same app (no second session line).
  - `` `a box without an app does not start by itself` ``.
  - `` `the owner's stop holds through a restart, and a tap takes it back` ``: started by itself, `markTapped()`; `open` again: no session; `Recording.resetForTest()`, attach and `startForTest` with a new `RecordingMemory` on the same file, `open`: no session and the ring is wanted; `markTapped()` starts with `start == "ring"`; after a stop by another app, `open` starts by itself again.
  - `` `it ends 15 minutes after its last line and starts again at the next box` ``: lines written at `LIMIT_MS - 1`; at `2 * LIMIT_MS - 2` still live; left alone past the limit, `open` writes an `end` with `idle`, then a new session, and only the start's message is shown.
  - `` `coming from another app only the start's message is shown` ``: a recording by hand in app `a`, then `open("org.example.auto", text)`: the lines are `end` with `app` and a session with `auto`; `messages` holds `recording_on_auto` alone.
  - `` `the session line holds the settings of its own box` ``: load the settings for a box in which auto-correction is off (`Settings.getInstance().loadSettings` with that box's `InputAttributes`, as `LatinIME.loadSettings` does), call `fieldOpened` for a box of the automatic app: no line yet; load the settings for that box; `fieldReady()`: the session line's `autoCorrection` is true.
  - `` `with a full file nothing starts and the message shows once a day` ``: `size = FULL_BYTES`: `open` twice: no line, `recording_full` once; the next day once more.
  - `` `Delete does not set the owner's stop` ``: started by itself, `deleteRecording(latinIME)`, `open`: a new session.
  - `` `the mode switched off ends it without the owner's stop` ``: started by itself, `Recording.setMode(latinIME, false)`: `end` with `off`; `setMode(true)`, `open`: a new session.
- [ ] **Step 2: Run** `RecordingTest`. Expected: does not compile.
- [ ] **Step 3: Implement `fieldReady`, the quiet stop, the stand-in, the text and the call in `LatinIME`.**
- [ ] **Step 4: Run** `RecordingTest`, `RecordingShareTest` and the compile of the normal APK's code. Expected: pass.
- [ ] **Step 5: Commit** `feat: recording starts by itself in the Google app, and a stop there holds`.

### Task 7: "Forget the apps" on the debug page

**Files:**
- Modify: `.../recording/RecordingShare.kt` (`RecordingRows`), `app/src/recorder/res/values/recording_strings.xml`
- Test: `RecordingShareTest.kt`

**Interfaces:**
- Consumes: `Recording.memory(context)`, `RecordingMemory.apps`, `forgetApps()`.
- Produces:

```kotlin
/** The names of the apps on the list as the phone shows them, the package name where the phone knows none; sorted. */
fun listedApps(context: Context): List<String>
fun forgetApps(context: Context)     // empties the list and redraws the arrow's place
```

A line "Forget the apps" under "Delete recording", shown while the mode is enabled. Its description names the apps (`listedApps`, joined with commas), or says that there are none yet; a tap with a list asks once ("Forget these apps? The ring shows again after the next recording you start in each.") and then calls `forgetApps`. Texts: `recording_forget`, `recording_forget_none`, `recording_forget_confirm`.

- [ ] **Step 1: Write the failing tests** in `RecordingShareTest`: `` `forgetting empties the list, leaves the owner's stop and the recording` `` (a start by hand in `a`, a stop by hand in the automatic app; after `forgetApps`: `apps` empty, `startsItself` still false, the recording file as long as before); `` `an app the phone does not know is named by its package` ``; `` `the automatic app is not named` ``; `` `deleting the recording leaves the list` `` (`deleteRecording`, then `memory.apps` as before).
- [ ] **Step 2: Run** `RecordingShareTest`. Expected: does not compile.
- [ ] **Step 3: Implement the two functions, the line and the texts.**
- [ ] **Step 4: Run** `RecordingShareTest`. Expected: pass.
- [ ] **Step 5: Commit** `feat: the debug page can forget the apps recorded in`.

### Task 8: The PC reader's made-up recording

**Files:**
- Modify: `suffix-engine/cli/src/test/kotlin/suffixchain/cli/MadeUpReplay.kt`, `RecordingFileTest.kt`, `RecordingReaderTest.kt`, and the test class of `ReplayCases`
- No file under `suffix-engine/cli/src/main` changes. If a test below cannot pass without one, stop and report: the design says the reader needs no change.

**Interfaces:**
- Produces: `MadeUpReplay.lines17`: one made-up session as 0.17.0 writes it: a session line with `start` `auto`, a field line with `imeOptions`, a word typed with one letter deleted and typed again, a `cursor` line whose `before` holds dots, a `backspace` line whose `deleted` is one dot, an `end` line with `idle`.

- [ ] **Step 1: Write the failing tests:** the existing tests of older made-up recordings, which have no `start`, pass unchanged; `aRecordingOf017IsRead` (`RecordingFileTest`: version `0.17.0-recording`, the session's last line is `end`, the field line `has("imeOptions")`, the session line's `start` reads `auto`); `aSessionEndedByIdleSaysSo` (`RecordingReaderTest`: the summary of `lines17` names `idle` where it names `time` for others); in the replay's tests `aDeletedLetterOfTheOpenWordIsFollowedBesideDots` (the word of `lines17` with its deleted letter is followed exactly as the same word in a session without the dotted lines).
- [ ] **Step 2: Run** `./gradlew -q :cli:test` from `suffix-engine/`. Expected: the new tests fail for the missing `lines17`.
- [ ] **Step 3: Add `lines17`.**
- [ ] **Step 4: Run** `./gradlew -q :cli:test`. Expected: all pass.
- [ ] **Step 5: Commit** `test: the reader reads a recording of 0.17.0`.

### Task 9: The emulator, the version and the record

**Files:**
- Modify: `app/build.gradle.kts` (0.17.0, version code 28), `CHANGELOG.md` (`## 0.17.0`), `docs/wpR-notes.md` ("How to use it", "Known limits"), the design's 7.23 ("As built") and its state line
- Create: `docs/wp23-notes.md`

- [ ] **Step 1: All tests once more:** each class under `app/src/test/java/io/github/kadirhas/eklemeli/recording/`, `InputLogicTest` (its one known failure is HeliBoard's own), and `./gradlew -q :engine:test :cli:test` from `suffix-engine/`.
- [ ] **Step 2: Build debug and the signed release and recording APKs**, run `.github/check-apks.sh <release.apk> <recording.apk>`. The signed recording APK installs over the 0.16.0 one and keeps the settings.
- [ ] **Step 3: On the emulator** (Turkish with English and Swedish), with the debug build and again with the signed recording APK, 7.23's list under "Tests and the emulator check", each line written into `docs/wp23-notes.md` with what was seen:
  - the list empty: the arrow, the two taps, the toolbar closing, the dot, the stop by the dot with its message, the ring after the app was closed and opened, the hold, the browser's arrow, the arrow in a password box of a listed app;
  - the start by itself with the browser as the automatic app: write `{"automatic":["<the browser's package>"]}` to `no_backup/recording/state.json` of the keyboard (`run-as` on the debug build, `adb root` on the signed one, the file owned by the app), stop the keyboard so that it reads the file; then the boxes of `suffix-engine/emulator/fields.html`, the address bar, the password box, the message app and back, the stop by the dot and the keyboard stopped and started, the tap on the ring, the next visit;
  - one recording left alone for 16 minutes ends with `idle`;
  - with the keyboard left open and nothing typed for those 16 minutes, what stands in the arrow's place and whether the next key is recorded: written down as seen (the design starts a recording where a box opens, not at a key);
  - the dots: a made-up text pasted through the app's own menu while recording, the cursor moved to its end, three letters deleted, a word typed behind it; a search of the file for each pasted word finds nothing, the typed word is there, and the lines have the real lengths; a word typed with its automatic capital and two of its letters deleted shows the letters; one tap into a pasted word, and what the file then holds;
  - the file padded to 8 MB and to the limit (lines appended by `adb`): the "almost full" message once; at the limit no start, the reason at a tap, no new line;
  - `suffix-engine/recording.sh` reads the recordings of these runs;
  - the normal APK shows the arrow in every one of these places;
  - the time per key with recording on against 0.16.0 in the same emulator session, measured as `docs/wp8-notes.md` ("Time per key") did.
- [ ] **Step 4: Write the record.** The changelog in plain words: what the owner of the recording APK notices (the ring and its tap, the hold for the toolbar, the Google app starting by itself and how a stop holds, dots for text that was not typed, the messages about the file), and that the normal APK does not change. `docs/wpR-notes.md`: "How to use it" as it is now; the limit "Pasted text can still end up in the file" is replaced by what the dots cover and the one thing they do not (a pasted word the cursor is put in). The design's 7.23 gets "As built" with what differs from the section. `docs/wp23-notes.md` also lists what the owner's phone has to show: Gemini and the search box start by themselves, the stop holds over a day, whether the two boxes' `field` lines differ.
- [ ] **Step 5: Commit**, then ask for one independent review of the whole branch against 7.23 and this plan, fix what it finds with tests, commit, and stop: merging, pushing and the tag `v0.17.0` each wait for the owner's word.
