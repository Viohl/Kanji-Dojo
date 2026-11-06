package ua.syt0r.kanji.core.sentences

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.EntryIdsByForm
import ua.syt0r.kanji.core.japanese.analysis.AnalysedWord
import ua.syt0r.kanji.core.japanese.analysis.JapaneseTokenizer
import ua.syt0r.kanji.core.japanese.analysis.TokenGroup
import ua.syt0r.kanji.core.japanese.analysis.WordClass
import ua.syt0r.kanji.core.japanese.analysis.groupTokens
import ua.syt0r.kanji.core.japanese.isKanji

/**
 * Uses the Phase 5A tokeniser and matches words to the dictionary in batches (the dictionary has
 * no index on readings, so one query per word is far too slow for thousands of sentences).
 * Kana-only grammar words are left out. What it learns is kept: the result for a sentence does not
 * depend on the learner.
 */
class TokenizerSentenceAnalyzer(
    private val tokenizer: JapaneseTokenizer,
    private val appDataRepository: AppDataRepository
) : SentenceAnalyzer {

    private val tokenised = mutableMapOf<String, List<AnalysedWord>>()
    private val knownKanji = mutableMapOf<String, List<Long>>()
    private val knownKana = mutableMapOf<String, List<Long>>()
    private val searchedKanji = mutableSetOf<String>()
    private val searchedKana = mutableSetOf<String>()

    override suspend fun prepare(texts: List<String>) {
        texts.forEach { tokenise(it) }
        val words = texts.flatMap { tokenise(it) }
        val kanji = words.filter { it.hasKanji() }.map { it.baseForm }.toSet() - searchedKanji
        val kana = words.flatMap { word ->
            if (word.hasKanji()) listOfNotNull(word.baseReading) else listOf(word.baseForm)
        }.toSet() - searchedKana
        if (kanji.isEmpty() && kana.isEmpty()) return
        val found: EntryIdsByForm = appDataRepository.findEntryIdsByForms(kanji, kana)
        knownKanji += found.byKanji
        knownKana += found.byKana
        searchedKanji += kanji
        searchedKana += kana
    }

    override suspend fun contentWords(text: String): List<SentenceWord> {
        prepare(listOf(text))
        return tokenise(text).map { word ->
            if (word.hasKanji()) {
                val byKanji = knownKanji[word.baseForm].orEmpty()
                val byKana = word.baseReading?.let { knownKana[it] }.orEmpty().toSet()
                val id = byKanji.firstOrNull { it in byKana } ?: byKanji.firstOrNull()
                SentenceWord(word.surface, word.baseForm, id, word.baseForm, word.baseReading)
            } else {
                val id = knownKana[word.baseForm].orEmpty().firstOrNull()
                SentenceWord(word.surface, word.baseForm, id, null, word.baseForm)
            }
        }
    }

    private fun AnalysedWord.hasKanji() = baseForm.any { it.isKanji() }

    private suspend fun tokenise(text: String): List<AnalysedWord> = tokenised.getOrPut(text) {
        groupTokens(tokenizer.tokenize(text))
            .filterIsInstance<TokenGroup.Word>()
            .map { it.word }
            .filter { it.isContentWord && !isGrammarWord(it) }
    }

    private companion object {

        /** Words that are grammar though the tokeniser calls them verbs, adjectives or nouns. */
        val FunctionWords = setOf("する", "いる", "ある", "なる", "くる", "ない")

        val GrammarClasses = setOf(
            WordClass.Pronoun, WordClass.Adnominal, WordClass.Conjunction,
            WordClass.Suffix, WordClass.Prefix
        )

        fun isGrammarWord(word: AnalysedWord): Boolean {
            if (word.baseForm.any { it.isKanji() }) return false
            return word.wordClass in GrammarClasses || word.baseForm in FunctionWords
        }

    }

}
