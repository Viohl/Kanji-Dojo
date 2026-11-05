package ua.syt0r.kanji.core.time

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/**
 * The one rule for which day a review belongs to: a study day runs from the "Day starts at" time
 * until the same time the next morning, so a review at 01:00 counts towards the previous date.
 * Use these rather than taking `.date` of a local time. The streak query in `UserData.sq` applies
 * the same rule in SQL.
 */
object StudyDay {
    val DayStartHours: IntRange = 0..6
    val DefaultDayStart: LocalTime = LocalTime(4, 0)

    /**
     * Whole hours from [DayStartHours] only. An older version allowed any time, so a value saved
     * back then is brought into range here.
     */
    fun normaliseDayStart(time: LocalTime): LocalTime {
        return LocalTime(time.hour.coerceIn(DayStartHours), 0)
    }
}

suspend fun PreferencesContract.AppPreferences.getDayStart(): LocalTime {
    return StudyDay.normaliseDayStart(dailyResetTime.get())
}

fun LocalDateTime.toStudyDate(dayStart: LocalTime): LocalDate {
    return if (time < dayStart) date.minus(1, DateTimeUnit.DAY) else date
}

fun Instant.toStudyDate(
    dayStart: LocalTime,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): LocalDate {
    return toLocalDateTime(timeZone).toStudyDate(dayStart)
}

/** The moment this study day begins. Add a day to the date for its end. */
fun LocalDate.studyDayStartInstant(
    dayStart: LocalTime,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): Instant {
    return atTime(dayStart).toInstant(timeZone)
}

/** When the next study day begins after [now]: the moment a day-dependent display goes stale. */
fun nextStudyDayStart(
    now: Instant,
    dayStart: LocalTime,
    timeZone: TimeZone = TimeZone.currentSystemDefault()
): Instant {
    val today = now.toStudyDate(dayStart, timeZone)
    return today.plus(1, DateTimeUnit.DAY).studyDayStartInstant(dayStart, timeZone)
}
