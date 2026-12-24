package suffixchain.engine

import java.text.Normalizer

/** What a correction changes that leaves every letter of the typed word in its place. */
enum class Respelling {
    /** Small letters written all in capitals: "tc" as "TC". */
    CAPITALS,

    /** A mark put on a letter or taken off it: "dor" as "dör", "kiz" as "kız". */
    MARKS,
}

/**
 * The keyboard's own correction where it changes no letter (design 7.26).
 *
 * Its corrector matches the typed letters against the word lists of every language without
 * looking at capitals or at the marks on letters. So two letters with a wrong key between them
 * come back in capitals when some list has an abbreviation of those letters, and a short word
 * comes back with a mark when another language has such a word. Nothing was corrected there:
 * the letters are the typed ones. Such a correction is the weakest the keyboard makes: it yields
 * to the engine's fix and to the keyboard's own next suggestion where their rules let them be
 * written ([SpaceRule.mayWrite], [FirstSuggestion]), and is written as before where neither is.
 */
object StockRule {
    /**
     * What [written] changes of [typed] if it changes no letter, else null.
     *
     * In capitals: every letter of [written] is a capital, there are two letters or more, and
     * [typed] has no capital behind its first letter (one there may be the automatic shift's).
     * A first capital alone ("ali" as "Ali", "i" as "I") is none of the two: names and the start
     * of a sentence have rules of their own. With marks: the letters are the same once the marks
     * are taken off, and at least one letter differs by a mark, capitals aside.
     */
    fun respelling(typed: String, written: String): Respelling? {
        if (typed == written || typed.length != written.length || typed.isEmpty()) return null
        if (typed.indices.all { sameButCapital(typed[it], written[it]) }) {
            val letters = written.count { it.isLetter() }
            val allCapitals = letters >= 2 && written.none { it.isLetter() && !it.isUpperCase() }
            val typedSmall = (1 until typed.length).none { typed[it].isUpperCase() }
            return if (allCapitals && typedSmall) Respelling.CAPITALS else null
        }
        return if (bare(typed) == bare(written)) Respelling.MARKS else null
    }

    /** The same letter, capitals aside. The capital I is the capital of "i" and of "ı", the capital İ of "i". */
    private fun sameButCapital(a: Char, b: Char): Boolean {
        if (a == b) return true
        if (a == 'ı' || b == 'ı') return a == 'I' || b == 'I'
        return a.lowercaseChar() == b.lowercaseChar()
    }

    /** [word] in small letters without the marks on them; the dotless i is an i. */
    private fun bare(word: String): String {
        val split = Normalizer.normalize(word, Normalizer.Form.NFD)
        val bare = StringBuilder(word.length)
        for (char in split) {
            if (Character.getType(char) == Character.NON_SPACING_MARK.toInt()) continue
            bare.append(if (char == 'ı') 'i' else char.lowercaseChar())
        }
        return bare.toString()
    }
}
