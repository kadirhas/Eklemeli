package suffixchain.builder

import suffixchain.engine.StemRule
import zemberek.core.turkish.SecondaryPos
import zemberek.morphology.TurkishMorphology
import zemberek.morphology.analysis.SingleAnalysis
import zemberek.morphology.morphotactics.TurkishMorphotactics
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

    /** Turkish sets a name apart from its case ending with an apostrophe: "Ankara'ya". */
    override val nameMark: Char = '\''

    /**
     * [word] as a proper noun of Zemberek's lexicon with no written suffix, spelled as the lexicon
     * has it. A name for which Zemberek has another reading too, one that is neither a proper noun
     * nor an abbreviation, is a double word. A name Zemberek also reads as another proper noun
     * with nothing but "-ce" or "-li" is built from that name ("Türkçe", "Afrikalı"): the
     * apostrophe does not follow it. A name that ends in the plural is not taken so: it is a
     * place or a family ("Alpler"), and the apostrophe follows it.
     */
    override fun nameOf(word: String): NameReading? {
        val analyses = morphology.analyze(word).analysisResults.filter { !it.isUnknown && !it.isRuntime }
        val name = analyses.firstOrNull { it.dictionaryItem.secondaryPos == SecondaryPos.ProperNoun && pieces(it).isEmpty() } ?: return null
        val double = analyses.any { it.dictionaryItem.secondaryPos !in SKIPPED }
        val built = analyses.any { analysis ->
            val pieces = pieces(analysis)
            analysis.dictionaryItem.secondaryPos == SecondaryPos.ProperNoun && pieces.isNotEmpty() && pieces.all { it.id in BUILDS_A_NAME }
        }
        return NameReading(name.dictionaryItem.lemma, if (double) NameKind.DOUBLE else NameKind.PLAIN, built)
    }

    /**
     * The first written suffix decides. The plural, "their" (which is written as the plural is),
     * "-ce" and every suffix that builds a new word follow a name without the apostrophe
     * ("Ahmetler", "Türkleri", "Türkçe", "Ankaralı"); "my" and "your"
     * take it, but joined they are too often another word, so they are read only behind a typed
     * apostrophe; everything else takes it ("Ankara'ya", "Ahmet'ti").
     */
    override fun chainKind(suffixIds: List<String>): ChainKind {
        val first = suffixIds.firstOrNull() ?: return ChainKind.WITH_MARK
        if (first in WITHOUT_MARK || first in derivational) return ChainKind.WITHOUT_MARK
        return if (first in TYPED_MARK_ONLY) ChainKind.TYPED_MARK_ONLY else ChainKind.WITH_MARK
    }

    /** The ids of the suffixes Zemberek calls derivational: they build a new word. */
    private val derivational: Set<String> = TurkishMorphotactics.getAllMorphemes().filter { it.derivational }.mapTo(HashSet()) { it.id }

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

        /**
         * The plural and "-ce". "Their" stands with them: after a name its letters are nearly
         * always the plural with an ending ("Türkleri", "Yahudilerine"), and the text collection
         * cannot tell the two apart.
         */
        val WITHOUT_MARK = setOf("A3pl", "Equ", "P3pl")

        /** What builds a name from another name: "-ce" and "-li". */
        val BUILDS_A_NAME = setOf("Equ", "With")

        /** "my", "your", "our", "your" of several. */
        val TYPED_MARK_ONLY = setOf("P1sg", "P2sg", "P1pl", "P2pl")
    }
}
