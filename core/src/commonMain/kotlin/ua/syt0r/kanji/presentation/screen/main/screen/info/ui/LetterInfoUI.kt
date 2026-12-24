package ua.syt0r.kanji.presentation.screen.main.screen.info.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.syt0r.kanji.core.notes.NoteTarget
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.presentation.common.resources.string.resolveString
import ua.syt0r.kanji.presentation.common.ExtraListSpacerState
import ua.syt0r.kanji.presentation.common.ExtraSpacer
import ua.syt0r.kanji.presentation.common.PaginationLoadLaunchedEffect
import ua.syt0r.kanji.presentation.common.collectAsState
import ua.syt0r.kanji.presentation.common.trackList
import ua.syt0r.kanji.presentation.common.ui.ItemNotesInfoSection
import ua.syt0r.kanji.presentation.common.ui.LocalOrientation
import ua.syt0r.kanji.presentation.common.ui.Orientation
import ua.syt0r.kanji.presentation.common.ui.kanji.KanjiRadicalUI
import ua.syt0r.kanji.presentation.dialog.SaveWordDialog
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenContract
import ua.syt0r.kanji.presentation.screen.main.screen.info.ItemDeckLink
import ua.syt0r.kanji.presentation.screen.main.screen.info.LetterInfoData
import ua.syt0r.kanji.presentation.screen.main.screen.info.VocabReadingGroup
import ua.syt0r.kanji.presentation.screen.main.screen.info.infoScreenExpandableSection
import ua.syt0r.kanji.presentation.screen.main.screen.info.infoScreenExpandableSentenceSection
import ua.syt0r.kanji.presentation.screen.main.screen.info.infoScreenExpandableVocabSection

@Composable
fun LetterInfoUI(
    letterData: LetterInfoData,
    listState: LazyListState,
    listSpacerState: ExtraListSpacerState,
    onFuriganaClick: (String) -> Unit,
    onWordClick: (JapaneseWord) -> Unit,
    onDeckClick: (ItemDeckLink) -> Unit
) {

    var wordToAddToDeck by remember { mutableStateOf<JapaneseWord?>(null) }
    wordToAddToDeck?.let {
        SaveWordDialog(
            word = it,
            onDismissRequest = { wordToAddToDeck = null }
        )
    }

    val vocabExpanded = rememberSaveable { mutableStateOf(true) }
    val sentencesExpanded = rememberSaveable { mutableStateOf(true) }

    val paginateableData = listOf(
        letterData.vocab to vocabExpanded,
        letterData.sentences to sentencesExpanded
    )

    PaginationLoadLaunchedEffect(
        listState = listState,
        prefetchDistance = InfoScreenContract.ListPrefetchDistance,
        paginateableToExpandedStateList = paginateableData
    )

    val vocab = letterData.vocab.collectAsState()
    val sentences = letterData.sentences.collectAsState()

    val readingGroups = remember(letterData) {
        (letterData as? LetterInfoData.Kanji)?.let { kanji ->
            kanji.on.map { VocabReadingGroup(it, isOn = true) } +
                    kanji.kun.map { VocabReadingGroup(it, isOn = false) }
        }.orEmpty()
    }

    val letterHeading: LazyListScope.(LetterInfoData) -> Unit

    when (letterData) {
        is LetterInfoData.Kana -> letterHeading = {
            item {
                LetterInfoKanaHeading(
                    data = letterData,
                )
            }
        }


        is LetterInfoData.Kanji -> {
            val radicalsExpanded = rememberSaveable { mutableStateOf(true) }
            val partsTitle = resolveString { kanjiParts.title }
            letterHeading = {
                item {
                    LetterInfoKanjiHeading(
                        data = letterData
                    )
                }
                val radicalsData = letterData.radicalsSectionData
                infoScreenExpandableSection(
                    headerText = partsTitle,
                    headerCount = radicalsData.radicals.count { it.isMain },
                    expanded = radicalsExpanded,
                    expandedContent = {
                        items(radicalsData.radicals) {
                            KanjiRadicalUI(
                                strokes = radicalsData.strokes,
                                radicalDetails = it,
                                onRadicalClick = onFuriganaClick
                            )
                        }

                    }
                )
            }
        }
    }

    if (LocalOrientation.current == Orientation.Portrait) {

        LazyColumn(
            state = listState,
            modifier = Modifier.trackList(listSpacerState)
        ) {

            letterHeading(letterData)
            letterNotes(letterData, onFuriganaClick, onDeckClick)

            infoScreenExpandableVocabSection(
                expanded = vocabExpanded,
                paginateable = vocab,
                readingGroups = readingGroups,
                onWordClick = onWordClick,
                onFuriganaClick = onFuriganaClick,
                addWordToVocabDeckClick = { wordToAddToDeck = it }
            )

            infoScreenExpandableSentenceSection(
                expanded = sentencesExpanded,
                paginateable = sentences,
                onFuriganaClick = onFuriganaClick
            )

            listSpacerState.ExtraSpacer(this)

        }
    } else {

        Row(
            modifier = Modifier
                .fillMaxSize()
                .trackList(listSpacerState)
        ) {

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                letterHeading(letterData)
                letterNotes(letterData, onFuriganaClick, onDeckClick)
                listSpacerState.ExtraSpacer(this)
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {

                infoScreenExpandableVocabSection(
                    expanded = vocabExpanded,
                    paginateable = vocab,
                    readingGroups = readingGroups,
                    onWordClick = onWordClick,
                    onFuriganaClick = onFuriganaClick,
                    addWordToVocabDeckClick = { wordToAddToDeck = it }
                )

                infoScreenExpandableSentenceSection(
                    expanded = sentencesExpanded,
                    paginateable = sentences,
                    onFuriganaClick = onFuriganaClick
                )

                listSpacerState.ExtraSpacer(this)

            }
        }

    }

}

private fun LazyListScope.letterNotes(
    letterData: LetterInfoData,
    onLetterClick: (String) -> Unit,
    onDeckClick: (ItemDeckLink) -> Unit
) {
    item(key = "notes") {
        ItemNotesInfoSection(
            target = NoteTarget.letter(letterData.character),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
    if (letterData is LetterInfoData.Kanji) {
        lookalikesSection(letterData.lookalikes, onLetterClick)
    }
    itemHistorySections(letterData.history, onDeckClick)
}
