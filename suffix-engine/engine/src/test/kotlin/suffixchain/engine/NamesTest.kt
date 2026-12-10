package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The list of names a pack carries. Every name here is a well-known place or made up. */
class NamesTest {
    private val ankara = Name("ankara", "Ankara", 600, false)
    private val istanbul = Name("istanbul", "İstanbul", 1900, false)
    private val can = Name("can", "Can", 40, true)
    private val names = Names('\'', listOf(ankara, istanbul, can))

    @Test
    fun namesAreReadBackFromTheirText() {
        val read = Names.decode(names.encode())
        assertEquals('\'', read.mark)
        assertEquals(3, read.size)
        for (name in listOf(ankara, istanbul, can)) {
            val back = read.find(name.letters)!!
            assertEquals(name.letters, back.letters)
            assertEquals(name.spelling, back.spelling)
            assertEquals(name.count, back.count)
            assertEquals(name.onlyTypedMark, back.onlyTypedMark)
        }
        assertEquals(names.encode(), read.encode())
    }

    @Test
    fun findAnswersForTheLettersOnly() {
        assertSame(ankara, names.find("ankara"))
        assertNull(names.find("ankar"))
        assertNull(names.find("Ankara"))
        assertNull(names.find(""))
        assertSame(can, names.find("can"))
    }

    @Test
    fun beginsAndStartingWithLeaveDoubleWordsOut() {
        assertFalse(names.begins("ca"))
        assertFalse(names.begins("can"))
        assertTrue(names.begins("ank"))
        assertTrue(names.begins("ankara"))
        assertFalse(names.begins("ankaray"))
        assertTrue(names.begins(""))
        assertTrue(names.startingWith("", 10).none { it.letters == "can" })
        val two = Names('\'', listOf(Name("anka", "Anka", 5, false), Name("ankara", "Ankara", 9, false), Name("ankastre", "Ankastre", 7, true)))
        assertEquals(listOf("ankara", "anka"), two.startingWith("ank", 10).map { it.letters })
        assertEquals(listOf("ankara"), two.startingWith("ank", 1).map { it.letters })
        assertEquals(emptyList(), two.startingWith("b", 10))
    }

    @Test
    fun aNameWithATabOrALineBreakIsRefused() {
        assertFailsWith<IllegalArgumentException> { Names('\'', listOf(Name("an\tkara", "Ankara", 1, false))).encode() }
        assertFailsWith<IllegalArgumentException> { Names('\'', listOf(Name("ankara", "Ank\nara", 1, false))).encode() }
    }

    @Test
    fun noNamesIsEmptyText() {
        assertEquals("", Names.NONE.encode())
        val none = Names.decode("")
        assertEquals(0, none.size)
        assertNull(none.mark)
        assertNull(none.find("ankara"))
        assertFalse(none.begins(""))
    }

    @Test
    fun brokenTextIsRefused() {
        assertFailsWith<IllegalArgumentException> { Names.decode("'\nankara\tAnkara\tmany\t0") }
        assertFailsWith<IllegalArgumentException> { Names.decode("'\nankara\tAnkara\t600") }
        assertFailsWith<IllegalArgumentException> { Names.decode("''\nankara\tAnkara\t600\t0") }
        assertFailsWith<IllegalArgumentException> { Names.decode("'\nankara\tAnkara\t600\t0\nankara\tAnkara\t5\t1") }
    }

    @Test
    fun aNameThatTakesNoMarkIsReadBack() {
        val names = Names('\'', listOf(Name("türkçe", "Türkçe", 300, false, noMark = true), Name("ankara", "Ankara", 600, false), Name("can", "Can", 700, true)))
        val back = Names.decode(names.encode())
        assertEquals(listOf(true, false, false), listOf("türkçe", "ankara", "can").map { back.find(it)!!.noMark })
        assertEquals(listOf(false, false, true), listOf("türkçe", "ankara", "can").map { back.find(it)!!.onlyTypedMark })
    }
}
