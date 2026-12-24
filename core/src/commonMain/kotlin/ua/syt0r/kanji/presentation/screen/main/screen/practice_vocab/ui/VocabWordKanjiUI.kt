package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.ui.LetterNotesSummary
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabWordKanji

/**
 * Per kanji of the word: its main parts with their names, and the notes on it. The kanji themselves are
 * tappable in the word above, so there are no chips. Only show it once the card is answered.
 */
@Composable
fun VocabWordKanjiUI(
    kanji: List<VocabWordKanji>,
    modifier: Modifier = Modifier
) {
    if (kanji.isEmpty()) return

    Column(
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        kanji.forEach {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (it.parts.isNotEmpty()) KanjiPartsLine(it)
                LetterNotesSummary(character = it.character)
            }
        }
    }
}

/** 授: 扌 hand · 受 accept (Sound: じゅ). The part that gives the sound is in the accent colour. */
@Composable
private fun KanjiPartsLine(kanji: VocabWordKanji) {
    val partColor = MaterialTheme.colorScheme.onSurface
    val soundColor = MaterialTheme.colorScheme.primary
    val soundLabels = kanji.parts.map { part ->
        part.sound?.let { sound -> resolveString { kanjiParts.sound(sound) } }
    }
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = partColor)) { append(kanji.character) }
            append("  ")
            kanji.parts.forEachIndexed { index, part ->
                if (index > 0) append(" · ")
                withStyle(SpanStyle(color = partColor)) { append(part.part) }
                part.names.firstOrNull()?.let { append(" $it") }
                soundLabels[index]?.let {
                    withStyle(SpanStyle(color = soundColor)) { append(" ($it)") }
                }
            }
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
