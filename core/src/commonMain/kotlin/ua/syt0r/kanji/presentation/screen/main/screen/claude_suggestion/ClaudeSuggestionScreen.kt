package ua.syt0r.kanji.presentation.screen.main.screen.claude_suggestion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.formattedVocabStringReading
import ua.syt0r.kanji.core.claude_sets.ClaudeSetsManager
import ua.syt0r.kanji.core.claude_sets.ResolvedSuggestedWord
import ua.syt0r.kanji.core.claude_sets.SuggestedWordResolver
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.ui.FancyLoading
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState

private sealed interface SuggestionState {
    data object Loading : SuggestionState
    data object Missing : SuggestionState
    data class Loaded(
        val title: String,
        val description: String?,
        val words: List<ResolvedSuggestedWord>
    ) : SuggestionState
}

/**
 * The words of one suggestion from Claude. Nothing is added until I tick words and choose a deck.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeSuggestionScreen(
    suggestionId: String,
    mainNavigationState: MainNavigationState,
    manager: ClaudeSetsManager = koinInject(),
    appDataRepository: AppDataRepository = koinInject(),
    vocabPracticeRepository: VocabPracticeRepository = koinInject()
) {
    val strings = resolveString { claudeSets }
    val resolver = remember { SuggestedWordResolver(appDataRepository, vocabPracticeRepository) }

    // Bumped after words are added, to look up which words are in a deck again
    var reloadCount by remember { mutableIntStateOf(0) }
    val state by produceState<SuggestionState>(SuggestionState.Loading, suggestionId, reloadCount) {
        val suggestion = manager.getSuggestion(suggestionId)
        value = if (suggestion == null) SuggestionState.Missing else SuggestionState.Loaded(
            title = suggestion.title,
            description = suggestion.description?.takeIf { it.isNotBlank() },
            words = suggestion.words.map { resolver.resolve(it) }
        )
    }

    var selectedKeys by remember { mutableStateOf(emptySet<String>()) }
    // The words the dialog was opened for; they stay while it confirms, after the ticks are cleared
    var dialogWords by remember { mutableStateOf<List<ResolvedSuggestedWord>?>(null) }
    val loaded = state as? SuggestionState.Loaded

    dialogWords?.let { words ->
        AddWordsToDeckDialog(
            words = words,
            resolver = resolver,
            onDismissRequest = { dialogWords = null },
            onAdded = {
                selectedKeys = emptySet()
                reloadCount++
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(loaded?.title ?: "") },
                navigationIcon = {
                    IconButton(onClick = { mainNavigationState.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                actions = {
                    if (loaded != null) {
                        TextButton(
                            onClick = {
                                manager.dismissSuggestion(suggestionId)
                                mainNavigationState.navigateBack()
                            }
                        ) { Text(strings.suggestionDismiss) }
                    }
                }
            )
        },
        bottomBar = {
            if (loaded != null) {
                Button(
                    onClick = {
                        dialogWords = loaded.words.filter { it.source.key in selectedKeys && it.canAdd }
                    },
                    enabled = selectedKeys.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) { Text(strings.suggestionAddSelected(selectedKeys.size)) }
            }
        }
    ) { paddingValues ->
        val modifier = Modifier.fillMaxSize().padding(paddingValues)
        when (val current = state) {
            SuggestionState.Loading -> FancyLoading(modifier.wrapContentSize())
            SuggestionState.Missing -> Box(modifier.wrapContentSize()) { Text(strings.suggestionMissing) }
            is SuggestionState.Loaded -> LazyColumn(modifier) {
                current.description?.let { description ->
                    item {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                }
                items(current.words, key = { it.source.key }) { word ->
                    SuggestedWordItem(
                        word = word,
                        selected = word.source.key in selectedKeys,
                        onToggle = {
                            selectedKeys = if (word.source.key in selectedKeys) selectedKeys - word.source.key
                            else selectedKeys + word.source.key
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestedWordItem(
    word: ResolvedSuggestedWord,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val strings = resolveString { claudeSets }
    val reading = word.reading
    AppListItem(
        onClick = if (word.canAdd) onToggle else null,
        leadingContent = {
            Checkbox(checked = selected, onCheckedChange = null, enabled = word.canAdd)
        },
        headlineContent = {
            Text(
                text = reading?.let { formattedVocabStringReading(it.kanaReading, it.kanjiReading) }
                    ?: word.source.written ?: word.source.key
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                word.displayMeaning?.let { Text(it) }
                if (word.isInDeck) {
                    Text(
                        text = strings.suggestionAlreadyInDeck,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!word.canAdd) Text(strings.suggestionCantAdd)
            }
        }
    )
}
