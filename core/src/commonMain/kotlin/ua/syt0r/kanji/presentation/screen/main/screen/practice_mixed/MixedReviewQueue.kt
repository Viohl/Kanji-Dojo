package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.ReviewSessionKind
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.BasePracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.toLetterQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.toLetterReviewQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.toLetterSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeQueueItemDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeItemDataLoader
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.toVocabQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.toVocabReviewQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeSummaryItemUseCase
import kotlin.random.Random
import kotlin.time.Duration

/** A card of a mixed review: a letter card or a word card, as its own practice would show it. */
sealed interface MixedReviewQueueItemDescriptor {

    val mode: MixedReviewMode

    data class Letter(
        override val mode: MixedReviewMode,
        val descriptor: LetterPracticeQueueItemDescriptor
    ) : MixedReviewQueueItemDescriptor

    data class Vocab(
        override val mode: MixedReviewMode,
        val descriptor: VocabPracticeQueueItemDescriptor
    ) : MixedReviewQueueItemDescriptor

}

/** A letter or word queue item, unchanged, with its mode. A repeat keeps the mode. */
sealed interface MixedReviewQueueItem : PracticeQueueItem<MixedReviewQueueItem> {

    val mode: MixedReviewMode
    val item: PracticeQueueItem<*>

    override val srsCardKey: SrsCardKey get() = item.srsCardKey
    override val srsCard: SrsCard get() = item.srsCard
    override val deckId: Long get() = item.deckId
    override val repeats: Int get() = item.repeats
    override val totalMistakes: Int get() = item.totalMistakes
    override val data: Deferred<Any> get() = item.data
    override val showing: CardShowing get() = item.showing

    data class Letter(
        override val mode: MixedReviewMode,
        override val item: LetterPracticeQueueItem
    ) : MixedReviewQueueItem {
        override fun copyForRepeat(answer: PracticeAnswer, showing: CardShowing) =
            copy(item = item.copyForRepeat(answer, showing))
    }

    data class Vocab(
        override val mode: MixedReviewMode,
        override val item: VocabPracticeQueueItem
    ) : MixedReviewQueueItem {
        override fun copyForRepeat(answer: PracticeAnswer, showing: CardShowing) =
            copy(item = item.copyForRepeat(answer, showing))
    }

}

/** The card on screen, in the state its own practice would give it. */
sealed interface MixedReviewCardQueueState {
    data class Letter(val state: LetterPracticeQueueState.Review) : MixedReviewCardQueueState
    data class Vocab(val state: VocabPracticeQueueState.Review) : MixedReviewCardQueueState
}

/** A letter or word summary item, with the mode it was reviewed in. */
sealed interface MixedReviewSummaryItem : PracticeSummaryItem {

    val mode: MixedReviewMode
    val itemKey: String

    data class Letter(
        override val mode: MixedReviewMode,
        override val itemKey: String,
        val item: LetterPracticeSummaryItem
    ) : MixedReviewSummaryItem, PracticeSummaryItem by item

    data class Vocab(
        override val mode: MixedReviewMode,
        override val itemKey: String,
        val item: VocabSummaryItem
    ) : MixedReviewSummaryItem, PracticeSummaryItem by item

}

sealed interface MixedReviewQueueState {

    data object Loading : MixedReviewQueueState

    data class Review(
        val mode: MixedReviewMode,
        val progress: PracticeQueueProgress,
        val card: MixedReviewCardQueueState
    ) : MixedReviewQueueState

    data class Summary(
        val sessionStart: Instant,
        val duration: Duration,
        val items: List<MixedReviewSummaryItem>
    ) : MixedReviewQueueState

}

typealias MixedReviewPracticeQueue = PracticeQueue<MixedReviewQueueState, MixedReviewQueueItemDescriptor>

/**
 * Runs a mixed review through the same queue as every other practice: each card is graded,
 * scheduled, logged, repeated after Again and undone exactly as in its own practice. Letter and word
 * cards are built and shown by the same code as in letter and vocab practice.
 */
