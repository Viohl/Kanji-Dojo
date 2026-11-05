package ua.syt0r.kanji.presentation.common.ui.kanji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.sp
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.tts.toSpokenReading
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import kotlin.math.max


@Composable
fun KanjiReadingsContainer(
    on: List<String>,
    kun: List<String>,
    modifier: Modifier = Modifier,
    /** Each reading gets a button that says it, when there's a Japanese voice. */
    speakable: Boolean = false
) {

    Layout(
        content = {
            on.takeIf { it.isNotEmpty() }?.also {
                ReadingsLabel(resolveString { onyomi })
                ReadingsRow(it, speakable)
            }

            kun.takeIf { it.isNotEmpty() }?.also {
                ReadingsLabel(resolveString { kunyomi })
                ReadingsRow(it, speakable)
            }
        },
        modifier = modifier
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }

        val horizontalSpacingPx = 8.dp.roundToPx()
        val verticalSpacingPx = 4.dp.roundToPx()

        val labelPlaceables = listOfNotNull(
            measurables.getOrNull(0),
            measurables.getOrNull(2)
        ).map {
            it.measure(constraints.copy(minWidth = 0, minHeight = 0))
        }

        val maxLabelWidth = labelPlaceables.maxOf { it.width }
        val readingsWidth = (constraints.maxWidth - maxLabelWidth - horizontalSpacingPx)
            .coerceAtLeast(0)

        val readingRowsPlaceables = listOfNotNull(
            measurables.getOrNull(1),
            measurables.getOrNull(3)
        ).map {
            it.measure(constraints.copy(maxWidth = readingsWidth, minWidth = 0, minHeight = 0))
        }

        layout(
            width = constraints.maxWidth,
            height = max(
                labelPlaceables.sumOf { it.height } + verticalSpacingPx,
                readingRowsPlaceables.sumOf { it.height } + verticalSpacingPx
            )
        ) {

            var y = 0
            labelPlaceables.zip(readingRowsPlaceables).forEachIndexed { index, (label, row) ->
                val labelBaseLine = label[FirstBaseline]
                val rowBaseLine = row[FirstBaseline]
                val labelShift = rowBaseLine - labelBaseLine

                label.place(0, y + labelShift)
                row.place(maxLabelWidth + horizontalSpacingPx, y)
                y += max(label.height, row.height) + verticalSpacingPx
            }

        }
    }

}

@Composable
private fun ReadingsLabel(title: String) {
    Text(
        text = title,
        modifier = Modifier.width(IntrinsicSize.Max)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingsRow(
    readings: List<String>,
    speakable: Boolean,
    engine: JapaneseSpeech = koinInject()
) {
    val canSpeak = speakable && engine.isAvailable.collectAsState().value
    val playDescription = resolveString { speech.playButton }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {

        readings.forEach {

            // One Text either way, so the label lines up with the first baseline of the row
            Text(
                text = buildAnnotatedString {
                    append(it)
                    if (canSpeak) {
                        append(" ")
                        appendInlineContent(SPEAKER_ICON_ID, "♪")
                    }
                },
                inlineContent = if (canSpeak) mapOf(
                    SPEAKER_ICON_ID to InlineTextContent(
                        placeholder = Placeholder(
                            width = 16.sp,
                            height = 16.sp,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = playDescription,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                ) else emptyMap(),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(
                        if (canSpeak) Modifier.clickable { engine.speak(it.toSpokenReading()) }
                        else Modifier
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                maxLines = 1
            )

        }

    }
}

private const val SPEAKER_ICON_ID = "speaker"
