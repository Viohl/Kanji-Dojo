import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import ua.syt0r.kanji.core.time.StudyDay
import ua.syt0r.kanji.core.time.studyDayStartInstant
import ua.syt0r.kanji.core.time.toStudyDate
import kotlin.test.Test
import kotlin.test.assertEquals

class StudyDayTest {

    private val auckland = TimeZone.of("Pacific/Auckland")
    private val dayStart = StudyDay.DefaultDayStart

    private fun studyDateOf(dateTime: LocalDateTime, zone: TimeZone = auckland) =
        dateTime.toInstant(zone).toStudyDate(dayStart, zone)

    @Test
    fun defaultIsFourInTheMorning() {
        assertEquals(LocalTime(4, 0), StudyDay.DefaultDayStart)
    }

    @Test
    fun oneMinuteBeforeDayStartBelongsToThePreviousDay() {
        assertEquals(LocalDate(2026, 3, 9), studyDateOf(LocalDateTime(2026, 3, 10, 3, 59)))
    }

    @Test
    fun dayStartBelongsToTheNewDay() {
        assertEquals(LocalDate(2026, 3, 10), studyDateOf(LocalDateTime(2026, 3, 10, 4, 0)))
    }

    @Test
    fun midnightBelongsToThePreviousDay() {
        assertEquals(LocalDate(2026, 3, 9), studyDateOf(LocalDateTime(2026, 3, 10, 0, 0)))
    }

    @Test
    fun crossesMonthAndYearBoundaries() {
        assertEquals(LocalDate(2025, 12, 31), studyDateOf(LocalDateTime(2026, 1, 1, 1, 30)))
    }

    @Test
    fun dayStartOfMidnightMeansCalendarDays() {
        val midnight = LocalTime(0, 0)
        val instant = LocalDateTime(2026, 3, 10, 0, 0).toInstant(auckland)
        assertEquals(LocalDate(2026, 3, 10), instant.toStudyDate(midnight, auckland))
    }

    @Test
    fun studyDayStartInstantIsTheFirstMomentOfTheDay() {
        val date = LocalDate(2026, 3, 10)
        val start = date.studyDayStartInstant(dayStart, auckland)
        assertEquals(LocalDateTime(2026, 3, 10, 4, 0).toInstant(auckland), start)
        assertEquals(date, start.toStudyDate(dayStart, auckland))
    }

    @Test
    fun followsLocalTimeWhenTheClocksGoForward() {
        // New Zealand: 2026-09-27 02:00 jumps to 03:00, so 04:00 is only 3 hours after midnight
        assertEquals(LocalDate(2026, 9, 26), studyDateOf(LocalDateTime(2026, 9, 27, 3, 59)))
        assertEquals(LocalDate(2026, 9, 27), studyDateOf(LocalDateTime(2026, 9, 27, 4, 0)))
    }

    @Test
    fun followsLocalTimeWhenTheClocksGoBack() {
        // New Zealand: 2026-04-05 03:00 falls back to 02:00, so 04:00 is 5 hours after midnight
        assertEquals(LocalDate(2026, 4, 4), studyDateOf(LocalDateTime(2026, 4, 5, 3, 59)))
        assertEquals(LocalDate(2026, 4, 5), studyDateOf(LocalDateTime(2026, 4, 5, 4, 0)))
    }

    @Test
    fun savedTimesOutsideTheRangeAreBroughtIntoIt() {
        assertEquals(LocalTime(6, 0), StudyDay.normaliseDayStart(LocalTime(9, 30)))
        assertEquals(LocalTime(3, 0), StudyDay.normaliseDayStart(LocalTime(3, 45)))
        assertEquals(LocalTime(0, 0), StudyDay.normaliseDayStart(LocalTime(0, 0)))
    }

}
