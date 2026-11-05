package ua.syt0r.kanji.core.widget

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import ua.syt0r.kanji.core.srs.SrsDeckProgress
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.StreakData

/**
 * The pure parts of what the home-screen widget and app shortcuts show and start. Cards due are
 * counted the way the dashboard starts a due-only review: across all decks, each card once, up to
 * what the daily limit still allows.
 */
object DueSummaryLogic {

    /** The cards a due-only review of one practice type starts with, as (item, deck id). */
    fun <Item> combineDueCards(
        decks: List<Pair<Long, SrsDeckProgress<Item>>>,
        dueLeftover: Int
    ): List<Pair<Item, Long>> {
        val combined = LinkedHashMap<Item, Long>()
        decks.forEach { (deckId, progress) ->
            progress.dailyDue.forEach { combined[it] = deckId }
        }
        return combined.toList().take(dueLeftover.coerceAtLeast(0))
    }

    /** The current streak counts if it reaches today or yesterday. */
    fun currentStreakLength(streaks: List<StreakData>, today: LocalDate): Int {
        val yesterday = today.minus(1, DateTimeUnit.DAY)
        return streaks.find { today in it.start..it.end || yesterday in it.start..it.end }
            ?.length ?: 0
    }

    data class DeckUse(val isLetterDeck: Boolean, val deckId: Long, val reviews: Int)

    /** Letter reviews use practice types 0 and 1; everything else is vocabulary. */
    fun isLetterPracticeType(practiceType: Long): Boolean = practiceType in 0L..1L

    /** Decks by how many of the given reviews were made in them, most first; ties by deck id. */
    fun mostUsedDecks(reviews: List<ReviewHistoryItem>, limit: Int): List<DeckUse> {
        return reviews
            .groupingBy { isLetterPracticeType(it.practiceType) to it.deckId }
            .eachCount()
            .map { (key, count) -> DeckUse(key.first, key.second, count) }
            .sortedWith(compareByDescending<DeckUse> { it.reviews }.thenBy { it.deckId })
            .take(limit)
    }

}
