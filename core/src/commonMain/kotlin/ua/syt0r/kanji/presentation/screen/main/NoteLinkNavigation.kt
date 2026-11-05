package ua.syt0r.kanji.presentation.screen.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.isKana
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.presentation.common.ui.NoteLinkHandler
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.info.toInfoScreenData

/** The dictionary word written exactly this way, if there's only one. */
suspend fun findWordForNoteLink(text: String, appDataRepository: AppDataRepository): JapaneseWord? {
    val byKanji = appDataRepository.findWords(null, text, null)
    val byKana = if (text.all { it.isKana() }) appDataRepository.findWords(null, null, text) else emptyList()
    return (byKanji + byKana).distinctBy { it.id }.singleOrNull()
}

@Composable
fun rememberNoteLinkHandler(
    navigationState: MainNavigationState,
    appDataRepository: AppDataRepository = koinInject()
): NoteLinkHandler {
    val coroutineScope = rememberCoroutineScope()
    return remember(navigationState) {
        MainNoteLinkHandler(navigationState, appDataRepository, coroutineScope)
    }
}

private class MainNoteLinkHandler(
    private val navigationState: MainNavigationState,
    private val appDataRepository: AppDataRepository,
    private val coroutineScope: CoroutineScope
) : NoteLinkHandler {

    private var wordLookup: Job? = null

    override fun openLetter(character: String) {
        openOnce(MainDestination.Info(InfoScreenData.Letter(character)))
    }

    override fun openWord(writtenForm: String) {
        // A second tap while the first is being looked up would open the word twice
        if (wordLookup?.isActive == true) return
        wordLookup = coroutineScope.launch {
            val word = runCatching { findWordForNoteLink(writtenForm, appDataRepository) }
                .onFailure { Logger.e("Lookup of note link failed: ${it.message}") }
                .getOrNull()
            openOnce(
                when (word) {
                    null -> MainDestination.NoteSearch(writtenForm)
                    else -> MainDestination.Info(word.toInfoScreenData())
                }
            )
        }
    }

    /** A note on an item's info screen can link to that same item. */
    private fun openOnce(destination: MainDestination) {
        if (navigationState.currentDestination.value != destination) {
            navigationState.navigate(destination)
        }
    }

}
