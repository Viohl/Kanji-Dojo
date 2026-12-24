package ua.syt0r.kanji.presentation.common.ui.kanji

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.core.kanji_parts.KanjiPartSound
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString

data class KanjiRadicalsSectionData(
    val strokes: List<Path>,
    val radicals: List<KanjiRadicalDetails>
)

data class KanjiRadicalDetails(
    val value: String,
    val strokeIndicies: Set<Int>,
    val meanings: List<String>,
    /** False for a part inside another part, which is listed under it. */
    val isMain: Boolean = true,
    /** Set on the part that gives the kanji its on reading. */
    val sound: KanjiPartSound? = null
)

@Composable
fun KanjiRadicalUI(
    strokes: List<Path>,
    radicalDetails: KanjiRadicalDetails,
    onRadicalClick: (String) -> Unit,
) {
    val coloredStrokes = strokes.mapIndexed { index, path ->
        ColoredStroke(
            path = path,
            color = when (index in radicalDetails.strokeIndicies) {
                true -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    }

    AppListItem(
        modifier = Modifier.padding(start = if (radicalDetails.isMain) 0.dp else 24.dp),
        leadingContent = {
            HighlightedLetter(
                letter = radicalDetails.value,
                onClick = onRadicalClick
            )
        },
        headlineContent = {
            Text(
                text = radicalDetails.meanings.joinToString(),
                style = if (radicalDetails.isMain) MaterialTheme.typography.bodyLarge
                else MaterialTheme.typography.bodyMedium
            )
        },
        supportingContent = radicalDetails.sound?.let { sound ->
            {
                Text(
                    text = resolveString { kanjiParts.sound(sound) },
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        trailingContent = {
            RadicalKanji(
                strokes = coloredStrokes,
                modifier = Modifier.size(40.dp)
            )
        }
    )
}