class DefaultMixedReviewQueue(
    private val coroutineScope: CoroutineScope,
    timeUtils: TimeUtils,
    srsCardRepository: SrsCardRepository,
    srsScheduler: SrsScheduler,
    reviewHistoryRepository: ReviewHistoryRepository,
    analyticsManager: AnalyticsManager,
    sessionRecorder: PracticeSessionRecorder,
    private val getLetterItemDataUseCase: GetLetterPracticeQueueItemDataUseCase,
    private val vocabItemDataLoader: VocabPracticeItemDataLoader,
    private val getVocabSummaryItemUseCase: GetVocabPracticeSummaryItemUseCase,
    random: Random = Random
) : BasePracticeQueue<MixedReviewQueueState, MixedReviewQueueItemDescriptor, MixedReviewQueueItem, MixedReviewSummaryItem>(
    practiceScope = coroutineScope,
    timeUtils = timeUtils,
    srsScheduler = srsScheduler,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    analyticsManager = analyticsManager,
    sessionRecorder = sessionRecorder,
    random = random,
    sessionKind = ReviewSessionKind.Mixed
), MixedReviewPracticeQueue {

    override suspend fun MixedReviewQueueItemDescriptor.toQueueItem(): MixedReviewQueueItem {
        return when (this) {
            is MixedReviewQueueItemDescriptor.Letter -> {
                val key = descriptor.practiceType.toSrsKey(descriptor.character)
                val srsCard = srsCardRepository.get(key) ?: srsScheduler.newCard()
                MixedReviewQueueItem.Letter(
                    mode = mode,
                    item = descriptor.toLetterQueueItem(
                        srsCard, newShowing(srsCard), coroutineScope, getLetterItemDataUseCase
                    )
                )
            }

            is MixedReviewQueueItemDescriptor.Vocab -> {
                val key = descriptor.practiceType.dataType.toSrsKey(descriptor.cardId)
                val srsCard = srsCardRepository.get(key) ?: srsScheduler.newCard()
                MixedReviewQueueItem.Vocab(
                    mode = mode,
                    item = descriptor.toVocabQueueItem(
                        srsCard, newShowing(srsCard), coroutineScope, vocabItemDataLoader
                    )
                )
            }
        }
    }

    override fun createSummaryItem(
        queueItem: MixedReviewQueueItem,
        totalReviews: Deferred<Int>
    ): MixedReviewSummaryItem = when (queueItem) {
        is MixedReviewQueueItem.Letter -> MixedReviewSummaryItem.Letter(
            mode = queueItem.mode,
            itemKey = queueItem.srsCardKey.itemKey,
            item = queueItem.item.toLetterSummaryItem(totalReviews)
        )

        is MixedReviewQueueItem.Vocab -> MixedReviewSummaryItem.Vocab(
            mode = queueItem.mode,
            itemKey = queueItem.srsCardKey.itemKey,
            item = getVocabSummaryItemUseCase(queueItem.item, totalReviews)
        )
    }

    override fun getLoadingState(): MixedReviewQueueState = MixedReviewQueueState.Loading

    override suspend fun getReviewState(
        item: MixedReviewQueueItem,
        answers: PracticeAnswers
    ): MixedReviewQueueState {
        val progress = getProgress()
        return MixedReviewQueueState.Review(
            mode = item.mode,
            progress = progress,
            card = when (item) {
                is MixedReviewQueueItem.Letter -> MixedReviewCardQueueState.Letter(
                    item.item.toLetterReviewQueueState(progress, answers)
                )

                is MixedReviewQueueItem.Vocab -> MixedReviewCardQueueState.Vocab(
                    item.item.toVocabReviewQueueState(coroutineScope, progress, answers)
                )
            }
        )
    }

    override fun getSummaryState(): MixedReviewQueueState = MixedReviewQueueState.Summary(
        sessionStart = practiceStartInstant,
        duration = timeUtils.now() - practiceStartInstant,
        items = summaryItems.values.toList()
    )

}
