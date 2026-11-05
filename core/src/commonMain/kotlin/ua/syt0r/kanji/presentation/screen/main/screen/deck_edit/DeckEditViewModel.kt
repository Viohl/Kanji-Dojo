package ua.syt0r.kanji.presentation.screen.main.screen.deck_edit

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.analytics.AnalyticsManager
import ua.syt0r.kanji.core.app_data.data.formattedVocabStringReading
import ua.syt0r.kanji.core.runUnit
import ua.syt0r.kanji.core.srs.VocabPracticeType
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.DeckEditScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.DeleteDeckUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.LoadDeckEditLetterDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.LoadDeckEditVocabDataUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.SaveDeckUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.SearchResult
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.SearchValidCharactersUseCase
import ua.syt0r.kanji.presentation.screen.main.screen.vocab_card.VocabCardEditResult

class DeckEditViewModel(
    private val viewModelScope: CoroutineScope,
    private val loadDeckEditLetterDataUseCase: LoadDeckEditLetterDataUseCase,
    private val loadDeckEditVocabDataUseCase: LoadDeckEditVocabDataUseCase,
    private val searchValidCharactersUseCase: SearchValidCharactersUseCase,
    private val saveDeckUseCase: SaveDeckUseCase,
    private val deleteDeckUseCase: DeleteDeckUseCase,
    private val analyticsManager: AnalyticsManager,
    private val reviewHistoryRepository: ReviewHistoryRepository
) : DeckEditScreenContract.ViewModel {

    private lateinit var configuration: DeckEditScreenConfiguration

    private val deckTitle = mutableStateOf("")
    private val wasDeckEdited = mutableStateOf(false)

    private lateinit var letterEditingState: MutableLetterDeckEditingState
    private lateinit var vocabDeckEditingState: MutableVocabDeckEditingState

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    override val state: StateFlow<ScreenState> = _state

    override fun initialize(configuration: DeckEditScreenConfiguration) {
        if (this::configuration.isInitialized) return

        this.configuration = configuration
        viewModelScope.launch {

            val defaultListItemAction = when (configuration) {
                is DeckEditScreenConfiguration.EditExisting -> DeckEditItemAction.Nothing
                else -> DeckEditItemAction.Add
            }

            when (configuration) {
                is DeckEditScreenConfiguration.LetterDeck -> {
                    val letterData = loadDeckEditLetterDataUseCase(configuration)
                    val searchResult = searchValidCharactersUseCase(letterData.characters)

                    deckTitle.value = letterData.title ?: ""

                    letterEditingState = MutableLetterDeckEditingState(
                        title = deckTitle,
                        confirmExit = wasDeckEdited,
                        searching = mutableStateOf(false),
                        listState = mutableStateOf(emptyList()),
                        lastSearchResult = mutableStateOf(searchResult),
                    )

                    addSearchLetters(
                        searchResult = searchResult,
                        defaultAction = defaultListItemAction
                    )

                    _state.value = letterEditingState

                    reportInvalidImportCharacter(searchResult.unknownCharacters)
                }

                is DeckEditScreenConfiguration.VocabDeck -> {
                    val vocabData = loadDeckEditVocabDataUseCase(
                        configuration = configuration,
                        defaultListItemAction = defaultListItemAction,
                        viewModelScope = viewModelScope
                    )
                    deckTitle.value = vocabData.title ?: ""

                    vocabDeckEditingState = MutableVocabDeckEditingState(
                        title = deckTitle,
                        confirmExit = wasDeckEdited,
                        list = mutableStateOf(vocabData.items)
                    )
                    _state.value = vocabDeckEditingState
                }
            }

        }
    }

    override fun notifyVocabCardResult(
        editResult: VocabCardEditResult
    ) {
        when (editResult) {
            is VocabCardEditResult.Existing -> viewModelScope.launch {
                val item = vocabDeckEditingState.list.value[editResult.index]
                val current = item.resultCardData.value
                val new = editResult.cardData
                val savedCard = item.savedVocabCard
                val original = item.cardData
                val readingChanged = new.kanjiReading != current.kanjiReading ||
                        new.kanaReading != current.kanaReading
                // Going back to the reading the card had when the screen opened undoes the change
                val backToOriginal = new.kanjiReading == original.kanjiReading &&
                        new.kanaReading == original.kanaReading

                // The history and schedule belong to the card, so they stay when its reading
                // changes. Still worth a word first, as the earlier reviews were of the old one.
                if (savedCard != null && readingChanged && !backToOriginal && hasReviewHistory(savedCard.cardId)) {
                    vocabDeckEditingState.pendingReadingChange.value = PendingReadingChange(
                        item = item,
                        result = editResult,
                        word = formattedVocabStringReading(current.kanaReading, current.kanjiReading),
                        newReading = formattedVocabStringReading(new.kanaReading, new.kanjiReading)
                    )
                } else {
                    item.editResult.value = editResult
                    wasDeckEdited.value = true
                }
            }

            is VocabCardEditResult.New -> viewModelScope.launch {
                val list = vocabDeckEditingState.list.value
                val newItem = VocabDeckEditListItem(
                    index = list.size,
                    cardData = editResult.cardData,
                    savedVocabCard = null,
                    initialAction = DeckEditItemAction.Add
                ).also { loadDeckEditVocabDataUseCase.handleMeaningLoading(it, viewModelScope) }
                vocabDeckEditingState.list.value = list.plus(newItem)
                wasDeckEdited.value = true
            }
        }

    }

    override fun confirmReadingChange() {
        val pending = vocabDeckEditingState.pendingReadingChange.value ?: return
        pending.item.editResult.value = pending.result
        wasDeckEdited.value = true
        vocabDeckEditingState.pendingReadingChange.value = null
    }

    /** The rest of the edit, such as a new meaning, is kept; only the reading stays as it was. */
    override fun cancelReadingChange() {
        val pending = vocabDeckEditingState.pendingReadingChange.value ?: return
        val current = pending.item.resultCardData.value
        val kept = pending.result.copy(
            cardData = pending.result.cardData.copy(
                kanjiReading = current.kanjiReading,
                kanaReading = current.kanaReading
            )
        )
        // Cancelling only counts as an edit if something besides the reading was changed
        if (kept.cardData != current) {
            pending.item.editResult.value = kept
            wasDeckEdited.value = true
        }
        vocabDeckEditingState.pendingReadingChange.value = null
    }

    private suspend fun hasReviewHistory(cardId: Long): Boolean {
        return VocabPracticeType.entries.any {
            val key = it.toSrsKey(cardId)
            reviewHistoryRepository.getTotalReviewCount(key.itemKey, key.practiceType) > 0
        }
    }

    override fun searchCharacters(input: String) = letterEditingState.runUnit {
        searching.value = true
        viewModelScope.launch {
            val searchResult = searchValidCharactersUseCase(input)
            addSearchLetters(searchResult, DeckEditItemAction.Add)
            lastSearchResult.value = searchResult
            wasDeckEdited.value = true
            searching.value = false
        }
    }

    override fun dismissSearchResult() {
        letterEditingState.lastSearchResult.value = null
    }

    private fun addSearchLetters(
        searchResult: SearchResult,
        defaultAction: DeckEditItemAction
    ) {
        val currentCharactersSet = letterEditingState.getCurrentList()
            .map { it.character }
            .toSet()

        val newListItems = searchResult.detectedCharacter
            .filter { !currentCharactersSet.contains(it) }
            .map {
                val mutableAction = mutableStateOf(defaultAction)
                LetterDeckEditListItem(it, defaultAction, mutableAction)
            }
        letterEditingState.listState.value = letterEditingState.listState.value.plus(newListItems)
    }

    override fun toggleRemoval(item: DeckEditListItem) {
        item.action.value = when (item.action.value) {
            DeckEditItemAction.Remove -> item.initialAction
            DeckEditItemAction.Add,
            DeckEditItemAction.Nothing -> DeckEditItemAction.Remove
        }
        wasDeckEdited.value = true
    }

    override fun saveDeck() {
        val loadedState = _state.value as ScreenState.Loaded
        _state.value = ScreenState.SavingChanges
        viewModelScope.launch {
            saveDeckUseCase(configuration, deckTitle.value, loadedState.getCurrentList())
            _state.value = ScreenState.Completed(false)
        }
    }

    override fun deleteDeck() {
        _state.value = ScreenState.Deleting
        viewModelScope.launch {
            deleteDeckUseCase(configuration)
            _state.value = ScreenState.Completed(true)
        }
    }

    private fun reportInvalidImportCharacter(characters: List<String>) {
        characters.forEach {
            analyticsManager.sendEvent("import_unknown_character") {
                put("character", it)
            }
        }
    }

}