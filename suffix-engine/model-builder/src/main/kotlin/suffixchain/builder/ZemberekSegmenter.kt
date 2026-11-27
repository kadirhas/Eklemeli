package suffixchain.builder

import zemberek.core.turkish.SecondaryPos
import zemberek.morphology.TurkishMorphology
import zemberek.morphology.analysis.SingleAnalysis
import java.util.Locale

/** Turkish segmentation by Zemberek-NLP. This is the only file that knows about Zemberek. */
class ZemberekSegmenter : Segmenter {
    override val language = "tr"

    private val morphology: TurkishMorphology = TurkishMorphology.createWithDefaults()
    private val turkish = Locale.forLanguageTag("tr")

    override fun segment(word: String): Segmentation? {
        val usable = morphology.analyze(word).analysisResults.filter(::isUsable)
        // Zemberek cannot tell which reading is meant without the sentence. Take the reading
        // with the longest stem, then the fewest suffixes, then the first.
        val best = usable.maxWithOrNull(
            compareBy<SingleAnalysis> { it.stem.length }.thenByDescending { pieces(it).size },
        ) ?: return null
        val item = best.dictionaryItem
        return Segmentation(item.root.lowercase(turkish), item.primaryPos.shortForm, pieces(best))
    }

    private fun isUsable(analysis: SingleAnalysis): Boolean {
        if (analysis.isUnknown || analysis.isRuntime) return false
        return analysis.dictionaryItem.secondaryPos !in SKIPPED
    }

    /** The first morpheme is the stem itself; the rest are suffixes. */
    private fun pieces(analysis: SingleAnalysis): List<Piece> =
        analysis.morphemeDataList.drop(1)
            .filter { it.surface.isNotEmpty() }
            .map { Piece(it.morpheme.id, it.surface) }

    private companion object {
        val SKIPPED = setOf(SecondaryPos.ProperNoun, SecondaryPos.Abbreviation)
    }
}
