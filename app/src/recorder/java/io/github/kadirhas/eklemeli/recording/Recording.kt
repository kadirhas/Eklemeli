// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

/**
 * The recording mode (design 7.12): the one object the keyboard calls. This file is compiled
 * only into the build types that carry the recorder (`recording`, and those used for tests and
 * the emulator). The normal APK gets the empty stand-in of the same name from
 * `app/src/noRecorder/`. Every function that shared code calls exists in both files.
 */
object Recording {
    /** The recorder is part of this build. */
    const val AVAILABLE = true

    /** The start of the shared file's name. The release workflow looks for this text to make
     *  sure the normal APK does not carry the recorder (`.github/check-apks.sh`). */
    const val SHARED_NAME = "eklemeli-recording-"
}
