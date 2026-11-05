package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.ui

import ua.syt0r.kanji.presentation.common.ui.PitchAccentForWord
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.FuriganaStringCompound
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.app_data.data.formattedVocabStringReading
import ua.syt0r.kanji.core.claude_sets.ResolvedSuggestedWord
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.AppTextField
import ua.syt0r.kanji.presentation.common.resources.string.TextAnalysisStrings
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.theme.Dimens
import ua.syt0r.kanji.presentation.common.theme.extraColorScheme
import ua.syt0r.kanji.presentation.common.ui.FuriganaText
import ua.syt0r.kanji.presentation.dialog.SaveLettersDialog
import ua.syt0r.kanji.presentation.screen.main.screen.claude_suggestion.AddWordsToDeckDialog
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysis
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisContract
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisSegment
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisState
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisViewModel
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisWord
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisWordStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextAnalysisScreenUI(
    viewModel: TextAnalysisViewModel,
    navigateBack: () -> Unit,
    openWord: (JapaneseWord) -> Unit
) {
    val strings = resolveString { textAnalysis }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showConfiguration by remember { mutableStateOf(false) }

    if (showConfiguration) {
        TextAnalysisConfigurationDialog(
            isAvailable = viewModel.isAvailable,
            onDismissRequest = { showConfiguration = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (showHistory) strings.historyTitle else strings.title) },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                actions = {
                    IconButton(onClick = { showHistory = !showHistory }) {
                        if (showHistory) {
                            Icon(Icons.AutoMirrored.Outlined.ManageSearch, strings.showAnalysis)
                        } else {
                            Icon(Icons.Outlined.History, strings.showHistory)
                        }
                    }
                    IconButton(onClick = { showConfiguration = true }) {
                        Icon(Icons.Outlined.Settings, strings.settings)
                    }
                }
            )
        }
    ) { paddingValues ->
        val modifier = Modifier.fillMaxSize().padding(paddingValues)
        if (showHistory) {
            HistoryList(
                history = viewModel.history.collectAsState().value,
                strings = strings,
                onOpen = {
                    viewModel.openFromHistory(it)
                    showHistory = false
                },
                modifier = modifier
            )
        } else {
            AnalysisContent(
                viewModel = viewModel,
                strings = strings,
                openWord = openWord,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun HistoryList(
    history: List<String>,
    strings: TextAnalysisStrings,
    onOpen: (String) -> Unit,
    modifier: Modifier
) {
    if (history.isEmpty()) {
        Text(
            text = strings.historyEmpty,
            style = MaterialTheme.typography.bodyMedium,
            modifier = modifier.wrapContentSize()
        )
        return
    }
    LazyColumn(modifier) {
        items(history) { text ->
            AppListItem(
                onClick = { onOpen(text) },
                headlineContent = {
                    Text(text = text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            )
        }
    }
}

@Composable
private fun AnalysisContent(
    viewModel: TextAnalysisViewModel,
    strings: TextAnalysisStrings,
    openWord: (JapaneseWord) -> Unit,
    modifier: Modifier
) {
    val state = viewModel.state.collectAsState().value
    val coroutineScope = rememberCoroutineScope()
    var wordsForDeck by remember { mutableStateOf<List<ResolvedSuggestedWord>?>(null) }
    var kanjiForDeck by remember { mutableStateOf<List<String>?>(null) }

    wordsForDeck?.let { words ->
        AddWordsToDeckDialog(
            words = words,
            resolver = viewModel.deckWordResolver,
            onDismissRequest = { wordsForDeck = null },
            onAdded = { viewModel.refreshStatuses() }
        )
    }

    kanjiForDeck?.let { kanji ->
        SaveLettersDialog(
            letters = kanji,
            onSaved = { viewModel.refreshStatuses() },
            onDismissRequest = { kanjiForDeck = null }
        )
    }

    LazyColumn(modifier) {

        item {
            InputSection(
                viewModel = viewModel,
                strings = strings,
                isAnalysing = state is TextAnalysisState.Analysing
            )
        }

        when (state) {
            TextAnalysisState.Empty -> item {
                Text(
                    text = strings.emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Dimens.ContentPadding)
                )
            }

            is TextAnalysisState.Analysing -> item {
                CircularProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(Dimens.ContentPadding)
                        .wrapContentSize()
                )
            }

            is TextAnalysisState.Error -> item {
                Text(
                    text = strings.error(state.message),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(Dimens.ContentPadding)
                )
            }

            is TextAnalysisState.Analysed -> analysedContent(
                analysis = state.analysis,
                viewModel = viewModel,
                strings = strings,
                openWord = openWord,
                addTickedWords = {
                    coroutineScope.launch { wordsForDeck = viewModel.tickedWordsForDeck() }
                },
                addKanji = { kanjiForDeck = state.analysis.kanji }
            )
        }
    }
}

@Composable
private fun InputSection(
    viewModel: TextAnalysisViewModel,
    strings: TextAnalysisStrings,
    isAnalysing: Boolean
) {
    val input = viewModel.input.value
    val isValid = input.length <= TextAnalysisContract.INPUT_LIMIT
    val clipboardManager = LocalClipboardManager.current
    var clipboardWasEmpty by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .padding(horizontal = Dimens.ContentPaddingSmall, vertical = Dimens.SpacingMid)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        AppTextField(
            value = input,
            onValueChange = {
                viewModel.input.value = it
                clipboardWasEmpty = false
            },
            readOnly = isAnalysing,
            maxLines = 6,
            placeholderText = strings.inputPlaceholder,
            textStyle = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.SpacingMid)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(Dimens.SpacingMid)
        ) {
            Text(
                text = if (clipboardWasEmpty) strings.pasteEmpty
                else strings.characterCount(input.length, TextAnalysisContract.INPUT_LIMIT),
                style = MaterialTheme.typography.labelSmall,
                color = if (isValid) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = Dimens.SpacingMid).weight(1f)
            )
            // Reads the clipboard only on this tap, never in the background
            TextButton(
                onClick = {
                    clipboardWasEmpty = !viewModel.pasteAndAnalyse(clipboardManager.getText()?.text)
                },
                enabled = !isAnalysing
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentPaste,
                    contentDescription = null,
                    modifier = Modifier.padding(end = Dimens.SpacingSmall).size(Dimens.IconSmall)
                )
                Text(strings.paste)
            }
            Button(
                onClick = { viewModel.submit() },
                enabled = !isAnalysing && isValid && input.isNotBlank()
            ) { Text(strings.analyse) }
        }
    }
}

