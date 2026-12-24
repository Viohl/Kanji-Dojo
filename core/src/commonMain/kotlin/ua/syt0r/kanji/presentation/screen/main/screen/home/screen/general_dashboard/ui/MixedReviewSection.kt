package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.general_dashboard.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidateLoader
import ua.syt0r.kanji.core.mixed_review.MixedReviewCandidates
import ua.syt0r.kanji.core.mixed_review.MixedReviewMode
import ua.syt0r.kanji.core.mixed_review.countMixedReviewItems
import ua.syt0r.kanji.core.mixed_review.countMixedReviewItemsByMode
import ua.syt0r.kanji.core.mixed_review.toMixedReviewModes
import ua.syt0r.kanji.core.srs.LetterSrsManager
import ua.syt0r.kanji.core.srs.VocabSrsManager
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import ua.syt0r.kanji.core.user_data.preferences.PreferencesMixedReviewSize
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainDestination

private data class MixedReviewEntryState(
    val candidates: MixedReviewCandidates,
    val modes: Set<MixedReviewMode>,
    val size: PreferencesMixedReviewSize
)

/**
 * "Mixed review": how many items are due in the practice types chosen last time, each item
 * counted once. Tapping opens a sheet to choose the types and size, then starts. With nothing due
 * in any type it says so and does nothing.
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
        // Again whenever a card, a deck, a daily limit, the size or the types change
        merge(
            letterSrsManager.dataChangeFlow,
            vocabSrsManager.dataChangeFlow,
            practicePreferences.mixedReviewSize.onModified.map { },
            practicePreferences.mixedReviewTypes.onModified.map { }
        )
            .onStart { emit(Unit) }
            .collect {
                value = runCatching {
                    withContext(Dispatchers.IO) {
                        MixedReviewEntryState(
                            candidates = candidateLoader.load(),
                            modes = practicePreferences.mixedReviewTypes.get().toMixedReviewModes(),
                            size = practicePreferences.mixedReviewSize.get()
                        )
                    }
                }.onFailure { Logger.e("Mixed review count failed: ${it.message}") }.getOrNull()
            }
    }
    val current = state ?: return
    val strings = resolveString { mixedReview }
    val dueItems = countMixedReviewItems(current.candidates, current.modes)
    val anythingDue = countMixedReviewItems(current.candidates) > 0
    var showStart by rememberSaveable { mutableStateOf(false) }
    // Not inside `if (showStart)`: closing the sheet would cancel the start before it navigates
    val scope = rememberCoroutineScope()

    AppListItem(
        onClick = { if (anythingDue) showStart = true },
        headlineContent = { Text(strings.title) },
        supportingContent = {
            Text(
                text = if (dueItems > 0) strings.entrySummary(dueItems, current.size.size)
                else strings.entryNothingDue,
                color = if (dueItems > 0) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingContent = {
            if (anythingDue) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        },
        modifier = Modifier
    )

    if (showStart) {
        MixedReviewStartDialog(
            candidates = current.candidates,
            initialModes = current.modes,
            initialSize = current.size,
            onDismiss = { showStart = false },
            onStart = { modes, size ->
                showStart = false
                scope.launch {
                    practicePreferences.mixedReviewTypes.set(modes.map { it.name }.toSet())
                    practicePreferences.mixedReviewSize.set(size)
                    navigate(MainDestination.MixedReview)
                }
            }
        )
    }
}

@Composable
private fun MixedReviewStartDialog(
    candidates: MixedReviewCandidates,
    initialModes: Set<MixedReviewMode>,
    initialSize: PreferencesMixedReviewSize,
    onDismiss: () -> Unit,
    onStart: (Set<MixedReviewMode>, PreferencesMixedReviewSize) -> Unit
) {
    val strings = resolveString { mixedReview }
    var modes by remember { mutableStateOf(initialModes) }
    var size by remember { mutableStateOf(initialSize) }

    val dueByMode = remember(candidates) { countMixedReviewItemsByMode(candidates) }
    val sessionItems = minOf(size.size, countMixedReviewItems(candidates, modes))
    val reason = when {
        modes.isEmpty() -> strings.startNoTypeTicked
        sessionItems == 0 -> strings.startNothingDueInTypes
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.startTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.startTypesTitle, style = MaterialTheme.typography.titleSmall)
                MixedReviewMode.entries.forEach { mode ->
                    val ticked = mode in modes
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { modes = if (ticked) modes - mode else modes + mode },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = ticked, onCheckedChange = null)
                        Text(
                            text = strings.modeLabel(mode),
                            modifier = Modifier.weight(1f).padding(start = 12.dp)
                        )
                        Text(
                            text = strings.startDueInType(dueByMode.getValue(mode)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = strings.startSizeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreferencesMixedReviewSize.entries.forEach { option ->
                        FilterChip(
                            selected = option == size,
                            onClick = { size = option },
                            label = { Text(option.size.toString()) }
                        )
                    }
                }

                if (reason != null) {
                    Text(
                        text = reason,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(modes, size) }, enabled = reason == null) {
                Text(strings.startButton(sessionItems))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.startCancel) }
        }
    )
}
