// SPDX-License-Identifier: GPL-3.0-only
package suffixchain.engine

/**
 * Words compared without their capitals, for a bar that holds words of more than one language.
 *
 * `ı` and `i` are two letters: `sınır` and `sinir` are different words, and a word that starts
 * with one does not start with the other. A comparison that only "ignores case" makes capitals
 * of both first, by no language's rules, and both become `I`. Here two letters are the same if
 * they are equal or have the same small letter, by Turkish rules (`I` is `ı`, `İ` is `i`) or by
 * no language's rules (`I` is `i`). So a capital `I` still stands for either small letter,
 * since the language of the word is not known here.
 */
object Capitals {
    fun same(a: Char, b: Char): Boolean = a == b || a.lowercaseChar() == b.lowercaseChar() || turkishSmall(a) == turkishSmall(b)

    /** [a] and [b] are the same word but for capitals. */
    fun same(a: String, b: String): Boolean = a.length == b.length && a.indices.all { same(a[it], b[it]) }

    /** [word] begins with [start], capitals aside. */
    fun begins(word: String, start: String): Boolean = word.length >= start.length && start.indices.all { same(word[it], start[it]) }

    private fun turkishSmall(c: Char): Char = when (c) {
        'I' -> 'ı'
        'İ' -> 'i'
        else -> c.lowercaseChar()
    }
}
