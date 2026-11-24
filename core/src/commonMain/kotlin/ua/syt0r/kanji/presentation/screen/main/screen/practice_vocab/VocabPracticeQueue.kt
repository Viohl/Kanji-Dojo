package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.srs.StabilityRamp
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.BasePracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.isChosen
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQuizDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeSummaryItemUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase
import kotlin.random.Random

/** "Type readings I know well": the chance of typing rises from 0 at 21 days' stability... */
val TypedRecallFamiliarityRamp = StabilityRamp(lowerDays = 21.0, upperDays = 120.0)

/** ...to this at 120 days. */
const val MAX_TYPED_RECALL_CHANCE = 0.5

typealias VocabPracticeQueue = PracticeQueue<VocabPracticeQueueState, VocabPracticeQueueItemDescriptor>

private typealias BaseVocabPracticeQueue =
        BasePracticeQueue<VocabPracticeQueueState, VocabPracticeQueueItemDescriptor, VocabPracticeQueueItem, VocabSummaryItem>

class DefaultVocabPracticeQueue(
    private val coroutineScope: CoroutineScope,
    timeUtils: TimeUtils,
    srsCardRepository: SrsCardRepository,
    srsScheduler: SrsScheduler,
    private val getFlashcardReviewStateUseCase: GetVocabPracticeFlashcardDataUseCase,
    private val getReadingReviewStateUseCase: GetVocabPracticeReadingDataUseCase,
    private val getWritingReviewStateUseCase: GetVocabPracticeWritingDataUseCase,
    private val getQuizReviewStateUseCase: GetVocabPracticeQuizDataUseCase,
    private val getSummaryItemUseCase: GetVocabPracticeSummaryItemUseCase,
    reviewHistoryRepository: ReviewHistoryRepository,
    analyticsManager: AnalyticsManager,
    sessionRecorder: PracticeSessionRecorder,
    random: Random = Random
) : BaseVocabPracticeQueue(
    practiceScope = coroutineScope,
    timeUtils = timeUtils,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    srsScheduler = srsScheduler,
    analyticsManager = analyticsManager,
    sessionRecorder = sessionRecorder,
    random = random
), VocabPracticeQueue {

    override suspend fun VocabPracticeQueueItemDescriptor.toQueueItem(): VocabPracticeQueueItem {
        val srsCardKey = practiceType.dataType.toSrsKey(cardId)
        val srsCard = srsCardRepository.get(srsCardKey) ?: srsScheduler.newCard()
        return VocabPracticeQueueItem(
            descriptor = this,
            srsCardKey = srsCardKey,
            srsCard = srsCard,
            showing = newShowing(srsCard),
            deckId = deckId,
            repeats = 0,
            totalMistakes = 0,
            data = coroutineScope.async(Dispatchers.IO, start = CoroutineStart.LAZY) {
                when (this@toQueueItem) {
                    is VocabPracticeQueueItemDescriptor.Flashcard -> {
                        getFlashcardReviewStateUseCase(this@toQueueItem)
                    }

                    is VocabPracticeQueueItemDescriptor.ReadingPicker -> {
                        getReadingReviewStateUseCase(this@toQueueItem)
                    }

                    is VocabPracticeQueueItemDescriptor.Writing -> {
                        getWritingReviewStateUseCase(this@toQueueItem)
                    }

                    is VocabPracticeQueueItemDescriptor.MeaningQuiz,
                    is VocabPracticeQueueItemDescriptor.ReverseQuiz -> {
                        getQuizReviewStateUseCase(this@toQueueItem)
                    }
                }
            }
        )
    }

    override fun createSummaryItem(queueItem: VocabPracticeQueueItem, totalReviews: Deferred<Int>): VocabSummaryItem {
        return getSummaryItemUseCase(queueItem, totalReviews)
    }

    override fun getLoadingState(): VocabPracticeQueueState = VocabPracticeQueueState.Loading

    override suspend fun getReviewState(
        item: VocabPracticeQueueItem,
        answers: PracticeAnswers
    ): VocabPracticeQueueState {
        return VocabPracticeQueueState.Review(
            progress = getProgress(),
            state = item.data.await().toReviewState(coroutineScope, typedRecall = item.isTypedRecall()),
            answers = answers,
            showing = item.showing
        )
    }

    /**
     * "Type readings I know well": a reading card in a deck that picks is typed, for this showing,
     * with a chance that rises with how well it is known. A deck that types is left as it is.
     */
    private fun VocabPracticeQueueItem.isTypedRecall(): Boolean {
        val reading = descriptor as? VocabPracticeQueueItemDescriptor.ReadingPicker ?: return false
        if (reading.answerByTyping || !reading.typedRecallKnown) return false
        val chance = MAX_TYPED_RECALL_CHANCE * showing.familiarity(TypedRecallFamiliarityRamp)
        return isChosen(showing.typedRecallDraw, chance)
    }

    override fun getSummaryState(): VocabPracticeQueueState {
        return VocabPracticeQueueState.Summary(
            sessionStart = practiceStartInstant,
            duration = timeUtils.now() - practiceStartInstant,
            items = summaryItems.values.toList()
        )
    }

}