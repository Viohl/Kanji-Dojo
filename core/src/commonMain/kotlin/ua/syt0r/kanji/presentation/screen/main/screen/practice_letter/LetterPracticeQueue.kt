package ua.syt0r.kanji.presentation.screen.main.screen.practice_letter

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.BasePracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueItemDataUseCase

typealias LetterPracticeQueue = PracticeQueue<LetterPracticeQueueState, LetterPracticeQueueItemDescriptor>
typealias BaseLetterPracticeQueue = BasePracticeQueue<LetterPracticeQueueState, LetterPracticeQueueItemDescriptor, LetterPracticeQueueItem, LetterPracticeSummaryItem>

class DefaultLetterPracticeQueue(
    private val coroutineScope: CoroutineScope,
    timeUtils: TimeUtils,
    srsCardRepository: SrsCardRepository,
    reviewHistoryRepository: ReviewHistoryRepository,
    srsScheduler: SrsScheduler,
    private val getQueueItemDataUseCase: GetLetterPracticeQueueItemDataUseCase,
    analyticsManager: AnalyticsManager,
    sessionRecorder: PracticeSessionRecorder
) : BaseLetterPracticeQueue(
    practiceScope = coroutineScope,
    timeUtils = timeUtils,
    srsScheduler = srsScheduler,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    analyticsManager = analyticsManager,
    sessionRecorder = sessionRecorder
), LetterPracticeQueue {

    override suspend fun LetterPracticeQueueItemDescriptor.toQueueItem(): LetterPracticeQueueItem {
        val srsCard = srsCardRepository.get(practiceType.toSrsKey(character)) ?: srsScheduler.newCard()
        return toLetterQueueItem(srsCard, newShowing(srsCard), coroutineScope, getQueueItemDataUseCase)
    }

    override fun createSummaryItem(
        queueItem: LetterPracticeQueueItem,
        totalReviews: Deferred<Int>
    ): LetterPracticeSummaryItem = queueItem.toLetterSummaryItem(totalReviews)

    override fun getLoadingState(): LetterPracticeQueueState {
        return LetterPracticeQueueState.Loading
    }

    override suspend fun getReviewState(
        item: LetterPracticeQueueItem,
        answers: PracticeAnswers
    ): LetterPracticeQueueState = item.toLetterReviewQueueState(getProgress(), answers)

    override fun getSummaryState(): LetterPracticeQueueState {
        val instant = timeUtils.now()
        return LetterPracticeQueueState.Summary(
            sessionStart = practiceStartInstant,
            duration = instant - practiceStartInstant,
            items = summaryItems.values.toList()
        )
    }

}

/** A letter card in a queue, with its data loaded when first needed. Shared with mixed review. */
fun LetterPracticeQueueItemDescriptor.toLetterQueueItem(
    srsCard: SrsCard,
    showing: CardShowing,
    coroutineScope: CoroutineScope,
    getQueueItemDataUseCase: GetLetterPracticeQueueItemDataUseCase
): LetterPracticeQueueItem {
    val descriptor = this
    return LetterPracticeQueueItem(
        descriptor = descriptor,
        srsCardKey = practiceType.toSrsKey(character),
        srsCard = srsCard,
        showing = showing,
        deckId = deckId,
        repeats = 0,
        totalMistakes = 0,
        data = coroutineScope.async(
            context = Dispatchers.IO,
            start = CoroutineStart.LAZY
        ) {
            getQueueItemDataUseCase(descriptor, coroutineScope)
        }
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
fun LetterPracticeQueueItem.toLetterSummaryItem(totalReviews: Deferred<Int>): LetterPracticeSummaryItem {
    return when (val data = data.getCompleted()) {
        is LetterPracticeItemData.WritingData -> {
            LetterPracticeSummaryItem.Writing(
                letter = descriptor.character,
                nextInterval = srsCard.interval,
                totalReviews = totalReviews,
                strokeCount = data.strokes.size,
                mistakes = totalMistakes,
            )
        }

        is LetterPracticeItemData.ReadingData -> {
            LetterPracticeSummaryItem.Reading(
                letter = descriptor.character,
                totalReviews = totalReviews,
                nextInterval = srsCard.interval
            )
        }

        else -> error("Unsupported")
    }
}

suspend fun LetterPracticeQueueItem.toLetterReviewQueueState(
    progress: PracticeQueueProgress,
    answers: PracticeAnswers
): LetterPracticeQueueState.Review {
    return LetterPracticeQueueState.Review(
        descriptor = descriptor,
        data = data.await(),
        currentItemRepeat = repeats,
        progress = progress,
        answers = answers,
        showing = showing
    )
}
