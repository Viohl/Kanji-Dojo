package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart
import ua.syt0r.kanji.presentation.common.ui.NoteHintSection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.extraColorScheme
import ua.syt0r.kanji.presentation.common.ui.CenteredBoxWithSide
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.common.ui.ItemNotesPracticeSection
import ua.syt0r.kanji.presentation.common.ui.PitchAccentForWord
import ua.syt0r.kanji.presentation.common.ui.SpeakButton
import ua.syt0r.kanji.presentation.common.ui.rememberCardPromptFontFamily
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.screen.main.screen.info.toNoteTarget
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.ExpandablePracticeAnswerButtonsRow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.ExpandableVocabPracticeAnswersRowState
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabQuizAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabQuizKind
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

private const val OPTION_TAP_DELAY_MS = 300L

/**
 * The meaning quiz and the reverse quiz: a prompt, six options, and once one is picked (or "Don't
 * know") the whole entry and the four grade buttons. Nothing here picks a grade.
 */
@Composable
fun VocabPracticeQuizUI(
    reviewState: VocabReviewState.Quiz,
    showing: CardShowing,
    answers: PracticeAnswers,
    onInfoClick: () -> Unit,
    onAnswerSelected: (String) -> Unit,
    onDontKnowClick: () -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    showSentenceFurigana: Boolean = true,
    onShowSentenceFuriganaChange: (Boolean) -> Unit = {},
    onKanjiClick: (String) -> Unit = {}
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
    ) {

        val answer by reviewState.answer
        val isRevealed by reviewState.isRevealed

        // The first tap must not land on an option under the finger from the last card's grade button
        var acceptsTaps by remember(reviewState) { mutableStateOf(false) }
        LaunchedEffect(reviewState) {
            delay(OPTION_TAP_DELAY_MS)
            acceptsTaps = true
        }

        val promptFont = rememberCardPromptFontFamily(showing)
        val isReverse = reviewState.kind == VocabQuizKind.Reverse

        // The question shows what was chosen for it, and the answer brings the rest
        val question = reviewState.question
        val readingLines = @Composable {
            VocabReadingLines(
                // The word that comes with the answer has its own furigana, and doesn't take the
                // question's kana away
                parts = question,
                kanaReading = reviewState.promptKanaReading,
                storedReading = reviewState.speechText,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        val wordUI = @Composable { withSpeakButton: Boolean ->
            CenteredBoxWithSide(
                placeSideContentAtStart = false,
                centerContent = {
                    FuriganaText(
                        furiganaString = if (isRevealed) reviewState.revealedReading else reviewState.promptReading,
                        textStyle = MaterialTheme.typography.displayLarge.run {
                            if (promptFont != null) copy(fontFamily = promptFont) else this
                        },
                        annotationTextStyle = MaterialTheme.typography.bodyLarge,
                        onKanjiClick = onKanjiClick.takeIf { isRevealed }
                    )
                },
                sideContent = {
                    // Space is kept so the word doesn't move when the button comes
                    Box(Modifier.size(48.dp)) { if (withSpeakButton) SpeakButton(reviewState.speechText) }
                }
            )
        }

        if (!isReverse) {
            if (VocabCardPart.Word in question) wordUI(isRevealed)
            readingLines()
            if (isRevealed) {
                if (VocabCardPart.Word !in question) wordUI(true)
                PitchAccentForWord(reviewState.revealedReading)
            }
        } else {
            if (VocabCardPart.Meaning in question) {
                CenteredBoxWithSide(
                    modifier = Modifier.widthIn(max = 400.dp),
                    placeSideContentAtStart = false,
                    centerContent = {
                        Text(
                            text = reviewState.meaning,
                            style = MaterialTheme.typography.displaySmall,
                            textAlign = TextAlign.Center
                        )
                    },
                    sideContent = {
                        // Speaking the reading is no hint when the question gives it
                        val givesReading = VocabCardPart.Kana in question || VocabCardPart.Romaji in question
                        Box(Modifier.size(48.dp)) {
                            if (isRevealed || givesReading) SpeakButton(reviewState.speechText)
                        }
                    }
                )
            }
            readingLines()
            if (isRevealed) {
                wordUI(VocabCardPart.Meaning !in question)
                PitchAccentForWord(reviewState.revealedReading)
            }
        }

        if (isRevealed) {
            if (VocabCardPart.Meaning !in question) {
                CenteredBoxWithSide(
                    modifier = Modifier.widthIn(max = 400.dp),
                    placeSideContentAtStart = false,
                    centerContent = {
                        Text(
                            text = reviewState.meaning,
                            style = MaterialTheme.typography.displaySmall,
                            textAlign = TextAlign.Center
                        )
                    },
                    sideContent = {
                        IconButton(onClick = onInfoClick) { Icon(Icons.Default.ArrowOutward, null) }
                    }
                )
            } else {
                IconButton(onClick = onInfoClick) { Icon(Icons.Default.ArrowOutward, null) }
            }
        }

        NoteHintSection(
            target = reviewState.vocabReference.toNoteTarget(),
            isOpen = showing.isNoteHintOpen,
            isRevealed = isRevealed,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        if (isRevealed) {
            ItemNotesPracticeSection(
                target = reviewState.vocabReference.toNoteTarget(),
                practiceType = (if (isReverse) VocabPracticeType.ReverseQuiz else VocabPracticeType.MeaningQuiz)
                    .srsPracticeType.value,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            VocabWordKanjiUI(
                kanji = reviewState.kanji,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            reviewState.exampleSentence?.let {
                VocabExampleSentenceUI(
                    sentence = it,
                    showFurigana = showSentenceFurigana,
                    onShowFuriganaChange = onShowSentenceFuriganaChange,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
        ) {
            reviewState.options.forEach { option ->
                QuizOptionButton(
                    option = option,
                    isCorrectOption = option == reviewState.correctOption,
                    answer = answer,
                    enabled = !isRevealed && acceptsTaps,
                    reverse = isReverse,
                    onClick = { onAnswerSelected(option) }
                )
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

        val updatedState = rememberUpdatedState(reviewState to answers)
        ExpandablePracticeAnswerButtonsRow(
            state = remember {
                derivedStateOf {
                    val (state, updatedAnswers) = updatedState.value
                    ExpandableVocabPracticeAnswersRowState(
                        answers = updatedAnswers,
                        showButton = state.isRevealed.value,
                        highlightHard = state.isRevealed.value && showing.isNoteHintOpen.value
                    )
                }
            },
            onClick = {
                // A stray second tap can land after the next card has loaded, when nothing is answered
                if (!reviewState.isRevealed.value) return@ExpandablePracticeAnswerButtonsRow
                // Wrong picks are logged as answers; "mistakes" is shown as stroke mistakes in session details
                onNextClick(it)
            },
            modifier = Modifier.width(IntrinsicSize.Max)
        )
    }
}

@Composable
private fun QuizOptionButton(
    option: String,
    isCorrectOption: Boolean,
    answer: VocabQuizAnswer?,
    enabled: Boolean,
    reverse: Boolean,
    onClick: () -> Unit
) {
    val (textColor, containerColor) = MaterialTheme.run {
        when {
            // The right option shows once the question is answered, whatever was picked
            answer != null && isCorrectOption -> colorScheme.surface to extraColorScheme.success
            answer != null && answer.picked == option -> colorScheme.surface to colorScheme.error
            else -> colorScheme.onSurface to colorScheme.surface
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
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = option,
            style = if (reverse) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
    }
}
