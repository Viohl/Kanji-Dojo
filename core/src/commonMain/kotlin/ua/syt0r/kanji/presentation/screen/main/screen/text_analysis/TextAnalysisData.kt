package ua.syt0r.kanji.presentation.screen.main.screen.text_analysis

import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.JapaneseWord

sealed interface TextAnalysisState {

    data object Empty : TextAnalysisState

    data class Analysing(val text: String) : TextAnalysisState

    data class Analysed(val analysis: TextAnalysis) : TextAnalysisState

    data class Error(val message: String) : TextAnalysisState

}

data class TextAnalysis(
    val text: String,
    val segments: List<TextAnalysisSegment>,
    /** Each dictionary word of the text once, in the order they first appear. */
    val words: List<TextAnalysisWord>,
    /** The kanji of the text, each once. */
    val kanji: List<String>
)

sealed interface TextAnalysisSegment {

    data class Plain(val text: String) : TextAnalysisSegment

    data object LineBreak : TextAnalysisSegment

    data class Word(
        val surface: String,
        /** Null if the word has no kanji or its reading is unknown. */
        val furigana: FuriganaString?,
        /** A word I know: its furigana can be hidden. */
        val isKnown: Boolean,
        /** The dictionary word it opens; null when the dictionary doesn't have it. */
        val dictionaryWord: JapaneseWord?
    ) : TextAnalysisSegment

}

enum class TextAnalysisWordStatus { Known, InDeck, New }

data class TextAnalysisWord(
    /** Unique within an analysis: dictionary id and reading. */
    val key: String,
    val word: JapaneseWord,
    val status: TextAnalysisWordStatus
)
