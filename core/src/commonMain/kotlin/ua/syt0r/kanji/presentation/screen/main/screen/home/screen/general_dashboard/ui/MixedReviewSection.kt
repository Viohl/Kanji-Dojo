package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidateLoader
import ua.syt0r.kanji.core.mixed_review.countMixedReviewItems
import ua.syt0r.kanji.core.srs.LetterSrsManager
import ua.syt0r.kanji.core.srs.VocabSrsManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainDestination

private data class MixedReviewEntryState(val dueItems: Int, val size: Int)

/**
 * "Mixed review": how many items are due across kanji writing and reading and word flashcards,
 * reading and writing, each item counted once. With nothing due it says so and starts nothing.
 */
@Composable
fun MixedReviewSection(
    navigate: (MainDestination) -> Unit,
    candidateLoader: MixedReviewCandidateLoader = koinInject(),
    letterSrsManager: LetterSrsManager = koinInject(),
    vocabSrsManager: VocabSrsManager = koinInject(),
    practicePreferences: PreferencesContract.PracticePreferences = koinInject()
) {
    val state by produceState<MixedReviewEntryState?>(initialValue = null) {
        // Again whenever a card, a deck, a daily limit or the size changes
        merge(
            letterSrsManager.dataChangeFlow,
            vocabSrsManager.dataChangeFlow,
            practicePreferences.mixedReviewSize.onModified.map { }
        )
            .onStart { emit(Unit) }
            .collect {
                value = runCatching {
                    withContext(Dispatchers.IO) {
                        MixedReviewEntryState(
                            dueItems = countMixedReviewItems(candidateLoader.load()),
                            size = practicePreferences.mixedReviewSize.get().size
                        )
                    }
                }.onFailure { Logger.e("Mixed review count failed: ${it.message}") }.getOrNull()
            }
    }
    val current = state ?: return
    val strings = resolveString { mixedReview }
    val anythingDue = current.dueItems > 0

    AppListItem(
        onClick = { if (anythingDue) navigate(MainDestination.MixedReview) },
        headlineContent = { Text(strings.title) },
        supportingContent = {
            Text(
                text = if (anythingDue) strings.entrySummary(current.dueItems, current.size)
                else strings.entryNothingDue,
                color = if (anythingDue) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingContent = {
            if (anythingDue) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        },
        modifier = Modifier
    )
}
