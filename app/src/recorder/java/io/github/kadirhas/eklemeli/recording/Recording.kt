// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.DebugSettings
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.InputTypeUtils
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.defaultToolbarPref
import helium314.keyboard.latin.utils.prefs
import io.github.kadirhas.eklemeli.SuffixBar
import io.github.kadirhas.eklemeli.SuffixChain
import suffixchain.engine.PersonalEngine
import java.lang.ref.WeakReference
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * The recording mode (design 7.12, 7.23): the one object the keyboard calls. This file is compiled
 * only into the build types that carry the recorder (`recording`, and those used for tests and
 * the emulator). The normal APK gets the empty stand-in of the same name from
 * `app/src/noRecorder/`. Every function that shared code calls exists in both files.
 *
 * Whether recording runs is kept in memory only ([RecordingState]), so a restarted keyboard
 * always comes back with recording off. Nothing is recorded unless [live] says so.
 *
 * Since design 7.23 the recorder also decides what stands in the place of the bar's arrow: the
 * dot while recording ([wantsMark]), a ring where the owner has recorded before and nothing is
 * recorded now ([wantsRing]); a tap there comes back as [markTapped]. What it has to remember
 * for that is [RecordingMemory], a small file beside the recording.
 */
object Recording {
    /** The recorder is part of this build. */
    const val AVAILABLE = true

    /** The start of the shared file's name. The release workflow looks for this text to make
     *  sure the normal APK does not carry the recorder (`.github/check-apks.sh`). */
    const val SHARED_NAME = "eklemeli-recording-"

    /** The setting "the recording mode is enabled" (the debug page). */
    const val PREF_MODE = DebugSettings.PREF_RECORDING_MODE

    private var context: Context? = null
    private var markOnScreen: () -> Boolean = { false }
    private var refreshMark: () -> Unit = {}
    private var showMessage: (Int, String?) -> Unit = { _, _ -> }
    /** A short message on the keyboard; [detail] fills the text's one gap, where it has one. */
    private fun show(message: Int, detail: String? = null) = showMessage(message, detail)
    /** Has the keyboard write the line about the box now, if one is owed ([owesFieldLine]). */
    private var fieldLine: () -> Unit = {}

    /** Counts while the phone sleeps, so the 15 minutes are real minutes. */
    private var now: () -> Long = { SystemClock.elapsedRealtime() }
    private val state = RecordingState { now() }

    private var recordingFile: RecordingFile? = null
    private var linesForTest: MutableList<String>? = null
    private var timerForTest = true

    private var recordingMemory: RecordingMemory? = null
    private var memoryForTest: RecordingMemory? = null
    private var sizeForTest: (() -> Long)? = null
    private var today: () -> LocalDate = { LocalDate.now() }

    /** The box on screen: its app and its kind, remembered also while nothing is recorded. */
    private var boxApp: String? = null
    private var boxKind = FieldKind.NOT_TEXT
    /** The number the app declared for the box on screen: a refusal names it, so that a report needs no guessing. */
    private var boxType = 0

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /**
     * Stops recording while nothing is typed. It can be late after sleep, so [live] and [fieldOpened] check the time too.
     * A recording that counts from its last line (design 7.23) is asked again when its time would be over.
     */
    private val timeUp = object : Runnable {
        override fun run() {
            if (state.expired()) stop(state.expiry)
            else if (state.isOn && timerForTest) mainHandler.postDelayed(this, state.remaining())
        }
    }

    /** What [markOnScreen] said when the main thread last asked; other threads must not ask the views. */
    @Volatile private var markWasOnScreen = false

    /**
     * From LatinIME.onCreate. [markOnScreen]: the dot is drawn and visible now. [refreshMark]:
     * redraw the bar's arrow. [show]: show a short message (a string resource, and what fills its gap) on the keyboard.
     */
    fun attach(context: Context, markOnScreen: () -> Boolean, refreshMark: () -> Unit, show: (Int, String?) -> Unit, fieldLine: () -> Unit) {
        this.context = context.applicationContext ?: context
        this.markOnScreen = markOnScreen
        this.refreshMark = refreshMark
        this.showMessage = show
        this.fieldLine = fieldLine
        // a keyboard that was started again is off, and writes no end line
        state.stop()
        mainHandler.removeCallbacks(timeUp)
        boxApp = null
        boxKind = FieldKind.NOT_TEXT
        boxType = 0
    }

    @JvmStatic val isOn: Boolean get() = state.isOn

    /** The dot is to be drawn: on, and the field allows it. */
    @JvmStatic val wantsMark: Boolean get() = state.fieldAllows

    /**
     * The ring is to be drawn: the mode is enabled, nothing is recorded, the box on screen is an
     * ordinary text box and its app is listed. Asked whenever the bar is drawn, so the cheap
     * questions come first; nothing here reads the disk once the memory has been read.
     */
    @JvmStatic val wantsRing: Boolean get() {
        if (state.isOn || boxKind != FieldKind.TEXT) return false
        val app = boxApp ?: return false
        val context = context ?: return false
        return modeEnabled(context) && memory(context).isListed(app)
    }

