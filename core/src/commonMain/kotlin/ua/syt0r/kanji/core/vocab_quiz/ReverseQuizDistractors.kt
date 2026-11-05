package ua.syt0r.kanji.core.vocab_quiz

import ua.syt0r.kanji.core.japanese.LookalikeKanjiSource

private const val WORDS_PER_SOURCE = 40
private const val DECK_WORDS_TO_CHECK = 120
private const val MAX_SWAPPED_FORMS = 24

/** Options for the reverse quiz: the right written form and wrong ones, in a random order. */
data class ReverseQuizOptions(
    val correct: String,
    val options: List<String>
)

class ReverseQuizDistractors(
    private val dictionary: QuizDictionary,
    private val userWords: QuizUserWords,
    private val lookalikes: LookalikeKanjiSource
) {

    /**
     * Wrong written forms, in order of preference, without repeats and never a valid form of the word:
     * 1. picked wrongly for this word before;
     * 2. of words read the same;
     * 3. the word with one kanji swapped for a lookalike;
     * 4. of words sharing a kanji with it;
     * 5. of words in the user's decks, at random.
     * Only words written with kanji qualify, as the right answer has kanji.
     */
    suspend fun build(target: QuizTarget): ReverseQuizOptions? {
        val correct = target.kanjiReading ?: return null

        val validForms = buildSet {
            add(correct)
            add(target.kanaReading)
            target.entryId?.let { addAll(dictionary.writtenFormsOf(it)) }
        }
        val collector = OptionCollector(excluded = validForms)

        fun addForm(form: String?) {
            if (form != null) collector.add(form, form)
        }

        userWords.wrongWrittenFormsFor(target.cardId).forEach { addForm(it) }

        if (!collector.isFull) {
            dictionary.wordsReadAs(target.kanaReading, WORDS_PER_SOURCE)
                .filter { it.entryId == null || it.entryId != target.entryId }
                .forEach { addForm(it.kanjiReading) }
        }

        if (!collector.isFull) {
            swappedForms(correct).forEach { addForm(it) }
        }

        if (!collector.isFull) {
            kanjiOf(correct).forEach { kanji ->
                dictionary.wordsContaining(kanji, WORDS_PER_SOURCE)
                    .filter { it.entryId == null || it.entryId != target.entryId }
                    .forEach { addForm(it.kanjiReading) }
            }
        }

        if (!collector.isFull) {
            userWords.deckWords(withPartOfSpeech = false, limit = DECK_WORDS_TO_CHECK)
                .filter { it.entryId == null || it.entryId != target.entryId }
                .forEach { addForm(it.kanjiReading) }
        }

        return ReverseQuizOptions(
            correct = correct,
            options = (collector.options + correct).shuffled()
        )
    }

    /** The word with each of its kanji, one at a time, replaced by each of its lookalikes. */
    private suspend fun swappedForms(written: String): List<String> {
        val forms = mutableListOf<String>()
        val kanji = kanjiOf(written)
        for (character in kanji) {
            for (lookalike in lookalikes.getLookalikes(character)) {
                // Only the first of the kanji's occurrences, so a word is not lengthened by repeats
                forms += written.replaceFirst(character, lookalike)
                if (forms.size >= MAX_SWAPPED_FORMS) return forms
            }
        }
        return forms
    }
}
