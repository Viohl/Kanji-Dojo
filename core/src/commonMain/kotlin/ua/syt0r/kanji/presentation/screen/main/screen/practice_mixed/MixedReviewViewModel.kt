package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.japanese.KanaReading
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.tts.KanaTtsManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.kanaAutoReadFlow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.use_case.GetLetterPracticeReviewStateUseCase
import ua.syt0r.kanji.core.mixed_review.toMixedReviewModes
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewScreenContract.Card
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case.GetMixedReviewDescriptorsUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.use_case.GetMixedReviewQueueUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabReviewCardActions
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.MutableVocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState

class MixedReviewViewModel(
    private val viewModelScope: CoroutineScope,
    private val practicePreferences: PreferencesContract.PracticePreferences,
    private val getQueueUseCase: GetMixedReviewQueueUseCase,
    private val getDescriptorsUseCase: GetMixedReviewDescriptorsUseCase,
    private val practiceQueue: MixedReviewPracticeQueue,
    private val getLetterReviewStateUseCase: GetLetterPracticeReviewStateUseCase,
    private val kanaTtsManager: KanaTtsManager,
    private val analyticsManager: AnalyticsManager,
    speech: JapaneseSpeech
) : MixedReviewScreenContract.ViewModel {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    private var started = false

    /** The word card on screen, for the actions on it; null while a letter card is shown. */
    private var currentVocabCard: MutableVocabReviewState? = null
    private var kanaAutoReadJob: Job? = null

    // Word cards go through the same actions as in vocab practice
    private val vocabActions = VocabReviewCardActions(
        scope = viewModelScope,
        practicePreferences = practicePreferences,
        practiceQueue = practiceQueue,
        speech = speech,
        currentCard = { currentVocabCard }
    )

    override val canUndo: StateFlow<Boolean> =
        combine(practiceQueue.canUndo, vocabActions.hasAnsweredParts) { graded, parts -> graded || parts }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _sentenceFurigana = MutableStateFlow(true)
    override val sentenceFurigana: StateFlow<Boolean> = _sentenceFurigana

    init {
        viewModelScope.launch { _sentenceFurigana.value = practicePreferences.vocabSentenceFurigana.get() }
    }

    override fun initialize() {
        if (started) return
        started = true
        viewModelScope.launch {
            val cards = getQueueUseCase(
                size = practicePreferences.mixedReviewSize.get().size,
                modes = practicePreferences.mixedReviewTypes.get().toMixedReviewModes()
            )
            val descriptors = getDescriptorsUseCase(cards)
            if (descriptors.isEmpty()) {
                _state.value = ScreenState.Empty
                return@launch
            }
            practiceQueue.initialize(descriptors)
            practiceQueue.state.onEach { apply(it) }.launchIn(viewModelScope)

            analyticsManager.sendEvent("mixed_review_start") {
                put("size", descriptors.size)
            }
        }
    }

    override fun setSentenceFurigana(show: Boolean) {
        _sentenceFurigana.value = show
        viewModelScope.launch { practicePreferences.vocabSentenceFurigana.set(show) }
    }

    override fun undo() {
        // On a word card with answered parts this steps back a part, as in vocab practice
        if (vocabActions.undoWithinCard()) return
        viewModelScope.launch { practiceQueue.undo() }
    }

    override fun finishPractice() {
        practiceQueue.immediateFinish()
    }

    override fun submitLetterAnswer(answer: PracticeAnswer) {
        viewModelScope.launch { practiceQueue.submitAnswer(answer) }
    }

    override fun speakKana(reading: KanaReading) {
        viewModelScope.launch { kanaTtsManager.speak(reading) }
    }

    override fun revealFlashcard() = vocabActions.revealFlashcard()
    override fun submitReadingPickerAnswer(answer: String) = vocabActions.submitReadingPickerAnswer(answer)
    override fun submitReadingDontKnow() = vocabActions.submitReadingDontKnow()
    override fun continueToNextReadingPart() = vocabActions.continueToNextReadingPart()
    override fun submitQuizAnswer(answer: String) = vocabActions.submitQuizAnswer(answer)
    override fun submitQuizDontKnow() = vocabActions.submitQuizDontKnow()
    override fun submitVocabAnswer(answer: PracticeAnswer) = vocabActions.next(answer)

    private fun apply(queueState: MixedReviewQueueState) {
        kanaAutoReadJob?.cancel()
        kanaAutoReadJob = null

        when (queueState) {
            MixedReviewQueueState.Loading -> _state.value = ScreenState.Loading

            is MixedReviewQueueState.Review -> {
                vocabActions.onCardShown()
                val card = when (val cardState = queueState.card) {
                    is MixedReviewCardQueueState.Letter -> {
                        currentVocabCard = null
                        val reviewState = getLetterReviewStateUseCase(cardState.state)
                        kanaAutoReadJob = reviewState.kanaAutoReadFlow()
                            .onEach { speakKana(it) }
                            .launchIn(viewModelScope)
                        Card.Letter(reviewState)
                    }

                    is MixedReviewCardQueueState.Vocab -> {
                        currentVocabCard = cardState.state.state
                        Card.Vocab(
                            VocabPracticeReviewState(
                                progress = cardState.state.progress,
                                reviewState = cardState.state.state.asImmutable,
                                answers = cardState.state.answers,
                                showing = cardState.state.showing
                            )
                        )
                    }
                }
                _state.value = ScreenState.Review(queueState.mode, queueState.progress, card)
            }

            is MixedReviewQueueState.Summary -> {
                vocabActions.onCardShown()
                currentVocabCard = null
                _state.value = ScreenState.Summary(
                    sessionStart = queueState.sessionStart,
                    duration = queueState.duration,
                    items = queueState.items
                )
            }
        }
    }

}
