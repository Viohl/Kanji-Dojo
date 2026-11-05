import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeFirstAnswer
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

class PracticeQueueTest {

    private val startTime = Instant.fromEpochMilliseconds(1_800_000_000_000)

    private lateinit var fixture: PracticeQueueFixture

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        fixture = PracticeQueueFixture(startTime)
    }

    private fun answerRows(): List<String> = fixture.driver.queryList(
        """
        SELECT a.key, a.tested_part, a.chosen_answer, a.correct_answer, a.answer_ms, h.timestamp = a.timestamp
        FROM review_answer a LEFT JOIN review_history h
        ON h.key = a.key AND h.practice_type = a.practice_type AND h.timestamp = a.timestamp
        ORDER BY a.timestamp;
        """.trimIndent()
    ) { cursor -> (0..5).joinToString("|") { cursor.getString(it).orEmpty() } }

    @Test
    fun firstAnswerIsLoggedWithItsReview(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            currentReview()

            timeUtils.instant += 1_500.milliseconds
            queue.recordFirstAnswer(PracticeFirstAnswer("食", "た", "しょく"))
            timeUtils.instant += 4_000.milliseconds
            queue.recordFirstAnswer(PracticeFirstAnswer("食", "しょく", "しょく")) // A re-pick
            grade { good }

            assertEquals(listOf("a|食|た|しょく|1500|1"), answerRows())
            // review_history.duration still runs from the card appearing to the grade
            assertEquals(
                5_500,
                driver.queryLong("SELECT duration FROM review_history WHERE key = 'a';")
            )
        }
    }

    @Test
    fun cardsWithoutAnAnswerAddNoRow(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            currentReview()
            queue.recordFirstAnswer(PracticeFirstAnswer("食", "た", "しょく"))
            grade { easy }

            // "b" is graded without picking anything, as on other practice types
            grade { easy }

            assertEquals(2, historyCount())
            assertEquals(1, answerRows().size)
        }
    }

    @Test
    fun repeatShowingOfACardLogsItsOwnFirstAnswer(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a"))
            currentReview()
            queue.recordFirstAnswer(PracticeFirstAnswer("食", "た", "しょく"))
            grade { again }

            timeUtils.instant += 1.days
            currentReview()
            queue.recordFirstAnswer(PracticeFirstAnswer("食", "しょく", "しょく"))
            grade { easy }

            assertEquals(2, answerRows().size)
            assertEquals(
                listOf("た", "しょく"),
                driver.queryList("SELECT chosen_answer FROM review_answer ORDER BY timestamp;") {
                    it.getString(0)!!
                }
            )
        }
    }

}
