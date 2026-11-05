package ua.syt0r.kanji.core.srs.use_case

import kotlinx.datetime.Instant
import ua.syt0r.kanji.core.srs.SrsItemStatus
import ua.syt0r.kanji.core.time.TimeUtils
import ua.syt0r.kanji.core.time.getDayStart
import ua.syt0r.kanji.core.time.toStudyDate
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

interface GetSrsStatusUseCase {
    suspend operator fun invoke(expectedReviewTime: Instant?): SrsItemStatus
}

class DefaultGetSrsStatusUseCase(
    private val timeUtils: TimeUtils,
    private val appPreferences: PreferencesContract.AppPreferences
) : GetSrsStatusUseCase {

    override suspend fun invoke(expectedReviewTime: Instant?): SrsItemStatus {
        if (expectedReviewTime == null) return SrsItemStatus.New

        val dayStart = appPreferences.getDayStart()
        val currentDate = timeUtils.now().toStudyDate(dayStart)
        val expectedReviewDate = expectedReviewTime.toStudyDate(dayStart)
        return when {
            expectedReviewDate > currentDate -> SrsItemStatus.Done
            else -> SrsItemStatus.Review
        }
    }

}
