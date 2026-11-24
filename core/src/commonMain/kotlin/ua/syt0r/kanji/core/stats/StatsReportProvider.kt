package ua.syt0r.kanji.core.stats

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsCardRepository
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.studyDayStartInstant
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerRow
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryRepository
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import kotlin.time.Duration.Companion.days

/** What the stats screen shows beyond the calendars. All of it comes from one load. */
class StatsReport(
    val today: LocalDate,
    private val dayStart: LocalTime,
    private val reviews: List<ReviewHistoryItem>,
    val passRates: List<StatsCalculator.TypePassRates>,
    val forecast: List<StatsCalculator.Forecast>,
    val answerTimes: List<StatsCalculator.AnswerTime>,
    val leechCount: Int,
    val letterCounts: StatsCalculator.LetterCounts
) {
    fun dayReport(date: LocalDate): StatsCalculator.DayReport {
        return StatsCalculator.dayReport(reviews, date, dayStart)
    }
}

/** An item that is a leech, with what to show for it. */
data class LeechItem(
    val key: SrsCardKey,
    val label: String,
    val lapses: Int,
    val agains30Days: Int
) {
    val isSentence: Boolean get() = key.practiceType == SrsPracticeType.SentenceReading.value

    val isLetter: Boolean get() = key.practiceType == SrsPracticeType.LetterWriting.value ||
            key.practiceType == SrsPracticeType.LetterReading.value
}

class StatsReportProvider(
    private val reviewHistoryRepository: ReviewHistoryRepository,
    private val srsCardRepository: SrsCardRepository,
    private val appDataRepository: AppDataRepository,
    private val appPreferences: PreferencesContract.AppPreferences,
    private val timeUtils: TimeUtils,
    private val suspendedSentenceRepository: ua.syt0r.kanji.core.user_data.database.SuspendedSentenceRepository? = null
) {

    private class Snapshot(
        val now: Instant,
        val today: LocalDate,
        val dayStart: LocalTime,
        val reviews: List<ReviewHistoryItem>,
        val cards: Map<SrsCardKey, ua.syt0r.kanji.core.srs.SrsCard>
    )

    private suspend fun snapshot(): Snapshot {
        val now = timeUtils.now()
        val dayStart = appPreferences.getDayStart()
        val today = now.toStudyDate(dayStart)
        val reviews = reviewHistoryRepository
            .getReviews(Instant.fromEpochMilliseconds(0), now + 1.days)
        // Hidden sentences are never shown again, so they are not due or overdue either
        val hidden = suspendedSentenceRepository?.getAll()?.map { it.first.toString() }?.toSet().orEmpty()
        val cards = srsCardRepository.getAll().filterKeys {
            it.practiceType != SrsPracticeType.SentenceReading.value || it.itemKey !in hidden
        }
        return Snapshot(now, today, dayStart, reviews, cards)
    }

    suspend fun report(): StatsReport {
        val s = snapshot()
        val since = s.now - 30.days
        val recent = s.reviews.filter { it.timestamp >= since }
        val answers: List<ReviewAnswerRow> = reviewHistoryRepository.getAnswers(since, s.now + 1.days)
        return StatsReport(
            today = s.today,
            dayStart = s.dayStart,
            reviews = s.reviews,
            passRates = StatsCalculator.passRates(s.reviews, s.today, s.dayStart),
            forecast = StatsCalculator.forecast(s.cards, s.today, s.dayStart, s.now),
            answerTimes = StatsCalculator.answerTimes(recent, answers),
            leechCount = StatsCalculator.leeches(s.cards, s.reviews, s.now).size,
            letterCounts = StatsCalculator.letterCounts(s.reviews)
        )
    }

    suspend fun leeches(): List<LeechItem> {
        val s = snapshot()
        return StatsCalculator.leeches(s.cards, s.reviews, s.now).map {
            LeechItem(it.key, label(it.key), it.lapses, it.agains30Days)
        }
    }

    private suspend fun label(key: SrsCardKey): String {
        val isLetter = key.practiceType == SrsPracticeType.LetterWriting.value ||
                key.practiceType == SrsPracticeType.LetterReading.value
        if (isLetter) return key.itemKey
        if (key.practiceType == SrsPracticeType.SentenceReading.value) {
            return key.itemKey.toLongOrNull()
                ?.let { runCatching { appDataRepository.getSentence(it) }.getOrNull() }
                ?.sentence?.value ?: key.itemKey
        }
        val itemKey = key.itemKey
        if ('|' in itemKey) return itemKey.substringBefore('|').ifEmpty { itemKey.substringAfter('|') }
        return itemKey.toLongOrNull()?.let { id ->
            runCatching { appDataRepository.findWords(id, null, null).firstOrNull() }.getOrNull()
                ?.reading?.let { it.kanjiReading ?: it.kanaReading }
        } ?: itemKey
    }

    /** The reviews of a session: from its start, with what was answered wrongly. */
    suspend fun sessionDetails(sessionStart: Instant): List<SessionReview> {
        val end = timeUtils.now() + 1.days
        val reviews = reviewHistoryRepository.getReviews(sessionStart, end).sortedBy { it.timestamp }
        val answers = reviewHistoryRepository.getAnswers(sessionStart, end)
        return reviews.map { review ->
            val parts = answers.filter {
                it.timestamp == review.timestamp.toEpochMilliseconds() &&
                        it.key == review.key && it.practiceType == review.practiceType
            }
            val loggedMs = parts.mapNotNull { it.answerMs }.takeIf { it.isNotEmpty() }?.sum()
            SessionReview(
                key = review.key,
                practiceType = review.practiceType,
                grade = review.grade,
                wrongParts = parts
                    .filter { it.chosenAnswer == null || it.chosenAnswer != it.correctAnswer }
                    .map { it.testedPart ?: it.correctAnswer ?: "" }
                    .filter { it.isNotEmpty() },
                narrowedParts = parts
                    .filter { it.narrowed }
                    .map { it.testedPart ?: it.correctAnswer ?: "" }
                    .filter { it.isNotEmpty() },
                answerMs = loggedMs ?: review.duration.inWholeMilliseconds,
                strokeMistakes = review.mistakes
            )
        }
    }

}

data class SessionReview(
    val key: String,
    val practiceType: Long,
    val grade: Int,
    val wrongParts: List<String>,
    /** Parts answered after their options had narrowed. */
    val narrowedParts: List<String> = emptyList(),
    val answerMs: Long,
    /** Writing practice records stroke mistakes rather than wrong parts. */
    val strokeMistakes: Int
)
