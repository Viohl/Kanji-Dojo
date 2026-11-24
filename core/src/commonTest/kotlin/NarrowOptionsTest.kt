import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeItemData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPart
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.narrowedAwayOptions
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.suggestsHardAfterNarrowing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** "Narrow the options after a pause": what fades, the part timer, and the suggested grade. */
class NarrowOptionsTest {

    @Test
    fun theLowestRankedWrongOptionsFade() {
        assertEquals(setOf("d", "e"), narrowedAwayOptions(listOf("a", "b", "c", "d", "e")))
        assertEquals(setOf("c", "d"), narrowedAwayOptions(listOf("a", "b", "c", "d")))
    }

    @Test
    fun withFiveWrongOptionsTwoFade() {
        assertEquals(2, narrowedAwayOptions(listOf("a", "b", "c", "d", "e")).size)
    }

    @Test
    fun withOneWrongOptionNoneFade() {
        assertEquals(emptySet(), narrowedAwayOptions(listOf("a")))
        assertEquals(emptySet(), narrowedAwayOptions(emptyList()))
    }

    @Test
    fun theCorrectOptionNeverFadesWhateverItsShownPlace() {
        // Shown order differs from rank; the correct one is never among the wrong ones
        val part = VocabReadingPart(
            compoundIndex = 0,
            text = "質",
            correctAnswer = "しつ",
            answers = listOf("ひつ", "しつ", "じつ", "しち", "しゅ", "ち"),
            rankedDistractors = listOf("しち", "じつ", "ひつ", "しゅ", "ち")
        )
        assertEquals(setOf("しゅ", "ち"), part.narrowedAway)
        assertFalse("しつ" in part.narrowedAway)

        // Even if the ranking were to name it
        val odd = part.copy(rankedDistractors = listOf("しち", "じつ", "ひつ", "しゅ", "ち", "しつ"))
        assertFalse("しつ" in odd.narrowedAway)
    }

    private fun answer(isCorrect: Boolean, narrowed: Boolean) = VocabReadingPartAnswer(
        part = VocabReadingPart(0, "質", "しつ", listOf("しつ", "しち")),
        answer = if (isCorrect) "しつ" else "しち",
        isCorrect = isCorrect,
        narrowed = narrowed
    )

    @Test
    fun hardIsSuggestedOnlyWhenEveryPartIsRightAndOneNarrowed() {
        assertTrue(suggestsHardAfterNarrowing(listOf(answer(true, false), answer(true, true))))
        assertTrue(suggestsHardAfterNarrowing(listOf(answer(true, true))))
        assertFalse(suggestsHardAfterNarrowing(listOf(answer(true, false), answer(true, false))))
        assertFalse(suggestsHardAfterNarrowing(listOf(answer(false, true), answer(true, true))))
        assertFalse(suggestsHardAfterNarrowing(listOf(answer(true, true), answer(false, false))))
        assertFalse(suggestsHardAfterNarrowing(emptyList()))
    }

    private val twoOptionLastPart = VocabReadingPart(1, "問", "もん", listOf("もん", "ぶん"))

    private fun state(
        narrowAfter: Duration?,
        typing: Boolean = false,
        typedRecall: Boolean = false,
        lastPart: VocabReadingPart = twoOptionLastPart
    ) =
        VocabPracticeItemData.Reading(
            revealedReading = FuriganaString(
                listOf(FuriganaStringCompound("質", "しつ"), FuriganaStringCompound("問", "もん"))
            ),
            parts = listOf(
                VocabReadingPart(0, "質", "しつ", listOf("しつ", "しち", "ひつ", "じつ", "しゅ", "ち")),
                lastPart
            ),
            meaning = "question",
            showMeaning = true,
            answerByTyping = typing,
            exampleSentence = null,
            speechText = "しつもん",
            kanji = emptyList(),
            vocabReference = InfoScreenData.Vocab(null, "質問", "しつもん"),
            narrowOptionsAfter = narrowAfter
        ).toReviewState(CoroutineScope(Dispatchers.Unconfined), typedRecall) as MutableVocabReviewState.Reading

