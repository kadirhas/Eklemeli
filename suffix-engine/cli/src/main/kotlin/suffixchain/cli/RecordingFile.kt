package suffixchain.cli

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import suffixchain.engine.MarkedTwins
import suffixchain.engine.PlainLetters

/** A line of a recording that is not what the keyboard writes. [lineNumber] counts from 1. */
class RecordingFormatException(val lineNumber: Int, message: String) : Exception("line $lineNumber: $message")

/**
 * One line of a recording.
 *
 * @param kind what the line is about (`e` in the file)
 * @param t milliseconds since the first line of its session
 * @param number its place in the file, from 1
 */
class RecLine(val kind: String, val t: Long, val json: JsonObject, val number: Int) {
    fun has(name: String): Boolean = name in json

    fun text(name: String): String = primitive(name).content

    /** The text of [name], or null if the file has `null` there. */
    fun textOrNull(name: String): String? = if (json[name] is JsonNull) null else text(name)

    fun number(name: String): Long =
        primitive(name).content.toLongOrNull() ?: throw RecordingFormatException(number, "\"$name\" is not a whole number")

    fun flag(name: String): Boolean = primitive(name).content == "true"

    /** The objects of the list [name]. */
    fun list(name: String): List<JsonObject> =
        (json[name] as? JsonArray)?.map { it as? JsonObject ?: throw RecordingFormatException(number, "\"$name\" does not hold objects") }
            ?: throw RecordingFormatException(number, "a line without the list \"$name\"")

    private fun primitive(name: String): JsonPrimitive =
        json[name] as? JsonPrimitive ?: throw RecordingFormatException(number, "a line without \"$name\"")
}

/**
 * One session of a recording: from a `session` line to the line before the next one.
 *
 * @param autoCorrection the keyboard's auto-correction was switched on
 * @param version the version of the keyboard that wrote it, as its `session` line says
 */
class RecSession(val lines: List<RecLine>, val autoCorrection: Boolean, val version: String)

/**
 * A recording of the keyboard's recording mode (design 7.12) as sessions of lines.
 *
 * The format is one JSON object per line, written by `RecordingLines` in the keyboard app. A
 * recording of 0.7.0 (every keyboard in full and without a number, bar lines without the count
 * of all words) is read like one of 0.7.1. Since 0.8.0 an `engine` line also has `offer`,
 * `changes`, `continuedPack`, `continuedOther` and `asked`; an older line lacks them. Since 0.9.0
 * a `keyboard` line says which letters the keyboard has no key for (`lacks`) and whether its own
 * language is the pack's (`ownLanguage`), and an `engine` line whether its fix only restores such
 * letters (`restore`); a keyboard of an older recording lacks nothing. Since 0.11.0 an `engine`
 * line says whether its fix is a name of the pack (`name`), and its `asked` list also holds the
 * questions about a name, "is this, in small letters, a common word of another language", each
 * with `small` in place of `other`. Since 0.12.0 the `asked` list also holds the questions how
 * common a word of another language is, each with `count` (0 to 255) in place of an answer; a
 * `bar` line says which of its words the strip shows (`shown`), and the session's settings
 * whether the typed word is shown in the middle (`typedWordShown`). Since 0.14.0 an `engine` line
 * names the first suggestion the rule for letters that are no word looked at (`suggestion`: its
 * word `w`, the `support` of the touches for it, its `count` and whether the space `writes` it;
 * null where the rule was not asked), and a `word` line may say `suggestion` for who decided. Since
 * 0.15.0 a word of a `bar` line and a `pick` line may be of kind `next` (a guess from the table of
 * word pairs), and a `bar` line names the language the bar went by (`lang`). Since 0.24.0 such a
 * word may be of kind `next2` (a guess from the two words before) or `next2-first` (one that took
 * the first place because it follows them often enough); like `next` it is the table's, not a
 * guess of HeliBoard's, and the reports read it so. `next2-first-own2` is such a guess that was
 * HeliBoard's second guess before it took the first place: the reports put it back among
 * HeliBoard's guesses. Where the word was HeliBoard's first guess already, nothing moved and the
 * bar's first word is HeliBoard's (`heliboard`). A real
 * recording is the owner's private text: it is read where the owner keeps it, never copied into
 * the repository.
 */