    /**
     * The one check of every recording call: on, the field allows it, the dot is on screen, and
     * the 15 minutes are not over (if they are, recording stops here). With recording off, the
     * first line is all that runs.
     */
    @JvmStatic
    fun live(): Boolean {
        if (!state.isOn) return false
        if (state.expired()) {
            stop(state.expiry)
            return false
        }
        if (!state.fieldAllows) return false
        if (Looper.myLooper() == Looper.getMainLooper()) markWasOnScreen = markOnScreen()
        return markWasOnScreen
    }

    /**
     * What the keyboard asks its dictionaries on behalf of [word] (the letters being typed, a
     * word the space is about to keep, a word it learns) is kept for the next engine line. Not
     * for a word nobody typed here: its questions would name it on a line of another word.
     */
    @JvmStatic
    fun asksAbout(word: String): Boolean = state.isOn && typedText.mayAskAbout(word)

    /** The Record key: starts in an ordinary text field while the mode is enabled; stops when on. */
    fun toggle(editorInfo: EditorInfo?) {
        context?.let { rememberBox(editorInfo, it) }
        if (state.isOn) stopByHand(byDot = false) else startByHand(Start.KEY)
    }

    /** A tap on the ring (starts) or on the dot (stops, with a message). Where neither is to be drawn it does nothing. */
    @JvmStatic
    fun markTapped() {
        if (state.isOn) {
            if (state.fieldAllows) stopByHand(byDot = true)
        } else if (wantsRing) startByHand(Start.RING)
    }

    /**
     * A start by the Record key or the ring, in the box on screen. The file's size is asked here,
     * so that a start at the limit is refused instead of leaving a lone end line.
     */
    private fun startByHand(how: Start) {
        val context = context ?: return
        if (!modeEnabled(context)) return
        val app = boxApp
        if (app == null || boxKind != FieldKind.TEXT) {
            if (app != null && boxKind == FieldKind.NOT_TEXT) show(R.string.recording_not_here_kind, "0x%x".format(boxType))
            else show(R.string.recording_not_here)
            return
        }
        val size = fileSize(context)
        if (size >= RecordingFile.FULL_BYTES) {
            show(R.string.recording_full)
            return
        }
        val memory = memory(context)
        // begun in an app where recording starts by itself, it counts its 15 minutes from the last line
        val automatic = memory.isAutomatic(app)
        begin(context, app, how, idle = automatic)
        memory.startedByHand(app)
        refreshMark()
        // the dot is drawn: the line about the box comes before the first key. The Record key's own path
        // has the keyboard write it (`KeyboardActionListenerImpl`); a tap on the ring reaches no other code.
        if (how == Start.RING) fieldLine()
        show(startMessage(memory, size) ?: if (automatic) R.string.recording_on_here else R.string.recording_on)
    }

    /** The message "almost full" if it is due: from 8 MB, at most once a day, and counted as shown only when it is. */
    private fun startMessage(memory: RecordingMemory, size: Long): Int? =
        R.string.recording_on_almost_full.takeIf { size >= RecordingFile.ALMOST_FULL_BYTES && memory.mayShow(DailyMessage.ALMOST_FULL, today()) }

    /** Recording is switched on in the box on screen, and the session's first line is written. */
    private fun begin(context: Context, app: String, how: Start, idle: Boolean) {
        state.start(app, boxKind, idle)
        if (linesForTest == null) file(context).begin()
        sessionBegins()
        write(sessionLine(context, app, how))
        mainHandler.removeCallbacks(timeUp)
        if (timerForTest) mainHandler.postDelayed(timeUp, RecordingState.LIMIT_MS)
    }

    /**
     * A stop by the Record key or the dot. In an app where recording starts by itself this is
     * the owner's stop, which holds until they start there by hand; it is set here and not by
     * the reason, because Delete on the debug page ends a recording with the same reason.
     */
    private fun stopByHand(byDot: Boolean) {
        val context = context
        val app = boxApp
        val staysOff = context != null && app != null && memory(context).isAutomatic(app)
        if (staysOff) memory(context!!).stoppedByHand(app!!)
        stop(StopReason.KEY)
        when {
            staysOff -> show(R.string.recording_stopped_stays_off)
            byDot -> show(R.string.recording_stopped_dot) // one tap can happen by accident
        }
    }

    /**
     * A field opens, or its kind changed (incognito mode): stops in another app, pauses where nothing is recorded.
     * Where the box that opens will start a recording by itself in [fieldReady], a recording that ends here
     * ends without its message: the keyboard shows one message at a time, and the start's is the later one.
     */
    @JvmStatic
    fun fieldOpened(editorInfo: EditorInfo?) {
        val context = context ?: return
        rememberBox(editorInfo, context)
        if (!state.isOn) {
            refreshMark() // the ring or the arrow, by the new box
            return
        }
        if (state.expired()) {
            stop(state.expiry, quiet = startsItselfHere(context))
            return
        }
        val reason = state.fieldOpened(boxApp, boxKind)
        if (reason != null) {
            stopped(reason, quiet = startsItselfHere(context))
            return
        }
        fieldLineOwed = true
        typedText.moved() // the word the keyboard holds in this box is not the one that was being typed
        refreshMark()
    }

