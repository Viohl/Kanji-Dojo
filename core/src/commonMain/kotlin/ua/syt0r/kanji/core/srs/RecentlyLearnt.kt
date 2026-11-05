package ua.syt0r.kanji.core.srs

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.studyDayStartInstant
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.database.CardFirstReview
import ua.syt0r.kanji.core.user_data.database.LetterPracticeRepository
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.VocabPracticeRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** A card that was first reviewed recently: a letter, or a vocab card, in one deck. */
data class RecentlyLearntCard(val itemKey: String, val deckId: Long)

object RecentlyLearnt {

    val DayOptions: List<Int> = listOf(3, 7, 14)
    const val DefaultDays = 7

    fun normaliseDays(days: Int): Int = if (days in DayOptions) days else DefaultDays

    /**
     * When the window of "the last [days] days" opens: the start of the study day [days] - 1 days
     * before today, so today counts as one of them.
     */
    fun windowStart(now: Instant, dayStart: LocalTime, days: Int): Instant {
        val today = now.toStudyDate(dayStart)
        return today.minus(normaliseDays(days) - 1, DateTimeUnit.DAY).studyDayStartInstant(dayStart)
    }

    /** The cards whose first review is in the window, by practice type. */
    fun inWindow(
        firstReviews: List<CardFirstReview>,
        windowStart: Instant
    ): List<CardFirstReview> = firstReviews.filter { it.firstReview >= windowStart }

}

/**
 * Cards first reviewed in the last few study days, for the "Recently learnt" practice. Cards that
 * are in no deck, or in a deck that doesn't use the mode, are left out.
 */
class RecentlyLearntManager(
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val letterPracticeRepository: LetterPracticeRepository,
    private val vocabPracticeRepository: VocabPracticeRepository,
    private val deckSettingsManager: VocabDeckSettingsManager,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils
) {

    private val _changesFlow = MutableSharedFlow<Unit>()
    val changesFlow: SharedFlow<Unit> = _changesFlow

    suspend fun getDays(): Int = RecentlyLearnt.normaliseDays(appPreferences.recentlyLearntDays.get())

    suspend fun setDays(days: Int) {
        appPreferences.recentlyLearntDays.set(RecentlyLearnt.normaliseDays(days))
        _changesFlow.emit(Unit)
    }

    suspend fun getCards(days: Int): Map<SrsPracticeType, List<RecentlyLearntCard>> {
        val dayStart = appPreferences.getDayStart()
        val start = RecentlyLearnt.windowStart(timeUtils.now(), dayStart, days)
        val recent = RecentlyLearnt.inWindow(reviewHistoryRepository.getCardsFirstReviewedSince(start), start)
        if (recent.isEmpty()) return emptyMap()

        val letterDecks = LinkedHashMap<String, Long>()
        letterPracticeRepository.getDecks().forEach { deck ->
            letterPracticeRepository.getDeckCharacters(deck.id).forEach { letterDecks.putIfAbsent(it, deck.id) }
        }
        val vocabCards = vocabPracticeRepository.getAllCards().associateBy { it.cardId.toString() }
        val deckSettings = deckSettingsManager.getAll()

        val letterTypes = LetterPracticeType.srsPracticeTypeValues.toSet()
        val vocabTypes = VocabPracticeType.entries.associateBy { it.srsPracticeType.value }

        return recent
            .sortedBy { it.firstReview }
            .mapNotNull { review ->
                val type = SrsPracticeType.entries.find { it.value == review.key.practiceType }
                    ?: return@mapNotNull null
                val deckId = when {
                    review.key.practiceType in letterTypes -> letterDecks[review.key.itemKey]
                    else -> {
                        val vocabType = vocabTypes[review.key.practiceType] ?: return@mapNotNull null
                        vocabCards[review.key.itemKey]?.deckId?.takeIf { id ->
                            (deckSettings[id] ?: VocabDeckSettings()).isEnabled(vocabType)
                        }
                    }
                } ?: return@mapNotNull null
                type to RecentlyLearntCard(review.key.itemKey, deckId)
            }
            .groupBy({ it.first }, { it.second })
            .toSortedMap(compareBy { it.value })
    }

}
