package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import ua.syt0r.kanji.presentation.common.ui.NoteHintSection
import ua.syt0r.kanji.presentation.common.ui.PitchAccentForWord
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.presentation.common.ui.ItemNotesPracticeSection
import ua.syt0r.kanji.presentation.screen.main.screen.info.toNoteTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import ua.syt0r.kanji.presentation.common.LocalScreenIsActive
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.suggestsHardAfterNarrowing
import kotlin.time.TimeSource
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.ReadingDiffCharacter
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.japanese.diffTypedReading
import ua.syt0r.kanji.core.japanese.romajiToHiragana
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.extraColorScheme
import ua.syt0r.kanji.presentation.common.ui.CenteredBoxWithSide
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.common.ui.rememberCardPromptFontFamily
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.common.ui.LocalOrientation
import ua.syt0r.kanji.presentation.common.ui.SpeakButton
import ua.syt0r.kanji.presentation.common.ui.Orientation
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.ExpandablePracticeAnswerButtonsRow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.ExpandableVocabPracticeAnswersRowState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.SelectedReadingAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPart
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReadingPartMark
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

private const val NEXT_PART_TAP_DELAY_MS = 300L
private const val FADED_OPTION_ALPHA = 0.2f

@Composable
fun VocabPracticeReadingPickerUI(
    reviewState: VocabReviewState.Reading,
    showing: CardShowing,
    answers: PracticeAnswers,
    onInfoClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onDontKnowClick: () -> Unit,
    onNextPartClick: () -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onFeedbackClick: (JapaneseWord) -> Unit,
    showSentenceFurigana: Boolean = true,
    onShowSentenceFuriganaChange: (Boolean) -> Unit = {},
    onKanjiClick: (String) -> Unit = {}
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize()
            // The app draws edge to edge, so nothing else keeps the field above the keyboard
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {

        val selectedAnswer by reviewState.selectedAnswer
        val isRevealed by reviewState.isRevealed
        val partMarks by reviewState.partMarks
        val partAnswers by reviewState.partAnswers
        val currentPartIndex by reviewState.currentPartIndex

        // The options change under the finger between parts: a double tap mustn't answer the next
        var acceptsTaps by remember(reviewState, currentPartIndex) {
            mutableStateOf(currentPartIndex == 0)
        }
        LaunchedEffect(reviewState, currentPartIndex) {
            delay(NEXT_PART_TAP_DELAY_MS)
            acceptsTaps = true
        }

        // "Narrow the options after a pause": each part's timer runs from zero while its options are
        // on show with the screen in front, and stops in the background or under an info screen
        val isScreenActive by LocalScreenIsActive.current
        val partEntry by reviewState.partEntry
        val isNarrowed by reviewState.isCurrentPartNarrowed
        LaunchedEffect(reviewState, partEntry, isScreenActive) {
            if (!isScreenActive) return@LaunchedEffect
            // A plain copy: reading the delegated state again in finally would give the entry that
            // cancelled this effect, and credit this part's time to the next one
            val entry = partEntry
            val timeLeft = reviewState.narrowTimeLeft(entry) ?: return@LaunchedEffect
            val shownSince = TimeSource.Monotonic.markNow()
            try {
                delay(timeLeft)
            } finally {
                reviewState.addTimeOnPart(entry, shownSince.elapsedNow())
            }
            reviewState.narrowCurrentPart(entry)
        }

        // Not the primary colour, which is too close to the error colour to tell apart
        val currentColor = MaterialTheme.extraColorScheme.due
        val rightColor = MaterialTheme.extraColorScheme.success
        val wrongColor = MaterialTheme.colorScheme.error

        val promptFont = rememberCardPromptFontFamily(showing)

        CenteredBoxWithSide(
            placeSideContentAtStart = false,
            centerContent = {
                FuriganaText(
                    furiganaString = reviewState.displayReading.value,
                    textStyle = MaterialTheme.typography.displayLarge.run {
                        if (promptFont != null) copy(fontFamily = promptFont) else this
                    },
                    annotationTextStyle = MaterialTheme.typography.bodyLarge,
                    onKanjiClick = onKanjiClick.takeIf { isRevealed },
                    annotatedCompoundColor = {
                        when (partMarks[it]) {
                            VocabReadingPartMark.Current -> currentColor
                            VocabReadingPartMark.Right -> rightColor
                            VocabReadingPartMark.Wrong -> wrongColor
                            null -> null
                        }
                    }
                )
            },
            sideContent = {
                // Speaking the reading would give the answer away
                // Space is kept before the reveal so the word doesn't move when the button comes
                Box(Modifier.size(48.dp)) { if (isRevealed) SpeakButton(reviewState.speechText) }
            }
        )

        if (isRevealed) {
            PitchAccentForWord(reviewState.displayReading.value)
        }

        reviewState.currentReadingKind.value?.let { kind ->
            Text(
                text = resolveString {
                    if (kind == ReadingOrigin.ON) vocabPractice.readingAskedOnLabel
                    else vocabPractice.readingAskedKunLabel
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        if (isRevealed || reviewState.showMeaning) {
            CenteredBoxWithSide(
                modifier = Modifier.widthIn(max = 400.dp),
                placeSideContentAtStart = false,
                centerContent = {
                    Text(
                        text = reviewState.meaning,
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                sideContent = {
                    IconButton(
                        enabled = isRevealed,
                        onClick = onInfoClick
                    ) {
                        Icon(Icons.Default.ArrowOutward, null)
                    }
                }
            )
        }

        NoteHintSection(
            target = reviewState.vocabReference.toNoteTarget(),
            isOpen = showing.isNoteHintOpen,
            isRevealed = isRevealed,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        // Only after every part is answered, so notes never give an answer away
        if (isRevealed) {
            ItemNotesPracticeSection(
                target = reviewState.vocabReference.toNoteTarget(),
                practiceType = VocabPracticeType.ReadingPicker.srsPracticeType.value,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            VocabWordKanjiUI(
                kanji = reviewState.kanji,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        // Only after every part is answered, so the sentence never gives an answer away
        if (isRevealed) {
            reviewState.exampleSentence?.let {
                VocabExampleSentenceUI(
                    sentence = it,
                    showFurigana = showSentenceFurigana,
                    onShowFuriganaChange = onShowSentenceFuriganaChange,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }

        if (isRevealed && reviewState.partCount > 1 && partAnswers.any { !it.isCorrect }) {
            WrongPartsSection(
                wrongAnswers = partAnswers.filterNot { it.isCorrect },
                shownAnswer = reviewState::shownAnswer,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (reviewState.answerByTyping) {
            // So that a card typed in a deck that picks doesn't look like a fault
            if (reviewState.isTypedRecall) {
                Text(
                    text = resolveString { vocabPractice.readingTypedRecallLabel },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            TypedAnswerSection(
                reviewState = reviewState,
                onSubmit = onAnswerSelected,
                onDontKnowClick = onDontKnowClick,
                onNextPartClick = onNextPartClick
            )
        } else {
            val maxItemsInEachRow = when (LocalOrientation.current) {
                Orientation.Portrait -> 2
                Orientation.Landscape -> 4
            }
            val currentPart = reviewState.currentPart.value
            val answerRows = currentPart.answers.chunked(maxItemsInEachRow)

            Column(
                modifier = Modifier.width(IntrinsicSize.Max)
            ) {
                answerRows.forEach { rowAnswers ->

                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        rowAnswers.forEach { answer ->
                            // Faded in place: nothing moves, and a tap on it does nothing
                            val isFaded = isNarrowed && answer in currentPart.narrowedAway
                            ReadingAnswerButton(
                                answer = answer,
                                shownAnswer = reviewState.shownAnswer(currentPart, answer),
                                selectedAnswer = selectedAnswer,
                                faded = isFaded,
                                enabled = !isRevealed && acceptsTaps && !isFaded,
                                onClick = { onAnswerSelected(answer) },
                                modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                            )
                        }

                        val missingSpots = maxItemsInEachRow - rowAnswers.size
                        if (missingSpots != 0)
                            Spacer(Modifier.weight(missingSpots.toFloat()))

                    }

                }
                if (!isRevealed) {
                    TextButton(
                        onClick = onDontKnowClick,
                        enabled = acceptsTaps,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(resolveString { vocabPractice.readingDontKnowButton })
                    }
                }
            }
        }

        // Only a suggestion: every grade button stays as it is and nothing is pressed
        val suggestsHard = isRevealed && suggestsHardAfterNarrowing(partAnswers)
        if (suggestsHard) {
            Text(
                text = resolveString { vocabPractice.readingNarrowedSuggestion },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        val updatedState = rememberUpdatedState(reviewState to answers)

        ExpandablePracticeAnswerButtonsRow(
            state = remember {
                derivedStateOf {
                    val (state, updatedAnswers) = updatedState.value
                    ExpandableVocabPracticeAnswersRowState(
                        answers = updatedAnswers,
                        showButton = state.isRevealed.value,
                        highlightHard = state.isRevealed.value &&
                                (showing.isNoteHintOpen.value ||
                                        suggestsHardAfterNarrowing(state.partAnswers.value))
                    )
                }
            },
            onClick = {
                // A stray second tap can land after the next card has loaded,
                // when nothing is answered yet; ignore it instead of crashing.
                if (!reviewState.isRevealed.value) return@ExpandablePracticeAnswerButtonsRow
                val updatedAnswer = it.copy(
                    mistakes = reviewState.partAnswers.value.count { answer -> !answer.isCorrect }
                )
                onNextClick(updatedAnswer)
            },
            modifier = Modifier.width(IntrinsicSize.Max)
        )
    }
}


@Composable
private fun TypedAnswerSection(
    reviewState: VocabReviewState.Reading,
    onSubmit: (String) -> Unit,
    onDontKnowClick: () -> Unit,
    onNextPartClick: () -> Unit
) {
    val partIndex = reviewState.currentPartIndex.value
    val shownAnswer = reviewState.partAnswers.value.getOrNull(partIndex)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        if (shownAnswer != null) {
            TypedAnswerComparison(shownAnswer, reviewState::shownAnswer)
            if (reviewState.isAwaitingNextPart.value) {
                Button(
                    onClick = onNextPartClick,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(resolveString { vocabPractice.readingTypingNextPartButton })
                }
            }
        } else {
            // A new field for each part, so that nothing carries over
            key(reviewState, partIndex) {
                TypedAnswerField(onSubmit, onDontKnowClick)
            }
        }
    }
}

@Composable
private fun TypedAnswerField(onSubmit: (String) -> Unit, onDontKnowClick: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    // A trailing n is only turned into ん on submitting, as it may still become na, ni...
    val submit = { if (text.isNotBlank()) onSubmit(romajiToHiragana(text)) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = romajiToHiragana(it, isFinal = false) },
            singleLine = true,
            label = { Text(resolveString { vocabPractice.readingTypingFieldHint }) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                hintLocales = LocaleList(Locale("ja"))
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f, fill = false).focusRequester(focusRequester)
        )
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = submit,
                enabled = text.isNotBlank()
            ) {
                Text(resolveString { vocabPractice.readingTypingCheckButton })
            }
            TextButton(onClick = onDontKnowClick) {
                Text(resolveString { vocabPractice.readingDontKnowButton })
            }
        }
    }
}

@Composable
private fun TypedAnswerComparison(
    answer: VocabReadingPartAnswer,
    shownAnswer: (VocabReadingPart, String) -> String
) {
    val diff = diffTypedReading(answer.answer, answer.part.correctAnswer).let { diff ->
        // One character for one, so the marks stay on the same characters
        val shownCorrect = shownAnswer(answer.part, diff.correct.map { it.character }.joinToString(""))
        diff.copy(correct = diff.correct.mapIndexed { index, it -> it.copy(character = shownCorrect[index]) })
    }
    val errorColor = MaterialTheme.colorScheme.error

    fun List<ReadingDiffCharacter>.marked(prefix: String) = buildAnnotatedString {
        append(prefix)
        forEach {
            if (it.differs) {
                withStyle(
                    SpanStyle(
                        color = errorColor,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    )
                ) { append(it.character) }
            } else {
                append(it.character)
            }
        }
    }

    val typedLabel = resolveString { vocabPractice.readingTypingYourAnswerLabel }
    val correctLabel = resolveString { vocabPractice.readingTypingCorrectAnswerLabel }

    if (!answer.dontKnow) Text(
        text = diff.typed.marked(typedLabel),
        style = MaterialTheme.typography.titleLarge,
        color = if (answer.isCorrect) MaterialTheme.extraColorScheme.success
        else MaterialTheme.colorScheme.onSurface
    )
    if (!answer.isCorrect) {
        Text(
            text = diff.correct.marked(correctLabel),
            style = MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
private fun WrongPartsSection(
    wrongAnswers: List<VocabReadingPartAnswer>,
    shownAnswer: (VocabReadingPart, String) -> String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = resolveString { vocabPractice.readingWrongPartsTitle },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.error
        )
        wrongAnswers.forEach {
            Text(
                text = resolveString {
                    if (it.dontKnow) vocabPractice.readingWrongPartDontKnowMessage(
                        it.part.text,
                        shownAnswer(it.part, it.part.correctAnswer)
                    ) else vocabPractice.readingWrongPartMessage(
                        it.part.text,
                        shownAnswer(it.part, it.part.correctAnswer),
                        shownAnswer(it.part, it.answer)
                    )
                },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ReadingAnswerButton(
    answer: String,
    shownAnswer: String,
    selectedAnswer: SelectedReadingAnswer?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    faded: Boolean = false
) {

    // Opacity only, which never changes the layout
    val alpha by animateFloatAsState(if (faded) FADED_OPTION_ALPHA else 1f)

    val (textColor, containerColor) = MaterialTheme.run {
        when {
            answer == selectedAnswer?.correct -> {
                colorScheme.surface to extraColorScheme.success
            }

            answer == selectedAnswer?.selected && !selectedAnswer.isCorrect -> {
                colorScheme.surface to colorScheme.error
            }

            else -> {
                colorScheme.onSurface to colorScheme.surface
            }
        }
    }

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            contentColor = textColor,
            disabledContentColor = textColor,
            containerColor = containerColor,
            disabledContainerColor = containerColor
        ),
        enabled = enabled,
        modifier = modifier.graphicsLayer { this.alpha = alpha }
    ) {
        Text(text = shownAnswer, style = MaterialTheme.typography.titleMedium)
    }
}
