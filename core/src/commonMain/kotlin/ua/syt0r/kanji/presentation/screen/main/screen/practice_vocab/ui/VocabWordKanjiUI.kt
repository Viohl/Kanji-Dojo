package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.ui.LetterNotesSummary
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabWordKanji

/**
 * Per kanji of the word: its radicals on one line and the notes on it. The kanji themselves are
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
                if (it.radicals.isNotEmpty()) {
                    Text(
                        text = it.character + "  " + it.radicals.joinToString(" "),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                LetterNotesSummary(character = it.character)
            }
        }
    }
}
