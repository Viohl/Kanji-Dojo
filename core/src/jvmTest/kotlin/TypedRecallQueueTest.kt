import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.Instant
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.DefaultVocabPracticeQueue
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueItemDescriptor
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** "Type readings I know well" on the real vocab queue. */
class TypedRecallQueueTest {

    private val startTime = Instant.fromEpochMilliseconds(1_800_000_000_000)
    private lateinit var fixture: PracticeQueueFixture

    @BeforeTest
    fun setup() {
        ensureTestKoinStarted()
        fixture = PracticeQueueFixture(startTime)
    }

    private fun queue(random: Random): DefaultVocabPracticeQueue =
        vocabReadingQueue(fixture, { twoPartReadingData(it.answerByTyping) }, random)

    private fun descriptor(wordId: Long = 1, deckTypes: Boolean = false, setting: Boolean = true) =
        VocabPracticeQueueItemDescriptor.ReadingPicker(
            cardId = wordId,
            deckId = 1,
            showMeaning = true,
            answerByTyping = deckTypes,
            typedRecallKnown = setting
        )

    private suspend fun firstShowing(
        stabilityDays: Double?,
        descriptor: VocabPracticeQueueItemDescriptor.ReadingPicker,
        random: Random = ZeroRandom
    ): MutableVocabReviewState.Reading {
        if (stabilityDays != null) fixture.insertReadingCardInReview(descriptor.cardId, stabilityDays)
        val queue = queue(random)
        queue.initialize(listOf(descriptor))
        return queue.review().state as MutableVocabReviewState.Reading
    }

    @Test
    fun aCardBelowTwentyOneDaysIsNeverSwitched(): Unit = runBlocking {
        // Every draw is 0, so any chance above 0 would switch it
        for ((index, stability) in listOf(1.0, 10.0, 20.9, 21.0).withIndex()) {
            val state = firstShowing(stability, descriptor(wordId = index + 1L))
            assertFalse(state.answerByTyping, "stability $stability")
            assertFalse(state.isTypedRecall)
        }
        // New cards neither
        val new = firstShowing(null, descriptor(wordId = 99))
        assertFalse(new.answerByTyping)
    }

    @Test
    fun aWellKnownCardIsTypedForTheWholeCard(): Unit = runBlocking {
        val state = firstShowing(200.0, descriptor())
        assertTrue(state.answerByTyping)
        assertTrue(state.isTypedRecall)

        // Every part is typed: a typed answer waits before the next part, as in a typing deck
        state.answerCurrentPart("しつ")
        assertTrue(state.isAwaitingNextPart.value)
        state.continueToNextPart()
        state.answerCurrentPart("もん")
        assertTrue(state.isRevealed.value)
        assertTrue(state.partAnswers.value.all { it.isCorrect })
    }

    @Test
    fun theSettingOffNeverSwitches(): Unit = runBlocking {
        val state = firstShowing(200.0, descriptor(setting = false))
        assertFalse(state.answerByTyping)
        assertFalse(state.isTypedRecall)
    }

    @Test
    fun aDeckWithTypingOnIsUnaffectedByTheSetting(): Unit = runBlocking {
        for ((index, setting) in listOf(true, false).withIndex()) {
            for ((offset, stability) in listOf(1.0, 200.0).withIndex()) {
                val state = firstShowing(
                    stability,
                    descriptor(wordId = 10L * (index + 1) + offset, deckTypes = true, setting = setting)
                )
                assertTrue(state.answerByTyping)
                // Typed as the deck always is, so no label
                assertFalse(state.isTypedRecall)
            }
        }
    }

    @Test
    fun theChoiceHoldsThroughUndoWithinTheCard(): Unit = runBlocking {
        val state = firstShowing(200.0, descriptor())
        state.answerCurrentPart("しつ")
        state.continueToNextPart()
        assertTrue(state.undoLastPart())
        assertTrue(state.answerByTyping)
        assertTrue(state.isTypedRecall)
    }

    @Test
    fun theChoiceHoldsWhenUndoBringsAGradedCardBack(): Unit = runBlocking {
        // A chance of a half: across seeds both outcomes come up, and each must survive an undo
        val outcomes = mutableSetOf<Boolean>()
        for (seed in 1..6) {
            setup()
            fixture.insertReadingCardInReview(1, 200.0)
            val queue = queue(Random(seed))
            queue.initialize(listOf(descriptor(), descriptor(wordId = 2)))
            val shown = queue.review()
            val typed = (shown.state as MutableVocabReviewState.Reading).answerByTyping
            outcomes += typed

            delay(520)
            queue.submitAnswer(shown.answers.good)
            fixture.waitUntil { fixture.historyCount() == 1L }
            queue.undo()
            val back = withTimeout(5_000) {
                queue.state.first {
                    it is VocabPracticeQueueState.Review && it.state !== shown.state &&
                            it.showing.card == shown.showing.card
                } as VocabPracticeQueueState.Review
            }
            assertNotSame(shown.state, back.state)
            assertEquals(typed, (back.state as MutableVocabReviewState.Reading).answerByTyping, "seed $seed")
        }
        assertEquals(setOf(true, false), outcomes)
    }

}
