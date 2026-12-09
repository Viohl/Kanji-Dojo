package ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.withoutAnnotations
import ua.syt0r.kanji.core.japanese.KanaReading
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.presentation.common.MultiplatformBackHandler
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import ua.syt0r.kanji.presentation.common.ui.FancyLoading
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.getMultiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.feedback.FeedbackScreen
import ua.syt0r.kanji.presentation.screen.main.screen.feedback.FeedbackTopic
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.info.toInfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeEarlyFinishDialog
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryContainer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryEmptyList
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeToolbar
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeToolbarState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.SessionDetails
import ua.syt0r.kanji.presentation.screen.main.screen.practice_letter.ui.LetterPracticeReviewContent
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewScreenContract.Card
import ua.syt0r.kanji.presentation.screen.main.screen.practice_mixed.MixedReviewScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.VocabPracticeReviewContent
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

@Composable
fun MixedReviewScreen(
    mainNavigationState: MainNavigationState,
    viewModel: MixedReviewScreenContract.ViewModel = getMultiplatformViewModel()
) {
    LaunchedEffect(Unit) { viewModel.initialize() }

    MixedReviewScreenUI(
        state = viewModel.state.collectAsState(),
        canUndo = viewModel.canUndo.collectAsState().value,
        showSentenceFurigana = viewModel.sentenceFurigana.collectAsState().value,
        actions = MixedReviewActions(
            onUndo = viewModel::undo,
            navigateBack = { mainNavigationState.navigateBack() },
            finishPractice = viewModel::finishPractice,
            onShowSentenceFuriganaChange = viewModel::setSentenceFurigana,
            onLetterNext = viewModel::submitLetterAnswer,
            speakKana = viewModel::speakKana,
            onWordClick = {
                mainNavigationState.navigate(MainDestination.Info(it.toInfoScreenData()))
            },
            onWordFeedback = {
                val topic = FeedbackTopic.Expression(it.id, FeedbackScreen.WritingPractice)
                mainNavigationState.navigate(MainDestination.Feedback(topic))
            },
            onFlashcardReveal = viewModel::revealFlashcard,
            onReadingAnswer = viewModel::submitReadingPickerAnswer,
            onReadingDontKnow = viewModel::submitReadingDontKnow,
            onReadingNextPart = viewModel::continueToNextReadingPart,
            onQuizAnswer = viewModel::submitQuizAnswer,
            onQuizDontKnow = viewModel::submitQuizDontKnow,
            onVocabNext = viewModel::submitVocabAnswer,
            onVocabInfo = { mainNavigationState.navigate(MainDestination.Info(it.vocabReference)) },
            onVocabFeedback = {
                val topic = FeedbackTopic.Expression(it.id, FeedbackScreen.VocabPractice)
                mainNavigationState.navigate(MainDestination.Feedback(topic))
            },
            onKanjiClick = {
                mainNavigationState.navigate(MainDestination.Info(InfoScreenData.Letter(it)))
            },
            onSummaryItemClick = { item ->
                val data = when (item) {
                    is MixedReviewSummaryItem.Letter -> InfoScreenData.Letter(item.item.letter)
                    is MixedReviewSummaryItem.Vocab -> item.item.vocabReference
                }
                mainNavigationState.navigate(MainDestination.Info(data))
            }
        )
    )
}

/** Everything the screen can ask for; the card callbacks are those of letter and vocab practice. */
class MixedReviewActions(
    val onUndo: () -> Unit,
    val navigateBack: () -> Unit,
    val finishPractice: () -> Unit,
    val onShowSentenceFuriganaChange: (Boolean) -> Unit,
    val onLetterNext: (PracticeAnswer) -> Unit,
    val speakKana: (KanaReading) -> Unit,
    val onWordClick: (JapaneseWord) -> Unit,
    val onWordFeedback: (JapaneseWord) -> Unit,
    val onFlashcardReveal: () -> Unit,
    val onReadingAnswer: (String) -> Unit,
    val onReadingDontKnow: () -> Unit,
    val onReadingNextPart: () -> Unit,
    val onQuizAnswer: (String) -> Unit,
    val onQuizDontKnow: () -> Unit,
    val onVocabNext: (PracticeAnswer) -> Unit,
    val onVocabInfo: (VocabReviewState) -> Unit,
    val onVocabFeedback: (JapaneseWord) -> Unit,
    val onKanjiClick: (String) -> Unit,
    val onSummaryItemClick: (MixedReviewSummaryItem) -> Unit
)

