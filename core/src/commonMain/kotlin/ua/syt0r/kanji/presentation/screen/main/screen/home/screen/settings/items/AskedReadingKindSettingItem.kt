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

/** On, or off: reading cards say whether the part being asked takes its on or its kun reading. */
class AskedReadingKindSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var enabled: MutableState<Boolean>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        enabled = mutableStateOf(practicePreferences.showAskedReadingKind.get())

        practicePreferences.showAskedReadingKind.onModified
            .onEach { enabled.value = it }
            .launchIn(coroutineScope)

        snapshotFlow { enabled.value }
            .drop(1)
            .onEach { practicePreferences.showAskedReadingKind.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        SettingsSwitchRow(
            title = resolveString { settings.askedReadingKindTitle },
            message = resolveString { settings.askedReadingKindMessage },
            isEnabled = enabled.value,
            onToggled = { enabled.value = !enabled.value }
        )
    }

}
