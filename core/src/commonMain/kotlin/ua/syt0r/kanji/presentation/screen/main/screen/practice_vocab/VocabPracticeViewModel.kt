package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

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
import kotlin.time.Duration.Companion.seconds
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerMode
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationCardsSelectorState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticePartAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabQuizAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeQueueState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case.GetVocabPracticeQueueDataUseCase

class VocabPracticeViewModel(
    private val viewModelScope: CoroutineScope,
    private val practicePreferences: PreferencesContract.PracticePreferences,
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

    // Undo also steps back inside the current card, once one of its parts is answered
    private val hasAnsweredParts = MutableStateFlow(false)

    // From grading until the queue shows the next card, the card on screen is no longer undoable by part
    private var gradePending = false

    override val canUndo: StateFlow<Boolean> = combine(practiceQueue.canUndo, hasAnsweredParts) { graded, parts ->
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

            val selectorState = PracticeConfigurationCardsSelectorState(
                cardsCount = configuration.cards.size,
                shuffle = mutableStateOf(practicePreferences.shuffle.get()),
                newCardsOrder = mutableStateOf(practicePreferences.newCardsOrder.get())
            )

            val sessionDeckIds = configuration.cards.map { it.deckId }.toSet()
            val typedDeckIds = practicePreferences.vocabReadingPickerTypedDeckIds.get()

            _state.value = ScreenState.Configuration(
                practiceType = configuration.practiceType,
                cardsSelectorState = selectorState,
                flashcard = VocabPracticeConfiguration.Flashcard(
                    translationInFront = mutableStateOf(
                        practicePreferences.vocabFlashcardMeaningInFront.get()
                    )
                ),
                readingPicker = VocabPracticeConfiguration.ReadingPicker(
                    showMeaning = mutableStateOf(
                        practicePreferences.vocabReadingPickerShowMeaning.get()
                    ),
                    typing = mutableStateOf(
                        VocabPracticeConfiguration.ReadingPicker
                            .initialChoice(sessionDeckIds, typedDeckIds)
                    ),
                    sessionDeckIds = sessionDeckIds,
                    savedTypedDeckIds = typedDeckIds,
                    typedRecallKnown = practicePreferences.typedRecallKnown.get(),
                    narrowOptionsAfter = practicePreferences.narrowOptionsDelay.get().seconds?.seconds
                ),
                writing = VocabPracticeConfiguration.Writing(
                    showKanaReading = mutableStateOf(
                        practicePreferences.vocabWritingShowKanaReading.get()
                    )
                )
            )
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
                vocabFlashcardMeaningInFront.set(configurationState.flashcard.translationInFront.value)
                vocabWritingShowKanaReading.set(configurationState.writing.showKanaReading.value)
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

    override fun revealFlashcard() {
        // A stray tap can land after the next card, possibly of the other kind, has loaded
        val currentState = _reviewState.value.state as? MutableVocabReviewState.Flashcard ?: return
        if (currentState.showAnswer.value) return
        currentState.showAnswer.value = true
        autoPlayWord(currentState.speechText)
    }

    override fun submitReadingPickerAnswer(answer: String) {
        val currentState = _reviewState.value.state as? MutableVocabReviewState.Reading ?: return
        recordReadingAnswer(currentState, currentState.answerCurrentPart(answer))
    }

    override fun submitReadingDontKnow() {
        val currentState = _reviewState.value.state as? MutableVocabReviewState.Reading ?: return
        recordReadingAnswer(currentState, currentState.answerCurrentPartDontKnow())
    }

    private fun recordReadingAnswer(
        currentState: MutableVocabReviewState.Reading,
        partAnswer: VocabReadingPartAnswer?
    ) {
        partAnswer ?: return
        hasAnsweredParts.value = true
        if (currentState.isRevealed.value) autoPlayWord(currentState.speechText)
        practiceQueue.recordPartAnswer(
            PracticePartAnswer(
                testedPart = partAnswer.part.text,
                chosenAnswer = partAnswer.answer.takeUnless { partAnswer.dontKnow },
                correctAnswer = partAnswer.part.correctAnswer,
                partIndex = currentState.partAnswers.value.lastIndex,
                mode = if (currentState.answerByTyping) ReviewAnswerMode.Typed else ReviewAnswerMode.Pick,
                narrowed = partAnswer.narrowed
            )
        )
    }

    override fun submitQuizAnswer(answer: String) {
        val currentState = _reviewState.value.state as? MutableVocabReviewState.Quiz ?: return
        recordQuizAnswer(currentState, currentState.pick(answer))
    }

    override fun submitQuizDontKnow() {
        val currentState = _reviewState.value.state as? MutableVocabReviewState.Quiz ?: return
        recordQuizAnswer(currentState, currentState.pickDontKnow())
    }

    private fun recordQuizAnswer(
        currentState: MutableVocabReviewState.Quiz,
        answer: VocabQuizAnswer?
    ) {
        answer ?: return
        hasAnsweredParts.value = true
        autoPlayWord(currentState.speechText)
        practiceQueue.recordPartAnswer(
            PracticePartAnswer(
                testedPart = currentState.testedWord,
                chosenAnswer = answer.picked,
                correctAnswer = currentState.correctOption,
                partIndex = 0,
                mode = ReviewAnswerMode.Pick
            )
        )
    }

    /** Only called once the card is answered, so the sound never gives the answer away. */
    private fun autoPlayWord(text: String) {
        if (!speech.isAvailable.value) return
        viewModelScope.launch {
            if (practicePreferences.vocabAutoPlayAudio.get()) speech.speak(text)
        }
    }

    override fun continueToNextReadingPart() {
        val currentState = _reviewState.value.state as? MutableVocabReviewState.Reading ?: return
        currentState.continueToNextPart()
    }

    override fun next(answer: PracticeAnswer) {
        gradePending = true
        hasAnsweredParts.value = false
        viewModelScope.launch { practiceQueue.submitAnswer(answer) }
    }

    override fun undo() {
        val currentCard = _reviewState.takeIf { this::_reviewState.isInitialized }?.value?.state
        val reading = currentCard as? MutableVocabReviewState.Reading
        if (!gradePending && reading != null && reading.undoLastPart()) {
            practiceQueue.discardLastPartAnswer()
            hasAnsweredParts.value = reading.partAnswers.value.isNotEmpty()
            return
        }
        val quiz = currentCard as? MutableVocabReviewState.Quiz
        if (!gradePending && quiz != null && quiz.undoAnswer()) {
            practiceQueue.discardLastPartAnswer()
            hasAnsweredParts.value = false
            return
        }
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
                // A card is always shown afresh, whether new, repeated or brought back by undo
                hasAnsweredParts.value = false
                gradePending = false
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
                gradePending = false
                hasAnsweredParts.value = false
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