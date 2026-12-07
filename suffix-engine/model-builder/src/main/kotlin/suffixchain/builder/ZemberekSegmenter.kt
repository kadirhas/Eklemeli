package suffixchain.builder

import suffixchain.engine.StemRule
import zemberek.core.turkish.SecondaryPos
import zemberek.morphology.TurkishMorphology
import zemberek.morphology.analysis.SingleAnalysis
import java.util.Locale

/** Turkish segmentation by Zemberek-NLP. This is the only file that knows about Zemberek. */
class ZemberekSegmenter : Segmenter {
    override val language = "tr"

    /** The six letters a keyboard without Turkish keys lacks: typed as the plain letter beside them. */
    override val plainLetters = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    /**
     * Turkish suffixes follow the stem's last vowel (four groups) and its last sound: a vowel, a
     * voiceless consonant, or anything else. A word from another language may be pronounced
     * with the front or back counterpart of its written vowel ("branch" takes "-e"), so that
     * group is the alternate. A noun becomes a verb with "-la" or "-le"; "I did it" is the
     * form shown first for such a verb ("pushladım").
     */
    override val stemClasses = StemClasses(
        rule = StemRule(
            harmony = groups("aıâ" to 0, "eiî" to 1, "ouû" to 2, "öü" to 3),
            alternate = listOf(1, 0, 3, 2),
            ending = groups("aıeioöuüâîû" to 0, "pçtkfhsşxq" to 1),
            otherEnding = 2,
            verbLink = listOf("la", "le", "la", "le"),
            verbExample = listOf("ladım", "ledim", "ladım", "ledim"),
        ),
        nounPos = setOf("Noun", "Adj"),
        verbPos = setOf("Verb"),
    )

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
        fun groups(vararg letters: Pair<String, Int>): Map<Char, Int> =
            letters.flatMap { (text, group) -> text.map { it to group } }.toMap()


        val SKIPPED = setOf(SecondaryPos.ProperNoun, SecondaryPos.Abbreviation)
    }
}
