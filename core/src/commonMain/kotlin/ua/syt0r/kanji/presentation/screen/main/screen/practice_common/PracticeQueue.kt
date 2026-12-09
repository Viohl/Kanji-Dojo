package ua.syt0r.kanji.presentation.screen.main.screen.practice_common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.debounceFirst
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.srs.SrsAnswers
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerItem
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerMode
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.ReviewSessionKind
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days


interface PracticeQueue<State, Descriptor> {

    val state: StateFlow<State>

    /** True once a card has been graded in this session and not yet undone. */
    val canUndo: StateFlow<Boolean>

    suspend fun initialize(items: List<Descriptor>)
    suspend fun submitAnswer(answer: PracticeAnswer)

    /** Reverses the most recent grade of this session; can be repeated back to its start. */
    suspend fun undo()

    fun immediateFinish()

    /**
     * Notes an answer given before grading the current card, for the answer log. Only the first
     * call for each part of each showing of a card counts; a re-pick is ignored.
     */
    fun recordPartAnswer(answer: PracticePartAnswer)

    /** Forgets the most recent part answer of the current card, so it is logged afresh if given again. */
    fun discardLastPartAnswer()

}

/**
 * Thrown by an item's data loading when the item can't be shown at all. The queue drops it from the
 * session and carries on with the next one, instead of failing the session.
 */
class SkippedPracticeItemException(message: String) : Exception(message)

interface PracticeQueueItem<T : PracticeQueueItem<T>> {

    val srsCardKey: SrsCardKey
    val srsCard: SrsCard
    val deckId: Long
    val repeats: Int
    val totalMistakes: Int
    val data: Deferred<Any>

    /** This showing of the card, with the random draws made for it. */
    val showing: CardShowing

    /** The card coming back later in the session after [answer], as a new [showing]. */
    fun copyForRepeat(answer: PracticeAnswer, showing: CardShowing): T

}

data class PracticePartAnswer(
    val testedPart: String?,
    /** Null for "Don't know". */
    val chosenAnswer: String?,
    val correctAnswer: String,
    val partIndex: Int = 0,
    val mode: ReviewAnswerMode = ReviewAnswerMode.Pick,
    /** Some of the part's options had faded before it was answered. */
    val narrowed: Boolean = false
)

data class PracticeQueueProgress(
    val pending: Int,
    val repeats: Int,
    val completed: Int
)

interface PracticeSummaryItem {
    val totalReviews: Deferred<Int>
    val nextInterval: Duration
}

