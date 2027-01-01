// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** A key of the keyboard on screen: what it writes and its rectangle in pixels. */
data class KeyRect(val code: Int, val label: String, val x: Int, val y: Int, val w: Int, val h: Int)

/** A word of the bar. [kind]: typed, continuation, fix, fill or heliboard. [own]: from the owner's own words or a learned stem. */
class BarWord(val word: String, val kind: String, val own: Boolean)

/** A candidate of the engine for a fix, with its score. */
class FixScore(val word: String, val score: Double)

/**
 * A string the engine asked about, and the answer it got: [other] if it is a word of another
 * enabled language. With [small] the question was another one, asked about a name of the pack
 * (since 0.11.0): is it, in small letters as it stands, a common word of another enabled language.
 * With [count] it was a third one (since 0.12.0): how common is the word in another enabled
 * language, on the lists' scale of 0 to 255; the line then holds the number and neither answer.
 */
class Asked(val word: String, val other: Boolean, val small: Boolean = false, val count: Int? = null)

/**
 * The text of each line of a recording (design 7.12): one JSON object per line, with `e` (the
 * kind) and `t` (milliseconds since the session's first line) first. The names are fixed in
 * the plan of work package R, because the reader on the PC (`suffix-engine/cli`,
 * `RecordingReader`) must agree; both sides are tested against the same made-up recording.
 *
 * Nothing of Android here. Every function returns the line without its line break.
 */
object RecordingLines {
    private inline fun line(kind: String, t: Long, fields: JsonObjectBuilder.() -> Unit): String =
        buildJsonObject {
            put("e", kind)
            put("t", t)
            fields()
        }.toString()

    fun session(
        t: Long, at: String, version: String, versionCode: Int, app: String, languages: List<String>,
        autoCorrection: Boolean, autoSpaceShare: Int, autospaceAfterPunctuation: Boolean,
        personalised: Boolean, oneHanded: Boolean, landscape: Boolean, typedWordShown: Boolean, start: String,
    ) = line("session", t) {
        put("at", at)
        put("version", version)
        put("versionCode", versionCode)
        put("app", app)
        put("start", start) // since 0.17.0: key, ring or auto (design 7.23)
        putJsonArray("languages") { languages.forEach { add(it) } }
        putJsonObject("settings") {
            put("autoCorrection", autoCorrection)
            put("autoSpaceShare", autoSpaceShare)
            put("autospaceAfterPunctuation", autospaceAfterPunctuation)
            put("personalised", personalised)
            put("oneHanded", oneHanded)
            put("landscape", landscape)
            put("typedWordShown", typedWordShown) // since 0.12.0: the strip shows the typed word in the middle
        }
    }

    /**
     * [n]: the number of this keyboard in its session, from 1. [keys]: null for a keyboard that
     * the session has written before; the line then only says that this keyboard is back.
     * Since 0.9.0 also: [lacks], the letters of the pack's language the keyboard has no key for,
     * each under the plain letter typed instead (as `PlainLetters.encode` writes them, "" if it
     * lacks none); [ownLanguage], whether the keyboard's own language is the pack's. Every line
     * says both: the same keys under another language are the same keyboard by number.
     */
    fun keyboard(
        t: Long, id: String, width: Int, height: Int, n: Int, keys: List<KeyRect>?, lacks: String, ownLanguage: Boolean,
    ) = line("keyboard", t) {
        put("id", id)
        put("width", width)
        put("height", height)
        put("n", n)
        put("lacks", lacks)
        put("ownLanguage", ownLanguage)
        if (keys != null) putJsonArray("keys") {
            keys.forEach { key ->
                add(buildJsonObject {
                    put("c", key.code)
                    put("l", key.label)
                    put("x", key.x)
                    put("y", key.y)
                    put("w", key.w)
                    put("h", key.h)
                })
            }
        }
    }

