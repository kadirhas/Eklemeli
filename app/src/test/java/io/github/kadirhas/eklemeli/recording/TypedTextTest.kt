// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the recorder may show of the text in a box: what was typed in the recording, dots for the rest (design 7.23). */
class TypedTextTest {
    private val typed = TypedText()
    private fun type(text: String) = text.codePoints().forEach { typed.key(it) }

    @Test fun `text that was not typed is dots of the same length, blanks in place`() {
        assertEquals("•••••• •••\n••", typed.shown("yarına kal\nva", false, false))
    }

    @Test fun `typed words stay among text that was not typed`() {
        type("masa ")
        assertEquals("•••• masa •••", typed.shown("eski masa var", false, false))
    }

    @Test fun `the typed letters and the word written for them both stay`() {
        typed.wrote("calisiyor"); typed.wrote("çalışıyor")
        assertEquals("calisiyor çalışıyor ••••", typed.shown("calisiyor çalışıyor diye", false, false))
    }

    @Test fun `the word being typed stays`() {
        type("mas")
        assertEquals("••• mas", typed.shown("bir mas", true, true))
    }

    @Test fun `a word cut by an open edge stays, cut by a closed edge it is dots`() {
        typed.wrote("pencere")
        assertEquals("cere ••", typed.shown("cere ve", true, false))   // the start is open: an end of the word
        assertEquals("•• penc", typed.shown("ve penc", false, true))   // the end is open: a start of the word
        assertEquals("nce", typed.shown("nce", true, true))            // both open: a part of the word
        assertEquals("•••• ••", typed.shown("cere ve", false, false))
    }

    @Test fun `a sign that was typed stays, one that was not is a dot`() {
        type("evet, ")
        assertEquals("evet, •••••• •••", typed.shown("evet, başka; var", false, false))
    }

    @Test fun `a word with an apostrophe counts by its runs`() {
        typed.wrote("Ankara'ya")
        assertEquals("Ankara'ya", typed.shown("Ankara'ya", false, false))
    }

    @Test fun `a character of two chars is two dots`() {
        val text = "a \uD83D\uDE00 b"
        assertEquals("• •• •", typed.shown(text, true, true))
    }

    @Test fun `capitals are matched as typed`() {
        typed.wrote("Işık")
        assertEquals("Işık ••••", typed.shown("Işık ışık", false, false))
    }

    @Test fun `a backspace in the word being typed shows its letters`() {
        type("helo")
        assertEquals("o", typed.shownDeleted("say helo", "o")); typed.deleted("o", left = "say hel")
        type("lo")
        assertEquals("o", typed.shownDeleted("say hello", "o"))
    }

    @Test fun `a backspace through text that was not typed writes dots`() {
        assertEquals("•", typed.shownDeleted("eski yazı", "ı"))
        assertEquals("•••• ", typed.shownDeleted("eski yazı ", "yazı "))
    }

    @Test fun `the cursor moved, the letters typed so far are still known`() {
        type("mas"); typed.moved()
        assertEquals("mas", typed.shown("mas", false, false))
    }

    @Test fun `a new recording knows nothing`() {
        typed.wrote("masa"); type(","); typed.clear()
        assertEquals("•••••", typed.shown("masa,", false, false))
    }

    // ---- the word the keyboard holds (seen on the emulator: after a paste the keyboard takes up the
    // word the cursor rests behind, and its engine and bar lines held a word nobody typed) ----

    private fun TypedText.keys(text: String) = text.forEach { key(it.code) }

    @Test fun `a word that was not typed is hidden while no letter of it was typed or deleted`() {
        val typed = TypedText()
        assertTrue(typed.hides("uçtu"))
        typed.key('m'.code)
        assertFalse(typed.hides("uçtum")) // the owner changed it (design 7.23, prices)
    }

    @Test fun `a deleted letter touches the word, a deleted space does not`() {
        val typed = TypedText()
        typed.deleted(" ", left = "uçtu")
        assertTrue(typed.hides("uçtu"))
        typed.deleted("u", left = "uçt")
        assertFalse(typed.hides("uçt"))
    }

