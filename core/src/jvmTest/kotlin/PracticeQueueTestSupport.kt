import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.file.PlatformFile
import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import ua.syt0r.kanji.core.srs.DefaultSrsCardRepository
import ua.syt0r.kanji.core.srs.DefaultSrsScheduler
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsScheduler
import ua.syt0r.kanji.core.srs.fsrs.DefaultFsrsScheduler
import ua.syt0r.kanji.core.srs.fsrs.Fsrs5
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.user_data.database.DatabaseConnection
import ua.syt0r.kanji.core.user_data.database.DefaultUserDataDatabaseManager
import ua.syt0r.kanji.core.user_data.database.FsrsCardRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.database.UserDataDatabaseContract
import ua.syt0r.kanji.core.user_data.database.sqldelight.SqlDelightFsrsCardRepository
import ua.syt0r.kanji.core.user_data.database.sqldelight.SqlDelightReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.sqldelight.SqlDelightVocabPracticeRepository
import ua.syt0r.kanji.core.user_data.database.use_case.UpdateLocalDataTimestampUseCase
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.BasePracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import java.io.File
import kotlin.time.Duration

class FakeTimeUtils(var instant: Instant) : TimeUtils {
    override fun now(): Instant = instant
    override fun getCurrentTime(): LocalDateTime = error("Not used by the practice queue")
}

sealed interface TestQueueState {
    data object Loading : TestQueueState
    data class Review(
        val key: String,
        val repeats: Int,
        val card: SrsCard,
        val progress: PracticeQueueProgress,
        val answers: PracticeAnswers,
        val showing: CardShowing
    ) : TestQueueState

    data class Summary(val keys: List<String>) : TestQueueState
}

data class TestQueueItem(
    override val srsCardKey: SrsCardKey,
    override val srsCard: SrsCard,
    override val deckId: Long,
    override val repeats: Int,
    override val totalMistakes: Int,
    override val data: Deferred<Any>,
    override val showing: CardShowing
) : PracticeQueueItem<TestQueueItem> {
    override fun copyForRepeat(answer: PracticeAnswer, showing: CardShowing) = copy(
        showing = showing,
        srsCard = answer.srsAnswer.card,
        repeats = repeats + 1,
        totalMistakes = totalMistakes + answer.mistakes
    )
}

data class TestSummaryItem(
    val key: String,
    override val totalReviews: Deferred<Int>,
    override val nextInterval: Duration
) : PracticeSummaryItem

class TestQueue(
    scope: CoroutineScope,
    timeUtils: TimeUtils,
    srsScheduler: SrsScheduler,
    srsCardRepository: SrsCardRepository,
    reviewHistoryRepository: ReviewHistoryRepository,
    sessionRecorder: PracticeSessionRecorder = PracticeSessionRecorder.NoOp,
    random: kotlin.random.Random = kotlin.random.Random,
) : BasePracticeQueue<TestQueueState, String, TestQueueItem, TestSummaryItem>(
    practiceScope = scope,
    timeUtils = timeUtils,
    srsScheduler = srsScheduler,
    srsCardRepository = srsCardRepository,
    reviewHistoryRepository = reviewHistoryRepository,
    analyticsManager = NoOpAnalytics,
    sessionRecorder = sessionRecorder,
    random = random
) {

    override suspend fun String.toQueueItem(): TestQueueItem {
        val key = SrsCardKey(this, PRACTICE_TYPE)
        val srsCard = srsCardRepository.get(key) ?: srsScheduler.newCard()
        return TestQueueItem(
            srsCardKey = key,
            srsCard = srsCard,
            deckId = 1,
            repeats = 0,
            totalMistakes = 0,
            data = CompletableDeferred(Unit),
            showing = newShowing(srsCard)
        )
    }

    override fun createSummaryItem(queueItem: TestQueueItem, totalReviews: Deferred<Int>) =
        TestSummaryItem(queueItem.srsCardKey.itemKey, totalReviews, queueItem.srsCard.interval)

    override fun getLoadingState(): TestQueueState = TestQueueState.Loading

    override suspend fun getReviewState(item: TestQueueItem, answers: PracticeAnswers) =
        TestQueueState.Review(
            key = item.srsCardKey.itemKey,
            repeats = item.repeats,
            card = item.srsCard,
            progress = getProgress(),
            answers = answers,
            showing = item.showing
        )

    override fun getSummaryState(): TestQueueState =
        TestQueueState.Summary(summaryItems.keys.map { it.itemKey })

    companion object {
        const val PRACTICE_TYPE = 11L
    }

}

