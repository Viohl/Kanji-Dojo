package ua.syt0r.kanji.presentation.screen.main.screen.note_search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.home.screen.search.SearchScreen

/** The search screen on its own, for a link in a note, so that back returns to where it was. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteSearchScreen(
    query: String,
    mainNavigationState: MainNavigationState
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(query) },
                navigationIcon = {
                    IconButton(onClick = { mainNavigationState.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(Modifier.padding(paddingValues)) {
            SearchScreen(
                mainNavigationState = mainNavigationState,
                initialQuery = query
            )
        }
    }
}
