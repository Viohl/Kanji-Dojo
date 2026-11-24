package ua.syt0r.kanji.presentation.screen.main.screen.practice_common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Instant
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.stats.SessionReview
import ua.syt0r.kanji.core.stats.StatsReportProvider
import ua.syt0r.kanji.presentation.common.resources.string.resolveString

/**
 * A "Details" button on the summary, listing each card of the session with its grade, the parts
 * answered wrongly and the time taken. The reviews are read back from the database when it is
 * opened, so undone ones are left out.
 */
@Composable
fun SessionDetails(
    sessionStart: Instant,
    /** Item key to what to show for it; keys with no entry show as they are. */
    labels: Map<String, String>,
    provider: StatsReportProvider = koinInject()
) {
    val strings = resolveString { stats }
    var shown by remember { mutableStateOf(false) }

    TextButton(onClick = { shown = true }, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text(strings.sessionDetails)
    }

    if (shown) {
        val reviews by produceState<List<SessionReview>?>(null) {
            value = provider.sessionDetails(sessionStart)
        }
        AlertDialog(
            onDismissRequest = { shown = false },
            title = { Text(strings.sessionDetailsTitle) },
            text = {
                val list = reviews
                when {
                    list == null -> Unit
                    list.isEmpty() -> Text(strings.noReviews)
                    else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                        itemsIndexed(list) { _, review ->
                            Column(Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    "${labels[review.key] ?: review.key} · ${strings.gradeLabel(review.grade)} · " +
                                            strings.answerSeconds(review.answerMs),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (review.wrongParts.isNotEmpty()) {
                                    Text(strings.wrongParts(review.wrongParts), style = MaterialTheme.typography.bodySmall)
                                }
                                if (review.narrowedParts.isNotEmpty()) {
                                    Text(strings.narrowedParts(review.narrowedParts), style = MaterialTheme.typography.bodySmall)
                                }
                                if (review.strokeMistakes > 0) {
                                    Text(strings.strokeMistakes(review.strokeMistakes), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { shown = false }) { Text(strings.sessionDetailsClose) }
            }
        )
    }
}
