package suffixchain.builder

import suffixchain.engine.PackEntry
import java.util.Locale

object PackBuilder {
    /**
     * Turns counted words into pack entries. Words below [minCount], words with anything but
     * letters, and words the [segmenter] does not know are left out. The result is sorted by
     * key, so the same input always gives the same pack.
     */
    fun build(words: Sequence<Pair<String, Long>>, segmenter: Segmenter, minCount: Long): List<PackEntry> {
        val locale = Locale.forLanguageTag(segmenter.language)
        val merged = HashMap<List<String>, Merged>()
        for ((rawWord, count) in words) {
            if (count < minCount) continue
            val word = rawWord.lowercase(locale)
            if (word.isEmpty() || !word.all(Char::isLetter)) continue
            val segmentation = segmenter.segment(word) ?: continue
            val key = listOf("${segmentation.lemma}#${segmentation.pos}") + segmentation.pieces.map { it.id }
            merged.getOrPut(key) { Merged() }.add(word, count)
        }
        val entries = ArrayList<PackEntry>()
        for ((key, spellings) in merged) {
            val ranked = spellings.ranked()
            entries.add(PackEntry(key[0], key.subList(1, key.size), ranked[0].key, ranked[0].value))
            // A rarer spelling of the same form ("burda" beside "burada") stays typeable as a
            // word of its own; it has no place in the chain of the main spelling.
            for ((surface, count) in ranked.drop(1)) {
                entries.add(PackEntry("${key[0]}~$surface", emptyList(), surface, count))
            }
        }
        return entries.sortedBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }
    }

    private class Merged {
        private val bySurface = HashMap<String, Long>(2)

        fun add(surface: String, count: Long) {
            bySurface.merge(surface, count, Long::plus)
        }

        /** Spellings from most to least frequent. */
        fun ranked(): List<Map.Entry<String, Long>> =
            bySurface.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
    }
}
