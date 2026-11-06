package ua.syt0r.kanji.core.sentences

import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** The "New sentences per day" setting: 0 to 30, five by default. */
object SentenceNewPerDay {
    const val Default = 5
    const val Min = 0
    const val Max = 30

    val Range: IntRange = Min..Max

    fun normalise(value: Int): Int = value.coerceIn(Range)
}

suspend fun PreferencesContract.AppPreferences.getSentenceNewPerDay(): Int {
    return SentenceNewPerDay.normalise(sentenceNewPerDay.get())
}
