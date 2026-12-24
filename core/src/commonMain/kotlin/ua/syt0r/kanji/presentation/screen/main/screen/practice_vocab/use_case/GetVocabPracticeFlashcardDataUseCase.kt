package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.kanji_parts.KanjiPartsSource
import ua.syt0r.kanji.core.app_data.data.formattedVocabReading
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.app_data.data.withEmptyFurigana
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.analysis.UnavailableJapaneseTokenizer
import ua.syt0r.kanji.core.toInfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor

interface GetVocabPracticeFlashcardDataUseCase {
    suspend operator fun invoke(
        descriptor: VocabPracticeQueueItemDescriptor.Flashcard
    ): VocabPracticeItemData.Flashcard
}

class DefaultGetVocabPracticeFlashcardDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val appDataRepository: AppDataRepository,
    private val tokenizer: JapaneseTokenizer = UnavailableJapaneseTokenizer(),
    private val exampleSentenceFinder: VocabExampleSentenceFinder =
        VocabExampleSentenceFinder(appDataRepository, tokenizer),
    private val kanjiLoader: VocabWordKanjiLoader =
        VocabWordKanjiLoader(KanjiPartsSource.fromDictionary(appDataRepository)),
    private val displayLoader: OnReadingDisplayLoader = OnReadingDisplayLoader.AsStored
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

        return VocabPracticeItemData.Flashcard(
            reading = revealedReading,
            hiddenReading = hiddenReading,
            meaning = card.meaning,
            exampleSentence = exampleSentenceFinder.find(card),
            speechText = card.kanaReading,
            kanji = kanjiLoader.load(card.kanjiReading),
            front = descriptor.front,
            back = descriptor.back,
            vocabReference = card.toInfoScreenData(),
            display = displayLoader.load(revealedReading)
        )
    }

}
