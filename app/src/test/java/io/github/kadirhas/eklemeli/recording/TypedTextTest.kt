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
        assertEquals("o", typed.shownDeleted("say helo", "o")); typed.deleted("o")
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
        typed.deleted(" ")
        assertTrue(typed.hides("uçtu"))
        typed.deleted("u")
        assertFalse(typed.hides("uçt"))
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
}
