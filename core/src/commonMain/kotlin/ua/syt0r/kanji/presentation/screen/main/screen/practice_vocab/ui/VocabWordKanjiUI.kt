package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.ui.LetterNotesSummary
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabWordKanji

/**
 * The kanji of the word: each opens its info screen, with its radicals on one line and the notes
 * on it. Only show it once the card is answered.
 */
@Composable
fun VocabWordKanjiUI(
    kanji: List<VocabWordKanji>,
    onKanjiClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (kanji.isEmpty()) return

    Column(
        modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        kanji.forEach {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Surface's own onClick: with Modifier.clickable on a plain Surface, the tap
                    // has to get past the pointer-input layer that Surface adds inside it
                    Surface(
                        onClick = { onKanjiClick(it.character) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = it.character,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    if (it.radicals.isNotEmpty()) {
                        Text(
                            text = it.radicals.joinToString(" "),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                LetterNotesSummary(character = it.character)
            }
        }
    }
}
