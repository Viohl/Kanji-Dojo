package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.toSavedNames
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeConfigurationUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQueueDataUseCase

class VocabPracticeViewModel(
    private val viewModelScope: CoroutineScope,
    private val practicePreferences: PreferencesContract.PracticePreferences,
    private val getConfigurationUseCase: GetVocabPracticeConfigurationUseCase,
    private val getQueueDataUseCase: GetVocabPracticeQueueDataUseCase,
    private val practiceQueue: VocabPracticeQueue,
    private val analyticsManager: AnalyticsManager,
    private val speech: JapaneseSpeech
) : VocabPracticeScreenContract.ViewModel {

    private lateinit var configuration: VocabPracticeScreenConfiguration

    private lateinit var _reviewState: MutableState<VocabPracticeQueueState.Review>
    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)

    override val state: StateFlow<ScreenState>
        get() = _state

    private val cardActions = VocabReviewCardActions(
        scope = viewModelScope,
        practicePreferences = practicePreferences,
        practiceQueue = practiceQueue,
        speech = speech,
        currentCard = { if (::_reviewState.isInitialized) _reviewState.value.state else null }
    )

    override val canUndo: StateFlow<Boolean> = combine(practiceQueue.canUndo, cardActions.hasAnsweredParts) { graded, parts ->
        graded || parts
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _sentenceFurigana = MutableStateFlow(true)
    override val sentenceFurigana: StateFlow<Boolean> = _sentenceFurigana

    init {
        viewModelScope.launch { _sentenceFurigana.value = practicePreferences.vocabSentenceFurigana.get() }
    }

    override fun setSentenceFurigana(show: Boolean) {
        _sentenceFurigana.value = show
        viewModelScope.launch { practicePreferences.vocabSentenceFurigana.set(show) }
    }

    override fun initialize(configuration: VocabPracticeScreenConfiguration) {
        if (this::configuration.isInitialized) return
        this.configuration = configuration

        viewModelScope.launch {
            _state.value = getConfigurationUseCase(configuration)
        }
    }

    override fun configure() {
        val configurationState = _state.value as? ScreenState.Configuration ?: return
        _state.value = ScreenState.Loading

        viewModelScope.launch {
            practicePreferences.apply {
                shuffle.set(configurationState.cardsSelectorState.shuffle.value)
                newCardsOrder.set(configurationState.cardsSelectorState.newCardsOrder.value)
                vocabReadingPickerShowMeaning.set(configurationState.readingPicker.showMeaning.value)
                vocabReadingPickerTypedDeckIds.set(configurationState.readingPicker.updatedTypedDeckIds())
                configurationState.playAudio?.let { vocabAutoPlayAudio.set(it.value) }
                // Only the sides on offer, so that the switch an unopened one replaced keeps counting
                when (configurationState.practiceType) {
                    ScreenVocabPracticeType.Flashcard -> {
                        vocabFlashcardFront.set(configurationState.flashcard.front.value.toSavedNames())
                        vocabFlashcardBack.set(configurationState.flashcard.back.value.toSavedNames())
                    }

                    ScreenVocabPracticeType.MeaningQuiz ->
                        vocabMeaningQuizQuestion.set(configurationState.meaningQuiz.question.value.toSavedNames())

                    ScreenVocabPracticeType.ReverseQuiz ->
                        vocabReverseQuizQuestion.set(configurationState.reverseQuiz.question.value.toSavedNames())

                    ScreenVocabPracticeType.Writing ->
                        vocabWritingQuestion.set(configurationState.writing.question.value.toSavedNames())

                    ScreenVocabPracticeType.ReadingPicker -> Unit
                }
            }

            practiceQueue.initialize(
                items = getQueueDataUseCase(configuration, configurationState)
            )

            practiceQueue.state
                .onEach { applyToScreenState(it) }
                .launchIn(viewModelScope)

            analyticsManager.sendEvent("vocab_practice_configuration") {
                put("practice_type", configuration.practiceType.dataType.srsPracticeType.value)
            }
        }
    }

    override fun revealFlashcard() = cardActions.revealFlashcard()

    override fun submitReadingPickerAnswer(answer: String) = cardActions.submitReadingPickerAnswer(answer)

    override fun submitReadingDontKnow() = cardActions.submitReadingDontKnow()

    override fun submitQuizAnswer(answer: String) = cardActions.submitQuizAnswer(answer)

    override fun submitQuizDontKnow() = cardActions.submitQuizDontKnow()

    override fun continueToNextReadingPart() = cardActions.continueToNextReadingPart()

    override fun next(answer: PracticeAnswer) = cardActions.next(answer)

    override fun undo() {
        if (cardActions.undoWithinCard()) return
        viewModelScope.launch { practiceQueue.undo() }
    }

    override fun finishPractice() {
        practiceQueue.immediateFinish()
    }

    private fun applyToScreenState(queueState: VocabPracticeQueueState) {
        when (queueState) {
            VocabPracticeQueueState.Loading -> {
                _state.value = ScreenState.Loading
            }

            is VocabPracticeQueueState.Review -> {
                cardActions.onCardShown()
                if (::_reviewState.isInitialized.not()) {
                    _reviewState = mutableStateOf(queueState)
                } else {
                    _reviewState.value = queueState
                }

                if (_state.value !is ScreenState.Review) {
                    _state.value = ScreenState.Review(
                        state = derivedStateOf { _reviewState.value.toPracticeReviewState() }
                    )
                }
            }

            is VocabPracticeQueueState.Summary -> {
                cardActions.onCardShown()
                _state.value = ScreenState.Summary(
                    sessionStart = queueState.sessionStart,
                    practiceDuration = queueState.duration,
                    results = queueState.items
                )
            }
        }
    }

    private fun VocabPracticeQueueState.Review.toPracticeReviewState(): VocabPracticeReviewState {
        return VocabPracticeReviewState(
            progress = progress,
            reviewState = state.asImmutable,
            answers = answers,
            showing = showing
        )
    }

}