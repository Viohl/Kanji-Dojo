package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.common.ui.SpeakButton
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabExampleSentence

/**
 * The example sentence with the word marked, its translation and a furigana switch. Only show it
 * once the card is answered.
 */
@Composable
fun VocabExampleSentenceUI(
    sentence: VocabExampleSentence,
    showFurigana: Boolean,
    onShowFuriganaChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.widthIn(max = 400.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SelectionContainer {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (showFurigana) {
                    FuriganaText(
                        furiganaString = sentence.furigana,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                        highlightRange = sentence.highlight
                    )
                } else {
                    val highlightColor = MaterialTheme.colorScheme.primary
                    Text(
                        text = remember(sentence, highlightColor) {
                            buildAnnotatedString {
                                val range = sentence.highlight
                                if (range == null) {
                                    append(sentence.text)
                                } else {
                                    append(sentence.text.substring(0, range.first))
                                    withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                                        append(sentence.text.substring(range.first, range.last + 1))
                                    }
                                    append(sentence.text.substring(range.last + 1))
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = sentence.translation,
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = showFurigana,
                onClick = { onShowFuriganaChange(!showFurigana) },
                label = { Text(resolveString { vocabPractice.sentenceFuriganaToggle }) }
            )
            SpeakButton(sentence.speechText)
        }
    }
}
