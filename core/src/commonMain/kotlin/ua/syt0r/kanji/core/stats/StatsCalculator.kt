package ua.syt0r.kanji.core.stats

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.until
import ua.syt0r.kanji.core.srs.SrsCard
import ua.syt0r.kanji.core.srs.SrsCardKey
import ua.syt0r.kanji.core.srs.SrsPracticeType
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerRow
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * The pure arithmetic behind the stats screen. A review graded Hard, Good or Easy (2 to 4) is a
 * pass; Again (1) is a fail.
 */
object StatsCalculator {

    val SingleReviewDurationLimit: Duration = 1.minutes
    const val LeechLapses = 3
    const val LeechAgainsIn30Days = 4
    const val ForecastDays = 14

    fun isPass(grade: Int): Boolean = grade >= 2

    /** Letters of the kana blocks, as opposed to kanji. */
    fun isKanaLetter(letter: String): Boolean {
        val c = letter.firstOrNull() ?: return false
        return c in '぀'..'ヿ'
    }

    data class DayReport(
        val date: LocalDate,
        val reviews: Int,
        val passes: Int,
        val timeSpent: Duration,
        val newCards: Int
    ) {
        val passRate: Float? get() = if (reviews == 0) null else passes.toFloat() / reviews
    }

    /** [firstReviews] holds the time of each card's first review ever. */
    fun dayReport(
        reviews: List<ReviewHistoryItem>,
        date: LocalDate,
        dayStart: LocalTime,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): DayReport {
        val first = firstReviewTimes(reviews)
        val ofDay = reviews.filter { it.timestamp.toStudyDate(dayStart, timeZone) == date }
        return DayReport(
            date = date,
            reviews = ofDay.size,
            passes = ofDay.count { isPass(it.grade) },
            timeSpent = ofDay.fold(Duration.ZERO) { acc, it ->
                acc + it.duration.coerceAtMost(SingleReviewDurationLimit)
            },
            newCards = ofDay.count { first[SrsCardKey(it.key, it.practiceType)] == it.timestamp }
        )
    }

    private fun firstReviewTimes(reviews: List<ReviewHistoryItem>): Map<SrsCardKey, Instant> {
        val result = HashMap<SrsCardKey, Instant>()
        reviews.forEach {
            val key = SrsCardKey(it.key, it.practiceType)
            val current = result[key]
            if (current == null || it.timestamp < current) result[key] = it.timestamp
        }
        return result
    }

    enum class CardStage { Learning, Review }

    /**
     * The stage each review was made in, replaying the scheduler's transitions per card: new cards
     * and cards after a lapse are learning until a Good or Easy; an Easy on a new card goes
     * straight to review.
     */
    fun reviewStages(reviews: List<ReviewHistoryItem>): Map<ReviewHistoryItem, CardStage> {
        val result = HashMap<ReviewHistoryItem, CardStage>()
        reviews.groupBy { SrsCardKey(it.key, it.practiceType) }.values.forEach { card ->
            var stage: CardStage? = null // null: new
            card.sortedBy { it.timestamp }.forEach { review ->
                val before = stage ?: CardStage.Learning
                result[review] = before
                stage = when (stage) {
                    null -> if (review.grade >= 4) CardStage.Review else CardStage.Learning
                    CardStage.Learning -> if (review.grade >= 3) CardStage.Review else CardStage.Learning
                    CardStage.Review -> if (review.grade <= 1) CardStage.Learning else CardStage.Review
                }
            }
        }
        return result
    }

    data class Rate(val reviews: Int, val passes: Int) {
        val value: Float? get() = if (reviews == 0) null else passes.toFloat() / reviews
    }

    enum class Window { Week, Month, AllTime }

    data class TypePassRates(
        val practiceType: Long,
        /** Window to (learning, review). */
        val rates: Map<Window, Pair<Rate, Rate>>
    )

