package ua.syt0r.kanji.core.srs

/**
 * The due cards an ordinary daily review of [practiceType] offers, as item and deck id: each
 * deck's daily due items, in deck order, cut to what is left of the daily limit. An item in several
 * decks goes with the last of them.
 */
fun <Item, P : PracticeType, D : SrsDeckData<P, Item>> SrsDecksData<D, P>.dailyDueCards(
    practiceType: P
): List<Pair<Item, Long>> {
    val combined = mutableMapOf<Item, Long>()
    decks.forEach { deck ->
        deck.progressMap.getValue(practiceType).dailyDue.forEach { combined[it] = deck.id }
    }
    val leftover = dailyProgress.leftoversByPracticeTypeMap.getValue(practiceType)
    return combined.toList().take(leftover.due)
}
