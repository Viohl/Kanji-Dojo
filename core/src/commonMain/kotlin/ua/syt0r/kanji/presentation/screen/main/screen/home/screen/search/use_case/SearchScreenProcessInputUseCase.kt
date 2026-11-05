package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.use_case

import androidx.compose.runtime.mutableStateOf
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.japanese.isKana
import ua.syt0r.kanji.core.japanese.parseWordSearchQuery
import ua.syt0r.kanji.presentation.common.PaginatableJapaneseWordList
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.SearchScreenContract

class SearchScreenProcessInputUseCase(
    private val appDataRepository: AppDataRepository
) : SearchScreenContract.ProcessInputUseCase {

    private companion object {
        const val KANJI_BY_READING_LIMIT = 30
    }

    override suspend fun process(
        input: String
    ): SearchScreenContract.ScreenState {

        val knownCharacters = input.mapNotNull {
            val charString = it.toString()
            val areStrokesAvailable = appDataRepository.getStrokes(charString).isNotEmpty()

            val isKnown = areStrokesAvailable && when {
                it.isKana() -> true
                else -> appDataRepository.getReadings(charString).isNotEmpty()
            }

            if (isKnown) charString else null
        }


        // Kanji, kana, romaji and English in one field; see parseWordSearchQuery
        val query = parseWordSearchQuery(input)
        val wordsCount = appDataRepository.getSearchWordsCount(query)
        val words = appDataRepository.searchWords(
            query = query,
            offset = 0,
            limit = SearchScreenContract.InitialWordsCount
        )

        // Then the kanji read this way, the most common first: どう finds 同, 動, 道
        val kanjiByReading = if (query.kana.isEmpty()) emptyList() else
            appDataRepository.searchKanjiByReading(query.kana, KANJI_BY_READING_LIMIT)

        return SearchScreenContract.ScreenState(
            isLoading = false,
            characters = (knownCharacters + kanjiByReading).distinct(),
            words = mutableStateOf(PaginatableJapaneseWordList(wordsCount, words)),
            query = input
        )
    }

}