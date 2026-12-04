package suffixchain.cli

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

/** What one session of a recording adds up to. [ended]: why it ended, or null if the file has no end line for it. */
class SessionSummary(
    val at: String, val app: String, val minutes: Double, val keys: Int, val words: Int,
    val fixesWritten: Int, val fixesTakenBack: Int, val slotsTapped: Int, val autoSpacesDeleted: Int,
    val slowestBarMs: Long, val ended: String?,
)

/** A line of a recording that is not what the keyboard writes. [lineNumber] counts from 1. */
class RecordingFormatException(val lineNumber: Int, message: String) : Exception("line $lineNumber: $message")

/**
 * Reads a recording of the keyboard's recording mode (design 7.12) and sums up each session.
 * This is the proof that a recording can be read on the PC; the analysis itself is the work
 * of package 8.
 *
 * The format is one JSON object per line, written by `RecordingLines` in the keyboard app.
 * Both sides are tested against the same made-up recording (`cli/src/test/resources`). A real
 * recording is the owner's private text: it is read where the owner keeps it, never copied
 * into the repository.
 */
object RecordingReader {
    /** The fields every line of a kind must have, besides `e` and `t`. */
    private val FIELDS = mapOf(
        "session" to listOf("at", "version", "versionCode", "app", "languages", "settings"),
        "keyboard" to listOf("id", "width", "height"), // then keys, or the number n of a keyboard written in full before
        "field" to listOf("kind", "inputType", "before", "after"),
        "key" to listOf("c", "out", "repeat", "popup"), // x and y only with a touch point
        "backspace" to listOf("deleted", "what", "repeat"),
        "engine" to listOf(
            "typed", "fix", "forStart", "fixes", "source", "inPackDicts", "inOtherLanguage", "packSentence", "barSentence",
            "mayWrite", "stockCorrection", "continued",
        ),
        "bar" to listOf("words", "willWrite", "stock", "ms"), // of (how many words there were) since 0.7.1
        "pick" to listOf("slot", "w", "kind", "open", "autoSpace"),
        "word" to listOf("typed", "written", "by", "sep"),
        "undo" to listOf("what", "back"),
        "cursor" to listOf("from", "to", "selEnd", "before", "after"),
        "other" to listOf("kind"), // len only if known, w only for a slide and for text
        "view" to listOf("which", "open"),
        "table" to listOf("what", "w"),
        "end" to listOf("why"),
    )

    private class Counting(val at: String, val app: String) {
        var lastT = 0L
        var keys = 0
        var words = 0
        var fixesWritten = 0
        var fixesTakenBack = 0
        var slotsTapped = 0
        var autoSpacesDeleted = 0
        var slowestBarMs = 0L
        var ended: String? = null
        /** The numbers of the keyboards this session has written in full. */
        val keyboards = HashSet<Long>()

        fun summary() = SessionSummary(
            at, app, lastT / 60_000.0, keys, words, fixesWritten, fixesTakenBack, slotsTapped, autoSpacesDeleted, slowestBarMs, ended,
        )
    }

    /** One summary per session. A session runs from a `session` line to the line before the next one. */
    fun read(lines: Sequence<String>): List<SessionSummary> {
        val sessions = ArrayList<SessionSummary>()
        var current: Counting? = null
        var number = 0
        for (text in lines) {
            number++
            val line = parse(text, number)
            val kind = line.text("e", number)
            val t = line.number("t", number)
            val fields = FIELDS[kind] ?: throw RecordingFormatException(number, "unknown kind of line \"$kind\"")
            for (field in fields) if (field !in line) throw RecordingFormatException(number, "a $kind line without \"$field\"")
            if (kind == "session") {
                current?.let { sessions.add(it.summary()) }
                current = Counting(line.text("at", number), line.text("app", number))
            }
            val session = current ?: throw RecordingFormatException(number, "a $kind line before the first session line")
            session.lastT = t
            when (kind) {
                "key" -> session.keys++
                "keyboard" -> when {
                    // since 0.7.1 a keyboard is written in full once per session, and named by its number after that
                    "keys" in line -> if ("n" in line) session.keyboards.add(line.number("n", number))
                    "n" !in line -> throw RecordingFormatException(number, "a keyboard line without \"keys\" and without \"n\"")
                    line.number("n", number) !in session.keyboards -> throw RecordingFormatException(
                        number, "a keyboard line names keyboard ${line.number("n", number)}, which this session has not written in full",
                    )
                }
                "word" -> {
                    session.words++
                    if (line.text("by", number) == "engine") session.fixesWritten++
                }
                "undo" -> when (line.text("what", number)) {
                    "fix" -> session.fixesTakenBack++
                    "autospace" -> session.autoSpacesDeleted++
                }
                "pick" -> session.slotsTapped++
                "bar" -> session.slowestBarMs = maxOf(session.slowestBarMs, line.number("ms", number))
                "end" -> session.ended = line.text("why", number)
            }
        }
        current?.let { sessions.add(it.summary()) }
        return sessions
    }

    private fun parse(text: String, number: Int): JsonObject = try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: throw RecordingFormatException(number, "not a JSON object")

    private fun JsonObject.primitive(name: String, number: Int): JsonPrimitive =
        this[name] as? JsonPrimitive ?: throw RecordingFormatException(number, "a line without \"$name\"")

    private fun JsonObject.text(name: String, number: Int): String = primitive(name, number).content

    private fun JsonObject.number(name: String, number: Int): Long =
        primitive(name, number).content.toLongOrNull() ?: throw RecordingFormatException(number, "\"$name\" is not a whole number")

    /** One block per session, one number per line with its name in words. */
    fun print(sessions: List<SessionSummary>, out: Appendable) {
        if (sessions.isEmpty()) {
            out.append("no sessions in this recording\n")
            return
        }
        sessions.forEachIndexed { index, session ->
            if (index > 0) out.append('\n')
            out.append("session ${index + 1} of ${sessions.size}: ${session.at}, in ${session.app}\n")
            out.append("  length: ${String.format(Locale.ROOT, "%.1f", session.minutes)} minutes\n")
            out.append("  keys: ${session.keys}\n")
            out.append("  words written: ${session.words}\n")
            out.append("  fixes written by the engine: ${session.fixesWritten}\n")
            out.append("  fixes taken back: ${session.fixesTakenBack}\n")
            out.append("  slots tapped: ${session.slotsTapped}\n")
            out.append("  automatic spaces deleted: ${session.autoSpacesDeleted}\n")
            out.append("  slowest bar: ${session.slowestBarMs} ms after its key\n")
            out.append("  ended: ${session.ended ?: "no end line (the keyboard was restarted, or the file was shared while recording)"}\n")
        }
    }
}