private object NoOpAnalytics : AnalyticsManager {
    override fun setAnalyticsEnabled(enabled: Boolean) = Unit
    override fun setScreen(screenName: String) = Unit
    override fun sendEvent(
        eventName: String,
        parametersBuilder: MutableMap<String, Any>.() -> Unit
    ) = Unit
}

class DelegatingSessionRecorder : PracticeSessionRecorder {
    var delegate: PracticeSessionRecorder = PracticeSessionRecorder.NoOp
    override fun onReviewStarted(sessionStart: Instant) = delegate.onReviewStarted(sessionStart)
    override fun onSessionEnded(sessionStart: Instant, endedAt: Instant) =
        delegate.onSessionEnded(sessionStart, endedAt)

    override fun onSessionReopened(sessionStart: Instant) = delegate.onSessionReopened(sessionStart)
}

/** A queue on an in-memory database, using the app's real repositories and scheduler. */
class PracticeQueueFixture(startTime: Instant) {

    // A file, because an in-memory database shares one connection between the queue's writes and
    // the test's own queries. JdbcSqliteDriver keeps a connection per thread for files.
    private val databaseFile = File.createTempFile("kd-queue-test", ".sqlite").apply { deleteOnExit() }
    private fun newDriver(): SqlDriver = JdbcSqliteDriver("jdbc:sqlite:${databaseFile.absolutePath}")

    val driver: SqlDriver = newDriver().also { UserDataDatabase.Schema.create(it) }
    val timeUtils = FakeTimeUtils(startTime)
    val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val manager = DefaultUserDataDatabaseManager(
        databasePlatformHandler = object : UserDataDatabaseContract.PlatformHandler {
            override suspend fun newConnection() =
                newDriver().let { DatabaseConnection(it, UserDataDatabase(it)) }

            override fun getDatabaseAsFile(): PlatformFile = error("Not used")
            override suspend fun replaceDatabaseFile(content: ByteReadChannel) = error("Not used")
        },
        updateLocalDataTimestampUseCase = object : UpdateLocalDataTimestampUseCase {
            override suspend fun invoke() = Unit
        }
    )

    private val fsrsRepository = SqlDelightFsrsCardRepository(manager)
    val srsCardRepository: SrsCardRepository = DefaultSrsCardRepository(fsrsRepository)

    val srsScheduler: SrsScheduler = DefaultSrsScheduler(DefaultFsrsScheduler(Fsrs5()))
    val reviewHistoryRepository: ReviewHistoryRepository = SqlDelightReviewHistoryRepository(manager)

    val fsrsCardRepository: FsrsCardRepository = fsrsRepository
    val vocabPracticeRepository: VocabPracticeRepository = SqlDelightVocabPracticeRepository(manager)
    val queueSessionRecorder = DelegatingSessionRecorder()

    val queue = TestQueue(
        scope = scope,
        sessionRecorder = queueSessionRecorder,
        timeUtils = timeUtils,
        srsScheduler = srsScheduler,
        srsCardRepository = srsCardRepository,
        reviewHistoryRepository = reviewHistoryRepository
    )

    /** The state after the last card: loading for a moment, until its summary is worked out. */
    suspend fun finishedState(): TestQueueState {
        waitUntil { queue.state.value !is TestQueueState.Loading }
        return queue.state.value
    }

    suspend fun currentReview(): TestQueueState.Review = withTimeout(5_000) {
        queue.state.first { it is TestQueueState.Review } as TestQueueState.Review
    }

    fun historyCount(): Long = driver.queryLong("SELECT COUNT(*) FROM review_history;")

    /** Grades the current card and waits for the review to be saved. */
    suspend fun grade(pick: PracticeAnswers.() -> PracticeAnswer) {
        val countBefore = historyCount()
        // The queue ignores answers within 500ms of the last one, by wall clock
        delay(520)
        queue.submitAnswer(currentReview().answers.pick())
        waitUntil { historyCount() == countBefore + 1 }
    }

    suspend fun waitUntil(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) delay(5)
    }

}
