package ua.syt0r.kanji.core

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.DetailedVocabReading
import ua.syt0r.kanji.core.app_data.data.VocabReadingInfo

/** One way the dictionary writes and reads a word. */
data class WordReadingOption(
    val kanjiReading: String?,
    val kanaReading: String
)

/**
 * The readings a word can have, in dictionary order. Forms the dictionary only keeps so a search
 * finds the word are left out: they aren't ways to write it.
 */
class WordReadingOptionsLoader(
    private val appDataRepository: AppDataRepository
) {

    /** [current] is always among them, even if the dictionary lists it as search only. */
    suspend fun load(wordId: Long?, current: WordReadingOption? = null): List<WordReadingOption> {
        if (wordId == null) return emptyList()
        val word = appDataRepository.getDetailedWord(wordId) ?: return emptyList()
        val options = word.senseList
            .flatMap { it.readings }
            .filterNot { it.isSearchOnly() }
            .map { WordReadingOption(it.kanji, it.kana) }
            .distinct()
        return if (current == null || current in options) options else listOf(current) + options
    }

    private fun DetailedVocabReading.isSearchOnly(): Boolean =
        VocabReadingInfo.SearchOnlyKanaForm in info || VocabReadingInfo.SearchOnlyKanjiForm in info

}
