// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

/** Why a recording ended; [word] is what the file's `end` line says. */
enum class StopReason(val word: String) {
    KEY("key"), OTHER_APP("app"), TIME("time"), SIZE("size"), FILE("file"), MODE_OFF("off")
}

/** What kind of field is being typed in; only [TEXT] is recorded. [word] is what the file says. */
enum class FieldKind(val word: String) {
    TEXT("text"), PASSWORD("password"), NO_LEARNING("noLearning"), EMAIL_ADDRESS("email"), NOT_TEXT("notText")
}

/**
 * The rules for when the recording mode records (design 7.12), without anything of Android:
 * recording is switched on in one app and ends when a field of another app opens or
 * [LIMIT_MS] after the switch-on; in a field that is not an ordinary text field it pauses
 * while the time keeps running. Everything is kept in memory only, so a restarted keyboard
 * starts with recording off.
 *
 * Changed on the main thread only; [isOn] is also read from other threads.
 */
class RecordingState(private val now: () -> Long) {
    @Volatile
    var isOn = false
        private set

    /** The clock's value at the last start. */
    var startedAt = 0L
        private set

    private var app: String? = null
    private var kind = FieldKind.NOT_TEXT

    /** false, and stays off, unless [field] is TEXT. */
    fun start(app: String, field: FieldKind): Boolean {
        if (field != FieldKind.TEXT) return false
        this.app = app
        kind = field
        startedAt = now()
        isOn = true
        return true
    }

    fun stop() {
        isOn = false
        app = null
    }

    /** OTHER_APP if recording was on and [app] is not the app it was started in (it is then off); else null. */
    fun fieldOpened(app: String?, field: FieldKind): StopReason? {
        if (!isOn) return null
        if (app == null || app != this.app) {
            stop()
            return StopReason.OTHER_APP
        }
        kind = field
        return null
    }

    /** true once LIMIT_MS have passed since start; the caller stops. */
    fun expired(): Boolean = isOn && now() - startedAt >= LIMIT_MS

    /** on, and the field last opened is TEXT. */
    val fieldAllows: Boolean get() = isOn && kind == FieldKind.TEXT

    companion object {
        const val LIMIT_MS = 15 * 60 * 1000L
    }
}
