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
        return merged.entries
            .map { (key, value) -> PackEntry(key[0], key.subList(1, key.size), value.bestSurface(), value.total) }
            .sortedBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }
    }

    private class Merged {
        private val bySurface = HashMap<String, Long>(2)
        var total = 0L
            private set

        fun add(surface: String, count: Long) {
            bySurface.merge(surface, count, Long::plus)
            total += count
        }

        fun bestSurface(): String =
            bySurface.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }).first().key
    }
}
