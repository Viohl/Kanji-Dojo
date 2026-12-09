package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.srs.StabilityRamp
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.BasePracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.isChosen
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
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

    private val itemDataLoader = VocabPracticeItemDataLoader(
        flashcard = getFlashcardReviewStateUseCase,
        reading = getReadingReviewStateUseCase,
        writing = getWritingReviewStateUseCase,
        quiz = getQuizReviewStateUseCase
    )

    override suspend fun VocabPracticeQueueItemDescriptor.toQueueItem(): VocabPracticeQueueItem {
        val srsCard = srsCardRepository.get(practiceType.dataType.toSrsKey(cardId)) ?: srsScheduler.newCard()
        return toVocabQueueItem(srsCard, newShowing(srsCard), coroutineScope, itemDataLoader)
    }

    override fun createSummaryItem(queueItem: VocabPracticeQueueItem, totalReviews: Deferred<Int>): VocabSummaryItem {
        return getSummaryItemUseCase(queueItem, totalReviews)
    }

    override fun getLoadingState(): VocabPracticeQueueState = VocabPracticeQueueState.Loading

    override suspend fun getReviewState(
        item: VocabPracticeQueueItem,
        answers: PracticeAnswers
    ): VocabPracticeQueueState = item.toVocabReviewQueueState(coroutineScope, getProgress(), answers)

    override fun getSummaryState(): VocabPracticeQueueState {
        return VocabPracticeQueueState.Summary(
            sessionStart = practiceStartInstant,
            duration = timeUtils.now() - practiceStartInstant,
            items = summaryItems.values.toList()
        )
    }

}

/** Loads the data of a word card for its kind of practice. Shared with mixed review. */
class VocabPracticeItemDataLoader(
    private val flashcard: GetVocabPracticeFlashcardDataUseCase,
    private val reading: GetVocabPracticeReadingDataUseCase,
    private val writing: GetVocabPracticeWritingDataUseCase,
    private val quiz: GetVocabPracticeQuizDataUseCase
) {

    suspend fun load(descriptor: VocabPracticeQueueItemDescriptor): VocabPracticeItemData {
        return when (descriptor) {
            is VocabPracticeQueueItemDescriptor.Flashcard -> flashcard(descriptor)
            is VocabPracticeQueueItemDescriptor.ReadingPicker -> reading(descriptor)
            is VocabPracticeQueueItemDescriptor.Writing -> writing(descriptor)
            is VocabPracticeQueueItemDescriptor.MeaningQuiz,
            is VocabPracticeQueueItemDescriptor.ReverseQuiz -> quiz(descriptor)
        }
    }

}

/** A word card in a queue, with its data loaded when first needed. Shared with mixed review. */
fun VocabPracticeQueueItemDescriptor.toVocabQueueItem(
    srsCard: SrsCard,
    showing: CardShowing,
    coroutineScope: CoroutineScope,
    itemDataLoader: VocabPracticeItemDataLoader
): VocabPracticeQueueItem {
    val descriptor = this
    return VocabPracticeQueueItem(
        descriptor = descriptor,
        srsCardKey = practiceType.dataType.toSrsKey(cardId),
        srsCard = srsCard,
        showing = showing,
        deckId = deckId,
        repeats = 0,
        totalMistakes = 0,
        data = coroutineScope.async(Dispatchers.IO, start = CoroutineStart.LAZY) {
            itemDataLoader.load(descriptor)
        }
    )
}

/** A new review state for this showing of the card. Shared with mixed review. */
suspend fun VocabPracticeQueueItem.toVocabReviewQueueState(
    coroutineScope: CoroutineScope,
    progress: PracticeQueueProgress,
    answers: PracticeAnswers
): VocabPracticeQueueState.Review {
    return VocabPracticeQueueState.Review(
        progress = progress,
        state = data.await().toReviewState(coroutineScope, typedRecall = isTypedRecall()),
        answers = answers,
        showing = showing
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
