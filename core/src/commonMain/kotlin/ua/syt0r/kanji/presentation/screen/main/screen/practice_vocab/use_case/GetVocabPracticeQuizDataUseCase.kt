package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardSide
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart
import ua.syt0r.kanji.core.ResolvedVocabCard
import ua.syt0r.kanji.core.VocabCardResolver
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.kanji_parts.KanjiPartsSource
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.buildFuriganaString
import ua.syt0r.kanji.core.app_data.data.toFurigana
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.analysis.UnavailableJapaneseTokenizer
import ua.syt0r.kanji.core.japanese.hasCharactersToRead
import ua.syt0r.kanji.core.toInfoScreenData
import ua.syt0r.kanji.core.vocab_quiz.MeaningQuizDistractors
import ua.syt0r.kanji.core.vocab_quiz.QuizTarget
import ua.syt0r.kanji.core.vocab_quiz.ReverseQuizDistractors
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabQuizKind

/** The data of a card of the meaning quiz or the reverse quiz. */
interface GetVocabPracticeQuizDataUseCase {
    suspend operator fun invoke(descriptor: VocabPracticeQueueItemDescriptor): VocabPracticeItemData
}

class DefaultGetVocabPracticeQuizDataUseCase(
    private val vocabCardResolver: VocabCardResolver,
    private val meaningDistractors: MeaningQuizDistractors,
    private val reverseDistractors: ReverseQuizDistractors,
    appDataRepository: AppDataRepository,
    tokenizer: JapaneseTokenizer = UnavailableJapaneseTokenizer(),
    private val exampleSentenceFinder: VocabExampleSentenceFinder =
        VocabExampleSentenceFinder(appDataRepository, tokenizer),
    private val kanjiLoader: VocabWordKanjiLoader =
        VocabWordKanjiLoader(KanjiPartsSource.fromDictionary(appDataRepository)),
    private val displayLoader: OnReadingDisplayLoader = OnReadingDisplayLoader.AsStored
) : GetVocabPracticeQuizDataUseCase {

    override suspend fun invoke(descriptor: VocabPracticeQueueItemDescriptor): VocabPracticeItemData {
        val card = vocabCardResolver.resolveUserCard(descriptor.cardId)
        val target = QuizTarget(
            cardId = descriptor.cardId,
            entryId = card.dictionaryId,
            kanjiReading = card.kanjiReading,
            kanaReading = card.kanaReading,
            glosses = card.glosses,
            partOfSpeech = card.pos
        )

        return when (descriptor) {
            is VocabPracticeQueueItemDescriptor.MeaningQuiz -> {
                val options = meaningDistractors.build(target)
                    ?.takeIf { it.options.size >= MIN_OPTIONS }
                    ?: return card.toRecallFlashcard(meaningInFront = false)

                val question =
                    if (descriptor.showFurigana && VocabCardPart.Word in descriptor.question)
                        descriptor.question + VocabCardPart.Kana
                    else descriptor.question

                quiz(
                    card = card,
                    kind = VocabQuizKind.Meaning,
                    question = question,
                    promptReading = if (VocabCardPart.Kana in question) card.revealedReading()
                    else card.writtenOnly(),
                    options = options.options,
                    correct = options.correct
                )
            }

            is VocabPracticeQueueItemDescriptor.ReverseQuiz -> {
                // Without kanji the written form is the reading, so there is nothing to tell apart
                if (card.kanjiReading == null || !card.kanjiReading.hasCharactersToRead()) {
                    return card.toRecallFlashcard(meaningInFront = true)
                }
                val options = reverseDistractors.build(target)
                    ?.takeIf { it.options.size >= MIN_OPTIONS }
                    ?: return card.toRecallFlashcard(meaningInFront = true)

                quiz(
                    card = card,
                    kind = VocabQuizKind.Reverse,
                    question = descriptor.question,
                    promptReading = card.kanaReading.toFurigana(),
                    options = options.options,
                    correct = options.correct
                )
            }

            else -> error("Not a quiz: $descriptor")
        }
    }

    private suspend fun quiz(
        card: ResolvedVocabCard,
        kind: VocabQuizKind,
        question: Set<VocabCardPart>,
        promptReading: FuriganaString,
        options: List<String>,
        correct: String
    ): VocabPracticeItemData.Quiz {
        val revealedReading = card.revealedReading()
        return VocabPracticeItemData.Quiz(
            kind = kind,
            question = question,
            promptReading = promptReading,
            promptKanaReading = card.kanaReading,
            options = options,
            correctOption = correct,
            testedWord = card.kanjiReading ?: card.kanaReading,
            revealedReading = revealedReading,
            meaning = card.meaning,
            exampleSentence = exampleSentenceFinder.find(card),
            speechText = card.kanaReading,
            kanji = kanjiLoader.load(card.kanjiReading),
            vocabReference = card.toInfoScreenData(),
            display = displayLoader.load(revealedReading)
        )
    }

    /** What a card shows when it can't be asked as a quiz, as the reading picker does for kana words. */
    private suspend fun ResolvedVocabCard.toRecallFlashcard(
        meaningInFront: Boolean
    ): VocabPracticeItemData.Flashcard {
        val reading = revealedReading()
        return VocabPracticeItemData.Flashcard(
            reading = reading,
            hiddenReading = reading,
            meaning = meaning,
            exampleSentence = exampleSentenceFinder.find(this),
            speechText = kanaReading,
            kanji = kanjiLoader.load(kanjiReading),
            front = if (meaningInFront) setOf(VocabCardPart.Meaning)
            else VocabCardSide.FlashcardFront.default,
            back = VocabCardSide.FlashcardBack.default,
            vocabReference = toInfoScreenData(),
            display = displayLoader.load(reading)
        )
    }

    private fun ResolvedVocabCard.revealedReading(): FuriganaString = when {
        kanjiReading == null -> kanaReading.toFurigana()
        else -> furigana?.takeIf { f -> f.compounds.any { it.annotation != null } }
            ?: buildFuriganaString { append(kanjiReading, kanaReading) }
    }

    private fun ResolvedVocabCard.writtenOnly(): FuriganaString =
        (kanjiReading ?: kanaReading).toFurigana()

    private companion object {
        const val MIN_OPTIONS = 2
    }

}
