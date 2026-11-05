import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.VocabReading
import ua.syt0r.kanji.core.srs.LetterPracticeType
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.srs.fsrs.FsrsCard
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardParams
import ua.syt0r.kanji.core.srs.fsrs.FsrsCardStatus
import ua.syt0r.kanji.core.user_data.database.SavedVocabCard
import ua.syt0r.kanji.core.user_data.database.VocabCardData
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisWordStatus
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.WordStudySnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class WordStudyStatusTest {

    private val meet = JapaneseWord(1, VocabReading("会う", "あう", null), listOf("to meet"), emptyList())
    private val station = JapaneseWord(2, VocabReading("駅", "えき", null), listOf("station"), emptyList())
    private val friend = JapaneseWord(3, VocabReading("友達", "ともだち", null), listOf("friend"), emptyList())

    private fun card(status: FsrsCardStatus) = SrsCard(
        FsrsCard(status, FsrsCardParams.New, 1.days, lapses = 0, repeats = 1)
    )

    @Test
    fun vocabCardInReviewMakesAWordKnown() {
        val snapshot = WordStudySnapshot(
            cards = listOf(
                SavedVocabCard(10, 1, VocabCardData("会う", "あう", null, 1)),
                SavedVocabCard(11, 1, VocabCardData("駅", "えき", null, null))
            ),
            srsCards = mapOf(
                VocabPracticeType.ReadingPicker.toSrsKey(10) to card(FsrsCardStatus.Review),
                VocabPracticeType.Flashcard.toSrsKey(11) to card(FsrsCardStatus.Learning)
            )
        )
        assertEquals(TextAnalysisWordStatus.Known, snapshot.status(meet))
        // Matched by reading, but still learning
        assertEquals(TextAnalysisWordStatus.InDeck, snapshot.status(station))
        assertEquals(TextAnalysisWordStatus.New, snapshot.status(friend))
        assertTrue(snapshot.isKnown(meet, "会いました"))
        assertFalse(snapshot.isKnown(station, "駅"))
    }

    @Test
    fun everyKanjiInReviewMakesAWordKnown() {
        val inReview = card(FsrsCardStatus.Review)
        val snapshot = WordStudySnapshot(
            cards = emptyList(),
            srsCards = mapOf(
                LetterPracticeType.Reading.toSrsKey("友") to inReview,
                LetterPracticeType.Reading.toSrsKey("駅") to inReview,
                // Writing doesn't count
                LetterPracticeType.Writing.toSrsKey("達") to inReview
            )
        )
        assertEquals(TextAnalysisWordStatus.Known, snapshot.status(station))
        assertEquals(TextAnalysisWordStatus.New, snapshot.status(friend))
        assertTrue(snapshot.isKnown(null, "駅"))
        // No kanji: nothing to know this way
        assertFalse(snapshot.knowsAllKanji("ともだち"))
    }

}
