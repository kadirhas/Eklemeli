// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

/** Why a recording ended; [word] is what the file's `end` line says. */
enum class StopReason(val word: String) {
    KEY("key"), OTHER_APP("app"), TIME("time"), SIZE("size"), FILE("file"), MODE_OFF("off"), IDLE("idle")
}

/** How a recording began (design 7.23): the Record key, a tap on the ring, or by itself. [word] is what the `session` line says. */
enum class Start(val word: String) {
    KEY("key"), RING("ring"), AUTO("auto")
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
 * Since design 7.23 there is a second kind, fixed at the start: an idle recording, begun in an
 * app where recording starts by itself, ends [LIMIT_MS] after the last line that was written
 * instead, so it does not stop while the owner types.
 *
 * Changed on the main thread only; [isOn] is also read from other threads, and [wrote] may
 * come from any thread.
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
    @Volatile private var idle = false
    @Volatile private var lastLineAt = 0L

    /** false, and stays off, unless [field] is TEXT. [idle]: the 15 minutes count from the last line, not from here. */
    fun start(app: String, field: FieldKind, idle: Boolean = false): Boolean {
        if (field != FieldKind.TEXT) return false
        this.app = app
        kind = field
        this.idle = idle
        startedAt = now()
        lastLineAt = startedAt
        isOn = true
        return true
    }

    /** A line was written. Only an idle recording goes by it, so only that one asks the clock. */
    fun wrote() {
        if (idle) lastLineAt = now()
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

    /** true once LIMIT_MS have passed since the start, for an idle recording since its last line; the caller stops. */
    fun expired(): Boolean = isOn && now() - countedFrom() >= LIMIT_MS

    /** The reason to stop with when [expired]. */
    val expiry: StopReason get() = if (idle) StopReason.IDLE else StopReason.TIME

    /** Milliseconds until [expired], never below 0. */
    fun remaining(): Long = (LIMIT_MS - (now() - countedFrom())).coerceAtLeast(0)

    private fun countedFrom() = if (idle) lastLineAt else startedAt

    /** on, and the field last opened is TEXT. */
    val fieldAllows: Boolean get() = isOn && kind == FieldKind.TEXT

    companion object {
        const val LIMIT_MS = 15 * 60 * 1000L
    }
}
