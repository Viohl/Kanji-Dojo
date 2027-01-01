package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab

import androidx.compose.runtime.MutableState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationChips
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardSide
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.presentation.common.MultiplatformBackHandler
import ua.syt0r.kanji.presentation.common.ScreenVocabPracticeType
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import ua.syt0r.kanji.presentation.common.ui.FancyLoading
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationContainer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationItemsSelector
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationOption
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeConfigurationTriStateOption
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeEarlyFinishDialog
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryContainer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.SessionDetails
import ua.syt0r.kanji.core.app_data.data.withoutAnnotations
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryEmptyList
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeToolbar
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeToolbarState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.TypingChoice
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabPracticeReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeFlashcardUI
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeQuizUI
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeReadingPickerUI
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui.VocabPracticeWritingUI

@Composable
fun VocabPracticeScreenUI(
    state: State<ScreenState>,
    canUndo: State<Boolean>,
    showSentenceFurigana: Boolean,
    onShowSentenceFuriganaChange: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onConfigured: () -> Unit,
    onFlashcardAnswerRevealClick: () -> Unit,
    onReadingPickerAnswerSelected: (String) -> Unit,
    onReadingDontKnow: () -> Unit,
    onReadingNextPart: () -> Unit,
    onQuizAnswerSelected: (String) -> Unit,
    onQuizDontKnow: () -> Unit,
    onNext: (PracticeAnswer) -> Unit,
    onInfoClick: (VocabReviewState) -> Unit,
    onSummaryItemClick: (VocabSummaryItem) -> Unit,
    onKanjiClick: (String) -> Unit,
    onFeedback: (JapaneseWord) -> Unit,
    navigateBack: () -> Unit,
    finishPractice: () -> Unit
) {

    var showPracticeFinishDialog by rememberSaveable { mutableStateOf(false) }
    if (showPracticeFinishDialog) {
        PracticeEarlyFinishDialog(
            onDismissRequest = { showPracticeFinishDialog = false },
            onConfirmClick = {
                finishPractice()
                showPracticeFinishDialog = false
            }
        )
    }

    val tryNavigateBack = {
        val isSafeToLeave = state.value.let {
            it is ScreenState.Configuration || it is ScreenState.Summary
        }

        if (isSafeToLeave) navigateBack()
        else showPracticeFinishDialog = true
    }

    MultiplatformBackHandler(onBack = tryNavigateBack)

    Scaffold(
        topBar = {
            PracticeToolbar(
                state = state.toPracticeToolbarState(),
                onUpButtonClick = tryNavigateBack,
                canUndo = canUndo.value,
                onUndoClick = onUndo
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { paddingValues ->

        AnimatedContent(
            targetState = state.value,
            transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {

            when (it) {
                ScreenState.Loading -> {
                    FancyLoading(Modifier.fillMaxSize().wrapContentSize())
                }

                is ScreenState.Configuration -> {
                    ScreenConfiguration(
                        screenState = it,
                        onConfigured = onConfigured
                    )
                }

                is ScreenState.Review -> {
                    ScreenReview(
                        screenState = it,
                        onFlashcardAnswerRevealClick = onFlashcardAnswerRevealClick,
                        onAnswerSelected = onReadingPickerAnswerSelected,
                        onReadingDontKnow = onReadingDontKnow,
                        onReadingNextPart = onReadingNextPart,
                        onQuizAnswerSelected = onQuizAnswerSelected,
                        onQuizDontKnow = onQuizDontKnow,
                        onNextClick = onNext,
                        onInfoClick = onInfoClick,
                        onFeedbackClick = onFeedback,
                        showSentenceFurigana = showSentenceFurigana,
                        onShowSentenceFuriganaChange = onShowSentenceFuriganaChange,
                        onKanjiClick = onKanjiClick
                    )
                }

                is ScreenState.Summary -> {
                    ScreenSummary(
                        screenState = it,
                        onVocabClick = onSummaryItemClick,
                        onFinishClick = navigateBack
                    )
                }
            }

        }

    }

}

@Composable
private fun State<ScreenState>.toPracticeToolbarState(): State<PracticeToolbarState> {
    return remember {
        derivedStateOf {
            when (val currentValue = value) {
                ScreenState.Loading,
                is ScreenState.Summary -> PracticeToolbarState.Idle

                is ScreenState.Configuration -> PracticeToolbarState.Configuration

                is ScreenState.Review -> PracticeToolbarState.Review(
                    practiceQueueProgress = currentValue.state.value.progress
                )
            }
        }
    }
}

@Composable
private fun ScreenConfiguration(
    screenState: ScreenState.Configuration,
    onConfigured: () -> Unit
) {

    val practiceTypeTitle = resolveString(screenState.practiceType.titleResolver)

    PracticeConfigurationContainer(
        onClick = onConfigured,
        practiceTypeMessage = resolveString { vocabPractice.configurationTitle(practiceTypeTitle) }
    ) {

        PracticeConfigurationItemsSelector(
            state = screenState.cardsSelectorState
        )

        when (screenState.practiceType) {
            ScreenVocabPracticeType.Flashcard -> {
                CardSideOption(
                    title = resolveString { vocabCardSides.frontTitle },
                    message = resolveString { vocabCardSides.frontMessage },
                    side = VocabCardSide.FlashcardFront,
                    selected = screenState.flashcard.front
                )
                CardSideOption(
                    title = resolveString { vocabCardSides.backTitle },
                    message = resolveString { vocabCardSides.backMessage },
                    side = VocabCardSide.FlashcardBack,
                    selected = screenState.flashcard.back
                )
            }

            ScreenVocabPracticeType.ReadingPicker -> {
                var showMeaning by screenState.readingPicker.showMeaning
                PracticeConfigurationOption(
                    title = resolveString { vocabPractice.readingMeaningConfigurationTitle },
                    subtitle = resolveString { vocabPractice.readingMeaningConfigurationMessage },
                    checked = showMeaning,
                    onChange = { showMeaning = it }
                )

                val readingPicker = screenState.readingPicker
                val typing = readingPicker.typing.value
                if (readingPicker.isMixedSession) {
                    PracticeConfigurationTriStateOption(
                        title = resolveString { vocabPractice.readingTypingConfigurationTitle },
                        subtitle = resolveString {
                            if (typing == TypingChoice.Mixed) vocabPractice.readingTypingMixedMessage
                            else vocabPractice.readingTypingConfigurationMessage
                        },
                        state = when (typing) {
                            TypingChoice.On -> ToggleableState.On
                            TypingChoice.Off -> ToggleableState.Off
                            TypingChoice.Mixed -> ToggleableState.Indeterminate
                        },
                        onClick = { readingPicker.typing.value = readingPicker.toggled() }
                    )
                } else {
                    PracticeConfigurationOption(
                        title = resolveString { vocabPractice.readingTypingConfigurationTitle },
                        subtitle = resolveString { vocabPractice.readingTypingConfigurationMessage },
                        checked = typing == TypingChoice.On,
                        onChange = {
                            readingPicker.typing.value = if (it) TypingChoice.On else TypingChoice.Off
                        }
                    )
                }
            }

            // Their other settings belong to each deck
            ScreenVocabPracticeType.MeaningQuiz -> QuestionOption(
                side = VocabCardSide.MeaningQuizQuestion,
                selected = screenState.meaningQuiz.question
            )

            ScreenVocabPracticeType.ReverseQuiz -> QuestionOption(
                side = VocabCardSide.ReverseQuizQuestion,
                selected = screenState.reverseQuiz.question
            )

            ScreenVocabPracticeType.Writing -> QuestionOption(
                side = VocabCardSide.WritingQuestion,
                selected = screenState.writing.question
            )
        }

        screenState.playAudio?.let { PlayAudioOption(it) }

    }

}

/** The same switch as in Settings, with the same line under it when there is no Japanese voice. */
@Composable
private fun PlayAudioOption(
    enabled: MutableState<Boolean>,
    engine: JapaneseSpeech = koinInject()
) {
    val isAvailable by engine.isAvailable.collectAsState()
    PracticeConfigurationOption(
        title = resolveString { speech.autoPlayTitle },
        subtitle = resolveString {
            if (isAvailable) speech.autoPlayMessage else speech.noVoiceMessage
        },
        checked = enabled.value,
        onChange = { enabled.value = it }
    )
}

@Composable
private fun QuestionOption(side: VocabCardSide, selected: MutableState<Set<VocabCardPart>>) {
    CardSideOption(
        title = resolveString { vocabCardSides.questionTitle },
        message = resolveString { vocabCardSides.questionMessage },
        side = side,
        selected = selected
    )
}

@Composable
private fun CardSideOption(
    title: String,
    message: String,
    side: VocabCardSide,
    selected: MutableState<Set<VocabCardPart>>
) {
    PracticeConfigurationChips(
        title = title,
        subtitle = message,
        options = side.choices,
        selected = selected.value,
        onClick = { selected.value = side.toggled(selected.value, it) }
    )
}

@Composable
private fun ScreenReview(
    screenState: ScreenState.Review,
    onFlashcardAnswerRevealClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onReadingDontKnow: () -> Unit,
    onReadingNextPart: () -> Unit,
    onQuizAnswerSelected: (String) -> Unit,
    onQuizDontKnow: () -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onInfoClick: (VocabReviewState) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit,
    showSentenceFurigana: Boolean,
    onShowSentenceFuriganaChange: (Boolean) -> Unit,
    onKanjiClick: (String) -> Unit
) {

    VocabPracticeReviewContent(
        reviewState = screenState.state.value,
        onFlashcardAnswerRevealClick = onFlashcardAnswerRevealClick,
        onAnswerSelected = onAnswerSelected,
        onReadingDontKnow = onReadingDontKnow,
        onReadingNextPart = onReadingNextPart,
        onQuizAnswerSelected = onQuizAnswerSelected,
        onQuizDontKnow = onQuizDontKnow,
        onNextClick = onNextClick,
        onInfoClick = onInfoClick,
        onFeedbackClick = onFeedbackClick,
        showSentenceFurigana = showSentenceFurigana,
        onShowSentenceFuriganaChange = onShowSentenceFuriganaChange,
        onKanjiClick = onKanjiClick
    )

}

/** One word card, of whichever kind. Also shown by mixed review. */
@Composable
fun VocabPracticeReviewContent(
    reviewState: VocabPracticeReviewState,
    onFlashcardAnswerRevealClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onReadingDontKnow: () -> Unit,
    onReadingNextPart: () -> Unit,
    onQuizAnswerSelected: (String) -> Unit,
    onQuizDontKnow: () -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onInfoClick: (VocabReviewState) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit,
    showSentenceFurigana: Boolean,
    onShowSentenceFuriganaChange: (Boolean) -> Unit,
    onKanjiClick: (String) -> Unit
) {

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Each showing of a card is a new state object; nothing remembered by the last one may
        // carry over into it (a card that comes back after Again starts clean)
        key(reviewState.reviewState) { when (val currentState = reviewState.reviewState) {
            is VocabReviewState.Flashcard -> {
                VocabPracticeFlashcardUI(
                    reviewState = currentState,
                    showing = reviewState.showing,
                    answers = reviewState.answers,
                    onRevealAnswerClick = onFlashcardAnswerRevealClick,
                    onNextClick = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                    showSentenceFurigana = showSentenceFurigana,
                    onShowSentenceFuriganaChange = onShowSentenceFuriganaChange,
                    onKanjiClick = onKanjiClick
                )
            }

            is VocabReviewState.Reading -> {
                VocabPracticeReadingPickerUI(
                    reviewState = currentState,
                    showing = reviewState.showing,
                    answers = reviewState.answers,
                    onAnswerSelected = onAnswerSelected,
                    onDontKnowClick = onReadingDontKnow,
                    onNextPartClick = onReadingNextPart,
                    onNextClick = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                    onFeedbackClick = onFeedbackClick,
                    showSentenceFurigana = showSentenceFurigana,
                    onShowSentenceFuriganaChange = onShowSentenceFuriganaChange,
                    onKanjiClick = onKanjiClick
                )
            }

            is VocabReviewState.Quiz -> {
                VocabPracticeQuizUI(
                    reviewState = currentState,
                    showing = reviewState.showing,
                    answers = reviewState.answers,
                    onAnswerSelected = onQuizAnswerSelected,
                    onDontKnowClick = onQuizDontKnow,
                    onNextClick = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                    showSentenceFurigana = showSentenceFurigana,
                    onShowSentenceFuriganaChange = onShowSentenceFuriganaChange,
                    onKanjiClick = onKanjiClick
                )
            }

            is VocabReviewState.Writing -> {
                VocabPracticeWritingUI(
                    reviewState = currentState,
                    showing = reviewState.showing,
                    answers = reviewState.answers,
                    answerSelected = onNextClick,
                    onInfoClick = { onInfoClick(currentState) },
                    onFeedbackClick = onFeedbackClick
                )
            }
        } }

    }

}

@Composable
private fun ScreenSummary(
    screenState: ScreenState.Summary,
    onVocabClick: (VocabSummaryItem) -> Unit,
    onFinishClick: () -> Unit
) {

    PracticeSummaryContainer(
        practiceDuration = screenState.practiceDuration,
        summaryItemsCount = screenState.results.size,
        onFinishClick = onFinishClick,
        sessionDetails = {
            SessionDetails(
                sessionStart = screenState.sessionStart,
                labels = screenState.results.mapNotNull { item ->
                    item.vocabReference.id?.let { it.toString() to item.reading.withoutAnnotations() }
                }.toMap()
            )
        }
    ) {

        screenState.results.takeIf { it.isNotEmpty() }
            ?.forEachIndexed { index, item ->
                PracticeSummaryItem(
                    index = index,
                    header = {
                        FuriganaText(
                            furiganaString = item.reading,
                            modifier = Modifier
                        )
                    },
                    totalReviews = item.totalReviews,
                    nextInterval = item.nextInterval,
                    onClick = { onVocabClick(item) }
                )
            }
            ?: PracticeSummaryEmptyList()

    }

}
