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

    /**
     * The tables in the app, against the dictionaries and the pack in the app: every word a table
     * can offer that the keyboard holds back carries the mark, and no other word does. A table
     * built before a dictionary changed fails here.
     */
    @Test
    fun theShippedTablesMarkTheWordsTheKeyboardHoldsBack() {
        val assets = File("../../app/src/main/assets")
        val pack = Eval.openPack(File(assets, "suffixchain/tr.pack"))
        for ((language, dictionaries) in mapOf("tr" to listOf("tr"), "en" to listOf("en-US", "en-GB"), "sv" to listOf("sv"))) {
            val file = File(ShippedTables.folder(), "$language.next")
            assertTrue(file.isFile, "the shipped table is at ${file.absolutePath}")
            val table = NextWords.open(ByteBuffer.wrap(file.readBytes()))
            val bytes = dictionaries.map { File(assets, "dicts/main_$it.dict").readBytes() }
            val marked = bytes.flatMapTo(HashSet()) { DictWords.readHeldBack(it) }
            assertTrue(marked.size > 50, "$language: ${marked.size} words held back")
            val offered = table.followers()
            val held = HeldBack.of(language, marked, bytes.flatMapTo(HashSet()) { DictWords.read(it) }, if (language == "tr") pack::stemsOf else null, offered)
            assertTrue(offered.intersect(held).size > 20, "$language: ${offered.intersect(held).size} of the table's next words are held back")
            assertEquals(offered.intersect(held), table.heldBackWords().intersect(offered), "$language: the marked next words")
            // and asked as the keyboard asks with "Block offensive words" on, none of them comes
            assertEquals(emptySet(), table.after(suffixchain.engine.Sentences.START, 100_000).map { it.lowercase(Locale.forLanguageTag(language)) }.toSet().intersect(held))
        }
    }
}
