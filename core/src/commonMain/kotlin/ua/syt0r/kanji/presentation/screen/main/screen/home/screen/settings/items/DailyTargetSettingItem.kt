package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.items

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import ua.syt0r.kanji.core.user_data.preferences.DailyReviewTarget
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.user_data.preferences.getDailyReviewTarget
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract

class DailyTargetSettingItem(
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var target: MutableState<Int>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        target = mutableStateOf(appPreferences.getDailyReviewTarget())

        // Can change while this item is alive, such as when restoring a backup
        appPreferences.dailyReviewTarget.onModified
            .map { DailyReviewTarget.normalise(it) }
            .onEach { target.value = it }
            .launchIn(coroutineScope)

        // Saved on each step; the dashboard and widget only read it
        snapshotFlow { target.value }
            .drop(1)
            .onEach { appPreferences.dailyReviewTarget.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val value by target
        val steps = (DailyReviewTarget.Max - DailyReviewTarget.Min) / DailyReviewTarget.Step - 1
        ListItem(
            headlineContent = { Text(resolveString { settings.dailyTargetTitle }) },
            supportingContent = {
                Column {
                    Text(resolveString { settings.dailyTargetValue(value) })
                    Slider(
                        value = value.toFloat(),
                        onValueChange = {
                            target.value = DailyReviewTarget.normalise(
                                (it / DailyReviewTarget.Step).roundToInt() * DailyReviewTarget.Step
                            )
                        },
                        valueRange = DailyReviewTarget.Min.toFloat()..DailyReviewTarget.Max.toFloat(),
                        steps = steps,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(resolveString { settings.dailyTargetMessage })
                }
            }
        )
    }

}
