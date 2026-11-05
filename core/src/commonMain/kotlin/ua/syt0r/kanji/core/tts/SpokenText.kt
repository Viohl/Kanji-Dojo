package ua.syt0r.kanji.core.tts

import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.japanese.katakanaToHiraganaText

/**
 * What to hand the speech engine for text shown with furigana: each annotated span is replaced by
 * its reading in hiragana, everything else (including punctuation) stays as it is, so the engine
 * says what the screen shows.
 */
fun FuriganaString.toSpokenText(): String = buildString {
    compounds.forEach { append(it.annotation?.takeIf { a -> a.isNotEmpty() }?.katakanaToHiraganaText() ?: it.text) }
}

/**
 * Spoken form of a sentence: the furigana readings where there are any, and for kanji left without
 * one, the tokeniser's reading of that stretch of text. Kanji stay only where no reading is known.
 */
suspend fun spokenSentence(
    furigana: FuriganaString,
    tokenizer: JapaneseTokenizer
): String {
    if (!tokenizer.isAvailable) return furigana.toSpokenText()
    return buildString {
        furigana.compounds.forEach { compound ->
            val annotation = compound.annotation?.takeIf { it.isNotEmpty() }
            when {
                annotation != null -> append(annotation.katakanaToHiraganaText())
                compound.text.any { it.isKanji() } -> append(tokenizer.spokenReading(compound.text))
                else -> append(compound.text)
            }
        }
    }
}

private suspend fun JapaneseTokenizer.spokenReading(text: String): String =
    tokenize(text).joinToString("") { it.reading?.katakanaToHiraganaText() ?: it.surface }
