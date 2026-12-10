package suffixchain.engine

import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/*
 * Pack file: gzip of UTF-8 text.
 *   line 1:  #suffixchain-pack 1 <language>
 *   line 2:  #stem-rule <rule>          (optional, see StemRule)
 *   line 3:  #plain-letters <pairs>     (optional, see PlainLetters)
 *   then:    #names-mark <char>         (optional, see Names)
 *            #name <letters><TAB><spelling><TAB><count><TAB><0|1>   (one a name)
 *   others:  lemma|id1|id2<TAB>surface<TAB>count
 */
private const val MAGIC = "#suffixchain-pack"
private const val VERSION = "1"
private const val RULE_LINE = "#stem-rule "
private const val PLAIN_LINE = "#plain-letters "
private const val NAMES_MARK_LINE = "#names-mark "
private const val NAME_LINE = "#name "
private const val KEY_SEPARATOR = '|'
private const val FIELD_SEPARATOR = '\t'

object PackWriter {
    fun write(
        language: String,
        entries: Sequence<PackEntry>,
        out: OutputStream,
        stemRule: StemRule? = null,
        plainLetters: Map<Char, String> = emptyMap(),
        names: Names = Names.NONE,
    ) {
        GZIPOutputStream(out).bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write("$MAGIC $VERSION $language\n")
            if (stemRule != null) writer.write("$RULE_LINE${stemRule.encode()}\n")
            if (plainLetters.isNotEmpty()) writer.write("$PLAIN_LINE${PlainLetters.encode(plainLetters)}\n")
            // The names' own text form, a line each: its first line is the mark.
            val nameLines = names.encode().split('\n')
            if (nameLines[0].isNotEmpty()) writer.write("$NAMES_MARK_LINE${nameLines[0]}\n")
            for (i in 1 until nameLines.size) writer.write("$NAME_LINE${nameLines[i]}\n")
            for (entry in entries) {
                val keyParts = listOf(entry.lemma) + entry.suffixIds
                require(keyParts.none { it.isEmpty() || KEY_SEPARATOR in it || FIELD_SEPARATOR in it || '\n' in it }) {
                    "key of '${entry.surface}' has an empty part or a reserved character: $keyParts"
                }
                require(entry.surface.isNotEmpty() && FIELD_SEPARATOR !in entry.surface && '\n' !in entry.surface) {
                    "surface '${entry.surface}' is empty or has a reserved character"
                }
                writer.write(keyParts.joinToString(KEY_SEPARATOR.toString()))
                writer.write(FIELD_SEPARATOR.code)
                writer.write(entry.surface)
                writer.write(FIELD_SEPARATOR.code)
                writer.write(entry.count.toString())
                writer.write('\n'.code)
            }
        }
    }
}

/** A pack as read from its text form. */
data class PackText(
    val language: String,
    val entries: List<PackEntry>,
    val stemRule: StemRule?,
    /** The letters a keyboard may lack, under the plain letter typed instead; see [PlainLetters]. */
    val plainLetters: Map<Char, String> = emptyMap(),
    /** The names the pack carries; see [Names]. */
    val names: Names = Names.NONE,
)

object PackReader {
    /** Returns the pack's language, entries, stem rule, plain letters and names. Fails with the line number on a bad line. */
    fun read(input: InputStream): PackText {
        val entries = ArrayList<PackEntry>()
        var language: String? = null
        var stemRule: StemRule? = null
        var plainLetters: Map<Char, String> = emptyMap()
        var namesMark: Char? = null
        val names = ArrayList<Name>()
        GZIPInputStream(input).bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEachIndexed { index, line ->
                val lineNumber = index + 1
                if (lineNumber == 1) {
                    val header = line.split(' ')
                    require(header.size == 3 && header[0] == MAGIC && header[1] == VERSION && header[2].isNotEmpty()) {
                        "line 1: expected '$MAGIC $VERSION <language>' but found '$line'"
                    }
                    language = header[2]
                } else if (line.startsWith(RULE_LINE)) {
                    stemRule = try {
                        StemRule.decode(line.substring(RULE_LINE.length))
                    } catch (e: IllegalArgumentException) {
                        throw IllegalArgumentException("line $lineNumber: ${e.message}", e)
                    }
                } else if (line.startsWith(PLAIN_LINE)) {
                    plainLetters = try {
                        PlainLetters.decode(line.substring(PLAIN_LINE.length))
                    } catch (e: IllegalArgumentException) {
                        throw IllegalArgumentException("line $lineNumber: ${e.message}", e)
                    }
                } else if (line.startsWith(NAMES_MARK_LINE)) {
                    require(line.length == NAMES_MARK_LINE.length + 1) { "line $lineNumber: the mark of the names is not one character" }
                    namesMark = line[NAMES_MARK_LINE.length]
                } else if (line.startsWith(NAME_LINE)) {
                    try {
                        names.add(Names.decodeName(line.substring(NAME_LINE.length)))
                    } catch (e: IllegalArgumentException) {
                        throw IllegalArgumentException("line $lineNumber: ${e.message}", e)
                    }
                } else if (line.isNotEmpty()) {
                    entries.add(parseEntry(line, lineNumber))
                }
            }
        }
        val allNames = if (namesMark == null && names.isEmpty()) Names.NONE else Names(namesMark, names)
        return PackText(language ?: throw IllegalArgumentException("line 1: the pack is empty"), entries, stemRule, plainLetters, allNames)
    }

    private fun parseEntry(line: String, lineNumber: Int): PackEntry {
        val fields = line.split(FIELD_SEPARATOR)
        require(fields.size == 3) { "line $lineNumber: expected 3 tab-separated fields but found ${fields.size}" }
        val keyParts = fields[0].split(KEY_SEPARATOR)
        require(keyParts.none { it.isEmpty() }) { "line $lineNumber: the key '${fields[0]}' has an empty part" }
        require(fields[1].isNotEmpty()) { "line $lineNumber: the surface is empty" }
        val count = fields[2].toLongOrNull()
        require(count != null && count >= 0) { "line $lineNumber: '${fields[2]}' is not a count" }
        return PackEntry(keyParts[0], keyParts.subList(1, keyParts.size), fields[1], count)
    }
}
