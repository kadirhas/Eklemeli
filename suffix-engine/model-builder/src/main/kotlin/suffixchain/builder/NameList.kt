package suffixchain.builder

import suffixchain.engine.Name
import java.util.Locale

/** Which words of the counted list become names of the pack. */
object NameList {
    private const val SHORTEST_NAME = 2

    /**
     * A word the segmenter reads as a name that stands alone.
     *
     * @param kind [NameKind.DOUBLE] also for a name whose letters are a word or form of the pack
     * @param built a name built from another name ([NameReading.built])
     */
    class Candidate(val letters: String, val spelling: String, val count: Long, val kind: NameKind, val built: Boolean = false)

    /**
     * Every word of [counts] that is a name: two letters or more, letters only, read by the
     * [segmenter] as a name that stands alone, and spelled by it as the word itself with
     * capitals, a circumflex aside. A name the segmenter also takes as a word of the pack is a double word. Most
     * frequent first, then by letters.
     */
    fun candidates(counts: Map<String, Long>, segmenter: Segmenter): List<Candidate> {
        val locale = Locale.forLanguageTag(segmenter.language)
        val found = ArrayList<Candidate>()
        for ((word, count) in counts) {
            if (word.length < SHORTEST_NAME || !word.all(Char::isLetter)) continue
            val reading = segmenter.nameOf(word) ?: continue
            // The engine writes the name's spelling over the typed letters, one for one. A circumflex of the
            // lexicon that the text does not write is left out ("Hollânda" for "hollanda").
            val spelling = sequenceOf(reading.spelling, withoutCircumflex(reading.spelling))
                .firstOrNull { it.length == word.length && it.lowercase(locale) == word } ?: continue
            val double = reading.kind == NameKind.DOUBLE || segmenter.segment(word) != null
            found.add(Candidate(word, spelling, count, if (double) NameKind.DOUBLE else NameKind.PLAIN, reading.built))
        }
        found.sortWith(compareByDescending<Candidate> { it.count }.thenBy { it.letters })
        return found
    }

    private val CIRCUMFLEX = mapOf('â' to 'a', 'î' to 'i', 'û' to 'u', 'Â' to 'A', 'Î' to 'İ', 'Û' to 'U')

    private fun withoutCircumflex(spelling: String): String = String(CharArray(spelling.length) { CIRCUMFLEX[spelling[it]] ?: spelling[it] })

    /** True if the pack holds [candidate]: not struck, and for a plain name written [minCount] times or more. */
    fun isListed(candidate: Candidate, minCount: Long, struck: Set<String>): Boolean =
        candidate.letters !in struck && (candidate.kind == NameKind.DOUBLE || candidate.count >= minCount)

    /**
     * The names of the pack, sorted by their letters.
     *
     * @param counts every word of the list in small letters with its count summed over the
     *     lines that differ only by capitals
     * @param minCount a plain name is listed if it is written at least this often; a double word
     *     has no least count, since its count is the ordinary word's
     * @param struck letters of names left out whatever their count
     * @param withMark letters of names that only look built from another name ("Maurice" is not
     *     "Mauri" with "-ce"): the mark follows them. Any other plain name the segmenter calls
     *     built takes no mark ([Name.noMark])
     */
    fun build(counts: Map<String, Long>, segmenter: Segmenter, minCount: Long, struck: Set<String>, withMark: Set<String> = emptySet()): List<Name> =
        listed(candidates(counts, segmenter), minCount, struck, withMark)

    /** As [build], from the candidates. */
    fun listed(candidates: List<Candidate>, minCount: Long, struck: Set<String>, withMark: Set<String> = emptySet()): List<Name> =
        candidates.filter { isListed(it, minCount, struck) }
            .map { Name(it.letters, it.spelling, it.count, it.kind == NameKind.DOUBLE, noMark = takesNoMark(it, withMark)) }
            .sortedBy { it.letters }

    /** True for a plain name built from another name that is not among [withMark]. */
    fun takesNoMark(candidate: Candidate, withMark: Set<String>): Boolean =
        candidate.built && candidate.kind == NameKind.PLAIN && candidate.letters !in withMark

    /**
     * One line a candidate, in the order given: letters TAB spelling TAB count TAB plain|double
     * TAB 1 for a name the pack holds, "struck" for a struck one, else 0.
     */
    fun table(candidates: List<Candidate>, minCount: Long, struck: Set<String>): List<String> =
        candidates.map {
            val listed = if (it.letters in struck) "struck" else if (isListed(it, minCount, struck)) "1" else "0"
            "${it.letters}\t${it.spelling}\t${it.count}\t${it.kind.name.lowercase(Locale.ROOT)}\t$listed"
        }

    /** The file of struck names, or of names that keep the mark: one name's letters a line, "#" starts a comment. */
    fun readStruck(lines: Sequence<String>): Set<String> =
        lines.map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.toSet()
}
