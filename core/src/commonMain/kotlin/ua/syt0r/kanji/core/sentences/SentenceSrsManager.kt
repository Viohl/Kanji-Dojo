package ua.syt0r.kanji.core.sentences

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import ua.syt0r.kanji.core.srs.DailyLimitManager
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.studyDayStartInstant
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** What a graded-sentence session starts with today. */
data class SentencePlan(
    /** Tatoeba ids of the sentence cards due today, within what the due limit leaves. */
    val dueIds: List<Long>,
    /** The new sentences for today, within what the new-per-day setting leaves. */
    val newSentences: List<SentenceCandidate>
) {
    val dueCount: Int get() = dueIds.size
    val newCount: Int get() = newSentences.size
}

/**
 * Sentence cards are not in decks: due ones are all the type 20 cards that are due today, new ones
 * come from [SentenceCandidateProvider]. The limits are the due limit of vocabulary (the combined
 * one, or the highest of the separate ones) and the "New sentences per day" setting.
 */
class SentenceSrsManager(
    private val candidates: suspend () -> List<SentenceCandidate>,
    candidateChanges: Flow<Unit>,
    private val srsCardRepository: SrsCardRepository,
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val suspendedSentenceRepository: SuspendedSentenceRepository,
    private val dailyLimitManager: DailyLimitManager,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils
) {

    /** Emits when what [getPlan] returns may have changed. */
    val changesFlow: Flow<Unit> = merge(
        srsCardRepository.changesFlow,
        candidateChanges,
        suspendedSentenceRepository.changesFlow,
        dailyLimitManager.changesFlow,
        appPreferences.sentenceNewPerDay.onModified.map { },
        appPreferences.dailyResetTime.onModified.map { }
    )

    suspend fun getPlan(): SentencePlan {
        val now = timeUtils.now()
        val dayStart = appPreferences.getDayStart()
        val today = now.toStudyDate(dayStart)
        val todayStart = today.studyDayStartInstant(dayStart)
        val todayEnd = today.plus(1, DateTimeUnit.DAY).studyDayStartInstant(dayStart)

        val type = SrsPracticeType.SentenceReading.value
        val suspended = suspendedSentenceRepository.getAll().map { it.first }.toSet()
        val cards = srsCardRepository.getAll()
            .filterKeys { it.practiceType == type }
            .mapNotNull { (key, card) -> key.itemKey.toLongOrNull()?.let { it to card } }
            .filter { (id, _) -> id !in suspended }

        // Only cards that have been reviewed can be due; a card is due once its day has come
        val due = cards
            .filter { (_, card) -> card.expectedReview?.toStudyDate(dayStart)?.let { it <= today } == true }
            .sortedBy { (_, card) -> card.expectedReview }
            .map { it.first }

        val newDoneToday = reviewHistoryRepository.getCardsFirstReviewedSince(todayStart)
            .count { it.key.practiceType == type && it.firstReview < todayEnd }
        val reviewedToday = reviewHistoryRepository.getReviews(todayStart, todayEnd)
            .filter { it.practiceType == type }
            .map { it.key }.toSet().size
        val dueDoneToday = (reviewedToday - newDoneToday).coerceAtLeast(0)

        val dueLeft = dueLimit()?.let { (it - dueDoneToday).coerceAtLeast(0) } ?: Int.MAX_VALUE
        val newLeft = (appPreferences.getSentenceNewPerDay() - newDoneToday).coerceAtLeast(0)

        val newSentences = if (newLeft == 0) emptyList()
        else candidates().take(newLeft)

        return SentencePlan(dueIds = due.take(dueLeft), newSentences = newSentences)
    }

    /** Null when daily limits are off. */
    private suspend fun dueLimit(): Int? {
        if (!dailyLimitManager.isEnabled()) return null
        val configuration = dailyLimitManager.getConfiguration()
        return if (configuration.isVocabLimitCombined) configuration.vocabCombinedLimit.due
        else configuration.vocabSeparatedLimit.values.maxOfOrNull { it.due }
            ?: configuration.vocabCombinedLimit.due
    }

}
