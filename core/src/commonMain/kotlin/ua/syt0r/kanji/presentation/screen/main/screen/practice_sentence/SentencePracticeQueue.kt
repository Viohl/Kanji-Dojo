package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.sentences.SentenceWord
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.BasePracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueue

/** The sentence session's queue; items are tatoeba ids. */
interface SentencePracticeQueue : PracticeQueue<SentenceQueueState, Long> {
    /** Drops the sentence on screen without grading it, if it is still the one on screen. */
    suspend fun discardCurrent(tatoebaId: Long)

    /** The new word selection counted for each new sentence; set before [initialize]. */
    fun setNewWords(newWords: Map<Long, SentenceWord>)
}

/** Review history rows need a deck; sentences have none. */
const val SentenceDeckId = 0L

class DefaultSentencePracticeQueue(
    private val coroutineScope: CoroutineScope,
    timeUtils: TimeUtils,
    srsCardRepository: SrsCardRepository,
    srsScheduler: SrsScheduler,
    private val getDataUseCase: GetSentencePracticeDataUseCase,
    reviewHistoryRepository: ReviewHistoryRepository,
    analyticsManager: AnalyticsManager,
    sessionRecorder: PracticeSessionRecorder
) : BasePracticeQueue<SentenceQueueState, Long, SentenceQueueItem, SentenceSummaryItem>(
    practiceScope = coroutineScope,
    timeUtils = timeUtils,
    srsScheduler = srsScheduler,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    analyticsManager = analyticsManager,
    sessionRecorder = sessionRecorder
), SentencePracticeQueue {

    private var newWords: Map<Long, SentenceWord> = emptyMap()

    override fun setNewWords(newWords: Map<Long, SentenceWord>) {
        this.newWords = newWords
    }

    override suspend fun discardCurrent(tatoebaId: Long) =
        discardCurrent(SrsCardKey(tatoebaId.toString(), SrsPracticeType.SentenceReading.value))

    override suspend fun Long.toQueueItem(): SentenceQueueItem {
        val tatoebaId = this
        val key = SrsCardKey(tatoebaId.toString(), SrsPracticeType.SentenceReading.value)
        val srsCard = srsCardRepository.get(key) ?: srsScheduler.newCard()
        return SentenceQueueItem(
            tatoebaId = tatoebaId,
            srsCardKey = key,
            srsCard = srsCard,
            showing = newShowing(srsCard),
            deckId = SentenceDeckId,
            repeats = 0,
            totalMistakes = 0,
            // Its own supervisor, so a skipped sentence doesn't cancel the whole session's scope
            data = coroutineScope.async(
                Dispatchers.IO + SupervisorJob(coroutineScope.coroutineContext[Job]),
                start = CoroutineStart.LAZY
            ) {
                getDataUseCase(tatoebaId, newWords[tatoebaId])
            }
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun createSummaryItem(
        queueItem: SentenceQueueItem,
        totalReviews: Deferred<Int>
    ): SentenceSummaryItem {
        val data = queueItem.data.getCompleted()
        return SentenceSummaryItem(
            text = data.text,
            translation = data.translation,
            totalReviews = totalReviews,
            nextInterval = queueItem.srsCard.interval
        )
    }

    override fun getLoadingState(): SentenceQueueState = SentenceQueueState.Loading

    override suspend fun getReviewState(
        item: SentenceQueueItem,
        answers: PracticeAnswers
    ): SentenceQueueState = SentenceQueueState.Review(
        state = SentenceReviewState(item.data.await()),
        progress = getProgress(),
        answers = answers
    )

    override fun getSummaryState(): SentenceQueueState = SentenceQueueState.Summary(
        sessionStart = practiceStartInstant,
        duration = timeUtils.now() - practiceStartInstant,
        items = summaryItems.values.toList()
    )

}
