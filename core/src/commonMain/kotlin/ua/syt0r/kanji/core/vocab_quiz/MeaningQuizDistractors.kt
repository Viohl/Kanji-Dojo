package ua.syt0r.kanji.core.vocab_quiz

private const val WORDS_PER_SOURCE = 40
private const val DECK_WORDS_TO_CHECK = 80

/** Options for the meaning quiz: the right meaning and wrong ones, in a random order. */
data class MeaningQuizOptions(
    val correct: String,
    val options: List<String>
)

class MeaningQuizDistractors(
    private val dictionary: QuizDictionary,
    private val userWords: QuizUserWords
) {

    /**
     * Wrong meanings, in order of preference, without repeats and never another meaning of the word:
     * 1. picked wrongly for this word before;
     * 2. of words sharing a kanji with it: its own kanji, then the kanji that are components of its
     *    kanji (飲 has 欠), then other kanji with a component in common; one word from each in turn;
     * 3. of words read the same;
     * 4. of words in the user's decks with the same part of speech;
     * 5. of dictionary words with the same part of speech, at random.
     */
    suspend fun build(target: QuizTarget): MeaningQuizOptions? {
        val correct = firstGloss(target.glosses) ?: return null

        val ownMeanings = buildSet {
            target.glosses.forEach { add(glossKey(it)) }
            target.entryId?.let { id -> dictionary.allGlossesOf(id).forEach { add(glossKey(it)) } }
        }
        val collector = OptionCollector(excluded = ownMeanings + glossKey(correct))

        fun addWords(words: List<QuizWord>) {
            words.forEach { word ->
                if (word.entryId != null && word.entryId == target.entryId) return@forEach
                if (word.written == target.written && word.kanaReading == target.kanaReading) return@forEach
                firstGloss(word.glosses)?.let { collector.add(it, glossKey(it)) }
            }
        }

        userWords.wrongMeaningsFor(target.cardId).forEach { collector.add(cleanGloss(it), glossKey(it)) }

        if (!collector.isFull) {
            // One word from each kanji in turn, so a common kanji with many words doesn't take every place
            val own = kanjiOf(target.kanjiReading.orEmpty())
            val components = own.flatMap { dictionary.componentKanji(it) }
            val sharing = own.flatMap { dictionary.kanjiSharingComponents(it, SHARED_COMPONENT_KANJI) }
            val sources = (own + components + sharing).distinct().take(MAX_SOURCE_KANJI)
            val wordLists = sources.map { dictionary.wordsContaining(it, WORDS_PER_KANJI) }
            for (index in 0 until WORDS_PER_KANJI) {
                if (collector.isFull) break
                wordLists.forEach { words -> words.getOrNull(index)?.let { addWords(listOf(it)) } }
            }
        }
        if (!collector.isFull) addWords(dictionary.wordsReadAs(target.kanaReading, WORDS_PER_SOURCE))
        if (!collector.isFull && target.partOfSpeech.isNotEmpty()) {
            addWords(
                userWords.deckWords(withPartOfSpeech = true, limit = DECK_WORDS_TO_CHECK)
                    .filter { word -> word.partOfSpeech.any { it in target.partOfSpeech } }
            )
        }
        if (!collector.isFull) {
            addWords(dictionary.randomWordsWithPartOfSpeech(target.partOfSpeech, WORDS_PER_SOURCE))
        }
        // A dictionary with no word of this part of speech: any word will do
        if (!collector.isFull) {
            addWords(userWords.deckWords(withPartOfSpeech = false, limit = DECK_WORDS_TO_CHECK))
        }

        return MeaningQuizOptions(
            correct = correct,
            options = (collector.options + correct).shuffled()
        )
    }

    private companion object {
        const val SHARED_COMPONENT_KANJI = 6
        const val MAX_SOURCE_KANJI = 8
        const val WORDS_PER_KANJI = 8
    }
}