    @Test fun `a deletion that ends in front of a word, or behind one, does not touch it`() {
        val typed = TypedText()
        typed.deleted(" b", left = "alpha") // a held backspace takes two characters at a time
        assertTrue(typed.hides("alpha"))
        typed.deleted(" beta", left = "alpha") // a selection behind the word
        assertTrue(typed.hides("alpha"))
        typed.deleted("beta", left = "alpha ") // a whole word: nothing is left of it at the cursor
        assertTrue(typed.hides("alpha"))
        typed.deleted("ha", left = "alp")
        assertFalse(typed.hides("alp"))
        typed.deleted("", left = "alp") // nothing went
        assertTrue(typed.hides("alp"))
    }

    @Test fun `the table's words are known without their capitals, by Turkish rules and by none`() {
        val typed = TypedText()
        typed.wrote("Bugün Işık It Ankara'ya ")
        assertTrue(typed.knowsWithoutCapitals("bugün"))
        assertTrue(typed.knowsWithoutCapitals("ışık")) // Turkish: I is ı
        assertTrue(typed.knowsWithoutCapitals("it")) // no language's rules: I is i
        assertTrue(typed.knowsWithoutCapitals("ankara'ya"))
        assertFalse(typed.knowsWithoutCapitals("bugü")) // a whole word, not its beginning
        assertFalse(typed.knowsWithoutCapitals("gizli"))
        assertFalse(typed.knowsWithoutCapitals("bugün gizli"))
        assertFalse(typed.knows("bugün")) // the lines about the box still compare as typed
    }

    @Test fun `questions may be asked about a typed word, its beginning, and the word being changed`() {
        val typed = TypedText()
        typed.wrote("Bugün ")
        typed.moved()
        assertTrue(typed.mayAskAbout("Bugün"))
        assertTrue(typed.mayAskAbout("bugün")) // learned without the capital that began the sentence
        assertTrue(typed.mayAskAbout("bug")) // a lookup that comes late
        assertFalse(typed.mayAskAbout("gizli"))
        typed.key('x'.code)
        assertTrue(typed.mayAskAbout("gizlix")) // the owner is changing it
    }

    @Test fun `a word typed in this recording is never hidden, nor its beginning`() {
        val typed = TypedText()
        typed.keys("geldim")
        assertFalse(typed.hides("geldim"))
        typed.wrote("geldim")
        typed.wrote(" ")
        typed.moved()
        assertFalse(typed.hides("geldim")) // taken up again at the cursor
        assertFalse(typed.hides("geld")) // a line of the lookup thread that comes late
        assertTrue(typed.hides("eldim"))
        assertTrue(typed.hides("Geldim")) // compared as typed
    }

    @Test fun `the touch lasts until the word is written, and a cursor move ends it`() {
        val typed = TypedText()
        typed.key('m'.code)
        typed.key(' '.code)
        assertFalse(typed.hides("uçtum")) // the word line follows the separator's key
        typed.wrote(" ")
        assertTrue(typed.hides("uçtum"))
        typed.key('m'.code)
        typed.moved()
        assertTrue(typed.hides("uçtum"))
    }

    @Test fun `knows says whether every piece was typed`() {
        val typed = TypedText()
        typed.keys("geldim")
        typed.key(' '.code)
        assertTrue(typed.knows("geldim"))
        assertFalse(typed.knows("geld"))
        assertFalse(typed.knows("uçtu"))
        assertFalse(typed.hides("")) // no word: nothing to hide
    }

    @Test fun `the letters beside a digit in a typed word are typed words too`() {
        val typed = TypedText()
        typed.wrote("toge4her ")
        typed.moved()
        assertFalse(typed.hides("her")) // the keyboard takes it up without the digit
        assertFalse(typed.hides("toge"))
        assertFalse(typed.hides("toge4her"))
        assertTrue(typed.hides("ogeh"))
        assertEquals("toge4her her •••", typed.shown("toge4her her him", false, false))
    }
}
