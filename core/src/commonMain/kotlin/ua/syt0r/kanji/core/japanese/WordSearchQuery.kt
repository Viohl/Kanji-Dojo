package ua.syt0r.kanji.core.japanese

private const val FIRST_HIRAGANA = 'ぁ'
private const val LAST_HIRAGANA = 'ゖ'
private const val HIRAGANA_TO_KATAKANA_OFFSET = 0x60

fun String.hiraganaToKatakanaText(): String = buildString(length) {
    this@hiraganaToKatakanaText.forEach { char ->
        append(
            if (char in FIRST_HIRAGANA..LAST_HIRAGANA) (char.code + HIRAGANA_TO_KATAKANA_OFFSET).toChar()
            else char
        )
    }
}

/**
 * What the single search field's text is looked up as. An empty part is not searched for.
 *
 * @param written the text as typed, for words written exactly so, and as the start of one
 * @param kana the text as hiragana: kana as typed (katakana turned into hiragana), or romaji converted
 * @param meaning the text as typed, for English meanings: only when it is Latin letters
 * @param containedInWritten whether to also match words with [written] anywhere in them; only for
 * text with a kanji, which is not otherwise found in the middle of compounds
 */
data class WordSearchQuery(
    val written: String,
    val kana: String,
    val meaning: String,
    val containedInWritten: Boolean
) {
    val isEmpty: Boolean get() = written.isEmpty()
}

private fun Char.isLatinLetter() = this in 'a'..'z' || this in 'A'..'Z'

private fun Char.isKanaChar() = this in 'ぁ'..'ゖ' || this in 'ァ'..'ヶ' || this == 'ー'

/**
 * Reads the text of the search field:
 * - kanji or a mix: looked up as written, by prefix, and (for kanji) inside words;
 * - kana: as written, as a reading (hiragana or katakana alike), by prefix;
 * - romaji: converted to kana for the reading lookups, and as typed for English meanings
 *   ("dou" finds どう words and words meaning "dou...");
 * - other Latin text such as "water": English meanings only.
 */
fun parseWordSearchQuery(input: String): WordSearchQuery {
    val text = input.trim().replace(Regex("\\s+"), " ")
    if (text.isEmpty()) return WordSearchQuery("", "", "", false)

    val isLatin = text.all { it.isLatinLetter() || it == ' ' || it == '-' || it == '\'' }
    if (isLatin) {
        val converted = romajiToHiragana(text.replace(" ", "").lowercase(), isFinal = true)
        val isKana = converted.isNotEmpty() && converted.all { it in 'ぁ'..'ゖ' || it == 'ー' }
        return WordSearchQuery(
            written = text,
            kana = if (isKana) converted else "",
            meaning = text,
            containedInWritten = false
        )
    }

    val isKana = text.all { it.isKanaChar() }
    return WordSearchQuery(
        written = text,
        kana = if (isKana) text.katakanaToHiraganaText() else "",
        meaning = "",
        containedInWritten = !isKana && text.any { it.isKanji() }
    )
}
