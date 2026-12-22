package suffixchain.cli

import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import suffixchain.engine.CompiledPack
import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.NextWords
import suffixchain.engine.PackCompiler
import suffixchain.engine.PackEntry

/**
 * The words a table of word pairs must never offer (design 7.21): those the keyboard's own
 * dictionary holds back, and the forms the pack builds on such a word.
 */
class HeldBackTest {
    private val pack = CompiledPack.open(PackCompiler.compileToBuffer(LanguagePack.of(
        "tr",
        listOf(
            PackEntry("zor", emptyList(), "zor", 50), PackEntry("zor", listOf("lar"), "zorlar", 20), PackEntry("zor", listOf("lar", "ı"), "zorları", 5),
            PackEntry("zorba", emptyList(), "zorba", 30), PackEntry("kal", emptyList(), "kal", 40), PackEntry("kal", listOf("dı"), "kaldı", 9),
        ),
    ), EngineOptions()))

    @Test
    fun aWordTheDictionaryHoldsBackIsHeldBackInSmallLetters() {
        assertEquals(setOf("zor", "ışık"), HeldBack.of("tr", heldBack = setOf("zor", "Işık"), inDictionary = setOf("zor", "Işık", "kal"), stemsOf = null, nextWords = setOf("zor", "kal")))
    }

    @Test
    fun aFormOfAHeldBackWordIsHeldBackUnlessTheDictionaryHasItAsAWordOfItsOwn() {
        val held = HeldBack.of(
            "tr", heldBack = setOf("zor"), inDictionary = setOf("zor", "zorlar", "kal"), stemsOf = pack::stemsOf,
            nextWords = setOf("zorlar", "zorları", "zorba", "kaldı", "yok"),
        )
        // `zorları` is built on `zor`; `zorlar` is a word the dictionary has and does not hold back;
        // `zorba` only starts with the same letters; `yok` is no form of the pack
        assertEquals(setOf("zor", "zorları"), held)
    }

    /** The tables in the app, against the dictionaries in the app: what `build-next-words.sh` left out stays out. */
    @Test
    fun theShippedTablesOfferNoWordTheKeyboardHoldsBack() {
        val assets = File("../../app/src/main/assets")
        for ((language, dictionaries) in mapOf("tr" to listOf("tr"), "en" to listOf("en-US", "en-GB"), "sv" to listOf("sv"))) {
            val table = File(assets, "suffixchain/$language.next")
            assertTrue(table.isFile, "the shipped table is at ${table.absolutePath}")
            val locale = Locale.forLanguageTag(language)
            val heldBack = dictionaries.flatMap { DictWords.readHeldBack(File(assets, "dicts/main_$it.dict").readBytes()) }.map { it.lowercase(locale) }.toSet()
            assertTrue(heldBack.size > 50, "$language: ${heldBack.size} words held back")
            val offered = NextWords.open(ByteBuffer.wrap(table.readBytes())).followers()
            assertEquals(emptySet(), offered.intersect(heldBack), "$language: words the table offers although the keyboard holds them back")
        }
    }
}