    @Test
    fun thePartTimerCountsOnlyTimeOnShowAndNarrowsOnce() {
        val state = state(6.seconds)
        val entry = state.partEntry.value
        assertEquals(6.seconds, state.narrowTimeLeft(entry))
        state.addTimeOnPart(entry, 4.seconds) // then the app went to the background
        assertEquals(2.seconds, state.narrowTimeLeft(entry))
        state.addTimeOnPart(entry, 2.seconds)
        assertEquals(Duration.ZERO, state.narrowTimeLeft(entry))
        state.narrowCurrentPart(entry)
        assertTrue(state.isCurrentPartNarrowed.value)
        assertNull(state.narrowTimeLeft(entry))
    }

    @Test
    fun eachPartStartsFromZeroAndRecordsWhetherItNarrowed() {
        val state = state(6.seconds)
        val first = state.partEntry.value
        state.addTimeOnPart(first, 6.seconds)
        state.narrowCurrentPart(first)
        assertTrue(state.answerCurrentPart("しつ")!!.narrowed)

        val second = state.partEntry.value
        assertNotEquals(first, second)
        assertFalse(state.isCurrentPartNarrowed.value)
        assertEquals(6.seconds, state.narrowTimeLeft(second))
        // A late timer of the first part changes nothing now
        state.addTimeOnPart(first, 5.seconds)
        state.narrowCurrentPart(first)
        assertFalse(state.isCurrentPartNarrowed.value)
        assertEquals(6.seconds, state.narrowTimeLeft(second))

        // Two options: one wrong, nothing to fade, so nothing counts as narrowed
        state.addTimeOnPart(second, 6.seconds)
        state.narrowCurrentPart(second)
        assertFalse(state.isCurrentPartNarrowed.value)
        assertFalse(state.answerCurrentPart("もん")!!.narrowed)
        assertTrue(suggestsHardAfterNarrowing(state.partAnswers.value))
    }

    @Test
    fun undoBackIntoAPartRestartsItWithEveryOptionShown() {
        val state = state(6.seconds)
        state.answerCurrentPart("しつ")
        // Second part: let it run, then take the first answer back
        assertTrue(state.undoLastPart())
        val entry = state.partEntry.value
        assertFalse(state.isCurrentPartNarrowed.value)
        assertEquals(6.seconds, state.narrowTimeLeft(entry))

        state.addTimeOnPart(entry, 6.seconds)
        state.narrowCurrentPart(entry)
        assertTrue(state.isCurrentPartNarrowed.value)
        state.answerCurrentPart("しつ")
        assertTrue(state.undoLastPart())
        assertFalse(state.isCurrentPartNarrowed.value)
        assertEquals(6.seconds, state.narrowTimeLeft(state.partEntry.value))
    }

    @Test
    fun theLastPartStaysNarrowedOnceRevealed() {
        val state = state(
            6.seconds,
            lastPart = VocabReadingPart(1, "問", "もん", listOf("もん", "ぶん", "とん", "もう", "もの"))
        )
        state.answerCurrentPart("しつ")
        val entry = state.partEntry.value
        state.addTimeOnPart(entry, 6.seconds)
        state.narrowCurrentPart(entry)
        assertTrue(state.isCurrentPartNarrowed.value)
        assertEquals(setOf("もう", "もの"), state.currentPart.value.narrowedAway)

        state.answerCurrentPart("もん")
        assertTrue(state.isRevealed.value)
        // The faded options stay faded on the revealed card, and no timer runs any more
        assertTrue(state.isCurrentPartNarrowed.value)
        assertNull(state.narrowTimeLeft(state.partEntry.value))
        assertTrue(state.partAnswers.value.last().narrowed)
    }

    @Test
    fun typedCardsNeverNarrow() {
        val typed = state(6.seconds, typing = true)
        assertNull(typed.narrowOptionsAfter)
        assertNull(typed.narrowTimeLeft(typed.partEntry.value))

        val recalled = state(6.seconds, typedRecall = true)
        assertNull(recalled.narrowOptionsAfter)
        assertNull(recalled.narrowTimeLeft(recalled.partEntry.value))
    }

    @Test
    fun offNeverNarrows() {
        val state = state(null)
        assertNull(state.narrowTimeLeft(state.partEntry.value))
        state.narrowCurrentPart(state.partEntry.value)
        assertFalse(state.isCurrentPartNarrowed.value)
    }

}
