package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.core.japanese.kanaToRomaji
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabCardPart

/**
 * The reading of a word on lines of its own, for the [parts] on show. The kana is left out when the
 * word is there too, as it is then the word's furigana.
 */
@Composable
fun VocabReadingLines(
    parts: Set<VocabCardPart>,
    /** As shown on cards, so perhaps with on readings in katakana. */
    kanaReading: String,
    /** As stored, which the romaji comes from. */
    storedReading: String,
    modifier: Modifier = Modifier,
    kanaStyle: TextStyle = MaterialTheme.typography.headlineMedium
) {
    if (VocabCardPart.Kana in parts && VocabCardPart.Word !in parts) {
        Text(
            text = kanaReading,
            style = kanaStyle,
            textAlign = TextAlign.Center,
            modifier = modifier.padding(vertical = 4.dp)
        )
    }
    if (VocabCardPart.Romaji in parts) {
        Text(
            text = remember(storedReading) { storedReading.kanaToRomaji() },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = modifier.padding(vertical = 4.dp)
        )
    }
}
