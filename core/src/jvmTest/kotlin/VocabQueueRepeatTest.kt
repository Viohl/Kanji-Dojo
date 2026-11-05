import ua.syt0r.kanji.core.folder_sync.PracticeSessionRecorder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.DefaultVocabPracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPart
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.DefaultGetVocabPracticeSummaryItemUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeFlashcardDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQuizDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeReadingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeWritingDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticePartAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartMark
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerMode
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The real vocab queue, with a two-part reading card as the data. */
class VocabQueueRepeatTest {

    private val startTime = Instant.fromEpochMilliseconds(1_800_000_000_000)
    private lateinit var fixture: PracticeQueueFixture
    private lateinit var queue: DefaultVocabPracticeQueue

    private val readingData = VocabPracticeItemData.Reading(
        revealedReading = FuriganaString(
            listOf(FuriganaStringCompound("質", "しつ"), FuriganaStringCompound("問", "もん"))
        ),
        parts = listOf(
            VocabReadingPart(0, "質", "しつ", listOf("しつ", "しち", "ひつ", "じつ")),
            VocabReadingPart(1, "問", "もん", listOf("もん", "ぶん", "とん", "もう"))
        ),
        meaning = "question",
        showMeaning = true,
        answerByTyping = false,
        exampleSentence = null,
        speechText = "しつもん",
        kanji = emptyList(),
        vocabReference = InfoScreenData.Vocab(null, "質問", "しつもん")
    )

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        fixture = PracticeQueueFixture(startTime)
        queue = DefaultVocabPracticeQueue(
            coroutineScope = fixture.scope,
            timeUtils = fixture.timeUtils,
            srsCardRepository = fixture.srsCardRepository,
            srsScheduler = fixture.srsScheduler,
            getFlashcardReviewStateUseCase = object : GetVocabPracticeFlashcardDataUseCase {
                override suspend fun invoke(
                    descriptor: VocabPracticeQueueItemDescriptor.Flashcard
                ) = error("Not used")
            },
            getReadingReviewStateUseCase = object : GetVocabPracticeReadingDataUseCase {
                override suspend fun invoke(
                    descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker
                ) = readingData
            },
            getWritingReviewStateUseCase = object : GetVocabPracticeWritingDataUseCase {
                override suspend fun invoke(
                    descriptor: VocabPracticeQueueItemDescriptor.Writing
                ) = error("Not used")
            },
            getQuizReviewStateUseCase = object : GetVocabPracticeQuizDataUseCase {
                override suspend fun invoke(
                    descriptor: VocabPracticeQueueItemDescriptor
                ) = error("Not used")
            },
            getSummaryItemUseCase = DefaultGetVocabPracticeSummaryItemUseCase(),
            reviewHistoryRepository = fixture.reviewHistoryRepository,
            sessionRecorder = PracticeSessionRecorder.NoOp,
            analyticsManager = object : ua.syt0r.kanji.core.analytics.AnalyticsManager {
                override fun setAnalyticsEnabled(enabled: Boolean) = Unit
                override fun setScreen(screenName: String) = Unit
                override fun sendEvent(
                    eventName: String,
                    parametersBuilder: MutableMap<String, Any>.() -> Unit
                ) = Unit
            }
        )
    }

    private suspend fun review() = withTimeout(5_000) {
        queue.state.first { it is VocabPracticeQueueState.Review } as VocabPracticeQueueState.Review
    }

    @Test
    fun cardShownAgainStartsWithNoPartsAnswered(): Unit = runBlocking {
        queue.initialize(
            listOf(VocabPracticeQueueItemDescriptor.ReadingPicker(1, 1, showMeaning = true))
        )

        val first = review()
        val firstState = first.state as MutableVocabReviewState.Reading
        firstState.answerCurrentPart("ひつ") // wrong
        firstState.answerCurrentPart("もん")
        assertEquals(2, firstState.partAnswers.value.size)

        kotlinx.coroutines.delay(520) // answers within 500ms of the last are dropped
        queue.submitAnswer(first.answers.again.copy(mistakes = 1))

        // Again is a learning step, so the card comes straight back as the only one left
        val second = withTimeout(5_000) {
            queue.state.first {
                it is VocabPracticeQueueState.Review && it.state !== firstState
            } as VocabPracticeQueueState.Review
        }
        val secondState = second.state as MutableVocabReviewState.Reading
        assertNotSame(firstState, secondState)
        assertTrue(secondState.partAnswers.value.isEmpty())
        assertFalse(secondState.isRevealed.value)
        assertFalse(secondState.isAwaitingNextPart.value)
        assertEquals(0, secondState.currentPartIndex.value)
        assertTrue(secondState.partMarks.value.values.none {
            it.name == "Right" || it.name == "Wrong"
        })

        // Answering parts correctly now marks them right
        secondState.answerCurrentPart("しつ")
        secondState.answerCurrentPart("もん")
        assertTrue(secondState.partAnswers.value.all { it.isCorrect })
        assertEquals(setOf("Right"), secondState.partMarks.value.values.map { it.name }.toSet())
    }

    @Test
    fun undoInsideACardTakesBackOnePartAndItsLogRow(): Unit = runBlocking {
        queue.initialize(
            listOf(VocabPracticeQueueItemDescriptor.ReadingPicker(1, 1, showMeaning = true))
        )
        val shown = review()
        val state = shown.state as MutableVocabReviewState.Reading

        fun answer(text: String, index: Int) {
            val given = state.answerCurrentPart(text)!!
            queue.recordPartAnswer(
                PracticePartAnswer(given.part.text, given.answer, given.part.correctAnswer, index)
            )
        }

        answer("しつ", 0)
        answer("ぶん", 1) // wrong, and revealed
        assertTrue(state.isRevealed.value)

        assertTrue(state.undoLastPart())
        queue.discardLastPartAnswer()
        assertFalse(state.isRevealed.value)
        assertEquals(1, state.partAnswers.value.size)
        assertEquals(1, state.currentPartIndex.value)
        assertEquals(mapOf(0 to VocabReadingPartMark.Right, 1 to VocabReadingPartMark.Current), state.partMarks.value)

        answer("もん", 1)
        kotlinx.coroutines.delay(520)
        queue.submitAnswer(shown.answers.good)
        fixture.waitUntil { fixture.historyCount() == 1L }

        // Only what stands is logged: the taken-back wrong answer left no row
        val rows = fixture.driver.queryList(
            "SELECT part_index, chosen_answer FROM review_answer ORDER BY part_index;"
        ) { "${it.getLong(0)}|${it.getString(1)}" }
        assertEquals(listOf("0|しつ", "1|もん"), rows)
    }

    @Test
    fun undoWithNothingAnsweredTakesNothingBack() {
        val state = readingData.toReviewState(fixture.scope) as MutableVocabReviewState.Reading
        assertFalse(state.undoLastPart())
    }

    @Test
    fun dontKnowCountsAsWrongAndIsLoggedWithoutAnAnswer(): Unit = runBlocking {
        queue.initialize(
            listOf(VocabPracticeQueueItemDescriptor.ReadingPicker(1, 1, showMeaning = true))
        )
        val shown = review()
        val state = shown.state as MutableVocabReviewState.Reading

        val skipped = state.answerCurrentPartDontKnow()!!
        queue.recordPartAnswer(
            PracticePartAnswer(skipped.part.text, null, skipped.part.correctAnswer, 0, ReviewAnswerMode.Typed)
        )
        assertFalse(skipped.isCorrect)
        assertEquals(mapOf(0 to VocabReadingPartMark.Wrong, 1 to VocabReadingPartMark.Current), state.partMarks.value)
        assertEquals(1, state.currentPartIndex.value)

        state.answerCurrentPartDontKnow()
        assertTrue(state.isRevealed.value)
        assertEquals(listOf(true, true), state.partAnswers.value.map { it.dontKnow })
        assertEquals("", state.selectedAnswer.value!!.selected)

        kotlinx.coroutines.delay(520)
        queue.submitAnswer(shown.answers.again.copy(mistakes = 2))
        fixture.waitUntil { fixture.historyCount() == 1L }

        val rows = fixture.driver.queryList(
            "SELECT part_index, chosen_answer, answer_mode FROM review_answer;"
        ) { "${it.getLong(0)}|${it.getString(1)}|${it.getString(2)}" }
        assertEquals(listOf("0|null|typed"), rows)
    }

}
