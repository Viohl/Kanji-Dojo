package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.ResolvedVocabCard
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.Sentence
import ua.syt0r.kanji.core.app_data.data.withoutAnnotations
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.analysis.UnavailableJapaneseTokenizer
import ua.syt0r.kanji.core.japanese.isKanji
import ua.syt0r.kanji.core.tts.spokenSentence
import ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.data.VocabExampleSentence

/**
 * Picks the example sentence for a card. Sentences the dictionary links to the word come first, as
 * they use the word in that sense. Plain text search is only a fallback, and not for very short
 * kana, which would match pieces of unrelated words. The pick is random among the best few so the
 * same sentence doesn't come up every time.
 */
class VocabExampleSentenceFinder(
    private val appDataRepository: AppDataRepository,
    private val tokenizer: JapaneseTokenizer = UnavailableJapaneseTokenizer()
) {

    suspend fun find(card: ResolvedVocabCard): VocabExampleSentence? {
        val sentence = findSentence(card) ?: return null
        val sentenceText = sentence.furigana.withoutAnnotations()
        return VocabExampleSentence(
            text = sentence.value,
            furigana = sentence.furigana,
            translation = sentence.translation,
            speechText = spokenSentence(sentence.furigana, tokenizer),
            // Positions only mean the same in both forms if the furigana is the sentence itself
            highlight = if (sentenceText == sentence.value) {
                findWordRange(sentence.value, listOfNotNull(card.kanjiReading, card.kanaReading))
            } else null
        )
    }

    private suspend fun findSentence(card: ResolvedVocabCard): Sentence? {
        val text = card.kanjiReading ?: card.kanaReading
        val curated = appDataRepository.getExampleSentences(
            text = text,
            entryId = card.dictionaryId,
            limit = SENTENCE_CANDIDATES
        )
        if (curated.isNotEmpty()) return curated.random()

        if (card.kanjiReading == null && text.length < MIN_FALLBACK_KANA_LENGTH) return null
        return appDataRepository.getSentencesWithText(
            text = text,
            limit = SENTENCE_CANDIDATES
        ).randomOrNull()
    }

    private companion object {
        const val SENTENCE_CANDIDATES = 5
        const val MIN_FALLBACK_KANA_LENGTH = 3
    }

}

/**
 * Where the word is in the sentence. Tries each form as written, then without its last character,
 * which covers verbs and adjectives that change their ending. Nothing is marked rather than
 * something wrong: a single character left over would match unrelated text.
 */
fun findWordRange(sentence: String, forms: List<String>): IntRange? {
    // One or two kana would match the first unrelated kana, unless it's the only form there is
    forms.filter { it.length > 1 || forms.size == 1 || it[0].isKanji() }.forEach { form ->
        sentence.indexOf(form).takeIf { it >= 0 }?.let { return it until it + form.length }
    }
    forms.filter { it.length > 2 }.forEach { form ->
        val stem = form.dropLast(1)
        sentence.indexOf(stem).takeIf { it >= 0 }?.let { return it until it + stem.length }
    }
    return null
}
