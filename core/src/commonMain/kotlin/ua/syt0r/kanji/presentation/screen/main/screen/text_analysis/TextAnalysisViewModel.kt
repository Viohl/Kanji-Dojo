package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import org.jetbrains.compose.resources.getString
import ua.syt0r.kanji.Res
import ua.syt0r.kanji.core.app_data.data.VocabReading
import ua.syt0r.kanji.core.japanese.analysis.AnalysedSegment
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTextAnalyzer
import ua.syt0r.kanji.core.japanese.analysis.WordClass
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.launcherLambda
import ua.syt0r.kanji.core.user_data.database.TextAnalysisData
import ua.syt0r.kanji.core.user_data.database.TextAnalysisRepository
import ua.syt0r.kanji.error_unknown
import ua.syt0r.kanji.presentation.common.paginateable
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.TextAnalysisContract.ScreenState
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.CreateAnalysisResultUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class TextAnalysisViewModel(
    private val viewModelScope: CoroutineScope,
    private val analysisRepository: TextAnalysisRepository,
    private val textAnalyzer: JapaneseTextAnalyzer,
    private val createAnalysisResultUseCase: CreateAnalysisResultUseCase
) {

    private val _state = MutableStateFlow<ScreenState>(ScreenState.Loading)
    val state: StateFlow<ScreenState> = _state

    init {
        viewModelScope.launch { _state.value = createNormalState() }
    }

    private suspend fun createNormalState(): ScreenState.Loaded {
        val displayedResult = MutableStateFlow<TextAnalysisResult?>(null)

        val contentState: StateFlow<TextAnalysisContentState> = displayedResult
            .flatMapLatest { createContentStateFlow(it) }
            .stateIn(viewModelScope)

        val requestsChannel = Channel<String>()

        val requestInputFlow = requestsChannel.consumeAsFlow().transform { input ->
            emit(TextAnalysisInputState.Loading(input))
            val analysisResult = analyzeText(input)
            displayedResult.emit(analysisResult)
            val resultInputState = when (analysisResult) {
                is TextAnalysisResult.Success -> createNewInputState(requestsChannel)
                is TextAnalysisResult.Error -> createNewInputState(requestsChannel, input)
            }
            emit(resultInputState)
        }

        val inputState: StateFlow<TextAnalysisInputState> = requestInputFlow
            .onStart { emit(createNewInputState(requestsChannel)) }
            .stateIn(viewModelScope)

        val historyState = analysisRepository.changesFlow
            .onStart { emit(Unit) }
            .map { getLatestHistory() }
            .stateIn(viewModelScope)

        return ScreenState.Loaded(
            contentState = contentState,
            inputState = inputState,
            history = historyState,
            setContent = { displayedResult.value = it }
        )
    }

    private suspend fun analyzeText(input: String): TextAnalysisResult {
        return runCatching {
            val result = createResult(input)
            analysisRepository.add(
                TextAnalysisData(
                    text = input,
                    timestamp = Clock.System.now(),
                    translation = "",
                    annotatedTextJson = ""
                )
            )
            result
        }.getOrElse {
            TextAnalysisResult.Error(
                message = it.message ?: getString(Res.string.error_unknown)
            )
        }
    }

    private suspend fun createResult(text: String): TextAnalysisResult.Success {
        val analysed = textAnalyzer.analyze(text)
        return createAnalysisResultUseCase(
            text = text,
            translation = "",
            nodeList = analysed.segments.map { it.toNode() }
        )
    }

    private fun AnalysedSegment.toNode(): TextAnalysisNode = when (this) {
        is AnalysedSegment.Plain -> TextAnalysisNode.Text(text)
        is AnalysedSegment.Word -> TextAnalysisNode.Word(
            sequence = match?.id,
            text = word.surface,
            reading = VocabReading(
                kanjiReading = word.surface.takeIf { furigana != null },
                kanaReading = word.reading ?: word.surface,
                furigana = furigana
            ),
            cards = listOfNotNull(
                match?.let {
                    TextAnalysisNode.CardData(
                        sequence = it.id,
                        reading = it.reading,
                        notes = emptyList(),
                        glossary = it.glossary,
                        partOfSpeech = it.partOfSpeechList.mapNotNull { tag ->
                            TextAnalysisNode.PartOfSpeech.detect(tag)
                        }
                    )
                }
            ),
            highlightPartOfSpeech = when (word.wordClass) {
                WordClass.Noun, WordClass.Pronoun -> TextAnalysisNode.PartOfSpeech.Noun
                WordClass.Verb -> TextAnalysisNode.PartOfSpeech.Verb
                WordClass.Adjective -> TextAnalysisNode.PartOfSpeech.Adjective
                else -> null
            }
        )
    }

    private fun createContentStateFlow(
        result: TextAnalysisResult?
    ) = channelFlow<TextAnalysisContentState> {

        if (result == null) {
            send(TextAnalysisContentState.Empty)
            return@channelFlow
        }

        val changeContentModeRequestsChannel = Channel<String>()

        val browseContentMode = TextAnalysisContentMode.Browse(
            furigana = mutableStateOf(true),
            highlight = mutableStateOf(true),
            alternativeWords = result.let { it as? TextAnalysisResult.Success }
                ?.alternativeWords
                ?: emptySet(),
            switchToSaveLettersMode = launcherLambda {
                val name = TextAnalysisContentMode.SaveLetters::class.simpleName!!
                changeContentModeRequestsChannel.send(name)
            }
        )

        val contentMode = mutableStateOf<TextAnalysisContentMode>(browseContentMode)

        val state = TextAnalysisContentState.Loaded(
            contentMode = contentMode,
            result = result
        )
        send(state)

        changeContentModeRequestsChannel.consumeAsFlow().collect { className ->
            contentMode.value = when (className) {
                TextAnalysisContentMode.Browse::class.simpleName -> browseContentMode

                TextAnalysisContentMode.SaveLetters::class.simpleName -> {
                    createSaveLettersContentMode(
                        result = result as TextAnalysisResult.Success,
                        switchToBrowseMode = launcherLambda {
                            val name = TextAnalysisContentMode.Browse::class.simpleName!!
                            changeContentModeRequestsChannel.send(name)
                        }
                    )
                }

                else -> error("Invalid content mode value[$className]")
            }

        }

    }

    private fun createSaveLettersContentMode(
        result: TextAnalysisResult.Success,
        switchToBrowseMode: () -> Unit
    ): TextAnalysisContentMode.SaveLetters {
        val lettersSet = result.letters.toSet()
        val selected = mutableStateOf(emptySet<String>())

        return TextAnalysisContentMode.SaveLetters(
            letters = result.letters,
            selected = selected,
            toggleSelection = { word ->
                selected.value = selected.value.let {
                    if (it.contains(word)) it.minus(word)
                    else it.plus(word)
                }
            },
            selectAll = { selected.value = lettersSet },
            selectNone = { selected.value = emptySet() },
            selectAllKanji = {
                selected.value = selected.value.plus(
                    lettersSet.filter { it.first().isKanji() }
                )
            },
            switchToBrowseMode = switchToBrowseMode
        )
    }

    private fun createNewInputState(
        submitRequestsChannel: Channel<String>,
        input: String = ""
    ): TextAnalysisInputState {
        val input = mutableStateOf(input)
        return TextAnalysisInputState.Typing(
            input = input,
            isInputValid = derivedStateOf {
                input.value.length <= TextAnalysisContract.INPUT_LIMIT
            },
            submit = { viewModelScope.launch { submitRequestsChannel.send(input.value) } }
        )
    }

    private suspend fun getLatestHistory() = paginateable<TextAnalysisResult.Success>(
        coroutineScope = viewModelScope,
        limit = analysisRepository.getCount().toInt(),
        loadMoreImmediately = true
    ) { offset ->
        // Analysis on the device is quick, so only the text is kept and analysed again
        analysisRepository.get(
            offset = offset.toLong(),
            limit = 10
        ).map { createResult(it.text) }
    }

}