    /**
     * The settings of the box that [fieldOpened] was told about are loaded: here a recording
     * starts by itself (design 7.23), so that its session line holds the settings of its own
     * box. It adds nothing to the list of apps and does not touch the owner's stop.
     */
    @JvmStatic
    fun fieldReady() {
        val context = context ?: return
        if (state.isOn) {
            refreshMark() // the dot or the incognito icon: the bar draws by the box's settings, loaded only now
            return
        }
        val app = boxApp
        if (app == null || boxKind != FieldKind.TEXT || !modeEnabled(context) || !memory(context).startsItself(app)) {
            refreshMark() // the settings the bar draws by are the new box's only now
            return
        }
        val memory = memory(context)
        val size = fileSize(context)
        if (size >= RecordingFile.FULL_BYTES) { // the ring stands, and says why once a day
            refreshMark()
            if (memory.mayShow(DailyMessage.FULL, today())) show(R.string.recording_full)
            return
        }
        begin(context, app, Start.AUTO, idle = true)
        refreshMark()
        show(startMessage(memory, size) ?: R.string.recording_on_auto)
    }

    /** The box on screen is one in which [fieldReady] starts a recording, once nothing is recorded. */
    private fun startsItselfHere(context: Context): Boolean {
        val app = boxApp ?: return false
        return boxKind == FieldKind.TEXT && modeEnabled(context) && memory(context).startsItself(app) &&
            fileSize(context) < RecordingFile.FULL_BYTES
    }

    private fun rememberBox(editorInfo: EditorInfo?, context: Context) {
        boxApp = editorInfo?.packageName
        boxKind = fieldKindOf(editorInfo, incognito(context))
        boxType = editorInfo?.inputType ?: 0
    }

    private fun modeEnabled(context: Context) = context.prefs().getBoolean(PREF_MODE, Defaults.PREF_RECORDING_MODE)

    /** Asked at a start and nowhere on the path of a key. */
    private fun fileSize(context: Context): Long = sizeForTest?.invoke() ?: file(context).size

    /** As HeliBoard's study decided where it may run (`isBackgroundGatheringUsed`). */
    fun fieldKindOf(editorInfo: EditorInfo?, incognito: Boolean): FieldKind {
        if (editorInfo == null) return FieldKind.NOT_TEXT
        val attributes = InputAttributes(editorInfo, false, "")
        val inputType = attributes.mInputType
        return when {
            attributes.mIsPasswordField -> FieldKind.PASSWORD
            attributes.mNoLearning || incognito -> FieldKind.NO_LEARNING
            inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT -> FieldKind.NOT_TEXT
            InputTypeUtils.isEmailVariation(inputType and InputType.TYPE_MASK_VARIATION) -> FieldKind.EMAIL_ADDRESS
            else -> FieldKind.TEXT
        }
    }

