package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.core.WordReadingOption
import ua.syt0r.kanji.core.app_data.data.formattedVocabStringReading
import ua.syt0r.kanji.presentation.common.resources.string.resolveString

/** Choose which reading of a word a card tests. Draws nothing for a word with one reading. */
@Composable
fun WordReadingChooser(
    options: List<WordReadingOption>,
    selected: WordReadingOption?,
    onSelected: (WordReadingOption) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.size < 2) return
    val strings = resolveString { wordReading }

    Column(modifier = modifier.fillMaxWidth().selectableGroup()) {
        Text(
            text = strings.chooserTitle,
            style = MaterialTheme.typography.labelMedium
        )
        Text(
            text = strings.chooserMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        options.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.RadioButton) { onSelected(option) }
                    .padding(vertical = 2.dp)
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(
                    text = formattedVocabStringReading(option.kanaReading, option.kanjiReading),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
        }
    }
}
