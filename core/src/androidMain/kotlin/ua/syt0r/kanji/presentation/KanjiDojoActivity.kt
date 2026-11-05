package ua.syt0r.kanji.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import ua.syt0r.kanji.core.claude_sets.ClaudeSetsManager
import ua.syt0r.kanji.core.flags.ItemFlagManager
import ua.syt0r.kanji.core.folder_sync.DailyFolderBackup
import ua.syt0r.kanji.core.folder_sync.PracticeSessionExporter
import ua.syt0r.kanji.core.srs.LetterSrsManager
import ua.syt0r.kanji.core.srs.VocabSrsManager
import ua.syt0r.kanji.core.logger.Logger
import ua.syt0r.kanji.core.tts.JapaneseSpeech
import ua.syt0r.kanji.core.widget.WidgetRefresher
import ua.syt0r.kanji.core.notes.NotesManager
import ua.syt0r.kanji.core.theme_manager.ThemeManager
import ua.syt0r.kanji.presentation.screen.main.features.DeepLinkHandler

open class KanjiDojoActivity : AppCompatActivity() {

    private val deepLinkHandler by inject<DeepLinkHandler>()
    private val themeManager by inject<ThemeManager>()
    private val notesManager by inject<NotesManager>()
    private val itemFlagManager by inject<ItemFlagManager>()
    private val claudeSetsManager by inject<ClaudeSetsManager>()
    private val sessionExporter by inject<PracticeSessionExporter>()
    private val dailyFolderBackup by inject<DailyFolderBackup>()
    private val letterSrsManager by inject<LetterSrsManager>()
    private val vocabSrsManager by inject<VocabSrsManager>()
    private val japaneseSpeech by inject<JapaneseSpeech>()
    private val widgetRefresher by inject<WidgetRefresher>()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        themeManager.invalidate()

        Logger.d("intentData[${intent.dataString}]")
        if (savedInstanceState == null) intent.dataString?.let { deepLinkHandler.notifyDeepLink(it) }

        setContent {
            KanjiDojoApp(
                windowSizeClass = calculateWindowSizeClass(this),
                deepLinkHandler = deepLinkHandler
            )
        }
    }

    override fun onStart() {
        super.onStart()
        // App start and every return to the foreground
        notesManager.onAppForeground()
        itemFlagManager.onAppForeground()
        claudeSetsManager.onAppForeground()
        sessionExporter.onAppStart()
        dailyFolderBackup.onAppForeground()
        // A voice may have been installed in Android's settings
        japaneseSpeech.refresh()
        // The process may have outlived the study day, leaving due cards stale (upstream #114)
        lifecycleScope.launch {
            letterSrsManager.refreshIfDayChanged()
            vocabSrsManager.refreshIfDayChanged()
        }
    }

    override fun onStop() {
        super.onStop()
        notesManager.onAppBackground()
        itemFlagManager.onAppBackground()
        // Leaving the app is when reviews or settings may have changed what the widget shows
        widgetRefresher.requestRefresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Logger.d("intentData[${intent.dataString}]")
        intent.dataString?.let { deepLinkHandler.notifyDeepLink(it) }
    }

}