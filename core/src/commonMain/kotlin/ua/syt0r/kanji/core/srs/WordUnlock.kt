package ua.syt0r.kanji.core.srs

import ua.syt0r.kanji.core.vocab_quiz.kanjiOf

/**
 * The new words that wait on kanji, each with the kanji it waits for, in the order they are written.
 *
 * Only a word that has not been started in any practice type is held back: once any of its cards is
 * reviewed the word is introduced, and its other cards are not blocked. A kanji blocks a word until
 * it is in [knownKanji]; one that is in none of the user's letter decks ([kanjiInLetterDecks]) only
 * blocks when [includeKanjiNotInDecks] is on.
 *
 * @param words written form of each word by card id; null for a word without kanji
 */
fun findWordsWaitingOnKanji(
    words: Map<Long, String?>,
    startedWords: Set<Long>,
    knownKanji: Set<String>,
    kanjiInLetterDecks: Set<String>,
    includeKanjiNotInDecks: Boolean
): Map<Long, List<String>> {
    val waiting = LinkedHashMap<Long, List<String>>()
    for ((cardId, written) in words) {
        if (written == null || cardId in startedWords) continue
        val missing = kanjiOf(written).filter { kanji ->
            kanji !in knownKanji && (includeKanjiNotInDecks || kanji in kanjiInLetterDecks)
        }
        if (missing.isNotEmpty()) waiting[cardId] = missing
    }
    return waiting
}
