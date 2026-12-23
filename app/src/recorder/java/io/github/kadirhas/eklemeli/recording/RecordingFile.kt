// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The recording file (design 7.12): one line per event, UTF-8. The typing thread only puts
 * lines into a queue; one background thread writes them, so typing never waits for the disk.
 *
 * [onStop] is called once, from the writer thread, when a line would take the file past
 * [limit] (SIZE) or when writing fails (FILE). After that, lines are dropped until [begin].
 */
class RecordingFile(
    val file: File,
    private val limit: Long = LIMIT_BYTES,
    private val onStop: (StopReason) -> Unit,
) {
    private class Line(val text: String, val last: Boolean)

    private val queue = ConcurrentLinkedQueue<Line>()
    private val queued = AtomicInteger()
    @Volatile private var stopped = false

    // one thread, so lines keep their order; it ends by itself while nothing is recorded
    private val writer = ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, LinkedBlockingQueue()) { task ->
        Thread(task, "eklemeli-recording").apply { isDaemon = true }
    }.apply { allowCoreThreadTimeOut(true) }

    /** A new session begins: lines are accepted again after a stop. */
    fun begin() {
        stopped = false
    }

    /** Queues a line and returns at once. Lines queued after onStop was called are dropped. */
    fun append(line: String) {
        if (stopped) return
        queue.add(Line(line, last = false))
        if (queued.incrementAndGet() >= FLUSH_AT) flush()
    }

    /** The line that ends a session: it is written even when the limit was reached. */
    fun appendLast(line: String) {
        queue.add(Line(line, last = true))
        flush()
    }

    /** Asks the writer thread to put the queue on disk; does not wait. */
    fun flush() {
        queued.set(0)
        writer.execute(::write)
    }

    /** Waits until everything queued is on disk (tests, Share, Delete). */
    fun awaitWritten() {
        queued.set(0)
        writer.submit(::write).get()
    }

    val size: Long get() = file.length()

    fun delete() {
        writer.submit {
            queue.clear()
            file.delete()
        }.get()
    }

    /**
     * A copy named <Recording.SHARED_NAME><yyyy-MM-dd>.txt in [folder], ending with a whole line.
     * Null if the copy could not be made (no room, no folder); the recording is not touched then.
     */
    fun copyTo(folder: File, date: LocalDate): File? {
        val copy = File(folder, "${Recording.SHARED_NAME}$date.txt")
        // on the writer thread, so that no line is half written while the copy is made
        val made = writer.submit<Boolean> {
            write()
            try {
                folder.mkdirs()
                folder.listFiles { old -> old.name.startsWith(Recording.SHARED_NAME) }?.forEach { it.delete() }
                if (file.exists()) file.copyTo(copy, overwrite = true) else copy.writeText("")
                true
            } catch (e: IOException) {
                copy.delete() // no half copy is left behind
                false
            }
        }.get()
        return copy.takeIf { made }
    }

    /** Runs on the writer thread only. */
    private fun write() {
        if (queue.isEmpty()) return
        try {
            file.parentFile?.mkdirs()
            var length = file.length()
            FileOutputStream(file, true).use { out ->
                while (true) {
                    val line = queue.poll() ?: break
                    if (stopped && !line.last) continue
                    val bytes = (line.text + "\n").toByteArray(Charsets.UTF_8)
                    if (length + bytes.size > limit && !line.last) {
                        stop(StopReason.SIZE)
                        continue
                    }
                    out.write(bytes)
                    length += bytes.size
                }
            }
        } catch (_: Exception) { // no room, no folder, no permission: the keyboard keeps typing
            queue.clear()
            stop(StopReason.FILE)
        }
    }

    private fun stop(reason: StopReason) {
        if (stopped) return
        stopped = true
        onStop(reason)
    }

    companion object {
        const val LIMIT_BYTES = 10L * 1024 * 1024
        /** From this size a start says that the file is almost full (design 7.23). */
        const val ALMOST_FULL_BYTES = 8L * 1024 * 1024
        /** Nothing starts with less room than this: a recording that could hold a few words at most would leave little but its two lines. */
        const val FULL_BYTES = LIMIT_BYTES - 64 * 1024
        private const val FLUSH_AT = 256

        fun of(context: Context) = File(context.noBackupFilesDir, "recording/recording.txt")
    }
}
