package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsSwitchRow

/** Off, or on: practice cards show on readings in katakana and kun readings in hiragana. */
class OnReadingsKatakanaSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var enabled: MutableState<Boolean>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        enabled = mutableStateOf(practicePreferences.onReadingsInKatakana.get())

        practicePreferences.onReadingsInKatakana.onModified
            .onEach { enabled.value = it }
            .launchIn(coroutineScope)

        snapshotFlow { enabled.value }
            .drop(1)
            .onEach { practicePreferences.onReadingsInKatakana.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        SettingsSwitchRow(
            title = resolveString { settings.onReadingsKatakanaTitle },
            message = resolveString { settings.onReadingsKatakanaMessage },
            isEnabled = enabled.value,
            onToggled = { enabled.value = !enabled.value }
        )
    }

}
