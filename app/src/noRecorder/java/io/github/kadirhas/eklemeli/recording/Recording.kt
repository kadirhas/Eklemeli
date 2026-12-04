// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

/**
 * The stand-in for the recording mode (design 7.12) in the normal APK: the same object as in
 * `app/src/recorder/`, with every function empty. Nothing here records, and nothing of the
 * mode can appear, because the shared code asks [AVAILABLE] first.
 */
object Recording {
    /** The recorder is not part of this build. */
    const val AVAILABLE = false
}
