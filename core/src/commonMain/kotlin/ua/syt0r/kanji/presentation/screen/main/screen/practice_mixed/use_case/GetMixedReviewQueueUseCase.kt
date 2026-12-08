package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case

import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidateLoader
import ua.syt0r.kanji.core.mixed_review.MixedReviewCard
import ua.syt0r.kanji.core.mixed_review.selectMixedReviewCards
import ua.syt0r.kanji.core.time.TimeUtils

/** The cards of a mixed review, in the order they are shown; empty when nothing is due. */
interface GetMixedReviewQueueUseCase {
    suspend operator fun invoke(size: Int): List<MixedReviewCard>
}

class DefaultGetMixedReviewQueueUseCase(
    private val candidateLoader: MixedReviewCandidateLoader,
    private val timeUtils: TimeUtils
) : GetMixedReviewQueueUseCase {

    override suspend fun invoke(size: Int): List<MixedReviewCard> {
        return selectMixedReviewCards(
            candidates = candidateLoader.load(),
            now = timeUtils.now(),
            size = size
        )
    }

}
