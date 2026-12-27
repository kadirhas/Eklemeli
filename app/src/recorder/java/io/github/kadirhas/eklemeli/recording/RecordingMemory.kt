// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File
import java.time.LocalDate

/** A message that is shown at most once a day. */
enum class DailyMessage { ALMOST_FULL, FULL }

/**
 * What the recorder keeps besides the recording (design 7.23): the apps a recording was started
 * in by hand, the automatic apps in which the owner stopped it, and the days two messages were
 * last shown. One small JSON file beside the recording, under `no_backup/`, so in no backup.
 * Read once, written when it changes: at a start or a stop by hand and at a message, never on
 * the path of a key. A file that is missing or cannot be read gives an empty memory, and a
 * write that fails leaves the memory as it is for this run. Main thread only.
 */
class RecordingMemory(private val file: File) {
    private val listed = sortedSetOf<String>()
    private val stopped = sortedSetOf<String>()
    private var almostFull: LocalDate? = null
    private var full: LocalDate? = null

    /**
     * The list of automatic apps the file held, which then takes the place of [BUILT_IN] and is
     * written back unchanged. No setting shows it: it exists so that the emulator, which has no
     * Google app, can check the start by itself.
     */
    private var automatic: Set<String>? = null

    init {
        read()
    }

    /** The apps a recording was started in by hand, without the automatic ones. */
    val apps: Set<String> get() = listed.filterNotTo(sortedSetOf()) { isAutomatic(it) }

    fun isAutomatic(app: String): Boolean = app in (automatic ?: BUILT_IN)

    /** On the list, or automatic. */
    fun isListed(app: String): Boolean = app in listed || isAutomatic(app)

    /** Automatic, and the owner has not stopped it there. */
    fun startsItself(app: String): Boolean = isAutomatic(app) && app !in stopped

    /** A start by the Record key or the ring: joins the list (an automatic app does not), and takes back the owner's stop. */
    fun startedByHand(app: String) {
        if (if (isAutomatic(app)) stopped.remove(app) else listed.add(app)) write()
    }

    /** A stop by the dot or the Record key; kept only for an automatic app. */
    fun stoppedByHand(app: String) {
        if (isAutomatic(app) && stopped.add(app)) write()
    }

    /** Empties the list. The owner's stops stay. */
    fun forgetApps() {
        if (listed.isEmpty()) return
        listed.clear()
        write()
    }

    /** true at most once a day per message, and notes the day. */
    fun mayShow(message: DailyMessage, day: LocalDate): Boolean {
        val last = when (message) {
            DailyMessage.ALMOST_FULL -> almostFull
            DailyMessage.FULL -> full
        }
        if (last == day) return false
        when (message) {
            DailyMessage.ALMOST_FULL -> almostFull = day
            DailyMessage.FULL -> full = day
        }
        write()
        return true
    }

    /** All of the file or nothing of it: a field of the wrong kind makes the whole file one that cannot be used. */
    private fun read() {
        try {
            if (!file.exists()) return
            val stored = Json.parseToJsonElement(file.readText()).jsonObject
            val apps = stored.names("apps").orEmpty()
            val stops = stored.names("stopped").orEmpty()
            val almost = stored.day("almostFull")
            val whole = stored.day("full")
            val own = stored.names("automatic")
            listed.addAll(apps)
            stopped.addAll(stops)
            almostFull = almost
            full = whole
            automatic = own?.toSet()
        } catch (_: Exception) { // cut short, garbled, not readable: an empty memory
        }
    }

    private fun JsonObject.names(field: String): List<String>? = this[field]?.jsonArray?.map { it.string() }
    private fun JsonObject.day(field: String): LocalDate? = this[field]?.let { LocalDate.parse(it.string()) }
    private fun JsonElement.string(): String = jsonPrimitive.also { require(it.isString) }.content

    /** To a file beside it, which then takes its place: a write that is cut short leaves the old file. */
    private fun write() {
        val text = buildJsonObject {
            putJsonArray("apps") { listed.forEach { add(it) } }
            putJsonArray("stopped") { stopped.forEach { add(it) } }
            almostFull?.let { put("almostFull", it.toString()) }
            full?.let { put("full", it.toString()) }
            automatic?.let { own -> putJsonArray("automatic") { own.forEach { add(it) } } }
        }.toString()
        try {
            val folder = file.parentFile
            folder?.mkdirs()
            val next = File(folder, file.name + ".new")
            next.writeText(text)
            if (!next.renameTo(file)) next.delete()
        } catch (_: Exception) { // no room, no folder: the keyboard keeps typing
        }
    }

    companion object {
        /** The Google app, where Gemini lives, and since 0.21.3 the language course the owner types Swedish in. */
        val BUILT_IN = setOf("com.google.android.googlequicksearchbox", "com.duolingo")

        fun of(context: Context) = File(context.noBackupFilesDir, "recording/state.json")
    }
}
