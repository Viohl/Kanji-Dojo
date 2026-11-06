package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.stats.LeechItem
import ua.syt0r.kanji.core.stats.StatsReportProvider
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData

/** Cards that keep being forgotten; each opens the item's info screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeechListScreen(
    mainNavigationState: MainNavigationState,
    provider: StatsReportProvider = koinInject()
) {
    val strings = resolveString { stats }
    val leeches by produceState<List<LeechItem>?>(null) { value = provider.leeches() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.leechesSectionTitle) },
                navigationIcon = {
                    IconButton(onClick = { mainNavigationState.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(Modifier.padding(paddingValues)) {
            val items = leeches
            when {
                items == null -> Unit
                items.isEmpty() -> Text(strings.leechesEmpty, Modifier.padding(20.dp))
                else -> LazyColumn {
                    items(items, key = { "${it.key.practiceType}/${it.key.itemKey}" }) { leech ->
                        Column(
                            Modifier.clickable(enabled = !leech.isSentence) {
                                mainNavigationState.navigate(MainDestination.Info(leech.toInfoData()))
                            }.padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(leech.label, style = MaterialTheme.typography.titleLarge)
                            val type = SrsPracticeType.entries.find { it.value == leech.key.practiceType }
                            Text(
                                listOfNotNull(
                                    type?.let { strings.typeLabel(it) },
                                    strings.leechLapses(leech.lapses),
                                    strings.leechAgains(leech.agains30Days)
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LeechItem.toInfoData(): InfoScreenData = when {
    isLetter -> InfoScreenData.Letter(key.itemKey)
    '|' in key.itemKey -> InfoScreenData.Vocab(
        id = null,
        kanjiReading = key.itemKey.substringBefore('|').ifEmpty { null },
        kanaReading = key.itemKey.substringAfter('|').ifEmpty { null }
    )
    else -> InfoScreenData.Vocab(key.itemKey.toLongOrNull(), null, null)
}