    /** Read from the setting itself: the keyboard's own copy of the settings is reloaded a moment later. */
    private fun incognito(context: Context) =
        context.prefs().getBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, Defaults.PREF_ALWAYS_INCOGNITO_MODE)

    /**
     * Ends a running recording. May be called from any thread (the file's writer calls it at the size limit).
     * It never sets the owner's stop: that comes from the two taps themselves ([stopByHand]). [quiet]: without a message.
     */
    fun stop(reason: StopReason, quiet: Boolean = false) {
        synchronized(state) {
            if (!state.isOn) return
            state.stop()
        }
        stopped(reason, quiet)
    }

    /** Recording has just been switched off in [state]: the end line, the dot, the message unless [quiet]. */
    private fun stopped(reason: StopReason, quiet: Boolean = false) {
        writeHeldUndo()
        write(RecordingLines.end(sinceStart(), reason.word), last = true)
        onMainThread {
            mainHandler.removeCallbacks(timeUp)
            refreshMark()
            when (reason) {
                StopReason.KEY -> null // the owner did it
                StopReason.OTHER_APP -> R.string.recording_stopped_app
                StopReason.TIME -> R.string.recording_stopped_time
                StopReason.SIZE -> R.string.recording_stopped_size
                StopReason.FILE -> R.string.recording_stopped_file
                StopReason.MODE_OFF -> R.string.recording_stopped_off
                StopReason.IDLE -> R.string.recording_stopped_idle
            }?.takeUnless { quiet }?.let { show(it) }
        }
    }

    /**
     * Enables or disables the mode. Enabled, the Record key is the first key of the toolbar;
     * disabled, the key is switched off there and a running recording stops. The file stays.
     */
    fun setMode(context: Context, enabled: Boolean) {
        val prefs = context.prefs()
        val record = ToolbarKey.RECORD.name
        val others = prefs.getString(Settings.PREF_TOOLBAR_KEYS, defaultToolbarPref)!!.split(Separators.ENTRY)
            .filterNot { it.substringBefore(Separators.KV) == record }
        prefs.edit {
            putBoolean(PREF_MODE, enabled)
            putString(Settings.PREF_TOOLBAR_KEYS, (listOf(record + Separators.KV + enabled) + others).joinToString(Separators.ENTRY))
        }
        if (!enabled) stop(StopReason.MODE_OFF)
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    /** The debug page's "Forget the apps": the list is emptied, and the ring goes where it stood. */
    fun forgetApps(context: Context) {
        memory(context).forgetApps()
        onMainThread { refreshMark() }
    }

    /** What the recorder remembers besides the recording (design 7.23). Read from its file once per process. */
    fun memory(context: Context): RecordingMemory =
        memoryForTest ?: recordingMemory ?: RecordingMemory(RecordingMemory.of(context)).also { recordingMemory = it }

    /** The recording file, with the one writer thread that Share and Delete must also go through. */
    fun file(context: Context): RecordingFile =
        recordingFile ?: RecordingFile(RecordingFile.of(context)) { stop(it) }.also { recordingFile = it }

    /**
     * The lines go to [lines] instead of the file, and the time comes from [now]. Recording stays off.
     * [size]: the size of the recording file. [memory]: in the place of the one read from the phone. [today]: the day for the daily messages.
     */
    fun startForTest(
        lines: MutableList<String>, now: () -> Long = { 0 }, markOnScreen: () -> Boolean = { true }, timer: Boolean = true,
        size: () -> Long = { 0 }, memory: RecordingMemory? = null, today: () -> LocalDate = { LocalDate.now() },
    ) {
        linesForTest = lines
        this.now = now
        this.markOnScreen = markOnScreen
        timerForTest = timer
        sizeForTest = size
        memoryForTest = memory
        this.today = today
        state.stop()
    }

    /** As in a new process: off, nothing attached. */
    fun resetForTest() {
        state.stop()
        mainHandler.removeCallbacks(timeUp)
        context = null
        markOnScreen = { false }
        refreshMark = {}
        showMessage = { _, _ -> }
        fieldLine = {}
        now = { SystemClock.elapsedRealtime() }
        linesForTest = null
        timerForTest = true
        recordingFile = null
        markWasOnScreen = false
        recordingMemory = null
        memoryForTest = null
        sizeForTest = null
        today = { LocalDate.now() }
        boxApp = null
        boxKind = FieldKind.NOT_TEXT
        boxType = 0
    }

    // ------- what is recorded while typing -------

    /** The keyboard on screen. Kept without holding it in memory longer than the keyboard itself does. */
    private var currentKeyboard = WeakReference<Keyboard>(null)
    private var writtenKeyboard = WeakReference<Keyboard>(null)
    /** The keyboards this session has written in full (name, size and keys), each with its number. */
    private val writtenLayouts = HashMap<List<Any>, Int>()
    private var fieldLineOwed = false
    /** When the last letter or backspace came, or -1: the next bar line says how long the bar took. */
    private var lastKeyAt = -1L
    /** The fix of the engine's last answer, if the space may write it. Set from the thread that asks the engine. */
    @Volatile private var engineFix: String? = null
    /** The first suggestion the rule for letters that are no word let the space write, by the last `engine` line (design 7.20). */
    @Volatile private var suggestionFix: String? = null
    /** The word the rule for short words let the space write, by the last `engine` line (design 7.27). */
    @Volatile private var shortFix: String? = null
    /** The word the rule for swapped letters let the space write, by the last `engine` line (design 7.29). */
    @Volatile private var swappedFix: String? = null
    /** The twin with a Swedish `å` or `ä` that the space may write, by the last `engine` line (design 7.31). */
    @Volatile private var twinFix: String? = null
    /** What this session has written about "is this a word of another language": every string once, and again if its answer changes. */
    private val askedWritten = HashMap<String, Boolean>()
    /** The same for "is this, in small letters, a common word of another language", which is asked about a name of the pack. */
    private val askedSmallWritten = HashMap<String, Boolean>()
    /** The same for "how common is this word in another language", which is asked about two readings of a word with a digit. */
    private val askedCountsWritten = HashMap<String, Int>()
    private var lastWritten: String? = null
    private var lastSeparator = ""
    private var openView: String? = null
    private var clipboardTextFollows = false
    /** The text being written is what the clipboard held: it must not be written as a word's separator either. */
    private var clipboardTextIsWritten = false
    /** The line of a fix that is being taken back, held until its backspace line is written. */
    private var heldUndo: String? = null
    /** What was typed in the running recording: the lines with the text of the box show that, and dots for the rest (design 7.23). */
    private val typedText = TypedText()

    @Synchronized private fun takeHeldUndo(): String? = heldUndo.also { heldUndo = null }
    @Synchronized private fun holdUndo(line: String) { heldUndo = line }
    private fun writeHeldUndo() { takeHeldUndo()?.let { write(it) } }

    /** A new session: nothing is left over from the one before. */
    private fun sessionBegins() {
        writtenKeyboard = WeakReference(null)
        writtenLayouts.clear()
        fieldLineOwed = true
        lastKeyAt = -1
        engineFix = null
        suggestionFix = null
        synchronized(askedWritten) { askedWritten.clear() }
        synchronized(askedSmallWritten) { askedSmallWritten.clear() }
        synchronized(askedCountsWritten) { askedCountsWritten.clear() }
        SuffixChain.takeAsked() // what was asked before this session is not its own
        SuffixChain.takeAskedSmall()
        SuffixChain.takeAskedCounts()
        lastWritten = null
        lastSeparator = ""
        openView = null
        clipboardTextFollows = false
        clipboardTextIsWritten = false
        takeHeldUndo()
        typedText.clear()
    }

    /**
     * A keyboard was put on screen. It is remembered also while recording is off; its line is
     * written before the next key line. Coming back to a keyboard closes the emoji or clipboard view.
     */
    @JvmStatic
    fun keyboard(keyboard: Keyboard) {
        currentKeyboard = WeakReference(keyboard)
        if (openView != null) view(openView!!, false)
    }

    /** The field's line is still to be written, and may be written now. */
    @JvmStatic fun owesFieldLine(): Boolean = fieldLineOwed && live()

    /** Once per field, and only once the dot is on screen: the kind of field and the text around the cursor. */
    @JvmStatic
    fun fieldShown(inputType: Int, imeOptions: Int, before: CharSequence?, after: CharSequence?) {
        if (!fieldLineOwed || !live()) return
        fieldLineOwed = false
        write(RecordingLines.field(sinceStart(), FieldKind.TEXT.word, inputType, imeOptions, shownAround(before), shownAround(after)))
    }

    /**
     * A key that is not a delete. [codePoint]: what it writes, or not a code point for a
     * functional key, which is then named by [keyCode]. [x], [y]: negative without a touch point.
     */
    @JvmStatic
    fun key(codePoint: Int, keyCode: Int, x: Int, y: Int, repeat: Boolean) {
        if (keyCode == KeyCode.DELETE || keyCode == KeyCode.DELETE_WORD) return // the backspace line
        if (!live()) return
        writeHeldUndo()
        clipboardTextFollows = false
        clipboardTextIsWritten = false
        writeKeyboardIfChanged()
        val writes = codePoint > 0
        if (writes) {
            lastKeyAt = now()
            typedText.key(codePoint)
        }
        val touched = x >= 0 && y >= 0
        write(RecordingLines.key(
            sinceStart(), if (writes) codePoint else keyCode, if (writes) String(Character.toChars(codePoint)) else "",
            x.takeIf { touched }, y.takeIf { touched }, repeat,
        ))
    }

    private fun writeKeyboardIfChanged() {
        val keyboard = currentKeyboard.get() ?: return
        if (writtenKeyboard.get() === keyboard) return
        writtenKeyboard = WeakReference(keyboard)
        val keys = keyboard.sortedKeys.map { key ->
            val code = key.code
            val label = if (code > 0) String(Character.toChars(code)) else key.outputText ?: key.label ?: ""
            KeyRect(code, label, key.x, key.y, key.width, key.height)
        }
        val id = keyboard.mId.element.name.lowercase(Locale.ROOT)
        // A keyboard is written in full once per session. The letters and their capitals take turns
        // at every sentence, and each of those lines would hold all the keys again.
        val layout = listOf(id, keyboard.mOccupiedWidth, keyboard.mOccupiedHeight, keys)
        val known = writtenLayouts[layout]
        val n = known ?: (writtenLayouts.size + 1).also { writtenLayouts[layout] = it }
        val (lacks, ownLanguage) = SuffixChain.keyboardForRecording(keyboard)
        write(RecordingLines.keyboard(
            sinceStart(), id, keyboard.mOccupiedWidth, keyboard.mOccupiedHeight, n, keys.takeIf { known == null }, lacks, ownLanguage,
        ))
    }

    /**
     * A backspace. [before] and [after]: the end of the text before the cursor, read before and
     * after the keyboard handled the key; [selection]: what was selected. [word]: the key deletes
     * whole words.
     */
    @JvmStatic
    fun backspace(before: CharSequence?, after: CharSequence?, selection: CharSequence?, word: Boolean, repeat: Boolean) {
        if (!live()) return
        val fixTakenBack = takeHeldUndo()
        val t = sinceStart()
        lastKeyAt = now()
        clipboardTextFollows = false
        clipboardTextIsWritten = false
        val was = before.text()
        val writtenWithSeparator = lastWritten?.let { it + lastSeparator }
        val deleted: String
        val what: String
        if (!selection.isNullOrEmpty()) {
            deleted = selection.toString()
            what = "selection"
        } else if (fixTakenBack != null && writtenWithSeparator != null && was.endsWith(writtenWithSeparator)) {
            deleted = writtenWithSeparator // the written word went, the typed letters came back
            what = "word"
        } else {
            deleted = gone(was, after.text())
            what = if (word || deleted.codePointCount(0, deleted.length) > 1) "word" else "letter"
        }
        // judged before the letters are taken from what was typed: a letter of the word being typed is still known here
        val shown = if (what == "selection") typedText.shown(deleted, openStart = false, openEnd = false) else typedText.shownDeleted(was, deleted)
        typedText.deleted(deleted, left = if (what == "selection") was else was.dropLast(deleted.length))
        write(RecordingLines.backspace(t, shown, what, repeat))
        if (fixTakenBack != null) write(fixTakenBack)
    }

    /**
     * The end of [before] that is no longer there in [after]. Both are only the last characters
     * before the cursor, so after a deletion [after] may start one character earlier.
     */
    private fun gone(before: String, after: String): String {
        var moved = 0 // the window moved back with the cursor
        while (moved < before.length && !after.endsWith(before.substring(0, before.length - moved))) moved++
        var same = 0 // the window stayed
        while (same < before.length && same < after.length && before[same] == after[same]) same++
        var count = minOf(moved, before.length - same)
        // never half of a letter that is two characters long
        if (count in 1 until before.length && Character.isLowSurrogate(before[before.length - count])) count++
        return before.substring(before.length - count)
    }

    /**
     * The engine answered for [typed] (`Suggest.kt`). [mayWrite]: the space will write [fix].
     * [continuedPack], [continuedOther]: a suggestion of a dictionary of the pack's language, of
     * another dictionary, continues the typed letters. [offer]: the word offered for typed letters
     * that are a word. [restore]: [fix] is the typed letters with letters restored that the keyboard
     * has no key for. [name]: [fix] is a name of the pack that the typed letters are read as, with
     * its capital and its mark. [suggestion]: the first suggestion of the dictionaries that the rule
     * for letters that are no word looked at, with the support of the touches for it, its count
     * and whether the space will write it; null where the rule was not asked (design 7.20).
     * [respelled]: the keyboard's own correction where it only respells the typed letters (design 7.26).
     * [short] and [swapped]: the word the rule for short words (design 7.27) or for swapped letters (design 7.29) writes.
     * [twin]: the twin with a Swedish `å` or `ä` on the bar, with [twinBy] where the space will write it (design 7.31 and 7.34).
     * Comes from the thread that looks up suggestions.
     */
    @JvmStatic
    fun engine(
        typed: String, fix: String?, forStart: Boolean, packSentence: Boolean, mayWrite: Boolean,
        stockCorrection: Boolean, continuedPack: Boolean, continuedOther: Boolean, offer: String?, restore: Boolean,
        name: Boolean, suggestion: String? = null, suggestionSupport: Double = 0.0, suggestionCount: Int = 0, suggestionWrites: Boolean = false,
        respelled: String? = null, short: String? = null, swapped: String? = null, twin: String? = null, twinBy: String? = null,
    ) {
        if (!live()) return
        engineFix = fix.takeIf { mayWrite }
        suggestionFix = suggestion.takeIf { suggestionWrites }
        shortFix = short
        swappedFix = swapped
        twinFix = twin.takeIf { twinBy != null }
        // a word nobody typed here, taken up at the cursor: nothing about it is written. What was asked on its
        // behalf was not kept ([asksAbout]); what waits to be written belongs to a word that was typed.
        if (typedText.hides(typed)) return
        val answer = SuffixBar.lastEngineAnswer
        val (inPackDicts, inOtherLanguage, barSentence) = SuffixChain.factsForRecording(typed)
        write(RecordingLines.engine(
            sinceStart(), typed, fix, forStart,
            answer?.fixes.orEmpty().take(FIXES_KEPT).map { FixScore(it.text, it.score) }, (answer?.source ?: PersonalEngine.Source.NONE).name,
            inPackDicts, inOtherLanguage, packSentence, barSentence, mayWrite, stockCorrection, continuedPack || continuedOther,
            offer, answer?.fixes?.firstOrNull()?.changes.orEmpty().map { it.name }.sorted(), continuedPack, continuedOther,
            newlyAsked(SuffixChain.takeAsked(), askedWritten, small = false) + newlyAsked(SuffixChain.takeAskedSmall(), askedSmallWritten, small = true) +
                newlyCounted(SuffixChain.takeAskedCounts()),
            restore, name, suggestion, suggestionSupport, suggestionCount, suggestionWrites, respelled, short, swapped, twin, twinBy,
        ))
    }

    /** Of [asked], what this session has not written yet, or wrote with another answer; [written] keeps what it wrote. */
    private fun newlyAsked(asked: List<Pair<String, Boolean>>, written: HashMap<String, Boolean>, small: Boolean): List<Asked> = synchronized(written) {
        asked.filter { (word, answer) -> written.put(word, answer) != answer }.map { (word, answer) -> Asked(word, answer, small) }
    }

    /** Of [counted], what this session has not written yet, or wrote with another number. */
    private fun newlyCounted(counted: List<Pair<String, Int>>): List<Asked> = synchronized(askedCountsWritten) {
        counted.filter { (word, count) -> askedCountsWritten.put(word, count) != count }.map { (word, count) -> Asked(word, other = false, count = count) }
    }

    /** The bar was given [words] to show. */
    @JvmStatic
    fun bar(words: SuggestedWords) {
        if (!live()) return
        clipboardTextIsWritten = false // the bar is updated after the text was written, never while it is
        val list = words.suggestedWordInfoList
        // the bar of a word nobody typed here (the keyboard took it up at the cursor) would name it and its forms
        if (list.any { it.isKindOf(SuggestedWordInfo.KIND_TYPED) && typedText.hides(it.word) }) return
        val willWrite = if (words.willAutoCorrect && list.size > SuggestedWords.INDEX_OF_AUTO_CORRECTION) SuggestedWords.INDEX_OF_AUTO_CORRECTION else -1
        val ms = if (lastKeyAt < 0) -1 else now() - lastKeyAt
        lastKeyAt = -1
        write(RecordingLines.bar(
            sinceStart(),
            // the bar shows three; the list behind it can hold some twenty more, on every key
            list.take(BAR_WORDS).mapIndexed { index, info -> BarWord(info.word, kindOf(info), index < OWN_ASKED && isOwn(info.word)) },
            list.size, willWrite, stock = willWrite >= 0 && list[willWrite].sourceDict !== SuffixChain.SOURCE, ms = ms,
            // while a word is typed the strip leaves the typed word out; otherwise it shows the list from its start
            shown = if (words.inputStyle == InputStyle.TYPING) SuffixBar.shownWhileTyping(list.size) else (0 until minOf(list.size, SuffixBar.SLOTS)).toList(),
            lang = SuffixChain.barLanguage(),
        ))
    }

    private fun kindOf(info: SuggestedWordInfo): String = when {
        info.isKindOf(SuggestedWordInfo.KIND_TYPED) -> "typed"
        info.sourceDict === SuffixChain.FILL_SOURCE -> "fill"
        // since 0.24.0: a guess from the two words before, and one that took the first place by its share (design 7.33);
        // `-own2` where that one was HeliBoard's second guess (where it was its first, HeliBoard's entry stays: `heliboard`)
        SuffixChain.tookTheMiddleFromTheSecondPlace(info) -> "next2-first-own2"
        SuffixChain.tookTheMiddle(info) -> "next2-first"
        SuffixChain.isFromTwoWords(info) -> "next2"
        SuffixChain.isFromTable(info) -> "next" // since 0.15.0: a guess from a table of word pairs (design 7.21)
        info.sourceDict !== SuffixChain.SOURCE -> "heliboard"
        info.isKindOf(SuggestedWordInfo.KIND_CORRECTION) -> "fix"
        else -> "continuation"
    }

    /** From the owner's own words or a learned stem: the engine knows the word, the pack alone does not. */
    private fun isOwn(word: String) = SuffixChain.knows(word) && !SuffixChain.isWordOfPack(word)

    /** A slot of the bar was tapped. [open]: the keyboard's own path, on which a word can stay open. */
    @JvmStatic
    fun pick(words: SuggestedWords, picked: SuggestedWordInfo, open: Boolean, autoSpace: Boolean) {
        if (!live()) return
        writeHeldUndo()
        clipboardTextIsWritten = false
        lastKeyAt = -1
        val list = words.suggestedWordInfoList
        val slot = list.indexOfFirst { it === picked }.takeIf { it >= 0 } ?: list.indexOfFirst { it.word == picked.word }
        typedText.wrote(picked.word)
        write(RecordingLines.pick(sinceStart(), slot, picked.word, kindOf(picked), open, autoSpace))
    }

    /** A word was written into the field for the letters [typed]. */
    @JvmStatic
    fun word(typed: String, written: String, picked: Boolean, separator: String) {
        if (!live()) return
        writeHeldUndo()
        // a tapped clipboard suggestion closes the open word with its text as the separator: never written
        val sep = if (clipboardTextIsWritten) "" else separator
        clipboardTextIsWritten = false
        // a word nobody typed here, ended by a separator (a paste, then a space): no line, and it stays unknown
        val hidden = !picked && typedText.hides(typed)
        if (!hidden) {
            val reading = SuffixChain.readingForRecording()
            write(RecordingLines.word(
                sinceStart(), typed, written, RecordingLines.decidedBy(typed, written, picked, engineFix, suggestionFix, shortFix, swappedFix, twinFix), sep,
                reading?.first, reading?.second,
            ))
        }
        engineFix = null
        suggestionFix = null
        shortFix = null
        swappedFix = null
        twinFix = null
        lastWritten = written
        lastSeparator = sep
        if (!hidden) {
            typedText.wrote(typed)
            typedText.wrote(written)
        }
        typedText.wrote(sep)
        flush()
    }

    /**
     * Taken back with backspace. [what]: `fix` ([back] is what was typed) or `autospace`
     * ([back] is the form that is open again). The keyboard knows of a fix while it still
     * handles the backspace, so that line waits for the backspace line.
     */
    @JvmStatic
    fun undo(what: String, back: CharSequence) {
        if (!live()) return
        if (!typedText.knows(back.toString())) return // of a word whose line was left out
        val line = RecordingLines.undo(sinceStart(), what, back.toString())
        typedText.wrote(back)
        if (what == "fix") {
            writeHeldUndo()
            holdUndo(line)
        } else write(line)
    }

    /**
     * The keyboard wrote, moved, took or kept a space next to a mark ([what], design 7.15).
     * [endsWord]: the mark ended the word of the last `word` line and got a new space behind it
     * (`written`), or that space was taken away again (`taken`); a fix that is taken back
     * deletes the word with the mark and, while it is there, that space.
     */
    @JvmStatic
    fun space(what: String, endsWord: Boolean) {
        if (!live()) return
        writeHeldUndo()
        write(RecordingLines.space(sinceStart(), what))
        if (endsWord && what == "written") lastSeparator += " "
        if (endsWord && what == "taken") lastSeparator = lastSeparator.removeSuffix(" ")
    }

    /** The cursor was moved or text was selected, not by typing. */
    @JvmStatic
    fun cursor(from: Int, to: Int, selEnd: Int, before: CharSequence?, after: CharSequence?) {
        if (!live()) return
        writeHeldUndo()
        lastKeyAt = -1
        typedText.moved()
        write(RecordingLines.cursor(sinceStart(), from, to, selEnd, shownAround(before), shownAround(after)))
    }

    /**
     * Text that did not come from keys. [kind]: paste, clipboard, slide, voice or text.
     * [length]: negative if not known. [word]: for slide and text only; what a paste or the
     * clipboard held is never passed in.
     */
    @JvmStatic
    fun other(kind: String, length: Int, word: String?) {
        if (!live()) return
        if (kind == "text" && clipboardTextFollows) { // the clipboard suggestion is written as text: its line is there already
            clipboardTextFollows = false
            clipboardTextIsWritten = true
            return
        }
        clipboardTextFollows = kind == "clipboard"
        clipboardTextIsWritten = false
        writeHeldUndo()
        lastKeyAt = -1
        if (word != null) typedText.wrote(word) // a slid word, the text of a key; never what a paste or the clipboard held
        write(RecordingLines.other(sinceStart(), kind, length.takeIf { it >= 0 }, word))
    }

    /**
     * The emoji or clipboard view opens or closes. The view covers the bar, so nothing in it is
     * recorded; this is the one line that is written while the dot is not on screen.
     */
    @JvmStatic
    fun view(which: String, open: Boolean) {
        val wasOpen = openView
        if (open == (wasOpen == which)) return // open already, or not the view that is open
        openView = null
        if (!state.fieldAllows || state.expired()) return
        if (open && wasOpen != null) write(RecordingLines.view(sinceStart(), wasOpen, false)) // from one view straight into the other
        if (open) openView = which
        write(RecordingLines.view(sinceStart(), which, open))
    }

    /** The table of the owner's words changed. [what]: learn, unlearn, forget or spaceWrong. */
    @JvmStatic
    fun table(what: String, word: String) {
        if (!live()) return
        // of a word whose line was left out; a word dropped on the bin is the owner's own act on the bar
        // (the table keeps a word without the capital that began its sentence)
        if (what != "forget" && !typedText.knowsWithoutCapitals(word)) return
        write(RecordingLines.table(sinceStart(), what, word))
    }

    /** Brings the file up to date (a word ended, a field closed). Does not wait for the disk. */
    @JvmStatic
    fun flush() {
        if (state.isOn && linesForTest == null) recordingFile?.flush()
    }

    private fun CharSequence?.text(): String = this?.toString() ?: ""

    /** Text read around the cursor, as the file may hold it: the cursor and the edge of what was read can cut a word. */
    private fun shownAround(text: CharSequence?): String = typedText.shown(text.text(), openStart = true, openEnd = true)

    /** How many of the engine's candidates for a fix are kept, best first. */
    private const val FIXES_KEPT = 3
    /** For how many words of the bar, from the first, "the owner's own" is asked. */
    private const val OWN_ASKED = 4
    /** How many words of the bar's list a bar line holds: the three on screen and three more. */
    private const val BAR_WORDS = 6

    // ------- writing -------

    /** Milliseconds since the session's first line. */
    private fun sinceStart(): Long = now() - state.startedAt

    private fun write(line: String, last: Boolean = false) {
        state.wrote()
        val test = linesForTest
        if (test != null) {
            test.add(line)
            return
        }
        val file = recordingFile ?: return
        if (last) file.appendLast(line) else file.append(line)
    }

    private fun onMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post(action)
    }

    private fun sessionLine(context: Context, app: String, how: Start): String {
        val settings = Settings.getValues()
        val languages = (listOf(RichInputMethodManager.getInstance().currentSubtypeLocale) + settings.mSecondaryLocales)
            .map { it.toLanguageTag() }
        return RecordingLines.session(
            sinceStart(),
            at = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(),
            version = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            app = app,
            languages = languages,
            autoCorrection = settings.mAutoCorrectEnabled,
            autoSpaceShare = 0, // every tap gets its space since 0.13.0 (design 7.19)
            autospaceAfterPunctuation = settings.mAutospaceAfterPunctuation,
            personalised = settings.mUsePersonalizedDicts,
            oneHanded = settings.mOneHandedModeEnabled,
            landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            typedWordShown = settings.mCenterSuggestionTextToEnter,
            start = how.word,
        )
    }
}
