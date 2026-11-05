package ua.syt0r.kanji.presentation.screen.main.screen.new_from_claude

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.notes.NoteItemType
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.core.notes.UnreadClaudeNote
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.ui.FancyLoading
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData

/** The items with a note from Claude I haven't seen. An item leaves the list once it has been. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewFromClaudeScreen(
    mainNavigationState: MainNavigationState,
    notesManager: NotesManager = koinInject()
) {
    val strings = resolveString { notes }
    val items by produceState<List<UnreadClaudeNote>?>(initialValue = null) {
        notesManager.observeUnreadClaudeNotes().collect { value = it }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.newFromClaudeTitle) },
                navigationIcon = {
                    IconButton(onClick = { mainNavigationState.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        }
    ) { paddingValues ->
        val modifier = Modifier.fillMaxSize().padding(paddingValues)
        val currentItems = items
        when {
            currentItems == null -> FancyLoading(modifier.wrapContentSize())

            currentItems.isEmpty() -> Box(modifier.wrapContentSize()) {
                Text(strings.newFromClaudeEmpty)
            }

            else -> LazyColumn(modifier) {
                items(currentItems, key = { "${it.target.type}|${it.target.key}" }) { item ->
                    AppListItem(
                        onClick = {
                            val destination = item.toInfoScreenData()
                                ?.let { MainDestination.Info(it) }
                            if (destination != null) mainNavigationState.navigate(destination)
                            // No screen could ever show this note, so it would stay here for good
                            else notesManager.markUnopenableNoteSeen(item)
                        },
                        headlineContent = {
                            Text(item.kanjiReading ?: item.kanaReading ?: item.target.key)
                        },
                        supportingContent = item.kanaReading
                            ?.takeIf { item.kanjiReading != null }
                            ?.let { { Text(it) } },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                        }
                    )
                }
            }
        }
    }
}

private fun UnreadClaudeNote.toInfoScreenData(): InfoScreenData? = when {
    !canOpen -> null
    target.type == NoteItemType.Letter -> InfoScreenData.Letter(target.key)
    else -> InfoScreenData.Vocab(wordId, kanjiReading, kanaReading)
}
