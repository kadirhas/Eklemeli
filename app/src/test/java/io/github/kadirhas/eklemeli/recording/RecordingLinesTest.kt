// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import suffixchain.engine.MarkedTwins
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The text of each line of a recording. The phone writes the lines and the PC reads them, so
 * both sides are tested against the same made-up recording.
 */
class RecordingLinesTest {
    private val madeUp = File("../suffix-engine/cli/src/test/resources/made-up-recording.txt").readLines()

    /** The first line of [kind] in the made-up recording. */
    private fun madeUpLine(kind: String, containing: String = "") =
        madeUp.first { it.startsWith("{\"e\":\"$kind\"") && containing in it }

    private fun parse(line: String) = Json.parseToJsonElement(line).jsonObject

    /** Every field name of a line, also inside its objects and lists. */
    private fun names(element: JsonElement, path: String = ""): Set<String> = when (element) {
        is JsonObject -> element.entries.flatMap { (name, value) -> names(value, "$path/$name") + "$path/$name" }.toSet()
        is JsonArray -> element.flatMap { names(it, "$path[]") }.toSet()
        else -> emptySet()
    }

    /** The lines of the made-up recording, written again with the functions. */
    private val written = mapOf(
        "session" to RecordingLines.session(
            0, "2026-01-05T20:15:00", "0.7.0", 11, "com.example.chat", listOf("tr", "en", "sv"),
            autoCorrection = true, autoSpaceShare = 50, autospaceAfterPunctuation = false,
            personalised = true, oneHanded = false, landscape = false, typedWordShown = false, start = "key",
        ),
        "keyboard" to RecordingLines.keyboard(
            0, "letters", 1080, 760, 1,
            listOf(KeyRect(121, "y", 540, 0, 98, 150), KeyRect(97, "a", 0, 150, 98, 150)), lacks = "", ownLanguage = true,
        ),
        "field" to RecordingLines.field(1, "text", 1, 0, "", ""),
        "key" to RecordingLines.key(900, 121, "y", 588, 70, repeat = false),
        "backspace" to RecordingLines.backspace(2600, " ", "letter", repeat = false),
        "engine" to RecordingLines.engine(
            1105, "ya", null, forStart = false, fixes = emptyList(), source = "PACK",
            inPackDicts = false, inOtherLanguage = false, packSentence = false, barSentence = true,
            mayWrite = false, stockCorrection = false, continued = true,
            offer = null, changes = emptyList(), continuedPack = true, continuedOther = false, asked = listOf(Asked("ya", false)),
            restore = false, name = false,
        ),
        "bar" to RecordingLines.bar(
            1121,
            listOf(
                BarWord("ya", "typed", false),
                BarWord("yap", "continuation", false),
                BarWord("yapıyorum", "continuation", true),
            ),
            of = 3, willWrite = -1, stock = false, ms = 21, shown = listOf(1, 2), lang = "tr",
        ),
        "pick" to RecordingLines.pick(2000, 2, "yapıyorum", "continuation", open = true, autoSpace = true),
        "word" to RecordingLines.word(4000, "yaoacak", "yapacak", "engine", " "),
        "undo" to RecordingLines.undo(2600, "autospace", "yapıyorum"),
        "space" to RecordingLines.space(5200, "written"),
        "cursor" to RecordingLines.cursor(6000, 18, 3, 3, "yap", "ıyorumd yaoacak "),
        "other" to RecordingLines.other(7000, "paste", 12, null),
        "view" to RecordingLines.view(8000, "emoji", open = true),
        "table" to RecordingLines.table(2900, "spaceWrong", "yapıyorum"),
        "end" to RecordingLines.end(12000, "time"),
    )

    @Test fun `the made-up recording has a line of every kind`() {
        assertEquals(written.keys, madeUp.map { parse(it)["e"]!!.jsonPrimitive.content }.toSet())
    }

    @Test fun `every kind writes the fields of the made-up recording`() {
        for ((kind, line) in written) {
            val expected = madeUpLine(kind, containing = if (kind == "key") "\"x\"" else "")
            assertEquals(names(parse(expected)), names(parse(line)), kind)
            assertEquals(expected, line, kind)
        }
    }

