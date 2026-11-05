package ua.syt0r.kanji.core.deck_lists

import ua.syt0r.kanji.core.WordReadingOption
import ua.syt0r.kanji.core.WordReadingOptionsLoader
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.claude_sets.ClaudeSuggestedWord
import ua.syt0r.kanji.core.claude_sets.ResolvedSuggestedWord
import ua.syt0r.kanji.core.claude_sets.SuggestedWordResolver
import ua.syt0r.kanji.core.japanese.isKana

sealed interface WordListResolution {
    val line: WordListLine

    /** Exactly one word in the dictionary fits the line. */
    data class Matched(override val line: WordListLine, val word: ResolvedSuggestedWord) : WordListResolution

    /** Several readings or words fit; I choose. */
    data class Ambiguous(
        override val line: WordListLine,
        val candidates: List<ResolvedSuggestedWord>
    ) : WordListResolution

    data class Unmatched(override val line: WordListLine) : WordListResolution
}

/** Looks the lines of a word list up in the dictionary. */
class WordListResolver(
    private val appDataRepository: AppDataRepository,
    private val wordResolver: SuggestedWordResolver
) {

    suspend fun resolve(line: WordListLine): WordListResolution {
        val candidates = runCatching { findCandidates(line) }.getOrDefault(emptyList())
        return when (candidates.size) {
            0 -> WordListResolution.Unmatched(line)
            1 -> WordListResolution.Matched(line, candidates.single())
            else -> WordListResolution.Ambiguous(line, candidates)
        }
    }

    private suspend fun findCandidates(line: WordListLine): List<ResolvedSuggestedWord> {
        val written = line.written
        val isKanaOnly = written.all { it.isKana() || it == 'ー' }
        val kana = line.kana
        // "ありがとう" on its own is the kana word; with a reading column it can be a kanji one
        val kanji = if (kana != null) written.takeIf { it != kana } else if (isKanaOnly) null else written

        val words = appDataRepository.findWords(
            id = null,
            kanjiReading = kanji,
            kanaReading = kana ?: if (isKanaOnly) written else null
        )

        val readings: List<Pair<Long, WordReadingOption>> = words.flatMap { word ->
            val options = WordReadingOptionsLoader(appDataRepository).load(word.id)
            val fitting = when {
                kana != null -> options.filter { it.kanaReading == kana && it.kanjiReading == kanji }
                isKanaOnly -> options.filter { it.kanaReading == written }
                    .let { kanaOptions -> kanaOptions.filter { it.kanjiReading == null }.ifEmpty { kanaOptions } }

                else -> options.filter { it.kanjiReading == written }
            }
            fitting.map { word.id to it }
        }.distinct()

        return readings.map { (wordId, reading) ->
            wordResolver.resolve(
                ClaudeSuggestedWord(
                    key = wordId.toString(),
                    written = reading.kanjiReading,
                    kana = reading.kanaReading,
                    meaning = null
                )
            )
        }
    }

}
