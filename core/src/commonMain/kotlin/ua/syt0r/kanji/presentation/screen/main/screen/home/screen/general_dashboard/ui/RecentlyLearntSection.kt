package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.claude_sets.MatchedSetCard
import ua.syt0r.kanji.core.srs.RecentlyLearnt
import ua.syt0r.kanji.core.srs.RecentlyLearntCard
import ua.syt0r.kanji.core.srs.RecentlyLearntManager
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.MultiplatformDialog
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainDestination

private data class RecentlyLearntState(
    val days: Int,
    val cards: Map<SrsPracticeType, List<RecentlyLearntCard>>,
    /** Whether anything at all was first reviewed within the longest window. */
    val anyInLongestWindow: Boolean
)

private fun SrsPracticeType.isLetter() =
    this == SrsPracticeType.LetterWriting || this == SrsPracticeType.LetterReading

/**
 * Practise the cards first reviewed in the last few days, whatever their due dates. Nothing is
 * drawn when no card was first reviewed in the longest window.
 */
@Composable
fun RecentlyLearntSection(
    navigate: (MainDestination) -> Unit,
    manager: RecentlyLearntManager = koinInject(),
    srsCardRepository: SrsCardRepository = koinInject()
) {
    val state by produceState<RecentlyLearntState?>(initialValue = null) {
        // Again whenever a card is reviewed or the days are changed
        merge(manager.changesFlow, srsCardRepository.changesFlow)
            .onStart { emit(Unit) }
            .collect {
                val days = manager.getDays()
                value = RecentlyLearntState(
                    days = days,
                    cards = manager.getCards(days),
                    anyInLongestWindow = manager.getCards(RecentlyLearnt.DayOptions.max()).isNotEmpty()
                )
            }
    }
    val current = state ?: return
    if (!current.anyInLongestWindow) return

    val strings = resolveString { recentlyLearnt }
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }

    // A sentence card isn't practised from here, so it is left out of the options and the count
    val options = recentlyLearntOptions(current.cards)
    val total = options.sumOf { it.second.count }

    if (showDialog) {
        MultiplatformDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(strings.chooseTitle) },
            paddedContent = false,
            content = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    RecentlyLearnt.DayOptions.forEach { days ->
                        FilterChip(
                            selected = days == current.days,
                            onClick = { scope.launch { manager.setDays(days) } },
                            label = { Text(strings.daysOption(days)) }
                        )
                    }
                }
                if (options.isEmpty()) {
                    Text(
                        text = strings.nothing(current.days),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                }
                options.forEach { (_, option) ->
                    AppListItem(
                        onClick = {
                            showDialog = false
                            navigate(option.destination)
                        },
                        headlineContent = {
                            Text(strings.typeOption(resolveString(option.titleResolver), option.count))
                        }
                    )
                }
            },
            buttons = {
                TextButton(onClick = { showDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    AppListItem(
        onClick = { showDialog = true },
        headlineContent = { Text(strings.title) },
        supportingContent = {
            Text(
                if (total == 0) strings.nothing(current.days) else strings.summary(current.days, total)
            )
        },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) }
    )
}

/** One option per practice type that can be practised from here; any other type is left out. */
internal fun recentlyLearntOptions(
    cards: Map<SrsPracticeType, List<RecentlyLearntCard>>
): List<Pair<SrsPracticeType, SetPracticeOption>> = cards.mapNotNull { (type, typeCards) ->
    typeCards.toPracticeOption(type)?.let { type to it }
}

private fun List<RecentlyLearntCard>.toPracticeOption(type: SrsPracticeType): SetPracticeOption? {
    return createPracticeOption(
        type = type,
        cards = map {
            if (type.isLetter()) MatchedSetCard(type, cardId = null, letter = it.itemKey, deckId = it.deckId)
            else MatchedSetCard(type, cardId = it.itemKey.toLong(), letter = null, deckId = it.deckId)
        }
    )
}
