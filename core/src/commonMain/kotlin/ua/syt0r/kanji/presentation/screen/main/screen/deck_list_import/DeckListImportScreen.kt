package ua.syt0r.kanji.presentation.screen.main.screen.deck_list_import

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.formattedVocabStringReading
import ua.syt0r.kanji.core.claude_sets.ResolvedSuggestedWord
import ua.syt0r.kanji.core.claude_sets.SuggestedWordResolver
import ua.syt0r.kanji.core.deck_lists.DeckListFormat
import ua.syt0r.kanji.core.deck_lists.WordListResolution
import ua.syt0r.kanji.core.deck_lists.WordListResolver
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.common.rememberTextFileLauncher
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.screen.main.MainNavigationState
import ua.syt0r.kanji.presentation.screen.main.screen.deck_details.data.DeckDetailsScreenConfiguration
import ua.syt0r.kanji.presentation.screen.main.screen.deck_edit.use_case.SearchValidCharactersUseCase

private sealed interface ImportStage {
    data object Input : ImportStage
    data object Checking : ImportStage
    data class Words(val lines: List<WordListResolution>) : ImportStage
    data class Letters(
        val toAdd: List<String>,
        val alreadyInDeck: List<String>,
        val unknown: List<String>
    ) : ImportStage
    data object Empty : ImportStage
}

