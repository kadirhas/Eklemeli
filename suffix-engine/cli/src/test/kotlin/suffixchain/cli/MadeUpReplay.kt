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
        val words = listOf(word("yapıyor", 250), word("kalın", 2000), word("kalım", 100), word("geldi", 5000), word("feldispat", 20))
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

    /** [lines11] as if an older keyboard had written them: its version, and no line says a name or asks about a small word. */
    fun lines11As(version: String): List<String> = lines11.map { line ->
        line.replace("0.11.0-recording", version).replace(Regex(""","name":(true|false)"""), "").replace(Regex(""",?\{"w":"[^"]*","small":(true|false)\}"""), "")
    }
}
