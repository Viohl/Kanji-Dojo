package ua.syt0r.kanji.core.time

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime

interface TimeUtils {
    /** Wall-clock time. For which day a review belongs to, use `toStudyDate` from `StudyDay.kt`. */
    fun getCurrentTime(): LocalDateTime
    fun now(): Instant
}