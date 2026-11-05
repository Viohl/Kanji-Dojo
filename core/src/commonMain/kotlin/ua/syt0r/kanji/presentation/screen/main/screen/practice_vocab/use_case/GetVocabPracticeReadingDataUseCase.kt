package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.app_data.data.formattedVocabReading
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.app_data.data.withEncodedText
import ua.syt0r.kanji.core.toInfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor

interface GetVocabPracticeReadingDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData
}

class DefaultGetVocabPracticeReadingDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
) : GetVocabPracticeReadingDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
    ): VocabPracticeItemData {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)

        // There's no kanji to ask the reading of, so these are meaning recall: the word in kana,
        // with the meaning hidden until revealed. Same card and scheduling, shown as a flashcard.
        if (card.kanjiReading == null) {
            val reading = card.kanaReading.toFurigana()
            return VocabPracticeItemData.Flashcard(
                reading = reading,
                hiddenReading = reading,
                meaning = card.meaning,
                exampleSentence = null,
                showMeaningInFront = false,
                vocabReference = card.toInfoScreenData()
            )
        }

        val revealedReading: FuriganaString
        val hiddenReading: FuriganaString

        val question: String
        val testedPart: String?
        val correctAnswer: String

        when {
            card.furigana != null -> {
                revealedReading = card.furigana
                val testCompound = revealedReading.compounds
                    .filter { it.annotation != null }
                    .random()
                question = testCompound.text
                testedPart = testCompound.text
                correctAnswer = testCompound.annotation!!
                hiddenReading = revealedReading.withEncodedText(correctAnswer)
            }

            else -> {
                revealedReading = formattedVocabReading(card.kanaReading, card.kanjiReading)
                hiddenReading = buildFuriganaString { append(card.kanjiReading) }
                question = card.kanaReading
                testedPart = card.kanjiReading
                correctAnswer = card.kanaReading
            }
        }

        val answers = listOf(correctAnswer)
            .plus(getSimilarKanjiReadings(correctAnswer))
            .distinct()
            .take(ANSWERS_COUNT)
            .shuffled()

        return VocabPracticeItemData.Reading(
            question = question,
            testedPart = testedPart,
            revealedReading = revealedReading,
            hiddenReading = hiddenReading,
            meaning = card.meaning,
            answers = answers,
            correctAnswer = correctAnswer,
            showMeaning = descriptor.showMeaning,
            vocabReference = card.toInfoScreenData()
        )
    }

    private suspend fun getSimilarKanjiReadings(text: String): List<String> {
        val readings = mutableListOf<String>()
        readings.addAll(
            appDataRepository.getCharacterReadingsOfLength(text.length, ANSWERS_COUNT)
        )
        if (text.length > 1)
            readings.addAll(
                appDataRepository.getCharacterReadingsOfLength(text.length - 1, ANSWERS_COUNT)
            )
        return readings.shuffled()
    }

    companion object {
        private const val ANSWERS_COUNT = 8
    }

}