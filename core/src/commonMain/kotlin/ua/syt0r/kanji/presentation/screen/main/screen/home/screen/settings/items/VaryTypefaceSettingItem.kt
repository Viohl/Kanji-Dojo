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
import ua.syt0r.kanji.core.user_data.preferences.PreferencesCardTypefaceMode
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsPreferencePickerDialog
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

enum class DisplayableCardTypefaceMode(
    val prefType: PreferencesCardTypefaceMode,
    override val titleResolver: StringResolveScope<String>,
    val messageResolver: StringResolveScope<String?>
) : DisplayableEnum {

    Off(PreferencesCardTypefaceMode.Off, { typeface.modeOff }, { null }),
    EveryCard(PreferencesCardTypefaceMode.EveryCard, { typeface.modeEveryCard }, { typeface.varyMessage }),
    MoreAsILearn(
        PreferencesCardTypefaceMode.MoreAsILearn,
        { typeface.modeMoreAsILearn },
        { typeface.modeMoreAsILearnMessage }
    );

    companion object {
        fun from(prefType: PreferencesCardTypefaceMode): DisplayableCardTypefaceMode =
            entries.first { it.prefType == prefType }
    }

}

/** Off, every card, or more as I learn them: which typeface the prompt of a card is drawn in. */
class VaryTypefaceSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var mode: MutableState<DisplayableCardTypefaceMode>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        mode = mutableStateOf(DisplayableCardTypefaceMode.from(practicePreferences.cardTypefaceMode.get()))

        // The value can change while this item is alive, such as when restoring a backup
        practicePreferences.cardTypefaceMode.onModified
            .onEach { mode.value = DisplayableCardTypefaceMode.from(it) }
            .launchIn(coroutineScope)

        snapshotFlow { mode.value }
            .drop(1)
            .onEach { practicePreferences.cardTypefaceMode.set(it.prefType) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val title = resolveString { typeface.varyTitle }
        var showPicker by rememberSaveable { mutableStateOf(false) }
        val current = mode.value

        ListItem(
            headlineContent = { Text(title) },
            supportingContent = {
                Column {
                    Text(resolveString(current.titleResolver))
                    resolveString(current.messageResolver)?.let { Text(it) }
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
                options = DisplayableCardTypefaceMode.entries,
                defaultSelected = current,
                onSelected = { mode.value = it },
                optionMessage = { resolveString(it.messageResolver) }
            )
        }
    }

}