@Composable
fun MixedReviewScreenUI(
    state: State<ScreenState>,
    canUndo: Boolean,
    showSentenceFurigana: Boolean,
    actions: MixedReviewActions
) {
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    if (showFinishDialog) {
        PracticeEarlyFinishDialog(
            onDismissRequest = { showFinishDialog = false },
            onConfirmClick = {
                actions.finishPractice()
                showFinishDialog = false
            }
        )
    }

    val tryNavigateBack = {
        val isSafeToLeave = state.value.let { it is ScreenState.Summary || it is ScreenState.Empty }
        if (isSafeToLeave) actions.navigateBack() else showFinishDialog = true
    }
    MultiplatformBackHandler(onBack = tryNavigateBack)

    val toolbarState = remember {
        derivedStateOf {
            when (val current = state.value) {
                is ScreenState.Review -> PracticeToolbarState.Review(current.progress)
                else -> PracticeToolbarState.Idle
            }
        }
    }

    Scaffold(
        topBar = {
            PracticeToolbar(
                state = toolbarState,
                onUpButtonClick = tryNavigateBack,
                canUndo = canUndo,
                onUndoClick = actions.onUndo
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { paddingValues ->
        AnimatedContent(
            targetState = state.value,
            transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
            // One card follows another without a crossfade, as in letter and vocab practice
            contentKey = { it::class },
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) { current ->
            when (current) {
                ScreenState.Loading -> FancyLoading(Modifier.fillMaxSize().wrapContentSize())

                ScreenState.Empty -> Column(
                    modifier = Modifier.fillMaxSize().wrapContentSize().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = resolveString { mixedReview.nothingDue },
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = actions.navigateBack) {
                        Text(resolveString { mixedReview.back })
                    }
                }

                is ScreenState.Review -> ReviewContent(current, showSentenceFurigana, actions)

                is ScreenState.Summary -> SummaryContent(current, actions)
            }
        }
    }
}

@Composable
private fun ReviewContent(
    state: ScreenState.Review,
    showSentenceFurigana: Boolean,
    actions: MixedReviewActions
) {
    Column(Modifier.fillMaxSize()) {
        ModeLabel(state.mode)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Each showing of a card is a new state object; nothing of the last card, whichever
            // its kind, may carry over into it
            key(state.card) {
                when (val card = state.card) {
                    is Card.Letter -> LetterPracticeReviewContent(
                        reviewState = card.state,
                        onNextClick = actions.onLetterNext,
                        speakKana = actions.speakKana,
                        onWordClick = actions.onWordClick
                    )

                    is Card.Vocab -> VocabPracticeReviewContent(
                        reviewState = card.state,
                        onFlashcardAnswerRevealClick = actions.onFlashcardReveal,
                        onAnswerSelected = actions.onReadingAnswer,
                        onReadingDontKnow = actions.onReadingDontKnow,
                        onReadingNextPart = actions.onReadingNextPart,
                        onQuizAnswerSelected = actions.onQuizAnswer,
                        onQuizDontKnow = actions.onQuizDontKnow,
                        onNextClick = actions.onVocabNext,
                        onInfoClick = actions.onVocabInfo,
                        onFeedbackClick = actions.onVocabFeedback,
                        showSentenceFurigana = showSentenceFurigana,
                        onShowSentenceFuriganaChange = actions.onShowSentenceFuriganaChange,
                        onKanjiClick = actions.onKanjiClick
                    )
                }
            }
        }
    }
}

/** Small and quiet, so that a change of mode is noticed without drawing the eye. */
@Composable
private fun ModeLabel(mode: MixedReviewMode) {
    Text(
        text = resolveString { mixedReview.modeLabel(mode) },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun SummaryContent(
    state: ScreenState.Summary,
    actions: MixedReviewActions
) {
    val strings = resolveString { mixedReview }
    val labels = state.items.associate { item ->
        val text = when (item) {
            is MixedReviewSummaryItem.Letter -> item.item.letter
            is MixedReviewSummaryItem.Vocab -> item.item.reading.withoutAnnotations()
        }
        item.itemKey to "$text · ${strings.modeLabel(item.mode)}"
    }

    PracticeSummaryContainer(
        practiceDuration = state.duration,
        summaryItemsCount = state.items.size,
        onFinishClick = actions.navigateBack,
        sessionDetails = {
            SessionDetails(sessionStart = state.sessionStart, labels = labels)
        }
    ) {
        if (state.countsByMode.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Text(
                    text = strings.summaryModesTitle,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = state.countsByMode.joinToString(" · ") { (mode, count) ->
                        "${strings.modeLabel(mode)} $count"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        state.items.takeIf { it.isNotEmpty() }
            ?.forEachIndexed { index, item ->
                PracticeSummaryItem(
                    index = index,
                    header = {
                        Column {
                            when (item) {
                                is MixedReviewSummaryItem.Letter -> Text(item.item.letter)
                                is MixedReviewSummaryItem.Vocab -> FuriganaText(furiganaString = item.item.reading)
                            }
                            Text(
                                text = strings.modeLabel(item.mode),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    totalReviews = item.totalReviews,
                    nextInterval = item.nextInterval,
                    onClick = { actions.onSummaryItemClick(item) }
                )
            }
            ?: PracticeSummaryEmptyList()
    }
}
