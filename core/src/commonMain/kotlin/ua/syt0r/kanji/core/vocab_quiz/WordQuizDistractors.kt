package ua.syt0r.kanji.core.vocab_quiz

import ua.syt0r.kanji.core.japanese.isKanji

/** Options in a word quiz, the right one included. */
const val QUIZ_OPTION_COUNT = 6

/** A dictionary entry as a quiz distractor source sees it. */
data class QuizWord(
    val entryId: Long?,
    val kanjiReading: String?,
    val kanaReading: String,
    /** Glosses of the sense that applies to this written form, first gloss first. */
    val glosses: List<String>,
    val partOfSpeech: List<String>
) {
    val written: String get() = kanjiReading ?: kanaReading
}

/** What the builders need to know about the dictionary. Faked in tests. */
interface QuizDictionary {

    /** Words written with [kanji], most common first. */
    suspend fun wordsContaining(kanji: String, limit: Int): List<QuizWord>

    /** The components of [kanji] that are kanji themselves (飲 has 欠 and 食). */
    suspend fun componentKanji(kanji: String): List<String>

    /** Kanji that share a component with [kanji], most common first. */
    suspend fun kanjiSharingComponents(kanji: String, limit: Int): List<String>

    /** Words read exactly [kana], whatever their written form. */
    suspend fun wordsReadAs(kana: String, limit: Int): List<QuizWord>

    /** Common words with one of [partOfSpeech], in random order. */
    suspend fun randomWordsWithPartOfSpeech(partOfSpeech: List<String>, limit: Int): List<QuizWord>

    /** Every written form the entry has. */
    suspend fun writtenFormsOf(entryId: Long): Set<String>

    /** Every gloss of every sense of the entry. */
    suspend fun allGlossesOf(entryId: Long): List<String>
}

/** The words in the user's decks. */
interface QuizUserWords {

    /** In random order; the part of speech is only filled in when [withPartOfSpeech]. */
    suspend fun deckWords(withPartOfSpeech: Boolean, limit: Int): List<QuizWord>

    /** Meanings picked wrongly for the word before, newest first. */
    suspend fun wrongMeaningsFor(cardId: Long): List<String>

    /** Written forms picked wrongly for the word before, newest first. */
    suspend fun wrongWrittenFormsFor(cardId: Long): List<String>
}

/** The word a quiz asks about. */
data class QuizTarget(
    val cardId: Long,
    val entryId: Long?,
    val kanjiReading: String?,
    val kanaReading: String,
    val glosses: List<String>,
    val partOfSpeech: List<String>
) {
    val written: String get() = kanjiReading ?: kanaReading
}

/** A gloss as an option: trimmed, with no trailing full stop. */
fun cleanGloss(gloss: String): String = gloss.trim().trimEnd('.', '。').trim()

/** Two options with the same key are the same option, as far as the reader can tell. */
fun glossKey(gloss: String): String = cleanGloss(gloss)
    .lowercase()
    .removePrefix("to ")
    .trim()

/** The first usable gloss of a meaning, or null. */
fun firstGloss(glosses: List<String>): String? = glosses.map { cleanGloss(it) }.firstOrNull { it.isNotEmpty() }

/** The distinct kanji of a written form. */
fun kanjiOf(text: String): List<String> = text.filter { it.isKanji() && it != '々' }
    .map { it.toString() }
    .distinct()

/**
 * Collects distinct options, best source first, until there are [QUIZ_OPTION_COUNT] - 1 of them.
 */
internal class OptionCollector<K>(
    private val excluded: Set<K>,
    private val limit: Int = QUIZ_OPTION_COUNT - 1
) {
    private val seen = excluded.toMutableSet()
    val options = mutableListOf<String>()
    val isFull get() = options.size >= limit

    fun add(option: String?, key: K): Boolean {
        if (isFull || option.isNullOrBlank() || key in seen) return false
        seen += key
        options += option
        return true
    }
}
