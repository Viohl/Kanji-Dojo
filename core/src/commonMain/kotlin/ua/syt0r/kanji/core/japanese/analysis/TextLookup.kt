package ua.syt0r.kanji.core.japanese.analysis

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.isKana
import ua.syt0r.kanji.core.japanese.isKanji

/** Where text handed over by another app should open. */
sealed interface TextLookupTarget {

    /** Nothing Japanese to look up. */
    data object NoJapanese : TextLookupTarget

    data class Kanji(val character: String) : TextLookupTarget

    /** The whole text is one dictionary word, written or read exactly so. */
    data class Word(val word: JapaneseWord) : TextLookupTarget

    /** Anything longer, for the analysis screen. */
    data class Text(val text: String) : TextLookupTarget

}

/**
 * [maxTextLength] caps longer text, which travels to the analysis screen as a navigation argument
 * and is saved with its state; the screen analyses no more than that anyway.
 */
class TextLookupResolver(
    private val appDataRepository: AppDataRepository,
    private val maxTextLength: Int = 2000
) {

    suspend fun resolve(input: String): TextLookupTarget {
        val text = input.trim()
        if (text.none { it.isKana() || it.isKanji() || it == '々' }) return TextLookupTarget.NoJapanese
        if (text.length == 1 && text.first().isKanji()) return TextLookupTarget.Kanji(text)
        val word = findExactWord(text)
        return if (word != null) TextLookupTarget.Word(word) else TextLookupTarget.Text(text.take(maxTextLength))
    }

    /** A word whose written form or reading is exactly [text]; the first entry if there are several. */
    private suspend fun findExactWord(text: String): JapaneseWord? {
        // Whitespace inside means several words, never one dictionary entry
        if (text.any { it.isWhitespace() }) return null
        return runCatching {
            appDataRepository.findWords(null, text, null).firstOrNull()
                ?: appDataRepository.findWords(null, null, text).firstOrNull()
        }.getOrNull()
    }

}