/**
 * Adds a pasted or opened list of words, or of characters, to a deck. Nothing is added before the
 * list has been checked and I press the add button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeckListImportScreen(
    configuration: DeckDetailsScreenConfiguration,
    mainNavigationState: MainNavigationState,
    appDataRepository: AppDataRepository = koinInject(),
    vocabRepository: VocabPracticeRepository = koinInject(),
    letterRepository: LetterPracticeRepository = koinInject(),
    searchValidCharacters: SearchValidCharactersUseCase = koinInject()
) {
    val strings = resolveString { deckLists }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val fileLauncher = rememberTextFileLauncher()
    val isVocab = configuration is DeckDetailsScreenConfiguration.VocabDeck

    var text by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf<ImportStage>(ImportStage.Input) }
    // Matched lines are ticked unless I untick them; for an ambiguous line, the candidate chosen
    val unticked = remember { mutableStateMapOf<String, Boolean>() }
    val chosen = remember { mutableStateMapOf<String, Int>() }

    val suggestedWordResolver = remember { SuggestedWordResolver(appDataRepository, vocabRepository) }
    val wordResolver = remember { WordListResolver(appDataRepository, suggestedWordResolver) }

    fun check() {
        stage = ImportStage.Checking
        unticked.clear()
        chosen.clear()
        coroutineScope.launch {
            stage = if (isVocab) {
                val lines = DeckListFormat.parseWordList(text)
                if (lines.isEmpty()) ImportStage.Empty
                else ImportStage.Words(lines.map { wordResolver.resolve(it) })
            } else {
                val letters = DeckListFormat.parseLetterList(text)
                if (letters.isEmpty()) ImportStage.Empty else {
                    val result = searchValidCharacters(letters)
                    val inDeck = letterRepository.getDeckCharacters(configuration.deckId).toSet()
                    ImportStage.Letters(
                        toAdd = result.detectedCharacter.filter { it !in inDeck },
                        alreadyInDeck = result.detectedCharacter.filter { it in inDeck },
                        unknown = result.unknownCharacters
                    )
                }
            }
        }
    }

    fun selectedWords(words: ImportStage.Words): List<ResolvedSuggestedWord> = words.lines.mapNotNull {
        when (it) {
            is WordListResolution.Matched -> it.word.takeIf { _ -> unticked[it.line.text] != true }
            is WordListResolution.Ambiguous -> chosen[it.line.text]?.let { index -> it.candidates[index] }
            is WordListResolution.Unmatched -> null
        }
    }

    fun add(current: ImportStage) {
        coroutineScope.launch {
            val count = when (current) {
                is ImportStage.Words -> {
                    val words = selectedWords(current)
                    // A word the deck already has is skipped by the repository
                    words.forEach { word ->
                        val reading = word.reading ?: return@forEach
                        vocabRepository.addCard(
                            configuration.deckId,
                            suggestedWordResolver.createCardData(word, reading)
                        )
                    }
                    words.size
                }

                is ImportStage.Letters -> {
                    val deck = letterRepository.getDeck(configuration.deckId)
                    letterRepository.updateDeck(
                        id = deck.id,
                        title = deck.name,
                        charactersToAdd = current.toAdd,
                        charactersToRemove = emptyList()
                    )
                    current.toAdd.size
                }

                else -> return@launch
            }
            snackbarHostState.showSnackbar(strings.added(count), withDismissAction = true)
            mainNavigationState.navigateBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.importTitle) },
                navigationIcon = {
                    IconButton(onClick = { mainNavigationState.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        val modifier = Modifier.fillMaxSize().padding(paddingValues)
        when (val current = stage) {
            ImportStage.Input, ImportStage.Checking, ImportStage.Empty -> Column(
                modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isVocab) strings.importWordsHint else strings.importLettersHint,
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; if (stage == ImportStage.Empty) stage = ImportStage.Input },
                    placeholder = { Text(strings.importPlaceholder) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp)
                )
                if (current == ImportStage.Empty) {
                    Text(strings.nothingFound, color = MaterialTheme.colorScheme.error)
                }
                if (fileLauncher.isSupported) {
                    OutlinedButton(
                        onClick = { fileLauncher.open { text = it; stage = ImportStage.Input } },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(strings.openFile) }
                }
                Button(
                    onClick = { check() },
                    enabled = text.isNotBlank() && current != ImportStage.Checking,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(strings.check) }
            }

            is ImportStage.Words -> ReviewList(
                modifier = modifier,
                addLabel = strings.addButton(selectedWords(current).size),
                addEnabled = selectedWords(current).isNotEmpty(),
                onAdd = { add(current) },
                onBack = { stage = ImportStage.Input }
            ) {
                val matched = current.lines.filterIsInstance<WordListResolution.Matched>()
                val ambiguous = current.lines.filterIsInstance<WordListResolution.Ambiguous>()
                val unmatched = current.lines.filterIsInstance<WordListResolution.Unmatched>()

                if (matched.isNotEmpty()) {
                    Header(strings.matchedTitle(matched.size))
                    matched.forEach { item ->
                        val ticked = unticked[item.line.text] != true
                        CheckRow(
                            checked = ticked,
                            onToggle = { unticked[item.line.text] = ticked },
                            word = item.word
                        )
                    }
                }
                if (ambiguous.isNotEmpty()) {
                    Header(strings.ambiguousTitle(ambiguous.size))
                    Text(
                        text = strings.ambiguousHint,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    ambiguous.forEach { item ->
                        Text(
                            text = item.line.text,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)
                        )
                        item.candidates.forEachIndexed { index, candidate ->
                            val selected = chosen[item.line.text] == index
                            RadioRow(
                                selected = selected,
                                // Tapping the chosen reading again takes the choice back
                                onSelect = {
                                    if (selected) chosen.remove(item.line.text)
                                    else chosen[item.line.text] = index
                                },
                                word = candidate
                            )
                        }
                    }
                }
                if (unmatched.isNotEmpty()) {
                    Header(strings.unmatchedTitle(unmatched.size))
                    unmatched.forEach {
                        Text(it.line.text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    }
                }
            }

            is ImportStage.Letters -> ReviewList(
                modifier = modifier,
                addLabel = strings.addButton(current.toAdd.size),
                addEnabled = current.toAdd.isNotEmpty(),
                onAdd = { add(current) },
                onBack = { stage = ImportStage.Input }
            ) {
                if (current.toAdd.isNotEmpty()) {
                    Header(strings.newLettersTitle(current.toAdd.size))
                    Text(
                        current.toAdd.joinToString(" "),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                if (current.alreadyInDeck.isNotEmpty()) {
                    Header(strings.alreadyInDeck)
                    Text(
                        current.alreadyInDeck.joinToString(" "),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                if (current.unknown.isNotEmpty()) {
                    Header(strings.unmatchedTitle(current.unknown.size))
                    Text(
                        current.unknown.joinToString(" "),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewList(
    modifier: Modifier,
    addLabel: String,
    addEnabled: Boolean,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val strings = resolveString { deckLists }
    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            content()
        }
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) { Text(strings.backToInput) }
            Button(onClick = onAdd, enabled = addEnabled, modifier = Modifier.weight(1f)) {
                Text(addLabel)
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun WordLabel(word: ResolvedSuggestedWord, modifier: Modifier = Modifier) {
    val reading = word.reading
    Column(modifier) {
        Text(
            reading?.let { formattedVocabStringReading(it.kanaReading, it.kanjiReading) }
                ?: word.source.key
        )
        word.cardMeaning?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
        if (word.isInDeck) {
            Text(
                resolveString { claudeSets }.suggestionAlreadyInDeck,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CheckRow(checked: Boolean, onToggle: () -> Unit, word: ResolvedSuggestedWord) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        WordLabel(word)
    }
}

@Composable
private fun RadioRow(selected: Boolean, onSelect: () -> Unit, word: ResolvedSuggestedWord) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        WordLabel(word)
    }
}
