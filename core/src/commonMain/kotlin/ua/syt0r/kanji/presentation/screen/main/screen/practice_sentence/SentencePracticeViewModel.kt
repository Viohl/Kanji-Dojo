package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.sentences.SentenceSrsManager
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeQueueProgress
import kotlin.time.Duration

interface SentencePracticeScreenContract {

    interface ViewModel {
        val state: StateFlow<ScreenState>
        val canUndo: StateFlow<Boolean>

        fun initialize()
        fun reveal()
        fun next(answer: PracticeAnswer)
        fun undo()
        fun hideCurrent()
        fun finishPractice()
    }

    data class ReviewScreenState(
        val review: SentenceReviewState,
        val progress: PracticeQueueProgress,
        val answers: PracticeAnswers
    )

    sealed interface ScreenState {
        data object Loading : ScreenState

        /** Nothing is due and no new sentence is at the learner's level. */
        data object Empty : ScreenState

        data class Review(val state: State<ReviewScreenState>) : ScreenState

        data class Summary(
            val sessionStart: Instant,
            val practiceDuration: Duration,
            val results: List<SentenceSummaryItem>
        ) : ScreenState
    }

}

class SentencePracticeViewModel(
    private val viewModelScope: CoroutineScope,
    private val sentenceSrsManager: SentenceSrsManager,
    private val practiceQueue: SentencePracticeQueue,
    private val suspendedSentenceRepository: SuspendedSentenceRepository,
    private val practicePreferences: PreferencesContract.PracticePreferences,
    private val speech: JapaneseSpeech,
    private val timeUtils: TimeUtils
) : SentencePracticeScreenContract.ViewModel {

    private val _state = MutableStateFlow<SentencePracticeScreenContract.ScreenState>(
        SentencePracticeScreenContract.ScreenState.Loading
    )
    override val state: StateFlow<SentencePracticeScreenContract.ScreenState> = _state
    override val canUndo: StateFlow<Boolean> = practiceQueue.canUndo

    private var started = false
    private val hiding = mutableSetOf<Long>()
    private var reviewState: androidx.compose.runtime.MutableState<SentenceQueueState.Review>? = null

    override fun initialize() {
        if (started) return
        started = true
        viewModelScope.launch {
            val plan = sentenceSrsManager.getPlan()
            val ids = plan.dueIds + plan.newSentences.map { it.sentence.tatoebaId }
            if (ids.isEmpty()) {
                _state.value = SentencePracticeScreenContract.ScreenState.Empty
                return@launch
            }
            practiceQueue.setNewWords(
                plan.newSentences.mapNotNull { c -> c.newWord?.let { c.sentence.tatoebaId to it } }.toMap()
            )
            practiceQueue.initialize(ids)
            practiceQueue.state.onEach { apply(it) }.launchIn(viewModelScope)
        }
    }

    override fun reveal() {
        val review = reviewState?.value?.state ?: return
        if (review.revealed.value) return
        review.revealed.value = true
        // Only once revealed, so the sound never gives the sentence away
        if (speech.isAvailable.value) {
            viewModelScope.launch {
                if (practicePreferences.vocabAutoPlayAudio.get()) speech.speak(review.data.speechText)
            }
        }
    }

    override fun next(answer: PracticeAnswer) {
        viewModelScope.launch { practiceQueue.submitAnswer(answer) }
    }

    override fun undo() {
        viewModelScope.launch { practiceQueue.undo() }
    }

    override fun hideCurrent() {
        val review = reviewState?.value?.state ?: return
        if (!review.revealed.value || !hiding.add(review.data.tatoebaId)) return
        viewModelScope.launch {
            suspendedSentenceRepository.suspend(review.data.tatoebaId, timeUtils.now())
            practiceQueue.discardCurrent(review.data.tatoebaId)
            hiding.remove(review.data.tatoebaId)
        }
    }

    override fun finishPractice() {
        practiceQueue.immediateFinish()
    }

    private fun apply(queueState: SentenceQueueState) {
        when (queueState) {
            SentenceQueueState.Loading -> _state.value = SentencePracticeScreenContract.ScreenState.Loading

            is SentenceQueueState.Review -> {
                val holder = reviewState
                if (holder == null) reviewState = mutableStateOf(queueState) else holder.value = queueState
                if (_state.value !is SentencePracticeScreenContract.ScreenState.Review) {
                    val current = reviewState!!
                    _state.value = SentencePracticeScreenContract.ScreenState.Review(
                        derivedStateOf {
                            current.value.let {
                                SentencePracticeScreenContract.ReviewScreenState(it.state, it.progress, it.answers)
                            }
                        }
                    )
                }
            }

            is SentenceQueueState.Summary -> _state.value = SentencePracticeScreenContract.ScreenState.Summary(
                sessionStart = queueState.sessionStart,
                practiceDuration = queueState.duration,
                results = queueState.items
            )
        }
    }

}
