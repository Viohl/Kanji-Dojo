package ua.syt0r.kanji.core.japanese.analysis

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.app_data.data.JapaneseWord
import ua.syt0r.kanji.core.japanese.isKana
import ua.syt0r.kanji.core.japanese.isKanji

sealed interface AnalysedSegment {

    data class Plain(val text: String) : AnalysedSegment

    data class Word(
        val word: AnalysedWord,
        /** Furigana for the surface, only when it has kanji and a known reading. */
        val furigana: FuriganaString?,
        /** The dictionary entry for a content word; null when there is none. */
        val match: JapaneseWord?
    ) : AnalysedSegment

}

data class AnalysedText(
    val text: String,
    val segments: List<AnalysedSegment>
)

/**
 * Breaks text into words on the device and looks the content words up in the app's dictionary:
 * by base form and reading first, then by base form alone. Words with no entry are kept, unmatched.
 */
class JapaneseTextAnalyzer(
    private val tokenizer: JapaneseTokenizer,
    private val appDataRepository: AppDataRepository
) {

    val isAvailable: Boolean get() = tokenizer.isAvailable

    suspend fun analyze(text: String): AnalysedText {
        val groups = groupTokens(tokenizer.tokenize(text))
        val matches = mutableMapOf<Pair<String, String?>, JapaneseWord?>()
        val baseReadings = mutableMapOf<String, String?>()

        val segments = groups.map { group ->
            when (group) {
                is TokenGroup.Plain -> AnalysedSegment.Plain(group.text)
                is TokenGroup.Word -> {
                    val word = group.word.withBaseReading(baseReadings)
                    val match = if (word.isContentWord) {
                        val key = word.baseForm to word.baseReading
                        if (key in matches) matches[key] else findMatch(word).also { matches[key] = it }
                    } else null
                    AnalysedSegment.Word(word, furiganaFor(word), match)
                }
            }
        }
        return AnalysedText(text, segments)
    }

    /**
     * The reading of a conjugated word's base form. The estimate from the kana ending keeps the
     * reading chosen in context (空いた read あいた gives 空く read あく, where 空く alone reads すく),
     * so it comes first. 来る conjugates irregularly (来ない is こない), so its base form is read on
     * its own instead, as is any word the estimate can't handle.
     */
    private suspend fun AnalysedWord.withBaseReading(cache: MutableMap<String, String?>): AnalysedWord {
        if (!isContentWord || baseForm == surface) return this
        if (!baseForm.any { it.isKanji() }) return copy(baseReading = baseForm)
        val isIrregular = baseForm.endsWith("来る")
        if (baseReading != null && !isIrregular) return this
        val reading = if (baseForm in cache) cache[baseForm] else {
            val tokens = tokenizer.tokenize(baseForm).filter { it.partOfSpeech.isNotEmpty() }
            tokens.singleOrNull()
                ?.takeIf { it.surface == baseForm }
                ?.let { token -> groupTokens(listOf(token)).filterIsInstance<TokenGroup.Word>().singleOrNull() }
                ?.word?.reading
                .also { cache[baseForm] = it }
        }
        return copy(baseReading = reading ?: baseReading)
    }

    private suspend fun findMatch(word: AnalysedWord): JapaneseWord? {
        val base = word.baseForm
        val hasKanji = base.any { it.isKanji() || it == '々' }
        val reading = word.baseReading
        return when {
            hasKanji -> {
                (if (reading != null) find(null, base, reading) else null)
                    ?: find(null, base, null)
            }

            base.all { it.isKana() || it == 'ー' } -> find(null, null, base)
            else -> null
        }
    }

    private suspend fun find(id: Long?, kanji: String?, kana: String?): JapaneseWord? =
        runCatching { appDataRepository.findWords(id, kanji, kana).firstOrNull() }.getOrNull()

    private suspend fun furiganaFor(word: AnalysedWord): FuriganaString? {
        val reading = word.reading ?: return null
        if (!word.surface.any { it.isKanji() || it == '々' }) return null
        return runCatching { appDataRepository.getAlignedFurigana(word.surface, reading) }.getOrNull()
    }

}
