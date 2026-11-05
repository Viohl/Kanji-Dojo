package ua.syt0r.kanji.core.tts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Speaks Japanese text with the device's own speech engine. Separate from [KanaTtsManager], which
 * plays recorded clips for single kana.
 */
interface JapaneseSpeech {

    /** Whether a Japanese voice is installed. Play buttons are hidden while it isn't. */
    val isAvailable: StateFlow<Boolean>

    /** Stops whatever is being spoken and speaks [text] instead. */
    fun speak(text: String)

    /** Checks again for a Japanese voice, such as after one was installed. */
    fun refresh()

}

/** For platforms without a speech engine. */
object NoOpJapaneseSpeech : JapaneseSpeech {
    override val isAvailable: StateFlow<Boolean> = MutableStateFlow(false)
    override fun speak(text: String) = Unit
    override fun refresh() = Unit
}

/** What to say for a kanji reading from the dictionary, such as `た.べる` or `-ショク`. */
fun String.toSpokenReading(): String = filterNot { it == '.' || it == '-' || it == '‐' }
