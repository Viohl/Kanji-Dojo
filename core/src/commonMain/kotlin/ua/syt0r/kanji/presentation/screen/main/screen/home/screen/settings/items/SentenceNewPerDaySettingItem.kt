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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import ua.syt0r.kanji.core.sentences.SentenceNewPerDay
import ua.syt0r.kanji.core.sentences.getSentenceNewPerDay
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.settings.SettingsScreenContract
import kotlin.math.roundToInt

/** How many new graded sentences are introduced each study day. */
class SentenceNewPerDaySettingItem(
    private val appPreferences: PreferencesContract.AppPreferences
) : SettingsScreenContract.ConfigurableListItem {

    private lateinit var count: MutableState<Int>

    override suspend fun prepare(coroutineScope: CoroutineScope) {
        count = mutableStateOf(appPreferences.getSentenceNewPerDay())

        // Can change while this item is alive, such as when restoring a backup
        appPreferences.sentenceNewPerDay.onModified
            .map { SentenceNewPerDay.normalise(it) }
            .onEach { count.value = it }
            .launchIn(coroutineScope)

        snapshotFlow { count.value }
            .drop(1)
            .onEach { appPreferences.sentenceNewPerDay.set(it) }
            .launchIn(coroutineScope)
    }

    @Composable
    override fun content(mainNavigationState: MainNavigationState) {
        val value by count
        ListItem(
            headlineContent = { Text(resolveString { sentences.newPerDayTitle }) },
            supportingContent = {
                Column {
                    Text(resolveString { sentences.newPerDayMessage(value) })
                    Slider(
                        value = value.toFloat(),
                        onValueChange = { count.value = SentenceNewPerDay.normalise(it.roundToInt()) },
                        valueRange = SentenceNewPerDay.Min.toFloat()..SentenceNewPerDay.Max.toFloat(),
                        steps = SentenceNewPerDay.Max - SentenceNewPerDay.Min - 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        )
    }

}
