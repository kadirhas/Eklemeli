package suffixchain.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.util.Locale

/**
 * The arguments of the `replay` command.
 *
 * @param half null for every session; 0 or 1 for the sessions with an even or an odd number
 * @param sheet also print one line per known miss
 * @param dicts the folder with the keyboard's dictionaries (`main_<language>.dict`), for the
 *     word lists of the other languages; null to ask no list
 * @param names also answer every word under the rule of its keyboard with the names of the pack read
 */
class ReplayArgs(val pack: File, val files: List<File>, val half: Int?, val sheet: Boolean, val dicts: File?, val names: Boolean = false) {
    companion object {
        const val USAGE = "replay <pack> [--half 0|1] [--cases] [--dicts <folder>] [--names] <file> [<file> ...]"

        /** Reads what follows the word `replay`; options may stand anywhere after the pack. */
        fun parse(args: List<String>): ReplayArgs {
            val plain = ArrayList<String>()
            var half: Int? = null
            var sheet = false
            var dicts: File? = null
            var names = false
            var at = 0
            fun value(option: String): String = args.getOrNull(++at) ?: throw IllegalArgumentException("$option needs a value\nusage: $USAGE")
            while (at < args.size) {
                when (val arg = args[at]) {
                    "--half" -> half = value(arg).toIntOrNull()?.takeIf { it == 0 || it == 1 }
                        ?: throw IllegalArgumentException("--half takes 0 or 1\nusage: $USAGE")
                    "--cases" -> sheet = true
                    "--dicts" -> dicts = File(value(arg))
                    "--names" -> names = true
                    else -> if (arg.startsWith("--")) throw IllegalArgumentException("unknown option $arg\nusage: $USAGE") else plain.add(arg)
                }
                at++
            }
            if (plain.size < 2) throw IllegalArgumentException("usage: $USAGE")
            return ReplayArgs(File(plain[0]), plain.drop(1).map(::File), half, sheet, dicts, names)
        }

        /** The tags of the languages the sessions were typed with, without those of [packLanguage]; each once, in the file's order. */
        fun otherLanguages(sessions: List<RecSession>, packLanguage: String): List<String> {
            val pack = Locale.forLanguageTag(packLanguage).language
            return sessions.flatMap { session ->
                session.lines.filter { it.kind == "session" }.flatMap { line ->
                    (line.json["languages"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content } ?: emptyList()
                }
            }.distinct().filter { Locale.forLanguageTag(it).language != pack }
        }

        /** The keyboard's dictionary for the language [tag] in [folder]: that of the tag, else that of its language alone; null if neither is there. */
        fun dictionary(folder: File, tag: String): File? =
            listOf(tag, Locale.forLanguageTag(tag).language).distinct().map { File(folder, "main_$it.dict") }.firstOrNull { it.isFile }
    }
}