    fun field(t: Long, kind: String, inputType: Int, imeOptions: Int, before: String, after: String) = line("field", t) {
        put("kind", kind)
        put("inputType", inputType)
        put("imeOptions", imeOptions) // since 0.17.0: with inputType it tells one kind of box of an app from another
        put("before", before)
        put("after", after)
    }

    /** [x], [y]: where the finger landed; null for an event without a touch point (a popup letter). */
    fun key(t: Long, code: Int, out: String, x: Int?, y: Int?, repeat: Boolean) = line("key", t) {
        val touched = x != null && y != null
        put("c", code)
        put("out", out)
        if (touched) {
            put("x", x)
            put("y", y)
        }
        put("repeat", repeat)
        put("popup", !touched)
    }

    /** [what]: letter, selection or word. */
    fun backspace(t: Long, deleted: String, what: String, repeat: Boolean) = line("backspace", t) {
        put("deleted", deleted)
        put("what", what)
        put("repeat", repeat)
    }

    /**
     * Since 0.8.0 also: [offer], the word offered for typed letters that are a word; [changes], the
     * kinds of change of the engine's first candidate; [continuedPack] and [continuedOther], in
     * which language a suggestion continues the typed letters; [asked], the strings the engine asked
     * about that this session has not written yet. Since 0.9.0 also: [restore], the fix is the
     * typed letters with letters restored that the keyboard has no key for, and nothing else.
     * Since 0.11.0 also: [name], the fix is a name of the pack that the typed letters are read as,
     * with its capital and its mark and no letter changed; and in [asked] the questions about a
     * small word, each with `small` in place of `other`. Since 0.12.0 also in [asked] the questions
     * how common a word of another language is, each with `count`; and [changes] may hold
     * `OTHER_LANGUAGE`, for a digit read as a letter of a word of another language. Since 0.14.0
     * also: [suggestion], the first suggestion of the dictionaries that the rule for letters that
     * are no word looked at (design 7.20), with how strongly the touches speak for reading the
     * typed letters as it ([suggestionSupport], 0 if they cannot be read so), how common the lists
     * of the other languages count it ([suggestionCount], 0 to 255) and whether the space will
     * write it ([suggestionWrites]); null where the rule was not asked. [fix] and [mayWrite] stay
     * the engine's own. Since 0.20.0 also, only where there is one: [respelled], the keyboard's own
     * correction ([stockCorrection]) where it changes no letter, only capitals or a mark, and so does
     * not hold the engine's fix or the next suggestion back (design 7.26); [suggestion] is then the
     * one behind it. The word itself: where it yielded, no other line says what it was. Since 0.21.0
     * also, only where there is one: [short], the word the rule for short words writes (design 7.27).
     * Since 0.21.2 likewise [swapped], the word the rule for swapped letters writes (design 7.29).
     * Since 0.23.0 also, only where there is one: [twin], the twin with a Swedish `å` or `ä` that the bar
     * shows for the typed letters (design 7.31), as `{"w": the word}`; with [twinBy] where the space will
     * write it: `read` in a sentence read as Swedish, `before` behind a clearly Swedish word alone.
     * Since 0.25.0 also `corrector` (design 7.34): the letters are a word nowhere, the keyboard's own
     * correction (named by [respelled]) was one of their spellings with `å` or `ä`, and the rule chose
     * this other one in its place. Where the rule chose the correction's own word the field names the
     * other spelling, shown and not written, without a `by`.
     */
    fun engine(
        t: Long, typed: String, fix: String?, forStart: Boolean, fixes: List<FixScore>, source: String,
        inPackDicts: Boolean, inOtherLanguage: Boolean, packSentence: Boolean, barSentence: Boolean,
        mayWrite: Boolean, stockCorrection: Boolean, continued: Boolean,
        offer: String?, changes: List<String>, continuedPack: Boolean, continuedOther: Boolean, asked: List<Asked>,
        restore: Boolean, name: Boolean,
        suggestion: String? = null, suggestionSupport: Double = 0.0, suggestionCount: Int = 0, suggestionWrites: Boolean = false,
        respelled: String? = null, short: String? = null, swapped: String? = null, twin: String? = null, twinBy: String? = null,
    ) = line("engine", t) {
        put("typed", typed)
        put("fix", fix?.let { JsonPrimitive(it) } ?: JsonNull)
        put("forStart", forStart)
        putJsonArray("fixes") {
            fixes.forEach { candidate ->
                add(buildJsonObject {
                    put("w", candidate.word)
                    put("score", candidate.score)
                })
            }
        }
        put("source", source)
        put("inPackDicts", inPackDicts)
        put("inOtherLanguage", inOtherLanguage)
        put("packSentence", packSentence)
        put("barSentence", barSentence)
        put("mayWrite", mayWrite)
        put("stockCorrection", stockCorrection)
        put("continued", continued)
        put("offer", offer?.let { JsonPrimitive(it) } ?: JsonNull)
        putJsonArray("changes") { changes.forEach { add(it) } }
        put("continuedPack", continuedPack)
        put("continuedOther", continuedOther)
        putJsonArray("asked") {
            asked.forEach { question ->
                add(buildJsonObject {
                    put("w", question.word)
                    if (question.count != null) put("count", question.count)
                    else put(if (question.small) "small" else "other", question.other)
                })
            }
        }
        put("restore", restore)
        put("name", name)
        if (respelled != null) put("respelled", respelled)
        if (short != null) put("short", short)
        if (swapped != null) put("swapped", swapped)
        if (twin != null) put("twin", buildJsonObject {
            put("w", twin)
            if (twinBy != null) put("by", twinBy)
        })
        put("suggestion", if (suggestion == null) JsonNull else buildJsonObject {
            put("w", suggestion)
            put("support", suggestionSupport)
            put("count", suggestionCount)
            put("writes", suggestionWrites)
        })
    }

