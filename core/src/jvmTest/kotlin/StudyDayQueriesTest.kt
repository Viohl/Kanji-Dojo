import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import ua.syt0r.kanji.core.time.StudyDay
import ua.syt0r.kanji.core.user_data.db.UserDataDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

/** The streak query does its own date maths in SQL; it must agree with `StudyDay.kt`. */
class StudyDayQueriesTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also {
        UserDataDatabase.Schema.create(it)
    }
    private val queries = UserDataDatabase(driver).userDataQueries

    private val day = LocalDate(2026, 3, 10)
    private val dayStartMillis = StudyDay.DefaultDayStart.toMillisecondOfDay().toLong()

    private fun LocalDate.millisAt(hour: Int, minute: Int): Long =
        atTime(hour, minute).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

    private fun addReview(timestamp: Long) {
        queries.upsertReview("日", 0, timestamp, 1000, 3, 0, 1, "single")
    }

    private fun streaks(offsetMillis: Long = dayStartMillis) = queries
        .getReviewStreaks(offsetMillis)
        .executeAsList()
        .map { "${it.start_date}..${it.end_date}:${it.sequence_length}" }

    private fun LocalDate.previous() = minus(1, DateTimeUnit.DAY)
    private fun LocalDate.next() = plus(1, DateTimeUnit.DAY)

    @Test
    fun reviewBeforeDayStartCountsTowardsThePreviousDay() {
        addReview(day.millisAt(3, 59))
        assertEquals(listOf("${day.previous()}..${day.previous()}:1"), streaks())
    }

    @Test
    fun reviewAtDayStartCountsTowardsTheNewDay() {
        addReview(day.millisAt(4, 0))
        assertEquals(listOf("$day..$day:1"), streaks())
    }

    @Test
    fun afterMidnightKeepsTheStreakGoing() {
        addReview(day.previous().millisAt(20, 0))
        addReview(day.next().millisAt(1, 0)) // Still the study day of `day`
        assertEquals(listOf("${day.previous()}..$day:2"), streaks())
    }

    @Test
    fun bothSidesOfTheNightAreTheSameDay() {
        addReview(day.millisAt(23, 0))
        addReview(day.next().millisAt(3, 0))
        assertEquals(listOf("$day..$day:1"), streaks())
    }

    @Test
    fun zeroOffsetMeansCalendarDays() {
        addReview(day.millisAt(0, 0))
        assertEquals(listOf("$day..$day:1"), streaks(LocalTime(0, 0).toMillisecondOfDay().toLong()))
    }

    @Test
    fun reviewAtExactlyTheStartOfAPeriodIsIncluded() {
        val start = day.millisAt(4, 0)
        addReview(start)
        addReview(day.next().millisAt(4, 0))
        assertEquals(
            listOf(start),
            queries.getReviewHistory(start, day.next().millisAt(4, 0)).executeAsList().map { it.timestamp }
        )
    }

}
