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
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.DebugSettings
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.InputTypeUtils
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.defaultToolbarPref
import helium314.keyboard.latin.utils.prefs
import io.github.kadirhas.eklemeli.SuffixChain
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * The recording mode (design 7.12): the one object the keyboard calls. This file is compiled
 * only into the build types that carry the recorder (`recording`, and those used for tests and
 * the emulator). The normal APK gets the empty stand-in of the same name from
 * `app/src/noRecorder/`. Every function that shared code calls exists in both files.
 *
 * Whether recording runs is kept in memory only ([RecordingState]), so a restarted keyboard
 * always comes back with recording off. Nothing is recorded unless [live] says so.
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
    private var show: (Int) -> Unit = {}

    /** Counts while the phone sleeps, so the 15 minutes are real minutes. */
    private var now: () -> Long = { SystemClock.elapsedRealtime() }
    private val state = RecordingState { now() }

    private var recordingFile: RecordingFile? = null
    private var linesForTest: MutableList<String>? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /** Stops recording while nothing is typed. It can be late after sleep, so [live] and [fieldOpened] check the time too. */
    private val timeUp = Runnable { if (state.expired()) stop(StopReason.TIME) }

    /** What [markOnScreen] said when the main thread last asked; other threads must not ask the views. */
    @Volatile private var markWasOnScreen = false

    /**
     * From LatinIME.onCreate. [markOnScreen]: the dot is drawn and visible now. [refreshMark]:
     * redraw the bar's arrow. [show]: show a short message (a string resource) on the keyboard.
     */
    fun attach(context: Context, markOnScreen: () -> Boolean, refreshMark: () -> Unit, show: (Int) -> Unit) {
        this.context = context.applicationContext ?: context
        this.markOnScreen = markOnScreen
        this.refreshMark = refreshMark
        this.show = show
        // a keyboard that was started again is off, and writes no end line
        state.stop()
        mainHandler.removeCallbacks(timeUp)
    }

    @JvmStatic val isOn: Boolean get() = state.isOn

    /** The dot is to be drawn: on, and the field allows it. */
    @JvmStatic val wantsMark: Boolean get() = state.fieldAllows

    /**
     * The one check of every recording call: on, the field allows it, the dot is on screen, and
     * the 15 minutes are not over (if they are, recording stops here). With recording off, the
     * first line is all that runs.
     */
    @JvmStatic
    fun live(): Boolean {
        if (!state.isOn) return false
        if (state.expired()) {
            stop(StopReason.TIME)
            return false
        }
        if (!state.fieldAllows) return false
        if (Looper.myLooper() == Looper.getMainLooper()) markWasOnScreen = markOnScreen()
        return markWasOnScreen
    }

    /** The Record key: starts in an ordinary text field while the mode is enabled; stops when on. */
    fun toggle(editorInfo: EditorInfo?) {
        if (state.isOn) {
            stop(StopReason.KEY)
            return
        }
        val context = context ?: return
        if (!context.prefs().getBoolean(PREF_MODE, Defaults.PREF_RECORDING_MODE)) return
        val app = editorInfo?.packageName
        if (app == null || !state.start(app, fieldKindOf(editorInfo, incognito(context)))) {
            show(R.string.recording_not_here)
            return
        }
        if (linesForTest == null) file(context).begin()
        write(sessionLine(context, app))
        mainHandler.removeCallbacks(timeUp)
        mainHandler.postDelayed(timeUp, RecordingState.LIMIT_MS)
        refreshMark()
        show(R.string.recording_on)
    }

    /** A field opens, or its kind changed (incognito mode): stops in another app, pauses where nothing is recorded. */
    @JvmStatic
    fun fieldOpened(editorInfo: EditorInfo?) {
        if (!state.isOn) return
        if (state.expired()) {
            stop(StopReason.TIME)
            return
        }
        val context = context ?: return
        val reason = state.fieldOpened(editorInfo?.packageName, fieldKindOf(editorInfo, incognito(context)))
        if (reason != null) stopped(reason) else refreshMark()
    }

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

    /** Ends a running recording. May be called from any thread (the file's writer calls it at the size limit). */
    fun stop(reason: StopReason) {
        synchronized(state) {
            if (!state.isOn) return
            state.stop()
        }
        stopped(reason)
    }

    /** Recording has just been switched off in [state]: the end line, the dot, the message. */
    private fun stopped(reason: StopReason) {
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
            }?.let { show(it) }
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

    /** The recording file, with the one writer thread that Share and Delete must also go through. */
    fun file(context: Context): RecordingFile =
        recordingFile ?: RecordingFile(RecordingFile.of(context)) { stop(it) }.also { recordingFile = it }

    /** The lines go to [lines] instead of the file, and the time comes from [now]. Recording stays off. */
    fun startForTest(lines: MutableList<String>, now: () -> Long = { 0 }, markOnScreen: () -> Boolean = { true }) {
        linesForTest = lines
        this.now = now
        this.markOnScreen = markOnScreen
        state.stop()
    }

    /** As in a new process: off, nothing attached. */
    fun resetForTest() {
        state.stop()
        mainHandler.removeCallbacks(timeUp)
        context = null
        markOnScreen = { false }
        refreshMark = {}
        show = {}
        now = { SystemClock.elapsedRealtime() }
        linesForTest = null
        recordingFile = null
        markWasOnScreen = false
    }

    // ------- writing -------

    /** Milliseconds since the session's first line. */
    private fun sinceStart(): Long = now() - state.startedAt

    private fun write(line: String, last: Boolean = false) {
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

    private fun sessionLine(context: Context, app: String): String {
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
            autoSpaceShare = (SuffixChain.AUTO_SPACE_END_SHARE * 100).toInt(),
            autospaceAfterPunctuation = settings.mAutospaceAfterPunctuation,
            personalised = settings.mUsePersonalizedDicts,
            oneHanded = settings.mOneHandedModeEnabled,
            landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
        )
    }
}
