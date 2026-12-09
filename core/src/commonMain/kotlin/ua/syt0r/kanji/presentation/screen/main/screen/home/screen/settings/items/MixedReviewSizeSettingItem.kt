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
import ua.syt0r.kanji.core.user_data.preferences.PreferencesMixedReviewSize
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsPreferencePickerDialog
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

enum class DisplayableMixedReviewSize(val prefType: PreferencesMixedReviewSize) : DisplayableEnum {

    Ten(PreferencesMixedReviewSize.Ten),
    Twenty(PreferencesMixedReviewSize.Twenty),
    Thirty(PreferencesMixedReviewSize.Thirty),
    Fifty(PreferencesMixedReviewSize.Fifty);

    override val titleResolver: StringResolveScope<String> = { prefType.size.toString() }

    companion object {
        fun from(prefType: PreferencesMixedReviewSize): DisplayableMixedReviewSize =
            entries.first { it.prefType == prefType }
    }

}

/** How many due items a mixed review takes: 10, 20, 30 or 50. */
class MixedReviewSizeSettingItem(
    private val practicePreferences: PreferencesContract.PracticePreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var size: MutableState<DisplayableMixedReviewSize>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        size = mutableStateOf(DisplayableMixedReviewSize.from(practicePreferences.mixedReviewSize.get()))

        // The value can change while this item is alive, such as when restoring a backup
        practicePreferences.mixedReviewSize.onModified
            .onEach { size.value = DisplayableMixedReviewSize.from(it) }
            .launchIn(coroutineScope)

        snapshotFlow { size.value }
            .drop(1)
            .onEach { practicePreferences.mixedReviewSize.set(it.prefType) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val title = resolveString { mixedReview.sizeSettingTitle }
        var showPicker by rememberSaveable { mutableStateOf(false) }

        ListItem(
            headlineContent = { Text(title) },
            supportingContent = {
                Column {
                    Text(resolveString(size.value.titleResolver))
                    Text(resolveString { mixedReview.sizeSettingMessage })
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
                options = DisplayableMixedReviewSize.entries,
                defaultSelected = size.value,
                onSelected = { size.value = it }
            )
        }
    }

}
