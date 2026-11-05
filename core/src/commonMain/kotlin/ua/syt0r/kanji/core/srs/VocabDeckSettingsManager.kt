package ua.syt0r.kanji.core.srs

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract

/** How one vocab deck is practised. A deck with no saved settings has the defaults. */
@Serializable
data class VocabDeckSettings(
    /** Whether the deck is practised with the meaning quiz. Off until switched on. */
    val meaningQuizEnabled: Boolean = false,
    /** Whether the meaning quiz shows the word with furigana. */
    val meaningQuizFurigana: Boolean = false,
    /** Whether the deck is practised with the reverse quiz. Off until switched on. */
    val reverseQuizEnabled: Boolean = false,
    /** New words only enter a session once the kanji in them are known. */
    val unlockByKanji: Boolean = false,
    /** With [unlockByKanji]: kanji that are in none of my letter decks hold words back too. */
    val unlockIncludeUnlistedKanji: Boolean = false
) {

    /** The three original modes are always on; the quizzes are a choice. */
    fun isEnabled(practiceType: VocabPracticeType): Boolean = when (practiceType) {
        VocabPracticeType.MeaningQuiz -> meaningQuizEnabled
        VocabPracticeType.ReverseQuiz -> reverseQuizEnabled
        else -> true
    }

}

interface VocabDeckSettingsManager {

    val changesFlow: SharedFlow<Unit>

    suspend fun getAll(): Map<Long, VocabDeckSettings>
    suspend fun get(deckId: Long): VocabDeckSettings
    suspend fun update(deckId: Long, settings: VocabDeckSettings)

}

class DefaultVocabDeckSettingsManager(
    private val appPreferences: PreferencesContract.AppPreferences
) : VocabDeckSettingsManager {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private val _changesFlow = MutableSharedFlow<Unit>()
    override val changesFlow: SharedFlow<Unit> = _changesFlow

    override suspend fun getAll(): Map<Long, VocabDeckSettings> {
        val saved = appPreferences.vocabDeckSettingsJson.get()
        if (saved.isEmpty()) return emptyMap()
        return json.runCatching { decodeFromString<Map<Long, VocabDeckSettings>>(saved) }
            .getOrNull()
            ?: emptyMap()
    }

    override suspend fun get(deckId: Long): VocabDeckSettings = getAll()[deckId] ?: VocabDeckSettings()

    override suspend fun update(deckId: Long, settings: VocabDeckSettings) {
        val all = getAll() + (deckId to settings)
        appPreferences.vocabDeckSettingsJson.set(json.encodeToString(all))
        _changesFlow.emit(Unit)
    }

}
