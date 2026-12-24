package ua.syt0r.kanji.core.japanese

import ua.syt0r.kanji.core.app_data.data.FuriganaString

/**
 * The characters of a search result (its text without furigana) that [query] matched: the text as
 * typed, else the part of the word read that way, else the English meaning. Null when none is seen,
 * as when another sense or spelling of the word matched.
 */
fun FuriganaString.searchHighlight(query: WordSearchQuery): IntRange? {
    val text = compounds.joinToString("") { it.text }

    fun rangeOf(start: Int, length: Int): IntRange? =
        (start until start + length).takeIf { start >= 0 && length > 0 }

    if (query.meaning.isEmpty()) {
        rangeOf(text.indexOf(query.written), query.written.length)?.let { return it }
    }

    if (query.kana.isNotEmpty()) {
        // Each spoken character with the characters of the text it belongs to
        val spoken = StringBuilder()
        val owners = mutableListOf<IntRange>()
        var start = 0
        compounds.forEach { compound ->
            val annotation = compound.annotation
            if (annotation.isNullOrEmpty()) {
                spoken.append(compound.text)
                compound.text.indices.forEach { owners += (start + it)..(start + it) }
            } else {
                spoken.append(annotation)
                repeat(annotation.length) { owners += start until start + compound.text.length }
            }
            start += compound.text.length
        }
        val found = spoken.toString().katakanaToHiraganaText().indexOf(query.kana)
        if (found >= 0) return owners[found].first..owners[found + query.kana.length - 1].last
    }

    if (query.meaning.isNotEmpty()) {
        var found = text.indexOf(query.meaning, ignoreCase = true)
        while (found >= 0) {
            // Only from the start of a word, as the search has it
            if (found == 0 || !text[found - 1].isLetter()) return rangeOf(found, query.meaning.length)
            found = text.indexOf(query.meaning, startIndex = found + 1, ignoreCase = true)
        }
    }
    return null
}