private fun LazyListScope.analysedContent(
    analysis: TextAnalysis,
    viewModel: TextAnalysisViewModel,
    strings: TextAnalysisStrings,
    openWord: (JapaneseWord) -> Unit,
    addTickedWords: () -> Unit,
    addKanji: () -> Unit
) {
    item {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.hideKnownFurigana.value = !viewModel.hideKnownFurigana.value }
                .padding(horizontal = Dimens.ContentPadding, vertical = Dimens.SpacingSmall)
        ) {
            Text(
                text = strings.hideKnownFurigana,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = viewModel.hideKnownFurigana.value,
                onCheckedChange = { viewModel.hideKnownFurigana.value = it }
            )
        }
    }

    item {
        AnalysedText(
            segments = analysis.segments,
            hideKnownFurigana = viewModel.hideKnownFurigana.value,
            openWord = openWord,
            modifier = Modifier.padding(horizontal = Dimens.ContentPadding, vertical = Dimens.SpacingMid)
        )
    }

    item { HorizontalDivider(Modifier.padding(vertical = Dimens.SpacingMid)) }

    item {
        val tickedCount = viewModel.tickedWords.value.count { key -> analysis.words.any { it.key == key } }
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
            modifier = Modifier.padding(horizontal = Dimens.ContentPadding)
        ) {
            Text(
                text = strings.wordsTitle(analysis.words.size),
                style = MaterialTheme.typography.titleMedium
            )
            if (analysis.words.isEmpty()) {
                Text(strings.noWords, style = MaterialTheme.typography.bodyMedium)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = strings.tickedCount(tickedCount),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = addTickedWords, enabled = tickedCount > 0) {
                        Text(strings.addWords)
                    }
                }
            }
        }
    }

    items(analysis.words, key = { it.key }) { word ->
        WordListItem(
            word = word,
            ticked = word.key in viewModel.tickedWords.value,
            strings = strings,
            onToggle = { viewModel.toggleWord(word.key) },
            onClick = { openWord(word.word) }
        )
    }

    if (analysis.kanji.isNotEmpty()) {
        item {
            OutlinedButton(
                onClick = addKanji,
                modifier = Modifier.padding(Dimens.ContentPadding)
            ) { Text(strings.addKanji) }
        }
    }

    item { Spacer(Modifier.height(Dimens.ContentPadding)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalysedText(
    segments: List<TextAnalysisSegment>,
    hideKnownFurigana: Boolean,
    openWord: (JapaneseWord) -> Unit,
    modifier: Modifier
) {
    ProvideTextStyle(MaterialTheme.typography.titleLarge) {
        FlowRow(modifier = modifier.fillMaxWidth()) {
            segments.forEach { segment ->
                when (segment) {
                    is TextAnalysisSegment.Plain -> Text(
                        text = segment.text,
                        modifier = Modifier.alignByBaseline()
                    )

                    TextAnalysisSegment.LineBreak -> Spacer(Modifier.fillMaxWidth())

                    is TextAnalysisSegment.Word -> WordInText(
                        segment = segment,
                        hideFurigana = hideKnownFurigana && segment.isKnown,
                        openWord = openWord
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowScope.WordInText(
    segment: TextAnalysisSegment.Word,
    hideFurigana: Boolean,
    openWord: (JapaneseWord) -> Unit
) {
    val furigana = segment.furigana?.takeUnless { hideFurigana }
        ?: FuriganaString(listOf(FuriganaStringCompound(segment.surface)))
    val dictionaryWord = segment.dictionaryWord
    val baseModifier = Modifier
        .alignByBaseline()
        .width(IntrinsicSize.Max)
        .clip(MaterialTheme.shapes.extraSmall)
    Column(
        modifier = if (dictionaryWord == null) baseModifier
        else baseModifier.clickable { openWord(dictionaryWord) }
    ) {
        FuriganaText(
            furiganaString = furigana,
            modifier = Modifier.padding(horizontal = 1.dp)
        )
        // Marks the words that open the dictionary
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .height(2.dp)
                .background(
                    if (dictionaryWord != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    else Color.Transparent
                )
        )
    }
}

@Composable
private fun WordListItem(
    word: TextAnalysisWord,
    ticked: Boolean,
    strings: TextAnalysisStrings,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    AppListItem(
        onClick = onClick,
        leadingContent = {
            Checkbox(checked = ticked, onCheckedChange = { onToggle() })
        },
        headlineContent = {
            Text(
                text = word.word.reading.run {
                    formattedVocabStringReading(kanaReading, kanjiReading)
                }
            )
        },
        supportingContent = {
            Column {
                PitchAccentForWord(
                    writtenForm = word.word.reading.kanjiReading,
                    reading = word.word.reading.kanaReading,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = word.word.glossary.firstOrNull().orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        trailingContent = {
            val (label, color) = when (word.status) {
                TextAnalysisWordStatus.Known ->
                    strings.statusKnown to MaterialTheme.extraColorScheme.success

                TextAnalysisWordStatus.InDeck ->
                    strings.statusInDeck to MaterialTheme.extraColorScheme.due

                TextAnalysisWordStatus.New ->
                    strings.statusNew to MaterialTheme.extraColorScheme.new
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
    )
}
