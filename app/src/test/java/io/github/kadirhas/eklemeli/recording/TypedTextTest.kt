// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
