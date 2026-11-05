package ua.syt0r.kanji.core.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ua.syt0r.kanji.core.logger.Logger
import java.util.Locale

/** Android's built-in [TextToSpeech], set to Japanese, preferring an offline voice. */
class AndroidJapaneseSpeech(
    context: Context
) : JapaneseSpeech {

    private val appContext = context.applicationContext
    private val _isAvailable = MutableStateFlow(false)
    override val isAvailable: StateFlow<Boolean> = _isAvailable

    private var engine: TextToSpeech? = null
    private var generation = 0

    init {
        refresh()
    }

    @Synchronized
    override fun refresh() {
        // Nothing to find out when there's already a working voice
        if (_isAvailable.value) return

        val current = ++generation
        engine?.shutdown()
        engine = null
        _isAvailable.value = false

        var created: TextToSpeech? = null
        created = TextToSpeech(appContext) { status ->
            synchronized(this) {
                val tts = created
                // A newer engine has been made since
                if (current != generation || tts == null) {
                    tts?.shutdown()
                    return@synchronized
                }
                if (status != TextToSpeech.SUCCESS || !prepareJapanese(tts)) {
                    tts.shutdown()
                    return@synchronized
                }
                engine = tts
                _isAvailable.value = true
            }
        }
    }

    @Synchronized
    override fun speak(text: String) {
        if (text.isBlank()) return
        engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kanji-dojo-speech")
    }

    private fun prepareJapanese(tts: TextToSpeech): Boolean {
        val availability = tts.isLanguageAvailable(Locale.JAPAN)
        if (availability < TextToSpeech.LANG_AVAILABLE) return false

        val languageResult = tts.setLanguage(Locale.JAPAN)
        if (languageResult < TextToSpeech.LANG_AVAILABLE) return false

        // An offline voice is used when the engine has one; otherwise the engine's own choice
        runCatching {
            tts.voices.orEmpty()
                .filter { it.locale.language == Locale.JAPAN.language }
                .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
                .firstOrNull { !it.isNetworkConnectionRequired }
                ?.let { tts.voice = it }
        }.onFailure { Logger.e("Can't choose an offline Japanese voice: ${it.message}") }

        return true
    }

}