    /** [willWrite]: the index of the word the space would write, or -1. [stock]: that word is HeliBoard's own correction. */
    /**
     * [words]: the first words of the bar's list; [of]: how many words the list had. Since 0.12.0
     * also [shown]: which of [words], by their place from 0, the strip shows. Since 0.15.0 also
     * [lang]: the language the bar went by, the pack's or HeliBoard's current one.
     */
    fun bar(t: Long, words: List<BarWord>, of: Int, willWrite: Int, stock: Boolean, ms: Long, shown: List<Int>, lang: String) = line("bar", t) {
        putJsonArray("words") {
            words.forEach { word ->
                add(buildJsonObject {
                    put("w", word.word)
                    put("kind", word.kind)
                    put("own", word.own)
                })
            }
        }
        put("of", of)
        put("willWrite", willWrite)
        put("stock", stock)
        put("ms", ms)
        putJsonArray("shown") { shown.forEach { add(it) } }
        put("lang", lang)
    }

    fun pick(t: Long, slot: Int, word: String, kind: String, open: Boolean, autoSpace: Boolean) = line("pick", t) {
        put("slot", slot)
        put("w", word)
        put("kind", kind)
        put("open", open)
        put("autoSpace", autoSpace)
    }

    /**
     * [by]: see [decidedBy]. Since 0.16.0, on a keyboard with several languages (design 7.22):
     * [lang], the language the sentence was read as while the word was typed, before the word
     * itself was counted, and [numbers], the number of every language at that moment.
     */
    fun word(t: Long, typed: String, written: String, by: String, sep: String, lang: String? = null, numbers: String? = null) = line("word", t) {
        put("typed", typed)
        put("written", written)
        put("by", by)
        put("sep", sep)
        if (lang != null) put("lang", lang)
        if (numbers != null) put("numbers", numbers)
    }

    /** [what]: fix or autospace. */
    fun undo(t: Long, what: String, back: String) = line("undo", t) {
        put("what", what)
        put("back", back)
    }