    @Test fun `a keyboard that was written before is a short line with its number`() {
        assertEquals(
            """{"e":"keyboard","t":5,"id":"letters","width":1080,"height":760,"n":1,"lacks":"","ownLanguage":true}""",
            RecordingLines.keyboard(5, "letters", 1080, 760, 1, null, lacks = "", ownLanguage = true),
        )
    }

    @Test fun `a keyboard line says which letters the keyboard lacks and whether its language is the pack's`() {
        // The same keys under another language are the same keyboard by number: every line says both.
        assertEquals(
            """{"e":"keyboard","t":5,"id":"letters","width":1080,"height":760,"n":1,"lacks":"c:ç g:ğ i:ı o:ö s:ş u:ü","ownLanguage":false}""",
            RecordingLines.keyboard(5, "letters", 1080, 760, 1, null, lacks = "c:ç g:ğ i:ı o:ö s:ş u:ü", ownLanguage = false),
        )
        val full = parse(RecordingLines.keyboard(5, "letters", 1080, 760, 1, listOf(KeyRect(121, "y", 540, 0, 98, 150)), lacks = "i:ı", ownLanguage = true))
        assertEquals("i:ı", full["lacks"]!!.jsonPrimitive.content)
        assertTrue(full["ownLanguage"]!!.jsonPrimitive.boolean)
    }

    @Test fun `an engine line says that its fix is a restore`() {
        val line = RecordingLines.engine(
            5, "yaptim", "yaptım", forStart = false, fixes = listOf(FixScore("yaptım", 350.0)), source = "PACK",
            inPackDicts = false, inOtherLanguage = false, packSentence = true, barSentence = true,
            mayWrite = true, stockCorrection = false, continued = false,
            offer = null, changes = listOf("RESTORED"), continuedPack = false, continuedOther = false, asked = emptyList(),
            restore = true, name = false,
        )
        assertTrue(parse(line)["restore"]!!.jsonPrimitive.boolean)
        assertEquals(""""asked":[],"restore":true,"name":false,"suggestion":null}""", line.takeLast(57))
    }

    @Test fun `an engine line says that its fix is a name, and what the engine was told about a small word`() {
        fun line(name: Boolean, asked: List<Asked>) = RecordingLines.engine(
            5, "billi", null, forStart = false, fixes = listOf(FixScore("Bill'i", 100.0)), source = "NAME",
            inPackDicts = false, inOtherLanguage = false, packSentence = true, barSentence = true,
            mayWrite = name, stockCorrection = false, continued = false,
            offer = null, changes = listOf("NAME"), continuedPack = false, continuedOther = false, asked = asked,
            restore = false, name = name,
        )
        val told = parse(line(false, listOf(Asked("billi", false), Asked("bill", true, small = true))))
        assertFalse(told["name"]!!.jsonPrimitive.boolean)
        val asked = told["asked"]!!.jsonArray.map { it.jsonObject }
        assertEquals(setOf("w", "other"), asked[0].keys)
        assertEquals(setOf("w", "small"), asked[1].keys) // a question of its own: is it a common word there, in small letters
        assertEquals("bill", asked[1]["w"]!!.jsonPrimitive.content)
        assertTrue(asked[1]["small"]!!.jsonPrimitive.boolean)
        val written = line(true, emptyList())
        assertTrue(parse(written)["name"]!!.jsonPrimitive.boolean)
        assertEquals(""""asked":[],"restore":false,"name":true,"suggestion":null}""", written.takeLast(57))
    }

    // ---- since 0.12.0 (design 7.17) ----

    @Test fun `the session line says whether the typed word is shown in the middle`() {
        fun settings(shown: Boolean) = parse(RecordingLines.session(
            0, "2026-01-05T20:15:00", "0.12.0", 20, "com.example.chat", listOf("tr", "en"),
            autoCorrection = true, autoSpaceShare = 50, autospaceAfterPunctuation = false,
            personalised = true, oneHanded = false, landscape = false, typedWordShown = shown, start = "key",
        ))["settings"]!!.jsonObject
        assertTrue(settings(true)["typedWordShown"]!!.jsonPrimitive.boolean)
        assertFalse(settings(false)["typedWordShown"]!!.jsonPrimitive.boolean)
    }

