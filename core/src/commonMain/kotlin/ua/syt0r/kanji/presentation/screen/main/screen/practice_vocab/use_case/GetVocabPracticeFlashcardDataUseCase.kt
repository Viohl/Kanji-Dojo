package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.ResolvedVocabCard
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.Sentence
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.formattedVocabReading
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.app_data.data.withEmptyFurigana
import ua.syt0r.kanji.core.toInfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabExampleSentence
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor

interface GetVocabPracticeFlashcardDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard
}

class DefaultGetVocabPracticeFlashcardDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository
) : GetVocabPracticeFlashcardDataUseCase {

    override suspend fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)
        val revealedReading = card.run {
            formattedVocabReading(kanaReading, kanjiReading, furigana)
        }
        val hiddenReading = card.furigana?.withEmptyFurigana()
            ?: card.kanjiReading?.toFurigana()
            ?: card.kanaReading.toFurigana()

        val sentence = findExampleSentence(card)

        return VocabPracticeItemData.Flashcard(
            reading = revealedReading,
            hiddenReading = hiddenReading,
            meaning = card.meaning,
            exampleSentence = sentence?.let {
                VocabExampleSentence(
                    text = it.value,
                    it.furigana,
                    translation = it.translation
                )
            },
            showMeaningInFront = descriptor.translationInFont,
            vocabReference = card.toInfoScreenData()
        )
    }

    /**
     * Sentences the dictionary links to the word come first, as they use the word in that sense.
     * Plain text search is only a fallback, and not for very short kana, which would match
     * pieces of unrelated words. The pick is random among the best few so the same sentence
     * doesn't come up every time.
     */
    private suspend fun findExampleSentence(card: ResolvedVocabCard): Sentence? {
        val text = card.kanjiReading ?: card.kanaReading
        val curated = appDataRepository.getExampleSentences(
            text = text,
            entryId = card.dictionaryId,
            limit = SENTENCE_CANDIDATES
        )
        if (curated.isNotEmpty()) return curated.random()

        if (card.kanjiReading == null && text.length < MIN_FALLBACK_KANA_LENGTH) return null
        return appDataRepository.getSentencesWithText(
            text = text,
            limit = SENTENCE_CANDIDATES
        ).randomOrNull()
    }

    companion object {
        private const val SENTENCE_CANDIDATES = 5
        private const val MIN_FALLBACK_KANA_LENGTH = 3
    }

}
