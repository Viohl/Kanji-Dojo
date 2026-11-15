package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.japanese.OnReadingDisplay
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** The [OnReadingDisplay] of a card's word, going by the "On readings in katakana" setting. */
fun interface OnReadingDisplayLoader {

    suspend fun load(word: FuriganaString): OnReadingDisplay

    companion object {
        val AsStored = OnReadingDisplayLoader { OnReadingDisplay.AsStored }
    }

}

class DefaultOnReadingDisplayLoader(
    private val appDataRepository: AppDataRepository,
    private val practicePreferences: PreferencesContract.PracticePreferences
) : OnReadingDisplayLoader {

    override suspend fun load(word: FuriganaString): OnReadingDisplay {
        if (!practicePreferences.onReadingsInKatakana.get()) return OnReadingDisplay.AsStored
        return OnReadingDisplay(word, appDataRepository.getReadingOrigins(word))
    }

}
