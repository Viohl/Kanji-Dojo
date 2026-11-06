package ua.syt0r.kanji.core.sentences

import ua.syt0r.kanji.core.app_data.StoredSentence
import ua.syt0r.kanji.core.japanese.isKanji

/**
 * One word of a sentence that counts towards its level: not a particle, auxiliary or kana-only
 * grammar word. [wordId] is the dictionary entry when the word was found there; [kanjiForm] and
 * [kanaForm] are the entry's readings, or what the tokeniser gave when there is no entry.
 */
data class SentenceWord(
    val surface: String,
    val baseForm: String,
    val wordId: Long?,
    val kanjiForm: String?,
    val kanaForm: String?
)

fun wordFormKey(kanjiForm: String?, kanaForm: String?): String = "${kanjiForm.orEmpty()}|${kanaForm.orEmpty()}"

/** Breaks a sentence into the content words that count towards its level. */
interface SentenceAnalyzer {

    /** Gets ready to analyse these texts together, which can be much faster than one by one. */
    suspend fun prepare(texts: List<String>) = Unit

    suspend fun contentWords(text: String): List<SentenceWord>
}

/** What the learner has, as far as picking sentences goes. */
data class SentenceLearnerProfile(
    /** Kanji with a kanji-reading card in review, or in a word that has a card in review. */
    val knownKanji: Set<Char>,
    /** Words in a vocab deck, by dictionary id and by [wordFormKey]. */
    val deckWordIds: Set<Long>,
    val deckWordForms: Set<String>,
    /** Sentences already introduced (they have a card) or hidden for good. */
    val excludedSentenceIds: Set<Long>,
    /** Kanji and words that are due soon or weak: sentences with them come first. */
    val focusKanji: Set<Char> = emptySet(),
    val focusWordIds: Set<Long> = emptySet(),
    val focusWordForms: Set<String> = emptySet()
) {

    fun hasCardFor(word: SentenceWord): Boolean =
        (word.wordId != null && word.wordId in deckWordIds) ||
                wordFormKey(word.kanjiForm, word.kanaForm) in deckWordForms

    fun isFocus(word: SentenceWord): Boolean =
        (word.wordId != null && word.wordId in focusWordIds) ||
                wordFormKey(word.kanjiForm, word.kanaForm) in focusWordForms

}

/** A sentence at the learner's level; [newWord] is its one word without a card, if it has one. */
data class SentenceCandidate(
    val sentence: StoredSentence,
    val newWord: SentenceWord?,
    val hasFocus: Boolean
)

object SentenceSelection {

    const val MinLength = 6
    const val MaxLength = 40

    /** Whether a higher stored score is preferred, as the brief asks. */
    private const val HigherScoreFirst = true

    /** The cheap checks, made before the sentence is tokenised. */
    fun passesPrefilter(sentence: StoredSentence, profile: SentenceLearnerProfile): Boolean {
        if (sentence.text.length !in MinLength..MaxLength) return false
        if (sentence.tatoebaId in profile.excludedSentenceIds) return false
        return sentence.text.all { !it.isKanji() || it in profile.knownKanji }
    }

    /** The sentence as a candidate, or null if it has more than one word without a card. */
    fun evaluate(
        sentence: StoredSentence,
        words: List<SentenceWord>,
        profile: SentenceLearnerProfile
    ): SentenceCandidate? {
        if (!passesPrefilter(sentence, profile)) return null
        val unknown = words.filterNot { profile.hasCardFor(it) }
            .distinctBy { it.wordId ?: wordFormKey(it.kanjiForm, it.kanaForm) }
        if (unknown.size > 1) return null
        val hasFocus = words.any { profile.isFocus(it) } ||
                sentence.text.any { it.isKanji() && it in profile.focusKanji }
        return SentenceCandidate(sentence, unknown.singleOrNull(), hasFocus)
    }

    /**
     * The sentences at the learner's level, best first. [wordsOf] gives a sentence's content words
     * (null when it can't be analysed); it is only asked for sentences that pass the cheap checks.
     */
    suspend fun select(
        sentences: List<StoredSentence>,
        profile: SentenceLearnerProfile,
        prepare: suspend (List<StoredSentence>) -> Unit = {},
        wordsOf: suspend (StoredSentence) -> List<SentenceWord>?
    ): List<SentenceCandidate> {
        val candidates = mutableListOf<SentenceCandidate>()
        val passing = sentences.filter { passesPrefilter(it, profile) }
        prepare(passing)
        passing.forEach { sentence ->
            val words = wordsOf(sentence) ?: return@forEach
            evaluate(sentence, words, profile)?.let { candidates += it }
        }
        return rank(candidates)
    }

    /** Sentences with something due soon or weak first, then those with one new word, then score. */
    fun rank(candidates: List<SentenceCandidate>): List<SentenceCandidate> {
        val byScore: Comparator<SentenceCandidate> =
            if (HigherScoreFirst) compareByDescending { it.sentence.score }
            else compareBy { it.sentence.score }
        return candidates.sortedWith(
            compareByDescending<SentenceCandidate> { it.hasFocus }
                .thenByDescending { it.newWord != null }
                .then(byScore)
                .thenBy { it.sentence.tatoebaId }
        )
    }

}
