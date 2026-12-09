package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case

import ua.syt0r.kanji.core.mixed_review.MixedReviewCard
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.presentation.common.ScreenLetterPracticeType
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQueueDataUseCase

/**
 * Each card of a mixed review as its own practice would set it up, with the options that practice
 * last saved and those of the card's deck (such as a deck's "Answer by typing"). The order of
 * [cards] is kept.
 */
interface GetMixedReviewDescriptorsUseCase {
    suspend operator fun invoke(cards: List<MixedReviewCard>): List<MixedReviewQueueItemDescriptor>
}

class DefaultGetMixedReviewDescriptorsUseCase(
    private val getLetterConfigurationUseCase: GetLetterPracticeConfigurationUseCase,
    private val getLetterQueueDataUseCase: GetLetterPracticeQueueDataUseCase,
    private val getVocabConfigurationUseCase: GetVocabPracticeConfigurationUseCase,
    private val getVocabQueueDataUseCase: GetVocabPracticeQueueDataUseCase
) : GetMixedReviewDescriptorsUseCase {

    override suspend fun invoke(cards: List<MixedReviewCard>): List<MixedReviewQueueItemDescriptor> {
        val byMode: Map<MixedReviewMode, Map<String, MixedReviewQueueItemDescriptor>> = cards
            .groupBy { it.mode }
            .mapValues { (mode, modeCards) ->
                if (mode.isLetter) letterDescriptors(mode, modeCards) else vocabDescriptors(mode, modeCards)
            }
        return cards.mapNotNull { byMode[it.mode]?.get(it.itemKey) }
    }

    private suspend fun letterDescriptors(
        mode: MixedReviewMode,
        cards: List<MixedReviewCard>
    ): Map<String, MixedReviewQueueItemDescriptor> {
        val practiceType = LetterPracticeType.entries.first { it.srsPracticeType == mode.srsPracticeType }
        val screenConfiguration = LetterPracticeScreenConfiguration(
            practiceType = ScreenLetterPracticeType.from(practiceType),
            cards = cards.map { LetterPracticeScreenConfiguration.Card(it.itemKey, it.deckId) }
        )
        val configuration = getLetterConfigurationUseCase(screenConfiguration)
        return getLetterQueueDataUseCase(configuration).associate {
            it.character to MixedReviewQueueItemDescriptor.Letter(mode, it)
        }
    }

    private suspend fun vocabDescriptors(
        mode: MixedReviewMode,
        cards: List<MixedReviewCard>
    ): Map<String, MixedReviewQueueItemDescriptor> {
        val practiceType = VocabPracticeType.entries.first { it.srsPracticeType == mode.srsPracticeType }
        val screenConfiguration = VocabPracticeScreenConfiguration(
            cards = cards.map { VocabPracticeScreenConfiguration.Card(it.itemKey.toLong(), it.deckId) },
            practiceType = ScreenVocabPracticeType.from(practiceType)
        )
        val configuration = getVocabConfigurationUseCase(screenConfiguration)
        return getVocabQueueDataUseCase(screenConfiguration, configuration).associate {
            it.cardId.toString() to MixedReviewQueueItemDescriptor.Vocab(mode, it)
        }
    }

}
