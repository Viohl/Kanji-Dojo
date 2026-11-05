package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import ua.syt0r.kanji.core.WordReadingOption
import ua.syt0r.kanji.core.WordReadingOptionsLoader
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.claude_sets.ClaudeSuggestedWord
import ua.syt0r.kanji.core.claude_sets.ResolvedSuggestedWord
import ua.syt0r.kanji.core.claude_sets.SuggestedWordResolver
import ua.syt0r.kanji.core.japanese.analysis.AnalysedSegment
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTextAnalyzer
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.user_data.database.TextAnalysisData
import ua.syt0r.kanji.core.user_data.database.TextAnalysisRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.WordStudySnapshot
import ua.syt0r.kanji.presentation.screen.main.screen.text_analysis.use_case.WordStudyStatusLoader

class TextAnalysisViewModel(
    private val viewModelScope: CoroutineScope,
    private val analysisRepository: TextAnalysisRepository,
    private val textAnalyzer: JapaneseTextAnalyzer,
    private val studyStatusLoader: WordStudyStatusLoader,
    private val appDataRepository: AppDataRepository,
    vocabPracticeRepository: VocabPracticeRepository
) {

    val input = mutableStateOf("")
    val hideKnownFurigana = mutableStateOf(false)

    /** Keys of the words ticked in the list; new words are ticked after each analysis. */
    val tickedWords = mutableStateOf<Set<String>>(emptySet())

    private val _state = MutableStateFlow<TextAnalysisState>(TextAnalysisState.Empty)
    val state: StateFlow<TextAnalysisState> = _state

    /** Texts analysed before, newest first. */
    val history: StateFlow<List<String>> = analysisRepository.changesFlow
        .onStart { emit(Unit) }
        .map { analysisRepository.get(0, TextAnalysisContract.HISTORY_LIMIT.toLong()).map { it.text } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val deckWordResolver = SuggestedWordResolver(appDataRepository, vocabPracticeRepository)

    val isAvailable: Boolean get() = textAnalyzer.isAvailable

    private var analysisJob: Job? = null
    private var initialTextHandled = false

    /** Analyses text handed to the screen when it opens; only once, not again on recomposition. */
    fun analyseInitialText(text: String) {
        if (initialTextHandled) return
        initialTextHandled = true
        input.value = text.take(TextAnalysisContract.INPUT_LIMIT)
        submit()
    }

    fun submit() {
        val text = input.value.trim()
        if (text.isEmpty() || text.length > TextAnalysisContract.INPUT_LIMIT) return
        analyse(text, save = true)
    }

    /**
     * Analyses text taken from the clipboard when I tap Paste; the clipboard is never read
     * otherwise. Returns false if there was no text.
     */
    fun pasteAndAnalyse(clipboardText: String?): Boolean {
        val text = clipboardText?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        input.value = text.take(TextAnalysisContract.INPUT_LIMIT)
        submit()
        return true
    }

    fun openFromHistory(text: String) {
        input.value = text
        analyse(text, save = false)
    }

    /** After words were added to a deck: look up which words are known or in a deck again. */
    fun refreshStatuses() {
        val current = _state.value as? TextAnalysisState.Analysed ?: return
        analyse(current.analysis.text, save = false, showLoading = false)
    }

    fun toggleWord(key: String) {
        tickedWords.value = tickedWords.value.let { if (key in it) it - key else it + key }
    }

    private fun analyse(text: String, save: Boolean, showLoading: Boolean = true) {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            if (showLoading) _state.value = TextAnalysisState.Analysing(text)
            val result = try {
                val analysis = buildAnalysis(text)
                if (save) {
                    analysisRepository.add(
                        data = TextAnalysisData(
                            text = text,
                            timestamp = Clock.System.now(),
                            translation = "",
                            annotatedTextJson = ""
                        ),
                        keepLatest = TextAnalysisContract.HISTORY_LIMIT
                    )
                }
                TextAnalysisState.Analysed(analysis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                TextAnalysisState.Error(e.message ?: e::class.simpleName.orEmpty())
            }
            if (result is TextAnalysisState.Analysed) {
                tickedWords.value = result.analysis.words
                    .filter { it.status == TextAnalysisWordStatus.New }
                    .map { it.key }
                    .toSet()
            }
            _state.value = result
        }
    }

    private suspend fun buildAnalysis(text: String): TextAnalysis {
        val analysed = textAnalyzer.analyze(text)
        val snapshot = studyStatusLoader.load()

        val segments = analysed.segments.flatMap { segment ->
            when (segment) {
                is AnalysedSegment.Plain -> segment.text.toPlainSegments()
                is AnalysedSegment.Word -> listOf(
                    TextAnalysisSegment.Word(
                        surface = segment.word.surface,
                        furigana = segment.furigana,
                        isKnown = snapshot.isKnown(segment.match, segment.word.surface),
                        dictionaryWord = segment.match
                    )
                )
            }
        }

        val words = analysed.segments.asSequence()
            .filterIsInstance<AnalysedSegment.Word>()
            .mapNotNull { it.match }
            .distinctBy { it.key() }
            .map { TextAnalysisWord(key = it.key(), word = it, status = snapshot.status(it)) }
            .toList()

        return TextAnalysis(
            text = text,
            segments = segments,
            words = words,
            kanji = text.filter { it.isKanji() }.map { it.toString() }.distinct()
        )
    }

    private fun JapaneseWord.key(): String =
        "$id|${reading.kanjiReading.orEmpty()}|${reading.kanaReading}"

    private fun String.toPlainSegments(): List<TextAnalysisSegment> {
        val lines = replace("\r\n", "\n").replace('\r', '\n').split('\n')
        return lines.flatMapIndexed { index, line ->
            listOfNotNull(
                TextAnalysisSegment.LineBreak.takeIf { index > 0 },
                line.takeIf { it.isNotEmpty() }?.let { TextAnalysisSegment.Plain(it) }
            )
        }
    }

    /** The ticked words, ready for the add-to-deck dialog with their reading choices. */
    suspend fun tickedWordsForDeck(): List<ResolvedSuggestedWord> {
        val analysis = (_state.value as? TextAnalysisState.Analysed)?.analysis ?: return emptyList()
        val ticked = tickedWords.value
        val optionsLoader = WordReadingOptionsLoader(appDataRepository)
        return analysis.words.filter { it.key in ticked }.map { word ->
            val reading = WordReadingOption(
                kanjiReading = word.word.reading.kanjiReading,
                kanaReading = word.word.reading.kanaReading
            )
            ResolvedSuggestedWord(
                source = ClaudeSuggestedWord(
                    key = word.key,
                    written = reading.kanjiReading,
                    kana = reading.kanaReading
                ),
                wordId = word.word.id,
                reading = reading,
                displayMeaning = word.word.combinedGlossary(),
                cardMeaning = word.word.combinedGlossary(),
                options = runCatching { optionsLoader.load(word.word.id, reading) }
                    .getOrDefault(emptyList()),
                isInDeck = word.status != TextAnalysisWordStatus.New
            )
        }
    }

}