    /**
     * What the keyboard did with a space next to a mark, behind the line of the key (design 7.15).
     * [what]: written (a space behind the mark), moved (the space in front of the cursor now stands
     * behind the key's mark), taken (the space in front of the cursor is gone), kept (a typed space
     * wrote nothing: the keyboard's space was there).
     */
    fun space(t: Long, what: String) = line("space", t) {
        put("what", what)
    }

    fun cursor(t: Long, from: Int, to: Int, selEnd: Int, before: String, after: String) = line("cursor", t) {
        put("from", from)
        put("to", to)
        put("selEnd", selEnd)
        put("before", before)
        put("after", after)
    }

    /** [kind]: paste, clipboard, slide, voice or text. [len]: null if not known. [word]: for slide and text only. */
    fun other(t: Long, kind: String, len: Int?, word: String?) = line("other", t) {
        put("kind", kind)
        if (len != null) put("len", len)
        if (word != null) put("w", word)
    }

    /** [which]: emoji or clipboard. */
    fun view(t: Long, which: String, open: Boolean) = line("view", t) {
        put("which", which)
        put("open", open)
    }

    /** [what]: learn, unlearn, forget or spaceWrong. */
    fun table(t: Long, what: String, word: String) = line("table", t) {
        put("what", what)
        put("w", word)
    }

    fun end(t: Long, why: String) = line("end", t) {
        put("why", why)
    }

    /**
     * Who decided what was written for the typed letters: a tapped slot (`pick`), nobody
     * (`typed`), the engine's fix (`engine`; [engineFix] is the fix of the last answer that the
     * space was allowed to write), the capital-letter rule of package 4 (`capital`), or else
     * HeliBoard's own correction (`heliboard`). Since 0.14.0 also the rule for letters that are no
     * word (`suggestion`; [suggestionFix] is the first suggestion of the dictionaries that the
     * last answer let the space write, design 7.20). Since 0.21.0 also the rule for short words
     * (`short`; [shortFix] is the word the last answer let the space write, design 7.27). Since
     * 0.21.2 also the rule for swapped letters (`swapped`, [swappedFix], design 7.29). Since
     * 0.23.0 also the rule for a Swedish `å` or `ä` typed as a plain `a` (`twin`; [twinFix] is the
     * twin the last answer let the space write, design 7.31): it is asked before every other rule.
     * Since 0.25.0 `twin` also names a spelling chosen in the place of the keyboard's own correction
     * (design 7.34), which is asked behind the other rules; the engine's line tells the two apart.
     */
    fun decidedBy(
        typed: String, written: String, picked: Boolean, engineFix: String?, suggestionFix: String? = null, shortFix: String? = null,
        swappedFix: String? = null, twinFix: String? = null,
    ): String = when {
        picked -> "pick"
        written == typed -> "typed"
        written == twinFix -> "twin"
        written == suggestionFix -> "suggestion"
        written == shortFix -> "short"
        written == swappedFix -> "swapped"
        written == engineFix -> "engine"
        onlyTheFirstCapitalDiffers(typed, written) -> "capital"
        else -> "heliboard"
    }

    private fun onlyTheFirstCapitalDiffers(typed: String, written: String): Boolean {
        if (typed.isEmpty() || written.isEmpty()) return false
        val typedFirst = typed.codePointAt(0)
        val writtenFirst = written.codePointAt(0)
        return typed.substring(Character.charCount(typedFirst)) == written.substring(Character.charCount(writtenFirst))
            && sameLetter(typedFirst) == sameLetter(writtenFirst)
    }

    /** i, ı, I and İ count as one letter here: which capital belongs to an `i` is what package 4 decides. */
    private fun sameLetter(codePoint: Int): Int = when (codePoint) {
        'ı'.code, 'I'.code, 'İ'.code -> 'i'.code
        else -> Character.toLowerCase(codePoint)
    }
}
