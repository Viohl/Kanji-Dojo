package ua.syt0r.kanji.presentation.screen.main.screen.practice_vocab.use_case

import ua.syt0r.kanji.core.app_data.AppDataRepository
import ua.syt0r.kanji.core.app_data.data.FuriganaString
import ua.syt0r.kanji.core.japanese.ReadingOrigin
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/**
 * Whether each part of a word is read with an on or a kun reading, for saying so while the part is
 * being asked, going by the "Say which kind of reading is asked" setting. Empty when it is off.
 */
fun interface ReadingKindsLoader {

    suspend fun load(word: FuriganaString): List<ReadingOrigin?>

    companion object {
        val Off = ReadingKindsLoader { emptyList() }
    }

}

class DefaultReadingKindsLoader(
    private val appDataRepository: AppDataRepository,
    private val practicePreferences: PreferencesContract.PracticePreferences
) : ReadingKindsLoader {

    override suspend fun load(word: FuriganaString): List<ReadingOrigin?> {
        if (!practicePreferences.showAskedReadingKind.get()) return emptyList()
        return appDataRepository.getReadingOrigins(word)
    }

}