abstract class BasePracticeQueue<State, Descriptor, QueueItem, SummaryItem>(
    private val practiceScope: CoroutineScope,
    protected val timeUtils: TimeUtils,
    protected val srsScheduler: SrsScheduler,
    protected val srsCardRepository: SrsCardRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    analyticsManager: AnalyticsManager,
    private val sessionRecorder: PracticeSessionRecorder = PracticeSessionRecorder.NoOp,
    /** For every choice made per showing of a card; fixed in tests. */
    private val random: Random = Random,
    /** Written with every review of the session, as `review_history.session_kind`. */
    private val sessionKind: ReviewSessionKind = ReviewSessionKind.Single
) : PracticeQueue<State, Descriptor>
        where QueueItem : PracticeQueueItem<QueueItem>,
              SummaryItem : PracticeSummaryItem {

    protected open lateinit var queue: MutableList<QueueItem>
    protected val summaryItems = mutableMapOf<SrsCardKey, SummaryItem>()

    protected lateinit var practiceStartInstant: Instant
    private lateinit var currentReviewStartInstant: Instant
    private lateinit var answerTimerStartInstant: Instant
    private val currentPartAnswers = mutableListOf<ReviewAnswerItem>()

    private sealed interface QueueAction {
        data class Answer(val answer: PracticeAnswer) : QueueAction
        data object Undo : QueueAction
        data class Discard(val key: SrsCardKey) : QueueAction
        data object SessionEnded : QueueAction
    }

    /** What's needed to reverse one grade. */
    private inner class GradedReview(
        val queueBeforeGrade: List<QueueItem>,
        val summaryBeforeGrade: Map<SrsCardKey, SummaryItem>,
        val item: QueueItem,
        val reviewTimestamp: Instant
    )

    // One channel so that answers and undos are handled strictly in order, one at a time
    private val actionsChannel = Channel<QueueAction>()
    private val gradedReviews = mutableListOf<GradedReview>()
    private var sessionEndReported = false

    private val _canUndo = MutableStateFlow(false)
    override val canUndo: StateFlow<Boolean> = _canUndo

    private val _state: MutableStateFlow<State> = MutableStateFlow(value = this.getLoadingState())
    override val state: StateFlow<State> = _state

    private val reviewReporter = PracticeReviewReporter(analyticsManager)

    init {
        actionsChannel.consumeAsFlow()
            .debounceFirst(shouldDebounce = { it is QueueAction.Answer })
            .onEach {
                when (it) {
                    is QueueAction.Answer -> handleAnswer(it.answer)
                    QueueAction.Undo -> handleUndo()
                    is QueueAction.Discard -> handleDiscard(it.key)
                    QueueAction.SessionEnded -> handleSessionEnded()
                }
            }
            .launchIn(practiceScope)

        // Leaving practice clears the screen's scope; a process death is picked up at next start
        practiceScope.coroutineContext[Job]?.invokeOnCompletion {
            if (::practiceStartInstant.isInitialized) {
                sessionRecorder.onSessionEnded(practiceStartInstant, timeUtils.now())
            }
        }
    }

    /** A new showing of [card], with its own draws. */
    protected fun newShowing(card: SrsCard): CardShowing = CardShowing.draw(card, random)

    protected abstract suspend fun Descriptor.toQueueItem(): QueueItem
    protected abstract fun createSummaryItem(
        queueItem: QueueItem,
        totalReviews: Deferred<Int>
    ): SummaryItem

    protected abstract fun getLoadingState(): State
    protected abstract suspend fun getReviewState(item: QueueItem, answers: PracticeAnswers): State
    protected abstract fun getSummaryState(): State

    override suspend fun initialize(items: List<Descriptor>) {
        practiceStartInstant = timeUtils.now()
        queue = items.map { it.toQueueItem() }.toMutableList()
        updateState()
    }

    override suspend fun submitAnswer(answer: PracticeAnswer) {
        actionsChannel.send(QueueAction.Answer(answer))
    }

    /**
     * Drops the card on screen from this session without grading it: no review, no change to its
     * card. For a card the learner has chosen to hide for good.
     */
    suspend fun discardCurrent(key: SrsCardKey) {
        actionsChannel.send(QueueAction.Discard(key))
    }

    override suspend fun undo() {
        actionsChannel.send(QueueAction.Undo)
    }

    override fun recordPartAnswer(answer: PracticePartAnswer) {
        if (currentPartAnswers.any { it.partIndex == answer.partIndex }) return
        val now = timeUtils.now()
        currentPartAnswers += ReviewAnswerItem(
            partIndex = answer.partIndex,
            testedPart = answer.testedPart,
            chosenAnswer = answer.chosenAnswer,
            correctAnswer = answer.correctAnswer,
            answerDuration = now - answerTimerStartInstant,
            mode = answer.mode,
            narrowed = answer.narrowed
        )
        answerTimerStartInstant = now
    }

    override fun discardLastPartAnswer() {
        if (currentPartAnswers.isEmpty()) return
        currentPartAnswers.removeAt(currentPartAnswers.lastIndex)
        answerTimerStartInstant = timeUtils.now()
    }

    override fun immediateFinish() {
        // Through the channel, so that a grade still being saved is part of the session
        practiceScope.launch { actionsChannel.send(QueueAction.SessionEnded) }

        val isLoading = summaryItems.any { it.value.totalReviews.isCompleted.not() }
        if (isLoading) {
            _state.value = getLoadingState()
            practiceScope.launch {
                summaryItems.forEach { it.value.totalReviews.await() }
                _state.value = getSummaryState()
            }
        } else _state.value = getSummaryState()
    }

    protected fun getProgress(): PracticeQueueProgress {
        return PracticeQueueProgress(
            pending = queue.count { it.repeats == 0 },
            repeats = queue.count { it.repeats > 0 },
            completed = summaryItems.filter { it.value.nextInterval >= 1.days }.size
        )
    }

    private fun getAnswers(answers: SrsAnswers): PracticeAnswers {
        return PracticeAnswers(
            again = PracticeAnswer(answers.again),
            hard = PracticeAnswer(answers.hard),
            good = PracticeAnswer(answers.good),
            easy = PracticeAnswer(answers.easy)
        )
    }

    private suspend fun handleAnswer(answer: PracticeAnswer) {
        val queueBeforeGrade = queue.toList()
        val summaryBeforeGrade = summaryItems.toMap()

        val item = queue.removeFirstOrNull() ?: return
        val updatedItem = item.copyForRepeat(answer, newShowing(answer.srsAnswer.card))

        val partAnswers = currentPartAnswers.toList()
        currentPartAnswers.clear()

        saveSummaryData(updatedItem)

        val instant = timeUtils.now()
        val reviewDuration = instant - currentReviewStartInstant

        // Before the save, so that leaving right after grading still exports what got saved
        sessionRecorder.onReviewStarted(practiceStartInstant)

        if (answer.srsAnswer.card.interval < 1.days) {
            placeItemBackToQueue(updatedItem)
        }

        updateState()

        srsCardRepository.update(item.srsCardKey, answer.srsAnswer.card)
        saveReviewHistory(item, answer, partAnswers, instant, reviewDuration)
        reviewReporter.reportReview(updatedItem, answer, reviewDuration)

        gradedReviews.add(GradedReview(queueBeforeGrade, summaryBeforeGrade, item, instant))
        _canUndo.value = true
    }

    private suspend fun handleDiscard(key: SrsCardKey) {
        // Only if that card is still the one on screen: a second tap or a grade in between
        // must not take the next card with it
        if (queue.firstOrNull()?.srsCardKey != key) return
        dropFirstFromSession(key)
    }

    private suspend fun dropFirstFromSession(key: SrsCardKey) {
        queue.removeFirst()
        // Undo must not bring it back
        val remaining = gradedReviews.map {
            GradedReview(
                queueBeforeGrade = it.queueBeforeGrade.filter { item -> item.srsCardKey != key },
                summaryBeforeGrade = it.summaryBeforeGrade - key,
                item = it.item,
                reviewTimestamp = it.reviewTimestamp
            )
        }
        gradedReviews.clear()
        gradedReviews.addAll(remaining)
        updateState()
    }

    private suspend fun handleUndo() {
        val review = gradedReviews.removeLastOrNull() ?: return
        _canUndo.value = gradedReviews.isNotEmpty()

        if (sessionEndReported) {
            sessionEndReported = false
            sessionRecorder.onSessionReopened(practiceStartInstant)
        }

        srsCardRepository.undoReview(
            key = review.item.srsCardKey,
            previousCard = review.item.srsCard,
            reviewTimestamp = review.reviewTimestamp
        )

        queue.clear()
        queue.addAll(review.queueBeforeGrade)
        summaryItems.clear()
        summaryItems.putAll(review.summaryBeforeGrade)
        currentPartAnswers.clear()

        // Not updateState(): the undone item must come back even if another one is now due
        showFirstItem()
    }

    private fun handleSessionEnded() {
        sessionEndReported = true
        sessionRecorder.onSessionEnded(practiceStartInstant, timeUtils.now())
    }

    private suspend fun updateState() {
        selectNextItem()
        showFirstItem()
    }

    private suspend fun showFirstItem() {
        val item = queue.getOrNull(0)
        if (item == null) {
            immediateFinish()
        } else {
            if (!item.data.isCompleted) {
                _state.value = getLoadingState()
            }
            val time = timeUtils.now()
            val srsAnswers = srsScheduler.answers(item.srsCard, time)

            try {
                item.data.await()
            } catch (e: SkippedPracticeItemException) {
                // Nothing to show for it; it never reached the learner, so undo must not bring it back
                if (queue.firstOrNull()?.srsCardKey == item.srsCardKey) {
                    dropFirstFromSession(item.srsCardKey)
                }
                return
            }
            currentReviewStartInstant = timeUtils.now()
            answerTimerStartInstant = currentReviewStartInstant

            _state.value = getReviewState(item, getAnswers(srsAnswers))

            queue.getOrNull(1)?.apply {
                data.start()
            }
        }
    }

    private fun placeItemBackToQueue(
        updatedQueueItem: QueueItem
    ) {
        // Learning cards go to the back; selectNextItem() decides when they come up again
        queue.add(updatedQueueItem)
    }

    /**
     * Moves the item that should be shown next to the front of the queue:
     * 1. a repeat card whose interval has elapsed (earliest first),
     * 2. otherwise the next card not yet seen this session,
     * 3. otherwise (only learning cards remain) the one due soonest.
     */
    private fun selectNextItem() {
        if (queue.size < 2) return
        val now = timeUtils.now()
        val nextIndex = queue.withIndex()
            .filter { it.value.repeats > 0 && getExpectedReviewTime(it.value.srsCard) <= now }
            .minByOrNull { getExpectedReviewTime(it.value.srsCard) }?.index
            ?: queue.indexOfFirst { it.repeats == 0 }.takeIf { it != -1 }
            ?: queue.withIndex().minBy { getExpectedReviewTime(it.value.srsCard) }.index
        if (nextIndex != 0) queue.add(0, queue.removeAt(nextIndex))
    }

    private fun getExpectedReviewTime(srsItem: SrsCard): Instant {
        return (srsItem.lastReview ?: Instant.DISTANT_PAST) + srsItem.interval
    }

    private fun saveSummaryData(queueItem: QueueItem) {
        val summaryItem = createSummaryItem(
            queueItem = queueItem,
            totalReviews = practiceScope.async {
                queueItem.srsCardKey.run {
                    reviewHistoryRepository.getTotalReviewCount(itemKey, practiceType)
                        .toInt()
                        .plus(1) // To count current review before its saved
                }
            }
        )
        summaryItems[queueItem.srsCardKey] = summaryItem
    }

    private suspend fun saveReviewHistory(
        queueItem: QueueItem,
        answer: PracticeAnswer,
        partAnswers: List<ReviewAnswerItem>,
        reviewStart: Instant,
        reviewDuration: Duration
    ) {
        val item = ReviewHistoryItem(
            key = queueItem.srsCardKey.itemKey,
            practiceType = queueItem.srsCardKey.practiceType,
            timestamp = reviewStart,
            duration = reviewDuration,
            grade = answer.srsAnswer.grade,
            mistakes = answer.mistakes,
            deckId = queueItem.deckId,
            sessionKind = sessionKind
        )
        reviewHistoryRepository.addReview(item, partAnswers)
    }


}

private class PracticeReviewReporter<T : PracticeQueueItem<*>>(
    private val analyticsManager: AnalyticsManager
) {

    fun reportReview(
        item: T,
        answer: PracticeAnswer,
        reviewDuration: Duration
    ) {
        analyticsManager.sendEvent("review") {
            put("key", item.srsCardKey.itemKey)
            put("practice_type", item.srsCardKey.practiceType)
            put("duration", reviewDuration.inWholeMilliseconds)
            put("mistakes", answer.mistakes)
            put("repeats", item.srsCard.fsrsCard.repeats)
            put("lapses", item.srsCard.fsrsCard.lapses)
        }
    }

}
