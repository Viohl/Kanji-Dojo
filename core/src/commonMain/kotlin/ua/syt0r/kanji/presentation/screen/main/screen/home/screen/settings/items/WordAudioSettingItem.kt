package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/**
 * Whether the word is spoken once a card is answered. With no Japanese voice installed the switch
 * still works, but the line under it says what is missing instead.
 */
class WordAudioSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences,
    private val speech: JapaneseSpeech
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var enabled: MutableState<Boolean>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        enabled = mutableStateOf(practicePreferences.vocabAutoPlayAudio.get())

        practicePreferences.vocabAutoPlayAudio.onModified
            .onEach { enabled.value = it }
            .launchIn(coroutineScope)

        snapshotFlow { enabled.value }
            .drop(1)
            .onEach { practicePreferences.vocabAutoPlayAudio.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val isAvailable by speech.isAvailable.collectAsState()
        SettingsSwitchRow(
            title = resolveString { speech.autoPlayTitle },
            message = resolveString {
                if (isAvailable) speech.autoPlayMessage else speech.noVoiceMessage
            },
            isEnabled = enabled.value,
            onToggled = { enabled.value = !enabled.value }
        )
    }

}
