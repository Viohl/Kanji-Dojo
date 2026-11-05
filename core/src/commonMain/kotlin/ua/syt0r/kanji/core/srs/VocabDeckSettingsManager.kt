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
    /** Whether the meaning quiz shows the word with furigana. */
    val meaningQuizFurigana: Boolean = false
)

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
