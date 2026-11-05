package ua.syt0r.kanji.core.notes

import ua.syt0r.kanji.core.japanese.isKanji

sealed interface NoteSegment {
    data class Plain(val text: String) : NoteSegment

    /** A kanji outside any word link. */
    data class Kanji(val character: String) : NoteSegment

    /** `[[text]]`, shown without its brackets. */
    data class WordLink(val text: String) : NoteSegment
}

private val wordLinkRegex = Regex("""\[\[([^\[\]\n]+)]]""")

/** Splits a note into what's shown as it is and what can be tapped. Anything else stays literal. */
fun parseNoteSegments(text: String): List<NoteSegment> {
    val segments = mutableListOf<NoteSegment>()
    var position = 0

    fun addOutsideLinks(part: String) {
        val plain = StringBuilder()
        part.forEach { char ->
            if (char.isKanji()) {
                if (plain.isNotEmpty()) segments += NoteSegment.Plain(plain.toString())
                plain.clear()
                segments += NoteSegment.Kanji(char.toString())
            } else {
                plain.append(char)
            }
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
