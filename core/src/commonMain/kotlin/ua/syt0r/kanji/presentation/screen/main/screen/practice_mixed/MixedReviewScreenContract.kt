package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed

import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.japanese.KanaReading
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.data.LetterPracticeReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState
import kotlin.time.Duration

interface MixedReviewScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        val canUndo: StateFlow<Boolean>

        /** Whether example sentences show furigana; shared with vocab practice. */
        val sentenceFurigana: StateFlow<Boolean>

        fun initialize()
        fun setSentenceFurigana(show: Boolean)
        fun undo()
        fun finishPractice()

        // Letter cards
        fun submitLetterAnswer(answer: PracticeAnswer)
        fun speakKana(reading: KanaReading)

        // Word cards
        fun revealFlashcard()
        fun submitReadingPickerAnswer(answer: String)
        fun submitReadingDontKnow()
        fun continueToNextReadingPart()
        fun submitQuizAnswer(answer: String)
        fun submitQuizDontKnow()
        fun submitVocabAnswer(answer: PracticeAnswer)
    }

    /** The card on screen, as letter or vocab practice would show it. */
    sealed interface Card {
        data class Letter(val state: LetterPracticeReviewState) : Card
        data class Vocab(val state: VocabPracticeReviewState) : Card
    }

    sealed interface ScreenState {

        data object Loading : ScreenState

        /** Nothing was due when the session was to start. */
        data object Empty : ScreenState

        data class Review(
            val mode: MixedReviewMode,
            val progress: PracticeQueueProgress,
            val card: Card
        ) : ScreenState

        data class Summary(
            val sessionStart: Instant,
            val duration: Duration,
            val items: List<MixedReviewSummaryItem>
        ) : ScreenState {
            /** How many cards of each mode were reviewed, in the order of the modes. */
            val countsByMode: List<Pair<MixedReviewMode, Int>> = MixedReviewMode.entries
                .map { mode -> mode to items.count { it.mode == mode } }
                .filter { it.second > 0 }
        }

    }

}
