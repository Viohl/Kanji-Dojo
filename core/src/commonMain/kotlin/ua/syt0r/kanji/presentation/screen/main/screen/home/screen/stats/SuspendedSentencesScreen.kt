package ua.syt0r.kanji.presentation.screen.main.screen.home.screen.stats

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState

private data class HiddenSentence(val tatoebaId: Long, val text: String, val translation: String)

/** The graded sentences hidden for good, each with a way to bring it back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuspendedSentencesScreen(
    mainNavigationState: MainNavigationState,
    repository: SuspendedSentenceRepository = koinInject(),
    appDataRepository: AppDataRepository = koinInject()
) {
    val strings = resolveString { sentences }
    val scope = rememberCoroutineScope()

    suspend fun load(): List<HiddenSentence> = repository.getAll().map { (id, _) ->
        val sentence = runCatching { appDataRepository.getSentence(id) }.getOrNull()?.sentence
        HiddenSentence(id, sentence?.value ?: id.toString(), sentence?.translation.orEmpty())
    }

    val hidden by produceState<List<HiddenSentence>?>(null) {
        value = load()
        repository.changesFlow.collect { value = load() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.hiddenListTitle) },
                navigationIcon = {
                    IconButton(onClick = { mainNavigationState.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(Modifier.padding(paddingValues)) {
            val items = hidden
            when {
                items == null -> Unit
                items.isEmpty() -> Text(strings.hiddenEmpty, Modifier.padding(20.dp))
                else -> LazyColumn {
                    items(items, key = { it.tatoebaId }) { sentence ->
                        AppListItem(
                            headlineContent = { Text(sentence.text) },
                            supportingContent = { Text(sentence.translation) },
                            trailingContent = {
                                TextButton(onClick = { scope.launch { repository.restore(sentence.tatoebaId) } }) {
                                    Text(strings.restore)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
