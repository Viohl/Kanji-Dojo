package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case

import ua.syt0r.kanji.core.japanese.LookalikeKanjiSource
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidateLoader
import ua.syt0r.kanji.core.mixed_review.MixedReviewCard
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.mixed_review.mixedReviewCardsAreLookalikes
import ua.syt0r.kanji.core.mixed_review.orderMixedReview
import ua.syt0r.kanji.core.mixed_review.selectMixedReviewCards
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.vocab_quiz.kanjiOf
import kotlin.random.Random

/** The cards of a mixed review, in the order they are shown; empty when nothing is due. */
interface GetMixedReviewQueueUseCase {
    suspend operator fun invoke(size: Int, modes: Set<MixedReviewMode>): List<MixedReviewCard>
}

class DefaultGetMixedReviewQueueUseCase(
    private val candidateLoader: MixedReviewCandidateLoader,
    private val timeUtils: TimeUtils,
    private val vocabPracticeRepository: VocabPracticeRepository,
    /** The lookalikes the reading picker uses for its wrong answers. */
    private val lookalikeKanjiSource: LookalikeKanjiSource,
    private val random: Random = Random
) : GetMixedReviewQueueUseCase {

    override suspend fun invoke(size: Int, modes: Set<MixedReviewMode>): List<MixedReviewCard> {
        val chosen = selectMixedReviewCards(
            candidates = candidateLoader.load(),
            now = timeUtils.now(),
            size = size,
            modes = modes
        )
        if (chosen.size < 2) return chosen

        val writtenForms: Map<String, String?> = when {
            chosen.any { !it.mode.isLetter } -> vocabPracticeRepository.getAllCards()
                .associate { it.cardId.toString() to it.data.kanjiReading }

            else -> emptyMap()
        }
        val kanjiByCard = chosen.associateWith { card ->
            val text = if (card.mode.isLetter) card.itemKey else writtenForms[card.itemKey].orEmpty()
            kanjiOf(text).toSet()
        }
        val lookalikes = kanjiByCard.values.flatten().toSet().associateWith { kanji ->
            runCatching { lookalikeKanjiSource.getLookalikes(kanji).toSet() }
                .onFailure { Logger.e("Lookalikes of $kanji failed: ${it.message}") }
                .getOrDefault(emptySet())
        }

        return orderMixedReview(
            cards = chosen,
            modeOf = { it.mode },
            areLookalikes = { a, b ->
                mixedReviewCardsAreLookalikes(
                    first = a,
                    second = b,
                    kanjiOf = { kanjiByCard[it].orEmpty() },
                    lookalikesOf = { lookalikes[it].orEmpty() }
                )
            },
            random = random
        )
    }

}