    @Test fun `a bar line says which of its words the strip shows`() {
        val words = listOf("kalım", "kalım", "kalımı", "kalın", "kalıma").mapIndexed { index, word -> BarWord(word, if (index < 2) "typed" else "continuation", false) }
        val line = RecordingLines.bar(5, words, of = 5, willWrite = -1, stock = false, ms = 3, shown = listOf(1, 2, 3), lang = "tr")
        assertEquals(listOf(1, 2, 3), parse(line)["shown"]!!.jsonArray.map { it.jsonPrimitive.content.toInt() })
        assertEquals(""""ms":3,"shown":[1,2,3],"lang":"tr"}""", line.takeLast(35))
        // a bar that shows nothing but hides the typed word
        assertEquals(""""shown":[],"lang":"tr"}""",
            RecordingLines.bar(5, words.take(1), of = 1, willWrite = -1, stock = false, ms = 3, shown = emptyList(), lang = "tr").takeLast(23))
    }

    // since 0.15.0 (design 7.21)
    @Test fun `a bar line names the language the bar went by`() {
        val words = listOf(BarWord("güzel", "next", false), BarWord("bir", "fill", false))
        val line = parse(RecordingLines.bar(5, words, of = 2, willWrite = -1, stock = false, ms = 3, shown = listOf(0, 1), lang = "en"))
        assertEquals("en", line["lang"]!!.jsonPrimitive.content)
        assertEquals("next", line["words"]!!.jsonArray[0].jsonObject["kind"]!!.jsonPrimitive.content)
    }

