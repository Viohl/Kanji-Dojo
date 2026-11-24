import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerMode
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticePartAnswer
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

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
            queue.recordPartAnswer(PracticePartAnswer("食", "た", "しょく"))
            timeUtils.instant += 4_000.milliseconds
            queue.recordPartAnswer(PracticePartAnswer("食", "しょく", "しょく")) // A re-pick
            grade { good }

            assertEquals(listOf("a|食|た|しょく|1500|1"), answerRows())
            // review_history.duration still runs from the card appearing to the grade
            assertEquals(
                5_500,
                driver.queryLong("SELECT duration FROM review_history WHERE key = 'a';")
            )
        }
    }

    private fun partRows(): List<String> = fixture.driver.queryList(
        """
        SELECT part_index, tested_part, chosen_answer, correct_answer, answer_ms, answer_mode
        FROM review_answer ORDER BY timestamp, part_index;
        """.trimIndent()
    ) { cursor -> (0..5).joinToString("|") { cursor.getString(it).orEmpty() } }

    @Test
    fun everyPartGetsARowTimedFromThePreviousAnswer(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a"))
            currentReview()

            timeUtils.instant += 1_500.milliseconds
            queue.recordPartAnswer(PracticePartAnswer("質", "しち", "しつ", partIndex = 0))
            timeUtils.instant += 700.milliseconds
            queue.recordPartAnswer(PracticePartAnswer("問", "もん", "もん", partIndex = 1))
            timeUtils.instant += 300.milliseconds
            queue.recordPartAnswer(PracticePartAnswer("問", "もう", "もん", partIndex = 1)) // A re-pick
            grade { good }

            assertEquals(
                listOf("0|質|しち|しつ|1500|pick", "1|問|もん|もん|700|pick"),
                partRows()
            )
            assertEquals(1, historyCount())
            assertEquals(
                1,
                driver.queryLong(
                    """
                    SELECT COUNT(*) FROM review_answer a JOIN review_history h
                    ON h.key = a.key AND h.practice_type = a.practice_type AND h.timestamp = a.timestamp
                    WHERE a.part_index = 1;
                    """.trimIndent()
                )
            )
        }
    }

    @Test
    fun typedAnswersAreLoggedAsTyped(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a"))
            currentReview()
            queue.recordPartAnswer(
                PracticePartAnswer("質", " シツ", "しつ", mode = ReviewAnswerMode.Typed)
            )
            grade { good }
            assertEquals(listOf("0|質| シツ|しつ|0|typed"), partRows())
        }
    }

    @Test
    fun undoRemovesEveryPartOfTheReview(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            currentReview()
            queue.recordPartAnswer(PracticePartAnswer("質", "しつ", "しつ", partIndex = 0))
            queue.recordPartAnswer(PracticePartAnswer("問", "もん", "もん", partIndex = 1))
            grade { easy }

            queue.recordPartAnswer(PracticePartAnswer("学", "がっ", "がっ", partIndex = 0))
            grade { easy }
            assertEquals(3, driver.queryLong("SELECT COUNT(*) FROM review_answer;"))

            queue.undo()
            waitUntil { historyCount() == 1L }
            assertEquals(listOf("0|質|しつ|しつ|0|pick", "1|問|もん|もん|0|pick"), partRows())

            queue.undo()
            waitUntil { historyCount() == 0L }
            assertEquals(emptyList(), partRows())
        }
    }

    @Test
    fun partsAnsweredBeforeAnUndoAreForgotten(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            currentReview()
            grade { easy }

            // Halfway through the next card, undo goes back to the first one
            queue.recordPartAnswer(PracticePartAnswer("質", "しち", "しつ", partIndex = 0))
            queue.undo()
            waitUntil { historyCount() == 0L }

            grade { easy }
            assertEquals(emptyList(), partRows())
        }
    }

    @Test
    fun cardsWithoutAnAnswerAddNoRow(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            currentReview()
            queue.recordPartAnswer(PracticePartAnswer("食", "た", "しょく"))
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
            queue.recordPartAnswer(PracticePartAnswer("食", "た", "しょく"))
            grade { again }

            timeUtils.instant += 1.days
            currentReview()
            queue.recordPartAnswer(PracticePartAnswer("食", "しょく", "しょく"))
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

    @Test
    fun narrowingIsLoggedPerPart(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a"))
            currentReview()
            queue.recordPartAnswer(PracticePartAnswer("質", "しつ", "しつ", 0, narrowed = true))
            queue.recordPartAnswer(PracticePartAnswer("問", "もん", "もん", 1))
            grade { hard }
            assertEquals(
                listOf("0|1", "1|0"),
                driver.queryList("SELECT part_index, narrowed FROM review_answer ORDER BY part_index;") {
                    "${it.getLong(0)}|${it.getLong(1)}"
                }
            )
        }
    }

    @Test
    fun showingIsDrawnOncePerShowing(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            val first = currentReview().showing

            // Undo brings the same showing back, draws and all
            grade { good }
            waitUntil { queue.canUndo.value }
            undoAndWait()
            assertEquals("a", currentReview().key)
            assertSame(first, currentReview().showing)

            // A card back after Again is a new showing, of the card as it now is
            grade { again }
            grade { good }
            timeUtils.instant += 1.days
            val repeat = currentReview()
            assertEquals("a", repeat.key)
            assertNotSame(first, repeat.showing)
            assertEquals(repeat.card, repeat.showing.card)
        }
    }

    private fun TestQueueState.Review.summaryLine() =
        "$key repeats=$repeats pending=${progress.pending} repeating=${progress.repeats} done=${progress.completed}"

    /** Every column of the card, or null when there is no row. */
    private fun PracticeQueueFixture.cardRow(key: String): String? = driver.queryList(
        """
        SELECT status, stability, difficulty, lapses, repeats, last_review, interval
        FROM fsrs_card WHERE key = '$key';
        """.trimIndent()
    ) {
        "${it.getLong(0)}|${it.getDouble(1)}|${it.getDouble(2)}|${it.getLong(3)}|" +
                "${it.getLong(4)}|${it.getLong(5)}|${it.getLong(6)}"
    }.singleOrNull()

    private suspend fun PracticeQueueFixture.undoAndWait() {
        val count = historyCount()
        queue.undo()
        waitUntil { historyCount() == count - 1 }
        // The state changes just after the rows do
        waitUntil { queue.state.value !is TestQueueState.Loading }
        delay(50)
    }

    private fun PracticeQueueFixture.insertExistingCard(key: String) = driver.execAll(
        """
        INSERT INTO fsrs_card(key, practice_type, status, stability, difficulty, lapses, repeats, last_review, interval)
        VALUES ('$key', ${TestQueue.PRACTICE_TYPE}, 2, 12.5, 4.25, 3, 6, ${startTime.toEpochMilliseconds() - 86400000}, 86400000);
        """
    )

    @Test
    fun undoIsOnlyAvailableAfterAGrade(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            currentReview()
            assertFalse(queue.canUndo.value)

            // Does nothing, without failing, when there is nothing to undo
            queue.undo()
            assertEquals("a", currentReview().key)

            grade { good }
            waitUntil { queue.canUndo.value }

            undoAndWait()
            assertFalse(queue.canUndo.value)
        }
    }

    @Test
    fun undoingANewCardRemovesEveryTrace(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            val before = currentReview()
            queue.recordPartAnswer(PracticePartAnswer("食", "た", "しょく"))
            grade { easy }
            assertEquals(1, answerRows().size)
            assertNotNull(cardRow("a"))

            undoAndWait()

            assertNull(cardRow("a"))
            assertNull(srsCardRepository.get(SrsCardKey("a", TestQueue.PRACTICE_TYPE)))
            assertEquals(0, historyCount())
            assertEquals(emptyList(), answerRows())

            val after = currentReview()
            assertEquals(before.summaryLine(), after.summaryLine())
            assertEquals(before.card, after.card)
        }
    }

    @Test
    fun undoRestoresAnExistingCardExactly(): Unit = runBlocking {
        fixture.apply {
            insertExistingCard("a")
            val rowBefore = cardRow("a")
            queue.initialize(listOf("a"))
            currentReview()

            timeUtils.instant += 1.days
            grade { again }
            assertNotEquals(rowBefore, cardRow("a"))

            undoAndWait()

            assertEquals(rowBefore, cardRow("a"))
            assertEquals(0, historyCount())
        }
    }

    @Test
    fun severalUndosGoBackToTheStartOfTheSession(): Unit = runBlocking {
        fixture.apply {
            insertExistingCard("b")
            val rowOfB = cardRow("b")
            queue.initialize(listOf("a", "b", "c"))

            grade { easy }
            grade { easy }
            grade { easy }
            assertIs<TestQueueState.Summary>(queue.state.value)

            undoAndWait()
            assertEquals("c repeats=0 pending=1 repeating=0 done=2", currentReview().summaryLine())
            undoAndWait()
            assertEquals("b repeats=0 pending=2 repeating=0 done=1", currentReview().summaryLine())
            assertEquals(rowOfB, cardRow("b"))
            undoAndWait()
            assertEquals("a repeats=0 pending=3 repeating=0 done=0", currentReview().summaryLine())

            assertEquals(0, historyCount())
            assertNull(cardRow("a"))
            assertEquals(rowOfB, cardRow("b"))
            assertNull(cardRow("c"))
            assertFalse(queue.canUndo.value)

            // Nothing earlier than the session is touched
            queue.undo()
            delay(50)
            assertEquals(rowOfB, cardRow("b"))
        }
    }

    @Test
    fun undoingARepeatRestoresTheStateAfterTheEarlierGrade(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a"))
            grade { again }
            val rowAfterFirstGrade = cardRow("a")
            val reviewAfterFirstGrade = currentReview()

            timeUtils.instant += 1.days
            grade { easy }
            assertIs<TestQueueState.Summary>(queue.state.value)

            undoAndWait()

            assertEquals(rowAfterFirstGrade, cardRow("a"))
            assertEquals(1, historyCount())
            val review = currentReview()
            assertEquals("a repeats=1 pending=0 repeating=1 done=0", review.summaryLine())
            assertEquals(reviewAfterFirstGrade.card, review.card)
        }
    }

    @Test
    fun undoneItemComesBackEvenIfAnotherIsDue(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            grade { again } // "a" comes back after a minute
            assertEquals("b", currentReview().key)

            timeUtils.instant += 2.minutes
            grade { easy }
            assertEquals("a", currentReview().key)

            undoAndWait()
            assertEquals("b", currentReview().key)
        }
    }

    @Test
    fun undoFromTheSummaryAllowsGradingAgain(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a"))
            grade { easy }
            assertEquals(TestQueueState.Summary(listOf("a")), queue.state.value)

            undoAndWait()
            assertEquals("a repeats=0 pending=1 repeating=0 done=0", currentReview().summaryLine())

            grade { easy }
            assertEquals(TestQueueState.Summary(listOf("a")), queue.state.value)
            assertEquals(1, historyCount())
        }
    }

    @Test
    fun undoStraightAfterAGradeIsNotDropped(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            delay(520)
            queue.submitAnswer(currentReview().answers.good)
            queue.undo() // Waits its turn, even though the grade may still be saving

            waitUntil { !queue.canUndo.value && historyCount() == 0L }
            delay(50)
            assertEquals("a", currentReview().key)
            assertNull(cardRow("a"))
        }
    }


    @Test
    fun discardingTheCurrentCardSkipsItWithoutAReviewOrACardChange(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b"))
            assertEquals("a", currentReview().key)

            queue.discardCurrent(SrsCardKey("a", 11L))
            waitUntil { (queue.state.value as? TestQueueState.Review)?.key == "b" }

            assertEquals(0, historyCount())
            assertEquals(0, driver.queryLong("SELECT COUNT(*) FROM fsrs_card;"))
            assertFalse(queue.canUndo.value)

            grade { good }
            assertEquals(1, historyCount())
        }
    }


    @Test
    fun aDiscardIsNotUndoneByUndoAndAStaleDiscardChangesNothing(): Unit = runBlocking {
        fixture.apply {
            queue.initialize(listOf("a", "b", "c"))
            currentReview()
            grade { easy }
            waitUntil { (queue.state.value as? TestQueueState.Review)?.key == "b" }

            // A discard for a card that isn't on screen does nothing
            queue.discardCurrent(SrsCardKey("c", 11L))
            delay(100)
            assertEquals("b", (queue.state.value as TestQueueState.Review).key)

            queue.discardCurrent(SrsCardKey("b", 11L))
            waitUntil { (queue.state.value as? TestQueueState.Review)?.key == "c" }

            queue.undo()
            waitUntil { (queue.state.value as? TestQueueState.Review)?.key == "a" }
            // The undone grade is back on screen; the hidden card does not come with it
            grade { easy }
            assertEquals("c", (queue.state.value as TestQueueState.Review).key)
        }
    }

}
