package ua.syt0r.kanji.core.vocab_quiz

import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository

private fun JapaneseWord.toQuizWord() = QuizWord(
    entryId = id,
    kanjiReading = reading.kanjiReading,
    kanaReading = reading.kanaReading,
    glosses = glossary,
    partOfSpeech = partOfSpeechList
)

/** Radical forms that are written differently as kanji of their own. */
private val RADICAL_VARIANTS = mapOf("飠" to "食", "釒" to "金", "糹" to "糸", "訁" to "言", "罒" to "網")

class AppDataQuizDictionary(
    private val appDataRepository: AppDataRepository
) : QuizDictionary {

    override suspend fun wordsContaining(kanji: String, limit: Int): List<QuizWord> =
        appDataRepository.getWordsWithText(kanji, 0, limit).map { it.toQuizWord() }

    override suspend fun componentKanji(kanji: String): List<String> =
        appDataRepository.getRadicalsInCharacter(kanji)
            .map { RADICAL_VARIANTS[it.radical] ?: it.radical }
            .filter { it.length == 1 && it[0].isKanji() && it != kanji }
            .distinct()

    override suspend fun kanjiSharingComponents(kanji: String, limit: Int): List<String> =
        appDataRepository.getKanjiSharingRadicals(kanji, limit)

    override suspend fun wordsReadAs(kana: String, limit: Int): List<QuizWord> =
        appDataRepository.getWordsReadAs(kana, limit).map { it.toQuizWord() }

    override suspend fun randomWordsWithPartOfSpeech(partOfSpeech: List<String>, limit: Int): List<QuizWord> =
        appDataRepository.getRandomWordsWithPartOfSpeech(partOfSpeech, limit).map { it.toQuizWord() }

    override suspend fun writtenFormsOf(entryId: Long): Set<String> =
        appDataRepository.getDetailedWord(entryId)
            ?.senseList.orEmpty()
            .flatMap { sense -> sense.readings.mapNotNull { it.kanji } }
            .toSet()

    override suspend fun allGlossesOf(entryId: Long): List<String> =
        appDataRepository.getDetailedWord(entryId)
            ?.senseList.orEmpty()
            .flatMap { it.glossary }
}

class DeckQuizUserWords(
    private val vocabCardResolver: VocabCardResolver,
    private val reviewHistoryRepository: ReviewHistoryRepository
) : QuizUserWords {

    override suspend fun deckWords(withPartOfSpeech: Boolean, limit: Int): List<QuizWord> {
        val cards = vocabCardResolver.cardsCache.await().values.shuffled()
        // One of a word's cards is enough
        val distinct = cards.distinctBy { it.data.dictionaryId ?: it.cardId }
        return distinct.take(limit).mapNotNull { card ->
            runCatching { vocabCardResolver.resolveUserCard(card.cardId) }.getOrNull()?.let {
                QuizWord(
                    entryId = it.dictionaryId,
                    kanjiReading = it.kanjiReading,
                    kanaReading = it.kanaReading,
                    glosses = it.glosses,
                    partOfSpeech = if (withPartOfSpeech) it.pos else emptyList()
                )
            }
        }
    }

    override suspend fun wrongMeaningsFor(cardId: Long): List<String> =
        wrongAnswers(cardId, SrsPracticeType.VocabMeaningQuiz)

    override suspend fun wrongWrittenFormsFor(cardId: Long): List<String> =
        wrongAnswers(cardId, SrsPracticeType.VocabReverseQuiz)

    private suspend fun wrongAnswers(cardId: Long, type: SrsPracticeType): List<String> =
        reviewHistoryRepository.getWrongAnswers(cardId.toString(), type.value)
            .map { it.chosenAnswer }
            .filter { it.isNotBlank() }
            .distinct()
}