object RecordingFile {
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
        "space" to listOf("what"), // since 0.10.0: a space next to a mark that the keyboard wrote, moved, took or kept
        "cursor" to listOf("from", "to", "selEnd", "before", "after"),
        "other" to listOf("kind"), // len only if known, w only for a slide and for text
        "view" to listOf("which", "open"),
        "table" to listOf("what", "w"),
        "end" to listOf("why"),
    )

    /** The sessions of a recording, every line checked. Throws [RecordingFormatException] at a line the keyboard does not write. */
    fun read(lines: Sequence<String>): List<RecSession> {
        val sessions = ArrayList<RecSession>()
        var current: ArrayList<RecLine>? = null
        var autoCorrection = false
        var version = ""
        // The numbers of the keyboards the session has written in full.
        val keyboards = HashSet<Long>()
        var number = 0
        for (text in lines) {
            number++
            val json = parse(text, number)
            val kind = (json["e"] as? JsonPrimitive)?.content ?: throw RecordingFormatException(number, "a line without \"e\"")
            val t = (json["t"] as? JsonPrimitive)?.content?.toLongOrNull() ?: throw RecordingFormatException(number, "a line without its time \"t\"")
            val line = RecLine(kind, t, json, number)
            val fields = FIELDS[kind] ?: throw RecordingFormatException(number, "unknown kind of line \"$kind\"")
            for (field in fields) if (!line.has(field)) throw RecordingFormatException(number, "a $kind line without \"$field\"")
            if (kind == "session") {
                current?.let { sessions.add(RecSession(it, autoCorrection, version)) }
                current = ArrayList()
                keyboards.clear()
                version = line.text("version")
                autoCorrection = ((json["settings"] as? JsonObject)?.get("autoCorrection") as? JsonPrimitive)?.content == "true"
            }
            val session = current ?: throw RecordingFormatException(number, "a $kind line before the first session line")
            if (kind == "keyboard") {
                if (line.has("lacks")) {
                    try {
                        PlainLetters.decode(line.text("lacks"))
                    } catch (e: IllegalArgumentException) {
                        throw RecordingFormatException(number, "a keyboard line whose \"lacks\" is not letters under their plain letter: ${e.message}")
                    }
                }
                when {
                    // since 0.7.1 a keyboard is written in full once per session, and named by its number after that
                    line.has("keys") -> if (line.has("n")) keyboards.add(line.number("n"))
                    !line.has("n") -> throw RecordingFormatException(number, "a keyboard line without \"keys\" and without \"n\"")
                    line.number("n") !in keyboards -> throw RecordingFormatException(
                        number, "a keyboard line names keyboard ${line.number("n")}, which this session has not written in full",
                    )
                }
            }
            if (kind == "engine" && line.has("asked")) {
                for (asked in line.list("asked")) {
                    if ("w" !in asked || listOf("other", "small", "count").count { it in asked } != 1) {
                        throw RecordingFormatException(number, "an engine line asked something that is not \"w\" with one of \"other\", \"small\" and \"count\"")
                    }
                    if ("count" in asked && (asked["count"] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull() == null) {
                        throw RecordingFormatException(number, "an engine line was told a count that is not a whole number")
                    }
                }
            }
            if (kind == "engine" && line.has("suggestion") && json["suggestion"] !is JsonNull) {
                val looked = json["suggestion"] as? JsonObject
                fun plain(name: String) = (looked?.get(name) as? JsonPrimitive)?.takeIf { !it.isString }?.content
                if ((looked?.get("w") as? JsonPrimitive)?.isString != true || plain("support")?.toDoubleOrNull() == null ||
                    plain("count")?.toIntOrNull() == null || plain("writes") !in setOf("true", "false")) {
                    throw RecordingFormatException(number, "an engine line whose \"suggestion\" is not a word \"w\" with its \"support\", its \"count\" and \"writes\"")
                }
            }
            if (kind == "engine" && line.has("twin")) {
                val twin = json["twin"] as? JsonObject
                val by = twin?.get("by")
                if ((twin?.get("w") as? JsonPrimitive)?.isString != true ||
                    (by != null && ((by as? JsonPrimitive)?.takeIf { it.isString }?.content !in MarkedTwins.Place.entries.map { it.recorded }))) {
                    throw RecordingFormatException(number, "an engine line whose \"twin\" is not a word \"w\", alone or with \"by\" as \"read\", \"before\" or \"corrector\"")
                }
            }
            session.add(line)
        }
        current?.let { sessions.add(RecSession(it, autoCorrection, version)) }
        return sessions
    }

    private fun parse(text: String, number: Int): JsonObject = try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: throw RecordingFormatException(number, "not a JSON object")
}
