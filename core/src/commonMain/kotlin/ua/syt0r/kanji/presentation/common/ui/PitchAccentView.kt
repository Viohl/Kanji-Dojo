package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.withoutAnnotations
import ua.syt0r.kanji.core.pitch.PitchAccent
import ua.syt0r.kanji.core.pitch.PitchAccentDictionary
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.resources.string.resolveString

/** The kana reading of a furigana string: annotations where there are any, else the text. */
fun FuriganaString.kanaReading(): String = compounds.joinToString("") {
    it.annotation?.takeIf { annotation -> annotation.isNotEmpty() } ?: it.text
}

/**
 * The pitch accent of a word, looked up by its written form and reading. Shows nothing while it
 * loads, when the word isn't in the dictionary, or when "Show pitch accent" is off.
 */
@Composable
fun PitchAccentForWord(
    writtenForm: String?,
    reading: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    if (reading.isBlank()) return
    val dictionary = koinInject<PitchAccentDictionary>()
    val preferences = koinInject<PreferencesContract.PracticePreferences>()
    val accents by produceState<List<Int>>(emptyList(), writtenForm, reading) {
        value = if (preferences.showPitchAccent.get()) dictionary.lookup(writtenForm, reading) else emptyList()
    }
    if (accents.isNotEmpty()) PitchAccentView(reading, accents, modifier, style)
}

@Composable
fun PitchAccentForWord(
    word: FuriganaString,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    PitchAccentForWord(word.withoutAnnotations(), word.kanaReading(), modifier, style)
}

/** One line per accent: the reading with a line over the high morae, a drop mark, and the number. */
@Composable
fun PitchAccentView(
    reading: String,
    accents: List<Int>,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val morae = remember(reading) { PitchAccent.morae(reading) }
    val color = LocalContentColor.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        accents.forEach { accent ->
            val high = PitchAccent.highMorae(morae.size, accent)
            val dropAfter = PitchAccent.dropAfter(morae.size, accent)
            Row(verticalAlignment = Alignment.Bottom) {
                morae.forEachIndexed { index, mora ->
                    Text(
                        text = mora,
                        style = style,
                        modifier = Modifier.drawBehind {
                            val stroke = 1.5.dp.toPx()
                            if (high[index]) {
                                drawLine(color, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
                            }
                            if (dropAfter == index + 1) {
                                // The line turns down after the last high mora
                                drawLine(color, Offset(size.width, 0f), Offset(size.width, size.height * 0.4f), stroke)
                            }
                        }
                    )
                }
                Text(
                    text = resolveString { pitchAccent.accentNumber(accent) },
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}