    @Test fun `an engine line says how common a word was said to be`() {
        val line = RecordingLines.engine(
            5, "ca4", null, forStart = false, fixes = emptyList(), source = "CORRECTED",
            inPackDicts = false, inOtherLanguage = false, packSentence = false, barSentence = true,
            mayWrite = false, stockCorrection = false, continued = false,
            offer = null, changes = listOf("DIGIT", "OTHER_LANGUAGE"), continuedPack = false, continuedOther = false,
            asked = listOf(Asked("cat", true), Asked("cat", other = false, count = 180), Asked("car", other = false, count = 0)),
            restore = false, name = false,
        )
        val asked = parse(line)["asked"]!!.jsonArray.map { it.jsonObject }
        assertEquals(setOf("w", "other"), asked[0].keys)
        assertEquals(setOf("w", "count"), asked[1].keys) // a question of its own: how common is the word there
        assertEquals("180", asked[1]["count"]!!.jsonPrimitive.content)
        assertEquals("0", asked[2]["count"]!!.jsonPrimitive.content) // no list has it
        assertEquals(listOf("DIGIT", "OTHER_LANGUAGE"), parse(line)["changes"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test fun `a key without a touch point has no place and is marked as a popup letter`() {
        val line = RecordingLines.key(2900, 100, "d", null, null, repeat = false)
        assertEquals(madeUpLine("key", containing = "\"popup\":true"), line)
        val key = parse(line)
        assertFalse("x" in key)
        assertFalse("y" in key)
        assertTrue(key["popup"]!!.jsonPrimitive.boolean)
    }

    @Test fun `the engine's other candidates are written with their scores`() {
        val line = RecordingLines.engine(
            5, "yaoacak", "yapacak", forStart = false,
            fixes = listOf(FixScore("yapacak", 0.25), FixScore("yatacak", 0.001)), source = "PACK",
            inPackDicts = false, inOtherLanguage = false, packSentence = true, barSentence = true,
            mayWrite = true, stockCorrection = false, continued = false,
            offer = null, changes = listOf("NEIGHBOUR"), continuedPack = false, continuedOther = false, asked = emptyList(),
            restore = false, name = false,
        )
        val engine = parse(line)
        assertEquals("yapacak", engine["fix"]!!.jsonPrimitive.content)
        val fixes = engine["fixes"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("yapacak", "yatacak"), fixes.map { it["w"]!!.jsonPrimitive.content })
        assertEquals(listOf("0.25", "0.001"), fixes.map { it["score"]!!.jsonPrimitive.content })
        assertEquals(setOf("w", "score"), fixes[0].keys)
    }

    @Test fun `an engine line says the offer, the kinds of the fix and what the engine was told`() {
        fun line(fix: String?, offer: String?, changes: List<String>, asked: List<Asked>) = parse(RecordingLines.engine(
            5, "geli5or", fix, forStart = false, fixes = emptyList(), source = "CORRECTED",
            inPackDicts = false, inOtherLanguage = false, packSentence = true, barSentence = true,
            mayWrite = fix != null, stockCorrection = false, continued = true,
            offer = offer, changes = changes, continuedPack = true, continuedOther = false, asked = asked, restore = false, name = false,
        ))
        val fixed = line("geliyor", null, listOf("DIGIT"), listOf(Asked("geli", false), Asked("gel", true)))
        assertEquals(kotlinx.serialization.json.JsonNull, fixed["offer"])
        assertEquals(listOf("DIGIT"), fixed["changes"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertTrue(fixed["continuedPack"]!!.jsonPrimitive.boolean)
        assertFalse(fixed["continuedOther"]!!.jsonPrimitive.boolean)
        assertTrue(fixed["continued"]!!.jsonPrimitive.boolean)
        val asked = fixed["asked"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("geli" to false, "gel" to true), asked.map { it["w"]!!.jsonPrimitive.content to it["other"]!!.jsonPrimitive.boolean })
        assertEquals(setOf("w", "other"), asked[0].keys)
        val offered = line(null, "kalın", listOf("NEIGHBOUR"), emptyList())
        assertEquals("kalın", offered["offer"]!!.jsonPrimitive.content)
        assertEquals(kotlinx.serialization.json.JsonNull, offered["fix"])
        assertEquals(0, offered["asked"]!!.jsonArray.size)
    }

    @Test fun `a slide is written with its word and a paste without`() {
        val slide = parse(RecordingLines.other(5, "slide", 5, "geldi"))
        assertEquals("geldi", slide["w"]!!.jsonPrimitive.content)
        assertFalse("w" in parse(RecordingLines.other(5, "paste", 12, null)))
        assertFalse("len" in parse(RecordingLines.other(5, "voice", null, null)))
    }

    @Test fun `text with a line break and a quote stays one line`() {
        val line = RecordingLines.word(5, "a\n\"b", "ğ😀", "typed", " ")
        assertFalse('\n' in line)
        assertFalse('\r' in line)
        val word = parse(line)
        assertEquals("a\n\"b", word["typed"]!!.jsonPrimitive.content)
        assertEquals("ğ😀", word["written"]!!.jsonPrimitive.content)
        assertEquals("typed", word["by"]!!.jsonPrimitive.content)
        assertEquals(" ", word["sep"]!!.jsonPrimitive.content)
    }

    @Test fun `who decided`() {
        assertEquals("pick", RecordingLines.decidedBy("yap", "yapacak", true, null))
        assertEquals("typed", RecordingLines.decidedBy("yap", "yap", false, "yapı"))
        assertEquals("engine", RecordingLines.decidedBy("yaoacak", "yapacak", false, "yapacak"))
        assertEquals("capital", RecordingLines.decidedBy("in", "İn", false, null))
        assertEquals("capital", RecordingLines.decidedBy("İn", "In", false, null))
        assertEquals("heliboard", RecordingLines.decidedBy("teh", "the", false, null))
        assertEquals("heliboard", RecordingLines.decidedBy("an", "in", false, null))
        assertEquals("heliboard", RecordingLines.decidedBy("", "the", false, null))
        // since 0.14.0: the first suggestion that the rule for letters that are no word let the space write (design 7.20)
        assertEquals("suggestion", RecordingLines.decidedBy("wjst", "what", false, null, "what"))
        assertEquals("suggestion", RecordingLines.decidedBy("wjst", "what", false, "what", "what"))
        assertEquals("engine", RecordingLines.decidedBy("yaoacak", "yapacak", false, "yapacak", "what"))
        assertEquals("heliboard", RecordingLines.decidedBy("wjst", "wash", false, null, "what"))
        assertEquals("typed", RecordingLines.decidedBy("wjst", "wjst", false, null, "what"))
        assertEquals("pick", RecordingLines.decidedBy("wjst", "what", true, null, "what"))
    }

    @Test fun `an engine line names the suggestion the rule looked at`() {
        fun line(suggestion: String?, writes: Boolean) = parse(RecordingLines.engine(
            5, "wjst", null, forStart = false, fixes = emptyList(), source = "NONE",
            inPackDicts = false, inOtherLanguage = false, packSentence = false, barSentence = false,
            mayWrite = false, stockCorrection = false, continued = false,
            offer = null, changes = emptyList(), continuedPack = false, continuedOther = false, asked = emptyList(),
            restore = false, name = false,
            suggestion = suggestion, suggestionSupport = 0.25, suggestionCount = 190, suggestionWrites = writes,
        ))
        val looked = line("what", true)["suggestion"]!!.jsonObject
        assertEquals(listOf("w", "support", "count", "writes"), looked.keys.toList())
        assertEquals("what", looked["w"]!!.jsonPrimitive.content)
        assertEquals("0.25", looked["support"]!!.jsonPrimitive.content)
        assertEquals("190", looked["count"]!!.jsonPrimitive.content)
        assertTrue(looked["writes"]!!.jsonPrimitive.boolean)
        // the engine's own fix and whether the space writes it stay what they were: the rule's word is no fix of the engine
        assertFalse(line("what", true)["mayWrite"]!!.jsonPrimitive.boolean)
        assertEquals("null", line("what", true)["fix"].toString())
        // looked at and left as typed
        assertFalse(line("what", false)["suggestion"]!!.jsonObject["writes"]!!.jsonPrimitive.boolean)
        // not asked: the field is there and empty, and it is the line's last
        assertEquals("null", line(null, false)["suggestion"].toString())
        assertEquals("suggestion", line(null, false).keys.last())
    }

    // ---- since 0.20.0 (design 7.26) ----

    // ---- since 0.23.0 (design 7.31) ----

    @Test fun `an engine line names the twin, and says why it is written`() {
        fun line(twin: String?, twinBy: String?) = parse(RecordingLines.engine(
            5, "ar", null, forStart = false, fixes = emptyList(), source = "NONE",
            inPackDicts = false, inOtherLanguage = true, packSentence = false, barSentence = false,
            mayWrite = false, stockCorrection = false, continued = false,
            offer = null, changes = emptyList(), continuedPack = false, continuedOther = false, asked = emptyList(),
            restore = false, name = false, twin = twin, twinBy = twinBy,
        ))
        val written = line("är", "read")["twin"]!!.jsonObject
        assertEquals(listOf("w", "by"), written.keys.toList())
        assertEquals("är", written["w"]!!.jsonPrimitive.content)
        assertEquals("read", written["by"]!!.jsonPrimitive.content)
        assertEquals("before", line("är", "before")["twin"]!!.jsonObject["by"]!!.jsonPrimitive.content)
        assertEquals("suggestion", line("är", "read").keys.last())
        // since 0.25.0: chosen in the place of the keyboard's own correction (design 7.34)
        assertEquals("corrector", line("äter", MarkedTwins.Place.CORRECTOR.recorded)["twin"]!!.jsonObject["by"]!!.jsonPrimitive.content)
        assertEquals("twin", RecordingLines.decidedBy("ater", "äter", false, null, null, null, null, twinFix = "äter"))
        // where the rule chose the keyboard's own word, that correction wrote it
        assertEquals("heliboard", RecordingLines.decidedBy("ater", "åter", false, null, null, null, null, twinFix = null))
        // a twin that is only offered has no "by"
        assertEquals(listOf("w"), line("här", null)["twin"]!!.jsonObject.keys.toList())
        // every other line is as it was before 0.23.0
        assertFalse("twin" in line(null, null))
        // and the word line says who decided: asked first behind a tap and the typed letters
        assertEquals("twin", RecordingLines.decidedBy("ar", "är", false, "är", "är", "är", "är", twinFix = "är"))
        assertEquals("typed", RecordingLines.decidedBy("ar", "ar", false, null, null, null, null, twinFix = "är"))
        assertEquals("pick", RecordingLines.decidedBy("ar", "är", true, null, null, null, null, twinFix = "är"))
        assertEquals("heliboard", RecordingLines.decidedBy("ar", "är", false, null, null, null, null))
    }

    @Test fun `an engine line names the word the rule for swapped letters writes`() {
        fun line(swapped: String?) = parse(RecordingLines.engine(
            5, "geliyroum", null, forStart = false, fixes = emptyList(), source = "NONE",
            inPackDicts = false, inOtherLanguage = false, packSentence = true, barSentence = true,
            mayWrite = false, stockCorrection = false, continued = false,
            offer = null, changes = emptyList(), continuedPack = false, continuedOther = false, asked = emptyList(),
            restore = false, name = false, swapped = swapped,
        ))
        assertEquals("geliyorum", line("geliyorum")["swapped"]!!.jsonPrimitive.content)
        assertEquals("suggestion", line("geliyorum").keys.last())
        // every other line is as it was before 0.21.2
        assertFalse("swapped" in line(null))
        // and the word line says who decided
        assertEquals("swapped", RecordingLines.decidedBy("geliyroum", "geliyorum", false, null, null, null, "geliyorum"))
        assertEquals("typed", RecordingLines.decidedBy("geliyroum", "geliyroum", false, null, null, null, "geliyorum"))
    }

    @Test fun `an engine line names the word the rule for short words writes`() {
        fun line(short: String?) = parse(RecordingLines.engine(
            5, "ib", null, forStart = false, fixes = emptyList(), source = "NONE",
            inPackDicts = false, inOtherLanguage = false, packSentence = false, barSentence = false,
            mayWrite = false, stockCorrection = false, continued = true,
            offer = null, changes = emptyList(), continuedPack = false, continuedOther = true, asked = emptyList(),
            restore = false, name = false, short = short,
        ))
        assertEquals("in", line("in")["short"]!!.jsonPrimitive.content)
        assertEquals("suggestion", line("in").keys.last())
        // every other line is as it was before 0.21.0
        assertFalse("short" in line(null))
        // and the word line says who decided
        assertEquals("short", RecordingLines.decidedBy("ib", "in", false, null, null, "in"))
        assertEquals("typed", RecordingLines.decidedBy("ib", "ib", false, null, null, "in"))
    }

    @Test fun `an engine line names the keyboard's own correction where it only respells the typed letters`() {
        fun line(respelled: String?) = parse(RecordingLines.engine(
            5, "wjst", null, forStart = false, fixes = emptyList(), source = "NONE",
            inPackDicts = false, inOtherLanguage = false, packSentence = false, barSentence = false,
            mayWrite = false, stockCorrection = true, continued = false,
            offer = null, changes = emptyList(), continuedPack = false, continuedOther = false, asked = emptyList(),
            restore = false, name = false, suggestion = "what", suggestionSupport = 0.25, suggestionCount = 190, suggestionWrites = true,
            respelled = respelled,
        ))
        // the word itself: once it has yielded, no other line says what the keyboard would have written
        assertEquals("WJST", line("WJST")["respelled"]!!.jsonPrimitive.content)
        assertEquals("suggestion", line("WJST").keys.last())
        // every other line is as it was before 0.20.0
        assertFalse("respelled" in line(null))
    }

    // ---- since 0.17.0 (design 7.23) ----

    @Test fun `the session line says how the recording was started`() {
        fun start(how: String) = parse(RecordingLines.session(
            0, "2026-01-05T20:15:00", "0.17.0", 28, "com.example.chat", listOf("tr", "en"),
            autoCorrection = true, autoSpaceShare = 0, autospaceAfterPunctuation = false,
            personalised = true, oneHanded = false, landscape = false, typedWordShown = false, start = how,
        ))["start"]!!.jsonPrimitive
        assertEquals(listOf("key", "ring", "auto"), listOf("key", "ring", "auto").map { start(it).content })
        assertTrue(start("auto").isString)
    }

    @Test fun `the field line holds the box's imeOptions as a number`() {
        val options = parse(RecordingLines.field(1, "text", 2801665, 0x40000003, "", ""))["imeOptions"]!!.jsonPrimitive
        assertFalse(options.isString)
        assertEquals(0x40000003, options.content.toInt())
    }
}