    fun passRates(
        reviews: List<ReviewHistoryItem>,
        today: LocalDate,
        dayStart: LocalTime,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<TypePassRates> {
        val stages = reviewStages(reviews)
        return reviews.groupBy { it.practiceType }.toSortedMap().map { (type, items) ->
            val rates = Window.entries.associateWith { window ->
                val earliest = when (window) {
                    Window.Week -> today.minus(6, DateTimeUnit.DAY)
                    Window.Month -> today.minus(29, DateTimeUnit.DAY)
                    Window.AllTime -> null
                }
                val inWindow = items.filter {
                    earliest == null || it.timestamp.toStudyDate(dayStart, timeZone) >= earliest
                }
                fun rate(stage: CardStage): Rate {
                    val list = inWindow.filter { stages[it] == stage }
                    return Rate(list.size, list.count { isPass(it.grade) })
                }
                rate(CardStage.Learning) to rate(CardStage.Review)
            }
            TypePassRates(type, rates)
        }
    }

    data class Forecast(
        val practiceType: Long,
        val overdue: Int,
        /** [ForecastDays] counts, index 0 being today (due today and not overdue). */
        val perDay: List<Int>
    )

    /** Cards whose next review time has passed count as overdue, the rest by study day. */
    fun forecast(
        cards: Map<SrsCardKey, SrsCard>,
        today: LocalDate,
        dayStart: LocalTime,
        now: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<Forecast> {
        return cards.entries.groupBy { it.key.practiceType }.toSortedMap().map { (type, entries) ->
            var overdue = 0
            val perDay = IntArray(ForecastDays)
            entries.forEach { (_, card) ->
                val expected = card.expectedReview ?: return@forEach
                val date = expected.toStudyDate(dayStart, timeZone)
                val offset = today.daysUntil(date)
                when {
                    expected < now -> overdue++
                    offset < ForecastDays -> perDay[offset]++
                }
            }
            Forecast(type, overdue, perDay.toList())
        }
    }

    private fun LocalDate.daysUntil(other: LocalDate): Int = this.until(other, DateTimeUnit.DAY)

    enum class TimeSource { AnswerLog, ReviewDuration, Mixed }

    data class AnswerTime(
        val practiceType: Long,
        val median: Duration,
        val p90: Duration,
        val samples: Int,
        val source: TimeSource
    )

    /**
     * Per review: the sum of its logged part times where there are any, else the review's own
     * duration. [reviews] and [answers] should already be limited to the period wanted.
     */
    fun answerTimes(
        reviews: List<ReviewHistoryItem>,
        answers: List<ReviewAnswerRow>
    ): List<AnswerTime> {
        val answerMs = answers
            .filter { it.answerMs != null }
            .groupBy { Triple(it.timestamp, it.key, it.practiceType) }
            .mapValues { (_, rows) -> rows.sumOf { it.answerMs!! } }

        return reviews.groupBy { it.practiceType }.toSortedMap().map { (type, items) ->
            var fromLog = 0
            val times = items.map {
                val logged = answerMs[Triple(it.timestamp.toEpochMilliseconds(), it.key, it.practiceType)]
                if (logged != null) fromLog++
                logged?.let { ms -> ms.milliseconds } ?: it.duration
            }.sorted()
            AnswerTime(
                practiceType = type,
                median = percentile(times, 50),
                p90 = percentile(times, 90),
                samples = times.size,
                source = when (fromLog) {
                    times.size -> TimeSource.AnswerLog
                    0 -> TimeSource.ReviewDuration
                    else -> TimeSource.Mixed
                }
            )
        }
    }

    /** Nearest-rank percentile of a sorted list; zero for an empty one. */
    fun percentile(sorted: List<Duration>, percent: Int): Duration {
        if (sorted.isEmpty()) return Duration.ZERO
        val rank = ceil(percent / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    data class Leech(val key: SrsCardKey, val lapses: Int, val agains30Days: Int)

    fun leeches(
        cards: Map<SrsCardKey, SrsCard>,
        reviews: List<ReviewHistoryItem>,
        now: Instant
    ): List<Leech> {
        val since = now - 30.days
        val agains = reviews
            .filter { it.timestamp >= since && !isPass(it.grade) }
            .groupingBy { SrsCardKey(it.key, it.practiceType) }
            .eachCount()
        return cards.mapNotNull { (key, card) ->
            val lapses = card.fsrsCard.lapses
            val recent = agains[key] ?: 0
            if (lapses >= LeechLapses || recent >= LeechAgainsIn30Days) Leech(key, lapses, recent)
            else null
        }.sortedWith(compareByDescending<Leech> { it.lapses }.thenByDescending { it.agains30Days })
    }

    data class LetterCounts(val kana: Int, val kanji: Int)

    /** Unique letters reviewed, kana and kanji apart. */
    fun letterCounts(reviews: List<ReviewHistoryItem>): LetterCounts {
        val letters = reviews
            .filter { it.practiceType == SrsPracticeType.LetterWriting.value || it.practiceType == SrsPracticeType.LetterReading.value }
            .map { it.key }
            .toSet()
        val (kana, kanji) = letters.partition { isKanaLetter(it) }
        return LetterCounts(kana.size, kanji.size)
    }

}
