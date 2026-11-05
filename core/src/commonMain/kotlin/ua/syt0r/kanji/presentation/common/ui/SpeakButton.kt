package ua.syt0r.kanji.presentation.common.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.presentation.common.resources.string.resolveString

/**
 * Speaks [text]. Nothing is drawn when there's no Japanese voice, so it takes no room. Only put it
 * where the answer is already showing, as it speaks the reading.
 */
@Composable
fun SpeakButton(
    text: String,
    modifier: Modifier = Modifier,
    engine: JapaneseSpeech = koinInject()
) {
    val isAvailable by engine.isAvailable.collectAsState()
    if (!isAvailable) return

    IconButton(
        onClick = { engine.speak(text) },
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = resolveString { speech.playButton }
        )
    }
}
