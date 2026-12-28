package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.KeyGrid
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.StemPack
import suffixchain.engine.SuffixEngine
import java.util.Locale

/** The made-up recording of the replay bench (`made-up-replay.txt`): every word in it is invented. */
object MadeUpReplay {
    val tr: Locale = Locale.forLanguageTag("tr")

    val lines: List<String> =
        javaClass.getResource("/made-up-replay.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    fun sessions(): List<RecSession> = RecordingFile.read(lines.asSequence())

    fun cases(): CaseList = ReplayCases.of(sessions(), TurkishQ.partners, tr)

    /** The grid of the made-up keyboard, digits included. */
    fun grid(list: CaseList = cases()): KeyGrid = KeyGrid.of(list.cases.first().keys, tr, withDigits = true)

    // ---- a recording of 0.8.0 (`made-up-replay-0.8.txt`), every word invented as well ------------

    /**
     * One session as 0.8.0 writes it, with five words: a digit hit for the letter under it and
     * fixed, a digit that stays, a word offered a far commoner word, letters that begin a word
     * and are fixed under a continuation, and a word of another language with a suffix.
     */
    val lines08: List<String> =
        javaClass.getResource("/made-up-replay-0.8.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    /** The small pack with the words that recording is about. */
    fun engine08(): SuffixEngine {
        fun word(text: String, times: Long) = PackEntry(text, emptyList(), text, times)
        val words = listOf(word("yapıyor", 250), word("kalın", 2000), word("kalım", 100), word("geldi", 5000), word("feldispat", 20), word("saat", 4000))
        return SuffixEngine(LanguagePack.of("tr", StemPack.entries + words, StemPack.rule), EngineOptions(slots = 6))
    }

    fun replay08(lines: List<String> = lines08, otherWords: ((String) -> Boolean)? = null): Replay =
        Replay(engine08(), RecordingFile.read(lines.asSequence()), tr, TurkishQ.partners, otherWords)

    // ---- a recording of 0.9.0 (`made-up-recording-0.9.txt`), every word invented as well ---------

    /**
     * One session on a US layout as 0.9.0 writes it, typed in the keyboard's own tests
     * (`InputLogicTest`, "the made-up recording for the bench is what the keyboard writes") and
     * written by its recorder: a word of English that stays and one that is restored, a restore
     * taken back, a longer form restored, a word with two readings, a wrong key beside a plain
     * letter, and the word whose restore was taken back once more.
     */
    val lines09: List<String> =
        javaClass.getResource("/made-up-recording-0.9.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    /** The pack that session was typed with (`made-up-words-0.9.tsv`, read by the keyboard's test too), with the Turkish pairs. */
    fun engine09(): SuffixEngine {
        val words = javaClass.getResource("/made-up-words-0.9.tsv")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }.map { line ->
            val (key, surface, count) = line.split('\t')
            PackEntry(key.substringBefore('|'), key.split('|').drop(1), surface, count.toLong())
        }
        return SuffixEngine(LanguagePack.of("tr", words, null, TURKISH_PAIRS), EngineOptions(slots = 6))
    }

    val TURKISH_PAIRS = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    fun replay09(lines: List<String> = lines09): Replay = Replay(engine09(), RecordingFile.read(lines.asSequence()), tr, TurkishQ.partners)

    // ---- a recording of 0.11.0 (`made-up-recording-0.11.txt`), every word invented as well --------

    /**
     * One session on the Turkish keys with English added, as 0.11.0 writes it, typed in the
     * keyboard's own tests (`InputLogicTest`, "the made-up recording of names for the bench is
     * what the keyboard writes") and written by its recorder: a name with a suffix typed in one
     * piece, a name alone, a plural, a name typed with its mark, a name held back by a word of
     * English, a name taken back, an ordinary word with a wrong key, and the name taken back once more.
     */
    val lines11: List<String> =
        javaClass.getResource("/made-up-recording-0.11.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    /** The pack that session was typed with: the text of the pack of the keyboard's tests (`made-up-pack-0.11.txt`, which that test checks). */
    fun engine11(): SuffixEngine {
        val packed = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(packed).use { it.write(javaClass.getResource("/made-up-pack-0.11.txt")!!.readBytes()) }
        return SuffixEngine(LanguagePack.load(packed.toByteArray().inputStream()), EngineOptions(slots = 6))
    }

    fun replay11(lines: List<String> = lines11, otherSmallWords: ((String) -> Boolean)? = null): Replay =
        Replay(engine11(), RecordingFile.read(lines.asSequence()), tr, TurkishQ.partners, null, otherSmallWords)

    // ---- a recording of 0.12.0 (`made-up-recording-0.12.txt`), every word invented as well --------

    /**
     * One session on the Turkish keys with the number row and English added, as 0.12.0 writes it,
     * typed in the keyboard's own tests (`InputLogicTest`, "the made-up recording of digits for the
     * bench is what the keyboard writes") with the pack of [engine11]: a digit hit for a letter of
     * an English word, a digit with two readings that nothing decides, a listed word with a
     * digit, a digit in a word of the pack, the English word once more with its fix taken back,
     * the same word left alone, and an ordinary word with a wrong key.
     */
    val lines12: List<String> =
        javaClass.getResource("/made-up-recording-0.12.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    /** [lines12] as a keyboard of [version] would have signed them. */
    fun lines12As(version: String): List<String> = lines12.map { it.replace("\"version\":\"0.12.0-recording\"", "\"version\":\"$version\"") }

    fun replay12(lines: List<String> = lines12, otherWordCounts: ((String) -> Int)? = null): Replay =
        Replay(engine11(), RecordingFile.read(lines.asSequence()), tr, TurkishQ.partners, otherWordCounts = otherWordCounts)

    // ---- a recording of 0.14.0 (`made-up-recording-0.14.txt`), every word invented as well --------

    /**
     * One session on the Turkish keys with the number row and English added, in a sentence the
     * bar takes for English, as 0.14.0 writes it, typed in the keyboard's own tests
     * (`InputLogicTest`, "the made-up recording of the first suggestion for the bench is what the
     * keyboard writes") with the pack of [engine11]: a word of the list, letters that are no word
     * and become the first suggestion, the same letters touched in the middle of their keys,
     * letters with a digit that become the first suggestion and are taken back, and the same
     * letters left alone.
     */
    val lines14: List<String> =
        javaClass.getResource("/made-up-recording-0.14.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    /** [lines14] as a keyboard of [version] would have signed them. */
    fun lines14As(version: String): List<String> = lines14.map { it.replace("\"version\":\"0.14.0-recording\"", "\"version\":\"$version\"") }

    fun replay14(lines: List<String> = lines14, otherWordCounts: ((String) -> Int)? = null): Replay =
        Replay(engine11(), RecordingFile.read(lines.asSequence()), tr, TurkishQ.partners, otherWordCounts = otherWordCounts)

    // ---- words with a digit, typed on the made-up keyboard of 0.8.0 ------------------------------

    /**
     * A session as 0.8.0 writes it in which [words] are typed and left as typed, the sentence not
     * read as the pack's. Every key is touched in its middle; a digit of a word in [low] is
     * touched a little under its key's lower edge, where the finger of a slip lands. The file
     * says of a word in [listed] that it is a word of another language as typed.
     */
    fun linesWithDigits(words: List<String>, low: Set<String> = emptySet(), listed: Set<String> = emptySet()): List<String> {
        val head = lines08.take(3)
        val keys = kotlinx.serialization.json.Json.parseToJsonElement(head[1]).let { it as kotlinx.serialization.json.JsonObject }
            .getValue("keys").let { it as kotlinx.serialization.json.JsonArray }.map { it as kotlinx.serialization.json.JsonObject }
        fun text(key: kotlinx.serialization.json.JsonObject, name: String) = (key.getValue(name) as kotlinx.serialization.json.JsonPrimitive).content
        val lines = ArrayList(head)
        var t = 100
        fun add(line: String) {
            lines.add(line.replace("TIME", (t++ * 40).toString()))
        }
        for (word in words) {
            for (letter in word) {
                val key = keys.first { text(it, "l") == letter.toString() }
                val x = text(key, "x").toInt() + text(key, "w").toInt() / 2
                val top = text(key, "y").toInt()
                val height = text(key, "h").toInt()
                val y = if (letter.isDigit() && word in low) top + height + height / 12 else top + height / 2
                add("""{"e":"key","t":TIME,"c":${letter.code},"out":"$letter","x":$x,"y":$y,"repeat":false,"popup":false}""")
            }
            add(
                """{"e":"engine","t":TIME,"typed":"$word","fix":null,"forStart":false,"fixes":[],"source":"NONE","inPackDicts":false,"inOtherLanguage":${word in listed},""" +
                    """"packSentence":false,"barSentence":false,"mayWrite":false,"stockCorrection":false,"continued":false,"offer":null,"changes":[],""" +
                    """"continuedPack":false,"continuedOther":false,"asked":[]}""",
            )
            add("""{"e":"bar","t":TIME,"words":[{"w":"$word","kind":"typed","own":false}],"of":1,"willWrite":-1,"stock":false,"ms":30}""")
            add("""{"e":"key","t":TIME,"c":32,"out":" ","x":495,"y":742,"repeat":false,"popup":false}""")
            add("""{"e":"word","t":TIME,"typed":"$word","written":"$word","by":"typed","sep":" "}""")
        }
        return lines
    }

    /** The replay of [linesWithDigits] with the words of [list], each with how common it is, as the only word list. */
    fun replayWithDigits(words: List<String>, low: Set<String>, list: Map<String, Int>): Replay = Replay(
        engine08(), RecordingFile.read(linesWithDigits(words, low, list.keys).asSequence()), tr, TurkishQ.partners,
        DictWords.asker(listOf(list.keys)), null, DictWords.counter(listOf(list)),
    )

    // ---- letters that are no word, typed on the made-up keyboard of 0.8.0 (design 7.20) ----------

    /**
     * A word of [linesTyped].
     *
     * @param towards the letter at each place named here was touched close to the border of its key,
     *     on the side of the key named; a digit on the lower edge of its key, on the side of the
     *     letter named. Every other key was touched in its middle
     * @param bar the bar's entries behind the typed letters: each word with its kind
     * @param stock the first of [bar] is the keyboard's own correction, and it was written
     * @param fix the fix of the phone's engine, which was written
     * @param listed the file says the typed letters are a word of another language
     * @param thenTapped the owner took the separator back and tapped this word on the bar
     * @param notAsked the line says, as a keyboard of 0.14.0 does, that the rule of the first suggestion was not asked
     * @param respelled the line names, as a keyboard of 0.20.0 does, the keyboard's own correction that only respells the
     *     typed letters. With [fix] it yielded to the engine's fix, with [suggestion] to that word: the bar then leads with
     *     what was written and says that it is not the keyboard's own correction
     * @param suggestion the line names, as a keyboard since 0.14.0 does, the word the rule of the first suggestion looked
     *     at, and says that the space wrote it
     * @param twin the line names, as a keyboard since 0.23.0 does, the twin with a Swedish `å` or `ä` of the typed letters;
     *     it leads the bar's entries behind the typed letters
     * @param twinBy why the space wrote [twin] (`read` or `before`); null for a twin that was only offered
     */
    class TypedWord(
        val text: String, val towards: Map<Int, Char> = emptyMap(), val bar: List<Pair<String, String>> = emptyList(),
        val stock: Boolean = false, val fix: String? = null, val packSentence: Boolean = false, val barSentence: Boolean = false,
        val listed: Boolean = false, val thenTapped: String? = null, val notAsked: Boolean = false, val respelled: String? = null,
        val suggestion: String? = null, val twin: String? = null, val twinBy: String? = null,
    )

    /** A session as a keyboard of [version] writes it, in which [words] are typed, each ended by a space. */
    fun linesTyped(words: List<TypedWord>, version: String = "0.13.1-recording"): List<String> {
        val head = lines08.take(3).map { it.replace("\"version\":\"0.8.0-recording\"", "\"version\":\"$version\"") }
        val keys = kotlinx.serialization.json.Json.parseToJsonElement(head[1]).let { it as kotlinx.serialization.json.JsonObject }
            .getValue("keys").let { it as kotlinx.serialization.json.JsonArray }.map { it as kotlinx.serialization.json.JsonObject }
        fun number(key: kotlinx.serialization.json.JsonObject, name: String) = (key.getValue(name) as kotlinx.serialization.json.JsonPrimitive).content.toInt()
        fun key(letter: Char) = keys.first { (it.getValue("l") as kotlinx.serialization.json.JsonPrimitive).content == letter.toString() }
        fun middle(letter: Char) = key(letter).let { number(it, "x") + number(it, "w") / 2 to number(it, "y") + number(it, "h") / 2 }
        val lines = ArrayList(head)
        var t = 100
        fun add(line: String) {
            lines.add(line.replace("TIME", (t++ * 40).toString()))
        }
        for (word in words) {
            word.text.forEachIndexed { index, letter ->
                val small = letter.lowercase(tr)[0]
                val (ownX, ownY) = middle(small)
                val other = word.towards[index]?.let(::middle)
                val (x, y) = when {
                    other == null -> ownX to ownY
                    // the lower edge of the digit's key, half way to the side of the letter
                    letter.isDigit() -> (ownX + other.first) / 2 to ownY + number(key(small), "h") / 2
                    else -> ownX + (other.first - ownX) * 48 / 100 to ownY + (other.second - ownY) * 48 / 100
                }
                add("""{"e":"key","t":TIME,"c":${letter.code},"out":"$letter","x":$x,"y":$y,"repeat":false,"popup":false}""")
            }
            // only a suggestion of the keyboard's own list counts: the engine's continuations are its own
            val continued = word.bar.any { it.second == "heliboard" && it.first.length > word.text.length && it.first.startsWith(word.text, ignoreCase = true) }
            val fixes = word.fix?.let { """{"w":"$it","score":1.0}""" } ?: ""
            add(
                """{"e":"engine","t":TIME,"typed":"${word.text}","fix":${word.fix?.let { "\"$it\"" }},"forStart":false,"fixes":[$fixes],""" +
                    """"source":"${if (word.fix != null) "CORRECTED" else "NONE"}","inPackDicts":false,"inOtherLanguage":${word.listed},""" +
                    """"packSentence":${word.packSentence},"barSentence":${word.barSentence},"mayWrite":${word.fix != null},"stockCorrection":${word.stock},""" +
                    """"continued":$continued,"offer":null,"changes":[],"continuedPack":false,"continuedOther":$continued,"asked":[],"restore":false,"name":false""" +
                    (word.respelled?.let { ",\"respelled\":\"$it\"" } ?: "") +
                    (word.twin?.let { twin -> ",\"twin\":{\"w\":\"$twin\"" + (word.twinBy?.let { ",\"by\":\"$it\"" } ?: "") + "}" } ?: "") +
                    (if (word.notAsked) ",\"suggestion\":null" else "") +
                    (word.suggestion?.let { ",\"suggestion\":{\"w\":\"$it\",\"support\":0.5,\"count\":190,\"writes\":true}" } ?: "") + "}",
            )
            val entries = (listOf(word.text to "typed") + word.bar).joinToString(",") { """{"w":"${it.first}","kind":"${it.second}","own":false}""" }
            val yielded = word.respelled != null && (word.fix != null || word.suggestion != null)
            val willWrite = if ((word.stock || word.fix != null || yielded || word.twinBy != null) && word.bar.isNotEmpty()) 1 else -1
            // a respelling that yielded: the space writes the engine's fix or the next suggestion, not the keyboard's own correction
            val stockWrites = word.stock && !yielded && word.twinBy == null
            add("""{"e":"bar","t":TIME,"words":[$entries],"of":${word.bar.size + 1},"willWrite":$willWrite,"stock":$stockWrites,"ms":30,"shown":[1,2]}""")
            add("""{"e":"key","t":TIME,"c":32,"out":" ","x":495,"y":742,"repeat":false,"popup":false}""")
            val written = if (stockWrites) word.bar.first().first else word.twin?.takeIf { word.twinBy != null } ?: word.fix ?: word.suggestion ?: word.text
            val by = if (stockWrites) "heliboard" else if (word.twinBy != null) "twin" else if (word.fix != null) "engine"
                else if (word.suggestion != null) "suggestion" else "typed"
            add("""{"e":"word","t":TIME,"typed":"${word.text}","written":"$written","by":"$by","sep":" "}""")
            word.thenTapped?.let { tapped ->
                add("""{"e":"backspace","t":TIME,"deleted":" ","what":"letter","repeat":false}""")
                add("""{"e":"pick","t":TIME,"slot":1,"w":"$tapped","kind":"heliboard","open":false,"autoSpace":false}""")
            }
        }
        return lines
    }

    /** The replay of [linesTyped] with the words of [list], each with how common it is, as the only word list. */
    fun replayTyped(
        words: List<TypedWord>, list: Map<String, Int>, version: String = "0.13.1-recording", sentenceHas: ((Case, String) -> Boolean?)? = null,
        sentenceCount: ((Case, String) -> Int?)? = null,
    ): Replay = Replay(
        engine08(), RecordingFile.read(linesTyped(words, version).asSequence()), tr, TurkishQ.partners,
        DictWords.asker(listOf(list.keys)), null, DictWords.counter(listOf(list)), sentenceHas, sentenceCount,
    )

    // ---- a recording of 0.17.0 (design 7.23), every word invented as well -------------------------

    /**
     * One session as 0.17.0 writes it, on the made-up keyboard of 0.8.0: it started by itself
     * (`start` is `auto`) in a box that held a draft, which the field line shows as dots, with
     * the box's `imeOptions`; the cursor is put into the draft (a `cursor` line with dots) and
     * one character of it is deleted (a `backspace` line whose `deleted` is one dot); back at the
     * end a word is typed with one wrong letter, which is deleted and typed again; left alone,
     * the recording ends with `idle`. With [dotted] false it is the same session in a box that
     * held nothing: the three lines about the draft are not there.
     */
    fun lines17(dotted: Boolean = true): List<String> {
        val head = lines08.take(3)
        val session = head[0].replace("\"version\":\"0.8.0-recording\",\"versionCode\":13", "\"version\":\"0.17.0-recording\",\"versionCode\":28")
            .replace("\"app\":\"com.example.chat\"", "\"app\":\"com.example.chat\",\"start\":\"auto\"")
        check("0.17.0-recording" in session && "\"start\":\"auto\"" in session) { session }
        val keys = kotlinx.serialization.json.Json.parseToJsonElement(head[1]).let { it as kotlinx.serialization.json.JsonObject }
            .getValue("keys").let { it as kotlinx.serialization.json.JsonArray }.map { it as kotlinx.serialization.json.JsonObject }
        fun number(key: kotlinx.serialization.json.JsonObject, name: String) = (key.getValue(name) as kotlinx.serialization.json.JsonPrimitive).content.toInt()
        fun key(letter: Char) = keys.first { (it.getValue("l") as kotlinx.serialization.json.JsonPrimitive).content == letter.toString() }
        val lines = arrayListOf(session, head[1])
        lines.add("""{"e":"field","t":80,"kind":"text","inputType":147457,"imeOptions":1073741828,"before":"${if (dotted) "•••• ••••• " else ""}","after":""}""")
        if (dotted) {
            lines.add("""{"e":"cursor","t":2000,"from":11,"to":4,"selEnd":4,"before":"••••","after":" ••••• "}""")
            lines.add("""{"e":"backspace","t":2400,"deleted":"•","what":"letter","repeat":false}""")
            lines.add("""{"e":"cursor","t":3000,"from":3,"to":10,"selEnd":10,"before":"••• ••••• ","after":""}""")
        }
        var t = 100
        fun add(line: String) {
            lines.add(line.replace("TIME", (t++ * 40).toString()))
        }
        fun type(letters: String) = letters.forEach { letter ->
            val at = key(letter)
            add("""{"e":"key","t":TIME,"c":${letter.code},"out":"$letter","x":${number(at, "x") + number(at, "w") / 2},"y":${number(at, "y") + number(at, "h") / 2},"repeat":false,"popup":false}""")
        }
        type("gelf")
        add("""{"e":"backspace","t":TIME,"deleted":"f","what":"letter","repeat":false}""")
        type("di")
        add(
            """{"e":"engine","t":TIME,"typed":"geldi","fix":null,"forStart":false,"fixes":[],"source":"PACK","inPackDicts":true,"inOtherLanguage":false,""" +
                """"packSentence":false,"barSentence":true,"mayWrite":false,"stockCorrection":false,"continued":false,"offer":null,"changes":[],""" +
                """"continuedPack":false,"continuedOther":false,"asked":[],"restore":false,"name":false,"suggestion":null}""",
        )
        add("""{"e":"bar","t":TIME,"words":[{"w":"geldi","kind":"typed","own":false}],"of":1,"willWrite":-1,"stock":false,"ms":30,"shown":[],"lang":"tr"}""")
        add("""{"e":"key","t":TIME,"c":32,"out":" ","x":495,"y":742,"repeat":false,"popup":false}""")
        add("""{"e":"word","t":TIME,"typed":"geldi","written":"geldi","by":"typed","sep":" "}""")
        lines.add("""{"e":"end","t":${(t - 1) * 40 + 15 * 60 * 1000},"why":"idle"}""") // 15 minutes after the last line
        return lines
    }

    val lines17: List<String> = lines17()

    /** [lines11] as if an older keyboard had written them: its version, and no line says a name or asks about a small word. */
    fun lines11As(version: String): List<String> = lines11.map { line ->
        line.replace("0.11.0-recording", version).replace(Regex(""","name":(true|false)"""), "").replace(Regex(""",?\{"w":"[^"]*","small":(true|false)\}"""), "")
    }
}
