package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.japanese.splitToCharacters
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabWordKanji

/** The kanji of a word, each with its radicals, for showing once the card is answered. */
class VocabWordKanjiLoader(
    private val appDataRepository: AppDataRepository
) {

    suspend fun load(kanjiReading: String?): List<VocabWordKanji> {
        return kanjiReading.orEmpty()
            .splitToCharacters()
            .filter { it.length == 1 && it[0].isKanji() }
            .distinct()
            .map { character ->
                VocabWordKanji(
                    character = character,
                    radicals = appDataRepository.getRadicalsInCharacter(character)
                        .map { it.radical }
                        .distinct()
                )
            }
    }

}
