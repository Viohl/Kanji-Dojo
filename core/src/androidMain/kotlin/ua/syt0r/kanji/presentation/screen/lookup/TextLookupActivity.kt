package ua.syt0r.kanji.presentation.screen.lookup

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import ua.syt0r.kanji.core.japanese.analysis.TextLookupResolver
import ua.syt0r.kanji.core.japanese.analysis.TextLookupTarget
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.core.theme_manager.ThemeManager
import ua.syt0r.kanji.presentation.common.resources.string.getStrings
import ua.syt0r.kanji.presentation.common.ui.Orientation

/**
 * Opens Japanese text selected in another app (the text selection menu, PROCESS_TEXT) or shared
 * to the app (the share sheet, SEND): a word's info screen, a kanji's, or the analysis screen.
 *
 * It is declared with its own task affinity and kept out of recents, so it never joins the main
 * window's task and a practice session there is left alone; back from its first screen finishes
 * it, returning to the app it was opened from. PROCESS_TEXT lets the caller take replacement text
 * back: this never returns any, so the caller's text stays as it is.
 */
class TextLookupActivity : AppCompatActivity() {

    private val resolver by inject<TextLookupResolver>()
    private val themeManager by inject<ThemeManager>()
    private val notesManager by inject<NotesManager>()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Never any replacement text for the caller
        setResult(RESULT_CANCELED)
        enableEdgeToEdge()
        themeManager.invalidate()

        val text = intent.lookupText()
        lifecycleScope.launch {
            val target = text?.let { resolver.resolve(it) } ?: TextLookupTarget.NoJapanese
            val destination = target.toDestination()
            if (destination == null) {
                Toast.makeText(
                    this@TextLookupActivity,
                    getStrings().textAnalysis.lookupNoJapanese,
                    Toast.LENGTH_SHORT
                ).show()
                finish()
                return@launch
            }
            setContent {
                val orientation = when (calculateWindowSizeClass(this@TextLookupActivity).widthSizeClass) {
                    WindowWidthSizeClass.Expanded -> Orientation.Landscape
                    else -> Orientation.Portrait
                }
                TextLookupApp(
                    destination = destination,
                    orientation = orientation,
                    onExit = { finish() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Claude's notes shown on a word's screen should be current, also on a cold start
        notesManager.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        // Writes out a note typed here without waiting for the batch delay
        notesManager.onAppBackground()
    }

    private fun Intent.lookupText(): String? {
        val text = when (action) {
            Intent.ACTION_PROCESS_TEXT -> getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            Intent.ACTION_SEND -> getCharSequenceExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        return text?.toString()?.takeIf { it.isNotBlank() }
    }

}
