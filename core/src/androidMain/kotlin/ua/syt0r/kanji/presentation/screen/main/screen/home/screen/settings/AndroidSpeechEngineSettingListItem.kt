package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import ua.syt0r.kanji.core.tts.AndroidJapaneseSpeech
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState

/**
 * Which text-to-speech engine speaks Japanese, and, when that engine has several, which voice.
 */
class AndroidSpeechEngineSettingListItem(
    private val speech: AndroidJapaneseSpeech
) : SettingsScreenContract.ListItem {

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val state by speech.state.collectAsState()
        val strings = resolveString { speech }

        var showEnginePicker by rememberSaveable { mutableStateOf(false) }
        var showVoicePicker by rememberSaveable { mutableStateOf(false) }

        val chosenLabel = state.engines.firstOrNull { it.packageName == state.chosenEngine }?.label
        val activeLabel = state.engines.firstOrNull { it.packageName == state.activeEngine }?.label
        val engineName = when {
            state.chosenEngine != null -> chosenLabel ?: state.chosenEngine.orEmpty()
            activeLabel != null -> strings.engineAutomaticUsing(activeLabel)
            else -> strings.engineAutomatic
        }

        SettingsTextButton(
            title = strings.engineTitle,
            subtitle = when {
                state.canSpeakJapanese -> engineName
                else -> engineName + "\n" + strings.engineCannotSpeak
            },
            onClick = { showEnginePicker = true }
        )

        if (state.canSpeakJapanese && state.voices.size > 1) {
            SettingsTextButton(
                title = strings.voiceTitle,
                subtitle = state.chosenVoice ?: strings.voiceDefault,
                onClick = { showVoicePicker = true }
            )
        }

        if (showEnginePicker) {
            val options = listOf<Pair<String?, String>>(null to strings.engineAutomatic) +
                    state.engines.map { it.packageName to it.label }
            ChoiceDialog(
                title = strings.engineTitle,
                options = options,
                selected = state.chosenEngine,
                onDismissRequest = { showEnginePicker = false },
                onApply = { speech.setEngine(it) }
            )
        }

        if (showVoicePicker) {
            val options = listOf<Pair<String?, String>>(null to strings.voiceDefault) +
                    state.voices.map { it.name to it.name }
            ChoiceDialog(
                title = strings.voiceTitle,
                options = options,
                selected = state.chosenVoice,
                onDismissRequest = { showVoicePicker = false },
                onApply = { speech.setVoice(it) }
            )
        }
    }

}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String?, String>>,
    selected: String?,
    onDismissRequest: () -> Unit,
    onApply: (String?) -> Unit
) {
    var current by remember { mutableStateOf(selected) }

    MultiplatformDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        content = {
            options.forEach { (value, label) ->
                val isSelected = current == value
                ListItem(
                    headlineContent = { Text(label) },
                    trailingContent = { if (isSelected) Icon(Icons.Default.Check, null) },
                    colors = ListItemDefaults.colors(
                        containerColor = when {
                            isSelected -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.surface
                        }
                    ),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.large)
                        .clickable { current = value }
                )
            }
        },
        buttons = {
            TextButton(onDismissRequest) {
                Text(resolveString { settings.pickerDialogCancel })
            }
            TextButton(
                onClick = {
                    onApply(current)
                    onDismissRequest()
                }
            ) { Text(resolveString { settings.pickerDialogApply }) }
        }
    )
}
