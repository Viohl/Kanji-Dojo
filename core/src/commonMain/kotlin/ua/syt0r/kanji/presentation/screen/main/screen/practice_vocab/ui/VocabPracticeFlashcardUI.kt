package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import ua.syt0r.kanji.presentation.common.ui.NoteHintSection
import ua.syt0r.kanji.presentation.common.ui.PitchAccentForWord
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.presentation.common.ui.ItemNotesPracticeSection
import ua.syt0r.kanji.presentation.screen.main.screen.info.toNoteTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.presentation.common.AutopaddedScrollableColumn
import ua.syt0r.kanji.presentation.common.theme.Dimens
import ua.syt0r.kanji.presentation.common.ui.CenteredBoxWithSide
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.common.ui.rememberCardPromptFontFamily
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.CardShowing
import ua.syt0r.kanji.presentation.common.ui.SpeakButton
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.FlashcardPracticeAnswerButtonsRow
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswer
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.PracticeAnswers
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabReviewState

@Composable
fun VocabPracticeFlashcardUI(
    reviewState: VocabReviewState.Flashcard,
    showing: CardShowing,
    answers: PracticeAnswers,
    onRevealAnswerClick: () -> Unit,
    onNextClick: (PracticeAnswer) -> Unit,
    onInfoClick: () -> Unit,
    showSentenceFurigana: Boolean = true,
    onShowSentenceFuriganaChange: (Boolean) -> Unit = {},
    onKanjiClick: (String) -> Unit = {}
) {

    AutopaddedScrollableColumn(
        modifier = Modifier.fillMaxSize(),
        bottomOverlayContent = {
            FlashcardPracticeAnswerButtonsRow(
                answers = answers,
                showAnswer = reviewState.showAnswer,
                onRevealAnswerClick = onRevealAnswerClick,
                onAnswerClick = onNextClick,
                highlightHard = showing.isNoteHintOpen.value
            )
        }
    ) {

        val meaningUI = @Composable {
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
                        enabled = reviewState.showAnswer.value,
                        onClick = onInfoClick
                    ) {
                        Icon(Icons.Default.ArrowOutward, null)
                    }
                }
            )
        }

        // With the meaning in front the word is the answer, which keeps the normal font
        val promptFont = rememberCardPromptFontFamily(showing)
            .takeIf { !reviewState.showMeaningInFront }

        val wordUI = @Composable { furigana: FuriganaString ->
            CenteredBoxWithSide(
                placeSideContentAtStart = false,
                centerContent = {
                    FuriganaText(
                        furiganaString = furigana,
                        textStyle = MaterialTheme.typography.displayLarge.run {
                            if (promptFont != null) copy(fontFamily = promptFont) else this
                        },
                        annotationTextStyle = MaterialTheme.typography.bodyLarge,
                        // Only once answered: the word is the prompt until then
                        onKanjiClick = onKanjiClick.takeIf { reviewState.showAnswer.value }
                    )
                },
                sideContent = {
                    Box(Modifier.size(48.dp)) {
                        if (reviewState.showAnswer.value) SpeakButton(reviewState.speechText)
                    }
                }
            )
        }

        val sentenceUI = @Composable { revealed: Boolean ->
            reviewState.exampleSentence?.let {
                Spacer(Modifier.height(Dimens.SpacingBig))
                if (revealed) {
                    VocabExampleSentenceUI(
                        sentence = it,
                        showFurigana = showSentenceFurigana,
                        onShowFuriganaChange = onShowSentenceFuriganaChange
                    )
                } else {
                    // The word's own furigana and the translation would give the answer away
                    SelectionContainer {
                        Text(
                            text = it.text,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(Dimens.ScreenWidth)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            if (reviewState.showMeaningInFront) {

                meaningUI()

                if (reviewState.showAnswer.value) {
                    Spacer(Modifier.height(8.dp))
                    wordUI(reviewState.reading)
                    PitchAccentForWord(reviewState.reading)
                    sentenceUI(true)
                }

            } else {

                val text = reviewState.run { if (showAnswer.value) reading else noFuriganaReading }
                wordUI(text)

                if (reviewState.showAnswer.value) {
                    PitchAccentForWord(reviewState.reading)
                    Spacer(Modifier.height(Dimens.SpacingMid))
                    meaningUI()
                }

                sentenceUI(reviewState.showAnswer.value)

            }

            NoteHintSection(
                target = reviewState.vocabReference.toNoteTarget(),
                isOpen = showing.isNoteHintOpen,
                isRevealed = reviewState.showAnswer.value,
                modifier = Modifier.padding(top = Dimens.SpacingMid)
            )

            if (reviewState.showAnswer.value) {
                Spacer(Modifier.height(Dimens.SpacingMid))
                ItemNotesPracticeSection(
                    target = reviewState.vocabReference.toNoteTarget(),
                    practiceType = VocabPracticeType.Flashcard.srsPracticeType.value
                )
                VocabWordKanjiUI(
                    kanji = reviewState.kanji,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

        }

    }

}
