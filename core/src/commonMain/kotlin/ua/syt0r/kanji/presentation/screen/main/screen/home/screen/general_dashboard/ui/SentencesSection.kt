package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.flow.debounce
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.sentences.SentencePlan
import ua.syt0r.kanji.core.sentences.SentenceSrsManager
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainDestination

/** Graded sentences: the count due and new today; tapping starts the session. */
@Composable
fun SentencesSection(
    navigate: (MainDestination) -> Unit,
    manager: SentenceSrsManager = koinInject()
) {
    val plan by produceState<SentencePlan?>(initialValue = null) {
        // Again when cards change, a little after the last change: working out the new sentences
        // is not instant, and a session changes cards with every grade
        value = runCatching { manager.getPlan() }.getOrNull()
        manager.changesFlow
            .debounce(1_000)
            .collect { value = runCatching { manager.getPlan() }.getOrNull() }
    }
    val current = plan ?: return
    val strings = resolveString { sentences }
    val isEmpty = current.dueCount == 0 && current.newCount == 0

    AppListItem(
        onClick = if (isEmpty) null else ({ navigate(MainDestination.SentencePractice) }),
        headlineContent = { Text(strings.dashboardTitle) },
        supportingContent = {
            Text(
                if (isEmpty) strings.dashboardNothing
                else strings.dashboardSummary(current.dueCount, current.newCount)
            )
        },
        trailingContent = if (isEmpty) null else {
            { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
        }
    )
}
