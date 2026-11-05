package ua.syt0r.kanji.presentation.screen.main.screen.deck_details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import org.koin.mp.KoinPlatform.getKoin
import ua.syt0r.kanji.core.widget.DeckShortcutPinner
import androidx.compose.runtime.collectAsState
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.deck_lists.DeckListFormat
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.getMultiplatformViewModel
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.deck_details.DeckDetailsScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.DeckEditScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData

@Composable
fun DeckDetailsScreen(
    configuration: DeckDetailsScreenConfiguration,
    mainNavigationState: MainNavigationState,
    viewModel: DeckDetailsScreenContract.ViewModel = getMultiplatformViewModel(),
    vocabRepository: VocabPracticeRepository = koinInject(),
    letterRepository: LetterPracticeRepository = koinInject(),
) {

    val shortcutPinner = remember { getKoin().getOrNull<DeckShortcutPinner>() }

    LaunchedEffect(Unit) {
        viewModel.loadData(configuration)
    }

    DeckDetailsScreenUI(
        state = viewModel.state.collectAsState(),
        navigateUp = { mainNavigationState.navigateBack() },
        navigateToDeckEdit = {
            val deckEditConfiguration = when (configuration) {
                is DeckDetailsScreenConfiguration.LetterDeck -> {
                    DeckEditScreenConfiguration.LetterDeck.Edit(
                        title = viewModel.state.value.let { it as ScreenState.Loaded }.title,
                        letterDeckId = configuration.deckId
                    )
                }

                is DeckDetailsScreenConfiguration.VocabDeck -> {
                    DeckEditScreenConfiguration.VocabDeck.Edit(
                        title = viewModel.state.value.let { it as ScreenState.Loaded }.title,
                        vocabDeckId = configuration.deckId
                    )
                }
            }
            mainNavigationState.navigate(MainDestination.DeckEdit(deckEditConfiguration))
        },
        navigateToCharacterDetails = {
            val screenData = InfoScreenData.Letter(it)
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        navigateToCardDetails = {
            val screenData = it.data.card.data
                .run { InfoScreenData.Vocab(dictionaryId, kanjiReading, kanaReading) }
            mainNavigationState.navigate(MainDestination.Info(screenData))
        },
        startGroupReview = { group ->
            val reviewConfiguration = viewModel.getPracticeConfiguration(group)
            mainNavigationState.navigate(reviewConfiguration)
        },
        startMultiselectReview = {
            val reviewConfiguration = viewModel.getMultiselectPracticeConfiguration()
            mainNavigationState.navigate(reviewConfiguration)
        },
        importList = { mainNavigationState.navigate(MainDestination.DeckListImport(configuration)) },
        pinShortcut = shortcutPinner?.takeIf { it.isSupported() }?.let { pinner ->
            {
                val loaded = viewModel.state.value as? ScreenState.Loaded
                loaded != null && pinner.pin(
                    isLetterDeck = configuration is DeckDetailsScreenConfiguration.LetterDeck,
                    deckId = when (configuration) {
                        is DeckDetailsScreenConfiguration.LetterDeck -> configuration.deckId
                        is DeckDetailsScreenConfiguration.VocabDeck -> configuration.deckId
                    },
                    title = loaded.title
                )
            }
        },
        loadListText = {
            when (configuration) {
                is DeckDetailsScreenConfiguration.VocabDeck -> DeckListFormat.formatWordList(
                    vocabRepository.getAllCards().filter { it.deckId == configuration.deckId }
                )

                is DeckDetailsScreenConfiguration.LetterDeck -> DeckListFormat.formatLetterList(
                    letterRepository.getDeckCharacters(configuration.deckId)
                )
            }
        }
    )

}
