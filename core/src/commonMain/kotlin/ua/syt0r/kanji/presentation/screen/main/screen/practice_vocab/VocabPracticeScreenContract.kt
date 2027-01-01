package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import kotlinx.coroutines.flow.StateFlow
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationCardsSelectorState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import kotlin.time.Duration

interface VocabPracticeScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        val canUndo: StateFlow<Boolean>

        /** Whether example sentences show furigana; remembered between sessions. */
        val sentenceFurigana: StateFlow<Boolean>

        fun initialize(configuration: VocabPracticeScreenConfiguration)
        fun configure()

        fun setSentenceFurigana(show: Boolean)

        fun revealFlashcard()
        fun submitReadingPickerAnswer(answer: String)
        fun submitReadingDontKnow()
        fun continueToNextReadingPart()
        fun submitQuizAnswer(answer: String)
        fun submitQuizDontKnow()
        fun next(answer: PracticeAnswer)
        fun undo()
        fun finishPractice()

    }

    sealed interface ScreenState {

        object Loading : ScreenState

        data class Configuration(
            val practiceType: ScreenVocabPracticeType,
            val cardsSelectorState: PracticeConfigurationCardsSelectorState,
            val flashcard: VocabPracticeConfiguration.Flashcard,
            val readingPicker: VocabPracticeConfiguration.ReadingPicker,
            val writing: VocabPracticeConfiguration.Writing,
            val meaningQuiz: VocabPracticeConfiguration.Quiz,
            val reverseQuiz: VocabPracticeConfiguration.Quiz,
            /** "Play word audio after answering", from Settings; null for writing, which never plays by itself. */
            val playAudio: MutableState<Boolean>? = null
        ) : ScreenState

        data class Review(
            val state: State<VocabPracticeReviewState>
        ) : ScreenState

        data class Summary(
            val sessionStart: kotlinx.datetime.Instant,
            val practiceDuration: Duration,
            val results: List<VocabSummaryItem>
        ) : ScreenState

    }

}