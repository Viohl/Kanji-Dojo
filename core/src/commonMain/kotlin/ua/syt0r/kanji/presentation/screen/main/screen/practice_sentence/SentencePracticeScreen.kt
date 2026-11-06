package ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.AutopaddedScrollableColumn
import ua.syt0r.kanji.presentation.common.MultiplatformBackHandler
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.Dimens
import ua.syt0r.kanji.presentation.common.theme.snapToBiggerContainerCrossfadeTransitionSpec
import ua.syt0r.kanji.presentation.common.ui.FancyLoading
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.common.ui.SpeakButton
import ua.syt0r.kanji.presentation.dialog.SaveWordDialog
import ua.syt0r.kanji.presentation.getMultiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.FlashcardPracticeAnswerButtonsRow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeEarlyFinishDialog
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryContainer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryEmptyList
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeSummaryItem
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeToolbar
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeToolbarState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_sentence.SentencePracticeScreenContract.ScreenState

@Composable
fun SentencePracticeScreen(
    mainNavigationState: MainNavigationState,
    viewModel: SentencePracticeScreenContract.ViewModel = getMultiplatformViewModel()
) {
    LaunchedEffect(Unit) { viewModel.initialize() }

    SentencePracticeScreenUI(
        state = viewModel.state.collectAsState(),
        canUndo = viewModel.canUndo.collectAsState().value,
        onUndo = viewModel::undo,
        onReveal = viewModel::reveal,
        onNext = viewModel::next,
        onHide = viewModel::hideCurrent,
        onInfoClick = { mainNavigationState.navigate(MainDestination.Info(it)) },
        navigateBack = { mainNavigationState.navigateBack() },
        finishPractice = viewModel::finishPractice
    )
}

@Composable
fun SentencePracticeScreenUI(
    state: State<ScreenState>,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onReveal: () -> Unit,
    onNext: (PracticeAnswer) -> Unit,
    onHide: () -> Unit,
    onInfoClick: (InfoScreenData) -> Unit,
    navigateBack: () -> Unit,
    finishPractice: () -> Unit
) {
    var showFinishDialog by rememberSaveable { mutableStateOf(false) }
    if (showFinishDialog) {
        PracticeEarlyFinishDialog(
            onDismissRequest = { showFinishDialog = false },
            onConfirmClick = {
                finishPractice()
                showFinishDialog = false
            }
        )
    }

    val tryNavigateBack = {
        val isSafeToLeave = state.value.let {
            it is ScreenState.Summary || it is ScreenState.Empty
        }
        if (isSafeToLeave) navigateBack() else showFinishDialog = true
    }
    MultiplatformBackHandler(onBack = tryNavigateBack)

    val toolbarState = remember {
        derivedStateOf {
            when (val current = state.value) {
                is ScreenState.Review -> PracticeToolbarState.Review(current.state.value.progress)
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
                onUndoClick = onUndo
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { paddingValues ->
        AnimatedContent(
            targetState = state.value,
            transitionSpec = snapToBiggerContainerCrossfadeTransitionSpec(),
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) { current ->
            when (current) {
                ScreenState.Loading -> FancyLoading(Modifier.fillMaxSize().wrapContentSize())

                ScreenState.Empty -> Text(
                    text = resolveString { sentences.noSentences },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxSize().wrapContentSize().padding(20.dp)
                )

                is ScreenState.Review -> {
                    val review = current.state.value
                    // Each showing of a card is a new state object; nothing may carry over into it
                    key(review.review) {
                        SentenceReviewUI(
                            review = review,
                            onReveal = onReveal,
                            onNext = onNext,
                            onHide = onHide,
                            onInfoClick = onInfoClick
                        )
                    }
                }

                is ScreenState.Summary -> PracticeSummaryContainer(
                    practiceDuration = current.practiceDuration,
                    summaryItemsCount = current.results.size,
                    onFinishClick = navigateBack
                ) {
                    current.results.takeIf { it.isNotEmpty() }
                        ?.forEachIndexed { index, item ->
                            PracticeSummaryItem(
                                index = index,
                                header = { Text(item.text) },
                                totalReviews = item.totalReviews,
                                nextInterval = item.nextInterval,
                                onClick = {}
                            )
                        }
                        ?: PracticeSummaryEmptyList()
                }
            }
        }
    }
}

@Composable
private fun SentenceReviewUI(
    review: SentencePracticeScreenContract.ReviewScreenState,
    onReveal: () -> Unit,
    onNext: (PracticeAnswer) -> Unit,
    onHide: () -> Unit,
    onInfoClick: (InfoScreenData) -> Unit
) {
    val strings = resolveString { sentences }
    val data = review.review.data
    val revealed by review.review.revealed
    var addToDeckFor by remember { mutableStateOf<ua.syt0r.kanji.core.app_data.data.JapaneseWord?>(null) }

    addToDeckFor?.let { word ->
        SaveWordDialog(word = word, onDismissRequest = { addToDeckFor = null })
    }

    AutopaddedScrollableColumn(
        modifier = Modifier.fillMaxSize(),
        bottomOverlayContent = {
            FlashcardPracticeAnswerButtonsRow(
                answers = review.answers,
                showAnswer = review.review.revealed,
                onRevealAnswerClick = onReveal,
                onAnswerClick = onNext
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!revealed) {
                Text(
                    text = strings.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Dimens.SpacingBig))
                // No furigana, translation or highlight: they would give the reading away
                SelectionContainer {
                    Text(
                        text = data.text,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 400.dp)
                    )
                }
                return@Column
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                SelectionContainer {
                    FuriganaText(
                        furiganaString = data.furigana,
                        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
                        highlightRange = data.newWord?.highlight,
                        onKanjiClick = { onInfoClick(InfoScreenData.Letter(it)) }
                    )
                }
            }
            SpeakButton(data.speechText)
            Text(
                text = data.translation,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 400.dp)
            )

            data.newWord?.let { newWord ->
                Spacer(Modifier.height(Dimens.SpacingMid))
                Text(strings.newWordTitle, style = MaterialTheme.typography.titleSmall)
                AppListItem(
                    onClick = newWord.reference?.let { reference -> { onInfoClick(reference) } },
                    headlineContent = { Text("${newWord.surface}  ${newWord.reading}") },
                    supportingContent = { if (newWord.meaning.isNotEmpty()) Text(newWord.meaning) },
                    trailingContent = {
                        if (newWord.reference != null) Icon(Icons.Default.ArrowOutward, null)
                    }
                )
                newWord.entry?.let { entry ->
                    TextButton(onClick = { addToDeckFor = entry }) {
                        Text(strings.addToDeck, Modifier.padding(end = 8.dp))
                        Icon(Icons.Default.Add, null)
                    }
                }
            }

            val otherWords = data.words.filter { it.reference != data.newWord?.reference }
            if (otherWords.isNotEmpty()) {
                Spacer(Modifier.height(Dimens.SpacingMid))
                Column(
                    modifier = Modifier.widthIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    otherWords.forEach { word ->
                        AppListItem(
                            onClick = { onInfoClick(word.reference) },
                            headlineContent = { Text("${word.surface}  ${word.reading}") },
                            supportingContent = { if (word.meaning.isNotEmpty()) Text(word.meaning) }
                        )
                    }
                }
            }

            TextButton(onClick = onHide) { Text(strings.hide) }
        }
    }
}
