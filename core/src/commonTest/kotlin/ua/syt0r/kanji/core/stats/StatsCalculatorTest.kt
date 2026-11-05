package ua.syt0r.kanji.core.stats

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import ua.syt0r.kanji.core.user_data.database.ReviewAnswerRow
import ua.syt0r.kanji.core.user_data.database.ReviewHistoryItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class StatsCalculatorTest {

    private val utc = TimeZone.UTC
    private val dayStart = LocalTime(4, 0)

    private fun review(key: String, type: Long, time: String, grade: Int, durationSec: Int = 5) =
        ReviewHistoryItem(key, type, Instant.parse(time), durationSec.seconds, grade, 0, 1)

    @Test
    fun dayReportCountsPassesNewCardsAndRespectsDayStart() {
        val reviews = listOf(
            review("a", 0, "2026-11-01T10:00:00Z", 1),
            review("a", 0, "2026-11-01T10:05:00Z", 2),   // Hard is a pass
            review("a", 0, "2026-11-02T02:00:00Z", 3),   // before 04:00: still 1 Nov
            review("b", 0, "2026-11-01T11:00:00Z", 4),
            review("a", 0, "2026-11-02T10:00:00Z", 3),
        )
        val day = StatsCalculator.dayReport(reviews, LocalDate(2026, 11, 1), dayStart, utc)
        assertEquals(5 - 1, day.reviews)
        assertEquals(3, day.passes)
        assertEquals(2, day.newCards)
        assertEquals(20.seconds, day.timeSpent)
    }

    @Test
    fun stagesFollowTheScheduler() {
        val r = listOf(
            review("a", 0, "2026-11-01T10:00:00Z", 1),  // new -> learning
            review("a", 0, "2026-11-01T10:01:00Z", 3),  // learning -> review
            review("a", 0, "2026-11-05T10:00:00Z", 1),  // review -> relearning
            review("a", 0, "2026-11-05T10:05:00Z", 3),  // relearning -> review
            review("a", 0, "2026-11-09T10:00:00Z", 3),
        )
        val stages = StatsCalculator.reviewStages(r)
        assertEquals(
            listOf(
                StatsCalculator.CardStage.Learning, StatsCalculator.CardStage.Learning,
                StatsCalculator.CardStage.Review, StatsCalculator.CardStage.Learning,
                StatsCalculator.CardStage.Review
            ),
            r.map { stages.getValue(it) }
        )
    }

    @Test
    fun nearestRankPercentiles() {
        val sorted = (1..10).map { it.seconds }
        assertEquals(5.seconds, StatsCalculator.percentile(sorted, 50))
        assertEquals(9.seconds, StatsCalculator.percentile(sorted, 90))
    }

    @Test
    fun answerTimeUsesLogWhereItExists() {
        val r1 = review("a", 11, "2026-11-01T10:00:00Z", 3, durationSec = 30)
        val r2 = review("b", 11, "2026-11-01T10:01:00Z", 3, durationSec = 10)
        val answers = listOf(
            ReviewAnswerRow(r1.timestamp.toEpochMilliseconds(), "a", 11, null, null, null, 2000, 0, "pick"),
            ReviewAnswerRow(r1.timestamp.toEpochMilliseconds(), "a", 11, null, null, null, 1000, 1, "pick"),
        )
        val result = StatsCalculator.answerTimes(listOf(r1, r2), answers).single()
        assertEquals(StatsCalculator.TimeSource.Mixed, result.source)
        assertEquals(3000.milliseconds, result.median) // sorted [3 s, 10 s], rank 1
    }

    @Test
    fun kanaAndKanjiAreCountedApart() {
        val r = listOf(
            review("あ", 0, "2026-11-01T10:00:00Z", 3),
            review("ア", 1, "2026-11-01T10:00:00Z", 3),
            review("味", 0, "2026-11-01T10:00:00Z", 3),
            review("味", 1, "2026-11-01T10:01:00Z", 3),
            review("1588120", 10, "2026-11-01T10:00:00Z", 3),
        )
        assertEquals(StatsCalculator.LetterCounts(kana = 2, kanji = 1), StatsCalculator.letterCounts(r))
    }
}
