package suffixchain.builder

import suffixchain.engine.PackEntry
import suffixchain.engine.StemRule

/**
 * What a language tells the builder about stems that are not in the pack: the rule that sorts
 * stems into classes, and which word types of the segmenter are noun-like and which are verbs.
 */
class StemClasses(val rule: StemRule, val nounPos: Set<String>, val verbPos: Set<String>)

/**
 * Derives the suffix chains of each stem class from the pack's own entries, so that a stem the
 * pack has never seen can still be continued.
 *
 * A form of a noun-like lemma that starts with the lemma's letters gives one chain for the
 * lemma's class: the rest of the form. Forms in which the stem itself changes ("kitap" in
 * "kitabı") give nothing, which is right: a stem from outside the pack is written unchanged.
 * Verb chains come from the verbs that end in the class's verb link ("başla" = "baş" + "la"),
 * cut before the link.
 *
 * A handful of very frequent words must not decide how a new stem behaves ("söyle" alone is a
 * large part of all verbs in "-le"), so each lemma counts with at most a fixed number of its
 * occurrences, spread over its forms in proportion.
 *
 * The result is ordinary pack entries whose lemma is the class's one-character mark.
 *
 * A name of the pack takes the chains of the nouns of its class, under marks of its own and with
 * the name's mark written into the chain where the language puts it ([buildForNames]).
 */
object ClassChains {
    private const val SHORTEST_STEM = 2

    /**
     * @param minLemmas a chain is kept only if at least this many different lemmas showed it
     * @param lemmaCap the most occurrences one lemma may count with
     */
    fun build(entries: List<PackEntry>, classes: StemClasses, minLemmas: Int, lemmaCap: Long = 5000): List<PackEntry> {
        val rule = classes.rule
        val (nouns, verbs) = collect(entries, classes, lemmaCap, withVerbs = true)
        val built = ArrayList<PackEntry>()
        for ((key, chain) in nouns) {
            if (chain.lemmas.size < minLemmas) continue
            val mark = rule.nounMark(key.harmony, key.ending).toString()
            built.add(PackEntry(mark, key.suffixIds, mark + chain.spelling(), chain.count()))
        }
        for ((key, chain) in verbs) {
            if (chain.lemmas.size < minLemmas) continue
            val mark = rule.verbMark(key.harmony).toString()
            built.add(PackEntry(mark, key.suffixIds, mark + chain.spelling(), chain.count()))
        }
        return built.sortedBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }
    }

    /**
     * The chains a name carries: the noun chains of [build], with the same weights and the same
     * least number of lemmas, and no verb chains. [kindOf] says for the suffix ids of a chain how
     * it follows a name: behind [mark] ("'ya"), without it ("lar"), or behind it and under the
     * marks of the chains that are read only where the mark was typed ("'m"). The name alone is
     * the entry of the class's name mark, with nothing behind it.
     */
    fun buildForNames(
        entries: List<PackEntry>, classes: StemClasses, mark: Char, kindOf: (List<String>) -> ChainKind, minLemmas: Int, lemmaCap: Long = 5000,
    ): List<PackEntry> {
        val rule = classes.rule
        val (nouns, _) = collect(entries, classes, lemmaCap, withVerbs = false)
        val built = ArrayList<PackEntry>()
        for ((key, chain) in nouns) {
            if (chain.lemmas.size < minLemmas) continue
            val name = rule.nameMark(key.harmony, key.ending).toString()
            val entry = if (key.suffixIds.isEmpty()) {
                PackEntry(name, key.suffixIds, name, chain.count())
            } else {
                when (kindOf(key.suffixIds)) {
                    ChainKind.WITH_MARK -> PackEntry(name, key.suffixIds, name + mark + chain.spelling(), chain.count())
                    ChainKind.WITHOUT_MARK -> PackEntry(name, key.suffixIds, name + chain.spelling(), chain.count())
                    ChainKind.TYPED_MARK_ONLY -> {
                        val typed = rule.typedNameMark(key.harmony, key.ending).toString()
                        PackEntry(typed, key.suffixIds, typed + mark + chain.spelling(), chain.count())
                    }
                }
            }
            built.add(entry)
        }
        return built.sortedBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }
    }

    private data class NounKey(val harmony: Int, val ending: Int, val suffixIds: List<String>)

    private data class VerbKey(val harmony: Int, val suffixIds: List<String>)

    /** The chains of every noun class, and with [withVerbs] of every verb class, before any is dropped. */
    private fun collect(
        entries: List<PackEntry>, classes: StemClasses, lemmaCap: Long, withVerbs: Boolean,
    ): Pair<Map<NounKey, Chain>, Map<VerbKey, Chain>> {
        val rule = classes.rule
        val lemmaTotals = HashMap<String, Long>()
        for (entry in entries) lemmaTotals.merge(entry.lemma, entry.count, Long::plus)
        val nouns = HashMap<NounKey, Chain>()
        val verbs = HashMap<VerbKey, Chain>()
        for (entry in entries) {
            // "lemma#pos~spelling" is a rarer spelling kept as a word of its own, not a form.
            if ('~' in entry.lemma) continue
            val lemma = entry.lemma.substringBefore('#')
            val pos = entry.lemma.substringAfter('#', "")
            val total = lemmaTotals.getValue(entry.lemma)
            val weight = if (total > lemmaCap) lemmaCap.toDouble() / total else 1.0
            val count = entry.count * weight
            if (pos in classes.nounPos) {
                val harmony = rule.harmonyOf(lemma)
                if (lemma.length < SHORTEST_STEM || harmony < 0 || !entry.surface.startsWith(lemma)) continue
                nouns.getOrPut(NounKey(harmony, rule.endingOf(lemma), entry.suffixIds)) { Chain() }
                    .add(lemma, entry.surface.substring(lemma.length), count)
            } else if (withVerbs && pos in classes.verbPos) {
                val base = verbBase(lemma, rule) ?: continue
                val harmony = rule.harmonyOf(base)
                if (!entry.surface.startsWith(base + rule.verbLinkOf(harmony)[0])) continue
                verbs.getOrPut(VerbKey(harmony, entry.suffixIds)) { Chain() }
                    .add(lemma, entry.surface.substring(base.length), count)
            }
        }
        return nouns to verbs
    }

    /** The part of a verb lemma before its class's verb link, or null if it is not built that way. */
    private fun verbBase(lemma: String, rule: StemRule): String? {
        for (harmony in 0 until rule.harmonyCount) {
            val link = rule.verbLinkOf(harmony)
            if (link.isEmpty() || !lemma.endsWith(link)) continue
            val base = lemma.substring(0, lemma.length - link.length)
            if (base.length >= SHORTEST_STEM && rule.harmonyOf(base) == harmony) return base
        }
        return null
    }

    private class Chain {
        val lemmas = HashSet<String>()
        private val bySpelling = HashMap<String, Double>(2)
        var total = 0.0

        /** The chain's count as its entry has it. */
        fun count(): Long = maxOf(1L, Math.round(total))

        fun add(lemma: String, spelling: String, count: Double) {
            lemmas.add(lemma)
            bySpelling.merge(spelling, count, Double::plus)
            total += count
        }

        /** The most frequent spelling of this chain in its class. */
        fun spelling(): String =
            bySpelling.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })[0].key
    }
}
