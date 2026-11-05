package ua.syt0r.kanji.core.notes

import ua.syt0r.kanji.core.japanese.isKanji

sealed interface NoteSegment {
    data class Plain(val text: String) : NoteSegment

    /** A kanji outside any word link. */
    data class Kanji(val character: String) : NoteSegment

    /** `[[text]]`, shown without its brackets. */
    data class WordLink(val text: String) : NoteSegment
}

/** `isKanji` covers the main block only; notes can also hold the rarer ones. */
private fun isNoteKanji(char: Char): Boolean {
    return char.isKanji() || char in '\u3400'..'\u4DBF' || char in '\uF900'..'\uFAFF'
}

/** The supplementary ideographic planes, U+20000 to U+3FFFF. */
private fun isSupplementaryKanji(pair: String): Boolean {
    val codePoint = 0x10000 + ((pair[0].code - 0xD800) shl 10) + (pair[1].code - 0xDC00)
    return codePoint in 0x20000..0x3FFFF
}

private val wordLinkRegex = Regex("""\[\[([^\[\]\n]+)]]""")

/** Splits a note into what's shown as it is and what can be tapped. Anything else stays literal. */
fun parseNoteSegments(text: String): List<NoteSegment> {
    val segments = mutableListOf<NoteSegment>()
    var position = 0

    fun addOutsideLinks(part: String) {
        val plain = StringBuilder()
        var index = 0
        while (index < part.length) {
            val char = part[index]
            val isPair = char.isHighSurrogate() && part.getOrNull(index + 1)?.isLowSurrogate() == true
            val character = if (isPair) part.substring(index, index + 2) else char.toString()
            if (isPair && isSupplementaryKanji(character) || !isPair && isNoteKanji(char)) {
                if (plain.isNotEmpty()) segments += NoteSegment.Plain(plain.toString())
                plain.clear()
                segments += NoteSegment.Kanji(character)
            } else {
                plain.append(character)
            }
            index += character.length
        }
        if (plain.isNotEmpty()) segments += NoteSegment.Plain(plain.toString())
    }

    wordLinkRegex.findAll(text).forEach { match ->
        val linkText = match.groupValues[1].trim()
        if (linkText.isEmpty()) return@forEach
        addOutsideLinks(text.substring(position, match.range.first))
        segments += NoteSegment.WordLink(linkText)
        position = match.range.last + 1
    }
    addOutsideLinks(text.substring(position))

    return segments
}
