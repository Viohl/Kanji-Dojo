package ua.syt0r.kanji.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.screen.info.CardHistory
import ua.syt0r.kanji.presentation.screen.main.screen.info.ItemDeckLink
import ua.syt0r.kanji.presentation.screen.main.screen.info.ItemHistoryData

private val SectionModifier = Modifier
    .fillMaxWidth()
    .padding(horizontal = 20.dp, vertical = 8.dp)

/** The user's cards for the item, each with its last reviews, then the decks that hold it. */
fun LazyListScope.itemHistorySections(
    history: ItemHistoryData,
    onDeckClick: (ItemDeckLink) -> Unit
) {
    item(key = "history") {
        val strings = resolveString { infoExtras }
        Column(SectionModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(strings.historyTitle, style = MaterialTheme.typography.titleMedium)
            if (history.cards.isEmpty()) {
                Text(strings.historyEmpty, style = MaterialTheme.typography.bodyMedium)
            }
            history.cards.forEach { CardHistoryUI(it) }
        }
    }

    if (history.decks.isNotEmpty()) {
        item(key = "decks") { ItemDecksUI(history.decks, onDeckClick) }
    }
}

@Composable
private fun CardHistoryUI(card: CardHistory) {
    val strings = resolveString { infoExtras }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = strings.practiceTypeName(card.practiceType),
            style = MaterialTheme.typography.titleSmall
        )
        val summary = listOfNotNull(
            card.status?.let { strings.status(it) },
            card.dueDate?.let { strings.due(it.toString()) },
            strings.lapses(card.lapses),
            strings.reviews(card.reviewCount),
            strings.passRate(card.passRatePercent)
        ).joinToString(" · ")
        Text(summary, style = MaterialTheme.typography.bodyMedium)
        if (card.recentReviews.isNotEmpty()) {
            Text(
                text = strings.lastReviews,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            card.recentReviews.forEach {
                val seconds = (it.answerTime.inWholeMilliseconds / 100) / 10.0
                Text(
                    text = strings.reviewLine(
                        it.date.toString(),
                        strings.gradeName(it.grade),
                        seconds.toString()
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemDecksUI(decks: List<ItemDeckLink>, onDeckClick: (ItemDeckLink) -> Unit) {
    val strings = resolveString { infoExtras }
    Column(SectionModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(strings.decksTitle, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            decks.forEach { deck ->
                OutlinedButton(onClick = { onDeckClick(deck) }) { Text(deck.name) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.lookalikesSection(
    lookalikes: List<String>,
    onLetterClick: (String) -> Unit
) {
    if (lookalikes.isEmpty()) return
    item(key = "lookalikes") {
        val strings = resolveString { infoExtras }
        Column(SectionModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.lookalikesTitle, style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lookalikes.forEach { kanji ->
                    OutlinedButton(onClick = { onLetterClick(kanji) }) {
                        Text(kanji, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }
}
