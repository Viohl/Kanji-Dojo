package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.user_data.preferences.PreferencesNarrowOptionsDelay
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsPreferencePickerDialog
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

enum class DisplayableNarrowOptionsDelay(val prefType: PreferencesNarrowOptionsDelay) : DisplayableEnum {

    Off(PreferencesNarrowOptionsDelay.Off),
    Seconds6(PreferencesNarrowOptionsDelay.Seconds6),
    Seconds10(PreferencesNarrowOptionsDelay.Seconds10),
    Seconds15(PreferencesNarrowOptionsDelay.Seconds15),
    Seconds20(PreferencesNarrowOptionsDelay.Seconds20);

    override val titleResolver: StringResolveScope<String> = {
        prefType.seconds?.let { settings.narrowOptionsSeconds(it) } ?: settings.narrowOptionsOff
    }

    companion object {
        fun from(prefType: PreferencesNarrowOptionsDelay): DisplayableNarrowOptionsDelay =
            entries.first { it.prefType == prefType }
    }

}

/** Off, or a pause after which half the wrong options of the reading picker fade. */
class NarrowOptionsSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var delay: MutableState<DisplayableNarrowOptionsDelay>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        delay = mutableStateOf(DisplayableNarrowOptionsDelay.from(practicePreferences.narrowOptionsDelay.get()))

        // The value can change while this item is alive, such as when restoring a backup
        practicePreferences.narrowOptionsDelay.onModified
            .onEach { delay.value = DisplayableNarrowOptionsDelay.from(it) }
            .launchIn(coroutineScope)

        snapshotFlow { delay.value }
            .drop(1)
            .onEach { practicePreferences.narrowOptionsDelay.set(it.prefType) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val title = resolveString { settings.narrowOptionsTitle }
        var showPicker by rememberSaveable { mutableStateOf(false) }

        ListItem(
            headlineContent = { Text(title) },
            supportingContent = {
                Column {
                    Text(resolveString(delay.value.titleResolver))
                    Text(resolveString { settings.narrowOptionsMessage })
                }
            },
            modifier = Modifier.clip(MaterialTheme.shapes.medium)
                .fillMaxWidth()
                .clickable { showPicker = true }
        )

        if (showPicker) {
            SettingsPreferencePickerDialog(
                onDismissRequest = { showPicker = false },
                title = title,
                options = DisplayableNarrowOptionsDelay.entries,
                defaultSelected = delay.value,
                onSelected = { delay.value = it }
            )
        }
    }

}
