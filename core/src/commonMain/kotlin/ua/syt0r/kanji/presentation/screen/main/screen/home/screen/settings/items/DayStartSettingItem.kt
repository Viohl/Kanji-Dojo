package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.clickable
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format
import ua.syt0r.kanji.core.time.StudyDay
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.CommonTimeFormat
import ua.syt0r.kanji.presentation.common.resources.string.StringResolveScope
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsPreferencePickerDialog
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.practice_common.DisplayableEnum

/** The hours in `StudyDay.DayStartHours`. */
enum class DisplayableDayStart(hour: Int) : DisplayableEnum {

    Hour0(0), Hour1(1), Hour2(2), Hour3(3), Hour4(4), Hour5(5), Hour6(6);

    val time: LocalTime = LocalTime(hour, 0)

    override val titleResolver: StringResolveScope<String> = { time.format(CommonTimeFormat) }

    companion object {
        fun from(time: LocalTime): DisplayableDayStart = entries.first { it.time == time }
    }

}

class DayStartSettingItem(
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var configuration: MutableState<DisplayableDayStart>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        configuration = mutableStateOf(DisplayableDayStart.from(appPreferences.getDayStart()))

        // The value can change while this item is alive, such as when restoring a backup
        appPreferences.dailyResetTime.onModified
            .map { DisplayableDayStart.from(StudyDay.normaliseDayStart(it)) }
            .onEach { configuration.value = it }
            .launchIn(coroutineScope)

        snapshotFlow { configuration.value }
            .drop(1)
            .onEach { appPreferences.dailyResetTime.set(it.time) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {

        val label = resolveString { settings.dayStartTitle }
        var showPicker by rememberSaveable { mutableStateOf(false) }

        ListItem(
            modifier = Modifier.clip(MaterialTheme.shapes.medium)
                .fillMaxWidth()
                .clickable { showPicker = true },
            headlineContent = { Text(label) },
            supportingContent = { Text(resolveString(configuration.value.titleResolver)) }
        )

        if (showPicker) {
            SettingsPreferencePickerDialog(
                onDismissRequest = { showPicker = false },
                title = label,
                options = DisplayableDayStart.entries,
                defaultSelected = configuration.value,
                onSelected = { configuration.value = it }
            )
        }

    }

}
