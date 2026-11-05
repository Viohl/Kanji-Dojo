package ua.syt0r.kanji.presentation.screen.lookup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import org.koin.compose.koinInject
import ua.syt0r.kanji.core.japanese.analysis.TextLookupTarget
import ua.syt0r.kanji.core.theme_manager.ThemeManager
import ua.syt0r.kanji.presentation.common.theme.AppTheme
import ua.syt0r.kanji.presentation.common.ui.LocalNoteLinkHandler
import ua.syt0r.kanji.presentation.common.ui.Orientation
import ua.syt0r.kanji.presentation.screen.main.MainDestination
import ua.syt0r.kanji.presentation.screen.main.MainNavigation
import ua.syt0r.kanji.presentation.screen.main.rememberMainNavigationState
import ua.syt0r.kanji.presentation.screen.main.rememberNoteLinkHandler
import ua.syt0r.kanji.presentation.screen.main.screen.info.InfoScreenData
import ua.syt0r.kanji.presentation.screen.main.screen.info.toInfoScreenData

/** The screen a lookup opens on; null when there is nothing to show. */
fun TextLookupTarget.toDestination(): MainDestination? = when (this) {
    TextLookupTarget.NoJapanese -> null
    is TextLookupTarget.Kanji -> MainDestination.Info(InfoScreenData.Letter(character))
    is TextLookupTarget.Word -> MainDestination.Info(word.toInfoScreenData())
    is TextLookupTarget.Text -> MainDestination.TextAnalysis(text)
}

/**
 * The app's screens for text from another app, starting at [destination]. Its own navigation,
 * apart from the main window's, so a practice session there is left as it is. Going back from the
 * first screen calls [onExit].
 */
@Composable
fun TextLookupApp(
    destination: MainDestination,
    orientation: Orientation,
    onExit: () -> Unit,
    themeManager: ThemeManager = koinInject()
) {
    AppTheme(
        useDarkTheme = themeManager.isDarkTheme,
        useAmoledTheme = themeManager.isAmoledTheme,
        orientation = orientation
    ) {
        Surface {
            Box(modifier = Modifier.safeDrawingPadding()) {
                val navigationState = rememberMainNavigationState(
                    startDestination = destination,
                    onExit = onExit
                )
                CompositionLocalProvider(
                    LocalNoteLinkHandler provides rememberNoteLinkHandler(navigationState)
                ) {
                    MainNavigation(navigationState)
                }
            }
        }
    }
}
