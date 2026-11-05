package ua.syt0r.kanji.core.claude_sets

import ua.syt0r.kanji.core.WordReadingOption
import ua.syt0r.kanji.core.WordReadingOptionsLoader
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository

/** A word Claude suggests, looked up in the dictionary. */
data class ResolvedSuggestedWord(
    val source: ClaudeSuggestedWord,
    val wordId: Long?,
    /** Null when there is no way to tell how to read it, so it can't become a card. */
    val reading: WordReadingOption?,
    /** What to show: Claude's meaning if it gave one. */
    val displayMeaning: String?,
    /** What a card gets: the dictionary's, falling back to Claude's. */
    val cardMeaning: String?,
    /** The readings to choose from when there are several. */
    val options: List<WordReadingOption>,
    val isInDeck: Boolean
) {
    val canAdd: Boolean get() = reading != null
}

class SuggestedWordResolver(
    private val appDataRepository: AppDataRepository,
    private val vocabPracticeRepository: VocabPracticeRepository
) {

    suspend fun resolve(word: ClaudeSuggestedWord): ResolvedSuggestedWord {
        val separatorIndex = word.key.indexOf('|')
        val keyWordId = if (separatorIndex == -1) word.key.toLongOrNull() else null
        val keyKanji = if (separatorIndex == -1) null
        else word.key.substring(0, separatorIndex).takeIf { it.isNotEmpty() }
        val keyKana = if (separatorIndex == -1) null else word.key.substring(separatorIndex + 1)

        val kana = word.kana?.takeIf { it.isNotBlank() } ?: keyKana
        val kanji = (word.written?.takeIf { it.isNotBlank() } ?: keyKanji)?.takeIf { it != kana }

        val dictionaryWord: JapaneseWord? = runCatching {
            when {
                keyWordId != null -> {
                    // The reading Claude names, if the dictionary has it for this word
                    (if (kana != null) appDataRepository.getWord(keyWordId, kanji, kana) else null)
                        ?: appDataRepository.findWords(keyWordId, null, null).firstOrNull()
                }

                kana != null -> appDataRepository.findWords(null, kanji, kana).firstOrNull()
                else -> null
            }
        }.getOrNull()

        val reading = dictionaryWord?.reading
            ?.let { WordReadingOption(it.kanjiReading, it.kanaReading) }
            ?: kana?.let { WordReadingOption(kanji, it) }
        val wordId = dictionaryWord?.id

        val options = if (wordId == null) emptyList() else {
            runCatching { WordReadingOptionsLoader(appDataRepository).load(wordId, reading) }
                .getOrDefault(emptyList())
        }
        val isInDeck = reading != null && runCatching {
            vocabPracticeRepository.getDecksContainingWord(reading.kanjiReading, reading.kanaReading)
        }.getOrDefault(emptyList()).isNotEmpty()

        val claudeMeaning = word.meaning?.takeIf { it.isNotBlank() }
        val dictionaryMeaning = dictionaryWord?.combinedGlossary()?.takeIf { it.isNotBlank() }
        return ResolvedSuggestedWord(
            source = word,
            wordId = wordId,
            reading = reading,
            displayMeaning = claudeMeaning ?: dictionaryMeaning,
            cardMeaning = dictionaryMeaning ?: claudeMeaning,
            options = options,
            isInDeck = isInDeck
        )
    }

    /** The card for [word] with [chosen] reading; another reading takes the dictionary's meaning. */
    suspend fun createCardData(word: ResolvedSuggestedWord, chosen: WordReadingOption): VocabCardData {
        val meaning = if (chosen == word.reading || word.wordId == null) word.cardMeaning else {
            runCatching {
                appDataRepository.getWord(word.wordId, chosen.kanjiReading, chosen.kanaReading)
                    ?.combinedGlossary()
            }.getOrNull() ?: word.cardMeaning
        }
        return VocabCardData(
            kanjiReading = chosen.kanjiReading,
            kanaReading = chosen.kanaReading,
            meaning = meaning,
            dictionaryId = word.wordId
        )
    }

}
