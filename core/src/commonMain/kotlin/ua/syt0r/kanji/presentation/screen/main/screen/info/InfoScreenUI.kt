package ua.syt0r.kanji.presentation.screen.main.screen.info

import ua.syt0r.kanji.presentation.common.ui.rememberItemNotes
import ua.syt0r.kanji.presentation.common.ui.ItemNotesInfoSection
import ua.syt0r.kanji.core.notes.NoteTarget
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.ktor.http.URLProtocol
import io.ktor.http.appendPathSegments
import io.ktor.http.buildUrl
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.app_data.Sentence
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.info_no_data_copy
import ua.syt0r.kanji.info_no_data_jisho
import ua.syt0r.kanji.info_no_data_letter
import ua.syt0r.kanji.info_no_data_vocab
import ua.syt0r.kanji.presentation.common.AppListItem
import ua.syt0r.kanji.presentation.common.ExpandButton
import ua.syt0r.kanji.presentation.common.ExtraListSpacerState
import ua.syt0r.kanji.presentation.common.FuriganaWordHeadline
import ua.syt0r.kanji.presentation.common.JapaneseWordUI
import ua.syt0r.kanji.presentation.common.PaginateableState
import ua.syt0r.kanji.presentation.common.copyCentered
import ua.syt0r.kanji.presentation.common.rememberExtraListSpacerState
import ua.syt0r.kanji.presentation.common.theme.Dimens
import ua.syt0r.kanji.presentation.common.theme.neutralButtonColors
import ua.syt0r.kanji.presentation.common.trackOverlay
import ua.syt0r.kanji.presentation.common.ui.ClickableFuriganaText
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.info.ui.LetterInfoUI
import ua.syt0r.kanji.presentation.screen.main.screen.info.ui.VocabInfoUI


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreenUI(
    state: State<ScreenState>,
    onUpButtonClick: () -> Unit,
    onLetterClick: (String) -> Unit,
    onWordClick: (JapaneseWord) -> Unit,
    onDeckClick: (ItemDeckLink) -> Unit
) {

    ScreenLayout(
        state = state,
        toolbar = {
            TopAppBar(
                title = { Text(text = "") },
                navigationIcon = {
                    IconButton(onClick = onUpButtonClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                }
            )
        },
        letter = { data, listState, listSpacerState ->
            LetterInfoUI(
                letterData = data,
                listState = listState,
                listSpacerState = listSpacerState,
                onFuriganaClick = onLetterClick,
                onWordClick = onWordClick,
                onDeckClick = onDeckClick
            )
        },
        vocab = { data, listState, listSpacerState ->
            VocabInfoUI(
                vocabData = data,
                listState = listState,
                listSpacerState = listSpacerState,
                onLetterClick = onLetterClick,
                onDeckClick = onDeckClick
            )
        },
        noData = {

            val searchTerm: String
            val message: String

            when (it) {
                is InfoScreenData.Letter -> {
                    searchTerm = it.letter
                    message = stringResource(Res.string.info_no_data_letter, it.letter)
                }

                is InfoScreenData.Vocab -> {
                    searchTerm = it.kanjiReading ?: it.kanaReading ?: it.id!!.toString()
                    message = stringResource(Res.string.info_no_data_vocab, searchTerm)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .wrapContentWidth()
                    .width(Dimens.ScreenWidth)
                    .padding(Dimens.ContentPadding)
            ) {

                Text(
                    text = message,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                val clipboardManager = LocalClipboardManager.current
                Button(
                    onClick = { clipboardManager.setText(AnnotatedString(searchTerm)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.neutralButtonColors()
                ) {
                    Text(text = stringResource(Res.string.info_no_data_copy))
                }

                val uriHandler = LocalUriHandler.current
                Button(
                    onClick = {
                        uriHandler.openUri(InfoScreenContract.getJishoSearchUrl(searchTerm))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.neutralButtonColors()
                ) {
                    Text(text = stringResource(Res.string.info_no_data_jisho))
                }
            }

        }
    )

}


@Composable
private fun ScreenLayout(
    state: State<ScreenState>,
    toolbar: @Composable () -> Unit,
    letter: @Composable (LetterInfoData, LazyListState, ExtraListSpacerState) -> Unit,
    vocab: @Composable (VocabInfoData, LazyListState, ExtraListSpacerState) -> Unit,
    noData: @Composable (InfoScreenData) -> Unit
) {

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val listState = rememberLazyListState()

    val extraListSpacerState = rememberExtraListSpacerState()

    val shouldShowScrollButton = remember {
        derivedStateOf { listState.firstVisibleItemIndex != 0 }
    }

    Scaffold(
        topBar = { toolbar() },
        floatingActionButton = {
            AnimatedVisibility(
                visible = shouldShowScrollButton.value,
                enter = scaleIn(),
                exit = scaleOut(),
                modifier = Modifier.trackOverlay(extraListSpacerState)
            ) {
                FloatingActionButton(
                    onClick = { coroutineScope.launch { listState.scrollToItem(0) } }
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = null)
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) {

        AnimatedContent(
            targetState = state.value,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier
                .fillMaxSize()
                .padding(it)
        ) { screenState ->

            when (screenState) {

                ScreenState.Loading -> {
                    LoadingState()
                }

                is ScreenState.NoData -> {
                    NoDataWithNotes(screenState.data) { noData(screenState.data) }
                }

                is ScreenState.Loaded.Letter -> {
                    letter(screenState.data, listState, extraListSpacerState)
                }

                is ScreenState.Loaded.Vocab -> {
                    vocab(screenState.data, listState, extraListSpacerState)
                }
            }

        }

    }


}

/** A note can exist on an item with no data, such as one from Claude, and must still be readable. */
@Composable
private fun NoDataWithNotes(
    data: InfoScreenData,
    noData: @Composable () -> Unit
) {
    val target = remember(data) {
        when (data) {
            is InfoScreenData.Letter -> NoteTarget.letter(data.letter)
            is InfoScreenData.Vocab -> data.toNoteTarget()
        }
    }
    val notes = rememberItemNotes(target).value
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { noData() }
        if (notes?.mine != null || notes?.claude != null) {
            ItemNotesInfoSection(
                target = target,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun LoadingState() {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        CircularProgressIndicator()
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.infoScreenExpandableSection(
    headerText: String,
    headerCount: Int,
    expanded: MutableState<Boolean>,
    expandedContent: LazyListScope.() -> Unit
) {

    stickyHeader {
        ExpandableSectionHeader(headerText, headerCount, expanded)
    }

    if (expanded.value) {
        expandedContent()
    }

}

private fun <T> LazyListScope.paginateableContent(
    paginateable: PaginateableState<T>,
    item: @Composable (Int, T) -> Unit
) {
    itemsIndexed(paginateable.list) { index, listItem -> item(index, listItem) }

    if (paginateable.canLoadMore) {
        item {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .wrapContentSize()
            )
        }
    }
}


@Composable
private fun ExpandableSectionHeader(
    headerText: String,
    headerCount: Int,
    expanded: MutableState<Boolean>
) {

    val toggleExpanded = { expanded.value = expanded.value.not() }

    AppListItem(
        headlineContent = {
            Text(
                text = "$headerText ($headerCount)",
                style = MaterialTheme.typography.titleMedium.copyCentered(),
            )
        },
        trailingContent = {
            ExpandButton(
                expanded = expanded.value,
                onClick = toggleExpanded,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.offset(2.dp)
            )
        },
        onClick = toggleExpanded
    )

}

/** One of a kanji's readings, under which the words that use it are listed. */
data class VocabReadingGroup(val reading: String, val isOn: Boolean)

fun LazyListScope.infoScreenExpandableVocabSection(
    expanded: MutableState<Boolean>,
    paginateable: PaginateableState<LetterVocabItem>,
    readingGroups: List<VocabReadingGroup>,
    onWordClick: (JapaneseWord) -> Unit,
    addWordToVocabDeckClick: (JapaneseWord) -> Unit,
    onFuriganaClick: (String) -> Unit
) {

    infoScreenExpandableSection(
        headerText = "Vocab",
        headerCount = paginateable.total,
        expanded = expanded,
        expandedContent = {
            val wordItem: @Composable (Int, JapaneseWord) -> Unit = { index, word ->
                JapaneseWordUI(
                    index = index,
                    headline = {
                        SelectionContainer {
                            FuriganaWordHeadline(
                                reading = word.reading,
                                glossary = word.combinedGlossary(),
                                onFuriganaClick = onFuriganaClick
                            )
                        }
                    },
                    onClick = { onWordClick(word) },
                    addWordToVocabDeckClick = { addWordToVocabDeckClick(word) }
                )
            }

            if (readingGroups.isEmpty()) {
                paginateableContent(
                    paginateable = paginateable,
                    item = { index, item -> wordItem(index, item.word) }
                )
            } else {
                groupedVocabContent(paginateable, readingGroups, wordItem)
            }
        }
    )

}

/** The words loaded so far under each reading of the kanji, then those that couldn't be placed. */
private fun LazyListScope.groupedVocabContent(
    paginateable: PaginateableState<LetterVocabItem>,
    readingGroups: List<VocabReadingGroup>,
    wordItem: @Composable (Int, JapaneseWord) -> Unit
) {
    val loaded = paginateable.list
    val knownReadings = readingGroups.map { it.reading }.toSet()
    val groups: List<Pair<VocabReadingGroup?, List<LetterVocabItem>>> =
        readingGroups.map { group -> group to loaded.filter { it.kanjiReading == group.reading } } +
                (null to loaded.filter { it.kanjiReading == null || it.kanjiReading !in knownReadings })

    groups.forEach { (group, words) ->
        if (words.isEmpty()) return@forEach
        item(key = "vocab_group_${group?.reading ?: "other"}") {
            val strings = resolveString { infoExtras }
            Text(
                text = when {
                    group == null -> strings.vocabGroupOther
                    group.isOn -> strings.vocabGroupOn(group.reading)
                    else -> strings.vocabGroupKun(group.reading)
                },
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        itemsIndexed(words, key = { _, item -> "vocab_${group?.reading}_${item.word.id}_${item.word.reading.kanaReading}_${item.word.reading.kanjiReading}" }) { index, item ->
            wordItem(index, item.word)
        }
    }

    if (paginateable.canLoadMore) {
        item {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .wrapContentSize()
            )
        }
    }
}

fun LazyListScope.infoScreenExpandableSentenceSection(
    expanded: MutableState<Boolean>,
    paginateable: PaginateableState<Sentence>,
    onFuriganaClick: (String) -> Unit
) {

    infoScreenExpandableSection(
        headerText = "Sentences",
        headerCount = paginateable.total,
        expanded = expanded,
        expandedContent = {
            paginateableContent(
                paginateable = paginateable,
                item = { index, sentence ->
                    AppListItem(
                        leadingContent = { InfoScreenPaddedListIndex(index) },
                        headlineContent = {
                            ClickableFuriganaText(
                                furiganaString = sentence.furigana,
                                onClick = onFuriganaClick
                            )
                        },
                        supportingContent = { SelectionContainer { Text(sentence.translation) } }
                    )
                }
            )
        }
    )

}

@Composable
fun InfoScreenPaddedListIndex(i: Int) {
    Text(text = (i + 1).toString())
}
