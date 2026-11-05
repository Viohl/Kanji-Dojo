package ua.syt0r.kanji.core.tts

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.user_data.preferences.PreferencesContract
import java.util.Locale
import kotlin.coroutines.resume

data class SpeechEngineInfo(val packageName: String, val label: String)

data class SpeechVoiceInfo(val name: String)

data class SpeechSettingsState(
    /** Every installed engine. */
    val engines: List<SpeechEngineInfo> = emptyList(),
    /** The engine picked in settings, or null for "Automatic". */
    val chosenEngine: String? = null,
    /** The engine in use. With "Automatic" this is whichever one was found, if any. */
    val activeEngine: String? = null,
    val canSpeakJapanese: Boolean = false,
    /** Japanese voices of the active engine. */
    val voices: List<SpeechVoiceInfo> = emptyList(),
    /** The voice picked in settings, or null for the engine's own default. */
    val chosenVoice: String? = null
)

/**
 * Android's [TextToSpeech], set to Japanese. The engine is the one picked in settings; with
 * "Automatic" it is the system default if that speaks Japanese, otherwise the first installed
 * engine that does.
 */
class AndroidJapaneseSpeech(
    context: Context,
    private val appPreferences: PreferencesContract.AppPreferences
) : JapaneseSpeech {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isAvailable = MutableStateFlow(false)
    override val isAvailable: StateFlow<Boolean> = _isAvailable

    private val _state = MutableStateFlow(SpeechSettingsState())
    val state: StateFlow<SpeechSettingsState> = _state

    @Volatile
    private var tts: TextToSpeech? = null
    private var job: Job? = null

    /** What the current [tts] was made from; if unchanged and working, there is nothing to redo. */
    private var lastRequest: Request? = null

    /** Which engine "Automatic" settled on, valid while the installed engines stay the same. */
    private var automaticChoice: AutomaticChoice? = null

    private data class Request(val engine: String?, val voice: String?, val engineKey: String?)
    private data class AutomaticChoice(val engineKey: String, val packageName: String)

    init {
        reload(force = false)
    }

    override fun refresh() = reload(force = false)

    fun setEngine(packageName: String?) {
        launchChange {
            appPreferences.speechEngine.set(packageName)
            // Voice names belong to one engine
            appPreferences.speechVoice.set(null)
        }
    }

    fun setVoice(name: String?) {
        launchChange { appPreferences.speechVoice.set(name) }
    }

    override fun speak(text: String) {
        if (text.isBlank() || !_isAvailable.value) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kanji-dojo-speech")
    }

    private fun launchChange(change: suspend () -> Unit) {
        // Cancelling the running check first, so it can't publish a result for the old choice
        job?.cancel()
        job = scope.launch {
            change()
            check(force = true)
        }
    }

    private fun reload(force: Boolean) {
        job?.cancel()
        job = scope.launch { check(force) }
    }

    private suspend fun check(force: Boolean) {
        val chosenEngine = appPreferences.speechEngine.get()
        val chosenVoice = appPreferences.speechVoice.get()

        val live = tts
        val liveKey = live?.let(::engineKey)
        val request = Request(chosenEngine, chosenVoice, liveKey)
        if (!force && _isAvailable.value && request == lastRequest) return

        var adopted: TextToSpeech? = null
        var adoptedName: String? = null
        var fallback: TextToSpeech? = null
        var published = false

        try {
            val queue = ArrayDeque<String?>()
            if (chosenEngine != null) {
                queue.add(chosenEngine)
            } else {
                automaticChoice?.takeIf { it.engineKey == liveKey }?.let { queue.add(it.packageName) }
                queue.add(null)
                queue.addAll(installedEnginePackages())
            }
            val tried = mutableSetOf<String>()

            while (queue.isNotEmpty() && adopted == null) {
                val requested = queue.removeFirst()
                if (requested != null && requested in tried) continue
                val candidate = open(requested) ?: continue
                val name = requested ?: runCatching { candidate.defaultEngine }.getOrNull()
                if (name != null && !tried.add(name)) {
                    candidate.shutdown()
                    continue
                }

                if (canSpeakJapanese(candidate)) {
                    adopted = candidate
                    adoptedName = name
                    break
                }

                if (fallback == null) fallback = candidate else candidate.shutdown()
            }

            if (adopted != null && adopted !== fallback) fallback?.shutdown()
            if (adopted == null && fallback == null) {
                // The chosen engine can't even start (uninstalled?), but the list is still needed
                fallback = open(null)
            }

            val current = adopted ?: fallback
            val voices = adopted?.let { japaneseVoices(it) }.orEmpty()
            val voiceApplied = adopted?.let { applyVoice(it, chosenVoice) }
            val key = current?.let(::engineKey)

            if (chosenEngine == null && adopted != null && adoptedName != null && key != null) {
                automaticChoice = AutomaticChoice(key, adoptedName)
            }

            val old = tts
            tts = current
            published = true
            if (old != null && old !== current) old.shutdown()
            lastRequest = Request(chosenEngine, chosenVoice, key)

            _isAvailable.value = adopted != null
            _state.value = SpeechSettingsState(
                engines = current?.let(::installedEngines).orEmpty(),
                chosenEngine = chosenEngine,
                activeEngine = if (adopted != null) adoptedName else chosenEngine,
                canSpeakJapanese = adopted != null,
                voices = voices,
                chosenVoice = voiceApplied
            )
        } finally {
            // Cancelled or failed part-way: nothing opened here may stay running
            if (!published) {
                adopted?.shutdown()
                if (fallback !== adopted) fallback?.shutdown()
            }
        }
    }

    /** Null [packageName] is the system default engine. Null result means it didn't start. */
    private suspend fun open(packageName: String?): TextToSpeech? =
        suspendCancellableCoroutine { continuation ->
            var created: TextToSpeech? = null
            var failedEarly = false
            val listener = TextToSpeech.OnInitListener { status ->
                val instance = created
                // Android quietly uses the system default when the requested engine isn't installed
                val isRequested = packageName == null || packageName in installedEnginePackages()
                if (status == TextToSpeech.SUCCESS && instance != null && isRequested) {
                    continuation.resume(instance) { instance.shutdown() }
                } else {
                    instance?.shutdown()
                    failedEarly = instance == null
                    if (continuation.isActive) continuation.resume(null)
                }
            }
            val instance = when (packageName) {
                null -> TextToSpeech(appContext, listener)
                else -> TextToSpeech(appContext, listener, packageName)
            }
            created = instance
            // The failure came before the constructor returned
            if (failedEarly) instance.shutdown()
            continuation.invokeOnCancellation { instance.shutdown() }
        }

    /** Works without an open engine, so a broken system default doesn't hide the others. */
    private fun installedEnginePackages(): List<String> = runCatching {
        appContext.packageManager
            .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
            .mapNotNull { it.serviceInfo?.packageName }
            .distinct()
    }.getOrElse { emptyList() }

    private fun canSpeakJapanese(tts: TextToSpeech): Boolean = runCatching {
        tts.isLanguageAvailable(Locale.JAPAN) >= TextToSpeech.LANG_AVAILABLE &&
                tts.setLanguage(Locale.JAPAN) >= TextToSpeech.LANG_AVAILABLE
    }.getOrElse {
        Logger.e("Can't check Japanese in speech engine: ${it.message}")
        false
    }

    private fun japaneseVoices(tts: TextToSpeech): List<SpeechVoiceInfo> = runCatching {
        usableJapaneseVoices(tts).map { SpeechVoiceInfo(it.name) }.sortedBy { it.name }
    }.getOrElse {
        Logger.e("Can't list Japanese voices: ${it.message}")
        emptyList()
    }

    private fun usableJapaneseVoices(tts: TextToSpeech): List<Voice> = tts.voices.orEmpty()
        .filter { it.locale.language == Locale.JAPAN.language }
        .filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }

    /** Returns the name of the picked voice if it was found, otherwise null (engine default). */
    private fun applyVoice(tts: TextToSpeech, chosenVoice: String?): String? = runCatching {
        val japanese = usableJapaneseVoices(tts)
        val picked = chosenVoice?.let { name -> japanese.firstOrNull { it.name == name } }
        when {
            picked != null -> {
                tts.voice = picked
                picked.name
            }

            else -> {
                // The engine's default, unless it needs the network and an offline voice exists
                if (tts.voice?.isNetworkConnectionRequired == true) {
                    japanese.firstOrNull { !it.isNetworkConnectionRequired }?.let { tts.voice = it }
                }
                null
            }
        }
    }.getOrElse {
        Logger.e("Can't choose a Japanese voice: ${it.message}")
        null
    }

    private fun installedEngines(tts: TextToSpeech): List<SpeechEngineInfo> = runCatching {
        tts.engines.map { SpeechEngineInfo(it.name, it.label ?: it.name) }.sortedBy { it.label }
    }.getOrElse { emptyList() }

    /** Changes when an engine is installed or removed, or the system default engine changes. */
    private fun engineKey(tts: TextToSpeech): String? = runCatching {
        tts.engines.map { it.name }.sorted().joinToString(",") + "|" + tts.defaultEngine
    }.getOrNull()

}
