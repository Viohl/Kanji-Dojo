package ua.syt0r.kanji.core.user_data.preferences

/** The "Daily review target" setting: informational, never limits or forces reviews. */
object DailyReviewTarget {
    const val Default = 100
    const val Min = 10
    const val Max = 500
    const val Step = 10

    val Range: IntRange = Min..Max

    fun normalise(value: Int): Int = value.coerceIn(Range)

    /** Fraction for a progress bar, capped at 1 */
    fun progress(reviews: Int, target: Int): Float {
        if (target <= 0) return 0f
        return (reviews.toFloat() / target).coerceIn(0f, 1f)
    }
}

suspend fun PreferencesContract.AppPreferences.getDailyReviewTarget(): Int {
    return DailyReviewTarget.normalise(dailyReviewTarget.get())
}
